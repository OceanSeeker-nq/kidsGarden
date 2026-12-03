# 批量下载 OpenMoji 彩色图标（CC BY-SA 4.0）到 assets/openmoji
# 用法：pwsh -File tools/fetch-assets-openmoji.ps1
$ErrorActionPreference = 'Stop'
$out = Join-Path $PSScriptRoot '..\assets\openmoji'
New-Item -ItemType Directory -Force -Path $out | Out-Null
$base = 'https://raw.githubusercontent.com/hfg-gmuend/openmoji/master/color/618x618'

$map = @{
  # 水果 / 食物
  'apple'='1F34E'; 'banana'='1F34C'; 'grapes'='1F347'; 'orange'='1F34A'; 'strawberry'='1F353';
  'watermelon'='1F349'; 'pear'='1F350'; 'peach'='1F351'; 'carrot'='1F955'; 'bread'='1F35E';
  'milk'='1F95B'; 'cake'='1F370';
  # 动物
  'dog'='1F436'; 'cat'='1F431'; 'rabbit'='1F430'; 'bear'='1F43B'; 'panda'='1F43C';
  'lion'='1F981'; 'tiger'='1F42F'; 'frog'='1F438'; 'pig'='1F437'; 'cow'='1F42E';
  'chicken'='1F414'; 'fish'='1F41F'; 'monkey'='1F435'; 'elephant'='1F418'; 'duck'='1F986'; 'bird'='1F426';
  # 表情 / 手势
  'grin'='1F600'; 'smile'='1F60A'; 'heart-eyes'='1F60D'; 'sleepy'='1F634'; 'thinking'='1F914';
  'cry'='1F622'; 'clap'='1F44F'; 'thumbs-up'='1F44D';
  # 奖励 / 成就
  'star'='2B50'; 'glowing-star'='1F31F'; 'trophy'='1F3C6'; 'gold-medal'='1F947'; 'medal'='1F396';
  'party'='1F389'; 'hundred'='1F4AF'; 'crown'='1F451';
  # 人物 / 学校
  'boy'='1F466'; 'girl'='1F467'; 'teacher'='1F9D1-200D-1F3EB'; 'books'='1F4DA'; 'pencil'='270F';
  'palette'='1F3A8'; 'backpack'='1F392'; 'bulb'='1F4A1'; 'abc'='1F524';
  # 交通
  'car'='1F697'; 'bus'='1F68C'; 'train'='1F686'; 'bike'='1F6B2'; 'rocket'='1F680';
  # 日常认知
  'house'='1F3E0'; 'sun'='2600'; 'moon'='1F319'; 'cloud'='2601'; 'tree'='1F333';
  'flower'='1F337'; 'ball'='26BD'; 'balloon'='1F388'; 'gift'='1F381'; 'key'='1F511'; 'clock'='1F550'
}

$ok = 0; $fail = @()
foreach ($k in $map.Keys) {
  $dest = Join-Path $out "$k.png"
  if (Test-Path $dest) { $ok++; continue }
  try {
    Invoke-WebRequest "$base/$($map[$k]).png" -OutFile $dest -TimeoutSec 40 -UseBasicParsing
    $ok++
  } catch {
    $fail += "$k($($map[$k]))"
    if (Test-Path $dest) { Remove-Item $dest -Force }
  }
}

# 数字 0-9（keycap）与字母 A-Z（regional indicator）
foreach ($d in 0..9) {
  $cp = '003' + $d + '-FE0F-20E3'
  $name = "digit-$d"
  $dest = Join-Path $out "$name.png"
  if (Test-Path $dest) { $ok++; continue }
  try { Invoke-WebRequest "$base/$cp.png" -OutFile $dest -TimeoutSec 40 -UseBasicParsing; $ok++ }
  catch { $fail += $name }
}
foreach ($i in 0..25) {
  $letter = [char](65 + $i)
  $cp = '1F1' + [Convert]::ToString(0xE6 + $i, 16).ToUpper()
  $name = "letter-" + $letter.ToString().ToLower()
  $dest = Join-Path $out "$name.png"
  if (Test-Path $dest) { $ok++; continue }
  try { Invoke-WebRequest "$base/$cp.png" -OutFile $dest -TimeoutSec 40 -UseBasicParsing; $ok++ }
  catch { $fail += "$name($cp)" }
}

"OK=$ok FAIL=$($fail.Count)"
if ($fail.Count -gt 0) { "FAILED: " + ($fail -join ', ') }
$size = (Get-ChildItem $out -File | Measure-Object Length -Sum).Sum
"TOTAL_FILES=$((Get-ChildItem $out -File).Count) TOTAL_BYTES=$size"
