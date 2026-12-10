# The Grill block (farmer/GrillBlock: black iron, a grate over coals that glow brighter while a steak is on) and the
# Seared cuts (farmer/Sear): each made from its raw cut's texture, the meat browned to a golden crust, the fat
# toasted, the bone left as it is, with dark grill marks across it. Run from the project root:
#   powershell -ExecutionPolicy Bypass -File tools/make_grill_textures.ps1
Add-Type -AssemblyName System.Drawing
$ErrorActionPreference = 'Stop'
$tex = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures'

function Hash([double]$x,[double]$y,[double]$s){ $v=[Math]::Sin($x*12.9898+$y*78.233+$s*37.719)*43758.5453; $v-[Math]::Floor($v) }
function C([double]$v){ [int][Math]::Max(0,[Math]::Min(255,[Math]::Round($v))) }
function Px($b,$x,$y,$r,$g,$bl,$a=255){ $b.SetPixel($x,$y,[Drawing.Color]::FromArgb($a,(C $r),(C $g),(C $bl))) }
function Mix($a,$b,[double]$t){ @(($a[0]+($b[0]-$a[0])*$t),($a[1]+($b[1]-$a[1])*$t),($a[2]+($b[2]-$a[2])*$t)) }

# ── the Seared cuts ──
# Each from its raw cut's texture: the meat browned to its animal's crust (beef deep mahogany, pork amber, mutton rich
# brown, chicken and rabbit golden), lit from the top left with a dark rim at the edge, a few glossy juice highlights,
# crisp grill marks that stop short of the edge (each with a lighter seared line beside it); fat toasted golden and
# crispy, the bone left as it is.
$crusts = @{
  beef    = @{ Lo = @(70,30,16);  Mid = @(128,60,28);  Hi = @(178,98,48) }
  pork    = @{ Lo = @(104,52,20); Mid = @(176,104,50); Hi = @(222,156,84) }
  mutton  = @{ Lo = @(78,38,20);  Mid = @(140,74,38);  Hi = @(188,118,62) }
  chicken = @{ Lo = @(120,66,22); Mid = @(196,130,56); Hi = @(238,188,102) }
  rabbit  = @{ Lo = @(108,62,30); Mid = @(184,124,68); Hi = @(228,178,112) }
}
$ids = 'beef_chuck','beef_brisket','beef_round','beef_rib','pork_shoulder','pork_belly','pork_ham','pork_loin',
       'mutton_shoulder','mutton_leg','mutton_rack','chicken_leg_quarter','chicken_breast','rabbit_hind_legs','rabbit_saddle'
