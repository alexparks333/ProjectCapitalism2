# Friendsville's welcome sign (friendsville/WelcomeSignBlock; Friendsville.md > The welcome sign): two carved tiki
# posts holding a driftwood board under a strip of thatch.
#  block/welcome_board_front.png  152x48 (4 px a model pixel): "WELCOME TO / FRIENDSVILLE" painted on driftwood planks
#  block/welcome_board_back.png   152x48: "COME BACK SOON!" on the back (for those leaving on the ferry)
#  block/welcome_tiki.png         64x64: the posts (uv in 4 px units): lower front (a tiki face) 0-4, lower side 4-8,
#                                 upper front (a smaller face) 8-12 (14 tall), upper side 12-16
#  item/welcome_sign.png          16x16: the icon
# Run: powershell -ExecutionPolicy Bypass -File tools\make_welcome_sign.ps1
Add-Type -AssemblyName System.Drawing
$res = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures'
New-Item -ItemType Directory -Force (Join-Path $res 'block'), (Join-Path $res 'item') | Out-Null

function C($h, $a = 255) { [System.Drawing.Color]::FromArgb($a, [Convert]::ToInt32($h.Substring(0, 2), 16), [Convert]::ToInt32($h.Substring(2, 2), 16), [Convert]::ToInt32($h.Substring(4, 2), 16)) }
function Br($h, $a = 255) { New-Object System.Drawing.SolidBrush (C $h $a) }
function Pn($h, $w = 1) { New-Object System.Drawing.Pen (C $h), $w }

# ── the board: three driftwood planks, rope lashings at the ends, a painted message ──
function Board($file, $small, $big) {
    $b = New-Object System.Drawing.Bitmap 152, 48
    $g = [System.Drawing.Graphics]::FromImage($b)
    $g.SmoothingMode = 'None'; $g.PixelOffsetMode = 'Half'
    $rnd = New-Object System.Random 11
    $tones = @('B08458', 'A0764C', 'BC9064')
    for ($k = 0; $k -lt 3; $k++) {
        $y = $k * 16
        $g.FillRectangle((Br $tones[$k]), 0, $y, 152, 16)
        $g.FillRectangle((Br '6A4424'), 0, $y + 15, 152, 1)
        $g.FillRectangle((Br 'D0A878'), 0, $y, 152, 1)
        # the grain
        for ($i = 0; $i -lt 26; $i++) {
            $gx = $rnd.Next(150); $gy = $y + 2 + $rnd.Next(12); $len = 6 + $rnd.Next(20)
            $g.FillRectangle((Br '8A6038' 150), $gx, $gy, $len, 1)
        }
        # a knot or two, nail heads at the ends
        $g.FillEllipse((Br '6A4424'), 30 + $rnd.Next(90), $y + 5, 5, 4)
        foreach ($nx in @(12, 138)) { $g.FillRectangle((Br '3A3A3A'), $nx, $y + 7, 2, 2) }
    }
    # rope lashings near each end
    foreach ($rx in @(3, 143)) {
        for ($ry = 0; $ry -lt 48; $ry += 3) {
            $g.FillRectangle((Br 'D8C090'), $rx, $ry, 6, 2)
            $g.FillRectangle((Br '9A8050'), $rx, $ry + 2, 6, 1)
        }
    }
    # the paint: dark outline, then the colour (crisp, no smoothing)
    $g.TextRenderingHint = 'SingleBitPerPixelGridFit'
    $fmt = New-Object System.Drawing.StringFormat; $fmt.Alignment = 'Center'; $fmt.LineAlignment = 'Center'
    $fSmall = New-Object System.Drawing.Font 'Arial', 10, ([System.Drawing.FontStyle]::Bold), ([System.Drawing.GraphicsUnit]::Pixel)
    $fBig = New-Object System.Drawing.Font 'Arial Black', 17, ([System.Drawing.FontStyle]::Regular), ([System.Drawing.GraphicsUnit]::Pixel)
    if ($fBig.Name -ne 'Arial Black') { $fBig = New-Object System.Drawing.Font 'Arial', 17, ([System.Drawing.FontStyle]::Bold), ([System.Drawing.GraphicsUnit]::Pixel) }
    $lines = @(@($small, $fSmall, 'FFF4D8', 11), @($big, $fBig, 'FFC830', 31))
    foreach ($l in $lines) {
        if ($l[0] -eq '') { continue }
        $rect = New-Object System.Drawing.RectangleF 0, ($l[3] - 12), 152, 24
        foreach ($o in @(@(-1, 0), @(1, 0), @(0, -1), @(0, 1), @(-1, -1), @(1, 1), @(-1, 1), @(1, -1))) {
            $r2 = New-Object System.Drawing.RectangleF ($rect.X + $o[0]), ($rect.Y + $o[1]), $rect.Width, $rect.Height
            $g.DrawString($l[0], $l[1], (Br '3A1A08'), $r2, $fmt)
        }
        $g.DrawString($l[0], $l[1], (Br $l[2]), $rect, $fmt)
    }
    # little hibiscus flowers in the corners
    foreach ($f in @(@(17, 9), @(133, 9))) {
        $fx = $f[0]; $fy = $f[1]
        foreach ($p in @(@(0, -3), @(3, 0), @(0, 3), @(-3, 0))) { $g.FillEllipse((Br 'E8306A'), $fx + $p[0] - 2, $fy + $p[1] - 2, 5, 5) }
        $g.FillRectangle((Br 'FFE070'), $fx - 1, $fy - 1, 2, 2)
    }
    $g.Dispose(); $b.Save((Join-Path $res "block\$file.png"), [System.Drawing.Imaging.ImageFormat]::Png); $b.Dispose()
}
Board 'welcome_board_front' 'WELCOME TO' 'FRIENDSVILLE'
Board 'welcome_board_back' 'COME BACK' 'SOON!'

