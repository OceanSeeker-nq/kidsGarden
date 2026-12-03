# 用 Windows 本地 TTS（en-US）生成单词发音兜底音频，零版权风险
# 用法：pwsh -File tools/fetch-assets-tts.ps1
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Speech
$out = Join-Path $PSScriptRoot '..\assets\audio-tts'
New-Item -ItemType Directory -Force -Path $out | Out-Null

$words = @(
  'apple','banana','orange','grapes','strawberry','watermelon','pear','peach',
  'dog','cat','rabbit','bear','panda','lion','tiger','frog','pig','cow','duck','fish','monkey','elephant',
  'red','blue','green','yellow','one','two','three','four','five','six','seven','eight','nine','ten'
)

$syn = New-Object System.Speech.Synthesis.SpeechSynthesizer
$voice = $syn.GetInstalledVoices() | Where-Object { $_.Enabled -and $_.VoiceInfo.Culture.Name -eq 'en-US' } | Select-Object -First 1
if ($voice) { $syn.SelectVoice($voice.VoiceInfo.Name) }
$syn.Rate = -2   # 稍慢，便于儿童跟读

$ok = 0
foreach ($w in $words) {
  $dest = Join-Path $out "$w.wav"
  $syn.SetOutputToWaveFile($dest)
  $syn.Speak($w)
  $syn.SetOutputToNull()
  if (Test-Path $dest) { $ok++ }
}
"OK=$ok"
$size = (Get-ChildItem $out -File | Measure-Object Length -Sum).Sum
"TOTAL_FILES=$((Get-ChildItem $out -File).Count) TOTAL_BYTES=$size"
