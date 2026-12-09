[CmdletBinding()]
param(
    [switch]$SkipBuild,
    [switch]$SkipInstall,
    [switch]$SkipLaunch,
    [int]$CaptureSeconds = 30,
    [string]$DeviceSerial
)

$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path -Parent $PSScriptRoot
$apkPath = Join-Path $repoRoot 'core\app\build\outputs\apk\dev\debug\app-dev-arm64-v8a-debug.apk'
$packageName = 'com.dev.audify'
$adbPath = Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'
$reportDirectory = Join-Path $repoRoot 'build\visualizer-perf'
$timestamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$reportPath = Join-Path $reportDirectory "audio-visualizer-$timestamp.txt"

New-Item -ItemType Directory -Path $reportDirectory -Force | Out-Null

if (-not (Test-Path -LiteralPath $adbPath)) {
    $adbCommand = Get-Command adb -ErrorAction SilentlyContinue
    if ($adbCommand) { $adbPath = $adbCommand.Source }
    else { throw "ADB was not found at '$adbPath'. Install Android platform-tools or set the Android SDK path." }
}

& $adbPath start-server | Out-Host
$deviceOutput = & $adbPath devices
$devices = @(
    $deviceOutput | Select-Object -Skip 1 | ForEach-Object {
        $parts = ($_ -split '\s+')
        if ($parts.Count -ge 2 -and $parts[1] -eq 'device') { $parts[0] }
    }
)

