#!/usr/bin/env bash
set -euo pipefail

# Zero-downtime-style rolling swap for ZYNTRO Spring Boot API with readiness probe & rollback.
# Usage: ./rolling-deploy.sh <new-image-ref> [env-file]

IMAGE_REF="${1:?Usage: $0 <image-ref> [env-file]}"
ENV_FILE="${2:-.env}"
ACTIVE_NAME="${ACTIVE_CONTAINER_NAME:-zyntro-api}"
CANDIDATE_NAME="${ACTIVE_NAME}-candidate"
PREVIOUS_NAME="${ACTIVE_NAME}-prev"
DOCKER_NETWORK="${DOCKER_NETWORK:-zyntro-network}"
ACTIVE_PORT="${ACTIVE_PORT:-8080}"
CANDIDATE_PORT="${CANDIDATE_PORT:-18080}"
MAX_WAIT_SECONDS="${MAX_WAIT_SECONDS:-60}"

if [[ ! -f "$ENV_FILE" ]]; then
  echo "ERROR: env file '$ENV_FILE' not found." >&2
  exit 1
fi

cleanup_candidate() {
  docker rm -f "$CANDIDATE_NAME" >/dev/null 2>&1 || true
}

wait_for_ready() {
  local port="$1"
  local elapsed=0
  while (( elapsed < MAX_WAIT_SECONDS )); do
    if curl -fsS "http://127.0.0.1:${port}/actuator/health/readiness" | grep -q '"status":"UP"'; then
      return 0
    fi
    sleep 2
    elapsed=$((elapsed + 2))
  done
  return 1
}

echo "[1/5] Pulling image ${IMAGE_REF}..."
docker pull "$IMAGE_REF"

echo "[2/5] Starting candidate container on 127.0.0.1:${CANDIDATE_PORT}..."
cleanup_candidate
docker run -d \
  --name "$CANDIDATE_NAME" \
  --network "$DOCKER_NETWORK" \
  --env-file "$ENV_FILE" \
  -e SPRING_PROFILES_ACTIVE=prod \
  -p "127.0.0.1:${CANDIDATE_PORT}:8080" \
  --restart unless-stopped \
  "$IMAGE_REF" >/dev/null

echo "[3/5] Waiting for candidate readiness probe (${MAX_WAIT_SECONDS}s timeout)..."
if ! wait_for_ready "$CANDIDATE_PORT"; then
  echo "ERROR: Candidate failed readiness probe. Logs:" >&2
  docker logs --tail 50 "$CANDIDATE_NAME" >&2 || true
  cleanup_candidate
  exit 1
fi

echo "[4/5] Swapping traffic to new image on port ${ACTIVE_PORT}..."
docker rm -f "$PREVIOUS_NAME" >/dev/null 2>&1 || true
if docker container inspect "$ACTIVE_NAME" >/dev/null 2>&1; then
  docker rename "$ACTIVE_NAME" "$PREVIOUS_NAME"
  docker stop "$PREVIOUS_NAME" >/dev/null
fi
docker rm -f "$CANDIDATE_NAME" >/dev/null

docker run -d \
  --name "$ACTIVE_NAME" \
  --network "$DOCKER_NETWORK" \
  --env-file "$ENV_FILE" \
  -e SPRING_PROFILES_ACTIVE=prod \
  -p "127.0.0.1:${ACTIVE_PORT}:8080" \
  --restart unless-stopped \
  "$IMAGE_REF" >/dev/null

echo "[5/5] Verifying live container readiness..."
if ! wait_for_ready "$ACTIVE_PORT"; then
  echo "ERROR: Active swap failed readiness. Rolling back..." >&2
  docker rm -f "$ACTIVE_NAME" >/dev/null 2>&1 || true
  if docker container inspect "$PREVIOUS_NAME" >/dev/null 2>&1; then
    docker rename "$PREVIOUS_NAME" "$ACTIVE_NAME"
    docker start "$ACTIVE_NAME" >/dev/null
    wait_for_ready "$ACTIVE_PORT" || true
  fi
  exit 1
fi

docker rm -f "$PREVIOUS_NAME" >/dev/null 2>&1 || true
echo "SUCCESS: ${ACTIVE_NAME} deployed cleanly on ${IMAGE_REF}."
