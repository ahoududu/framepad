using System.Net.NetworkInformation;
using System.Runtime.InteropServices;
using FramePad.PcAgent.Models;
using LibreHardwareMonitor.Hardware;
using Microsoft.Win32;

namespace FramePad.PcAgent.Sensors;

public sealed class HardwareMetricsCollector : IDisposable
{
    private readonly object _lock = new();
    private readonly DriverSafetyDecision _safety;
    private readonly LhmHardwareSampler? _lhmSampler;
    private readonly SafeUserModeSampler _userModeSampler;

    private bool _disposed;
    private int _successfulDriverSamples;
    private bool _driverProbeCleared;
    private long _lastBytesSent;
    private long _lastBytesReceived;
    private DateTimeOffset _lastNetSample = DateTimeOffset.MinValue;

    public DriverSafetyDecision SafetyDecision => _safety;

    private static readonly string[] VirtualDisplayKeywords =
    {
        "basic display", "basic render", "hyper-v", "remote display", "remotefx",
        "indirect display", "qxl", "virtio", "vmware", "virtualbox",
        "qemu", "bochs", "parallels", "cirrus", "aspeed",
        "oray", "todesk", "sunlogin", "parsec", "iddsample"
    };

    internal static bool IsVirtualOrBasicDisplay(string? desc)
    {
        if (string.IsNullOrWhiteSpace(desc)) return true;
        var lower = desc.ToLowerInvariant();
        foreach (var kw in VirtualDisplayKeywords)
        {
            if (lower.Contains(kw, StringComparison.Ordinal)) return true;
        }
        return false;
    }

    public HardwareMetricsCollector(DriverSafetyDecision? safetyDecision = null, bool enableNvmlInSafeMode = false)
    {
        _safety = safetyDecision ?? DriverSafetyGuard.Evaluate();
        _userModeSampler = new SafeUserModeSampler(enableNvml: enableNvmlInSafeMode);

        if (_safety.AllowKernelDriver)
        {
            DriverSafetyGuard.MarkProbeStarted();
            try
            {
                _lhmSampler = new LhmHardwareSampler();
                // Keep crash-guard sentinel until 10 samples succeed (~15s) so delayed logon GPU BSODs also auto-recover.
                _ = _lhmSampler.Sample();
                _successfulDriverSamples = 1;
            }
            catch
            {
                _lhmSampler?.Dispose();
                _lhmSampler = null;
                DriverSafetyGuard.MarkProbeSucceeded();
                _driverProbeCleared = true;
                _safety = new DriverSafetyDecision(
                    false,
                    "安全无驱动模式 (降级)",
                    "硬件驱动加载失败，已自动回退至用户态安全采集"
                );
            }
        }

        SampleNetworkBytes(out _lastBytesSent, out _lastBytesReceived);
        _lastNetSample = DateTimeOffset.UtcNow;
    }

    public PcMetricsPayload Collect()
    {
        lock (_lock)
        {
            SampleResult res = _lhmSampler is not null
                ? _lhmSampler.Sample()
                : _userModeSampler.Sample();

            if (_lhmSampler is not null && !_driverProbeCleared)
            {
                _successfulDriverSamples++;
                if (_successfulDriverSamples >= 10)
                {
                    DriverSafetyGuard.MarkProbeSucceeded();
                    _driverProbeCleared = true;
                }
            }

            // Always fill CPU/GPU/Memory gaps from safe Win32 user-mode APIs
            if (string.IsNullOrWhiteSpace(res.CpuName) || res.CpuName == "CPU")
            {
                res.CpuName = _userModeSampler.CachedCpuName;
            }
            if (res.CpuUsage <= 0)
            {
                res.CpuUsage = _userModeSampler.SampleCpuUsagePercent();
            }

            var (usedGb, totalGb, memPercent) = ResolveMemory(res.MemUsedGb, res.MemAvailableGb);
            var net = CollectNetworkRates();

            GpuMetrics? gpu = res.GpuName is null
                ? null
                : new GpuMetrics(
                    Name: res.GpuName,
                    UsagePercent: res.GpuUsage ?? 0.0,
                    TempCelsius: res.GpuTemp,
                    VramUsedGb: res.VramUsedMb is null ? null : Math.Round(res.VramUsedMb.Value / 1024.0, 2),
                    VramTotalGb: res.VramTotalMb is null ? null : Math.Round(res.VramTotalMb.Value / 1024.0, 2)
                );

            return new PcMetricsPayload(
                Type: "pc_metrics",
                Timestamp: DateTimeOffset.UtcNow.ToUnixTimeSeconds(),
                Hostname: Environment.MachineName,
                Cpu: new CpuMetrics(res.CpuName, Math.Round(res.CpuUsage, 1), res.CpuTemp, res.CpuPower),
                Gpu: gpu,
                Memory: new MemoryMetrics(usedGb, totalGb, memPercent),
                Network: net
            );
        }
    }

