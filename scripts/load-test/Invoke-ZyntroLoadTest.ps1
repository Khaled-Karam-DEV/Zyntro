param(
    [string]$BaseUrl = "http://localhost:8080",
    [string]$DockerBaseUrl = "http://host.docker.internal:8080",
    [string]$PgContainer = "zyntro-postgres",
    [string]$PgUser = "zyntro_user",
    [string]$PgDb = "zyntro",
    [string]$MongoContainer = "zyntro-mongodb",
    [string]$MongoUser = "zyntro_mongo",
    [string]$MongoDb = "zyntro_catalog",
    [string]$RedisContainer = "zyntro-redis",
    [int]$TargetStock = 5,
    [int]$BuyerCount = 100
)

$ErrorActionPreference = "Stop"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$repoRoot = (Resolve-Path (Join-Path $scriptDir "..\..")).Path
$envFile = Join-Path $repoRoot ".env"
$envMap = @{}
if (Test-Path -LiteralPath $envFile) {
    Get-Content -LiteralPath $envFile | ForEach-Object {
        $line = $_.Trim()
        if ($line -and -not $line.StartsWith("#") -and $line.Contains("=")) {
            $parts = $line.Split("=", 2)
            $envMap[$parts[0].Trim()] = $parts[1].Trim()
        }
    }
}
$mongoAuthValue = if ($env:MONGO_PASSWORD) { $env:MONGO_PASSWORD } elseif ($envMap.ContainsKey("MONGO_PASSWORD")) { $envMap["MONGO_PASSWORD"] } else { "" }
$redisAuthValue = if ($env:REDIS_PASSWORD) { $env:REDIS_PASSWORD } elseif ($envMap.ContainsKey("REDIS_PASSWORD")) { $envMap["REDIS_PASSWORD"] } else { "" }
$utf8NoBom = [System.Text.UTF8Encoding]::new($false)
$hasNativeK6 = [bool](Get-Command k6 -ErrorAction SilentlyContinue)
$runBaseUrl = if ($hasNativeK6) { $BaseUrl } else { $DockerBaseUrl }

function Invoke-K6Script {
    param([string]$ScriptName, [hashtable]$EnvVars)
    if ($hasNativeK6) {
        $argsList = @("run")
        foreach ($kv in $EnvVars.GetEnumerator()) {
            $argsList += @("-e", "$($kv.Key)=$($kv.Value)")
        }
        $argsList += (Join-Path $scriptDir $ScriptName)
        & k6 @argsList
    } else {
        $argsList = @("run", "--rm", "--add-host=host.docker.internal:host-gateway", "-v", "${scriptDir}:/scripts:ro")
        foreach ($kv in $EnvVars.GetEnumerator()) {
            $argsList += @("-e", "$($kv.Key)=$($kv.Value)")
        }
        $argsList += @("grafana/k6:0.55.0", "run", "/scripts/$ScriptName")
        & docker @argsList
    }
    if ($LASTEXITCODE -ne 0) {
        throw "k6 script '$ScriptName' failed with exit code $LASTEXITCODE"
    }
}

function Invoke-PsqlFile {
    param([string]$SqlContent)
    $tmp = Join-Path $scriptDir "tmp-psql-$([guid]::NewGuid().ToString('N')).sql"
    $containerPath = "/tmp/$(Split-Path -Leaf $tmp)"
    try {
        [System.IO.File]::WriteAllText($tmp, $SqlContent, $utf8NoBom)
        & docker cp $tmp "${PgContainer}:${containerPath}" | Out-Null
        if ($LASTEXITCODE -ne 0) { throw "docker cp SQL failed" }
        $out = & docker exec $PgContainer psql -U $PgUser -d $PgDb -v ON_ERROR_STOP=1 -t -A -f $containerPath
        if ($LASTEXITCODE -ne 0) { throw "psql execution failed" }
        return $out
    } finally {
        & docker exec $PgContainer rm -f $containerPath 2>$null | Out-Null
        Remove-Item -LiteralPath $tmp -Force -ErrorAction SilentlyContinue
    }
}

