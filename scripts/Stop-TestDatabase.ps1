param([string]$PgBin = "$env:ProgramFiles\PostgreSQL\17\bin")
$ErrorActionPreference = 'Stop'
$cluster = Join-Path $PSScriptRoot '..\target\restocampus-test-pg\cluster'
if (Test-Path -LiteralPath (Join-Path $cluster 'postmaster.pid')) {
    & (Join-Path $PgBin 'pg_ctl.exe') -D $cluster -m fast -w stop
    if ($LASTEXITCODE -ne 0) { throw 'Failed to stop the isolated test server' }
}
Remove-Item Env:RESTO_TEST_DB_URL, Env:RESTO_TEST_DB_USER, Env:RESTO_TEST_DB_PASSWORD -ErrorAction SilentlyContinue
