# FramePad 服务端与 WinPC 端部署总览

FramePad 平板客户端（`android-app/`）之外，配套提供两个常驻服务端组件：

1. **Linux 服务端一体化包（[framepad-server/](../framepad-server/README.md)）**：部署在局域网 Linux/PVE LXC 主机（如 `/opt/framepad-server`），为平板提供 **双 NAS SNMP 聚合探针**、**照片/视频随机索引与缩略图缓存** 以及 **Web 可视化控制台**。
2. **Windows PC 采集端（[pc-agent/](../pc-agent/README.md)）**：部署在需要监控与远程控制的 Windows 电脑上，提供实时硬件遥测（CPU/GPU/内存/网速）与媒体/锁屏下行控制。

---

## 端口与地址速查

| 组件 | 默认端口 | 协议 | 用途 | 平板端对应设置项 |
| --- | --- | --- | --- | --- |
| `nas_snmp_bridge.py` | `61208` | HTTP (`Glances API v4`) | 聚合 OMV / 威联通 QTS / 通用 Linux SNMP 指标 | NAS 探针地址：`http://<LinuxIP>:61208` |
| Nginx 统一入口 | `61209`（或复用 `80/443`） | HTTP | 暴露 `/photos.txt`、`/thumb/`、`/media/`、`/video/`、`/admin/` | 相框照片源：`http://<LinuxIP>:61209/photos.txt` |
| `photo_server.py` | `61210`（仅 `127.0.0.1`） | HTTP | 内部照片/视频索引与缩略图生成（由 Nginx 反代） | — |
| `admin_server.py` | `61211`（仅 `127.0.0.1`） | HTTP | Web 控制台后端（由 Nginx 反代到 `/admin/` 或 `/framepad-admin/`） | — |
| `glances.service`（可选） | `61212` | HTTP (`Glances API v4`) | 查看 Linux 宿主机自身 CPU/内存/磁盘指标 | — |
| `FramePad.PcAgent` | `19800` | WebSocket (TCP) + 发现广播 (UDP) | Windows PC 硬件遥测、媒体/锁屏控制、USB `adb reverse` | Win PC IP：`<PC_IP>`（有线用 `127.0.0.1`） |

---

## 一、Linux 服务端一键部署（`/opt/framepad-server`）

适用系统：Ubuntu / Debian / PVE LXC（需 `systemd` 与 `root` 权限）。

```bash
sudo cp -r framepad-server /opt/framepad-server
cd /opt/framepad-server
sudo bash install.sh --scan
```

- 安装完成后打开浏览器访问 `http://<LinuxIP>:61209/admin/`（或 `http://<LinuxIP>/framepad-admin/`），即可在网页里配置 NAS SNMP 节点、照片/视频根目录、缩略图缓存并实时调试接口与日志。
- 若之前存在分散在 `/etc/framepad`、`/var/cache/framepad-photos`、`/usr/local/bin/framepad-*.py` 的旧版部署，`install.sh` 会自动停服、迁入配置与缓存、清理旧文件并切换为 `/opt/framepad-server` 下的 `systemd` 服务。
- 详细参数与日常运维命令见 [framepad-server/README.md](../framepad-server/README.md)。

---

## 二、Windows PC 端一键部署（`pc-agent`）

适用系统：Windows 10 / 11 x64。

```powershell
# 1. 如需从源码编译完整版且未装 .NET 8 SDK，先安装一次 SDK：
winget install --id Microsoft.DotNet.SDK.8 --exact --accept-package-agreements --accept-source-agreements

# 2. 以管理员身份打开 PowerShell 执行一键安装：
cd e:\IdeaProjects\other-project\framepad\pc-agent
Set-ExecutionPolicy -Scope Process Bypass
.\install.ps1
```

- 脚本会自动构建发布到 `C:\Program Files\FramePad.PcAgent\`、放行防火墙 `TCP/UDP 19800`、注册高权限开机自启计划任务 `FramePadPcAgent`，并立即校验 `:19800` 端口。
- **若使用火绒等安全软件且 CPU 温度/功耗显示 `0`**：在「漏洞驱动拦截 → 例外驱动」中按 **SHA1** 放行 `WinRing0x64.sys`（`d25340ae8e92a6d29f599fef426a2bc1b5217299`）并重启 `FramePadPcAgent` 计划任务。
- 详细参数（如 `-Mode NodeBridge`、`-SourceExe`、`uninstall.ps1`、排坑指南）见 [pc-agent/README.md](../pc-agent/README.md)。
