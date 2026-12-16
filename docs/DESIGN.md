# FramePad 系统设计文档

> **项目定位**：将闲置安卓平板（Samsung Galaxy Tab A 10.1 2019）改造为集「NAS 电子相框 + 电子日历 + 多设备状态看板（Win PC / PVE / OMV）+ 米家智能家居中控（HAOS）」于一体的原生桌面信息中心。

---

## 1. 目标硬件与环境画像

### 1.1 平板端硬件规格（SM-T510 / SM-T515）
| 项目 | 规格参数 | 架构设计影响 |
| :--- | :--- | :--- |
| **屏幕** | 10.1" TFT LCD，1200×1920 (16:10) | **非 OLED，无烧屏风险**，适合 7×24 常亮固定 UI；横屏 1920×1200 适合左图右卡分栏 |
| **系统与芯片** | Android 9~11 (API 28~30)，Exynos 7904 | 支持 Kotlin + Jetpack Compose + Coil 现代原生开发 |
| **内存与存储** | 3GB RAM / 32GB eMMC | **防 OOM 核心约束**：大图必须按 `1920×1200` 下采样解码，限制内存/磁盘缓存 |
| **网络与接口** | 802.11ac 双频 Wi-Fi、BT 5.0、USB-C 2.0 | 主链路走 5GHz Wi-Fi；USB-C 支持 `adb reverse` 有线调试/直连兜底 |
| **传感器** | 加速度计、陀螺仪、指南针（**无光线传感器**） | 无法依赖系统自动亮度，必须内置**分时段亮度调度**及 **HAOS 传感器联动** |
| **电池** | 6150mAh 不可拆卸 | 长期插电易鼓包，需结合 **HAOS + 米家智能插座** 做 20%~80% 充放电闭环 |

### 1.2 周边基础设施
- **Windows PC**：日常主力桌面机（非常驻开机，支持按需连接与状态折叠）
- **PVE（独立物理机）**：虚拟化宿主机（7×24 运行，原生 `:8006` REST API）
- **OMV（独立物理机）**：NAS 兼照片存储中心（7×24 运行，具备完整物理温度与磁盘 SMART 传感器）
- **HAOS**：Home Assistant OS（已接入米家设备、环境传感器与智能插座）

---

## 2. 总体系统架构（去中心化混合直连）

各数据源相互独立，任何一个节点离线或休眠都不会影响平板其他功能正常运行。

```text
                        +---------------------------------------+
                        |       Android 原生 App (FramePad)      |
                        |  Kotlin + Jetpack Compose + Material3 |
                        +--+-------+---------+---------+-----+--+
                           |       |         |         |     |
        +------------------+       |         |         |     +--------------------+
        | WebSocket (1~2s)         | HTTP    | HTTP    | WebSocket (事件推送)       | WebDAV / SMB / Immich
        v                          v         v         v                          v
+---------------+          +-----------+ +-------+ +--------+              +-------------+
|  Win PC Agent |          | PVE 物理机 | | OMV   | |  HAOS  |              |  OMV 照片库  |
| (.NET 8 托盘)  |          | :8006 API | |探针容器| | :8123  |              |  (NAS 共享) |
| LibreHardware |          | (+可选温度)| |Glances| | 米家控制|              +-------------+
+---------------+          +-----------+ +-------+ +--------+
  Wi-Fi / USB adb                                      ^
                                                       | Webhook / CallService
                                               [米家智能插座(平板充电保护)]
                                               [人体/存在传感器(自动亮熄屏)]
```

