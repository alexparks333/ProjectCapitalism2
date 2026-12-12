# Winter frost overlays (Calendar.md, client/WinterFrost): see-through 16x16 layers drawn over grass blocks and leaves
# in Winter, so they keep their green with snow sitting on top. Several snow depths (client/WinterFrost picks one per
# block from smooth drifts across the land) and two drawings of each, so neighbours rarely match. The tops twinkle: a
# few snow pixels glint now and then (an animated strip, frost/*.png.mcmeta).
#   frost/grass_top_<d>_<v>    a grass block's top: d = 0 light dusting, 1 patchy, 2 mostly snow, 3 deep (all white)
#   frost/grass_side_<d>_<v>   its sides: a snowy lip along the top edge, deeper and drippier with more snow
#   frost/leaves_top_<d>_<v>   leaves seen from above: d = 0 a few frosted tips, 1 frosted, 2 snow-laden
#   frost/leaves_side_<d>_<v>  frost along the top of the leaves' sides, thinning out further down
# and a model for each (models/block/frost/grass_<d>_<v>.json, leaves_<d>_<v>.json).
# Run: powershell -ExecutionPolicy Bypass -File tools\make_frost.ps1
Add-Type -AssemblyName System.Drawing
$root = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism'
$tex = Join-Path $root 'textures\block\frost'
$models = Join-Path $root 'models\block\frost'
New-Item -ItemType Directory -Force $tex, $models | Out-Null
$rng = New-Object System.Random 1225
$FRAMES = 12
$VARIANTS = 2
$clear = [System.Drawing.Color]::FromArgb(0, 0, 0, 0)

# a snow pixel: mostly bright white-blue, some shadowed (shade 0..1 darkens it)
function Snow($shade) {
    $roll = $rng.NextDouble()
    $base = if ($roll -lt 0.08) { @(255, 255, 255) } elseif ($roll -lt 0.35) { @(226, 236, 246) } else { @(242, 247, 252) }
    $d = 24 * $shade
    return @([int][Math]::Max(0, $base[0] - $d), [int][Math]::Max(0, $base[1] - $d * 0.7), [int][Math]::Max(0, $base[2] - $d * 0.35))
}

# smooth random 16x16 field (wraps so it tiles), 0..1
function Field($blur) {
    $f = New-Object 'double[,]' 16, 16
    for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $f[$x, $y] = $rng.NextDouble() } }
    for ($p = 0; $p -lt $blur; $p++) {
        $n = New-Object 'double[,]' 16, 16
        for ($y = 0; $y -lt 16; $y++) {
            for ($x = 0; $x -lt 16; $x++) {
                $s = 0.0
                for ($dy = -1; $dy -le 1; $dy++) { for ($dx = -1; $dx -le 1; $dx++) { $s += $f[(($x + $dx + 16) % 16), (($y + $dy + 16) % 16)] } }
                $n[$x, $y] = $s / 9.0
            }
        }
        $f = $n
    }
    return ,$f
}

# the value above which a share `cover` of the field lies (so each depth covers what it says)
function Cut($f, $cover) {
    if ($cover -ge 1.0) { return -1.0 }
    $all = New-Object System.Collections.Generic.List[double]
    foreach ($v in $f) { $all.Add($v) }
    $all.Sort()
    return $all[[int][Math]::Floor((1.0 - $cover) * 255)]
}

# Writes a texture from a 16x16 grid of colours (null: clear). Animated: FRAMES frames stacked; in each, a few snow
# pixels glint (pure white, their neighbours a touch brighter), each its own moment, so the snow twinkles.
function Write-Tex($grid, $name, $animated, $glints) {
    $frames = if ($animated) { $FRAMES } else { 1 }
    $b = New-Object System.Drawing.Bitmap 16, (16 * $frames)
    $snow = @()
    for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { if ($grid[$y * 16 + $x]) { $snow += , @($x, $y) } } }
    # which frame each glint shows in
    $sparks = @{}
    if ($animated -and $snow.Count -gt 0) {
        for ($i = 0; $i -lt $glints; $i++) {
            $p = $snow[$rng.Next($snow.Count)]
            $sparks["$($p[0]),$($p[1])"] = $rng.Next($FRAMES)
        }
    }
    for ($fr = 0; $fr -lt $frames; $fr++) {
        for ($y = 0; $y -lt 16; $y++) {
            for ($x = 0; $x -lt 16; $x++) {
                $c = $grid[$y * 16 + $x]
                if (-not $c) { $b.SetPixel($x, $fr * 16 + $y, $clear); continue }
                $r = $c[0]; $g = $c[1]; $bl = $c[2]
                $key = "$x,$y"
                if ($sparks.ContainsKey($key)) {
                    $at = $sparks[$key]
                    if ($at -eq $fr) { $r = 255; $g = 255; $bl = 255 }
                    elseif ((($at + 1) % $FRAMES) -eq $fr) { $r = [Math]::Min(255, $r + 8); $g = [Math]::Min(255, $g + 10); $bl = 255 }
                }
                # the glow around a glint, on its frame
                foreach ($d in @(@(1, 0), @(-1, 0), @(0, 1), @(0, -1))) {
                    $nk = "$($x + $d[0]),$($y + $d[1])"
                    if ($sparks.ContainsKey($nk) -and $sparks[$nk] -eq $fr) { $r = [Math]::Min(255, $r + 10); $g = [Math]::Min(255, $g + 12); $bl = 255 }
                }
                $b.SetPixel($x, $fr * 16 + $y, [System.Drawing.Color]::FromArgb(255, $r, $g, $bl))
            }
        }
    }
    $b.Save((Join-Path $tex "$name.png"), [System.Drawing.Imaging.ImageFormat]::Png)
    $b.Dispose()
    $meta = Join-Path $tex "$name.png.mcmeta"
    if ($animated) { Set-Content -Encoding ascii $meta '{"animation": {"frametime": 4}}' }
    elseif (Test-Path $meta) { Remove-Item $meta }
}

