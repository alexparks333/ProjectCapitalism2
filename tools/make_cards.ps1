# Draws Friendsville's trading cards (Friendsville.md > The Card Shop; cards/TradingCard.java):
#   textures/gui/cards/<id>.png   each card's face, 128 x 176 (its words are written on it in game: client/CardArt)
#   textures/gui/cards/back.png   the back of every card
#   textures/gui/cards/pack_base.png  the Base Set booster pack (its top strip is what tears off)
#   textures/item/card_<id>.png, card_pack_base.png   their 32 x 32 inventory icons
# Each card's art is its mob's head (or the block) in 3D, drawn from the vanilla textures with their own UV layout.
# Needs the vanilla textures unzipped (entity, block) into %LOCALAPPDATA%\Temp\vr (see make_npc_skins.ps1); a
# preview sheet of everything goes to %LOCALAPPDATA%\Temp\vr\cards_preview.png.
Add-Type -AssemblyName System.Drawing
$ErrorActionPreference = 'Stop'
$vr = Join-Path $env:LOCALAPPDATA 'Temp\vr\assets\minecraft\textures'
if (-not (Test-Path "$vr\entity\creeper\creeper.png")) { throw "The vanilla textures aren't unzipped in $vr (see make_npc_skins.ps1)." }
$res = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures'
$guiOut = Join-Path $res 'gui\cards'
$itemOut = Join-Path $res 'item'
New-Item -ItemType Directory -Force $guiOut | Out-Null

function C([string]$hex, [int]$a = 255) { $v = [Convert]::ToInt32($hex.TrimStart('#'), 16); [Drawing.Color]::FromArgb($a, ($v -shr 16) -band 255, ($v -shr 8) -band 255, $v -band 255) }
function Mix($a, $b, [double]$t) { [Drawing.Color]::FromArgb([int]($a.A + ($b.A - $a.A) * $t), [int]($a.R + ($b.R - $a.R) * $t), [int]($a.G + ($b.G - $a.G) * $t), [int]($a.B + ($b.B - $a.B) * $t)) }
function Shade($c, [double]$k) { [Drawing.Color]::FromArgb($c.A, [Math]::Min(255, [int]($c.R * $k)), [Math]::Min(255, [int]($c.G * $k)), [Math]::Min(255, [int]($c.B * $k))) }

$texCache = @{}
function Tex([string]$rel) {
    if (-not $texCache.ContainsKey($rel)) { $texCache[$rel] = [Drawing.Bitmap]::FromFile($(if ($rel.StartsWith('@')) { Join-Path $PSScriptRoot $rel.Substring(1) } else { Join-Path $vr $rel })) }
    $texCache[$rel]
}

# â”€â”€ 3D: boxes in model pixels (y up), seen from the front-right and above â”€â”€
$PX = @(1.0, 0.30); $PZ = @(-0.52, 0.34)
function Proj([double]$x, [double]$y, [double]$z) { New-Object Drawing.PointF ([float]($x * $PX[0] + $z * $PZ[0])), ([float]($x * $PX[1] + $z * $PZ[1] - $y)) }

# one face of a box: a rect of its texture drawn onto the parallelogram ul / ur / ll, shaded k, faded a
function Face($g, $tex, [int]$u, [int]$v, [int]$w, [int]$h, $ul, $ur, $ll, [double]$k, [double]$a, [double]$s, [double]$ox, [double]$oy) {
    if ($w -le 0 -or $h -le 0) { return }
    $pts = [Drawing.PointF[]]@(
        (New-Object Drawing.PointF ([float]($ul.X * $s + $ox)), ([float]($ul.Y * $s + $oy))),
        (New-Object Drawing.PointF ([float]($ur.X * $s + $ox)), ([float]($ur.Y * $s + $oy))),
        (New-Object Drawing.PointF ([float]($ll.X * $s + $ox)), ([float]($ll.Y * $s + $oy))))
    $cm = New-Object Drawing.Imaging.ColorMatrix
    $cm.Matrix00 = $k; $cm.Matrix11 = $k; $cm.Matrix22 = $k; $cm.Matrix33 = $a; $cm.Matrix44 = 1
    $ia = New-Object Drawing.Imaging.ImageAttributes
    $ia.SetColorMatrix($cm)
    $ia.SetWrapMode([Drawing.Drawing2D.WrapMode]::TileFlipXY)
    $g.DrawImage($tex, $pts, (New-Object Drawing.RectangleF ([float]$u), ([float]$v), ([float]$w), ([float]$h)), [Drawing.GraphicsUnit]::Pixel, $ia)
}

# A box: @{t=texture; u; v; w; h; d (its size, and where its UV block starts, vanilla box layout); x; y; z (its low
# corner); i (grow it this much each way, for hat layers); a (alpha); glow}. Or a block: @{top; front; side (whole
# block textures); w; h; d; x; y; z}.
function DrawBox($g, $b, [double]$s, [double]$ox, [double]$oy) {
    $i = if ($b.i) { [double]$b.i } else { 0 }
    $x0 = $b.x - $i; $y0 = $b.y - $i; $z0 = $b.z - $i
    $gd = if ($b.gd) { [double]$b.gd } else { $b.d }
    $x1 = $b.x + $b.w + $i; $y1 = $b.y + $b.h + $i; $z1 = $b.z + $gd + $i
    $a = if ($b.a) { [double]$b.a } else { 1.0 }
    $kTop = 1.0; $kFront = 0.9; $kSide = 0.7
    if ($b.glow) { $kTop = 1.0; $kFront = 1.0; $kSide = 1.0 }
    if ($b.top) {
        $tt = Tex $b.top; $tf = Tex $b.front; $ts = Tex $b.side
        $sr = if ($b.sr) { $b.sr } else { @(0, 0, $ts.Width, $ts.Width) }
        $fr = if ($b.fr) { $b.fr } else { @(0, 0, $tf.Width, $tf.Width) }
        $tr = if ($b.tr) { $b.tr } else { @(0, 0, $tt.Width, $tt.Width) }
        Face $g $ts $sr[0] $sr[1] $sr[2] $sr[3] (Proj $x1 $y1 $z1) (Proj $x1 $y1 $z0) (Proj $x1 $y0 $z1) $kSide $a $s $ox $oy
        Face $g $tf $fr[0] $fr[1] $fr[2] $fr[3] (Proj $x0 $y1 $z1) (Proj $x1 $y1 $z1) (Proj $x0 $y0 $z1) $kFront $a $s $ox $oy
        Face $g $tt $tr[0] $tr[1] $tr[2] $tr[3] (Proj $x0 $y1 $z0) (Proj $x1 $y1 $z0) (Proj $x0 $y1 $z1) $kTop $a $s $ox $oy
        return
    }
    $t = if ($b.fx) { FxTex $b.t $b.fx $(if ($b.face) { $b.face } else { @(($b.u + $b.d), ($b.v + $b.d), $b.w, $b.h) }) } else { Tex $b.t }
    $u = $b.u; $v = $b.v; $w = $b.w; $h = $b.h; $d = $b.d
    # the left side of the texture (u+d+w) is the box's +x side as we see it; the front is (u+d, v+d); the top (u+d, v)
    Face $g $t ($u + $d + $w) ($v + $d) $d $h (Proj $x1 $y1 $z1) (Proj $x1 $y1 $z0) (Proj $x1 $y0 $z1) $kSide $a $s $ox $oy
    Face $g $t ($u + $d) ($v + $d) $w $h (Proj $x0 $y1 $z1) (Proj $x1 $y1 $z1) (Proj $x0 $y0 $z1) $kFront $a $s $ox $oy
    Face $g $t ($u + $d) $v $w $d (Proj $x0 $y1 $z0) (Proj $x1 $y1 $z0) (Proj $x0 $y1 $z1) $kTop $a $s $ox $oy
}

# the corners of every box as seen, to fit a model into a window
function Bounds($boxes) {
    $minX = 1e9; $minY = 1e9; $maxX = -1e9; $maxY = -1e9
    foreach ($b in $boxes) {
        $i = if ($b.i) { [double]$b.i } else { 0 }
        $gd = if ($b.gd) { [double]$b.gd } else { $b.d }
        foreach ($x in @(($b.x - $i), ($b.x + $b.w + $i))) { foreach ($y in @(($b.y - $i), ($b.y + $b.h + $i))) { foreach ($z in @(($b.z - $i), ($b.z + $gd + $i))) {
            $p = Proj $x $y $z
            if ($p.X -lt $minX) { $minX = $p.X }; if ($p.X -gt $maxX) { $maxX = $p.X }
            if ($p.Y -lt $minY) { $minY = $p.Y }; if ($p.Y -gt $maxY) { $maxY = $p.Y }
        } } }
    }
    @($minX, $minY, $maxX, $maxY)
}

# draws a model to fit (wx, wy, ww, wh), standing on its bottom; returns where its feet are (for the shadow)
function DrawModel($g, $boxes, [int]$wx, [int]$wy, [int]$ww, [int]$wh, [double]$maxScale) {
    $bb = Bounds $boxes
    $mw = $bb[2] - $bb[0]; $mh = $bb[3] - $bb[1]
    $s = [Math]::Min($maxScale, [Math]::Min($ww / $mw, $wh / $mh))
    $ox = $wx + ($ww - $mw * $s) / 2 - $bb[0] * $s
    $oy = $wy + ($wh - $mh * $s) / 2 - $bb[1] * $s
    foreach ($b in $boxes) { DrawBox $g $b $s $ox $oy }
    @(($wx + $ww / 2), ($wy + ($wh + $mh * $s) / 2))
}