### 数据源分工与刷新策略
| 模块 | 协议与接入方式 | 刷新频率 | 离线降级策略 |
| :--- | :--- | :--- | :--- |
| **NAS 照片** | WebDAV / SMB / Immich API | 启动索引 + 后台增量 | 使用本地 1GB 磁盘缓存继续轮播 |
| **Win PC** | WebSocket (`:19800`) + UDP 广播发现 | 1~2 秒实时推送 | 卡片自动收缩为单行灰色「PC 已离线」 |
| **PVE 物理机** | HTTPS REST API (`:8006`) + 只读 Token | 5~10 秒轮询 | 显示「连接超时」与最后更新时间戳 |
| **OMV 物理机** | Glances REST API (`:61208`) | 5~10 秒轮询 | 同上 |
| **HAOS / 米家** | WebSocket (`:8123/api/websocket`) | 毫秒级事件驱动 | 断线指数退避重连，控制按钮置灰 |
| **日历与农历** | 本地离线农历算法 + `.ics` / CalDAV | 每 30 分钟同步日程 | 完全离线可用 |

---

## 3. 拟建仓库目录结构

```text
framepad/
├── DESIGN.md                     # 系统总设计文档
├── docs/
│   └── ANDROID_BUILD_AND_DEPLOY.md # Android 编译、打包、CI 与部署规范
├── android-app/                  # 平板原生客户端 (Kotlin + Jetpack Compose)
│   ├── app/src/main/java/com/framepad/
│   │   ├── data/
│   │   │   ├── photo/            # WebDAV / SMB / Immich 统一 PhotoSource 实现
│   │   │   ├── pc/               # PC WebSocket 客户端 + UDP 发现
│   │   │   ├── pve/              # PVE REST API 客户端
│   │   │   ├── omv/              # OMV Glances API 客户端
│   │   │   ├── haos/             # HAOS WebSocket 客户端与米家实体映射
│   │   │   ├── calendar/         # 离线农历 + 节假日 + ICS 解析
│   │   │   └── settings/         # DataStore 配置管理 & 局域网扫码/Web配置导入
│   │   ├── service/              # 定时亮度、防假死、电量上报 HAOS 联动
│   │   └── ui/
│   │       ├── dashboard/        # 主看板分栏界面
│   │       ├── frame/            # 纯净相框模式
│   │       ├── controls/         # 米家快捷控制与详情弹窗
│   │       └── settings/         # 数据源配置页
├── pc-agent/                     # Windows 状态采集端 (C# / .NET 8)
│   ├── Sensors/                  # LibreHardwareMonitorLib 封装
│   ├── Network/                  # WebSocket Server + UDP 广播 + ADB Reverse 守护
│   └── Tray/                     # Windows 托盘图标、开机自启与配置 UI
└── server-probes/                # 服务端轻量配置
    ├── omv/docker-compose.yml    # OMV Glances 探针容器编排
    └── pve/README.md             # PVE 只读 API Token 创建与可选温度探针说明
```

---

## 4. 各模块详细设计

### 4.1 Android 原生 App (`android-app`)

#### 技术栈选型（对齐本地已验证工具链）
- **SDK 版本**：`minSdk = 28`（Android 9.0，兼容 SM-T510 出厂系统）、`compileSdk = 36`、`targetSdk = 36`
- **构建与语言**：Gradle `9.1.0` + AGP `9.0.1` + Kotlin `2.3.20`（JVM Target `17`）+ Version Catalog（`gradle/libs.versions.toml`）
- **UI**：Jetpack Compose + Material 3（Compose BOM `2026.03.01`，动态深色主题，适配桌面低光环境）
- **异步与持久化**：Kotlin Coroutines / `StateFlow` + `androidx.datastore:datastore-preferences` + `kotlinx.serialization`
- **图片加载**：**Coil 2/3**（自定义 `Fetcher` 对接 WebDAV/SMB，严格绑定显示尺寸下采样）
- **网络通信**：`OkHttp 4`（支持自签名证书白名单，用于 PVE `8006` 自签 HTTPS 与 WebSocket 长连接）

