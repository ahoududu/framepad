#!/usr/bin/env bash
set -euo pipefail

INSTALL_DIR="${FRAMEPAD_HOME:-/opt/framepad-server}"
SKIP_APT=0
WITH_GLANCES=0
RUN_SCAN=0

usage() {
  cat <<'EOF'
FramePad Server 一键安装 / 迁移脚本

用法:
  sudo bash install.sh [选项]

选项:
  --dir <路径>       指定安装目录（默认: /opt/framepad-server）
  --skip-apt         跳过 apt-get 系统依赖安装
  --with-glances     额外安装 glances 与 lm-sensors（用于可选宿主机监控）
  --scan             安装完成后立即执行一次全量照片/视频扫描
  -h, --help         显示帮助信息
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --dir)
      INSTALL_DIR="${2:?missing path for --dir}"
      shift 2
      ;;
    --skip-apt)
      SKIP_APT=1
      shift
      ;;
    --with-glances)
      WITH_GLANCES=1
      shift
      ;;
    --scan)
      RUN_SCAN=1
      shift
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      echo "未知参数: $1" >&2
      usage
      exit 1
      ;;
  esac
done

if [[ $EUID -ne 0 ]]; then
  echo "[错误] 请使用 root 权限运行: sudo bash $0" >&2
  exit 1
fi

if ! command -v systemctl >/dev/null 2>&1; then
  echo "[错误] 未检测到 systemd (systemctl)，当前脚本仅支持 systemd 系统。" >&2
  exit 1
fi

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
INSTALL_DIR="${INSTALL_DIR%/}"

log() { echo "[framepad-install] $*"; }

