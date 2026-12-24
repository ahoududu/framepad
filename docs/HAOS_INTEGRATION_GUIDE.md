# FramePad Home Assistant (HAOS) 能力全景与插件配置指南

> 本文档完整梳理 **FramePad**（Android 平板 / 电视盒子控制端 + `framepad-server` 管理端）所依赖的 Home Assistant (HAOS) 核心能力、通信协议、实体域（Domain）、插件/集成配置规范、传感器/家电命名规则及自适应配置方式，供从零部署或迁移 HAOS 环境时参考。
>
> **隐私脱敏声明**：本文档已移除所有真实账户名、密码、长效访问令牌（Token）、内网/公网 IP、域名、小区名称、家庭地址、家庭成员称呼及具体云端设备数字 ID，示例均使用通用占位符或前缀模式说明。

---

## 一、整体通信架构与鉴权机制

FramePad 直接与用户局域网或加密隧道中的 HAOS 实例通信，支持 HTTP 与 HTTPS（默认支持内网自签名证书）。

### 1.1 两种令牌接入方式
1. **手动配置长效令牌（Long-Lived Access Token）**：
   - 在 HAOS Web 端左下角「用户资料（Profile） → 安全 → 长效访问令牌（Long-Lived Access Tokens）」创建令牌并填入 FramePad。
2. **免复制账密自动签发（10 年有效期 Token）**：
   - FramePad 内置 `HaosAuthHelper.createLongLivedToken`，通过标准 HA Auth Flow 自动完成授权并签发长效令牌：
     1. `POST <HAOS_URL>/auth/login_flow`（初始化 `homeassistant` 登录流，获取 `flow_id`）
     2. `POST <HAOS_URL>/auth/login_flow/<flow_id>`（提交用户名密码，校验 `type == "create_entry"` 并换取授权码）
     3. `POST <HAOS_URL>/auth/token`（以 `grant_type=authorization_code` 换取临时 `access_token`）
     4. 连接 `ws(s)://<HAOS_HOST>/api/websocket`，通过 `auth` 后发送 `{"type": "auth/long_lived_access_token", "client_name": "FramePad-Tablet-<xxxx>", "lifespan": 3650}` 签发 10 年期 Token 并自动保存。
   - **配置前提**：HAOS 未对目标用户启用阻断式的额外 MFA 二次验证弹窗（若开启了 TOTP/MFA，建议改用手动生成长效 Token）。

### 1.2 WebSocket 实时订阅能力（`/api/websocket`）
建连通过 `auth_ok` 后，FramePad 自动发送以下 6 条核心指令（200ms 状态事件防抖聚合）：

| 指令 `type` | 用途说明 | HAOS 侧要求 |
|---|---|---|
| `get_states` | 拉取全量实体当前状态与 `attributes` | 常规用户权限即可 |
| `subscribe_events` (`state_changed`) | 毫秒级实时感知灯光、温度、人在、门铃、家电状态变更 | 默认内置可用 |
| `config/area_registry/list` | 拉取房间/区域列表，用于空间分组、按房间一键匹配、灯光/设备归属 | 建议在 HAOS 中配置完整「区域（Areas）」 |
| `config/device_registry/list` | 拉取设备厂商、型号、名称与区域，供自发现引擎识别大家电 | 默认内置可用 |
| `config/entity_registry/list` | 拉取 `platform`（集成名）、`device_id`、`entity_category`（过滤诊断实体） | 默认内置可用 |
| `get_services` | 扫描 HAOS 已注册的服务域（例如检测 `conversation` Assist 是否启用） | 默认内置可用 |
| `call_service`（含 `return_response: true`） | 下发控制指令，及调用 `weather.get_forecasts` 获取每日/逐小时预报 | 见下文服务矩阵 |

### 1.3 HTTP REST API 能力

| 接口路径 | 方法 | 用途 | 依赖的 HAOS 内置能力 |
|---|---|---|---|
| `/api/history/period/<start_iso>?end_time=<end_iso>&filter_entity_id=...&minimal_response&no_attributes` | `GET` | 拉取 1~72 小时（常用 24h / 48h / 72h）室内温度、室外温度、室内湿度曲线（最多降采样 240 点） | `recorder` + `history` |
| `/api/logbook/<start_iso>?end_time=<end_iso>` | `GET` | 拉取最近 12 小时全屋动态事件流水（最多 40 条，过滤自身刷新类噪声） | `recorder` + `logbook` |
| `/api/conversation/process` | `POST` | 发送 `{"text": "...", "language": "zh-CN"}` 调用 HAOS Assist 自然语言控家 | `conversation` (Assist) |
| `/api/config/automation/config/<auto_id>` | `POST` | 将平板端创建的「家电-小爱智能联动规则」实时写入 HAOS 服务端生成持久化自动化 | `automation`（需开启 UI 自动化配置文件 `automations.yaml`） |
| `/api/camera_proxy/<camera_entity_id>?_ts=<ts>` | `GET` | 拉取门铃来人弹屏快照（30 秒自动关闭）及监控列表多路实时截图 | `camera` 域实体 |
| `/api/states`、`/api/services`（管理端巡检） | `GET` | `framepad-server` 管理后台用于统计 HAOS 实体与服务域健康状态 | 标准 REST API（`api:`） |