#### 3GB RAM 防 OOM 与相框体验细节
1. **严格下采样**：`ImageRequest.Builder` 强制 `.size(1920, 1200)` 与 `Scale.FIT`，避免按原图分辨率（如 4000×3000+）解压。
2. **内存与缓存配额**：
   - Coil `MemoryCache` 上限设为应用可用堆的 **15%~20%**（仅保留当前张与预加载的下一张）。
   - `DiskCache` 设为 **1GB**（位于外部私有目录），仅保留降采样后的预览图或原图流缓存，NAS 夜间休眠时也能本地轮播。
3. **竖图适配（16:10 横屏优化）**：
   - 遇到手机竖拍照片，底层铺一层同图低分辨率高斯模糊（或莫兰迪取色渐变）背景，避免左右大黑边突兀。
4. **EXIF 信息处理**：自动读取并修正旋转方向；在相框左下角优雅展示拍摄日期/年份（如「2023年秋 · 杭州」）。

#### 无光线传感器调光与防鼓包策略
- **分时段亮度调度器**：
  - `08:00 - 20:30`：亮度 `65%~75%`（日常桌面看板）
  - `20:30 - 23:30`：亮度 `20%~30%`（护眼模式，自动切换深色卡片底色）
  - `23:30 - 08:00`：释放 `FLAG_KEEP_SCREEN_ON` 允许系统息屏，或切换为极暗底色（亮度 `1%~5%`）纯时钟待机。
- **HAOS 人体/存在传感器联动（优先级高于定时）**：
  - 订阅指定 `binary_sensor.*_occupancy` 实体：无人超过设定时长（如 5 分钟）自动释放唤醒锁熄屏；检测到有人瞬间唤醒点亮。
- **电池保护联动**：
  - 注册系统 `ACTION_BATTERY_CHANGED` 广播，当电量 `<= 20%` 或 `>= 80%`（且状态与插座开关不匹配时），调用 HAOS `switch.turn_on` / `switch.turn_off` 控制专属米家智能插座。

#### 痛点优化：免手动输入长 Token
- 在平板软键盘上输入 PVE Token、HAOS Token、WebDAV 密码非常痛苦。
- **解决方案**：在平板设置页内置一个**临时本地配置 HTTP 页面**（或支持扫描 PC/电脑生成的配置二维码），直接在电脑浏览器里把所有 IP、账号、Token 一次性填好下发到平板 `DataStore`。

---

### 4.2 UI 布局规范（1920×1200 横屏）

#### 主视图：看板模式（Dashboard）
```text
+-----------------------------------+-----------------------+
|                                   |  17:56       12月10日  |
|                                   |  周四 · 农历冬月初二    |
|                                   |  室内 23.4°C  48% 💧   |
|                                   +-----------------------+
|                                   | [日历/日程]            |
|           NAS 电子相框             | • 19:30 健身           |
|          (约 62% 宽度)             | • 明日 项目评审         |
|                                   +-----------------------+
|       淡入淡出 · 竖图模糊衬底       | [Win PC] CPU 18% 52°C  |
|                                   | GPU 45°C  RAM 14/32G  |
|                                   +-----------------------+
|                                   | [PVE] 8/8 VM  CPU 12% |
| 2024-05-01 · 苏州                 | [OMV] 9.2/16T  盘 36°C|
+-----------------------------------+-----------------------+
| [米家快捷栏] 💡台灯(开)  ❄️空调(26°C)  🔌音箱  🌙睡眠场景     |
+-----------------------------------------------------------+
```
- **交互手势**：
  - 双击照片区域 → 切换为**全屏纯净相框模式**（隐藏右侧和底部栏，仅角落浮动半透明时间）。
  - 左右滑动照片 → 切换上一张/下一张；长按照片 → 暂停轮播或查看完整 EXIF。
  - 点击 PC / PVE / OMV 卡片 → 弹出详情浮层（查看单个 VM/LXC 列表、每块硬盘的温度与 SMART 状态）。

---

### 4.3 NAS 照片读取 (`OMV`)

