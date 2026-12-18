# FramePad Windows PC Agent (`pc-agent`)

用于在 Windows PC 上采集硬件指标并通过 WebSocket `:19800` 实时推送给 FramePad 平板端，同时接收远程媒体控制（播放/暂停、上一首/下一首、静音/音量调节）与锁屏指令。

---

## 目录结构

```text
pc-agent/
├── FramePad.PcAgent.csproj           # .NET 8 WinForms 托盘项目（依赖 LibreHardwareMonitorLib 0.9.4）
├── Program.cs                        # 托盘入口、1.5s 指标广播、下行媒体/锁屏控制、--probe-once 自检
├── Models/
│   └── PcMetricsPayload.cs           # 上报 JSON 数据结构与下行指令模型
├── Sensors/
│   └── HardwareMetricsCollector.cs   # CPU/GPU/内存/网速采集器
├── Network/
│   ├── WebSocketMetricsServer.cs     # 纯 TCP RFC 6455 WebSocket 服务端（:19800，免 netsh URLACL）
│   └── DiscoveryAndAdbService.cs     # UDP :19800 广播发现 + adb reverse 自动保活
├── Assets/
│   └── framepad.ico                  # 应用、安装向导与系统托盘图标
├── installer/
│   ├── FramePad-PcAgent.iss          # Inno Setup Windows 安装向导脚本
│   └── build-installer.ps1           # 一键编译单体 EXE 并打包 Setup 安装程序
├── dev-ws-bridge.js                  # 零依赖 Node.js 轻量桥（仅基础指标与控制）
├── install.ps1                       # 命令行安装 / 升级脚本（可选，需管理员权限）
├── uninstall.ps1                     # 命令行卸载脚本（支持 -Purge）
└── README.md                         # 本文档
```

---

## 两种模式对比

| 模式 | 运行/编译依赖 | 采集与控制能力 |
| --- | --- | --- |
| **DotNet 完整版**（推荐） | 目标机需 `.NET 8 Desktop Runtime (x64)`（未装时安装脚本会提示并引导下载，安装后方可继续）；编译需 `.NET 8 SDK` | CPU 占用/温度/功耗、GPU 占用/温度/显存、内存、上下行网速、媒体/音量/锁屏控制、UDP 自动发现、USB `adb reverse` 自动保活 |
| **NodeBridge 轻量版** | 需安装 `Node.js` | CPU 占用、内存、媒体/音量/锁屏控制、UDP 自动发现（无温度/功耗/GPU/网速/`adb reverse`） |

---

## 标准安装向导（推荐）

直接运行打包生成的 **`dist\win-x64\FramePad-PcAgent-Setup.exe`**（双击即可，无需打开 PowerShell）：

1. **`.NET 8` 运行库校验与引导下载**：若目标电脑未安装 `.NET 8 Desktop Runtime (x64)`，安装向导会弹窗提示，支持**直接在线下载并安装微软官方运行库**或打开下载页；**安装校验通过后才会继续安装**。
2. **自动配置运行环境**：安装到 `C:\Program Files\FramePad.PcAgent\`，按勾选项放行防火墙 `TCP/UDP 19800` 端口、注册高权限开机自启计划任务 `FramePadPcAgent`，并在完成后立即启动托盘服务。
3. **标准系统卸载**：可在 Windows **「设置 → 应用 → 已安装的应用」** 或开始菜单中一键卸载，自动清理计划任务、防火墙规则与安装目录。

### 从源码打包生成安装程序

```powershell
cd e:\IdeaProjects\other-project\framepad\pc-agent
.\installer\build-installer.ps1
# 产物输出至: pc-agent\dist\win-x64\FramePad-PcAgent-Setup.exe
```

---

## 命令行安装部署（可选）

### 1. 环境准备（仅首次源码编译完整版需要）

如果目标电脑需要**从源码编译完整版**且尚未安装 `.NET 8 SDK`，可先在 PowerShell 执行：

```powershell
winget install --id Microsoft.DotNet.SDK.8 --exact --accept-package-agreements --accept-source-agreements
```

> 若在另一台电脑已经编好 `FramePad.PcAgent.exe`（默认轻量单文件，约 3.5 MB），可直接把单文件拷到目标机用 `-SourceExe` 安装，目标机无需安装 `.NET 8 SDK`；若未安装 `.NET 8 Desktop Runtime (x64)`，`install.ps1` 会提示并引导通过 `winget` 或微软官方安装包下载，确认安装完成后再继续部署。

### 2. 执行一键安装（管理员 PowerShell）

右键「以管理员身份运行」PowerShell：

```powershell
cd e:\IdeaProjects\other-project\framepad\pc-agent
Set-ExecutionPolicy -Scope Process Bypass