    private NetworkMetrics CollectNetworkRates()
    {
        var now = DateTimeOffset.UtcNow;
        var elapsed = (now - _lastNetSample).TotalSeconds;
        SampleNetworkBytes(out var sent, out var recv);
        _lastNetSample = now;

        if (elapsed <= 0.1)
        {
            _lastBytesSent = sent;
            _lastBytesReceived = recv;
            return new NetworkMetrics(0, 0);
        }

        var upMbps = Math.Max(0, (sent - _lastBytesSent) * 8.0 / elapsed / 1_000_000.0);
        var downMbps = Math.Max(0, (recv - _lastBytesReceived) * 8.0 / elapsed / 1_000_000.0);
        _lastBytesSent = sent;
        _lastBytesReceived = recv;

        return new NetworkMetrics(Math.Round(upMbps, 2), Math.Round(downMbps, 2));
    }

    private static void SampleNetworkBytes(out long sent, out long received)
    {
        sent = 0;
        received = 0;
        try
        {
            foreach (var nic in NetworkInterface.GetAllNetworkInterfaces())
            {
                try
                {
                    if (nic.OperationalStatus != OperationalStatus.Up) continue;
                    if (nic.NetworkInterfaceType is NetworkInterfaceType.Loopback or NetworkInterfaceType.Tunnel) continue;
                    var stats = nic.GetIPStatistics();
                    sent += stats.BytesSent;
                    received += stats.BytesReceived;
                }
                catch { }
            }
        }
        catch { }
    }

    private static (double usedGb, double totalGb, double percent) ResolveMemory(double? lhmUsed, double? lhmAvail)
    {
        if (lhmUsed.HasValue && lhmAvail.HasValue && (lhmUsed.Value + lhmAvail.Value) > 0)
        {
            var total = lhmUsed.Value + lhmAvail.Value;
            var pct = lhmUsed.Value / total * 100.0;
            return (Math.Round(lhmUsed.Value, 1), Math.Round(total, 1), Math.Round(pct, 1));
        }

        var status = new MemoryStatusEx();
        if (GlobalMemoryStatusEx(status) && status.ullTotalPhys > 0)
        {
            var total = status.ullTotalPhys / (1024.0 * 1024.0 * 1024.0);
            var avail = status.ullAvailPhys / (1024.0 * 1024.0 * 1024.0);
            var used = total - avail;
            return (Math.Round(used, 1), Math.Round(total, 1), Math.Round(used / total * 100.0, 1));
        }

        return (0, 0, 0);
    }

    public void Dispose()
    {
        lock (_lock)
        {
            if (_disposed) return;
            _disposed = true;
            if (!_driverProbeCleared)
            {
                DriverSafetyGuard.MarkProbeSucceeded();
                _driverProbeCleared = true;
            }
            _lhmSampler?.Dispose();
            _userModeSampler.Dispose();
        }
    }

    private struct SampleResult
    {
        public string CpuName;
        public double CpuUsage;
        public double? CpuTemp;
        public double? CpuPower;
        public string? GpuName;
        public double? GpuUsage;
        public double? GpuTemp;
        public double? VramUsedMb;
        public double? VramTotalMb;
        public double? MemUsedGb;
        public double? MemAvailableGb;
    }

    /// <summary>
    /// Isolated wrapper around LibreHardwareMonitorLib. Never constructed in Safe Mode
    /// so zero kernel drivers (WinRing0x64.sys) are extracted or loaded.
    /// </summary>
    private sealed class LhmHardwareSampler : IDisposable
    {
        private readonly Computer _computer;

