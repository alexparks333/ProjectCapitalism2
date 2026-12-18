# The Gender Hat's 20 villager looks (designer/VillagerLook, Designer.md > The Gender Hat): each a 64x64 overlay drawn
# over a villager (client/VillagerLookLayer, after its job outfit), in the villager texture's layout:
#   head (8x10x8 at 0,0): top 8..15 x 0..7, right side 0..7 x 8..17, face 8..15 x 8..17, left side 16..23, back 24..31
#   the face: brow row 13 (cols 9-14), eyes row 14 (white 9, iris 10, iris 13, white 14), mouth corners row 16 (10, 13);
#   the nose covers cols 11-12 from row 15 down
#   robe (8x20x6 at 0,38): top 6..13 x 38..43, right 0..5 x 44..63, front 6..13, left 14..19, back 20..27
# Also the hat's item icon (textures/item/gender_hat.png). Run: powershell -File tools\make_villager_looks.ps1
Add-Type -AssemblyName System.Drawing
$root = Split-Path $PSScriptRoot -Parent
$outDir = Join-Path $root 'src\main\resources\assets\capitalism\textures\entity\villager_look'
New-Item -ItemType Directory -Force $outDir | Out-Null

function Col([string]$hex) { [Drawing.Color]::FromArgb(255, [Convert]::ToInt32($hex.Substring(0, 2), 16), [Convert]::ToInt32($hex.Substring(2, 2), 16), [Convert]::ToInt32($hex.Substring(4, 2), 16)) }
function Shade([Drawing.Color]$c, [double]$f) { [Drawing.Color]::FromArgb(255, [Math]::Min(255, [int]($c.R * $f)), [Math]::Min(255, [int]($c.G * $f)), [Math]::Min(255, [int]($c.B * $f))) }

$script:bmp = $null
$script:rng = $null
function Px([int]$x, [int]$y, $c) { if ($x -ge 0 -and $x -lt 64 -and $y -ge 0 -and $y -lt 64) { $script:bmp.SetPixel($x, $y, $(if ($c -is [string]) { Col $c } else { $c })) } }
function Clear-Px([int]$x, [int]$y) { $script:bmp.SetPixel($x, $y, [Drawing.Color]::Transparent) }
function Rect([int]$x0, [int]$y0, [int]$w, [int]$h, $c) { for ($y = $y0; $y -lt $y0 + $h; $y++) { for ($x = $x0; $x -lt $x0 + $w; $x++) { Px $x $y $c } } }
# hair-like: the colour with a random lighter / darker strand here and there
function Hairy([int]$x0, [int]$y0, [int]$w, [int]$h, [Drawing.Color]$c) {
    for ($y = $y0; $y -lt $y0 + $h; $y++) { for ($x = $x0; $x -lt $x0 + $w; $x++) {
        $r = $script:rng.NextDouble()
        Px $x $y $(if ($r -lt 0.18) { Shade $c 0.8 } elseif ($r -lt 0.30) { Shade $c 1.15 } else { $c })
    } }
}

