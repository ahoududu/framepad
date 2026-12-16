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
        if (args.Contains("--probe-once", StringComparer.OrdinalIgnoreCase))
        {
            using var collector = new HardwareMetricsCollector();
            var payload = collector.Collect();
            Console.WriteLine(JsonSerializer.Serialize(payload, new JsonSerializerOptions { WriteIndented = true }));
            return;
        }

        ApplicationConfiguration.Initialize();
        Application.Run(new TrayAppContext(WsPort));
    }
}

internal sealed class TrayAppContext : ApplicationContext
{
    private readonly HardwareMetricsCollector _collector = new();
    private readonly WebSocketMetricsServer _wsServer;
    private readonly DiscoveryAndAdbService _discovery;
    private readonly NotifyIcon _trayIcon;
    private readonly ToolStripMenuItem _statusItem;
    private readonly CancellationTokenSource _cts = new();

    public TrayAppContext(int port)
    {
        _wsServer = new WebSocketMetricsServer(port, HandleClientCommandAsync);
        _discovery = new DiscoveryAndAdbService(port);

        _statusItem = new ToolStripMenuItem("FramePad PC Agent 启动中...") { Enabled = false };
        var menu = new ContextMenuStrip();
        menu.Items.Add(_statusItem);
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
                keybd_event(0xB3, 0, 0, UIntPtr.Zero); // VK_MEDIA_PLAY_PAUSE
                keybd_event(0xB3, 0, 2, UIntPtr.Zero);
                break;
            case "lock_screen":
                LockWorkStation();
                break;
        }
        return Task.CompletedTask;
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
