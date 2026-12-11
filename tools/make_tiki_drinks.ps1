# The second round of tiki drinks (Bartending.md > The tiki drinks): the Coconut, the 13 drinks (16x16 items, in the
# style of tools/make_cocktails.ps1, whose helpers this loads) and their 7 effect icons (18x18, like
# tools/make_effect_icons.ps1). Coconut Water uses the tinted juice pitcher and bucket (no texture of its own).
# Run: powershell -ExecutionPolicy Bypass -File tools\make_tiki_drinks.ps1
. (Join-Path $PSScriptRoot 'make_cocktails.ps1') -Only '__none__' | Out-Null
$out = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures\item'

# an icon from a 16-row letter grid and a palette "k=RRGGBB ..." ('.' = clear)
function Grid($name, $pal, $rows) {
    $map = @{}
    foreach ($p in $pal.Split(' ')) { $k, $v = $p.Split('='); if ($v.Length -eq 6) { $v = 'FF' + $v }; $map[[string]$k] = Hex $v }
    $b = New-Icon
    for ($y = 0; $y -lt 16; $y++) { $row = $rows[$y]; for ($x = 0; $x -lt 16; $x++) { $ch = [string]$row[$x]; if ($ch -ne '.') { $b.SetPixel($x, $y, $map[$ch]) } } }
    Save $b $name
}
# a little paper umbrella on the rim
function Umbrella($b, $x, $y, $col) {
    P $b ($x) ($y) $col; P $b ($x + 1) ($y) $col; P $b ($x + 2) ($y) $col; P $b ($x + 1) ($y - 1) (Lighter $col 50)
    P $b ($x + 1) ($y + 1) (Hex 'FF8A6A40'); P $b ($x + 1) ($y + 2) (Hex 'FF8A6A40')
}
function PineWedge($b, $x, $y) { P $b $x $y (Hex 'FFF5D547'); P $b ($x + 1) $y (Hex 'FFE8B820'); P $b $x ($y - 1) (Hex 'FF5AA03C') }
function Cherry($b, $x, $y) { P $b $x $y (Hex 'FFD01830'); P $b ($x + 1) $y (Hex 'FFA01020'); P $b ($x + 1) ($y - 1) (Hex 'FF3C7A2A') }
function Straw($b, $x, $y0, $y1, $col) { for ($y = $y0; $y -le $y1; $y++) { P $b $x $y $col } }

# glass shapes of their own: a hurricane glass (tulip, waist, bulb, on a short stem) and a wide party bowl
$HURRICANE = @(@(2,5,10), @(3,5,10), @(4,6,9), @(5,6,9), @(6,7,8), @(7,6,9), @(8,5,10), @(9,5,10), @(10,5,10), @(11,6,9))
$BOWL      = @(@(8,1,14), @(9,1,14), @(10,2,13), @(11,2,13), @(12,3,12), @(13,4,11))

# ── the Coconut ──
Grid 'coconut' 'k=3A2414 d=5A3820 m=7A5030 l=9A6A40 h=B88A58 e=2A180C' @(
    '................',
    '................',
    '.....dddddd.....',
    '...ddmmmmmmdd...',
    '..dmmlhmmlmmmd..',
    '..dmlhmmmmmlmd..',
    '.dmmhmekemmmmmd.',
    '.dmlmmmmmmmlmmd.',
    '.dmmmlmekmmmmld.',
    '.dmmmmmmmmlmmmd.',
    '.dmlmmmmmmmmlmd.',
    '..dmmmlmmmmmmd..',
    '..ddmmmmmlmmdd..',
    '...kddmmmmddk...',
    '.....kkkkkk.....',
    '................')

