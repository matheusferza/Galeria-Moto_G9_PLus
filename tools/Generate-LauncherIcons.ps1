param([string]$ProjectRoot = (Split-Path $PSScriptRoot -Parent))

Add-Type -AssemblyName System.Drawing
$sourcePath = Join-Path $ProjectRoot 'design/memory-gallery-icon.jpg'
$resources = Join-Path $ProjectRoot 'app/src/main/res'
$source = [System.Drawing.Image]::FromFile($sourcePath)
try {
    function Save-LauncherBitmap([string]$Path, [int]$CanvasSize, [int]$ImageSize) {
        $directory = Split-Path $Path -Parent
        [System.IO.Directory]::CreateDirectory($directory) | Out-Null
        $bitmap = [System.Drawing.Bitmap]::new($CanvasSize, $CanvasSize)
        $graphics = [System.Drawing.Graphics]::FromImage($bitmap)
        try {
            $graphics.Clear([System.Drawing.Color]::FromArgb(8, 9, 11))
            $graphics.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
            $graphics.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
            $offset = [int](($CanvasSize - $ImageSize) / 2)
            $graphics.DrawImage($source, $offset, $offset, $ImageSize, $ImageSize)
            $bitmap.Save($Path, [System.Drawing.Imaging.ImageFormat]::Png)
        } finally { $graphics.Dispose(); $bitmap.Dispose() }
    }
    $densities = @{ mdpi = 48; hdpi = 72; xhdpi = 96; xxhdpi = 144; xxxhdpi = 192 }
    foreach ($density in $densities.Keys) {
        $size = $densities[$density]
        Save-LauncherBitmap (Join-Path $resources "mipmap-$density/ic_launcher.png") $size $size
    }
    Save-LauncherBitmap (Join-Path $resources 'drawable-nodpi/ic_launcher_foreground.png') 432 384
} finally { $source.Dispose() }