foreach($id in $ids){
  $pal = $crusts[$id.Split('_')[0]]
  $raw = New-Object Drawing.Bitmap (Join-Path $tex "item\raw_$id.png")
  $W = $raw.Width; $L = $W - 1   # 16x16, like the raw cuts
  $out = New-Object Drawing.Bitmap $W,$W
  # what each pixel is: 0 empty, 1 meat, 2 fat/bone-ish (pale), 3 other (dark bits, marrow)
  $kind = New-Object 'int[,]' $W,$W
  $lo = 99; $hi = -99
  for($y=0;$y -lt $W;$y++){ for($x=0;$x -lt $W;$x++){
    $c = $raw.GetPixel($x,$y)
    if($c.A -lt 10){ continue }
    $bright = ($c.R + $c.G + $c.B) / 3
    $sat = [Math]::Max($c.R,[Math]::Max($c.G,$c.B)) - [Math]::Min($c.R,[Math]::Min($c.G,$c.B))
    $k = $(if($bright -gt 190 -and $sat -lt 60){ 2 } elseif($c.R -gt $c.G + 25){ 1 } else { 3 })
    $kind[$x,$y] = $k
    if($k -eq 1){ $lo = [Math]::Min($lo, $x + $y); $hi = [Math]::Max($hi, $x + $y) }
  } }
  function IsMeat($xx,$yy){ $xx -ge 0 -and $yy -ge 0 -and $xx -le $L -and $yy -le $L -and $kind[$xx,$yy] -eq 1 }
  function IsAny($xx,$yy){ $xx -ge 0 -and $yy -ge 0 -and $xx -le $L -and $yy -le $L -and $kind[$xx,$yy] -ne 0 }
  $span = [Math]::Max(1, $hi - $lo)
  for($y=0;$y -lt $W;$y++){ for($x=0;$x -lt $W;$x++){
    $k = $kind[$x,$y]
    if($k -eq 0){ continue }
    $c = $raw.GetPixel($x,$y)
    $rgb = @($c.R,$c.G,$c.B)
    $rim = -not ((IsAny ($x+1) $y) -and (IsAny ($x-1) $y) -and (IsAny $x ($y+1)) -and (IsAny $x ($y-1)))
    if($k -eq 1){
      # light from the top left: Hi up there, Mid in the middle, Lo toward the bottom right
      $t = (($x + $y) - $lo) / $span
      $n = $(if($t -lt 0.5){ Mix $pal.Hi $pal.Mid ($t * 2) } else { Mix $pal.Mid $pal.Lo (($t - 0.5) * 2) })
      # keep a little of the raw texture's grain
      $grain = (($c.R + $c.G + $c.B) / 3 - 140) / 140
      $n = Mix $n $(if($grain -gt 0){ $pal.Hi } else { $pal.Lo }) ([Math]::Min(0.35, [Math]::Abs($grain) * 0.5))
      $n = Mix $n $pal.Hi ((Hash $x $y 3) * 0.18)
      # grill marks: crisp lines across the inside (not touching the edge), a seared lighter line on their top side
      $inner = -not $rim
      $m = ($x - $y + 32) % 5
      if($inner -and $m -eq 0){ $n = Mix $n @(34,16,8) 0.8 }
      elseif($inner -and $m -eq 4 -and $t -lt 0.75){ $n = Mix $n $pal.Hi 0.35 }
      # a dark crust at the rim
      if($rim){ $n = Mix $pal.Lo @(40,20,10) 0.35 }
      # glossy juice: a couple of bright pixels up in the lit part
      if(-not $rim -and $t -lt 0.35 -and $m -ne 0 -and (Hash $x $y 11) -gt 0.86){ $n = Mix $n @(255,236,200) 0.55 }
    } elseif($k -eq 2){
      # fat (next to the meat) toasts golden and crispy; bone further out stays pale
      $byMeat = (IsMeat ($x+1) $y) -or (IsMeat ($x-1) $y) -or (IsMeat $x ($y+1)) -or (IsMeat $x ($y-1))
      $n = $(if($byMeat -or $id -match 'belly|brisket'){ Mix $rgb @(232,176,92) 0.6 } else { Mix $rgb @(236,214,170) 0.3 })
      $n = Mix $n @(255,226,160) ((Hash $x $y 5) * 0.25)
      if($rim -and $byMeat){ $n = Mix $n @(150,96,46) 0.45 } elseif($rim){ $n = Mix $n @(176,150,112) 0.3 }
    } else {
      $n = Mix $rgb @(170,120,72) 0.3
    }
    Px $out $x $y $n[0] $n[1] $n[2] $c.A
  } }
  $raw.Dispose()
  $out.Save((Join-Path $tex "item\seared_$id.png"), [Drawing.Imaging.ImageFormat]::Png)
}

# ── the Grill block ──
function Iron($seed){
  $b = New-Object Drawing.Bitmap 16,16
  for($y=0;$y -lt 16;$y++){ for($x=0;$x -lt 16;$x++){
    $v = 38 + (Hash $x $y $seed)*14 - $y*0.6
    if($x -eq 0 -or $y -eq 0 -or $x -eq 15 -or $y -eq 15){ $v = 22 }
    Px $b $x $y $v $v ($v+4)
  } }
  ,$b
}
$b = Iron 1
# the side: a vent of slots and a little door with a handle
for($y=4;$y -le 10;$y+=3){ for($x=3;$x -le 12;$x++){ Px $b $x $y 14 14 16 } }
for($x=6;$x -le 9;$x++){ Px $b $x 13 150 154 160 }
$b.Save((Join-Path $tex 'block\grill_side.png'))
$b = Iron 2; $b.Save((Join-Path $tex 'block\grill_bottom.png'))
foreach($lit in $false,$true){
  $b = New-Object Drawing.Bitmap 16,16
  for($y=0;$y -lt 16;$y++){ for($x=0;$x -lt 16;$x++){
    $g = (Hash $x $y 7)
    if($lit){ $r = 170 + $g*80; $gg = 50 + $g*90; $bl = 10 } else { $r = 60 + $g*40; $gg = 26 + $g*14; $bl = 16 }
    if($x -eq 0 -or $y -eq 0 -or $x -eq 15 -or $y -eq 15){ $r = 22; $gg = 22; $bl = 26 }
    elseif(($x % 3) -eq 1){ $r = 74; $gg = 74; $bl = 80; if($lit){ $r = 110; $gg = 90; $bl = 80 } }   # the grate's bars
    Px $b $x $y $r $gg $bl
  } }
  $b.Save((Join-Path $tex "block\grill_top$(if($lit){'_lit'}).png"))
}
"made the grill textures"
