#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
LOG_DIR="$ROOT_DIR/logs/local"
SESSION_NAME="${TUNNEL_SESSION_NAME:-hellokitty-ngrok-tunnel}"
SESSION_FILE="$LOG_DIR/ngrok-tunnel.session"
URL_FILE="$LOG_DIR/ngrok-tunnel.url"
LOG_FILE="$LOG_DIR/ngrok-tunnel.log"
TARGET="${1:-${NGROK_TARGET:-8080}}"
PUBLIC_URL="${NGROK_URL:-https://probiotic-bounce-feisty.ngrok-free.dev}"

mkdir -p "$LOG_DIR"

if ! command -v ngrok >/dev/null 2>&1; then
  echo "ngrok is not installed. Install it with: brew install --cask ngrok" >&2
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

redact_log() {
  sed -E 's/[A-Za-z0-9_-]{30,}/[REDACTED]/g' "$LOG_FILE" 2>/dev/null | tail -n 80 || true
}

if is_screen_running; then
  echo "ngrok tunnel is already running. Session: $SESSION_NAME"
  if [[ -f "$URL_FILE" ]]; then
    echo "Public URL: $(cat "$URL_FILE")"
  else
    echo "URL is not ready yet. Check: $LOG_FILE"
  fi
  exit 0
fi

rm -f "$URL_FILE"
: > "$LOG_FILE"

if [[ "$PUBLIC_URL" == "auto" ]]; then
  echo "Starting ngrok HTTPS tunnel -> $TARGET"
  screen -dmS "$SESSION_NAME" bash -lc 'log="$1"; target="$2"; exec ngrok http "$target" --log=stdout --log-format=json >> "$log" 2>&1' _ "$LOG_FILE" "$TARGET"
else
  echo "Starting ngrok HTTPS tunnel -> $TARGET"
  echo "Reserved URL: $PUBLIC_URL"
  screen -dmS "$SESSION_NAME" bash -lc 'log="$1"; target="$2"; public_url="$3"; exec ngrok http "$target" --url "$public_url" --log=stdout --log-format=json >> "$log" 2>&1' _ "$LOG_FILE" "$TARGET" "$PUBLIC_URL"
fi

echo "$SESSION_NAME" > "$SESSION_FILE"
sleep 0.5

for _ in $(seq 1 60); do
  if ! is_screen_running; then
    echo "ngrok tunnel exited before URL was ready. Log:" >&2
    redact_log >&2
    rm -f "$SESSION_FILE"
    exit 1
  fi

  url="$(grep -Eo 'https://[-a-zA-Z0-9.]+\.ngrok[-a-zA-Z0-9.]*\.(app|dev|io|com)' "$LOG_FILE" | tail -n 1 || true)"
  if [[ -n "$url" ]]; then
    echo "$url" > "$URL_FILE"
    echo "ngrok tunnel started. Session: $SESSION_NAME"
    echo "Public URL: $url"
    echo "Log: $LOG_FILE"
    exit 0
  fi

  sleep 1
done

echo "ngrok tunnel is running, but the public URL was not found yet." >&2
echo "Session: $SESSION_NAME" >&2
echo "Check log: $LOG_FILE" >&2
exit 2
