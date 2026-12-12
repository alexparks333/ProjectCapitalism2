# Salty's look (Friendsville.md > Salty's Bait & Tackle): textures/entity/npc/island_fisher.png, the villager layout
# (client/JobNpcRenderer). Run AFTER tools/make_npc_skins.ps1 (which makes his base: the fisherman outfit, a straw hat):
# this paints over it, every pixel it touches set outright, so running it twice gives the same skin.
#  - a sun-browned old beach bum: tanned skin, bushy white brows, a white stubble beard, kind dark eyes;
#  - an open Hawaiian shirt (teal, red hibiscus with yellow hearts, green leaves) over a tanned chest, short sleeves;
#  - a shark-tooth necklace on a dark cord;
#  - khaki shorts, bare tanned shins, orange flip-flops;
#  - his straw hat kept, with a red band and a frayed brim.
Add-Type -AssemblyName System.Drawing
$path = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures\entity\npc\island_fisher.png'
$path = (Resolve-Path $path).Path
$src = [Drawing.Bitmap]::FromFile($path)
$bmp = New-Object Drawing.Bitmap 64,64,([Drawing.Imaging.PixelFormat]::Format32bppArgb)
$g = [Drawing.Graphics]::FromImage($bmp); $g.DrawImage($src, 0, 0, 64, 64); $g.Dispose(); $src.Dispose()

function C($h){ [Drawing.Color]::FromArgb(255,[Convert]::ToInt32($h.Substring(0,2),16),[Convert]::ToInt32($h.Substring(2,2),16),[Convert]::ToInt32($h.Substring(4,2),16)) }
function Hash($x,$y,$s){ $n = ($x * 374761393 + $y * 668265263 + $s * 1442695041) -band 0x7fffffff; $n = (($n -bxor ($n -shr 13)) * 1274126177) -band 0x7fffffff; ($n % 1000) / 1000.0 }
function Px($x,$y,$c){ $bmp.SetPixel($x,$y,$c) }
function Fill($x0,$y0,$x1,$y1,$f){ for($y=$y0;$y -lt $y1;$y++){ for($x=$x0;$x -lt $x1;$x++){ Px $x $y (& $f $x $y) } } }

$skin = C 'B47444'; $skinD = C '96603A'; $skinL = C 'C88A56'
$white = C 'F2EEE6'; $whiteD = C 'C8C2B8'; $eyeW = C 'F4F0E8'; $eye = C '24363A'; $mouth = C '5A2E1E'
$shirt = C '1C8E9E'; $shirtD = C '13707E'; $shirtL = C '2AA8B6'
$flower = C 'E8443A'; $flowerD = C 'B82A24'; $heart = C 'FFD23C'; $leaf = C '2E8A3A'
$khaki = C 'C8B07A'; $khakiD = C 'A48E5C'; $flop = C 'F08A24'; $flopD = C 'B86414'
$cord = C '3A2414'; $tooth = C 'F8F4E4'; $band = C 'D8362E'; $bandD = C 'A82420'

$skinF = { param($x,$y) $h = Hash $x $y 3; if($h -gt 0.85){ $skinD } elseif($h -lt 0.12){ $skinL } else { $skin } }
# the shirt: teal with a hibiscus every so often (a red cross of petals round a yellow heart, a leaf by it)
$shirtF = { param($x,$y)
  $cx = [Math]::Floor($x / 5) * 5 + 2; $cy = [Math]::Floor($y / 5) * 5 + 2
  if((Hash ([Math]::Floor($x / 5)) ([Math]::Floor($y / 5)) 7) -gt 0.45){
    $dx = $x - $cx; $dy = $y - $cy
    if($dx -eq 0 -and $dy -eq 0){ return $heart }
    if([Math]::Abs($dx) + [Math]::Abs($dy) -eq 1){ return $flower }
    if($dx -eq 1 -and $dy -eq 1){ return $flowerD }
    if($dx -eq -2 -and $dy -eq 1){ return $leaf }
  }
  $h = Hash $x $y 5; if($h -gt 0.9){ $shirtD } elseif($h -lt 0.08){ $shirtL } else { $shirt } }
$khakiF = { param($x,$y) if((Hash $x $y 9) -gt 0.8){ $khakiD } else { $khaki } }

# ── the head (box at 0,0: 8 x 10 x 8): tanned all round, white hair at the back and sides under the hat ──
Fill 0 8 32 18 $skinF
Fill 8 0 16 8 $skinF          # top (under the hat)
Fill 16 0 24 8 $skinF         # under the chin
foreach($side in @(0, 16)){ Fill $side 8 ($side + 8) 11 { param($x,$y) if((Hash $x $y 11) -gt 0.3){ $white } else { $whiteD } } }
Fill 24 8 32 13 { param($x,$y) if((Hash $x $y 12) -gt 0.3){ $white } else { $whiteD } }
# stubble along the jaw on the sides
foreach($side in @(0, 16)){ Fill $side 14 ($side + 8) 18 { param($x,$y) if((Hash $x $y 13) -gt 0.45){ $white } else { $whiteD } } }
# the face (front, 8..16 x 8..18), row by row
$face = @(
  'SSSSSSSS',
  'WWWSSWWW',
  'SewSSweS',
  'SSSSSSSS',
  'SSSSSSSS',
  'bSSSSSSb',
  'bbMMMMbb',
  'bbbbbbbb',
  'bBbbbbBb',
  'SbbbbbbS')
