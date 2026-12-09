#Requires -Version 7.2
param(
    [Parameter(Mandatory)]
    [string]$MySqlBin,
    [switch]$Offline
)

$ErrorActionPreference = 'Stop'
if (-not $env:JAVA_HOME) { throw 'Set JAVA_HOME to a JDK 21 or newer before running.' }
Remove-Item Env:SPRING_PROFILES_ACTIVE -ErrorAction SilentlyContinue
$repo = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$mysql = Join-Path $MySqlBin 'mysql.exe'
$server = Join-Path $MySqlBin 'mysqld.exe'
$java = Join-Path $env:JAVA_HOME 'bin/java.exe'
foreach ($binary in $mysql, $server, $java) {
    if (-not (Test-Path -LiteralPath $binary -PathType Leaf)) { throw "Missing executable: $binary" }
}
$revision = git -C $repo rev-parse --verify HEAD
if ($LASTEXITCODE -ne 0) { throw 'Cannot resolve the checked-out revision.' }
$mavenFlags = @('--batch-mode', '--no-transfer-progress')
if ($Offline) { $mavenFlags += '--offline' }
$OutputEncoding = [System.Text.UTF8Encoding]::new($false)
$runId = [guid]::NewGuid().ToString('N').Substring(0,12)
$runRoot = Join-Path $env:TEMP "bluemoon-backend-$runId"
$null = New-Item -ItemType Directory -Path $runRoot
$datadir = Join-Path $runRoot 'data'
$listener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback,0)
$listener.Start()
$port = $listener.LocalEndpoint.Port
$listener.Stop()
$fixtureDb = "bluemoonbe1test$runId"
$freshDb = "$($fixtureDb)fresh"
$seedDb = "$($fixtureDb)seed"
$upgradeDb = "$($fixtureDb)upgrade"
Write-Output "SHA=$revision WORK=$runRoot MYSQL_PORT=$port"
& $java -version
& $server --version
$init = Start-Process -FilePath $server -ArgumentList '--no-defaults','--initialize-insecure',('--datadir="{0}"' -f $datadir),('--log-error="{0}"' -f (Join-Path $runRoot 'mysql-init.log')) -WindowStyle Hidden -Wait -PassThru
if ($init.ExitCode -ne 0) { throw "MySQL initialize exit $($init.ExitCode), log in $runRoot" }
$instance = Start-Process -FilePath $server -ArgumentList '--no-defaults',('--datadir="{0}"' -f $datadir),("--port=$port"),'--bind-address=127.0.0.1','--mysqlx=OFF','--skip-log-bin',('--log-error="{0}"' -f (Join-Path $runRoot 'mysql.log')) -WindowStyle Hidden -PassThru
function Invoke-TestSql([string]$Sql) {
    $Sql | & $mysql --no-defaults --protocol=TCP --host=127.0.0.1 "--port=$port" --user=root --default-character-set=utf8mb4 --batch --silent
    if ($LASTEXITCODE -ne 0) { throw "Isolated mysql client failed with $LASTEXITCODE" }
}
function Set-TestDatasource([string]$Name) {
    $env:SPRING_DATASOURCE_URL = "jdbc:mysql://127.0.0.1:$port/$($Name)?useSSL=false&serverTimezone=Asia/Ho_Chi_Minh&allowPublicKeyRetrieval=true"
}
function Invoke-BlueMoonSuite {
    Push-Location (Join-Path $repo 'backend')
    try {
        $log = Join-Path $runRoot "maven-test.log"
        $reportDir = Join-Path $runRoot "surefire-reports"
        & .\mvnw.cmd @mavenFlags clean test *> $log
        $mavenExit = $LASTEXITCODE
        if ($mavenExit -ne 0) { throw "Maven test failed ($mavenExit). Report directory: $runRoot" }
        Copy-Item 'target/surefire-reports' -Destination $reportDir -Recurse
        $totals = @{ tests = 0; failures = 0; errors = 0; skipped = 0 }
        $reports = Get-ChildItem -Path $reportDir -Filter 'TEST-*.xml' | Sort-Object Name
        foreach ($report in $reports) {
            $suite = ([xml](Get-Content -Raw -LiteralPath $report.FullName)).testsuite
            foreach ($column in @('tests', 'failures', 'errors', 'skipped')) {
                $totals[$column] += [int]$suite.GetAttribute($column)
            }
            "$($suite.name) total=$($suite.tests) fail=$($suite.failures) err=$($suite.errors) skip=$($suite.skipped)"
        }
        $passed = $totals.tests - $totals.failures - $totals.errors - $totals.skipped
        "Surefire total=$($totals.tests) passed=$passed fail=$($totals.failures) err=$($totals.errors) skip=$($totals.skipped)"
        if ($passed -eq 0 -or $passed -ne $totals.tests) {
            throw "Acceptance requires an activated suite with no skipped or failed tests. See $reportDir"
        }
    } finally { Pop-Location }
}
try {
    $connected = $false
    for ($attempt = 0; $attempt -lt 45; $attempt++) {
        if ($instance.HasExited) { throw "Isolated MySQL stopped during startup. See $runRoot" }
        'SELECT 1;' | & $mysql --no-defaults --protocol=TCP --host=127.0.0.1 "--port=$port" --user=root --batch --silent 2>$null | Out-Null
        if ($LASTEXITCODE -eq 0) { $connected = $true; break }
        Start-Sleep -Seconds 1
    }
    if (-not $connected) { throw "Isolated MySQL startup timed out: $runRoot" }
    $schemaSql = Get-Content (Join-Path $repo 'database/schema.sql') -Raw -Encoding UTF8
    $seedSql = Get-Content (Join-Path $repo 'database/seed_data.sql') -Raw -Encoding UTF8
    foreach ($name in $fixtureDb, $freshDb, $seedDb) {
        Invoke-TestSql ($schemaSql.Replace('bluemoon_db', $name))
    }
    foreach ($name in $fixtureDb, $seedDb) {
        Invoke-TestSql ($seedSql.Replace('bluemoon_db', $name))
    }
    $oldSchema = (git -C $repo show '79801d1:database/schema.sql') -join [Environment]::NewLine
    if ($LASTEXITCODE -ne 0) { throw 'Cannot load the historical residency schema.' }
    $oldSeed = (git -C $repo show '79801d1:database/seed_data.sql') -join [Environment]::NewLine
    if ($LASTEXITCODE -ne 0) { throw 'Cannot load the historical residency seed.' }
    Invoke-TestSql ($oldSchema.Replace('bluemoon_db', $upgradeDb))
    Invoke-TestSql ($oldSeed.Replace('bluemoon_db', $upgradeDb))
    $testPassword = [guid]::NewGuid().ToString('N')
    $env:SPRING_DATASOURCE_USERNAME = 'bm_test'
    $env:SPRING_DATASOURCE_PASSWORD = $testPassword
    $env:JWT_SECRET = [Convert]::ToBase64String([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(48))
    Invoke-TestSql ("CREATE USER 'bm_test'@'127.0.0.1' IDENTIFIED BY '{0}'; GRANT SELECT, INSERT, UPDATE, DELETE, TRIGGER ON {1}.* TO 'bm_test'@'127.0.0.1'; GRANT SELECT, INSERT, UPDATE ON {2}.* TO 'bm_test'@'127.0.0.1'; GRANT SELECT, INSERT, UPDATE ON {3}.* TO 'bm_test'@'127.0.0.1'; GRANT ALL PRIVILEGES ON {4}.* TO 'bm_test'@'127.0.0.1';" -f $testPassword,$fixtureDb,$freshDb,$seedDb,$upgradeDb)
    Set-TestDatasource $freshDb
    $env:BE1_FRESH_TEST_DB = $freshDb
    $env:BE1_FRESH_TEST_URL = $env:SPRING_DATASOURCE_URL
    Set-TestDatasource $seedDb
    $env:BE1_SEEDED_TEST_DB = $seedDb
    $env:BE1_SEEDED_TEST_URL = $env:SPRING_DATASOURCE_URL
    Set-TestDatasource $upgradeDb
    $env:BE1_UPGRADE_TEST_DB = $upgradeDb
    $env:BE1_UPGRADE_TEST_URL = $env:SPRING_DATASOURCE_URL
    Set-TestDatasource $fixtureDb
    $env:BE1_ACCOUNT_TEST_DB = $fixtureDb
    $env:BE1_RESIDENCE_TEST_DB = $fixtureDb
    $env:BLUEMOON_FLOW_TEST_DB = $fixtureDb
    $stateSql = Get-Content (Join-Path $repo 'database/migrations/residency_upgrade_state.sql') -Raw -Encoding UTF8
    foreach($name in $freshDb,$seedDb,$upgradeDb) { Invoke-TestSql ("USE $name;" + [Environment]::NewLine + $stateSql) }
    Invoke-TestSql ("USE $seedDb; SELECT 'seed-before-http', COUNT(*), SUM(end_date IS NULL) FROM residency_memberships;")
    $legacyParkingDb = "bluemoonparking$runId"
    $parkingSchema = (git -C $repo show 'cf9418b:database/schema.sql') -join [Environment]::NewLine
    if ($LASTEXITCODE -ne 0) { throw 'Cannot load the historical parking schema.' }
    $parkingSeed = (git -C $repo show 'cf9418b:database/seed_data.sql') -join [Environment]::NewLine
    if ($LASTEXITCODE -ne 0) { throw 'Cannot load the historical parking seed.' }
    Invoke-TestSql ($parkingSchema.Replace('bluemoon_db', $legacyParkingDb))
    Invoke-TestSql ($parkingSeed.Replace('bluemoon_db', $legacyParkingDb))
    Invoke-TestSql ("USE $legacyParkingDb; INSERT INTO fee_types (id,name,category,unit_price) VALUES (901,'Phí gửi xe chung','GUI_XE',75000),(902,'Phí cho xe máy và ô tô','GUI_XE',75000),(903,'Phí OTO cư dân','GUI_XE',75000),(904,'Phí XE MAY cư dân','GUI_XE',75000);")
    $sumQuery = "USE $legacyParkingDb; SELECT CONCAT_WS(':', COUNT(*), SUM(amount_due), SUM(amount_paid)) FROM payments;"
    $beforeParkingPayments = @(Invoke-TestSql $sumQuery)
    $parkingMigration = Get-Content (Join-Path $repo 'database/migrations/004_parking_vehicle_type.sql') -Raw -Encoding UTF8
    Invoke-TestSql ("USE $legacyParkingDb;" + [Environment]::NewLine + $parkingMigration)
    $classificationQuery = "USE $legacyParkingDb; SELECT CONCAT_WS(':', id, COALESCE(parking_vehicle_type,'UNKNOWN')) FROM fee_types WHERE category='GUI_XE' ORDER BY id;"
    $expectedParking = '5:XE_MAY,6:O_TO,901:UNKNOWN,902:UNKNOWN,903:O_TO,904:XE_MAY'
    $assignments = @(Invoke-TestSql $classificationQuery) -join ','
    if ($assignments -ne $expectedParking) { throw "Unexpected legacy classification $assignments" }
    Write-Output "Parking migration classification=$assignments"
    Invoke-TestSql ("USE $legacyParkingDb; UPDATE fee_types SET name='Phí hầm nhóm A' WHERE id=6;")
    Invoke-TestSql ("USE $legacyParkingDb;" + [Environment]::NewLine + $parkingMigration)
    if ((@(Invoke-TestSql $classificationQuery) -join ',') -ne $expectedParking) { throw 'Rerun changed recorded classification' }
    if ((@(Invoke-TestSql $sumQuery) -join ',') -ne ($beforeParkingPayments -join ',')) { throw 'Migration changed stored payments' }
    Write-Output 'Parking migration rerun preserved classifications and payment totals.'

    Invoke-BlueMoonSuite
    $reconcileSql = Get-Content (Join-Path $repo 'database/migrations/residency_reconciliation.sql') -Raw -Encoding UTF8
    Invoke-TestSql ("USE $upgradeDb;" + [Environment]::NewLine + $stateSql)
    Invoke-TestSql ("USE $upgradeDb;" + [Environment]::NewLine + $reconcileSql)
    Invoke-TestSql ("USE $seedDb; SELECT 'seed-after-http', resident_id, apartment_id, start_date, end_date FROM residency_memberships WHERE resident_id=2 ORDER BY start_date;")

    $smokeDb = "$($fixtureDb)smoke"
    Invoke-TestSql ($schemaSql.Replace('bluemoon_db', $smokeDb))
    Invoke-TestSql "GRANT SELECT, INSERT, UPDATE ON $smokeDb.* TO 'bm_test'@'127.0.0.1';"
    Set-TestDatasource $smokeDb
    Remove-Item Env:SPRING_PROFILES_ACTIVE, Env:BLUEMOON_DEV_ADMIN_USERNAME, Env:BLUEMOON_DEV_ADMIN_PASSWORD -ErrorAction SilentlyContinue
    Push-Location (Join-Path $repo 'backend')
    try {
        & .\mvnw.cmd @mavenFlags '-DskipTests' package *> (Join-Path $runRoot 'maven-package.log')
        if ($LASTEXITCODE -ne 0) { throw "Maven package failed. See $runRoot." }
        $appJar = Get-ChildItem target -Filter '*.jar' | Select-Object -First 1
        if (-not $appJar) { throw 'Packaged backend JAR missing.' }
    } finally { Pop-Location }
    $httpListener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback, 0)
    $httpListener.Start()
    $env:SERVER_PORT = [string]$httpListener.LocalEndpoint.Port
    $httpListener.Stop()
    $env:SERVER_ADDRESS = '127.0.0.1'
    $env:SPRING_PROFILES_ACTIVE = 'dev-bootstrap'
    $env:BLUEMOON_DEV_ADMIN_USERNAME = "admin_example_$runId"
    $env:BLUEMOON_DEV_ADMIN_PASSWORD = [guid]::NewGuid().ToString('N')
    $loginPayload = @{
        username = $env:BLUEMOON_DEV_ADMIN_USERNAME
        password = $env:BLUEMOON_DEV_ADMIN_PASSWORD
    } | ConvertTo-Json -Compress
    $httpBase = "http://127.0.0.1:$env:SERVER_PORT"
    foreach ($phase in @('bootstrap', 'normal')) {
        $backend = Start-Process -FilePath $java -ArgumentList '-jar', ('"{0}"' -f $appJar.FullName) -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $runRoot "app-$phase.log") -RedirectStandardError (Join-Path $runRoot "app-$phase.err")
        try {
            $ready = $false
            for ($attempt = 0; $attempt -lt 60; $attempt++) {
                if ($backend.HasExited) { throw "Backend stopped during $phase. See $runRoot." }
                try {
                    $auth = Invoke-WebRequest -Uri "$httpBase/api/auth/login" -Method Post -ContentType 'application/json' -Body $loginPayload -TimeoutSec 5 -SkipHttpErrorCheck
                    if ($auth.StatusCode -eq 200) { $ready = $true; break }
                } catch [System.Net.Http.HttpRequestException], [System.OperationCanceledException], [System.TimeoutException] {
                    # The listener or bootstrap transaction can still be starting.
                }
                Start-Sleep -Seconds 1
            }
            if (-not $ready) { throw "Could not log in during $phase. See $runRoot." }
            $token = ($auth.Content | ConvertFrom-Json).token
            $queue = Invoke-WebRequest -Uri "$httpBase/api/admin/users/pending" -Headers @{ Authorization = "Bearer $token" } -SkipHttpErrorCheck
            if ($queue.StatusCode -ne 200) { throw "ADMIN queue returned HTTP $($queue.StatusCode) during $phase." }
            "$phase login HTTP $($auth.StatusCode); ADMIN pending HTTP $($queue.StatusCode)"
        } finally {
            if (-not $backend.HasExited) { Stop-Process -InputObject $backend; $backend.WaitForExit() }
            Remove-Item Env:SPRING_PROFILES_ACTIVE, Env:BLUEMOON_DEV_ADMIN_USERNAME, Env:BLUEMOON_DEV_ADMIN_PASSWORD -ErrorAction SilentlyContinue
        }
    }
} finally {
    if (-not $instance.HasExited) {
        & (Join-Path $MySqlBin 'mysqladmin.exe') --no-defaults --protocol=TCP --host=127.0.0.1 "--port=$port" --user=root shutdown 2>$null
        if ($LASTEXITCODE -ne 0 -and -not $instance.HasExited) { Stop-Process -InputObject $instance }
    }
}
