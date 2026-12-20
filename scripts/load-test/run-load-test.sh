#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BASE_URL="${BASE_URL:-http://localhost:8080}"
PRODUCT_SLUG="${PRODUCT_SLUG:-samsung-galaxy-s26-ultra}"

if command -v k6 >/dev/null 2>&1; then
  k6 run -e BASE_URL="$BASE_URL" -e PRODUCT_SLUG="$PRODUCT_SLUG" "$SCRIPT_DIR/hot-read-spike.js"
else
  docker run --rm --add-host=host.docker.internal:host-gateway \
    -v "$SCRIPT_DIR:/scripts:ro" \
    -e BASE_URL="${DOCKER_BASE_URL:-http://host.docker.internal:8080}" \
    -e PRODUCT_SLUG="$PRODUCT_SLUG" \
    grafana/k6:0.55.0 run /scripts/hot-read-spike.js
fi
