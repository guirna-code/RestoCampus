# Only for local tests on Windows. Stop before running Maven clean at the repository root.
# If pg_ctl cannot spawn a process in a restricted shell, run with -Foreground there
# and run this script normally in another shell to finish setup and load the variables.
param([string]$PgBin = "$env:ProgramFiles\PostgreSQL\17\bin", [switch]$Foreground)
$ErrorActionPreference = 'Stop'
$root = Join-Path $PSScriptRoot '..\target\restocampus-test-pg'
$cluster = Join-Path $root 'cluster'
$portFile = Join-Path $root 'port'
$passwordFile = Join-Path $root 'password'
$pgCtl = Join-Path $PgBin 'pg_ctl.exe'

if (-not (Test-Path -LiteralPath $pgCtl)) { throw "PostgreSQL tools missing in $PgBin" }
if (-not (Test-Path -LiteralPath $root)) {
    New-Item -ItemType Directory -Path $root -Force | Out-Null
    $listener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback, 0)
    try {
        $listener.Start()
        [IO.File]::WriteAllText($portFile, [string]$listener.LocalEndpoint.Port)
    } finally {
        $listener.Stop()
    }
    # Keep the random test-only credential next to its disposable cluster in ignored target/.
    $bytes = New-Object byte[] 32
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    [IO.File]::WriteAllText($passwordFile, [Convert]::ToBase64String($bytes))
}
& (Join-Path $PSScriptRoot 'TestDatabaseEnv.ps1')
$portNumber = [int](Get-Content -LiteralPath $portFile -Raw)
if (-not (Test-Path -LiteralPath (Join-Path $cluster 'PG_VERSION'))) {
    # Pre-create the leaf so initdb does not need to enumerate the profile's ancestors.
    New-Item -ItemType Directory -Path $cluster -Force | Out-Null
    & (Join-Path $PgBin 'initdb.exe') -D $cluster --no-locale --encoding=UTF8 --auth=scram-sha-256 --username=$env:RESTO_TEST_DB_USER "--pwfile=$passwordFile"
    if ($LASTEXITCODE -ne 0) { throw 'Could not initialize the separate test cluster' }
}
& $pgCtl -D $cluster status | Out-Null
if ($LASTEXITCODE -ne 0) {
    if ($Foreground) {
        & (Join-Path $PgBin 'postgres.exe') -D $cluster -h 127.0.0.1 -p $portNumber
        if ($LASTEXITCODE -ne 0) { throw 'The foreground test server exited unexpectedly' }
        return
    }
    & $pgCtl -D $cluster -l (Join-Path $root 'postgres.log') -o "-h 127.0.0.1 -p $portNumber" -w start
    if ($LASTEXITCODE -ne 0) { throw 'Failed to start the test server. See target/restocampus-test-pg/postgres.log' }
}

$previousPassword = $env:PGPASSWORD
try {
    $env:PGPASSWORD = $env:RESTO_TEST_DB_PASSWORD
    $connection = @('-h','127.0.0.1','-p',$portNumber,'-U',$env:RESTO_TEST_DB_USER,'-w')
    $psql = Join-Path $PgBin 'psql.exe'
    $found = & $psql @connection -X -d postgres -At -c "SELECT 1 FROM pg_database WHERE datname = 'restocampus_test'"
    if ($LASTEXITCODE -ne 0) { throw 'Cannot connect to the isolated test cluster' }
    if ($found -ne '1') {
        & $psql @connection -X -d postgres -c 'CREATE DATABASE restocampus_test'
        if ($LASTEXITCODE -ne 0) { throw 'Cannot create restocampus_test' }
    }
    & $psql @connection -X -d restocampus_test -c 'SELECT current_database(), inet_server_addr(), inet_server_port()'
    if ($LASTEXITCODE -ne 0) { throw 'Test connection failed' }
} finally {
    $env:PGPASSWORD = $previousPassword
}
