# Draws the Coolant Pipe (DataCenters.md) and the coolant port on the back of a Server Rack:
#  - textures/block/coolant_pipe: copper (the flanges), shaded round (a bright stripe along it, darker edges), a little
#    verdigris; coolant_pipe_end: the joint in the middle, a copper collar round dark water
#  - coolant_pipe_glass (the see-through tube), coolant_water (ANIMATED, water flowing through a filled pipe)
#  - water_pump_side / _top / _bottom: the Water Pump
#  - textures/block/server_rack_back_lower: the rack's side steel (server_rack_side, so run
#    make_server_rack.ps1 first) with a round copper coolant port in the middle, empty or with a pipe plugged in (lit)
# Run: powershell -File tools\make_coolant_pipe.ps1
Add-Type -AssemblyName System.Drawing
$tex = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures'
$rng = New-Object System.Random 777
function Cl($v) { [Math]::Max(0, [Math]::Min(255, [int]$v)) }
function P($b, $x, $y, $c, $a = 255) { if ($x -ge 0 -and $y -ge 0 -and $x -lt $b.Width -and $y -lt $b.Height) { $b.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($a, (Cl $c[0]), (Cl $c[1]), (Cl $c[2]))) } }
function N($c, $n) { $k = $rng.Next(-$n, $n + 1); return @(($c[0] + $k), ($c[1] + $k), ($c[2] + $k)) }
function Save($b, $path) { $full = Join-Path $tex $path; $b.Save($full, [System.Drawing.Imaging.ImageFormat]::Png); $b.Dispose(); Write-Host "wrote $path" }

# copper by how far across the pipe (0 = edge, 1 = the middle): dark at the edges, a bright stripe a bit off centre
function Copper($t) {
  $dark = @(112, 52, 32); $mid = @(196, 104, 66); $hi = @(246, 170, 120)
  if ($t -lt 0.5) { $k = $t / 0.5; return @(($dark[0] + ($mid[0] - $dark[0]) * $k), ($dark[1] + ($mid[1] - $dark[1]) * $k), ($dark[2] + ($mid[2] - $dark[2]) * $k)) }
  $k = [Math]::Min(1, ($t - 0.5) / 0.3); return @(($mid[0] + ($hi[0] - $mid[0]) * $k), ($mid[1] + ($hi[1] - $mid[1]) * $k), ($mid[2] + ($hi[2] - $mid[2]) * $k))
}

# ── the pipe: rows 5..10 are what shows on an arm (6 across); shade every row so any face looks round ──
$b = New-Object System.Drawing.Bitmap 16, 16
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
  $across = ($y % 6) / 5.0
  $t = 1 - [Math]::Abs($across - 0.62) / 0.62
  $c = N (Copper $t) 4
  # verdigris here and there
  if ($rng.Next(14) -eq 0) { $c = N @(86, 160, 128) 8 }
  # a collar band every 8 along
  if ($x % 8 -eq 0) { $c = @(($c[0] * 0.72), ($c[1] * 0.72), ($c[2] * 0.72)) }
  if ($x % 8 -eq 1) { $c = @(($c[0] * 1.08), ($c[1] * 1.08), ($c[2] * 1.08)) }
  P $b $x $y $c } }
Save $b 'block\coolant_pipe.png'

# ── the joint: a copper collar (rows/cols 4.5..11.5 show) round dark water ──
$b = New-Object System.Drawing.Bitmap 16, 16
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
  $dx = $x - 7.5; $dy = $y - 7.5; $d = [Math]::Sqrt($dx * $dx + $dy * $dy)
  $c = N (Copper (1 - [Math]::Min(1, [Math]::Abs($dx + $dy) / 10))) 4
  if ($x -eq 5 -or $y -eq 5) { $c = @(($c[0] * 1.15), ($c[1] * 1.15), ($c[2] * 1.15)) }
  if ($x -eq 10 -or $y -eq 10) { $c = @(($c[0] * 0.7), ($c[1] * 0.7), ($c[2] * 0.7)) }
  P $b $x $y $c } }
