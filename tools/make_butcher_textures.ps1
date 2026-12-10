# Draws the butchering textures (Farmer.md > Butchering): the fine cuts a Meat Slab gives
# when cut up well (Raw Beef Rib...), and the Butcher's Table block (an end-grain chopping block with a cleaver in it).
# Each item is a small pixel map: M meat, m darker meat, F fat (or chicken skin), S pork / chicken skin, B bone,
# K marrow; colored by the animal, with the top edge lit and the other edges shaded.
Add-Type -AssemblyName System.Drawing
$root = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures'
function C([int]$v){ [Math]::Max(0,[Math]::Min(255,$v)) }
function New([int]$w,[int]$h){ New-Object Drawing.Bitmap $w,$h,([Drawing.Imaging.PixelFormat]::Format32bppArgb) }
function Px($b,[int]$x,[int]$y,[int]$r,[int]$g,[int]$bl,[int]$a=255){ if($x -ge 0 -and $y -ge 0 -and $x -lt $b.Width -and $y -lt $b.Height){ $b.SetPixel($x,$y,[Drawing.Color]::FromArgb($a,(C $r),(C $g),(C $bl))) } }
function Save($b,[string]$path){ $full = Join-Path $root $path; New-Item -ItemType Directory -Force (Split-Path $full) | Out-Null; $b.Save($full,[Drawing.Imaging.ImageFormat]::Png); $b.Dispose() }

# ── the animals' colors ──
$palettes = @{
  'beef'    = @{ M=@(196,42,48);  D=@(148,26,34);  F=@(246,236,214); S=@(246,236,214); Marble=0.16 }
  'pork'    = @{ M=@(238,150,148); D=@(210,112,116); F=@(252,244,230); S=@(236,186,150); Marble=0.0 }
  'mutton'  = @{ M=@(176,58,56);  D=@(134,40,38);  F=@(246,236,212); S=@(246,236,212); Marble=0.06 }
  'chicken' = @{ M=@(244,174,158); D=@(214,136,124); F=@(248,226,168); S=@(244,196,156); Marble=0.0 }
  'rabbit'  = @{ M=@(206,112,106); D=@(170,84,80);  F=@(240,228,212); S=@(240,228,212); Marble=0.0 }
}
$bone = @(240,234,214); $marrow = @(168,46,42)

