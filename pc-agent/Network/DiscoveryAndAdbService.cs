using System.Diagnostics;
using System.Net;
using System.Net.Sockets;
using System.Text;
using System.Text.Json;
using FramePad.PcAgent.Models;

namespace FramePad.PcAgent.Network;

public sealed class DiscoveryAndAdbService : IDisposable
{
    private readonly int _wsPort;
    private readonly string _adbPath;
    private CancellationTokenSource? _cts;

    public string LastAdbStatus { get; private set; } = "未检测";

    public DiscoveryAndAdbService(int wsPort, string? adbPath = null)
    {
        _wsPort = wsPort;
        _adbPath = adbPath ?? ResolveAdbPath();
    }

    public void Start()
    {
        _cts = new CancellationTokenSource();
        _ = BroadcastLoopAsync(_cts.Token);
        _ = AdbReverseLoopAsync(_cts.Token);
    }

    private async Task BroadcastLoopAsync(CancellationToken ct)
    {
        using var udp = new UdpClient { EnableBroadcast = true };
        var endpoint = new IPEndPoint(IPAddress.Broadcast, _wsPort);
        var json = JsonSerializer.Serialize(new UdpDiscoveryAnnouncement("framepad-pc", _wsPort, Environment.MachineName));
        var bytes = Encoding.UTF8.GetBytes(json);

        while (!ct.IsCancellationRequested)
        {
            try
            {
                await udp.SendAsync(bytes, bytes.Length, endpoint);
            }
            catch
            {
                // Ignore transient network errors
            }
            await Task.Delay(5000, ct);
        }
    }

    private async Task AdbReverseLoopAsync(CancellationToken ct)
    {
        while (!ct.IsCancellationRequested)
        {
            var adbExe = ResolveExistingExecutable(_adbPath);
            if (adbExe is null)
            {
                LastAdbStatus = "未安装 ADB（仅走局域网 Wi-Fi）";
                await Task.Delay(60_000, ct);
                continue;
            }

            try
            {
                var (exitDev, devicesOut) = await RunProcessAsync(adbExe, "devices", ct);
                var onlineSerials = exitDev == 0 ? devicesOut
                    .Split('\n', StringSplitOptions.RemoveEmptyEntries)
                    .Select(l => l.Trim().Split('\t'))
                    .Where(parts => parts.Length == 2 && parts[1].Equals("device", StringComparison.OrdinalIgnoreCase))
                    .Select(parts => parts[0])
                    .ToList() : new List<string>();

                if (onlineSerials.Count == 0)
                {
                    LastAdbStatus = "未检测到在线 ADB 设备";
                }
                else
                {
                    var revOk = 0;
                    foreach (var serial in onlineSerials)
                    {
                        var (rc, _) = await RunProcessAsync(adbExe, $"-s {serial} reverse tcp:{_wsPort} tcp:{_wsPort}", ct);
                        if (rc == 0) revOk++;
                    }
                    LastAdbStatus = revOk > 0
                        ? $"已为 {revOk}/{onlineSerials.Count} 台设备保持 reverse:{_wsPort}"
                        : "ADB 设备在线但 reverse 通道创建失败";
                }
            }
            catch (Exception ex) when (ex is not OperationCanceledException)
            {
                LastAdbStatus = $"ADB 守护异常: {ex.Message}";
            }

            await Task.Delay(5000, ct);
        }
    }

    private static async Task<(int exitCode, string stdout)> RunProcessAsync(string fileName, string args, CancellationToken ct)
    {
        var psi = new ProcessStartInfo
        {
            FileName = fileName,
            Arguments = args,
            CreateNoWindow = true,
            UseShellExecute = false,
            RedirectStandardOutput = true,
            RedirectStandardError = true
        };
        using var proc = Process.Start(psi);
        if (proc is null) return (-1, string.Empty);
        using var cmdCts = CancellationTokenSource.CreateLinkedTokenSource(ct);
        cmdCts.CancelAfter(TimeSpan.FromSeconds(10));
        try
        {
            var outTask = proc.StandardOutput.ReadToEndAsync(cmdCts.Token);
            var errTask = proc.StandardError.ReadToEndAsync(cmdCts.Token);
            await proc.WaitForExitAsync(cmdCts.Token);
            var output = await outTask;
            _ = await errTask;
            return (proc.ExitCode, output);
        }
        catch
        {
            try { proc.Kill(entireProcessTree: true); } catch { }
            return (-1, string.Empty);
        }
    }

    private static string ResolveAdbPath()
    {
        var localSdk = Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
            "Android", "Sdk", "platform-tools", "adb.exe");
        if (File.Exists(localSdk)) return localSdk;
        var envSdk = Environment.GetEnvironmentVariable("ANDROID_HOME") ?? Environment.GetEnvironmentVariable("ANDROID_SDK_ROOT");
        if (!string.IsNullOrWhiteSpace(envSdk))
        {
            var p = Path.Combine(envSdk.Trim(), "platform-tools", "adb.exe");
            if (File.Exists(p)) return p;
        }
        const string devSdk = @"D:\soft\AndroidSdk\platform-tools\adb.exe";
        return File.Exists(devSdk) ? devSdk : "adb";
    }

    private static string? ResolveExistingExecutable(string exeNameOrPath)
    {
        if (string.IsNullOrWhiteSpace(exeNameOrPath)) return null;
        if (Path.IsPathRooted(exeNameOrPath))
        {
            return File.Exists(exeNameOrPath) ? exeNameOrPath : null;
        }
        var names = exeNameOrPath.EndsWith(".exe", StringComparison.OrdinalIgnoreCase)
            ? new[] { exeNameOrPath }
            : new[] { exeNameOrPath, exeNameOrPath + ".exe" };
        var pathEnv = Environment.GetEnvironmentVariable("PATH") ?? string.Empty;
        foreach (var dir in pathEnv.Split(Path.PathSeparator, StringSplitOptions.RemoveEmptyEntries))
        {
            var trimmed = dir.Trim().Trim('"');
            if (trimmed.Length == 0) continue;
            foreach (var n in names)
            {
                var full = Path.Combine(trimmed, n);
                if (File.Exists(full)) return full;
            }
        }
        return null;
    }

    public void Dispose()
    {
        _cts?.Cancel();
        _cts?.Dispose();
    }
}
