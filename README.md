# FramePad

将闲置安卓平板与 Android TV 电视盒子（实机验证：Samsung Galaxy Tab A 10.1 `SM-T510`、Xiaomi Pad 7S Pro、小米盒子 5）打造为集 **NAS 电子相框（照片/视频/BGM/回忆专题）+ 离线万年历与日程 + 多端运维看板（Win PC / Proxmox VE / OpenMediaVault & QNAP NAS）+ 全屋智能家居中控（Home Assistant / 米家）** 于一体的原生家庭信息中心与桌面控制台。

---

## 界面实拍展示（v0.5.7）

> 说明：以下全部截图均来自 `v0.5.7` 实机运行效果（相框照片、所在城市、内网 IP、主机名、PVE 节点名及房间隐私名称已做脱敏处理）。

### 1. 主看板与高密度全局缩放
<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/images/dashboard-main.png" alt="FramePad 主看板实拍" />
      <br /><sub><b>主看板实拍</b>（相框 + 周历与节假日倒计时 + Win PC / PVE / NAS + 米家居底部控制条）</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/images/brightness-scale.png" alt="屏幕亮度、全局缩放与供电防鼓包策略" />
      <br /><sub><b>屏幕亮度 · 全局显示缩放（55%~135%）与防鼓包策略</b>（支持夜间待机/擦屏锁/访客锁）</sub>
    </td>
  </tr>
</table>

### 2. 全屋智能家居、3D 控灯与家电精细操控
<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/images/floorplan-3d.png" alt="全屋 3D 立体建筑控灯" />
      <br /><sub><b>全屋 3D 立体控灯</b>（`picture-elements` YAML 自动挤出墙体/飘窗与动态光晕，支持 360° 旋转/2D 切换）</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/images/haos-console.png" alt="HAOS / 米家全屋控制台" />
      <br /><sub><b>HAOS / 米家全屋控制台</b>（按房间分区 + 多维筛选 + 灯具调光/空调调温 + 一键固定）</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/images/appliances-heater.png" alt="燃气热水器等大家电精细操控" />
      <br /><sub><b>家电精细操控中心</b>（32~60°C 热水器步进调温、洗衣机剩时联动、浴霸、净烟灶、电视、小爱指令与自学习）</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/images/appliances-climate.png" alt="全屋分房间空调双列总控" />
      <br /><sub><b>全屋分房间空调双列总控</b>（全屋模式切换、室温对照与一键全关）</sub>
    </td>
  </tr>
</table>

### 3. 能源统计、气象曲线、日程与 Linux 控制中心
<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/images/energy-topology.png" alt="全屋用电统计与防重复拓扑" />
      <br /><sub><b>全屋用电统计与防重复拓扑</b>（国网峰谷阶梯费用 + 父子插座功耗自动去重统计）</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/images/weather-detail.png" alt="天气预报详情与出行建议" />
      <br /><sub><b>天气预报详情</b>（彩云分钟级降水、7 日选定预报、24 小时折线趋势与生活指数）</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/images/temp-history.png" alt="室内外温湿度历史曲线" />
      <br /><sub><b>室内外温湿度变化曲线</b>（`6h / 24h / 48h / 72h` 双曲线与湿度叠加、指尖触摸查值）</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/images/calendar-month.png" alt="整月家庭日程与快捷计时器" />
      <br /><sub><b>整月家庭日程与快捷计时器</b>（农历、二十四节气、重复日程编辑与桌面番茄/倒计时）</sub>
    </td>
  </tr>
  <tr>
    <td align="center" colspan="2">
      <img src="docs/images/server-admin.png" alt="FramePad Server Linux Web 控制台" width="60%" />
      <br /><sub><b>FramePad Server Web 控制台</b>（systemd 服务、NAS SNMP 聚合、SQLite 牌堆相册管理、多平板配置托管与在线日志）</sub>
    </td>
  </tr>
</table>

---

## 模块结构

