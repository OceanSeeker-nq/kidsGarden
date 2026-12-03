# 生成启动图标与 TV banner（基于 OpenMoji 嫩芽 🌱，CC BY-SA 4.0）
# 用法：pwsh -File tools/make-launcher-icons.ps1
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing

$root = Join-Path $PSScriptRoot '..'
$sproutPath = Join-Path $root 'assets\openmoji\sprout.png'
$cream = [System.Drawing.ColorTranslator]::FromHtml('#FFF9EC')
$green = [System.Drawing.ColorTranslator]::FromHtml('#33691E')

$sprout = [System.Drawing.Image]::FromFile($sproutPath)

function New-Icon([int]$size, [string]$outPath) {
  $bmp = New-Object System.Drawing.Bitmap $size, $size
  $g = [System.Drawing.Graphics]::FromImage($bmp)
  try {
    $g.Clear($cream)
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::HighQuality
    $pad = [int]($size * 0.14)
    $g.DrawImage($sprout, $pad, $pad, $size - 2 * $pad, $size - 2 * $pad)
  } finally { $g.Dispose() }
  $bmp.Save($outPath, [System.Drawing.Imaging.ImageFormat]::Png)
  $bmp.Dispose()
}

function New-Foreground([int]$size, [string]$outPath) {
  $bmp = New-Object System.Drawing.Bitmap $size, $size
  $g = [System.Drawing.Graphics]::FromImage($bmp)
  try {
    $g.Clear([System.Drawing.Color]::Transparent)
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    # adaptive icon 安全区约 66%，内容居中占 60%
    $pad = [int]($size * 0.20)
    $g.DrawImage($sprout, $pad, $pad, $size - 2 * $pad, $size - 2 * $pad)
  } finally { $g.Dispose() }
  $bmp.Save($outPath, [System.Drawing.Imaging.ImageFormat]::Png)
  $bmp.Dispose()
}

function New-Banner([string]$outPath) {
  $w = 320; $h = 180
  $bmp = New-Object System.Drawing.Bitmap $w, $h
  $g = [System.Drawing.Graphics]::FromImage($bmp)
  try {
    $g.Clear($green)
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.DrawImage($sprout, 18, 40, 100, 100)
    $font = New-Object System.Drawing.Font('Microsoft YaHei', 30, [System.Drawing.FontStyle]::Bold)
    $brush = New-Object System.Drawing.SolidBrush ([System.Drawing.ColorTranslator]::FromHtml('#F1F8E9'))
    $g.DrawString('小芽成长', $font, $brush, 128, 46)
    $small = New-Object System.Drawing.Font('Microsoft YaHei', 12)
    $g.DrawString('儿童学习 · 电视版', $small, $brush, 132, 96)
    $font.Dispose(); $small.Dispose(); $brush.Dispose()
  } finally { $g.Dispose() }
  $bmp.Save($outPath, [System.Drawing.Imaging.ImageFormat]::Png)
  $bmp.Dispose()
}

$densities = @{ 'mdpi' = 48; 'hdpi' = 72; 'xhdpi' = 96; 'xxhdpi' = 144; 'xxxhdpi' = 192 }

foreach ($app in @('app-tablet', 'app-tv')) {
  $res = Join-Path $root "android\$app\src\main\res"
  foreach ($d in $densities.Keys) {
    $dir = Join-Path $res "mipmap-$d"
    New-Item -ItemType Directory -Force -Path $dir | Out-Null
    New-Icon $densities[$d] (Join-Path $dir 'ic_launcher.png')
    New-Foreground $densities[$d] (Join-Path $dir 'ic_launcher_foreground.png')
  }
  $any = Join-Path $res 'mipmap-anydpi-v26'
  New-Item -ItemType Directory -Force -Path $any | Out-Null
  New-Item -ItemType Directory -Force -Path (Join-Path $res 'drawable') | Out-Null
  New-Item -ItemType Directory -Force -Path (Join-Path $res 'values') | Out-Null
  @'
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background" />
    <foreground android:drawable="@mipmap/ic_launcher_foreground" />
</adaptive-icon>
'@ | Set-Content (Join-Path $any 'ic_launcher.xml') -Encoding utf8
  @'
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="ic_launcher_background">#FFF9EC</color>
</resources>
'@ | Set-Content (Join-Path $res 'values\ic_launcher_background.xml') -Encoding utf8
  New-Banner (Join-Path $res 'drawable\tv_banner.png')
  "icons written: $app"
}

$sprout.Dispose()
