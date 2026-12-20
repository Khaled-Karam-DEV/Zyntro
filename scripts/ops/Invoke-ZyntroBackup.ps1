param(
    [string]$BackupDir = ".\backups",
    [int]$RetentionDays = 14,
    [string]$PgContainer = "zyntro-postgres",
    [string]$PgUser = "zyntro_user",
    [string]$PgDb = "zyntro",
    [string]$MongoContainer = "zyntro-mongodb",
    [string]$MongoUser = "zyntro_mongo",
    [string]$MongoPassword = $(if ($env:MONGO_PASSWORD) { $env:MONGO_PASSWORD } else { "zyntro_dev_password" }),
    [string]$MongoDb = "zyntro_catalog"
)

$ErrorActionPreference = "Stop"

New-Item -ItemType Directory -Force -Path $BackupDir | Out-Null
$timestamp = [DateTime]::UtcNow.ToString("yyyyMMddTHHmmssZ")
$pgFile = Join-Path $BackupDir "zyntro-pg-$timestamp.dump"
$mongoFile = Join-Path $BackupDir "zyntro-mongo-$timestamp.archive.gz"

Write-Host "[1/3] Dumping PostgreSQL '$PgDb' from container '$PgContainer'..."
$pgTemp = "/tmp/zyntro-pg-$timestamp.dump"
docker exec $PgContainer pg_dump -U $PgUser -d $PgDb --format=custom --no-owner --no-privileges --file=$pgTemp
if ($LASTEXITCODE -ne 0) { throw "pg_dump failed with exit code $LASTEXITCODE" }
docker cp "${PgContainer}:${pgTemp}" $pgFile
if ($LASTEXITCODE -ne 0) { throw "docker cp for pg_dump failed" }
docker exec $PgContainer rm -f $pgTemp | Out-Null

if (-not (Test-Path $pgFile) -or (Get-Item $pgFile).Length -le 0) {
    throw "PostgreSQL backup file is empty or missing: $pgFile"
}
$pgHash = (Get-FileHash -Algorithm SHA256 -Path $pgFile).Hash.ToLowerInvariant()
"$pgHash  $(Split-Path -Leaf $pgFile)" | Set-Content -Path "$pgFile.sha256" -Encoding ASCII

Write-Host "[2/3] Dumping MongoDB '$MongoDb' from container '$MongoContainer'..."
$mongoTemp = "/tmp/zyntro-mongo-$timestamp.archive.gz"
$mongoCfgLocal = Join-Path ([System.IO.Path]::GetTempPath()) "zyntro-mongo-cfg-$timestamp.yml"
$mongoCfgRemote = "/tmp/zyntro-mongo-cfg-$timestamp.yml"
try {
    [System.IO.File]::WriteAllText($mongoCfgLocal, "password: $(ConvertTo-Json -Compress $MongoPassword)`n", [System.Text.UTF8Encoding]::new($false))
    docker cp $mongoCfgLocal "${MongoContainer}:${mongoCfgRemote}"
    if ($LASTEXITCODE -ne 0) { throw "docker cp for mongo config failed" }
    docker exec $MongoContainer chmod 600 $mongoCfgRemote
    docker exec $MongoContainer mongodump --host 127.0.0.1 --port 27017 --username $MongoUser --authenticationDatabase admin --config $mongoCfgRemote --db $MongoDb --archive=$mongoTemp --gzip
    if ($LASTEXITCODE -ne 0) { throw "mongodump failed with exit code $LASTEXITCODE" }
}
finally {
    if (Test-Path $mongoCfgLocal) { Remove-Item -Force $mongoCfgLocal -ErrorAction SilentlyContinue }
    docker exec $MongoContainer rm -f $mongoCfgRemote *> $null
}
docker cp "${MongoContainer}:${mongoTemp}" $mongoFile
if ($LASTEXITCODE -ne 0) { throw "docker cp for mongodump failed" }
docker exec $MongoContainer rm -f $mongoTemp | Out-Null

if (-not (Test-Path $mongoFile) -or (Get-Item $mongoFile).Length -le 0) {
    throw "MongoDB backup file is empty or missing: $mongoFile"
}
$mongoHash = (Get-FileHash -Algorithm SHA256 -Path $mongoFile).Hash.ToLowerInvariant()
"$mongoHash  $(Split-Path -Leaf $mongoFile)" | Set-Content -Path "$mongoFile.sha256" -Encoding ASCII

Write-Host "[3/3] Pruning backups older than $RetentionDays days..."
$cutoff = (Get-Date).AddDays(-$RetentionDays)
Get-ChildItem -Path $BackupDir -Filter "zyntro-*" -File | Where-Object { $_.LastWriteTime -lt $cutoff } | Remove-Item -Force

Write-Host "SUCCESS: Created backups:"
Write-Host "  PG:    $pgFile ($((Get-Item $pgFile).Length) bytes)"
Write-Host "  Mongo: $mongoFile ($((Get-Item $mongoFile).Length) bytes)"
[PSCustomObject]@{
    PostgresBackup = (Resolve-Path $pgFile).Path
    MongoBackup    = (Resolve-Path $mongoFile).Path
    Timestamp      = $timestamp
}
