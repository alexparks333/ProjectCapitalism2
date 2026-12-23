# Draws the data center blocks (DataCenters.md):
#  - the Server Rack (2 tall): textures/block/server_rack_front_lower, _front_upper (a black cabinet of drive bays and
#    blade servers, handles, a little blue status screen up top), _side (perforated dark steel), _top (a vent grille);
#    its lights: server_rack_glow_lower / _upper, ANIMATED (12 frames, each LED blinking on its own: mostly green,
#    some blue, the odd amber), drawn as their own glowing layer in the model; the item icon textures/item/server_rack
#  - the Data Center Core: textures/block/data_center_core_front (a steel casing round a black port with a ring),
#    _side (steel with light channels), _top (a fan); its glow data_center_core_glow_front / _side, ANIMATED (16 frames:
#    the ring pulses cyan, a bright dot runs round it; the side channels pulse)
# Run: powershell -File tools\make_server_rack.ps1
Add-Type -AssemblyName System.Drawing
$tex = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures'
$rng = New-Object System.Random 4242
function Cl($v) { [Math]::Max(0, [Math]::Min(255, [int]$v)) }
function P($b, $x, $y, $c, $a = 255) { if ($x -ge 0 -and $y -ge 0 -and $x -lt $b.Width -and $y -lt $b.Height) { $b.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($a, (Cl $c[0]), (Cl $c[1]), (Cl $c[2]))) } }
function N($c, $n) { $k = $rng.Next(-$n, $n + 1); return @(($c[0] + $k), ($c[1] + $k), ($c[2] + $k)) }
function Save($b, $path) { $full = Join-Path $tex $path; $b.Save($full, [System.Drawing.Imaging.ImageFormat]::Png); $b.Dispose(); Write-Host "wrote $path" }
function Meta($path, $frametime) { $full = (Join-Path $tex $path) + '.mcmeta'; [System.IO.File]::WriteAllText($full, "{`n  `"animation`": { `"frametime`": $frametime }`n}`n") ; Write-Host "wrote $path.mcmeta" }

$frame = @(26, 28, 32)
$rail = @(44, 47, 54)
$unit = @(36, 38, 44)
$unitLit = @(58, 61, 70)
$gapC = @(10, 11, 14)
$ledOff = @(20, 40, 26)

# ── the rack's front: the cabinet frame (x 1 and 14, the model is 14 wide), and units between ──
# a unit: rows y0..y0+h-1: a lit top edge, a face, a dark handle notch, drive slots, two LED spots at x 11, 12
$leds = @{ 'lower' = New-Object System.Collections.ArrayList; 'upper' = New-Object System.Collections.ArrayList }
function Unit($b, $half, $y0, $h, $kind) {
  for ($y = $y0; $y -lt $y0 + $h; $y++) { for ($x = 2; $x -le 13; $x++) {
    $c = N $unit 3
    if ($y -eq $y0) { $c = N $unitLit 3 }
    if ($y -eq $y0 + $h - 1) { $c = N @(24, 25, 30) 2 }
    P $b $x $y $c } }
  # rack ears with screws
  P $b 2 ($y0 + 1) @(150, 152, 158); P $b 13 ($y0 + 1) @(150, 152, 158)
  if ($kind -eq 'drives') {
    # a row of hot-swap drive caddies: thin vertical slots
    foreach ($x in 3, 5, 7, 9) { for ($y = $y0 + 1; $y -lt $y0 + $h - 1; $y++) { P $b $x $y (N @(16, 17, 20) 2) } }
    [void]$leds[$half].Add(@(4, ($y0 + 1))); [void]$leds[$half].Add(@(6, ($y0 + 1))); [void]$leds[$half].Add(@(8, ($y0 + 1))); [void]$leds[$half].Add(@(10, ($y0 + 1)))
  } elseif ($kind -eq 'blade') {
    # a blade server: a handle bar and a vent
    for ($x = 3; $x -le 8; $x++) { P $b $x ($y0 + 1) (N @(18, 19, 22) 2) }
    for ($x = 4; $x -le 8; $x += 2) { P $b $x ($y0 + $h - 2) (N @(14, 15, 18) 2) }
  } elseif ($kind -eq 'switch') {
    # a network switch: a row of ports
    for ($x = 3; $x -le 10; $x++) { if ($x % 2 -eq 1) { P $b $x ($y0 + 1) @(12, 12, 14); P $b $x ($y0 + 2) @(12, 12, 14) } }
    foreach ($x in 3, 5, 7, 9) { [void]$leds[$half].Add(@($x, $y0)) }
  }
  # the two status LEDs at the right of every unit (off here; the glow layer lights them)
  foreach ($x in 11, 12) { P $b $x ($y0 + 1) $ledOff; [void]$leds[$half].Add(@($x, ($y0 + 1))) }
}

function Front($half) {
  $b = New-Object System.Drawing.Bitmap 16, 16
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
    $c = N $gapC 2
    if ($x -le 1 -or $x -ge 14) { $c = N $frame 3 }
    if ($x -eq 1 -or $x -eq 14) { $c = N $rail 3 }          # the mounting rails
    P $b $x $y $c } }
  # rail holes
  for ($y = 1; $y -lt 16; $y += 3) { P $b 1 $y @(12, 12, 14); P $b 14 $y @(12, 12, 14) }
  if ($half -eq 'upper') {
    for ($x = 0; $x -lt 16; $x++) { P $b $x 0 (N $frame 2) }     # the cabinet's top edge
    # a 1U status panel with a little blue screen
    Unit $b $half 1 3 'plain'
    for ($x = 3; $x -le 8; $x++) { P $b $x 2 @(30, 70, 130) }
    Unit $b $half 4 3 'switch'
    Unit $b $half 7 4 'blade'
    Unit $b $half 11 5 'drives'
  } else {
    Unit $b $half 0 4 'drives'
    Unit $b $half 4 4 'blade'
    Unit $b $half 8 4 'drives'
    # the bottom: a vented kick plate
    for ($y = 12; $y -lt 16; $y++) { for ($x = 2; $x -le 13; $x++) { $c = N $frame 2; if ($y -eq 13 -and $x % 2 -eq 0) { $c = @(8, 8, 10) }; P $b $x $y $c } }
  }
  Save $b "block\server_rack_front_$half.png"
}

