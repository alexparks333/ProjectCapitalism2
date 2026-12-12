# Draws the smiths' crafting tables (Smiths.md > The smith crafting tables):
#  - the menu, textures/gui/container/smith_crafting_table.png: the smith tables' dark molten forge with a 3x3 grid,
#    a forged arrow, the result well, a fuel slot and a tall lava column. Positions must match SmithCraftingMenu /
#    client/SmithCraftingScreen.
#  - the blocks (16x16): {weaponsmith,toolsmith,armorsmith}_crafting_table_{top,side,front}.png and the shared
#    smith_crafting_table_bottom.png: heavy riveted iron, a crafting grid on top with a lava seam, the smith's colour
#    band (walnut / oak / crimson, like their smith tables) and their gear on the front in ember.
Add-Type -AssemblyName System.Drawing
$root = 'C:\Users\alexh\Desktop\ProjectCapitalism2\src\main\resources\assets\capitalism\textures'

# ═════════════════════════ the menu ═════════════════════════
$W = 176; $H = 166
$bmp = New-Object Drawing.Bitmap 256,256,([Drawing.Imaging.PixelFormat]::Format32bppArgb)
$rng = New-Object System.Random 11
function Px([int]$x,[int]$y,[int]$r,[int]$g,[int]$b){ if($x -ge 0 -and $y -ge 0 -and $x -lt $bmp.Width -and $y -lt $bmp.Height){ $bmp.SetPixel($x,$y,[Drawing.Color]::FromArgb(255,[Math]::Max(0,[Math]::Min(255,$r)),[Math]::Max(0,[Math]::Min(255,$g)),[Math]::Max(0,[Math]::Min(255,$b)))) } }
function Blend([int]$x,[int]$y,[int]$r,[int]$g,[int]$b,[double]$a){ if($x -lt 0 -or $y -lt 0 -or $x -ge $W -or $y -ge $H){return}; $c=$bmp.GetPixel($x,$y); Px $x $y ([int]($c.R+($r-$c.R)*$a)) ([int]($c.G+($g-$c.G)*$a)) ([int]($c.B+($b-$c.B)*$a)) }
function Rect([int]$x0,[int]$y0,[int]$x1,[int]$y1,[int]$r,[int]$g,[int]$b){ for($y=$y0;$y -le $y1;$y++){ for($x=$x0;$x -le $x1;$x++){ Px $x $y $r $g $b } } }

# charred forge stone
for($y=0;$y -lt $H;$y++){ for($x=0;$x -lt $W;$x++){
  $n = $rng.Next(-5,6); $blot = if((($x*7 + $y*13) % 23) -lt 2){ -4 } else { 0 }
  Px $x $y (32+$n+$blot) (24+$n+$blot) (26+$n+$blot) } }

# glowing lava cracks
function Crack($pts){
  for($i=0;$i -lt $pts.Count-1;$i++){
    $a=$pts[$i]; $b=$pts[$i+1]; $steps=[Math]::Max([Math]::Abs($b[0]-$a[0]),[Math]::Abs($b[1]-$a[1]))
    for($s=0;$s -le $steps;$s++){ $x=[int][Math]::Round($a[0]+($b[0]-$a[0])*$s/[Math]::Max(1,$steps)); $y=[int][Math]::Round($a[1]+($b[1]-$a[1])*$s/[Math]::Max(1,$steps))
      foreach($d in @(@(-1,0),@(1,0),@(0,-1),@(0,1))){ Blend ($x+$d[0]) ($y+$d[1]) 170 55 20 0.35 }
      Blend $x $y 255 150 45 0.9 } } }
Crack @(@(8,20),@(13,25),@(10,30),@(15,36),@(12,42))
Crack @(@(9,56),@(15,60),@(13,66),@(20,71))
Crack @(@(96,18),@(102,22),@(108,19),@(114,24))
Crack @(@(88,60),@(94,64),@(100,62),@(106,68))
Crack @(@(145,62),@(148,67),@(146,72))

# frame: black edge, blackened iron, ember line inside, rivets
for($i=0;$i -lt $W;$i++){ Px $i 0 8 6 7; Px $i ($H-1) 8 6 7 }
for($i=0;$i -lt $H;$i++){ Px 0 $i 8 6 7; Px ($W-1) $i 8 6 7 }
for($t=1;$t -le 3;$t++){
  for($x=$t;$x -lt $W-$t;$x++){ Px $x $t (70-$t*6) (60-$t*6) (62-$t*6); Px $x ($H-1-$t) 22 17 18 }
  for($y=$t;$y -lt $H-$t;$y++){ Px $t $y (70-$t*6) (60-$t*6) (62-$t*6); Px ($W-1-$t) $y 22 17 18 } }