- `android-app/`：Android 平板 & TV 原生客户端（Kotlin `2.3.20` + Jetpack Compose + Material 3 + Media3 ExoPlayer + Coil + OkHttp + DataStore + ZXing）
- `pc-agent/`：Windows 硬件遥测与远程控制端（.NET 8 + 安全用户态采集 / `LibreHardwareMonitorLib` 托盘程序、虚拟显示器过滤、Windows Server 2025 防蓝屏护栏及一键安装脚本 [install.ps1](pc-agent/install.ps1)，详见 [pc-agent/README.md](pc-agent/README.md)）
- `framepad-server/`：Linux 服务端一体化套件（双 NAS SNMPv3 聚合探针 `:61208` + 照片/视频/SQLite 轮播历史/BGM 服务 `:61210` + 多设备同步 Web 控制台 `:61211` + 开机挂载与扫描定时器 [install.sh](framepad-server/install.sh)，详见 [framepad-server/README.md](framepad-server/README.md)）
- `server-probes/`：OMV `Glances`（`:61208`）Docker Compose 编排与 PVE `PVEAuditor` 只读 Token 创建指南
- `docs/`：
  - [HAOS 能力全景与插件配置指南（脱敏）](docs/HAOS_INTEGRATION_GUIDE.md)
  - [系统设计文档](docs/DESIGN.md)
  - [服务端与 WinPC 部署总览](docs/DEPLOY_SERVER_AND_PC.md)
  - [Android 编译打包与统一签名发布规范](docs/ANDROID_BUILD_AND_DEPLOY.md)

---

## 核心特性（截至 v0.5.7）

1. **NAS 与本机智能电子相框 · 视频影院**
   - 支持 WebDAV、Immich API、HTTP 目录（对接 `framepad-server`）及本机相册；服务端内置 **SQLite 持久化洗牌牌堆**，跨批次无缝翻页、防重复轮播。
   - **Media3 ExoPlayer 流畅视频混播**：支持进度条拖动、快进/快退 10 秒、静音切换、背景音乐（BGM）有声视频自动闪避，以及高帧平滑 Ambient 环境晕染边框。
   - **照片智能整理**：EXIF/MP4 拍摄时间与中文逆地理解析、竖图双拼同框、小米/安卓动态照片（`MVIMG`）微动播放、净屏拦截（跳过截图/文档翻拍）与连拍折叠、足迹城市墙、回忆专题与「那年今日」、无人 3 分钟自动省电暂停（支持随时手动点击/双击继续恢复）。
2. **HAOS / 米家全屋中控 · 家电精控 · 自学习引擎**
   - **真 3D 矢量户型图控灯** + 全屋控制台（按房间与域筛选、调光/温控/风扇无级调节、实体一键固定至底栏）。
   - **大家电精细面板与小爱联动**：海尔热水器（32~60°C 1°C 步进）、洗衣机（支持如“剩 18 分钟暂停 + 小爱播报加消毒液 + 执行小爱指令”等自由规则编排，并可同步生成 HAOS 服务端 Automation）、浴霸、净烟机与燃气灶、红外电视/机顶盒、3D 打印机、手机通知推送、Assist 中文对话与 12h 流水账。
   - **插件自发现与跨平台自学习**：实时同步 HAOS Device/Entity/Area Registry 与服务域，换装插件或新家电可直接在平板教导设备归类与角色绑定，免发新版即刻生效。
   - **能源去重拓扑 & 温湿度走势**：国网峰谷阶梯明细、母子插座电源拓扑去重、6h/24h/48h/72h 室内外温湿度交互曲线及彩云天气 7 日/24 小时预报。
3. **全球化显示缩放与 Android TV / 遥控鼠标适配**
   - 全局 `55%~135%` 界面信息密度缩放（同步作用于主屏与所有弹出面板），弹窗内消除 Material3 默认大留白并采用多列紧凑网格；适配 D-Pad 焦点光环、遥控快捷键、鼠标悬停/滚轮滚动及无电池 TV 盒子常供电策略。
4. **多平板集中托管 & 安全可信升级**
   - `framepad-server` 支持「公共模板 + 房间差异覆盖」双层托管、Sync Token 鉴权、JSON 快照保护与浏览器扫码配参（`:18080`）。
   - 统一持久 Release 签名密钥发布到 GitHub Releases，应用内支持一键查新与自动校验 APK 签名指纹防升级失败。

---

## 本地构建与调试

详见 [docs/ANDROID_BUILD_AND_DEPLOY.md](docs/ANDROID_BUILD_AND_DEPLOY.md)。

```powershell
cd android-app
.\gradlew.bat testDebugUnitTest --no-daemon --no-configuration-cache
.\gradlew.bat lintDebug --no-daemon --no-configuration-cache
.\gradlew.bat assembleRelease --no-daemon --no-configuration-cache
```

---

## 版本记录