# ── the tiki posts ──
$b = New-Object System.Drawing.Bitmap 64, 64
$g = [System.Drawing.Graphics]::FromImage($b)
$g.SmoothingMode = 'None'; $g.PixelOffsetMode = 'Half'
function Wood($x, $w, $h) {
    $g.FillRectangle((Br '7A4A24'), $x, 0, $w, $h)
    for ($y = 3; $y -lt $h; $y += 7) { $g.FillRectangle((Br '5A3418'), $x, $y, $w, 1); $g.FillRectangle((Br '9A6234'), $x, $y + 1, $w, 1) }
    $g.FillRectangle((Br '5A3418'), $x, 0, 1, $h); $g.FillRectangle((Br '5A3418'), ($x + $w - 1), 0, 1, $h)
}
# a carved face: brow, white eyes, nose, a toothy grin, painted cheeks
function Face($x, $y, $teeth) {
    $g.FillRectangle((Br '4A2810'), $x + 1, $y, 14, 3)
    $g.FillRectangle((Br 'FFFFFF'), $x + 2, $y + 4, 4, 4); $g.FillRectangle((Br 'FFFFFF'), $x + 10, $y + 4, 4, 4)
    $g.FillRectangle((Br '101010'), $x + 3, $y + 5, 2, 2); $g.FillRectangle((Br '101010'), $x + 11, $y + 5, 2, 2)
    $g.FillRectangle((Br '4A2810'), $x + 7, $y + 6, 2, 6)
    $g.FillRectangle((Br 'E8503A'), $x + 1, $y + 10, 2, 2); $g.FillRectangle((Br 'E8503A'), $x + 13, $y + 10, 2, 2)
    $g.FillRectangle((Br '2A0E04'), $x + 3, $y + 13, 10, 6)
    if ($teeth) { for ($t = 4; $t -lt 12; $t += 3) { $g.FillRectangle((Br 'FFF4D8'), $x + $t, $y + 13, 2, 2); $g.FillRectangle((Br 'FFF4D8'), $x + $t + 1, $y + 17, 2, 2) } }
}
Wood 0 16 64; Wood 16 16 64; Wood 32 16 56; Wood 48 16 56
Face 0 6 $true
# a band of zigzag carving low down on the lower post
for ($x = 0; $x -lt 16; $x += 4) { $g.FillRectangle((Br 'E8C860'), $x, 42 + ($x / 4 % 2) * 2, 3, 2); $g.FillRectangle((Br '3C9A3A'), $x + 1, 50, 2, 6) }
Face 32 10 $false
$g.FillRectangle((Br '3C9A3A'), 32, 2, 16, 3); $g.FillRectangle((Br 'E8C860'), 32, 36, 16, 2); $g.FillRectangle((Br 'E8306A'), 36, 44, 8, 2)
# carved rings on the sides
foreach ($sx in @(16, 48)) { for ($y = 10; $y -lt 56; $y += 12) { $g.FillRectangle((Br 'E8C860'), $sx + 2, $y, 12, 1) } }
$g.Dispose(); $b.Save((Join-Path $res 'block\welcome_tiki.png'), [System.Drawing.Imaging.ImageFormat]::Png); $b.Dispose()

# ── the icon: two posts, a board, green tufts ──
$b = New-Object System.Drawing.Bitmap 16, 16
$g = [System.Drawing.Graphics]::FromImage($b)
$g.SmoothingMode = 'None'; $g.PixelOffsetMode = 'Half'
$g.FillRectangle((Br '5A3418'), 1, 4, 3, 12); $g.FillRectangle((Br '8A5A2C'), 2, 4, 1, 12)
$g.FillRectangle((Br '5A3418'), 12, 4, 3, 12); $g.FillRectangle((Br '8A5A2C'), 13, 4, 1, 12)
$g.FillRectangle((Br '3C9A3A'), 0, 2, 5, 2); $g.FillRectangle((Br '3C9A3A'), 11, 2, 5, 2)
$g.FillRectangle((Br '6A4424'), 3, 5, 10, 6); $g.FillRectangle((Br 'B08458'), 3, 6, 10, 4)
$g.FillRectangle((Br 'FFC830'), 4, 8, 8, 1); $g.FillRectangle((Br 'FFF4D8'), 5, 7, 6, 1)
$g.FillRectangle((Br 'C8A040'), 3, 4, 10, 1)
$g.Dispose(); $b.Save((Join-Path $res 'item\welcome_sign.png'), [System.Drawing.Imaging.ImageFormat]::Png); $b.Dispose()
Write-Output 'welcome sign textures'
