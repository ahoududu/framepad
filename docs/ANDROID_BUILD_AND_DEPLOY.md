# FramePad Android 编译、打包、调试与 GitHub 发布规范

> 本文档沉淀自同开发机（Windows）Android 工程 `bluetooth-headset-assistant` 已实测验证的工具链基线、Release R8 混淆、PowerShell 5.1 打包避坑、GitHub Actions CI、真机 ADB 调试及 GitHub Release 自动发布全流程，供 `framepad/android-app` 工程直接复用。
>
> 注：目前 `framepad` 仓库尚未生成 `android-app/` 与 `.github/workflows/` 代码骨架，下文涉及的工程文件与 CI 配置为**拟建标准模板**。

---

## 1. 开发环境与工具链基线

### 1.1 本机环境要求（Windows PowerShell 5.1）
| 组件 | 版本 / 路径 | 说明 |
| :--- | :--- | :--- |
| **JDK** | **JDK 19**（`C:\Program Files\Java\jdk-19.0.1`，`19.0.1`） | Gradle 构建进程运行环境；模块源码与 Kotlin 字节码编译目标为 **JVM 17**（`JavaVersion.VERSION_17` / `JvmTarget.JVM_17`） |
| **Android SDK** | `D:\soft\AndroidSdk` | 本机已安装 `platforms/android-34`、`platforms/android-36` 与 `build-tools/34.0.0`、`36.0.0`；`adb.exe` 位于 `D:\soft\AndroidSdk\platform-tools\adb.exe`（`1.0.41`） |
| **Gradle Wrapper** | `9.1.0`（`gradle-9.1.0-bin.zip`） | 开启 `validateDistributionUrl=true` 与 `distributionSha256Sum` 校验 |
| **AGP / Kotlin** | AGP `9.0.1` / Kotlin `2.3.20` | 搭配 `compose-compiler`（`org.jetbrains.kotlin.plugin.compose`）与 `kotlin-serialization` 插件 |
| **Compose & 基础库** | Compose BOM `2026.03.01` | Core KTX `1.18.0`、Activity Compose `1.13.0`、Lifecycle `2.10.0`、DataStore `1.1.4`、Coroutines `1.10.2`、Serialization JSON `1.8.1` |
| **Target / Min SDK** | `compileSdk = 36`、`targetSdk = 36`、`minSdk = 28` | 基线工程为 `minSdk = 29`，FramePad 调低至 `minSdk = 28` 以兼容 SM-T510 出厂 Android 9.0（实机已 OTA 升级至 Android 11，完整实测配置见 1.3） |
| **本机 Shell 环境** | **Windows PowerShell 5.1** | 不支持 bash 的 `&&` / `||`；命令串联必须用 `;` 并检查 `$LASTEXITCODE`；且本机**未全局安装 `gh` CLI**，GitHub 发布改用 Git Credential Manager + REST API（详见第 6 节） |

> **工程包名统一约定**：在初始化 `android-app/app/build.gradle.kts` 时，先确定唯一 `applicationId`（例如 `com.framepad`），确保后文 ProGuard 规则、`AndroidManifest.xml`、外部广播 Action 与所有 `adb` 命令保持严格一致；如需同机共存 Debug 与正式签名 Release，可在 `debug` 构建类型追加 `applicationIdSuffix = ".debug"`。

### 1.2 工程级 Gradle 配置规范
- **`android-app/local.properties`**（禁止提交至 Git，Windows 下冒号与反斜杠均需转义）：
  ```properties
  sdk.dir=D\:\\soft\\AndroidSdk
  ```
- **`.gitignore` 必备忽略项**：
  `*.iml`、`.gradle`、`/local.properties`、`local.properties`、`/.idea`、`/build`、`.kotlin`、`/captures`、`.DS_Store`、`.externalNativeBuild`、`.cxx`、`*.jks`、`*.keystore`
- **`android-app/settings.gradle.kts`**：
  - `pluginManagement` 与 `dependencyResolutionManagement` 两处的 `google()` 仓库均建议配置 `includeGroupByRegex("androidx.*")`、`com\.android.*`、`com\.google.*`（注：Kotlin 字符串中正则反斜杠需转义），减少无关依赖探测耗时。
  - 使用 `RepositoriesMode.FAIL_ON_PROJECT_REPOS` 集中管理仓库，并引入 `org.gradle.toolchains.foojay-resolver-convention`（`1.0.0`）。