# ── hair ──
function Hair([string]$hex, [string]$style) {
    $c = Col $hex
    Hairy 8 0 8 8 $c                       # the top of the head
    switch ($style) {
        'short' { Hairy 0 8 8 4 $c; Hairy 16 8 8 4 $c; Hairy 24 8 8 6 $c; Hairy 8 8 8 1 $c; Px 8 9 $c; Px 15 9 $c }
        'bob'   { Hairy 0 8 8 7 $c; Hairy 16 8 8 7 $c; Hairy 24 8 8 8 $c; Hairy 8 8 8 2 $c; Rect 8 10 1 4 $c; Rect 15 10 1 4 $c }
        'long'  {
            Hairy 0 8 8 10 $c; Hairy 16 8 8 10 $c; Hairy 24 8 8 10 $c; Hairy 8 8 8 1 $c
            Rect 8 9 1 9 $c; Rect 15 9 1 9 $c
            Hairy 20 44 8 8 $c; Hairy 0 44 6 3 $c; Hairy 14 44 6 3 $c   # down the back of the robe
        }
        'bangs' {
            Hairy 0 8 8 10 $c; Hairy 16 8 8 10 $c; Hairy 24 8 8 10 $c; Hairy 8 8 8 3 $c
            Rect 8 11 1 7 $c; Rect 15 11 1 7 $c
            Hairy 20 44 8 9 $c
        }
        'bun'   { Hairy 0 8 8 4 $c; Hairy 16 8 8 4 $c; Hairy 24 8 8 7 $c; Hairy 8 8 8 1 $c; Rect 26 9 4 4 (Shade $c 0.75); Rect 10 1 4 4 (Shade $c 0.85) }
        'ponytail' { Hairy 0 8 8 4 $c; Hairy 16 8 8 4 $c; Hairy 24 8 8 6 $c; Hairy 8 8 8 1 $c; Hairy 23 44 2 12 $c }
        'messy' {
            Hairy 0 8 8 10 $c; Hairy 16 8 8 10 $c; Hairy 24 8 8 10 $c; Hairy 8 8 8 2 $c
            Rect 8 10 1 6 $c; Rect 15 10 1 7 $c; Hairy 20 44 8 6 $c
            # bald patches and frizz
            for ($k = 0; $k -lt 26; $k++) { Clear-Px ($script:rng.Next(0, 32)) ($script:rng.Next(9, 18)) }
            foreach ($p in @(@(9, 1), @(13, 0), @(11, 3), @(14, 5), @(2, 9), @(21, 10), @(27, 15))) { Px $p[0] $p[1] (Shade $c 1.3) }
        }
    }
}

# ── the face ──
function Brows([string]$hex) { Px 11 13 'BE886C'; Px 12 13 'BE886C'; if ($hex) { Rect 9 13 2 1 $hex; Rect 13 13 2 1 $hex } }
function Lashes { Px 8 14 '1A1010'; Px 15 14 '1A1010'; Px 8 13 '1A1010'; Px 15 13 '1A1010' }
function Lips([string]$hex) { Rect 10 16 4 1 $hex }
function Blush { Px 9 15 'E88080'; Px 14 15 'E88080' }
function Glasses([string]$hex) { Px 8 14 $hex; Px 11 14 $hex; Px 12 14 $hex; Px 15 14 $hex; Rect 9 13 2 1 $hex; Rect 13 13 2 1 $hex; Rect 9 15 2 1 $hex; Rect 13 15 2 1 $hex; Px 7 14 $hex; Px 16 14 $hex }
# a band all the way round the head at row y
function Band([int]$y, [string]$hex) { Rect 0 $y 32 1 $hex }
# a cap of colour over the top and the first rows all round (a hat painted on)
function Cap([string]$hex, [int]$rows) { Rect 8 0 8 8 $hex; Rect 0 8 32 $rows $hex }

