#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
COMPOSE_FILE="$ROOT_DIR/infra/docker-compose.yml"
WAIT_TIMEOUT_SECONDS="${WAIT_TIMEOUT_SECONDS:-300}"
WAIT_ENABLED=1
BUILD_ENABLED=1

usage() {
  cat <<'USAGE'
Usage: scripts/start-local-infra.sh [options]

Options:
  --no-build    Start containers without rebuilding local images.
  --no-wait     Do not wait for container health checks.
  -h, --help    Show this help.

Environment:
  COLIMA_CPU              Colima CPU count when auto-starting. Default: 4
  COLIMA_MEMORY           Colima memory in GB when auto-starting. Default: 6
  COLIMA_DISK             Colima disk in GB when auto-starting. Default: 60
  WAIT_TIMEOUT_SECONDS    Health wait timeout. Default: 180
  NACOS_CONSOLE_PORT      Host port for Nacos console. Default: 18848
  NACOS_CONSOLE_USERNAME  Nacos console username. Default: nacos
  NACOS_CONSOLE_PASSWORD  Nacos console password. Default: nacos
  XXL_JOB_ADMIN_PORT      Host port for XXL-JOB Admin. Default: 8088
  XXL_JOB_ADMIN_USERNAME  XXL-JOB Admin username. Default: admin
  XXL_JOB_ADMIN_PASSWORD  XXL-JOB Admin password. Default: 123456
USAGE
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --no-build)
      BUILD_ENABLED=0
      shift
      ;;
    --no-wait)
      WAIT_ENABLED=0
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

require_command() {
  local command_name="$1"
  if ! command -v "$command_name" >/dev/null 2>&1; then
    echo "Missing required command: $command_name" >&2
    exit 1
  fi
}

ensure_docker_daemon() {
  require_command docker

  if docker info >/dev/null 2>&1; then
    return
  fi

  if ! command -v colima >/dev/null 2>&1; then
    echo "Docker daemon is not running, and Colima is not installed." >&2
    echo "Install Colima or start Docker manually, then run this script again." >&2
    exit 1
  fi

  echo "Docker daemon is not running. Starting Colima..."
  colima start \
    --cpu "${COLIMA_CPU:-4}" \
    --memory "${COLIMA_MEMORY:-6}" \
    --disk "${COLIMA_DISK:-60}"
}

wait_for_container() {
  local container_name="$1"
  local deadline=$((SECONDS + WAIT_TIMEOUT_SECONDS))

  while (( SECONDS < deadline )); do
    local status
    local health
    status="$(docker inspect --format '{{.State.Status}}' "$container_name" 2>/dev/null || true)"
    health="$(docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}none{{end}}' "$container_name" 2>/dev/null || true)"

    if [[ "$status" == "running" && ( "$health" == "healthy" || "$health" == "none" ) ]]; then
      echo "$container_name is ready."
      return 0
    fi

    if [[ "$status" == "exited" || "$status" == "dead" ]]; then
      echo "$container_name stopped while starting. Recent logs:" >&2
      docker logs --tail 80 "$container_name" >&2 || true
      return 1
    fi

    sleep 3
  done

  echo "Timed out waiting for $container_name to become healthy." >&2
  docker logs --tail 80 "$container_name" >&2 || true
  return 1
}

login_nacos_console() {
  local console_url="$1"
  local username="$2"
  local password="$3"

  curl -fsS -X POST "$console_url/v3/auth/user/login" \
    -H "Content-Type: application/x-www-form-urlencoded" \
    --data-urlencode "username=$username" \
    --data-urlencode "password=$password" \
    >/dev/null 2>&1
}

ensure_nacos_console_user() {
  require_command curl

  local console_url="${NACOS_CONSOLE_URL:-http://127.0.0.1:${NACOS_CONSOLE_PORT:-18848}}"
  local username="${NACOS_CONSOLE_USERNAME:-nacos}"
  local password="${NACOS_CONSOLE_PASSWORD:-nacos}"

  if login_nacos_console "$console_url" "$username" "$password"; then
    echo "Nacos console user $username is ready."
    return 0
  fi

  if [[ "$username" != "nacos" ]]; then
    echo "Nacos first admin initializer only supports username 'nacos'." >&2
    echo "Set NACOS_CONSOLE_USERNAME=nacos or initialize the custom user manually." >&2
    return 1
  fi

  local response
  response="$(curl -sS -X POST "$console_url/v3/auth/user/admin" \
    -H "Content-Type: application/x-www-form-urlencoded" \
    --data-urlencode "password=$password" || true)"

  if login_nacos_console "$console_url" "$username" "$password"; then
    echo "Nacos console user $username is ready."
    return 0
  fi

  echo "Nacos console admin exists, but the password did not match NACOS_CONSOLE_PASSWORD." >&2
  echo "Current login target: $console_url / $username" >&2
  echo "Initialization response: $response" >&2
  echo "For a disposable local Nacos container, recreate hellokitty-park-nacos and run this script again." >&2
  return 1
}

ensure_docker_daemon

compose_args=(up -d)
if [[ "$BUILD_ENABLED" == "1" ]]; then
  compose_args+=(--build)
fi

echo "Starting local infrastructure..."
docker compose -f "$COMPOSE_FILE" "${compose_args[@]}"

if [[ "$WAIT_ENABLED" == "1" ]]; then
  echo "Waiting for local infrastructure health checks..."
  wait_for_container hellokitty-park-postgres
  wait_for_container hellokitty-park-redis
  wait_for_container hellokitty-park-rabbitmq
  wait_for_container hellokitty-park-nacos
  wait_for_container hellokitty-park-xxl-job-mysql
  wait_for_container hellokitty-park-xxl-job-admin
  ensure_nacos_console_user
fi

docker compose -f "$COMPOSE_FILE" ps

echo
echo "Local infrastructure is ready:"
echo "  PostgreSQL: 127.0.0.1:5432 / hellokitty_park"
echo "  Redis:      127.0.0.1:6379"
echo "  RabbitMQ:   127.0.0.1:5672"
echo "  RabbitMQ UI http://localhost:15672  hellokitty / hellokitty"
echo "  Nacos API:  127.0.0.1:8848"
echo "  Nacos UI:   http://localhost:${NACOS_CONSOLE_PORT:-18848}  ${NACOS_CONSOLE_USERNAME:-nacos} / ${NACOS_CONSOLE_PASSWORD:-nacos}"
echo "  XXL-JOB UI: http://localhost:${XXL_JOB_ADMIN_PORT:-8088}/xxl-job-admin  ${XXL_JOB_ADMIN_USERNAME:-admin} / ${XXL_JOB_ADMIN_PASSWORD:-123456}"