function Write-Model($name, $top, $side) {
    $json = @"
{
  "textures": {
    "particle": "capitalism:block/frost/$top",
    "top": "capitalism:block/frost/$top",
    "side": "capitalism:block/frost/$side"
  },
  "elements": [
    {
      "from": [0, 0, 0],
      "to": [16, 16, 16],
      "faces": {
        "up": {"uv": [0, 0, 16, 16], "texture": "#top", "cullface": "up"},
        "north": {"uv": [0, 0, 16, 16], "texture": "#side", "cullface": "north"},
        "south": {"uv": [0, 0, 16, 16], "texture": "#side", "cullface": "south"},
        "west": {"uv": [0, 0, 16, 16], "texture": "#side", "cullface": "west"},
        "east": {"uv": [0, 0, 16, 16], "texture": "#side", "cullface": "east"}
      }
    }
  ]
}
"@
    Set-Content -Encoding ascii (Join-Path $models "$name.json") $json
}

# ── grass: how much of the top is snow, and how deep the lip down the sides is ──
$GRASS_COVER = @(0.30, 0.55, 0.80, 1.0)
$LIP = @(@(1, 2, 0.55), @(2, 3, 0.85), @(3, 4, 1.0), @(4, 6, 1.0))   # min depth, max depth, share of columns with snow
$DRIP = @(0.0, 0.15, 0.25, 0.35)
for ($d = 0; $d -lt 4; $d++) {
    for ($v = 0; $v -lt $VARIANTS; $v++) {
        $f = Field 2
        $cut = Cut $f $GRASS_COVER[$d]
        $grid = New-Object object[] 256
        for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
            $soft = if ($d -lt 3) { 1.0 } else { 0.5 }
            $fv = $f[$x, $y]
            if ($fv -gt $cut) { $grid[$y * 16 + $x] = Snow ([Math]::Max(0, 0.5 - $fv) * $soft) }
        } }
        Write-Tex $grid "grass_top_${d}_$v" $true (3 + $d)
        $grid = New-Object object[] 256
        for ($x = 0; $x -lt 16; $x++) {
            if ($rng.NextDouble() -gt $LIP[$d][2]) { continue }
            $depth = $LIP[$d][0] + $rng.Next($LIP[$d][1] - $LIP[$d][0] + 1)
            if ($rng.NextDouble() -lt $DRIP[$d]) { $depth += 1 + $rng.Next(2) }
            for ($y = 0; $y -lt $depth; $y++) { $grid[$y * 16 + $x] = Snow ($y / [double][Math]::Max(1, $depth)) }
        }
        Write-Tex $grid "grass_side_${d}_$v" $false 0
        Write-Model "grass_${d}_$v" "grass_top_${d}_$v" "grass_side_${d}_$v"
    }
}

# ── leaves: frosted tips from above, frost along the top of the sides ──
$LEAF_COVER = @(0.18, 0.38, 0.62)
$LEAF_ROWS = @(@(0.45, 0.15, 0.04), @(0.7, 0.35, 0.12), @(0.9, 0.6, 0.25))   # rows 0-1, 2-3, 4-7
for ($d = 0; $d -lt 3; $d++) {
    for ($v = 0; $v -lt $VARIANTS; $v++) {
        $f = Field 1
        $cut = Cut $f $LEAF_COVER[$d]
        $grid = New-Object object[] 256
        for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { if ($f[$x, $y] -gt $cut) { $grid[$y * 16 + $x] = Snow 0.3 } } }
        Write-Tex $grid "leaves_top_${d}_$v" $true (2 + $d)
        $grid = New-Object object[] 256
        for ($y = 0; $y -lt 8; $y++) {
            $chance = if ($y -lt 2) { $LEAF_ROWS[$d][0] } elseif ($y -lt 4) { $LEAF_ROWS[$d][1] } else { $LEAF_ROWS[$d][2] }
            for ($x = 0; $x -lt 16; $x++) { if ($rng.NextDouble() -lt $chance) { $grid[$y * 16 + $x] = Snow ($y / 8.0) } }
        }
        Write-Tex $grid "leaves_side_${d}_$v" $false 0
        Write-Model "leaves_${d}_$v" "leaves_top_${d}_$v" "leaves_side_${d}_$v"
    }
}
Write-Output 'frost textures and models written'
