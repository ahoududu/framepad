using System.Runtime.InteropServices;
using System.Text.Json;
using FramePad.PcAgent.Models;
using FramePad.PcAgent.Network;
using FramePad.PcAgent.Sensors;

namespace FramePad.PcAgent;

internal static class Program
{
    private const int WsPort = 19800;
    private static Mutex? _singleInstanceMutex;

    [STAThread]
    private static void Main(string[] args)
    {
        var safety = DriverSafetyGuard.Evaluate(args);
        if (args.Contains("--probe-once", StringComparer.OrdinalIgnoreCase))
        {
            // Never load/clear the daemon's global lhm_driver.lock during diagnostic --probe-once unless forced
            var probeSafety = args.Any(a => a.Equals("--force-driver", StringComparison.OrdinalIgnoreCase))
                ? safety
                : new DriverSafetyDecision(false, safety.ModeLabel, safety.Reason);
            using var collector = new HardwareMetricsCollector(probeSafety);
            Console.Error.WriteLine($"[FramePad.PcAgent] {collector.SafetyDecision.ModeLabel}: {collector.SafetyDecision.Reason}");
            var payload = collector.Collect();
            Console.WriteLine(JsonSerializer.Serialize(payload, new JsonSerializerOptions { WriteIndented = true }));
            return;
        }

        _singleInstanceMutex = new Mutex(initiallyOwned: true, @"Global\FramePad.PcAgent.Singleton", out var createdNew);
        if (!createdNew)
        {
            _singleInstanceMutex.Dispose();
            return;
        }

        var authToken = ResolveAgentToken(args);
        ApplicationConfiguration.Initialize();
        try
        {
            Application.Run(new TrayAppContext(WsPort, safety, authToken));
        }
        finally
        {
            try { _singleInstanceMutex?.ReleaseMutex(); } catch { }
            _singleInstanceMutex?.Dispose();
        }
    }

    private static string? ResolveAgentToken(string[] args)
    {
        for (var i = 0; i < args.Length; i++)
        {
            if (args[i].Equals("--token", StringComparison.OrdinalIgnoreCase))
            {
                if (i + 1 >= args.Length || args[i + 1].StartsWith("--", StringComparison.Ordinal))
                {
                    throw new ArgumentException("参数 --token 缺少口令值");
                }
                return args[i + 1].Trim();
            }
            if (args[i].StartsWith("--token=", StringComparison.OrdinalIgnoreCase))
            {
                var tok = args[i]["--token=".Length..].Trim();
                if (string.IsNullOrEmpty(tok)) throw new ArgumentException("参数 --token= 不能为空");
                return tok;
            }
        }
        return Environment.GetEnvironmentVariable("FRAMEPAD_PC_TOKEN")?.Trim();
    }
}

internal sealed class TrayAppContext : ApplicationContext
{
    private readonly int _port;
    private readonly HardwareMetricsCollector _collector;
    private readonly WebSocketMetricsServer _wsServer;
    private readonly DiscoveryAndAdbService _discovery;
    private readonly NotifyIcon _trayIcon;
    private readonly Icon? _ownedTrayIcon;
    private readonly ToolStripMenuItem _statusItem;
    private readonly ToolStripMenuItem _modeItem;
    private readonly CancellationTokenSource _cts = new();
    private bool _cleanedUp;
    private static readonly object _volumeLock = new();

    public TrayAppContext(int port, DriverSafetyDecision? safety = null, string? authToken = null)
    {
        _port = port;
        _wsServer = new WebSocketMetricsServer(port, HandleClientCommandAsync, authToken);
        _wsServer.Start(); // Bind port BEFORE touching hardware drivers so port conflicts never strand lhm_driver.lock

        try
        {
            _collector = new HardwareMetricsCollector(safety);
            _discovery = new DiscoveryAndAdbService(port);
        }
        catch
        {
            _wsServer.Dispose();
            throw;
        }

        _statusItem = new ToolStripMenuItem("FramePad PC Agent 启动中...") { Enabled = false };
        _modeItem = new ToolStripMenuItem($"模式: {_collector.SafetyDecision.ModeLabel} ({_collector.SafetyDecision.Reason})") { Enabled = false };
        var menu = new ContextMenuStrip();
        menu.Items.Add(_statusItem);
        menu.Items.Add(_modeItem);
        menu.Items.Add(new ToolStripSeparator());
        menu.Items.Add("退出", null, (_, _) => ExitApp());

        _ownedTrayIcon = LoadAppTrayIcon();
        _trayIcon = new NotifyIcon
        {
            Icon = _ownedTrayIcon ?? SystemIcons.Application,
            Text = $"FramePad PC Agent (:{port})",
            ContextMenuStrip = menu,
            Visible = true
        };

        Application.ApplicationExit += (_, _) => CleanupResources();
        Microsoft.Win32.SystemEvents.SessionEnding += (_, _) => CleanupResources();
        _discovery.Start();
        _ = BroadcastMetricsLoopAsync(_cts.Token);
    }

