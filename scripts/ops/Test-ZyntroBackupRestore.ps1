param(
    [Parameter(Mandatory = $true)][string]$PgBackup,
    [Parameter(Mandatory = $true)][string]$MongoBackup,
    [string]$PgContainer = "zyntro-postgres",
    [string]$PgUser = "zyntro_user",
    [string]$MongoContainer = "zyntro-mongodb",
    [string]$MongoUser = "zyntro_mongo",
    [string]$MongoPassword = $(if ($env:MONGO_PASSWORD) { $env:MONGO_PASSWORD } else { "zyntro_dev_password" }),
    [string]$MongoSourceDb = "zyntro_catalog"
)

$ErrorActionPreference = "Stop"
$scratchPg = "zyntro_dr_verify"
$scratchMongo = "zyntro_catalog_dr_verify"
$pgTemp = "/tmp/zyntro-verify.dump"
$mongoTemp = "/tmp/zyntro-verify.archive.gz"

function Assert-Checksum([string]$FilePath) {
    if (-not (Test-Path $FilePath) -or (Get-Item $FilePath).Length -le 0) {
        throw "Backup file missing or empty: $FilePath"
    }
    $sumFile = "$FilePath.sha256"
    if (Test-Path $sumFile) {
        $expected = ((Get-Content $sumFile -Raw).Trim() -split "\s+")[0].ToLowerInvariant()
        $actual = (Get-FileHash -Algorithm SHA256 -Path $FilePath).Hash.ToLowerInvariant()
        if ($expected -ne $actual) {
            throw "SHA-256 mismatch for $FilePath (expected $expected, got $actual)"
        }
        Write-Host "  SHA-256 OK: $(Split-Path -Leaf $FilePath)"
    }
}

$mongoAdminUri = "mongodb://${MongoUser}:${MongoPassword}@127.0.0.1:27017/?authSource=admin"
$mongoScratchUri = "mongodb://${MongoUser}:${MongoPassword}@127.0.0.1:27017/${scratchMongo}?authSource=admin"

try {
    Write-Host "[1/3] Validating backup integrity..."
    Assert-Checksum $PgBackup
    Assert-Checksum $MongoBackup

    Write-Host "[2/3] Restoring PostgreSQL dump into scratch DB '$scratchPg'..."
    docker cp $PgBackup "${PgContainer}:${pgTemp}"
    if ($LASTEXITCODE -ne 0) { throw "docker cp PG dump failed" }
    docker exec $PgContainer psql -U $PgUser -d postgres -c "DROP DATABASE IF EXISTS $scratchPg WITH (FORCE);" -c "CREATE DATABASE $scratchPg;" | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Failed to create scratch PG DB" }
    docker exec $PgContainer pg_restore -U $PgUser -d $scratchPg --no-owner --no-privileges $pgTemp
    if ($LASTEXITCODE -ne 0) { throw "pg_restore failed with exit code $LASTEXITCODE" }

    foreach ($tbl in @("users", "sku_inventory", "orders", "admin_audit_logs")) {
        $cnt = (docker exec $PgContainer psql -U $PgUser -d $scratchPg -tAc "SELECT count(*) FROM $tbl;").Trim()
        if ($LASTEXITCODE -ne 0 -or $cnt -notmatch '^\d+$') {
            throw "Invalid row count for PostgreSQL table $tbl"
        }
        Write-Host "  PG ${tbl}: $cnt rows"
    }

    Write-Host "[3/3] Restoring MongoDB archive into scratch DB '$scratchMongo'..."
    docker cp $MongoBackup "${MongoContainer}:${mongoTemp}"
    if ($LASTEXITCODE -ne 0) { throw "docker cp Mongo archive failed" }
    docker exec $MongoContainer mongorestore "--uri=$mongoAdminUri" "--archive=$mongoTemp" --gzip "--nsInclude=${MongoSourceDb}.*" "--nsFrom=${MongoSourceDb}.*" "--nsTo=${scratchMongo}.*" --drop | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "mongorestore failed with exit code $LASTEXITCODE" }

    foreach ($col in @("products", "categories")) {
        $cnt = (docker exec $MongoContainer mongosh $mongoScratchUri --quiet --eval "db.${col}.countDocuments()").Trim()
        if ($LASTEXITCODE -ne 0 -or $cnt -notmatch '^\d+$' -or [int]$cnt -le 0) {
            throw "Expected non-zero docs in MongoDB collection $col (got '$cnt')"
        }
        Write-Host "  Mongo ${col}: $cnt docs"
    }

    Write-Host "SUCCESS: Scratch-DB backup restore verified."
}
finally {
    Write-Host "[cleanup] Dropping scratch databases and temp files..."
    docker exec $PgContainer psql -U $PgUser -d postgres -c "DROP DATABASE IF EXISTS $scratchPg WITH (FORCE);" *> $null
    docker exec $PgContainer rm -f $pgTemp *> $null
    docker exec $MongoContainer mongosh $mongoAdminUri --quiet --eval "db.getSiblingDB('${scratchMongo}').dropDatabase()" *> $null
    docker exec $MongoContainer rm -f $mongoTemp *> $null
}
