# The Lucky Shell's roulette table (Friendsville.md > The roulette table; friendsville/Roulette, client/RouletteScreen).
#  gui/roulette_wheel.png  256x256: the wheel head that turns: 37 numbered pockets in the European order (0 at the top,
#                          then clockwise), the pocket ring, a wooden cone with gold spokes, a gold turret
#  gui/roulette_bowl.png   256x256: the bowl round it that stays still: a wooden rim and the ball track (clear middle)
#  block/roulette_table_top.png (96x64), roulette_wood.png, roulette_wheel_top.png (64x64), item/roulette_table.png
# Run: powershell -ExecutionPolicy Bypass -File tools\make_roulette.ps1
Add-Type -AssemblyName System.Drawing
$res = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures'
New-Item -ItemType Directory -Force (Join-Path $res 'gui'), (Join-Path $res 'block') | Out-Null

function C($h, $a = 255) { [System.Drawing.Color]::FromArgb($a, [Convert]::ToInt32($h.Substring(0, 2), 16), [Convert]::ToInt32($h.Substring(2, 2), 16), [Convert]::ToInt32($h.Substring(4, 2), 16)) }
function Br($h, $a = 255) { New-Object System.Drawing.SolidBrush (C $h $a) }
function Pn($h, $w = 1) { New-Object System.Drawing.Pen (C $h), $w }
function Disc($g, $brush, $r) { $g.FillEllipse($brush, 128 - $r, 128 - $r, 2 * $r, 2 * $r) }

$order = @(0, 32, 15, 19, 4, 21, 2, 25, 17, 34, 6, 27, 13, 36, 11, 30, 8, 23, 10, 5, 24, 16, 33, 1, 20, 14, 31, 9, 22, 18, 29, 7, 28, 12, 35, 3, 26)
$reds = @(1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36)
$step = 360.0 / 37

# ── the wheel head ──
$bmp = New-Object System.Drawing.Bitmap 256, 256
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = 'AntiAlias'; $g.TextRenderingHint = 'AntiAliasGridFit'
Disc $g (Br '2A1608') 106
for ($i = 0; $i -lt 37; $i++) {
    $n = $order[$i]
    $col = if ($n -eq 0) { '1E8A3A' } elseif ($reds -contains $n) { 'C81E28' } else { '1A1A1E' }
    $dark = if ($n -eq 0) { '0E5A22' } elseif ($reds -contains $n) { '7A0E14' } else { '0A0A0C' }
    $start = -90 + ($i - 0.5) * $step
    # the number ring, then the pocket ring inside it (darker: the pockets are deep)
    $g.FillPie((Br $col), 128 - 105, 128 - 105, 210, 210, $start, $step)
    $g.FillPie((Br $dark), 128 - 88, 128 - 88, 176, 176, $start, $step)
}
# the cone over the middle (covers the pies' points)
Disc $g (Br '3A2010') 72
# the pocket floors: a little lighter at the back, the frets (silver) between pockets
$g.DrawEllipse((Pn 'C8CCD4' 2), 128 - 88, 128 - 88, 176, 176)
$g.DrawEllipse((Pn 'E8C860' 2), 128 - 105, 128 - 105, 210, 210)
$g.DrawEllipse((Pn 'C8CCD4' 2), 128 - 72, 128 - 72, 144, 144)
for ($i = 0; $i -lt 37; $i++) {
    $a = [Math]::PI * (-90 + ($i - 0.5) * $step) / 180
    $g.DrawLine((Pn 'D8DCE4' 2), 128 + 72 * [Math]::Cos($a), 128 + 72 * [Math]::Sin($a), 128 + 88 * [Math]::Cos($a), 128 + 88 * [Math]::Sin($a))
    $g.DrawLine((Pn 'E8C860' 1), 128 + 88 * [Math]::Cos($a), 128 + 88 * [Math]::Sin($a), 128 + 105 * [Math]::Cos($a), 128 + 105 * [Math]::Sin($a))
}
# the numbers, upright toward the rim
$font = New-Object System.Drawing.Font 'Arial', 9, ([System.Drawing.FontStyle]::Bold), ([System.Drawing.GraphicsUnit]::Pixel)
$fmt = New-Object System.Drawing.StringFormat; $fmt.Alignment = 'Center'; $fmt.LineAlignment = 'Center'
for ($i = 0; $i -lt 37; $i++) {
    $g.ResetTransform(); $g.TranslateTransform(128, 128); $g.RotateTransform($i * $step); $g.TranslateTransform(0, -96.5)
    $g.DrawString([string]$order[$i], $font, (Br 'FFFFFF'), 0, 0, $fmt)
}
$g.ResetTransform()
# the cone: wood with rings, gold spokes, a gold turret
$g.FillEllipse((Br '6A3E1C'), 128 - 70, 128 - 70, 140, 140)
$g.FillEllipse((Br '8A5228'), 128 - 58, 128 - 58, 116, 116)
$g.DrawEllipse((Pn '4A2A10' 2), 128 - 46, 128 - 46, 92, 92)
foreach ($k in 0..3) {
    $a = [Math]::PI * ($k * 90 + 45) / 180
    $g.DrawLine((Pn '9A6A10' 6), 128, 128, 128 + 62 * [Math]::Cos($a), 128 + 62 * [Math]::Sin($a))
    $g.DrawLine((Pn 'F0C850' 3), 128, 128, 128 + 62 * [Math]::Cos($a), 128 + 62 * [Math]::Sin($a))
    $g.FillEllipse((Br 'FFE890'), 128 + 62 * [Math]::Cos($a) - 4, 128 + 62 * [Math]::Sin($a) - 4, 8, 8)
}
Disc $g (Br '9A6A10') 22
Disc $g (Br 'F0C850') 19
Disc $g (Br 'C89A30') 11
Disc $g (Br 'FFE890') 5
$g.FillEllipse((Br 'FFFFFF' 160), 120, 116, 6, 5)
$g.Dispose(); $bmp.Save((Join-Path $res 'gui\roulette_wheel.png'), [System.Drawing.Imaging.ImageFormat]::Png); $bmp.Dispose()

