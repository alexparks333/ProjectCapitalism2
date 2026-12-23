# The Water Tester's icon (fishing/WaterTester): a corked glass test tube, half full of sea water, with a brass scale
# on its side. 16x16, pixel by pixel from the map below.
Add-Type -AssemblyName System.Drawing
$out = Join-Path $PSScriptRoot "..\src\main\resources\assets\capitalism\textures\item\water_tester.png"

$map = @(
    "................",
    "......kkkk......",
    ".....kCCCCk.....",
    ".....kCccCk.....",
    "......kkkk......",
    "......oggo......",
    "......oGgob.....",
    "......oggoB.....",
    "......oWwob.....",
    "......owwoB.....",
    "......oWdob.....",
    "......owdoB.....",
    "......oWdob.....",
    ".......od.......",
    "........o.......",
    "................"
)
$colors = New-Object System.Collections.Hashtable ([StringComparer]::Ordinal)
$colors['k'] = [System.Drawing.Color]::FromArgb(255, 74, 44, 26)     # cork outline
$colors['C'] = [System.Drawing.Color]::FromArgb(255, 170, 112, 66)   # cork
$colors['c'] = [System.Drawing.Color]::FromArgb(255, 204, 146, 92)   # cork top
$colors['o'] = [System.Drawing.Color]::FromArgb(255, 38, 58, 70)     # glass outline
$colors['g'] = [System.Drawing.Color]::FromArgb(255, 200, 228, 236)  # empty glass
$colors['G'] = [System.Drawing.Color]::FromArgb(255, 245, 252, 255)  # glass shine
$colors['w'] = [System.Drawing.Color]::FromArgb(255, 46, 132, 200)   # sea water
$colors['W'] = [System.Drawing.Color]::FromArgb(255, 120, 196, 236)  # water shine
$colors['d'] = [System.Drawing.Color]::FromArgb(255, 24, 80, 150)    # deep water
$colors['b'] = [System.Drawing.Color]::FromArgb(255, 236, 200, 110)  # brass scale
$colors['B'] = [System.Drawing.Color]::FromArgb(255, 160, 120, 50)   # brass scale, dark tick
$bmp = New-Object System.Drawing.Bitmap 16, 16
for ($y = 0; $y -lt 16; $y++) {
    for ($x = 0; $x -lt 16; $x++) {
        $ch = [string]$map[$y][$x]
        if ($colors.ContainsKey($ch)) { $bmp.SetPixel($x, $y, $colors[$ch]) } else { $bmp.SetPixel($x, $y, [System.Drawing.Color]::Transparent) }
    }
}
$bmp.Save($out, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Host "wrote $out"