# ── her whole outfit: a top over the robe (and the body under it), sleeves down her arms (her hands left bare), and a
# skirt to match (dress_<id>.png, client/VillagerLookLayer's hips and flared skirt). top, sleeves, skirt ──
$outfitOf = [ordered]@{
    church_lady = @('7A3AA0', '7A3AA0', '6A2A90'); crackhead_carol = @('8A8070', '8A8070', '4A5A7A'); karen = @('E8D8B0', 'E8D8B0', '9A8A6A')
    cat_lady = @('8A6A9A', '8A6A9A', '5A5A6A'); gym_girl = @('FF60A0', 'FF60A0', '2A2A2E'); grandma = @('B0C8E0', 'B0C8E0', '8AA0C0')
    goth = @('1A1A1A', '1A1A1A', '2A0A2A'); valley_girl = @('FF90C8', 'FF90C8', 'FF70B0'); hippie = @('E08A30', 'E8C060', 'C05A20')
    biker_babe = @('1E1E22', '1E1E22', '2A3A5A'); soccer_mom = @('50A0D0', '50A0D0', 'D0C8B0'); witchy_aunt = @('4A2A6A', '4A2A6A', '2A1A3A')
    cowgirl = @('C04040', 'C04040', '3A5A8A'); lunch_lady = @('E0E0E0', 'E0E0E0', '6A7A8A'); influencer = @('F8F0F0', 'F8F0F0', 'F0B0C8')
    trailer_park_queen = @('6A9A6A', '6A9A6A', '3A4A7A'); nun = @('161618', '161618', '161618'); librarian = @('4A6A5A', '4A6A5A', '6A4A3A')
    fortune_teller = @('8A2A6A', '8A2A6A', '5A1A5A'); pirate_wench = @('F0E8D8', 'F0E8D8', '6A1A10'); rich_wife = @('C01830', 'C01830', 'B01028')
}
# fabric: the colour with a soft weave
function Fabric([int]$x0, [int]$y0, [int]$w, [int]$h, [Drawing.Color]$c) {
    for ($y = $y0; $y -lt $y0 + $h; $y++) { for ($x = $x0; $x -lt $x0 + $w; $x++) {
        Px $x $y $(if (($x + $y) % 4 -eq 0) { Shade $c 0.92 } elseif ($script:rng.NextDouble() -lt 0.06) { Shade $c 1.08 } else { $c })
    } }
}
function Outfit($o) {
    $top = Col $o[0]; $sleeve = Col $o[1]
    Fabric 0 38 28 26 $top            # the robe, every side
    Fabric 16 20 28 18 $top           # the body under it
    Rect 9 44 2 2 'BE886C'              # a scoop neck
    Fabric 44 22 16 12 $sleeve        # the upper arms
    Fabric 40 38 24 8 $sleeve         # the folded forearms...
    # ...her hands bare: the middle of the bar's top (46-49, rows 38-41), front (46-49, 42-45), bottom (54-57, 38-41), back (58-61, 42-45)
    foreach ($hand in @(@(46, 38), @(46, 42), @(54, 38), @(58, 42))) { for ($y = $hand[1]; $y -lt $hand[1] + 4; $y++) { for ($x = $hand[0]; $x -lt $hand[0] + 4; $x++) { Clear-Px $x $y } } }
}

