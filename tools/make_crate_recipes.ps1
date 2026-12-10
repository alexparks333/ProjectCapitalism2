# Draws the recipes from Grandpa Phoenix's crates and what they make (Cases.md, cases/CrateRecipes), 16x16 item icons:
#  - grenade: an olive "pineapple" grenade, its segments, a steel lever down the side and the pull ring on top
#  - grenade_recipe: a rolled blueprint (blue paper, white lines) with the grenade sketched on it, a red wax seal
# Run: powershell -File tools\make_crate_recipes.ps1
Add-Type -AssemblyName System.Drawing
$items = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures\item'
$rng = New-Object System.Random 33
function Cl($v) { [Math]::Max(0, [Math]::Min(255, [int]$v)) }
function Icon($name, $rows, $pal, $noise) {
  $b = New-Object System.Drawing.Bitmap 16, 16
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
    $ch = [string]$rows[$y][$x]
    if ($pal.ContainsKey($ch)) { $c = $pal[$ch]; $n = $rng.Next(-$noise, $noise + 1)
      $b.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(255, (Cl ($c[0] + $n)), (Cl ($c[1] + $n)), (Cl ($c[2] + $n)))) } } }
  $b.Save((Join-Path $items "$name.png"), [System.Drawing.Imaging.ImageFormat]::Png); $b.Dispose()
}
Icon 'grenade' @(
 '................',
 '.......rr.......',
 '......r..r......',
 '.......rr.......',
 '......sss.......',
 '.....ssssl......',
 '....agagagl.....',
 '...agdgdgdgl....',
 '...gagagagal....',
 '...agdgdgdgl....',
 '...gagagaga.l...',
 '...agdgdgdg.....',
 '....gagaga......',
 '.....dddd.......',
 '................',
 '................') @{ 'a' = @(96, 108, 58); 'g' = @(118, 132, 72); 'd' = @(58, 66, 34); 's' = @(150, 150, 150); 'l' = @(190, 190, 196); 'r' = @(214, 214, 220) } 5
Icon 'grenade_recipe' @(
 '................',
 '.ppppppppppppp..',
 'pbbbbbbbbbbbbbe.',
 'pbwbbbbbbbbbwbe.',
 'pbbbbbwwbbbbbbe.',
 'pbbbbwbbwbbbbbe.',
 'pbbbwwwwwwbbbbe.',
 'pbbwbwbwbwwbbbe.',
 'pbbwwwwwwwbbbbe.',
 'pbbwbwbwbwbbbbe.',
 'pbbbwwwwwbbbbbe.',
 'pbwbbbbbbbbbbkk.',
 'pbbbbbbbbbbbkqqk',
 '.eeeeeeeeeeekqqk',
 '.............kk.',
 '................') @{ 'b' = @(46, 96, 170); 'w' = @(226, 238, 250); 'p' = @(200, 214, 236); 'e' = @(30, 62, 120); 'k' = @(150, 24, 20); 'q' = @(206, 46, 36) } 4
# Return To Fear (cases/ReturnToFear): a little bone-white skull, cracked, its eye sockets glowing soul-blue
Icon 'return_to_fear' @(
 '................',
 '.....bbbbbb.....',
 '....bwwwwwwb....',
 '...bwwwwwwwwb...',
 '...bwwwwwkwwb...',
 '...bwwwwwwkwb...',
 '...bwssbwssbb...',
 '...bwsgbwsgbb...',
 '...bwssbwssbb...',
 '....bwwbbwwb....',
 '.....bwwwwb.....',
 '.....bwkwkb.....',
 '......bbbb......',
 '................',
 '................',
 '................') @{ 'b' = @(60, 54, 48); 'w' = @(232, 226, 206); 'k' = @(150, 140, 120); 's' = @(20, 40, 50); 'g' = @(90, 230, 240) } 4
'saved'