function NewGraphics($bmp) {
    $g = [Drawing.Graphics]::FromImage($bmp)
    $g.InterpolationMode = [Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
    $g.PixelOffsetMode = [Drawing.Drawing2D.PixelOffsetMode]::Half
    $g.SmoothingMode = [Drawing.Drawing2D.SmoothingMode]::None
    $g.CompositingQuality = [Drawing.Drawing2D.CompositingQuality]::HighQuality
    $g
}

function Rect($g, $c, [int]$x0, [int]$y0, [int]$x1, [int]$y1) { $br = New-Object Drawing.SolidBrush $c; $g.FillRectangle($br, $x0, $y0, $x1 - $x0 + 1, $y1 - $y0 + 1); $br.Dispose() }
function Outline($g, $c, [int]$x0, [int]$y0, [int]$x1, [int]$y1) { Rect $g $c $x0 $y0 $x1 $y0; Rect $g $c $x0 $y1 $x1 $y1; Rect $g $c $x0 $y0 $x0 $y1; Rect $g $c $x1 $y0 $x1 $y1 }
# rounds a rect's corners off (clears them to transparent)
function Corners($bmp, [int]$x0, [int]$y0, [int]$x1, [int]$y1, [int]$r) {
    $clear = [Drawing.Color]::FromArgb(0, 0, 0, 0)
    for ($k = 0; $k -lt $r; $k++) { for ($j = 0; $j -lt $r - $k; $j++) {
        $bmp.SetPixel($x0 + $j, $y0 + $k, $clear); $bmp.SetPixel($x1 - $j, $y0 + $k, $clear)
        $bmp.SetPixel($x0 + $j, $y1 - $k, $clear); $bmp.SetPixel($x1 - $j, $y1 - $k, $clear)
    } }
}
# a little scallop shell (Friendsville's mark), its middle-bottom at (cx, by), `r` tall
function Shell($g, $c, $dark, [int]$cx, [int]$by, [int]$r) {
    $br = New-Object Drawing.SolidBrush $c
    $g.FillPie($br, $cx - $r, $by - $r, 2 * $r, 2 * $r, 180, 180)
    $br.Dispose()
    $pen = New-Object Drawing.Pen $dark, 1
    for ($i = 1; $i -lt 6; $i++) {
        $ang = [Math]::PI * (1 + $i / 6.0)
        $g.DrawLine($pen, [float]$cx, [float]$by, [float]($cx + [Math]::Cos($ang) * ($r - 1)), [float]($by + [Math]::Sin($ang) * ($r - 1)))
    }
    $g.DrawArc($pen, $cx - $r, $by - $r, 2 * $r - 1, 2 * $r - 1, 180, 180)
    $pen.Dispose()
    Rect $g $c ($cx - [int]($r / 3)) $by ($cx + [int]($r / 3)) ($by + [Math]::Max(1, [int]($r / 4)))
}
function Noise($bmp, [int]$x0, [int]$y0, [int]$x1, [int]$y1, [int]$amount, [int]$seed) {
    $rnd = New-Object Random $seed
    for ($y = $y0; $y -le $y1; $y++) { for ($x = $x0; $x -le $x1; $x++) {
        $c = $bmp.GetPixel($x, $y); $n = $rnd.Next(-$amount, $amount + 1)
        $bmp.SetPixel($x, $y, [Drawing.Color]::FromArgb($c.A, [Math]::Max(0, [Math]::Min(255, $c.R + $n)), [Math]::Max(0, [Math]::Min(255, $c.G + $n)), [Math]::Max(0, [Math]::Min(255, $c.B + $n))))
    } }
}

# â”€â”€ the cards (keep in step with cards/TradingCard.java: id and kind) â”€â”€
function Head([string]$t, [int]$w = 8, [int]$h = 8, [int]$d = 8, [int]$u = 0, [int]$v = 0) { @{ t = $t; u = $u; v = $v; w = $w; h = $h; d = $d; x = 0; y = 0; z = 0 } }
function Bx([string]$t, [int]$u, [int]$v, [int]$w, [int]$h, [int]$d, [double]$x, [double]$y, [double]$z, $more = @{}) { $b = @{ t = $t; u = $u; v = $v; w = $w; h = $h; d = $d; x = $x; y = $y; z = $z }; foreach ($k in $more.Keys) { $b[$k] = $more[$k] }; $b }
function Blk([string]$top, [string]$front, [string]$side) { @{ top = "block\$top.png"; front = "block\$front.png"; side = "block\$side.png"; w = 16; h = 16; d = 16; x = 0; y = 0; z = 0 } }
# a block of another size, somewhere, see-through `a`
function BlkAt([string]$top, [string]$front, [string]$side, [double]$w, [double]$h, [double]$d, [double]$x, [double]$y, [double]$z, [double]$a = 1) {
    $b = Blk $top $front $side; $b.w = $w; $b.h = $h; $b.d = $d; $b.x = $x; $b.y = $y; $b.z = $z; if ($a -lt 1) { $b.a = $a }; $b
}

# ── scenes (the new look, `scene = @{...}` on a card): a real backdrop (a sky with its sun or moon, or a wall of blocks),
# a floor of blocks, a whole mob standing on it and things around it, in place of the sky gradient and a floating head ──
# a texture tiled pixel-sharp over a rect, its colours times k (tint: a biome colour, for grass)
function TileDraw($g, $tex, [int]$x, [int]$y, [int]$w, [int]$h, [double]$k = 1.0, $tint = $null, [int]$th = 16) {
    $cm = New-Object Drawing.Imaging.ColorMatrix
    $r = $k; $gg = $k; $b = $k
    if ($tint) { $r = $k * $tint.R / 255; $gg = $k * $tint.G / 255; $b = $k * $tint.B / 255 }
    $cm.Matrix00 = $r; $cm.Matrix11 = $gg; $cm.Matrix22 = $b; $cm.Matrix33 = 1; $cm.Matrix44 = 1
    $ia = New-Object Drawing.Imaging.ImageAttributes
    $ia.SetColorMatrix($cm)
    for ($ty = $y; $ty -lt $y + $h; $ty += $th) {
        for ($tx = $x; $tx -lt $x + $w; $tx += 16) {
            $dw = [Math]::Min(16, $x + $w - $tx); $dh = [Math]::Min($th, $y + $h - $ty)
            $g.DrawImage($tex, (New-Object Drawing.Rectangle $tx, $ty, $dw, $dh), 0, 0, [int](16 * $dw / 16), [int](16 * $dh / $th), [Drawing.GraphicsUnit]::Pixel, $ia)
        }
    }
}

function SkyFill($g, $top, $bottom, [int]$y0, [int]$y1) {
    for ($y = $y0; $y -le $y1; $y++) { Rect $g (Mix (C $top) (C $bottom) (($y - $y0) / [double]($y1 - $y0))) 9 $y 118 $y }
}

function DrawScene($g, $sc, [int]$seed) {
    $fy = if ($sc.floorY) { [int]$sc.floorY } else { 82 }
    $rnd = New-Object Random ($seed + 11)
    switch ($sc.sky) {
        'day' {
            SkyFill $g '#5A98FF' '#CFE6FF' 24 $fy
            Rect $g (C '#FFF4A0') 96 29 106 39; Rect $g (C '#FFFFFF') 98 31 104 37
            foreach ($cl in @(@(14, 34, 22), @(52, 30, 16), @(70, 44, 20))) { Rect $g (C '#FFFFFF' 235) $cl[0] $cl[1] ($cl[0] + $cl[2]) ($cl[1] + 3); Rect $g (C '#FFFFFF' 235) ($cl[0] + 4) ($cl[1] - 2) ($cl[0] + $cl[2] - 6) $cl[1] }
        }
        'dusk' {
            SkyFill $g '#26224E' '#F69A58' 24 $fy
            Rect $g (C '#FFB868') 86 ($fy - 12) 102 $fy; Rect $g (C '#FFE0A0') 89 ($fy - 9) 99 $fy
            for ($n = 0; $n -lt 12; $n++) { $sx = $rnd.Next(9, 119); $sy = $rnd.Next(24, 44); Rect $g ([Drawing.Color]::FromArgb(150, 255, 255, 255)) $sx $sy $sx $sy }
        }
        'night' {
            SkyFill $g '#03060F' '#1A2A56' 24 $fy
            for ($n = 0; $n -lt 40; $n++) { $sx = $rnd.Next(9, 119); $sy = $rnd.Next(24, $fy - 6); Rect $g ([Drawing.Color]::FromArgb($rnd.Next(90, 240), 255, 255, 255)) $sx $sy $sx $sy }
            Rect $g (C '#E8ECF4') 95 29 104 38; Rect $g (C '#B4BCCC') 97 31 98 32; Rect $g (C '#B4BCCC') 101 34 102 36
        }
        'end' {
            SkyFill $g '#07030E' '#2C1646' 24 $fy
            for ($n = 0; $n -lt 30; $n++) { $sx = $rnd.Next(9, 119); $sy = $rnd.Next(24, $fy - 4); Rect $g ([Drawing.Color]::FromArgb($rnd.Next(80, 220), 230, 190, 255)) $sx $sy $sx $sy }
        }
        default { SkyFill $g '#101010' '#202020' 24 $fy }
    }
    if ($sc.wall) {
        TileDraw $g (Tex $sc.wall) 9 24 110 ($fy - 24) $(if ($sc.wallK) { [double]$sc.wallK } else { 0.55 })
        # light from the middle, dark at the edges
        $path = New-Object Drawing.Drawing2D.GraphicsPath; $path.AddEllipse(-20, 10, 168, 100)
        $pg = New-Object Drawing.Drawing2D.PathGradientBrush $path
        $lc = if ($sc.light) { C $sc.light } else { C '#FFE8B0' }
        $pg.CenterColor = [Drawing.Color]::FromArgb(70, $lc.R, $lc.G, $lc.B); $pg.SurroundColors = [Drawing.Color[]]@([Drawing.Color]::FromArgb(0, 0, 0, 0))
        $g.FillEllipse($pg, -20, 10, 168, 100); $pg.Dispose(); $path.Dispose()
    }
    # far hills (outdoor): a row of dark blocks on the horizon
    if ($sc.hills) {
        $hc = C $sc.hills
        $x = 9; while ($x -lt 119) { $hh = $rnd.Next(3, 12); Rect $g $hc $x ($fy - $hh) ([Math]::Min(118, $x + 7)) $fy; $x += 8 }
    }
    foreach ($bk in $sc.back) { $fa = FlatArt $bk.f; Sharp $g $fa 0 0 16 16 $bk.x $bk.y $bk.s; $fa.Dispose() }
    if ($sc.floor) {
        $top = Tex $(if ($sc.floorTop) { $sc.floorTop } else { $sc.floor })
        $tint = if ($sc.topTint) { C $sc.topTint } else { $null }
        TileDraw $g $top 9 $fy 110 6 1.05 $tint 6
        TileDraw $g (Tex $sc.floor) 9 ($fy + 6) 110 (99 - $fy - 6) 0.72
        Rect $g ([Drawing.Color]::FromArgb(90, 0, 0, 0)) 9 ($fy + 6) 118 ($fy + 6)
    }
    # the edges darkened
    for ($n = 0; $n -lt 8; $n++) { $vb = [Drawing.Color]::FromArgb(14 * (8 - $n), 0, 0, 0); Rect $g $vb (9 + $n) 24 (9 + $n) 98; Rect $g $vb (118 - $n) 24 (118 - $n) 98 }
    $fy
}

# draws a model with its feet at (cx, footY), as big as fits (maxW x maxH) up to maxScale
function DrawModelOn($g, $boxes, [double]$cx, [double]$footY, [double]$maxW, [double]$maxH, [double]$maxScale) {
    $bb = Bounds $boxes
    $mw = $bb[2] - $bb[0]; $mh = $bb[3] - $bb[1]
    $s = [Math]::Min($maxScale, [Math]::Min($maxW / $mw, $maxH / $mh))
    $ox = $cx - ($bb[0] + $bb[2]) / 2 * $s
    $oy = $footY - $bb[3] * $s
    foreach ($b in $boxes) { DrawBox $g $b $s $ox $oy }
    $mw * $s
}

# whole bodies (vanilla box layouts; y up, the front at +z)
function Humanoid([string]$t, [switch]$zombie, [switch]$hat, [switch]$wide) {
    $legL = if ($wide) { @(16, 48) } else { @(0, 16) }; $armL = if ($wide) { @(32, 48) } else { @(40, 16) }
    $out = @((Bx $t 0 16 4 12 4 0 0 2), (Bx $t $legL[0] $legL[1] 4 12 4 4 0 2), (Bx $t 16 16 8 12 4 0 12 2))
    if ($zombie) { $out += (Bx $t 40 16 4 4 4 -4 20 2 @{ gd = 12 }); $out += (Bx $t $armL[0] $armL[1] 4 4 4 8 20 2 @{ gd = 12 }) }
    else { $out += (Bx $t 40 16 4 12 4 -4 12 2); $out += (Bx $t $armL[0] $armL[1] 4 12 4 8 12 2) }
    $out += (Bx $t 0 0 8 8 8 0 24 0)
    if ($hat) { $out += (Bx $t 32 0 8 8 8 0 24 0 @{ i = 0.5 }) }
    $out
}
function SkeletonBody([string]$t) {
    @((Bx $t 0 16 2 12 2 1 0 3), (Bx $t 0 16 2 12 2 5 0 3), (Bx $t 16 16 8 12 4 0 12 2), (Bx $t 40 16 2 12 2 -2 12 3), (Bx $t 40 16 2 12 2 8 12 3), (Bx $t 0 0 8 8 8 0 24 0))
}
function CreeperBody([string]$t) {
    @((Bx $t 0 16 4 6 4 0 0 -2), (Bx $t 0 16 4 6 4 4 0 -2), (Bx $t 16 16 8 12 4 0 6 2), (Bx $t 0 16 4 6 4 0 0 6), (Bx $t 0 16 4 6 4 4 0 6), (Bx $t 0 0 8 8 8 0 18 0))
}
function EndermanBody([string]$t, [string]$eyes) {
    @((Bx $t 56 0 2 30 2 1 0 3), (Bx $t 56 0 2 30 2 5 0 3), (Bx $t 32 16 8 12 4 0 30 2), (Bx $t 56 0 2 30 2 -2 12 3), (Bx $t 56 0 2 30 2 8 12 3),
      (Bx $t 0 0 8 8 8 0 42 0), (Bx $eyes 0 0 8 8 8 0 42 0 @{ i = 0.05; glow = 1 }))
}
function SpiderBody([string]$t) {
    $out = @((Bx $t 0 12 10 8 12 -1 2 -12), (Bx $t 0 0 6 6 6 1 3 0), (Bx $t 32 4 8 8 8 0 2 6))
    foreach ($z in -8, -4, 0, 3) { $out += (Bx $t 18 0 16 2 2 -15 4 $z); $out += (Bx $t 18 0 16 2 2 7 4 $z) }
    $out
}

# ── head looks: a mob's own texture changed so each card's head is its own (fx = @{...} on a box) ──
#   hue (degrees round the colour wheel), sat (x), bright (x), tint '#RRGGBB' (multiplied), cracks n, broken n (chunks
#   knocked out, dark holes), moss n, eyes '#RRGGBB' (the face's dark pixels lit that colour), cheeks '#RRGGBB',
#   mask '#RRGGBB' (a band across the eyes, rows maskRows of the face), patch 'left'/'right' (an eyepatch and its strap),
#   bandage 1 (a strip across the face), scar 1, seed
function HslToRgb([double]$h, [double]$s, [double]$l) {
    if ($s -le 0) { $v = [int][Math]::Round($l * 255); return @($v, $v, $v) }
    $q = if ($l -lt 0.5) { $l * (1 + $s) } else { $l + $s - $l * $s }; $p = 2 * $l - $q
    $out = @()
    foreach ($t0 in @(($h / 360 + 1 / 3), ($h / 360), ($h / 360 - 1 / 3))) {
        $t = $t0; if ($t -lt 0) { $t += 1 }; if ($t -gt 1) { $t -= 1 }
        $c = if ($t -lt 1 / 6) { $p + ($q - $p) * 6 * $t } elseif ($t -lt 0.5) { $q } elseif ($t -lt 2 / 3) { $p + ($q - $p) * (2 / 3 - $t) * 6 } else { $p }
        $out += [int][Math]::Max(0, [Math]::Min(255, [Math]::Round($c * 255)))
    }
    $out
}
function FxTex([string]$rel, $fx, $face) {
    $key = $rel + '|' + (($fx.Keys | Sort-Object | ForEach-Object { "$_=$($fx[$_] -join ',')" }) -join ';')
    if ($texCache.ContainsKey($key)) { return $texCache[$key] }
    $src = Tex $rel
    $bmp = New-Object Drawing.Bitmap $src.Width, $src.Height
    $rnd = New-Object Random $(if ($fx.seed) { [int]$fx.seed } else { 7 })
    $tint = if ($fx.tint) { C $fx.tint } else { $null }
    for ($y = 0; $y -lt $src.Height; $y++) { for ($x = 0; $x -lt $src.Width; $x++) {
        $c = $src.GetPixel($x, $y)
        if ($c.A -eq 0) { continue }
        if ($fx.hue -or $fx.sat -or $fx.bright) {
            $h = ([double]$c.GetHue() + $(if ($fx.hue) { [double]$fx.hue } else { 0 })) % 360
            $s = [Math]::Min(1.0, [double]$c.GetSaturation() * $(if ($fx.sat) { [double]$fx.sat } else { 1 }))
            $l = [Math]::Min(1.0, [double]$c.GetBrightness() * $(if ($fx.bright) { [double]$fx.bright } else { 1 }))
            $rgb = HslToRgb $h $s $l
            $c = [Drawing.Color]::FromArgb($c.A, $rgb[0], $rgb[1], $rgb[2])
        }
        if ($tint) { $c = [Drawing.Color]::FromArgb($c.A, [int]($c.R * $tint.R / 255), [int]($c.G * $tint.G / 255), [int]($c.B * $tint.B / 255)) }
        $bmp.SetPixel($x, $y, $c)
    } }
    $W = $src.Width; $H = $src.Height
    function Put([int]$x, [int]$y, $c) { if ($x -ge 0 -and $y -ge 0 -and $x -lt $W -and $y -lt $H -and $bmp.GetPixel($x, $y).A -gt 0) { $bmp.SetPixel($x, $y, $c) } }
    # the face: where the eyes and mouth are (u+d, v+d, w, h of the head box)
    $fx0 = $face[0]; $fy0 = $face[1]; $fw = $face[2]; $fh = $face[3]
    if ($fx.moss) { for ($n = 0; $n -lt [int]$fx.moss; $n++) { $x = $rnd.Next(0, $W); $y = $rnd.Next(0, [int]($H / 2)); $mc = @((C '#4A7A2A'), (C '#5E9434'), (C '#3A6020'))[$rnd.Next(0, 3)]; Put $x $y $mc; if ($rnd.Next(0, 2) -eq 0) { Put ($x + 1) $y $mc } } }
    if ($fx.cracks) {
        for ($n = 0; $n -lt [int]$fx.cracks; $n++) {
            $x = $rnd.Next(0, $W); $y = $rnd.Next(0, [int]($H / 2))
            for ($k = 0; $k -lt $rnd.Next(5, 10); $k++) { Put $x $y (C '#1A1612'); Put ($x + 1) $y (C '#3A342C'); $x += $rnd.Next(-1, 2); $y += 1 }
        }
    }
    if ($fx.broken) {
        for ($n = 0; $n -lt [int]$fx.broken; $n++) {
            $x = $rnd.Next(0, $W - 2); $y = $rnd.Next(0, [int]($H / 2) - 2)
            for ($a = 0; $a -lt 2; $a++) { for ($b = 0; $b -lt 2; $b++) { Put ($x + $a) ($y + $b) (C '#0E0C0A') } }
            Put ($x + 2) $y (C '#5A544A'); Put $x ($y + 2) (C '#5A544A')
        }
    }
    if ($fx.eyes) {
        $ec = C $fx.eyes
        for ($y = $fy0; $y -lt $fy0 + $fh; $y++) { for ($x = $fx0; $x -lt $fx0 + $fw; $x++) { $c = $bmp.GetPixel($x, $y); if ($c.A -gt 0 -and $c.GetBrightness() -lt 0.22) { $bmp.SetPixel($x, $y, $ec) } } }
    }
    if ($fx.mask) {
        $mc = C $fx.mask; $rows = if ($fx.maskRows) { $fx.maskRows } else { @(2, 4) }
        for ($y = $fy0 + $rows[0]; $y -lt $fy0 + $rows[1]; $y++) { for ($x = $fx0; $x -lt $fx0 + $fw; $x++) { $c = $bmp.GetPixel($x, $y); if ($c.GetBrightness() -lt 0.75) { $bmp.SetPixel($x, $y, $mc) } } }
    }
    if ($fx.patch) {
        $px0 = if ($fx.patch -eq 'left') { $fx0 + 1 } else { $fx0 + $fw - 4 }
        for ($x = $fx0; $x -lt $fx0 + $fw; $x++) { $bmp.SetPixel($x, $fy0 + 2, (C '#2A1A10')) }
        for ($y = $fy0 + 2; $y -lt $fy0 + 5; $y++) { for ($x = $px0; $x -lt $px0 + 3; $x++) { $bmp.SetPixel($x, $y, (C '#141010')) } }
    }
    if ($fx.cheeks) { $cc = C $fx.cheeks; foreach ($x in @(($fx0), ($fx0 + 1), ($fx0 + $fw - 2), ($fx0 + $fw - 1))) { $bmp.SetPixel($x, $fy0 + $fh - 3, $cc) } }
    if ($fx.bandage) { for ($k = 0; $k -lt $fw; $k++) { $x = $fx0 + $k; $y = $fy0 + [int]($k * ($fh - 2) / $fw); $bmp.SetPixel($x, $y, (C '#E8DCC0')); if ($y + 1 -lt $fy0 + $fh) { $bmp.SetPixel($x, $y + 1, (C '#C8B898')) } } }
    if ($fx.scar) { for ($k = 0; $k -lt 4; $k++) { $bmp.SetPixel($fx0 + $fw - 3 + [int]($k / 2), $fy0 + 1 + $k, (C '#8A2A2A')) } }
    $texCache[$key] = $bmp
    $bmp
}
# ── an effect behind the head (bg = 'flames' / 'frost' / 'bubbles' / 'void' / 'lightning' / 'gold' / 'smoke' / 'spores' /
# 'sparks'), pixel-art, in the art window (9..118 x 24..98) ──
function PixRect($g, $c, [double]$x, [double]$y, [double]$w, [double]$h) { $b = New-Object Drawing.SolidBrush $c; $g.FillRectangle($b, [float]$x, [float]$y, [float]$w, [float]$h); $b.Dispose() }
function BgFx($g, [string]$kind, [int]$seed) {
    $rnd = New-Object Random ($seed + 99)
    switch ($kind) {
        'flames' {
            # tongues of fire rising from the bottom, embers above
            for ($x = 9; $x -lt 119; $x += 6) {
                $hh = $rnd.Next(16, 46)
                PixRect $g (C '#C02008' 200) $x (99 - $hh) 6 $hh
                PixRect $g (C '#FF7A10' 210) ($x + 1) (99 - $hh * 0.7) 4 ($hh * 0.7)
                PixRect $g (C '#FFD840' 220) ($x + 2) (99 - $hh * 0.35) 2 ($hh * 0.35)
            }
            for ($n = 0; $n -lt 22; $n++) { PixRect $g (C $(@('#FFB030', '#FF6010', '#FFE080')[$rnd.Next(0, 3)]) 230) $rnd.Next(10, 117) $rnd.Next(26, 70) 1 1 }
        }
        'frost' {
            for ($n = 0; $n -lt 16; $n++) {
                $x = $rnd.Next(12, 116); $y = $rnd.Next(27, 96); $c = C '#E8F8FF' 220; $r = $rnd.Next(1, 3)
                PixRect $g $c ($x - $r) $y (2 * $r + 1) 1; PixRect $g $c $x ($y - $r) 1 (2 * $r + 1)
            }
            # icy edges
            for ($x = 9; $x -lt 119; $x += 4) { $hh = $rnd.Next(2, 7); PixRect $g (C '#C8F0FF' 160) $x 24 4 $hh; PixRect $g (C '#C8F0FF' 120) $x (99 - $rnd.Next(1, 5)) 4 4 }
        }
        'bubbles' {
            $pen = New-Object Drawing.Pen (C '#FFFFFF' 200), 1
            for ($n = 0; $n -lt 14; $n++) { $r = $rnd.Next(2, 6); $x = $rnd.Next(12, 112); $y = $rnd.Next(28, 94); $g.DrawEllipse($pen, $x, $y, 2 * $r, 2 * $r); PixRect $g (C '#FFFFFF' 230) ($x + 1) ($y + 1) 1 1 }
            $pen.Dispose()
        }
        'void' {
            # a swirl of purple specks round the middle, a dark heart
            $path = New-Object Drawing.Drawing2D.GraphicsPath; $path.AddEllipse(24, 26, 80, 72)
            $pg = New-Object Drawing.Drawing2D.PathGradientBrush $path; $pg.CenterColor = (C '#000000' 200); $pg.SurroundColors = [Drawing.Color[]]@((C '#6020A0' 0))
            $g.FillEllipse($pg, 24, 26, 80, 72); $pg.Dispose(); $path.Dispose()
            for ($n = 0; $n -lt 110; $n++) {
                $a = $n * 0.38; $r = 6 + $n * 0.42
                PixRect $g (C $(@('#C040FF', '#8020E0', '#F0A0FF')[$n % 3]) 220) (64 + [Math]::Cos($a) * $r) (61 + [Math]::Sin($a) * $r * 0.85) 2 2
            }
        }
        'lightning' {
            foreach ($bx in @(46, 82)) {
                $x = $bx + $rnd.Next(-4, 5); $y = 24
                while ($y -lt 96) { $nx = $x + $rnd.Next(-6, 7); $ny = $y + $rnd.Next(5, 10)
                    $pen = New-Object Drawing.Pen (C '#B0E0FF' 120), 4; $g.DrawLine($pen, $x, $y, $nx, $ny); $pen.Dispose()
                    $pen = New-Object Drawing.Pen (C '#FFFFFF' 255), 1; $g.DrawLine($pen, $x, $y, $nx, $ny); $pen.Dispose()
                    $x = $nx; $y = $ny }
            }
        }
        'gold' {
            for ($n = 0; $n -lt 24; $n++) {
                $x = $rnd.Next(12, 114); $y = $rnd.Next(26, 96)
                PixRect $g (C '#8A5A10') $x $y 4 3; PixRect $g (C '#FFD040') $x $y 3 2; PixRect $g (C '#FFF4B0') $x $y 1 1
            }
        }
        'smoke' {
            for ($n = 0; $n -lt 12; $n++) {
                $r = $rnd.Next(6, 14); $x = $rnd.Next(4, 112); $y = $rnd.Next(30, 92)
                $b = New-Object Drawing.SolidBrush (C $(@('#606060', '#808080', '#484848')[$rnd.Next(0, 3)]) 90); $g.FillEllipse($b, $x, $y, 2 * $r, 1.6 * $r); $b.Dispose()
            }
        }
        'spores' {
            for ($n = 0; $n -lt 40; $n++) { $x = $rnd.Next(10, 117); $y = $rnd.Next(26, 97); $c = C $(@('#8ED060', '#B8F080', '#5A9A30', '#E0FFB0')[$rnd.Next(0, 4)]) 210; PixRect $g $c $x $y $(if ($rnd.Next(0, 3) -eq 0) { 2 } else { 1 }) 1 }
        }
        'hearts' {
            for ($n = 0; $n -lt 12; $n++) { $x = $rnd.Next(30, 96); $y = $rnd.Next(28, 92); $c = C $(@('#FF5A7A', '#FF8AA0', '#E0305A')[$rnd.Next(0, 3)])
                PixRect $g $c $x $y 2 1; PixRect $g $c ($x + 3) $y 2 1; PixRect $g $c ($x - 1) ($y + 1) 7 2; PixRect $g $c $x ($y + 3) 5 1; PixRect $g $c ($x + 1) ($y + 4) 3 1; PixRect $g $c ($x + 2) ($y + 5) 1 1 }
        }
        'water' {
            for ($y = 28; $y -lt 98; $y += 6) { $ph = $rnd.Next(0, 6); for ($x = 26; $x -lt 104; $x++) { if ((($x + $ph) % 12) -lt 6) { PixRect $g (C '#80D0FF' 170) $x ($y + [int][Math]::Floor((($x + $ph) % 12) / 3)) 1 1 } } }
            for ($n = 0; $n -lt 8; $n++) { PixRect $g (C '#FFFFFF' 200) $rnd.Next(30, 98) $rnd.Next(28, 94) 1 1 }
        }
        'leaves' {
            for ($n = 0; $n -lt 22; $n++) { $x = $rnd.Next(26, 100); $y = $rnd.Next(26, 94); $c = C $(@('#5DA03A', '#7AC048', '#3E7A28', '#A8D060')[$rnd.Next(0, 4)])
                PixRect $g $c $x $y 3 2; PixRect $g $c ($x + 1) ($y - 1) 2 1; PixRect $g (Shade $c 0.7) ($x + 1) ($y + 2) 1 1 }
        }
        'stars' {
            for ($n = 0; $n -lt 14; $n++) { $x = $rnd.Next(30, 98); $y = $rnd.Next(28, 94); $c = C $(@('#FFF4B0', '#FFFFFF', '#B0E0FF')[$rnd.Next(0, 3)]); $r = $rnd.Next(1, 3)
                PixRect $g $c ($x - $r) $y (2 * $r + 1) 1; PixRect $g $c $x ($y - $r) 1 (2 * $r + 1) }
            for ($n = 0; $n -lt 20; $n++) { PixRect $g (C '#FFFFFF' 160) $rnd.Next(28, 100) $rnd.Next(26, 96) 1 1 }
        }
        'runes' {
            # the enchanting table's glyphs, drifting
            for ($n = 0; $n -lt 16; $n++) { $x = $rnd.Next(30, 96); $y = $rnd.Next(28, 92); $c = C $(@('#D0B0FF', '#A080FF', '#F0E0FF')[$rnd.Next(0, 3)]) 230
                switch ($rnd.Next(0, 4)) { 0 { PixRect $g $c $x $y 3 1; PixRect $g $c ($x + 1) ($y + 1) 1 2 } 1 { PixRect $g $c $x $y 1 3; PixRect $g $c ($x + 2) $y 1 3; PixRect $g $c $x ($y + 1) 3 1 } 2 { PixRect $g $c $x $y 3 1; PixRect $g $c $x ($y + 2) 3 1; PixRect $g $c ($x + 2) ($y + 1) 1 1 } default { PixRect $g $c ($x + 1) $y 1 3; PixRect $g $c $x ($y + 2) 3 1 } } }
        }
        'sparks' {
            for ($n = 0; $n -lt 18; $n++) {
                $x = $rnd.Next(12, 114); $y = $rnd.Next(30, 94); $dx = $rnd.Next(-3, 4); $c = C $(@('#FFE080', '#FFB040', '#FFFFFF')[$rnd.Next(0, 3)])
                PixRect $g $c $x $y 1 1; PixRect $g (C '#FF9030' 150) ($x - $dx) ($y + 1) 1 1; PixRect $g (C '#FF6010' 90) ($x - 2 * $dx) ($y + 2) 1 1
            }
        }
    }
}

# the effect in a round patch behind the head (not the whole window): its own ground colour, the pattern, a ring
# how solid the patch is (0.5: half see-through)
$patchAlpha = 0.5
$bgLook = @{
    flames = @('#3A0804', '#FF8A20'); frost = @('#1E4A7A', '#C8F0FF'); bubbles = @('#C87A28', '#FFF0C0'); void = @('#14061E', '#C040FF')
    lightning = @('#101C30', '#B0E0FF'); gold = @('#4A3006', '#FFD040'); smoke = @('#2A2A2A', '#A0A0A0'); spores = @('#1A2A12', '#8ED060'); sparks = @('#2A1C10', '#FFB040')
    hearts = @('#5A1424', '#FF8AA0'); water = @('#0C3A6A', '#80D0FF'); leaves = @('#1E3A14', '#7AC048'); stars = @('#0E1430', '#FFF4B0'); runes = @('#24104A', '#C0A0FF')
}
function BgPatch($g, [string]$kind, [int]$seed) {
    $look = $bgLook[$kind]
    $x0 = 28; $y0 = 25; $d = 72
    # drawn on its own, then laid on the card half see-through ($patchAlpha)
    $pb = New-Object Drawing.Bitmap 128, 176
    $pgr = NewGraphics $pb
    $path = New-Object Drawing.Drawing2D.GraphicsPath; $path.AddEllipse($x0, $y0, $d, $d)
    $pgr.SetClip($path)
    $b = New-Object Drawing.SolidBrush (C $look[0]); $pgr.FillEllipse($b, $x0, $y0, $d, $d); $b.Dispose()
    BgFx $pgr $kind $seed
    $pgr.ResetClip()
    $pen = New-Object Drawing.Pen (C $look[1] 230), 2; $pgr.DrawEllipse($pen, $x0, $y0, $d, $d); $pen.Dispose()
    $pgr.Dispose(); $path.Dispose()
    $cm = New-Object Drawing.Imaging.ColorMatrix; $cm.Matrix33 = $patchAlpha
    $ia = New-Object Drawing.Imaging.ImageAttributes; $ia.SetColorMatrix($cm)
    $g.DrawImage($pb, (New-Object Drawing.Rectangle 0, 0, 128, 176), 0, 0, 128, 176, [Drawing.GraphicsUnit]::Pixel, $ia)
    $pb.Dispose()
}
# a head with its own look
function HeadFx([string]$t, $fx, [int]$w = 8, [int]$h = 8, [int]$d = 8) { $b = Head $t $w $h $d; $b.fx = $fx; $b.face = @($d, $d, $w, $h); $b }

$Z = 'entity\zombie\'; $S = 'entity\skeleton\'
$cards = [ordered]@{
    zombie        = @{ kind = 'hostile'; props = @(@{ f = @(@{ t = 'item\rotten_flesh.png' }); x = 101; y = 58; s = 2 }); boxes = @((Head "${Z}zombie.png")) }
    husk          = @{ kind = 'hostile'; sky = @('#F4DC98', '#C89A50'); props = @(@{ f = @(@{ t = 'item\leather.png' }); x = 101; y = 58; s = 2 }); boxes = @((Head "${Z}husk.png")) }
    drowned       = @{ kind = 'hostile'; sky = @('#7CC8E8', '#2A6A9A'); props = @(@{ f = @(@{ t = 'item\trident.png' }); x = 101; y = 58; s = 2 }); boxes = @((Head "${Z}drowned.png"), (Bx "${Z}drowned_outer_layer.png" 32 0 8 8 8 0 0 0 @{ i = 0.5 })) }
    skeleton      = @{ kind = 'hostile'; props = @(@{ f = @(@{ t = 'item\bow.png' }); x = 101; y = 58; s = 2 }, @{ f = @(@{ t = 'item\bone.png' }); x = 27; y = 64; s = 1.5 }); boxes = @((Head "${S}skeleton.png")) }
    stray         = @{ kind = 'hostile'; sky = @('#E8F4FF', '#9CC0DC'); props = @(@{ f = @(@{ t = 'item\snowball.png' }); x = 101; y = 58; s = 2 }, @{ f = @(@{ t = 'item\arrow.png' }); x = 27; y = 64; s = 1.5 }); boxes = @((Head "${S}stray.png"), (Bx "${S}stray_overlay.png" 32 0 8 8 8 0 0 0 @{ i = 0.5 })) }
    creeper       = @{ kind = 'hostile'; props = @(@{ f = @(@{ t = 'item\gunpowder.png' }); x = 101; y = 58; s = 2 }); boxes = @((Head 'entity\creeper\creeper.png')) }
    spider        = @{ kind = 'hostile'; props = @(@{ f = @(@{ t = 'item\string.png' }); x = 101; y = 58; s = 2 }, @{ f = @(@{ t = 'item\spider_eye.png' }); x = 27; y = 64; s = 1.5 }); boxes = @(
        (Bx 'entity\spider\spider.png' 0 12 10 8 12 -1 -1 -12), (Bx 'entity\spider\spider.png' 0 0 6 6 6 1 0 -4),
        (Bx 'entity\spider\spider.png' 32 4 8 8 8 0 -1 0), (Bx 'entity\spider\spider_eyes.png' 32 4 8 8 8 0 -1 0 @{ glow = 1 })) }
    enderman      = @{ kind = 'hostile'; props = @(@{ f = @(@{ t = 'block\grass_block_side.png' }); x = 101; y = 58; s = 2 }); boxes = @((Head 'entity\enderman\enderman.png'), (Bx 'entity\enderman\enderman_eyes.png' 0 0 8 8 8 0 0 0 @{ glow = 1 })) }
    slime         = @{ kind = 'hostile'; props = @(@{ f = @(@{ t = 'item\slime_ball.png' }); x = 101; y = 58; s = 2 }); boxes = @(
        (Bx 'entity\slime\slime.png' 0 16 6 6 6 1 1 1), (Bx 'entity\slime\slime.png' 32 0 2 2 2 1 4 6.2), (Bx 'entity\slime\slime.png' 32 4 2 2 2 5 4 6.2),
        (Bx 'entity\slime\slime.png' 32 8 1 1 1 4 2 6.2), (Bx 'entity\slime\slime.png' 0 0 8 8 8 0 0 0 @{ a = 0.85 })) }
    witch         = @{ kind = 'hostile'; props = @(@{ f = @(@{ t = 'item\cauldron.png' }); x = 101; y = 58; s = 2 }); boxes = @(
        (Head 'entity\witch\witch.png' 8 10 8), (Bx 'entity\witch\witch.png' 24 0 2 4 2 3 1 8),
        (Bx 'entity\witch\witch.png' 0 64 10 2 10 -1 9.5 -1), (Bx 'entity\witch\witch.png' 0 76 7 4 7 0.5 11.5 0.5),
        (Bx 'entity\witch\witch.png' 0 87 4 4 4 2 15.5 2), (Bx 'entity\witch\witch.png' 0 95 1 2 1 3.5 19.5 3.5)) }
    blaze         = @{ kind = 'hostile'; props = @(@{ f = @(@{ t = 'item\blaze_rod.png' }); x = 101; y = 58; s = 2 }); boxes = @(
        (Bx 'entity\blaze\blaze.png' 0 16 2 8 2 -4 -7 -3), (Bx 'entity\blaze\blaze.png' 0 16 2 8 2 10 -7 -3), (Bx 'entity\blaze\blaze.png' 0 16 2 8 2 3 -6 -5),
        (Bx 'entity\blaze\blaze.png' 0 16 2 8 2 -5 -9 5),
        (Head 'entity\blaze\blaze.png'),
        (Bx 'entity\blaze\blaze.png' 0 16 2 8 2 11 -9 5), (Bx 'entity\blaze\blaze.png' 0 16 2 8 2 3 -11 11)) }
    # (26.3's ghast texture is 128 x 64: its body's faces are 32 x 32, its tentacles in the top-left corner)
    ghast         = @{ kind = 'hostile'; props = @(@{ f = @(@{ t = 'item\fire_charge.png' }); x = 101; y = 58; s = 2 }, @{ f = @(@{ t = 'item\ghast_tear.png' }); x = 27; y = 64; s = 1.5 }); boxes = @(
        (Bx 'entity\ghast\ghast.png' 0 0 4 18 4 3 -18 26), (Bx 'entity\ghast\ghast.png' 0 0 4 14 4 14 -14 27), (Bx 'entity\ghast\ghast.png' 0 0 4 20 4 25 -20 26),
        (Head 'entity\ghast\ghast.png' 32 32 32)) }
    piglin        = @{ kind = 'hostile'; props = @(@{ f = @(@{ t = 'item\golden_sword.png' }); x = 101; y = 58; s = 2 }); boxes = @(
        (Head 'entity\piglin\piglin.png' 10 8 8), (Bx 'entity\piglin\piglin.png' 31 1 4 4 1 3 0 8),
        (Bx 'entity\piglin\piglin.png' 2 4 1 2 1 2 0 8), (Bx 'entity\piglin\piglin.png' 2 0 1 2 1 7 0 8),
        (Bx 'entity\piglin\piglin.png' 39 6 1 5 4 10 2 2)) }
    pillager      = @{ kind = 'hostile'; props = @(@{ f = @(@{ t = 'item\crossbow_standby.png' }); x = 101; y = 58; s = 2 }, @{ f = @(@{ t = 'item\arrow.png' }); x = 27; y = 64; s = 1.5 }); boxes = @((Head 'entity\illager\pillager.png' 8 10 8), (Bx 'entity\illager\pillager.png' 24 0 2 4 2 3 1 8)) }
    pig           = @{ kind = 'passive'; props = @(@{ f = @(@{ t = 'item\carrot.png' }); x = 101; y = 58; s = 2 }); boxes = @((Head 'entity\pig\pig_temperate.png'), (Bx 'entity\pig\pig_temperate.png' 16 16 4 3 1 2 1 8)) }
    cow           = @{ kind = 'passive'; props = @(@{ f = @(@{ t = 'item\wheat.png' }); x = 101; y = 58; s = 2 }); boxes = @((Head 'entity\cow\cow_temperate.png' 8 8 6), (Bx 'entity\cow\cow_temperate.png' 22 0 1 3 1 -1 7 2), (Bx 'entity\cow\cow_temperate.png' 22 0 1 3 1 8 7 2)) }
    sheep         = @{ kind = 'passive'; props = @(@{ f = @(@{ t = 'block\white_wool.png' }); x = 101; y = 58; s = 2 }, @{ f = @(@{ t = 'item\shears.png' }); x = 27; y = 64; s = 1.5 }); boxes = @((Bx 'entity\sheep\sheep_wool.png' 0 0 6 6 6 0 0 0 @{ i = 0.6 }), (Bx 'entity\sheep\sheep.png' 0 0 6 6 8 0 0 6.6 @{ gd = 1.6 })) }
    chicken       = @{ kind = 'passive'; props = @(@{ f = @(@{ t = 'item\egg.png' }); x = 101; y = 58; s = 2 }, @{ f = @(@{ t = 'item\feather.png' }); x = 27; y = 64; s = 1.5 }); boxes = @((Head 'entity\chicken\chicken_temperate.png' 4 6 3), (Bx 'entity\chicken\chicken_temperate.png' 14 0 4 2 2 0 2 3), (Bx 'entity\chicken\chicken_temperate.png' 14 4 2 2 2 1 0 3)) }
    iron_golem    = @{ kind = 'neutral'; props = @(@{ f = @(@{ t = 'block\poppy.png' }); x = 101; y = 58; s = 2 }); boxes = @((Head 'entity\iron_golem\iron_golem.png' 8 10 8), (Bx 'entity\iron_golem\iron_golem.png' 24 0 2 4 2 3 0 8)) }
    chest         = @{ kind = 'block'; boxes = @((Bx 'entity\chest\normal.png' 0 19 14 10 14 0 0 0), (Bx 'entity\chest\normal.png' 0 0 14 5 14 0 9 0), (Bx 'entity\chest\normal.png' 0 0 2 4 1 6 7 14)) }
    ender_chest   = @{ kind = 'block'; boxes = @((Bx 'entity\chest\ender.png' 0 19 14 10 14 0 0 0), (Bx 'entity\chest\ender.png' 0 0 14 5 14 0 9 0), (Bx 'entity\chest\ender.png' 0 0 2 4 1 6 7 14)) }
    shulker_box   = @{ kind = 'block'; props = @(@{ f = @(@{ t = 'item\iron_ingot.png' }); x = 101; y = 58; s = 2 }, @{ f = @(@{ t = 'item\gold_ingot.png' }); x = 27; y = 64; s = 1.5 }); boxes = @((Bx 'entity\shulker\shulker_purple.png' 0 28 16 8 16 0 0 0), (Bx 'entity\shulker\shulker_purple.png' 0 0 16 12 16 0 4 0)) }
    tnt           = @{ kind = 'block'; props = @(@{ f = @(@{ t = 'item\flint_and_steel.png' }); x = 101; y = 58; s = 2 }); boxes = @((Blk 'tnt_top' 'tnt_side' 'tnt_side')) }
    crafting_table = @{ kind = 'block'; boxes = @((Blk 'crafting_table_top' 'crafting_table_front' 'crafting_table_side')) }
    # the spells: potions, drawn flat (their item texture, the liquid tinted)
    potion_of_healing        = @{ kind = 'spell'; props = @(@{ f = @(@{ t = 'item\glistering_melon_slice.png' }); x = 101; y = 58; s = 2 }); flat = @(@{ t = 'item\potion_overlay.png'; tint = '#F82423' }, @{ t = 'item\potion.png' }) }
    splash_potion_of_harming = @{ kind = 'spell'; props = @(@{ f = @(@{ t = 'item\fermented_spider_eye.png' }); x = 101; y = 58; s = 2 }); flat = @(@{ t = 'item\potion_overlay.png'; tint = '#6A1A18' }, @{ t = 'item\splash_potion.png' }) }
    potion_of_strength       = @{ kind = 'spell'; props = @(@{ f = @(@{ t = 'item\blaze_powder.png' }); x = 101; y = 58; s = 2 }); flat = @(@{ t = 'item\potion_overlay.png'; tint = '#FFC700' }, @{ t = 'item\potion.png' }) }
    potion_of_swiftness      = @{ kind = 'spell'; props = @(@{ f = @(@{ t = 'item\sugar.png' }); x = 101; y = 58; s = 2 }); flat = @(@{ t = 'item\potion_overlay.png'; tint = '#33EBFF' }, @{ t = 'item\potion.png' }) }
    # â”€â”€ the Rares: a foil frame, a night sky with `aura` glowing behind them, holographic shine (DrawCard) â”€â”€
    charged_creeper = @{ kind = 'hostile'; aura = '#5AA8FF'; epic = 'charged_creeper.png'; crop = @(0, 0, 330, 460); boxes = @((Head 'entity\creeper\creeper.png'), (Bx 'entity\creeper\creeper_armor.png' 0 0 8 8 8 0 0 0 @{ i = 0.9; a = 0.8; glow = 1 })) }
    spider_jockey   = @{ kind = 'hostile'; aura = '#FF5050'; boxes = @(
        (Bx 'entity\spider\spider.png' 0 12 10 8 12 -1 -1 -12), (Bx 'entity\spider\spider.png' 0 0 6 6 6 1 0 -4),
        (Bx 'entity\spider\spider.png' 32 4 8 8 8 0 -1 0), (Bx 'entity\spider\spider_eyes.png' 32 4 8 8 8 0 -1 0 @{ glow = 1 }),
        (Bx "${S}skeleton.png" 0 0 8 8 8 0 7 -10)) }
    chicken_jockey  = @{ kind = 'hostile'; aura = '#FFE070'; boxes = @(
        (Bx "${Z}zombie.png" 0 0 8 8 8 -2 5 -8),
        (Head 'entity\chicken\chicken_temperate.png' 4 6 3), (Bx 'entity\chicken\chicken_temperate.png' 14 0 4 2 2 0 2 3), (Bx 'entity\chicken\chicken_temperate.png' 14 4 2 2 2 1 0 3)) }
    wither_skeleton = @{ kind = 'hostile'; aura = '#B080E0'; boxes = @((Head "${S}wither_skeleton.png")) }
    evoker          = @{ kind = 'hostile'; props = @(@{ f = @(@{ t = 'item\enchanted_book.png' }); x = 101; y = 58; s = 2 }); aura = '#C090FF'; boxes = @((Head 'entity\illager\evoker.png' 8 10 8), (Bx 'entity\illager\evoker.png' 24 0 2 4 2 3 1 8)) }
    ravager         = @{ kind = 'hostile'; aura = '#FFA060'; boxes = @((Bx 'entity\illager\ravager.png' 0 36 16 3 16 0 -3 0), (Head 'entity\illager\ravager.png' 16 20 16)) }
    piglin_brute    = @{ kind = 'hostile'; aura = '#FFB020'; boxes = @(
        (Head 'entity\piglin\piglin_brute.png' 10 8 8), (Bx 'entity\piglin\piglin_brute.png' 31 1 4 4 1 3 0 8),
        (Bx 'entity\piglin\piglin_brute.png' 2 4 1 2 1 2 0 8), (Bx 'entity\piglin\piglin_brute.png' 2 0 1 2 1 7 0 8)) }
    elder_guardian  = @{ kind = 'hostile'; aura = '#60E0C8'; boxes = @((Bx 'entity\guardian\guardian_elder.png' 0 28 2 12 12 -2 0 2), (Head 'entity\guardian\guardian_elder.png' 12 12 16), (Bx 'entity\guardian\guardian_elder.png' 16 40 12 2 12 0 12 2), (Bx 'entity\guardian\guardian_elder.png' 0 28 2 12 12 12 0 2), (Bx 'entity\guardian\guardian_elder.png' 8 0 2 2 1 5 5 16)) }
    snow_golem      = @{ kind = 'neutral'; aura = '#A0E0FF'; boxes = @((BlkAt 'snow' 'snow' 'snow' 14 14 14 0 0 0), (BlkAt 'pumpkin_top' 'carved_pumpkin' 'pumpkin_side' 11 11 11 1.5 14 1.5)) }
    mooshroom       = @{ kind = 'passive'; aura = '#FF6A6A'; boxes = @((Head 'entity\cow\mooshroom_red.png' 8 8 6), (Bx 'entity\cow\mooshroom_red.png' 22 0 1 3 1 -1 7 2), (Bx 'entity\cow\mooshroom_red.png' 22 0 1 3 1 8 7 2)) }
    totem_of_undying = @{ kind = 'block'; aura = '#FFE060'; flat = @(@{ t = 'item\totem_of_undying.png' }) }
    beacon          = @{ kind = 'block'; aura = '#80F0FF'; beam = 1; boxes = @(
        (BlkAt 'obsidian' 'obsidian' 'obsidian' 16 4 16 0 0 0), (BlkAt 'beacon' 'beacon' 'beacon' 8 8 8 4 4 4),
        (BlkAt 'glass' 'glass' 'glass' 16 13 16 0 4 0 0.6)) }
    respawn_anchor  = @{ kind = 'block'; aura = '#B050FF'; boxes = @((BlkAt 'respawn_anchor_top' 'respawn_anchor_side4' 'respawn_anchor_side4' 16 16 16 0 0 0)) }
    enchanted_golden_apple = @{ kind = 'spell'; aura = '#FF60E0'; flat = @(@{ t = 'item\golden_apple.png' }) }
    lingering_poison = @{ kind = 'spell'; aura = '#70C040'; flat = @(@{ t = 'item\potion_overlay.png'; tint = '#87A363' }, @{ t = 'item\splash_potion.png' }) }
    netherite_sword = @{ kind = 'spell'; aura = '#FF7A40'; flat = @(@{ t = 'item\netherite_sword.png' }) }
    # â”€â”€ the Epics: the user's art (tools/epic_art/<file>), its crop (x, y, w, h: a 120 x 168 shape), pixelated full art â”€â”€
    steve           = @{ kind = 'neutral'; epic = 'steve.png'; crop = @(100, 11, 165, 231) }
    weeping_shrine  = @{ kind = 'block'; epic = 'weeping_shrine.png'; crop = @(55, 114, 280, 392) }
    herobrine       = @{ kind = 'spell'; epic = 'herobrine.png'; crop = @(46, 0, 368, 514) }
    ender_dragon    = @{ kind = 'hostile'; epic = 'ender_dragon.png'; crop = @(108, 38, 328, 459); bits = 16 }
    brawler         = @{ kind = 'neutral'; epic = 'brawler.png'; crop = @(68, 0, 353, 494) }
    # Miner Glory's Epics (the user's art)
    the_wither      = @{ kind = 'hostile'; epic = 'the_wither.png'; crop = @(176, 60, 421, 590) }
    pigbat          = @{ kind = 'neutral'; epic = 'pigbat.png'; crop = @(215, 20, 371, 520) }
    old_creeper     = @{ kind = 'hostile'; epic = 'old_creeper.png'; crop = @(130, 0, 400, 560) }
    mountain_goat   = @{ kind = 'passive'; epic = 'mountain_goat.png'; crop = @(45, 0, 421, 590) }
    bring_the_night = @{ kind = 'spell'; epic = 'bring_the_night.png'; crop = @(110, 32, 420, 588) }
    gentle_enderman = @{ kind = 'neutral'; epic = 'gentle_enderman.png'; crop = @(95, 60, 383, 536) }
    sword_in_the_stone = @{ kind = 'block'; epic = 'sword_in_the_stone.png'; crop = @(152, 22, 496, 695) }
    home_sweet_home = @{ kind = 'block'; epic = 'home_sweet_home.png'; crop = @(150, 150, 379, 530) }
    sculk_horror    = @{ kind = 'hostile'; epic = 'sculk_horror.png'; crop = @(276, 0, 1380, 1932) }
    # the Secret Rares: the art, barely touched (bits 32), in a rainbow frame
    ssp_burning_skull    = @{ kind = 'art'; secret = $true; epic = 'ssp_burning_skull.png'; crop = @(150, 10, 418, 585); bits = 32 }
    ssp_overworld_sunset = @{ kind = 'art'; secret = $true; epic = 'ssp_overworld_sunset.png'; crop = @(68, 25, 421, 590); bits = 32 }
    ssp_the_miner        = @{ kind = 'art'; secret = $true; epic = 'ssp_the_miner.png'; crop = @(88, 80, 328, 459); bits = 32 }
    ssp_end_awaits  = @{ kind = 'art'; secret = $true; epic = 'ssp_end_awaits.png'; crop = @(200, 0, 1380, 1932); bits = 32 }
    ssp_deep_light  = @{ kind = 'art'; secret = $true; epic = 'ssp_deep_light.png'; crop = @(115, 10, 371, 520); bits = 32 }
    ssp_note_block  = @{ kind = 'art'; secret = $true; epic = 'ssp_note_block.png'; crop = @(160, 20, 428, 595); bits = 32 }
    # Set 3, End Stone (set mark: an End Stone block)
    endermite       = @{ kind = 'hostile'; sky = @('#F2EEC0', '#BEB27A'); props = @(@{ f = @(@{ t = 'block\end_stone.png' }); x = 101; y = 58; s = 2 }); boxes = @((Bx 'entity\endermite\endermite.png' 0 18 1 2 1 2.5 0 -4.5), (Bx 'entity\endermite\endermite.png' 0 14 3 3 1 1.5 0 -3.5),
        (Bx 'entity\endermite\endermite.png' 0 5 6 4 5 0 0 -2.5), (Bx 'entity\endermite\endermite.png' 0 0 4 3 2 1 0 2.5)) }
    drunk_creeper   = @{ kind = 'hostile'; tilt = 18; props = @(@{ f = @(@{ t = 'item\potion_overlay.png'; tint = '#E8A030' }, @{ t = 'item\potion.png' }); x = 101; y = 58; s = 2 }, @{ f = @(@{ t = 'item\potion_overlay.png'; tint = '#E8A030' }, @{ t = 'item\potion.png' }); x = 27; y = 64; s = 1.5 }); boxes = @((Head 'entity\creeper\creeper.png')) }
    shulker         = @{ kind = 'hostile'; props = @(@{ f = @(@{ t = 'item\shulker_shell.png' }); x = 101; y = 58; s = 2 }); boxes = @((Bx 'entity\shulker\shulker.png' 0 28 16 8 16 0 0 0), (Bx 'entity\shulker\shulker.png' 0 52 6 6 6 5 7 5), (Bx 'entity\shulker\shulker.png' 0 0 16 12 16 0 12 0)) }
    void_walker     = @{ kind = 'hostile'; sky = @('#3A1858', '#0E0618'); props = @(@{ f = @(@{ t = 'item\ender_pearl.png' }); x = 101; y = 58; s = 2 }); boxes = @((Head 'entity\enderman\enderman.png'), (Bx 'entity\enderman\enderman_eyes.png' 0 0 8 8 8 0 0 0 @{ glow = 1 })) }
    lost_villager   = @{ kind = 'passive'; props = @(@{ f = @(@{ t = 'item\compass_00.png' }); x = 101; y = 58; s = 2 }, @{ f = @(@{ t = 'item\emerald.png' }); x = 27; y = 64; s = 1.5 }); boxes = @((Head 'entity\villager\villager.png' 8 10 8), (Bx 'entity\villager\villager.png' 24 0 2 4 2 3 1 8)) }
    scrapper        = @{ kind = 'neutral'; props = @(@{ f = @(@{ t = 'item\iron_ingot.png' }); x = 101; y = 58; s = 2 }, @{ f = @(@{ t = 'item\iron_nugget.png' }); x = 27; y = 64; s = 1.5 }); boxes = @((Head 'entity\piglin\piglin.png' 10 8 8), (Bx 'entity\piglin\piglin.png' 31 1 4 4 1 3 0 8)) }
    potion_of_leaping = @{ kind = 'spell'; props = @(@{ f = @(@{ t = 'item\rabbit_foot.png' }); x = 101; y = 58; s = 2 }); flat = @(@{ t = 'item\potion_overlay.png'; tint = '#22FF4C' }, @{ t = 'item\potion.png' }) }
    chorus_fruit    = @{ kind = 'spell'; flat = @(@{ t = 'item\chorus_fruit.png' }) }
    ender_pearl     = @{ kind = 'spell'; flat = @(@{ t = 'item\ender_pearl.png' }) }
    eye_of_ender    = @{ kind = 'spell'; props = @(@{ f = @(@{ t = 'block\end_portal_frame_top.png' }); x = 101; y = 58; s = 2 }); flat = @(@{ t = 'item\ender_eye.png' }) }
    splash_regeneration = @{ kind = 'spell'; props = @(@{ f = @(@{ t = 'item\ghast_tear.png' }); x = 101; y = 58; s = 2 }); flat = @(@{ t = 'item\potion_overlay.png'; tint = '#CD5CAB' }, @{ t = 'item\splash_potion.png' }) }
    golden_carrot_feast = @{ kind = 'spell'; flat = @(@{ t = 'item\golden_carrot.png' }) }
    end_rod         = @{ kind = 'block'; aura = '#FFF0C0'; boxes = @(@{ top = 'block\end_rod.png'; front = 'block\end_rod.png'; side = 'block\end_rod.png'; tr = @(2, 2, 4, 4); fr = @(2, 6, 4, 1); sr = @(2, 6, 4, 1); w = 6; h = 1; d = 6; x = 0; y = 0; z = 0 }, @{ top = 'block\end_rod.png'; front = 'block\end_rod.png'; side = 'block\end_rod.png'; tr = @(0, 0, 2, 2); fr = @(0, 0, 2, 16); sr = @(0, 0, 2, 16); w = 2; h = 16; d = 2; x = 2; y = 1; z = 2; glow = 1 }) }
    purpur_pillar   = @{ kind = 'block'; props = @(@{ f = @(@{ t = 'item\chorus_fruit.png' }); x = 101; y = 58; s = 2 }); boxes = @((Blk 'purpur_pillar_top' 'purpur_pillar_side' 'purpur_pillar_side')) }
    pillager_scout  = @{ kind = 'hostile'; sky = @('#F8C890', '#B86A48'); props = @(@{ f = @(@{ t = 'item\spyglass.png' }); x = 101; y = 58; s = 2 }, @{ f = @(@{ t = 'item\map.png' }); x = 27; y = 64; s = 1.5 }); boxes = @((Head 'entity\illager\pillager.png' 8 10 8), (Bx 'entity\illager\pillager.png' 24 0 2 4 2 3 1 8)) }
    shulker_sentry  = @{ kind = 'hostile'; props = @(@{ f = @(@{ t = 'item\spectral_arrow.png' }); x = 101; y = 58; s = 2 }); boxes = @((Bx 'entity\shulker\shulker_red.png' 0 28 16 8 16 0 0 0), (Bx 'entity\shulker\shulker_red.png' 0 52 6 6 6 5 7 5), (Bx 'entity\shulker\shulker_red.png' 0 0 16 12 16 0 12 0)) }
    copycat         = @{ kind = 'neutral'; props = @(@{ f = @(@{ t = 'item\bow.png' }); x = 101; y = 58; s = 2 }); sky = @('#C8B8F0', '#8070B8'); boxes = @((Bx 'entity\illager\illusioner.png' 0 0 8 10 8 -11 0 -7 @{ a = 0.45 }), (Bx 'entity\illager\illusioner.png' 24 0 2 4 2 -8 1 1 @{ a = 0.45 }),
        (Head 'entity\illager\illusioner.png' 8 10 8), (Bx 'entity\illager\illusioner.png' 24 0 2 4 2 3 1 8)) }
    tsunami         = @{ kind = 'spell'; sky = @('#A0E0FF', '#3080C0'); props = @(@{ f = @(@{ t = 'item\cod.png' }); x = 101; y = 58; s = 2 }, @{ f = @(@{ t = 'item\pufferfish.png' }); x = 27; y = 64; s = 1.5 }); flat = @(@{ t = 'item\water_bucket.png' }) }
    milk_bucket     = @{ kind = 'spell'; flat = @(@{ t = 'item\milk_bucket.png' }) }
    levitation      = @{ kind = 'spell'; flat = @(@{ t = 'item\shulker_shell.png' }) }
    elytra          = @{ kind = 'spell'; flat = @(@{ t = 'item\elytra.png' }) }
    end_crystal     = @{ kind = 'block'; flat = @(@{ t = 'item\end_crystal.png' }) }
    bed             = @{ kind = 'block'; boxes = @((BlkAt 'red_bed_head_up' 'red_bed_foot_south' 'red_bed_head_east' 16 9 16 0 0 0)) }
    piglin_thief    = @{ kind = 'hostile'; props = @(@{ f = @(@{ t = 'item\gold_ingot.png' }); x = 101; y = 58; s = 2 }, @{ f = @(@{ t = 'item\gold_nugget.png' }); x = 27; y = 64; s = 1.5 }); aura = '#FFD040'; boxes = @((Head 'entity\piglin\piglin.png' 10 8 8), (Bx 'entity\piglin\piglin.png' 31 1 4 4 1 3 0 8)) }
    vampire_bat     = @{ kind = 'hostile'; props = @(@{ f = @(@{ t = 'item\redstone.png' }); x = 101; y = 58; s = 2 }, @{ f = @(@{ t = 'item\redstone.png' }); x = 27; y = 64; s = 1.5 }); aura = '#FF3040'; boxes = @((Bx 'entity\bat\bat.png' 0 7 4 3 2 0 0 0), (Bx 'entity\bat\bat.png' 1 15 1 2 1 0 3 1), (Bx 'entity\bat\bat.png' 1 15 1 2 1 3 3 1)) }
    wandering_trader = @{ kind = 'neutral'; props = @(@{ f = @(@{ t = 'item\lead.png' }); x = 101; y = 58; s = 2 }); aura = '#60A0FF'; boxes = @((Head 'entity\wandering_trader\wandering_trader.png' 8 10 8), (Bx 'entity\wandering_trader\wandering_trader.png' 24 0 2 4 2 3 1 8)) }
    mad_brewer      = @{ kind = 'neutral'; props = @(@{ f = @(@{ t = 'item\brewing_stand.png' }); x = 27; y = 64; s = 2 }, @{ f = @(@{ t = 'item\potion_overlay.png'; tint = '#B040FF' }, @{ t = 'item\splash_potion.png' }); x = 101; y = 58; s = 2 }); aura = '#B060FF'; boxes = @(
        (Head 'entity\witch\witch.png' 8 10 8), (Bx 'entity\witch\witch.png' 24 0 2 4 2 3 1 8),
        (Bx 'entity\witch\witch.png' 0 64 10 2 10 -1 9.5 -1), (Bx 'entity\witch\witch.png' 0 76 7 4 7 0.5 11.5 0.5),
        (Bx 'entity\witch\witch.png' 0 87 4 4 4 2 15.5 2), (Bx 'entity\witch\witch.png' 0 95 1 2 1 3.5 19.5 3.5)) }
    dragon_egg      = @{ kind = 'block'; aura = '#C060FF'; boxes = @((BlkAt 'dragon_egg' 'dragon_egg' 'dragon_egg' 12 2 12 2 0 2), (BlkAt 'dragon_egg' 'dragon_egg' 'dragon_egg' 14 2 14 1 2 1), (BlkAt 'dragon_egg' 'dragon_egg' 'dragon_egg' 16 4 16 0 4 0), (BlkAt 'dragon_egg' 'dragon_egg' 'dragon_egg' 14 3 14 1 8 1), (BlkAt 'dragon_egg' 'dragon_egg' 'dragon_egg' 12 2 12 2 11 2), (BlkAt 'dragon_egg' 'dragon_egg' 'dragon_egg' 10 2 10 3 13 3), (BlkAt 'dragon_egg' 'dragon_egg' 'dragon_egg' 8 1 8 4 15 4), (BlkAt 'dragon_egg' 'dragon_egg' 'dragon_egg' 6 1 6 5 16 5)) }
    void            = @{ kind = 'spell'; aura = '#5020A0'; boxes = @((BlkAt 'crying_obsidian' 'crying_obsidian' 'crying_obsidian' 6 6 6 -14 14 0 0.35), (BlkAt 'end_stone' 'end_stone' 'end_stone' 8 8 8 12 10 -4 0.6), (BlkAt 'obsidian' 'obsidian' 'obsidian' 10 10 10 -2 -6 2)) }
    dragons_breath  = @{ kind = 'spell'; aura = '#FF60D0'; flat = @(@{ t = 'item\dragon_breath.png' }) }
    endermite_swarm = @{ kind = 'spell'; aura = '#E0A0FF'; boxes = @(
        (Bx 'entity\endermite\endermite.png' 0 5 6 4 5 -8 0 -8 @{ glow = 1 }), (Bx 'entity\endermite\endermite.png' 0 0 4 3 2 -7 0 -3 @{ glow = 1 }),
        (Bx 'entity\endermite\endermite.png' 0 5 6 4 5 8 0 -6 @{ glow = 1 }), (Bx 'entity\endermite\endermite.png' 0 0 4 3 2 9 0 -1 @{ glow = 1 }),
        (Bx 'entity\endermite\endermite.png' 0 5 6 4 5 0 0 0 @{ glow = 1 }), (Bx 'entity\endermite\endermite.png' 0 0 4 3 2 1 0 5 @{ glow = 1 })) }
    ender_chest_heist = @{ kind = 'spell'; props = @(@{ f = @(@{ t = 'item\diamond.png' }); x = 27; y = 64; s = 2 }, @{ f = @(@{ t = 'item\emerald.png' }); x = 101; y = 58; s = 2 }); aura = '#30D0A0'; boxes = @((Bx 'entity\chest\ender.png' 0 19 14 10 14 0 0 0), (Bx 'entity\chest\ender.png' 0 0 14 5 14 0 13 -3), (Bx 'entity\chest\ender.png' 0 0 2 4 1 6 7 14)) }
    undying_captain = @{ kind = 'hostile'; epic = 'undying_captain.png'; crop = @(122, 0, 440, 616) }
    llama_caravan   = @{ kind = 'neutral'; epic = 'llama_caravan.png'; crop = @(60, 190, 300, 420) }
    skeleton_trap   = @{ kind = 'spell'; epic = 'skeleton_trap.png'; crop = @(10, 0, 470, 658) }
    busy_bee        = @{ kind = 'passive'; epic = 'busy_bee.png'; crop = @(125, 0, 260, 364) }
    night_runner    = @{ kind = 'hostile'; epic = 'night_runner.png'; crop = @(80, 0, 420, 588) }
    end_city_looter = @{ kind = 'hostile'; aura = '#E0B0FF'; props = @(@{ f = @(@{ t = 'item\iron_axe.png' }); x = 101; y = 58; s = 2 }, @{ f = @(@{ t = 'item\amethyst_shard.png' }); x = 27; y = 64; s = 1.5 }); boxes = @((Head 'entity\illager\vindicator.png' 8 10 8), (Bx 'entity\illager\vindicator.png' 24 0 2 4 2 3 1 8)) }
    chorus_plant    = @{ kind = 'block'; aura = '#D0A0FF'; boxes = @((BlkAt 'chorus_plant' 'chorus_plant' 'chorus_plant' 6 8 6 5 0 5), (BlkAt 'chorus_plant' 'chorus_plant' 'chorus_plant' 6 6 6 -1 6 5), (BlkAt 'chorus_plant' 'chorus_plant' 'chorus_plant' 6 6 6 5 8 5), (BlkAt 'chorus_flower' 'chorus_flower' 'chorus_flower' 6 6 6 5 14 5), (BlkAt 'chorus_flower' 'chorus_flower' 'chorus_flower' 5 5 5 -1 12 5.5)) }
    gravity_flip    = @{ kind = 'spell'; aura = '#80C0FF'; tilt = 180; props = @(@{ f = @(@{ t = 'item\feather.png' }); x = 101; y = 58; s = 2 }, @{ f = @(@{ t = 'item\feather.png' }); x = 27; y = 64; s = 1.5 }); flat = @(@{ t = 'item\phantom_membrane.png' }) }
    exile           = @{ kind = 'spell'; aura = '#40E0B0'; boxes = @((Blk 'end_portal_frame_top' 'end_portal_frame_side' 'end_portal_frame_side')) }
    echo_shard      = @{ kind = 'spell'; aura = '#30A0C0'; props = @(@{ f = @(@{ t = 'item\recovery_compass_00.png' }); x = 101; y = 58; s = 2 }, @{ f = @(@{ t = 'item\disc_fragment_5.png' }); x = 27; y = 64; s = 1.5 }); flat = @(@{ t = 'item\echo_shard.png' }) }
    ender_snatch    = @{ kind = 'spell'; epic = 'ender_snatch.png'; crop = @(96, 0, 308, 432) }
    cursed_tome     = @{ kind = 'block'; epic = 'cursed_tome.png'; crop = @(60, 160, 375, 525) }
    ssp_technoblade = @{ kind = 'art'; secret = $true; epic = 'ssp_technoblade.png'; crop = @(132, 80, 410, 574); bits = 32 }
    ssp_chicken_king = @{ kind = 'art'; secret = $true; epic = 'ssp_chicken_king.png'; crop = @(155, 8, 335, 469); bits = 32 }
    ssp_street_jockey = @{ kind = 'art'; secret = $true; epic = 'ssp_street_jockey.png'; crop = @(52, 0, 362, 507); bits = 32 }
    # a token (not in packs: the Evoker summons them)
    vex             = @{ kind = 'hostile'; boxes = @((Head 'entity\illager\vex.png' 5 5 5)) }
    # Set 2, Miner Glory (set mark: a pickaxe)
    silverfish    = @{ kind = 'hostile'; sky = @('#6A6A76', '#2A2A30'); props = @(@{ f = @(@{ t = 'item\flint.png' }); x = 101; y = 58; s = 2 }); boxes = @(
        (Bx 'entity\silverfish\silverfish.png' 0 16 3 3 3 1.5 0 -7), (Bx 'entity\silverfish\silverfish.png' 0 9 6 4 3 0 0 -4),
        (Bx 'entity\silverfish\silverfish.png' 0 4 4 3 2 1 0 -1.5), (Bx 'entity\silverfish\silverfish.png' 0 0 3 2 2 1.5 0 0.5)) }
    bat           = @{ kind = 'passive'; boxes = @((Bx 'entity\bat\bat.png' 0 7 4 3 2 0 0 0), (Bx 'entity\bat\bat.png' 1 15 1 2 1 0 3 1), (Bx 'entity\bat\bat.png' 1 15 1 2 1 3 3 1)) }
    cave_spider   = @{ kind = 'hostile'; sky = @('#3A4848', '#151818'); props = @(@{ f = @(@{ t = 'block\cobweb.png' }); x = 101; y = 58; s = 2 }); boxes = @(
        (Bx 'entity\spider\cave_spider.png' 0 12 10 8 12 -1 -1 -12), (Bx 'entity\spider\cave_spider.png' 0 0 6 6 6 1 0 -4),
        (Bx 'entity\spider\cave_spider.png' 32 4 8 8 8 0 -1 0), (Bx 'entity\spider\spider_eyes.png' 32 4 8 8 8 0 -1 0 @{ glow = 1 })) }
    axolotl       = @{ kind = 'neutral'; props = @(@{ f = @(@{ t = 'item\axolotl_bucket.png' }); x = 101; y = 58; s = 2 }); boxes = @((Bx 'entity\axolotl\axolotl_lucy.png' 0 11 8 4 10 0 0 -10), (Bx 'entity\axolotl\axolotl_lucy.png' 0 1 8 5 5 0 0 0),
        (Bx 'entity\axolotl\axolotl_lucy.png' 3 37 8 3 0 0 5 2 @{ gd = 0.4 })) }
    goat          = @{ kind = 'neutral'; props = @(@{ f = @(@{ t = 'item\goat_horn.png' }); x = 101; y = 58; s = 2 }); boxes = @((Bx 'entity\goat\goat.png' 49 29 3 6 3 1 0 2), (Bx 'entity\goat\goat.png' 36 29 3 6 3 5 0 2), (Bx 'entity\goat\goat.png' 1 1 9 11 16 0 6 0), (Bx 'entity\goat\goat.png' 35 2 3 10 3 1 0 12), (Bx 'entity\goat\goat.png' 49 2 3 10 3 5 0 12), (Bx 'entity\goat\goat.png' 0 28 11 14 11 -1 4 6), (Bx 'entity\goat\goat.png' 12 55 2 7 2 2 21 17), (Bx 'entity\goat\goat.png' 34 46 5 7 10 2 15 15), (Bx 'entity\goat\goat.png' 12 55 2 7 2 5 21 17)) }
    armadillo     = @{ kind = 'passive'; props = @(@{ f = @(@{ t = 'item\armadillo_scute.png' }); x = 101; y = 58; s = 2 }); boxes = @((Bx 'entity\armadillo\armadillo.png' 0 0 8 8 12 0 0 -10), (Bx 'entity\armadillo\armadillo.png' 43 15 3 5 2 2.5 1 2)) }
    copper_golem  = @{ kind = 'neutral'; props = @(@{ f = @(@{ t = 'item\copper_ingot.png' }); x = 101; y = 58; s = 2 }); boxes = @((Bx 'entity\copper_golem\copper_golem.png' 0 0 8 5 10 0 0 0), (Bx 'entity\copper_golem\copper_golem.png' 56 0 2 4 2 3 5 4)) }
    glow_squid    = @{ kind = 'passive'; props = @(@{ f = @(@{ t = 'item\glow_ink_sac.png' }); x = 101; y = 58; s = 2 }); boxes = @((Bx 'entity\squid\glow_squid.png' 48 0 2 18 2 1 -16 9), (Bx 'entity\squid\glow_squid.png' 48 0 2 18 2 9 -16 9),
        (Bx 'entity\squid\glow_squid.png' 0 0 12 16 12 0 0 0 @{ glow = 1 }), (Bx 'entity\squid\glow_squid.png' 48 0 2 18 2 5 -18 11)) }
    hoglin        = @{ kind = 'hostile'; props = @(@{ f = @(@{ t = 'block\crimson_fungus.png' }); x = 101; y = 58; s = 2 }); boxes = @((Bx 'entity\hoglin\hoglin.png' 10 13 2 9 2 -1.5 -1 8), @{ top = 'entity\hoglin\hoglin.png'; front = 'entity\hoglin\hoglin.png'; side = 'entity\hoglin\hoglin.png'; tr = @(1, 1, 14, 11); fr = @(80, 1, 14, 19); sr = @(1, 27, 6, 14); w = 14; h = 14; d = 11; x = 0; y = 0; z = 0 }, (Bx 'entity\hoglin\hoglin.png' 1 13 2 9 2 13.5 -1 8)) }
    strip_mine    = @{ kind = 'spell'; flat = @(@{ t = 'item\iron_pickaxe.png' }) }
    coal          = @{ kind = 'spell'; flat = @(@{ t = 'item\coal.png' }) }
    raw_iron      = @{ kind = 'spell'; flat = @(@{ t = 'item\raw_iron.png' }) }
    torch         = @{ kind = 'block'; flat = @(@{ t = 'block\torch.png' }) }
    rail          = @{ kind = 'block'; flat = @(@{ t = 'block\rail.png' }) }
    bogged        = @{ kind = 'hostile'; props = @(@{ f = @(@{ t = 'block\red_mushroom.png' }); x = 101; y = 58; s = 2 }, @{ f = @(@{ t = 'item\bow.png' }); x = 27; y = 64; s = 1.5 }); boxes = @((Head "${S}bogged.png"), (Bx "${S}bogged_overlay.png" 0 0 8 8 8 0 0 0 @{ i = 0.5 })) }
    polar_bear    = @{ kind = 'neutral'; props = @(@{ f = @(@{ t = 'item\cod.png' }); x = 101; y = 58; s = 2 }, @{ f = @(@{ t = 'item\salmon.png' }); x = 27; y = 64; s = 1.5 }); boxes = @((Head 'entity\bear\polarbear.png' 7 7 7), (Bx 'entity\bear\polarbear.png' 0 44 5 3 3 1 0 7), (Bx 'entity\bear\polarbear.png' 26 0 2 2 1 -0.5 6 3), (Bx 'entity\bear\polarbear.png' 26 0 2 2 1 5.5 6 3)) }
    smelt         = @{ kind = 'spell'; flat = @(@{ t = 'item\iron_ingot.png' }) }
    cave_in       = @{ kind = 'spell'; boxes = @((BlkAt 'gravel' 'gravel' 'gravel' 16 16 16 0 0 0), (BlkAt 'cobblestone' 'cobblestone' 'cobblestone' 10 10 10 3 16 3), (BlkAt 'gravel' 'gravel' 'gravel' 6 6 6 5 30 5)) }
    furnace       = @{ kind = 'block'; boxes = @((Blk 'furnace_top' 'furnace_front_on' 'furnace_side')) }
    chest_minecart = @{ kind = 'block'; flat = @(@{ t = 'item\chest_minecart.png' }) }
    anvil         = @{ kind = 'block'; boxes = @((BlkAt 'anvil' 'anvil' 'anvil' 12 4 10 2 0 3), (BlkAt 'anvil' 'anvil' 'anvil' 8 5 6 4 4 5), (BlkAt 'anvil_top' 'anvil' 'anvil' 16 6 10 0 9 3)) }
    mob_spawner   = @{ kind = 'block'; boxes = @((Bx 'entity\silverfish\silverfish.png' 0 9 6 4 3 5 4 6), (BlkAt 'spawner' 'spawner' 'spawner' 16 16 16 0 0 0)) }
    campfire      = @{ kind = 'block'; flat = @(@{ t = 'item\campfire.png' }) }
    warden        = @{ kind = 'hostile'; aura = '#30E0E0'; boxes = @((Bx 'entity\warden\warden.png' 44 50 8 28 8 -8 6 2), (Bx 'entity\warden\warden.png' 76 48 6 13 6 0 0 4), (Bx 'entity\warden\warden.png' 0 0 18 21 11 0 13 0), (Bx 'entity\warden\warden.png' 90 11 9 21 0 0 13 11.1 @{ gd = 0.2 }), (Bx 'entity\warden\warden.png' 90 11 9 21 0 9 13 11.1 @{ gd = 0.2 }), (Bx 'entity\warden\warden.png' 76 76 6 13 6 12 0 4), (Bx 'entity\warden\warden.png' 52 32 16 16 0 -15 43 7 @{ gd = 0.2 }), (Bx 'entity\warden\warden.png' 0 32 16 16 10 1 34 2), (Bx 'entity\warden\warden_bioluminescent_layer.png' 0 32 16 16 10 1 34 2 @{ i = 0.02; glow = 1 }), (Bx 'entity\warden\warden.png' 58 0 16 16 0 17 43 7 @{ gd = 0.2 }), (Bx 'entity\warden\warden.png' 0 58 8 28 8 18 6 2)) }
    zoglin        = @{ kind = 'hostile'; aura = '#FF6080'; boxes = @((Bx 'entity\hoglin\zoglin.png' 10 13 2 9 2 -1.5 -1 8), @{ top = 'entity\hoglin\zoglin.png'; front = 'entity\hoglin\zoglin.png'; side = 'entity\hoglin\zoglin.png'; tr = @(1, 1, 14, 11); fr = @(80, 1, 14, 19); sr = @(1, 27, 6, 14); w = 14; h = 14; d = 11; x = 0; y = 0; z = 0 }, (Bx 'entity\hoglin\zoglin.png' 1 13 2 9 2 13.5 -1 8)) }
    creaking      = @{ kind = 'hostile'; aura = '#FF9030'; boxes = @((Bx 'entity\creaking\creaking.png' 0 0 6 10 6 0 0 0), (Bx 'entity\creaking\creaking.png' 0 0 6 10 6 0 0 0 @{ i = 0.01; glow = 1; a = 0.35 })) }
    sniffer       = @{ kind = 'passive'; aura = '#70E0A0'; boxes = @((Bx 'entity\sniffer\sniffer.png' 48 0 1 19 7 -1 -1 0), (Bx 'entity\sniffer\sniffer.png' 8 15 13 18 11 0 0 0), (Bx 'entity\sniffer\sniffer.png' 2 0 1 19 7 13 -1 0), (Bx 'entity\sniffer\sniffer.png' 10 57 13 12 9 0 3 11), (Bx 'entity\sniffer\sniffer.png' 10 45 13 2 9 0 15 11)) }
    breeze        = @{ kind = 'hostile'; aura = '#B0B8FF'; boxes = @((Bx 'entity\breeze\breeze.png' 0 16 2 8 2 -3 -6 3), (Bx 'entity\breeze\breeze.png' 0 16 2 8 2 9 -6 3),
        (Bx 'entity\breeze\breeze.png' 0 0 8 8 8 0 0 0), (Bx 'entity\breeze\breeze.png' 0 16 2 8 2 3 -9 9)) }
    lucky_find    = @{ kind = 'spell'; aura = '#C080FF'; flat = @(@{ t = 'item\enchanted_book.png' }) }
    diamonds      = @{ kind = 'spell'; aura = '#60F0FF'; flat = @(@{ t = 'item\diamond.png' }) }
    efficiency_pickaxe = @{ kind = 'spell'; aura = '#FFE060'; flat = @(@{ t = 'item\diamond_pickaxe.png' }) }
    trial_spawner = @{ kind = 'block'; aura = '#FF9040'; boxes = @((Blk 'trial_spawner_top_active' 'trial_spawner_side_active' 'trial_spawner_side_active')) }
    heavy_core    = @{ kind = 'block'; aura = '#A0A8C0'; boxes = @(@{ top = 'block\heavy_core.png'; front = 'block\heavy_core.png'; side = 'block\heavy_core.png'; tr = @(8, 0, 8, 8); fr = @(0, 0, 8, 8); sr = @(0, 8, 8, 8); w = 8; h = 8; d = 8; x = 0; y = 0; z = 0 }) }
    # the Death Knell Rares (3 Base Set, 3 Miner Glory)
    phantom       = @{ kind = 'hostile'; aura = '#7080FF'; boxes = @((Bx 'entity\phantom\phantom.png' 16 24 13 1 9 -19 1.5 0), (Bx 'entity\phantom\phantom.png' 23 12 6 2 9 -6 1 0),
        (Bx 'entity\phantom\phantom.png' 0 8 5 3 9 0 0 0), (Bx 'entity\phantom\phantom.png' 0 0 7 3 5 -1 0 9), (Bx 'entity\phantom\phantom_eyes.png' 0 0 7 3 5 -1 0 9 @{ i = 0.02; glow = 1 }),
        (Bx 'entity\phantom\phantom.png' 23 12 6 2 9 5 1 0), (Bx 'entity\phantom\phantom.png' 16 24 13 1 9 11 1.5 0)) }
    skeleton_horse = @{ kind = 'neutral'; aura = '#E0E0E0'; boxes = @((Bx 'entity\horse\horse_skeleton.png' 0 35 4 6 7 1 0 0), (Bx 'entity\horse\horse_skeleton.png' 0 13 6 5 7 0 6 0),
        (Bx 'entity\horse\horse_skeleton.png' 0 25 4 5 5 1 6 7), (Bx 'entity\horse\horse_skeleton.png' 19 16 2 3 1 0.5 11 0), (Bx 'entity\horse\horse_skeleton.png' 19 16 2 3 1 3.5 11 0)) }
    guardian      = @{ kind = 'hostile'; aura = '#2050B0'; boxes = @((Bx 'entity\guardian\guardian.png' 0 28 2 12 12 -2 0 2), (Head 'entity\guardian\guardian.png' 12 12 16), (Bx 'entity\guardian\guardian.png' 16 40 12 2 12 0 12 2), (Bx 'entity\guardian\guardian.png' 0 28 2 12 12 12 0 2), (Bx 'entity\guardian\guardian.png' 8 0 2 2 1 5 5 16)) }
    magma_cube    = @{ kind = 'hostile'; aura = '#FF8030'; boxes = @(
        (Bx 'entity\slime\magmacube.png' 32 27 8 1 8 0 0 0), (Bx 'entity\slime\magmacube.png' 32 18 8 1 8 0 1 0), (Bx 'entity\slime\magmacube.png' 32 9 8 1 8 0 2 0), (Bx 'entity\slime\magmacube.png' 32 0 8 1 8 0 3 0),
        (Bx 'entity\slime\magmacube.png' 0 27 8 1 8 0 5.5 0), (Bx 'entity\slime\magmacube.png' 0 18 8 1 8 0 6.5 0), (Bx 'entity\slime\magmacube.png' 0 9 8 1 8 0 7.5 0), (Bx 'entity\slime\magmacube.png' 0 0 8 1 8 0 8.5 0)) }
    allay         = @{ kind = 'passive'; aura = '#60D8FF'; boxes = @((Bx 'entity\allay\allay.png' 16 14 0 5 8 -0.5 -1 -6 @{ gd = 0.3 }), (Bx 'entity\allay\allay.png' 0 10 3 4 2 1 -4 1.5),
        (Bx 'entity\allay\allay.png' 0 0 5 5 5 0 0 0 @{ glow = 1 }), (Bx 'entity\allay\allay.png' 16 14 0 5 8 4.5 -1 -6 @{ gd = 0.3 })) }
    creaking_heart = @{ kind = 'block'; aura = '#FF9030'; boxes = @((Blk 'creaking_heart_top_awake' 'creaking_heart_awake' 'creaking_heart_awake')) }
    # a Base Set Epic added later (last here so no other card's sparkles move)
    guardians_trove = @{ kind = 'hostile'; epic = 'guardians_trove.png'; crop = @(150, 0, 376, 526) }
    unbroken_oak    = @{ kind = 'neutral'; epic = 'unbroken_oak.png'; crop = @(230, 22, 516, 723) }
    trapped_chest   = @{ kind = 'hostile'; epic = 'trapped_chest.png'; crop = @(47, 90, 391, 547) }
    fireball        = @{ kind = 'spell'; epic = 'fireball.png'; crop = @(300, 28, 496, 694) }
    falling_dripstone = @{ kind = 'spell'; props = @(@{ f = @(@{ t = 'item\pointed_dripstone.png' }); x = 40; y = 40; s = 1.5 }, @{ f = @(@{ t = 'item\pointed_dripstone.png' }); x = 88; y = 34; s = 1.5 }); flat = @(@{ t = 'item\pointed_dripstone.png' }) }
    nether_silence  = @{ kind = 'spell'; aura = '#A040FF'; sky = @('#3A1050', '#100418'); boxes = @((Blk 'crying_obsidian' 'crying_obsidian' 'crying_obsidian')) }
    parched_colossus = @{ kind = 'hostile'; aura = '#F0C060'; sky = @('#F8D890', '#C07838'); boxes = @((Head 'entity\skeleton\parched.png')) }
    zombified_piglin = @{ kind = 'neutral'; sky = @('#C04030', '#401010'); props = @(@{ f = @(@{ t = 'item\golden_axe.png' }); x = 101; y = 58; s = 2 }); boxes = @(
        (Head 'entity\piglin\zombified_piglin.png' 10 8 8), (Bx 'entity\piglin\zombified_piglin.png' 31 1 4 4 1 3 0 8),
        (Bx 'entity\piglin\zombified_piglin.png' 2 4 1 2 1 2 0 8), (Bx 'entity\piglin\zombified_piglin.png' 2 0 1 2 1 7 0 8),
        (Bx 'entity\piglin\zombified_piglin.png' 39 6 1 5 4 10 2 2)) }
    sculk_shrieker  = @{ kind = 'block'; aura = '#30E0D0'; sky = @('#0C2830', '#020A0E'); boxes = @((Blk 'sculk_shrieker_top' 'sculk_shrieker_side' 'sculk_shrieker_side')) }
    plague_villager = @{ kind = 'hostile'; sky = @('#90B060', '#304018'); props = @(@{ f = @(@{ t = 'item\ominous_bottle.png' }); x = 101; y = 58; s = 2 }); boxes = @((Head 'entity\zombie_villager\zombie_villager.png' 8 10 8), (Bx 'entity\zombie_villager\zombie_villager.png' 24 0 2 4 2 3 1 8)) }
    mace_slam       = @{ kind = 'spell'; sky = @('#B0C8E0', '#405870'); props = @(@{ f = @(@{ t = 'item\wind_charge.png' }); x = 30; y = 70; s = 1.5 }); flat = @(@{ t = 'item\mace.png' }) }
    alpha_wolf      = @{ kind = 'neutral'; sky = @('#2A3048', '#080A14'); boxes = @((Bx 'entity\wolf\wolf_angry.png' 0 0 6 6 4 0 0 0), (Bx 'entity\wolf\wolf_angry.png' 0 10 3 3 4 1.5 0 4), (Bx 'entity\wolf\wolf_angry.png' 16 14 2 2 1 0 6 1), (Bx 'entity\wolf\wolf_angry.png' 16 14 2 2 1 4 6 1)) }
    alex            = @{ kind = 'neutral'; sky = @('#88C8F0', '#3A7AB0'); props = @(@{ f = @(@{ t = 'item\diamond_axe.png' }); x = 101; y = 58; s = 2 }); boxes = @((Head 'entity\player\wide\alex.png'), (Bx 'entity\player\wide\alex.png' 32 0 8 8 8 0 0 0 @{ i = 0.5 })) }
    time_forgotten  = @{ kind = 'art'; secret = $true; ultra = $true; epic = 'time_forgotten.png'; crop = @(0, 112, 756, 1058); bits = 32 }
    # the Epics of 2026-12-13 (the user's art)
    volcano         = @{ kind = 'block'; epic = 'volcano.png'; crop = @(370, 0, 500, 700) }
    herobrines_shadow = @{ kind = 'spell'; epic = 'herobrines_shadow.png'; crop = @(104, 0, 483, 676) }
    raging_charles  = @{ kind = 'neutral'; epic = 'raging_charles.png'; crop = @(124, 0, 413, 578) }
    lost_miner      = @{ kind = 'neutral'; epic = 'lost_miner.png'; crop = @(155, 0, 350, 490) }
    endless_minecart = @{ kind = 'block'; epic = 'endless_minecart.png'; crop = @(184, 0, 332, 465) }
    ghast_mother    = @{ kind = 'hostile'; epic = 'ghast_mother.png'; crop = @(76, 0, 448, 626) }
    wardens_heartbeat = @{ kind = 'spell'; epic = 'wardens_heartbeat.png'; crop = @(153, 0, 354, 495) }
    # the aggro, Ranged and Passive cards (2026-12-13)
    flint_and_steel = @{ kind = 'spell'; flat = @(@{ t = 'item\flint_and_steel.png' }) }
    fox             = @{ kind = 'neutral'; boxes = @((Bx 'entity\fox\fox.png' 1 5 8 6 6 0 0 0), (Bx 'entity\fox\fox.png' 8 1 2 2 1 0 6 4), (Bx 'entity\fox\fox.png' 15 1 2 2 1 6 6 4), (Bx 'entity\fox\fox.png' 6 18 4 2 3 2 0 6)) }
    shepherd        = @{ kind = 'neutral'; boxes = @((Head 'entity\villager\villager.png' 8 10 8), (Bx 'entity\villager\profession\shepherd.png' 0 0 8 10 8 0 0 0 @{ i = 0.1 }), (Bx 'entity\villager\profession\shepherd.png' 32 0 8 10 8 0 0 0 @{ i = 0.5 }), (Bx 'entity\villager\villager.png' 24 0 2 4 2 3 1 8)) }
    fletcher        = @{ kind = 'neutral'; boxes = @((Head 'entity\villager\villager.png' 8 10 8), (Bx 'entity\villager\profession\fletcher.png' 0 0 8 10 8 0 0 0 @{ i = 0.1 }), (Bx 'entity\villager\profession\fletcher.png' 32 0 8 10 8 0 0 0 @{ i = 0.5 }), (Bx 'entity\villager\villager.png' 24 0 2 4 2 3 1 8)) }
    raid_captain    = @{ kind = 'hostile'; epic = 'raid_captain.png'; crop = @(110, 8, 493, 690) }
    lightning_strike = @{ kind = 'spell'; sky = @('#3A3A60', '#0A0A18'); flat = @(@{ t = '@card_icons\lightning_bolt.png' }) }
    zombie_horse    = @{ kind = 'hostile'; boxes = @((Bx 'entity\horse\horse_zombie.png' 0 35 4 6 7 1 0 0), (Bx 'entity\horse\horse_zombie.png' 0 13 6 5 7 0 6 0), (Bx 'entity\horse\horse_zombie.png' 0 25 4 5 5 1 6 7), (Bx 'entity\horse\horse_zombie.png' 19 16 2 3 1 0.5 11 0), (Bx 'entity\horse\horse_zombie.png' 19 16 2 3 1 3.5 11 0)) }
    farmer          = @{ kind = 'neutral'; boxes = @((Head 'entity\villager\villager.png' 8 10 8), (Bx 'entity\villager\profession\farmer.png' 0 0 8 10 8 0 0 0 @{ i = 0.1 }), (Bx 'entity\villager\profession\farmer.png' 32 0 8 10 8 0 0 0 @{ i = 0.5 }), (Bx 'entity\villager\villager.png' 24 0 2 4 2 3 1 8)) }
    bell            = @{ kind = 'block'; flat = @(@{ t = 'item\bell.png' }) }
    killer_bunny    = @{ kind = 'hostile'; boxes = @((Bx 'entity\rabbit\rabbit_caerbannog.png' 0 16 5 4 5 0 0 0)) }
    breeding        = @{ kind = 'spell'; flat = @(@{ t = 'item\wheat.png' }) }
    illusioner      = @{ kind = 'hostile'; aura = '#60A0FF'; boxes = @((Head 'entity\illager\illusioner.png' 8 10 8), (Bx 'entity\illager\illusioner.png' 24 0 2 4 2 3 1 8)) }
    hawkeye_wither  = @{ kind = 'hostile'; epic = 'hawkeye_wither.png'; crop = @(105, 20, 500, 700) }
}

# ── the head look (the user's pick, 2026-12): no props round the icon; each card's own head (fx) where two share a mob,
# and a half see-through patch behind it (bg) where it fits ──
$restyle = [ordered]@{
    # (a patch only where a card looks too much like another: the potion bottles, the shared heads)
    potion_of_healing = @{ bg = 'hearts' }; splash_potion_of_harming = @{ bg = 'smoke' }; potion_of_strength = @{ bg = 'flames' }; potion_of_swiftness = @{ bg = 'lightning' }
    lingering_poison = @{ bg = 'spores' }; potion_of_leaping = @{ bg = 'stars' }; splash_regeneration = @{ bg = 'leaves' }
    stray = @{ bg = 'frost' }; ender_chest_heist = @{ bg = 'gold' }
    drunk_creeper = @{ bg = 'bubbles'; fx = @{ hue = -75; sat = 1.3; bright = 1.1; cheeks = '#FF4070'; eyes = '#7A1020' } }
    void_walker = @{ bg = 'void'; fx = @{ tint = '#B080FF'; cracks = 6; seed = 3 } }
    scrapper = @{ bg = 'sparks'; fx = @{ sat = 0.35; tint = '#C8B8A8'; scar = 1; bandage = 1; seed = 5 } }
    piglin_thief = @{ bg = 'gold'; fx = @{ mask = '#18141C'; maskRows = @(2, 4); seed = 2 } }
    pillager_scout = @{ fx = @{ patch = 'right'; seed = 1 } }
    illusioner = @{ bg = 'stars' }; breeding = @{ bg = 'hearts' }; lightning_strike = @{ bg = 'lightning' }
    evoker = @{ bg = 'runes'; fx = @{ hue = 25; sat = 0.8; eyes = '#C070FF'; seed = 4 } }
    mad_brewer = @{ bg = 'bubbles'; fx = @{ hue = 110; sat = 1.2; eyes = '#80FF40'; seed = 8 } }
}

# a flat item picture (its layers, a tinted one multiplied by its colour), 16 x 16
function FlatArt($layers) {
    $bmp = New-Object Drawing.Bitmap 16, 16
    foreach ($l in $layers) {
        $src = Tex $l.t
        $tint = if ($l.tint) { C $l.tint } else { $null }
        for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
            $c = $src.GetPixel($x, $y)
            if ($c.A -eq 0) { continue }
            if ($tint) { $c = [Drawing.Color]::FromArgb($c.A, [int]($c.R * $tint.R / 255), [int]($c.G * $tint.G / 255), [int]($c.B * $tint.B / 255)) }
            $bmp.SetPixel($x, $y, $c)
        } }
    }
    $bmp
}