# ── the drinks ──
$b = New-Icon; Glass $b $HIGHBALL 4 @(@(0, (Hex 'FFF0A040')), @(10, (Hex 'FFE05A3A'))); Umbrella $b 10 2 (Hex 'FFE8508A'); Cherry $b 5 3; Save $b 'bahama_mama'
$b = New-Icon; Glass $b $HIGHBALL 4 @(@(0, (Hex 'FFF6EDCB')), @(6, (Hex 'FFD8283A')), @(8, (Hex 'FFF6EDCB')), @(10, (Hex 'FFD8283A')), @(12, (Hex 'FFF6EDCB'))); PineWedge $b 10 3; Save $b 'lava_flow'
$b = New-Icon; Glass $b $MARTINI 3 @(,@(0, (Hex 'FF2EA8F0'))) -noBottom; Stem $b 9 13; P $b 12 2 (Hex 'FF8CD84A'); P $b 13 2 (Hex 'FF5AA83A'); P $b 12 1 (Hex 'FFB8F07A'); Save $b 'blue_lagoon'
$b = New-Icon; Glass $b $ROCKS 7 @(,@(0, (Hex 'FFE8B878'))); foreach ($p in @(@(6,7), @(8,7), @(9,7), @(7,7))) { P $b $p[0] $p[1] (Hex 'FF8A5A2A') }; P $b 10 6 (Hex 'FFF08A20'); P $b 11 6 (Hex 'FFD86A10'); P $b 11 5 (Hex 'FFF0A040'); Save $b 'painkiller'
$b = New-Icon; Glass $b $HURRICANE 3 @(@(0, (Hex 'FFF07A2A')), @(8, (Hex 'FFD8302A'))); Stem $b 13 13; Cherry $b 10 2; PineWedge $b 4 2; Save $b 'hurricane'
$b = New-Icon; Glass $b $BOWL 9 @(@(0, (Hex 'FFE85A1A')), @(11, (Hex 'FFB02A10'))); foreach ($p in @(@(7,7,'FFFFE060'), @(8,6,'FFFFB030'), @(8,7,'FFFF8020'), @(7,5,'FFFFD040'), @(9,7,'FFFF6010'), @(6,7,'FFFFA030'), @(8,4,'FFFFE890'))) { P $b $p[0] $p[1] (Hex $p[2]) }; Straw $b 3 4 8 (Hex 'FF40B8E8'); Straw $b 12 3 8 (Hex 'FFE8508A'); Straw $b 13 5 8 (Hex 'FFF5D547'); Save $b 'lava_bowl'
$b = New-Icon; Glass $b $ROCKS 7 @(@(0, (Hex 'FF2E88D8')), @(11, (Hex 'FF1E5AA8'))); foreach ($p in @(@(6,9), @(7,10), @(7,11), @(8,12), @(9,10))) { P $b $p[0] $p[1] (Hex 'FFD02030') }; P $b 8 6 (Hex 'FF8A96A4'); P $b 8 5 (Hex 'FF8A96A4'); P $b 9 6 (Hex 'FF6A7684'); P $b 9 4 (Hex 'FFB0BCC8'); Save $b 'shark_bite'
$b = New-Icon; Glass $b $COUPE 5 @(,@(0, (Hex 'FFE8D870'))) -noBottom; Stem $b 9 13; foreach ($p in @(@(11,1,'FFF4F4F4'), @(12,2,'FFE8E8E8'), @(11,2,'FFFFFFFF'), @(12,3,'FFD8D8D8'), @(13,3,'FFF4F4F4'), @(12,4,'FF8A8A8A'))) { P $b $p[0] $p[1] (Hex $p[2]) }; Save $b 'test_pilot'
$b = New-Icon; Glass $b $HIGHBALL 4 @(@(0, (Hex 'FFE0A848')), @(11, (Hex 'FFC8862A'))); foreach ($p in @(@(6,3), @(7,2), @(8,3), @(7,3))) { P $b $p[0] $p[1] (Hex 'FF3CA03A') }; P $b 10 3 (Hex 'FF8CC84A'); P $b 11 3 (Hex 'FF5A9A30'); Save $b 'suffering_bastard'
$b = New-Icon; Glass $b $HIGHBALL 4 @(@(0, (Hex 'FFA02A5A')), @(9, (Hex 'FFE85A2A'))); Umbrella $b 10 2 (Hex 'FF3C8AE8'); Cherry $b 5 3; Save $b 'rum_runner'
Grid 'coco_loco' 'k=3A2414 d=5A3820 m=7A5030 l=9A6A40 w=FBF8F0 c=E8E0D0 s=E8508A u=F5D547 t=8A6A40' @(
    '...........uuu..',
    '..........uuuuu.',
    '....s.......t...',
    '....s.......t...',
    '.....s......t...',
    '..dddsdddddtdd..',
    '.dwwwcwwwwwwwwd.',
    '.dmwwwwwwcwwwmd.',
    '.dmmlmmmmmmlmmd.',
    '.dmlmmmmmmmmmld.',
    '.dmmmmlmmmmmmmd.',
    '..dmmmmmmlmmmd..',
    '..ddmlmmmmmmdd..',
    '...kddmmmmddk...',
    '.....kkkkkk.....',
    '................')
