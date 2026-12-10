# Draws the casino (Casino.md, casino/Wheel, client/WheelRenderer, the Betting Seat's block model):
#  - textures/entity/big_wheel.png (1024x512: the wheel model's 128x64 at 8x): its FRONT round (200,200) r 192: 25
#    segments in their numbers' colours (casino/Wheel.SEGMENTS, clockwise from the top) shaded like lacquer, raised gold
#    dividers, big outlined numbers reading outward with a diamond pip under each, an inner gold ring; its BACK round
#    (592,200): dark wood planks with gold braces and bolts; at (0,416) the brass rim pieces, (192,416) the bulbs, (800,416)
#    the gold of the hub and pegs. Everything else is see-through (the model's boxes are square).
#  - textures/entity/big_wheel_frame.png (512x512: the frame's 128x128 at 4x): lacquered mahogany with grain and a sheen
#    above y=400, polished gold below
#  - textures/block/wheel_seat_*.png (32x32): tufted oxblood leather, mahogany, brass, green felt, the betting box's front
#  - textures/item/big_wheel.png: its icon (16x16)
# Run: powershell -File tools\make_casino.ps1
Add-Type -AssemblyName System.Drawing
$tex = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures'
$segments = @(20, 1, 3, 1, 5, 1, 3, 1, 10, 1, 3, 1, 5, 1, 3, 1, 5, 1, 10, 1, 3, 1, 5, 3, 1)
function Col($r, $g, $b, $a = 255) { [System.Drawing.Color]::FromArgb([int]$a, [Math]::Max(0, [Math]::Min(255, [int]$r)), [Math]::Max(0, [Math]::Min(255, [int]$g)), [Math]::Max(0, [Math]::Min(255, [int]$b))) }
function Shade($c, $f) { Col ($c.R * $f) ($c.G * $f) ($c.B * $f) $c.A }
function Brush($c) { New-Object System.Drawing.SolidBrush $c }
function Pen($c, $w) { New-Object System.Drawing.Pen $c, ([float]$w) }
function Pt($x, $y) { New-Object System.Drawing.PointF ([float]$x), ([float]$y) }
function PolarPt($cx, $cy, $r, $deg) { $a = $deg * [Math]::PI / 180; Pt ($cx + $r * [Math]::Cos($a)) ($cy + $r * [Math]::Sin($a)) }
# polished metal: a vertical gradient light -> base -> dark in a rectangle
function Metal($g, $x, $y, $w, $h, $light, $base, $dark) {
  $rect = New-Object System.Drawing.RectangleF ([float]$x), ([float]$y), ([float]$w), ([float]$h)
  $lg = New-Object System.Drawing.Drawing2D.LinearGradientBrush $rect, $light, $dark, ([float]90)
  $blend = New-Object System.Drawing.Drawing2D.ColorBlend 3
  $blend.Colors = @($light, $base, $dark); $blend.Positions = @([float]0, [float]0.45, [float]1)
  $lg.InterpolationColors = $blend
  $g.FillRectangle($lg, $rect); $lg.Dispose()
}
# faded, chipped paint (an old pub wheel): bone, moss, slate blue, plum, ochre
$colors = @{ 1 = (Col 196 184 156); 3 = (Col 78 102 62); 5 = (Col 60 76 106); 10 = (Col 96 60 84); 20 = (Col 172 128 52) }
# tarnished brass, and old iron
$gold = Col 158 124 62; $goldLight = Col 196 164 98; $goldDark = Col 84 62 30
$iron = Col 62 60 58; $ironLight = Col 104 100 94; $ironDark = Col 30 28 27
$wood = Col 52 34 22; $woodDark = Col 26 17 11

