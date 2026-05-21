#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
LOG_DIR="$ROOT_DIR/logs/local"
SESSION_NAME="${TUNNEL_SESSION_NAME:-hellokitty-localhostrun-tunnel}"
SESSION_FILE="$LOG_DIR/localhostrun-tunnel.session"
URL_FILE="$LOG_DIR/localhostrun-tunnel.url"
LOG_FILE="$LOG_DIR/localhostrun-tunnel.log"
TARGET_HOST="${TUNNEL_HOST:-localhost}"
TARGET_PORT="${1:-${TUNNEL_PORT:-8080}}"

mkdir -p "$LOG_DIR"

if ! command -v ssh >/dev/null 2>&1; then
  echo "ssh is not installed." >&2
  exit 1
fi

if ! command -v screen >/dev/null 2>&1; then
  echo "screen is not installed." >&2
  exit 1
fi

list_screen_sessions() {
  { screen -ls || true; } | awk -v name="$SESSION_NAME" '$1 ~ "^[0-9]+\\." name "$" {print $1}'
}

is_screen_running() {
  [[ -n "$(list_screen_sessions)" ]]
}

if is_screen_running; then
  echo "localhost.run tunnel is already running. Session: $SESSION_NAME"
  if [[ -f "$URL_FILE" ]]; then
    echo "Public URL: $(cat "$URL_FILE")"
  else
    echo "URL is not ready yet. Check: $LOG_FILE"
  fi
  exit 0
fi

rm -f "$URL_FILE"
: > "$LOG_FILE"

echo "Starting localhost.run HTTPS tunnel -> ${TARGET_HOST}:${TARGET_PORT}"
screen -dmS "$SESSION_NAME" bash -lc 'log="$1"; shift; exec "$@" >> "$log" 2>&1' _ "$LOG_FILE" \
  ssh \
  -o StrictHostKeyChecking=no \
  -o ExitOnForwardFailure=yes \
  -o ServerAliveInterval=60 \
  -o ServerAliveCountMax=3 \
  -R "80:${TARGET_HOST}:${TARGET_PORT}" \
  nokey@localhost.run

echo "$SESSION_NAME" > "$SESSION_FILE"
sleep 0.5

for _ in $(seq 1 60); do
  if ! is_screen_running; then
    echo "localhost.run tunnel exited before URL was ready. Log:" >&2
    tail -n 80 "$LOG_FILE" >&2 || true
    rm -f "$SESSION_FILE"
    exit 1
  fi

  url="$(grep -Eo 'https://[-a-zA-Z0-9]+\.lhr\.life' "$LOG_FILE" | tail -n 1 || true)"
  if [[ -n "$url" ]]; then
    echo "$url" > "$URL_FILE"
    echo "localhost.run tunnel started. Session: $SESSION_NAME"
    echo "Public URL: $url"
    echo "Log: $LOG_FILE"
    exit 0
  fi

  sleep 1
done

echo "localhost.run tunnel is running, but the public URL was not found yet." >&2
echo "Session: $SESSION_NAME" >&2
echo "Check log: $LOG_FILE" >&2
exit 2
