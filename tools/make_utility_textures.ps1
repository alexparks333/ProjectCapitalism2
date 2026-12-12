# The Designer's Utility things (Designer.md > Utility): the Frozen Patch and the Freezer Sling (its icon and how it
# looks on a player's back), made from the Silk Patch and the Fancy Food Satchel recoloured to ice: an icy blue (each
# pixel keeps its light and shade), white frost specks, and on the sling a little snowflake and icicles along its
# bottom edge. Run from the project root:
#   powershell -ExecutionPolicy Bypass -File tools/make_utility_textures.ps1
Add-Type -AssemblyName System.Drawing
$ErrorActionPreference = 'Stop'
$tex = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures'

function Hash([double]$x,[double]$y,[double]$s){ $v=[Math]::Sin($x*12.9898+$y*78.233+$s*37.719)*43758.5453; $v-[Math]::Floor($v) }
function C([double]$v){ [int][Math]::Max(0,[Math]::Min(255,[Math]::Round($v))) }

# Recolour to ice: each pixel's brightness onto a ramp from deep ice blue to frost white, with specks of frost
function Icy($src, $dst, $seed, [double]$frost){
  $b = New-Object Drawing.Bitmap $src
  $out = New-Object Drawing.Bitmap $b.Width, $b.Height
  for($y=0;$y -lt $b.Height;$y++){ for($x=0;$x -lt $b.Width;$x++){
    $c = $b.GetPixel($x,$y)
    if($c.A -lt 8){ continue }
    $l = ($c.R*0.3 + $c.G*0.59 + $c.B*0.11) / 255
    $l = [Math]::Pow($l, 1.6)
    $r = 30 + 190*$l; $g = 80 + 160*$l; $bl = 150 + 105*$l
    if((Hash $x $y $seed) -lt $frost){ $r = 240; $g = 250; $bl = 255 }
    $out.SetPixel($x,$y,[Drawing.Color]::FromArgb($c.A,(C $r),(C $g),(C $bl)))
  } }
  $b.Dispose()
  ,$out
}

$patch = Icy (Join-Path $tex 'item\silk_patch.png') 'frozen_patch' 3 0.08
$patch.Save((Join-Path $tex 'item\frozen_patch.png'))

$sling = Icy (Join-Path $tex 'item\fancy_food_satchel.png') 'freezer_sling' 5 0.06
# a little snowflake on the flap
foreach($p in @(@(8,7),@(7,7),@(9,7),@(8,6),@(8,8),@(7,6),@(9,8),@(7,8),@(9,6))){
  if($sling.GetPixel($p[0],$p[1]).A -gt 0){ $sling.SetPixel($p[0],$p[1],[Drawing.Color]::FromArgb(255,250,252,255)) }
}
$sling.Save((Join-Path $tex 'item\freezer_sling.png'))

$back = Icy (Join-Path $tex 'entity\bag_fancy_food_satchel.png') 'bag_freezer_sling' 7 0.05
# icicles hanging off the bottom edges of the painted parts
for($x=0;$x -lt $back.Width;$x++){
  for($y=$back.Height-2;$y -ge 1;$y--){
    $here = $back.GetPixel($x,$y); $below = $back.GetPixel($x,$y+1)
    if($here.A -gt 0 -and $below.A -eq 0 -and (Hash $x $y 11) -lt 0.35){
      $back.SetPixel($x,$y,[Drawing.Color]::FromArgb(255,214,240,255))
    }
  }
}
$back.Save((Join-Path $tex 'entity\bag_freezer_sling.png'))

# The Card Patch and the Deck Box Bag (a card player's bag): recoloured to royal purple with gold specks, and a little
# white playing card with a red pip on the patch and the bag's flap.
function Royal($src, [double]$seed, [double]$gold){
  $b = New-Object Drawing.Bitmap $src
  $out = New-Object Drawing.Bitmap $b.Width, $b.Height
  for($y=0;$y -lt $b.Height;$y++){ for($x=0;$x -lt $b.Width;$x++){
    $c = $b.GetPixel($x,$y)
    if($c.A -lt 8){ continue }
    $l = ($c.R*0.3 + $c.G*0.59 + $c.B*0.11) / 255
    $l = [Math]::Pow($l, 1.3)
    $r = 45 + 150*$l; $g = 18 + 90*$l; $bl = 80 + 160*$l
    if((Hash $x $y $seed) -lt $gold){ $r = 240; $g = 196; $bl = 70 }
    $out.SetPixel($x,$y,[Drawing.Color]::FromArgb($c.A,(C $r),(C $g),(C $bl)))
  } }
  $b.Dispose()
  ,$out
}
# a 4x5 card (white face, grey edge, red pip) with its top-left at (x, y), only over painted pixels
function Card($bmp, [int]$x0, [int]$y0){
  for($y=0;$y -lt 5;$y++){ for($x=0;$x -lt 4;$x++){
    $px = $x0+$x; $py = $y0+$y
    if($px -ge $bmp.Width -or $py -ge $bmp.Height -or $bmp.GetPixel($px,$py).A -eq 0){ continue }
    $edge = ($x -eq 0 -or $x -eq 3 -or $y -eq 0 -or $y -eq 4)
    $col = if($edge){ [Drawing.Color]::FromArgb(255,190,190,200) } else { [Drawing.Color]::FromArgb(255,250,250,250) }
    if($x -ge 1 -and $x -le 2 -and $y -eq 2){ $col = [Drawing.Color]::FromArgb(255,210,40,50) }
    $bmp.SetPixel($px,$py,$col)
  } }
}

$cardPatch = Royal (Join-Path $tex 'item\silk_patch.png') 13 0.07
Card $cardPatch 6 5
$cardPatch.Save((Join-Path $tex 'item\card_patch.png'))

$deck = Royal (Join-Path $tex 'item\fancy_backpack.png') 17 0.05
Card $deck 6 7
$deck.Save((Join-Path $tex 'item\deck_box_bag.png'))

$deckBack = Royal (Join-Path $tex 'entity\bag_fancy_backpack.png') 19 0.04
$deckBack.Save((Join-Path $tex 'entity\bag_deck_box_bag.png'))
"made the utility textures"
