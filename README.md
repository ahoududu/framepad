# FramePad

将闲置安卓平板（实机目标：Samsung Galaxy Tab A 10.1 2019 `SM-T510`，Android 11 / 3GB RAM / 32GB eMMC）改造为集 **NAS 电子相框 + 离线万年历/日程 + 多端状态看板（Win PC / Proxmox VE / OpenMediaVault）+ 米家智能家居中控（Home Assistant）** 于一体的原生桌面信息中心。

---

## 模块结构

- `android-app/`：Android 原生客户端（Kotlin `2.3.20` + Jetpack Compose + Material 3 + Coil + OkHttp + DataStore + ZXing）
- `pc-agent/`：Windows 硬件状态采集与下行控制端（.NET 8 + `LibreHardwareMonitorLib` 托盘应用、零依赖开发桥 `dev-ws-bridge.js` 及一键安装脚本 [install.ps1](pc-agent/install.ps1)，详见 [pc-agent/README.md](pc-agent/README.md)）
- `framepad-server/`：Linux 服务端一体化部署包（双 NAS SNMP 聚合探针 `:61208` + 照片/视频索引缩略图服务 `:61210` + 统一 Web 控制台 `:61211` + 一键脚本 [install.sh](framepad-server/install.sh)，详见 [framepad-server/README.md](framepad-server/README.md)）
- `server-probes/`：OMV `Glances`（`:61208`）Docker Compose 编排与 PVE `PVEAuditor` 只读 Token 创建指南
- `docs/`：[系统设计文档](docs/DESIGN.md)、[服务端与 WinPC 部署总览](docs/DEPLOY_SERVER_AND_PC.md)、[Android 编译打包与发布规范](docs/ANDROID_BUILD_AND_DEPLOY.md)
- `kindle/`：Kindle PW3 墨水屏信息屏相关文档与经验库

---

## 核心特性（v0.2.0）

1. **NAS 与本机多协议电子相框**：支持 WebDAV、Immich API、HTTP 目录/索引及平板本机相册；内置相册视频混播（扩展虚化衬底 + `mm:ss` 实时进度条 + 静音/有声切换）、★ 收藏与关键词/收藏过滤、图片预加载及单张屏蔽。
2. **双布局引擎与浮动微件**：支持**堆叠排布**（可调分栏比例、左右切换、组件排序/轮换）与**浮动排布**（全屏照片底图 + 四角半透明悬浮微件与中央停靠控制台）。
3. **多端运维看板与远程控制**：
   - **Win PC**：WebSocket `:19800` + UDP 发现 + USB `adb reverse` 有线直连，支持媒体播放控制、音量调节、一键静音、锁屏及 Wake-on-LAN 远程开机；
   - **Proxmox VE**：支持单集群多节点自动发现及多独立主机，展示节点运行时长、负载、存储池与 VM/LXC 状态筛选；
   - **存储 NAS（OMV / QNAP SNMPv3 & Glances）**：支持 [framepad-server](framepad-server/README.md) 聚合双 NAS SNMPv3 采集与管理页状态探测；
   - **Sparkline 趋势线与自定义告警阈值**：记录最近 30 次采样并在高负载/高温/高磁盘占用时自动告警变色。
4. **离线万年历、二十四节气与全周期日程**：内置农历、1900–2100 年二十四节气、传统节日倒计时、`.ics` 订阅及自定义日程（一次性/每周/每月/每年重复与在线编辑），支持内嵌周条与整月视图。
5. **HAOS / 米家联动与屏幕电源保护**：WebSocket `:8123` 实时开关、灯具亮度滑块与空调目标温度步进调节；可自定义分时段自动调光、人体传感器持续无人自动纯时钟待机及 `20%~80%` 智能插座防鼓包闭环。
6. **免手输网页配参 + QR 扫码 + 一键诊断 + 桌面模式**：内置 `:18080` 网页配参台与二维码，支持 JSON 导入导出、全链路节点连通性诊断及可选独立 Launcher 模式。

---

## 本地构建与调试

详见 [docs/ANDROID_BUILD_AND_DEPLOY.md](docs/ANDROID_BUILD_AND_DEPLOY.md)。

```powershell
cd android-app
.\gradlew.bat testDebugUnitTest --no-daemon --no-configuration-cache --max-workers=1
.\gradlew.bat lintDebug --no-daemon --no-configuration-cache --max-workers=1
.\gradlew.bat assembleDebug --no-daemon --no-configuration-cache --max-workers=1
.\gradlew.bat assembleRelease --no-daemon --no-configuration-cache --max-workers=1
```

---

## 版本记录

- **v0.2.0**（`versionCode = 2`）：新增堆叠/浮动双布局与可定制小组件轮换、`framepad-server` 双 NAS SNMPv3 与照片/视频缩略图一体化服务端、`pc-agent` 一键安装脚本、视频混播扩展虚化与实时进度条、相框收藏与过滤、二十四节气、每周/每月/每年日程重复与编辑、WOL 远程开机、Win PC 一键静音、HAOS 灯光亮度/空调温度调节、无人自动待机，以及 CI 16KB 对齐自动签名 APK；通过 Xiaomi Pad 7S Pro（Android 16/HyperOS）与 Samsung Galaxy Tab A（SM-T510）双端真机验收。
- **v0.1.0**（`versionCode = 1`）：完成 Phase 1~3 核心功能、专业运维视图、可配置告警阈值、多节点 PVE、网页扫码配参与真机（SM-T510）实测验收。
