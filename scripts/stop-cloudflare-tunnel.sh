#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
LOG_DIR="$ROOT_DIR/logs/local"
PID_FILE="$LOG_DIR/cloudflare-tunnel.pid"
SESSION_FILE="$LOG_DIR/cloudflare-tunnel.session"
URL_FILE="$LOG_DIR/cloudflare-tunnel.url"
SESSION_NAME="${TUNNEL_SESSION_NAME:-hellokitty-cloudflare-tunnel}"

stopped=0

matching_sessions="$({ screen -ls || true; } | awk -v name="$SESSION_NAME" '$1 ~ "^[0-9]+\\." name "$" {print $1}')"

if [[ -n "$matching_sessions" ]]; then
  while IFS= read -r session; do
    [[ -z "$session" ]] && continue
    screen -S "$session" -X quit 2>/dev/null || true
  done <<< "$matching_sessions"
  stopped=1
  echo "Cloudflare tunnel stopped. Session: $SESSION_NAME"
fi

if [[ -f "$PID_FILE" ]]; then
  pid="$(cat "$PID_FILE")"
else
  pid=""
fi

if [[ -n "$pid" ]] && kill -0 "$pid" 2>/dev/null; then
  kill "$pid" 2>/dev/null || true
  for _ in $(seq 1 20); do
    if ! kill -0 "$pid" 2>/dev/null; then
      break
    fi
    sleep 0.2
  done
  if kill -0 "$pid" 2>/dev/null; then
    kill -9 "$pid" 2>/dev/null || true
  fi
  stopped=1
  echo "Cloudflare tunnel stopped. PID: $pid"
fi

if [[ "$stopped" == "0" ]]; then
  echo "Cloudflare tunnel is not running."
fi

rm -f "$PID_FILE" "$SESSION_FILE" "$URL_FILE"
