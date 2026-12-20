#!/usr/bin/env bash
set -euo pipefail
umask 077

# Automated encrypted backup for ZYNTRO PostgreSQL (zyntro) & MongoDB (zyntro_catalog).
BACKUP_DIR="${BACKUP_DIR:-./backups}"
RETENTION_DAYS="${BACKUP_RETENTION_DAYS:-14}"
TIMESTAMP="$(date -u +%Y%m%dT%H%M%SZ)"

POSTGRES_HOST="${POSTGRES_HOST:-127.0.0.1}"
POSTGRES_PORT="${POSTGRES_PORT:-5432}"
POSTGRES_DB="${POSTGRES_DB:-zyntro}"
POSTGRES_USER="${POSTGRES_USER:-zyntro_user}"
: "${POSTGRES_PASSWORD:?POSTGRES_PASSWORD is required}"

MONGO_HOST="${MONGO_HOST:-127.0.0.1}"
MONGO_PORT="${MONGO_PORT:-27018}"
MONGO_DB="${MONGO_DB:-zyntro_catalog}"
MONGO_USER="${MONGO_USER:-zyntro_mongo}"
: "${MONGO_PASSWORD:?MONGO_PASSWORD is required}"

mkdir -p "$BACKUP_DIR"

PG_FILE="${BACKUP_DIR}/zyntro-pg-${TIMESTAMP}.dump"
MONGO_FILE="${BACKUP_DIR}/zyntro-mongo-${TIMESTAMP}.archive.gz"

echo "[1/4] Dumping PostgreSQL database '${POSTGRES_DB}'..."
PGPASSWORD="$POSTGRES_PASSWORD" pg_dump \
  --host="$POSTGRES_HOST" \
  --port="$POSTGRES_PORT" \
  --username="$POSTGRES_USER" \
  --dbname="$POSTGRES_DB" \
  --format=custom \
  --no-owner \
  --no-privileges \
  --file="$PG_FILE"

[[ -s "$PG_FILE" ]] || { echo "ERROR: Empty PostgreSQL dump!" >&2; exit 1; }

MONGO_TOOL_ARGS=(
  --host="$MONGO_HOST"
  --port="$MONGO_PORT"
  --username="$MONGO_USER"
  --authenticationDatabase=admin
)

echo "[2/4] Dumping MongoDB database '${MONGO_DB}'..."
MONGO_CONFIG="$(mktemp)"
chmod 600 "$MONGO_CONFIG"
trap 'rm -f "$MONGO_CONFIG"' EXIT
printf 'password: "%s"\n' "${MONGO_PASSWORD//\"/\\\"}" > "$MONGO_CONFIG"
mongodump \
  "${MONGO_TOOL_ARGS[@]}" \
  --config="$MONGO_CONFIG" \
  --db="$MONGO_DB" \
  --archive="$MONGO_FILE" \
  --gzip
rm -f "$MONGO_CONFIG"

[[ -s "$MONGO_FILE" ]] || { echo "ERROR: Empty MongoDB dump!" >&2; exit 1; }

finalize_artifact() {
  local src="$1"
  local out="$src"
  if [[ -n "${BACKUP_ENCRYPTION_PASSPHRASE:-}" ]]; then
    out="${src}.enc"
    openssl enc -aes-256-cbc -pbkdf2 -iter 600000 -salt \
      -in "$src" -out "$out" -pass env:BACKUP_ENCRYPTION_PASSPHRASE
    rm -f "$src"
  fi
  sha256sum "$out" > "${out}.sha256"
  if [[ -n "${BACKUP_S3_BUCKET:-}" ]]; then
    local s3_args=()
    if [[ -n "${BACKUP_S3_ENDPOINT:-}" ]]; then
      s3_args+=(--endpoint-url "$BACKUP_S3_ENDPOINT")
    fi
    aws s3 cp "$out" "s3://${BACKUP_S3_BUCKET}/$(basename "$out")" "${s3_args[@]}"
    aws s3 cp "${out}.sha256" "s3://${BACKUP_S3_BUCKET}/$(basename "${out}.sha256")" "${s3_args[@]}"
  fi
  echo "  -> ${out}"
}

echo "[3/4] Encrypting (if configured), hashing & uploading..."
finalize_artifact "$PG_FILE"
finalize_artifact "$MONGO_FILE"

echo "[4/4] Pruning backups older than ${RETENTION_DAYS} days..."
find "$BACKUP_DIR" -maxdepth 1 -type f -name 'zyntro-*' -mtime "+${RETENTION_DAYS}" -delete

echo "SUCCESS: Backups completed for timestamp ${TIMESTAMP}."
