# The Lucky Shell slot machine's reel symbols (client/SlotScreen; Friendsville.md > The Lucky Shell): one 32x32 tile
# each, side by side in SlotMachine.SYMBOLS' order: Shell, Pineapple, Coconut, Fish, Tiki, Jackpot (a red lucky 7).
# Hard-edged (no smoothing), a dark outline round each, so they read like slot-machine art at any GUI scale.
# Run: powershell -ExecutionPolicy Bypass -File tools\make_slot_symbols.ps1
Add-Type -AssemblyName System.Drawing
$out = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures\gui\slot_symbols.png'
New-Item -ItemType Directory -Force (Split-Path $out) | Out-Null

function C($h) { [System.Drawing.Color]::FromArgb([Convert]::ToInt32('FF' + $h, 16)) }
function Br($h) { New-Object System.Drawing.SolidBrush (C $h) }
function Pn($h, $w = 1) { New-Object System.Drawing.Pen (C $h), $w }
function Pts($ox, $list) { $a = @(); for ($i = 0; $i -lt $list.Count; $i += 2) { $a += New-Object System.Drawing.Point ($ox + $list[$i]), $list[$i + 1] }; , $a }

$bmp = New-Object System.Drawing.Bitmap 192, 32
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = 'None'; $g.PixelOffsetMode = 'Half'; $g.InterpolationMode = 'NearestNeighbor'
$ink = '3A1A10'

# ── 0 Shell: a pink scallop fanning up, its ridges, a little hinge ──
$o = 0
# a fan from a hinge low in the middle: a scalloped rim (little bumps), ribs out from the hinge, two hinge ears
$hx = 16; $hy = 26
$g.FillPie((Br '8A3A3A'), $o + 1, 3, 30, 46, 200, 140)
foreach ($a in @(206, 222, 238, 254, 270, 286, 302, 318, 334)) {
    $r = [Math]::PI * $a / 180
    $g.FillEllipse((Br '8A3A3A'), $o + $hx + [Math]::Round(15 * [Math]::Cos($r)) - 3, $hy + [Math]::Round(23 * [Math]::Sin($r)) - 3, 6, 6)
}
$g.FillPie((Br 'F7B3A1'), $o + 2, 4, 28, 44, 200, 140)
foreach ($a in @(206, 222, 238, 254, 270, 286, 302, 318, 334)) {
    $r = [Math]::PI * $a / 180
    $g.FillEllipse((Br 'F7B3A1'), $o + $hx + [Math]::Round(15 * [Math]::Cos($r)) - 2, $hy + [Math]::Round(23 * [Math]::Sin($r)) - 2, 4, 4)
}
foreach ($a in @(214, 230, 246, 262, 278, 294, 310, 326)) {
    $r = [Math]::PI * $a / 180
    $g.DrawLine((Pn 'D9776A'), $o + $hx, $hy, $o + $hx + [Math]::Round(14 * [Math]::Cos($r)), $hy + [Math]::Round(21 * [Math]::Sin($r)))
}
$g.FillPolygon((Br 'F0A090'), (Pts $o @(10,25, 22,25, 20,30, 12,30)))
$g.DrawPolygon((Pn '8A3A3A'), (Pts $o @(10,25, 22,25, 20,30, 12,30)))
$g.FillRectangle((Br 'FFFFFF'), $o + 10, 8, 2, 2); $g.FillRectangle((Br 'FFE8E0'), $o + 8, 11, 1, 2)

# ── 1 Pineapple: a golden body with a criss-cross, a green crown ──
$o = 32
$g.FillPolygon((Br '2E7A2A'), (Pts $o @(16,1, 19,8, 24,3, 21,11, 11,11, 8,3, 13,8)))
$g.FillPolygon((Br '5AB848'), (Pts $o @(16,3, 18,9, 14,9)))
$g.DrawPolygon((Pn '1A4A18'), (Pts $o @(16,1, 19,8, 24,3, 21,11, 11,11, 8,3, 13,8)))
$g.FillEllipse((Br '8A5A10'), $o + 7, 10, 18, 21)
$g.FillEllipse((Br 'F5C93A'), $o + 8, 11, 16, 19)
$clip = New-Object System.Drawing.Drawing2D.GraphicsPath; $clip.AddEllipse($o + 8, 11, 16, 19); $g.SetClip($clip)
for ($k = -12; $k -le 24; $k += 5) {
    $g.DrawLine((Pn 'C88A1A'), $o + 8 + $k, 11, $o + 8 + $k + 16, 30)
    $g.DrawLine((Pn 'C88A1A'), $o + 24 - $k, 11, $o + 24 - $k - 16, 30)
}
$g.ResetClip()
$g.FillEllipse((Br '8A5A10'), $o + 7, 10, 18, 3); $g.FillEllipse((Br 'F5C93A'), $o + 8, 11, 16, 2)
$g.DrawEllipse((Pn '6A4008'), $o + 7, 10, 18, 21)
$g.FillRectangle((Br 'FFF2A0'), $o + 11, 15, 2, 4)