---

## 二、HAOS 核心内置组件（`configuration.yaml` 基础核对）

为确保以上接口正常工作，HAOS 的 `configuration.yaml` 需保留或显式开启以下标准内置组件（使用默认 `default_config:` 时大多已自动包含）：

```yaml
default_config:

# 若未使用 default_config，请至少确保启用以下组件：
api:
websocket_api:
http:
  # 若平板通过反向代理访问，需配置 use_x_forwarded_for / trusted_proxies
sun:              # 提供 sun.sun 实体，用于天气详情页日出 / 日落时间
recorder:         # 存储 24h/48h/72h 温湿度历史与 12h 流水日志（建议保留天数 >= 7 天）
history:
logbook:
conversation:     # 提供 HAOS Assist 中文对话控家能力
automation: !include automations.yaml  # 允许 /api/config/automation/config/<id> 写入持久化规则
```

> **重要提醒**：
> 1. 千万不要在 `recorder.exclude` 中把关键的 `sensor.*` 温湿度传感器或关键家电状态排除掉，否则温湿度 24h/48h/72h 曲线与流水日志将返回空列表。
> 2. 确保 `automations.yaml` 文件存在且可写（空文件需包含 `[]`），否则从平板同步家电联动规则到 HAOS 服务端时会返回 HTTP 400/500。

---

## 三、用到的 HAOS 实体域（Domain）与服务调用矩阵

FramePad 对 HAOS 下发的控制指令全部通过 WebSocket `call_service` 执行，涵盖以下完整实体域：

| 实体域 | 支持的服务 (`service`) | 携带的 `service_data` / 用途 |
|---|---|---|
| `light` | `turn_on` / `turn_off` / `toggle` | `{"brightness_pct": 0~100}`；亮度为 0 时自动转 `turn_off` |
| `climate` | `set_temperature` / `set_hvac_mode` / `turn_on` / `turn_off` | `{"temperature": 10.0~35.0}`、`{"hvac_mode": "..."}`（支持 `off/cool/heat/auto/heat_cool/dry/fan_only`） |
| `fan` | `set_percentage` / `turn_off` / `toggle` | `{"percentage": 0~100}`；风速 0% 自动转 `turn_off` |
| `switch` | `turn_on` / `turn_off` / `toggle` | 智能开关、充电保护插座、浴霸/烟机/热水器功能开关等 |
| `button` | `press` | 洗衣机开始/暂停、路由器重连 WAN、小爱按键等功能触发 |
| `number` | `set_value` | 整数/浮点数值调节（如设定水温、延时分钟、风速阈值等） |
| `select` | `select_option` | `{"option": "..."}`（如洗衣模式、浴霸联动模式、热水器工作模式等） |
| `water_heater` | `set_temperature` / `set_operation_mode` | `{"temperature": 30.0~65.0}`、`{"operation_mode": "..."}` |
| `text` | `set_value` | `{"value": "..."}`；用于小爱音箱 **TTS 语音播报**（`play_text`）及**静默语音指令执行**（`execute_text_directive`） |
| `media_player` | `media_play_pause` / `media_previous_track` / `media_next_track` / `volume_set` / `volume_mute` / `volume_up` / `volume_down` / `select_source` / `turn_on` / `turn_off` | 控制小爱音箱、电视、机顶盒媒体播放、音量滑块（`0.00~1.00`）、静音及 HDMI/AV 信源切换 |
| `vacuum` | `start` / `pause` / `return_to_base` | 扫地机器人开始清扫、暂停、回充 |
| `cover` | `open_cover` / `stop_cover` / `close_cover` | 电动窗帘/晾衣架开、停、关 |
| `lock` | `lock` / `unlock` | 智能门锁上锁 / 解锁切换 |
| `scene` / `script` / `automation` | `turn_on` / `toggle` / `turn_off` | 触发 HA 场景、脚本；一次性联动规则触发后调用 `automation.turn_off`（`stop_actions: false`）防重复循环 |
| `notify` | `<service_name>` | 向手机端 HA Companion App 推送标题与正文消息 |
| `persistent_notification` | `create` | 家电智能规则触发时同步在 HAOS 左下角通知栏留存记录 |
| `weather` | `get_forecasts` | `{"type": "daily"}` 与 `{"type": "hourly"}` 配合 `return_response: true` |

---

## 四、用到的 HAOS 插件（Integrations）及对应配置指南

