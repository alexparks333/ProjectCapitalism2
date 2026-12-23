# Icons for the specialty sushi made from rare catches (core/ModItems SPECIALTY_SUSHI, Cook.md > Specialty sushi).
# Each is the Ocean Sovereign Roll's icon (three pieces: nori, rice, the filling) with its filling recolored: the
# green stripe becomes the fish, the orange stripe the second color, the cyan dots the partner ingredient.
# Run: powershell -ExecutionPolicy Bypass -File tools\make_specialty_sushi.ps1
Add-Type -AssemblyName System.Drawing
$dir = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures\item'
$rolls = [ordered]@{
  'golden_koi_roll'   = @('F0BE28', 'E8781E', 'FFE680')   # gold koi, orange, a gold nugget
  'catfish_roll'      = @('786450', 'A88A64', 'C8A078')   # muddy catfish, mushroom
  'blobfish_roll'     = @('F0AABE', 'F8CCD8', '78C85A')   # pink blob, slime
  'swordfish_roll'    = @('96AAC8', 'D2DCEC', '6E7A8C')   # silver-blue, pale, an iron nugget
  'sunfish_roll'      = @('C8C8BE', 'FAD228', '8A8A80')   # silver sunfish, sunflower
  'fugu_roll'         = @('F0E2BE', 'C8963C', '78AA3C')   # pale fugu, spines, a sea pickle
  'eel_roll'          = @('5A5A32', 'FAF050', '5ADCE6')   # dark eel, a spark, prismarine
  'mako_roll'         = @('5A6E8C', 'E6EBF0', 'C82828')   # shark blue, white belly, blood
  'angler_roll'       = @('3C3246', 'FAE678', '82F0DC')   # deep-sea dark, its lure, glow ink
  'grouper_roll'      = @('AA6E46', 'F5D23C', '50A03C')   # grouper brown, pineapple, its leaves
  'seahorse_roll'     = @('F08C3C', 'F078A0', '3C963C')   # orange and pink seahorses, seagrass
  'jackpot_jack_roll' = @('FAC828', '3CAA50', 'C82828')   # gold, money green, a lucky red
}
$template = [Drawing.Bitmap]::FromFile((Join-Path $dir 'ocean_sovereign_roll.png'))
$map = @{ '5CB254' = 0; 'FA963C' = 1; '3CC4CC' = 2 }
foreach ($name in $rolls.Keys) {
  $colors = $rolls[$name]
  $b = New-Object Drawing.Bitmap 16, 16
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
    $c = $template.GetPixel($x, $y)
    $key = '{0:X2}{1:X2}{2:X2}' -f $c.R, $c.G, $c.B
    if ($c.A -gt 0 -and $map.ContainsKey($key)) { $c = [Drawing.Color]::FromArgb([Convert]::ToInt32('FF' + $colors[$map[$key]], 16)) }
    $b.SetPixel($x, $y, $c)
  } }
  $b.Save((Join-Path $dir "$name.png"), [Drawing.Imaging.ImageFormat]::Png); $b.Dispose()
  "$name.png"
}
$template.Dispose()
