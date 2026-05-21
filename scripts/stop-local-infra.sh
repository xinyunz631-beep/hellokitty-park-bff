#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
COMPOSE_FILE="$ROOT_DIR/infra/docker-compose.yml"
REMOVE_VOLUMES=0
STOP_COLIMA=0

usage() {
  cat <<'USAGE'
Usage: scripts/stop-local-infra.sh [options]

Options:
  --volumes       Also remove local Docker volumes. This deletes local DB/MQ data.
  --stop-colima   Stop Colima after containers are stopped.
  -h, --help      Show this help.
USAGE
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --volumes)
      REMOVE_VOLUMES=1
      shift
      ;;
    --stop-colima)
      STOP_COLIMA=1
      shift
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      echo "Unknown option: $1" >&2
      usage >&2
      exit 2
      ;;
  esac
done

if ! command -v docker >/dev/null 2>&1; then
  echo "Docker command is not installed." >&2
  exit 1
fi

down_args=(down)
if [[ "$REMOVE_VOLUMES" == "1" ]]; then
  down_args+=(--volumes)
fi

echo "Stopping local infrastructure..."
docker compose -f "$COMPOSE_FILE" "${down_args[@]}"

if [[ "$STOP_COLIMA" == "1" ]]; then
  if command -v colima >/dev/null 2>&1; then
    echo "Stopping Colima..."
    colima stop
  else
    echo "Colima is not installed; skipping."
  fi
fi

echo "Local infrastructure stopped."