    private async Task BroadcastMetricsLoopAsync(CancellationToken ct)
    {
        while (!ct.IsCancellationRequested)
        {
            try
            {
                var metrics = await Task.Run(() => _collector.Collect(), ct);
                var json = JsonSerializer.Serialize(metrics);
                await _wsServer.BroadcastJsonAsync(json, ct);
                _statusItem.Text = $"端口 :{_port} | 连接 {_wsServer.ClientCount} | {_discovery.LastAdbStatus}";
                await Task.Delay(1500, ct);
            }
            catch (OperationCanceledException)
            {
                break;
            }
            catch
            {
                try { await Task.Delay(1500, ct); } catch (OperationCanceledException) { break; }
            }
        }
    }

    private static Task HandleClientCommandAsync(ClientCommand cmd)
    {
        switch (cmd.Cmd)
        {
            case "media_play_pause":
                TapVirtualKey(0xB3); // VK_MEDIA_PLAY_PAUSE
                break;
            case "media_next":
                TapVirtualKey(0xB0); // VK_MEDIA_NEXT_TRACK
                break;
            case "media_prev":
                TapVirtualKey(0xB1); // VK_MEDIA_PREV_TRACK
                break;
            case "volume_mute":
                TapVirtualKey(0xAD); // VK_VOLUME_MUTE
                break;
            case "volume_set":
                if (cmd.Value is int target && target is >= 0 and <= 100)
                {
                    SetMasterVolumeApprox(target);
                }
                break;
            case "lock_screen":
                LockWorkStation();
                break;
        }
        return Task.CompletedTask;
    }

    private static void TapVirtualKey(byte vk)
    {
        keybd_event(vk, 0, 0, UIntPtr.Zero);
        keybd_event(vk, 0, 2, UIntPtr.Zero);
    }

    private static void SetMasterVolumeApprox(int targetPercent)
    {
        lock (_volumeLock)
        {
            // Step down 50 times (0..100 in increments of 2) then step up to targetPercent
            for (var i = 0; i < 50; i++) TapVirtualKey(0xAE); // VK_VOLUME_DOWN
            var steps = (targetPercent + 1) / 2;
            for (var i = 0; i < steps; i++) TapVirtualKey(0xAF); // VK_VOLUME_UP
        }
    }

    [DllImport("user32.dll")]
    private static extern void keybd_event(byte bVk, byte bScan, uint dwFlags, UIntPtr dwExtraInfo);

    [DllImport("user32.dll")]
    private static extern bool LockWorkStation();

    private static Icon? LoadAppTrayIcon()
    {
        try
        {
            using var stream = typeof(Program).Assembly.GetManifestResourceStream("FramePad.PcAgent.Assets.framepad.ico");
            if (stream != null)
            {
                return new Icon(stream, SystemInformation.SmallIconSize);
            }
        }
        catch
        {
            // Fallback to EXE associated icon
        }

        try
        {
            var exePath = Environment.ProcessPath;
            if (!string.IsNullOrEmpty(exePath) && File.Exists(exePath))
            {
                return Icon.ExtractAssociatedIcon(exePath);
            }
        }
        catch
        {
            // Fallback to SystemIcons.Application
        }
        return null;
    }

    private void CleanupResources()
    {
        if (_cleanedUp) return;
        _cleanedUp = true;
        try { _cts.Cancel(); } catch { }
        try { _trayIcon.Visible = false; } catch { }
        try { _wsServer.Dispose(); } catch { }
        try { _discovery.Dispose(); } catch { }
        try { _collector.Dispose(); } catch { }
        try { _trayIcon.Dispose(); } catch { }
        try { _ownedTrayIcon?.Dispose(); } catch { }
    }

    protected override void Dispose(bool disposing)
    {
        if (disposing) CleanupResources();
        base.Dispose(disposing);
    }

    private void ExitApp()
    {
        CleanupResources();
        ExitThread();
    }
}