建议通过统一接口 `PhotoSource` 抽象，按 OMV 当前配置优先支持 **WebDAV**（或 **Immich**）：

- **方案 A：WebDAV（推荐起步方案，零侵入 OMV）**
  - 在 OMV 插件中心开启 `openmediavault-webdav` 插件或用 Nginx/AList 暴露照片目录。
  - App 启动时后台做一次 `PROPFIND` 递归目录扫描，将图片路径缓存为本地轻量索引列表，随机或按时间排序播放。
- **方案 B：Immich API（体验天花板）**
  - 若后续在物理机 OMV Docker 中部署 Immich，直接调用 `/api/assets/random` 或相册接口，拉取 `thumbnail?size=preview`（1440p 预览图），无需处理超大原图与旋转问题。
- **方案 C：SMB (`smbj`)**
  - 直接挂载 OMV 现有 Samba 共享文件夹，无需 OMV 额外开服务。

---

### 4.4 Windows PC 采集端 (`pc-agent`)

- **技术选型**：**C# / .NET 8** 编译为单文件自包含托盘应用（不弹出黑框，支持开机自启）。
- **硬件采集**：集成开源 **`LibreHardwareMonitorLib`**（需管理员权限运行计划任务以读取 CPU/GPU 温度与风扇传感器）。
- **连接能力**：
  1. **UDP 广播发现**：每 5 秒向局域网广播 `{"service":"framepad-pc","wsPort":19800,"host":"DESKTOP-XXX"}`。
  2. **WebSocket 服务**：端口 `19800`，每 1.5 秒推送一次 JSON。
  3. **USB 有线兜底**：后台检测 `adb devices`，发现 SM-T510 连接时自动执行 `adb reverse tcp:19800 tcp:19800`。

#### PC 状态数据契约（JSON 示例）
```json
{
  "type": "pc_metrics",
  "timestamp": 1796896500,
  "hostname": "MY-WORKSTATION",
  "cpu": { "usagePercent": 24.5, "tempCelsius": 54.0, "powerWatts": 38.2 },
  "gpu": { "name": "RTX 4070", "usagePercent": 12.0, "tempCelsius": 43.0, "vramUsedGb": 3.1, "vramTotalGb": 12.0 },
  "memory": { "usedGb": 15.8, "totalGb": 32.0, "usagePercent": 49.4 },
  "network": { "uploadMbps": 1.2, "downloadMbps": 14.8 }
}
```
> 同时支持平板下行控制指令：`{"cmd": "media_play_pause"}`、`{"cmd": "volume_set", "value": 40}`、`{"cmd": "lock_screen"}`。

---

### 4.5 PVE 独立物理机接入

- **权限准备（PVE 后台操作）**：
  - `数据中心 -> 权限 -> API 令牌`：创建专属 Token（例如 `framepad@pve!ro`），关闭「特权分离」或直接赋予角色 **`PVEAuditor`**（纯只读）。
- **核心接口**：
  - `GET /api2/json/nodes/{node}/status` → CPU 使用率、LoadAvg、内存、Rootfs、Uptime
  - `GET /api2/json/nodes/{node}/qemu` → 所有 KVM 虚拟机状态、CPU/内存
  - `GET /api2/json/nodes/{node}/lxc` → 所有 LXC 容器状态
  - `GET /api2/json/nodes/{node}/storage` → 存储池容量使用情况
- **（可选）物理机温度补充**：在 PVE 宿主机部署只读 `Glances` 或几行 Python `lm-sensors` HTTP 接口（端口 `61208`），即可补齐 PVE 物理 CPU 温度。

---

### 4.6 OMV 独立物理机接入

因为 OMV 是独立物理机，直接在 OMV 的 `openmediavault-compose` 插件里部署一个标准 **Glances** 容器即可一次拿到全部物理指标：