$looks = [ordered]@{
    church_lady = {
        Hair 'C8B070' 'short'; Brows '5A4030'; Lashes; Lips 'E06080'; Blush
        Cap '7A3AA0' 2; Band 10 'F0D040'; Px 13 9 'FFFFFF'; Px 12 9 'F0D040'; Px 14 9 'FFFFFF'           # her Sunday hat, a flower on it
        for ($x = 6; $x -lt 14; $x += 2) { Px $x 44 'F8F8F0' }; Px 7 45 'F8F8F0'; Px 12 45 'F8F8F0'       # pearls
    }
    crackhead_carol = {
        Hair '8A6A3A' 'messy'; Brows '4A3020'
        Px 10 14 'C01010'; Px 13 14 'C01010'; Px 9 14 'F0D0D0'; Px 14 14 'F0D0D0'                         # bloodshot eyes
        Px 9 15 '6A4060'; Px 10 15 '6A4060'; Px 13 15 '6A4060'; Px 14 15 '6A4060'                         # bags under them
        Px 10 16 'E8D890'; Px 13 16 '101010'                                                              # a tooth, and a gap
        Px 6 50 '806040'; Px 11 47 '806040'; Px 9 56 '605030'                                             # stains on the robe
    }
    karen = {
        Hair 'F0D890' 'short'; Rect 16 8 8 7 (Col 'F0D890'); Rect 15 9 1 5 'F0D890'; Rect 24 8 8 4 'C8A860'  # the cut: long on one side, short at the back
        Rect 9 1 6 2 '101010'; Px 9 3 '3080C0'; Px 14 3 '3080C0'                                         # sunglasses on her head
        Brows '6A5030'; Lashes; Lips 'C04060'
    }
    cat_lady = {
        Hair 'A0A0A0' 'bun'; Brows '606060'; Glasses '403020'; Lips 'C08080'
        foreach ($p in @(@(7, 46), @(10, 50), @(12, 47), @(8, 55), @(13, 58), @(1, 50), @(16, 52), @(22, 49), @(25, 56))) { Px $p[0] $p[1] $(if (($p[0] + $p[1]) % 2) { 'F0F0F0' } else { 'E09040' }) }  # cat hair
    }
    gym_girl = {
        Hair '3A2414' 'ponytail'; Band 10 'FF60A0'; Brows '2A1A10'; Lashes; Lips 'D07080'; Blush
    }
    grandma = {
        Hair 'E8E8E8' 'short'; foreach ($p in @(@(9, 2), @(12, 1), @(14, 4), @(10, 6), @(2, 9), @(5, 10), @(18, 9), @(21, 10), @(26, 9), @(29, 11))) { Px $p[0] $p[1] 'FF90C0' }  # curlers
        Brows 'C0C0C0'; Glasses 'C0A040'; Lips 'C06070'
        Px 6 44 'C0A040'; Px 13 44 'C0A040'; Px 7 45 'C0A040'; Px 12 45 'C0A040'                         # the glasses' chain
    }
    goth = {
        Hair '101010' 'bangs'; Brows '101010'; Lashes; Px 9 13 '5A1A6A'; Px 14 13 '5A1A6A'; Lips '1A1A1A'
        for ($x = 6; $x -lt 14; $x++) { Px $x 44 '202020' }; Px 9 45 'C0C0C0'; Px 10 45 'C0C0C0'            # a choker with a silver charm
    }
    valley_girl = {
        Hair 'FFE070' 'long'; Band 9 'FF80C0'; Brows 'C0A040'; Lashes; Lips 'FF4090'; Blush; Px 13 17 'FF90D0'; Px 14 17 'FF90D0'   # bubblegum
    }
    hippie = {
        Hair '8A5A30' 'long'
        for ($x = 0; $x -lt 32; $x++) { Px $x 9 $(@('F04040', 'F0D040', 'FFFFFF', '40A040')[$x % 4]) }      # flower crown
        Glasses 'E08030'; Px 10 14 'F0A040'; Px 13 14 'F0A040'; Lips 'C07060'
        Rect 6 46 8 1 'F0A040'; Rect 6 48 8 1 '40A0C0'; Rect 6 50 8 1 'C040C0'                             # tie-dye
    }
    biker_babe = {
        Hair '2A1A10' 'long'; Cap 'C02020' 1; Px 10 1 'FFFFFF'; Px 13 3 'FFFFFF'; Px 9 5 'FFFFFF'; Px 14 6 'FFFFFF'   # bandana
        Brows '1A1010'; Lashes; Lips 'A01020'
        Rect 6 44 8 20 '1E1E22'; Rect 0 44 6 20 '1E1E22'; Rect 14 44 6 20 '1E1E22'; Rect 9 44 1 20 'B0B0B8'   # leather jacket, zip
    }
    soccer_mom = {
        Hair 'B08050' 'bob'; Rect 8 9 8 1 'FFFFFF'; Rect 0 9 8 1 'FFFFFF'; Rect 16 9 8 1 'FFFFFF'; Rect 24 9 8 1 'FFFFFF'  # visor
        Brows '6A4A30'; Lips 'E090A0'; Blush; Rect 11 50 2 3 'F0A020'; Px 11 49 'FFFFFF'                    # a juice box
    }
    witchy_aunt = {
        Hair '8A3A1A' 'bun'; Brows '5A2010'; Lashes; Px 9 13 '7A40A0'; Px 14 13 '7A40A0'; Lips '903040'
        Px 7 45 '9A60E0'; Px 9 46 '40D0C0'; Px 11 46 '9A60E0'; Px 13 45 '40D0C0'                             # crystals
    }
    cowgirl = {
        Hair 'C05020' 'short'; Rect 6 44 2 7 (Col 'C05020'); Rect 12 44 2 7 (Col 'C05020')                  # braids
        Cap '7A4A20' 2; Band 10 '4A2A10'                                                                     # the hat
        Brows '8A3A10'; Lashes; Px 9 15 '9A5A30'; Px 10 15 '9A5A30'; Px 13 15 '9A5A30'; Px 14 15 '9A5A30'    # freckles
        Lips 'C04040'
    }
    lunch_lady = {
        Hair '909090' 'short'
        for ($y = 0; $y -lt 8; $y++) { for ($x = 8; $x -lt 16; $x++) { if (($x + $y) % 2 -eq 0) { Px $x $y 'E0E0E0' } } }   # hairnet
        for ($x = 0; $x -lt 32; $x += 2) { Px $x 9 'E0E0E0'; Px ($x + 1) 10 'E0E0E0' }
        Brows '505050'; Lips 'C03030'; Px 14 16 '3A2010'                                                     # a mole
        Rect 6 46 8 14 'F0F0F0'                                                                              # apron
    }
    influencer = {
        Hair 'F4F0E0' 'long'; Brows '8A7A60'; Lashes; Px 8 12 '1A1010'; Px 15 12 '1A1010'
        Rect 10 16 4 2 'FF5090'; Blush; Px 9 16 'E88080'; Px 14 16 'E88080'                                  # duck lips
    }
    trailer_park_queen = {
        Hair 'F0E0A0' 'bob'; Rect 8 0 8 3 '5A3A20'                                                           # dark roots
        foreach ($p in @(@(9, 4), @(12, 5), @(14, 3), @(1, 9), @(19, 9), @(27, 10))) { Px $p[0] $p[1] 'FF80B0' }   # curlers
        Brows '5A3A20'; Lashes; Lips 'D02050'
        Px 14 16 'F8F8F8'; Px 15 16 'F8F8F8'; Px 15 15 'FF6020'                                              # a cigarette
    }
    nun = {
        Rect 8 0 8 8 '161618'; Rect 0 8 8 10 '161618'; Rect 16 8 8 10 '161618'; Rect 8 8 8 1 'F8F8F8'; Rect 8 9 1 9 'F8F8F8'; Rect 15 9 1 9 'F8F8F8'; Px 8 8 'F8F8F8'  # the habit, its white band
        Rect 24 8 8 10 '161618'; Brows '5A4030'
        Rect 0 44 20 20 '161618'; Rect 20 44 8 20 '161618'; Rect 6 44 8 2 'F8F8F8'                            # black robe, white collar
        Rect 9 47 2 5 'C0A040'; Rect 8 48 4 1 'C0A040'                                                       # cross
    }
    librarian = {
        Hair '6A4020' 'bun'; Px 11 0 'F0D040'; Px 12 1 'F0D040'; Px 13 2 '303030'                              # a pencil in her bun
        Brows '4A2A10'; Glasses '202020'; Lips 'A05060'
        Rect 0 44 6 20 '4A6A5A'; Rect 14 44 6 20 '4A6A5A'; Rect 6 44 2 20 '4A6A5A'; Rect 12 44 2 20 '4A6A5A'   # cardigan
    }
    fortune_teller = {
        Hair '1A1010' 'long'; Cap '6A2A8A' 2; for ($x = 0; $x -lt 32; $x += 2) { Px $x 10 'F0C040' }            # headscarf with coins
        Brows '1A1010'; Lashes; Px 9 13 '4A8AC0'; Px 14 13 '4A8AC0'; Lips '901020'
        foreach ($s in @(0, 16)) { Px ($s + 3) 15 'F0C040'; Px ($s + 2) 16 'F0C040'; Px ($s + 4) 16 'F0C040'; Px ($s + 3) 17 'F0C040' }   # hoops
    }
    pirate_wench = {
        Hair '6A1A10' 'long'; Cap 'B01818' 1; Px 11 2 'FFFFFF'; Px 13 5 'FFFFFF'
        Brows '3A1008'; Lashes; Lips 'C01828'
        Rect 9 13 2 2 '101010'; Rect 0 12 8 1 '101010'; Rect 16 12 8 1 '101010'; Rect 24 12 8 1 '101010'; Px 8 12 '101010'; Px 15 12 '101010'   # eyepatch
    }
    rich_wife = {
        Hair 'FAF2DC' 'long'; Rect 9 1 6 2 '101010'; Px 9 3 'D0A040'; Px 14 3 'D0A040'                       # platinum blonde, designer shades on her head
        Brows '8A7050'; Lashes; Px 8 12 '1A1010'; Px 15 12 '1A1010'; Lips 'E01030'; Blush; Px 14 15 '3A1A10'  # bold lips, a beauty mark
        Rect 6 44 8 1 'F0F8FF'; Px 7 45 'A0E8FF'; Px 9 45 'FFFFFF'; Px 10 46 'A0E8FF'; Px 12 45 'FFFFFF'      # a diamond necklace
        Rect 6 52 8 1 'E8C040'; Rect 0 52 6 1 'E8C040'; Rect 14 52 6 1 'E8C040'; Rect 20 52 8 1 'E8C040'      # a gold belt
        Rect 44 30 16 1 'E8C040'                                                                             # gold bracelets
    }
}

