using System.Runtime.InteropServices;
using System.Text.Json;
using FramePad.PcAgent.Models;
using FramePad.PcAgent.Network;
using FramePad.PcAgent.Sensors;
using FramePad.PcAgent.Services;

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
            Application.Run(new TrayAppContext(WsPort, safety, authToken, args));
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
    private static TrayAppContext? _instance;
    private readonly int _port;
    private readonly string[] _launchArgs;
    private readonly HardwareMetricsCollector _collector;
    private readonly WebSocketMetricsServer _wsServer;
    private readonly DiscoveryAndAdbService _discovery;
    private readonly NotifyIcon _trayIcon;
    private readonly Icon? _ownedTrayIcon;
    private readonly ToolStripMenuItem _statusItem;
    private readonly ToolStripMenuItem _modeItem;
    private readonly ToolStripMenuItem _checkUpdateItem;
    private readonly ToolStripMenuItem _autoCheckItem;
    private readonly ToolStripMenuItem _autoApplyItem;
    private readonly UpdaterSettings _updaterSettings;
    private readonly SynchronizationContext? _uiContext;
    private readonly CancellationTokenSource _cts = new();
    private bool _checkingUpdate;
    private bool _cleanedUp;
    private static readonly object _volumeLock = new();

    public TrayAppContext(int port, DriverSafetyDecision? safety = null, string? authToken = null, string[]? launchArgs = null)
    {
        _instance = this;
        _port = port;
        _launchArgs = launchArgs ?? [];
        _uiContext = SynchronizationContext.Current;
        _updaterSettings = PcAgentUpdater.LoadSettings();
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
        var versionItem = new ToolStripMenuItem($"版本: v{PcAgentUpdater.CurrentVersion}") { Enabled = false };
        _checkUpdateItem = new ToolStripMenuItem("检查更新", null, (_, _) => _ = CheckForUpdatesAsync(interactive: true));
        _autoCheckItem = new ToolStripMenuItem("启动与定时自动检查更新") { Checked = _updaterSettings.AutoCheck, CheckOnClick = true };
        _autoCheckItem.CheckedChanged += (_, _) =>
        {
            _updaterSettings.AutoCheck = _autoCheckItem.Checked;
            PcAgentUpdater.SaveSettings(_updaterSettings);
        };
        _autoApplyItem = new ToolStripMenuItem("发现新版本后自动安装并重启") { Checked = _updaterSettings.AutoApply, CheckOnClick = true };
        _autoApplyItem.CheckedChanged += (_, _) =>
        {
            _updaterSettings.AutoApply = _autoApplyItem.Checked;
            PcAgentUpdater.SaveSettings(_updaterSettings);
        };
        var setMirrorItem = new ToolStripMenuItem("设置更新镜像服务器...", null, (_, _) => PromptServerMirrorUrl());

        var menu = new ContextMenuStrip();
        menu.Items.Add(_statusItem);
        menu.Items.Add(_modeItem);
        menu.Items.Add(versionItem);
        menu.Items.Add(new ToolStripSeparator());
        menu.Items.Add(_checkUpdateItem);
        menu.Items.Add(setMirrorItem);
        menu.Items.Add(_autoCheckItem);
        menu.Items.Add(_autoApplyItem);
        menu.Items.Add(new ToolStripSeparator());
        menu.Items.Add("退出", null, (_, _) => ExitApp());

        _ownedTrayIcon = LoadAppTrayIcon();
        _trayIcon = new NotifyIcon
        {
            Icon = _ownedTrayIcon ?? SystemIcons.Application,
            Text = $"FramePad PC Agent v{PcAgentUpdater.CurrentVersion} (:{port})",
            ContextMenuStrip = menu,
            Visible = true
        };

        Application.ApplicationExit += (_, _) => CleanupResources();
        Microsoft.Win32.SystemEvents.SessionEnding += (_, _) => CleanupResources();
        _discovery.Start();
        _ = BroadcastMetricsLoopAsync(_cts.Token);
        _ = AutoUpdateLoopAsync(_cts.Token);
    }

    private void RunOnUi(Action action)
    {
        if (_uiContext != null) _uiContext.Post(_ => action(), null);
        else action();
    }

    private async Task AutoUpdateLoopAsync(CancellationToken ct)
    {
        try
        {
            await Task.Delay(TimeSpan.FromSeconds(30), ct);
            while (!ct.IsCancellationRequested)
            {
                if (_updaterSettings.AutoCheck)
                {
                    await CheckForUpdatesAsync(interactive: false, ct);
                }
                await Task.Delay(TimeSpan.FromHours(Math.Clamp(_updaterSettings.CheckIntervalHours, 1, 168)), ct);
            }
        }
        catch (OperationCanceledException) { }
    }

    private void PromptServerMirrorUrl()
    {
        using var form = new Form
        {
            Text = "设置更新镜像服务器",
            Width = 440,
            Height = 165,
            FormBorderStyle = FormBorderStyle.FixedDialog,
            StartPosition = FormStartPosition.CenterScreen,
            MaximizeBox = false,
            MinimizeBox = false,
        };
        var lbl = new Label { Left = 14, Top = 14, Width = 396, Text = "局域网镜像基址（如 http://10.1.1.31:61209，留空仅使用 GitHub）：" };
        var box = new TextBox { Left = 14, Top = 40, Width = 396, Text = _updaterSettings.ServerMirrorUrl };
        var ok = new Button { Text = "保存", Left = 240, Top = 78, Width = 80, DialogResult = DialogResult.OK };
        var cancel = new Button { Text = "取消", Left = 330, Top = 78, Width = 80, DialogResult = DialogResult.Cancel };
        form.Controls.AddRange([lbl, box, ok, cancel]);
        form.AcceptButton = ok;
        form.CancelButton = cancel;
        if (form.ShowDialog() == DialogResult.OK)
        {
            _updaterSettings.ServerMirrorUrl = box.Text.Trim();
            PcAgentUpdater.SaveSettings(_updaterSettings);
            _trayIcon.ShowBalloonTip(2500, "FramePad PC Agent",
                string.IsNullOrEmpty(_updaterSettings.ServerMirrorUrl) ? "已清空镜像地址，仅使用 GitHub" : $"镜像已设为：{_updaterSettings.ServerMirrorUrl}",
                ToolTipIcon.Info);
        }
    }

    private async Task CheckForUpdatesAsync(bool interactive, CancellationToken ct = default, bool forceApply = false)
    {
        if (_checkingUpdate) return;
        _checkingUpdate = true;
        RunOnUi(() => { _checkUpdateItem.Enabled = false; _checkUpdateItem.Text = "正在检查更新..."; });
        try
        {
            var rel = await PcAgentUpdater.CheckLatestReleaseAsync(ct);
            if (!rel.HasNewerVersion)
            {
                if (interactive)
                {
                    RunOnUi(() => _trayIcon.ShowBalloonTip(3000, "FramePad PC Agent", $"当前已是最新版本 (v{PcAgentUpdater.CurrentVersion})", ToolTipIcon.Info));
                }
                return;
            }

            if (!interactive && !forceApply && !_updaterSettings.AutoApply)
            {
                RunOnUi(() => _trayIcon.ShowBalloonTip(5000, "FramePad PC Agent 有新版本", $"发现新版本 {rel.TagName}（当前 v{PcAgentUpdater.CurrentVersion}），右键托盘点击「检查更新」即可升级。", ToolTipIcon.Info));
                return;
            }

            var shouldApply = forceApply || (_updaterSettings.AutoApply && !interactive);
            if (interactive)
            {
                var confirmed = false;
                var tcs = new TaskCompletionSource<bool>();
                RunOnUi(() =>
                {
                    var srcLabel = rel.Source == "server" ? "服务器镜像" : "GitHub";
                    var notes = string.IsNullOrWhiteSpace(rel.ReleaseNotes) ? "" : $"\n\n更新说明：\n{(rel.ReleaseNotes.Length > 400 ? rel.ReleaseNotes[..400] + "..." : rel.ReleaseNotes)}";
                    var dr = MessageBox.Show(
                        $"发现新版本 {rel.TagName}（当前 v{PcAgentUpdater.CurrentVersion}）。\n更新渠道：{srcLabel}（支持断点续传与双渠道互补）\n更新包：{rel.AssetName}\n将执行严格 SHA256 校验、自动备份并重启。{notes}\n\n是否立即更新？",
                        "FramePad PC Agent 更新",
                        MessageBoxButtons.YesNo,
                        MessageBoxIcon.Question);
                    tcs.TrySetResult(dr == DialogResult.Yes);
                });
                confirmed = await tcs.Task;
                shouldApply = confirmed;
            }

            if (!shouldApply) return;

            RunOnUi(() => _trayIcon.ShowBalloonTip(4000, "FramePad PC Agent", $"正在下载并校验 {rel.TagName}…", ToolTipIcon.Info));
            await PcAgentUpdater.DownloadVerifyAndLaunchUpdateAsync(rel, _launchArgs, ct);
            RunOnUi(ExitApp);
        }
        catch (Exception ex)
        {
            if (interactive)
            {
                RunOnUi(() => MessageBox.Show($"检查/更新失败：\n{ex.Message}", "FramePad PC Agent 更新", MessageBoxButtons.OK, MessageBoxIcon.Warning));
            }
        }
        finally
        {
            _checkingUpdate = false;
            RunOnUi(() => { _checkUpdateItem.Enabled = true; _checkUpdateItem.Text = "检查更新"; });
        }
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
            case "volume_up":
                TapVirtualKey(0xAF); // VK_VOLUME_UP
                break;
            case "volume_down":
                TapVirtualKey(0xAE); // VK_VOLUME_DOWN
                break;
            case "sleep_pc":
                SetSuspendState(false, false, false);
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
            case "update_now":
                if (_instance != null)
                {
                    _ = _instance.CheckForUpdatesAsync(interactive: false, forceApply: true);
                }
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

    [DllImport("powrprof.dll", SetLastError = true)]
    private static extern bool SetSuspendState(bool hibernate, bool forceCritical, bool disableWakeEvent);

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
