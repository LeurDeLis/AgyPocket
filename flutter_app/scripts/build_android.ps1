param(
    [ValidateSet('debug', 'release')]
    [string]$Mode = 'debug',
    [string]$TargetPlatform = ''
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
. "$PSScriptRoot\env.ps1"

Push-Location $projectRoot
try {
    $argsList = @('build', 'apk', "--$Mode")
    if ($TargetPlatform) {
        $argsList += @('--target-platform', $TargetPlatform)
    }
    Write-Host "[AgyPocket] Building Android APK ($Mode$(if ($TargetPlatform) { ", $TargetPlatform" }))..." -ForegroundColor Green
    & flutter @argsList
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    Write-Host "[AgyPocket] Android APK output: $projectRoot\build\app\outputs\flutter-apk\app-$Mode.apk" -ForegroundColor Cyan
} finally {
    Pop-Location
}
