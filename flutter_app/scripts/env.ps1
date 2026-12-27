# AgyPocket Flutter (Android + HarmonyOS NEXT) Windows Build Environment
# Usage: . .\scripts\env.ps1

$script:FlutterOhosRoot = 'F:\11_AndroidStudioProject\flutter_ohos'
$script:PubCacheRoot    = 'F:\11_AndroidStudioProject\pub_cache'
$script:DevEcoRoot      = 'D:\0APP\DevEco Studio'
$script:Java17Root      = 'C:\Users\Lenovo\.jdks\corretto-17.0.18'
$script:AndroidSdkRoot  = 'C:\Users\Lenovo\AppData\Local\Android\Sdk'

$env:PUB_HOSTED_URL           = 'https://pub.flutter-io.cn'
$env:FLUTTER_STORAGE_BASE_URL = 'https://storage.flutter-io.cn'
$env:FLUTTER_GIT_URL          = 'https://gitcode.com/openharmony-tpc/flutter_flutter.git'
$env:npm_config_registry      = 'https://repo.huaweicloud.com/repository/npm/'
$env:PUB_CACHE                = $script:PubCacheRoot
$env:TOOL_HOME                = $script:DevEcoRoot
$env:DEVECO_SDK_HOME          = "$script:DevEcoRoot\sdk"
$env:JAVA_HOME                = $script:Java17Root
$env:ANDROID_HOME             = $script:AndroidSdkRoot

$pathsToPrepend = @(
    "$script:FlutterOhosRoot\bin",
    "$script:DevEcoRoot\tools\ohpm\bin",
    "$script:DevEcoRoot\tools\hvigor\bin",
    "$script:DevEcoRoot\tools\node",
    "$script:DevEcoRoot\sdk\default\openharmony\toolchains",
    "$script:Java17Root\bin",
    "$script:AndroidSdkRoot\platform-tools"
)

$env:PATH = ($pathsToPrepend -join ';') + ';' + $env:PATH
Write-Host "[AgyPocket Env] Ready -> Flutter(OHOS): $script:FlutterOhosRoot | DevEco: $script:DevEcoRoot" -ForegroundColor Cyan
