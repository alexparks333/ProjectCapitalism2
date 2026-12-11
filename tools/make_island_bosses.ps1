# Friendsville's bosses' textures (Friendsville.md): the Sand Crab and the Megalodon (client/SandCrabModel,
# MegalodonModel; BoatKit's layout), painted by
# tools/BoatTex.cs. Each: textures/entity/<name>.png and <name>_glow.png. Only these: tools/make_boats.ps1 redoes the rest.
Add-Type -AssemblyName System.Drawing
Add-Type -Path @((Join-Path $PSScriptRoot 'BoatTex.cs'), (Join-Path $PSScriptRoot 'BloodDecorTex.cs')) -ReferencedAssemblies System.Drawing
$entity = (Resolve-Path (Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures\entity')).Path
[BoatTex]::MakeOnly($entity, @('sand_crab', 'megalodon'))
'saved'