# ── the wheel ──
$b = New-Object System.Drawing.Bitmap 1024, 512
$g = [System.Drawing.Graphics]::FromImage($b)
$g.SmoothingMode = 'AntiAlias'; $g.TextRenderingHint = 'AntiAlias'; $g.PixelOffsetMode = 'HighQuality'
$g.Clear((Col 0 0 0 0))
$cx = 200.0; $cy = 200.0; $R = 192.0; $outer = 176.0; $inner = 40.0
$n = $segments.Count; $seg = 360.0 / $n
# the outer band (under the 3D rim): dark lacquer
$g.FillEllipse((Brush $woodDark), [float]($cx - $R), [float]($cy - $R), [float](2 * $R), [float](2 * $R))
# the segments, each shaded: darker toward the hub, a lighter band near the rim
for ($i = 0; $i -lt $n; $i++) {
  $start = -90.0 + $i * $seg - $seg / 2
  $c = $colors[[int]$segments[$i]]
  for ($k = 0; $k -lt 14; $k++) {
    $rr = $outer - $k * (($outer - $inner) / 14.0)
    $f = 1.08 - 0.42 * ($k / 13.0)
    if ($k -eq 0) { $f = 0.92 }
    if ($k -eq 1) { $f = 1.15 }
    $g.FillPie((Brush (Shade $c $f)), [float]($cx - $rr), [float]($cy - $rr), [float](2 * $rr), [float](2 * $rr), [float]$start, [float]$seg)
  }
}
# years of pipe smoke: dark at the edge, a dull grime all over
$vp = New-Object System.Drawing.Drawing2D.GraphicsPath
$vp.AddEllipse([float]($cx - $outer), [float]($cy - $outer), [float](2 * $outer), [float](2 * $outer))
$pg = New-Object System.Drawing.Drawing2D.PathGradientBrush $vp
$pg.CenterColor = (Col 20 12 6 30); $pg.SurroundColors = @((Col 10 6 2 120))
$pg.FocusScales = Pt 0.6 0.6
$g.FillEllipse($pg, [float]($cx - $outer), [float]($cy - $outer), [float](2 * $outer), [float](2 * $outer))
# dividers: thin strips of old iron, a nail head at each end
for ($i = 0; $i -lt $n; $i++) {
  $deg = -90.0 + $i * $seg - $seg / 2
  $p1 = PolarPt $cx $cy ($inner + 4) $deg; $p2 = PolarPt $cx $cy ($outer - 2) $deg
  $g.DrawLine((Pen $ironDark 5), $p1, $p2)
  $g.DrawLine((Pen $iron 3), $p1, $p2)
  foreach ($rn in ($inner + 12), ($outer - 10)) { $p = PolarPt $cx $cy $rn $deg; $g.FillEllipse((Brush $ironLight), [float]($p.X - 3), [float]($p.Y - 3), [float]6, [float]6); $g.FillEllipse((Brush $ironDark), [float]($p.X - 1), [float]($p.Y - 1), [float]2, [float]2) }
}
$g.DrawEllipse((Pen $ironDark 6), [float]($cx - $outer), [float]($cy - $outer), [float](2 * $outer), [float](2 * $outer))
$g.DrawEllipse((Pen $iron 2), [float]($cx - $outer), [float]($cy - $outer), [float](2 * $outer), [float](2 * $outer))
# the numbers: hand-painted, a thin dark outline, reading outward
$family = New-Object System.Drawing.FontFamily 'Georgia'
$fmt = New-Object System.Drawing.StringFormat; $fmt.Alignment = 'Center'
for ($i = 0; $i -lt $n; $i++) {
  $num = [int]$segments[$i]
  $c = $colors[$num]
  $state = $g.Save()
  $g.TranslateTransform([float]$cx, [float]$cy)
  $g.RotateTransform([float]($i * $seg))
  $em = if ($num -ge 10) { 32 } else { 38 }
  $path = New-Object System.Drawing.Drawing2D.GraphicsPath
  $path.AddString([string]$num, $family, [int][System.Drawing.FontStyle]::Bold, [float]$em, (Pt 0 (-$outer + 10)), $fmt)
  $light = ($num -eq 1 -or $num -eq 20)
  $ink = if ($light) { Col 40 26 16 } else { Col 222 210 180 }
  $op = Pen (Col 20 12 8 200) 3; $op.LineJoin = 'Round'
  $g.DrawPath($op, $path)
  $g.FillPath((Brush $ink), $path)
  # a painted dot under each
  $g.FillEllipse((Brush (Shade $ink 0.85)), [float]-4, [float](-$outer + 62), [float]8, [float]8)
  $g.Restore($state)
}
# wear: paint chipped away to the bare wood, scratches, rings from tankards set down on it
$rng = New-Object System.Random 21
$g.SetClip($vp)
for ($i = 0; $i -lt 70; $i++) {
  $a = $rng.NextDouble() * 360; $rn = $inner + $rng.NextDouble() * ($outer - $inner)
  $p = PolarPt $cx $cy $rn $a
  $w = 3 + $rng.Next(10); $h = 2 + $rng.Next(6)
  $g.FillEllipse((Brush (Col 58 38 24 (150 + $rng.Next(90)))), [float]($p.X - $w / 2), [float]($p.Y - $h / 2), [float]$w, [float]$h)
}
for ($i = 0; $i -lt 160; $i++) {
  $x = $cx - $outer + $rng.NextDouble() * 2 * $outer; $y = $cy - $outer + $rng.NextDouble() * 2 * $outer
  $len = 6 + $rng.Next(30); $ang = $rng.NextDouble() * [Math]::PI
  $c = if ($rng.Next(2) -eq 0) { Col 230 220 190 40 } else { Col 0 0 0 60 }
  $g.DrawLine((Pen $c 1), [float]$x, [float]$y, [float]($x + $len * [Math]::Cos($ang)), [float]($y + $len * [Math]::Sin($ang)))
}
foreach ($k in 1..3) { $p = PolarPt $cx $cy (90 + $rng.Next(50)) ($rng.NextDouble() * 360); $g.DrawEllipse((Pen (Col 30 18 8 70) 3), [float]($p.X - 22), [float]($p.Y - 22), [float]44, [float]44) }
for ($i = 0; $i -lt 2500; $i++) { $x = $rng.Next([int]($cx - $outer), [int]($cx + $outer)); $y = $rng.Next([int]($cy - $outer), [int]($cy + $outer)); $g.FillRectangle((Brush (Col 20 12 6 ($rng.Next(30, 80)))), $x, $y, 1, 1) }
$g.ResetClip()
# the inner ring round the hub: dark iron, riveted
$g.FillEllipse((Brush $ironDark), [float]($cx - $inner - 4), [float]($cy - $inner - 4), [float](2 * $inner + 8), [float](2 * $inner + 8))
$g.FillEllipse((Brush $iron), [float]($cx - $inner), [float]($cy - $inner), [float](2 * $inner), [float](2 * $inner))
for ($k = 0; $k -lt 12; $k++) { $p = PolarPt $cx $cy ($inner - 6) ($k * 30); $g.FillEllipse((Brush $ironLight), [float]($p.X - 3), [float]($p.Y - 3), [float]6, [float]6) }
$g.FillEllipse((Brush (Col 34 22 14)), [float]($cx - 26), [float]($cy - 26), [float]52, [float]52)
# the back: rough dark planks, iron straps and bolts
$bx = 592.0; $by = 200.0
$back = New-Object System.Drawing.Drawing2D.GraphicsPath
$back.AddEllipse([float]($bx - $R), [float]($by - $R), [float](2 * $R), [float](2 * $R))
$g.SetClip($back)
for ($x = [int]($bx - $R); $x -lt $bx + $R; $x += 24) {
  $g.FillRectangle((Brush (Shade $wood (0.7 + 0.12 * ([Math]::Floor($x / 24) % 3)))), $x, [int]($by - $R), 24, [int](2 * $R))
  $g.DrawLine((Pen (Col 0 0 0 150) 2), $x, [int]($by - $R), $x, [int]($by + $R))
}
$rng = New-Object System.Random 5
for ($i = 0; $i -lt 400; $i++) { $x = $rng.Next([int]($bx - $R), [int]($bx + $R)); $y = $rng.Next([int]($by - $R), [int]($by + $R)); $g.DrawLine((Pen (Col 0 0 0 50) 1), $x, $y, $x + $rng.Next(-1, 2), $y + $rng.Next(10, 40)) }
$g.ResetClip()
$g.DrawEllipse((Pen $ironDark 10), [float]($bx - $R + 6), [float]($by - $R + 6), [float](2 * $R - 12), [float](2 * $R - 12))
foreach ($deg in 0, 90) { $p1 = PolarPt $bx $by ($R - 10) $deg; $p2 = PolarPt $bx $by ($R - 10) ($deg + 180); $g.DrawLine((Pen $ironDark 14), $p1, $p2); $g.DrawLine((Pen $iron 8), $p1, $p2) }
for ($k = 0; $k -lt 12; $k++) { $p = PolarPt $bx $by ($R - 18) ($k * 30); $g.FillEllipse((Brush $ironLight), [float]($p.X - 4), [float]($p.Y - 4), [float]8, [float]8) }
# the rim pieces (0,416)-(96,456): dark oak banded with iron
$g.FillRectangle((Brush $woodDark), 0, 416, 96, 40)
for ($i = 0; $i -lt 40; $i++) { $g.DrawLine((Pen (Col 60 40 26) 1), 0, 416 + $i, 96, 416 + $i + $rng.Next(-1, 2)) }
$g.FillRectangle((Brush $iron), 0, 416, 96, 5)
$g.FillRectangle((Brush $ironLight), 0, 416, 96, 1)
for ($x = 0; $x -lt 96; $x += 25) { $g.FillRectangle((Brush (Col 10 6 4)), $x, 416, 2, 40) }
# the studs (192,416)-(232,436): old iron nail heads (no lights)
$g.FillRectangle((Brush $iron), 192, 416, 40, 20)
for ($x = 192; $x -lt 232; $x += 8) { $g.FillEllipse((Brush $ironLight), [float]($x + 2), [float]418, [float]4, [float]4) }
# the hub and pegs (800,416)-(1024,512): tarnished brass, dark in the creases
Metal $g 800 416 224 96 $goldLight $gold $goldDark
for ($i = 0; $i -lt 900; $i++) { $g.FillRectangle((Brush (Col 40 36 20 ($rng.Next(40, 120)))), $rng.Next(800, 1024), $rng.Next(416, 512), 1, 1) }
# see-through outside the round front and back and the pieces above
$g.CompositingMode = 'SourceCopy'
$keep = New-Object System.Drawing.Drawing2D.GraphicsPath
$keep.AddEllipse([float]($cx - $R), [float]($cy - $R), [float](2 * $R), [float](2 * $R))
$keep.AddEllipse([float]($bx - $R), [float]($by - $R), [float](2 * $R), [float](2 * $R))
$keep.AddRectangle((New-Object System.Drawing.RectangleF 0, 416, 96, 40))
$keep.AddRectangle((New-Object System.Drawing.RectangleF 192, 416, 40, 20))
$keep.AddRectangle((New-Object System.Drawing.RectangleF 800, 416, 224, 96))
$clear = New-Object System.Drawing.Region (New-Object System.Drawing.RectangleF 0, 0, 1024, 512)
$clear.Exclude($keep)
$g.FillRegion((Brush (Col 0 0 0 0)), $clear)
$g.Dispose()
$b.Save((Join-Path $tex 'entity\big_wheel.png'), [System.Drawing.Imaging.ImageFormat]::Png); $b.Dispose()