if ($DeviceSerial) {
    if ($DeviceSerial -notin $devices) { throw "Device '$DeviceSerial' is not connected/authorized. ADB output: $($deviceOutput -join '; ')" }
    $serial = $DeviceSerial
} elseif ($devices.Count -eq 1) {
    $serial = $devices[0]
} elseif ($devices.Count -eq 0) {
    throw "No authorized Android device is connected. Run: & `"$adbPath`" devices"
} else {
    throw "More than one device is connected. Re-run with -DeviceSerial <serial>. Devices: $($devices -join ', ')"
}

function Invoke-Adb {
    param([Parameter(ValueFromRemainingArguments = $true)][string[]]$Arguments)
    $result = & $adbPath -s $serial @Arguments
    if ($LASTEXITCODE -ne 0) { throw "ADB command failed: adb -s $serial $($Arguments -join ' ')" }
    return $result
}

if (-not $SkipBuild) {
    Push-Location $repoRoot
    try {
        & .\gradlew.bat :app:testDevDebugUnitTest :app:assembleDevDebug --no-daemon --console=plain
        if ($LASTEXITCODE -ne 0) { throw 'Gradle tests/build failed.' }
    } finally {
        Pop-Location
    }
}

if (-not (Test-Path -LiteralPath $apkPath)) { throw "Development APK not found: $apkPath" }

if (-not $SkipInstall) {
    Invoke-Adb install -r $apkPath | Out-Host
}

if (-not $SkipLaunch) {
    Invoke-Adb 'shell' 'am' 'start' '-W' '-n' "$packageName/.LauncherDefault" | Out-Host
    Start-Sleep -Seconds 8
}

$pidText = (Invoke-Adb shell pidof $packageName | Out-String).Trim()
if (-not $pidText) { throw "Audify process '$packageName' is not running. Launch the app and retry." }
$topActivityBefore = Invoke-Adb shell dumpsys activity activities | Select-String 'topResumedActivity|ResumedActivity' | ForEach-Object { $_.Line.Trim() }

$deviceModel = (Invoke-Adb shell getprop ro.product.model | Out-String).Trim()
$androidVersion = (Invoke-Adb shell getprop ro.build.version.release | Out-String).Trim()
$sdkVersion = (Invoke-Adb shell getprop ro.build.version.sdk | Out-String).Trim()
$refreshInfo = Invoke-Adb shell dumpsys display | Select-String 'DisplayDeviceInfo|mDisplayModeSpecs|mActiveSfDisplayMode' | Out-String

Write-Host ''
Write-Host 'DEVICE READY' -ForegroundColor Green
Write-Host "Device: $deviceModel | Android $androidVersion (API $sdkVersion) | Serial $serial"
Write-Host ''
Write-Host 'On the phone, navigate to a screen where the current-track waveform is visible and start playing a downloaded/local song.' -ForegroundColor Yellow
Write-Host 'Keep Audify in the foreground and leave the waveform visible during the capture.' -ForegroundColor Yellow
[void](Read-Host 'Press Enter when music is playing and the waveform is visible')

$playbackState = Invoke-Adb shell dumpsys media_session | Select-String 'state=PlaybackState' | ForEach-Object { $_.Line.Trim() }

# Let the confirmation tap finish before resetting counters. Start the timer
# immediately after reset so rendered-frame count and elapsed time share the
# same measurement window.
Start-Sleep -Seconds 2
Invoke-Adb shell dumpsys gfxinfo $packageName reset | Out-Null
$captureTimer = [System.Diagnostics.Stopwatch]::StartNew()
Write-Host "Capturing Android frame statistics for $CaptureSeconds seconds..." -ForegroundColor Cyan
Start-Sleep -Seconds $CaptureSeconds
$captureTimer.Stop()
$captureDurationSeconds = $captureTimer.Elapsed.TotalSeconds

$gfxInfo = Invoke-Adb shell dumpsys gfxinfo $packageName | Out-String
$frameStats = Invoke-Adb shell dumpsys gfxinfo $packageName framestats | Out-String
$cpuSamples = @()
for ($sample = 0; $sample -lt 5; $sample++) {
    try {
        $cpuSamples += "CPU sample $($sample + 1):"
        $cpuSamples += Invoke-Adb 'shell' 'top' '-b' '-n' '1' '-p' $pidText
    } catch {
        $cpuSamples += "CPU sample unavailable: $($_.Exception.Message)"
    }
    if ($sample -lt 4) { Start-Sleep -Seconds 1 }
}
$cpuInfo = $cpuSamples -join "`r`n"
$memoryInfo = Invoke-Adb shell dumpsys meminfo $packageName | Out-String
$crashInfo = Invoke-Adb 'logcat' '-d' '-t' '3000' '-v' 'brief' | Select-String -Pattern "FATAL EXCEPTION|AndroidRuntime|Process: $([regex]::Escape($packageName))" | ForEach-Object { $_.Line }
$topActivityAfter = Invoke-Adb shell dumpsys activity activities | Select-String 'topResumedActivity|ResumedActivity' | ForEach-Object { $_.Line.Trim() }

$totalFrames = if ($gfxInfo -match 'Total frames rendered:\s*(\d+)') { [int]$Matches[1] } else { 0 }
$jankyFrames = if ($gfxInfo -match 'Janky frames:\s*(\d+)\s*\(([\d.]+)%\)') { [int]$Matches[1] } else { -1 }
$jankyPercent = if ($gfxInfo -match 'Janky frames:\s*(\d+)\s*\(([\d.]+)%\)') { [double]$Matches[2] } else { -1 }
$frameP50 = if ($gfxInfo -match '50th percentile:\s*(\d+)ms') { [int]$Matches[1] } else { -1 }
$frameP90 = if ($gfxInfo -match '90th percentile:\s*(\d+)ms') { [int]$Matches[1] } else { -1 }
$frameP95 = if ($gfxInfo -match '95th percentile:\s*(\d+)ms') { [int]$Matches[1] } else { -1 }
$frameP99 = if ($gfxInfo -match '99th percentile:\s*(\d+)ms') { [int]$Matches[1] } else { -1 }
$missedVsync = if ($gfxInfo -match 'Number Missed Vsync:\s*(\d+)') { [int]$Matches[1] } else { -1 }
$deadlineMissed = if ($gfxInfo -match 'Number Frame deadline missed:\s*(\d+)') { [int]$Matches[1] } else { -1 }
$averageFps = if ($totalFrames -gt 0 -and $captureDurationSeconds -gt 0) { [math]::Round($totalFrames / $captureDurationSeconds, 1) } else { -1 }
$totalPssKb = if ($memoryInfo -match 'TOTAL PSS:\s*([\d,]+)') { [int](($Matches[1] -replace ',', '')) } else { -1 }

$summary = @(
    'AUDIFY AUDIO VISUALIZER DEVICE TEST'
    "Captured: $(Get-Date -Format o)"
    "Device: $deviceModel"
    "Android: $androidVersion (API $sdkVersion)"
    "Serial: $serial"
    "Package: $packageName"
    "APK: $apkPath"
    "Capture seconds: $CaptureSeconds"
    "Measured capture duration seconds: $([math]::Round($captureDurationSeconds, 3))"
    "PID: $pidText"
    "Top activity before capture: $($topActivityBefore -join ' | ')"
    "Top activity after capture: $($topActivityAfter -join ' | ')"
    "Estimated rendered FPS over capture: $averageFps"
    "Total frames rendered: $totalFrames"
    "Janky frames: $jankyFrames ($jankyPercent%)"
    "Frame time percentiles: P50=${frameP50}ms P90=${frameP90}ms P95=${frameP95}ms P99=${frameP99}ms"
    "Missed vsync: $missedVsync"
    "Frame deadlines missed: $deadlineMissed"
    "Total PSS memory: $totalPssKb KB"
    ''
    'DISPLAY MODE / REFRESH-RATE DETAILS'
    $refreshInfo
    'MEDIA SESSION PLAYBACK STATES'
    ($playbackState -join "`r`n")
    'CPU SNAPSHOT (ADB top)'
    $cpuInfo
    'MEMORY SNAPSHOT (dumpsys meminfo)'
    $memoryInfo
    'GFXINFO SUMMARY'
    $gfxInfo
    'GFXINFO FRAMESTATS'
    $frameStats
    'FATAL/ANDROID RUNTIME LOG MATCHES'
    $(if ($crashInfo) { $crashInfo -join "`r`n" } else { 'No matching fatal-exception lines found in the captured log window.' })
)

$summary | Set-Content -LiteralPath $reportPath -Encoding UTF8

Write-Host ''
Write-Host 'CAPTURE SUMMARY' -ForegroundColor Green
Write-Host "Estimated FPS: $averageFps"
Write-Host "Measured capture duration: $([math]::Round($captureDurationSeconds, 3)) seconds"
Write-Host "Janky frames: $jankyFrames ($jankyPercent%)"
Write-Host "Frame times: P50 ${frameP50}ms | P90 ${frameP90}ms | P95 ${frameP95}ms | P99 ${frameP99}ms"
Write-Host "Missed vsync: $missedVsync | Frame deadlines missed: $deadlineMissed"
Write-Host "Total PSS memory: $totalPssKb KB"
Write-Host "Report saved to: $reportPath" -ForegroundColor Cyan

if ($totalFrames -eq 0) {
    Write-Warning 'No rendered frames were captured. Verify Audify stayed foregrounded and retry.'
} elseif ($jankyPercent -ge 0 -and $jankyPercent -gt 5) {
    Write-Warning 'Jank is above 5%. The raw report is needed to determine whether the UI, GPU, or other app activity caused it.'
}

if ($crashInfo) {
    Write-Warning 'Android runtime crash/fatal-exception lines were found. Inspect the report.'
}

if (-not (($topActivityAfter -join ' ') -match [regex]::Escape($packageName))) {
    Write-Warning 'Audify was not the resumed foreground activity at the end of capture. gfxinfo may be empty or incomplete; repeat without switching apps.'
}
