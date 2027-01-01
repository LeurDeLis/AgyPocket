<#
.SYNOPSIS
  Build and publish the native Android AgyPocket APK (mobile/android) to the local AgyPocket LAN Bridge
  so phones on the same Wi-Fi can download, SHA-256 verify, and install updates in one tap (zero USB cable required).

.EXAMPLE
  # Build native Android debug APK (default universal ABI) and push via LAN OTA:
  .\scripts\publish_lan_update.ps1 -Notes "原生 Android 局域网更新"

  # Build native Android release APK and push via LAN OTA:
  .\scripts\publish_lan_update.ps1 -Mode release -Abi universal -Notes "原生 Android Release 更新"

  # Skip Gradle build and re-publish the existing APK:
  .\scripts\publish_lan_update.ps1 -SkipBuild -Notes "重新推送已有安装包"
#>
param(
    [Alias('NativeMode')]
    [ValidateSet('debug', 'release')]
    [string]$Mode = 'debug',
    [ValidateSet('universal', 'arm64', 'x64')]
    [string]$Abi = 'universal',
    [string]$Notes = '',
    [string]$BuildId = '',
    [switch]$SkipBuild,
    [switch]$SkipEmulatorInstall
)

$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path -Parent $PSScriptRoot
$nativeAndroidRoot = Join-Path $repoRoot 'mobile\android'
$runtimeFile = Join-Path $env:USERPROFILE '.gemini\antigravity\plugin_data\agy-pocket\runtime.json'

if (-not (Test-Path -LiteralPath $nativeAndroidRoot)) {
    throw "未找到原生 Android 工程目录：$nativeAndroidRoot"
}

if (-not (Test-Path -LiteralPath $runtimeFile)) {
    throw "未找到 AgyPocket 插件运行信息：$runtimeFile。请先启动 Antigravity 并确保 AgyPocket 插件已运行。"
}

$runtime = Get-Content -Raw -Encoding UTF8 -Path $runtimeFile | ConvertFrom-Json
$bridgePort = [int]$runtime.port
$hookSecret = [string]$runtime.hookSecret
if (-not $bridgePort -or -not $hookSecret) {
    throw "runtime.json 缺少 port 或 hookSecret，请重启 AgyPocket 插件后再试。"
}

$gitShort = ''
try {
    $gitShort = (git -C $repoRoot rev-parse --short HEAD 2>$null).Trim()
} catch {
    $gitShort = ''
}

if (-not $BuildId) {
    $stamp = Get-Date -Format 'yyyyMMdd_HHmmss'
    $BuildId = if ($gitShort) { "${stamp}_${gitShort}" } else { $stamp }
}

if (-not $Notes) {
    $Notes = "原生 Android 局域网更新 ($BuildId)"
}

$abiWire = switch ($Abi) {
    'arm64' { 'arm64-v8a' }
    'x64' { 'x86_64' }
    default { 'universal' }
}

function Resolve-AdbPath {
    $candidates = @(
        (Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'),
        'adb'
    )
    foreach ($c in $candidates) {
        if ($c -eq 'adb') {
            $cmd = Get-Command adb -ErrorAction SilentlyContinue
            if ($cmd) { return $cmd.Source }
        } elseif (Test-Path -LiteralPath $c) {
            return $c
        }
    }
    return ''
}

function Install-ToRunningEmulators {
    param(
        [string]$FilePath,
        [string]$AppId,
        [string]$AbiName
    )
    if ($SkipEmulatorInstall) { return }
    $adb = Resolve-AdbPath
    if (-not $adb) { return }

    $prevErr = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        $lines = & $adb devices 2>$null
    } finally {
        $ErrorActionPreference = $prevErr
    }
    $emulators = @()
    foreach ($line in $lines) {
        if ($line -match '^(emulator-\d+)\s+device\b') {
            $emulators += $Matches[1]
        }
    }
    if ($emulators.Count -eq 0) { return }

    foreach ($emu in $emulators) {
        $emuAbi = (& $adb -s $emu shell getprop ro.product.cpu.abi 2>$null | Out-String).Trim().ToLower()
        $emuAbisRaw = (& $adb -s $emu shell getprop ro.product.cpu.abilist 2>$null | Out-String).Trim().ToLower()
        $emuAbis = @($emuAbisRaw -split ',' | Where-Object { $_ })
        if ($AbiName -ne 'universal' -and $emuAbi -ne $AbiName.ToLower() -and -not ($emuAbis -contains $AbiName.ToLower())) {
            Write-Host "[Emulator] 跳过 $emu ($emuAbi)：当前产物为 $AbiName，不兼容该虚拟设备架构" -ForegroundColor DarkGray
            continue
        }
        Write-Host "[Emulator] 正在直接安装最新构建到虚拟设备 $emu ($emuAbi)..." -ForegroundColor Yellow
        & $adb -s $emu install -r $FilePath
        if ($LASTEXITCODE -eq 0) {
            $prevErrPref = $ErrorActionPreference
            $ErrorActionPreference = 'Continue'
            try {
                $resolvedAct = (& $adb -s $emu shell cmd package resolve-activity --brief $AppId 2>$null | Select-Object -Last 1).Trim()
                if ($resolvedAct -and $resolvedAct.Contains('/')) {
                    & $adb -s $emu shell am start -n $resolvedAct 2>$null | Out-Null
                } else {
                    & $adb -s $emu shell monkey -p $AppId -c android.intent.category.LAUNCHER 1 2>$null | Out-Null
                }
            } finally {
                $ErrorActionPreference = $prevErrPref
            }
            Write-Host "[Emulator] 已直装并启动最新 $AppId 到 $emu（虚拟设备不走 OTA）" -ForegroundColor Green
        } else {
            Write-Host "[Emulator] 安装到 $emu 失败 (exit=$LASTEXITCODE)" -ForegroundColor Red
        }
    }
}