- **`android-app/gradle.properties`（编译加速与规范）**：
  ```properties
  org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
  org.gradle.caching=true
  org.gradle.configuration-cache=true
  android.useAndroidX=true
  kotlin.code.style=official
  android.nonTransitiveRClass=true
  ```

### 1.3 目标机型实测配置（SM-T510）

> 2026-12 经 USB `adb` 实机实测（序列号 `R52MC0WGTQX`）。该机 2019 年出厂 Android 9.0（`ro.product.first_api_level = 28`），当前已 OTA 升级至 **Android 11 / API 30**（One UI 3.1，固件构建于 2022-12）。

| 项目 | 实测值 | 对 FramePad 的约束 |
| :--- | :--- | :--- |
| 机型 | SM-T510（`gta3xlwifi`，Galaxy Tab A 10.1 2019 Wi-Fi 版） | 唯一目标机型 |
| SoC / CPU | Exynos 7904：6× Cortex-A53 @1.586GHz + 2× Cortex-A73 @1.768GHz | 看板类低负载足够，避免重计算 |
| GPU | Mali-G71（OpenGL ES 3.2） | Compose 界面渲染无压力 |
| 内存 | 3GB（`MemTotal` 2.9GB，后台空闲时可用约 1.2GB） | Coil 必须下采样解码，控制图片缓存总量 |
| 存储 | 32GB（`/data` 分区 25G，实测剩余 15G） | 充裕 |
| 屏幕 | 1200×1920，物理密度 240（用户覆写 320） | 按 FHD 竖屏设计，不写死密度 |
| 系统 | Android 11 / API 30 | 高于 `minSdk = 28`；5.3 节按 9–11 兼容边界实现 |
| ABI | **armeabi-v7a（32 位）** | 引入原生 so 必须含 v7a 版本；纯 JVM 依赖（OkHttp / Coil / smbj）不受影响 |
| 电池 | 约 6150mAh（标称），实测充电计数 4236mAh @70% | 长期挂机场景依赖 USB 常驻供电 + 亮度调度 |

---

## 2. 应用构建优化、R8 混淆与签名策略

### 2.1 `app/build.gradle.kts` 关键配置
1. **构建特性裁剪**：
   ```kotlin
   buildFeatures {
     compose = true
     buildConfig = true
     aidl = false
     shaders = false
   }
   ```
2. **资源冲突排除**：
   ```kotlin
   packaging {
     resources {
       excludes += "/META-INF/{AL2.0,LGPL2.1}"
     }
   }
   ```
3. **环境变量注入签名（严禁明文密码或 Keystore 入库）**：
   - 在 `signingConfigs` 中检测 `ANDROID_KEYSTORE_PATH` 环境变量：
     - 若已配置，读取 `ANDROID_KEYSTORE_PATH`、`ANDROID_KEYSTORE_PASSWORD`、`ANDROID_KEY_ALIAS`、`ANDROID_KEY_PASSWORD` 创建 `release` 签名配置。
     - 若未配置（如 CI 默认无私钥环境），自动回退生成 `app-release-unsigned.apk`，仍可完整验证 R8 混淆与资源压缩。
4. **Release 构建类型**：
   ```kotlin
   buildTypes {
     release {
       isMinifyEnabled = true
       isShrinkResources = true
       proguardFiles(
         getDefaultProguardFile("proguard-android-optimize.txt"),
         "proguard-rules.pro"
       )
       signingConfigs.findByName("release")?.let { signingConfig = it }
     }
   }
   ```

### 2.2 ProGuard / R8 保留规则（`app/proguard-rules.pro`）
开启 `isMinifyEnabled = true` 后，结合 FramePad 目录规划（模型分布在 `pc` / `pve` / `omv` / `haos` / `calendar` / `settings` 等子包，而非单一 `data.model` 包），规则需按全业务根包覆盖：