        public LhmHardwareSampler()
        {
            _computer = new Computer
            {
                IsCpuEnabled = true,
                IsGpuEnabled = true,
                IsMemoryEnabled = true,
                IsNetworkEnabled = false
            };
            _computer.Open();
        }

        public SampleResult Sample()
        {
            var res = new SampleResult { CpuName = "CPU" };
            foreach (var hardware in _computer.Hardware)
            {
                hardware.Update();
                switch (hardware.HardwareType)
                {
                    case HardwareType.Cpu:
                        res.CpuName = hardware.Name;
                        foreach (var sensor in hardware.Sensors)
                        {
                            if (sensor.SensorType == SensorType.Load && sensor.Name.Contains("Total", StringComparison.OrdinalIgnoreCase) && sensor.Value.HasValue)
                            {
                                res.CpuUsage = Math.Round(sensor.Value.Value, 1);
                            }
                            else if (sensor.SensorType == SensorType.Temperature && sensor.Value.HasValue)
                            {
                                if (res.CpuTemp is null || sensor.Name.Contains("Package", StringComparison.OrdinalIgnoreCase) || sensor.Name.Contains("Tctl", StringComparison.OrdinalIgnoreCase))
                                {
                                    res.CpuTemp = Math.Round(sensor.Value.Value, 1);
                                }
                            }
                            else if (sensor.SensorType == SensorType.Power && sensor.Value.HasValue)
                            {
                                if (res.CpuPower is null || sensor.Name.Contains("Package", StringComparison.OrdinalIgnoreCase))
                                {
                                    res.CpuPower = Math.Round(sensor.Value.Value, 1);
                                }
                            }
                        }
                        break;

                    case HardwareType.GpuNvidia:
                    case HardwareType.GpuAmd:
                    case HardwareType.GpuIntel:
                        if (!IsVirtualOrBasicDisplay(hardware.Name) &&
                            (res.GpuName is null || hardware.HardwareType != HardwareType.GpuIntel))
                        {
                            res.GpuName = hardware.Name;
                            res.GpuUsage = null;
                            res.GpuTemp = null;
                            res.VramUsedMb = null;
                            res.VramTotalMb = null;
                            foreach (var sensor in hardware.Sensors)
                            {
                                if (sensor.SensorType == SensorType.Load && sensor.Name.Contains("Core", StringComparison.OrdinalIgnoreCase) && sensor.Value.HasValue)
                                {
                                    res.GpuUsage = Math.Round(sensor.Value.Value, 1);
                                }
                                else if (sensor.SensorType == SensorType.Temperature && sensor.Value.HasValue)
                                {
                                    if (res.GpuTemp is null || sensor.Name.Contains("Core", StringComparison.OrdinalIgnoreCase))
                                    {
                                        res.GpuTemp = Math.Round(sensor.Value.Value, 1);
                                    }
                                }
                                else if (sensor.SensorType == SensorType.SmallData && sensor.Value.HasValue)
                                {
                                    if (sensor.Name.Contains("Memory Used", StringComparison.OrdinalIgnoreCase))
                                    {
                                        res.VramUsedMb = sensor.Value.Value;
                                    }
                                    else if (sensor.Name.Contains("Memory Total", StringComparison.OrdinalIgnoreCase))
                                    {
                                        res.VramTotalMb = sensor.Value.Value;
                                    }
                                }
                            }
                        }
                        break;

                    case HardwareType.Memory:
                        foreach (var sensor in hardware.Sensors)
                        {
                            if (sensor.SensorType == SensorType.Data && sensor.Value.HasValue)
                            {
                                if (sensor.Name.Equals("Memory Used", StringComparison.OrdinalIgnoreCase))
                                {
                                    res.MemUsedGb = sensor.Value.Value;
                                }
                                else if (sensor.Name.Equals("Memory Available", StringComparison.OrdinalIgnoreCase))
                                {
                                    res.MemAvailableGb = sensor.Value.Value;
                                }
                            }
                        }
                        break;
                }
            }
            return res;
        }

        public void Dispose() => _computer.Close();
    }

