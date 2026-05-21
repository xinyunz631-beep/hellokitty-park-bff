#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
OUT_DIR="$ROOT_DIR/docs/swagger"

mkdir -p "$OUT_DIR"

curl -fsS "http://localhost:8080/v3/api-docs" \
  -o "$OUT_DIR/hellokitty-park-bff-service-openapi.json"

curl -fsS "http://localhost:8082/v3/api-docs" \
  -o "$OUT_DIR/hellokitty-park-promotion-service-openapi.json"

curl -fsS "http://localhost:8084/v3/api-docs" \
  -o "$OUT_DIR/hellokitty-park-pay-service-openapi.json"

curl -fsS "http://localhost:8086/v3/api-docs" \
  -o "$OUT_DIR/hellokitty-park-admin-config-service-openapi.json"

curl -fsS "http://localhost:8087/v3/api-docs" \
  -o "$OUT_DIR/hellokitty-park-xxl-job-service-openapi.json"

echo "Swagger 文档已导出到 $OUT_DIR"