下面按功能模块逐一列出 FramePad 对接过的 HAOS 插件、需要配置或开启的实体/属性，以及替换同类插件时的适配要点。

---

### 4.1 米家设备生态：`Xiaomi Home`（官方）与 `Xiaomi Miot Auto`（HACS）

- **插件作用**：接入全屋米家灯具、空调伴侣/多联机、温湿度计、人在存在传感器、门窗传感器、水浸传感器、雨感、智能插座、小爱音箱、电动窗帘、扫地机、净水器、空净、摄像头、门锁等设备。
- **双插件共存策略**：
  - 若同时安装 `Xiaomi Home`（实体 ID 通常带 `_cn_` 特征）与 `Xiaomi Miot Auto`，FramePad 在生成**快捷控制、传感器候选列表、小爱音箱、电功率传感器去重**时，默认优先选用含 `_cn_` 的官方/本地实体，避免同一物理设备重复出现两次。
- **房间/区域（Area）规范**：
  - 建议在 HAOS「设置 → 设备与服务 → 区域」为每个物理设备绑定正确的房间名称（例如 `客厅`、`餐厅`、`主卧`、`次卧/小屋`、`长辈房`、`厨房`、`卫生间`、`走廊`、`大阳台`、`小阳台`）。
  - **区域名称前缀习惯**：如果区域名带有住宅统一前缀（如 `<社区简称> 客厅`），建议保持统一风格，或直接写纯房间名（如 `客厅`）；FramePad 内部会匹配标准房间关键词并支持「按房间一键匹配」温度、湿度、人体存在与控灯开关。
- **实体过滤说明（自动隐藏噪声实体）**：
  - 下列辅助控制开关会被自动从「快捷控制栏」中剔除，避免误触：`indicator_light`（指示灯）、`physical_control`（物理控制锁）、`功率保护`/`充电保护`/`过度用电`、`anti_flicker`、`noise_reduction`、`sleep_mode`、`alarm_p_`/`mute_p_`、摄像头 `babycry`/`pet_detection`/`face_detection`/`human_detection`/`motion_detection`/`cruise_switch`、`time_watermark` 等。

#### 4.1.1 小爱音箱（TTS 播报 + 静默文本指令）
- **推荐插件**：`Xiaomi Miot Auto`（需勾选或保留控制类 `text` 实体）或 `Xiaomi Home`。
- **必需实体**：
  1. `text.<小爱设备名>_play_text`（或实体 ID 含 `speak` / 归类为 `xiaoai_ctrl` 的 `text.*` 实体）：用于向音箱播报任意中文提醒（如洗衣完成、下雨未关窗、漏水紧急告警等）。
  2. `text.<小爱设备名>_execute_text_directive`：用于下发静默/伪语音指令，让小爱执行米家生态闭环动作（如 `"打开客厅加湿器"`、`"关闭所有灯"`、`"播放轻音乐"`）。FramePad 会将 `play_text` 实体 ID 中的 `play_text` 自动替换为 `execute_text_directive` 来构造指令目标。
- **配置要点**：
  - 在 `Xiaomi Miot Auto` 添加设备时，请勿勾选跳过 `text` 域或 `intelligent_speaker` 属性，否则只会看到 `media_player` 而缺失播报与执行指令能力。
  - 若设备型号不同导致实体名不含 `play_text`，可在平板端「家电精细操控 → 插件 · 自学习」中将该音箱设备手动教导归类为 `🎙 小爱 (xiaoai_ctrl)`。

#### 4.1.2 环境与安防传感器（温湿度 / 人在 / 门窗 / 水浸 / 门铃 / 雨感）
- **室内/室外温度**：`domain == "sensor"` 且 `device_class == "temperature"`，单位通常为 `°C`；若未手动指定室外温度实体，会自动优先匹配名称含 `"室外"` 的温度传感器。
- **室内湿度**：`domain == "sensor"` 且 `device_class == "humidity"`。
- **人体存在 / 雷达传感器**（如领普 `linp_rs1` 等毫米波存在雷达）：
  - `domain == "binary_sensor"` 且 `device_class` 为 `occupancy`、`presence` 或 `motion`，或名称含 `"人在"` / `"存在"` / `"人体"`。
  - 在**空间速览**与**房间一键预设**中，名称含 `"全局"` 或 `device_class == "occupancy"` 的实体享有最高优先级。
  - **联动能力**：绑定的 `haosOccupancyEntityId` 会直接驱动平板「无人自动息屏 / 无人自动切换夜间时钟」以及「无人自动暂停相册轮播（回来自动恢复）」。
