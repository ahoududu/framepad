#!/usr/bin/env bash
set -euo pipefail

INSTALL_DIR="${FRAMEPAD_HOME:-/opt/framepad-server}"
PURGE=0

usage() {
  cat <<'EOF'
FramePad Server 一键卸载脚本

用法:
  sudo bash uninstall.sh [选项]

选项:
  --dir <路径>   指定安装目录（默认: /opt/framepad-server）
  --purge        同时删除安装目录（含 config.json 与照片缩略图缓存）
  -h, --help     显示帮助信息
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --dir)
      INSTALL_DIR="${2:?missing path for --dir}"
      shift 2
      ;;
    --purge)
      PURGE=1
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

log() { echo "[framepad-uninstall] $*"; }

UNITS=(
  framepad-admin.service
  framepad-nas-snmp.service
  framepad-photo-index.service
  framepad-photo-scan.timer
  framepad-photo-scan.service
)

for u in "${UNITS[@]}"; do
  systemctl disable --now "$u" >/dev/null 2>&1 || true
  rm -f "/etc/systemd/system/$u"
done
rm -f /etc/systemd/system/glances.service.d/override.conf
rmdir /etc/systemd/system/glances.service.d 2>/dev/null || true
rm -rf /etc/systemd/system/framepad-photo-scan.timer.d
systemctl daemon-reload

rm -f /etc/nginx/conf.d/framepad-photo.conf /etc/nginx/snippets/framepad-photo-locations.conf
if [[ -f /etc/nginx/conf.d/kodbox.conf ]] && grep -q "framepad-photo-locations.conf" /etc/nginx/conf.d/kodbox.conf; then
  sed -i '/framepad-photo-locations\.conf/d' /etc/nginx/conf.d/kodbox.conf
fi
if command -v nginx >/dev/null 2>&1 && nginx -t >/dev/null 2>&1; then
  systemctl reload nginx || true
fi

if [[ $PURGE -eq 1 ]]; then
  CLEAN_DIR="${INSTALL_DIR%/}"
  if [[ -z "${CLEAN_DIR:-}" || "$CLEAN_DIR" == "/" || "$CLEAN_DIR" == "/opt" || "$CLEAN_DIR" == "/etc" || "$CLEAN_DIR" == "/usr" || "$CLEAN_DIR" == "/var" || "$CLEAN_DIR" == "/home" || "$CLEAN_DIR" == "/root" || "$CLEAN_DIR" == *".."* ]]; then
    echo "[错误] 拒绝删除高危路径: ${INSTALL_DIR:-<empty>}" >&2
    exit 1
  fi
  log "清理安装目录与缓存: $CLEAN_DIR"
  rm -rf "$CLEAN_DIR"
else
  log "已卸载系统服务与 Nginx 配置，保留目录与配置: $INSTALL_DIR"
fi