# ── the bowl: wood rim and the ball track (the head sits inside radius 106) ──
$bmp = New-Object System.Drawing.Bitmap 256, 256
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = 'AntiAlias'
Disc $g (Br '2A1608') 128
Disc $g (Br '7A4420') 126
Disc $g (Br '9A5A2C') 121
for ($k = 0; $k -lt 24; $k++) {
    $a = [Math]::PI * $k * 15 / 180
    $g.DrawLine((Pn '8A4E24' 1), 128 + 112 * [Math]::Cos($a), 128 + 112 * [Math]::Sin($a), 128 + 125 * [Math]::Cos($a), 128 + 125 * [Math]::Sin($a))
}
# the track: dark polished wood the ball runs round, a gold lip
Disc $g (Br 'E8C860') 112
Disc $g (Br '3A2214') 110
Disc $g (Br '4A2C1A') 108
# eight little diamonds (deflectors) on the track
foreach ($k in 0..7) {
    $a = [Math]::PI * ($k * 45 + 22.5) / 180
    $x = 128 + 109 * [Math]::Cos($a); $y = 128 + 109 * [Math]::Sin($a)
    $pts = @((New-Object System.Drawing.PointF ($x + 3 * [Math]::Cos($a)), ($y + 3 * [Math]::Sin($a))),
             (New-Object System.Drawing.PointF ($x - 2 * [Math]::Sin($a)), ($y + 2 * [Math]::Cos($a))),
             (New-Object System.Drawing.PointF ($x - 3 * [Math]::Cos($a)), ($y - 3 * [Math]::Sin($a))),
             (New-Object System.Drawing.PointF ($x + 2 * [Math]::Sin($a)), ($y - 2 * [Math]::Cos($a))))
    $g.FillPolygon((Br 'E8E8F0'), [System.Drawing.PointF[]]$pts)
}
# clear the middle: the head goes there
$g.CompositingMode = 'SourceCopy'
Disc $g (New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(0, 0, 0, 0))) 105
$g.Dispose(); $bmp.Save((Join-Path $res 'gui\roulette_bowl.png'), [System.Drawing.Imaging.ImageFormat]::Png); $bmp.Dispose()