# ── 2 Coconut: a hairy brown nut, its three eyes, a frond ──
$o = 64
$g.FillEllipse((Br '2A160A'), $o + 3, 6, 26, 24)
$g.FillEllipse((Br '6B4426'), $o + 4, 7, 24, 22)
$g.FillEllipse((Br '8A5A34'), $o + 6, 9, 12, 10)
foreach ($p in @(@(9,20), @(22,13), @(13,25), @(24,22), @(7,14), @(18,9), @(20,27))) { $g.DrawLine((Pn 'B08050'), $o + $p[0], $p[1], $o + $p[0] + 2, $p[1] + 1) }
foreach ($p in @(@(13,13), @(18,13), @(15.5,17))) { $g.FillEllipse((Br '2A160A'), $o + $p[0] - 1, $p[1] - 1, 3, 3) }
$g.FillPolygon((Br '3C9A3A'), (Pts $o @(20,7, 29,1, 31,4, 23,8)))
$g.DrawPolygon((Pn '1A4A18'), (Pts $o @(20,7, 29,1, 31,4, 23,8)))
$g.FillRectangle((Br 'C89A6A'), $o + 8, 10, 3, 2)

# ── 3 Fish: an orange tropical fish with white bands, a tail and a big eye ──
$o = 96
$g.FillPolygon((Br '8A3A08'), (Pts $o @(3,9, 10,16, 3,23)))
$g.FillPolygon((Br 'FF6A1A'), (Pts $o @(4,11, 9,16, 4,21)))
$g.FillEllipse((Br '8A3A08'), $o + 7, 7, 23, 18)
$g.FillEllipse((Br 'FF8A2A'), $o + 8, 8, 21, 16)
$g.FillRectangle((Br 'FFFFFF'), $o + 13, 9, 3, 14)
$g.FillRectangle((Br 'FFFFFF'), $o + 20, 8, 3, 16)
$g.DrawLine((Pn '2A1A40'), $o + 13, 9, $o + 13, 22); $g.DrawLine((Pn '2A1A40'), $o + 23, 8, $o + 23, 23)
$g.FillPolygon((Br 'FFB040'), (Pts $o @(14,8, 20,3, 24,8)))
$g.FillEllipse((Br 'FFFFFF'), $o + 24, 11, 5, 5); $g.FillRectangle((Br '101010'), $o + 26, 12, 2, 2)
$g.DrawLine((Pn '8A3A08'), $o + 27, 19, $o + 29, 18)

# ── 4 Tiki: a carved wooden mask, a leaf crown, white eyes, a toothy grin ──
$o = 128
foreach ($l in @(@(9,1,12,8), @(14,0,16,7), @(19,1,20,8), @(5,3,10,9), @(23,3,22,9))) {
    $g.FillPolygon((Br '3C9A3A'), (Pts $o @($l[0],$l[1], ($l[0] + 3),$l[1], $l[2],$l[3], ($l[2] - 2),$l[3])))
}
$g.FillRectangle((Br '3A1E0C'), $o + 6, 7, 20, 24)
$g.FillRectangle((Br '9A6234'), $o + 7, 8, 18, 22)
$g.FillRectangle((Br 'B07A44'), $o + 8, 9, 3, 20)
$g.FillRectangle((Br '5A3418'), $o + 8, 11, 7, 2); $g.FillRectangle((Br '5A3418'), $o + 17, 11, 7, 2)
$g.FillRectangle((Br 'FFFFFF'), $o + 9, 13, 5, 4); $g.FillRectangle((Br 'FFFFFF'), $o + 18, 13, 5, 4)
$g.FillRectangle((Br '101010'), $o + 11, 14, 2, 2); $g.FillRectangle((Br '101010'), $o + 19, 14, 2, 2)
$g.FillRectangle((Br '5A3418'), $o + 15, 15, 2, 6)
$g.FillRectangle((Br '2A0E04'), $o + 9, 22, 14, 6)
for ($x = 10; $x -le 21; $x += 3) { $g.FillRectangle((Br 'FFF4D8'), $o + $x, 22, 2, 2); $g.FillRectangle((Br 'FFF4D8'), $o + $x + 1, 26, 2, 2) }
$g.FillRectangle((Br 'E8503A'), $o + 6, 18, 2, 2); $g.FillRectangle((Br 'E8503A'), $o + 24, 18, 2, 2)

# ── 5 Jackpot: a fat red lucky 7, gold-edged, with sparkles ──
$o = 160
$seven = @(6,4, 27,4, 27,9, 18,29, 11,29, 20,10, 6,10)
$g.FillPolygon((Br '7A4A00'), (Pts $o @(4,2, 29,2, 29,10, 20,31, 9,31, 17,12, 4,12)))
$g.FillPolygon((Br 'FFD040'), (Pts $o @(5,3, 28,3, 28,9, 19,30, 10,30, 18,11, 5,11)))
$g.FillPolygon((Br 'D81828'), (Pts $o $seven))
$g.FillPolygon((Br 'FF5A5A'), (Pts $o @(7,5, 26,5, 26,6, 7,6)))
$g.DrawLine((Pn 'FF8A8A'), $o + 20, 11, $o + 13, 27)
foreach ($s in @(@(3,20), @(28,17), @(25,27))) {
    $g.FillRectangle((Br 'FFFFFF'), $o + $s[0], $s[1] - 1, 1, 3); $g.FillRectangle((Br 'FFFFFF'), $o + $s[0] - 1, $s[1], 3, 1)
}

$g.Dispose()
$bmp.Save($out, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Output "slot_symbols.png"