# the glow: 12 frames stacked, each LED its own rhythm
function Glow($half) {
  $frames = 12
  $b = New-Object System.Drawing.Bitmap 16, (16 * $frames)
  foreach ($led in $leds[$half]) {
    $roll = $rng.NextDouble()
    $color = if ($roll -lt 0.62) { @(90, 255, 130) } elseif ($roll -lt 0.9) { @(90, 180, 255) } else { @(255, 184, 60) }
    $period = $rng.Next(2, 7)
    $phase = $rng.Next(0, 12)
    $steady = $rng.NextDouble() -lt 0.3
    for ($f = 0; $f -lt $frames; $f++) {
      $on = $steady -or ((($f + $phase) % $period) -lt [Math]::Max(1, $period - 2))
      if ($on) { P $b $led[0] ($led[1] + 16 * $f) $color }
    }
  }
  # the upper's blue screen flickers its text
  if ($half -eq 'upper') {
    for ($f = 0; $f -lt $frames; $f++) { for ($x = 3; $x -le 8; $x++) { if ($rng.NextDouble() -lt 0.6) { P $b $x (2 + 16 * $f) @(110, 200, 255) } } }
  }
  Save $b "block\server_rack_glow_$half.png"
  Meta "block\server_rack_glow_$half.png" 3
}

Front 'lower'; Front 'upper'
Glow 'lower'; Glow 'upper'

# ── the rack's side: perforated dark steel, a seam down the middle ──
$b = New-Object System.Drawing.Bitmap 16, 16
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
  $c = N @(34, 36, 40) 3
  if ($x % 3 -eq 1 -and $y % 3 -eq 1) { $c = @(10, 10, 12) }        # the perforations
  if ($x -eq 0 -or $x -eq 15) { $c = N $rail 3 }
  P $b $x $y $c } }
Save $b 'block\server_rack_side.png'

# ── the rack's top: a vent grille ──
$b = New-Object System.Drawing.Bitmap 16, 16
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
  $c = N $frame 3
  if ($x -ge 3 -and $x -le 12 -and $y -ge 3 -and $y -le 12) { $c = if ($y % 2 -eq 0) { @(8, 8, 10) } else { N $rail 3 } }
  P $b $x $y $c } }
Save $b 'block\server_rack_top.png'

# ── the item icon: the whole cabinet, 2 tall, squeezed into 16x16 (8 wide), lights lit ──
$b = New-Object System.Drawing.Bitmap 16, 16
for ($y = 0; $y -lt 16; $y++) { for ($x = 4; $x -le 11; $x++) {
  $c = N $unit 3
  if ($x -eq 4 -or $x -eq 11 -or $y -eq 0 -or $y -eq 15) { $c = N $rail 3 }
  elseif ($y % 3 -eq 0) { $c = N $gapC 2 }
  P $b $x $y $c } }