# ── the frame: old dark oak, knotted and cracked; iron fittings (below y=400) ──
$f = New-Object System.Drawing.Bitmap 512, 512
$g = [System.Drawing.Graphics]::FromImage($f)
$g.SmoothingMode = 'AntiAlias'
$g.Clear((Col 46 30 20))
$rng = New-Object System.Random 11
for ($i = 0; $i -lt 1100; $i++) {
  $x = $rng.Next(0, 512); $len = $rng.Next(20, 160); $y = $rng.Next(0, 400)
  $c = if ($rng.Next(3) -eq 0) { Col 74 50 34 70 } else { Col 12 8 4 90 }
  $g.DrawLine((Pen $c 1), $x, $y, $x + $rng.Next(-2, 3), [Math]::Min(400, $y + $len))
}
for ($i = 0; $i -lt 50; $i++) { $g.DrawEllipse((Pen (Col 14 8 4 110) 1), $rng.Next(0, 512), $rng.Next(0, 380), $rng.Next(3, 8), $rng.Next(8, 20)) }
for ($i = 0; $i -lt 25; $i++) { $x = $rng.Next(0, 512); $y = $rng.Next(0, 360); $g.DrawLine((Pen (Col 6 4 2 200) 1), $x, $y, $x + $rng.Next(-2, 3), $y + $rng.Next(10, 40)) }   # cracks
for ($i = 0; $i -lt 4000; $i++) { $g.FillRectangle((Brush (Col 10 6 4 ($rng.Next(20, 70)))), $rng.Next(0, 512), $rng.Next(0, 400), 1, 1) }
Metal $g 0 400 512 112 $ironLight $iron $ironDark
for ($i = 0; $i -lt 1500; $i++) { $g.FillRectangle((Brush (Col (90 + $rng.Next(40)) (50 + $rng.Next(20)) 30 ($rng.Next(60, 160)))), $rng.Next(0, 512), $rng.Next(400, 512), 1, 1) }   # rust
$g.Dispose()
$f.Save((Join-Path $tex 'entity\big_wheel_frame.png'), [System.Drawing.Imaging.ImageFormat]::Png); $f.Dispose()

