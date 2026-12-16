# Kindle PW3 越狱与墨水屏信息屏项目知识库

> 设备：Kindle Paperwhite 3 (2015) WiFi，序列号 G090G10580960FGV，固件 5.16.2.1.1
> 项目：越狱永久化 → KUAL 自定义扩展（万年历 + NAS 实时相册）→ kindle-dash 信息屏架构（规划中）
> 本地资产：`E:\Backups\Kindle-PW3-20261211\`

---

## 1. 越狱概况

- **工具**：LanguageBreak（langpicker 漏洞，固件 ≤ 5.16.2.1.1 可用，**5.16.3+ 已修复，绝对禁止升级**）
- **触发路线**：本机实测"设置→语言切换"触发（post-Resell 的 OOBE picker 在此机型不触发）
- **永久化**：hotfix 语言变体（`Update_hotfix_languagebreak-zh-Hans-CN.bin`，O:\kindle 有 18 国语言版本），应用后界面=简体中文+桥接回归
- **OTA 阻断**：BinaryRenamer 扩展（KUAL 菜单 Block/Restore OTA）。菜单显示 **Restore = 当前已阻断**。阻断状态存于系统分区，用户分区清空和重启都不影响
- **退出托管模式**：`;demo` → 按右键 → 重启进正常模式
- **安全重启**：OTA 阻断状态下整机重启完全安全（boot 时无固件推送）

## 2. 资产清单

### PC 侧（E:\Backups\Kindle-PW3-20261211\）
| 目录/文件 | 内容 |
| --- | --- |
| jb-packages\ | LanguageBreak.tar.gz、kual-mrinstaller、KUAL coplate、BinaryRenamer.zip、koreader-kindle-legacy-v2026.07.1.zip（含校验和）|
| jb-packages\extracted\ | 各包解压产物（br\=BinaryRenamer、mrpi\=含 extensions+mrpackages、kual\、koreader\）|
| calendar\ | draw-calendar.ps1（GDI+ 绘制）、calendar-gen.js（lunar-javascript 数据）、images\（409 张原图）、images-final\（409 张显示格式）、extension\、batch-convert.ps1 |
| calendar\nas-album\ | photos.txt（71,567 条 URL 编码路径）、album 扩展 |
| *.ps1 | watch-copy.ps1 / poll-copy.ps1（Resell 后抢拷贝工具）|
| fb-*.b64 / fb-analyze*.js | 帧缓冲 dump 与像素分析工具（eips 调试用）|

### 设备侧（/mnt/us/）
- `extensions\`：calendar、nasalbum、BinaryRenamer、MRInstaller（各有 config.xml + menu.json + bin\）
- `koreader\` + `launchpad\`：KOReader v2026.07.1
- `mkk\`：桥接（;log 命令依赖它）
- `mrpackages\`：MRPI 安装包缓存（**每次恢复推送必须包含，易漏！**）

## 3. KUAL 自定义扩展开发要点

### 目录结构（缺一不可）
```
extensions/<name>/
├── config.xml    ← ★ 必须存在！KUAL 扫描器以此识别扩展，没有则整个文件夹被静默忽略
├── menu.json     ← 菜单定义（纯 ASCII；顶层 name 不能与其他扩展重复，重复会被去重隐藏）
└── bin/*.sh      ← 动作脚本
```

### config.xml 模板
```xml
<?xml version="1.0" encoding="UTF-8"?>
<extension>
  <information>
    <name>Calendar</name><version>1.0</version><author>me</author><id>Calendar</id>
  </information>
  <menus>
    <menu type="json" dynamic="true">menu.json</menu>
  </menus>
</extension>
```

### menu.json 项格式
```json
{"items":[{"name":"Calendar","priority":-1,"items":[
  {"name":"This Month","action":"./bin/calendar.sh","params":"month0","checked":true,"exitmenu":false,"refresh":false}
]}]}
```

## 4. eips 显示机制（本项目最硬核的知识结晶）

### 官方用法（5.16.2.1.1 实测）
```
eips [row] [col] [-h] string          # 文字（-h 高亮）
eips -g|-b image_path [-w wave -f -x x -y y -v]   # 图片（-g png / -b bitmap）
     -f 全刷（默认局部刷，残影元凶）    -w gc16/gl16/reagl/du 波形
     -x -y 像素定位                    -v 反色
eips -c                               # 清屏
eips -i                               # 打印 fb 信息
```

### 核心玄学（帧缓冲 dump 实测结论）
- **调色板 PNG（colorType=3）才能正确显示；真彩 PNG（colorType=6）解码错乱**（表现为横向拉伸、内容错位）
- **调色板 PNG 显示时横向固定放大 3 倍、纵向 1:1、无旋转**——fb dump 实测：标尺图 100px 网格间距 → fb 中 300px 整
- **可用配方**：画布 1072×1448（= 屏幕 8bpp 分辨率），内容横向压缩进**左侧 357px**（357×3≈1071 满屏），转 8bpp 索引色，`eips -c` 清屏后 `eips -f -g` 全刷显示
- fb 硬件参数：1072×1448 8bpp，xres_virtual=1088，yres_virtual=6144（4 个 panning 缓冲），rotate=3，物理 91×122mm，300 DPI，line_length=1088
- eips 的 stdout 消息会污染管道数据——脚本中所有 eips 调用加 `>/dev/null 2>&1`

### 调试方法
- `eips -i` 看 fb 参数；`base64 /dev/fb0` 经 SSH 拉回本地，node 做 RLE/直方图分析——**fb dump 是像素级真相，拍照有透视失真不可信**

## 5. SSH 与内容传输

- **KOReader 自带 dropbear**：端口 **2222**、root、无密码（`-R` 模式）；工具菜单 Start SSH server 启动
- **SSH 不持久**：每次重启后需手动 KUAL → KOReader → Tools → Start SSH server
- 公钥认证：`/mnt/us/koreader/settings/SSH/authorized_keys`（KOReader 设置页显示的路径）
- **PowerShell → ssh stdin 管道会损坏内容**（实测 'r' 字符丢失、行数膨胀）——**必须用 base64 管道**：
  ```powershell
  $b64=[Convert]::ToBase64String([IO.File]::ReadAllBytes($local))
  $b64 | ssh root@ip:port "base64 -d > /mnt/us/target"
  ```
  推送后 `wc -c` 比对字节数验证
- 非交互密码登录：`SSH_ASKPASS` + `SSH_ASKPASS_REQUIRE=force` 环境变量 + 输出空行的 askpass 脚本
- Windows OpenSSH 私钥权限报错：`icacls keyfile /inheritance:r /grant:r "$env:USERNAME:F"`

## 6. 框架与服务管理（5.16 固件）

- `/etc/init.d/` 是**空的**——服务管理已迁移到 **upstart**（`/etc/upstart/*.conf`）
- 状态查询：`initctl status framework`、`initctl list`
- **⚠️ 黑名单：`initctl restart framework` 会触发框架崩溃**（白屏 "collecting bug info"，无法自行恢复，只能整机重启）
- **从 eips 全屏图回到原生 UI 的可靠方法：电源键休眠 → 唤醒**（原生必然重绘，零风险）
- 整机重启：SSH `reboot` 即可（OTA 阻断时安全）

## 7. 万年历扩展（Calendar）架构

```
KUAL 菜单（7 项）→ calendar.sh → months.txt/days.txt 列表定位 → eips 显示 PNG
状态文件：cur.txt（当前月键）/ curday.txt（当前日键）
索引文件：months.txt（13 个月键）/ days.txt（396 个日键）
```
- **导航算法**：`grep -n` 定位当前键行号 ±1 → `sed -n Np` 取邻键——纯字符串操作，busybox 安全（**实测 `10#N` 进制语法和 `printf "%04d"` 在设备 shell 里不可用**）
- 菜单参数：month0 / month±1 / today0 / day±1 / back
- 图片管线：lunar-javascript 生成数据 → GDI+ 绘制 1072×1448 → batch-convert.ps1（左侧 357px 压缩 + 8bpp）→ 409 张 → tar+base64 一次推送（tar --format=ustar，设备 busybox tar 解包）

## 8. NAS 实时相册（NAS Album）

- 照片池：NAS `photo\归档\`，71,567 张 / 326.5GB，扫描生成 photos.txt（URL 编码、LF 行尾）
- 服务：NAS 上 `python3 -m http.server 8899`（systemd-run 常驻）
- album.sh：wget 按需拉取到 /tmp 缓存 → eips 显示；状态 idx.txt
- **待办**：显示配方需按 Calendar 同款修正（357px 嵌入 + 8bpp + -c/-f），JPEG 支持需实测（eips 官方用法只列了 -g png / -b bitmap）

## 9. 下一阶段：kindle-dash 架构（已立项）

```
[NAS 后端]（常驻 Python）
  /display.png   ← 状态机决定当前页（日历/相册/提醒）
  /calendar/*    ← 月历（409 张现成图直接复用）
  /album/*       ← 相册接口
  /agenda/*      ← 提醒页（events.txt → 渲染）

[Kindle 前端]
  kindle-dash 机制：定时拉取 /display.png 全屏显示 + suspend 省电
  cron 表达式可配刷新间隔
```
- 参考项目：**pascalw/kindle-dash**（1406★，Kindle 4 NT 原生，需适配 PW3 的 1072×1448）
- 提醒的可行形态：被动式常显（墨水屏特性）——日程数据由 PC/NAS 渲染进月历红点标记与详情页文字，定时换页
- 交互边界：eips 静态刷屏无触控回调；复杂交互走 KOReader（已验证 KOReader 打开 PNG 显示完美且支持翻页）

## 10. 事故与教训备忘

| 事故 | 根因 | 教训 |
| --- | --- | --- |
| 用户分区两次被清空 | update 失败后长按电源硬重启 | 恢复推送清单必须含 mrpackages |
| 框架白屏 collecting bug | `initctl restart framework` | 已入黑名单；恢复=整机重启 |
| 菜单扩展不显示 | 缺 config.xml | 排查第一步查 config.xml，别怀疑编码 |
| SSH 推送的脚本含乱码/路径缺字母 | PowerShell 管道编码破坏 | base64 管道 + wc -c 验证 |
| 图片拉伸/错位 | 真彩 PNG + eips 缩放玄学 | 调色板 PNG + 左 357px 配方 |
| watch 脚本中文乱码崩溃 | PS5.1 读 UTF-8 无 BOM 按 GBK | 脚本纯 ASCII 或写 BOM |
| 探测 No Media 反复失败 | USB 线材接触不良 | 物理层排查优先于脚本改写 |