for($r=0;$r -lt 10;$r++){ for($c=0;$c -lt 8;$c++){
  $ch = $face[$r][$c]; $x = 8 + $c; $y = 8 + $r
  switch -CaseSensitive ($ch){
    'S' { Px $x $y (& $skinF $x $y) }
    'W' { Px $x $y $white }
    'e' { Px $x $y $eye }
    'w' { Px $x $y $eyeW }
    'M' { Px $x $y $mouth }
    'b' { if((Hash $x $y 14) -gt 0.35){ Px $x $y $white } else { Px $x $y $whiteD } }
    'B' { Px $x $y $whiteD }
  } } }
# the nose (box at 24,0: 2 x 4 x 2): a sunburnt red tip
Fill 24 0 32 6 $skinF
Fill 26 4 28 6 { param($x,$y) C 'C8644A' }

# ── the body (box at 16,20: 8 x 12 x 6): the shirt, open down the front over a tanned chest, a shark-tooth necklace ──
Fill 16 20 44 38 $shirtF
# the open front (front face 22..30 x 26..38): a V of chest, wider at the top
for($y=26;$y -lt 38;$y++){ $half = [Math]::Max(0, 2 - [int](($y - 26) / 4)); for($x=(26 - $half - 1);$x -le (25 + $half + 1);$x++){ if($x -ge 22 -and $x -lt 30){ Px $x $y (& $skinF $x $y) } } }
Px 22 26 $shirtL; Px 29 26 $shirtL   # the collar points
# the necklace: a cord dipping to the tooth
Px 23 26 $cord; Px 28 26 $cord; Px 24 27 $cord; Px 27 27 $cord; Px 25 28 $cord; Px 26 28 $cord
Px 25 29 $tooth; Px 26 29 $tooth; Px 25 30 $tooth; Px 25 31 (C 'D8D2BE')

# ── the arms (crossed: boxes at 44,22 and 40,38): short sleeves of the shirt, then tanned forearms and hands ──
Fill 44 22 60 34 { param($x,$y) if($y -lt 29){ & $shirtF $x $y } else { & $skinF $x $y } }
Fill 40 38 64 46 $skinF

# ── the legs (box at 0,22: 4 x 12 x 4): khaki shorts to the knee, bare shins, flip-flops ──
Fill 0 22 16 38 { param($x,$y) if($y -lt 31){ & $khakiF $x $y } elseif($y -lt 37){ & $skinF $x $y } else { $flop } }
Fill 4 22 8 26 $khakiF
Fill 8 22 12 26 { param($x,$y) $flopD }   # the soles

# ── the robe layer (box at 0,38: 8 x 18 x 6, over the body and legs): the shirt to the hips, then the shorts ──
Fill 0 38 28 64 { param($x,$y) if($y -lt 55){ & $shirtF $x $y } elseif($y -lt 63){ & $khakiF $x $y } else { $khakiD } }
# open at the front (6..14 x 44..62) like the shirt under it
for($y=44;$y -lt 55;$y++){ $half = [Math]::Max(0, 2 - [int](($y - 44) / 4)); for($x=(10 - $half - 1);$x -le (9 + $half + 1);$x++){ if($x -ge 6 -and $x -lt 14){ Px $x $y (& $skinF $x $y) } } }
Px 9 45 $tooth; Px 10 45 $tooth; Px 9 46 $tooth; Px 8 44 $cord; Px 11 44 $cord
# a belt of rope where the shirt meets the shorts
Fill 0 55 28 56 { param($x,$y) if($x % 2 -eq 0){ C '8A6A3A' } else { C 'B8965A' } }

# ── the hat (overlay box at 32,0; brim at 30,47): a red band round the bottom of the crown, a frayed, sun-darkened brim edge ──
for($x=32;$x -lt 64;$x++){ $low = -1; for($y=8;$y -lt 18;$y++){ if($bmp.GetPixel($x,$y).A -gt 0){ $low = $y } }
  if($low -ge 9){ Px $x $low $bandD; Px $x ($low - 1) $band } }
for($y=47;$y -lt 64;$y++){ for($x=28;$x -lt 52;$x++){
  $c = $bmp.GetPixel($x,$y); if($c.A -eq 0){ continue }
  $edge = $false
  foreach($d in @(@(1,0),@(-1,0),@(0,1),@(0,-1))){ $nx = $x + $d[0]; $ny = $y + $d[1]; if($nx -lt 0 -or $ny -lt 0 -or $nx -ge 64 -or $ny -ge 64 -or $bmp.GetPixel($nx,$ny).A -eq 0){ $edge = $true } }
  if($edge -and (Hash $x $y 21) -gt 0.45){ Px $x $y (C '8A6830') } } }

$bmp.Save($path, [Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
'saved ' + $path