$b = New-Icon; Glass $b $COUPE 5 @(,@(0, (Hex 'FFF0C030'))) -noBottom; Stem $b 9 13; foreach ($p in @(@(4,2,'FFFFF4B0'), @(11,1,'FFFFE860'), @(13,3,'FFFFF4B0'), @(2,4,'FFFFE860'))) { P $b $p[0] $p[1] (Hex $p[2]) }; Save $b 'beachcombers_gold'
$b = New-Icon; Glass $b $HIGHBALL 4 @(,@(0, (Hex 'FFF2EEDC'))); foreach ($p in @(@(6,6), @(7,6), @(8,9), @(9,9), @(6,12), @(7,12))) { P $b $p[0] $p[1] (Hex 'FFCCF0FF') }; PineWedge $b 10 3; Save $b 'coconut_cooler'

# ── the effect icons (18x18, the grid centered) ──
$effects = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures\mob_effect'
function Icon($name, $palette, $rows) {
    $b = New-Object System.Drawing.Bitmap 18, 18
    $h = $rows.Count; $w = $rows[0].Length
    $ox = [int][Math]::Floor((18 - $w) / 2); $oy = [int][Math]::Floor((18 - $h) / 2)
    for ($y = 0; $y -lt $h; $y++) {
        for ($x = 0; $x -lt $w; $x++) {
            $ch = [string]$rows[$y][$x]
            if ($ch -eq '.') { continue }
            $b.SetPixel($ox + $x, $oy + $y, [System.Drawing.Color]::FromArgb([Convert]::ToInt32("FF" + $palette[$ch], 16)))
        }
    }
    $b.Save((Join-Path $effects "$name.png"), [System.Drawing.Imaging.ImageFormat]::Png)
    $b.Dispose()
    Write-Output "$name.png"
}

# Gale Force: three gusts of wind
Icon 'gale_force' @{ w = 'E8F8FF'; b = '9ADCE8'; d = '5AA8C0' } @(
    '.....bbbbb..',
    'wwwwwwwwwb..',
    '.........d..',
    '..bbbb......',
    '.wwwwwwwwwb.',
    '..........d.',
    'bbbbb.......',
    'wwwwwwwb....',
    '.......d....')
# Frenzy: a shark fin cutting the water
Icon 'frenzy' @{ k = '3A4656'; g = '7A8A9C'; l = 'B0BCC8'; b = '2E88D8'; w = 'CCEEFF' } @(
    '.....k......',
    '....kgk.....',
    '....kglk....',
    '...kgggk....',
    '...kggglk...',
    '..kgggggk...',
    '.wkggggglkw.',
    'bbbbbbbbbbbb',
    '.bbwbbbbwbb.')
# Test Pilot: a feather
Icon 'test_pilot' @{ w = 'F4F4F4'; l = 'D8E0E8'; g = '9AA4B0'; k = '5A6470' } @(
    '.........ww.',
    '.......wwlw.',
    '......wwlgw.',
    '.....wwlgw..',
    '....wwlgw...',
    '...wwlgw....',
    '..wllgw.....',
    '..wlgw......',
    '..kgw.......',
    '.k..........')
# Clear Head: a head with a sparkle
Icon 'clear_head' @{ s = 'E8C8A0'; d = 'B8946A'; y = 'FFF4A0'; o = 'E8D040' } @(
    '.........y..',
    '...ssss.yoy.',
    '..ssssss.y..',
    '.ssssssss...',
    '.sssdsdss...',
    '.ssssssss...',
    '..ssssss....',
    '...ssss.....',
    '..dssssd....')
# Smuggler's Wind: a sail
Icon 'smugglers_wind' @{ w = 'F4ECD8'; l = 'D8CCB0'; k = '6A4A2A'; b = '3A6AA8' } @(
    '.....k......',
    '.....kwww...',
    '.....kwwww..',
    '.....kwwwl..',
    '.....kwwwl..',
    '.....kwwl...',
    '.kkkkkkkkkk.',
    '..kkkkkkkk..',
    'bbbbbbbbbbbb')
# Island Time: a coconut with a straw
Icon 'island_time' @{ k = '3A2414'; m = '7A5030'; l = '9A6A40'; w = 'FBF8F0'; s = 'E8508A' } @(
    '.......s....',
    '......s.....',
    '..kkkskkk...',
    '.kwwwwwwwk..',
    '.kmmmlmmmk..',
    '.kmlmmmmlk..',
    '.kmmmmmmmk..',
    '..kmmlmmk...',
    '...kkkkk....')
# Beachcomber: a seashell
Icon 'beachcomber' @{ p = 'F8D8C0'; o = 'E8A878'; d = 'B87A50'; w = 'FFF4E8' } @(
    '.....dd.....',
    '...ddood....',
    '..dopwpod...',
    '.dopwopwod..',
    '.opwoopwod..',
    'dowopwopwod.',
    'doopoopoood.',
    '.ddoooodd...',
    '...dddd.....')