```proguard
# 1. Kotlin Serialization 运行时、伴生 $serializer 与所有子包数据模型（不可只保单一 data.model 包）
-keepattributes *Annotation*,InnerClasses,Signature,EnclosingMethod
-keepclasseswithmembers,includedescriptorclasses class com.framepad.** {
    public *;
    synthetic *;
}
-keep,includedescriptorclasses @kotlinx.serialization.Serializable class com.framepad.** { *; }
-keepclassmembers @kotlinx.serialization.Serializable class com.framepad.** { *; }
-keepclassmembers enum com.framepad.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# 2. Manifest 注册的 Android 四大组件与桌面小组件
-keep public class * extends android.app.Application
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.appwidget.AppWidgetProvider
```

- **三方库实测校验要点**：
  - 引入 `OkHttp`（含 PVE `:8006` 自签 HTTPS 信任链、HAOS `:8123` / PC `:19800` WebSocket）、`Coil`（自定义 `Fetcher`）及可选 `smbj`（含 `BouncyCastle` / `ASN.1` 反射加载加密套件）时，务必使用 `app-release-unsigned.apk`（自签名或 `apksigner` 签名后）实机回归网络、图片下采样解码与 SMB 读取，根据 R8 警告按需补充 `-dontwarn` 与 `-keep`，并保留 `app/build/outputs/mapping/release/` 用于堆栈反混淆。

---

## 3. 本地全量校验与打包命令（含 Windows 避坑）

### 3.1 Windows `zip-cache` 文件锁坑与标准脚本
在本机 Windows 实测中，若单条命令串联构建或复用 Configuration Cache 后连续运行 `:app:packageDebug` / `:app:packageRelease`，AGP 常因 `zip-cache\javaResources0` 被映射区域占用而失败：
> `请求的操作无法在使用用户映射区域打开的文件上执行。`

**本机验证稳定的标准执行方式**（在 `android-app/` 目录下的 Windows PowerShell 5.1 运行）：
1. 始终先注入 `JAVA_HOME` 与 `ANDROID_HOME`（避免误用系统默认 JDK）。
2. 使用 `;` 与 `if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }` 串联步骤（**禁止使用 bash 的 `&&`**）。
3. 每次执行 `assembleDebug` / `assembleRelease` 前清理对应 `package*` 增量目录与旧 APK 目录，并附加 **`--max-workers=1`**。

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-19.0.1'
$env:ANDROID_HOME = 'D:\soft\AndroidSdk'

.\gradlew.bat testDebugUnitTest --no-daemon --console=plain
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