$i = 0
foreach ($id in $looks.Keys) {
    $script:bmp = New-Object Drawing.Bitmap 64, 64
    $script:rng = New-Object System.Random (1000 + $i)
    Outfit $outfitOf[$id]
    & $looks[$id]
    $script:bmp.Save((Join-Path $outDir "$id.png"), [Drawing.Imaging.ImageFormat]::Png)
    $script:bmp.Dispose()
    $i++
}
"looks: $i"

# ── her hair (client/VillagerLookLayer's 3D hair: long, a bob, a bun or a ponytail): hair_<id>.png, 64x64, all hair,
# in her hair colour (the Nun's is her black veil) ──
$hairOf = [ordered]@{ church_lady = 'C8B070'; crackhead_carol = '8A6A3A'; karen = 'F0D890'; cat_lady = 'A0A0A0'; gym_girl = '3A2414'
    grandma = 'E8E8E8'; goth = '101010'; valley_girl = 'FFE070'; hippie = '8A5A30'; biker_babe = '2A1A10'; soccer_mom = 'B08050'
    witchy_aunt = '8A3A1A'; cowgirl = 'C05020'; lunch_lady = '909090'; influencer = 'F4F0E0'; trailer_park_queen = 'F0E0A0'
    nun = '161618'; librarian = '6A4020'; fortune_teller = '1A1010'; pirate_wench = '6A1A10'; rich_wife = 'FAF2DC' }