# rivets at the collar's corners
foreach ($p in @(@(5, 5), @(10, 5), @(5, 10), @(10, 10))) { P $b $p[0] $p[1] @(250, 200, 150) }
Save $b 'block\coolant_pipe_end.png'

# ── the glass tube: clear, a pale rim and a couple of glints (cutout: the middle is see-through) ──
$b = New-Object System.Drawing.Bitmap 16, 16
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
  $edge = ($x -le 5 -or $x -ge 10 -or $y -le 5 -or $y -ge 10) -and (($x % 16) -in 5, 10 -or ($y % 16) -in 5, 10)
  if ($x -in 0, 15 -or $y -in 0, 15 -or $edge) { P $b $x $y @(200, 235, 245) 255 }
} }
# glints along it
foreach ($p in @(@(6, 6), @(7, 6), @(6, 7), @(2, 2), @(3, 2), @(12, 12))) { P $b $p[0] $p[1] @(240, 252, 255) 255 }
Save $b 'block\coolant_pipe_glass.png'

# ── the water in it, flowing: 8 frames of blue with lighter streaks sliding along ──
$frames = 8
$b = New-Object System.Drawing.Bitmap 16, (16 * $frames)
for ($f = 0; $f -lt $frames; $f++) { for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
  $c = @(34, 96, 196)
  $wave = ($x + $y + $f * 2) % 8
  if ($wave -eq 0) { $c = @(90, 160, 240) } elseif ($wave -eq 1) { $c = @(60, 128, 220) }
  if ((($x * 7 + $y * 3 + $f * 2) % 23) -eq 0) { $c = @(170, 215, 255) }
  P $b $x ($y + $f * 16) $c
} } }
Save $b 'block\coolant_water.png'
[System.IO.File]::WriteAllText((Join-Path $tex 'block\coolant_water.png.mcmeta'), "{`n  `"animation`": { `"frametime`": 2 }`n}`n")

# ── the Water Pump: a dark iron casing with copper bands, an intake grate low on each side, rivets; its top a plate
#    round the outlet; its bottom a grate ──
$b = New-Object System.Drawing.Bitmap 16, 16
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
  $c = N @(64, 68, 76) 4
  if ($y -eq 5 -or $y -eq 15) { $c = N (Copper 0.6) 4 }
  if ($y -eq 6) { $c = N (Copper 0.9) 3 }
  if ($x -in 1, 14 -and $y -gt 6) { $c = N @(46, 49, 56) 3 }
  # the intake grate: dark slots with water behind
  if ($y -ge 10 -and $y -le 13 -and $x -ge 3 -and $x -le 12) { $c = if ($x % 2 -eq 0) { @(22, 24, 28) } else { N @(30, 84, 150) 6 } }
  P $b $x $y $c } }
foreach ($x in 2, 13) { P $b $x 8 @(170, 172, 178) }
Save $b 'block\water_pump_side.png'
$b = New-Object System.Drawing.Bitmap 16, 16
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
  $c = N @(72, 76, 84) 4
  if ($x -in 1, 14 -or $y -in 1, 14) { $c = N (Copper 0.6) 4 }
  P $b $x $y $c } }
foreach ($p in @(@(2, 2), @(13, 2), @(2, 13), @(13, 13))) { P $b $p[0] $p[1] @(180, 182, 188) }
Save $b 'block\water_pump_top.png'
$b = New-Object System.Drawing.Bitmap 16, 16
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { P $b $x $y $(if (($x + $y) % 3 -eq 0) { @(20, 22, 26) } else { N @(52, 56, 62) 4 }) } }
Save $b 'block\water_pump_bottom.png'