# 1. 安装系统依赖
if [[ $SKIP_APT -eq 0 ]] && command -v apt-get >/dev/null 2>&1; then
  PKGS=()
  command -v python3 >/dev/null 2>&1 || PKGS+=(python3)
  python3 -c "from PIL import Image" >/dev/null 2>&1 || PKGS+=(python3-pil)
  command -v snmpwalk >/dev/null 2>&1 || PKGS+=(snmp)
  command -v nginx >/dev/null 2>&1 || PKGS+=(nginx)
  if [[ $WITH_GLANCES -eq 1 ]] && ! command -v glances >/dev/null 2>&1; then
    PKGS+=(glances lm-sensors)
  fi
  if [[ ${#PKGS[@]} -gt 0 ]]; then
    log "安装系统依赖: ${PKGS[*]}"
    export DEBIAN_FRONTEND=noninteractive
    apt-get update -qq
    apt-get install -y "${PKGS[@]}"
  else
    log "系统依赖已满足，跳过 apt-get"
  fi
fi

# 2. 停用已有的 FramePad systemd 单元以便平滑迁移
UNITS=(
  framepad-admin.service
  framepad-nas-snmp.service
  framepad-photo-index.service
  framepad-photo-scan.timer
  framepad-photo-scan.service
)
for u in "${UNITS[@]}"; do
  if systemctl is-active --quiet "$u" 2>/dev/null; then
    log "停止旧服务: $u"
    systemctl stop "$u" || true
  fi
done

# 3. 同步项目文件到 INSTALL_DIR（不覆盖 config.json / cache / logs）
mkdir -p "$INSTALL_DIR"/{config,services,static,deploy/systemd,cache/photos,logs}
if [[ "$SCRIPT_DIR" != "$INSTALL_DIR" ]]; then
  log "同步服务端文件到 $INSTALL_DIR"
  cp -f "$SCRIPT_DIR/install.sh" "$INSTALL_DIR/install.sh"
  cp -f "$SCRIPT_DIR/uninstall.sh" "$INSTALL_DIR/uninstall.sh"
  cp -f "$SCRIPT_DIR/README.md" "$INSTALL_DIR/README.md"
  cp -f "$SCRIPT_DIR/requirements.txt" "$INSTALL_DIR/requirements.txt"
  cp -f "$SCRIPT_DIR/config/__init__.py" "$INSTALL_DIR/config/__init__.py"
  cp -f "$SCRIPT_DIR/config/shared_config.py" "$INSTALL_DIR/config/shared_config.py"
  cp -f "$SCRIPT_DIR/config/config.example.json" "$INSTALL_DIR/config/config.example.json"
  cp -rf "$SCRIPT_DIR/services/." "$INSTALL_DIR/services/"
  cp -rf "$SCRIPT_DIR/static/." "$INSTALL_DIR/static/"
  cp -rf "$SCRIPT_DIR/deploy/." "$INSTALL_DIR/deploy/"
fi

chmod +x "$INSTALL_DIR/install.sh" "$INSTALL_DIR/uninstall.sh" "$INSTALL_DIR/services/"*.py

# 4. 确定 Python 运行时（优先系统 python3，缺失 Pillow 时自动回退到 venv）
PYTHON_BIN="$(command -v python3)"
if ! "$PYTHON_BIN" -c "from PIL import Image" >/dev/null 2>&1; then
  log "系统 Python 缺少 Pillow，创建虚拟环境 $INSTALL_DIR/venv"
  if [[ ! -x "$INSTALL_DIR/venv/bin/python3" ]]; then
    "$PYTHON_BIN" -m venv "$INSTALL_DIR/venv"
  fi
  "$INSTALL_DIR/venv/bin/pip" install --quiet --upgrade pip
  "$INSTALL_DIR/venv/bin/pip" install --quiet -r "$INSTALL_DIR/requirements.txt"
  PYTHON_BIN="$INSTALL_DIR/venv/bin/python3"
fi
log "使用 Python 运行时: $PYTHON_BIN"

# 5. 迁移旧版配置与缓存（兼容从 /etc/framepad、/var/cache/framepad-photos、/usr/local/bin 升级）
if [[ ! -f "$INSTALL_DIR/config/config.json" ]]; then
  if [[ -f /etc/framepad/config.json ]]; then
    log "迁移旧配置 /etc/framepad/config.json -> $INSTALL_DIR/config/config.json"
    cp -a /etc/framepad/config.json "$INSTALL_DIR/config/config.json"
    chmod 600 "$INSTALL_DIR/config/config.json"
    if [[ ! -e /etc/framepad.migrated.bak ]]; then
      mv /etc/framepad /etc/framepad.migrated.bak
    else
      mv /etc/framepad "/etc/framepad.migrated.$(date +%Y%m%d%H%M%S).bak"
    fi
  else
    log "初始化默认配置 $INSTALL_DIR/config/config.json"
    cp "$INSTALL_DIR/config/config.example.json" "$INSTALL_DIR/config/config.json"
    chmod 600 "$INSTALL_DIR/config/config.json"
  fi
fi

if [[ -d /var/cache/framepad-photos && ! -L /var/cache/framepad-photos ]]; then
  if [[ ! -f "$INSTALL_DIR/cache/photos/catalog.txt" ]] && [[ -n "$(ls -A /var/cache/framepad-photos 2>/dev/null || true)" ]]; then
    log "迁移旧缓存 /var/cache/framepad-photos -> $INSTALL_DIR/cache/photos"
    shopt -s dotglob nullglob
    mv /var/cache/framepad-photos/* "$INSTALL_DIR/cache/photos/" || cp -a /var/cache/framepad-photos/. "$INSTALL_DIR/cache/photos/"
    shopt -u dotglob nullglob
  fi
  rmdir /var/cache/framepad-photos 2>/dev/null || true
fi

# 清理旧版分散在 /usr/local/bin 和 /opt/framepad-server 根目录的遗留文件
rm -f /usr/local/bin/framepad-nas-snmp.py /usr/local/bin/framepad-photo-server.py
rm -f /usr/local/bin/__pycache__/framepad-nas-snmp.*.pyc /usr/local/bin/__pycache__/framepad-photo-server.*.pyc
rm -f "$INSTALL_DIR/admin_server.py" "$INSTALL_DIR/shared_config.py"
rm -rf "$INSTALL_DIR/__pycache__"

# 6. 安装 systemd 服务单元
log "写入 systemd 服务单元到 /etc/systemd/system/"
for tpl in "$INSTALL_DIR/deploy/systemd/"*; do
  name="$(basename "$tpl")"
  sed \
    -e "s|__FRAMEPAD_HOME__|$INSTALL_DIR|g" \
    -e "s|__PYTHON_BIN__|$PYTHON_BIN|g" \
    "$tpl" > "/etc/systemd/system/$name"
done

SCAN_CAL="$("$PYTHON_BIN" -c '
import json, sys
try:
    with open(sys.argv[1], "r", encoding="utf-8") as f:
        h = int(json.load(f).get("photo", {}).get("scan_interval_hours", 2) or 2)
except Exception:
    h = 2
h = max(1, min(168, h))
if h <= 23:
    print(f"*-*-* 00/{h}:05:00")
elif h == 24:
    print("*-*-* 03:05:00")
elif h >= 168:
    print("weekly")
else:
    d = max(2, min(6, round(h / 24)))
    print(f"*-*-01/{d} 03:05:00")
' "$INSTALL_DIR/config/config.json")"

mkdir -p /etc/systemd/system/framepad-photo-scan.timer.d
cat > /etc/systemd/system/framepad-photo-scan.timer.d/override.conf <<EOF
[Timer]
OnCalendar=
OnCalendar=${SCAN_CAL}
EOF

# 6.5 LXC 容器下修复 /etc/fstab 中的 x-systemd.automount（容器内 autofs 不受支持会导致远程盘开机未挂载）
if [[ -f /etc/fstab ]] && grep -Eq '^[^#].*x-systemd\.automount' /etc/fstab; then
  IS_CONTAINER=0
  if command -v systemd-detect-virt >/dev/null 2>&1 && systemd-detect-virt --container --quiet 2>/dev/null; then
    IS_CONTAINER=1
  fi
  if [[ $IS_CONTAINER -eq 1 ]]; then
    FSTAB_BAK="/etc/fstab.framepad.bak.$(date +%Y%m%d%H%M%S)"
    cp -a /etc/fstab "$FSTAB_BAK"
    sed -i -E '/^[[:space:]]*#/!{s/,x-systemd\.automount//g; s/x-systemd\.automount,//g; s/x-systemd\.automount/defaults/g}' /etc/fstab
    log "检测到容器环境不支持 x-systemd.automount，已备份 $FSTAB_BAK 并改为常规开机挂载"
  fi
fi

# 7. 挂载远程盘、初始化 Nginx 并设置全部服务开机自启
systemctl daemon-reload
systemctl enable remote-fs.target >/dev/null 2>&1 || true
systemctl start remote-fs.target >/dev/null 2>&1 || true
mount -a 2>/dev/null || log "[警告] 部分 fstab 挂载未就绪，请检查 /etc/fstab"

if command -v nginx >/dev/null 2>&1; then
  systemctl enable --now nginx.service >/dev/null 2>&1 || true
  log "渲染并校验 Nginx 配置"
  FRAMEPAD_HOME="$INSTALL_DIR" "$PYTHON_BIN" "$INSTALL_DIR/services/admin_server.py" --init-nginx || log "[警告] Nginx 配置渲染未成功，请检查已有站点配置后重试"
else
  log "[警告] 未检测到 nginx，跳过 Nginx 配置生成"
fi

systemctl enable framepad-nas-snmp.service framepad-photo-index.service framepad-photo-scan.timer framepad-admin.service
systemctl restart framepad-nas-snmp.service framepad-photo-index.service framepad-photo-scan.timer framepad-admin.service

GLANCES_ENABLED="$("$PYTHON_BIN" -c '
import json, sys
try:
    with open(sys.argv[1], "r", encoding="utf-8") as f:
        print("1" if json.load(f).get("local_glances", {}).get("enabled", False) else "0")
except Exception:
    print("0")
' "$INSTALL_DIR/config/config.json")"
if [[ "$GLANCES_ENABLED" == "1" ]] && systemctl list-unit-files glances.service --no-legend 2>/dev/null | grep -q glances; then
  GLANCES_PORT="$("$PYTHON_BIN" -c '
import json, sys
try:
    with open(sys.argv[1], "r", encoding="utf-8") as f:
        lg = json.load(f).get("local_glances", {})
        print(int(lg.get("port", 61212) or 61212))
except Exception:
    print(61212)
' "$INSTALL_DIR/config/config.json")"
  mkdir -p /etc/systemd/system/glances.service.d
  cat > /etc/systemd/system/glances.service.d/override.conf <<EOF
[Service]
ExecStart=
ExecStart=/usr/bin/glances -w --disable-webui -B 0.0.0.0 -p ${GLANCES_PORT}
Restart=always
RestartSec=3
EOF
  systemctl daemon-reload
  systemctl enable --now glances.service >/dev/null 2>&1 || true
fi

if [[ $RUN_SCAN -eq 1 ]]; then
  log "执行全量媒体目录扫描..."
  FRAMEPAD_HOME="$INSTALL_DIR" "$PYTHON_BIN" "$INSTALL_DIR/services/photo_server.py" --scan
fi

# 8. 健康检查
wait_http() {
  local url="$1"
  local i
  for i in $(seq 1 20); do
    if curl -fsS "$url" >/dev/null 2>&1; then
      return 0
    fi
    sleep 0.5
  done
  return 1
}

echo ""
log "=== 服务运行与自启状态 ==="
for u in nginx.service framepad-nas-snmp.service framepad-photo-index.service framepad-photo-scan.timer framepad-admin.service; do
  st="$(systemctl is-active "$u" 2>/dev/null || true)"
  en="$(systemctl is-enabled "$u" 2>/dev/null || true)"
  echo "  - $u: active=$st, enabled=$en"
done
echo "  - photo-scan next trigger: $(systemctl show framepad-photo-scan.timer --property=NextElapseUSecRealtime --value 2>/dev/null || echo unknown)"

if command -v curl >/dev/null 2>&1; then
  echo ""
  log "=== 本机端口探活 ==="
  wait_http http://127.0.0.1:61210/health && echo "  - Photo Index (:61210): OK" || echo "  - Photo Index (:61210): FAIL"
  SNMP_PORT="$("$PYTHON_BIN" -c '
import json, sys
try:
    with open(sys.argv[1], "r", encoding="utf-8") as f:
        print(int(json.load(f).get("snmp", {}).get("listen_port", 61208) or 61208))
except Exception:
    print(61208)
' "$INSTALL_DIR/config/config.json")"
  wait_http "http://127.0.0.1:${SNMP_PORT}/health" && echo "  - NAS SNMP    (:${SNMP_PORT}): OK" || echo "  - NAS SNMP    (:${SNMP_PORT}): FAIL"
  wait_admin() {
    local i code
    for i in $(seq 1 20); do
      code="$(curl -sS -o /dev/null -w '%{http_code}' http://127.0.0.1:61211/api/config || echo 000)"
      if [[ "$code" == "200" || "$code" == "401" ]]; then
        return 0
      fi
      sleep 0.5
    done
    return 1
  }
  wait_admin && echo "  - Admin Web   (:61211): OK" || echo "  - Admin Web   (:61211): FAIL"
fi

HOST_IP="$(hostname -I 2>/dev/null | awk '{print $1}')"
HOST_IP="${HOST_IP:-127.0.0.1}"
PHOTO_PORT="$("$PYTHON_BIN" -c '
import json, sys
try:
    with open(sys.argv[1], "r", encoding="utf-8") as f:
        print(int(json.load(f).get("photo", {}).get("listen_port", 61209) or 61209))
except Exception:
    print(61209)
' "$INSTALL_DIR/config/config.json")"

echo ""
echo "=========================================="
echo " FramePad Server 部署完成"
echo " 安装目录: $INSTALL_DIR"
echo " 配置文件: $INSTALL_DIR/config/config.json"
echo " 缓存目录: $INSTALL_DIR/cache/photos"
echo " 管理后台: http://${HOST_IP}:${PHOTO_PORT}/admin/"
echo "           http://${HOST_IP}/framepad-admin/"
echo " 照片列表: http://${HOST_IP}:${PHOTO_PORT}/photos.txt"
echo " NAS 探针: http://${HOST_IP}:61208"
echo "=========================================="