# ── each cut its own shape (16 rows of 16): M meat, m darker meat, F fat, S skin, B bone, K marrow ──
$shapes = @{
  # a chuck steak: a rough round with seams of fat running through
  'beef_chuck' = @(
    '................','................','.....FFFFF......','...FFMMMMMFFF...','..FMMMmMMMMMMF..','.FMMMMMMFFMMMMF.',
    '.FMmMMMMMMFMMMF.','FMMMMFFMMMMFMmMF','FMMMMMMFMMMMMMMF','.FMMMMMMFMMmMMF.','.FMMmMMMMMMMMMF.','..FMMMMMMMMMFF..',
    '...FFFMMMMFF....','......FFFF......','................','................')
  # a thick slab of brisket under its fat cap, the grain showing
  'beef_brisket' = @(
    '................','................','................','....FFFFFFFF....','..FFFFFFFFFFFF..','.FFFFFFFFFFFFFF.',
    '.MMMmMMMMmMMMMMF','.MMMMmMMMMmMMMMF','.MmMMMmMMMMmMMMF','.MMmMMMmMMMMmMM.','.MMMmMMMMmMMMmM.','..MMMMmMMMMmMM..',
    '...MMMMMMMMMM...','................','................','................')
  # a round steak with its round bone
  'beef_round' = @(
    '................','................','.....FFFFFF.....','...FFMMMMMMFF...','..FMMMMmMMMMMF..','.FMMMMMMMMMMMMF.',
    '.FMMmMBBBMMMMMF.','.FMMMBKKKBMMmMF.','.FMMMBKKKBMMMMF.','.FMMMMBBBMMMMMF.','.FMMMMMMMMMmMMF.','..FMMmMMMMMMMF..',
    '...FFMMMMMMFF...','.....FFFFFF.....','................','................')
  # a tomahawk: a big rib steak on a long bone
  'beef_rib' = @(
    '.............BBB','............BBKB','...........BBBB.','..........BB....','.........BB.....','...FFFFFBB......',
    '..FMMMMMBFF.....','.FMMMmMMBMMF....','FMMMMMMMMMMMF...','FMMFMMMMMmMMF...','FMMMFFMMMMMMF...','FMmMMMFMMMMF....',
    '.FMMMMMMMMMF....','..FFMMMMMFF.....','....FFFFF.......','................')
  # a blade steak: the shoulder blade's thin bone across it
  'pork_shoulder' = @(
    '................','................','....FFFFFFFF....','..FFMMMMMMMMFF..','.FMMMMmMMMMMMMF.','FMMMMMMMMBMMMMMF',
    'FMMmMMMMBBMMMMMF','FMMMMMMBBMMMmMMF','FMMMMMBBMMMMMMMF','FMMMMBBMMMMMMMF.','.FMMMMMMMMmMMF..','..FFMMMMMMMFF...',
    '....FFFFFFF.....','................','................','................')
  # pork belly: skin on top, then layers of fat and meat
  'pork_belly' = @(
    '................','................','................','................','.SSSSSSSSSSSSSS.','.FFFFFFFFFFFFFF.',
    '.MMMMmMMMMMMMMM.','.FFFFFFFFFFFFFF.','.MMMMMMMMMmMMMM.','.MMmMMMMMMMMMMM.','.FFFFFFFFFFFFFF.','.MMMMMMmMMMMMMM.',
    '..MMMMMMMMMMMM..','................','................','................')
  # a ham steak: rind round the edge, the bone in the middle
  'pork_ham' = @(
    '................','................','.....SSSSSS.....','...SSFFFFFFSS...','..SFFMMMMMMFFS..','.SFMMMmMMMMMMFS.',
    '.SFMMMMBBMMMMFS.','.SFMMMBKKBMmMFS.','.SFMmMBKKBMMMFS.','.SFMMMMBBMMMMFS.','.SFMMMMMMMmMMFS.','..SFFMMMMMMFFS..',
    '...SSFFFFFFSS...','.....SSSSSS.....','................','................')
  # a loin chop: the rib bone curving down one side inside its fat
  'pork_loin' = @(
    '................','................','....FFFFFFFF....','..FFMMMMMMMMFF..','.FBMMMMmMMMMMMF.','.FBMMMMMMMMMMMF.',
    '.FBBMMmMMMMMMMF.','.FMBMMMMMMMmMMF.','.FMBMMMMMMMMMMF.','.FBBMMMMmMMMMF..','.FBMMMMMMMMMF...','..FFMMMMMMFF....',
    '....FFFFFF......','................','................','................')
  # a shoulder chop: a small round bone and a seam of fat
  'mutton_shoulder' = @(
    '................','................','................','....FFFFFFF.....','..FFMMMMMMMFF...','.FMMMmMMFMMMMF..',
    'FMMMMMMFMMMMMMF.','FMMBBMMMMMMmMMF.','FMMBKBMMMMMMMMF.','FMMMBBMMmMMMMF..','.FMMMMMMMMMMF...','..FFMMMMMMFF....',
    '....FFFFFF......','................','................','................')
  # a leg of lamb: a big teardrop on its shank bone
  'mutton_leg' = @(
    '...............B','.............BBK','............BBB.','...........BB...','.........FMB....','.......FMMMM....',
    '.....FMMMMMMF...','...FMMMMmMMMF...','..FMMMMMMMMMMF..','.FMMmMMMMMMMMF..','.FMMMMMMMMmMMF..','FMMMMMMMMMMMF...',
    'FMMMmMMMMMMF....','.FMMMMMMMMF.....','..FFMMMMFF......','....FFFF........')
  # a rack of lamb: three bones standing up out of it
  'mutton_rack' = @(
    '..BB..BB..BB....','..BB..BB..BB....','..BB..BB..BB....','..BB..BB..BB....','..BB..BB..BB....','.FBBFFBBFFBBF...',
    'FMMMMMMMMMMMMF..','FMMmMMMMMmMMMMF.','FMMMMMMMMMMMMMF.','FMMMMMmMMMMMMMF.','FMMMMMMMMMMmMMF.','FMmMMMMMMMMMMF..',
    '.FMMMMMMMMMMF...','..FFFFFFFFFF....','................','................')
  # a leg quarter: thigh and drumstick in their skin, the knuckle sticking out
  'chicken_leg_quarter' = @(
    '...............B','..............BK','.............BB.','............BB..','...........SS...','.........SSSSS..',
    '.......SSSSSSS..','....SSSSSSmSSS..','..SSSSSSSSSSSS..','.SSSSmSSSSSSS...','SSSSSSSSSSSSS...','SSSSSSSSSmSS....',
    'SSSmSSSSSSS.....','.SSSSSSSSS......','..SSSSSS........','................')
  # a plump breast fillet, a strip of skin on top
  'chicken_breast' = @(
    '................','................','................','....SSSSS.......','..SSSSSSSSSS....','.SSMMMMMMMMSSS..',
    'SMMMMMMMMMMMMMS.','SMMmMMMMMMMMMMMS','.MMMMMMMMmMMMMMM','.MMMMMMMMMMMMMM.','..MMMMmMMMMMMM..','....MMMMMMMM....',
    '................','................','................','................')
  # the pair of hind legs, side by side, two little bones out of the top
  'rabbit_hind_legs' = @(
    '..........B..B..','.........BK.BK..','.........B..B...','........BB.BB...','.......MM.MM....','......MMMMMM....',
    '.....MMMMMMM....','....MMMMMmMM....','...MMMMMMMM.....','..MMMmMMMMM.....','..MMMMMMMM......','.MMMMMMMM.......',
    '.MMMMMMM........','..MMMMM.........','................','................')
  # the saddle: both loins either side of the spine
  'rabbit_saddle' = @(
    '................','................','................','................','...FFFFFFFFF....','..FMMMMMMMMMF...',
    '.FMMMmMMMMMMMF..','.FMMMMMMMMMMMF..','BBBBBBBBBBBBBBB.','.FMMMMMMMMMMMF..','.FMMMMMMmMMMMF..','..FMMMMMMMMMF...',
    '...FFFFFFFFF....','................','................','................')
}