- **安全与异常监测**：
  - `binary_sensor` 中 `device_class` 为 `moisture`（水浸）、`smoke`（烟雾）、`gas`（燃气）、`door`（门磁）、`window`（窗磁）且状态为 `on` 时，触发全屋安防提醒。
  - **水浸专项告警**：`device_class == "moisture"` 或名称含 `"水浸"`（自动排除 `"雨水"`/`"雨感"`）触发 `on` 时，弹出红色紧急弹窗并支持小爱全屋广播。
  - **下雨未关窗交叉校验**：当检测到名称含 `"雨水"`/`"雨感"` 或实体 ID 含 `rain` 的实体为 `on`，且存在任意 `device_class == "window"` 为 `on` 的窗户时，自动播报并弹出提醒（10 分钟冷却防刷屏）。
- **门铃 / 玄关弹屏与摄像头**：
  - 门铃实体（`haosDoorbellEntityId`）支持状态 `on` / `has one` / `true` / `ringing` / `motion`。
  - 触发时自动调用 `camera.*` 第一个可用实体的 `/api/camera_proxy/<entity_id>` 弹出 30 秒监控画面。

#### 4.1.3 智能插座与充电防鼓包保护
- **充电保护插座**（`haosChargerSwitchId`）：任意 `switch.*` 智能插座，配合 `BatteryMonitor` 与 `batteryMinPct`（默认 20%）/ `batteryMaxPct`（默认 80%）自动控制通断，防止壁挂平板长期满电鼓包。
- **功率监控实体要求**：
  - 实时功率传感器：`domain == "sensor"`，`device_class == "power"` 或单位为 `W` / `kW` 或实体 ID 含 `electric_power`（会自动忽略重复的 `*_electric_power_2` 与 `number.*` 阈值设置项）。
  - 累计电量传感器：实体 ID 以 `_power_cost_today` 结尾（或名称含 `"日电量"`）、以 `_power_cost_month` 结尾（或名称含 `"月电量"`）。
  - **功率去重拓扑配置**：如果存在总插座（母开关）下面又串联了分路智能插座（子设备），无需在 HAOS 中删减传感器，直接在平板「电费与功率详情页 → 功率去重拓扑配置」设置父子关系或排除项，即可自动扣减重复功率并显示「未归属子设备的未知负载」。

#### 4.1.4 红外电视与机顶盒控制（`miir` / `media_player` / `remote`）
- **推荐插件**：`Xiaomi Miot Auto`（开启红外遥控或小爱万能遥控转换的红外电视媒体实体，实体 ID 常含 `miir`）或标准 `media_player` / `remote`。
- **支持属性与服务**：`volume_level`、`is_volume_muted`、`media_title`、`source`、`source_list`（信源芯片一键切换）、`volume_up`/`volume_down`/`turn_on`/`turn_off`。

---

### 4.2 天气预报与气象预警：`彩云天气`（Caiyun Weather）+ `Sun`

- **推荐插件**：HACS 第三方集成 **彩云天气（Caiyun / 彩云）** 或其他支持 HA 2024+ `weather.get_forecasts` 服务的 `weather.*` 集成。
- **配置方法**：
  1. 在彩云开放平台申请 API Key（个人隐私凭证，勿分享）。
  2. 在 HAOS 集成页面添加彩云天气，配置家庭位置经纬度。
  3. 确认已启用 Built-in `Sun` 集成（提供 `sun.sun` 的 `next_rising` 和 `next_setting` 属性）。
- **FramePad 读取的 `weather.*` 字段与插件能力对照**：

| 字段/能力 | 来源位置 | 说明 |
|---|---|---|
| 实时温度与天气状态 | `state` + `attributes.temperature` / `temperature_unit` | 若状态是英文标准枚举（`sunny`, `partlycloudy`, `cloudy`, `rainy`, `pouring`, `snowy`, `fog`），会自动汉化；若集成提供 `condition_desc` 中文描述则优先使用 |
| 空气质量 AQI | `attributes.aqi` | 彩云等国内天气插件扩展属性 |
| 湿度 / 气压 / 风向风速 / 能见度 | `attributes.humidity`, `pressure`, `wind_bearing`, `wind_speed`, `visibility` | 天气详情页左栏实况气象指标 |
| 智能出行提醒 | `attributes.forecast_minutely`, `forecast_hourly`, `forecast_keypoint` | 彩云天气特色分钟级降水、穿衣/出行短语提示 |
| 生活指数 | `attributes.indexes_short` (JSON Object) | 如洗车、穿衣、紫外线、运动等短指数键值对 |
| 更新时间 | `attributes.updated_time` | 预报刷新时间展示 |
| 多日与逐小时预报 | 优先调用 `weather.get_forecasts` (`daily` / `hourly`)；若无响应则回退读取旧版 `attributes.forecast` | 兼容 HA 2023.9 ~ 2025+ 所有天气插件版本 |
| 气象预警弹窗 | `binary_sensor.*_warning`（状态为 `on` 时读取 `attributes.title` 或 `friendly_name`） | 彩云天气等预警传感器开启后会自动在主界面/详情页置顶黄色预警条 |