# a picture drawn pixel-sharp, scale times its size, its middle at (cx, cy)
function Sharp($g, $img, [int]$sx, [int]$sy, [int]$sw, [int]$sh, [float]$cx, [float]$cy, [float]$scale) {
    $w = $sw * $scale; $h = $sh * $scale
    $dest = New-Object Drawing.RectangleF ($cx - $w / 2), ($cy - $h / 2), $w, $h
    $g.DrawImage($img, $dest, (New-Object Drawing.RectangleF $sx, $sy, $sw, $sh), [Drawing.GraphicsUnit]::Pixel)
}
function Disc($g, [float]$cx, [float]$cy, [float]$r, $ring, $fill) {
    $b = New-Object Drawing.SolidBrush $ring; $g.FillEllipse($b, $cx - $r, $cy - $r, 2 * $r, 2 * $r); $b.Dispose()
    $b = New-Object Drawing.SolidBrush $fill; $g.FillEllipse($b, $cx - $r + 1.5, $cy - $r + 1.5, 2 * $r - 3, 2 * $r - 3); $b.Dispose()
}

# each kind's colours: the frame, the name plate, the art's sky (top, bottom)
$kinds = @{
    hostile = @{ frame = (C '#2B3626'); plate = (C '#6FA24A'); sky = (C '#E4EFD8'); ground = (C '#A7C38C') }
    passive = @{ frame = (C '#1F3E52'); plate = (C '#52A8D8'); sky = (C '#E6F5FC'); ground = (C '#9FD1EA') }
    neutral = @{ frame = (C '#4E3B18'); plate = (C '#D8A640'); sky = (C '#FBF2DA'); ground = (C '#E2C784') }
    block   = @{ frame = (C '#432A1A'); plate = (C '#BF7E44'); sky = (C '#F5E7D4'); ground = (C '#D6AE86') }
    spell   = @{ frame = (C '#2E1A48'); plate = (C '#A060D8'); sky = (C '#F0E6FA'); ground = (C '#C8A8E8') }
}