$k = 0
foreach ($id in $hairOf.Keys) {
    $script:bmp = New-Object Drawing.Bitmap 64, 64
    $script:rng = New-Object System.Random (5000 + $k)
    $hc = Col $hairOf[$id]
    # strands: each column a little lighter or darker, top to bottom, so it reads as hair
    for ($x = 0; $x -lt 64; $x++) {
        $f = 0.85 + $script:rng.NextDouble() * 0.3
        for ($y = 0; $y -lt 64; $y++) { Px $x $y $(if ($script:rng.NextDouble() -lt 0.08) { Shade $hc ($f * 0.85) } else { Shade $hc $f }) }
    }
    $script:bmp.Save((Join-Path $outDir "hair_$id.png"), [Drawing.Imaging.ImageFormat]::Png)
    $script:bmp.Dispose()
    $k++
}
"hair: $k"

# ── her skirt: dress_<id>.png (the skirt box at 0,0: its sides rows 9-17, a darker hem at the bottom; the hips at 0,24: a
# waistband along their top) ──
$k = 0
foreach ($id in $outfitOf.Keys) {
    $script:bmp = New-Object Drawing.Bitmap 64, 64
    $script:rng = New-Object System.Random (9000 + $k)
    $sc = Col $outfitOf[$id][2]
    Fabric 0 0 64 64 $sc
    Rect 0 15 64 3 (Shade $sc 0.7)                       # the hem
    Rect 0 32 64 1 (Shade $sc 0.65)                      # the waistband
    if ($id -eq 'rich_wife') { Rect 0 15 64 3 'E8C040'; for ($x = 0; $x -lt 64; $x += 3) { Px $x 16 'FFF4B0' } }   # a gold hem, glinting
    if ($id -eq 'fortune_teller') { for ($x = 0; $x -lt 64; $x += 2) { Px $x 16 'F0C040' } }   # coins on her hem
    if ($id -eq 'cowgirl') { Rect 0 32 64 1 '6A4020'; for ($x = 1; $x -lt 64; $x += 8) { Px $x 32 'D0D0D0' } }   # a belt and buckles
    $script:bmp.Save((Join-Path $outDir "dress_$id.png"), [Drawing.Imaging.ImageFormat]::Png)
    $script:bmp.Dispose()
    $k++
}
"dresses: $k"

