# Draws the card game's table mats (Friendsville.md > The Card Tables): the play mat behind the card table screen
# (client/CardGameScreen), one per kind of Card Table. 960 x 540 each, into textures/gui/cards/mat_<id>.png, and a
# preview sheet of them all (%LOCALAPPDATA%\Temp\vr\mats.png).
# Every mat keeps the game's layout readable: its scenery round the edges, the middle (where the units stand) darker,
# the line across the middle (the foe's half above, yours below), and rune rings on the left where the items go.
# Art mats: a picture in tools/mat_art/<id>.png (the user's own art) is cropped to fit and gets the same overlay.
#   powershell -File tools/make_card_mats.ps1            the art mats (tools/mat_art), the ones the tables use
#   powershell -File tools/make_card_mats.ps1 drawn      also the drawn ones below (not used by any table)
#   powershell -File tools/make_card_mats.ps1 <file.png> just a preview of that picture as an art mat (not saved)
Add-Type -AssemblyName System.Drawing
$W = 960; $H = 540
$out = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures\gui\cards'
$preview = Join-Path $env:LOCALAPPDATA 'Temp\vr'
New-Item -ItemType Directory -Force $preview | Out-Null

function C([string]$hex, [int]$a = 255) { $v = [Convert]::ToInt32($hex.TrimStart('#'), 16); [Drawing.Color]::FromArgb($a, ($v -shr 16) -band 255, ($v -shr 8) -band 255, $v -band 255) }
function A($c, [int]$a) { [Drawing.Color]::FromArgb($a, $c.R, $c.G, $c.B) }
function Brush($c) { New-Object Drawing.SolidBrush $c }
function Pt([double]$x, [double]$y) { New-Object Drawing.PointF ([float]$x), ([float]$y) }
function NewCanvas() {
    $bmp = New-Object Drawing.Bitmap $W, $H, ([Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = [Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.InterpolationMode = [Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    @($bmp, $g)
}
# a vertical gradient over a band, through any number of colour stops
function VGrad($g, [double]$y0, [double]$y1, $colors) {
    $br = New-Object Drawing.Drawing2D.LinearGradientBrush (Pt 0 ($y0 - 1)), (Pt 0 ($y1 + 1)), $colors[0], $colors[-1]
    if ($colors.Count -gt 2) {
        $blend = New-Object Drawing.Drawing2D.ColorBlend $colors.Count
        $blend.Colors = $colors
        $blend.Positions = [float[]](0..($colors.Count - 1) | ForEach-Object { $_ / ($colors.Count - 1.0) })
        $br.InterpolationColors = $blend
    }
    $g.FillRectangle($br, 0, [float]$y0, $W, [float]($y1 - $y0))
    $br.Dispose()
}
# a soft round glow
function Glow($g, [double]$cx, [double]$cy, [double]$rx, [double]$ry, $color) {
    $path = New-Object Drawing.Drawing2D.GraphicsPath
    $path.AddEllipse([float]($cx - $rx), [float]($cy - $ry), [float](2 * $rx), [float](2 * $ry))
    $br = New-Object Drawing.Drawing2D.PathGradientBrush $path
    $br.CenterColor = $color
    $br.SurroundColors = [Drawing.Color[]]@((A $color 0))
    $g.FillPath($br, $path)
    $br.Dispose(); $path.Dispose()
}
function Poly($g, $color, [double[]]$xy) {
    $pts = New-Object 'System.Collections.Generic.List[Drawing.PointF]'
    for ($i = 0; $i -lt $xy.Count; $i += 2) { $pts.Add((Pt $xy[$i] $xy[$i + 1])) }
    $b = Brush $color; $g.FillPolygon($b, $pts.ToArray()); $b.Dispose()
}
function Box($g, $color, [double]$x, [double]$y, [double]$w, [double]$h) { $b = Brush $color; $g.FillRectangle($b, [float]$x, [float]$y, [float]$w, [float]$h); $b.Dispose() }
function Oval($g, $color, [double]$x, [double]$y, [double]$w, [double]$h) { $b = Brush $color; $g.FillEllipse($b, [float]$x, [float]$y, [float]$w, [float]$h); $b.Dispose() }
function Line($g, $color, [double]$w, [double]$x0, [double]$y0, [double]$x1, [double]$y1) { $p = New-Object Drawing.Pen $color, ([float]$w); $g.DrawLine($p, [float]$x0, [float]$y0, [float]$x1, [float]$y1); $p.Dispose() }

# what every mat gets on top: the middle darkened for the cards, the line across, the item rings, dark edges
function Finish($g, $accent, [int]$dim = 120) {
    # the unit rows' band, darker (fading in from the scenery)
    $dark = [Drawing.Color]::FromArgb(0, 6, 4, 12)
    VGrad $g 70 270 @($dark, ([Drawing.Color]::FromArgb($dim, 6, 4, 12)))
    VGrad $g 270 470 @(([Drawing.Color]::FromArgb($dim, 6, 4, 12)), $dark)
    # the item rings, left, one per half
    foreach ($cy in @(144, 396)) {
        foreach ($r in @(68, 80)) { $p = New-Object Drawing.Pen (A $accent 60), 2; $g.DrawEllipse($p, [float](112 - $r), [float]($cy - $r), [float](2 * $r), [float](2 * $r)); $p.Dispose() }
        for ($k = 0; $k -lt 12; $k++) {
            $a = $k * [Math]::PI / 6
            Oval $g (A $accent 70) (112 + 74 * [Math]::Cos($a) - 2) ($cy + 74 * [Math]::Sin($a) - 2) 4 4
        }
    }
    # the line across the middle, fading at its ends, a gem in the middle
    for ($x = 0; $x -lt $W; $x += 2) {
        $f = [Math]::Max(0, 1 - [Math]::Abs($x - $W / 2) / ($W / 2.0))
        Box $g (A $accent ([int](200 * $f))) $x 269 2 2
        Box $g (A $accent ([int](60 * $f))) $x 264 2 1
        Box $g (A $accent ([int](60 * $f))) $x 275 2 1
    }
    Glow $g ($W / 2) 270 40 16 (A $accent 90)
    Poly $g $accent @(480, 258, 492, 270, 480, 282, 468, 270)
    Poly $g (A ([Drawing.Color]::White) 160) @(480, 262, 486, 270, 480, 270, 474, 270)
    # dark edges
    for ($i = 0; $i -lt 60; $i += 2) {
        $p = New-Object Drawing.Pen ([Drawing.Color]::FromArgb([int](3.2 * (60 - $i)), 0, 0, 0)), 2
        $g.DrawRectangle($p, $i, $i, $W - 1 - 2 * $i, $H - 1 - 2 * $i); $p.Dispose()
    }
}

# ── Celestial Cathedral: a gold-and-sandstone gothic cathedral with two great domes at dusk, its reflection in still
# water below, clouds and drifting light ──
function Spire($g, [double]$x, [double]$base, [double]$w, [double]$h, $lit, $shade) {
    # the tower, its two faces, a pointed cap, pinnacles at its shoulders, a lancet window
    Box $g $shade $x ($base - $h * 0.62) $w ($h * 0.62)
    Box $g $lit $x ($base - $h * 0.62) ($w * 0.55) ($h * 0.62)
    Poly $g $lit @($x, ($base - $h * 0.62), ($x + $w / 2), ($base - $h), ($x + $w / 2), ($base - $h * 0.62))
    Poly $g $shade @(($x + $w / 2), ($base - $h), ($x + $w), ($base - $h * 0.62), ($x + $w / 2), ($base - $h * 0.62))
    foreach ($px in @(($x - $w * 0.12), ($x + $w * 0.88))) {
        Box $g $lit $px ($base - $h * 0.66) ($w * 0.24) ($h * 0.1)
        Poly $g $lit @($px, ($base - $h * 0.66), ($px + $w * 0.12), ($base - $h * 0.78), ($px + $w * 0.24), ($base - $h * 0.66))
    }
    $wy = $base - $h * 0.5
    Box $g (C '#2A2030' 200) ($x + $w * 0.32) $wy ($w * 0.36) ($h * 0.22)
    Poly $g (C '#2A2030' 200) @(($x + $w * 0.32), $wy, ($x + $w / 2), ($wy - $w * 0.3), ($x + $w * 0.68), $wy)
    # the finial's glint
    Oval $g (C '#FFF0B8' 220) ($x + $w / 2 - 1.5) ($base - $h - 3) 3 3
}
function Dome($g, [double]$cx, [double]$base, [double]$r, $lit, $shade) {
    Box $g $shade ($cx - $r * 0.9) ($base - $r * 0.9) ($r * 1.8) ($r * 0.9)
    Box $g $lit ($cx - $r * 0.9) ($base - $r * 0.9) ($r * 0.9) ($r * 0.9)
    for ($k = 0; $k -lt 7; $k++) { Box $g (C '#2A2030' 170) ($cx - $r * 0.8 + $k * $r * 0.25) ($base - $r * 0.7) ($r * 0.1) ($r * 0.4) }
    $domeC = C '#5A5070'
    $p = New-Object Drawing.Drawing2D.GraphicsPath
    $p.AddPie([float]($cx - $r), [float]($base - $r * 1.9), [float](2 * $r), [float](2 * $r), 180, 180)
    $br = New-Object Drawing.Drawing2D.LinearGradientBrush (Pt ($cx - $r) 0), (Pt ($cx + $r) 0), (C '#8A80A0'), (C '#3A3050')
    $g.FillPath($br, $p); $br.Dispose(); $p.Dispose()
    # ribs on the dome, a gold band round its base, a lantern on top
    for ($k = -3; $k -le 3; $k++) { Line $g (C '#C9B48A' 120) 1.5 ($cx + $k * $r * 0.28) ($base - $r * 0.9) ($cx + $k * $r * 0.08) ($base - $r * 1.86) }
    Box $g (C '#E3C46C') ($cx - $r) ($base - $r * 0.95) ($r * 2) ($r * 0.08)
    Box $g $lit ($cx - $r * 0.12) ($base - $r * 2.15) ($r * 0.24) ($r * 0.3)
    Poly $g $lit @(($cx - $r * 0.14), ($base - $r * 2.15), $cx, ($base - $r * 2.45), ($cx + $r * 0.14), ($base - $r * 2.15))
    # an angel with spread wings on the lantern
    Oval $g (C '#F4F0FF') ($cx - 4) ($base - $r * 2.62) 8 10
    Poly $g (C '#E8E4FA' 230) @($cx, ($base - $r * 2.55), ($cx - 26), ($base - $r * 2.8), ($cx - 18), ($base - $r * 2.5))
    Poly $g (C '#E8E4FA' 230) @($cx, ($base - $r * 2.55), ($cx + 26), ($base - $r * 2.8), ($cx + 18), ($base - $r * 2.5))
}
function DrawCathedral($g, [double]$base, [double]$scale) {
    $lit = C '#E2CE9C'; $shade = C '#9A8458'
    $rnd = New-Object Random 41
    # far spires, hazy
    for ($i = 0; $i -lt 26; $i++) {
        $x = 150 + $i * 26 + $rnd.Next(-6, 6); $sh = (60 + $rnd.Next(0, 70)) * $scale
        Spire $g $x $base (14 * $scale) $sh (C '#C8B898' 150) (C '#8A7A60' 150)
    }
    # the bridge between the halves
    Box $g $shade 330 ($base - 70 * $scale) 300 (10 * $scale)
    for ($k = 0; $k -lt 14; $k++) { Box $g (C '#2A2030' 160) (338 + $k * 21) ($base - 64 * $scale) 8 (6 * $scale) }
    # the two great halls with their domes, spires crowding round them
    foreach ($hx in @(250, 710)) {
        Box $g $shade ($hx - 110) ($base - 120 * $scale) 220 (120 * $scale)
        Box $g $lit ($hx - 110) ($base - 120 * $scale) 110 (120 * $scale)
        # a rose window and tall lancets
        Oval $g (C '#3A2A40') ($hx - 22) ($base - 104 * $scale) 44 44
        Oval $g (C '#D88A3A' 150) ($hx - 14) ($base - 96 * $scale) 28 28
        for ($k = -2; $k -le 2; $k++) { Box $g (C '#2A2030' 210) ($hx + $k * 36 - 6) ($base - 52 * $scale) 12 (44 * $scale) }
        Dome $g $hx ($base - 120 * $scale) (62 * $scale) $lit $shade
        foreach ($o in @(-120, -96, -72, 60, 84, 108)) { Spire $g ($hx + $o) ($base - 6) (20 * $scale) ((150 + [Math]::Abs($o)) * $scale * 0.9) $lit $shade }
    }
    # the middle hall's crown of spires
    for ($k = 0; $k -lt 9; $k++) {
        $o = ($k - 4) * 22
        Spire $g (468 + $o) ($base - 74 * $scale) (18 * $scale) ((110 + (4 - [Math]::Abs($k - 4)) * 26) * $scale) $lit $shade
    }
}
function MatCathedral() {
    $bmp, $g = NewCanvas
    VGrad $g 0 $H @((C '#3E3A48'), (C '#8C8070'), (C '#C9B08A'), (C '#5A6A70'), (C '#1A2A30'))
    # clouds
    $rnd = New-Object Random 7
    for ($i = 0; $i -lt 40; $i++) { Glow $g ($rnd.Next(0, $W)) ($rnd.Next(0, 160)) ($rnd.Next(60, 160)) ($rnd.Next(20, 50)) ([Drawing.Color]::FromArgb(70, 210, 200, 190)) }
    Glow $g 480 170 380 120 (C '#FFE6A8' 90)
    # the cathedral against the sky, standing on its hill
    $cath = New-Object Drawing.Bitmap $W, 300, ([Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $cg = [Drawing.Graphics]::FromImage($cath); $cg.SmoothingMode = [Drawing.Drawing2D.SmoothingMode]::AntiAlias
    DrawCathedral $cg 296 1.0
    # the hill, the cave arch, trees
    Poly $cg (C '#3A4A2A') @(60, 300, 180, 250, 780, 250, 900, 300)
    for ($k = 0; $k -lt 40; $k++) { Oval $cg (C '#2E4A26') (120 + $k * 18 + $rnd.Next(-6, 6)) (238 + $rnd.Next(0, 22)) 34 24 }
    Oval $cg (C '#16120E') 410 262 140 70
    $cg.Dispose()
    $g.DrawImage($cath, 0, -32)
    # the lake filling your half, the cathedral mirrored in it, faded and rippled
    VGrad $g 268 $H @((C '#8AB8B0'), (C '#3A6A70'), (C '#16343C'))
    $ref = $cath.Clone(); $ref.RotateFlip([Drawing.RotateFlipType]::RotateNoneFlipY)
    $ia = New-Object Drawing.Imaging.ImageAttributes
    $cm = New-Object Drawing.Imaging.ColorMatrix; $cm.Matrix33 = 0.38; $cm.Matrix00 = 0.8; $cm.Matrix11 = 0.9; $cm.Matrix22 = 0.95
    $ia.SetColorMatrix($cm)
    for ($y = 0; $y -lt 270; $y += 3) {
        $off = [Math]::Sin($y * 0.35) * (1 + $y / 60.0)
        $g.DrawImage($ref, (New-Object Drawing.Rectangle ([int]$off), (268 + $y), $W, 3), 0, ([int]($y / 0.9)), $W, 3, [Drawing.GraphicsUnit]::Pixel, $ia)
    }
    $ref.Dispose()
    for ($i = 0; $i -lt 120; $i++) { $x = $rnd.Next(40, 920); $y = $rnd.Next(276, 530); Line $g (C '#E8FFF8' ($rnd.Next(30, 90))) 1 $x $y ($x + $rnd.Next(10, 50)) $y }
    $cath.Dispose()
    # drifting motes of light
    for ($i = 0; $i -lt 90; $i++) { Oval $g (C '#FFF4C8' ($rnd.Next(40, 160))) ($rnd.Next(0, $W)) ($rnd.Next(0, $H)) 2 2 }
    Finish $g (C '#E8C46A') 110
    $g.Dispose(); $bmp
}

# ── Nether Fortress: blood-red dark, nether brick arches above, a lava lake glowing below, basalt pillars, embers ──
function MatNether() {
    $bmp, $g = NewCanvas
    VGrad $g 0 $H @((C '#1A0606'), (C '#3A0C0C'), (C '#200808'), (C '#5A1A06'), (C '#E8641A'))
    $rnd = New-Object Random 13
    # the fortress: a long bridge of nether brick on arches, towers on it
    $brick = C '#3A1418'; $brickLit = C '#5A2026'
    Box $g $brick 0 60 $W 34
    for ($x = 0; $x -lt $W; $x += 120) {
        Box $g $brick ($x + 8) 94 24 120
        Box $g $brickLit ($x + 8) 94 8 120
        $p = New-Object Drawing.Drawing2D.GraphicsPath; $p.AddPie([float]($x + 32), 80, 56, 70, 0, 180)
        $b = Brush (C '#120404'); $g.FillPath($b, $p); $b.Dispose(); $p.Dispose()
    }
    for ($x = 0; $x -lt $W; $x += 12) { for ($y = 60; $y -lt 94; $y += 6) { Line $g (C '#200A0C') 1 $x $y ($x + 12) $y } ; Line $g (C '#200A0C') 1 ($x + (($x / 12) % 2) * 6) 60 ($x + (($x / 12) % 2) * 6) 94 }
    foreach ($tx in @(140, 470, 800)) {
        Box $g $brick ($tx - 30) 0 60 64; Box $g $brickLit ($tx - 30) 0 18 64
        for ($k = 0; $k -lt 4; $k++) { Box $g $brick ($tx - 30 + $k * 18) 0 10 8 }
        Box $g (C '#FF8A2A' 200) ($tx - 6) 24 12 18
        Glow $g $tx 33 40 30 (C '#FF7A1A' 90)
    }
    # basalt pillars at the sides
    foreach ($bx in @(10, 60, 870, 920)) {
        $ph = 260 + $rnd.Next(0, 120)
        Box $g (C '#2A2A30') $bx ($H - $ph) 34 $ph; Box $g (C '#40404A') $bx ($H - $ph) 10 $ph
        for ($y = $H - $ph; $y -lt $H; $y += 22) { Line $g (C '#18181C') 1 $bx $y ($bx + 34) $y }
    }
    # the lava lake: bright, swirled, with crust
    VGrad $g 440 $H @((C '#FF5A10' 0), (C '#FF7A1A' 220), (C '#FFC040'))
    for ($i = 0; $i -lt 50; $i++) { Oval $g (C '#3A1006' 170) ($rnd.Next(80, 880)) ($rnd.Next(470, 540)) ($rnd.Next(20, 70)) ($rnd.Next(4, 10)) }
    for ($i = 0; $i -lt 40; $i++) { Oval $g (C '#FFE080' 150) ($rnd.Next(80, 880)) ($rnd.Next(480, 540)) ($rnd.Next(10, 30)) 3 }
    Glow $g 480 520 520 120 (C '#FF6A10' 110)
    # embers rising
    for ($i = 0; $i -lt 160; $i++) { $s = $rnd.Next(1, 4); Oval $g (C '#FFB040' ($rnd.Next(60, 220))) ($rnd.Next(0, $W)) ($rnd.Next(100, $H)) $s $s }
    Finish $g (C '#FF8A3A') 130
    $g.Dispose(); $bmp
}

# ── The End: the void, stars, floating end stone islands, obsidian pillars with crystals and beams, the dragon's shadow ──
function MatEnd() {
    $bmp, $g = NewCanvas
    VGrad $g 0 $H @((C '#06040E'), (C '#140A26'), (C '#0A0614'), (C '#1E0E30'), (C '#06040C'))
    $rnd = New-Object Random 21
    for ($i = 0; $i -lt 400; $i++) { $s = if ($rnd.Next(0, 10) -eq 0) { 2 } else { 1 }; Box $g (C '#F0E8FF' ($rnd.Next(30, 200))) ($rnd.Next(0, $W)) ($rnd.Next(0, $H)) $s $s }
    Glow $g 700 120 300 140 (C '#6A2A9A' 70)
    Glow $g 200 420 300 140 (C '#3A1A6A' 70)
    # floating islands: end stone tops, hanging rock below
    foreach ($is in @(@(130, 120, 150), @(820, 90, 120), @(860, 430, 170), @(90, 470, 110))) {
        $x = $is[0]; $y = $is[1]; $iw = $is[2]
        Poly $g (C '#5A5638') @(($x - $iw / 2), $y, ($x + $iw / 2), $y, ($x + $iw * 0.2), ($y + $iw * 0.5), $x, ($y + $iw * 0.7), ($x - $iw * 0.25), ($y + $iw * 0.45))
        Oval $g (C '#E8E4A8') ($x - $iw / 2) ($y - 8) $iw 16
        Oval $g (C '#C8C488') ($x - $iw / 2 + 8) ($y - 4) ($iw - 16) 8
        # chorus plants on them
        for ($k = 0; $k -lt 3; $k++) {
            $cx = $x - $iw / 3 + $k * $iw / 3; $ch = 18 + $rnd.Next(0, 26)
            Box $g (C '#8A5A9A') ($cx - 2) ($y - $ch) 4 $ch; Box $g (C '#8A5A9A') ($cx - 8) ($y - $ch * 0.6) 16 4
            Oval $g (C '#E8C8F0') ($cx - 4) ($y - $ch - 6) 8 8
        }
    }
    # obsidian pillars with end crystals, their beams to the middle
    foreach ($px in @(300, 660)) {
        Box $g (C '#140C1E') ($px - 16) 0 32 110; Box $g (C '#2A1A3A') ($px - 16) 0 8 110
        Glow $g $px 120 40 40 (C '#FF60F0' 120)
        Box $g (C '#F0B0FF' 200) ($px - 7) 113 14 14
        Line $g (C '#E080FF' 80) 3 $px 120 480 270
        Line $g (C '#FFFFFF' 60) 1 $px 120 480 270
    }
    # the dragon's shadow across the void
    $d = C '#000000' 110
    Poly $g $d @(520, 40, 600, 30, 660, 10, 640, 40, 700, 50, 640, 56, 600, 70, 560, 60)
    Poly $g $d @(580, 44, 520, 0, 610, 38)
    # purpur along the bottom edge
    for ($x = 0; $x -lt $W; $x += 32) { Box $g (C '#7A4A8A' 120) $x 516 30 24; Box $g (C '#9A6AAA' 120) $x 516 30 4 }
    Finish $g (C '#C890FF') 100
    $g.Dispose(); $bmp
}

# ── Coral Reef: sunlit turquoise water, god rays from the surface, coral and kelp below, fish, bubbles ──
function MatReef() {
    $bmp, $g = NewCanvas
    VGrad $g 0 $H @((C '#6AD8E8'), (C '#1E8AB0'), (C '#0E4A78'), (C '#0A2E58'), (C '#1A3A50'))
    $rnd = New-Object Random 33
    # the surface: rippled light
    for ($i = 0; $i -lt 80; $i++) { Oval $g (C '#E8FFFF' ($rnd.Next(40, 120))) ($rnd.Next(0, $W)) ($rnd.Next(0, 40)) ($rnd.Next(20, 80)) 3 }
    # god rays
    for ($i = 0; $i -lt 9; $i++) { $x = 60 + $i * 110 + $rnd.Next(-20, 20); Poly $g (C '#C8FFFF' 26) @($x, 0, ($x + 40), 0, ($x + 160), $H, ($x + 60), $H) }
    # sand and coral along the bottom
    VGrad $g 470 $H @((C '#C8B078' 0), (C '#C8B078'))
    $corals = @('#FF6A8A', '#FFA040', '#C060E0', '#FF4A6A', '#40D0B0', '#FFD040')
    for ($i = 0; $i -lt 26; $i++) {
        $x = $rnd.Next(0, $W); $col = C $corals[$rnd.Next(0, $corals.Count)]
        $kind = $rnd.Next(0, 3)
        if ($kind -eq 0) { # branching
            for ($k = 0; $k -lt 5; $k++) { $a = -[Math]::PI / 2 + ($k - 2) * 0.35; $l = 30 + $rnd.Next(0, 40); Line $g $col 6 $x 540 ($x + [Math]::Cos($a) * $l) (540 + [Math]::Sin($a) * $l); Oval $g $col ($x + [Math]::Cos($a) * $l - 5) (540 + [Math]::Sin($a) * $l - 5) 10 10 }
        } elseif ($kind -eq 1) { # fan
            $p = New-Object Drawing.Drawing2D.GraphicsPath; $p.AddPie([float]($x - 40), 490, 80, 100, 180, 180); $b = Brush (A $col 210); $g.FillPath($b, $p); $b.Dispose(); $p.Dispose()
        } else { # brain
            Oval $g $col ($x - 24) 516 48 30; for ($k = 0; $k -lt 4; $k++) { Line $g (C '#000000' 60) 1 ($x - 18) (522 + $k * 5) ($x + 18) (522 + $k * 5) }
        }
    }
    # kelp up the sides
    foreach ($kx in @(30, 70, 890, 930)) {
        for ($y = 540; $y -gt 260 + $rnd.Next(0, 80); $y -= 14) { $sw = [Math]::Sin($y * 0.05 + $kx) * 8; Oval $g (C '#2A8A3A' 220) ($kx + $sw - 6) ($y - 14) 12 18; Oval $g (C '#3AAA4A' 200) ($kx + $sw) ($y - 10) 14 6 }
    }
    # fish
    foreach ($f in @(@(200, 90, '#FFB020'), @(240, 110, '#FFB020'), @(760, 70, '#40C0FF'), @(700, 500, '#FF7040'), @(320, 470, '#F0F040'))) {
        $x = $f[0]; $y = $f[1]; $col = C $f[2]
        Oval $g $col ($x - 12) ($y - 6) 24 12; Poly $g $col @(($x + 10), $y, ($x + 20), ($y - 7), ($x + 20), ($y + 7)); Oval $g (C '#000000') ($x - 8) ($y - 3) 3 3
    }
    for ($i = 0; $i -lt 70; $i++) { $s = $rnd.Next(3, 9); $p = New-Object Drawing.Pen (C '#E8FFFF' 120), 1; $g.DrawEllipse($p, $rnd.Next(0, $W), $rnd.Next(60, 520), $s, $s); $p.Dispose() }
    Finish $g (C '#7AF0E0') 110
    $g.Dispose(); $bmp
}

# ── The Deep Dark: an ancient city in the dark: deepslate, glowing sculk veins, soul fire, the Warden's portal frame ──
function MatDeepDark() {
    $bmp, $g = NewCanvas
    VGrad $g 0 $H @((C '#040A0E'), (C '#0A1A22'), (C '#06121A'), (C '#0A1E28'), (C '#02060A'))
    $rnd = New-Object Random 51
    # the portal frame (top middle): reinforced deepslate, its dark heart
    Box $g (C '#1A2228') 340 0 280 90
    Box $g (C '#2A343C') 340 0 280 10
    Box $g (C '#05080A') 380 10 200 80
    Glow $g 480 60 120 40 (C '#1AC8D8' 60)
    for ($k = 0; $k -lt 8; $k++) { Box $g (C '#2A343C') (346 + $k * 34) 76 26 14 }
    # deepslate columns and walls, dark
    foreach ($cx in @(60, 200, 760, 900)) {
        Box $g (C '#141C22') ($cx - 22) 0 44 $H; Box $g (C '#1E282E') ($cx - 22) 0 10 $H
        for ($y = 0; $y -lt $H; $y += 30) { Line $g (C '#0A1014') 1 ($cx - 22) $y ($cx + 22) $y }
    }
    # sculk veins glowing over the floor and walls
    for ($v = 0; $v -lt 26; $v++) {
        $x = $rnd.Next(0, $W); $y = $rnd.Next(380, $H)
        for ($k = 0; $k -lt 12; $k++) {
            $nx = $x + $rnd.Next(-30, 30); $ny = $y + $rnd.Next(-20, 10)
            Line $g (C '#1AE0F0' 110) 2 $x $y $nx $ny
            $x = $nx; $y = $ny
        }
    }
    VGrad $g 470 $H @((C '#0A3A44' 0), (C '#0A3A44' 160))
    # sculk sensors and shriekers, glowing
    foreach ($sx in @(160, 300, 640, 820)) {
        Box $g (C '#0E2A30') ($sx - 14) 506 28 20
        Glow $g $sx 500 26 18 (C '#30F0FF' 120)
        Line $g (C '#5AF8FF' 200) 2 ($sx - 6) 506 ($sx - 8) 490; Line $g (C '#5AF8FF' 200) 2 ($sx + 6) 506 ($sx + 8) 490
    }
    # soul fire lanterns on chains
    foreach ($lx in @(140, 820)) {
        Line $g (C '#3A4450') 2 $lx 0 $lx 80
        Box $g (C '#2A3440') ($lx - 10) 80 20 24
        Glow $g $lx 92 40 30 (C '#50E8FF' 110)
        Box $g (C '#A0F8FF') ($lx - 5) 86 10 12
    }
    # spores drifting
    for ($i = 0; $i -lt 120; $i++) { Box $g (C '#6AF0FF' ($rnd.Next(30, 140))) ($rnd.Next(0, $W)) ($rnd.Next(0, $H)) 2 2 }
    Finish $g (C '#3AE0F0') 90
    $g.Dispose(); $bmp
}

# ── an art mat: a picture (the user's own art) cropped to fill, with the same overlay ──
function MatArt([string]$file, $accent, [double]$focus = 0.5) {
    $bmp, $g = NewCanvas
    $src = [Drawing.Bitmap]::FromFile($file)
    $s = [Math]::Max($W / $src.Width, $H / $src.Height)
    $sw = $src.Width * $s; $sh = $src.Height * $s
    if ($src.Width / $src.Height -ge 1.4) {
        # wide enough: cropped to fill
        $g.DrawImage($src, [float](($W - $sw) / 2), [float](($H - $sh) * $focus), [float]$sw, [float]$sh)
    } else {
        # too tall to crop: a blurred, darkened copy fills the screen, the whole picture in the middle over it
        $tiny = New-Object Drawing.Bitmap 48, 27
        $tg = [Drawing.Graphics]::FromImage($tiny); $tg.InterpolationMode = [Drawing.Drawing2D.InterpolationMode]::HighQualityBilinear
        $tg.DrawImage($src, [float]((48 - $sw / 20) / 2), [float]((27 - $sh / 20) * $focus), [float]($sw / 20), [float]($sh / 20)); $tg.Dispose()
        $g.DrawImage($tiny, -20, -12, $W + 40, $H + 24); $tiny.Dispose()
        Box $g ([Drawing.Color]::FromArgb(110, 0, 0, 0)) 0 0 $W $H
        $fs = $H / $src.Height; $fw = $src.Width * $fs
        $fx = ($W - $fw) / 2
        # a soft shadow, then the picture
        for ($k = 1; $k -le 6; $k++) { Box $g ([Drawing.Color]::FromArgb(22, 0, 0, 0)) ($fx - 3 * $k) 0 ($fw + 6 * $k) $H }
        $g.DrawImage($src, [float]$fx, 0, [float]$fw, [float]$H)
    }
    $src.Dispose()
    Finish $g $accent 140
    $g.Dispose(); $bmp
}

# a themed table's top (textures/block/card_table_<id>_top.png, 64 x 64): its picture, a square from the middle, in a
# frame of its accent colour
function TableTop([string]$file, $accent, [string]$id) {
    $src = [Drawing.Bitmap]::FromFile($file)
    $side = [Math]::Min($src.Width, $src.Height)
    $top = New-Object Drawing.Bitmap 64, 64
    $tg = [Drawing.Graphics]::FromImage($top); $tg.InterpolationMode = [Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $tg.DrawImage($src, (New-Object Drawing.Rectangle 3, 3, 58, 58), [int](($src.Width - $side) / 2), [int](($src.Height - $side) / 2), $side, $side, [Drawing.GraphicsUnit]::Pixel)
    $dark = [Drawing.Color]::FromArgb(255, [int]($accent.R * 0.35), [int]($accent.G * 0.35), [int]($accent.B * 0.35))
    $p = New-Object Drawing.Pen $dark, 3; $tg.DrawRectangle($p, 1, 1, 61, 61); $p.Dispose()
    $p = New-Object Drawing.Pen $accent, 1; $tg.DrawRectangle($p, 2, 2, 59, 59); $p.Dispose()
    foreach ($c in @(@(1, 1), @(59, 1), @(1, 59), @(59, 59))) { $b = Brush $accent; $tg.FillRectangle($b, $c[0], $c[1], 4, 4); $b.Dispose() }
    $tg.Dispose(); $src.Dispose()
    $top.Save((Join-Path $PSScriptRoot "..\src\main\resources\assets\capitalism\textures\block\card_table_$($id)_top.png"), [Drawing.Imaging.ImageFormat]::Png)
    $top.Dispose()
}

if ($args.Count -gt 0 -and $args[0] -ne 'drawn') {
    $m = MatArt $args[0] (C '#E8C46A')
    $m.Save((Join-Path $preview 'mat_art_preview.png'), [Drawing.Imaging.ImageFormat]::Png); $m.Dispose()
    exit
}

$mats = [ordered]@{
    cathedral = { MatCathedral }
    nether = { MatNether }
    end = { MatEnd }
    reef = { MatReef }
    deep_dark = { MatDeepDark }
}
# the user's own art mats (tools/mat_art/<id>.png)
$artDir = Join-Path $PSScriptRoot 'mat_art'
$arts = if (Test-Path $artDir) { Get-ChildItem $artDir -Filter *.png } else { @() }

# where each art mat's crop sits, top (0) to bottom (1), to keep its subject in view; its accent colour
$focus = @{ cathedral = 0.4; turtle = 0.5; grotto = 0.35; moss_monster = 0.4; cottage = 0.45; adventure = 0.35; bumblebee = 0.5 }
$accents = @{ cathedral = '#E8C46A'; turtle = '#7AF0E0'; grotto = '#9AE07A'; moss_monster = '#5AF0D0'; cottage = '#FFB04A'; adventure = '#6AD8FF'; bumblebee = '#FFD040' }
$all = @()
if ($args -contains 'drawn') { foreach ($k in $mats.Keys) { $m = & $mats[$k]; $m.Save((Join-Path $out "mat_$k.png"), [Drawing.Imaging.ImageFormat]::Png); $all += , @($k, $m) } }
foreach ($a in $arts) { $f = if ($focus.ContainsKey($a.BaseName)) { $focus[$a.BaseName] } else { 0.5 }; $ac = if ($accents.ContainsKey($a.BaseName)) { $accents[$a.BaseName] } else { '#E8C46A' }; $m = MatArt $a.FullName (C $ac) $f; TableTop $a.FullName (C $ac) $a.BaseName; $m.Save((Join-Path $out "mat_$($a.BaseName).png"), [Drawing.Imaging.ImageFormat]::Png); $all += , @($a.BaseName, $m) }
# the preview sheet: two across, half size, named
$cols = 2; $rows = [Math]::Ceiling($all.Count / $cols)
$sheet = New-Object Drawing.Bitmap ($cols * 490), ($rows * 300)
$sg = [Drawing.Graphics]::FromImage($sheet); $sg.Clear((C '#101014')); $sg.InterpolationMode = [Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
$font = New-Object Drawing.Font 'Segoe UI', 12, ([Drawing.FontStyle]::Bold)
for ($i = 0; $i -lt $all.Count; $i++) {
    $x = ($i % $cols) * 490 + 5; $y = [Math]::Floor($i / $cols) * 300 + 24
    $sg.DrawImage($all[$i][1], $x, $y, 480, 270)
    $sg.DrawString($all[$i][0], $font, (Brush (C '#F4D58A')), $x, $y - 21)
    $all[$i][1].Dispose()
}
$sheet.Save((Join-Path $preview 'mats.png'), [Drawing.Imaging.ImageFormat]::Png)
$sg.Dispose(); $sheet.Dispose()
'saved'