```yaml
# server-probes/omv/docker-compose.yml
services:
  glances:
    image: nicolargo/glances:latest-full
    container_name: framepad-omv-probe
    restart: unless-stopped
    network_mode: host
    pid: host
    environment:
      - GLANCES_OPT=-w -p 61208 --disable-webui
    volumes:
      - /var/run/docker.sock:/var/run/docker.sock:ro
      - /etc/os-release:/etc/os-release:ro
      - /sys:/sys:ro
```
- **核心拉取接口**：
  - `GET http://<omv-ip>:61208/api/4/quicklook`（CPU %、Load、内存 %）
  - `GET http://<omv-ip>:61208/api/4/sensors`（CPU 物理温度、主板温度、硬盘温度）
  - `GET http://<omv-ip>:61208/api/4/fs`（各挂载盘/共享池容量进度）
  - `GET http://<omv-ip>:61208/api/4/network`（千兆/2.5G 网卡实时上下行速率）

*(注：若需要完整硬盘 SMART 健康度与盘温，也可搭配 `Scrutiny` 或在宿主机跑原生 `glances` + `smartmontools`。)*

---

### 4.7 HAOS 与米家集成

- **认证**：在 HAOS 个人资料页生成 `Long-Lived Access Token`。
- **通信流程（WebSocket `:8123/api/websocket`）**：
  1. 连接成功收到 `auth_required` → 发送 `{"type":"auth","access_token":"<TOKEN>"}`。
  2. 拉取初始状态：`{"id":1,"type":"get_states"}`，过滤出用户配置关注的米家实体（温湿度、灯、开关、空调、人体感应、插座）。
  3. 订阅实时变更：`{"id":2,"type":"subscribe_events","event_type":"state_changed"}`。
  4. 点击控制按钮：`{"id":3,"type":"call_service","domain":"light","service":"toggle","target":{"entity_id":"light.study_lamp"}}`。
- **防鼓包自动化（HAOS 侧逻辑）**：
  - 平板通过 Rest/WebSocket 更新自定义实体或直接调用插座开关：
  - `电量 <= 20%` → 开启 `switch.tablet_charger`
  - `电量 >= 80%` → 关闭 `switch.tablet_charger`

---

## 5. 分阶段开发实施计划

### Phase 1：基础骨架与服务联调（MVP）
- [ ] 在 OMV 部署 `Glances` 容器验证 JSON 输出；在 PVE 创建只读 `PVEAuditor` Token。
- [ ] 初始化 `pc-agent`（.NET 8 + LibreHardwareMonitor），打通 WebSocket 推送 Win 状态。
- [ ] 初始化 `android-app`（Kotlin + Compose），完成左右分栏主界面框架，实时渲染 PC / PVE / OMV 三张状态卡片。

### Phase 2：NAS 电子相框与离线日历
- [ ] 接入 OMV 照片源（WebDAV / SMB / Immich）与 Coil `1920×1200` 下采样 + 1GB 磁盘缓存。
- [ ] 实现相框淡入淡出轮播、竖图高斯模糊衬底、双击切纯净模式。
- [ ] 完成本地离线农历/节气/中国节假日引擎 + `.ics` 日程订阅展示。

### Phase 3：HAOS 米家联动与桌面化打磨
- [ ] 接入 HAOS WebSocket API，完成环境温湿度展示 + 米家快捷控制栏。
- [ ] 完成分时段亮度调度、人体传感器亮熄屏联动、电量 20%/80% 插座保护闭环。
- [ ] 增加电脑浏览器扫码/局域网网页快速配置导入功能，适配设置为默认桌面 Launcher。

---

## 6. Android 编译、打包与部署规范

详见独立文档：[docs/ANDROID_BUILD_AND_DEPLOY.md](./docs/ANDROID_BUILD_AND_DEPLOY.md)（包含本地 JDK 19 / Android SDK 工具链基线、Release R8 混淆与环境变量签名、PowerShell 全量校验打包命令、GitHub Actions CI 配置以及真机 ADB 运维规范）。