# a round badge, middle (cx, cy), radius r: a dark ring, a fill shading darker toward the bottom, a highlight
function Badge($g, [float]$cx, [float]$cy, [float]$r, $ring, $top, $bottom) {
    $b = New-Object Drawing.SolidBrush $ring; $g.FillEllipse($b, $cx - $r, $cy - $r, 2 * $r, 2 * $r); $b.Dispose()
    $rect = New-Object Drawing.RectangleF ($cx - $r + 1.5), ($cy - $r + 1.5), (2 * $r - 3), (2 * $r - 3)
    $lg = New-Object Drawing.Drawing2D.LinearGradientBrush $rect, $top, $bottom, 90.0
    $g.FillEllipse($lg, $rect); $lg.Dispose()
    $hl = New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(90, 255, 255, 255))
    $g.FillEllipse($hl, $cx - $r * 0.55, $cy - $r * 0.75, $r * 1.1, $r * 0.6); $hl.Dispose()
}

# each rarity's colours (cards/CardRarity: keep them matching) and which cards have it (cards/TradingCard.rarity)
$rarities = @{
    common   = @{ c = (C '#A9B0B8'); d = (C '#5E656D') }
    uncommon = @{ c = (C '#4FB35A'); d = (C '#22612B') }
    rare     = @{ c = (C '#3E7FD9'); d = (C '#1C3F78') }
    epic     = @{ c = (C '#9A4FD6'); d = (C '#4A1E70') }
    secret   = @{ c = (C '#FF70C8'); d = (C '#FFFFFF') }
    ultra    = @{ c = (C '#FFB040'); d = (C '#5A3008') }
}
$rarityOf = @{ shepherd = 'uncommon'; witch = 'uncommon'; blaze = 'uncommon'; ghast = 'uncommon'; enderman = 'uncommon'; piglin = 'uncommon'; iron_golem = 'uncommon'; ender_chest = 'uncommon'; shulker_box = 'uncommon'; potion_of_swiftness = 'uncommon' }
foreach ($r in 'spider_jockey', 'chicken_jockey', 'wither_skeleton', 'evoker', 'ravager', 'piglin_brute', 'elder_guardian', 'snow_golem', 'mooshroom',
    'totem_of_undying', 'beacon', 'respawn_anchor', 'enchanted_golden_apple', 'lingering_poison', 'netherite_sword', 'fletcher') { $rarityOf[$r] = 'rare' }
