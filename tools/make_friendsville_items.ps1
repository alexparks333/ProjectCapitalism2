# Friendsville's item textures (16x16; Friendsville.md): the tiki cocktails (in the style of tools/make_cocktails.ps1,
# whose helpers this loads), the Coconut Shack's bottles, the Pineapple, the Friendship Token and the ten island fish.
# Run: powershell -ExecutionPolicy Bypass -File tools\make_friendsville_items.ps1
. (Join-Path $PSScriptRoot 'make_cocktails.ps1') -Only '__none__' | Out-Null
$out = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures\item'

# an icon from a 16-row letter grid and a palette "k=AARRGGBB ..." ('.' = clear; colours as RRGGBB or AARRGGBB)
function Grid($name, $pal, $rows) {
    $map = @{}
    foreach ($p in $pal.Split(' ')) { $k, $v = $p.Split('='); if ($v.Length -eq 6) { $v = 'FF' + $v }; $map[$k] = Hex $v }
    $b = New-Icon
    for ($y = 0; $y -lt 16; $y++) { $row = $rows[$y]; for ($x = 0; $x -lt 16; $x++) { $ch = [string]$row[$x]; if ($ch -ne '.') { P $b $x $y $map[$ch] } } }
    Save $b $name
}

# ── the tiki cocktails ──
# a little paper umbrella on the rim
function Umbrella($b, $x, $y, $col) {
    P $b ($x) ($y) $col; P $b ($x + 1) ($y) $col; P $b ($x + 2) ($y) $col; P $b ($x + 1) ($y - 1) (Lighter $col 50)
    P $b ($x + 1) ($y + 1) (Hex 'FF8A6A40'); P $b ($x + 1) ($y + 2) (Hex 'FF8A6A40')
}
function PineWedge($b, $x, $y) { P $b $x $y (Hex 'FFF5D547'); P $b ($x + 1) $y (Hex 'FFE8B820'); P $b $x ($y - 1) (Hex 'FF5AA03C') }

$b = New-Icon; Glass $b $HIGHBALL 4 @(,@(0, (Hex 'FFF6EDCB'))); Umbrella $b 10 2 (Hex 'FFE8508A'); PineWedge $b 5 3; P $b 4 3 (Hex 'FFD02030'); Save $b 'pina_colada'
$b = New-Icon; Glass $b $ROCKS 8 @(@(0, (Hex 'FFE8A040')), @(12, (Hex 'FFC8641E'))); P $b 6 7 (Hex 'FF4AAA3A'); P $b 7 6 (Hex 'FF6AC84E'); P $b 9 7 (Hex 'FFA8D860'); P $b 10 7 (Hex 'FF6A9A30'); Save $b 'mai_tai'
$b = New-Icon; Glass $b $HIGHBALL 4 @(,@(0, (Hex 'FF2EA8E8'))); Umbrella $b 10 2 (Hex 'FFF5D547'); PineWedge $b 5 3; Save $b 'blue_hawaiian'
$b = New-Icon; Glass $b $ROCKS 8 @(@(0, (Hex 'FFE04A1A')), @(12, (Hex 'FFA82A10'))); foreach ($p in @(@(7,6,'FFFFE060'), @(8,5,'FFFFB030'), @(8,6,'FFFF8020'), @(7,4,'FFFFD040'), @(9,6,'FFFF6010'), @(6,6,'FFFFA030'))) { P $b $p[0] $p[1] (Hex $p[2]) }; Save $b 'volcano_bowl'
$b = New-Icon; Glass $b $ROCKS 8 @(,@(0, (Hex 'FFB4283A'))); foreach ($p in @(@(9,7), @(10,6), @(10,5), @(11,4), @(9,5))) { P $b $p[0] $p[1] (Hex 'FF3C9A3A') }; P $b 8 7 (Hex 'FFF5D547'); Save $b 'jungle_bird'
$b = New-Icon; Glass $b $COUPE 5 @(,@(0, (Hex 'FF8CE85A'))) -noBottom; Stem $b 9 13; P $b 3 4 (Hex 'FFC8C8D0'); P $b 4 3 (Hex 'FFC8C8D0'); P $b 5 2 (Hex 'FFC8C8D0'); P $b 4 2 (Hex 'FFFFFFFF'); P $b 5 1 (Hex 'FFF0F0F0'); Save $b 'green_fairy'

