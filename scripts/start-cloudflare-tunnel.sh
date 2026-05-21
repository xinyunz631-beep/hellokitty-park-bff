#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
LOG_DIR="$ROOT_DIR/logs/local"
PID_FILE="$LOG_DIR/cloudflare-tunnel.pid"
SESSION_FILE="$LOG_DIR/cloudflare-tunnel.session"
URL_FILE="$LOG_DIR/cloudflare-tunnel.url"
LOG_FILE="$LOG_DIR/cloudflare-tunnel.log"
TARGET_URL="${1:-${TUNNEL_TARGET_URL:-http://localhost:8080}}"
SESSION_NAME="${TUNNEL_SESSION_NAME:-hellokitty-cloudflare-tunnel}"
TUNNEL_PROTOCOL="${TUNNEL_PROTOCOL:-http2}"

mkdir -p "$LOG_DIR"

if ! command -v cloudflared >/dev/null 2>&1; then
  echo "cloudflared is not installed. Install it with: brew install cloudflared" >&2
  exit 1
fi
CLOUDFLARED_BIN="$(command -v cloudflared)"

if ! command -v screen >/dev/null 2>&1; then
  echo "screen is not installed. Install screen or run cloudflared manually." >&2
  exit 1
fi

list_screen_sessions() {
  { screen -ls || true; } | awk -v name="$SESSION_NAME" '$1 ~ "^[0-9]+\\." name "$" {print $1}'
}

is_screen_running() {
  [[ -n "$(list_screen_sessions)" ]]
}

if is_screen_running; then
  echo "Cloudflare tunnel is already running. Session: $SESSION_NAME"
  if [[ -f "$URL_FILE" ]]; then
    echo "Public URL: $(cat "$URL_FILE")"
  else
    echo "URL is not ready yet. Check: $LOG_FILE"
  fi
  exit 0
fi

rm -f "$URL_FILE"
: > "$LOG_FILE"

echo "Starting Cloudflare Quick Tunnel -> $TARGET_URL"
screen -dmS "$SESSION_NAME" bash -lc 'log="$1"; shift; exec "$@" >> "$log" 2>&1' _ "$LOG_FILE" "$CLOUDFLARED_BIN" tunnel --url "$TARGET_URL" --protocol "$TUNNEL_PROTOCOL" --no-autoupdate
echo "$SESSION_NAME" > "$SESSION_FILE"
rm -f "$PID_FILE"
sleep 0.5

for _ in $(seq 1 60); do
  if ! is_screen_running; then
    echo "Cloudflare tunnel exited before URL was ready. Log:" >&2
    tail -n 80 "$LOG_FILE" >&2 || true
    rm -f "$SESSION_FILE"
    exit 1
  fi

  url="$(grep -Eo 'https://[-a-zA-Z0-9]+\.trycloudflare\.com' "$LOG_FILE" | tail -n 1 || true)"
  if [[ -n "$url" ]]; then
    echo "$url" > "$URL_FILE"
    echo "Cloudflare tunnel started. Session: $SESSION_NAME"
    echo "Public URL: $url"
    echo "Log: $LOG_FILE"
    exit 0
  fi

  sleep 1
done

echo "Cloudflare tunnel is running, but the public URL was not found yet." >&2
echo "Session: $SESSION_NAME" >&2
echo "Check log: $LOG_FILE" >&2
exit 2