# 默认（Auto）：有 .NET 8 SDK 或预编译 EXE 时部署完整版；否则自动回退到 NodeBridge
.\install.ps1
```

### 3. 常用安装与卸载参数

```powershell
# 强制使用完整版并从源码编译发布（默认轻量依赖型单文件，需 .NET 8 Desktop Runtime）
.\install.ps1 -Mode DotNet

# 若需目标机完全零依赖的离线自包含单文件（约 157MB，可显式开启）
.\install.ps1 -Mode DotNet -SelfContained:$true

# 未安装 .NET 8 Desktop Runtime 时自动尝试下载安装后再继续部署
.\install.ps1 -Mode DotNet -AutoInstallRuntime

# 直接使用已编译好的单文件 EXE 部署（跳过编译，目标机无需 SDK）
.\install.ps1 -Mode DotNet -SourceExe "E:\path\to\FramePad.PcAgent.exe"

# 强制使用 Node.js 轻量桥（通过 wscript.exe 后台无黑框运行）
.\install.ps1 -Mode NodeBridge

# 自定义安装目录或跳过防火墙配置
.\install.ps1 -InstallDir "D:\Tools\FramePad.PcAgent" -SkipFirewall

# 卸载（保留安装目录；加 -Purge 同时删除目录）
.\uninstall.ps1
.\uninstall.ps1 -Purge
```

`install.ps1` 会自动完成以下动作：
1. 停止旧版 `FramePadPcAgent` 任务、残留 `FramePad.PcAgent.exe` 或 `dev-ws-bridge.js` 进程；
2. 安装文件到 `C:\Program Files\FramePad.PcAgent\`（升级可重复运行）；
3. 放行 Windows 防火墙规则 `FramePad PC Agent TCP 19800`（WebSocket）与 `FramePad PC Agent UDP 19800`（局域网发现）；
4. 注册名为 `FramePadPcAgent` 的计划任务（当前用户登录时以 `Highest` 最高权限静默自启，确保 `LibreHardwareMonitorLib` 可读取传感器温度）；
5. 立即启动任务并轮询校验本机 `:19800` 端口监听状态。

---

## 部署后验收

```powershell
# 1. 查看计划任务与高权限状态
$t = Get-ScheduledTask -TaskName "FramePadPcAgent"
"$($t.TaskName) | State=$($t.State) | RunLevel=$($t.Principal.RunLevel)"

# 2. 查看端口 19800 监听与进程
Get-NetTCPConnection -LocalPort 19800 -State Listen
Get-Process -Name "FramePad.PcAgent" -ErrorAction SilentlyContinue

# 3. 命令行单次硬件采集自检（需在完整版源码目录有 SDK 时，或直接对 EXE 传入）
dotnet run -- --probe-once
# 纯用户态安全模式自检（不加载 WinRing0/D3DKMT 驱动）
dotnet run -- --probe-once --safe-mode