# ── the Coconut Shack's bottles: a cork, a long neck, a round shoulder, a label ──
function Bottle($name, $glass, $liquid, $label) {
    $g = Hex $glass; $l = Hex $liquid; $lab = Hex $label
    $b = New-Icon
    P $b 7 1 (Hex 'FFB08A5A'); P $b 8 1 (Hex 'FF8A6A40')
    for ($y = 2; $y -le 4; $y++) { P $b 7 $y (Lighter $g 40); P $b 8 $y $g }
    P $b 6 5 (Lighter $g 30); P $b 7 5 $l; P $b 8 5 $l; P $b 9 5 (Darker $g 20)
    for ($y = 6; $y -le 14; $y++) {
        P $b 5 $y (Lighter $g 40); P $b 10 $y (Darker $g 30)
        for ($x = 6; $x -le 9; $x++) { P $b $x $y $(if ($y -ge 9 -and $y -le 11) { $lab } else { $l }) }
        if ($y -lt 9 -or $y -gt 11) { P $b 6 $y (Lighter $l 50) }
    }
    for ($x = 5; $x -le 10; $x++) { P $b $x 15 (Darker $g 40) }
    P $b 7 10 (Darker $lab 90); P $b 8 10 (Darker $lab 90)
    Save $b $name
}
Bottle 'absinthe' 'FF2E7A3A' 'FF7EE04A' 'FFF4ECC8'
Bottle 'coconut_cream' 'FFC8C0B0' 'FFFBF8F0' 'FF8A5A3A'
Bottle 'grenadine' 'FF8A1A2A' 'FFD02040' 'FFF4ECC8'
Bottle 'blue_curacao' 'FF1A4A8A' 'FF2EA8F0' 'FFF4ECC8'

# ── the Pineapple ──
Grid 'pineapple' 'g=3C9A3A G=2A7228 h=6AC84E y=F5D547 Y=E0B020 o=B8861A d=8A6010' @(
    '......h.g.......',
    '.....hgGg.h.....',
    '......gGGg......',
    '....h.gGg.g.....',
    '.....gGGGg......',
    '......Gg........',
    '.....yYyYy......',
    '....yYoyYoY.....',
    '....YyYoyYy.....',
    '...yoyYyYoyY....',
    '...YyYoyYyYo....',
    '...yYyYoyYoy....',
    '....oyYyYoyY....',
    '....YoyYoyYd....',
    '.....dYoyYd.....',
    '......dddd......')

# ── the Friendship Token: a pink-and-gold coin with a heart ──
Grid 'friendship_token' 'o=8A5A10 g=E8B83A G=F8D870 l=FFF0B0 p=E85A8A P=C83A6A w=FFFFFF' @(
    '................',
    '.....oooooo.....',
    '...ooggggggoo...',
    '..oggGGGGGGggo..',
    '..ogGlGGGGGGgo..',
    '.ogGGpPGGpPGGgo.',
    '.ogGpwppppppGgo.',
    '.ogGppppppppGgo.',
    '.ogGGpppppPGGgo.',
    '.ogGGGppppGGGgo.',
    '.ogGGGGppGGGGgo.',
    '..ogGGGGGGGGgo..',
    '..oggGGGGGGggo..',
    '...ooggggggoo...',
    '.....oooooo.....',
    '................')

# ── the island fish (head bottom-left, tail top-right, like the mainland catches) ──
Grid 'friendly_grouper' 'o=6A5A3A b=A88A5A B=C8A878 l=E8D8B0 f=8A6A3A e=101010 w=FFFFFF m=D85A5A' @(
    '................',
    '..........ff....',
    '.......ffbbbff..',
    '.....ffbbBBbbf..',
    '....fbbBBBBBbbf.',
    '...fbBBlBBBBBbbf',
    '..fbBBlBBBlBBBbf',
    '..bweBBBBBBBBbbf',
    '..beeBlBBBlBBbf.',
    '.mmBBBBBBBBBbbf.',
    '..mllllllBBbbf..',
    '...lllllllbbf...',
    '....ffllllff....',
    '.....f....f.....',
    '................',
    '................')
Grid 'pineapple_parrotfish' 'y=F5D547 Y=E0B020 g=3CB04A G=2A8A38 b=2EA8E8 e=101010 w=FFFFFF k=F0E8C0' @(
    '.............gG.',
    '............gGg.',
    '..........YyyG..',
    '........yYyYyy..',
    '......yyYbYyYy..',
    '.....yYyYyYbyy..',
    '....yYbYyYyYy...',
    '...yYyYyYbYy....',
    '..ywyYyYyYy.....',
    '..yeYyYbYy......',
    '.kkyYyYyy.......',
    '..kyYyyy........',
    '...yyy..........',
    '................',
    '................',
    '................')