    /// <summary>
    /// 100% User-mode sampler using Win32 GetSystemTimes, Registry display adapter info,
    /// and optional NVIDIA NVML (official user-mode driver DLL). Zero kernel drivers.
    /// </summary>
    private sealed class SafeUserModeSampler : IDisposable
    {
        public string CachedCpuName { get; }
        private readonly (string? Name, double? VramMb) _registryGpu;
        private readonly NvmlUserModeReader? _nvml;
        private ulong _prevIdle;
        private ulong _prevKernel;
        private ulong _prevUser;
        private bool _hasPrevCpu;

        public SafeUserModeSampler(bool enableNvml = false)
        {
            CachedCpuName = ReadCpuNameFromRegistry();
            _registryGpu = ReadPrimaryGpuFromRegistry();
            _nvml = enableNvml ? NvmlUserModeReader.TryCreate() : null;

            if (TryGetCpuTimes(out _prevIdle, out _prevKernel, out _prevUser))
            {
                _hasPrevCpu = true;
                // Brief initial window so single-shot --probe-once reports non-zero CPU delta
                Thread.Sleep(120);
            }
        }

        public SampleResult Sample()
        {
            var cpuUsage = SampleCpuUsagePercent();
            string? gpuName = _registryGpu.Name;
            double? gpuUsage = null;
            double? gpuTemp = null;
            double? vramUsedMb = null;
            double? vramTotalMb = _registryGpu.VramMb;

            if (_nvml is not null && _nvml.TryRead(out var nvName, out var nvUtil, out var nvTemp, out var nvUsedMb, out var nvTotalMb))
            {
                if (!string.IsNullOrWhiteSpace(nvName)) gpuName = nvName;
                gpuUsage = nvUtil;
                gpuTemp = nvTemp;
                vramUsedMb = nvUsedMb;
                vramTotalMb = nvTotalMb;
            }

            return new SampleResult
            {
                CpuName = CachedCpuName,
                CpuUsage = cpuUsage,
                GpuName = gpuName,
                GpuUsage = gpuUsage,
                GpuTemp = gpuTemp,
                VramUsedMb = vramUsedMb,
                VramTotalMb = vramTotalMb
            };
        }

        public double SampleCpuUsagePercent()
        {
            if (!TryGetCpuTimes(out var idle, out var kernel, out var user)) return 0;
            if (!_hasPrevCpu)
            {
                _prevIdle = idle;
                _prevKernel = kernel;
                _prevUser = user;
                _hasPrevCpu = true;
                return 0;
            }

            var idleDelta = idle - _prevIdle;
            var kernelDelta = kernel - _prevKernel;
            var userDelta = user - _prevUser;
            _prevIdle = idle;
            _prevKernel = kernel;
            _prevUser = user;

            var total = kernelDelta + userDelta;
            if (total == 0) return 0;
            // GetSystemTimes kernel includes idle time
            var busy = total > idleDelta ? (total - idleDelta) : 0;
            return Math.Round(Math.Clamp(busy * 100.0 / total, 0.0, 100.0), 1);
        }

        private static string ReadCpuNameFromRegistry()
        {
            try
            {
                using var key = Registry.LocalMachine.OpenSubKey(@"HARDWARE\DESCRIPTION\System\CentralProcessor\0");
                var name = key?.GetValue("ProcessorNameString")?.ToString()?.Trim();
                if (!string.IsNullOrWhiteSpace(name)) return name;
            }
            catch
            {
                // Ignore
            }
            return "CPU";
        }

        private static (string? Name, double? VramMb) ReadPrimaryGpuFromRegistry()
        {
            try
            {
                using var displayRoot = Registry.LocalMachine.OpenSubKey(@"SYSTEM\CurrentControlSet\Control\Class\{4d36e968-e325-11ce-bfc1-08002be10318}");
                if (displayRoot is null) return (null, null);
                var candidates = new List<(string Name, double? VramMb)>();
                foreach (var sub in displayRoot.GetSubKeyNames())
                {
                    if (sub.Equals("Properties", StringComparison.OrdinalIgnoreCase)) continue;
                    using var adapter = displayRoot.OpenSubKey(sub);
                    var desc = adapter?.GetValue("DriverDesc")?.ToString()?.Trim();
                    if (IsVirtualOrBasicDisplay(desc)) continue;
                    double? vramMb = null;
                    if (adapter?.GetValue("HardwareInformation.qwMemorySize") is long qw && qw > 0)
                    {
                        vramMb = qw / (1024.0 * 1024.0);
                    }
                    else if (adapter?.GetValue("HardwareInformation.MemorySize") is int dw && dw != 0)
                    {
                        vramMb = unchecked((uint)dw) / (1024.0 * 1024.0);
                    }
                    candidates.Add((desc!, vramMb));
                }
                if (candidates.Count > 0)
                {
                    return candidates.OrderByDescending(c => c.VramMb ?? 0.0).First();
                }
            }
            catch
            {
                // Ignore
            }
            return (null, null);
        }