for($x=4;$x -lt $W-4;$x++){ Blend $x 4 200 85 28 0.85; Blend $x ($H-5) 140 55 20 0.6 }
for($y=4;$y -lt $H-4;$y++){ Blend 4 $y 200 85 28 0.85; Blend ($W-5) $y 140 55 20 0.6 }
function Rivet([int]$x,[int]$y){ Px $x $y 120 108 110; Px ($x+1) $y 92 82 84; Px $x ($y+1) 92 82 84; Px ($x+1) ($y+1) 40 32 34 }
foreach($p in @(@(6,6),@(168,6),@(6,157),@(168,157),@(6,76),@(168,76))){ Rivet $p[0] $p[1] }

# title plaque, wide enough for "Weaponsmith Crafting Table" (drawn on it at y 6)
Rect 18 3 157 14 16 11 12
for($x=18;$x -le 157;$x++){ Px $x 3 210 95 30; Px $x 14 120 45 15 }
for($y=3;$y -le 14;$y++){ Px 18 $y 210 95 30; Px 157 $y 120 45 15 }
for($x=19;$x -le 156;$x++){ Blend $x 4 255 170 70 0.25 }

function Slot([int]$x0,[int]$y0,[int]$size){
  $x1=$x0+$size-1; $y1=$y0+$size-1
  Rect $x0 $y0 $x1 $y1 18 13 14
  for($x=$x0;$x -le $x1;$x++){ Px $x $y0 6 4 5; Px $x $y1 190 80 28 }
  for($y=$y0;$y -le $y1;$y++){ Px $x0 $y 6 4 5; Px $x1 $y 190 80 28 }
  Px $x1 $y0 70 40 30; Px $x0 $y1 70 40 30
  for($x=$x0+1;$x -lt $x1;$x++){ Blend $x ($y1-1) 120 45 15 0.35 }
  for($y=$y0+1;$y -lt $y1;$y++){ Blend ($x1-1) $y 120 45 15 0.35 } }
function Corners([int]$x0,[int]$y0,[int]$x1,[int]$y1){
  foreach($p in @(@($x0,$y0,1,1),@($x1,$y0,-1,1),@($x0,$y1,1,-1),@($x1,$y1,-1,-1))){ $x=$p[0]; $y=$p[1]
    for($i=0;$i -lt 5;$i++){ Px ($x+$p[2]*$i) $y 255 150 45; Px $x ($y+$p[3]*$i) 255 150 45 } } }

# player inventory
for($r=0;$r -lt 3;$r++){ for($c=0;$c -lt 9;$c++){ Slot (7+18*$c) (83+18*$r) 18 } }
for($c=0;$c -lt 9;$c++){ Slot (7+18*$c) 141 18 }

# the 3x3 grid (items at 30+18c, 17+18r) in a sunken iron tray with ember corners
Rect 26 13 85 72 22 16 17
for($x=26;$x -le 85;$x++){ Px $x 13 10 7 8; Px $x 72 150 60 22 }
for($y=13;$y -le 72;$y++){ Px 26 $y 10 7 8; Px 85 $y 150 60 22 }
Corners 25 12 86 73
for($r=0;$r -lt 3;$r++){ for($c=0;$c -lt 3;$c++){ Slot (29+18*$c) (16+18*$r) 18 } }

# result well (item at 124,35): 27x27 with glowing corners; fuel (item at 124,60) under it
Slot 119 30 27
Corners 118 29 146 57
Slot 123 59 18
# fuel flame mark, left of the fuel slot
$flame=@('..#...','..##..','.###..','.####.','######','##**##','#****#','#****#','.#**#.','..##..')
for($r=0;$r -lt $flame.Count;$r++){ for($c=0;$c -lt 6;$c++){ $ch=$flame[$r][$c]; if($ch -eq '#'){ Px (114+$c) (63+$r) 224 80 24 } elseif($ch -eq '*'){ Px (114+$c) (63+$r) 255 200 80 } } }