---

### 4.3 国家电网 / 家庭电费账单集成（`State Grid`）

- **推荐插件**：HACS 国内电费查询集成（如 `ha_state_grid` / 网上国网 Home Assistant 集成等，采用拼音与标准英文结合的实体命名）。
- **配置方法**：
  1. 通过 HACS 安装国家电网集成并按插件引导绑定户号。
  2. 确保集成已勾选并启用「日用电、月用电、月电费、年度用量、电费余额、阶梯余量、峰谷分时」相关传感器。
- **FramePad 自动识别的实体 ID 特征（子串匹配）**：
  只要你的电费插件暴露的 `sensor.*` 实体 ID 包含以下对应字段，无需手动配置即可直接在主屏和「能源电费详情页」展示完整账单：

| 展示指标 | 匹配的实体 ID 子串（`sensor.*`） |
|---|---|
| 昨日用电量 (kWh) | `last_electricity_usage_` |
| 本月累计电量 (kWh) | `month_electricity_usage_` |
| 本月累计电费 (元) | `month_electricity_charge_` |
| 本月预计费用 (元) | `benyue_yueji_feiyong` |
| 年度累计电量 (kWh) | `yearly_electricity_usage_` |
| 年度累计电费 (元) | `yearly_electricity_charge_` |
| 电费账户余额 (元) | `electricity_charge_balance_` |
| 当前所在阶梯 | `dangqian_jieti` |
| 第一 / 第二阶梯余量 (kWh) | `diyi_jieti_yuliang` / `dier_jieti_yuliang` |
| 峰电 / 谷电预计费用 (元) | `fengdian_yuji_feiyong` / `gudian_yuji_feiyong` |
| 当前峰段 / 谷段电价 | `feng_dianjia` / `gu_dianjia` |

---

### 4.4 大家电专属操控集成（热水器 / 洗衣机 / 浴霸 / 烟灶 / 3D 打印机）

FramePad 针对高频大家电做了专属精细面板，既支持按品牌后缀自动识别，也支持通过「自学习引擎」将任意第三方品牌映射过来。

#### 4.4.1 燃气热水器（推荐：海尔智家 `haier` 集成或 `water_heater`）
- **插件配置**：在 HAOS 中安装海尔集成（HACS `haier` / `haier_uplus` 等）或其他 `water_heater` 集成，确认保留开关、目标温度、进出水温度、水火状态实体。
- **自动识别特征与核心角色（`heater`）**：
  - 分类命中特征：`water_heater` 域，或设备名称/实体含 `haier_`、`outwatertemp`、`gas_water`、`热水器`。
  - 识别后缀与角色键：
    - `heater.target_temp`：`number.*_targettemp` 或 `water_heater.*`（支持 30~65°C 精准 1°C 步进调节）
    - `heater.out_temp`：`sensor.*_outwatertemp`（实时出水温度）
    - `heater.in_temp`：`sensor.*_inwatertemp`（实时进水温度）
    - `heater.flame`：`binary_sensor.*_flamestatus`（燃烧/加热中状态）
    - `heater.flow`：`binary_sensor.*_flowstatus`（水流/用水中状态）
    - `heater.power`：`switch.*_onoffstatus`（热水器总开关）
    - `select.*_scourstate` / `select.*`（水洗/零冷水等模式选择）
  - **内置降噪过滤**：自动屏蔽 `datedd/datemm/dateyy/timehh/timemm/week/prtlversion/ratedpower` 等无用调试字段。

#### 4.4.2 洗衣机 / 洗烘一体机（推荐：`Xiaomi Miot Auto` / `Xiaomi Home`）
- **插件配置**：接入米家/云米洗衣机设备后，保留运行状态、剩余时间传感器、程序模式 `select`、暂停/开始 `button` 实体。
- **自动识别特征与核心角色（`washer`）**：
  - 分类命中特征：含 `洗衣机`/`洗烘`/`washer`/`mibx`，或同时存在 `_run_status` 与 `_left_time`。
  - 识别后缀与角色键：
    - `washer.run_status`：`*_run_status` / `*_washer`（映射状态 `washing/rinsing/spinning/drying/idle/delay/paused`）
    - `washer.left_time`：`*_left_time` / `*_remaining_time`（支持「剩 N 分钟暂停并叫小爱加消毒液」自动化联动！）
    - `washer.mode`：`select.*mode*`（洗涤程序切换）
    - `washer.pause`：`button.*_pause`（暂停键）
    - `washer.start`：`button.*_start_wash`（启动/继续键）
    - `washer.power`：`switch.*_switch_status`（电源开关）
  - **主动提醒**：当 `rawState` 从运行态切回 `idle/standby/off/finish` 时，自动弹窗 + 小爱播报提示晾晒衣物。