.\gradlew.bat lintDebug --no-daemon --console=plain
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Remove-Item -Recurse -Force -ErrorAction SilentlyContinue 'app\build\intermediates\incremental\packageDebug', 'app\build\outputs\apk\debug'
.\gradlew.bat assembleDebug --no-daemon --console=plain --max-workers=1
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Remove-Item -Recurse -Force -ErrorAction SilentlyContinue 'app\build\intermediates\incremental\packageRelease', 'app\build\outputs\apk\release'
.\gradlew.bat assembleRelease --no-daemon --console=plain --max-workers=1
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
```

### 3.2 常见构建产物与报告真实路径
| 产物 / 报告 | 路径 | 说明 |
| :--- | :--- | :--- |
| **Debug APK** | `app/build/outputs/apk/debug/app-debug.apk` | 使用调试密钥签名，可直接 `adb install -r` 装机测试 |
| **Release APK** | `app/build/outputs/apk/release/app-release-unsigned.apk`（或已签名 APK） | 开启 R8 代码压缩与资源裁剪的最终交付包 |
| **R8 Mapping** | `app/build/outputs/mapping/release/` | 混淆映射表，定位 Release 崩溃必需 |
| **单元测试 XML** | `app/build/test-results/testDebugUnitTest/TEST-*.xml` | 含精确 `tests` / `failures` / `errors` / `skipped` 计数 |
| **单元测试 HTML** | `app/build/reports/tests/testDebugUnitTest/index.html` | 浏览器可视化报告 |
| **Lint 报告** | `app/build/reports/lint-results-debug.html` 与 `lint-results-debug.xml` | 静态检查 HTML 与机器可读 XML（可统计 Error/Warning 数） |

---

## 4. CI 自动化流水线（GitHub Actions）

在拟建 `.github/workflows/android-ci.yml` 中，监听 `push` / `pull_request`（`main` / `master` 分支）：
1. **运行环境**：`ubuntu-latest` + `actions/setup-java@v4`（`distribution: temurin`, `java-version: '19'`）+ `android-actions/setup-android@v3`。
2. **Gradle 缓存**：使用 `actions/cache@v4` 缓存 `~/.gradle/caches` 与 `~/.gradle/wrapper`，Key 绑定 `**/*.gradle*`、`**/gradle/wrapper/gradle-wrapper.properties`、`**/libs.versions.toml`。
3. **执行脚本**（Linux 宿主无 Windows `zip-cache` 映射锁问题，可直接单条执行）：
   ```bash
   chmod +x gradlew
   ./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease --no-daemon --stacktrace
   ```
4. **归档报告与包（`if: always()`）**：建议一并上传以下路径，保证失败时也能定位精确用例和 Lint 项：
   - `app/build/reports/tests/`
   - `app/build/test-results/testDebugUnitTest/`
   - `app/build/reports/lint-results-debug.html`
   - `app/build/reports/lint-results-debug.xml`
   - `app/build/outputs/mapping/release/`
   - `app/build/outputs/apk/debug/app-debug.apk`
   - `app/build/outputs/apk/release/app-release-unsigned.apk`

---

## 5. 真机部署、ADB 调试与桌面常驻运维

### 5.1 安装、多设备选择与签名切换
- **ADB 路径与多设备**：若终端未配置 `PATH`，使用 `$adb = 'D:\soft\AndroidSdk\platform-tools\adb.exe'`。同时连有多台设备（例如主力手机 + SM-T510 平板，实测序列号 `R52MC0WGTQX`）时，先用 `& $adb devices -l` 确认序列号或无线端口，全部命令显式加 `-s <serial>`：
  ```powershell
  $adb = 'D:\soft\AndroidSdk\platform-tools\adb.exe'
  & $adb -s <serial> install -r app\build\outputs\apk\debug\app-debug.apk
  ```
- **无线调试（Android 11+ mDNS 自动发现）**：开发机连无线测试机时无需查路由器 IP，可通过以下方式快速配对连接：
  ```powershell
  & $adb mdns services
  & $adb pair <ip>:<pair_port> <6位配对码>
  & $adb connect <ip>:<connect_port>
  ```
- **签名切换注意**：从 Debug 包切换为正式签名 Release 包（或更换签名证书）时，若未使用 `applicationIdSuffix ".debug"`，必须先执行 `& $adb -s <serial> uninstall com.framepad` 再安装，否则报 `INSTALL_FAILED_UPDATE_INCOMPATIBLE`。

### 5.2 安装后冷启动与 Logcat 验错标准流程
每次发包或修 Bug 装机后，按以下三步验真运行状态与 UI：
```powershell
& $adb -s <serial> logcat -c
& $adb -s <serial> shell am start -W -n com.framepad/.MainActivity
Start-Sleep -Seconds 3
& $adb -s <serial> logcat -d -v time '*:E' | Select-String -Pattern 'framepad|AndroidRuntime|FATAL' | Select-Object -Last 30
# 可选：截取真机当前画面回传排查 UI/小组件样式
& $adb -s <serial> exec-out screencap -p > docs\screenshots\live.png
```
*(注：Windows 下也可使用 `[System.IO.File]::WriteAllBytes` 或流重定向确保 `screencap -p` 不受 PowerShell 编码污染；更稳妥的做法是先 `adb shell screencap -p /sdcard/live.png` 再 `adb pull /sdcard/live.png` 并 `adb shell rm /sdcard/live.png`，避免 CRLF 换行破坏 PNG 文件头！)*

### 5.3 升级后恢复、开机自启与双端系统版本兼容
- **`BootCompletedReceiver`（`android:priority="999"`）**：在 `AndroidManifest.xml` 中同时监听 `android.intent.action.BOOT_COMPLETED` 与 `android.intent.action.MY_PACKAGE_REPLACED`，保证设备重启及 `adb install -r` 热更新后自动恢复前台亮度调度/保活服务。
- **Android 9–11（SM-T510）与 Android 14+（`targetSdk = 36`）兼容边界**（实机实测已为 Android 11 / API 30，见 1.3）：
  1. 在 `targetSdk = 36` 下，即使主要目标平板运行 Android 9–11，凡注册前台 `Service` 也**必须**同时声明细分权限（如 `FOREGROUND_SERVICE_DATA_SYNC` / `FOREGROUND_SERVICE_CONNECTED_DEVICE`）并在 `<service>` 上填写 `android:foregroundServiceType="..."`，否则在高版本测试机上会触发 `MissingForegroundServiceTypeException`。
  2. Android 10+ 起后台 `BroadcastReceiver` 禁止直接拉起 `Activity` 弹窗，开机/升级恢复应以 `startForegroundService()` 启动后台守护；若配置为桌面 Launcher（`HOME` / `DEFAULT`），重启按系统桌面入口拉起界面。
  3. Android 13+ 建议在应用内引导授予 `POST_NOTIFICATIONS`，确保前台常驻通知可见。

### 5.4 USB 有线兜底与系统白名单
- **USB `adb reverse` 通道（含实测步骤）**：平板 Type-C 连接 Windows PC 后，`adb reverse` 将 PC 侧 19800 端口反向映射到平板侧 `127.0.0.1:19800`，使平板经 USB 线直连 PC WebSocket，绕开 Wi-Fi 波动。`pc-agent` 检测对应 `-s <serial>` 设备上线后执行：
  ```powershell
  adb -s <serial> reverse tcp:19800 tcp:19800
  ```
  **实测验证步骤**（2026-12 于 SM-T510 `R52MC0WGTQX` + Windows PC 全流程验证通过）：
  1. PC 侧准备 19800 端口监听方（首选 `pc-agent`；未就绪时可用任意最小监听脚本临时顶替）。映射建立不依赖 PC 侧端口已有监听，顺序无要求；无监听方时映射照样能建立，仅设备侧实际连接会失败。
  2. 建立映射并确认：
     ```powershell
     & $adb -s R52MC0WGTQX reverse tcp:19800 tcp:19800
     # 成功回显：19800
     & $adb -s R52MC0WGTQX reverse --list
     # 预期输出：UsbFfs tcp:19800 tcp:19800
     ```
  3. 平板侧连通性实测（设备自带 toybox `nc`，**必须加 `-q SECONDS`**：`nc` 在 stdin EOF 后默认立即退出，会收不到应答；先 `printf` 一条数据可同时验证上行链路）：
     ```powershell
     & $adb -s R52MC0WGTQX shell "printf 'ping\n' | nc -q 2 127.0.0.1 19800"
     # 预期输出 PC 监听方的应答（实测 reverse-ok）；无任何输出 = 映射未建立或 PC 侧 19800 无监听
     ```
  4. 验证完毕移除映射：
     ```powershell
     & $adb -s R52MC0WGTQX reverse --remove tcp:19800
     ```
  **注意**：reverse 映射与当次 USB 传输会话绑定，拔线、平板重启或 `adb` 断开重连后即失效，`pc-agent` 必须监听设备插拔事件自动重跑建立命令。临时监听脚本如用 `node -e` 内联编写，PowerShell 5.1 会吃掉内层双引号导致启动即崩（`SyntaxError`），应将脚本落盘后 `node xxx.js` 运行。
- **Doze 电池优化白名单与外部自动化**：
  ```powershell
  adb -s <serial> shell dumpsys deviceidle whitelist +com.framepad
  ```
  若需授予系统设置/特殊权限或外部广播联调，使用 `adb -s <serial> shell pm grant` 与 `adb -s <serial> shell am broadcast`；导出给第三方联动的 `BroadcastReceiver` 默认应受设置项开关保护（默认关闭）。

---

## 6. Git 提交、打标签与 GitHub Release 发布规范

### 6.1 发版前强制顺序
1. 在 `app/build.gradle.kts` 递增 `versionCode` 并更新 `versionName`（如 `1.3.1`），同步更新 `README.md` 的版本记录。
2. **先改版本号，再执行第 3 节全量测试 + Lint + Debug/Release 打包**，确保最终打包出来的 APK 内嵌版本号、R8 产物与即将创建的 Git Tag 完全一致。
3. 解析检查 `app/build/test-results/testDebugUnitTest/TEST-*.xml`（确认 `failures=0, errors=0, skipped=0`）及 `app/build/reports/lint-results-debug.xml`（确认 Error/Fatal = `0`）。
4. 提交变更、创建附注标签并推送：
   ```powershell
   git add -A
   git commit -m "chore: release vX.Y.Z"
   git tag -a vX.Y.Z -m "Release vX.Y.Z"
   git push origin main --follow-tags
   ```

### 6.2 无 `gh` CLI 环境下使用 GitHub REST API 自动发布（本机已验证）
本机未安装 `gh` 命令行工具，可直接通过 `git credential fill` 复用 Windows Git Credential Manager 中已登录的 GitHub 凭据，以 PowerShell `Invoke-RestMethod` 创建 Release 并上传双版本 APK（**不要把 Token 硬编码写入任何文件或仓库**）。

**两条本机实测必避的 PowerShell 5.1 陷阱**：
1. **中文 Release Notes 乱码问题**：`Invoke-RestMethod` 直接传中文字符串时 PowerShell 5.1 可能按默认编码发送；必须先 `ConvertTo-Json` 再用 `[System.Text.Encoding]::UTF8.GetBytes($payload)` 发送，并指定 `ContentType 'application/json; charset=utf-8'`。
2. **上传 URL 拼接错误问题**：GitHub 返回的 `upload_url` 末尾自带 `{?name,label}` 模板且 URL 中含 `?name=`；若写为 `"$uploadBase?name=..."`，PowerShell 可能把 `?` 当作变量名字符导致 `Invalid URI: The hostname could not be parsed`。务必直接用 Release ID 构造标准上传地址：
   `"https://uploads.github.com/repos/<owner>/<repo>/releases/$relId/assets?name=<ArtifactFileName>"`。

**标准发布脚本模板（按实际 `<owner>/<repo>` 与包名替换）**：
```powershell
$owner = 'ahoududu'
$repo  = 'framepad'
$tag   = 'v0.1.0'