# ── the hat's icon: a pink wide-brimmed sun hat with a ribbon and a white flower ──
$icon = New-Object Drawing.Bitmap 16, 16
$script:bmp = $icon
$pink = Col 'F27BB0'; $deep = Col 'C0457E'; $lite = Col 'FFB0D4'; $line = Col '6A1A40'
Rect 1 10 14 2 $pink; Rect 0 11 1 1 $line; Rect 15 11 1 1 $line; Rect 1 12 14 1 $line; Rect 1 9 14 1 $lite   # the brim
Rect 4 4 8 6 $pink; Rect 4 3 8 1 $line; Rect 3 4 1 6 $line; Rect 12 4 1 6 $line; Rect 5 4 3 2 $lite          # the crown
Rect 4 8 8 1 $deep; Rect 12 8 1 1 $deep; Px 13 9 $deep; Px 13 10 $deep; Px 14 10 $deep                        # the ribbon, its tail
Px 6 7 'FFFFFF'; Px 5 6 'FFFFFF'; Px 7 6 'FFFFFF'; Px 6 5 'FFFFFF'; Px 6 6 'F0D040'                             # a flower
$icon.Save((Join-Path $root 'src\main\resources\assets\capitalism\textures\item\gender_hat.png'), [Drawing.Imaging.ImageFormat]::Png)
$icon.Dispose()
"icon: done"

# ── Loyalty (textures/item/loyalty.png): a pink heart on a gold coin ──
$script:bmp = New-Object Drawing.Bitmap 16, 16
$gold = Col 'E8C040'; $goldD = Col 'A07818'; $goldL = Col 'FFF0A0'
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
    $d = [Math]::Sqrt([Math]::Pow($x - 7.5, 2) + [Math]::Pow($y - 7.5, 2))
    if ($d -le 7.4) { Px $x $y $(if ($d -gt 6.4) { $goldD } elseif ($x + $y -lt 11) { $goldL } else { $gold }) }
} }
$heart = @('..XX..XX..', '.XXXXXXXX.', '.XXXXXXXX.', '..XXXXXX..', '...XXXX...', '....XX....')
for ($r = 0; $r -lt $heart.Count; $r++) { for ($q = 0; $q -lt 10; $q++) { if ($heart[$r][$q] -eq 'X') { Px (3 + $q) (5 + $r) $(if ($r -lt 2 -and $q -lt 4) { 'FFB0D0' } else { 'F0408A' }) } } }
$script:bmp.Save((Join-Path $root 'src\main\resources\assets\capitalism\textures\item\loyalty.png'), [Drawing.Imaging.ImageFormat]::Png)
$script:bmp.Dispose()
"loyalty: done"
