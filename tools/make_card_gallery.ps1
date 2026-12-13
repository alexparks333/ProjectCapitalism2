# The card gallery: a web page of every trading card (Friendsville.md > The Card Shop / The Card Game).
# Reads the cards from cards/TradingCard.java (their words, numbers, kind) and their rarity, embeds their faces
# (textures/gui/cards/<id>.png, drawn by tools/make_cards.ps1) and writes tools/card_gallery.html: one file, no
# server needed, open it in any browser. Run it again whenever the cards change:
#   powershell -NoProfile -File tools\make_card_gallery.ps1
$root = Split-Path -Parent $PSScriptRoot
$java = [IO.File]::ReadAllText("$root\src\main\java\com\alexh\capitalism\cards\TradingCard.java")
$tex = "$root\src\main\resources\assets\capitalism\textures\gui\cards"

# rarities: the `case A, B -> CardRarity.X;` lines in rarity()
$rarity = @{}
foreach ($m in [regex]::Matches($java, 'case ([A-Z_,\s]+) -> CardRarity\.(\w+);')) {
    foreach ($n in $m.Groups[1].Value.Split(',')) { $rarity[$n.Trim()] = $m.Groups[2].Value }
}
$pattern = '(?m)^\s+([A-Z_]+)\("([^"]*)", "([^"]*)", Kind\.(\w+), (\d+), (\d+), (\d+), "([^"]*)", "([^"]*)", "([^"]*)"\)[,;]'
$found = [regex]::Matches($java, $pattern)
# tokens (summoned in games, never in packs) aren't in the set
$tokens = @()
$tm = [regex]::Match($java, 'boolean isToken\(\) \{\s*return ([^;]+);')
if ($tm.Success) { $tokens = [regex]::Matches($tm.Groups[1].Value, '[A-Z_]{2,}') | ForEach-Object { $_.Value } }
$cards = @()
$i = 0
# the sets, by where each starts in the enum (TradingCard.set())
$setName = 'Base Set'
foreach ($m in $found) {
    $g = $m.Groups
    if ($tokens -contains $g[1].Value) { continue }
    if ($g[1].Value -eq 'SILVERFISH') { $setName = 'Miner Glory' }
    if ($g[1].Value -eq 'ENDERMITE') { $setName = 'End Stone' }
    $i++
    $png = "$tex\$($g[2].Value).png"
    $img = if (Test-Path $png) { 'data:image/png;base64,' + [Convert]::ToBase64String([IO.File]::ReadAllBytes($png)) } else { '' }
    $cards += [ordered]@{
        n = $i; set = $setName; key = $g[1].Value; id = $g[2].Value; title = $g[3].Value; kind = $g[4].Value
        cost = [int]$g[5].Value; power = [int]$g[6].Value; hp = [int]$g[7].Value
        move = $g[8].Value; text = $g[9].Value; flavor = $g[10].Value
        rarity = $(if ($rarity.ContainsKey($g[1].Value)) { $rarity[$g[1].Value] } else { 'COMMON' })
        img = $img
        tiers = $(if (Test-Path "$root\tools\card_tiers\$($g[2].Value)_1.png") { $tt = [ordered]@{}; foreach ($t in 25, 10, 5, 1) { $tt["$t"] = 'data:image/png;base64,' + [Convert]::ToBase64String([IO.File]::ReadAllBytes("$root\tools\card_tiers\$($g[2].Value)_$t.png")) }; $tt } else { $null })
    }
}
# numbered in each set; a set's total leaves out its Secret Rares: they're numbered past it ("050/049")
foreach ($sn in @($cards | ForEach-Object { $_.set } | Select-Object -Unique)) {
    $inSet = @($cards | Where-Object { $_.set -eq $sn })
    $total = @($inSet | Where-Object { $_.rarity -ne 'SECRET' -and $_.rarity -ne 'ULTRA' }).Count
    $k = 0; $s = 0
    foreach ($c in $inSet) {
        if ($c.rarity -eq 'SECRET' -or $c.rarity -eq 'ULTRA') { $s++; $c['n'] = $total + $s } else { $k++; $c['n'] = $k }
        $c['number'] = '{0:D3}/{1:D3}' -f $c.n, $total
    }
}
$total = $cards.Count
$board = 'data:image/png;base64,' + [Convert]::ToBase64String([IO.File]::ReadAllBytes("$tex\board.png"))
$json = ConvertTo-Json -InputObject $cards -Compress -Depth 3
$stamp = Get-Date -Format 'yyyy-MM-dd HH:mm'

