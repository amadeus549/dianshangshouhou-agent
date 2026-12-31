param(
    [ValidateRange(1, 65535)][int]$Port = 33316,
    [switch]$Background,
    [switch]$IfConfigured
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot

if ($IfConfigured) {
    $url = $env:ECHO_DB_URL
    $localProperties = Join-Path $root '.runtime/backend-local.properties'
    if (!$url -and (Test-Path -LiteralPath $localProperties)) {
        $setting = Select-String -LiteralPath $localProperties -Pattern '^\s*ECHO_DB_URL\s*=' | Select-Object -Last 1
        if ($setting) { $url = ($setting.Line -split '=', 2)[1].Trim() }
    }
    if ($url -notmatch "^jdbc:mysql://(?:127[.]0[.]0[.]1|localhost):$Port/echodesk(?:[?]|$)") {
        Write-Output 'Echo Desk is not configured for the isolated MySQL instance. Skipping database startup.'
        exit 0
    }
}

$directory = Join-Path $root '.runtime/mysql8'
if (!(Test-Path -LiteralPath (Join-Path $directory 'mysql'))) {
    throw 'The isolated MySQL data directory is missing. See README.md for database setup.'
}
$directory = (Resolve-Path -LiteralPath $directory).Path
$expectedDataDir = [regex]::Escape($directory.Replace('/', '\'))

function Get-ProjectMysqlListener {
    $listener = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue |
        Where-Object { $_.LocalAddress -in '127.0.0.1', '0.0.0.0', '::' } | Select-Object -First 1
    if ($listener) {
        $process = Get-CimInstance Win32_Process -Filter "ProcessId=$($listener.OwningProcess)"
        $command = ([string]$process.CommandLine).Replace('/', '\')
        if ($process.Name -ne 'mysqld.exe' -or
            $command -notmatch ('(?:^|\s)"?--datadir="?' + $expectedDataDir + '"?(?:\s|$)')) {
            throw "Port $Port is occupied by a different service. The Echo Desk instance was not started."
        }
        return $listener
    }
}

$listener = Get-ProjectMysqlListener
if (!$Background -and $listener) {
    Write-Output "Echo Desk MySQL is already listening on 127.0.0.1:$Port."
    exit 0
}

if (!$listener) {
    $mysqld = (Get-Command mysqld.exe -ErrorAction Stop).Source
    if (!$Background) {
        & $mysqld --no-defaults --console "--datadir=$directory" "--port=$Port" --bind-address=127.0.0.1 --mysqlx=OFF --skip-log-bin
        exit $LASTEXITCODE
    }

    $outLog = Join-Path $root ".runtime/mysql-$Port.out.log"
    $errorLog = Join-Path $root ".runtime/mysql-$Port.err.log"
    $arguments = @('--no-defaults', '--console', ('"--datadir=' + $directory + '"'),
        "--port=$Port", '--bind-address=127.0.0.1', '--mysqlx=OFF', '--skip-log-bin')
    $started = Start-Process -FilePath $mysqld -ArgumentList $arguments -WorkingDirectory $root -WindowStyle Hidden `
        -RedirectStandardOutput $outLog -RedirectStandardError $errorLog -PassThru
}

function Test-MysqlReady {
    # mysqladmin ping returns success for a ready server even if it rejects the probe login.
    $probe = New-Object System.Diagnostics.ProcessStartInfo
    $probe.FileName = (Get-Command mysqladmin.exe -ErrorAction Stop).Source
    $probe.Arguments = "--no-defaults --protocol=TCP --host=127.0.0.1 --port=$Port --user=echodesk --skip-password --connect-timeout=2 --silent ping"
    $probe.UseShellExecute = $false
    $probe.CreateNoWindow = $true
    $probe.RedirectStandardOutput = $true
    $probe.RedirectStandardError = $true
    $process = [System.Diagnostics.Process]::Start($probe)
    try {
        if ($process.WaitForExit(3000)) { return $process.ExitCode -eq 0 }
        $process.Kill()
        return $false
    } finally {
        $process.Dispose()
    }
}

$deadline = [DateTime]::UtcNow.AddSeconds(20)
do {
    if (!$listener) { $listener = Get-ProjectMysqlListener }
    if ($listener -and (Test-MysqlReady)) {
        Write-Output "Echo Desk MySQL ready on 127.0.0.1:$Port."
        exit 0
    }
    if ($started -and $started.HasExited) { throw "MySQL exited during startup. Check $errorLog." }
    Start-Sleep -Milliseconds 350
} while ([DateTime]::UtcNow -lt $deadline)
throw "Echo Desk MySQL did not respond on port $Port. Check the MySQL startup log."
