param([switch]$Build, [ValidateRange(1,65535)][int]$Port=8080)
$ErrorActionPreference='Stop'
Set-Location -LiteralPath $PSScriptRoot
$local=Join-Path $PSScriptRoot '.runtime\rest-local.json'
if(Test-Path $local){
    (Get-Content -LiteralPath $local -Raw | ConvertFrom-Json).PSObject.Properties | ForEach-Object {
        if(![Environment]::GetEnvironmentVariable($_.Name,'Process')){
            [Environment]::SetEnvironmentVariable($_.Name,[string]$_.Value,'Process')
        }
    }
}
if(!$env:ECHO_JWT_SECRET -or $env:ECHO_JWT_SECRET.Length -lt 32){throw 'Set ECHO_JWT_SECRET to a private value of at least 32 characters.'}
$javaBins=@()
if($env:JAVA_HOME){$javaBins += (Join-Path $env:JAVA_HOME 'bin\java.exe')}
$javaBins += @(Get-Command java.exe -All -ErrorAction SilentlyContinue | ForEach-Object Source)
$javaBins += @(Get-ChildItem 'C:\Program Files\Java\jdk-*\bin\java.exe' -ErrorAction SilentlyContinue | ForEach-Object FullName)
$javaExe=$null
foreach($candidate in $javaBins){
    if(!(Test-Path -LiteralPath $candidate)){continue}
    $release=Join-Path (Split-Path (Split-Path $candidate)) 'release'
    if((Test-Path $release) -and ((Get-Content $release -Raw) -match 'JAVA_VERSION="(\d+)') -and [int]$Matches[1] -ge 17){
        $javaExe=$candidate
        break
    }
}
if(!$javaExe){throw 'JDK 17+ is required.'}
$env:JAVA_HOME=Split-Path (Split-Path $javaExe)
$jar=Join-Path $PSScriptRoot 'backend\target\echo-desk-1.0.0.jar'
if($Build -or !(Test-Path $jar)){
    $maven=(Get-Command mvn.cmd -ErrorAction SilentlyContinue | Select-Object -First 1).Source
    if(!$maven){$maven=(Get-ChildItem "$env:USERPROFILE\.m2\wrapper\dists" -Filter mvn.cmd -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1).FullName}
    if(!$maven){throw 'Maven is required to build.'}
    & $maven -f backend/pom.xml -ntp package
    if($LASTEXITCODE){exit $LASTEXITCODE}
}
$env:PORT=[string]$Port
& $javaExe -jar $jar
exit $LASTEXITCODE
