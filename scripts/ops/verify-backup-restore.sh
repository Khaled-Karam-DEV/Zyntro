#!/usr/bin/env bash
set -euo pipefail
umask 077

# Non-destructive restore verification using ephemeral scratch databases dropped on EXIT.
PG_BACKUP="${1:?Usage: $0 <pg-dump-file[.enc]> <mongo-archive-file[.enc]>}"
MONGO_BACKUP="${2:?Usage: $0 <pg-dump-file[.enc]> <mongo-archive-file[.enc]>}"

POSTGRES_HOST="${POSTGRES_HOST:-127.0.0.1}"
POSTGRES_PORT="${POSTGRES_PORT:-5432}"
POSTGRES_USER="${POSTGRES_USER:-zyntro_user}"
: "${POSTGRES_PASSWORD:?POSTGRES_PASSWORD is required}"

MONGO_HOST="${MONGO_HOST:-127.0.0.1}"
MONGO_PORT="${MONGO_PORT:-27018}"
MONGO_USER="${MONGO_USER:-zyntro_mongo}"
: "${MONGO_PASSWORD:?MONGO_PASSWORD is required}"

SCRATCH_PG_DB="zyntro_dr_verify"
SCRATCH_MONGO_DB="zyntro_catalog_dr_verify"
TMP_DIR="$(mktemp -d)"
MONGO_CONFIG="${TMP_DIR}/mongo-auth.yml"
printf 'password: "%s"\n' "${MONGO_PASSWORD//\"/\\\"}" > "$MONGO_CONFIG"
chmod 600 "$MONGO_CONFIG"
MONGO_TOOL_ARGS=(
  --host="$MONGO_HOST"
  --port="$MONGO_PORT"
  --username="$MONGO_USER"
  --authenticationDatabase=admin
)

cleanup() {
  echo "[cleanup] Dropping scratch databases and temp files..."
  PGPASSWORD="$POSTGRES_PASSWORD" psql -h "$POSTGRES_HOST" -p "$POSTGRES_PORT" -U "$POSTGRES_USER" -d postgres \
    -c "DROP DATABASE IF EXISTS ${SCRATCH_PG_DB} WITH (FORCE);" >/dev/null 2>&1 || true
  MONGO_PW="$MONGO_PASSWORD" mongosh --host "$MONGO_HOST" --port "$MONGO_PORT" -u "$MONGO_USER" \
    --authenticationDatabase admin --password "$MONGO_PW" \
    --quiet --eval "db.getSiblingDB('${SCRATCH_MONGO_DB}').dropDatabase()" >/dev/null 2>&1 || true
  rm -rf "$TMP_DIR"
}
trap cleanup EXIT

verify_and_prepare() {
  local src="$1"
  local dest="$2"
  [[ -s "$src" ]] || { echo "ERROR: Backup missing or empty: $src" >&2; exit 1; }
  if [[ -f "${src}.sha256" ]]; then
    sha256sum -c "${src}.sha256"
  fi
  if [[ "$src" == *.enc ]]; then
    : "${BACKUP_ENCRYPTION_PASSPHRASE:?BACKUP_ENCRYPTION_PASSPHRASE required for .enc archive}"
    openssl enc -d -aes-256-cbc -pbkdf2 -iter 600000 \
      -in "$src" -out "$dest" -pass env:BACKUP_ENCRYPTION_PASSPHRASE
  else
    cp "$src" "$dest"
  fi
}

PG_PLAIN="${TMP_DIR}/pg.dump"
MONGO_PLAIN="${TMP_DIR}/mongo.archive.gz"
verify_and_prepare "$PG_BACKUP" "$PG_PLAIN"
verify_and_prepare "$MONGO_BACKUP" "$MONGO_PLAIN"

echo "[1/2] Restoring PostgreSQL dump into '${SCRATCH_PG_DB}'..."
PGPASSWORD="$POSTGRES_PASSWORD" psql -h "$POSTGRES_HOST" -p "$POSTGRES_PORT" -U "$POSTGRES_USER" -d postgres \
  -c "DROP DATABASE IF EXISTS ${SCRATCH_PG_DB} WITH (FORCE);" \
  -c "CREATE DATABASE ${SCRATCH_PG_DB};"
PGPASSWORD="$POSTGRES_PASSWORD" pg_restore \
  -h "$POSTGRES_HOST" -p "$POSTGRES_PORT" -U "$POSTGRES_USER" -d "$SCRATCH_PG_DB" \
  --no-owner --no-privileges "$PG_PLAIN"

for tbl in users sku_inventory orders admin_audit_logs; do
  cnt="$(PGPASSWORD="$POSTGRES_PASSWORD" psql -h "$POSTGRES_HOST" -p "$POSTGRES_PORT" -U "$POSTGRES_USER" -d "$SCRATCH_PG_DB" -tAc "SELECT count(*) FROM ${tbl};")"
  echo "  PG ${tbl}: ${cnt} rows"
  [[ "$cnt" =~ ^[0-9]+$ ]] || { echo "ERROR: Invalid count for ${tbl}" >&2; exit 1; }
done

echo "[2/2] Restoring MongoDB archive into '${SCRATCH_MONGO_DB}'..."
mongorestore \
  "${MONGO_TOOL_ARGS[@]}" \
  --config="$MONGO_CONFIG" \
  --archive="$MONGO_PLAIN" --gzip \
  --nsInclude="zyntro_catalog.*" --nsFrom="zyntro_catalog.*" --nsTo="${SCRATCH_MONGO_DB}.*" --drop

for col in products categories; do
  cnt="$(MONGO_PW="$MONGO_PASSWORD" mongosh --host "$MONGO_HOST" --port "$MONGO_PORT" -u "$MONGO_USER" \
    --authenticationDatabase admin --password "$MONGO_PW" \
    --quiet --eval "db.getSiblingDB('${SCRATCH_MONGO_DB}').${col}.countDocuments()")"
  echo "  Mongo ${col}: ${cnt} docs"
  [[ "$cnt" -gt 0 ]] || { echo "ERROR: Expected non-zero docs in ${col}" >&2; exit 1; }
done

echo "SUCCESS: Scratch-DB backup restore verified."