#### 4.4.3 卫生间浴霸（推荐：`Xiaomi Miot Auto` / `Xiaomi Home`）
- **插件配置**：接入智能浴霸（如青果 `zinguo` / 米家 / Yeelight 等），确保暖风、吹风、换气、照明及浴室温度传感器均已启用。
- **自动识别特征（`yuba`）**：
  - 含 `浴霸`/`yuba`/`bath_heater`/`zinguo`，或同时存在 `heating` 与 (`ventilation` 或 `blow`) 实体。
  - 重点实体功能：`switch.*_heating` / `*_heating_2`（暖风 1/2 档）、`switch.*_blow`（吹风）、`switch.*_ventilation`（换气）、`light.*`（浴霸照明）、`sensor.*_temperature`（浴室实时温度）、`select.*_link`（浴霸联动选项）。
  - **一键联动场景**：FramePad 内置「洗澡准备」快捷按钮，可一键打开热水器预设 42°C + 开启浴霸暖风 + 小爱播报预热提醒。

#### 4.4.4 厨房净烟机 · 燃气灶（推荐：`Xiaomi Miot Auto` / `Xiaomi Home`）
- **插件配置**：接入米家/纯米/智米净烟机与燃气灶联动套装（如 `cykj` 型号系列），开启开关、风速、照明、PM2.5、左右灶具状态与烟灶联动开关。
- **自动识别特征（`kitchen_stove`）**：
  - 含 `净烟机`/`油烟机`/`燃气灶`/`cooktop`/`cykj`/`left_stove`/`right_stove`。
  - 重点实体：`switch.*_on_p_2_1`（主开关）、`fan.*`（风量调节）、`light.*`（烟机照明）、`*left_stove_level` / `*right_stove_level`（左右灶火力）、`*pm2*density*`（厨房 PM2.5 监测）、`*hood_stove_switch`（烟灶联动状态）。

#### 4.4.5 3D 打印机与环境电器（`Bambu Lab` + 空净/加湿器）
- **3D 打印机集成**：HACS **Bambu Lab (`ha-bambulab`)** 集成（支持拓竹 A1 等本地/云端接入）。
  - 识别特征：`_print_status`、`_print_progress`、`_remaining_time`、`_nozzle_temperature`、`_bed_temperature`、`_task_name`。
  - **主动提醒**：当 `_print_status` 从 `running/printing` 变为 `finish/finished/idle` 时，自动提示取件并可触发小爱播报。
- **空气净化器 / 加湿器**：米家空净/加湿器（如 `zhimi` 系列），自动关联 `fan.*` 与 `*pm25*` 传感器。

---

### 4.5 路由网络与 UPS 电源监控集成

#### 4.5.1 UPS 电源监控：`NUT (Network UPS Tools)`
- **插件配置**：
  1. 在 NAS（QNAP / 群晖）开启 UPS 网络服务器模式，或独立部署 `nut-server`。
  2. 在 HAOS 添加内置 **Network UPS Tools (NUT)** 集成，指向 NAS IP 与端口（默认 `3493`）。
- **识别特征与告警**：
  - `platform == "nut"` 或实体前缀含 `qnapups` / `ups`。
  - 核心读取 `sensor.*_status*`（检测 `OB` / `Disch` 判断是否切到电池供电）、`*_battery_charge*`（电量%）、`*_load*`（负载%）、`*_output_voltage`（电压 V）。
  - 当 UPS 从 `online` 切至 `on_battery` 时触发最高级 `urgent` 停电弹窗告警。

#### 4.5.2 路由器与旁路由监控：`iKuai`（爱快） & `pfSense`
- **推荐插件**：HACS **iKuai** 集成（`ikuai`）、**pfSense (`hass-pfsense`)** 集成。
- **FramePad 读取的关键实体**：
  - **iKuai**：`sensor.*ikuai_wan_ip`、`sensor.*ikuai_wan_uptime`、`sensor.ikuai_upload`、`sensor.ikuai_download`、`button.ikuai_reconnect_wan`（可在平板上点击一键重连 WAN）。
  - **pfSense**：`*_wan_status*`、`*_langw_status*`、多网关状态矩阵 `sensor.*_gateway_<name>_status_2`（配合 `*_delay_2` 延迟 ms 与 `*_loss_2` 丢包率%）。
- **多路由/旁路由健康判定配置技巧**：
  - 若家庭采用「iKuai 主路由拨号 + pfSense 旁路由」架构，pfSense 自身的 WAN 虚拟口可能显示未直连或仅做内网网关；FramePad 默认优先判断 `iKuai WAN IP` 是否在线。
  - 若你的主力路由是其他插件（如 OpenWrt / AsusWRT / 爱快其他命名），可在「自学习引擎」中将该实体绑定为 **`network.wan_monitor`** 角色，避免家庭网络被误判为异常。