foreach ($y in 1, 4, 7, 10, 13) {
  P $b 9 $y @(90, 255, 130); P $b 10 $y (@(@(90, 180, 255), @(90, 255, 130))[$y % 2])
  for ($x = 5; $x -le 7; $x++) { P $b $x ($y + 1) @(18, 19, 22) }
}
Save $b 'item\server_rack.png'

# ── the Data Center Core: steel casing, a black port with a dark ring (the glow lights it) ──
$steel = @(70, 76, 86)
$b = New-Object System.Drawing.Bitmap 16, 16
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
  $c = N $steel 4
  if ($x -eq 0 -or $y -eq 0 -or $x -eq 15 -or $y -eq 15) { $c = N @(42, 46, 54) 3 }
  if ($x -ge 2 -and $x -le 13 -and $y -ge 2 -and $y -le 13) { $c = N @(14, 16, 20) 2 }
  $d = [Math]::Sqrt(($x - 7.5) * ($x - 7.5) + ($y - 7.5) * ($y - 7.5))
  if ($d -ge 3.6 -and $d -le 5.2) { $c = @(18, 60, 70) }          # the ring (dark: lit by the glow)
  if ($d -lt 1.8) { $c = @(30, 90, 100) }
  P $b $x $y $c } }
foreach ($r in @(@(1, 1), @(14, 1), @(1, 14), @(14, 14))) { P $b $r[0] $r[1] @(170, 176, 186) }
Save $b 'block\data_center_core_front.png'

$b = New-Object System.Drawing.Bitmap 16, 16
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
  $c = N $steel 4
  if ($x -eq 0 -or $y -eq 0 -or $x -eq 15 -or $y -eq 15) { $c = N @(42, 46, 54) 3 }
  if (($x -eq 4 -or $x -eq 11) -and $y -ge 2 -and $y -le 13) { $c = @(16, 50, 58) }   # light channels
  if ($y -eq 7 -and $x -ge 5 -and $x -le 10) { $c = N @(40, 44, 50) 2 }
  P $b $x $y $c } }
Save $b 'block\data_center_core_side.png'

$b = New-Object System.Drawing.Bitmap 16, 16
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
  $c = N @(30, 32, 36) 3
  $dx = $x - 7.5; $dy = $y - 7.5; $d = [Math]::Sqrt($dx * $dx + $dy * $dy)
  $ang = [Math]::Atan2($dy, $dx) * 3 / [Math]::PI
  if ($d -lt 6.5 -and ((($ang + 6 + $d / 6) % 1) -lt 0.45)) { $c = N @(58, 62, 70) 3 }   # fan blades
  if ($d -lt 1.5) { $c = @(120, 126, 136) }
  if ($d -ge 6.5) { $c = N $steel 4 }
  P $b $x $y $c } }
Save $b 'block\data_center_core_top.png'

# its glow: the ring pulsing cyan with a bright dot running round; the side channels pulsing
$frames = 16
$b = New-Object System.Drawing.Bitmap 16, (16 * $frames)
for ($f = 0; $f -lt $frames; $f++) {
  $pulse = 0.55 + 0.45 * [Math]::Sin($f / $frames * 2 * [Math]::PI)
  $runner = $f / $frames * 2 * [Math]::PI
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
    $d = [Math]::Sqrt(($x - 7.5) * ($x - 7.5) + ($y - 7.5) * ($y - 7.5))
    if ($d -ge 3.6 -and $d -le 5.2) {
      $a = [Math]::Atan2($y - 7.5, $x - 7.5)
      $near = [Math]::Abs([Math]::Atan2([Math]::Sin($a - $runner), [Math]::Cos($a - $runner)))
      if ($near -lt 0.5) { P $b $x ($y + 16 * $f) @(230, 255, 255) }
      else { P $b $x ($y + 16 * $f) @((40 * $pulse), (200 * $pulse + 40), (220 * $pulse + 30)) }
    }
    if ($d -lt 1.8) { P $b $x ($y + 16 * $f) @((80 + 120 * $pulse), 240, 255) }
  } }
}
Save $b 'block\data_center_core_glow_front.png'
Meta 'block\data_center_core_glow_front.png' 2

$b = New-Object System.Drawing.Bitmap 16, (16 * $frames)
for ($f = 0; $f -lt $frames; $f++) {
  for ($y = 2; $y -le 13; $y++) {
    # a light running up each channel
    $lit = (($y + $f) % 8) -lt 3
    $c = if ($lit) { @(120, 240, 255) } else { @(30, 150, 170) }
    P $b 4 ($y + 16 * $f) $c; P $b 11 ($y + 16 * $f) $c
  }
}
Save $b 'block\data_center_core_glow_side.png'
Meta 'block\data_center_core_glow_side.png' 2
