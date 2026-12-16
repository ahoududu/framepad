using System.Net.NetworkInformation;
using System.Runtime.InteropServices;
using FramePad.PcAgent.Models;
using LibreHardwareMonitor.Hardware;

namespace FramePad.PcAgent.Sensors;

public sealed class HardwareMetricsCollector : IDisposable
{
    private readonly Computer _computer;
    private readonly object _lock = new();
    private long _lastBytesSent;
    private long _lastBytesReceived;
    private DateTimeOffset _lastNetSample = DateTimeOffset.MinValue;

    public HardwareMetricsCollector()
    {
        _computer = new Computer
        {
            IsCpuEnabled = true,
            IsGpuEnabled = true,
            IsMemoryEnabled = true,
            IsNetworkEnabled = false
        };
        _computer.Open();
        SampleNetworkBytes(out _lastBytesSent, out _lastBytesReceived);
        _lastNetSample = DateTimeOffset.UtcNow;
    }

    public PcMetricsPayload Collect()
    {
        lock (_lock)
        {
            string cpuName = "CPU";
            double cpuUsage = 0;
            double? cpuTemp = null;
            double? cpuPower = null;

            string? gpuName = null;
            double? gpuUsage = null;
            double? gpuTemp = null;
            double? vramUsedMb = null;
            double? vramTotalMb = null;

            double? memUsedGb = null;
            double? memAvailableGb = null;

            foreach (var hardware in _computer.Hardware)
            {
                hardware.Update();
                switch (hardware.HardwareType)
                {
                    case HardwareType.Cpu:
                        cpuName = hardware.Name;
                        foreach (var sensor in hardware.Sensors)
                        {
                            if (sensor.SensorType == SensorType.Load && sensor.Name.Contains("Total", StringComparison.OrdinalIgnoreCase) && sensor.Value.HasValue)
                            {
                                cpuUsage = Math.Round(sensor.Value.Value, 1);
                            }
                            else if (sensor.SensorType == SensorType.Temperature && sensor.Value.HasValue)
                            {
                                if (cpuTemp is null || sensor.Name.Contains("Package", StringComparison.OrdinalIgnoreCase) || sensor.Name.Contains("Tctl", StringComparison.OrdinalIgnoreCase))
                                {
                                    cpuTemp = Math.Round(sensor.Value.Value, 1);
                                }
                            }
                            else if (sensor.SensorType == SensorType.Power && sensor.Value.HasValue)
                            {
                                if (cpuPower is null || sensor.Name.Contains("Package", StringComparison.OrdinalIgnoreCase))
                                {
                                    cpuPower = Math.Round(sensor.Value.Value, 1);
                                }
                            }
                        }
                        break;

                    case HardwareType.GpuNvidia:
                    case HardwareType.GpuAmd:
                    case HardwareType.GpuIntel:
                        if (gpuName is null || hardware.HardwareType != HardwareType.GpuIntel)
                        {
                            gpuName = hardware.Name;
                            foreach (var sensor in hardware.Sensors)
                            {
                                if (sensor.SensorType == SensorType.Load && sensor.Name.Contains("Core", StringComparison.OrdinalIgnoreCase) && sensor.Value.HasValue)
                                {
                                    gpuUsage = Math.Round(sensor.Value.Value, 1);
                                }
                                else if (sensor.SensorType == SensorType.Temperature && sensor.Value.HasValue)
                                {
                                    if (gpuTemp is null || sensor.Name.Contains("Core", StringComparison.OrdinalIgnoreCase))
                                    {
                                        gpuTemp = Math.Round(sensor.Value.Value, 1);
                                    }
                                }
                                else if (sensor.SensorType == SensorType.SmallData && sensor.Value.HasValue)
                                {
                                    if (sensor.Name.Contains("Memory Used", StringComparison.OrdinalIgnoreCase))
                                    {
                                        vramUsedMb = sensor.Value.Value;
                                    }
                                    else if (sensor.Name.Contains("Memory Total", StringComparison.OrdinalIgnoreCase))
                                    {
                                        vramTotalMb = sensor.Value.Value;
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
                                    memUsedGb = sensor.Value.Value;
                                }
                                else if (sensor.Name.Equals("Memory Available", StringComparison.OrdinalIgnoreCase))
                                {
                                    memAvailableGb = sensor.Value.Value;
                                }
                            }
                        }
                        break;
                }
            }

            var (usedGb, totalGb, memPercent) = ResolveMemory(memUsedGb, memAvailableGb);
            var net = CollectNetworkRates();

            GpuMetrics? gpu = gpuName is null
                ? null
                : new GpuMetrics(
                    Name: gpuName,
                    UsagePercent: gpuUsage ?? 0.0,
                    TempCelsius: gpuTemp,
                    VramUsedGb: vramUsedMb is null ? null : Math.Round(vramUsedMb.Value / 1024.0, 2),
                    VramTotalGb: vramTotalMb is null ? null : Math.Round(vramTotalMb.Value / 1024.0, 2)
                );

            return new PcMetricsPayload(
                Type: "pc_metrics",
                Timestamp: DateTimeOffset.UtcNow.ToUnixTimeSeconds(),
                Hostname: Environment.MachineName,
                Cpu: new CpuMetrics(cpuName, cpuUsage, cpuTemp, cpuPower),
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
        foreach (var nic in NetworkInterface.GetAllNetworkInterfaces())
        {
            if (nic.OperationalStatus != OperationalStatus.Up) continue;
            if (nic.NetworkInterfaceType is NetworkInterfaceType.Loopback or NetworkInterfaceType.Tunnel) continue;
            var stats = nic.GetIPStatistics();
            sent += stats.BytesSent;
            received += stats.BytesReceived;
        }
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

    public void Dispose() => _computer.Close();
}
