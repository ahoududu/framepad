using System.Runtime.InteropServices;
using System.Text.Json;
using FramePad.PcAgent.Models;
using FramePad.PcAgent.Network;
using FramePad.PcAgent.Sensors;

namespace FramePad.PcAgent;

internal static class Program
{
    private const int WsPort = 19800;

    [STAThread]
    private static void Main(string[] args)
    {
        var safety = DriverSafetyGuard.Evaluate(args);
        if (args.Contains("--probe-once", StringComparer.OrdinalIgnoreCase))
        {
            using var collector = new HardwareMetricsCollector(safety);
            Console.Error.WriteLine($"[FramePad.PcAgent] {collector.SafetyDecision.ModeLabel}: {collector.SafetyDecision.Reason}");
            var payload = collector.Collect();
            Console.WriteLine(JsonSerializer.Serialize(payload, new JsonSerializerOptions { WriteIndented = true }));
            return;
        }

        var authToken = ResolveAgentToken(args);
        ApplicationConfiguration.Initialize();
        Application.Run(new TrayAppContext(WsPort, safety, authToken));
    }

    private static string? ResolveAgentToken(string[] args)
    {
        for (var i = 0; i < args.Length - 1; i++)
        {
            if (args[i].Equals("--token", StringComparison.OrdinalIgnoreCase))
                return args[i + 1];
        }
        return Environment.GetEnvironmentVariable("FRAMEPAD_PC_TOKEN");
    }
}

internal sealed class TrayAppContext : ApplicationContext
{
    private readonly HardwareMetricsCollector _collector;
    private readonly WebSocketMetricsServer _wsServer;
    private readonly DiscoveryAndAdbService _discovery;
    private readonly NotifyIcon _trayIcon;
    private readonly ToolStripMenuItem _statusItem;
    private readonly ToolStripMenuItem _modeItem;
    private readonly CancellationTokenSource _cts = new();

    public TrayAppContext(int port, DriverSafetyDecision? safety = null, string? authToken = null)
    {
        _collector = new HardwareMetricsCollector(safety);
        _wsServer = new WebSocketMetricsServer(port, HandleClientCommandAsync, authToken);
        _discovery = new DiscoveryAndAdbService(port);

        _statusItem = new ToolStripMenuItem("FramePad PC Agent 启动中...") { Enabled = false };
        _modeItem = new ToolStripMenuItem($"模式: {_collector.SafetyDecision.ModeLabel} ({_collector.SafetyDecision.Reason})") { Enabled = false };
        var menu = new ContextMenuStrip();
        menu.Items.Add(_statusItem);
        menu.Items.Add(_modeItem);
        menu.Items.Add(new ToolStripSeparator());
        menu.Items.Add("退出", null, (_, _) => ExitApp());

        _trayIcon = new NotifyIcon
        {
            Icon = SystemIcons.Application,
            Text = $"FramePad PC Agent (:{port})",
            ContextMenuStrip = menu,
            Visible = true
        };

        _wsServer.Start();
        _discovery.Start();
        _ = BroadcastMetricsLoopAsync(_cts.Token);
    }

    private async Task BroadcastMetricsLoopAsync(CancellationToken ct)
    {
        while (!ct.IsCancellationRequested)
        {
            try
            {
                var metrics = _collector.Collect();
                var json = JsonSerializer.Serialize(metrics);
                await _wsServer.BroadcastJsonAsync(json, ct);
                _statusItem.Text = $"端口 :19800 | 连接 {_wsServer.ClientCount} | {_discovery.LastAdbStatus}";
            }
            catch (OperationCanceledException)
            {
                break;
            }
            catch
            {
                // Keep tray loop resilient
            }
            await Task.Delay(1500, ct);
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
        // Step down 50 times (0..100 in increments of 2) then step up to targetPercent
        for (var i = 0; i < 50; i++) TapVirtualKey(0xAE); // VK_VOLUME_DOWN
        var steps = (targetPercent + 1) / 2;
        for (var i = 0; i < steps; i++) TapVirtualKey(0xAF); // VK_VOLUME_UP
    }

    [DllImport("user32.dll")]
    private static extern void keybd_event(byte bVk, byte bScan, uint dwFlags, UIntPtr dwExtraInfo);

    [DllImport("user32.dll")]
    private static extern bool LockWorkStation();

    private void ExitApp()
    {
        _cts.Cancel();
        _trayIcon.Visible = false;
        _wsServer.Dispose();
        _discovery.Dispose();
        _collector.Dispose();
        _trayIcon.Dispose();
        ExitThread();
    }
}