---

### 4.6 手机推送、语音助手（Assist）与持久化自动化

1. **手机通知推送（`Home Assistant Companion App`）**：
   - 在家庭成员手机安装官方 Home Assistant App 并登录 HAOS 后，系统自动生成 `notify.mobile_app_<device>` 实体。
   - FramePad 会自动过滤非人类可读的 Miot 伪通知实体（如 `*_set_ac_*`、`*_play_text`、`*_execute_text`、`*_sync_manual` 等），只列出真正的手机/设备通知目标供一键发送家庭留言。
2. **Assist 语音自然语言控制（`conversation`）**：
   - 确保 HAOS 设置「语音助手（Voice Assistants）」中至少启用一个默认中文对话管线，平板「小爱 · 情景」页即可直接输入中文命令通过 `/api/conversation/process` 控制 HAOS 全屋设备。
3. **跨平台「家电-小爱联动」持久化同步**：
   - 在平板端创建的条件触发类联动规则（如：`numeric_lte` 洗衣机剩余时间 ≤ 18 分钟 且 `guardEntityId` 运行中 → 暂停洗衣机 + 小爱播报加消毒液 + 小爱指令 + 持久通知 + `oneShot` 执行后自动停用防死循环），勾选「同步写入 HAOS」后，会调用 `POST /api/config/automation/config/framepad_<id>` 直接生成 HAOS 原生 Automation，即使平板重启或熄屏也能由 HAOS 服务端可靠执行。

---

### 4.7 全屋 2D / 3D 灯光户型图配置（`picture-elements` YAML）

FramePad 的「全屋 3D 立体控灯 / 2D 灯光平面」完全复用 Home Assistant 原生 Lovelace `picture-elements` 卡片语法，只需把 HA 仪表盘中编辑好的 YAML 粘贴到 FramePad 设置的 `haosFloorplanYaml` 中即可。

#### YAML 格式规范（脱敏模板）
```yaml
type: picture-elements
image: http://<HAOS_OR_SERVER_HOST>/local/floorplan/home_dark.png
elements:
  - type: image
    name: 客厅主灯
    entity: light.<living_room_main_light>
    tap_action:
      action: toggle
    state_image:
      'on': http://<HAOS_OR_SERVER_HOST>/local/floorplan/light_on.png
      'off': http://<HAOS_OR_SERVER_HOST>/local/floorplan/light_off.png
    style:
      top: 56%
      left: 26%
      width: 6%

  - type: image
    name: 餐厅吊灯
    entity: light.<dining_room_light>
    tap_action:
      action: toggle
    state_image:
      'on': http://<HAOS_OR_SERVER_HOST>/local/floorplan/light_on.png
      'off': http://<HAOS_OR_SERVER_HOST>/local/floorplan/light_off.png
    style:
      top: 32%
      left: 30%
      width: 5%
```

#### 配置注意点
1. **图片 URL 可达性**：如果底图放在 HAOS 的 `/config/www/` 目录下，YAML 中需填写平板可访问的完整 URL（如 `http://<HAOS_HOST>:8123/local/...png`），而非仅相对路径 `/local/...`，以确保脱离 HA WebView 仍可直接加载图片。
2. **灯具状态热切换与插件迁移兼容**：`FloorplanParser.resolveEntityId` 会检查 YAML 里的 `entity` 是否为 `unavailable`/`unknown`，若你升级或更换了集成（如从 `light.xxx_s_2` 变为 `light.xxx_s_2_light`），它会自动前缀匹配可用兄弟实体，无需立刻改 YAML。
3. **3D 模式兼容**：FramePad 会根据 `top` / `left` 百分比坐标将灯光图标投影到内置可 360° 旋转俯仰的 3D 房间平面之上；若使用自定义户型图，切换到界面顶部的「2D 平面」模式即可完美贴合你的自定义 `image` 底图。

---

## 五、更换 HAOS 插件后的「自发现与自学习」适配流程

当更换环境、新增全新品牌家电，或把集成从 `Xiaomi Miot` 切换为 `Xiaomi Home` / HomeKit / 涂鸦 / ESPHome 时，**无需修改或重编译 FramePad**，按以下步骤操作即可：

1. 在平板打开 **「家电精细操控 → 🧠 插件 · 自学习」** Tab，点击右上角 **「同步字段」**（触发重新拉取 `get_states`、3 个 Registry 及 `get_services`）。
2. 通过顶部 `platform` 过滤芯片（如 `xiaomi_home`、`xiaomi_miot`、`esphome`、`haier`、`nut`）或搜索框定位新设备。
3. 展开该设备卡片：
   - 点击 **「🏷 教它归类到专属面板」**，将其分配到对应分类（`heater` / `washer` / `yuba` / `kitchen_stove` / `printer_env` / `climate` / `cover_vacuum` / `plugs` / `xiaoai_ctrl` / `security_cam` / `ups`，或选 `ignored` 隐藏不需要的虚拟设备）。
   - 对于关键实体，可点击 **「📌 设暂停键 / 开始键 / 剩时 / 状态 / 出水温」** 绑定明确的角色（`roleBindings`）。
