param(
    [string]$Version = "0.0.0",
    [string]$Executable = "target/release/audify.exe",
    [string]$Output = "dist",
    [string]$Arch = "x64compatible",
    [string]$SetupName = "Audify-Setup"
)

$ErrorActionPreference = "Stop"
$root = Resolve-Path (Join-Path $PSScriptRoot "../..")
$iconSync = Join-Path $root "scripts/sync-android-retro-icon.ps1"
& $iconSync
$source = Resolve-Path (Join-Path $root $Executable)
$outputPath = Join-Path $root $Output
New-Item -ItemType Directory -Force $outputPath | Out-Null

$iscc = @(
    (Join-Path ${env:ProgramFiles(x86)} "Inno Setup 6/ISCC.exe")
    (Join-Path $env:LOCALAPPDATA "Programs/Inno Setup 6/ISCC.exe")
) | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $iscc) {
    throw "Inno Setup 6 is not installed"
}

$bash = @(
    (Join-Path $env:ProgramFiles "Git/bin/bash.exe")
    (Join-Path $env:LOCALAPPDATA "Programs/Git/bin/bash.exe")
) | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $bash) {
    throw "Git for Windows is not installed, its bash stages the licences"
}
Push-Location $root
try {
    Remove-Item -Recurse -Force -ErrorAction SilentlyContinue target/licenses
    & $bash scripts/install-licenses.sh target/licenses
    if ($LASTEXITCODE -ne 0) {
        throw "install-licenses.sh failed with exit code $LASTEXITCODE"
    }
} finally {
    Pop-Location
}

$env:AUDIFY_VERSION = $Version.TrimStart("v")
$env:AUDIFY_ARCH = $Arch
$env:AUDIFY_SETUP = $SetupName
$env:AUDIFY_LICENSES = (Resolve-Path (Join-Path $root "target/licenses")).Path
$env:AUDIFY_EXE = $source.Path
$env:AUDIFY_DIST = (Resolve-Path $outputPath).Path

& $iscc (Join-Path $PSScriptRoot "audify.iss")
if ($LASTEXITCODE -ne 0) {
    throw "Inno Setup failed with exit code $LASTEXITCODE"
}
