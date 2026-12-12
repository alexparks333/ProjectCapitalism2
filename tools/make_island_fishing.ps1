# Paints Friendsville's fishing looks (Friendsville.md > Island fish, Fishing.md > Plaques) with tools/IslandFishTex.cs:
# the 10 island fish trophies (textures/entity/plaque/<id>.png), the island plaque boards
# (textures/entity/fish_plaque_island*.png) and the icons of Salty's finds (postcard_in_a_bottle, sunken_tiki_chest,
# island_postcard). Only those: no other boat or fish texture is painted again.
Add-Type -AssemblyName System.Drawing
Add-Type -Path @((Join-Path $PSScriptRoot 'BoatTex.cs'), (Join-Path $PSScriptRoot 'BloodDecorTex.cs'), (Join-Path $PSScriptRoot 'FishTex.cs'), (Join-Path $PSScriptRoot 'IslandFishTex.cs')) -ReferencedAssemblies System.Drawing
$res = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures'
$entity = (Resolve-Path (Join-Path $res 'entity')).Path
$item = (Resolve-Path (Join-Path $res 'item')).Path
[BoatTex]::MakeIslandFishing($entity, $item)
