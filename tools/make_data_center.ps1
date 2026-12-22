# Draws the data center lore's things (Decorations.md > Cooling Vent, Designer.md > Noise-Cancelling Headphones):
#  - the Cooling Vent block (textures/block/cooling_vent_side, _top, _base; 16x16): grimy galvanized steel louvres, a
#    sooty fan grille on top, a bolted base plate with a yellow-and-black hazard band round its edge
#  - the Noise-Cancelling Headphones icon (textures/item/noise_cancelling_headphones.png, 16x16): a black band, black
#    cups with gold rings and brown leather cushions
# Run: powershell -File tools\make_data_center.ps1
Add-Type -AssemblyName System.Drawing
$tex = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures'
$rng = New-Object System.Random 73
function Cl($v) { [Math]::Max(0, [Math]::Min(255, [int]$v)) }
function P($b, $x, $y, $c, $a = 255) { if ($x -ge 0 -and $y -ge 0 -and $x -lt $b.Width -and $y -lt $b.Height) { $b.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($a, (Cl $c[0]), (Cl $c[1]), (Cl $c[2]))) } }
function N($c, $n) { $k = $rng.Next(-$n, $n + 1); return @(($c[0] + $k), ($c[1] + $k), ($c[2] + $k)) }
function Save($b, $path) { $full = Join-Path $tex $path; $b.Save($full, [System.Drawing.Imaging.ImageFormat]::Png); $b.Dispose(); Write-Host "wrote $path" }

$steel = @(138, 142, 146)
$dark = @(58, 60, 64)
$soot = @(40, 38, 36)

# ── side: louvre slats (a lit top edge, a dark gap under each), a frame, rust and soot streaks ──
$b = New-Object System.Drawing.Bitmap 16, 16
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
  $c = N $steel 6
  $row = $y % 3
  if ($row -eq 0) { $c = N @(170, 174, 178) 5 }        # the slat's lit lip
  elseif ($row -eq 2) { $c = N $dark 5 }              # the dark gap under it
  if ($x -le 2 -or $x -ge 13) { $c = N @(118, 122, 126) 5 }   # the frame (the visible middle is x 2..13)
  P $b $x $y $c } }
# grime: soot streaking down from the top, a little rust
foreach ($sx in 5, 9, 11) { for ($y = 5; $y -lt 5 + $rng.Next(3, 8); $y++) { if ($y % 3 -ne 2) { P $b $sx $y (N @(84, 80, 76) 6) } } }
foreach ($i in 1..4) { P $b ($rng.Next(3, 13)) ($rng.Next(6, 13)) (N @(138, 82, 46) 10) }
foreach ($r in @(@(3, 6), @(12, 6), @(3, 12), @(12, 12))) { P $b $r[0] $r[1] @(196, 198, 200) }   # rivets
Save $b 'block\cooling_vent_side.png'

# ── top: a steel rim round a sooty grille over a dark fan (4 blades) ──
$b = New-Object System.Drawing.Bitmap 16, 16
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
  $c = N @(20, 20, 22) 3
  $dx = $x - 7.5; $dy = $y - 7.5; $d = [Math]::Sqrt($dx * $dx + $dy * $dy)
  $ang = [Math]::Atan2($dy, $dx) * 2 / [Math]::PI   # quarters
  $blade = (($ang + 4 + $d / 9) % 1) -lt 0.42
  if ($d -lt 6.5 -and $blade) { $c = N @(76, 78, 82) 5 }   # the fan blades, swept
  if ($d -lt 1.6) { $c = N @(110, 112, 116) 4 }            # the hub
  if ($x % 3 -eq 1 -and $x -gt 2 -and $x -lt 13) { $c = N @(96, 98, 102) 5 }   # the grille bars over it
  if ($x -le 2 -or $x -ge 13 -or $y -le 2 -or $y -ge 13) { $c = N @(124, 128, 132) 5 }   # the rim
  P $b $x $y $c } }
foreach ($i in 1..10) { P $b ($rng.Next(3, 13)) ($rng.Next(3, 13)) (N $soot 6) }   # soot
Save $b 'block\cooling_vent_top.png'

# ── base: a dark bolted plate; its bottom 3 rows (the base's sides) a hazard band ──
$b = New-Object System.Drawing.Bitmap 16, 16
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
  $c = N @(86, 88, 92) 6
  if ($x % 8 -eq 0 -or $y % 8 -eq 0) { $c = N @(70, 72, 76) 4 }   # plate seams
  if ($y -ge 13) {
    if ((($x + $y) % 6) -lt 3) { $c = N @(232, 190, 40) 8 } else { $c = N @(30, 30, 32) 4 }
  }
  P $b $x $y $c } }
foreach ($r in @(@(2, 2), @(13, 2), @(2, 10), @(13, 10))) { P $b $r[0] $r[1] @(170, 172, 176) }   # bolts
foreach ($i in 1..6) { P $b ($rng.Next(1, 15)) ($rng.Next(1, 12)) (N $soot 6) }
Save $b 'block\cooling_vent_base.png'

# ── the headphones icon ──
$b = New-Object System.Drawing.Bitmap 16, 16
$black = @(30, 30, 34); $shine = @(84, 84, 92); $gold = @(240, 196, 70); $leather = @(110, 70, 40)
# the band: an arch from (3,9) over the top to (12,9)
$arch = @(@(3,9),@(3,8),@(3,7),@(3,6),@(4,5),@(4,4),@(5,3),@(6,2),@(7,2),@(8,2),@(9,2),@(10,3),@(11,4),@(11,5),@(12,6),@(12,7),@(12,8),@(12,9))
foreach ($q in $arch) { P $b $q[0] $q[1] $black }
foreach ($q in @(@(6,3),@(7,3),@(8,3),@(9,3))) { P $b $q[0] $q[1] $leather }   # the padding under the band
foreach ($q in @(@(6,2),@(7,2))) { P $b $q[0] $q[1] $shine }                     # a shine on top
# the cups: left x 1..4, right x 11..14, y 9..14
foreach ($cx in 1, 11) {
  for ($y = 9; $y -le 14; $y++) { for ($x = $cx; $x -le $cx + 3; $x++) {
    $corner = ($y -eq 9 -or $y -eq 14) -and ($x -eq $cx -or $x -eq $cx + 3)
    if (-not $corner) { P $b $x $y (N $black 3) } } }
  $out = if ($cx -eq 1) { 1 } else { 14 }
  $in = if ($cx -eq 1) { 4 } else { 11 }
  for ($y = 10; $y -le 13; $y++) { P $b $out $y $gold; P $b $in $y (N $leather 6) }   # gold ring outside, cushion inside
  P $b ($cx + 1) 10 $shine
}
Save $b 'item\noise_cancelling_headphones.png'