# ── the Betting Seat (32x32 block textures): an old pub chair ──
function Save32($bmp, $name) { $bmp.Save((Join-Path $tex "block\$name.png"), [System.Drawing.Imaging.ImageFormat]::Png); $bmp.Dispose() }
# worn brown leather, buttoned, cracked and scuffed pale where it's been sat on
$s = New-Object System.Drawing.Bitmap 32, 32
$g = [System.Drawing.Graphics]::FromImage($s); $g.SmoothingMode = 'AntiAlias'
$g.Clear((Col 74 46 28))
for ($yy = -8; $yy -le 40; $yy += 16) { for ($xx = -8; $xx -le 40; $xx += 16) {
  foreach ($o in @(@(0, 0), @(8, 8))) {
    $px = $xx + $o[0]; $py = $yy + $o[1]
    $pts = [System.Drawing.PointF[]]@((Pt $px ($py - 8)), (Pt ($px + 8) $py), (Pt $px ($py + 8)), (Pt ($px - 8) $py))
    $pp = New-Object System.Drawing.Drawing2D.GraphicsPath; $pp.AddPolygon($pts)
    $pb = New-Object System.Drawing.Drawing2D.PathGradientBrush $pp
    $pb.CenterColor = (Col 104 70 44); $pb.SurroundColors = @((Col 54 32 18))
    $g.FillPath($pb, $pp); $pb.Dispose()
    $g.DrawPolygon((Pen (Col 34 20 10) 1), $pts)
  } } }