function Hsh([int]$x,[int]$y,[int]$s){ $v=[Math]::Sin($x*12.9898+$y*78.233+$s*37.719)*43758.5453; $v-[Math]::Floor($v) }

# Lit from the top left (brighter there, darker toward the bottom right), a dark outline all round, beef and mutton
# marbled with thin white flecks, a few wet glints up in the light.
function Meat([string]$id,[string]$animal,[int]$seed){
  $rows = $shapes[$id]; $pal = $palettes[$animal]
  foreach($r in $rows){ if($r.Length -ne 16){ throw "$id has a row of $($r.Length): $r" } }
  if($rows.Count -ne 16){ throw "$id has $($rows.Count) rows" }
  $b = New 16 16
  function At([int]$x,[int]$y){ if($x -lt 0 -or $y -lt 0 -or $x -gt 15 -or $y -gt 15){ return '.' } return [string]$rows[$y][$x] }
  $lo = 99; $hi = -99
  for($y=0;$y -lt 16;$y++){ for($x=0;$x -lt 16;$x++){ if((At $x $y) -ne '.'){ $lo=[Math]::Min($lo,$x+$y); $hi=[Math]::Max($hi,$x+$y) } } }
  $span = [Math]::Max(1,$hi-$lo)
  for($y=0;$y -lt 16;$y++){ for($x=0;$x -lt 16;$x++){
    $c = At $x $y; if($c -eq '.'){ continue }
    $col = switch -CaseSensitive ($c){ 'M' { $pal.M } 'm' { $pal.D } 'F' { $pal.F } 'S' { $pal.S } 'B' { $bone } 'K' { $marrow } }
    $col = @($col[0],$col[1],$col[2])
    $t = (($x+$y)-$lo)/$span
    $edge = (At $x ($y-1)) -eq '.' -or (At $x ($y+1)) -eq '.' -or (At ($x-1) $y) -eq '.' -or (At ($x+1) $y) -eq '.'
    # marbling
    if($c -ceq 'M' -and -not $edge -and (Hsh $x $y $seed) -lt $pal.Marble){ $col = @((([double]$col[0]+246)/2+20),(([double]$col[1]+214)/2+20),(([double]$col[2]+206)/2+20)) }
    $f = (1.13 - 0.26*$t) * (1.0 + ((Hsh $x $y ($seed+7)) - 0.5) * 0.08)
    # the outline: a deep shade of the animal's meat (the bone's is a darker bone)
    if($edge){ $f = 1.0; $col = $(if($c -eq 'B' -or $c -eq 'K'){ @(176,158,126) } else { $dk = $pal.D; @((0.5 * $dk[0]),(0.45 * $dk[1]),(0.45 * $dk[2])) }) }
    $r = $col[0]*$f; $g = $col[1]*$f; $bl = $col[2]*$f
    # wet glints
    if(-not $edge -and ($c -ceq 'M' -or $c -ceq 'S') -and $t -lt 0.4 -and (Hsh $x $y ($seed+3)) -gt 0.9){ $r=($r+255)/2; $g=($g+250)/2; $bl=($bl+245)/2 }
    Px $b $x $y ([int]$r) ([int]$g) ([int]$bl) } }
  Save $b "item/raw_$id.png"
}