        private static bool TryGetCpuTimes(out ulong idle, out ulong kernel, out ulong user)
        {
            idle = kernel = user = 0;
            if (!GetSystemTimes(out var fIdle, out var fKernel, out var fUser)) return false;
            idle = fIdle.ToUInt64();
            kernel = fKernel.ToUInt64();
            user = fUser.ToUInt64();
            return true;
        }

        public void Dispose() => _nvml?.Dispose();
    }

    private sealed class NvmlUserModeReader : IDisposable
    {
        private readonly IntPtr _lib;
        private readonly NvmlDeviceGetHandleByIndexDelegate _getHandle;
        private readonly NvmlDeviceGetNameDelegate _getName;
        private readonly NvmlDeviceGetUtilDelegate _getUtil;
        private readonly NvmlDeviceGetTempDelegate _getTemp;
        private readonly NvmlDeviceGetMemDelegate _getMem;
        private readonly NvmlShutdownDelegate _shutdown;

        [UnmanagedFunctionPointer(CallingConvention.Cdecl)]
        private delegate int NvmlInitDelegate();
        [UnmanagedFunctionPointer(CallingConvention.Cdecl)]
        private delegate int NvmlShutdownDelegate();
        [UnmanagedFunctionPointer(CallingConvention.Cdecl)]
        private delegate int NvmlDeviceGetHandleByIndexDelegate(uint index, out IntPtr device);
        [UnmanagedFunctionPointer(CallingConvention.Cdecl)]
        private delegate int NvmlDeviceGetNameDelegate(IntPtr device, byte[] name, uint length);
        [UnmanagedFunctionPointer(CallingConvention.Cdecl)]
        private delegate int NvmlDeviceGetUtilDelegate(IntPtr device, out NvmlUtilization utilization);
        [UnmanagedFunctionPointer(CallingConvention.Cdecl)]
        private delegate int NvmlDeviceGetTempDelegate(IntPtr device, uint sensorType, out uint temp);
        [UnmanagedFunctionPointer(CallingConvention.Cdecl)]
        private delegate int NvmlDeviceGetMemDelegate(IntPtr device, out NvmlMemory memory);

        [StructLayout(LayoutKind.Sequential)]
        private struct NvmlUtilization { public uint gpu; public uint memory; }

        [StructLayout(LayoutKind.Sequential)]
        private struct NvmlMemory { public ulong total; public ulong free; public ulong used; }

        private NvmlUserModeReader(
            IntPtr lib,
            NvmlDeviceGetHandleByIndexDelegate getHandle,
            NvmlDeviceGetNameDelegate getName,
            NvmlDeviceGetUtilDelegate getUtil,
            NvmlDeviceGetTempDelegate getTemp,
            NvmlDeviceGetMemDelegate getMem,
            NvmlShutdownDelegate shutdown)
        {
            _lib = lib;
            _getHandle = getHandle;
            _getName = getName;
            _getUtil = getUtil;
            _getTemp = getTemp;
            _getMem = getMem;
            _shutdown = shutdown;
        }