Grid 'sandy_sole' 's=D8C090 S=C0A070 d=A08050 l=ECDCB0 e=101010 w=FFFFFF' @(
    '................',
    '................',
    '...........dd...',
    '.......dsSsdSd..',
    '.....dsSlsSsSd..',
    '....dSsSsdSsSsd.',
    '...dsSlsSsSlsSd.',
    '..dwesSsdSsSsd..',
    '..deesSlsSsSsd..',
    '...dsSsSsSldSd..',
    '....dsSsSsSdd...',
    '.....ddsSsdd....',
    '.......ddd......',
    '................',
    '................',
    '................')
Grid 'pen_pal_puffer' 'p=E8C860 P=C8A040 s=8A6A20 b=FFF4D0 e=101010 w=FFFFFF n=F8F8F0 N=C8C0B0 r=D02040' @(
    '................',
    '...........ss...',
    '.....s.s.sPPs...',
    '....sPPpPPpPs...',
    '...sPpppppppPs..',
    '..sPpwepppppPPs.',
    '..sPpeeppppppPs.',
    '..sbbbppppnnnnN.',
    '..sbbbbbppnrrnN.',
    '...sbbbbbpnnnnN.',
    '....sPbbbPPPPs..',
    '.....s.s.sPPs...',
    '...........ss...',
    '................',
    '................',
    '................')
Grid 'twin_seahorses' 'o=E8823A O=C8601E y=F5B84A p=E85A8A P=C83A6A e=101010' @(
    '................',
    '...oo......pp...',
    '..oOoo....pPpp..',
    '..oeoO....peP...',
    '.oo.oO...pp.pP..',
    '.....oO.....pP..',
    '....yoO....yPp..',
    '....oyO....pyP..',
    '....oOy....pPy..',
    '....oO......pP..',
    '.....oO....pP...',
    '......oO..pP....',
    '.......oOpP.....',
    '........op......',
    '................',
    '................')
Grid 'tiki_tang' 't=8A4A1E T=B8743A l=E8A860 k=2A1A0A g=3CB04A r=D02030 w=F4E8C8' @(
    '................',
    '............gg..',
    '..........gTTg..',
    '........TTTTTT..',
    '......TTlTTlTT..',
    '.....TkkTTkkTT..',
    '....TTwkTTwkTTg.',
    '...TTTTTlTTTTTg.',
    '..TTkTTTTTTkTTg.',
    '..TTrrrrrrrrTT..',
    '...TkwkwkwkTT...',
    '....TTTTTTTT....',
    '......gTTg......',
    '................',
    '................',
    '................')
Grid 'green_fairy_eel' 'g=4AC83A G=2A8A2A l=A8F07A L=E0FFC0 e=101010 w=FFFFFF' @(
    '................',
    '..............l.',
    '.............lG.',
    '............gG..',
    '..........ggG...',
    '.........gG.....',
    '........gG......',
    '.......lgG......',
    '......lgG.......',
    '.....lgG........',
    '....lgGG........',
    '...LgGG.........',
    '..wegG..........',
    '..eegG..........',
    '...GG...........',
    '................')
Grid 'jackpot_jack' 'g=E8B83A G=B8862A l=FFF0A0 o=8A5A10 e=101010 w=FFFFFF r=D02030' @(
    '................',
    '............oo..',
    '..........ooGGo.',
    '........ooglgGo.',
    '......oogglgggo.',
    '.....oglgglggo..',
    '....oglgglglgo..',
    '...ogwegglglgo..',
    '..ogeegglglgo...',
    '..rrgglglglgo...',
    '..oggllglggo....',
    '...ogglgggo.....',
    '....oooooo......',
    '................',
    '................',
    '................')
Grid 'reef_manta_ray' 'd=1A2A4A D=2A3E6A l=4A6A9A w=E8ECF4 e=101010' @(
    '................',
    '................',
    'DD............DD',
    '.DDd........dDD.',
    '..DDDd....dDDD..',
    '...DlDDddDDlD...',
    '....DDlDDlDD....',
    '....DDeDDeDD....',
    '.....DDDDDD.....',
    '......dwwd......',
    '.......dd.......',
    '.......d........',
    '........d.......',
    '........d.......',
    '.........d......',
    '................')
Grid 'fountain_koi' 'w=FFFFFF W=E0F4FF b=5AC8F0 B=2E8AC8 g=F8D870 G=E8B83A e=101010 s=A8E8FF' @(
    '..............s.',
    '...........WWbs.',
    '..........wWbBs.',
    '........wwWgWBs.',
    '......wwgGWWbB..',
    '.....wWWWgGWb...',
    '....wWgGWWWWb...',
    '...wWWWgGWWb....',
    '..wbeWWWWgWb....',
    '..wbWWgGWWb.....',
    '...wWWWWWb......',
    '....bWWWb.......',
    '.....bbb........',
    '...s......s.....',
    '.s....s.......s.',
    '................')