foreach ($r in 'steve', 'weeping_shrine', 'herobrine', 'ender_dragon', 'brawler', 'the_wither', 'pigbat', 'old_creeper', 'mountain_goat', 'bring_the_night', 'gentle_enderman', 'sword_in_the_stone', 'home_sweet_home', 'charged_creeper', 'sculk_horror', 'guardians_trove', 'unbroken_oak', 'fireball', 'volcano', 'herobrines_shadow', 'raging_charles', 'lost_miner', 'endless_minecart', 'raid_captain') { $rarityOf[$r] = 'epic' }
foreach ($r in 'ssp_burning_skull', 'ssp_overworld_sunset', 'ssp_the_miner', 'ssp_end_awaits', 'ssp_deep_light', 'ssp_note_block') { $rarityOf[$r] = 'secret' }
foreach ($r in 'bogged', 'polar_bear', 'smelt', 'cave_in', 'furnace', 'chest_minecart', 'anvil', 'mob_spawner', 'campfire', 'lightning_strike', 'zombie_horse', 'farmer') { $rarityOf[$r] = 'uncommon' }
foreach ($r in 'warden', 'zoglin', 'creaking', 'sniffer', 'breeze', 'lucky_find', 'diamonds', 'efficiency_pickaxe', 'trial_spawner', 'heavy_core',
    'phantom', 'skeleton_horse', 'guardian', 'magma_cube', 'allay', 'creaking_heart', 'bell') { $rarityOf[$r] = 'rare' }
foreach ($r in 'falling_dripstone', 'nether_silence', 'parched_colossus', 'zombified_piglin', 'sculk_shrieker', 'plague_villager', 'mace_slam', 'alpha_wolf', 'alex') { $rarityOf[$r] = 'rare' }
# Miner Glory's cards (their set mark: a pickaxe, not the shell)
$minerGlory = @('silverfish', 'bat', 'cave_spider', 'axolotl', 'goat', 'armadillo', 'copper_golem', 'glow_squid', 'hoglin', 'strip_mine', 'coal', 'raw_iron', 'torch', 'rail',
    'bogged', 'polar_bear', 'smelt', 'cave_in', 'furnace', 'chest_minecart', 'anvil', 'mob_spawner', 'campfire',
    'warden', 'zoglin', 'creaking', 'sniffer', 'breeze', 'lucky_find', 'diamonds', 'efficiency_pickaxe', 'trial_spawner', 'heavy_core', 'magma_cube', 'allay', 'creaking_heart',
    'the_wither', 'pigbat', 'old_creeper', 'mountain_goat', 'bring_the_night', 'gentle_enderman', 'sword_in_the_stone', 'home_sweet_home', 'unbroken_oak', 'zombified_piglin', 'sculk_shrieker', 'plague_villager',
    'ssp_end_awaits', 'ssp_deep_light', 'ssp_note_block', 'lost_miner', 'endless_minecart', 'lightning_strike', 'zombie_horse', 'farmer', 'bell')
# End Stone's cards (their set mark: an End Stone block)
$endStone = @('killer_bunny', 'breeding', 'illusioner', 'hawkeye_wither', 'endermite', 'drunk_creeper', 'shulker', 'void_walker', 'lost_villager', 'scrapper', 'potion_of_leaping', 'chorus_fruit', 'ender_pearl',
    'eye_of_ender', 'splash_regeneration', 'golden_carrot_feast', 'end_rod', 'purpur_pillar', 'pillager_scout', 'shulker_sentry', 'copycat', 'tsunami',
    'milk_bucket', 'levitation', 'elytra', 'end_crystal', 'bed', 'piglin_thief', 'vampire_bat', 'wandering_trader', 'mad_brewer', 'dragon_egg',
    'void', 'dragons_breath', 'endermite_swarm', 'ender_chest_heist', 'undying_captain',
    'llama_caravan', 'skeleton_trap', 'busy_bee', 'night_runner', 'end_city_looter', 'chorus_plant', 'gravity_flip', 'exile', 'echo_shard', 'ender_snatch', 'cursed_tome', 'ssp_technoblade', 'ssp_chicken_king', 'ssp_street_jockey', 'time_forgotten', 'trapped_chest', 'mace_slam', 'alpha_wolf', 'alex', 'ghast_mother', 'wardens_heartbeat')
foreach ($r in 'pillager_scout', 'shulker_sentry', 'copycat', 'tsunami', 'milk_bucket', 'levitation', 'elytra', 'end_crystal', 'bed', 'breeding') { $rarityOf[$r] = 'uncommon' }
foreach ($r in 'piglin_thief', 'vampire_bat', 'wandering_trader', 'mad_brewer', 'dragon_egg', 'void', 'dragons_breath', 'endermite_swarm', 'ender_chest_heist', 'illusioner') { $rarityOf[$r] = 'rare' }
foreach ($r in 'end_city_looter', 'chorus_plant', 'gravity_flip', 'exile', 'echo_shard') { $rarityOf[$r] = 'rare' }
foreach ($r in 'undying_captain', 'llama_caravan', 'skeleton_trap', 'busy_bee', 'night_runner', 'ender_snatch', 'cursed_tome', 'trapped_chest', 'ghast_mother', 'wardens_heartbeat', 'hawkeye_wither') { $rarityOf[$r] = 'epic' }
foreach ($r in 'ssp_technoblade', 'ssp_chicken_king', 'ssp_street_jockey') { $rarityOf[$r] = 'secret' }
$rarityOf['time_forgotten'] = 'ultra'
foreach ($id in @($cards.Keys)) {
    $rsCard = $cards[$id]
    if ($rsCard.epic -or $rsCard.secret) { continue }
    $rsCard.Remove('props')
    # (a common keeps the plain background: its own dark sky made it look Rare)
    if (-not $rarityOf.Contains($id)) { $rsCard.Remove('sky') }
    if (-not $restyle.Contains($id)) { continue }
    $rsLook = $restyle[$id]
    if ($rsLook.bg) { $rsCard.bg = $rsLook.bg }
    if ($rsLook.fx -and $rsCard.boxes) {
        $rsTex = ($rsCard.boxes | Where-Object { $_.t } | Select-Object -First 1).t
        foreach ($rsBox in $rsCard.boxes) { if ($rsBox.t -and $rsBox.t -eq $rsTex) { $rsBox.fx = $rsLook.fx } }
    }
}
function SetMark($g, [string]$id) {
    if ($endStone -contains $id) { Sharp $g (Tex 'block\end_stone.png') 0 0 16 16 13 167 0.5 }
    elseif ($minerGlory -contains $id) { Sharp $g (Tex 'item\iron_pickaxe.png') 0 0 16 16 13 167 0.5 }
    else { Shell $g (C '#D88E62') (C '#7A3E22') 13 171 5 }
}

