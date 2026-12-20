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

$mongoCfgLocal = Join-Path ([System.IO.Path]::GetTempPath()) "zyntro-mongo-verify-cfg-$([Guid]::NewGuid().ToString('N')).yml"
$mongoJsLocal = Join-Path ([System.IO.Path]::GetTempPath()) "zyntro-mongo-verify-$([Guid]::NewGuid().ToString('N')).js"
$mongoCfgRemote = "/tmp/zyntro-verify-mongo-cfg.yml"
$mongoJsRemote = "/tmp/zyntro-verify-mongo.js"
$mongoJs = @'
db.getSiblingDB("admin").auth(process.env.MONGO_USR, process.env.MONGO_PW);
const target = db.getSiblingDB(process.env.MONGO_DST);
if (process.env.MONGO_OP === "drop") {
  target.dropDatabase();
} else {
  print(target.getCollection(process.env.MONGO_COL).countDocuments());
}
'@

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
    [System.IO.File]::WriteAllText($mongoCfgLocal, "password: $(ConvertTo-Json -Compress $MongoPassword)`n", [System.Text.UTF8Encoding]::new($false))
    [System.IO.File]::WriteAllText($mongoJsLocal, $mongoJs, [System.Text.UTF8Encoding]::new($false))
    docker cp $mongoCfgLocal "${MongoContainer}:${mongoCfgRemote}"
    if ($LASTEXITCODE -ne 0) { throw "docker cp mongo config failed" }
    docker cp $mongoJsLocal "${MongoContainer}:${mongoJsRemote}"
    if ($LASTEXITCODE -ne 0) { throw "docker cp mongo verify script failed" }
    docker exec $MongoContainer chmod 600 $mongoCfgRemote $mongoJsRemote
    docker cp $MongoBackup "${MongoContainer}:${mongoTemp}"
    if ($LASTEXITCODE -ne 0) { throw "docker cp Mongo archive failed" }
    docker exec $MongoContainer mongorestore --host 127.0.0.1 --port 27017 --username $MongoUser --authenticationDatabase admin --config $mongoCfgRemote --archive=$mongoTemp --gzip "--nsInclude=${MongoSourceDb}.*" "--nsFrom=${MongoSourceDb}.*" "--nsTo=${scratchMongo}.*" --drop | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "mongorestore failed with exit code $LASTEXITCODE" }

    foreach ($col in @("products", "categories")) {
        $cnt = (docker exec -e "MONGO_PW=$MongoPassword" -e "MONGO_USR=$MongoUser" -e "MONGO_DST=$scratchMongo" -e "MONGO_COL=$col" -e "MONGO_OP=count" $MongoContainer mongosh --host 127.0.0.1 --port 27017 --quiet $mongoJsRemote).Trim()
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
    if (Test-Path $mongoJsLocal) {
        docker exec -e "MONGO_PW=$MongoPassword" -e "MONGO_USR=$MongoUser" -e "MONGO_DST=$scratchMongo" -e "MONGO_OP=drop" $MongoContainer mongosh --host 127.0.0.1 --port 27017 --quiet $mongoJsRemote *> $null
        Remove-Item -Force $mongoJsLocal -ErrorAction SilentlyContinue
    }
    if (Test-Path $mongoCfgLocal) { Remove-Item -Force $mongoCfgLocal -ErrorAction SilentlyContinue }
    docker exec $MongoContainer rm -f $mongoTemp $mongoCfgRemote $mongoJsRemote *> $null
}
