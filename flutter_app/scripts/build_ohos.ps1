param(
    [ValidateSet('debug', 'release')]
    [string]$Mode = 'debug',
    [ValidateSet('ohos-arm64', 'ohos-x64', 'ohos-arm')]
    [string]$TargetPlatform = 'ohos-arm64'
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
. "$PSScriptRoot\env.ps1"

Push-Location $projectRoot
try {
    Write-Host "[AgyPocket] Building HarmonyOS NEXT HAP ($Mode, $TargetPlatform)..." -ForegroundColor Green
    & flutter build hap "--$Mode" --target-platform $TargetPlatform
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    Write-Host "[AgyPocket] HarmonyOS signed HAP: $projectRoot\build\ohos\hap\entry-default-signed.hap" -ForegroundColor Cyan
} finally {
    Pop-Location
}