$rng = New-Object System.Random 4
for ($i = 0; $i -lt 14; $i++) { $x = $rng.Next(0, 32); $y = $rng.Next(0, 32); $g.DrawLine((Pen (Col 150 120 90 90) 1), $x, $y, $x + $rng.Next(-3, 4), $y + $rng.Next(-3, 4)) }   # scuffs
for ($i = 0; $i -lt 10; $i++) { $x = $rng.Next(0, 32); $y = $rng.Next(0, 32); $g.DrawLine((Pen (Col 24 14 8 160) 1), $x, $y, $x + $rng.Next(-2, 3), $y + $rng.Next(1, 4)) }    # cracks
for ($yy = 0; $yy -le 32; $yy += 8) { for ($xx = 0; $xx -le 32; $xx += 8) { if ((($xx + $yy) / 8) % 2 -eq 0) { $g.FillEllipse((Brush (Col 30 18 10)), [float]($xx - 1.5), [float]($yy - 1.5), [float]3, [float]3) } } }
$g.Dispose(); Save32 $s 'wheel_seat_leather'
# old dark oak, worn lighter on the edges
$s = New-Object System.Drawing.Bitmap 32, 32
$g = [System.Drawing.Graphics]::FromImage($s)
$g.Clear((Col 50 33 21))
$rng = New-Object System.Random 3
for ($i = 0; $i -lt 70; $i++) { $y = $rng.Next(0, 32); $c = if ($rng.Next(2) -eq 0) { Col 70 48 32 } else { Col 30 19 11 }; $g.DrawLine((Pen $c 1), 0, $y, 32, $y + $rng.Next(-1, 2)) }
for ($i = 0; $i -lt 3; $i++) { $x = $rng.Next(0, 28); $y = $rng.Next(0, 30); $g.DrawLine((Pen (Col 12 8 4) 1), $x, $y, $x + $rng.Next(3, 8), $y) }
for ($i = 0; $i -lt 120; $i++) { $g.FillRectangle((Brush (Col 20 12 6 ($rng.Next(40, 100)))), $rng.Next(0, 32), $rng.Next(0, 32), 1, 1) }
$g.Dispose(); Save32 $s 'wheel_seat_wood'
# old iron fittings (the "brass" texture slot), with a bit of rust
$s = New-Object System.Drawing.Bitmap 32, 32
$g = [System.Drawing.Graphics]::FromImage($s)
Metal $g 0 0 32 32 $ironLight $iron $ironDark
$rng = New-Object System.Random 8
for ($i = 0; $i -lt 80; $i++) { $s.SetPixel($rng.Next(0, 32), $rng.Next(0, 32), (Col (96 + $rng.Next(30)) (54 + $rng.Next(16)) 30)) }
$g.Dispose(); Save32 $s 'wheel_seat_brass'
# the betting box's top: worn green baize, stained, in an iron edge, a coin slot
$s = New-Object System.Drawing.Bitmap 32, 32
$g = [System.Drawing.Graphics]::FromImage($s)
$g.Clear($iron)
$g.FillRectangle((Brush (Col 38 58 40)), 2, 2, 28, 28)
$rng = New-Object System.Random 9
for ($i = 0; $i -lt 160; $i++) { $s.SetPixel($rng.Next(2, 30), $rng.Next(2, 30), (Col (30 + $rng.Next(20)) (46 + $rng.Next(20)) 32)) }
$g.FillEllipse((Brush (Col 26 30 20 120)), 18, 4, 9, 7)
$g.FillRectangle((Brush $ironDark), 9, 14, 14, 4)
$g.FillRectangle((Brush (Col 6 4 2)), 10, 15, 12, 2)
$g.Dispose(); Save32 $s 'wheel_seat_felt'
# the betting box's front: dark oak, an iron plate with a coin slot, two worn brass knobs
$s = New-Object System.Drawing.Bitmap 32, 32
$g = [System.Drawing.Graphics]::FromImage($s); $g.SmoothingMode = 'AntiAlias'
$g.Clear((Col 50 33 21))
for ($y = 0; $y -lt 32; $y += 3) { $g.DrawLine((Pen (Col 30 19 11) 1), 0, $y, 32, $y) }
Metal $g 5 5 22 12 $ironLight $iron $ironDark
$g.DrawRectangle((Pen $ironDark 1), 5, 5, 21, 11)
foreach ($p in @(@(7, 7), @(24, 7), @(7, 14), @(24, 14))) { $s.SetPixel($p[0], $p[1], $ironLight) }
$g.FillRectangle((Brush (Col 6 4 2)), 11, 10, 10, 2)
foreach ($x in 9, 21) { $g.FillEllipse((Brush $goldDark), $x - 1, 21, 5, 5); $g.FillEllipse((Brush $gold), $x, 22, 3, 3) }
$g.Dispose(); Save32 $s 'wheel_seat_box'

