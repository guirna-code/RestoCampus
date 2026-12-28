# Load only RESTO_TEST_* in this PowerShell process. Never point at the system cluster.
$ErrorActionPreference = 'Stop'
$root = Join-Path $PSScriptRoot '..\target\restocampus-test-pg'
$dbPort = [int](Get-Content -LiteralPath (Join-Path $root 'port') -Raw)
if ($dbPort -lt 1024 -or $dbPort -gt 65535 -or $dbPort -eq 5432) {
    throw 'Invalid test port'
}
$env:RESTO_TEST_DB_PASSWORD = (Get-Content -LiteralPath (Join-Path $root 'password') -Raw).Trim()
if (-not $env:RESTO_TEST_DB_PASSWORD) { throw 'Missing test password' }
$env:RESTO_TEST_DB_URL = "jdbc:postgresql://127.0.0.1:$dbPort/restocampus_test"
$env:RESTO_TEST_DB_USER = 'restocampus_test'
