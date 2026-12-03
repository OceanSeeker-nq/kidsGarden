# 从 assets/openmoji 生成孩子预设头像（256x256 PNG，透明底）
# 输出：android/feature/parent/src/main/res/drawable-nodpi/avatar_<key>.png
# 用法：pwsh -File tools/make-avatars.ps1
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing

$src = Join-Path $PSScriptRoot '..\assets\openmoji'
$dst = Join-Path $PSScriptRoot '..\android\feature\parent\src\main\res\drawable-nodpi'
New-Item -ItemType Directory -Force -Path $dst | Out-Null

$map = [ordered]@{
  'dog'    = 'dog'
  'cat'    = 'cat'
  'rabbit' = 'rabbit'
  'bear'   = 'bear'
  'panda'  = 'panda'
  'lion'   = 'lion'
  'tiger'  = 'tiger'
  'frog'   = 'frog'
}

$size = 256
foreach ($key in $map.Keys) {
  $file = Join-Path $src ("$($map[$key]).png")
  if (-not (Test-Path -LiteralPath $file)) { Write-Output "MISS $key"; continue }
  $img = [System.Drawing.Image]::FromFile($file)
  try {
    $bmp = New-Object System.Drawing.Bitmap($size, $size, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    try {
      $g.Clear([System.Drawing.Color]::Transparent)
      $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
      $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::HighQuality
      $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
      $g.CompositingQuality = [System.Drawing.Drawing2D.CompositingQuality]::HighQuality
      $g.DrawImage($img, 0, 0, $size, $size)
    } finally { $g.Dispose() }
    $out = Join-Path $dst "avatar_$key.png"
    $bmp.Save($out, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-Output ("avatar_$key.png {0:N0} bytes" -f (Get-Item $out).Length)
  } finally { $img.Dispose() }
}