$html = @'
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<title>Friendsville Trading Cards: Base Set</title>
<style>
  :root { --gold: #e3b44c; --ink: #f4ead2; --dim: #9fb0c0; }
  * { box-sizing: border-box; }
  body { margin: 0; font-family: "Segoe UI", system-ui, sans-serif; color: var(--ink); min-height: 100vh;
         background: #0b0f1a url(__BOARD__) center / cover fixed; image-rendering: pixelated; }
  body::before { content: ""; position: fixed; inset: 0; background: rgba(6, 8, 16, .72); z-index: -1; }
  header { padding: 28px 32px 8px; }
  #sets { margin-top: 12px; } .set-chip { font-size: 15px; padding: 7px 16px; font-weight: 600; } .set-chip small { opacity: .6; margin-left: 4px; }
  .chip.set-chip.on { background: #3a2c10; border-color: #e3c88a; color: #ffe7a8; }
  h1 { margin: 0; font-size: 34px; letter-spacing: 1px; color: var(--gold); text-shadow: 0 2px 0 #000; }
  h1 small { font-size: 15px; color: var(--dim); font-weight: 400; margin-left: 10px; letter-spacing: 0; }
  .stats { display: flex; gap: 18px; flex-wrap: wrap; padding: 10px 32px; }
  .panel { background: rgba(16, 12, 24, .85); border: 1px solid rgba(227, 180, 76, .45); border-radius: 8px; padding: 10px 14px; }
  .panel h3 { margin: 0 0 6px; font-size: 12px; text-transform: uppercase; letter-spacing: 1.5px; color: var(--gold); }
  .pill { display: inline-block; margin: 2px 6px 2px 0; font-size: 13px; }
  .pill b { font-size: 16px; }
  .curve { display: flex; align-items: flex-end; gap: 6px; height: 64px; }
  .curve div { width: 22px; background: linear-gradient(#7fd0ff, #2a6cd8); border-radius: 3px 3px 0 0; position: relative; }
  .curve div span { position: absolute; bottom: -17px; width: 100%; text-align: center; font-size: 11px; color: var(--dim); }
  .curve div i { position: absolute; top: -15px; width: 100%; text-align: center; font-size: 11px; font-style: normal; }
  .bar { display: flex; gap: 8px; flex-wrap: wrap; align-items: center; padding: 14px 32px; position: sticky; top: 0; z-index: 5;
         background: rgba(8, 10, 18, .92); border-bottom: 1px solid rgba(227, 180, 76, .3); }
  .chip { border: 1px solid #445; background: #161a26; color: var(--ink); padding: 5px 11px; border-radius: 99px; cursor: pointer; font-size: 13px; }
  .chip.on { background: var(--gold); color: #1a1206; border-color: var(--gold); font-weight: 600; }
  .bar input, .bar select { background: #161a26; color: var(--ink); border: 1px solid #445; border-radius: 6px; padding: 6px 10px; font-size: 13px; }
  .bar .sep { width: 1px; height: 22px; background: #334; margin: 0 4px; }
  .bar label { font-size: 12px; color: var(--dim); }
  #count { margin-left: auto; color: var(--dim); font-size: 13px; }
  .grid { display: flex; flex-wrap: wrap; gap: 26px; padding: 26px 32px 60px; justify-content: center; }
  .slot { width: calc(128px * var(--s)); height: calc(176px * var(--s)); cursor: zoom-in; transition: transform .15s; position: relative; }
  .slot:hover { transform: translateY(-6px) rotate(-1deg); }
  .card { position: absolute; left: 0; top: 0; width: 128px; height: 176px; transform: scale(var(--s)); transform-origin: 0 0;
          border-radius: 6px; }
  .card img { position: absolute; inset: 0; width: 128px; height: 176px; image-rendering: pixelated; }
  .r-COMMON .card { box-shadow: 0 0 0 .5px #a9b0b8, 0 4px 10px rgba(0,0,0,.6); }
  .r-UNCOMMON .card { box-shadow: 0 0 6px 1px rgba(79, 179, 90, .85), 0 4px 10px rgba(0,0,0,.6); }
  .r-RARE .card { box-shadow: 0 0 8px 1.5px rgba(62, 127, 217, .9), 0 4px 10px rgba(0,0,0,.6); }
  .r-EPIC .card { box-shadow: 0 0 10px 2px rgba(154, 79, 214, .95), 0 0 2px 1px #e3b44c, 0 4px 10px rgba(0,0,0,.6); }
  .r-EPIC .card { box-shadow: 0 0 12px 3px rgba(154, 79, 214, .95), 0 0 3px 1px #e3b44c, 0 4px 10px rgba(0,0,0,.6); }
  .r-EPIC .name { color: #fff0c8; } .r-EPIC .move { color: #f4d58a; } .r-EPIC .text { color: #f0e8fa; }
  .r-EPIC .text { top: 126.5px; }
  .r-EPIC .flavor { color: #cdb8ec; }
  .r-SECRET .card { animation: prism 4s linear infinite; }
  @keyframes prism { 0% { box-shadow: 0 0 12px 3px rgba(255,112,200,.95), 0 4px 10px rgba(0,0,0,.6); } 25% { box-shadow: 0 0 12px 3px rgba(255,216,96,.95), 0 4px 10px rgba(0,0,0,.6); }
    50% { box-shadow: 0 0 12px 3px rgba(112,255,176,.95), 0 4px 10px rgba(0,0,0,.6); } 75% { box-shadow: 0 0 12px 3px rgba(112,200,255,.95), 0 4px 10px rgba(0,0,0,.6); } 100% { box-shadow: 0 0 12px 3px rgba(255,112,200,.95), 0 4px 10px rgba(0,0,0,.6); } }
  .r-SECRET .card::after { opacity: 1; animation: sweep 3s linear infinite; background-size: 300% 100%; background-repeat: no-repeat;
    background-image: linear-gradient(115deg, transparent 32%, rgba(255,112,200,.25) 42%, rgba(255,255,255,.45) 50%, rgba(112,200,255,.25) 58%, transparent 68%); }
  .r-ULTRA .card { box-shadow: 0 0 16px 4px rgba(255,176,64,.95), 0 0 3px 1px #60e0d0, 0 4px 10px rgba(0,0,0,.6); }
  .r-ULTRA .card::after { opacity: 1; animation: sweep 2.4s linear infinite; background-size: 300% 100%; background-repeat: no-repeat;
    background-image: linear-gradient(115deg, transparent 32%, rgba(255,176,64,.3) 42%, rgba(255,255,255,.5) 50%, rgba(96,224,208,.3) 58%, transparent 68%); }
  .r-ULTRA .name { color: #fff4dc; } .r-ULTRA .no, .r-ULTRA .set { color: #ffe0a0; }
  .r-SECRET .name { color: #fff0fa; } .r-SECRET .no, .r-SECRET .set { color: #ffd0f0; }
  .ribbon.art { top: 138.5px; } .flavor.art { top: 148px; color: #f0e0f0; } .flavor.art.numbered { width: 76px; left: 11px; } .r-EPIC .no, .r-EPIC .set { color: #e3c88a; }
  .card::after { content: ""; position: absolute; inset: 0; border-radius: 6px; pointer-events: none; opacity: 0; }
  .r-RARE .card::after, .r-EPIC .card::after { opacity: 1; animation: sweep 3.4s linear infinite;
    background: linear-gradient(115deg, transparent 35%, rgba(255,255,255,.28) 47%, rgba(255,255,255,.4) 50%, rgba(255,255,255,.28) 53%, transparent 65%) no-repeat;
    background-size: 300% 100%; }
  .r-EPIC .card::after { animation-duration: 2.2s;
    background-image: linear-gradient(115deg, transparent 35%, rgba(255,220,140,.3) 47%, rgba(255,240,190,.5) 50%, rgba(255,220,140,.3) 53%, transparent 65%); }
  @keyframes sweep { from { background-position: 150% 0; } to { background-position: -50% 0; } }
  /* numbered Epics: /25 a rainbow sheen, /10 a diamond glint and twinkles, /5 lava pulsing and embers rising, /1 gold shimmer, twinkles, a slow tilt */
  .fx { position: absolute; inset: 0; pointer-events: none; border-radius: 6px; overflow: hidden; }
  .fx i { position: absolute; display: block; }
  .tier-25 .card { box-shadow: 0 0 12px 3px rgba(216, 224, 236, .9), 0 0 3px 1px #ffffff, 0 4px 10px rgba(0,0,0,.6); }
  .tier-25 .card::after { animation: sweep 2.6s linear infinite;
    background-image: linear-gradient(115deg, transparent 35%, rgba(255,255,255,.3) 46%, rgba(255,255,255,.65) 50%, rgba(255,255,255,.3) 54%, transparent 65%) !important; }
  .tier-10 .card { box-shadow: 0 0 14px 3px rgba(96, 224, 255, .95), 0 0 3px 1px #b8f8ff, 0 4px 10px rgba(0,0,0,.6); }
  .tier-10 .card::after { animation: sweep 1.7s cubic-bezier(.6,0,.4,1) infinite;
    background-image: linear-gradient(115deg, transparent 44%, rgba(220,255,255,.2) 48%, rgba(255,255,255,.85) 50%, rgba(220,255,255,.2) 52%, transparent 56%) !important; }
  .tier-10 .fx i { width: 7px; height: 7px; background: radial-gradient(circle, #fff 0 18%, transparent 20%), linear-gradient(#fff, #fff) center/1px 100% no-repeat, linear-gradient(#fff, #fff) center/100% 1px no-repeat;
    animation: twinkle 1.6s ease-in-out infinite; opacity: 0; }
  .tier-5 .card { animation: lava 1.8s ease-in-out infinite; }
  .tier-5 .card::after { animation: sweep 3s linear infinite;
    background-image: linear-gradient(115deg, transparent 35%, rgba(255,120,30,.3) 47%, rgba(255,200,90,.45) 50%, rgba(255,120,30,.3) 53%, transparent 65%) !important; }
  .tier-5 .fx { box-shadow: inset 0 0 10px 2px rgba(255, 90, 16, .7); animation: heat 1.8s ease-in-out infinite; }
  .tier-5 .fx i { width: 2px; height: 2px; bottom: 70px; background: #ffb040; box-shadow: 0 0 3px 1px rgba(255,100,20,.9); animation: ember 2.4s linear infinite; opacity: 0; }
  .tier-1 .card { animation: gold 2.4s ease-in-out infinite; }
  .tier-1 .card::after { animation: sweep 2.8s ease-in-out infinite; mix-blend-mode: overlay;
    background-image: linear-gradient(115deg, transparent 25%, rgba(255,250,220,.55) 42%, rgba(255,255,255,.95) 50%, rgba(255,250,220,.55) 58%, transparent 75%) !important; }
  .tier-1 .fx i { width: 9px; height: 9px; background: radial-gradient(circle, #fff 0 15%, transparent 18%), linear-gradient(#fffbe0, #fffbe0) center/1px 100% no-repeat, linear-gradient(#fffbe0, #fffbe0) center/100% 1px no-repeat;
    filter: drop-shadow(0 0 2px #ffd860); animation: twinkle 1.9s ease-in-out infinite; opacity: 0; }
  @keyframes twinkle { 0%, 100% { opacity: 0; transform: scale(.2) rotate(0deg); } 50% { opacity: 1; transform: scale(1) rotate(45deg); } }
  @keyframes lava { 0%, 100% { box-shadow: 0 0 8px 2px rgba(255, 70, 10, .7), 0 0 2px 1px #ff7a20, 0 4px 10px rgba(0,0,0,.6); filter: brightness(1); }
                    50% { box-shadow: 0 0 20px 6px rgba(255, 110, 20, 1), 0 0 3px 1px #ffc060, 0 4px 10px rgba(0,0,0,.6); filter: brightness(1.12); } }
  @keyframes heat { 0%, 100% { opacity: .5; } 50% { opacity: 1; } }
  @keyframes ember { 0% { opacity: 0; transform: translate(0, 0); } 15% { opacity: 1; } 100% { opacity: 0; transform: translate(var(--dx), -80px); } }
  @keyframes gold { 0%, 100% { box-shadow: 0 0 12px 3px rgba(255, 216, 96, .8), 0 0 3px 1px #fff0a0, 0 4px 10px rgba(0,0,0,.6); }
                    50% { box-shadow: 0 0 26px 8px rgba(255, 216, 96, 1), 0 0 4px 2px #fffbe0, 0 4px 10px rgba(0,0,0,.6); } }
  .tiers { display: flex; gap: 14px; margin: 6px 0 12px; }
  #zoom .tiers .slot { --s: 0.72; cursor: pointer; }
  .tiers .pick { text-align: center; font-size: 11px; color: var(--dim); }
  .tiers .pick.on { color: var(--gold); font-weight: 700; }
  .tiers .pick .slot { margin-bottom: 4px; }
  .t { position: absolute; white-space: nowrap; line-height: 1; font-family: "Segoe UI", system-ui, sans-serif; }
  .name { left: 10px; top: 6px; font-size: 7.6px; font-weight: 700; color: #1e1a14; max-width: 92px; }
  .num { transform: translate(-50%, -50%); font-weight: 800; color: #fff; font-size: 9px;
         text-shadow: -.7px 0 #120a06, .7px 0 #120a06, 0 -.7px #120a06, 0 .7px #120a06, -.7px -.7px #120a06, .7px .7px #120a06, -.7px .7px #120a06, .7px -.7px #120a06; }
  .cost { left: 112.5px; top: 13.5px; font-size: 9.6px; }
  .atk { left: 17px; top: 96.5px; }
  .hp { left: 110px; top: 96px; }
  .ribbon { left: 64px; top: 101.5px; transform: translateX(-50%); font-size: 4.2px; font-weight: 700; color: #fff; letter-spacing: .3px; }
  .move { left: 12px; top: 114.5px; font-size: 6px; font-weight: 700; color: #1e1a14; }
  .text { left: 12px; top: 125px; width: 102px; white-space: normal; font-size: 4.6px; line-height: 1.25; color: #4a4232; }
  .flavor { left: 10px; top: 146.5px; width: 108px; white-space: normal; font-size: 4.3px; line-height: 1.2; color: #6e6450; font-style: italic; text-align: center; }
  .no { right: 9px; top: 164px; font-size: 4.3px; color: #5a5040; }
  .set { left: 21px; top: 164px; font-size: 4.3px; color: #5a5040; }
  .under { position: absolute; top: calc(176px * var(--s) + 6px); left: 0; right: 0; text-align: center; font-size: 12px; color: var(--dim); }
  .under b { color: var(--ink); }
  /* the zoom */
  #zoom { position: fixed; inset: 0; background: rgba(0,0,0,.82); display: none; align-items: center; justify-content: center; gap: 40px; z-index: 10; padding: 20px; }
  #zoom.open { display: flex; }
  #zoom .slot { --s: 3.6; cursor: default; }
  #zoom .slot:hover { transform: none; }
  #info { max-width: 560px; }
  #info h2 { margin: 0 0 2px; font-size: 30px; color: var(--gold); }
  #info .sub { color: var(--dim); margin-bottom: 14px; }
  #info table { border-collapse: collapse; margin-bottom: 14px; }
  #info td { padding: 4px 14px 4px 0; font-size: 15px; }
  #info td:first-child { color: var(--dim); }
  #info .ab { background: rgba(255,255,255,.06); border-left: 3px solid var(--gold); padding: 10px 12px; margin-bottom: 10px; font-size: 15px; line-height: 1.4; }
  #info .kw { font-size: 13px; color: #c8d4e0; margin: 4px 0; }
  #info .fl { font-style: italic; color: var(--dim); }
  #info .nav { margin-top: 18px; color: var(--dim); font-size: 12px; }
  footer { text-align: center; color: #667; font-size: 11px; padding-bottom: 24px; }
</style>
</head>
<body>
<header><h1><span id="setname">Base Set</span> <small>Friendsville trading cards &middot; <span id="settotal"></span> cards &middot; generated __STAMP__</small></h1>
  <div id="sets"></div></header>
<div class="stats" id="stats"></div>
<div class="bar">
  <span id="kinds"></span><span class="sep"></span><span id="rars"></span><span class="sep"></span>
  <input id="q" placeholder="Search name or ability..." size="22">
  <label>Sort <select id="sort">
    <option value="n">Number</option><option value="cost">Nether cost</option><option value="power">Attack</option>
    <option value="hp">Hearts / turns</option><option value="title">Name</option><option value="rarity">Rarity</option>
  </select></label>
  <label>Size <input id="size" type="range" min="1.4" max="3" step="0.1" value="2"></label>
  <span id="count"></span>
</div>
<div class="grid" id="grid"></div>
<div id="zoom"><div class="slot" id="big"></div><div id="info"></div></div>
<footer>Made by tools/make_card_gallery.ps1 from cards/TradingCard.java. Run it again after changing cards.</footer>
<script>
const ALLCARDS = __JSON__;
const CARDS = ALLCARDS;
const KIND = { HOSTILE: ["Hostile Unit", "#6fa24a"], PASSIVE: ["Passive Unit", "#52a8d8"], NEUTRAL: ["Neutral Unit", "#d8a640"],
               BLOCK: ["Item", "#bf7e44"], SPELL: ["Spell", "#a060d8"], ART: ["Art Card", "#ff70c8"] };
const RAR = { COMMON: ["Common", "#a9b0b8"], UNCOMMON: ["Uncommon", "#4fb35a"], RARE: ["Rare", "#3e7fd9"], EPIC: ["Epic", "#9a4fd6"], SECRET: ["Secret Rare", "#ff70c8"], ULTRA: ["Ultra Rare", "#ffb040"] };
const RORDER = Object.keys(RAR);
const isUnit = c => c.kind !== "BLOCK" && c.kind !== "SPELL" && c.kind !== "ART";
const KEYWORDS = [
  ["Guard", "Guard: must be attacked before anything else."],
  ["Ranged", "Ranged: takes no damage back when it attacks."],
  ["Quick", "Quick: never asleep, attacks the turn it's played."],
  ["Frozen", "Frozen: can't attack on its next turn."],
  ["Passive", "Passive: never attacks."],
  ["Death Knell", "Death Knell: happens when it dies."],
  ["Lifesteal", "Lifesteal: the damage it deals when it attacks heals your player."],
  ["Deadly", "Deadly: a unit it hits dies, and so does one that attacks it up close."],
];
let kind = "ALL", rar = "ALL", shown = [], zoomAt = -1;

function esc(s) { return s.replace(/[&<>"]/g, ch => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" })[ch]); }

const TIERS = { 25: "Silver", 10: "Diamond", 5: "Molten", 1: "Gold" };
function fxHtml(tier) {
  const r = (a, b) => (a + Math.random() * (b - a)).toFixed(1);
  let h = "";
  if (tier === 10) for (let k = 0; k < 6; k++) h += `<i style="left:${r(8, 112)}px;top:${r(26, 96)}px;animation-delay:${r(0, 1.6)}s"></i>`;
  if (tier === 5) for (let k = 0; k < 16; k++) h += `<i style="left:${r(6, 120)}px;--dx:${r(-12, 12)}px;animation-delay:${r(0, 2.4)}s;animation-duration:${r(1.8, 3)}s"></i>`;
  if (tier === 1) for (let k = 0; k < 10; k++) h += `<i style="left:${r(6, 116)}px;top:${r(24, 150)}px;animation-delay:${r(0, 1.9)}s"></i>`;
  return `<div class="fx">${h}</div>`;
}
function cardHtml(c, tier) {
  let h = `<div class="card"><img src="${tier ? c.tiers[tier] : c.img}" alt="">`;
  if (c.kind === "ART") {
    // a Secret Rare's art card: its name, its ribbon, its flavour, its number past the set
    h += `<span class="t name">${esc(c.title)}</span><span class="t ribbon art">${c.rarity === "ULTRA" ? "ULTRA" : "SECRET"} RARE &nbsp;&middot;&nbsp; ART CARD</span>`;
    h += `<span class="t flavor art${tier ? " numbered" : ""}">${esc(c.flavor)}</span><span class="t set">${c.set}</span><span class="t no">${c.number}</span>`;
    if (tier) h += fxHtml(tier);
    return h + `</div>`;
  }
  h += `<span class="t name">${esc(c.title)}</span>`;
  h += `<span class="t num cost">${c.cost}</span>`;
  if (isUnit(c)) {
    if (c.kind !== "PASSIVE") h += `<span class="t num atk">${c.power}</span>`;
    h += `<span class="t num hp">${c.hp}</span>`;
  } else if (c.kind === "BLOCK") h += `<span class="t num hp">${c.hp}</span>`;
  h += `<span class="t ribbon">${KIND[c.kind][0].toUpperCase()} &nbsp;&middot;&nbsp; No. ${c.number.slice(0, 3)}</span>`;
  h += `<span class="t move">${esc(c.move)}</span>`;
  h += `<span class="t text">${esc(c.text)}</span>`;
  h += `<span class="t flavor">${esc(c.flavor)}</span>`;
  h += `<span class="t set">${c.set}</span><span class="t no">${c.number}</span>`;
  if (tier) h += fxHtml(tier);
  h += `</div>`;
  return h;
}

// a long name shrinks to fit, like in game
function fit(root) {
  root.querySelectorAll(".name").forEach(el => {
    let size = 7.6;
    el.style.fontSize = size + "px";
    while (el.scrollWidth > 92 && size > 3) { size -= 0.2; el.style.fontSize = size + "px"; }
  });
}

function statLine(c) {
  if (c.kind === "ART") return `Art card &middot; <b>${c.number}</b> &middot; collect only`;
  if (c.kind === "SPELL") return `<b>${c.cost}</b> Nether &middot; spell`;
  if (c.kind === "BLOCK") return `<b>${c.cost}</b> Nether &middot; lasts <b>${c.hp}</b>`;
  if (c.kind === "PASSIVE") return `<b>${c.cost}</b> Nether &middot; <b>${c.hp}</b> hearts`;
  return `<b>${c.cost}</b> Nether &middot; <b>${c.power}</b>/<b>${c.hp}</b>`;
}

function render() {
  const q = document.getElementById("q").value.trim().toLowerCase();
  const sort = document.getElementById("sort").value;
  shown = CARDS.filter(c => (cset === "ALL" || c.set === cset) && (kind === "ALL" || c.kind === kind) && (rar === "ALL" || c.rarity === rar)
    && (!q || (c.title + " " + c.move + " " + c.text + " " + c.flavor).toLowerCase().includes(q)));
  shown.sort((a, b) => {
    if (sort === "title") return a.title.localeCompare(b.title);
    if (sort === "rarity") return RORDER.indexOf(b.rarity) - RORDER.indexOf(a.rarity) || a.n - b.n;
    if (sort === "n") return a.n - b.n;
    return b[sort] - a[sort] || a.n - b.n;
  });
  const grid = document.getElementById("grid");
  grid.innerHTML = shown.map((c, i) => `<div class="slot r-${c.rarity}" data-i="${i}">${cardHtml(c)}
    <div class="under"><span style="color:${RAR[c.rarity][1]}">&#9670;</span> ${statLine(c)}</div></div>`).join("");
  grid.querySelectorAll(".slot").forEach(el => el.onclick = () => zoom(+el.dataset.i));
  fit(grid);
  document.getElementById("count").textContent = `${shown.length} of ${CARDS.length} cards`;
}

let zoomTier = 0;
function zoom(i, tier) {
  if (i !== zoomAt) zoomTier = 0;
  if (tier !== undefined) zoomTier = tier;
  zoomAt = i;
  const c = shown[i];
  const big = document.getElementById("big");
  big.className = "slot r-" + c.rarity + (zoomTier ? " tier-" + zoomTier : "");
  big.innerHTML = cardHtml(c, zoomTier);
  fit(big);
  const rows = [["Kind", `<span style="color:${KIND[c.kind][1]}">${KIND[c.kind][0]}</span>`],
                ["Rarity", `<span style="color:${RAR[c.rarity][1]}">${RAR[c.rarity][0]}</span>`],
                ...(c.kind === "ART" ? [["Played?", "Never: it's art, to collect"]] : [["Nether cost", c.cost]])];
  if (isUnit(c)) { if (c.kind !== "PASSIVE") rows.push(["Attack", c.power]); rows.push(["Hearts", c.hp]); }
  if (c.kind === "BLOCK") rows.push(["Lasts", c.hp + (c.hp === 1 ? " turn" : " turns")]);
  rows.push(["Number", c.number], ["Id", "card_" + c.id]);
  const kws = KEYWORDS.filter(k => (c.text + (c.kind === "PASSIVE" ? " Passive" : "")).includes(k[0])).map(k => `<div class="kw">&#8226; ${k[1]}</div>`).join("");
  document.getElementById("info").innerHTML = `<h2>${esc(c.title)}</h2><div class="sub">${KIND[c.kind][0]} &middot; ${RAR[c.rarity][0]}</div>
    <table>${rows.map(r => `<tr><td>${r[0]}</td><td>${r[1]}</td></tr>`).join("")}</table>
    <div class="ab"><b>${esc(c.move)}</b><br>${esc(c.text)}</div>${kws}
    ${c.tiers ? `<div class="sub">Numbered versions (click one):</div><div class="tiers">${[0, 25, 10, 5, 1].map(t =>
      `<div class="pick${t === zoomTier ? " on" : ""}" data-t="${t}"><div class="slot r-${c.rarity}${t ? " tier-" + t : ""}">${cardHtml(c, t)}</div>${t ? "/" + t + " " + TIERS[t] : "Regular"}</div>`).join("")}</div>` : ""}
    <p class="fl">&ldquo;${esc(c.flavor)}&rdquo;</p>
    <div class="nav">&larr; &rarr; next card &middot; Esc or click outside to close</div>`;
  document.getElementById("info").querySelectorAll(".pick").forEach(p => p.onclick = () => zoom(zoomAt, +p.dataset.t));
  fit(document.getElementById("info"));
  document.getElementById("zoom").classList.add("open");
}

function chips(id, map, get, set) {
  const el = document.getElementById(id);
  const keys = ["ALL", ...Object.keys(map).filter(k => CARDS.some(c => (id === "kinds" ? c.kind : c.rarity) === k))];
  el.innerHTML = keys.map(k => `<span class="chip${get() === k ? " on" : ""}" data-k="${k}">${k === "ALL" ? (id === "kinds" ? "All kinds" : "All rarities") : map[k][0]}</span>`).join(" ");
  el.querySelectorAll(".chip").forEach(ch => ch.onclick = () => { set(ch.dataset.k); chips(id, map, get, set); render(); });
}

function stats() {
  const CARDS = inSet();
  document.getElementById("setname").textContent = cset === "ALL" ? "All Sets" : cset;
  document.getElementById("settotal").textContent = CARDS.length;
  const count = f => CARDS.filter(f).length;
  const kinds = Object.keys(KIND).map(k => `<span class="pill" style="color:${KIND[k][1]}"><b>${count(c => c.kind === k)}</b> ${KIND[k][0]}</span>`).join("");
  const rars = Object.keys(RAR).map(r => `<span class="pill" style="color:${RAR[r][1]}"><b>${count(c => c.rarity === r)}</b> ${RAR[r][0]}</span>`).join("");
  const max = Math.max(...CARDS.map(c => c.cost));
  const per = Array.from({ length: max }, (_, i) => count(c => c.cost === i + 1));
  const top = Math.max(...per);
  const curve = per.map((n, i) => `<div style="height:${Math.max(2, 64 * n / top)}px"><i>${n}</i><span>${i + 1}</span></div>`).join("");
  const units = CARDS.filter(c => isUnit(c) && c.kind !== "PASSIVE");
  const avg = (a, f) => (a.reduce((s, c) => s + f(c), 0) / Math.max(1, a.length)).toFixed(1);
  document.getElementById("stats").innerHTML =
    `<div class="panel"><h3>Kinds</h3>${kinds}</div>
     <div class="panel"><h3>Rarities</h3>${rars}</div>
     <div class="panel"><h3>Nether curve</h3><div class="curve" style="margin:16px 0 14px">${curve}</div></div>
     <div class="panel"><h3>Fighting units</h3><span class="pill">avg cost <b>${avg(units, c => c.cost)}</b></span><br>
       <span class="pill">avg attack <b>${avg(units, c => c.power)}</b></span><br><span class="pill">avg hearts <b>${avg(units, c => c.hp)}</b></span></div>`;
}

document.getElementById("zoom").onclick = e => { if (e.target.id === "zoom") e.currentTarget.classList.remove("open"); };
document.addEventListener("keydown", e => {
  const z = document.getElementById("zoom");
  if (!z.classList.contains("open")) return;
  if (e.key === "Escape") z.classList.remove("open");
  if (e.key === "ArrowRight") zoom((zoomAt + 1) % shown.length);
  if (e.key === "ArrowLeft") zoom((zoomAt - 1 + shown.length) % shown.length);
});
document.getElementById("q").oninput = render;
document.getElementById("sort").onchange = render;
document.getElementById("size").oninput = e => document.documentElement.style.setProperty("--s", e.target.value);
document.documentElement.style.setProperty("--s", 2);
// the set toggle: one set at a time (its stats and numbers), or every set together
let cset = "Base Set";
const SETS = [...new Set(ALLCARDS.map(c => c.set))];
const inSet = () => ALLCARDS.filter(c => cset === "ALL" || c.set === cset);
function setChips() {
  const el = document.getElementById("sets");
  el.innerHTML = [...SETS, "ALL"].map(s => `<span class="chip set-chip${cset === s ? " on" : ""}" data-k="${s}">${s === "ALL" ? "All sets" : s}
    <small>${ALLCARDS.filter(c => s === "ALL" || c.set === s).length}</small></span>`).join(" ");
  el.querySelectorAll(".chip").forEach(ch => ch.onclick = () => { cset = ch.dataset.k; setChips(); stats(); render(); });
}
setChips();
chips("kinds", KIND, () => kind, k => kind = k);
chips("rars", RAR, () => rar, r => rar = r);
stats();
render();
</script>
</body>
</html>
'@
$html = $html.Replace('__JSON__', $json).Replace('__BOARD__', $board).Replace('__TOTAL__', "$total").Replace('__STAMP__', $stamp)
$out = "$root\tools\card_gallery.html"
[IO.File]::WriteAllText($out, $html, (New-Object Text.UTF8Encoding $false))
"Wrote $out ($total cards)"
