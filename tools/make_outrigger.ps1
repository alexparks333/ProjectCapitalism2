# Paints the Outrigger Canoe (Boats.md; client/OutriggerCanoeModel): textures/entity/outrigger_canoe.png,
# outrigger_canoe_glow.png and textures/item/outrigger_canoe.png, with tools/OutriggerTex.cs (part of BoatTex).
# Only the canoe: no other boat's texture is rewritten.
Add-Type -AssemblyName System.Drawing
Add-Type -Path @((Join-Path $PSScriptRoot 'BoatTex.cs'), (Join-Path $PSScriptRoot 'BloodDecorTex.cs'), (Join-Path $PSScriptRoot 'OutriggerTex.cs')) -ReferencedAssemblies System.Drawing
$res = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures'
$entity = (Resolve-Path (Join-Path $res 'entity')).Path
$item = (Resolve-Path (Join-Path $res 'item')).Path
[BoatTex]::MakeOutrigger($entity, $item)
