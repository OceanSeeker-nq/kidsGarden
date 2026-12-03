param([string]$path, [string]$label = "img")
Add-Type -AssemblyName System.Drawing
function Measure-Img($path, $label) {
  $bmp = [System.Drawing.Bitmap]::FromFile($path)
  $w = $bmp.Width; $h = $bmp.Height
  $white = New-Object 'int[,]' 0,0
  $minX = $w; $maxX = -1; $minY = $h; $maxY = -1
  $rows = @()
  for ($y = 0; $y -lt $h; $y += 2) {
    $cnt = 0; $first = -1; $last = -1
    for ($x = 0; $x -lt $w; $x += 2) {
      $c = $bmp.GetPixel($x, $y)
      if ($c.R -gt 248 -and $c.G -gt 248 -and $c.B -gt 248) {
        $cnt++
        if ($first -lt 0) { $first = $x }
        $last = $x
      }
    }
    $rows += [pscustomobject]@{ y = $y; n = $cnt; first = $first; last = $last }
    if ($cnt -gt ($w * 0.10)) {
      if ($y -lt $minY) { $minY = $y }
      if ($y -gt $maxY) { $maxY = $y }
    }
  }
  # 白色大块 = 弹窗/卡片；取覆盖最多的行确定左右边界
  $best = $rows | Sort-Object n -Descending | Select-Object -First 1
  Write-Host "== $label  ${w}x${h}"
  Write-Host ("white-block rows {0}..{1}  width~{2}  x {3}..{4}" -f $minY, $maxY, ($best.last - $best.first), $best.first, $best.last)
  $bmp.Dispose()
}
Measure-Img "$env:TEMP\kg\gate.png" "gate-app"