# ── icons ──
function Icon($name, $rows, $pal) {
  $b = New-Object System.Drawing.Bitmap 16, 16
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $ch = [string]$rows[$y][$x]; if ($pal.ContainsKey($ch)) { $c = $pal[$ch]; $b.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(255, $c[0], $c[1], $c[2])) } } }
  $b.Save((Join-Path $tex "item\$name.png"), [System.Drawing.Imaging.ImageFormat]::Png); $b.Dispose()
}
Icon 'big_wheel' @(
 '.......kk.......',
 '....wwwkkwww....',
 '...wrraggbbbw...',
 '..wraaagguubbw..',
 '.wyrraagguubbcw.',
 '.wyyrrahhuuccmw.',
 '.wyyyrhhhhccmmw.',
 '.wggggh..hppppw.',
 '.wgggghhhhppppw.',
 '.wbbbuuhhaarryw.',
 '.wbbuuugghaarrw.',
 '..wbuuuggaaarw..',
 '...wwuuggrrww...',
 '....nwwwwwwn....',
 '...nnn....nnn...',
 '..nnnnnnnnnnnn..') @{ 'w' = @(44, 22, 12); 'k' = @(242, 196, 74); 'r' = @(232, 224, 200); 'a' = @(63, 163, 77); 'g' = @(58, 106, 208); 'b' = @(154, 58, 200); 'u' = @(232, 224, 200); 'c' = @(63, 163, 77); 'm' = @(232, 176, 48); 'y' = @(58, 106, 208); 'h' = @(242, 196, 74); 'p' = @(232, 224, 200); 'n' = @(70, 38, 22) }
'saved'