# An Epic's art: its crop of the user's picture, shrunk and its colours a little richer and stepped (a pixel-art
# palette). Its `bits` (or $style): 8 = chunky (60 x 84, each pixel 2 x 2 card pixels, 10 steps a channel),
# 16 = finer (120 x 168, a pixel each, 21 steps), 12 = between (120 x 168, 13 steps).
$style = $null
function EpicArt($card) {
    $bits = if ($style) { $style } elseif ($card.bits) { $card.bits } else { 8 }
    $px = if ($bits -eq 8) { 2 } else { 1 }
    $step = switch ($bits) { 8 { 28.0 } 12 { 20.0 } 32 { 6.0 } default { 12.0 } }
    $W = 120 / $px; $H = 168 / $px
    $src = [Drawing.Bitmap]::FromFile((Join-Path $PSScriptRoot "epic_art\$($card.epic)"))
    $small = New-Object Drawing.Bitmap $W, $H
    $sg = [Drawing.Graphics]::FromImage($small)
    $sg.InterpolationMode = [Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $sg.PixelOffsetMode = [Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $c = $card.crop
    $sg.DrawImage($src, (New-Object Drawing.Rectangle 0, 0, $W, $H), (New-Object Drawing.Rectangle $c[0], $c[1], $c[2], $c[3]), [Drawing.GraphicsUnit]::Pixel)
    $sg.Dispose(); $src.Dispose()
    for ($y = 0; $y -lt $H; $y++) { for ($x = 0; $x -lt $W; $x++) {
        $p = $small.GetPixel($x, $y)
        # a little more colour and contrast, then 10 steps a channel
        $avg = ($p.R + $p.G + $p.B) / 3.0
        $ch = foreach ($v in $p.R, $p.G, $p.B) {
            $s = $avg + ($v - $avg) * 1.25
            $s = ($s - 128) * 1.08 + 128
            [Math]::Max(0, [Math]::Min(255, [int]([Math]::Round($s / $step) * $step)))
        }
        $small.SetPixel($x, $y, [Drawing.Color]::FromArgb(255, [Math]::Min(255, $ch[0]), [Math]::Min(255, $ch[1]), [Math]::Min(255, $ch[2])))
    } }
    $small
}

# An Epic: the art fills the card, framed in gold and purple foil with gems in the corners; its words go on dark glass
# panels (written light in game: client/CardArt)
function DrawEpic([string]$id, $card, [int]$seed) {
    if ($card.secret) { return DrawSecret $id $card $seed }
    $bmp = New-Object Drawing.Bitmap 128, 176
    $g = NewGraphics $bmp
    $gold = C '#E3B44C'; $goldLight = C '#FFE7A0'; $purple = C '#6A2FA0'; $deep = C '#1A0A2A'
    # the frame: gold and purple foil
    $tp = TierLook $tier
    if ($tp) { $gold = $tp.line; $goldLight = $tp.light; $purple = $tp.ribbon }
    $frame = if ($tp) { $tp.foil } else { @((C '#3A1060'), $gold, $goldLight, (C '#8A4FD0'), (C '#2A0A48'), $gold, (C '#FFF4D0'), (C '#5A208A')) }
    Foil $g 0 0 128 176 $frame
    if ($tp -and $tier -eq 5) { LavaCracks $g $seed }
    Outline $g (C '#1A0806') 0 0 127 175
    Outline $g $goldLight 3 3 124 172
    # the art, every pixel 2 x 2
    $art = EpicArt $card
    if ($tier -eq 1) { GoldArt $art }
    elseif ($tier -eq 25) { TintArt $art @((C '#0E1014'), (C '#3E444C'), (C '#8A929C'), (C '#D4DAE2'), (C '#FFFFFF')) 0.6 }
    elseif ($tier -eq 10) { TintArt $art @((C '#021828'), (C '#0A5070'), (C '#30B8E0'), (C '#B0F4FF'), (C '#FFFFFF')) 0.6 }
    elseif ($tier -eq 5) { TintArt $art @((C '#140202'), (C '#601008'), (C '#D04010'), (C '#FFA030'), (C '#FFF0B0')) 0.5 }
    $px = 120 / $art.Width
    for ($y = 0; $y -lt $art.Height; $y++) { for ($x = 0; $x -lt $art.Width; $x++) { Rect $g $art.GetPixel($x, $y) (4 + $px * $x) (4 + $px * $y) (3 + $px * ($x + 1)) (3 + $px * ($y + 1)) } }
    $art.Dispose()
    # a purple glow round the art's edge
    $gc = if ($tp) { $tp.glow } else { C '#7832C8' }
    for ($n = 0; $n -lt 6; $n++) { Outline $g ([Drawing.Color]::FromArgb(110 - $n * 18, $gc.R, $gc.G, $gc.B)) (4 + $n) (4 + $n) (123 - $n) (171 - $n) }
    if ($tp) { TierArtFx $g $tier $seed }
    # the name plate: dark glass, gold lines
    $glass = New-Object Drawing.Drawing2D.LinearGradientBrush (New-Object Drawing.Rectangle 5, 5, 100, 18), ([Drawing.Color]::FromArgb(225, 26, 10, 42)), ([Drawing.Color]::FromArgb(150, 60, 20, 90)), 0.0
    $g.FillRectangle($glass, 5, 6, 99, 16); $glass.Dispose()
    Rect $g $gold 5 5 103 5; Rect $g $gold 5 22 103 22; Rect $g $gold 104 5 104 22
    # the Nether cost: soul fire on a disc ringed in gold
    Disc $g 112.5 13.5 12 $gold (C '#14244A')
    Disc $g 112.5 13.5 10.5 (C '#050A18') (C '#14244A')
    Sharp $g (Tex 'block\soul_fire_0.png') 0 0 16 16 112.5 13 1
    # the lower panel: dark glass for the type ribbon, its move and words, its flavour
    $panel = New-Object Drawing.Drawing2D.LinearGradientBrush (New-Object Drawing.Rectangle 5, 100, 118, 64), $(if ($tp) { $tp.panel[0] } else { [Drawing.Color]::FromArgb(232, 30, 10, 50) }), $(if ($tp) { $tp.panel[1] } else { [Drawing.Color]::FromArgb(250, 14, 4, 24) }), 90.0
    $g.FillRectangle($panel, 5, 104, 118, 59); $panel.Dispose()
    Rect $g $gold 5 104 122 104
    # the ribbon between the badges
    Rect $g $gold 26 100 101 111
    Rect $g $purple 27 101 100 110
    Rect $g (C '#9A5FE0') 27 101 100 101
    # the move line under the move's name
    Rect $g ([Drawing.Color]::FromArgb(160, 227, 180, 76)) 12 124 115 124
    # attack and hearts (a unit), ringed in gold
    if ($card.kind -ne 'block' -and $card.kind -ne 'spell') {
        if ($card.kind -ne 'passive') { Disc $g 17 96 12 $gold (C '#3A3A44'); Disc $g 17 96 10.5 (C '#101014') (C '#3A3A44'); Sharp $g (Tex 'item\iron_sword.png') 0 0 16 16 17 96 1 }
        Disc $g 110 96 12 $gold (C '#4A0A10'); Disc $g 110 96 10.5 (C '#200406') (C '#4A0A10')
        Sharp $g (Tex 'gui\sprites\hud\heart\full.png') 0 0 9 9 110 96 2
    } elseif ($card.kind -eq 'block') {
        # an item's turns: a clock, ringed in gold
        Disc $g 110 96 12 $gold (C '#5A3A14'); Disc $g 110 96 10.5 (C '#1A1004') (C '#5A3A14')
        Sharp $g (Tex 'item\clock_00.png') 0 0 16 16 110 96 1
    }
    # the footer: dark, the shell, the gold-edged star glowing
    if ($tp) { $deep = $tp.panel[1] }
    Rect $g $deep 5 163 122 171
    Rect $g $gold 5 163 122 163
    SetMark $g $id
    $gl = New-Object Drawing.SolidBrush (C '#FFD060' 110); $g.FillEllipse($gl, 55.5, 159, 16, 16); $gl.Dispose()
    RarityMark $g 'epic' 63.5 168
    # sparkles over the art, gems on the corners
    $rnd = New-Object Random ($seed + 11)
    for ($n = 0; $n -lt 7; $n++) { Sparkle $g ($rnd.Next(10, 118)) ($rnd.Next(28, 92)) (1.5 + $rnd.NextDouble() * 2.5) ([Drawing.Color]::FromArgb(200, 255, 240, 200)) }
    foreach ($p in @(@(4, 4), @(123, 4), @(4, 171), @(123, 171))) {
        $gem = [Drawing.PointF[]]@((New-Object Drawing.PointF $p[0], ($p[1] - 4)), (New-Object Drawing.PointF ($p[0] + 4), $p[1]), (New-Object Drawing.PointF $p[0], ($p[1] + 4)), (New-Object Drawing.PointF ($p[0] - 4), $p[1]))
        $gb = New-Object Drawing.SolidBrush $gold; $g.FillPolygon($gb, $gem); $gb.Dispose()
        $inner = [Drawing.PointF[]]@((New-Object Drawing.PointF $p[0], ($p[1] - 2.5)), (New-Object Drawing.PointF ($p[0] + 2.5), $p[1]), (New-Object Drawing.PointF $p[0], ($p[1] + 2.5)), (New-Object Drawing.PointF ($p[0] - 2.5), $p[1]))
        $gb = New-Object Drawing.SolidBrush $(if ($tp) { $tp.gem } else { C '#9A4FD6' }); $g.FillPolygon($gb, $inner); $gb.Dispose()
        Sparkle $g $p[0] $p[1] 2 (C '#FFFFFF' 220)
    }
    if ($tp) { SerialPlate $g $tier $tp }
    $g.Dispose()
    Corners $bmp 0 0 127 175 3
    $bmp
}

# â”€â”€ numbered (/25 /10 /5 /1): how each tier looks â”€â”€
$tier = $null
function TierLook($t) {
    switch ($t) {
        25 { @{ name = 'Silver'; foil = @((C '#5A6068'), (C '#D8DEE6'), (C '#FFFFFF'), (C '#9098A4'), (C '#3A4048'), (C '#E8ECF2'), (C '#B0B8C4'), (C '#60666E'));
                line = C '#DDE2EA'; light = C '#FFFFFF'; ribbon = C '#5A626E'; glow = C '#D0D8E4'; gem = C '#FFFFFF'; plate = C '#22262C'; ink = C '#F0F4F8'; panel = @((C '#262A32' 232), (C '#121418' 250)) } }
        10 { @{ name = 'Diamond'; foil = @((C '#0A3A5A'), (C '#7FE8FF'), (C '#FFFFFF'), (C '#2AB8E0'), (C '#08283E'), (C '#B8F4FF'), (C '#4AD8F0'), (C '#0E4A6A'));
                line = C '#7FE8FF'; light = C '#E8FCFF'; ribbon = C '#0E5A80'; glow = C '#60E0FF'; gem = C '#B8F8FF'; plate = C '#06243A'; ink = C '#C8F8FF'; panel = @((C '#0A2A44' 232), (C '#04121E' 250)) } }
        5 { @{ name = 'Molten'; foil = @((C '#1A1414'), (C '#3A2E2E'), (C '#4A3A3A'), (C '#201818'), (C '#3A2C2C'), (C '#140E0E'), (C '#443434'), (C '#1A1212'));
                line = C '#FF7A20'; light = C '#FFC060'; ribbon = C '#7A1A08'; glow = C '#FF5A10'; gem = C '#FF4010'; plate = C '#140A08'; ink = C '#FFB050'; panel = @((C '#2A1210' 235), (C '#100606' 250)) } }
        1 { @{ name = 'Gold'; foil = @((C '#8A5A10'), (C '#FFE070'), (C '#FFFBE0'), (C '#E8B030'), (C '#7A4A08'), (C '#FFD850'), (C '#FFFFF0'), (C '#B07A18'));
                line = C '#FFF0A0'; light = C '#FFFFFF'; ribbon = C '#A07010'; glow = C '#FFD860'; gem = C '#FFFFFF'; plate = C '#5A3A06'; ink = C '#FFF4C0'; panel = @((C '#5A3C0C' 238), (C '#2E1C04' 252)) } }
        default { $null }
    }
}

# the /1: every pixel of its art turned to gold (dark bronze, gold, pale gold by how bright it was)
function GoldArt($art) {
    $stops = @((C '#2A1604'), (C '#7A4E10'), (C '#C8902A'), (C '#FFD860'), (C '#FFF8D8'))
    for ($y = 0; $y -lt $art.Height; $y++) { for ($x = 0; $x -lt $art.Width; $x++) {
        $p = $art.GetPixel($x, $y)
        $l = [Math]::Min(0.999, (0.3 * $p.R + 0.59 * $p.G + 0.11 * $p.B) / 255.0 * 1.15)
        $f = $l * ($stops.Count - 1); $i = [int][Math]::Floor($f)
        $art.SetPixel($x, $y, (Mix $stops[$i] $stops[$i + 1] ($f - $i)))
    } }
}

# the /25, /10 and /5: their art washed in the tier's colour (half of it), so each is plainly its own
function TintArt($art, $stops, [double]$k) {
    for ($y = 0; $y -lt $art.Height; $y++) { for ($x = 0; $x -lt $art.Width; $x++) {
        $p = $art.GetPixel($x, $y)
        $l = [Math]::Min(0.999, (0.3 * $p.R + 0.59 * $p.G + 0.11 * $p.B) / 255.0 * 1.1)
        $f = $l * ($stops.Count - 1); $i = [int][Math]::Floor($f)
        $art.SetPixel($x, $y, (Mix $p (Mix $stops[$i] $stops[$i + 1] ($f - $i)) $k))
    } }
}

# the /5's frame: netherite, with glowing lava running through it
function LavaCracks($g, [int]$seed) {
    $rnd = New-Object Random ($seed + 5)
    $hot = @((C '#FF4010'), (C '#FF8A20'), (C '#FFD060'))
    for ($n = 0; $n -lt 26; $n++) {
        $side = $rnd.Next(4)
        $x = if ($side -lt 2) { $rnd.Next(0, 128) } elseif ($side -eq 2) { $rnd.Next(0, 4) } else { $rnd.Next(124, 128) }
        $y = if ($side -eq 0) { $rnd.Next(0, 4) } elseif ($side -eq 1) { $rnd.Next(172, 176) } else { $rnd.Next(0, 176) }
        for ($k = 0; $k -lt 6; $k++) {
            Rect $g $hot[$rnd.Next(3)] $x $y $x $y
            if ($side -lt 2) { $x += $rnd.Next(1, 3); $y = [Math]::Max(0, [Math]::Min(175, $y + $rnd.Next(-1, 2))) } else { $y += $rnd.Next(1, 3); $x = [Math]::Max(0, [Math]::Min(127, $x + $rnd.Next(-1, 2))) }
        }
    }
}

# over the art: the /25 a holo sheen, the /10 frost and diamond glints, the /5 embers, the /1 gold glitter
function TierArtFx($g, $t, [int]$seed) {
    $rnd = New-Object Random ($seed + $t)
    switch ($t) {
        25 {
            # a few silver glints
            for ($n = 0; $n -lt 5; $n++) { Sparkle $g ($rnd.Next(10, 118)) ($rnd.Next(28, 96)) (2 + $rnd.NextDouble() * 2) (C '#FFFFFF' 220) }
        }
        10 {
            # frost creeping in from the corners, diamond glints
            for ($n = 0; $n -lt 180; $n++) {
                $cx = @(4, 123)[$rnd.Next(2)]; $cy = @(24, 100)[$rnd.Next(2)]
                $d = [Math]::Pow($rnd.NextDouble(), 2) * 26
                $a = $rnd.NextDouble() * 6.283
                $x = [int]($cx + [Math]::Cos($a) * $d); $y = [int]($cy + [Math]::Sin($a) * $d)
                if ($x -ge 4 -and $x -le 123 -and $y -ge 23 -and $y -le 100) { Rect $g ([Drawing.Color]::FromArgb([int](150 - $d * 4), 210, 248, 255)) $x $y $x $y }
            }
            for ($n = 0; $n -lt 6; $n++) { Sparkle $g ($rnd.Next(10, 118)) ($rnd.Next(28, 96)) (2.5 + $rnd.NextDouble() * 2.5) (C '#E8FFFF' 230) }
        }
        5 {
            # embers rising, a hot edge at the bottom of the art
            for ($y = 0; $y -lt 14; $y++) { Rect $g ([Drawing.Color]::FromArgb(70 - $y * 5, 255, 80, 16)) 4 (103 - $y) 123 (103 - $y) }
            for ($n = 0; $n -lt 30; $n++) { $x = $rnd.Next(6, 122); $y = $rnd.Next(26, 102); Rect $g @((C '#FF6010'), (C '#FFB040'), (C '#FFE080'))[$rnd.Next(3)] $x $y $x $y }
        }
        1 {
            for ($n = 0; $n -lt 40; $n++) { $x = $rnd.Next(5, 123); $y = $rnd.Next(24, 102); Rect $g (C '#FFFFF0' 220) $x $y $x $y }
            for ($n = 0; $n -lt 9; $n++) { Sparkle $g ($rnd.Next(8, 120)) ($rnd.Next(26, 100)) (2 + $rnd.NextDouble() * 3.5) (C '#FFFFFF' 240) }
        }
    }
}

# a 3 x 5 pixel font, for numbers (centred on cx)
$glyphs = @{ '0' = '111101101101111'; '1' = '010110010010111'; '2' = '111001111100111'; '3' = '111001111001111'; '4' = '101101111001001'
    '5' = '111100111001111'; '6' = '111100111101111'; '7' = '111001010010010'; '8' = '111101111101111'; '9' = '111101111001111'; '/' = '001001010100100' }
function PixelText($g, [string]$s, [int]$cx, [int]$y, $c) {
    $x = $cx - [int](($s.Length * 4 - 1) / 2)
    foreach ($ch in $s.ToCharArray()) {
        $bits = $glyphs[[string]$ch]
        for ($i = 0; $i -lt 15; $i++) { if ($bits[$i] -eq '1') { Rect $g $c ($x + $i % 3) ($y + [int][Math]::Floor($i / 3)) ($x + $i % 3) ($y + [int][Math]::Floor($i / 3)) } }
        $x += 4
    }
}

# the serial number plate, bottom right above the card's number (in game its numbers are written live: "4/25")
function SerialPlate($g, $t, $tp) {
    $label = if ($t -eq 1) { '1/1' } else { "$(@{25 = 4; 10 = 7; 5 = 2}[$t])/$t" }
    Rect $g $tp.line 92 150 122 160
    Rect $g $tp.plate 93 151 121 159
    if ($blankPlate) { return }
    PixelText $g $label 108 154 (C '#000000' 170)
    PixelText $g $label 107 153 $tp.ink
}

# A Secret Rare: an art card. The art fills it, barely touched, in a rainbow prism frame; a slim name plate, a
# "SECRET RARE" ribbon, a dark band for its flavour and its number past the set (written in game: client/CardArt).
# Numbered ($tier): the tier's frame and colours, like an Epic's.
function DrawSecret([string]$id, $card, [int]$seed) {
    $bmp = New-Object Drawing.Bitmap 128, 176
    $g = NewGraphics $bmp
    $tp = TierLook $tier
    $prism = @((C '#FF70C8'), (C '#FFD860'), (C '#FFFFFF'), (C '#70FFB0'), (C '#70C8FF'), (C '#C080FF'), (C '#FFFFFF'), (C '#FF70C8'))
    # an Ultra Rare's foil: amber, sand-gold and sea-glass
    if ($card.ultra) { $prism = @((C '#FFB040'), (C '#FFE8A0'), (C '#FFFFFF'), (C '#60E0D0'), (C '#B07030'), (C '#FFD860'), (C '#FFFFFF'), (C '#FFB040')) }
    $line = if ($tp) { $tp.line } elseif ($card.ultra) { C '#FFF0C8' } else { C '#FFE0F4' }
    Foil $g 0 0 128 176 $(if ($tp) { $tp.foil } else { $prism })
    if ($tp -and $tier -eq 5) { LavaCracks $g $seed }
    Outline $g (C '#120814') 0 0 127 175
    Outline $g (C '#FFFFFF' 200) 2 2 125 173
    $art = EpicArt $card
    if ($tier -eq 1) { GoldArt $art }
    elseif ($tier -eq 25) { TintArt $art @((C '#0E1014'), (C '#3E444C'), (C '#8A929C'), (C '#D4DAE2'), (C '#FFFFFF')) 0.6 }
    elseif ($tier -eq 10) { TintArt $art @((C '#021828'), (C '#0A5070'), (C '#30B8E0'), (C '#B0F4FF'), (C '#FFFFFF')) 0.6 }
    elseif ($tier -eq 5) { TintArt $art @((C '#140202'), (C '#601008'), (C '#D04010'), (C '#FFA030'), (C '#FFF0B0')) 0.5 }
    $px = 120 / $art.Width
    for ($y = 0; $y -lt $art.Height; $y++) { for ($x = 0; $x -lt $art.Width; $x++) { Rect $g $art.GetPixel($x, $y) (4 + $px * $x) (4 + $px * $y) (3 + $px * ($x + 1)) (3 + $px * ($y + 1)) } }
    $art.Dispose()
    Outline $g (C '#120814' 220) 4 4 123 171
    if ($tp) { TierArtFx $g $tier $seed }
    # the name plate, the whole way across (an art card has no Nether cost)
    $glass = New-Object Drawing.Drawing2D.LinearGradientBrush (New-Object Drawing.Rectangle 5, 5, 118, 18), ([Drawing.Color]::FromArgb(210, 18, 8, 26)), ([Drawing.Color]::FromArgb(90, 40, 16, 60)), 0.0
    $g.FillRectangle($glass, 5, 6, 117, 16); $glass.Dispose()
    Foil $g 5 22 118 1 $(if ($tp) { $tp.foil } else { $prism })
    # the lower band: dark glass, fading up into the art
    for ($y = 128; $y -lt 146; $y++) { Rect $g ([Drawing.Color]::FromArgb([int](($y - 128) * 11), 14, 6, 20)) 4 $y 123 $y }
    Rect $g ([Drawing.Color]::FromArgb(215, 14, 6, 20)) 4 146 123 171
    # the ribbon
    Foil $g 22 135 84 12 $(if ($tp) { $tp.foil } else { $prism })
    Rect $g (C '#1A0A20' 235) 23 136 104 145
    # the footer line, the rainbow star glowing
    Foil $g 5 162 118 1 $(if ($tp) { $tp.foil } else { $prism })
    $gl = New-Object Drawing.SolidBrush $(if ($card.ultra) { C '#FFC060' 130 } else { C '#FF90D8' 110 }); $g.FillEllipse($gl, 55.5, 159, 16, 16); $gl.Dispose()
    RarityMark $g $(if ($card.ultra) { 'ultra' } else { 'secret' }) 63.5 168
    # sparkles, and prism stars on the corners
    $rnd = New-Object Random ($seed + 23)
    for ($n = 0; $n -lt 5; $n++) { Sparkle $g ($rnd.Next(10, 118)) ($rnd.Next(28, 120)) (1.5 + $rnd.NextDouble() * 2) ([Drawing.Color]::FromArgb(210, 255, 255, 255)) }
    foreach ($p in @(@(4, 4), @(123, 4), @(4, 171), @(123, 171))) {
        Sparkle $g $p[0] $p[1] 5 $line
        Sparkle $g $p[0] $p[1] 2.5 (C '#FFFFFF')
    }
    if ($tp) { SerialPlate $g $tier $tp }
    $g.Dispose()
    Corners $bmp 0 0 127 175 3
    $bmp
}

# an Epic's 32 x 32 icon: a purple card edged in gold, a piece of its art
function DrawEpicIcon($card) {
    $bmp = New-Object Drawing.Bitmap 32, 32
    $g = NewGraphics $bmp
    Rect $g (C '#3A1060') 5 1 26 30
    Outline $g (C '#E3B44C') 5 1 26 30
    $art = EpicArt $card
    for ($y = 0; $y -lt 22; $y++) { for ($x = 0; $x -lt 18; $x++) { Rect $g $art.GetPixel([int]((21 + $x) * $art.Width / 60), [int]((6 + $y) * $art.Height / 84)) (7 + $x) (3 + $y) (7 + $x) (3 + $y) } }
    $art.Dispose()
    Rect $g (C '#E3B44C') 7 26 24 26
    Rect $g (C '#9A4FD6') 8 27 23 28
    $g.Dispose()
    Corners $bmp 5 1 26 30 1
    $bmp
}

# a four-pointed sparkle
function Sparkle($g, [float]$cx, [float]$cy, [float]$r, $c) {
    $b = New-Object Drawing.SolidBrush $c
    $pts = [Drawing.PointF[]]@((New-Object Drawing.PointF $cx, ($cy - $r)), (New-Object Drawing.PointF ($cx + $r * 0.22), ($cy - $r * 0.22)),
        (New-Object Drawing.PointF ($cx + $r), $cy), (New-Object Drawing.PointF ($cx + $r * 0.22), ($cy + $r * 0.22)),
        (New-Object Drawing.PointF $cx, ($cy + $r)), (New-Object Drawing.PointF ($cx - $r * 0.22), ($cy + $r * 0.22)),
        (New-Object Drawing.PointF ($cx - $r), $cy), (New-Object Drawing.PointF ($cx - $r * 0.22), ($cy - $r * 0.22)))
    $g.FillPolygon($b, $pts); $b.Dispose()
}

# a foil gradient across a rectangle (its colours repeating along the diagonal)
function Foil($g, [int]$x, [int]$y, [int]$w, [int]$h, $colors) {
    $lg = New-Object Drawing.Drawing2D.LinearGradientBrush (New-Object Drawing.Rectangle $x, $y, $w, $h), $colors[0], $colors[-1], 55.0
    $blend = New-Object Drawing.Drawing2D.ColorBlend $colors.Count
    $blend.Colors = [Drawing.Color[]]$colors
    $blend.Positions = [float[]](0..($colors.Count - 1) | ForEach-Object { $_ / ($colors.Count - 1) })
    $lg.InterpolationColors = $blend
    $g.FillRectangle($lg, $x, $y, $w, $h); $lg.Dispose()
}
function RarityOf([string]$id) { if ($rarityOf.ContainsKey($id)) { $rarityOf[$id] } else { 'common' } }

# the rarity's mark, middle at (cx, cy): Common a dot, Uncommon a diamond, Rare a star, Epic a star with a gold edge
function RarityMark($g, [string]$rarity, [float]$cx, [float]$cy) {
    $r = $rarities[$rarity]
    $dark = New-Object Drawing.SolidBrush $r.d; $fill = New-Object Drawing.SolidBrush $r.c
    switch ($rarity) {
        'common' { $g.FillEllipse($dark, $cx - 3, $cy - 3, 6, 6); $g.FillEllipse($fill, $cx - 2, $cy - 2, 4, 4) }
        'uncommon' {
            $g.FillPolygon($dark, [Drawing.PointF[]]@((New-Object Drawing.PointF $cx, ($cy - 4)), (New-Object Drawing.PointF ($cx + 4), $cy), (New-Object Drawing.PointF $cx, ($cy + 4)), (New-Object Drawing.PointF ($cx - 4), $cy)))
            $g.FillPolygon($fill, [Drawing.PointF[]]@((New-Object Drawing.PointF $cx, ($cy - 2.6)), (New-Object Drawing.PointF ($cx + 2.6), $cy), (New-Object Drawing.PointF $cx, ($cy + 2.6)), (New-Object Drawing.PointF ($cx - 2.6), $cy)))
        }
        default {
            foreach ($pass in 0, 1) {
                $R = if ($pass -eq 0) { 5.0 } else { 3.6 }
                $pts = @(); for ($i = 0; $i -lt 10; $i++) { $rad = if ($i % 2 -eq 0) { $R } else { $R * 0.45 }; $ang = -[Math]::PI / 2 + $i * [Math]::PI / 5; $pts += New-Object Drawing.PointF ([float]($cx + $rad * [Math]::Cos($ang))), ([float]($cy + $rad * [Math]::Sin($ang))) }
                $b = if ($pass -eq 0) { if ($rarity -eq 'epic') { New-Object Drawing.SolidBrush (C '#E3B44C') } else { $dark } } else { $fill }
                $g.FillPolygon($b, [Drawing.PointF[]]$pts)
            }
        }
    }
    $dark.Dispose(); $fill.Dispose()
}

$cream = C '#F4ECD8'; $creamDark = C '#E6D9BC'
function DrawCard([string]$id, $card, [int]$seed) {
    $k = $kinds[$card.kind]
    $bmp = New-Object Drawing.Bitmap 128, 176
    $g = NewGraphics $bmp
    # the frame and the paper
    Rect $g $k.frame 0 0 127 175
    Rect $g (Shade $k.frame 1.35) 1 1 126 1
    # the rarity's rim, just inside the frame
    $rr = $rarities[(RarityOf $id)]
    $rare = (RarityOf $id) -eq 'rare'
    if ($rare) {
        # a Rare: a blue-silver foil frame, gems in its corners, silver paper
        Foil $g 0 0 128 176 @((C '#0E2250'), (C '#4E86DA'), (C '#DCEBFF'), (C '#3A6CC0'), (C '#0E2250'), (C '#7FB2F6'), (C '#EAF4FF'), (C '#2A58A8'))
        Outline $g (C '#0A1838') 0 0 127 175
        Outline $g (C '#F4FAFF') 3 3 124 172
        $paper = New-Object Drawing.Drawing2D.LinearGradientBrush (New-Object Drawing.Rectangle 4, 4, 120, 168), (C '#F2F6FD'), (C '#D6E2F4'), 80.0
        $g.FillRectangle($paper, 4, 4, 120, 168); $paper.Dispose()
        Noise $bmp 4 4 123 171 4 $seed
    } else {
        Outline $g $rr.d 2 2 125 173
        Outline $g $rr.c 3 3 124 172
        Rect $g $cream 4 4 123 171
        Noise $bmp 4 4 123 171 5 $seed
    }
    # the name plate (the name is written on it in game), short of the Nether orb
    Rect $g $k.frame 6 6 104 21
    Rect $g $k.plate 7 7 103 20
    Rect $g (Shade $k.plate 1.18) 7 7 103 7
    Rect $g (Shade $k.plate 0.82) 7 20 103 20
    # the art window: a soft sky fading to ground, a bevelled edge
    Rect $g $k.frame 8 23 119 99
    $sceneFloor = $null
    if ($card.scene) { $g.SetClip((New-Object Drawing.Rectangle 9, 24, 110, 75)); $sceneFloor = DrawScene $g $card.scene $seed; $g.ResetClip() }
    if (-not $card.scene) {
    $ksky = if ($card.sky) { C $card.sky[0] } else { $k.sky }; $kground = if ($card.sky) { C $card.sky[1] } else { $k.ground }
    for ($y = 24; $y -le 98; $y++) {
        $t = ($y - 24) / 74.0
        $c = if ($t -lt 0.68) { Mix $ksky (Mix $ksky $kground 0.35) ($t / 0.68) } else { Mix (Mix $ksky $kground 0.55) $kground (($t - 0.68) / 0.32) }
        Rect $g $c 9 $y 118 $y
    }
    Noise $bmp 9 24 118 98 3 ($seed + 7)
    $aura = if ($card.aura) { C $card.aura } else { [Drawing.Color]::White }
    if ($rare) {
        # a Rare's art: a night sky, stars, its colour glowing behind it
        for ($y = 24; $y -le 98; $y++) { Rect $g (Mix (C '#08102A') (Mix (C '#1E2E64') $aura 0.25) (($y - 24) / 74.0)) 9 $y 118 $y }
        $rnd = New-Object Random ($seed + 3)
        for ($n = 0; $n -lt 40; $n++) { $sx = $rnd.Next(9, 119); $sy = $rnd.Next(24, 99); Rect $g ([Drawing.Color]::FromArgb($rnd.Next(90, 230), 255, 255, 255)) $sx $sy $sx $sy }
        $path = New-Object Drawing.Drawing2D.GraphicsPath
        $path.AddEllipse(4, 14, 120, 96)
        $pg = New-Object Drawing.Drawing2D.PathGradientBrush $path
        $pg.CenterColor = [Drawing.Color]::FromArgb(230, $aura.R, $aura.G, $aura.B)
        $pg.SurroundColors = [Drawing.Color[]]@([Drawing.Color]::FromArgb(0, $aura.R, $aura.G, $aura.B))
        $g.SetClip((New-Object Drawing.Rectangle 9, 24, 110, 75))
        $g.FillEllipse($pg, 4, 14, 120, 96)
        if ($card.beam) { $bb = New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(110, 200, 250, 255)); $g.FillRectangle($bb, 58, 24, 12, 40); $bb.Dispose() }
        $g.ResetClip()
        $pg.Dispose(); $path.Dispose()
    }
    # faint rays behind the subject
    $rayBrush = New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb($(if ($rare) { 40 } else { 26 }), 255, 255, 255))
    for ($i = 0; $i -lt 12; $i += 2) {
        $a0 = $i * 30; $g.FillPie($rayBrush, -16, -18, 160, 160, $a0 - 90 + 3, 15)
    }
    $rayBrush.Dispose()
    }
    Rect $g $k.frame 8 23 119 23; Rect $g $k.frame 8 99 119 99; Rect $g $k.frame 8 23 8 99; Rect $g $k.frame 119 23 119 99
    $g.SetClip((New-Object Drawing.Rectangle 9, 24, 110, 75))
    if ($card.bg) { BgPatch $g $card.bg $seed }
    # its shadow on the ground, then it
    if ($card.scene) {
        $cx = if ($card.scene.cx) { [double]$card.scene.cx } else { 64 }
        $sw = if ($card.scene.shadow) { [double]$card.scene.shadow } else { 50 }
        $sh = New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(80, 0, 0, 0)); $g.FillEllipse($sh, [float]($cx - $sw / 2), [float]($sceneFloor + 1), [float]$sw, 7); $sh.Dispose()
    } else {
    $sh = New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(60, 0, 0, 0))
    $g.FillEllipse($sh, 30, 84, 68, 10)
    $sh.Dispose()
    }
    if ($card.tilt) { $g.TranslateTransform(64, 60); $g.RotateTransform([float]$card.tilt); $g.TranslateTransform(-64, -60) }
    if ($card.scene -and $card.flat) { $fa = FlatArt $card.flat; Sharp $g $fa 0 0 16 16 $(if ($card.scene.cx) { $card.scene.cx } else { 64 }) $(if ($card.scene.fy) { $card.scene.fy } else { 56 }) $(if ($card.scene.fs) { $card.scene.fs } else { 3.5 }); $fa.Dispose() }
    elseif ($card.scene) { DrawModelOn $g $card.boxes $(if ($card.scene.cx) { [double]$card.scene.cx } else { 64 }) ($sceneFloor + 4) 100 ($sceneFloor + 4 - 27) $(if ($card.scene.max) { [double]$card.scene.max } else { 2.4 }) | Out-Null }
    elseif ($card.flat) { $fa = FlatArt $card.flat; Sharp $g $fa 0 0 16 16 64 $(if ($card.bg) { 61 } else { 58 }) $(if ($card.bg) { 3 } else { 4 }); $fa.Dispose() }
    elseif ($card.bg) { DrawModel $g $card.boxes 34 37 60 44 7.0 | Out-Null }
    else { DrawModel $g $card.boxes 18 30 92 58 7.0 | Out-Null }
    $g.ResetTransform()
    # its props: flat items around it (what it holds, what it's about), so no two cards look alike
    foreach ($pp in $card.props) { $fa = FlatArt $pp.f; Sharp $g $fa 0 0 16 16 $pp.x $pp.y $pp.s; $fa.Dispose() }
    if ($rare) {
        # holographic shine: faint rainbow bands across the art, and sparkles
        $holo = @('#FF6B6B', '#FFD36B', '#7BFF8A', '#6BD8FF', '#B07BFF')
        for ($n = 0; $n -lt 10; $n++) {
            $hb = New-Object Drawing.SolidBrush (C $holo[$n % 5] 30)
            $x0 = -60 + $n * 22
            $g.FillPolygon($hb, [Drawing.PointF[]]@((New-Object Drawing.PointF $x0, 99), (New-Object Drawing.PointF ($x0 + 11), 99), (New-Object Drawing.PointF ($x0 + 86), 24), (New-Object Drawing.PointF ($x0 + 75), 24)))
            $hb.Dispose()
        }
        Sparkle $g 20 32 4 (C '#FFFFFF' 230); Sparkle $g 108 40 3 (C '#FFFFFF' 200); Sparkle $g 100 88 3.5 (C '#FFFFFF' 210); Sparkle $g 26 82 2.5 (C '#FFFFFF' 180)
    }
    $g.ResetClip()
    # the frame's inner light edge
    Rect $g $(if ($rare) { C '#BFE0FF' } else { Mix $k.sky ([Drawing.Color]::White) 0.6 }) 9 24 118 24
    # the type ribbon (written on in game), between the badges
    Rect $g $k.frame 27 101 100 110
    Rect $g (Shade $k.plate 0.9) 28 102 99 109
    Rect $g (Shade $k.plate 1.1) 28 102 99 102
    # its Nether cost, top right: blue soul fire on a night-blue disc (the number written on in game)
    Disc $g 112.5 13.5 11 (C '#050A18') (C '#14244A')
    Sharp $g (Tex 'block\soul_fire_0.png') 0 0 16 16 112.5 13 1
    # a unit's attack (a sword, bottom left: not on passive units) and hearts (bottom right); an item's turns (a clock)
    if ($card.kind -ne 'block' -and $card.kind -ne 'spell') {
        if ($card.kind -ne 'passive') { Disc $g 17 96 10.5 (C '#101014') (C '#3A3A44'); Sharp $g (Tex 'item\iron_sword.png') 0 0 16 16 17 96 1 }
        Sharp $g (Tex 'gui\sprites\hud\heart\full.png') 0 0 9 9 110 96 2
    } elseif ($card.kind -eq 'block') {
        Disc $g 110 96 10.5 (C '#1A1004') (C '#5A3A14'); Sharp $g (Tex 'item\clock_00.png') 0 0 16 16 110 96 1
    }
    # the move panel (written on in game)
    Rect $g (Shade $k.frame 1.6) 8 113 119 146
    Rect $g $creamDark 9 114 118 145
    Rect $g (Mix $creamDark $k.plate 0.25) 9 114 118 125
    Rect $g (Shade $creamDark 0.92) 12 126 115 126
    # the footer: Friendsville's shell (the Base Set's mark), the rarity's mark in the middle
    Rect $g $k.frame 7 163 120 163
    SetMark $g $id
    if ($rare) {
        # the star glows; gems on the frame's corners
        $gl = New-Object Drawing.SolidBrush (C '#6FB0FF' 90); $g.FillEllipse($gl, 56.5, 161, 14, 14); $gl.Dispose()
        foreach ($p in @(@(3, 3), @(124, 3), @(3, 172), @(124, 172))) {
            $gem = [Drawing.PointF[]]@((New-Object Drawing.PointF $p[0], ($p[1] - 3)), (New-Object Drawing.PointF ($p[0] + 3), $p[1]), (New-Object Drawing.PointF $p[0], ($p[1] + 3)), (New-Object Drawing.PointF ($p[0] - 3), $p[1]))
            $gb = New-Object Drawing.SolidBrush (C '#1C3F78'); $g.FillPolygon($gb, $gem); $gb.Dispose()
            Sparkle $g $p[0] $p[1] 2.2 (C '#DDF0FF')
        }
    }
    RarityMark $g (RarityOf $id) 63.5 168
    $g.Dispose()
    Corners $bmp 0 0 127 175 3
    $bmp
}

