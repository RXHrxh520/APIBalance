# Windows PowerShell 发布构建入口：
# powershell -NoProfile -ExecutionPolicy Bypass -File .\build-release.ps1
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

# 环境与签名检查统一走 scripts/check-env.ps1，避免两份逻辑各改各的。
& (Join-Path $PSScriptRoot 'scripts/check-env.ps1') --release

$sdk = $env:ANDROID_HOME
if (-not $sdk) { $sdk = $env:ANDROID_SDK_ROOT }
if ((-not $sdk) -and (Test-Path 'local.properties')) {
    $line = Get-Content 'local.properties' | Where-Object { $_ -match '^sdk\.dir=' } | Select-Object -Last 1
    if ($line) { $sdk = ($line -replace '^sdk\.dir=', '').Replace('\\','\').Replace('\:',':') }
}
$buildTools = Join-Path $sdk 'build-tools/37.0.0'

$gradleArgs = @('assembleRelease') + $args
# Windows ARM64 主机自动切换 aapt2，不需要手工加 -P 参数。
if ($env:PROCESSOR_ARCHITECTURE -eq 'ARM64') {
    $aapt2 = Join-Path $buildTools 'aapt2.exe'
    if (-not (Test-Path $aapt2)) { throw "ARM64 主机需要 aapt2：$aapt2" }
    $gradleArgs += "-Pandroid.aapt2FromMavenOverride=$aapt2"
}

& .\gradlew.bat @gradleArgs
exit $LASTEXITCODE
