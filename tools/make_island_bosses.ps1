# Friendsville's bosses' textures (Friendsville.md): the Sand Crab and the Megalodon (client/SandCrabModel,
# MegalodonModel; BoatKit's layout), and the Megalodon Jaws decoration (client/MegalodonJawsModel), painted by
# tools/BoatTex.cs. Each: textures/entity/<name>.png and <name>_glow.png. Only these: tools/make_boats.ps1 redoes the rest.
# The Megalodon Pup (client/MegalodonPupRenderer) wears the Megalodon's own texture.
# Run: powershell -ExecutionPolicy Bypass -File tools\make_island_bosses.ps1
Add-Type -AssemblyName System.Drawing
Add-Type -Path @((Join-Path $PSScriptRoot 'BoatTex.cs'), (Join-Path $PSScriptRoot 'BloodDecorTex.cs')) -ReferencedAssemblies System.Drawing
$entity = (Resolve-Path (Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures\entity')).Path
[BoatTex]::MakeOnly($entity, @('sand_crab', 'megalodon', 'megalodon_jaws'))
'saved'

# ── the item icons (16 x 16) ──
$item = (Resolve-Path (Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures\item')).Path

# an icon from a 16-row letter grid and a palette 'k=AARRGGBB ...' ('.' = clear)
function Save-Grid($name, $palette, $rows) {
    # (a case-sensitive table: PowerShell's own @{} would make 'w' and 'W' the same key)
    $pal = New-Object System.Collections.Hashtable ([StringComparer]::Ordinal)
    foreach ($p in $palette.Split(' ')) { $k, $v = $p.Split('='); $pal[$k] = $v }
    $bmp = New-Object System.Drawing.Bitmap 16, 16
    for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $ch = [string]$rows[$y][$x]; if ($ch -ne '.') { $bmp.SetPixel($x, $y, [System.Drawing.Color]::FromArgb([Convert]::ToInt32($pal[$ch], 16))) } } }
    $bmp.Save((Join-Path $item "$name.png"), [System.Drawing.Imaging.ImageFormat]::Png); $bmp.Dispose()
    "$name.png"
}

# The Meg Tooth (the Megalodon's trophy): a great serrated triangle, bone-white, its root dark.
Save-Grid 'meg_tooth' 'o=FF3A3428 w=FFF4EEDC W=FFFFFFF8 b=FFD8CCB0 B=FFB0A280 r=FF6A5034 R=FF4A3622' @(
    '................',
    '.......oo.......',
    '......oWwo......',
    '......oWwo......',
    '.....oWwwbo.....',
    '....ooWwwbo.....',
    '.....oWwwbBo....',
    '....oWWwwbBo....',
    '...ooWwwwbBoo...',
    '....oWwwwbbBo...',
    '...oWWwwwwbBBo..',
    '..ooWwwwwwbbBoo.',
    '..orrrrrrrrrRo..',
    '.orrRrrrRrrrRRo.',
    '.ooooooooooooo..',
    '................')

# The Megalodon Jaws (the decoration's flat icon): the jaw's tan ring, teeth all round its inside
Save-Grid 'megalodon_jaws' 'o=FF4A3C28 c=FFD6C29A C=FFB0966A w=FFFFFFF8 d=FF5A3A1E' @(
    '................',
    '...oooooooooo...',
    '..occcccccccco..',
    '.occwwwwwwwwcco.',
    '.ocw.w.w.w.wwco.',
    '.ocw........wco.',
    '.oCw........wCo.',
    '.oC..........Co.',
    '.oCw........wCo.',
    '.ocw........wco.',
    '.ocw........wco.',
    '.occw.w.w.w.wco.',
    '.occwwwwwwwwcco.',
    '..occcccccccco..',
    '.dddoooooooodddd',
    '.dd..........dd.')

# The Shark Whistle (Pet Trainer's): a carved tooth-white whistle with a blue cord, a fin on top
Save-Grid 'shark_whistle' 'o=FF2A3440 w=FFF4EEDC W=FFFFFFFF b=FFC8BC98 s=FF5A7890 S=FF8AB4D0 k=FF101418 l=FF3A86C8 L=FF6AB4E8' @(
    '................',
    '..........o.....',
    '.........oso....',
    '........osSo....',
    '.......oooooo...',
    '..oooooWWwwbo...',
    '.oWWwwwwwwwbo...',
    '.oWwwkkwwwwbo...',
    '.owwwkkwwwwbbo..',
    '..obbbbbbbbbbo..',
    '...oooooooooo...',
    '..........lo....',
    '.........Ll.....',
    '........lL......',
    '.......lL.......',
    '......Ll........')

# The Crab Eyes (the Sand Crab's trophy): two glowing ember eyes on sandy stalks, slit pupils, on a shell band
Save-Grid 'crab_eyes' 'o=FF3A2410 f=FFFF8A28 F=FFFFD070 r=FFC85A18 p=FF140804 s=FFC8964A S=FF8A6028' @(
    '................',
    '..ooo......ooo..',
    '.offFo....offFo.',
    '.ofpfo....ofpfo.',
    '.orpro....orpro.',
    '..ooo......ooo..',
    '...sS......sS...',
    '...sS......Ss...',
    '....sS....Ss....',
    '....sS....Ss....',
    '.....sS..Ss.....',
    '..oooooooooooo..',
    '.osssSssssSsssSo',
    '.oSSSSSSSSSSSSSo',
    '..oooooooooooo..',
    '................')
