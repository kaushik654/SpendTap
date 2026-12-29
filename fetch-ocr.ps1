param(
    [string]$AndroidSdk = $(if ($env:ANDROID_HOME) { $env:ANDROID_HOME } elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }),
    [switch]$Build
)

$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
if ($Build -and !$env:ANDROID_HOME -and $AndroidSdk) {
    $env:ANDROID_HOME = $AndroidSdk
}
if ($Build -and (!$env:ANDROID_HOME -or !(Test-Path -LiteralPath $env:ANDROID_HOME))) {
    throw 'Install the Android SDK, set ANDROID_HOME, or pass -AndroidSdk.'
}
$gradle = Get-Command gradle.bat -ErrorAction SilentlyContinue
if ($gradle) {
    $gradlePath = $gradle.Source
} else {
    $cachedGradle = Join-Path $env:USERPROFILE '.gradle\wrapper\dists\gradle-8.14.5-bin'
    $gradlePath = Get-ChildItem -LiteralPath $cachedGradle -Recurse -Filter gradle.bat |
        Select-Object -First 1 -ExpandProperty FullName
}
if (!$gradlePath) { throw 'Gradle 8.14.5 is required.' }
if ($Build) {
    if (!(Test-Path -LiteralPath 'spendtap.jks') -or !(Test-Path -LiteralPath 'spendtap.pass')) {
        $keytool = if ($env:JAVA_HOME -and (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\keytool.exe'))) {
            Join-Path $env:JAVA_HOME 'bin\keytool.exe'
        } else {
            (Get-Command keytool.exe -ErrorAction Stop).Source
        }
        [guid]::NewGuid().ToString('N') | Set-Content -Encoding ascii -NoNewline spendtap.pass
        & $keytool -genkeypair -alias spendtap -keystore spendtap.jks '-storepass:file' spendtap.pass '-keypass:file' spendtap.pass -dname 'CN=SpendTap Personal' -keyalg RSA -keysize 3072 -validity 15000
        if ($LASTEXITCODE) { throw 'keytool failed.' }
    }
    & $gradlePath --no-daemon --project-dir ocr-dependencies --settings-file ocr-settings.gradle assembleRelease
} else {
    & $gradlePath --no-daemon --project-dir ocr-dependencies cacheOcrDependencies
}
if ($LASTEXITCODE) { throw 'Gradle failed.' }
if ($Build) {
    $apk = Get-ChildItem ocr-dependencies/build/outputs/apk/release -Filter '*.apk' | Select-Object -First 1
    if (!$apk) { throw 'No release APK was built.' }
    Copy-Item -LiteralPath $apk.FullName -Destination SpendTap.apk
    Write-Host 'Updated SpendTap.apk'
}