# each cut and its animal (the Meat Slabs themselves are blocks now: tools/make_meat_slab_blocks.ps1)
$cuts = @(
  @('beef_chuck','beef'), @('beef_brisket','beef'), @('beef_round','beef'), @('beef_rib','beef'),
  @('pork_shoulder','pork'), @('pork_belly','pork'), @('pork_ham','pork'), @('pork_loin','pork'),
  @('mutton_shoulder','mutton'), @('mutton_leg','mutton'), @('mutton_rack','mutton'),
  @('chicken_leg_quarter','chicken'), @('chicken_breast','chicken'),
  @('rabbit_hind_legs','rabbit'), @('rabbit_saddle','rabbit'))
$i = 0
foreach($c in $cuts){ $i++; Meat $c[0] $c[1] (100 + $i) }

# ── the Butcher's Table: an end-grain board on top (squares of growth rings, a cleaver stuck in, an old stain),
# thick dark-wood sides with the board's edge showing as a light band ──
$rng = New-Object System.Random 7
$top = New 16 16
for($y=0;$y -lt 16;$y++){ for($x=0;$x -lt 16;$x++){
  $tx = [int][Math]::Floor($x / 4); $ty = [int][Math]::Floor($y / 4); $light = (($tx + $ty) % 2) -eq 0
  $base = if($light){ @(166,118,70) } else { @(152,104,60) }
  $lx = $x % 4; $ly = $y % 4; $ring = ($lx -eq 1 -or $lx -eq 2) -and ($ly -eq 1 -or $ly -eq 2)
  $f = 1.0 + ($rng.Next(-4,5) / 100.0); if($ring){ $f *= 0.9 }; if($lx -eq 0 -or $ly -eq 0){ $f *= 0.93 }
  if($x -eq 0 -or $y -eq 0 -or $x -eq 15 -or $y -eq 15){ $f *= 0.75 }
  Px $top $x $y ([int]($base[0]*$f)) ([int]($base[1]*$f)) ([int]($base[2]*$f)) } }
foreach($p in @(@(10,10),@(11,10),@(10,11),@(11,11),@(12,11),@(11,12))){ Px $top $p[0] $p[1] 120 52 40 }
# the cleaver, blade down in the wood: its back edge and handle
for($x=3;$x -le 9;$x++){ Px $top $x 4 200 206 214; Px $top $x 5 150 156 164 }
Px $top 2 4 230 236 244
for($x=10;$x -le 13;$x++){ Px $top $x 4 92 60 34; Px $top $x 5 64 40 22 }
Save $top 'block/butchers_table_top.png'

$side = New 16 16
for($y=0;$y -lt 16;$y++){ for($x=0;$x -lt 16;$x++){
  $f = 1.0 + ($rng.Next(-5,6) / 100.0)
  if($y -le 4){ $base = @(150,104,62); if($y -eq 4){ $f *= 0.7 }; if(($x % 4) -eq 0){ $f *= 0.9 } }
  else { $base = @(92,60,34); if(($x % 5) -eq 2){ $f *= 0.86 }; if($y -eq 15){ $f *= 0.7 } }
  if($y -ge 5 -and ($x -le 1 -or $x -ge 14)){ $f *= 1.1 }
  Px $side $x $y ([int]($base[0]*$f)) ([int]($base[1]*$f)) ([int]($base[2]*$f)) } }
Save $side 'block/butchers_table_side.png'

$bottom = New 16 16
for($y=0;$y -lt 16;$y++){ for($x=0;$x -lt 16;$x++){ $f = 1.0 + ($rng.Next(-5,6) / 100.0); if(($y % 4) -eq 0){ $f *= 0.88 }
  Px $bottom $x $y ([int](80*$f)) ([int](52*$f)) ([int](30*$f)) } }
Save $bottom 'block/butchers_table_bottom.png'
Write-Output 'done'
