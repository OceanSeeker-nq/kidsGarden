# 生成反馈音效（纯正弦合成，无版权问题）：correct / wrong / done
# 输出：android/activity-components/src/main/assets/sfx/*.wav
# 用法：pwsh -File tools/make-sfx.ps1
$ErrorActionPreference = 'Stop'

$out = Join-Path $PSScriptRoot '..\android\activity-components\src\main\assets\sfx'
New-Item -ItemType Directory -Force -Path $out | Out-Null

$sampleRate = 44100

function New-Wav([string]$path, [double[]]$notes, [double[]]$durationsMs, [double]$volume = 0.28) {
  $samples = New-Object System.Collections.Generic.List[Int16]
  for ($k = 0; $k -lt $notes.Length; $k++) {
    $freq = $notes[$k]
    $n = [int]($sampleRate * $durationsMs[$k] / 1000)
    $attack = [math]::Max(1, [int]($n * 0.08))
    $release = [math]::Max(1, [int]($n * 0.35))
    for ($i = 0; $i -lt $n; $i++) {
      $env = 1.0
      if ($i -lt $attack) { $env = $i / $attack }
      elseif ($i -gt $n - $release) { $env = ($n - $i) / $release }
      if ($env -lt 0) { $env = 0 }
      $v = [math]::Sin(2 * [math]::PI * $freq * $i / $sampleRate) * $volume * $env
      $samples.Add([Int16]([math]::Round($v * 32767)))
    }
  }

  $fs = [System.IO.File]::Create($path)
  $bw = New-Object System.IO.BinaryWriter($fs)
  try {
    $dataLen = $samples.Count * 2
    $bw.Write([char[]]'RIFF'); $bw.Write([int](36 + $dataLen))
    $bw.Write([char[]]'WAVE'); $bw.Write([char[]]'fmt ')
    $bw.Write([int]16); $bw.Write([int16]1); $bw.Write([int16]1)
    $bw.Write([int]$sampleRate); $bw.Write([int]($sampleRate * 2))
    $bw.Write([int16]2); $bw.Write([int16]16)
    $bw.Write([char[]]'data'); $bw.Write([int]$dataLen)
    foreach ($s in $samples) { $bw.Write($s) }
  } finally { $bw.Dispose(); $fs.Dispose() }
}

# 上行两音：答题正确
New-Wav (Join-Path $out 'correct.wav') @(659.25, 987.77) @(110, 150)
# 下行两音：答错
New-Wav (Join-Path $out 'wrong.wav') @(329.63, 220.00) @(130, 180)
# 琶音：任务完成
New-Wav (Join-Path $out 'done.wav') @(523.25, 659.25, 783.99, 1046.50) @(90, 90, 90, 220)

Get-ChildItem $out | ForEach-Object { "$($_.Name) $($_.Length) bytes" }