# ── the rack's back, BOTTOM half only: its side steel with the coolant port; and the port with a pipe plugged in (the
#    water lit up inside, a clamp ring) ──
foreach ($kind in @('open')) {
  $side = [System.Drawing.Bitmap]::FromFile((Join-Path $tex 'block\server_rack_side.png'))
  $b = New-Object System.Drawing.Bitmap 16, 16
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $b.SetPixel($x, $y, $side.GetPixel($x, $y)) } }
  $side.Dispose()
  # a dark recessed plate
  for ($y = 3; $y -le 12; $y++) { for ($x = 3; $x -le 12; $x++) { P $b $x $y (N @(30, 32, 38) 2) } }
  for ($x = 3; $x -le 12; $x++) { P $b $x 3 @(70, 74, 84); P $b $x 12 @(14, 15, 18) }
  for ($y = 3; $y -le 12; $y++) { P $b 3 $y @(60, 64, 74); P $b 12 $y @(14, 15, 18) }
  # the copper fitting, and inside: dark and empty, or bright flowing water
  for ($y = 4; $y -le 11; $y++) { for ($x = 4; $x -le 11; $x++) {
    $dx = $x - 7.5; $dy = $y - 7.5; $d = [Math]::Sqrt($dx * $dx + $dy * $dy)
    if ($d -le 3.9 -and $d -gt 2.2) { P $b $x $y (N (Copper (1 - [Math]::Min(1, [Math]::Abs($dx + $dy + 2) / 6))) 4) }
    elseif ($d -le 2.2) { if ($kind -eq 'piped') { P $b $x $y (N @(70, 150, 240) 8) } else { P $b $x $y (N @(16, 20, 28) 3) } }
  } }
  if ($kind -eq 'piped') { P $b 7 6 @(200, 235, 255); P $b 6 7 @(150, 210, 255) }
  # screws on the plate
  foreach ($p in @(@(4, 4), @(11, 4), @(4, 11), @(11, 11))) { P $b $p[0] $p[1] @(150, 152, 158) }
  # a blue drop under the port: water goes here
  P $b 7 13 @(60, 140, 230); P $b 8 13 @(60, 140, 230); P $b 7 14 @(40, 110, 200); P $b 8 14 @(40, 110, 200)
  Save $b $(if ($kind -eq 'piped') { 'block\server_rack_back_lower_piped.png' } else { 'block\server_rack_back_lower.png' })
}

# ── the coupling bolted over a rack's port when a pipe's plugged in (server_rack_lower_dry / _wet): a copper plate,
#    darker rim, a bolt in each corner, a dark ring where the collar goes ──
$b = New-Object System.Drawing.Bitmap 16, 16
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
  $t = 0.75 - 0.03 * ($x + $y - 16)
  $c = N (Copper $t) 4
  if ($x -in 3, 12 -or $y -in 3, 12) { $c = N (Copper 0.35) 3 }
  P $b $x $y $c
} }
foreach ($p in @(@(4, 4), @(11, 4), @(4, 11), @(11, 11))) { P $b $p[0] $p[1] @(200, 196, 188); P $b ($p[0] + 1) ($p[1] + 1) @(90, 70, 60) }
Save $b 'block\coolant_coupling.png'

# ── a hot rack's front (server_rack_glow_*_hot, ANIMATED): every light on its front red, blinking together (on, off),
#    made from its normal glow (make_server_rack.ps1 first) ──
foreach ($half in 'lower', 'upper') {
  $src = [System.Drawing.Bitmap]::FromFile((Join-Path $tex "block\server_rack_glow_$half.png"))
  $lit = New-Object 'bool[,]' 16, 16
  for ($f = 0; $f -lt [int]($src.Height / 16); $f++) { for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
    if ($src.GetPixel($x, $y + $f * 16).A -gt 40) { $lit[$x, $y] = $true }
  } } }
  $src.Dispose()
  $frames = 4
  $b = New-Object System.Drawing.Bitmap 16, (16 * $frames)
  for ($f = 0; $f -lt $frames; $f++) { for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
    if (-not $lit[$x, $y]) { continue }
    if ($f -lt 2) { P $b $x ($y + $f * 16) $(if ($f -eq 0) { @(255, 40, 30) } else { @(230, 30, 24) }) 255 }
    else { P $b $x ($y + $f * 16) @(90, 10, 10) 200 }
  } } }
  Save $b "block\server_rack_glow_${half}_hot.png"
  [System.IO.File]::WriteAllText((Join-Path $tex "block\server_rack_glow_${half}_hot.png.mcmeta"), "{`n  `"animation`": { `"frametime`": 6 }`n}`n")
}
