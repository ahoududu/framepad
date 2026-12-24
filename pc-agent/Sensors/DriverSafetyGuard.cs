using System.Runtime.InteropServices;
using Microsoft.Win32;

namespace FramePad.PcAgent.Sensors;

public sealed record DriverSafetyDecision(
    bool AllowKernelDriver,
    string ModeLabel,
    string Reason
);

public static class DriverSafetyGuard
{
    private static readonly string[] VmKeywords =
    {
        "qemu", "kvm", "red hat", "vmware", "virtualbox", "vbox",
        "innotek", "bochs", "xen hvm", "xenhvm", "hvm domu", "parallels",
        "virtual machine", "amazon ec2", "ec2", "google compute", "alibaba cloud",
        "tencent cloud", "nutanix", "bhyve", "openstack", "hyper-v"
    };

    private static string StateDir
    {
        get
        {
            var baseDir = Environment.GetFolderPath(Environment.SpecialFolder.CommonApplicationData);
            if (string.IsNullOrWhiteSpace(baseDir))
            {
                baseDir = Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData);
            }
            return Path.Combine(baseDir, "FramePad.PcAgent");
        }
    }

    private static string LockFilePath => Path.Combine(StateDir, "lhm_driver.lock");

    public static DriverSafetyDecision Evaluate(string[]? args = null)
    {
        var argList = args ?? Array.Empty<string>();
        if (argList.Any(a => a.Equals("--safe-mode", StringComparison.OrdinalIgnoreCase) ||
                             a.Equals("--no-driver", StringComparison.OrdinalIgnoreCase)))
        {
            return new DriverSafetyDecision(false, "安全无驱动模式", "命令行显式指定 --safe-mode");
        }

        var osInfo = QueryOsVersion();
        var forceDriver = argList.Any(a => a.Equals("--force-driver", StringComparison.OrdinalIgnoreCase));
        if (forceDriver)
        {
            return new DriverSafetyDecision(true, "完整驱动传感 (强制)", "命令行显式指定 --force-driver");
        }

        // 1. Windows Server (2016/2019/2022/2025) skips LibreHardwareMonitor (WinRing0 + D3DKMT GPU probe)
        // to avoid VIDEO_DXGKRNL_FATAL_ERROR (0x113) and Ring0 BSOD at logon.
        // ProductType: 1 = VER_NT_WORKSTATION, 2 = VER_NT_DOMAIN_CONTROLLER, 3 = VER_NT_SERVER
        if (osInfo.wProductType != 1)
        {
            return new DriverSafetyDecision(false, "安全无驱动模式", $"Windows Server 环境 (ProductType={osInfo.wProductType}) 自动禁用 Ring0 与 D3DKMT 探测");
        }

        // 2. Virtual machines rarely expose safe physical MSRs/SuperIO and often fault under WinRing0.
        var vmHit = DetectVirtualMachineVendor();
        if (vmHit is not null)
        {
            return new DriverSafetyDecision(false, "安全无驱动模式", $"虚拟机环境 ({vmHit}) 自动禁用 Ring0 与 D3DKMT 探测");
        }

        // 3. Crash-guard sentinel: if a previous Computer.Open() / GPU probe crashed/BSOD'd before stabilizing, stay safe.
        if (File.Exists(LockFilePath))
        {
            return new DriverSafetyDecision(false, "安全无驱动模式", "检测到上次硬件探测未稳定完成（自动防蓝屏死循环保护）");
        }

        return new DriverSafetyDecision(true, "完整硬件传感", "桌面物理机，使用 LibreHardwareMonitor 传感器");
    }

    public static void MarkProbeStarted()
    {
        try
        {
            Directory.CreateDirectory(StateDir);
            File.WriteAllText(LockFilePath, DateTimeOffset.UtcNow.ToString("O"));
        }
        catch
        {
            // Best-effort sentinel
        }
    }

    public static void MarkProbeSucceeded()
    {
        try
        {
            if (File.Exists(LockFilePath))
            {
                File.Delete(LockFilePath);
            }
        }
        catch
        {
            // Best-effort cleanup
        }
    }

    public static string? DetectVirtualMachineVendor()
    {
        try
        {
            using var biosKey = Registry.LocalMachine.OpenSubKey(@"HARDWARE\DESCRIPTION\System\BIOS");
            if (biosKey is not null)
            {
                foreach (var valName in new[] { "SystemManufacturer", "SystemProductName", "BIOSVendor", "SystemFamily" })
                {
                    var val = biosKey.GetValue(valName)?.ToString();
                    if (string.IsNullOrWhiteSpace(val)) continue;
                    var lower = val.ToLowerInvariant();
                    foreach (var kw in VmKeywords)
                    {
                        if (lower.Contains(kw, StringComparison.Ordinal))
                        {
                            return val.Trim();
                        }
                    }
                }
            }
        }
        catch
        {
            // Ignore registry probe failures
        }
        return null;
    }

    public static bool IsWindowsServer() => QueryOsVersion().wProductType != 1;

    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    private struct OsVersionInfoExW
    {
        public uint dwOSVersionInfoSize;
        public uint dwMajorVersion;
        public uint dwMinorVersion;
        public uint dwBuildNumber;
        public uint dwPlatformId;
        [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 128)]
        public string szCSDVersion;
        public ushort wServicePackMajor;
        public ushort wServicePackMinor;
        public ushort wSuiteMask;
        public byte wProductType;
        public byte wReserved;
    }

    [DllImport("ntdll.dll", SetLastError = false)]
    private static extern int RtlGetVersion(ref OsVersionInfoExW versionInfo);

    private static OsVersionInfoExW QueryOsVersion()
    {
        var info = new OsVersionInfoExW
        {
            dwOSVersionInfoSize = (uint)Marshal.SizeOf<OsVersionInfoExW>(),
            szCSDVersion = string.Empty
        };
        try
        {
            var status = RtlGetVersion(ref info);
            if (status != 0 || info.wProductType == 0)
            {
                // Fail-closed to Server safe mode when OS product type cannot be positively identified
                info.wProductType = 3;
            }
        }
        catch
        {
            info.wProductType = 3;
        }
        return info;
    }
}