$cred = ("protocol=https`nhost=github.com`n" | git credential fill)
$tok  = ($cred | Where-Object { $_ -match '^password=' }) -replace '^password=',''
$headers = @{
  Authorization = "Bearer $tok"
  Accept        = 'application/vnd.github+json'
  'User-Agent'  = 'framepad-release-script'
}

$debugApk = Get-Item 'app\build\outputs\apk\debug\app-debug.apk'
$relApk   = Get-Item 'app\build\outputs\apk\release\app-release-unsigned.apk'

$bodyText = @"
## FramePad $tag
...（更新亮点、单测/Lint/构建记录与附件说明）
"@

$payload = @{
  tag_name         = $tag
  target_commitish = 'main'
  name             = "$tag - FramePad"
  body             = $bodyText
  draft            = $false
  prerelease       = $false
} | ConvertTo-Json -Depth 4

$payloadBytes = [System.Text.Encoding]::UTF8.GetBytes($payload)
$release = Invoke-RestMethod -Method Post `
  -Uri "https://api.github.com/repos/$owner/$repo/releases" `
  -Headers $headers -ContentType 'application/json; charset=utf-8' -Body $payloadBytes

$relId = $release.id
$a1 = Invoke-RestMethod -Method Post `
  -Uri "https://uploads.github.com/repos/$owner/$repo/releases/$relId/assets?name=FramePad-$tag-debug.apk" `
  -Headers $headers -ContentType 'application/vnd.android.package-archive' -InFile $debugApk.FullName
$a2 = Invoke-RestMethod -Method Post `
  -Uri "https://uploads.github.com/repos/$owner/$repo/releases/$relId/assets?name=FramePad-$tag-release-unsigned.apk" `
  -Headers $headers -ContentType 'application/vnd.android.package-archive' -InFile $relApk.FullName

Write-Output ("Published: {0} | Assets: {1}, {2}" -f $release.html_url, $a1.name, $a2.name)
```
