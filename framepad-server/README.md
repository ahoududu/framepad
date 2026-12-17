# FramePad Server（服务端一体化部署包）

将 FramePad 的所有服务端组件统一收拢在 `/opt/framepad-server` 下，提供**双 NAS SNMP 聚合探针**、**照片/视频索引与缩略图缓存服务**、**Nginx 反向代理生成**以及 **Web 控制台**，方便玩家在 Debian / Ubuntu / PVE LXC 中一键二次部署。

---

## 目录层级

```text
/opt/framepad-server/
├── install.sh                      # 一键安装 / 升级 / 旧版迁移脚本
├── uninstall.sh                    # 一键卸载脚本（支持 --purge 彻底清理）
├── requirements.txt                # Python 依赖（Pillow）
├── config/
│   ├── shared_config.py            # 公共配置读写模块
│   ├── config.example.json         # 默认脱敏配置模板
│   └── config.json                 # 实际生效配置（首次安装生成，升级保留）
├── services/
│   ├── admin_server.py             # 统一 Web 控制台（127.0.0.1:61211）
│   ├── nas_snmp_bridge.py          # 双 NAS SNMP -> Glances API v4 桥接（0.0.0.0:61208）
│   └── photo_server.py             # 照片/视频目录索引与缩略图缓存（127.0.0.1:61210）
├── static/
│   └── index.html                  # Web 控制台前端
├── deploy/
│   └── systemd/                    # systemd 单元模板（自动注入安装路径与 Python）
├── cache/
│   └── photos/                     # 索引清单与缩略图缓存（catalog.txt / meta.json / thumbs/）
└── logs/                           # 预留日志目录
```

---

## 一键安装（推荐）

适用系统：Ubuntu / Debian（含 PVE LXC 容器），需 `systemd` 与 `root` 权限。

```bash
# 1. 将本仓库的 framepad-server 目录复制到服务器（或 git clone 整个仓库）
sudo cp -r framepad-server /opt/framepad-server

# 2. 执行一键安装脚本
cd /opt/framepad-server
sudo bash install.sh
```

常用参数：
- `sudo bash install.sh --scan`：安装后立即扫描一次照片/视频目录。
- `sudo bash install.sh --with-glances`：顺带安装 `glances` 与 `lm-sensors`，用于可选的宿主机自身监控。
- `sudo bash install.sh --dir /data/framepad-server`：安装到自定义路径。
- `sudo bash install.sh --skip-apt`：跳过 `apt-get`（离线或已装好依赖时使用）。

---

## 部署后配置

安装完成后打开浏览器访问控制台（将 `<服务器IP>` 替换为实际 IP）：

- **管理控制台**：`http://<服务器IP>:61209/admin/`（或复用 80 端口时的 `http://<服务器IP>/framepad-admin/`）
- **NAS SNMP 探针（供平板 OMV/NAS 卡片填写）**：`http://<服务器IP>:61208`
- **相框照片源（供平板电子相框填写）**：`http://<服务器IP>:61209/photos.txt`

在 Web 控制台内即可可视化配置：
1. **NAS SNMP 聚合参数**：添加 OMV / 威联通 QTS / 通用 Linux SNMPv3/v2c 节点并一键测试采集；
2. **相框照片与视频目录**：配置宿主机挂载的照片/视频目录、缩略图质量与缓存上限，点击「保存全部参数并生效」自动更新 Nginx 配置并触发扫描。

---

## 日常运维命令

```bash
# 查看服务状态
systemctl status framepad-admin framepad-nas-snmp framepad-photo-index framepad-photo-scan.timer

# 手动触发一次照片全量扫描
systemctl start framepad-photo-scan.service

# 查看日志
journalctl -u framepad-admin -u framepad-nas-snmp -u framepad-photo-index -n 100 -f

# 卸载（默认保留 config.json 与缓存；加 --purge 彻底删除）
sudo bash /opt/framepad-server/uninstall.sh
```
