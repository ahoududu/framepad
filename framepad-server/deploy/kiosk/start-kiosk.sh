#!/usr/bin/env bash
set -euo pipefail

ENV_FILE="/etc/framepad-kiosk.env"
if [[ -f "$ENV_FILE" ]]; then
  # shellcheck disable=SC1090
  source "$ENV_FILE"
fi

URL="${FRAMEPAD_DISPLAY_URL:-file:///opt/framepad-kiosk/display.html?client=onecloud-1&lite=1&demo=1}"
BROWSER="${KIOSK_BROWSER:-chromium}"
USE_GPU="${KIOSK_USE_GPU:-0}"
EXTRA="${KIOSK_EXTRA_FLAGS:-}"

# Keep X11 awake; let display.html night schedule control black screen
xset s off || true
xset s noblank || true
xset -dpms || true

# Explicitly select configured resolution (e.g. 1680x1050 for 16:10 panel, 1920x1080 for 16:9)
RES="${KIOSK_RESOLUTION:-auto}"
WIN_SIZE_FLAG=()
if [[ "$RES" != "auto" && "$RES" =~ ^([0-9]+)x([0-9]+)$ ]]; then
  if command -v xrandr >/dev/null 2>&1; then
    xrandr --output HDMI-1 --mode "$RES" --rate 60 >/dev/null 2>&1 || \
    xrandr --output HDMI-1 --mode "$RES" >/dev/null 2>&1 || true
  fi
  WIN_SIZE_FLAG=(--window-size="${BASH_REMATCH[1]},${BASH_REMATCH[2]}")
fi

# Minimal window manager without borders/decorations
openbox --config-file /dev/null >/tmp/openbox.log 2>&1 &

# Hide mouse cursor after 2s idle
if command -v unclutter >/dev/null 2>&1; then
  unclutter -idle 2 -root >/dev/null 2>&1 &
fi

# Keep browser profile & cache on tmpfs (/tmp) to protect 8GB eMMC
PROFILE_DIR="/tmp/framepad-kiosk-profile"
CACHE_DIR="/tmp/framepad-kiosk-cache"
mkdir -p "$PROFILE_DIR" "$CACHE_DIR"

if [[ "$BROWSER" == "chromium" ]] && command -v chromium >/dev/null 2>&1; then
  GPU_FLAGS=(--disable-gpu --disable-gpu-compositing --disable-gpu-rasterization --use-gl=disabled)
  if [[ "$USE_GPU" == "1" ]]; then
    GPU_FLAGS=(--ignore-gpu-blocklist --enable-webgl)
  fi
  # Clear crash flag so restart never shows "Restore pages?"
  PREFS="$PROFILE_DIR/Default/Preferences"
  mkdir -p "$(dirname "$PREFS")"
  if [[ -f "$PREFS" ]]; then
    sed -i 's/"exited_cleanly":false/"exited_cleanly":true/g; s/"exit_type":"Crashed"/"exit_type":"Normal"/g' "$PREFS" || true
  fi
  # shellcheck disable=SC2086
  exec chromium \
    --kiosk \
    --no-sandbox \
    --test-type \
    --user-data-dir="$PROFILE_DIR" \
    --disk-cache-dir="$CACHE_DIR" \
    --disk-cache-size=67108864 \
    --disable-dev-shm-usage \
    --no-first-run \
    --no-default-browser-check \
    --noerrdialogs \
    --disable-infobars \
    --disable-session-crashed-bubble \
    --disable-translate \
    --disable-extensions \
    --disable-sync \
    --disable-background-networking \
    --disable-component-update \
    --check-for-update-interval=31536000 \
    --autoplay-policy=no-user-gesture-required \
    --disable-features=TranslateUI,OptimizationHints,MediaRouter \
    --window-position=0,0 \
    "${WIN_SIZE_FLAG[@]}" \
    "${GPU_FLAGS[@]}" \
    $EXTRA \
    "$URL"
elif command -v midori >/dev/null 2>&1; then
  exec midori -e Fullscreen -a "$URL"
else
  echo "No supported browser found (chromium/midori)" >&2
  exit 1
fi
