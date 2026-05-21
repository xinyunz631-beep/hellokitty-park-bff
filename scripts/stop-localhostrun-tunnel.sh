#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
LOG_DIR="$ROOT_DIR/logs/local"
SESSION_NAME="${TUNNEL_SESSION_NAME:-hellokitty-localhostrun-tunnel}"
SESSION_FILE="$LOG_DIR/localhostrun-tunnel.session"
URL_FILE="$LOG_DIR/localhostrun-tunnel.url"

matching_sessions="$({ screen -ls || true; } | awk -v name="$SESSION_NAME" '$1 ~ "^[0-9]+\\." name "$" {print $1}')"

if [[ -n "$matching_sessions" ]]; then
  while IFS= read -r session; do
    [[ -z "$session" ]] && continue
    screen -S "$session" -X quit 2>/dev/null || true
  done <<< "$matching_sessions"
  echo "localhost.run tunnel stopped. Session: $SESSION_NAME"
else
  echo "localhost.run tunnel is not running."
fi

rm -f "$SESSION_FILE" "$URL_FILE"