# ── the block: green felt with the number grid, a wooden side, the little wheel on top ──
function Tile($name, $draw) {
    $b = New-Object System.Drawing.Bitmap 16, 16
    $t = [System.Drawing.Graphics]::FromImage($b)
    $t.SmoothingMode = 'None'; $t.PixelOffsetMode = 'Half'
    & $draw $t
    $t.Dispose(); $b.Save((Join-Path $res "block\$name.png"), [System.Drawing.Imaging.ImageFormat]::Png); $b.Dispose()
}
Tile 'roulette_wood' {
    param($t)
    $t.FillRectangle((Br '7A4420'), 0, 0, 16, 16)
    for ($y = 0; $y -lt 16; $y += 3) { $t.FillRectangle((Br '6A3A1A'), 0, $y, 16, 1) }
    $t.FillRectangle((Br 'E8C860'), 0, 0, 16, 1)
    $t.FillRectangle((Br '4A2410'), 0, 15, 16, 1)
}
# the table's top (models/block/roulette_table.json): 3 blocks by 2 at 2 px a pixel (96x64), as a player at the front
# sees it: a gold-edged wooden rail, green felt, the wheel's well at the left, the betting layout along the rest
$b = New-Object System.Drawing.Bitmap 96, 64
$t = [System.Drawing.Graphics]::FromImage($b)
$t.SmoothingMode = 'None'; $t.PixelOffsetMode = 'Half'
$t.FillRectangle((Br '5A3010'), 0, 0, 96, 64)
$t.FillRectangle((Br '7A4420'), 1, 1, 94, 62)
$t.FillRectangle((Br 'E8C860'), 3, 3, 90, 58)
$t.FillRectangle((Br '1E6A34'), 4, 4, 88, 56)
$rnd = New-Object System.Random 7
for ($k = 0; $k -lt 140; $k++) { $t.FillRectangle((Br '247A3C'), 4 + $rnd.Next(88), 4 + $rnd.Next(56), 1, 1) }
# the wheel's well (the wheel itself is its own part of the model, sitting in it)
$t.FillEllipse((Br '14502A'), 5, 15, 30, 30)
# the layout: the zero, 12 x 3 numbers, the 2:1s, the dozens, the outside bets, cream lines between
$x0 = 38; $y0 = 18; $cw = 4; $ch = 5
$t.FillRectangle((Br 'E8D8A0'), $x0 - 1, $y0 - 1, 4 + 12 * $cw + 5 + 2, 3 * $ch + 2 * 5 + 2)
$t.FillRectangle((Br '1E8A3A'), $x0, $y0, 3, 3 * $ch - 1)
for ($c = 0; $c -lt 12; $c++) {
    for ($r = 0; $r -lt 3; $r++) {
        $n = 3 * $c + (3 - $r)
        $col = if ($reds -contains $n) { 'C81E28' } else { '1A1A1E' }
        $t.FillRectangle((Br $col), $x0 + 4 + $c * $cw, $y0 + $r * $ch, $cw - 1, $ch - 1)
        $t.FillRectangle((Br 'FFFFFF' 120), $x0 + 5 + $c * $cw, $y0 + $r * $ch + 2, 1, 1)
    }
}
for ($r = 0; $r -lt 3; $r++) { $t.FillRectangle((Br '1E6A34'), $x0 + 4 + 12 * $cw, $y0 + $r * $ch, 4, $ch - 1) }
for ($d = 0; $d -lt 3; $d++) { $t.FillRectangle((Br '1E6A34'), $x0 + 4 + $d * 4 * $cw, $y0 + 3 * $ch, 4 * $cw - 1, 4) }
for ($s = 0; $s -lt 6; $s++) {
    $sx = $x0 + 4 + $s * 2 * $cw
    $t.FillRectangle((Br '1E6A34'), $sx, $y0 + 3 * $ch + 5, 2 * $cw - 1, 4)
    if ($s -eq 2) { $t.FillRectangle((Br 'C81E28'), $sx + 2, $y0 + 3 * $ch + 6, 3, 2) }
    if ($s -eq 3) { $t.FillRectangle((Br '1A1A1E'), $sx + 2, $y0 + 3 * $ch + 6, 3, 2) }
}
# a few chips left out on the felt, and the croupier's spot
foreach ($c in @(@(44, 47, 'C81E28'), @(47, 46, '2A4AB8'), @(70, 50, '2A7A2A'), @(84, 9, 'E8E8E8'), @(60, 10, 'C81E28'))) {
    $t.FillRectangle((Br '101010'), $c[0] - 1, $c[1] - 1, 4, 4); $t.FillRectangle((Br $c[2]), $c[0], $c[1], 2, 2)
}
$t.Dispose(); $b.Save((Join-Path $res 'block\roulette_table_top.png'), [System.Drawing.Imaging.ImageFormat]::Png); $b.Dispose()

# the little wheel on the table: the screen's wheel and bowl, shrunk to 64x64 (also the item's icon, at 16x16)
$bowl = [System.Drawing.Image]::FromFile((Join-Path $res 'gui\roulette_bowl.png'))
$head = [System.Drawing.Image]::FromFile((Join-Path $res 'gui\roulette_wheel.png'))
foreach ($size in @(64, 16)) {
    $b = New-Object System.Drawing.Bitmap $size, $size
    $t = [System.Drawing.Graphics]::FromImage($b)
    $t.InterpolationMode = 'HighQualityBicubic'; $t.PixelOffsetMode = 'HighQuality'
    $t.DrawImage($bowl, 0, 0, $size, $size); $t.DrawImage($head, 0, 0, $size, $size)
    $t.Dispose()
    $name = if ($size -eq 64) { 'block\roulette_wheel_top.png' } else { 'item\roulette_table.png' }
    New-Item -ItemType Directory -Force (Split-Path (Join-Path $res $name)) | Out-Null
    $b.Save((Join-Path $res $name), [System.Drawing.Imaging.ImageFormat]::Png); $b.Dispose()
}
$bowl.Dispose(); $head.Dispose()
Write-Output 'roulette textures'