function Sync-RestoredSkuState {
    param([string]$Sku, [int]$Qty)
    if ($mongoAuthValue) {
        $jsPath = Join-Path $scriptDir "tmp-mongo-sync-$([guid]::NewGuid().ToString('N')).js"
        $containerJs = "/tmp/$(Split-Path -Leaf $jsPath)"
        $jsContent = @"
const adminDb = db.getSiblingDB('admin');
if (!adminDb.auth(process.env.MONGO_USER, process.env.MONGO_PASS)) {
  throw new Error('MongoDB auth failed during load-test SKU sync');
}
const targetDb = db.getSiblingDB(process.env.MONGO_DB);
const qty = Number(process.env.TARGET_QTY);
targetDb.products.updateOne(
  { 'variants.sku': process.env.TARGET_SKU },
  { `$set: { 'variants.`$[v].stockQuantity': qty, 'variants.`$[v].inStock': qty > 0 } },
  { arrayFilters: [{ 'v.sku': process.env.TARGET_SKU }] }
);
"@
        try {
            [System.IO.File]::WriteAllText($jsPath, $jsContent, $utf8NoBom)
            & docker cp $jsPath "${MongoContainer}:${containerJs}" | Out-Null
            if ($LASTEXITCODE -ne 0) { throw "docker cp Mongo sync script failed" }
            & docker exec -e "MONGO_USER=$MongoUser" -e "MONGO_PASS=$mongoAuthValue" -e "MONGO_DB=$MongoDb" -e "TARGET_SKU=$Sku" -e "TARGET_QTY=$Qty" $MongoContainer mongosh --quiet --file $containerJs | Out-Null
            if ($LASTEXITCODE -ne 0) { throw "mongosh SKU sync failed" }
        } finally {
            & docker exec $MongoContainer rm -f $containerJs 2>$null | Out-Null
            Remove-Item -LiteralPath $jsPath -Force -ErrorAction SilentlyContinue
        }
    }
    if ($redisAuthValue) {
        & docker exec -e "REDISCLI_AUTH=$redisAuthValue" $RedisContainer redis-cli INCR zyntro:catalog:v1:gen | Out-Null
    }
}

Write-Host "=== Phase 13 k6 Load Test Suite ===" -ForegroundColor Cyan
Write-Host "Mode: $(if ($hasNativeK6) { 'Native k6' } else { 'Docker grafana/k6:0.55.0' }) | Target: $runBaseUrl"

# Discover a real published product slug & affordable in-stock SKU + pickup branch
$productsResp = Invoke-RestMethod -Uri "$BaseUrl/api/v1/products?page=0&size=20&locale=en" -Method GET
$candidateSlug = $null
$candidateSku = $null
$candidatePrice = $null
foreach ($item in $productsResp.data.items) {
    $slugToTry = if ($item.canonicalSlug) { $item.canonicalSlug } else { $item.slug }
    if (-not $slugToTry) { continue }
    $detail = Invoke-RestMethod -Uri "$BaseUrl/api/v1/products/${slugToTry}?locale=en" -Method GET
    $v = $detail.data.variants | Where-Object { $_.inStock -and $_.price -gt 0 -and $_.price -le 50000 } | Select-Object -First 1
    if ($v) {
        $candidateSlug = $detail.data.canonicalSlug
        $candidateSku = $v.sku
        $candidatePrice = [decimal]$v.price
        break
    }
}
if (-not $candidateSlug -or -not $candidateSku) {
    throw "No eligible in-stock product SKU (<= 50,000 EGP) found for stampede test."
}
if ($candidateSku -notmatch '^[A-Za-z0-9._-]+$') {
    throw "Unsafe SKU format returned from catalog API: $candidateSku"
}

$branchesResp = Invoke-RestMethod -Uri "$BaseUrl/api/v1/delivery/branches?locale=en" -Method GET
$branch = $branchesResp.data | Where-Object { $_.heavyPickupEnabled } | Select-Object -First 1
if (-not $branch) { $branch = $branchesResp.data | Select-Object -First 1 }
if (-not $branch) { throw "No store pickup branch found." }

Write-Host "Selected Slug: $candidateSlug | SKU: $candidateSku | Price: $candidatePrice EGP | Branch: $($branch.id)"

# 1. Hot Read Spike
Write-Host "`n--- Running 1/2: Hot Read Spike (50 VUs) ---" -ForegroundColor Yellow
Invoke-K6Script -ScriptName "hot-read-spike.js" -EnvVars @{
    BASE_URL     = $runBaseUrl
    PRODUCT_SLUG = $candidateSlug
}

# 2. Last-Unit Checkout Stampede (100 concurrent buyers vs. available_qty = 5)
Write-Host "`n--- Preparing 2/2: Last-Unit Checkout Stampede ($BuyerCount buyers vs. $TargetStock units) ---" -ForegroundColor Yellow
$runId = [guid]::NewGuid().ToString("N").Substring(0, 8)
$emailPrefix = "k6.stampede.$runId."
$rngBytes = New-Object byte[] 16
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($rngBytes)
$sharedSecret = "Lt!" + [Convert]::ToBase64String($rngBytes).Replace("+", "a").Replace("/", "b").Replace("=", "")
$seedEmail = "${emailPrefix}seed@zyntro.local"
$tokensPath = Join-Path $scriptDir "tmp-stampede-tokens.json"
$originalQtyRaw = Invoke-PsqlFile -SqlContent "SELECT available_qty FROM sku_inventory WHERE sku = '$candidateSku';"
$originalQty = [int]($originalQtyRaw | Select-Object -Last 1).Trim()
Write-Host "Snapshotted SKU '$candidateSku' original available_qty = $originalQty"

try {
    # Register 1 seed user to grab a valid BCrypt password_hash
    Invoke-RestMethod -Uri "$BaseUrl/api/v1/auth/register" -Method POST -ContentType "application/json" -Body (@{
        fullName = "K6 Seed Buyer"
        email    = $seedEmail
        password = $sharedSecret
    } | ConvertTo-Json) | Out-Null

    # Mark seed user verified & create remaining synthetic buyers sharing that BCrypt hash
    $sqlLines = [System.Collections.Generic.List[string]]::new()
    $sqlLines.Add("UPDATE users SET email_verified = TRUE WHERE email = '$seedEmail';")
    $sqlLines.Add("INSERT INTO users (id, email, password_hash, full_name, role, email_verified, phone_verified, deleted) ")
    $sqlLines.Add("SELECT gen_random_uuid(), '${emailPrefix}' || gs || '@zyntro.local', (SELECT password_hash FROM users WHERE email = '$seedEmail'), 'K6 Buyer ' || gs, 'CUSTOMER', TRUE, FALSE, FALSE ")
    $sqlLines.Add("FROM generate_series(1, $($BuyerCount - 1)) AS gs;")
    $sqlLines.Add("UPDATE sku_inventory SET available_qty = $TargetStock, reserved_qty = 0 WHERE sku = '$candidateSku';")
    Invoke-PsqlFile -SqlContent ($sqlLines -join "`n") | Out-Null

    # Log in all buyers and pre-populate their carts so checkout fires simultaneously
    $buyersList = [System.Collections.Generic.List[hashtable]]::new()
    $emails = @($seedEmail)
    for ($i = 1; $i -lt $BuyerCount; $i++) {
        $emails += "${emailPrefix}${i}@zyntro.local"
    }

    foreach ($email in $emails) {
        $loginRes = Invoke-RestMethod -Uri "$BaseUrl/api/v1/auth/login" -Method POST -ContentType "application/json" -Body (@{
            email    = $email
            password = $sharedSecret
        } | ConvertTo-Json)
        $token = $loginRes.data.accessToken
        Invoke-RestMethod -Uri "$BaseUrl/api/v1/cart/items?locale=en" -Method POST -ContentType "application/json" -Headers @{
            Authorization = "Bearer $token"
        } -Body (@{
            sku      = $candidateSku
            quantity = 1
        } | ConvertTo-Json) | Out-Null
        $buyersList.Add(@{ email = $email; accessToken = $token })
    }

    [System.IO.File]::WriteAllText($tokensPath, ($buyersList | ConvertTo-Json -Depth 4), $utf8NoBom)

    Write-Host "Firing $BuyerCount concurrent checkout requests..." -ForegroundColor Yellow
    Invoke-K6Script -ScriptName "checkout-stampede.js" -EnvVars @{
        BASE_URL                = $runBaseUrl
        STAMPEDE_TOKENS_FILE    = if ($hasNativeK6) { $tokensPath } else { "/scripts/tmp-stampede-tokens.json" }
        STAMPEDE_BRANCH_ID      = $branch.id
        STAMPEDE_EXPECTED_TOTAL = $candidatePrice.ToString("0.00", [System.Globalization.CultureInfo]::InvariantCulture)
        STAMPEDE_TARGET_STOCK   = "$TargetStock"
    }

    $afterQtyRaw = Invoke-PsqlFile -SqlContent "SELECT available_qty FROM sku_inventory WHERE sku = '$candidateSku';"
    $afterQty = [int]($afterQtyRaw | Select-Object -Last 1).Trim()
    $createdOrdersRaw = Invoke-PsqlFile -SqlContent "SELECT COUNT(*) FROM orders o JOIN users u ON o.user_id = u.id WHERE u.email LIKE '${emailPrefix}%';"
    $createdOrders = [int]($createdOrdersRaw | Select-Object -Last 1).Trim()

    Write-Host "Post-stampede verification: createdOrders=$createdOrders (expected $TargetStock), available_qty=$afterQty (expected 0)" -ForegroundColor Green
    if ($createdOrders -ne $TargetStock -or $afterQty -ne 0) {
        throw "Stampede invariant violated! createdOrders=$createdOrders, available_qty=$afterQty"
    }
    Write-Host "PASS: Exact $TargetStock orders created, 0 negative stock, 0 HTTP 500s." -ForegroundColor Green
} finally {
    Write-Host "Cleaning up synthetic buyers, orders, and restoring SKU stock..." -ForegroundColor DarkGray
    Remove-Item -LiteralPath $tokensPath -Force -ErrorAction SilentlyContinue
    $cleanupSql = @"
DELETE FROM order_status_history WHERE order_id IN (SELECT o.id FROM orders o JOIN users u ON o.user_id = u.id WHERE u.email LIKE '${emailPrefix}%');
DELETE FROM order_items WHERE order_id IN (SELECT o.id FROM orders o JOIN users u ON o.user_id = u.id WHERE u.email LIKE '${emailPrefix}%');
DELETE FROM orders WHERE user_id IN (SELECT id FROM users WHERE email LIKE '${emailPrefix}%');
DELETE FROM refresh_tokens WHERE user_id IN (SELECT id FROM users WHERE email LIKE '${emailPrefix}%');
DELETE FROM verification_tokens WHERE user_id IN (SELECT id FROM users WHERE email LIKE '${emailPrefix}%');
DELETE FROM users WHERE email LIKE '${emailPrefix}%';
UPDATE sku_inventory SET available_qty = $originalQty, reserved_qty = 0 WHERE sku = '$candidateSku';
"@
    Invoke-PsqlFile -SqlContent $cleanupSql | Out-Null
    Sync-RestoredSkuState -Sku $candidateSku -Qty $originalQty
}
