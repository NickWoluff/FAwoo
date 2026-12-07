param(
    [switch]$Clear
)

$ErrorActionPreference = "Stop"

$adbCandidates = @(
    "F:\Android\SDK\platform-tools\adb.exe",
    (Get-Command adb.exe -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty Source)
) | Where-Object { $_ -and (Test-Path -LiteralPath $_) }

$adb = $adbCandidates | Select-Object -First 1
if (-not $adb) {
    throw "adb.exe was not found. Configure Android SDK platform-tools first."
}

if ($Clear) {
    & $adb shell settings put global http_proxy :0
    Write-Host "Emulator HTTP proxy cleared."
    exit 0
}

$internetSettings = Get-ItemProperty -LiteralPath "HKCU:\Software\Microsoft\Windows\CurrentVersion\Internet Settings"
if ($internetSettings.ProxyEnable -ne 1 -or [string]::IsNullOrWhiteSpace($internetSettings.ProxyServer)) {
    throw "Windows has no enabled WinINET proxy."
}

$proxy = ($internetSettings.ProxyServer -split ";")[0].Trim()
if ($proxy -match "=") {
    $proxy = ($proxy -split "=")[-1]
}

if ($proxy -notmatch ":(?<port>\d+)$") {
    throw "Could not determine proxy port from '$proxy'."
}

$port = $Matches.port
$relayPort = $port + 1
$relayScript = Join-Path $PSScriptRoot "proxy-relay.mjs"
$node = @(
    "F:\ENV\Nodejs\Node-24\node.exe",
    (Get-Command node.exe -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty Source)
) | Where-Object { $_ -and (Test-Path -LiteralPath $_) } | Select-Object -First 1

if (-not $node) {
    throw "node.exe was not found. Configure F:\ENV\Nodejs\Node-24 first."
}

$relayListening = Get-NetTCPConnection -State Listen -LocalPort $relayPort -ErrorAction SilentlyContinue
if (-not $relayListening) {
    $log = Join-Path $PSScriptRoot "..\artifacts\proxy-relay.log"
    $errorLog = Join-Path $PSScriptRoot "..\artifacts\proxy-relay.err.log"
    New-Item -ItemType Directory -Force -Path (Split-Path $log) | Out-Null
    Start-Process -FilePath $node `
        -ArgumentList @($relayScript, "$port", "$relayPort") `
        -WindowStyle Hidden `
        -RedirectStandardOutput $log `
        -RedirectStandardError $errorLog | Out-Null
    Start-Sleep -Milliseconds 500
}

& $adb shell settings put global http_proxy "10.0.2.2:$relayPort"

Write-Host "Emulator proxy configured: 10.0.2.2:$relayPort via localhost relay"
Write-Host "Host proxy: $proxy"
