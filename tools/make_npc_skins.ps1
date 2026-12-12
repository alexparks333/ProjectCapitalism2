# Builds the job NPC skins (src/main/resources/assets/capitalism/textures/entity/npc/<job>.png): a vanilla villager in a
# vanilla job outfit, plus a recolored farmer straw hat for some (a white chef's hat, a dark leather smith's hat).
# Needs the vanilla villager textures unzipped first, e.g. (Git Bash, from the project folder):
#   cd /tmp/vr && unzip -o .../.gradle/caches/minecraft/versions/26.3/client.jar \
#     'assets/minecraft/textures/entity/villager/villager.png' 'assets/minecraft/textures/entity/villager/type/plains.png' \
#     'assets/minecraft/textures/entity/villager/profession/*.png'
Add-Type -AssemblyName System.Drawing
$v = Join-Path $env:LOCALAPPDATA 'Temp\vr\assets\minecraft\textures\entity\villager'
$out = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures\entity\npc'
New-Item -ItemType Directory -Force $out | Out-Null
# without the vanilla textures every skin would come out blank: stop instead
if (-not (Test-Path "$v\type\plains.png") -or -not (Test-Path "$v\profession\farmer.png")) { throw "The vanilla villager textures aren't unzipped in $v (see above)." }

function Load($n){ [Drawing.Bitmap]::FromFile("$v\$n.png") }
# draw src over dst (alpha blended)
function Over($dst,$src){ for($y=0;$y -lt 64;$y++){for($x=0;$x -lt 64;$x++){ $c=$src.GetPixel($x,$y); if($c.A -gt 0){ if($c.A -eq 255){ $dst.SetPixel($x,$y,$c) } else { $d=$dst.GetPixel($x,$y); $a=$c.A/255.0; $dst.SetPixel($x,$y,[Drawing.Color]::FromArgb(255,[int]($d.R+($c.R-$d.R)*$a),[int]($d.G+($c.G-$d.G)*$a),[int]($d.B+($c.B-$d.B)*$a))) } } }} }

# the farmer's straw hat lives in the villager model's hat box and brim regions; recolor it by brightness
$farmer = Load 'profession\farmer'
function InHat($x,$y){ ($y -le 19 -and $x -ge 30) -or ($y -ge 45 -and $x -ge 28 -and $x -le 50) }
function Hat($dst,$lo,$hi){ for($y=0;$y -lt 64;$y++){for($x=0;$x -lt 64;$x++){ if(-not (InHat $x $y)){continue}; $c=$farmer.GetPixel($x,$y); if($c.A -eq 0){continue}
  $l=(0.3*$c.R+0.59*$c.G+0.11*$c.B)/255.0
  $dst.SetPixel($x,$y,[Drawing.Color]::FromArgb(255,[int]($lo[0]+($hi[0]-$lo[0])*$l),[int]($lo[1]+($hi[1]-$lo[1])*$l),[int]($lo[2]+($hi[2]-$lo[2])*$l))) }} }

# job id, vanilla outfit, extra hat
$jobs = @(
  @('cook','profession\butcher','chef'),
  @('bartender','profession\librarian',''),
  @('weaponsmith','profession\weaponsmith','smith'),
  @('toolsmith','profession\toolsmith',''),
  @('armorsmith','profession\armorer',''),
  @('enchanter','profession\cleric',''),
  # the Boat Master (npc/BoatMaster; not a job): the fisherman's outfit and a navy captain's hat
  @('boat_master','profession\fisherman','captain'),
  # the Butcher (npc/Butcher; not a job): the butcher's apron and a deep red cap
  @('butcher','profession\butcher','butcher'),
  # Friendsville's people (friendsville/IslandNpc): outfit, hat, villager type (plains when not given)
  @('island_barkeep','profession\librarian','straw','jungle'),
  @('island_clerk','profession\cartographer','green','plains'),
  @('island_dealer','profession\cleric','blue','savanna'),
  # (Salty: tools/make_salty.ps1 then paints his own look over this one: run it after)
  @('island_fisher','profession\fisherman','straw','swamp'),
  @('island_coral','profession\shepherd','pink','desert'),
  @('island_sandy','profession\farmer','','jungle'),
  @('island_marlin','profession\fisherman','captain','taiga'),
  # the card game's challengers in the Card Shop (cards/Challenger): Booster Bobby, Holo Holly, Netdeck Nigel, Grandmaster Sleeves
  @('island_bobby','profession\nitwit','green','plains'),
  @('island_holly','profession\shepherd','pink','snow'),
  @('island_nigel','profession\librarian','smith','desert'),
  @('island_sleeves','profession\cleric','purple','taiga'))
foreach($j in $jobs){
  $bmp = New-Object Drawing.Bitmap 64,64,([Drawing.Imaging.PixelFormat]::Format32bppArgb)
  $kind = 'plains'; if ($j.Count -gt 3) { $kind = $j[3] }
  $base = Load 'villager'; $type = Load ('type\' + $kind); $prof = Load $j[1]
  Over $bmp $base; Over $bmp $type; Over $bmp $prof
  if($j[2] -eq 'chef'){ Hat $bmp @(150,150,155) @(255,255,255) }
  if($j[2] -eq 'smith'){ Hat $bmp @(28,20,16) @(110,80,55) }
  if($j[2] -eq 'captain'){ Hat $bmp @(12,18,44) @(64,86,150) }
  if($j[2] -eq 'butcher'){ Hat $bmp @(60,8,10) @(170,40,40) }
  if($j[2] -eq 'straw'){ Hat $bmp @(120,86,36) @(246,214,130) }
  if($j[2] -eq 'green'){ Hat $bmp @(24,80,30) @(120,210,96) }
  if($j[2] -eq 'blue'){ Hat $bmp @(16,50,110) @(96,176,236) }
  if($j[2] -eq 'purple'){ Hat $bmp @(40,16,70) @(176,116,236) }
  if($j[2] -eq 'pink'){ Hat $bmp @(130,36,76) @(250,160,200) }
  $bmp.Save("$out\$($j[0]).png",[Drawing.Imaging.ImageFormat]::Png)
  $base.Dispose(); $type.Dispose(); $prof.Dispose(); $bmp.Dispose()
}
$farmer.Dispose()
'saved'
