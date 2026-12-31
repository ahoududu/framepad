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
    private bool _sentinelOwned;
    private bool _driverProbeCleared;
    private readonly Dictionary<string, (long sent, long recv)> _prevNicBytes = new();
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
        _userModeSampler = new SafeUserModeSampler(enableNvml: enableNvmlInSafeMode, warmCpuDelta: !_safety.AllowKernelDriver);

        if (_safety.AllowKernelDriver)
        {
            DriverSafetyGuard.MarkProbeStarted();
            _sentinelOwned = true;
            try
            {
                _lhmSampler = new LhmHardwareSampler();
                // Keep crash-guard sentinel until 10 samples succeed (~15s) so delayed logon GPU BSODs also auto-recover.
                _ = _lhmSampler.Sample();
                _successfulDriverSamples = 1;
            }
            catch
            {
                try { _lhmSampler?.Dispose(); } catch { }
                _lhmSampler = null;
                // Preserve lhm_driver.lock so unexpected init crashes also trip Safe Mode on next launch
                _driverProbeCleared = true;
                _safety = new DriverSafetyDecision(
                    false,
                    "安全无驱动模式 (降级)",
                    "硬件驱动加载失败，已自动回退至用户态安全采集"
                );
            }
        }

        SnapshotInitialNicBytes();
        _lastNetSample = DateTimeOffset.UtcNow;
    }

    public PcMetricsPayload Collect()
    {
        lock (_lock)
        {
            if (_disposed)
            {
                throw new ObjectDisposedException(nameof(HardwareMetricsCollector));
            }
            SampleResult res = _lhmSampler is not null
                ? _lhmSampler.Sample()
                : _userModeSampler.Sample();

            if (_lhmSampler is not null && _sentinelOwned && !_driverProbeCleared)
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
            // Only advance user-mode CPU delta when LHM is not active, or prime it on first tick
            if (_lhmSampler is null || res.CpuUsage <= 0 || !double.IsFinite(res.CpuUsage))
            {
                if (_lhmSampler is null && res.CpuUsage > 0 && double.IsFinite(res.CpuUsage))
                {
                    // Already sampled by user-mode sampler
                }
                else if (_lhmSampler is not null)
                {
                    var fallbackCpu = _userModeSampler.SampleCpuUsagePercent();
                    if (res.CpuUsage <= 0 || !double.IsFinite(res.CpuUsage))
                    {
                        res.CpuUsage = fallbackCpu;
                    }
                }
            }

            var (usedGb, totalGb, memPercent) = ResolveMemory(res.MemUsedGb, res.MemAvailableGb);
            var net = CollectNetworkRates();

            static double? Sanitize(double? v, int decimals = 1) =>
                v.HasValue && double.IsFinite(v.Value) ? Math.Round(v.Value, decimals) : null;

            var safeCpuUsage = double.IsFinite(res.CpuUsage) ? Math.Round(Math.Clamp(res.CpuUsage, 0.0, 100.0), 1) : 0.0;
            var safeGpuUsage = Sanitize(res.GpuUsage) is { } gu ? Math.Clamp(gu, 0.0, 100.0) : 0.0;

            GpuMetrics? gpu = res.GpuName is null
                ? null
                : new GpuMetrics(
                    Name: res.GpuName,
                    UsagePercent: safeGpuUsage,
                    TempCelsius: Sanitize(res.GpuTemp),
                    VramUsedGb: res.VramUsedMb.HasValue && double.IsFinite(res.VramUsedMb.Value) ? Math.Round(res.VramUsedMb.Value / 1024.0, 2) : null,
                    VramTotalGb: res.VramTotalMb.HasValue && double.IsFinite(res.VramTotalMb.Value) ? Math.Round(res.VramTotalMb.Value / 1024.0, 2) : null
                );

            return new PcMetricsPayload(
                Type: "pc_metrics",
                Timestamp: DateTimeOffset.UtcNow.ToUnixTimeSeconds(),
                Hostname: Environment.MachineName,
                Cpu: new CpuMetrics(res.CpuName, safeCpuUsage, Sanitize(res.CpuTemp), Sanitize(res.CpuPower)),
                Gpu: gpu,
                Memory: new MemoryMetrics(usedGb, totalGb, memPercent),
                Network: net,
                Version: FramePad.PcAgent.Services.PcAgentUpdater.CurrentVersion,
                FocusMode: DetectFocusMode()
            );
        }
    }

    private static string? DetectFocusMode()
    {
        try
        {
            var procs = System.Diagnostics.Process.GetProcesses();
            foreach (var p in procs)
            {
                try
                {
                    var n = p.ProcessName.ToLowerInvariant();
                    if (n is "wemeetapp" or "zoom" or "teams" or "ms-teams" or "tencentmeeting")
                        return "会议中";
                }
                catch { }
            }
            var fg = GetForegroundWindow();
            if (fg != IntPtr.Zero && GetWindowRect(fg, out var r))
            {
                var sw = GetSystemMetrics(0);
                var sh = GetSystemMetrics(1);
                if (sw > 0 && sh > 0 && (r.Right - r.Left) >= sw && (r.Bottom - r.Top) >= sh)
                    return "全屏/游戏";
            }
        }
        catch { }
        return null;
    }

    [System.Runtime.InteropServices.StructLayout(System.Runtime.InteropServices.LayoutKind.Sequential)]
    private struct RECT { public int Left, Top, Right, Bottom; }

    [System.Runtime.InteropServices.DllImport("user32.dll")]
    private static extern IntPtr GetForegroundWindow();

    [System.Runtime.InteropServices.DllImport("user32.dll")]
    private static extern bool GetWindowRect(IntPtr hWnd, out RECT lpRect);

    [System.Runtime.InteropServices.DllImport("user32.dll")]
    private static extern int GetSystemMetrics(int nIndex);

    private NetworkMetrics CollectNetworkRates()
    {
        var now = DateTimeOffset.UtcNow;
        var elapsed = (now - _lastNetSample).TotalSeconds;
        var current = ReadActiveNicCounters();
        _lastNetSample = now;

        if (elapsed <= 0.1)
        {
            _prevNicBytes.Clear();
            foreach (var kv in current) _prevNicBytes[kv.Key] = kv.Value;
            return new NetworkMetrics(0, 0);
        }

        long deltaSent = 0;
        long deltaRecv = 0;
        foreach (var (nicId, curVals) in current)
        {
            if (_prevNicBytes.TryGetValue(nicId, out var prevVals))
            {
                if (curVals.sent >= prevVals.sent) deltaSent += curVals.sent - prevVals.sent;
                if (curVals.recv >= prevVals.recv) deltaRecv += curVals.recv - prevVals.recv;
            }
        }
        _prevNicBytes.Clear();
        foreach (var kv in current) _prevNicBytes[kv.Key] = kv.Value;

        var upMbps = Math.Max(0, deltaSent * 8.0 / elapsed / 1_000_000.0);
        var downMbps = Math.Max(0, deltaRecv * 8.0 / elapsed / 1_000_000.0);

        return new NetworkMetrics(Math.Round(upMbps, 2), Math.Round(downMbps, 2));
    }

    private void SnapshotInitialNicBytes()
    {
        _prevNicBytes.Clear();
        foreach (var kv in ReadActiveNicCounters()) _prevNicBytes[kv.Key] = kv.Value;
    }

    private static Dictionary<string, (long sent, long recv)> ReadActiveNicCounters()
    {
        var map = new Dictionary<string, (long, long)>(StringComparer.Ordinal);
        try
        {
            foreach (var nic in NetworkInterface.GetAllNetworkInterfaces())
            {
                try
                {
                    if (nic.OperationalStatus != OperationalStatus.Up) continue;
                    if (nic.NetworkInterfaceType is NetworkInterfaceType.Loopback or NetworkInterfaceType.Tunnel) continue;
                    var desc = nic.Description ?? string.Empty;
                    if (desc.Contains("Hyper-V", StringComparison.OrdinalIgnoreCase) ||
                        desc.Contains("vEthernet", StringComparison.OrdinalIgnoreCase) ||
                        desc.Contains("TAP-", StringComparison.OrdinalIgnoreCase) ||
                        desc.Contains("Wintun", StringComparison.OrdinalIgnoreCase))
                    {
                        continue;
                    }
                    var stats = nic.GetIPStatistics();
                    map[nic.Id] = (stats.BytesSent, stats.BytesReceived);
                }
                catch { }
            }
        }
        catch { }
        return map;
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
            try
            {
                _lhmSampler?.Dispose();
            }
            catch { }
            if (_sentinelOwned && !_driverProbeCleared && _lhmSampler is not null)
            {
                // Delete sentinel only AFTER LHM driver closed cleanly (and never in Safe Mode)
                DriverSafetyGuard.MarkProbeSucceeded();
                _driverProbeCleared = true;
            }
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
            try
            {
                _computer.Open();
            }
            catch
            {
                try { _computer.Close(); } catch { }
                throw;
            }
        }

        public SampleResult Sample()
        {
            static double? ValidRound(float? raw, int digits = 1) =>
                raw.HasValue && float.IsFinite(raw.Value) ? Math.Round(raw.Value, digits) : null;

            var res = new SampleResult { CpuName = "CPU" };
            var bestGpuPriority = -1;
            foreach (var hardware in _computer.Hardware)
            {
                hardware.Update();
                switch (hardware.HardwareType)
                {
                    case HardwareType.Cpu:
                        res.CpuName = hardware.Name;
                        foreach (var sensor in hardware.Sensors)
                        {
                            if (sensor.SensorType == SensorType.Load && sensor.Name.Contains("Total", StringComparison.OrdinalIgnoreCase) && sensor.Value is float cpuLoad && float.IsFinite(cpuLoad))
                            {
                                res.CpuUsage = Math.Round(cpuLoad, 1);
                            }
                            else if (sensor.SensorType == SensorType.Temperature && ValidRound(sensor.Value) is double cpuTemp)
                            {
                                if (res.CpuTemp is null || sensor.Name.Contains("Package", StringComparison.OrdinalIgnoreCase) || sensor.Name.Contains("Tctl", StringComparison.OrdinalIgnoreCase))
                                {
                                    res.CpuTemp = cpuTemp;
                                }
                            }
                            else if (sensor.SensorType == SensorType.Power && ValidRound(sensor.Value) is double cpuPow)
                            {
                                if (res.CpuPower is null || sensor.Name.Contains("Package", StringComparison.OrdinalIgnoreCase))
                                {
                                    res.CpuPower = cpuPow;
                                }
                            }
                        }
                        break;

                    case HardwareType.GpuNvidia:
                    case HardwareType.GpuAmd:
                    case HardwareType.GpuIntel:
                        var prio = hardware.HardwareType == HardwareType.GpuNvidia ? 3 : (hardware.HardwareType == HardwareType.GpuAmd ? 2 : 1);
                        if (!IsVirtualOrBasicDisplay(hardware.Name) && prio > bestGpuPriority)
                        {
                            bestGpuPriority = prio;
                            res.GpuName = hardware.Name;
                            res.GpuUsage = null;
                            res.GpuTemp = null;
                            res.VramUsedMb = null;
                            res.VramTotalMb = null;
                            foreach (var sensor in hardware.Sensors)
                            {
                                if (sensor.SensorType == SensorType.Load && sensor.Name.Contains("Core", StringComparison.OrdinalIgnoreCase) && ValidRound(sensor.Value) is double gpuLoad)
                                {
                                    res.GpuUsage = gpuLoad;
                                }
                                else if (sensor.SensorType == SensorType.Temperature && ValidRound(sensor.Value) is double gpuTemp)
                                {
                                    if (res.GpuTemp is null || sensor.Name.Contains("Core", StringComparison.OrdinalIgnoreCase))
                                    {
                                        res.GpuTemp = gpuTemp;
                                    }
                                }
                                else if (sensor.SensorType == SensorType.SmallData && sensor.Value is float vramVal && float.IsFinite(vramVal))
                                {
                                    if (sensor.Name.Contains("GPU Memory Used", StringComparison.OrdinalIgnoreCase) ||
                                        (res.VramUsedMb is null && sensor.Name.Contains("Memory Used", StringComparison.OrdinalIgnoreCase)))
                                    {
                                        res.VramUsedMb = vramVal;
                                    }
                                    else if (sensor.Name.Contains("GPU Memory Total", StringComparison.OrdinalIgnoreCase) ||
                                             (res.VramTotalMb is null && sensor.Name.Contains("Memory Total", StringComparison.OrdinalIgnoreCase)))
                                    {
                                        res.VramTotalMb = vramVal;
                                    }
                                }
                            }
                        }
                        break;

                    case HardwareType.Memory:
                        foreach (var sensor in hardware.Sensors)
                        {
                            if (sensor.SensorType == SensorType.Data && sensor.Value is float memVal && float.IsFinite(memVal))
                            {
                                if (sensor.Name.Equals("Memory Used", StringComparison.OrdinalIgnoreCase))
                                {
                                    res.MemUsedGb = memVal;
                                }
                                else if (sensor.Name.Equals("Memory Available", StringComparison.OrdinalIgnoreCase))
                                {
                                    res.MemAvailableGb = memVal;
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

        public SafeUserModeSampler(bool enableNvml = false, bool warmCpuDelta = true)
        {
            CachedCpuName = ReadCpuNameFromRegistry();
            _registryGpu = ReadPrimaryGpuFromRegistry();
            _nvml = enableNvml ? NvmlUserModeReader.TryCreate() : null;

            if (TryGetCpuTimes(out _prevIdle, out _prevKernel, out _prevUser))
            {
                _hasPrevCpu = true;
                // Brief initial window only when needed so single-shot Safe Mode probe reports non-zero CPU delta without blocking GUI startup unnecessarily
                if (warmCpuDelta) Thread.Sleep(120);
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
                if (nvTotalMb.HasValue) vramTotalMb = nvTotalMb;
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
                    else if (adapter?.GetValue("HardwareInformation.MemorySize") is byte[] bytes)
                    {
                        if (bytes.Length >= 8)
                        {
                            var v64 = BitConverter.ToUInt64(bytes, 0);
                            if (v64 > 0) vramMb = v64 / (1024.0 * 1024.0);
                        }
                        else if (bytes.Length >= 4)
                        {
                            var v32 = BitConverter.ToUInt32(bytes, 0);
                            if (v32 > 0) vramMb = v32 / (1024.0 * 1024.0);
                        }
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
