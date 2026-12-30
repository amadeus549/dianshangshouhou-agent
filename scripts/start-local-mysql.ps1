param([ValidateRange(1,65535)][int]$Port=33316)
$ErrorActionPreference='Stop'
Set-Location -LiteralPath (Split-Path $PSScriptRoot)
$directory=Join-Path (Get-Location) '.runtime/mysql8'
if(!(Test-Path (Join-Path $directory 'mysql'))){throw 'The isolated test instance has not been initialized. Configure your MySQL server as described in README.md.'}
$mysqld=(Get-Command mysqld.exe -ErrorAction Stop).Source
& $mysqld --no-defaults --console "--datadir=$directory" "--port=$Port" --bind-address=127.0.0.1 --mysqlx=OFF --skip-log-bin
exit $LASTEXITCODE
