$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Drawing

$desktopRoot = Resolve-Path (Join-Path $PSScriptRoot "..")
$repoRoot = Resolve-Path (Join-Path $desktopRoot "..\..")
$androidIcon = Join-Path $repoRoot "core\app\src\main\res\drawable-nodpi\launcher_art_audify_retro.png"
$windowsAssets = Join-Path $desktopRoot "assets\windows"
$sourcePng = Join-Path $windowsAssets "audify-icon-source.png"
$icoPath = Join-Path $windowsAssets "audify.ico"
$svgPath = Join-Path $windowsAssets "audify.svg"

if (-not (Test-Path -LiteralPath $androidIcon)) { throw "Android Retro launcher artwork not found: $androidIcon" }
New-Item -ItemType Directory -Force -Path $windowsAssets | Out-Null
Copy-Item -LiteralPath $androidIcon -Destination $sourcePng -Force
$pngBytes = [System.IO.File]::ReadAllBytes($sourcePng)
$base64 = [Convert]::ToBase64String($pngBytes)
$svg = "<svg xmlns=`"http://www.w3.org/2000/svg`" width=`"1024`" height=`"1024`" viewBox=`"0 0 1024 1024`"><image width=`"1024`" height=`"1024`" href=`"data:image/png;base64,$base64`"/></svg>"
[System.IO.File]::WriteAllText($svgPath, $svg, [System.Text.UTF8Encoding]::new($false))

$sizes = @(16, 20, 24, 32, 40, 48, 64, 80, 96, 128, 256)
$images = @()
foreach ($size in $sizes) {
    $bitmap = [System.Drawing.Bitmap]::new($size, $size, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $graphics = [System.Drawing.Graphics]::FromImage($bitmap)
    $source = [System.Drawing.Image]::FromFile($sourcePng)
    try {
        $graphics.Clear([System.Drawing.Color]::Transparent)
        $graphics.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
        $graphics.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::HighQuality
        $graphics.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
        $graphics.DrawImage($source, 0, 0, $size, $size)
        $stream = [System.IO.MemoryStream]::new()
        $bitmap.Save($stream, [System.Drawing.Imaging.ImageFormat]::Png)
        $images += ,@{ Size = $size; Bytes = $stream.ToArray() }
        $stream.Dispose()
    } finally {
        $source.Dispose()
        $graphics.Dispose()
        $bitmap.Dispose()
    }
}

$header = [byte[]]::new(6 + (16 * $images.Count))
[BitConverter]::GetBytes([UInt16]0).CopyTo($header, 0)
[BitConverter]::GetBytes([UInt16]1).CopyTo($header, 2)
[BitConverter]::GetBytes([UInt16]$images.Count).CopyTo($header, 4)
$offset = $header.Length
$payload = [System.IO.MemoryStream]::new()
for ($i = 0; $i -lt $images.Count; $i++) {
    $entry = $images[$i]
    $at = 6 + (16 * $i)
    $dimension = if ($entry.Size -eq 256) { 0 } else { $entry.Size }
    $header[$at] = [byte]$dimension
    $header[$at + 1] = [byte]$dimension
    [BitConverter]::GetBytes([UInt16]1).CopyTo($header, $at + 4)
    [BitConverter]::GetBytes([UInt16]32).CopyTo($header, $at + 6)
    [BitConverter]::GetBytes([UInt32]$entry.Bytes.Length).CopyTo($header, $at + 8)
    [BitConverter]::GetBytes([UInt32]$offset).CopyTo($header, $at + 12)
    $payload.Write($entry.Bytes, 0, $entry.Bytes.Length)
    $offset += $entry.Bytes.Length
}
[System.IO.File]::WriteAllBytes($icoPath, $header + $payload.ToArray())
$payload.Dispose()
Write-Host "Synced Android Retro artwork to Windows SVG and multi-resolution ICO."
