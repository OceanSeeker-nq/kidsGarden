# 压缩示例包内的插画（保持原比例，768px 长边，JPEG q88），减小 APK 体积
# 用法：pwsh -File tools/compress-images.ps1
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing

$dir = Join-Path $PSScriptRoot '..\content\english-basic\1.2.0\resources\images'
$maxSide = 768
$quality = 88L

$enc = [System.Drawing.Imaging.ImageCodecInfo]::GetImageEncoders() | Where-Object { $_.MimeType -eq 'image/jpeg' }
$ps = New-Object System.Drawing.Imaging.EncoderParameters(1)
$ps.Param[0] = New-Object System.Drawing.Imaging.EncoderParameter([System.Drawing.Imaging.Encoder]::Quality, $quality)

foreach ($f in Get-ChildItem "$dir\*.jpg") {
  $before = $f.Length
  $img = [System.Drawing.Image]::FromFile($f.FullName)
  try {
    $ratio = [math]::Min($maxSide / $img.Width, $maxSide / $img.Height)
    $w = [int][math]::Round($img.Width * $ratio)
    $h = [int][math]::Round($img.Height * $ratio)
    $bmp = New-Object System.Drawing.Bitmap $w, $h
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    try {
      $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
      $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::HighQuality
      $g.DrawImage($img, 0, 0, $w, $h)
    } finally { $g.Dispose() }

    $tmp = "$($f.FullName).tmp.jpg"
    $bmp.Save($tmp, $enc, $ps)
    $bmp.Dispose()
  } finally { $img.Dispose() }

  Move-Item $tmp $f.FullName -Force
  "{0}: {1:N0} -> {2:N0} bytes ({3}x{4})" -f $f.Name, $before, (Get-Item $f.FullName).Length, $w, $h
}
