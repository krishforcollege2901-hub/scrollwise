<#
 Scrollwise local verification (Windows / PowerShell). Run from anywhere:  .\scripts\local-verify.ps1
 Needs: JDK 17+, Android SDK (ANDROID_HOME or local.properties), and either Android Studio (which creates
 the Gradle wrapper on first sync) or a local Gradle 8.9 install. Optional: adb + a phone/emulator.
 Writes everything to .\verify-output\  (test summary, APK hash, instrumented results, diagnostics evidence).
#>
param([switch]$SkipDevice)

$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)
$out = New-Item -ItemType Directory -Force -Path .\verify-output
function Step($m) { Write-Host "`n=== $m ===" -ForegroundColor Cyan }
function RunGradle { param([string[]]$GradleArgs)
    & .\gradlew.bat @GradleArgs
    if ($LASTEXITCODE -ne 0) { throw "gradlew $($GradleArgs -join ' ') failed with exit code $LASTEXITCODE" }
}

Step '2. Gradle wrapper'
$needWrapper = -not ((Test-Path .\gradlew) -and (Test-Path .\gradlew.bat) -and (Test-Path .\gradle\wrapper\gradle-wrapper.jar))
if ($needWrapper) {
    if (Get-Command gradle -ErrorAction SilentlyContinue) {
        gradle wrapper --gradle-version 8.9
        if ($LASTEXITCODE -ne 0) { throw 'gradle wrapper failed' }
    } else {
        throw 'No wrapper and no local Gradle on PATH. Open this folder in Android Studio once (it generates the wrapper), or install Gradle 8.9 and re-run.'
    }
}
foreach ($f in 'gradlew','gradlew.bat','gradle\wrapper\gradle-wrapper.jar','gradle\wrapper\gradle-wrapper.properties') {
    if (-not (Test-Path $f)) { throw "missing $f" }
}
RunGradle @('--version') 2>&1 | Tee-Object "$out\gradle-version.txt"
if (-not (Select-String -Path "$out\gradle-version.txt" -Pattern 'Gradle 8\.9' -Quiet)) { throw 'wrapper does not report Gradle 8.9' }

Step '3/6. clean + unit tests'
RunGradle @('clean')
RunGradle @(':app:testDebugUnitTest', '--stacktrace')
$t = 0; $f = 0; $e = 0; $s = 0
Get-ChildItem .\app\build\test-results\testDebugUnitTest\*.xml | ForEach-Object {
    [xml]$x = Get-Content $_.FullName
    $ts = $x.testsuite
    $t += [int]$ts.tests; $f += [int]$ts.failures; $e += [int]$ts.errors; $s += [int]$ts.skipped
}
$summary = "UNIT TESTS Total=$t Passed=$($t - $f - $e - $s) Failed=$($f + $e) Skipped=$s"
$summary | Tee-Object "$out\unit-test-summary.txt"
if (($f + $e) -ne 0) { throw 'unit tests failed' }

Step '7. assembleDebug'
RunGradle @(':app:assembleDebug')
$apk = Resolve-Path .\app\build\outputs\apk\debug\app-debug.apk
$hash = (Get-FileHash $apk -Algorithm SHA256).Hash
$apkInfo = "APK path : $apk`nAPK size : $((Get-Item $apk).Length) bytes`nSHA-256  : $hash"
$apkInfo | Tee-Object "$out\apk.txt"

if ($SkipDevice) { Write-Host "`nDevice steps skipped."; exit 0 }

Step '8. devices'
$devices = (& adb devices) | Select-String -Pattern '\tdevice$'
if (-not $devices) { 'INSTRUMENTED TESTS: NOT RUN (no device/emulator)' | Tee-Object "$out\instrumented.txt"; exit 0 }
RunGradle @(':app:connectedDebugAndroidTest', '--stacktrace')
'INSTRUMENTED TESTS: PASS (see app\build\reports\androidTests\connected)' | Tee-Object "$out\instrumented.txt"

Step '9. install'
& adb install -r $apk
if ($LASTEXITCODE -ne 0) { throw 'adb install failed' }
& adb shell am start -n com.scrollwise.app/.MainActivity | Out-Null
Write-Host @"

Now do the manual Instagram run (README, 'Device verification'):
 - enable the Scrollwise accessibility service, open the Diagnostics tab
 - run the 12 checks, then tap 'Copy log' and paste into $out\diagnostics.txt
Press Enter when finished to capture logcat.
"@
[void](Read-Host)
$appPid = (& adb shell pidof -s com.scrollwise.app).Trim()
if ($appPid) { & adb logcat -d --pid=$appPid | Out-File -Encoding utf8 "$out\logcat-app.txt" }
& adb logcat -d AndroidRuntime:E '*:S' | Out-File -Encoding utf8 "$out\logcat-crashes.txt"
Write-Host "Evidence saved in $out"