- **v0.5.11**（`versionCode = 29`）：新增**双端自动更新机制**——`framepad-server`（`self_updater.py` + `VERSION` + `/api/update/{status,check,apply,config}` + 管理台更新卡片）与 `pc-agent`（`PcAgentUpdater.cs` + 托盘菜单检查/自动更新 + 分离式备份回滚自替换）均对齐 GitHub Releases 与严格 SHA256 校验（fail-closed）；新增**网页版双端入口**（完整版 `/display/`、精简版 `/lite/` 含照片/实时天气/农历/二十四节气与节日倒计时、天气安全代理 `/display/weather`、以及显示端分辨率调优中心 `/display/devices/` + 玩客云 `kiosk_agent.py` 自动上报与 `16:10` 软件比例纠偏）；修复 `photo_server.py` `_parse_filename_time` 中 `m.group(2)` → `m_p.group(2)` 导致老照片触发 `502` 的 Bug。
- **v0.5.10**（`versionCode = 28`）：3D 灯光户型图升级为**通用数据驱动架构**——`Floorplan3DScene` 新增 `Floorplan3DModel` 与 `fromJson()` 解析器，`True3DFloorplanStage` 支持动态渲染任意户型的 360° 可旋转/缩放/俯仰 3D 矢量建筑与动态底座；自定义户型图自动探测同目录 `scene-3d.json`（存在则默认开启真 3D 旋转，否则退回 2D 平面，绝不串显他人户型；兼容 `pmt_bright` / `pmt_dark`）；`framepad-server` 新增「户型灯光编排」可视化拖拽编辑器与 `/floorplan/` 静态路由（支持 `.png/.jpg/.webp/.json`）及 `/api/haos/lights` 拉取接口。
- **v0.5.9**（`versionCode = 27`）：兼容 Android 7.0（API 24，启用 `coreLibraryDesugaring` 脱糖 `java.time.*`）；修复深色主题弹窗与设置中心默认文字变黑问题（`MainActivity` / `DenseModalScope` / `SettingsDialog` 补齐亮色 `LocalContentColor` 与 `contentColor`）；`MainActivity` 在 `onResume()` / `onWindowFocusChanged()` 重新应用沉浸式全屏；家电精控中心改为按实际 HAOS 实体动态显示 Tab（隐藏不存在的洗衣机、热水器、浴霸、净烟灶），新增 **`🔥 地暖 · 温控`** 专属操控页（支持 `5°C~35°C` 调温、模式切换及阀门/童锁联动），并真实识别喷墨打印机（如 `hannto` 中文状态）、摄像机控制实体与新风机（`air_fresh`）。
- **v0.5.8**（`versionCode = 26`）：全栈逻辑审计与稳定性全面加固——修复服务端（配置 fail-closed、`photo_server` SQLite 并发与地理索引、`device_manager` 全量同步字段与校验、`admin_server` XSS 与代理安全、`install/uninstall` 守护与目录防护）、Win PC 探针（WebSocket 帧校验与锁竞争、ADB 参数转义、NaN/Infinity 与硬件驱动防护）、CI/Release 签名校验，以及 Android 客户端（HAOS/PVE/OMV/ICS 解析边界、网页配参持久化安全、OTA fail-closed、Compose 焦点/弹窗防嵌套缩放、相册轮播与联动规则边界修复）。
- **v0.5.7**（`versionCode = 25`）：将 `uiScale` 统一作用于主屏与全部弹出窗口，下限扩展至 `55%`；新增 `DenseModalScope` 消除 Material3 `48dp` 隐性触控留白；将亮度/缩放、电费功率（2 列网格）、全屋空调（2 列卡片）、HAOS 控制台、设置中心、天气详情重构为高密度自适应布局；新增 [HAOS 能力全景与插件配置指南](docs/HAOS_INTEGRATION_GUIDE.md)。
- **v0.5.6**（`versionCode = 24`）：统一 Android 正式版签名密钥（GitHub Secrets 与本地持久 Keystore 一致），并在应用内 OTA 更新前预校验 APK 签名指纹；清理历史杂乱签名旧 Release。
- **v0.5.5**（`versionCode = 23`）：日历小组件默认切换为周视图，并在「设置 → 相框/日历」及服务端管理台新增默认视图配置项（`周视图 / 收起摘要 / 整月视图`）。
- **v0.5.4**（`versionCode = 22`）：修复无人自动暂停进入后无法通过点按/双击恢复播放的问题，增强「已暂停」徽标可见性与交互解除逻辑；服务端完善 LXC NFS 开机延迟挂载（`x-systemd.automount` / `remote-fs.target`）与定时相册扫描。
- **v0.5.3**（`versionCode = 21`）：将家电精细控制、全屋能耗、天气预报与温湿度曲线重构为宽屏双栏工作台布局。
- **v0.5.2**（`versionCode = 20`）：统一优化 HAOS 控制台、月历、PC、PVE、照片详情、亮度与设置中心的横屏双栏深色毛玻璃界面排版。
- **v0.5.1**（`versionCode = 19`）：新增 Android TV 桌面图标（`LEANBACK_LAUNCHER`）、D-Pad 焦点环与遥控快捷键、鼠标悬停/滚轮横向支持与无电池常供电识别。
- **v0.5.0**（`versionCode = 18`）：相册音视频全面升级——Media3 ExoPlayer 播放器、竖图双拼、动态照片、智能构图/净屏/连拍折叠、时光网格、回忆专题、图文便签与背景音乐。
- **v0.4.4**（`versionCode = 17`）：新增红外电视/机顶盒与媒体中心、爱快 + pfSense 多网关状态面板、手机通知推送、HAOS Assist 自然语言指令及 12 小时操作流水。
- **v0.4.3**（`versionCode = 16`）：修复 iKuai 主路由 + pfSense 旁路由组网下的家庭网络误报问题，支持优先按主路由判定并展示多网关实时延迟/丢包。
- **v0.4.2**（`versionCode = 15`）：新增 HAOS 插件与实体字段自发现引擎及「插件 · 自学习」人工教导归类/角色绑定（跨平板自动同步）。
- **v0.4.1**（`versionCode = 14`）：升级家电智能规则编排器，支持数值步进、可选暂停/动作、多步串联指令与小爱执行指令、规则在线编辑。
- **v0.4.0**（`versionCode = 13`）：`framepad-server` 新增 SQLite 持久化洗牌牌堆与多端共享进度，彻底解决相册批次循环重复播放问题。
- **v0.3.9**（`versionCode = 12`）：修复 HAOS 48h/72h 温湿度历史请求缺少 `end_time` 导致数据截断的问题。
- **v0.3.8**（`versionCode = 11`）：彻底消除周期性界面闪烁重载（`configChanges`、WebSocket 保活防超时、事件防抖与缓存兜底），并新增可配置母子插座功率去重拓扑。
- **v0.3.7**（`versionCode = 10`）：新增洗衣机剩 18 分钟自动暂停+小爱播报消毒液规则模板、`oneShot` 与守卫实体引擎、HAOS 自动化持久化同步，以及同步联动浮动模式的一键情景预设。
- **v0.3.6**（`versionCode = 9`）：大幅扩充家电精细控制（热水器/洗衣机/浴霸/烟灶）与智能联动、可交互视频进度条拖动、平滑环境光晕与全局 `uiScale` 缩放设置。
- **v0.3.4**（`versionCode = 7`）：全面代码逻辑审计与加固——服务端校验与快照备份、Android 线程安全与离线降级、PC Agent 异常防护及 Windows 安装包 CI 修复。
- **v0.3.3**（`versionCode = 6`）：新增竖图双拼、动态照片、足迹城市墙、家庭便签、主动事件横幅提醒、门铃来人弹屏、坏媒体隔离与 GitHub Releases 应用内升级。
- **v0.3.2**（`versionCode = 5`）：修复 `pc-agent` 在 Windows Server 2025 开机因内核级传感器驱动触发 `VIDEO_DXGKRNL_FATAL_ERROR (0x113)` 蓝屏，新增纯用户态安全采集与虚拟显示适配器过滤。
- **v0.3.1**（`versionCode = 4`）：新增 `framepad-server` 多平板集中配置下发与远程控制、室内外 `6h~72h` 温湿度历史曲线弹窗。
- **v0.3.0**（`versionCode = 3`）：新增真 3D 矢量建筑控灯、相册拍摄地/时间展示、全屋能耗与天气预报详情、HAOS 可视化实体选择器、账密一键签发长效 Token 及访客锁。
- **v0.2.0**（`versionCode = 2`）：新增堆叠/浮动双布局引擎、`framepad-server` SNMPv3 与缩略图服务端、二十四节气/周期日程、WOL 远程开机、空调调温及 CI 自动签名。
- **v0.1.0**（`versionCode = 1`）：完成多端运维看板、照片轮播、日历日程、网页扫码配参与 SM-T510 真机首版验收。