4. 学习结果保存于 `haosLearnedSchemaJson`，若开启 `serverSyncEnabled`，会自动上传到 `framepad-server`，同局域网的其他平板也会自动继承这套设备识别映射。

---

## 六、FramePad 侧完整 HAOS 配置字段速查表（脱敏）

下表列出 `FramePadConfig` 及 `framepad-server` 公共模板校验层支持的全部 HAOS 相关字段：

| 配置字段 | 类型 | 示例值（已脱敏） | 说明 |
|---|---|---|---|
| `haosBaseUrl` | String | `http://<HAOS_LAN_IP>:8123` | HAOS HTTP/HTTPS 基础地址（Client 会自动转换为 `ws://` 或 `wss://`） |
| `haosToken` | String | `<YOUR_LONG_LIVED_TOKEN>` | 长期访问令牌（可通过账号密码在设置弹窗自动签发） |
| `haosEntityIds` | String (CSV) | `light.<id1>,climate.<id2>` | 底部快捷控制栏固定展示的实体 ID 列表（支持 `climate/light/fan/switch/scene/script`） |
| `haosTempEntityId` | String | `sensor.<room_temp>` | 室内主温度传感器（留空则自动挑选首个室内 `temperature` 传感器） |
| `haosHumidityEntityId` | String | `sensor.<room_humidity>` | 室内湿度传感器（留空则自动匹配首个 `humidity` 传感器） |
| `haosOutdoorTempEntityId` | String | `sensor.<outdoor_temp>` | 室外温度传感器（用于温湿度曲线对比；留空时按名称含“室外”匹配） |
| `haosWeatherEntityId` | String | `weather.<city_weather>` | 天气预报主实体（留空时自动挑选首个在线 `weather.*`） |
| `haosOccupancyEntityId` | String | `binary_sensor.<room_presence>` | 人体存在/移动传感器（控制无人息屏/夜间时钟/相册无人暂停） |
| `haosDoorbellEntityId` | String | `binary_sensor.<doorbell_motion>` | 门铃或玄关移动触发实体（触发时弹出首个 `camera.*` 30 秒） |
| `haosProactiveAlerts` | Boolean | `true` | 是否开启洗衣完成、3D 打印完成、UPS 停电、下雨未关窗主动提醒 |
| `haosChargerSwitchId` | String | `switch.<tablet_charger_plug>` | 平板充电防鼓包智能插座实体 ID |
| `haosFloorplanYaml` | String | 见 4.7 节模板 | HA Lovelace `picture-elements` YAML |
| `powerTopologyJson` | String (JSON) | `{"parents":{},"excluded":[]}` | 功率去重拓扑（指定母子插座上下级关系或排除重复统计实体） |
| `haosLearnedSchemaJson` | String (JSON) | `{"deviceCategoryOverrides":{},"roleBindings":{}}` | 跨插件自学习设备分类覆盖与核心实体角色绑定 |
| `applianceRulesJson` | String (JSON) | `[]` | 家电精细控制与小爱语音联动规则列表（支持本地倒计时与同步 HAOS Automation） |

---

## 七、快速排错清单

1. **温湿度曲线点开 `48h` / `72h` 显示无数据或很稀疏**：
   - 检查 HAOS `recorder:` 配置的 `purge_keep_days` 是否 ≥ 3 天，且确认对应 `sensor.*` 未被 `recorder.exclude` 排除。
2. **小爱只能语音播报，但「执行指令」无效**：
   - 确认集成已同步出 `text.<device>_execute_text_directive` 实体；在 HAOS「开发者工具 → 状态」搜索 `execute_text_directive` 确认其状态不是 `unavailable`。
3. **家庭网络状态误报异常**：
   - 检查是否有双路由/旁路由（例如 pfSense 旁路由的 WAN 虚口为 offline），在「自学习引擎」将实际承担主出口探测的传感器（如爱快 `ikuai_wan_ip` 或网关在线状态实体）绑定为 `network.wan_monitor`。
4. **功率总瓦数比实际偏高一倍**：
   - 通常是因为同一物理插排下既挂了总插排功率传感器又挂了分插孔功率传感器，或者同一品牌同时装了两套集成；可在「能源详情页 → 功率去重拓扑」建立父子映射或勾选排除。
5. **点击「同步到 HAOS 服务端自动化」失败**：
   - 检查 HAOS `configuration.yaml` 中是否存在 `automation: !include automations.yaml`，且所用的 HAOS 用户账号具备「管理员（Administrator）」权限。
