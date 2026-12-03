# 生成「数学启蒙 · 数与量 1-5」内置包资源（平台化第二学科示例）
# - 数字图标：OpenMoji digit-1..5
# - 数量图：把苹果图标排成 1..5 个（512x512 奶油底）
# - 中文发音：Windows SAPI 中文语音（Huihui），一~五
# 用法：pwsh -File tools/make-math-package.ps1
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.Speech

$root = Join-Path $PSScriptRoot '..'
$pkg = Join-Path $root 'content\builtin\math-counting\1.0.0'
foreach ($d in @('activities', 'curriculum', 'resources\images', 'resources\audio')) {
  New-Item -ItemType Directory -Force -Path (Join-Path $pkg $d) | Out-Null
}

# 1) 数字图标
1..5 | ForEach-Object {
  Copy-Item (Join-Path $root "assets\openmoji\digit-$_.png") (Join-Path $pkg "resources\images\digit-$_.png") -Force
}

# 2) 数量图
$apple = [System.Drawing.Image]::FromFile((Join-Path $root 'assets\openmoji\apple.png'))
try {
  foreach ($n in 1..5) {
    $bmp = New-Object System.Drawing.Bitmap(512, 512, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    try {
      $g.Clear([System.Drawing.ColorTranslator]::FromHtml('#FFFDF6'))
      $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
      $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::HighQuality
      $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
      $size = if ($n -le 2) { 160 } elseif ($n -le 4) { 140 } else { 128 }
      $gap = 18
      $cols = if ($n -le 3) { $n } else { 3 }
      $rows = [math]::Ceiling($n / $cols)
      for ($i = 0; $i -lt $n; $i++) {
        $row = [math]::Floor($i / $cols)
        $col = $i % $cols
        $inRow = [math]::Min($cols, $n - $row * $cols)
        $rowW = $inRow * $size + ($inRow - 1) * $gap
        $startX = (512 - $rowW) / 2
        $x = $startX + $col * ($size + $gap)
        $y = (512 - ($rows * $size + ($rows - 1) * $gap)) / 2 + $row * ($size + $gap)
        $g.DrawImage($apple, [single]$x, [single]$y, [single]$size, [single]$size)
      }
    } finally { $g.Dispose() }
    $bmp.Save((Join-Path $pkg "resources\images\count-$n.png"), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
  }
} finally { $apple.Dispose() }

# 3) 中文发音
$synth = New-Object System.Speech.Synthesis.SpeechSynthesizer
$voice = $synth.GetInstalledVoices() | Where-Object { $_.VoiceInfo.Culture.Name -eq 'zh-CN' } | Select-Object -First 1
if ($voice) { $synth.SelectVoice($voice.VoiceInfo.Name) }
$synth.Rate = -2
$zh = @{ 1 = '一'; 2 = '二'; 3 = '三'; 4 = '四'; 5 = '五' }
foreach ($k in 1..5) {
  $synth.SetOutputToWaveFile((Join-Path $pkg "resources\audio\zh-$k.wav"))
  $synth.Speak($zh[$k])
  $synth.SetOutputToNull()
}
$synth.Dispose()

Get-ChildItem $pkg -Recurse -File | ForEach-Object { "$($_.FullName.Substring($pkg.Length + 1)) $($_.Length)" }