function DrawIcon([string]$id, $card) {
    $k = $kinds[$card.kind]
    $bmp = New-Object Drawing.Bitmap 32, 32
    $g = NewGraphics $bmp
    Rect $g $k.frame 5 1 26 30
    # (an uncommon or rarer card's icon is edged in its rarity's colour, to spot it in a chest)
    if ((RarityOf $id) -ne 'common') { Outline $g $rarities[(RarityOf $id)].c 5 1 26 30 }
    Rect $g $cream 6 2 25 29
    Rect $g $k.plate 6 2 25 4
    $ksky = if ($card.sky) { C $card.sky[0] } else { $k.sky }; $kground = if ($card.sky) { C $card.sky[1] } else { $k.ground }
    for ($y = 6; $y -le 22; $y++) { Rect $g (Mix $ksky $kground (($y - 6) / 16.0)) 7 $y 24 $y }
    $g.SetClip((New-Object Drawing.Rectangle 7, 6, 18, 17))
    if ($card.tilt) { $g.TranslateTransform(16, 14.5); $g.RotateTransform([float]$card.tilt); $g.TranslateTransform(-16, -14.5) }
    if ($card.flat) { $fa = FlatArt $card.flat; Sharp $g $fa 0 0 16 16 16 14.5 1; $fa.Dispose() }
    else { DrawModel $g $card.boxes 7 6 18 17 3.0 | Out-Null }
    $g.ResetTransform()
    if ($card.props) { $fa = FlatArt $card.props[0].f; Sharp $g $fa 0 0 16 16 21 18.5 0.5; $fa.Dispose() }
    $g.ResetClip()
    Rect $g (Shade $k.plate 0.9) 8 24 23 25
    Rect $g $creamDark 8 27 23 28
    $g.Dispose()
    Corners $bmp 5 1 26 30 1
    $bmp
}

# â”€â”€ the back: deep blue, a gold lattice, the shell in a gold medallion â”€â”€
function DrawBack() {
    $bmp = New-Object Drawing.Bitmap 128, 176
    $g = NewGraphics $bmp
    $navy = C '#18284E'; $gold = C '#E3B44C'; $goldDark = C '#9A6E1C'
    Rect $g $goldDark 0 0 127 175
    Rect $g $gold 2 2 125 173
    Rect $g $navy 4 4 123 171
    $pen = New-Object Drawing.Pen ([Drawing.Color]::FromArgb(70, 227, 180, 76)), 1
    for ($i = -176; $i -lt 300; $i += 12) { $g.DrawLine($pen, $i, 4, $i + 168, 172); $g.DrawLine($pen, $i + 168, 4, $i, 172) }
    $pen.Dispose()
    Rect $g $gold 4 4 123 4; Rect $g $gold 4 171 123 171
    Outline $g $goldDark 8 8 119 167
    # the medallion
    $mb = New-Object Drawing.SolidBrush $goldDark; $g.FillEllipse($mb, 30, 54, 68, 68); $mb.Dispose()
    $mb = New-Object Drawing.SolidBrush $gold; $g.FillEllipse($mb, 32, 56, 64, 64); $mb.Dispose()
    $mb = New-Object Drawing.SolidBrush (C '#24386A'); $g.FillEllipse($mb, 36, 60, 56, 56); $mb.Dispose()
    # a ring of stars round it
    for ($i = 0; $i -lt 12; $i++) {
        $ang = $i * [Math]::PI / 6
        $sx = [int](64 + [Math]::Cos($ang) * 40); $sy = [int](88 + [Math]::Sin($ang) * 40)
        Rect $g $gold $sx ($sy - 1) $sx ($sy + 1); Rect $g $gold ($sx - 1) $sy ($sx + 1) $sy
    }
    Shell $g (C '#F4D58A') $goldDark 64 100 20
    # corner shells
    foreach ($c in @(@(18, 22), @(110, 22), @(18, 162), @(110, 162))) { Shell $g $gold $goldDark $c[0] $c[1] 5 }
    $g.Dispose()
    Corners $bmp 0 0 127 175 3
    $bmp
}

# â”€â”€ the Base Set booster pack: foil, crimped top and bottom, three heads â”€â”€
# a booster pack: its two colours and the three heads on it (left, right, the big one in front)
function DrawPack($from = '#3A1C6E', $to = '#1C7A8E', $left = 'skeleton', $right = 'zombie', $mid = 'creeper') {
    $bmp = New-Object Drawing.Bitmap 128, 176
    $g = NewGraphics $bmp
    $silver = C '#C9D2DC'; $silverDark = C '#7C8794'
    for ($y = 0; $y -lt 176; $y++) { for ($x = 0; $x -lt 128; $x++) {
        $t = ($x * 0.4 + $y) / 227.0
        $bmp.SetPixel($x, $y, (Mix (C $from) (C $to) $t))
    } }
    # shine streaks
    $streak = New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(34, 255, 255, 255))
    foreach ($o in @(-40, -10, 50, 90)) { $g.FillPolygon($streak, [Drawing.Point[]]@((New-Object Drawing.Point ($o), 176), (New-Object Drawing.Point ($o + 14), 176), (New-Object Drawing.Point ($o + 80), 0), (New-Object Drawing.Point ($o + 66), 0))) }
    $streak.Dispose()
    # sparkles
    $rnd = New-Object Random 11
    for ($i = 0; $i -lt 26; $i++) { $sx = $rnd.Next(6, 122); $sy = $rnd.Next(22, 156); $a = $rnd.Next(120, 255)
        Rect $g ([Drawing.Color]::FromArgb($a, 255, 255, 255)) $sx $sy $sx $sy
        if ($i % 4 -eq 0) { Rect $g ([Drawing.Color]::FromArgb($a / 2, 255, 255, 255)) ($sx - 1) $sy ($sx + 1) $sy; Rect $g ([Drawing.Color]::FromArgb($a / 2, 255, 255, 255)) $sx ($sy - 1) $sx ($sy + 1) } }
    # the crimped strips (the top one tears off)
    foreach ($band in @(@(0, 16), @(160, 175))) {
        for ($y = $band[0]; $y -le $band[1]; $y++) { for ($x = 0; $x -lt 128; $x++) {
            $c = if ((($x + $y) % 4) -lt 2) { $silver } else { Shade $silver 0.88 }
            $bmp.SetPixel($x, $y, $c)
        } }
    }
    Rect $g $silverDark 0 16 127 16; Rect $g $silverDark 0 160 127 160
    for ($x = 0; $x -lt 128; $x += 2) { Rect $g $silverDark $x 17 $x 17 }
    # the title band (FRIENDSVILLE TRADING CARDS is written on it in game) and the base set label band
    Rect $g ([Drawing.Color]::FromArgb(150, 10, 8, 30)) 0 22 127 46
    Rect $g (C '#E3B44C') 0 22 127 22; Rect $g (C '#E3B44C') 0 46 127 46
    Rect $g ([Drawing.Color]::FromArgb(150, 10, 8, 30)) 0 136 127 152
    Rect $g (C '#E3B44C') 0 136 127 136; Rect $g (C '#E3B44C') 0 152 127 152
    # three heads, the creeper in front
    $glowB = New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(50, 255, 240, 200)); $g.FillEllipse($glowB, 14, 52, 100, 80); $glowB.Dispose()
    DrawModel $g $cards[$left].boxes 10 58 50 50 4.0 | Out-Null
    DrawModel $g $cards[$right].boxes 68 58 50 50 4.0 | Out-Null
    DrawModel $g $cards[$mid].boxes 34 70 60 62 5.0 | Out-Null
    Shell $g (C '#F4D58A') (C '#9A6E1C') 64 34 7
    $g.Dispose()
    $bmp
}