# the forged arrow (90,35, 24x16) in dark iron (the screen lights it up)
for($r=0;$r -lt 16;$r++){ $end = 23 - [Math]::Ceiling([Math]::Abs($r-7.5)); $start = if($r -ge 5 -and $r -le 10){0}else{15}
  for($c=$start;$c -le $end;$c++){ Px (90+$c) (35+$r) 52 44 46 }
  if($end -ge $start){ Px (90+$end) (35+$r) 20 15 16; Px (90+$start) (35+$r) 74 64 66 } }

# the lava column (154,18 to 161,73): recessed, full of lava, banded like a gauge glass
for($y=17;$y -le 74;$y++){ Px 153 $y 6 4 5; Px 162 $y 120 45 15 }
for($x=153;$x -le 162;$x++){ Px $x 17 6 4 5; Px $x 74 120 45 15 }
for($y=18;$y -le 73;$y++){ for($x=154;$x -le 161;$x++){
  $t = ($y-18)/55.0
  $r = 255; $g = [int](200 - 130*$t); $b = [int](70 - 55*$t)
  if((($x*5 + $y*3) % 11) -eq 0){ $g += 30; $b += 20 }
  Px $x $y $r $g $b } }
# its iron straps and the bucket ticks (each bucket = 14 px)
foreach($y in @(31,45,59)){ Px 152 $y 150 140 142; Px 163 $y 150 140 142; Px 151 $y 90 82 84; Px 164 $y 90 82 84 }
foreach($y in @(16,75)){ for($x=151;$x -le 164;$x++){ Px $x $y 64 56 58 } }

# molten seam between the forge and the inventory
for($x=5;$x -lt $W-5;$x++){ Px $x 79 255 140 40; Blend $x 78 170 55 20 0.5; Blend $x 80 170 55 20 0.5 }

