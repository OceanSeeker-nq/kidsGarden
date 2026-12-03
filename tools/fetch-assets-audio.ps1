# 从维基共享资源下载英语单词发音（多为 CC/PD，来源见 docs/素材来源与许可.md）
# 用法：pwsh -File tools/fetch-assets-audio.ps1
$ErrorActionPreference = 'Stop'
$out = Join-Path $PSScriptRoot '..\assets\audio-commons'
New-Item -ItemType Directory -Force -Path $out | Out-Null

$words = @(
  'apple','banana','orange','grapes','strawberry','watermelon',
  'dog','cat','rabbit','bear','panda','lion','tiger','frog','pig','cow','duck','fish',
  'red','blue','green','yellow',
  'one','two','three','four','five','six','seven','eight','nine','ten'
)

$ua = 'kidsGarden-asset-fetch/1.0 (educational offline app)'
$ok = 0; $fail = @()
foreach ($w in $words) {
  $dest = Join-Path $out "$w.ogg"
  if (Test-Path $dest) { $ok++; continue }
  $title = "File:En-us-$w.ogg"
  $api = "https://commons.wikimedia.org/w/api.php?action=query&titles=$([uri]::EscapeDataString($title))&prop=imageinfo&iiprop=url&format=json"
  try {
    $r = Invoke-RestMethod $api -TimeoutSec 30 -UserAgent $ua
    $page = $r.query.pages.PSObject.Properties.Value | Select-Object -First 1
    $url = $page.imageinfo[0].url
    if (-not $url) { throw 'no url' }
    $clean = ($url -split '\?')[0]
    Invoke-WebRequest $clean -OutFile $dest -TimeoutSec 60 -UseBasicParsing -UserAgent $ua
    $ok++
  } catch {
    $fail += $w
    if (Test-Path $dest) { Remove-Item $dest -Force }
  }
}

"OK=$ok FAIL=$($fail.Count)"
if ($fail.Count -gt 0) { "FAILED: " + ($fail -join ', ') }
if (Test-Path $out) {
  $size = (Get-ChildItem $out -File | Measure-Object Length -Sum).Sum
  "TOTAL_FILES=$((Get-ChildItem $out -File).Count) TOTAL_BYTES=$size"
}
