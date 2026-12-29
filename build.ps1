param(
    [string]$AndroidSdk = $(if ($env:ANDROID_HOME) { $env:ANDROID_HOME } elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }),
    [string]$Jdk = $env:JAVA_HOME,
    [switch]$Test
)

$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
$buildTools = Join-Path $AndroidSdk 'build-tools\36.1.0'
if (!(Test-Path -LiteralPath (Join-Path $buildTools 'apksigner.bat'))) {
    throw 'Install Android Build Tools 36.1.0 or pass -AndroidSdk.'
}
if (!$Jdk) {
    $javac = Get-Command javac.exe -ErrorAction Stop
    $javaPath = Join-Path (Split-Path $javac.Source) 'java.exe'
    $prevPref = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try { $javaSettings = & $javaPath -XshowSettings:properties -version 2>&1 } finally { $ErrorActionPreference = $prevPref }
    $javaHomeLine = $javaSettings | Select-String '^\s*java\.home\s*=' | Select-Object -First 1
    if ($javaHomeLine) { $Jdk = ($javaHomeLine.Line -split '=', 2)[1].Trim() }
}
if (!$Jdk -or !(Test-Path -LiteralPath (Join-Path $Jdk 'bin\javac.exe'))) {
    throw 'Set JAVA_HOME to your JDK installation or pass -Jdk.'
}
$env:JAVA_HOME = $Jdk
$env:ANDROID_HOME = $AndroidSdk
$env:Path = "$(Join-Path $Jdk 'bin');$buildTools;$env:Path"

function Invoke-BuildStep($exe) {
    & $exe @args
    if ($LASTEXITCODE -ne 0) { throw "$exe failed" }
}

if ($Test) {
    New-Item -ItemType Directory -Force build/test | Out-Null
    Invoke-BuildStep node spendtap.test.js
    Invoke-BuildStep javac -encoding UTF-8 -d build/test src/Receipt.java ReceiptTest.java
    Invoke-BuildStep java -cp build/test in.kaushik.spendtap.ReceiptTest
}

& (Join-Path $PSScriptRoot 'fetch-ocr.ps1') -AndroidSdk $AndroidSdk -Build
if ($LASTEXITCODE -ne 0) { throw 'OCR Gradle build failed' }
Invoke-BuildStep apksigner.bat verify --verbose SpendTap.apk