function Publish-ToLanBridge {
    param(
        [string]$FilePath,
        [string]$AppId,
        [string]$VersionName,
        [int]$VersionCode,
        [string]$AbiName,
        [string]$RelBuildId,
        [string]$RelNotes
    )
    if (-not (Test-Path -LiteralPath $FilePath)) {
        throw "未找到待发布安装包：$FilePath"
    }
    $sizeMb = [math]::Round((Get-Item -LiteralPath $FilePath).Length / 1MB, 1)
    Write-Host "[LAN OTA] 正在登记并推送给在线手机: $AppId v$VersionName (#$VersionCode | $AbiName | $sizeMb MB)..." -ForegroundColor Cyan
    $payload = @{
        filePath     = (Resolve-Path -LiteralPath $FilePath).Path
        appId        = $AppId
        platform     = 'android'
        abi          = $AbiName
        versionName  = $VersionName
        versionCode  = $VersionCode
        buildId      = $RelBuildId
        releaseNotes = $RelNotes
        stageCopy    = $true
    } | ConvertTo-Json -Depth 4

    $resp = Invoke-RestMethod `
        -Uri "http://127.0.0.1:$bridgePort/internal/app-update/publish" `
        -Method Post `
        -Headers @{ 'x-agypocket-hook-secret' = $hookSecret } `
        -ContentType 'application/json; charset=utf-8' `
        -Body ([System.Text.Encoding]::UTF8.GetBytes($payload)) `
        -TimeoutSec 30

    if (-not $resp.ok) {
        throw "推送失败：$($resp.error)"
    }
    $rel = $resp.release
    Write-Host "[LAN OTA] 推送成功! releaseId=$($rel.releaseId) | sha256=$($rel.sha256.Substring(0, 16))... | size=$sizeMb MB" -ForegroundColor Green
}

$appGradle = Get-Content -Raw -Encoding UTF8 -Path (Join-Path $nativeAndroidRoot 'app\build.gradle.kts')
$verNameMatch = [regex]::Match($appGradle, 'versionName\s*=\s*"([^"]+)"')
$verCodeMatch = [regex]::Match($appGradle, 'versionCode\s*=\s*(\d+)')
$verName = if ($verNameMatch.Success) { $verNameMatch.Groups[1].Value } else { '1.2.0' }
$verCode = if ($verCodeMatch.Success) { [int]$verCodeMatch.Groups[1].Value } else { 120 }

if (-not $SkipBuild) {
    $jbr = 'C:\Program Files\Android\Android Studio\jbr'
    if (Test-Path -LiteralPath $jbr) {
        $env:JAVA_HOME = $jbr
        $env:PATH = "$jbr\bin;$env:PATH"
    }
    Push-Location $nativeAndroidRoot
    try {
        $task = if ($Mode -eq 'release') { 'assembleRelease' } else { 'assembleDebug' }
        Write-Host "[AgyPocket] Building Native Android APK ($Mode | abi=$abiWire | channel=lan | buildId=$BuildId)..." -ForegroundColor Green
        & .\gradlew.bat $task "-PupdateChannel=lan" "-PappBuildId=$BuildId"
        if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    } finally {
        Pop-Location
    }
}

$nativeApk = if ($Mode -eq 'release') {
    $signedApk = Join-Path $nativeAndroidRoot 'app\build\outputs\apk\release\app-release.apk'
    if (Test-Path -LiteralPath $signedApk) {
        $signedApk
    } else {
        Join-Path $nativeAndroidRoot 'app\build\outputs\apk\release\app-release-unsigned.apk'
    }
} else {
    Join-Path $nativeAndroidRoot 'app\build\outputs\apk\debug\app-debug.apk'
}

Publish-ToLanBridge `
    -FilePath $nativeApk `
    -AppId 'com.example.agypocket' `
    -VersionName $verName `
    -VersionCode $verCode `
    -AbiName $abiWire `
    -RelBuildId $BuildId `
    -RelNotes $Notes

Install-ToRunningEmulators `
    -FilePath $nativeApk `
    -AppId 'com.example.agypocket' `
    -AbiName $abiWire