function DrawPackIcon($pack) {
    $bmp = New-Object Drawing.Bitmap 32, 32
    $g = NewGraphics $bmp
    $g.InterpolationMode = [Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.PixelOffsetMode = [Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $g.DrawImage($pack, 5, 1, 22, 30)
    $g.Dispose()
    $bmp
}

# â”€â”€ the card table (client/CardGameScreen) â”€â”€

# the play mat, 480 x 270, stretched over the screen: Shellby's half dusky violet, yours deep teal, a faint gold
# lattice, a big faded shell in the middle, a gold line between the halves, rune rings where the items go, dark edges
function DrawBoard() {
    $W = 480; $H = 270
    $bmp = New-Object Drawing.Bitmap $W, $H
    $g = NewGraphics $bmp
    $top = C '#22143A'; $mid = C '#16243C'; $bot = C '#0E2E36'
    for ($y = 0; $y -lt $H; $y++) {
        $t = $y / ($H - 1.0)
        $c = if ($t -lt 0.5) { Mix $top $mid ($t * 2) } else { Mix $mid $bot (($t - 0.5) * 2) }
        Rect $g $c 0 $y ($W - 1) $y
    }
    $pen = New-Object Drawing.Pen ([Drawing.Color]::FromArgb(14, 227, 180, 76)), 1
    for ($i = -$H; $i -lt $W + $H; $i += 18) { $g.DrawLine($pen, $i, 0, $i + $H, $H); $g.DrawLine($pen, $i + $H, 0, $i, $H) }
    $pen.Dispose()
    # rune rings (the item spots sit about here, on the left)
    $ring = New-Object Drawing.Pen ([Drawing.Color]::FromArgb(30, 227, 180, 76)), 1
    foreach ($cy in @(72, 198)) { foreach ($r in @(34, 40)) { $g.DrawEllipse($ring, 56 - $r, $cy - $r, 2 * $r, 2 * $r) } }
    $g.DrawEllipse($ring, 160, 55, 160, 160); $g.DrawEllipse($ring, 150, 45, 180, 180)
    $ring.Dispose()
    # the faded shell
    Shell $g ([Drawing.Color]::FromArgb(22, 244, 213, 138)) ([Drawing.Color]::FromArgb(30, 154, 110, 28)) 240 168 52
    # stars
    $rnd = New-Object Random 5
    for ($i = 0; $i -lt 70; $i++) { $sx = $rnd.Next(0, $W); $sy = $rnd.Next(0, $H); Rect $g ([Drawing.Color]::FromArgb($rnd.Next(20, 70), 255, 240, 210)) $sx $sy $sx $sy }
    # the gold line down the middle, fading at its ends, a diamond in the middle
    for ($x = 0; $x -lt $W; $x++) {
        $a = [int](150 * [Math]::Max(0, 1 - [Math]::Abs($x - $W / 2) / ($W / 2.0)))
        Rect $g ([Drawing.Color]::FromArgb($a, 227, 180, 76)) $x 135 $x 135
        Rect $g ([Drawing.Color]::FromArgb([int]($a / 3), 227, 180, 76)) $x 133 $x 133
        Rect $g ([Drawing.Color]::FromArgb([int]($a / 3), 227, 180, 76)) $x 137 $x 137
    }
    $gb = New-Object Drawing.SolidBrush (C '#E3B44C')
    $g.FillPolygon($gb, [Drawing.Point[]]@((New-Object Drawing.Point 240, 129), (New-Object Drawing.Point 246, 135), (New-Object Drawing.Point 240, 141), (New-Object Drawing.Point 234, 135)))
    $gb.Dispose()
    # dark edges
    for ($i = 0; $i -lt 36; $i++) { Outline $g ([Drawing.Color]::FromArgb([int](4 * (36 - $i)), 0, 0, 0)) $i $i ($W - 1 - $i) ($H - 1 - $i) }
    $g.Dispose()
    $bmp
}

# a player's plate, 150 x 44: a dark gold-edged plaque, a round well for their face (left), a big round well for their
# heart (right); the name, the face, the heart and the numbers go on in game. 	int: Shellby's violet or your teal
function DrawPlate($tint) {
    $bmp = New-Object Drawing.Bitmap 150, 44
    $g = NewGraphics $bmp
    $gold = C '#E3B44C'; $goldDark = C '#7A5410'
    Rect $g $goldDark 20 6 130 37
    Rect $g $gold 20 7 130 36
    for ($y = 8; $y -le 35; $y++) { Rect $g (Mix (Shade $tint 1.3) (Shade $tint 0.6) (($y - 8) / 27.0)) 20 $y 130 $y }
    Rect $g (Shade $gold 0.7) 44 30 112 30
    Disc $g 22 22 21 $goldDark $gold
    Disc $g 22 22 18.5 (C '#05080F') (C '#0C1424')
    Disc $g 128 22 21 $goldDark $gold
    Disc $g 128 22 18.5 (C '#1A0406') (C '#3A0A10')
    $g.Dispose()
    $bmp
}

# Shellby's face for his plate, 32 x 32: his shell on the sea
# a challenger's portrait at the card table (gui/cards/foe_<id>.png, 32 x 32): their skin's face on a gradient
function DrawFoe($skin, $top, $bottom) {
    $bmp = New-Object Drawing.Bitmap 32, 32
    $g = NewGraphics $bmp
    for ($y = 0; $y -lt 32; $y++) { Rect $g (Mix (C $top) (C $bottom) ($y / 31.0)) 0 $y 31 $y }
    $src = [Drawing.Bitmap]::FromFile((Join-Path $PSScriptRoot "..\src\main\resources\assets\capitalism\textures\entity\npc\$skin.png"))
    $g.InterpolationMode = [Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
    $g.PixelOffsetMode = [Drawing.Drawing2D.PixelOffsetMode]::Half
    # the villager head's front (8 x 10 at 8,8) and the hat brim over it
    $g.DrawImage($src, (New-Object Drawing.Rectangle 6, 2, 20, 25), (New-Object Drawing.Rectangle 8, 8, 8, 10), [Drawing.GraphicsUnit]::Pixel)
    $g.DrawImage($src, (New-Object Drawing.Rectangle 6, 2, 20, 25), (New-Object Drawing.Rectangle 40, 8, 8, 10), [Drawing.GraphicsUnit]::Pixel)
    # the nose
    $g.DrawImage($src, (New-Object Drawing.Rectangle 14, 17, 5, 10), (New-Object Drawing.Rectangle 24, 2, 2, 4), [Drawing.GraphicsUnit]::Pixel)
    $src.Dispose()
    $g.Dispose()
    $bmp
}

function DrawShellby() {
    $bmp = New-Object Drawing.Bitmap 32, 32
    $g = NewGraphics $bmp
    for ($y = 0; $y -lt 32; $y++) { Rect $g (Mix (C '#2A9EC8') (C '#105070') ($y / 31.0)) 0 $y 31 $y }
    Shell $g (C '#F4B07A') (C '#8A4A22') 16 24 13
    $g.Dispose()
    $bmp
}

# the Guard shield, 16 x 16
function DrawGuard() {
    $bmp = New-Object Drawing.Bitmap 16, 16
    $g = NewGraphics $bmp
    $pts = [Drawing.Point[]]@((New-Object Drawing.Point 2, 1), (New-Object Drawing.Point 14, 1), (New-Object Drawing.Point 14, 8), (New-Object Drawing.Point 8, 15), (New-Object Drawing.Point 2, 8))
    $b = New-Object Drawing.SolidBrush (C '#1E2228'); $g.FillPolygon($b, $pts); $b.Dispose()
    $pts2 = [Drawing.Point[]]@((New-Object Drawing.Point 3, 2), (New-Object Drawing.Point 13, 2), (New-Object Drawing.Point 13, 8), (New-Object Drawing.Point 8, 13), (New-Object Drawing.Point 3, 8))
    $b = New-Object Drawing.SolidBrush (C '#A8B4C0'); $g.FillPolygon($b, $pts2); $b.Dispose()
    Rect $g (C '#E3B44C') 7 3 8 11; Rect $g (C '#E3B44C') 4 5 11 6
    $g.Dispose()
    $bmp
}

# `make_cards.ps1 model <id>`: that card's 3D model big on a stormy night, as Epic art (tools/epic_art/<id>.png), for an
# Epic with no painted art yet
# a booster box's 32 x 32 icon (item/card_box_<set>.png): a box in the set's colours, its pack on the front
function DrawBoxIcon($pack, $from, $to) {
    $bmp = New-Object Drawing.Bitmap 32, 32
    $g = NewGraphics $bmp
    $a = C $from; $b = C $to
    $top = Shade (Mix $a $b 0.7) 1.35; $side = Shade (Mix $a $b 0.5) 0.6
    $g.FillPolygon((New-Object Drawing.SolidBrush $top), [Drawing.Point[]]@((New-Object Drawing.Point 2, 11), (New-Object Drawing.Point 7, 5), (New-Object Drawing.Point 30, 5), (New-Object Drawing.Point 25, 11)))
    $g.FillPolygon((New-Object Drawing.SolidBrush $side), [Drawing.Point[]]@((New-Object Drawing.Point 25, 11), (New-Object Drawing.Point 30, 5), (New-Object Drawing.Point 30, 25), (New-Object Drawing.Point 25, 30)))
    for ($y = 11; $y -le 29; $y++) { Rect $g (Mix $a $b (($y - 11) / 18.0)) 2 $y 24 $y }
    # the lid's edge in gold, and the pack on the front
    Rect $g (C '#E3B44C') 2 11 24 11; Rect $g (C '#E3B44C') 2 13 24 13
    $g.InterpolationMode = [Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.PixelOffsetMode = [Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $g.DrawImage($pack, 7, 14, 12, 16)
    $g.InterpolationMode = [Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
    # outline
    $pen = New-Object Drawing.Pen (C '#140C1C'), 1
    $g.DrawPolygon($pen, [Drawing.Point[]]@((New-Object Drawing.Point 1, 11), (New-Object Drawing.Point 7, 4), (New-Object Drawing.Point 31, 4), (New-Object Drawing.Point 31, 25), (New-Object Drawing.Point 25, 31), (New-Object Drawing.Point 1, 31)))
    $g.DrawLine($pen, 25, 11, 25, 31); $g.DrawLine($pen, 1, 11, 25, 11); $g.DrawLine($pen, 25, 11, 31, 4)
    $pen.Dispose()
    $g.Dispose()
    $bmp
}

# the three sets' packs: Base Set violet to teal; Miner Glory deep stone to copper; End Stone the void to purpur.
# Each: the pack (gui/cards/pack_<set>.png), its icon (item/card_pack_<set>.png), its booster box (item/card_box_<set>.png)
function SavePacks($sg, $rows) {
    $packs = @(
        @('base', @('#3A1C6E', '#1C7A8E', 'skeleton', 'zombie', 'creeper')),
        @('miner_glory', @('#2A2622', '#A0601E', 'goat', 'axolotl', 'warden')),
        @('end_stone', @('#120A22', '#8A4AA0', 'endermite', 'shulker', 'void_walker')))
    $pk = 1
    foreach ($p in $packs) {
        $a = $p[1]
        $pack = DrawPack $a[0] $a[1] $a[2] $a[3] $a[4]; $pack.Save((Join-Path $guiOut "pack_$($p[0]).png"), [Drawing.Imaging.ImageFormat]::Png)
        $pi = DrawPackIcon $pack; $pi.Save((Join-Path $itemOut "card_pack_$($p[0]).png"), [Drawing.Imaging.ImageFormat]::Png)
        $bx = DrawBoxIcon $pack $a[0] $a[1]; $bx.Save((Join-Path $itemOut "card_box_$($p[0]).png"), [Drawing.Imaging.ImageFormat]::Png)
        if ($sg) {
            $sg.DrawImage($pack, 4 + $pk * 132, 4 + $rows * 180, 64, 88)
            $sg.DrawImage($pi, 4 + $pk * 132 + 70, 4 + $rows * 180)
            $sg.DrawImage($bx, 4 + $pk * 132 + 70, 4 + $rows * 180 + 40)
        }
        $pi.Dispose(); $bx.Dispose(); $pack.Dispose()
        $pk++
    }
}

# the Legendary Pack (only from Friendsville's Sunken Tiki Chest): black foil to gold, extra gold glitter and a gold
# frame; the Elder Guardian, the Void Walker and the Warden on it. Its pack and icon (no booster box).
function SaveLegendary() {
    $pack = DrawPack '#0C0804' '#B8861C' 'elder_guardian' 'void_walker' 'warden'
    # the crimped strips in gold foil, not silver
    foreach ($band in @(@(0, 17), @(159, 175))) { for ($y = $band[0]; $y -le $band[1]; $y++) { for ($x = 0; $x -lt 128; $x++) {
        $px = $pack.GetPixel($x, $y); $l = ($px.R + $px.G + $px.B) / 765.0
        $pack.SetPixel($x, $y, [Drawing.Color]::FromArgb(255, [int][Math]::Min(255, 255 * $l * 1.05), [int](205 * $l), [int](90 * $l)))
    } } }
    $g = NewGraphics $pack
    $rnd = New-Object Random 23
    for ($i = 0; $i -lt 40; $i++) { $sx = $rnd.Next(4, 124); $sy = $rnd.Next(48, 134); $a = $rnd.Next(140, 255)
        Rect $g ([Drawing.Color]::FromArgb($a, 255, 216, 96)) $sx $sy $sx $sy
        if ($i % 3 -eq 0) { Rect $g ([Drawing.Color]::FromArgb([int]($a / 2), 255, 240, 180)) ($sx - 1) $sy ($sx + 1) $sy; Rect $g ([Drawing.Color]::FromArgb([int]($a / 2), 255, 240, 180)) $sx ($sy - 1) $sx ($sy + 1) } }
    Outline $g (C '#E3B44C') 1 18 126 158
    Outline $g (C '#7A5410') 2 19 125 157
    $g.Dispose()
    $pack.Save((Join-Path $guiOut "pack_legendary.png"), [Drawing.Imaging.ImageFormat]::Png)
    $pi = DrawPackIcon $pack; $pi.Save((Join-Path $itemOut "card_pack_legendary.png"), [Drawing.Imaging.ImageFormat]::Png)
    $pi.Dispose(); $pack.Dispose()
}

# `make_cards.ps1 packs`: just the packs, their icons and booster boxes (and the Legendary Pack)
if ($args[0] -eq 'packs') { SavePacks $null 0; SaveLegendary; exit }
if ($args[0] -eq 'legendary') { SaveLegendary; exit }

if ($args[0] -eq 'model') {
    $id = $args[1]
    $W = 330; $H = 460
    $bmp = New-Object Drawing.Bitmap $W, $H
    $g = NewGraphics $bmp
    for ($y = 0; $y -lt $H; $y++) { Rect $g (Mix (C '#0A1030') (C '#3A2A6A') ($y / [double]$H)) 0 $y ($W - 1) $y }
    $rnd = New-Object Random 7
    $pen = New-Object Drawing.Pen ([Drawing.Color]::FromArgb(220, 170, 220, 255)), 4
    foreach ($bolt in 0..2) {
        $x = 40 + $bolt * 120 + $rnd.Next(-20, 20); $y = 0
        while ($y -lt 200) { $nx = $x + $rnd.Next(-30, 30); $ny = $y + $rnd.Next(20, 45); $g.DrawLine($pen, $x, $y, $nx, $ny); $x = $nx; $y = $ny }
    }
    $glow = New-Object Drawing.Drawing2D.GraphicsPath
    $glow.AddEllipse(20, 120, 290, 290)
    $pg = New-Object Drawing.Drawing2D.PathGradientBrush $glow
    $pg.CenterColor = [Drawing.Color]::FromArgb(200, 90, 168, 255); $pg.SurroundColors = [Drawing.Color[]]@([Drawing.Color]::FromArgb(0, 90, 168, 255))
    $g.FillPath($pg, $glow)
    DrawModel $g $cards[$id].boxes 45 140 240 250 40 | Out-Null
    $bmp.Save((Join-Path $PSScriptRoot "epic_art\$id.png"), [Drawing.Imaging.ImageFormat]::Png)
    "Wrote epic_art\$id.png"
    return
}
# `make_cards.ps1 tiers <id>`: that Epic plain and in each numbered tier (%LOCALAPPDATA%\Temp\vr\epic_tiers.png)
if ($args[0] -eq 'tiers') {
    $id = $args[1]
    $out = New-Object Drawing.Bitmap (5 * 128 * 3 + 60), (176 * 3 + 30)
    $og = [Drawing.Graphics]::FromImage($out)
    $og.Clear((C '#1A1420')); $og.InterpolationMode = 'NearestNeighbor'; $og.PixelOffsetMode = 'Half'
    $font = New-Object Drawing.Font 'Segoe UI', 12, ([Drawing.FontStyle]::Bold)
    $n = 0
    foreach ($t in 0, 25, 10, 5, 1) {
        $tier = if ($t) { $t } else { $null }
        $face = DrawEpic $id $cards[$id] 1000
        $og.DrawImage($face, 10 + $n * (128 * 3 + 10), 26, 128 * 3, 176 * 3)
        $face.Save((Join-Path $env:LOCALAPPDATA "Temp\vr\tier_$t.png"), [Drawing.Imaging.ImageFormat]::Png)
        $title = if ($t) { "/$t  $((TierLook $t).name)" } else { 'Epic (unnumbered)' }
        $og.DrawString($title, $font, [Drawing.Brushes]::Gold, 10 + $n * (128 * 3 + 10) + 120, 3)
        $face.Dispose(); $n++
    }
    $out.Save((Join-Path $env:LOCALAPPDATA 'Temp\vr\epic_tiers.png'), [Drawing.Imaging.ImageFormat]::Png)
    return
}
# `make_cards.ps1 compare <id>`: that Epic in each style side by side (%LOCALAPPDATA%\Temp\vr\epic_compare.png), nothing else
if ($args[0] -eq 'compare') {
    $id = $args[1]
    $out = New-Object Drawing.Bitmap (3 * 128 * 3 + 40), (176 * 3 + 30)
    $og = [Drawing.Graphics]::FromImage($out)
    $og.Clear((C '#1A1420')); $og.InterpolationMode = 'NearestNeighbor'; $og.PixelOffsetMode = 'Half'
    $font = New-Object Drawing.Font 'Segoe UI', 12, ([Drawing.FontStyle]::Bold)
    $n = 0
    foreach ($s in 8, 12, 16) {
        $style = $s
        $face = DrawEpic $id $cards[$id] 1000
        $og.DrawImage($face, 10 + $n * (128 * 3 + 10), 26, 128 * 3, 176 * 3)
        $og.DrawString("$s-bit", $font, [Drawing.Brushes]::Gold, 10 + $n * (128 * 3 + 10) + 160, 3)
        $face.Dispose(); $n++
    }
    $out.Save((Join-Path $env:LOCALAPPDATA 'Temp\vr\epic_compare.png'), [Drawing.Imaging.ImageFormat]::Png)
    return
}
# â”€â”€ out â”€â”€
# make_cards.ps1 samples: the new look tried on a few cards (tools/card_samples: each card's new face, and
# compare.png: the old one left, the new one right), the real cards untouched
if ($args[0] -eq 'samples') {
    $G = 'entity\'
    $CR = 'entity\creeper\creeper.png'; $PG = 'entity\piglin\piglin.png'; $EN = 'entity\enderman\enderman.png'; $PL = 'entity\illager\pillager.png'
    $samples = [ordered]@{
        drunk_creeper = @{ kind = 'hostile'; tilt = 18; aura = '#FFB040'; bg = 'bubbles'; boxes = @((HeadFx $CR @{ hue = -75; sat = 1.3; bright = 1.1; cheeks = '#FF4070'; eyes = '#7A1020' })) }
        frost_creeper = @{ card = 'creeper'; kind = 'hostile'; aura = '#A0E0FF'; bg = 'frost'; boxes = @((HeadFx $CR @{ hue = 95; sat = 1.1; eyes = '#E0F8FF' })) }
        broken_creeper = @{ card = 'creeper'; kind = 'hostile'; bg = 'smoke'; boxes = @((HeadFx $CR @{ sat = 0.25; bright = 1.25; cracks = 16; broken = 22; seed = 4 })) }
        mossy_creeper = @{ card = 'creeper'; kind = 'hostile'; bg = 'spores'; boxes = @((HeadFx $CR @{ sat = 0.1; bright = 1.15; moss = 260; cracks = 6; eyes = '#FFD040'; seed = 9 })) }
        piglin_thief = @{ kind = 'hostile'; aura = '#FFD040'; bg = 'gold'; boxes = @((HeadFx $PG @{ mask = '#18141C'; maskRows = @(2, 4); seed = 2 } 10 8 8), (Bx $PG 31 1 4 4 1 3 0 8)) }
        scrapper = @{ kind = 'neutral'; bg = 'sparks'; boxes = @((HeadFx $PG @{ sat = 0.35; tint = '#C8B8A8'; scar = 1; bandage = 1; seed = 5 } 10 8 8), (Bx $PG 31 1 4 4 1 3 0 8 @{ fx = @{ sat = 0.35; tint = '#C8B8A8' } })) }
        void_walker = @{ kind = 'hostile'; aura = '#C040FF'; bg = 'void'; sky = @('#3A1858', '#0E0618'); boxes = @((HeadFx $EN @{ tint = '#B080FF'; cracks = 6; seed = 3 }), (Bx 'entity\enderman\enderman_eyes.png' 0 0 8 8 8 0 0 0 @{ glow = 1; fx = @{ hue = 40 } })) }
        charged_test = @{ card = 'creeper'; kind = 'hostile'; bg = 'lightning'; boxes = @((HeadFx $CR @{ eyes = '#80E0FF' })) }
        blaze_test = @{ card = 'creeper'; kind = 'hostile'; bg = 'flames'; boxes = @((HeadFx $CR @{ hue = -100; sat = 1.2; eyes = '#FFE040'; cracks = 5; seed = 6 })) }
        pillager_scout = @{ kind = 'hostile'; sky = @('#F8C890', '#B86A48'); boxes = @((HeadFx $PL @{ patch = 'right'; seed = 1 } 8 10 8), (Bx $PL 24 0 2 4 2 3 1 8)) }
    }
    $outDir = Join-Path $PSScriptRoot 'card_samples'
    if (-not (Test-Path $outDir)) { New-Item -ItemType Directory $outDir | Out-Null }
    $keys = @($cards.Keys)
    $cmp = New-Object Drawing.Bitmap (2 * 530 + 8), (([Math]::Ceiling($samples.Count / 2)) * 360 + 8)
    $cg = [Drawing.Graphics]::FromImage($cmp); $cg.Clear((C '#30343A')); $cg.InterpolationMode = 'NearestNeighbor'
    $n = 0
    foreach ($id in $samples.Keys) {
        $as = if ($samples[$id].card) { $samples[$id].card } else { $id }
        $face = DrawCard $as $samples[$id] (1000 + [Array]::IndexOf($keys, $as) * 37)
        $face.Save((Join-Path $outDir "$id.png"), [Drawing.Imaging.ImageFormat]::Png)
        $old = [Drawing.Bitmap]::FromFile((Join-Path $guiOut "$as.png"))
        # (not $px: PowerShell names ignore case, and $PX is the 3D projection)
        $cmpX = 8 + ($n % 2) * 530; $cmpY = 8 + [Math]::Floor($n / 2) * 360
        $cg.DrawImage($old, $cmpX, $cmpY, 256, 352); $cg.DrawImage($face, $cmpX + 262, $cmpY, 256, 352)
        $old.Dispose(); $face.Dispose(); $n++
    }
    $cg.Dispose()
    $cmp.Save((Join-Path $outDir 'compare.png'), [Drawing.Imaging.ImageFormat]::Png)
    "samples: $n"
    exit
}
$rows = [Math]::Ceiling($cards.Count / 8)
$sheet = New-Object Drawing.Bitmap (8 * 132 + 4), (($rows + 2) * 180 + 4 + 40)
$sg = [Drawing.Graphics]::FromImage($sheet)
$sg.Clear((C '#30343A'))
$i = 0
# make_cards.ps1 only <id> <id>...: just those cards (their sparkle seeds stay the same)
$onlyIds = if ($args[0] -eq 'only') { @($args | Select-Object -Skip 1) } else { $null }
foreach ($id in $cards.Keys) {
    if ($onlyIds -and $onlyIds -notcontains $id) { $i++; continue }
    $face = if ($cards[$id].epic) { DrawEpic $id $cards[$id] (1000 + $i * 37) } else { DrawCard $id $cards[$id] (1000 + $i * 37) }
    $face.Save((Join-Path $guiOut "$id.png"), [Drawing.Imaging.ImageFormat]::Png)
    # an Epic's numbered versions (/25 /10 /5 /1), for the gallery (tools/card_tiers)
    if ($cards[$id].epic) {
        $tierOut = Join-Path $PSScriptRoot 'card_tiers'
        if (-not (Test-Path $tierOut)) { New-Item -ItemType Directory $tierOut | Out-Null }
        foreach ($t in 25, 10, 5, 1) {
            $tier = $t
            $tf = DrawEpic $id $cards[$id] (1000 + $i * 37)
            $tf.Save((Join-Path $tierOut "${id}_$t.png"), [Drawing.Imaging.ImageFormat]::Png); $tf.Dispose()
            # the game's copy: its plate blank (the game writes the card's own number on it)
            $blankPlate = $true
            $tf = DrawEpic $id $cards[$id] (1000 + $i * 37)
            $gameTiers = Join-Path $guiOut 'tiers'
            if (-not (Test-Path $gameTiers)) { New-Item -ItemType Directory $gameTiers | Out-Null }
            $tf.Save((Join-Path $gameTiers "${id}_$t.png"), [Drawing.Imaging.ImageFormat]::Png); $tf.Dispose()
            $blankPlate = $false
        }
        $tier = $null
    }
    $icon = if ($cards[$id].epic) { DrawEpicIcon $cards[$id] } else { DrawIcon $id $cards[$id] }
    $icon.Save((Join-Path $itemOut "card_$id.png"), [Drawing.Imaging.ImageFormat]::Png)
    $sg.DrawImage($face, 4 + ($i % 8) * 132, 4 + [Math]::Floor($i / 8) * 180)
    $sg.DrawImage($icon, 4 + ($i % 8) * 132 + 96, 4 + [Math]::Floor($i / 8) * 180 + 140)
    $face.Dispose(); $icon.Dispose()
    $i++
}
if ($onlyIds) { "cards: only " + ($onlyIds -join ', '); exit }
$back = DrawBack; $back.Save((Join-Path $guiOut 'back.png'), [Drawing.Imaging.ImageFormat]::Png)
$sg.DrawImage($back, 4 + 0 * 132, 4 + $rows * 180); $back.Dispose()
# the three sets' packs: Base Set violet to teal; Miner Glory deep stone to copper; End Stone the void to purpur
SavePacks $sg $rows
foreach ($f in @(@('bobby', '#3C8A3C', '#16401A'), @('holly', '#D070B0', '#501848'), @('nigel', '#D0A030', '#504010'), @('sleeves', '#7040B0', '#200C40'))) {
    $fc = DrawFoe "island_$($f[0])" $f[1] $f[2]; $fc.Save((Join-Path $guiOut "foe_$($f[0]).png"), [Drawing.Imaging.ImageFormat]::Png); $fc.Dispose()
}
$board = DrawBoard; $board.Save((Join-Path $guiOut 'board.png'), [Drawing.Imaging.ImageFormat]::Png)
$sg.DrawImage($board, 4, 4 + ($rows + 1) * 180, 240, 135); $board.Dispose()
$pl = DrawPlate (C '#3A2458'); $pl.Save((Join-Path $guiOut 'plate_foe.png'), [Drawing.Imaging.ImageFormat]::Png); $sg.DrawImage($pl, 260, 4 + ($rows + 1) * 180); $pl.Dispose()
$pl = DrawPlate (C '#1E4A52'); $pl.Save((Join-Path $guiOut 'plate_you.png'), [Drawing.Imaging.ImageFormat]::Png); $sg.DrawImage($pl, 260, 4 + ($rows + 1) * 180 + 50); $pl.Dispose()
$sb = DrawShellby; $sb.Save((Join-Path $guiOut 'shellby.png'), [Drawing.Imaging.ImageFormat]::Png); $sg.DrawImage($sb, 420, 4 + ($rows + 1) * 180); $sb.Dispose()
$gd = DrawGuard; $gd.Save((Join-Path $guiOut 'guard.png'), [Drawing.Imaging.ImageFormat]::Png); $sg.DrawImage($gd, 460, 4 + ($rows + 1) * 180, 32, 32); $gd.Dispose()
$sg.Dispose()
$sheet.Save((Join-Path $env:LOCALAPPDATA 'Temp\vr\cards_preview.png'), [Drawing.Imaging.ImageFormat]::Png)
"cards: $i"
