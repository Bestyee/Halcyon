@echo off
setlocal
pushd "%~dp0.." || exit /b 1
if not exist "app\kano-debug.keystore" (
    echo Missing app\kano-debug.keystore. See docs\local-signing.md. 1>&2
    popd
    exit /b 1
)

set "tools=%CD%\..\.tools\halcyon"
if exist "%tools%\jdk-21.0.13.1+2\bin\java.exe" set "JAVA_HOME=%tools%\jdk-21.0.13.1+2"
if exist "%tools%\sdk\platforms\android-37.2" (
    set "ANDROID_HOME=%tools%\sdk"
    set "ANDROID_SDK_ROOT=%tools%\sdk"
)
if exist "%tools%\gradle-home" set "GRADLE_USER_HOME=%tools%\gradle-home"
if exist "%tools%\git\cmd\git.exe" set "PATH=%tools%\git\cmd;%PATH%"

call gradlew.bat :app:assembleRelease -PellaAbi=arm64-v8a -PellaOriginOsTest=true --console=plain
set "result=%ERRORLEVEL%"
if not "%result%"=="0" goto done
set "apk=%CD%\app\build\outputs\apk\release\app-arm64-v8a-release.apk"
if not exist "%apk%" (
    echo Missing output "%apk%" 1>&2
    set "result=1"
    goto done
)
powershell.exe -NoProfile -Command ^
    "$ErrorActionPreference = 'Stop';" ^
    "$metadata = Get-Content -Raw -LiteralPath (Join-Path (Split-Path $env:apk) 'output-metadata.json') | ConvertFrom-Json;" ^
    "$version = $metadata.elements[0].versionName;" ^
    "if (!$version) { throw 'Missing versionName' };" ^
    "$dir = New-Item -ItemType Directory -Force -Path (Join-Path $env:tools 'releases');" ^
    "$file = Copy-Item -LiteralPath $env:apk -Destination (Join-Path $dir.FullName ('Halcyon-' + $version + '.apk')) -PassThru;" ^
    "Write-Host $file.FullName $file.Length 'bytes';" ^
    "if ($file.Length -ge 20000000) { Write-Warning 'APK reached 20 MB.' }"
set "result=%ERRORLEVEL%"

:done
popd
exit /b %result%