        public static NvmlUserModeReader? TryCreate()
        {
            try
            {
                var candidates = new[]
                {
                    Path.Combine(Environment.SystemDirectory, "nvml.dll"),
                    Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "NVIDIA Corporation", "NVSMI", "nvml.dll")
                };
                IntPtr lib = IntPtr.Zero;
                foreach (var path in candidates)
                {
                    if (File.Exists(path) && NativeLibrary.TryLoad(path, out lib)) break;
                }
                if (lib == IntPtr.Zero && !NativeLibrary.TryLoad("nvml.dll", out lib)) return null;

                if (!NativeLibrary.TryGetExport(lib, "nvmlInit_v2", out var pInit) ||
                    !NativeLibrary.TryGetExport(lib, "nvmlShutdown", out var pShut) ||
                    !NativeLibrary.TryGetExport(lib, "nvmlDeviceGetHandleByIndex_v2", out var pHandle) ||
                    !NativeLibrary.TryGetExport(lib, "nvmlDeviceGetName", out var pName) ||
                    !NativeLibrary.TryGetExport(lib, "nvmlDeviceGetUtilizationRates", out var pUtil) ||
                    !NativeLibrary.TryGetExport(lib, "nvmlDeviceGetTemperature", out var pTemp) ||
                    !NativeLibrary.TryGetExport(lib, "nvmlDeviceGetMemoryInfo", out var pMem))
                {
                    NativeLibrary.Free(lib);
                    return null;
                }

                var init = Marshal.GetDelegateForFunctionPointer<NvmlInitDelegate>(pInit);
                if (init() != 0)
                {
                    NativeLibrary.Free(lib);
                    return null;
                }

                return new NvmlUserModeReader(
                    lib,
                    Marshal.GetDelegateForFunctionPointer<NvmlDeviceGetHandleByIndexDelegate>(pHandle),
                    Marshal.GetDelegateForFunctionPointer<NvmlDeviceGetNameDelegate>(pName),
                    Marshal.GetDelegateForFunctionPointer<NvmlDeviceGetUtilDelegate>(pUtil),
                    Marshal.GetDelegateForFunctionPointer<NvmlDeviceGetTempDelegate>(pTemp),
                    Marshal.GetDelegateForFunctionPointer<NvmlDeviceGetMemDelegate>(pMem),
                    Marshal.GetDelegateForFunctionPointer<NvmlShutdownDelegate>(pShut)
                );
            }
            catch
            {
                return null;
            }
        }

        public bool TryRead(out string? name, out double? usage, out double? temp, out double? usedMb, out double? totalMb)
        {
            name = null; usage = null; temp = null; usedMb = null; totalMb = null;
            try
            {
                if (_getHandle(0, out var dev) != 0 || dev == IntPtr.Zero) return false;
                var nameBuf = new byte[96];
                if (_getName(dev, nameBuf, (uint)nameBuf.Length) == 0)
                {
                    var nul = Array.IndexOf(nameBuf, (byte)0);
                    name = System.Text.Encoding.UTF8.GetString(nameBuf, 0, nul >= 0 ? nul : nameBuf.Length).Trim();
                }
                if (_getUtil(dev, out var util) == 0) usage = util.gpu;
                if (_getTemp(dev, 0, out var t) == 0) temp = t;
                if (_getMem(dev, out var mem) == 0 && mem.total > 0)
                {
                    usedMb = mem.used / (1024.0 * 1024.0);
                    totalMb = mem.total / (1024.0 * 1024.0);
                }
                return true;
            }
            catch
            {
                return false;
            }
        }

        public void Dispose()
        {
            try { _shutdown(); } catch { }
            try { NativeLibrary.Free(_lib); } catch { }
        }
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct FileTime
    {
        public uint dwLowDateTime;
        public uint dwHighDateTime;
        public ulong ToUInt64() => ((ulong)dwHighDateTime << 32) | dwLowDateTime;
    }

    [DllImport("kernel32.dll", SetLastError = true)]
    [return: MarshalAs(UnmanagedType.Bool)]
    private static extern bool GetSystemTimes(out FileTime lpIdleTime, out FileTime lpKernelTime, out FileTime lpUserTime);

    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Auto)]
    private sealed class MemoryStatusEx
    {
        public uint dwLength = (uint)Marshal.SizeOf<MemoryStatusEx>();
        public uint dwMemoryLoad;
        public ulong ullTotalPhys;
        public ulong ullAvailPhys;
        public ulong ullTotalPageFile;
        public ulong ullAvailPageFile;
        public ulong ullTotalVirtual;
        public ulong ullAvailVirtual;
        public ulong ullAvailExtendedVirtual;
    }

    [DllImport("kernel32.dll", CharSet = CharSet.Auto, SetLastError = true)]
    [return: MarshalAs(UnmanagedType.Bool)]
    private static extern bool GlobalMemoryStatusEx([In, Out] MemoryStatusEx lpBuffer);
}