$bmp.Save("$root\gui\container\smith_crafting_table.png",[Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()

# ═════════════════════════ the blocks ═════════════════════════
function NewTex(){ New-Object Drawing.Bitmap 16,16,([Drawing.Imaging.PixelFormat]::Format32bppArgb) }
function TP($b,[int]$x,[int]$y,[int]$r,[int]$g,[int]$bl){ if($x -ge 0 -and $y -ge 0 -and $x -lt 16 -and $y -lt 16){ $b.SetPixel($x,$y,[Drawing.Color]::FromArgb(255,[Math]::Max(0,[Math]::Min(255,$r)),[Math]::Max(0,[Math]::Min(255,$g)),[Math]::Max(0,[Math]::Min(255,$bl)))) } }
# blackened iron plate with a little grain
function Iron($b,[int]$seed){ $rr = New-Object System.Random $seed
  for($y=0;$y -lt 16;$y++){ for($x=0;$x -lt 16;$x++){ $n=$rr.Next(-6,7); TP $b $x $y (58+$n) (54+$n) (58+$n) } }
  for($i=0;$i -lt 16;$i++){ TP $b $i 0 92 88 92; TP $b 0 $i 86 82 86; TP $b $i 15 26 24 27; TP $b 15 $i 30 28 31 } }
function TRivet($b,[int]$x,[int]$y){ TP $b $x $y 150 144 148; TP $b ($x+1) ($y+1) 24 22 25 }

$kinds = @(
  @{ n='weaponsmith'; band=@(92,58,38); light=@(122,80,52) },   # walnut
  @{ n='toolsmith';   band=@(150,112,64); light=@(182,142,86) }, # oak
  @{ n='armorsmith';  band=@(112,34,48); light=@(150,52,66) }    # crimson
)
# the gear on the front, ember on iron
$emblems = @{
  'weaponsmith' = @('..........##','.........#*#','........#*#.','.......#*#..','......#*#...','.##..#*#....','..##.*#.....','...##.......','..#.##......','.#...#......','#...........');
  'toolsmith'   = @('...####...','.##****##.','#**#**#**#','#*#.**.#*#','#*#.**.#*#','##..**..##','....**....','....**....','....**....','....##....');
  'armorsmith'  = @('..######..','.#******#.','#**####**#','#*#....#*#','#*#....#*#','#*#....#*#','.##....##.')
}
foreach($k in $kinds){
  $n=$k.n; $bd=$k.band; $lt=$k.light
  # ── top: a 3x3 crafting grid in an iron rim, a lava seam down the middle of the rim ──
  $t = NewTex; Iron $t 3
  for($y=1;$y -le 14;$y++){ for($x=1;$x -le 14;$x++){ TP $t $x $y 40 36 40 } }
  foreach($cy in @(2,6,10)){ foreach($cx in @(2,6,10)){
    for($y=$cy;$y -le $cy+3;$y++){ for($x=$cx;$x -le $cx+3;$x++){ TP $t $x $y $bd[0] $bd[1] $bd[2] } }
    for($x=$cx;$x -le $cx+3;$x++){ TP $t $x $cy $lt[0] $lt[1] $lt[2] }
    TP $t ($cx+3) ($cy+3) ([int]($bd[0]*0.6)) ([int]($bd[1]*0.6)) ([int]($bd[2]*0.6)) } }
  # glowing seams between the cells
  foreach($s in @(1,5,9,14)){ for($i=1;$i -le 14;$i++){ TP $t $i $s 52 46 50; TP $t $s $i 52 46 50 } }
  foreach($i in @(3,7,11)){ TP $t $i 14 255 140 40; TP $t 14 $i 255 140 40; TP $t ($i+1) 14 220 90 30 }
  TRivet $t 0 0; TRivet $t 14 0; TRivet $t 0 14; TRivet $t 14 14
  $t.Save("$root\block\${n}_crafting_table_top.png",[Drawing.Imaging.ImageFormat]::Png); $t.Dispose()

  # ── side: iron plates, the smith's colour band, a glowing vent ──
  $s = NewTex; Iron $s 5
  for($x=0;$x -lt 16;$x++){ TP $s $x 3 $lt[0] $lt[1] $lt[2]; TP $s $x 4 $bd[0] $bd[1] $bd[2]; TP $s $x 5 ([int]($bd[0]*0.7)) ([int]($bd[1]*0.7)) ([int]($bd[2]*0.7)) }
  for($x=0;$x -lt 16;$x++){ TP $s $x 8 34 31 35 }
  foreach($vx in @(3,6,9,12)){ for($vy=10;$vy -le 12;$vy++){ TP $s $vx $vy 255 ([int](150-20*($vy-10))) 40; TP $s ($vx+1) $vy 150 50 18 } }
  TRivet $s 1 1; TRivet $s 13 1; TRivet $s 1 13; TRivet $s 13 13
  $s.Save("$root\block\${n}_crafting_table_side.png",[Drawing.Imaging.ImageFormat]::Png); $s.Dispose()

  # ── front: the band, and the smith's gear glowing in a dark panel ──
  $f = NewTex; Iron $f 9
  for($x=0;$x -lt 16;$x++){ TP $f $x 1 $lt[0] $lt[1] $lt[2]; TP $f $x 2 $bd[0] $bd[1] $bd[2] }
  for($y=4;$y -le 14;$y++){ for($x=2;$x -le 13;$x++){ TP $f $x $y 24 20 23 } }
  for($x=2;$x -le 13;$x++){ TP $f $x 4 12 10 12; TP $f $x 14 150 60 22 }
  for($y=4;$y -le 14;$y++){ TP $f 2 $y 12 10 12; TP $f 13 $y 150 60 22 }
  $e = $emblems[$n]; $ew = $e[0].Length; $eh = $e.Count
  $ox = 2 + [int][Math]::Floor((12 - $ew)/2) ; $oy = 4 + [int][Math]::Floor((11 - $eh)/2)
  for($r=0;$r -lt $eh;$r++){ for($c=0;$c -lt $ew;$c++){ $ch=$e[$r][$c]
    if($ch -eq '#'){ TP $f ($ox+$c) ($oy+$r) 224 96 30 } elseif($ch -eq '*'){ TP $f ($ox+$c) ($oy+$r) 255 206 96 } } }
  TRivet $f 0 4; TRivet $f 14 4; TRivet $f 0 13; TRivet $f 14 13
  $f.Save("$root\block\${n}_crafting_table_front.png",[Drawing.Imaging.ImageFormat]::Png); $f.Dispose()
}
# ── bottom (all three): plain iron with a cross brace ──
$b = NewTex; Iron $b 13
for($i=1;$i -lt 15;$i++){ TP $b $i $i 40 37 41; TP $b (15-$i) $i 40 37 41 }
TRivet $b 1 1; TRivet $b 13 1; TRivet $b 1 13; TRivet $b 13 13
$b.Save("$root\block\smith_crafting_table_bottom.png",[Drawing.Imaging.ImageFormat]::Png); $b.Dispose()
'saved'