'saved'

# ── the slot machine's block textures (textures/block/slot_*; models/block/slot_machine.json) ──
$out = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures\block'
Grid 'slot_body' 'g=F0C040 G=9A6A10 r=B0202A R=8A1820 d=6A0E14' @(
    'GgggggggggggggggG'.Substring(0,16),
    'grrrrrrrrrrrrrrg',
    'grRrrrrrrrrrrRrg',
    'grrrrrrrrrrrrrrg',
    'grrrrrrrrrrrrrrg',
    'grrrrrrrrrrrrrrg',
    'grrrrrrRrrrrrrrg',
    'grrrrrrrrrrrrrrg',
    'grrrrrrrrrrrrrrg',
    'grrrrrrrrrRrrrrg',
    'grrrrrrrrrrrrrrg',
    'grrRrrrrrrrrrrrg',
    'grrrrrrrrrrrrrrg',
    'grrrrrrrrrrrrrrg',
    'gdddddddddddddDg'.Replace('D','d'),
    'GgggggggggggggggG'.Substring(0,16))
Grid 'slot_reels' 'g=F0C040 G=9A6A10 r=B0202A c=FFF6E0 C=E0D4B8 y=F5D547 Y=C89A20 b=2EA8E8 p=E85A8A k=3C9A3A s=F4E0C8 S=C89A70 w=FFFFFF' @(
    'GggggggggggggggG',
    'grrrrrrrrrrrrrrg',
    'grGGGGGGGGGGGGrg',
    'grGcccGcccGcccGg',
    'grGcskGcycGcsSGg',
    'grGsSSGyYyGsSSGg',
    'grGsSkGyYyGsSkGg',
    'grGcccGcccGcccGg',
    'grGCCCGCCCGCCCGg',
    'grGGGGGGGGGGGGrg',
    'grrrrrrrrrrrrrrg',
    'grwrrrrrrrrrrrrg',
    'grrrrrrrrrrrrrrg',
    'grrrrrrrrrrrrrrg',
    'grrrrrrrrrrrrrrg',
    'GggggggggggggggG')
Grid 'slot_front' 'g=F0C040 G=9A6A10 r=B0202A R=8A1820 d=2A0A0A k=101010 y=FFE070' @(
    'GggggggggggggggG',
    'grrrrrrrrrrrrrrg',
    'grrryyyyyyyyrrrg',
    'grrryrryyrryrrrg',
    'grrryyyyyyyyrrrg',
    'grrrrrrrrrrrrrrg',
    'grrrrrGkkGrrrrrg',
    'grrrrrrrrrrrrrrg',
    'grrrrrrrrrrrrrrg',
    'grRRRRRRRRRRRRrg',
    'grRddddddddddRrg',
    'grRddddddddddRrg',
    'grRRRRRRRRRRRRrg',
    'grrrrrrrrrrrrrrg',
    'grrrrrrrrrrrrrrg',
    'GggggggggggggggG')
Grid 'slot_marquee' 'g=F0C040 G=9A6A10 l=FFF8C0 o=FF8A30 r=D02030' @(
    'GGGGGGGGGGGGGGGG',
    'GlgglgglgglgglgG',
    'GgrrrrrrrrrrrrgG',
    'GgroooooooooorgG',
    'GlrolllllllorllG',
    'GgroooooooooorgG',
    'GgrrrrrrrrrrrrgG',
    'GlgglgglgglgglgG',
    'GGGGGGGGGGGGGGGG',
    'GlgglgglgglgglgG',
    'GgrrrrrrrrrrrrgG',
    'GgroooooooooorgG',
    'GlrolllllllorllG',
    'GgroooooooooorgG',
    'GgrrrrrrrrrrrrgG',
    'GGGGGGGGGGGGGGGG')
Grid 'slot_lever' 'c=D8DCE0 C=8A9098 r=E02030 R=901018' @(
    'rrrrRRRRccccCCCC',
    'rrrrRRRRccccCCCC',
    'rrrrRRRRccccCCCC',
    'rrrrRRRRccccCCCC',
    'RRRRrrrrCCCCcccc',
    'RRRRrrrrCCCCcccc',
    'RRRRrrrrCCCCcccc',
    'RRRRrrrrCCCCcccc',
    'ccccCCCCccccCCCC',
    'ccccCCCCccccCCCC',
    'ccccCCCCccccCCCC',
    'ccccCCCCccccCCCC',
    'CCCCccccCCCCcccc',
    'CCCCccccCCCCcccc',
    'CCCCccccCCCCcccc',
    'CCCCccccCCCCcccc')
'block textures saved'