# 4. 手动重跑或停止计划任务
Stop-ScheduledTask -TaskName "FramePadPcAgent"
Start-ScheduledTask -TaskName "FramePadPcAgent"
```

---

## 平板端接入说明

- **Wi-Fi 局域网**：开启平板「自动发现 PC」即可自动接收每 5 秒一次的 UDP `19800` 广播；也可在设置页手动填写 WinPC 局域网 IP + 端口 `19800`。
- **USB 有线直连兜底**：数据线连接电脑与平板并开启 USB 调试后，`FramePad.PcAgent` 每 5 秒检测 `adb devices` 并自动执行 `adb -s <serial> reverse tcp:19800 tcp:19800`，平板端 `Win PC IP` 填 `127.0.0.1` 即可直连。
  - `adb` 查找顺序（见 [DiscoveryAndAdbService.cs](Network/DiscoveryAndAdbService.cs)）：优先 `D:\soft\AndroidSdk\platform-tools\adb.exe`，不存在时回退到系统 `PATH` 中的 `adb`。

---

## 常见问题与排坑

### 1. CPU 温度 / 功耗一直显示为 `0`（安全软件拦截驱动）

- **原因**：`LibreHardwareMonitorLib 0.9.4` 会动态解压加载内核驱动 `WinRing0x64.sys`（以及可选的 `inpoutx64.sys`）读取 CPU MSR/温度传感器。如果电脑开启了 **火绒「漏洞驱动拦截」** 等安全防护，驱动会被阻止加载，从而表现为 GPU/内存/网速正常、但 CPU 温度与功耗为 `0`。
- **解决（不要用路径通配符，火绒不支持）**：
  1. 打开安全软件 **系统防护 → 漏洞驱动拦截 → 例外驱动 → 添加**；
  2. 将「规则类型」切换为 **`SHA1`**，添加以下哈希（第一条为核心驱动，必加；第二条可选）：
     - `WinRing0x64.sys`：`d25340ae8e92a6d29f599fef426a2bc1b5217299`
     - `inpoutx64.sys`：`da8247de9846432bd58e24b8c8e062b451efa53f`
  3. 保存后重启计划任务即可恢复真实 CPU 温度与功耗：
     ```powershell
     Stop-ScheduledTask -TaskName "FramePadPcAgent"; Start-ScheduledTask -TaskName "FramePadPcAgent"
     ```

### 2. 编译时报错 `NU1100: 无法解析 LibreHardwareMonitorLib`

- **原因**：本机 `%APPDATA%\NuGet\NuGet.Config` 的 `<packageSources>` 为空。
- **解决**：`install.ps1` 已内置自动检测与 `--source https://api.nuget.org/v3/index.json` 回退；若手动执行 `dotnet publish`，显式加上 `--source https://api.nuget.org/v3/index.json` 即可。

### 3. 安装脚本报需要管理员权限

- 注册 `Highest` 最高权限计划任务和配置 `New-NetFirewallRule` 必须使用管理员 PowerShell。
- 若目标机不便提权，可直接使用临时开发桥：`node dev-ws-bridge.js`（仅基础 CPU/内存/媒体控制，不含温度/功耗/GPU/网速/`adb reverse`）。

### 4. Windows Server 2025 / 虚拟机启动蓝屏（`VIDEO_DXGKRNL_FATAL_ERROR 0x113` 或 `WinRing0`）

- **原因**：`LibreHardwareMonitorLib` 的 `IsGpuEnabled` / `IsCpuEnabled` 会通过 `D3DKMT` 轮询图形内核与加载 `WinRing0x64.sys`，部分 Windows Server 2025 或虚拟化环境会在开机/登录初始化期间触发 `0x113` 蓝屏。
- **自动防护**：`FramePad.PcAgent` 启动时（见 [DriverSafetyGuard.cs](Sensors/DriverSafetyGuard.cs)）会自动识别 **Windows Server（`ProductType != 1`）**、**常见虚拟机**以及**上次异常重启留存锁 (`lhm_driver.lock`)**，自动切换到 **纯用户态安全模式**（仅用 `GetSystemTimes` / `GlobalMemoryStatusEx` / 注册表 / 网卡统计，零驱动、不触碰 `dxgkrnl`），而 **Win11 桌面物理机仍保留完整温度与功耗采集**。
- **升级/卸载清理**：新版 `install.ps1` 与 `uninstall.ps1` 会自动停止并删除旧版遗留的 `WinRing0_1_2_0` / `LibreHardwareMonitor` 驱动服务，Windows Server 上还会默认给计划任务附加 `--safe-mode`。如在桌面环境也想强制使用无驱动模式，安装时可加 `-SafeMode`。
