# Friendsville: the island town

Friendsville itself (the island world, the hidden mainland ferry there at **Best Friends**, `/admin friendsville`) is in `OrderBoard.md`.
This is what's ON the island: its buildings and people, its money (Friendship Tokens), its fish, its fruit and
drinks, its slot machines, and the two monsters: the Sand Crab under the fountain and the Megalodon in the sea.
Code: `friendsville/`.

## Building it (`/admin friendsville build <piece|town>`, ops, in Friendsville)

`IslandTown`, `IslandBuildings` (the plans), `IslandPlan` (placing them). Each building is drawn once in code and
placed facing the way you look. **Nothing is ever built over what's there:** a building's walls, roof and furniture
only go into air, water, sand, sandstone, beach plants and palm (natural ground); if any of it would land on anything
else (your endstone path, your own builds), **nothing** is built and you're told where it's blocked. Floors and
foundations only fill in natural ground and skip the rest.

- `town`: the whole town round you, facing the way you look (load the area first: it's about 100 blocks across):
  - the **fountain plaza** where you stand: 25 across, smooth sandstone with end stone brick spokes and a light blue
    ring, a quartz-rimmed basin lit from under the water, a column with a spilling bowl, four benches, four palms in
    planters;
  - four **avenues** (5 wide, cut sandstone kerbs, end stone brick bands, lamp posts every 8 blocks) out from it, a
    signpost at each one's mouth:
    - **ahead**: the Card Shop (left) and The Coconut Shack (right) face each other across it;
    - **left**: the Casino closes it; **right**: the Friendly Mart closes it;
    - **behind**: Coral (left) and Old Marlin (right) face each other across it, Sandy's cottage closes it;
  - a path from every door to its avenue, a walk (with lamps) from the nearest avenue's end down to the ferry dock,
    and a palm garden of flowers in each corner between the avenues.
  Paving only ever goes over the island's own sand (it follows the ground, never over anything built).
  (The fish hut is built on its own.)
- `/admin friendsville clear oldtown [confirm]` (`IslandClear`): takes down the first, plainer towns
  (`OldIslandBuildings`): it finds each old fountain within 64 blocks of you (a quartz pillar under a prismarine bowl)
  and each old building round it. Without `confirm` it only says what it found. With it, only blocks still exactly
  as the old town built them go (anything you changed or added stays, and so does any chest with something in it),
  the old den and its shaft are filled back in, the old town's people leave and the island forgets those buildings;
  the water round the old fountain is woken so its spill dries up, and any building on record that isn't standing
  any more is forgotten.
- `/admin friendsville clear npcs`: forgets any building on record that isn't standing any more (so its person isn't
  put back on empty sand) and sends away any islander not at their door (an islander whose building isn't up never
  stays about: `IslandNpcs`).
- `/admin friendsville clear water`: wakes all the water above the sea within 24 blocks of you: what nothing feeds
  dries up, the rest stays.
- **No monsters in Friendsville** (`SandCrabDen.onJoin`): no hostile mob ever spawns anywhere in the island world
  (night or day, on the island, in the sea or in the den), and any already there is gone. Only its own two, the
  Sand Crab and the Megalodon.
- One piece: `fountain`, `cardshop`, `bar`, `casino`, `mart`, `house_coral`, `house_sandy`, `house_marlin`,
  `fishhut` (the hut goes on stilts in the water: stand at the water's edge looking out).
- Each building's person is placed with it and comes back if they're ever gone (`IslandNpcs`, every 30 seconds).
- Where each building is, is remembered (`IslandData`, saved): that's how its person, the fountain and the den are
  found again.

## Protection (`town/TownProtection`)

All of Friendsville is **fully protected**, like the town center but everywhere in its world: nobody breaks or places
a block (creative players too) except **ops**. No lots to own there. Explosions leave its blocks alone, hostile mobs
don't grief, item frames, paintings and armor stands can't be knocked down or emptied, and fire, buckets (water, lava,
a bucket of fish) and stripping, tilling or path-making tools do nothing to it. On top of that, for non-ops: **no item
used on a block does anything** (bone meal, item frames, paintings, armor stands, spawn eggs...), an **empty bucket
can't scoop** its water, a player's **arrows, tridents and snowballs bounce off** item frames, paintings and armor
stands (the town center's too; fishing bobbers are left alone), and nobody tramples farmland. Blocks, doors, chests,
the tables and the slot machines still work. **Nothing on the island is locked to anyone** (`ContainerLocks.ownerOf`):
only ops can put blocks down there, so a chest, barrel or furnace an op places is the island's, for anyone to use, and
in no one's net worth (the slot machines, roulette, card tables and Big Wheel hold nothing, so never lock anyway).

**No fighting, ever** (`TownProtection.onIslandDamage`, The Purge too): in Friendsville a player (or their pet, or
their arrow) only hurts monsters: the Sand Crab, the Megalodon, anything hostile. Never another player, an islander, a
pet or an animal. The bosses and monsters still hurt players.

## The buildings and their people (`IslandNpc`: invulnerable, in their own outfits)

**Moving or removing an islander** (`IslandNpcs`; e.g. after rearranging a building inside): `/admin npc islander
<daisy|shellby|coco|salty|coral|sandy|marlin|bobby|holly|nigel|sleeves>` stands them where you stand, facing the way you
look (`IslandData.placed`); `... <name> remove` takes them away for good (`IslandData.hidden`; so does `/admin npc
removenearest` on one); `... <name> reset` puts them back at their building's own spot. Otherwise each stands at its
building's `"npc"` mark and is put back there every 30 seconds.

| Building | Who | What they do |
|---|---|---|
| **The Fountain** (the middle) | | The plaza's basin and its column with a spilling bowl. Right-click the basin: it opens up (the water swirls away, the column sinks, the drain falls open) for 5 seconds and you can drop through into the island's core (The Sand Crab, below). |
| **The Card Shop** (two storeys, display windows, a giant card on the roof) | Shellby; the four challengers (Booster Bobby, Holo Holly, Netdeck Nigel, Grandmaster Sleeves) | Shellby sells booster packs of trading cards and Card Tables; the challengers play you at the card game, and beating them unlocks more packs (The Card Shop, The Card Game, The Challengers, below). |
| **The Coconut Shack** (the bar: open-air under a tall thatch roof, umbrellas and deck chairs out front) | Coco | Sells Bartenders (only) the island's ingredients: **Absinthe**, **Coconut Cream**, **Grenadine**, **Blue Curaçao**, and in a Drinks tab three plain tiki drinks: Piña Colada, Mai Tai, Bahama Mama (special NPC prices: `NpcShops.ISLAND_BAR`, +50%). |
| **The Lucky Shell** (the casino: art deco, a lit marquee, a great scallop shell on top) | | Ten slot machines, and the jackpot sign over the stage. |
| **The Friendly Mart: Daisy's Island Mart** (a little island shopping shack: bamboo walls, a thatch roof, a yellow-and-white striped awning over an open shop front, daisy window boxes, tiki torches on the porch; the first big grocery is `IslandBuildings.bigMart`: `/admin friendsville rebuild mart [confirm]` swaps a standing one for the shack in the same spot and moves Daisy, taking down only blocks still as it built them) | Daisy | The Friendship Token shop. |
| **Three cottages** (Coral, Sandy, Old Marlin: pastel timber frames, gable roofs, shutters, porches, front gardens; Old Marlin's has a smoking chimney) | Coral, Sandy, Old Marlin (on their porches) | Each wants something different every day. |
| **Salty's Bait & Tackle** (the fish hut) | Salty | Friendsville's Fisherman: buys the island's fish and Island Postcards, mounts them on plaques, keeps Salty's Logbook (below). |

## The Card Shop (`cards/`; `client/PackScreen`, `client/CardArt`, `client/CardViewScreen`)

Shellby sells **booster packs** of Friendsville trading cards (right-click him: an NPC shop, `NpcShops.ISLAND_CARDS`,
a special NPC: `NpcPricing.specialNpcPrice`, +50%, `townNpcPriceMultiplier` never touches it: a pack costs **6 gold**, an End Stone pack **7**; a box is 12 packs' price, 72 and 84). The **Base Set**'s from the start; **Miner Glory**'s and **End Stone**'s once
you've beaten the challengers: every set's packs and boxes are always listed, greyed out with LOCKED (hover: what
unlocks it) until THAT player has unlocked them (`NpcShopMenu.locked`; the menu syncs the player's ladder bits as its
last data slot; the server won't sell a locked one; The Challengers, below). Each set
also comes as a **booster box** (`CardItems.Box`, `ModItems.CARD_BOX_...`): 12 packs for 12 packs' price. Shellby restocks ONCE A DAY (at the start of each calendar day; `NpcStock.daily`), for the whole server: 12 packs and 1 box of each set (and his tables) a day;
right-click it and the 12 packs go in your inventory. Icons by `tools/make_cards.ps1` (`DrawBoxIcon`; `make_cards.ps1 packs`
redraws just the packs and boxes). **Right-click a pack** and it comes up sealed on the pack-opening screen; **nothing is used up until you tear it**
(Esc before that: the pack stays as it was). Torn open, the screen asks the server (`network/CardPackRipPacket`,
`CardItems.rip`: the pack must still be in that hand), which uses it up, rolls the cards and puts them in your
inventory, **each card its own item**, and sends them back to the screen:
(While the pack is still sealed, its top-left corner shows the **pull rates**, small (1.75 thirds of text size: `PackScreen.ODDS_SCALE`; gone once it tears open): each rarity's chance of at least one in the pack, worked out
from the real odds by `TradingCard.CardSet.packOdds` (Common 93%, Uncommon 84%, Rare 57%, Epic 5.4%, Secret Rare 1%
where the set has any), and how often an Epic or Secret Rare comes numbered (`Serial.ODDS`: /25 8%, /10 4%, /5 2%, 1/1 0.5%).)

1. the sealed foil pack, bobbing: **drag across its crimped top** to tear it open (the tear follows you; Space works too);
2. the strip flies off, the pack drops away, and the cards rise out of it face down;
3. one card at a time, big in the middle with the others either side: each **flips over** the first time you come to
   it. Slide through with the arrow keys, A / D, the scroll wheel, or by clicking the cards either side. Done (or Esc).
   The rarer, the bigger the show: an Uncommon flips with a little green burst. A **Rare** builds up first (it
   trembles, glows blue and pulls in sparks, two rising chimes), then bursts: a flash, shockwaves, sparks, firework
   and level-up sounds, a **RARE!** banner; blue light rays turn behind it while you look at it. An **Epic** builds up
   longer: the screen darkens, the card shakes harder and harder and rises, a heartbeat drum quickens, purple
   lightning flickers, gold and purple sparks spiral in; then a gold flash, the screen shakes, shockwaves, a burst of
   sparks and confetti, the Totem of Undying, thunder and a fanfare, a bouncing **EPIC PULL** banner; rainbow-gold
   rays turn behind it and confetti rains down.

**Right-click a card** to look at it close up. A card shows its name, its Nether cost (blue soul fire, top right), its
art (its mob's head, or the block, in 3D, drawn from the game's own textures), a unit's attack and hearts (sword and heart badges at the
bottom of the art), its kind (Hostile / Passive / Neutral Unit, Item, Spell) and number, its ability, a flavour
line, the set's mark and its rarity's mark. What they do in the game: The Card Game, below.

- **The Base Set** (`TradingCard`, 49 cards and 3 Secret Rares past them, 4 to a pack, no card twice in a pack): Zombie, Husk, Drowned, Skeleton,
  Stray, Creeper, Spider, Enderman, Slime, Witch, Blaze, Ghast, Piglin, Pillager, Pig, Cow, Sheep, Chicken, Iron
  Golem, Chest, Ender Chest, Shulker Box, TNT, Crafting Table, and the spells Potion of Healing, Splash Harming,
  Potion of Strength, Potion of Swiftness (their art: the potion items, drawn flat).
- **The card gallery:** `tools/make_card_gallery.ps1` reads every card from `TradingCard.java`, takes its face from
  `textures/gui/cards/` and writes `tools/card_gallery.html`, a web page of the whole set (filter by kind and rarity,
  search, sort, click a card to zoom in, plus the set's numbers and Nether curve). Run it again after changing cards.
- **Rarities** (`CardRarity`): **Common** (silver rim, a dot), **Uncommon** (green, a diamond), **Rare** (blue, a
  star), **Epic** (purple, a gold-edged star). The Base Set is 19 Common, 9 Uncommon (Witch, Blaze, Ghast,
  Enderman, Piglin, Iron Golem, Ender Chest, Shulker Box, Potion of Swiftness), 16 Rare and 5 Epic (Steve, Weeping Shrine, Herobrine, Ender Dragon, Chad-Steve; 8-bit pixelated); a token (the
  Vex, `TradingCard.isToken`) is summoned in games only: no set, no item. Rares and Epics shine in game (`CardArt.shine`). Epics are
  made from the user's art: put it in `tools/epic_art/`, give the card `epic` and a `crop` in `make_cards.ps1`. **No two
  cards may look alike** (the user's pick, 2026-12-13: the big head alone, no items round it): cards sharing a mob get
  their own head (`fx` in `make_cards.ps1`'s `$restyle` table, `FxTex`: recolour, cracks, broken chunks, moss,
  glowing eyes, a mask, an eyepatch, a scar, a bandage, cheeks), a Common keeps the plain background (a custom dark sky made Commons look Rare); and only cards that would still look like another (the
  potion bottles, the shared heads) get a half see-through round patch behind the icon (`bg`, `BgPatch`: flames, frost,
  bubbles, void, lightning, gold, smoke, spores, sparks, hearts, water, leaves, stars, runes; `$patchAlpha`); also
  `tilt` (degrees), their own `sky = @(top, bottom)`, or a see-through copy (the Copycat). `make_cards.ps1 samples`
  tries looks without touching the real cards (`tools/card_samples`). A card's name, its
  tooltip, its icon's edge and its glow and sound when revealed all follow its rarity.
- **A pack** (`CardSet.roll`, `SLOTS`): 4 cards, revealed in slot order, each slot a little better than the one before:
  slot 1 Common 70% / Uncommon 30%; slot 2 Common 55% / Uncommon 35% / Rare 9.5% / Epic 0.5%; slot 3 Common 38% / Uncommon 40% /
  Rare 21% / Epic 1%; slot 4 (anything) Common 15% / Uncommon 40% / Rare 40% / Epic 4% / Secret Rare 1% / Ultra Rare 0.1% (Common 14.9%). No card twice in a pack (a rarity with
  none left falls back to the one below).
- **Secret Rares (SSPs)** (`CardRarity.SECRET`, `TradingCard.Kind.ART`): art cards, to collect, **never played** (not in
  a deck, `TradingCard.isArt`; Shellby's deck skips them). Numbered past the set: The Burning Skull 050/049, Overworld
  Sunset 051/049, The Miner 052/049 (the set's total leaves them out). **One pack in 100 (1%, the last
  slot's Secret column in `CardSet.SLOTS`, taken from its Rare odds; a set with no Secret Rares gives a Rare instead)** has one as its last card. Made from the user's art, barely touched (`bits = 32`, `secret` in
  `make_cards.ps1`, `DrawSecret`): the art fills the card in a rainbow prism frame, a slim name plate, a "SECRET RARE"
  ribbon, its flavour and number in a dark band. Revealed with an even longer build-up and a rainbow "SECRET RARE"
  banner; every one pulled is announced to the server.
- **Ultra Rares** (`CardRarity.ULTRA`, `TradingCard.Kind.ART`, `CardRarity.pastSet`): art cards like the Secret Rares (never
  played, numbered past the set after them), far rarer: **one pack in 1000 (0.1%, the last slot's Ultra column in
  `CardSet.SLOTS`, taken from its Common odds; a set with none gives a Rare instead)**. So far only End Stone has one:
  **Time Forgotten** (the user's art: melted diamond pickaxes, `ultra` in `make_cards.ps1`: an amber, sand-gold and
  sea-glass foil, an amber star, an "ULTRA RARE" ribbon). Revealed with the longest build-up, an amber flash and an
  "ULTRA RARE / ONE PACK IN A THOUSAND" banner; announced to the server. Not in the Legendary Pack. Shellby buys one
  back for **1,000 gold**; numbered /25 2,000, /10 3,000, /5 5,000, 1/1 10,000 (`Serial.sellPrice`). At 7 gold a pack,
  pulling one costs about 7,000 gold of packs on average, so selling it back never pays for the packs.
- **The Legendary Pack** (`ModItems.CARD_PACK_LEGENDARY`, `cards/CardItems.LegendaryPack`): **never sold at the Card Shop**.
  **2 cards**, each one on its own **Rare 50% / Epic 40% / Secret Rare 10%** (`CardItems.LEGENDARY_ODDS`), from any of
  the sets (unlocked or not), no card twice. Its Epics and Secret Rares roll numbered like any pack's (below). Black
  foil to gold with gold crimps, the Elder Guardian, the Void Walker and the Warden on it (`make_cards.ps1 legendary`:
  `gui/cards/pack_legendary.png`, `item/card_pack_legendary.png`); the pack screen shows its own name and odds. Where
  it comes from: a **Sunken Tiki Chest** (33%), the **Sand Crab** (25%), the **Megalodon** (10%), **3 for filling Salty's Logbook**, and one day in 200
  **Daisy's Friendly Mart** (15 tokens, one for the whole server).
- **Numbered cards** (`cards/Serial`, `cards/SerialPool`; Epics, Secret and Ultra Rares): every one pulled
  rolls 8% **Silver /25**, 4% **Diamond /10**, 2% **Molten /5**, 0.5% **Gold 1/1** (else a plain one). Each card has
  exactly 25, 10, 5 and 1 of them, **for the whole server, ever** (`SerialPool`, saved with the world): a pull takes
  the lowest number still free ("4/25"); the odds never change, so a tier that's all out gives a plain card. A
  numbered card is its own item (its serial on it, `ModComponents.CARD_SERIAL`, stack of 1, enchanted shine): it
  never stacks. Its serial goes **back in the pool** when it's sold to Shellby or destroyed on the ground (lava,
  fire, cactus, explosion, the void, despawned: `SerialPool.onLeave`, said to the server for a /5 or 1/1). Looks
  (`make_cards.ps1 DrawEpic` with `$tier`, `textures/gui/cards/tiers/<id>_<tier>.png`, the serial plate blank: the
  game writes the number on it, bottom right above the card's number): Silver a chrome frame and silver-toned art,
  Diamond ice-cyan with frost and glints, Molten black netherite with lava cracks and its art washed in fire, Gold
  the whole card gold. In game (`CardArt.aura/tierShine/sparkles`): a glow in the tier's colour (the /5's and the
  1/1's pulse), its own shine (silver soft, diamond a sharp quick glint, molten orange, gold broad and bright),
  diamond twinkles, embers rising off the /5, gold twinkles on the 1/1. The pack screen builds up longer for one
  (the 1/1 longest), bursts in its colour with its banner ("4/25 SILVER", "ONE OF ONE": THE ONLY ONE THERE IS), and a
  /5 or 1/1 pull is announced to the server. Its name and tooltip carry its serial; right-click shows it close up.
  `make_cards.ps1 tiers <id>` draws one card in every tier side by side; the gallery shows each Epic's and Secret
  Rare's numbered versions (click one), animated.
- **Your collection** (`cards/CardCollection`, `client/CardCollectionScreen`, `network/CardCollectionPacket`): his shop's
  **Collection** button (under Sell Cards). A tab per set with how many of it you have (e.g. 23/52); every card of the
  set in order: **a plain grey card with a "?" (none of its art) until you've pulled one**; once you have, its picture
  with its name, Nether, attack and hearts (or turns) on it. **Click one you have**: it big, with its rarity, set,
  number, kind, numbers, ability, keyword help and flavour beside it (like the card gallery page); click or Esc puts it back.
  Each player's own, kept for good (`ModAttachments.CARD_COLLECTION`, card ids): a card counts once it comes out of a
  pack you open (`CardItems.Pack`, `/admin cards pack`); opening the screen also counts the cards you're carrying.
  Esc or Back returns to the shop.
- **Selling back to Shellby** (`cards/CardSellMenu`, `client/CardSellScreen`, prices `cards/CardSellBack`; `/price` on a card in your hand shows it, no trip to the shop needed): his shop's
  **Sell Cards** button (right of the shop) opens a sell screen: 27 sell spots (cards only) over your inventory. Put in
  (or shift-click in) every card to sell, see the total, press **Sell Cards**: sold in bulk. **Back to Shop** returns;
  closing hands back what's left in the spots. (Right-clicking him with cards no longer sells.) Common 1 nugget, Uncommon 2, Rare 1 gold, Epic 30 gold, Secret Rare 100 gold, Ultra Rare 1,000 gold;
  numbered (`Serial.sellPrice`): an Epic /25 175 gold, /10 300, /5 550, 1/1 1,000; a Secret Rare /25 400, /10 700, /5 1,500,
  1/1 3,000; and its number goes back in the pool. (Not a shop price: it's what he pays.)
- **Admin:** `/admin cards pool <card>` (each tier's left and which numbers are out), `/admin cards give <card> <tier>`
  (the next free numbered copy), `/admin cards pack <card> [tier]` (a pack with that card last, to see a reveal).

## The Card Game (`cards/CardGame`, `cards/CardAbilities`, `cards/CardTableBlock`, `client/CardGameScreen`)

Played at a **Card Table** (a dark oak table with green felt; Shellby sells them, 5 gold fair, and admins place them in
his shop; breaks with an axe and drops itself). Right-click the table. **Who you play depends on the table**
(`CardGame.table`):
- **NPC tables:** a table within 4 blocks of Shellby or a challenger (the ones an admin puts in the Card Shop; only
  ops can place blocks in Friendsville) plays that NPC: Shellby, or the challenger in ladder order
  (`CardLadder.challenge`, as right-clicking them does).
- **Player vs Player:** every other table, any a player bought and put down. The first player to right-click it sits
  down and waits on a small screen (`client/CardTableWaitScreen`: their face, "Waiting for an opponent...", how long; they
  can't walk while it's open, **Esc gets up**: `CardGameActionPacket.GET_UP`), and everyone sees a little trading card
  bobbing over their head with "Waiting..." under it (`client/CardWaitIcon`, `network/CardWaitersPacket`); the next player to right-click it plays them (`CardGame.sit`; a third is told it's taken). Both use
  the cards in their own inventory and Deck Box Bag (the same deck rules). Each sees the table from their own side (every step is made
  twice: `CardGame.view`), the other's name and skin face on their plate (`CardGamePacket.rival`), and the captions
  name them both (`CardGame.mine/name/your`: in an NPC game the player is "you"). Esc, walking away, dying or logging
  out forfeits: the other player wins (the one who walked away or died sees the end on their screen). A turn whose
  screen stops answering ends on the server after its `turnSeconds` + 25 s; **running out of time 2 turns in a row
  forfeits** (`CardGame.MAX_TIMEOUTS`: the screen's own clock sends END_TURN with c = 1). Breaking the table ends its
  game, a draw (`CardGame.tableGone`). The card screen closes an open chest properly before it opens. No ladder wins or
  prizes from PvP. Walking away from a table you're waiting at gets you up. The self-test (`CardGame.selfTest`) plays
  half its games with both sides at random, so side 1's moves are tested too.

The rules run on the server
(`CardGame`); **what every card does is `CardAbilities`** (its keywords, what a spell aims at, and its hooks: when
played, when it dies, start of turn, an item's start of turn / when it breaks / extra unit spots): a new card's ability
goes there, its words in `TradingCard`. The screen only shows it and sends what you do (`CardGamePacket` steps that
play out one by one, `CardGameActionPacket`).

### The Card Tables (`cards/ThemedCardTableBlock`, `tools/make_card_mats.ps1`, `tools/make_card_tables.js`)

Besides the classic Card Table, Shellby sells seven **themed Card Tables** in his Tables section, and
they're a luxury: a player pays 500 gold for the Adventure table, 700 Bumblebee, 850
Sunset Cottage, 1000 Mossy Grotto, 1200 Sea Turtle, 1500 Moss Monster and 2000 for the Celestial Cathedral, the
most expensive (`NpcShops` lists their fair prices, those divided by 1.5). They all
play exactly the same; each has its **own play mat** behind the game screen (its picture, `textures/gui/cards/mat_<id>.png`,
the packet's `MAT` says which: `CardTableBlock.MATS`), its picture on its tabletop, and its **own 3D model** built
around it (a gothic sandstone-and-gold cathedral with spires and angel domes; a swimming turtle over a coral reef; an
overgrown stone arch with a waterfall and hanging vines; a furry moss monster with curling arms and an axolotl; a
timber cottage with flower boxes, lanterns and a smoking chimney; a crafting table on a grass block with a diamond
pickaxe and a creeper; a striped bumblebee with wings in cornflowers). They face whoever places them. A challenger's
game is played on the classic mat.
- The pictures are in `tools/mat_art/<id>.png`; `powershell -File tools/make_card_mats.ps1` makes the mats and the
  tabletops from them (wide pictures are cropped to fill; tall ones are shown whole over a blurred copy), with the
  game's overlay (the darker middle, the line across, the item rings). A new table: its picture there, its id at the
  end of `CardTableBlock.MATS`, a block in `ModBlocks`/`ModItems`, its model in `make_card_tables.js` (run with node;
  it also writes the blockstate, item, loot table, axe tag and name), an offer in `NpcShops`.
- Some of the pictures are other people's art (signed artists, Mojang's poster): fine on a private server; swap them
  for owned art before publishing the mod.

**The cards** (`TradingCard`): every card costs **Nether** to play (the blue soul fire, top right).
- **Units** (hostile and neutral mobs) fight: attack (the sword, bottom left) and **hearts** (the heart, bottom right).
- **Passive Units** (Pig, Cow, Sheep, Chicken) never attack, but help (hearts only). Because they never attack, each costs 1 Nether less than a fighting unit would (never below 1).
- **Items** (the blocks) go in an **item spot** and stand there for their **turns** (the clock): one comes off at the
  start of each of your turns, at none it breaks. No hearts: they can't be attacked, but some cards destroy them.
- **Spells** (the potions) are cast by dropping them on what they need (the table, or a unit) and are gone.
- Keywords: **Guard** (must be attacked first; a steel border and a shield), **Ranged** (takes no damage back when it
  attacks; a bow), **Quick** (never asleep; a feather), **Frozen** (can't attack its next turn; iced over), **Death Knell** (happens when it dies; Creeper, Slime, Pig, Charged Creeper, the Jockeys), **Silenced** (`Unit.silenced`, `Unit.ability()`: its own keywords (Guard, Ranged, Quick...), its effects (start/end of turn, while it stands, when attacked), its Death Knell and its Respawn are gone for good, and so are Netherite, Trample, Withered and Poison on it; a Trapped Chest's meal is lost; its attack and hearts stay; a grey-violet hush and an "S" mark on it).

| Card | Nether | Attack/Hearts | Ability |
|---|---|---|---|
| Zombie | 2 | 2/3 | Guard |
| Husk | 2 | 2/3 | A unit it attacks loses 1 attack |
| Drowned | 3 | 3/3 | When played: 1 damage to a random enemy |
| Skeleton | 2 | 2/2 | Ranged |
| Stray | 3 | 2/3 | Ranged; a unit it attacks is Frozen |
| Creeper | 3 | 3/2 | Death Knell: 2 damage to EVERY unit, its own side too |
| Spider | 1 | 2/1 | Quick |
| Enderman | 4 | 4/4 | Quick |
| Slime | 2 | 1/3 | Death Knell: a 1/1 Small Slime takes its place |
| Witch | 4 | 3/4 | When played: 1 damage to every enemy unit |
| Blaze | 4 | 3/3 | Ranged; when played: 1 damage to a random enemy, three times |
| Ghast | 5 | 4/4 | When played: 4 damage to the enemy player |
| Piglin | 3 | 3/4 | When played: draw a card |
| Pillager | 3 | 3/3 | Ranged; when played: destroy a random enemy item |
| Pig | 1 | -/3 | Passive; Death Knell: heal your player 3 hearts |
| Cow | 1 | -/4 | Passive; start of your turn: heal your player 2 hearts |
| Sheep | 1 | -/5 | Passive; Guard |
| Chicken | 1 | -/2 | Passive; start of your turn: 1 damage to a random enemy |
| Iron Golem | 6 | 5/8 | Guard |
| Chest | 2 | item, 3 turns | +1 unit spot while it stands; when placed: draw a card |
| Ender Chest | 3 | item, 3 turns | Start of your turn: draw a card |
| Shulker Box | 2 | item, 3 turns | +1 unit spot while it stands; start of your turn: a random unit of yours +1 heart |
| TNT | 3 | item, 1 turn | When its fuse runs out: 3 damage to EVERY unit (destroyed first: it doesn't go off) |
| Crafting Table | 3 | item, 3 turns | Units you play while it stands get +1 attack and +1 heart |
| Potion of Healing | 2 | spell | Heal all your units 2 hearts (drop it on the table) |
| Splash Harming | 2 | spell | 3 damage to a unit (any) |
| Potion of Strength | 1 | spell | A unit of yours +2 attack |
| Potion of Swiftness | 2 | spell | A unit of yours can attack again this turn, even a new one |
| **Rares** (blue foil frame, night sky, holographic shine) | | | |
| Spider Jockey | 4 | 3/3 | Quick; Ranged; Death Knell: its Spider (2/1) stays behind |
| Chicken Jockey | 2 | 2/1 | Quick; Death Knell: its Chicken stays behind |
| Wither Skeleton | 5 | 4/5 | A unit it attacks is Withered (1 damage at the start of each of its turns, for good) |
| Evoker | 5 | 2/4 | When played: two 1/1 Quick Vexes (tokens) beside it; start of your turn: Fangs, 2 damage to a random enemy |
| Ravager | 6 | 6/4 | Trample (damage past a unit's hearts hits its player); when played: destroy a random enemy item |
| Piglin Brute | 4 | 4/4 | Rage: +1 attack each time it's hurt and lives; can't be Frozen |
| Elder Guardian | 7 | 5/7 | Guard; when played: every enemy unit loses 1 attack ("-1 atk") |
| Snow Golem | 2 | 1/3 | Ranged; a unit it attacks is Frozen (snowballs) |
| Mooshroom | 2 | -/5 | Passive; start of your turn: heal your player 2 and a random unit of yours 2 |
| Totem of Undying | 3 | item, 3 turns | The first unit of yours that would die lives on 1 heart instead; then it's used up |
| Beacon | 5 | item, 4 turns | Your units +1 attack while it stands; start of your turn: heal your units 2 |
| Respawn Anchor | 4 | item, 3 turns | When a unit of yours dies: it comes back with 1 heart (if there's room); then it's used up |
| Enchanted Golden Apple | 4 | spell | A unit of yours +3 attack and +3 hearts, and you heal 4 |
| Lingering Poison | 3 | spell | Every enemy unit Poisoned: 1 damage at the start of its next 3 turns |
| Netherite Sword | 3 | spell | A unit of yours +3 attack for good, and it can attack past Guards |
| **Epics** (the user's art, pixelated full art: `tools/epic_art/`, `DrawEpic`; gold and purple frame, gold shine) | | | |
| Steve | 7 | 5/4 | Respawn: the first time he'd die he gets back up with 1 heart; when played: destroy every enemy item and draw a card |
| Weeping Shrine | 6 | item, 4 turns | End of your turn: heal your hero 5 and each of your units 2; when its time runs out: a flood, 2 damage to every enemy unit (destroyed first: no flood) |
| Herobrine | 6 | spell | Erase an enemy unit: not killed or hurt, just gone (no Death Knell; no Respawn, Totem or Respawn Anchor saves it; a Creaking too; Chad-Steve's Payback never fires), then heal your hero that unit's Nether cost |
| Ender Dragon | 10 | 7/9 | Quick; when played: Dragon's Breath, 3 damage to every enemy unit and 3 to the enemy player |
| Chad-Steve | 6 | 3/8 | Guard; Payback: whatever damage he takes, the enemy hero takes too |
| Charged Creeper (a Rare made an Epic; art: its 3D model, `make_cards.ps1 model charged_creeper`, until the user sends art) | 5 | 3/3 | Death Knell: 4 damage to EVERY unit, its own side too, and 3 to both players |
| **Rares added later** (Death Knell; numbered after the Epics, 050-052, before the Secret Rares) | | | |
| Phantom | 4 | 3/2 | Quick; Death Knell: heal your player 4 |
| Skeleton Horse | 3 | 2/3 | Quick; Death Knell: a Skeleton joins your side |
| Guardian | 5 | 3/5 | Guard; Death Knell: every enemy unit loses 1 attack |
| Sculk Horror (Epic, the user's art) | 4 | 1/9 | While it's on your side, your units' Death Knells happen twice (`CardGame.hasUnit`) |
| Guardian's Trove (Epic, the user's art; numbered after the Sculk Horror, before the Secret Rares) | 1 | 1/1 | When played: every Nether you have left goes into it, +1/+1 each (play it with 7 Nether: a 7/7); an enemy unit that attacks it loses 1 attack first, for good |
| Fireball (Epic spell, the user's art) | 5 | spell | 8 damage to an enemy unit; what that unit didn't need burns on into the unit to its right, then the next, wrapping round to its left at the end of the row, until all 8 is spent (left over after the whole row: wasted; the Creaking stops it) |
| **Rares added with the Silence** | | | |
| Falling Dripstone | 2 | spell | Destroy a unit (either side) with 3 attack or less (`CardAbilities.maxAttack`) |
| Nether Silence | 3 | spell | Silence an enemy unit (`CardGame.silence`, below) |
| Parched Colossus | 10 | 13/13 | When played: -1/-1 for each other card in your hand (counted once, when it's played) |
| **Epics added 2026-12-13** (the user's art, `tools/epic_art/`) | | | |
| Volcano | 6 | item, 2 turns | End of your turn (the one it's played on too): 1 damage to EVERY unit, both sides; the start of your third turn it breaks and blows its top: 4 to every unit, clearing the table (destroyed early: no eruption) |
| Herobrine's Shadow | 4 | spell | Casts a copy of the last spell your opponent cast this game, for free (only the 4 for the Shadow); can't be cast before they've cast one; aimed like that spell (`CardGame.rules`); a Shadow never copies a Shadow |
| Raging Charles (a Steve-like skin) | 5 | 5/4 | Rampage: every time he kills a unit (attacking, or hitting back while he survives) a random non-Epic spell goes into your hand (`CardGame.rampage`; lost if the hand is full) |
| **Added 2026-12-13 for aggro, Ranged and Passive decks** (heads from the vanilla textures) | | | |
| Flint and Steel | 1 | spell | 2 damage to the enemy player |
| Fox | 2 | 2/1 | Sneaky: attacks past Guards (`Unit.pierces`) |
| Shepherd (Uncommon) | 3 | 2/3 | Leader: your Passive units +2 hearts (see **Leaders** below) |
| Fletcher (Rare) | 3 | 1/3 | Leader: your Ranged units +1/+1 |
| Raid Captain (Epic; the user's art, `tools/epic_art/raid_captain.png`) | 5 | 4/4 | Leader: your other units +1/+1. His own animations (`EpicFx`: the burning village, the raid horn, a volley of bolts, his banner; Bad Omen's war horn; an axe chop and a bolt when he attacks) |

**Set 2, Miner Glory** (`CardSet.MINER_GLORY`, the cards from `SILVERFISH` on in `TradingCard`; set mark a pickaxe; 14
Common, 9 Uncommon, 13 Rare, 9 Epic; card draw at every rarity, many end-of-turn effects). Their words are in
`TradingCard` and the gallery (`tools/card_gallery.html`, which has a set toggle). Working so far: their keywords
(Guard: Armadillo, Polar Bear, Creaking, Guardian; Ranged: Bogged; Quick: Silverfish, Breeze; Rage:
Zoglin); the Breeze's Wind Charge (when played: a random enemy unit back to its owner's hand); end of turn (the
`unitTurnEnd` hook): Sniffer and Gentle Enderman draw, Copper Golem draws with 2 or fewer in hand, Glow Squid heals 2;
the Death Knell Rares: Magma Cube (two 1/1 Small Magma Cubes), Allay (draw 2), Creaking Heart (item, 3 turns: start of
turn heal a unit 2; runs out: a 3/3 Creaking). Its Epics (the user's art in `tools/epic_art/`):

| Epic | Nether | Attack/Hearts | Ability |
|---|---|---|---|
| The Wither | 6 | 3/3 | When played: 3 damage to 3 different random enemy units |
| Pigbat | 2 | 2/1 | Death Knell: +2 Nether this turn |
| Old Creeper | 6 | 1/8 | Deadly: a unit it hits dies, and so does one that attacks it up close (not Ranged) |
| Mountain Goat | 4 | -/9 | Passive; end of your turn: heal your player 3 and draw a card |
| Bring the Night | 6 | spell | Fill your empty unit spots with random Base Set Hostile Commons |
| Gentle Enderman | 3 | 1/3 | When played: draw a card; end of your turn: draw a card |
| Sword in the Stone | 5 | item, 3 turns | While it stands, your units' "When played" happens twice (`CardGame` play) |
| Home Sweet Home | 3 | item, 3 turns | Your Passive units +4 attack and can attack while it stands (`Unit.homed`) |
| Unbroken Oak | 8 | 5/10 | Guard; can't be targeted by spells (`CardAbilities.spellProof`: no spell can be cast on it; random hits and every-unit spells still reach it) |
| Zombified Piglin (Rare) | 7 | 8/4 | Whatever attacks it takes 2 damage first; if that kills it, the attack never lands |
| Sculk Shrieker (Rare) | 3 | item, 2 turns | End of your turn: Silence a random enemy unit that isn't already |
| Plague Villager (Rare) | 9 | 7/7 | When played: destroy every unit with 2 attack or less, both sides |
| The Lost Miner (Epic) | 7 | 2/2 | When played: the top 3 cards of your deck come up; pick one to PLAY for free, one to DRAW, the last is discarded. Only 2 left: play one, draw the other; 1: it's played; none: nothing. Out of time: picked at random (see **Picks** below) |
| Endless Minecart (Epic) | 5 | item, 3 turns | The start of each of your turns: 3 random units come up (not from your deck: any set's non-Epic units, an Epic 1 time in 20 per card, never a Secret/Ultra Rare); keep one in your hand (full hand: it rolls away) |
| Lightning Strike (Uncommon) | 2 | spell | 3 damage to an enemy unit or the enemy player (drop it on their name: `Target.ENEMY`) |
| Zombie Horse (Uncommon) | 5 | 5/4 | Trample |
| Farmer (Uncommon) | 3 | 2/3 | A Passive unit of his side dies (not erased, not Small): draw a card (one per Farmer) |
| Bell (Rare) | 5 | item, 2 turns | End of your turn: +1 attack for each unit you have, one at a time to a random fighter (not Passive ones, unless Home Sweet Home) |

Its **Secret Rares** (the user's art, numbered past the set): The End Awaits, Into the Deep, Note Block Kid (names are Claude's; The Key Keeper was taken out, 2026-12-13: its art is still in tools/epic_art).

All of Miner Glory's abilities work: Bat and Goat (when played), Cave Spider and Bogged (Poison, 3 turns), Axolotl
(Play Dead: first death lives on 1 heart, `Unit.respawned`), Hoglin and Zoglin (Trample), Warden (5 to the strongest
enemy unit), Creaking (spell-proof: `CardGame.casting` while a spell resolves, not its deaths' Death Knells), the spells
(Strip Mine, Coal, Raw Iron, Smelt, Cave-In, Lucky Find, Diamonds, Efficiency Pickaxe), the items (Torch and Heavy Core
auras: `Unit.torched`/`cored`, `CardAbilities.auras`; Rail makes played units Quick; Furnace, Campfire and the two
spawners at the end of your turn; Chest Minecart +1 spot and draws 2 when it runs out; Anvil 5 to the strongest enemy
unit when it runs out; Heavy Core 3 to every enemy unit when it runs out). No card is just a worse copy of another: the **Silverfish** (1, 1/1 Quick) also chews a random enemy item, 1 turn
off it (at none it runs out, its time-up effect and all); the **Efficiency Pickaxe** is +2 attack and Trample
(`Unit.trample`), not the Netherite Sword's +3 and past Guards; the **Chorus Plant** (End Stone) leaves 2 Chorus
Fruits in your hand when its time runs out, so it's more than an Ender Chest. Freezing goes through `CardGame.freeze`
(a Piglin Brute can't be; a unit Frozen in its own turn stays Frozen through its next). A unit changing sides (Ender
Snatch) drops the old side's item bonuses and gets the new side's (`CardAbilities.changeSides`). Its packs: Shellby sells
them once you've beaten Booster Bobby and Holo Holly (The Challengers, below).

**Testing:** `cards/CardTests` (`card_game_fuzz`) plays 1500 random games with decks from every set, one side at
random (every card, any target) and Shellby on the other, and fails on a crash or a broken table (`CardGame.broken`:
a dead unit left standing, more than 10 cards in hand, an item with no turns left...) and if any card never got played. `card_challenger_decks` checks every challenger's deck is legal (32 cards,
no more than 3 of a card).

**Set 3, End Stone** (`CardSet.END_STONE`, the cards from `ENDERMITE` on in `TradingCard`; set mark an End Stone
block; 14 Common, 9 Uncommon, 14 Rare, 9 Epic, 3 Secret Rares, 1 Ultra Rare; tech and meta: stealing, recycling, tutoring, paying hearts for cards,
Death Knells). Every ability works (`CardAbilities` / `CardGame`). Shellby's deck is still Base Set only, but the
Wandering Trader and the Ender Chest Heist can hand him End Stone cards: he plays the easy spells (`consider`).

| Card | Rarity | Nether | Attack/Hearts | Ability |
|---|---|---|---|---|
| Endermite | C | 1 | 1/2 | When played: a random enemy unit -1 attack |
| Drunk Creeper | C | 3 | 3/3 | Death Knell: 3 damage to a random unit, either side |
| Shulker | C | 2 | 1/4 | Guard |
| Void Walker | C | 2 | 2/2 | Death Knell: draw a card |
| Lost Villager | C | 1 | 0/4 | Passive; Death Knell: heal your player 4 |
| Scrapper | C | 4 | 3/4 | When played: destroy one of your items for +2/+2 |
| Potion of Leaping | C | 1 | spell | An asleep unit of yours can attack now |
| Chorus Fruit | C | 1 | spell | A unit of yours back to your hand |
| Ender Pearl | C | 3 | spell | Draw 2; your player takes 2 |
| Eye of Ender | C | 2 | spell | Draw 1; another if your hand is smaller than the enemy's |
| Splash Potion of Regeneration | C | 3 | spell | Heal your units 3 |
| Golden Carrot Feast | C | 4 | spell | Heal your player 12 |
| End Rod | C | 1 | item, 3 turns | Units you play get +1 heart (`unitPlayed`) |
| Purpur Pillar | C | 2 | item, 3 turns | Start of your turn: your weakest unit +1 heart |
| Pillager Scout | U | 3 | 2/3 | When played: destroy a random enemy item |
| Shulker Sentry | U | 5 | 3/6 | Guard; Death Knell: Freeze a random enemy unit |
| Copycat | U | 4 | 1/1 | When played: copies a random enemy unit's attack and hearts |
| Tsunami | U | 5 | spell | 3 to every unit |
| Milk Bucket | U | 2 | spell | Clear Poison, Wither, Frozen from your units; heal them 2 |
| Levitation | U | 2 | spell | Freeze an enemy unit; draw 1 |
| Elytra | U | 2 | spell | A unit of yours +2 attack and can attack now |
| End Crystal | U | 3 | item, 3 turns | Start of your turn: heal your player 3 |
| Bed | U | 3 | item, 3 turns | Enemy units enter asleep, even Quick ones (`play` and `summon`) |
| Piglin Thief | R | 3 | 2/3 | When played: your player takes 2; steal a random enemy item costing 3 or less (keeps its turns; needs a free spot) |
| Vampire Bat | R | 4 | 3/3 | Lifesteal: its attack damage heals your player (`attack`) |
| Wandering Trader | R | 4 | 2/4 | When played: swap a random card between the hands |
| Mad Brewer | R | 5 | 3/5 | When played: a random spell from your deck into your hand |
| Dragon Egg | R | 4 | item, 3 turns | Runs out (not destroyed): hatches a random unit costing 5+ |
| Void | R | 6 | spell | Destroy every unit with 3 or less attack, both sides |
| Dragon's Breath | R | 6 | spell | 4 to an enemy unit, 2 to the units beside it |
| Endermite Swarm | R | 4 | spell | Three 1/1 Quick Endermites (asleep if the enemy has a Bed) |
| Ender Chest Heist | R | 3 | spell | Your player takes 3; draw from your deck AND take the top of the enemy's |
| Undying Captain | Epic | 6 | 5/5 | Death Knell: back to your hand |
| Llama Caravan | Epic | 6 | 3/5 | Guard; when played: two 1/2 Small Llama Caravans; end of your turn: each Llama spits 2 at a random enemy unit |
| Skeleton Trap | Epic | 7 | spell | 3 to the enemy player; Skeleton Horses and Skeletons fill your empty spots (up to 4), Quick |
| Busy Bee | Epic | 3 | 0/5 | Passive; end of your turn: heal your units 2 and your player 2; Death Knell: 4 to a random enemy unit |
| Night Runner | Epic | 6 | 1/1 | Quick; when played: two Creepers join your side, Quick too (asleep if the enemy has a Bed) |
| Ender Snatch | Epic | 7 | spell | Take control of an enemy unit (asleep this turn; can't be cast with a full side; Beacon/Home Sweet Home bonuses stay behind) |
| Cursed Tome | Epic | 4 | item, 3 turns | Start of your turn: Wither a random enemy unit and draw a card |
| End City Looter | R | 4 | 3/3 | When played: a random item from your deck into your hand |
| Chorus Plant | R | 4 | item, 3 turns | Start of your turn: draw a card. When its time runs out: 2 Chorus Fruits go into your hand |
| Gravity Flip | R | 4 | spell | Every unit swaps attack and hearts; 0 attack: it dies |
| Exile to the End | R | 5 | spell | Destroy an enemy unit; its owner draws a card |
| Echo Shard | R | 3 | spell | Copy a random card from the enemy's hand into yours |
| Trapped Chest | Epic | 7 | 2/3 | When played: pick an enemy unit; it eats it (off the table, no Death Knell) and gains its attack and hearts. When it dies, that unit goes back to its owner, fresh and asleep (lost if their row is full); after 3 of the chest's owner's turns it's swallowed for good (`Unit.swallowed`). While something's inside, a clock on the chest counts down its turns left (red and ticking on the last; `CardGamePacket.SWALLOW_SHIFT` carries it in the unit's flags). Placed on the end of your row; on the screen you click it, then the unit it eats. The user's art: a mimic chest, its mouth a green vortex |
| Mace Slam | R | 4 | spell | Destroy an enemy unit with 5 attack or less |
| Alpha Wolf | R | 6 | 5/4 | Quick. When played: your other units +1 attack |
| Alex | R | 8 | 6/7 | When played: draw 2 cards |
| Ghast Mother | Epic | 9 | 4/10 | **Flying**: only Ranged units can attack her (spells still can), and they deal her double damage. End of your turn: a fireball tear, 2 damage to a random enemy unit |
| Warden's Heartbeat | Epic | 6 | spell | Only if your opponent played 2 or more cards on their last turn: destroy their strongest unit (most attack, then most hearts; one spells can't target is skipped) |
| Killer Bunny | Common | 3 | 4/2 | Trample |
| Breeding | Uncommon | 2 | spell | A fresh copy of a Passive unit of yours joins beside it (needs a free spot) |
| Illusioner | Rare | 5 | 3/4 | Ranged. When played: two 2/1 Small Illusioners, Ranged too (Small: no Death Knell of their own) |
| Hawkeye Wither | Epic | 6 | 5/5 | Ranged. When played: 3 damage to the strongest enemy unit, and it's Withered (1 damage at the start of each of its turns, for good). Whatever he attacks is Withered too. The user's art (`tools/epic_art/hawkeye_wither.png`); his own animations (`EpicFx`: the dark, the violet eye, the purple lightning, the bow drawn; the Wither Arrow) |

**Leaders** (Shepherd, Fletcher, Raid Captain; `CardAbilities.lift`, `auras`): when played, the units of their side that
fit get the bonus; so does every unit that joins that side while the leader stands (played, summoned, a Small one,
taken with Ender Snatch). The bonus is theirs for good (`Unit.ledAtk/ledHp`, kept when a summon sets its stats): the
leader dying doesn't take it back. A Silenced leader gives no more.

**Picks** (the Lost Miner, the Endless Minecart; `CardGame.Pick`): the cards come up over the table for that player only
(the other sees "X is picking..."), with the turn clock still running. The Miner: click the one to PLAY, then the one to
DRAW (click the PLAY one again, or right-click, to undo); the Minecart: click the one to keep. A card played off the
Miner that needs aiming (a targeted spell, the Trapped Chest...) asks for its target the same way; with nowhere to go
(a full row, no target) it goes into the hand. If the turn ends first, every open pick is made at random. Shellby picks
at once, and well; the self-test plays every third game through these screens with random (and wrong) clicks.

The Epics are the user's art (`tools/epic_art/`). Its **Secret Rares** (the user's art): Technoblade Never Dies,
The Chicken King, Street Art Jockey. Its **Ultra Rare**: Time Forgotten (above).

Its packs: Shellby sells them once you've beaten Netdeck Nigel and Grandmaster Sleeves (The Challengers, below).

**A game:**
- **Your deck** is every trading card in your inventory and in the bag on your back (a Deck Box Bag holds 25: `CardGame.deckOf`) (at least 25, at most 40: with more, put some away first). Playing never costs you a card.
  **At most 3 of the same card** (`CardGame.MAX_COPIES`): numbered ones (/25, /10, /5, 1/1) count as that card too, so
  2 Chad-Steves and 2 Chad-Steve /25s is 4, too many. Shellby's deck (and every challenger's) is 32 cards, under the same rule.
- **First, you VS them** (`CardGameScreen.drawVersus`): both faces and names slide in from the sides, a big "VS"
  punches in between (your skin's face, theirs or the NPC's). Then **an arrow spins** to pick who goes first: pointing
  up, them; down, you. **Both start with 4 cards** (`CardGame.START_HAND`), the decks shuffled.
- Both start on **30 hearts**. Every turn you **draw a card** (hand of 10 at most: more are lost; deck empty: Fatigue,
  1 damage, then 2, then 3...) and your **Nether refills**: **2** on your first turn, then **1 more each turn** (2, 3,
  4... 10 at most). **Going second, your first turn gets 3 Nether** (3, 3, 4, 5...) **and an extra card** (2 drawn: `CardGame.secondNether`,
  `secondDraw`). Shellby vs Shellby (`CardTests` card_first_player_odds, 3000 games) put going first at ~62% with only the
  Nether; the extra card brings it to ~52%.
- **A turn timer that grows** (`CardGame.turnSeconds`, by how many turns you've had: `CardGamePacket.YOU_TURNS`): **35 s** your
  first turn, **45** your second, **50** your third, then **1:00** every turn after. It starts once Shellby's turn has played out on your screen,
  counts down just left of End Turn (red for the last 10), and ends your turn at 0 (`client/CardGameScreen.turnFrom`).
- **The table:** each side has **5 unit spots** (a Chest or Shulker Box adds one while it stands; if one breaks with
  the row full, the units stay but no more fit) and **2 item spots** on the left.
- **Your turn:** play cards for their Nether by dragging them (or clicking, then where): a unit into your row (where
  you drop it), an item into an empty item spot. A spell that needs a target is **cast first**: click (or drag) it and
  it goes up big beside the table saying CHOOSE A TARGET, what it can go on glows violet and a line follows the mouse;
  **click the target** (right-click or Esc puts it back, Esc doesn't leave then). A unit is **asleep** (Zzz)
  the turn it's played and wakes on your next turn (Quick units never sleep). Then **attack** with each awake unit
  once (they glow green): drag it onto Shellby's plate or one of his units (lit red; a Guard first). Two units hit
  each other (a Ranged one takes none back); a unit at 0 hearts is knocked out. Then **End Turn** (or Space).
- **Epic cards** each have their own show (`client/EpicFx`), drawn from what's on the card, on the table (no banner,
  no big card in the middle: played, it goes to its spot like any card; Shellby's still shows big on the left first).
  The blocks (Weeping Shrine, Sword in the Stone, Home Sweet Home, Cursed Tome) do theirs at their item spot:
  - **Entrance**: Pigbat: a flock of pink pigbats flaps in from both sides, swirls round its spot and dives in, a
    jackpot of spinning gold coins and nuggets bursting out. Steve: a grass block drops, a diamond pickaxe cracks it
    open, and he's inside (experience flying in). Chad-Steve: his shadow grows, he ground-pounds down (crater cracks,
    a comic POW, his white eyes flaring). The Charged Creeper: struck down by lightning. The Weeping Shrine: rain, the
    stone face rises out of the table, its eyes light and the tears burst out. The Ender Dragon: its silhouette flies
    across the whole screen, wings beating, then it dives in a purple blast. The Sculk Horror: sculk veins spread over
    the table, then a shriek of sonic rings. The Wither: small, glowing blue and shaking as soul sand is sucked in, then
    it explodes, its three skulls flying out. The Old Creeper: a giant Creeper face looms and shrinks into its spot. The
    Mountain Goat: a leap in out of a snow squall. The Gentle Enderman: a black void, a towering shadow Enderman rising
    out of it, poppy petals. The Sword in the Stone: a giant sword slams into the stone (cracks, a gold shockwave). Home
    Sweet Home: a cottage builds itself block by block, windows light, then it shrinks into the card. The Undying
    Captain: a Totem of Undying spins up big in the middle and pops. The Llama Caravan: three llamas in red carpets
    march in. The Busy Bee: flowers bloom along the table and the bee loops in on a dotted flight path. The Night Runner: sprints in on speed lines, two Creepers chasing. The Cursed Tome: an old book falls open, runes pour out, a
    green eye opens in its pages. The spells: Herobrine puts the lights out (two white eyes, glitches), Bring the
    Night brings stars, the moon and eyes opening all over the dark, Skeleton Trap a lightning storm, Ender Snatch
    black tendrils reaching in from the screen's edges and a red maw, Fireball the sky reddening and a fireball swelling out of a ring of fire.
  - **The newer Epics' own moments** (2026-12-13): Fireball's 8 roars over in an arc and bursts on the first unit, the fire leaping on down the row to each one it burns through, each left burning (`useFireball`). The Trapped Chest's gulp: a maw of fangs yawns over it, a green vortex inside, its tongue lashes across the table and drags the meal in; CHOMP, chomp, a burp of coins (`useGulp`); attacking, its jaws snap shut on the target. The Guardian's Trove's hoard: the Guardian's eye opens over it and the Nether streams in as gold and cyan shards, spiralling down into it (`useHoard`); attacking, its laser locks on and sears. The Unbroken Oak attacking: roots smash up out of the table round its target, leaves flying.
  - **The 2026-12-13 Epics** (`EpicFx` entryVolcano ... useCartRun): the Volcano cracks the table, a black mountain heaves up with lava down its face and ERUPTS (bombs, chunks, flames); on the table it smokes and spits embers, its every-unit hits are lava bombs arcing out of it. Herobrine's Shadow puts the lights out, black cubes swirl in and a shadow rises with two white eyes, then the air cracks like a mirror. Raging Charles charges in on speed lines, the sky burning, smashing through a stone wall, a blue-white axe arc; on the table he seethes red, his axe glinting; his attacks are a huge diamond-axe cleave. The Lost Miner: a dark cave, torches flicker on, a pickaxe digs a hole and he climbs out with a "?"; his dig hacks up three cards. The Endless Minecart lays its rails tie by tie and roars in throwing sparks; each turn it rockets across the table. The Ghast Mother: the sky goes Nether-red, she drifts down sobbing, fireball tears raining, baby ghasts circling; her end-of-turn tear arcs from her eye and bursts in flames. Warden's Heartbeat: black, a heartbeat thumping louder and faster with cyan pulses, sculk veins creeping in from the edges, then the SONIC BOOM, a beam of rings onto its prey.
  - **On the table** each keeps an aura: two pigbats looping round Pigbat over a lava glow, dropping nuggets;
    experience orbs round Steve; Chad-Steve's eyes flaring and a red pulse; the Charged Creeper's blue swirl and
    crackling ring; tears running down the Shrine's face into a ripple; the Dragon's burning eyes and breath; sculk
    veins with souls running along them round the Sculk Horror; three skulls circling the Wither; ooze off the Old
    Creeper; snow and frosty breath on the Goat; the Enderman's eyes and falling poppy petals; a beam of light and a
    glint down the Sword; chimney smoke and autumn leaves off Home; a little turning totem by the Captain; a tiny llama
    trotting under the Caravan; bees and flowers round the Bee; rain and red eyes on the Runner; runes and a blinking
    green eye on the Tome.
  - **Powers and attacks**: the Charged Creeper's Death Knell swells, flashing white faster and faster, then a
    blue-white blast with lightning to everything it hits; the Wither's skulls fly on curving paths; the Dragon's eyes
    blaze and it breathes purple fire; Skeleton Trap's lightning; the Shrine's flood is a wave rolling across the table
    (its healing, tears arcing over); Steve's pickaxe flies to each item and smashes it; Herobrine glitches a unit and
    it breaks up into white pixels; Ender Snatch's black tendril and claw grab the unit; the Llamas lob a glob of spit;
    the Bee's stinger (and its healing: a bee carrying honey); the Captain's knell pops a totem and the card flies back
    to the hand; the Tome's eye opens and a beam of runes reaches the unit; the Enderman's draw floats a poppy to the
    hand; the Goat's and Home's healing send hearts; Pigbat's knell scatters its bats and streams gold coins to its
    owner's plate. Attacks hit with their own blow (Chad-Steve's POW, the Old Creeper's skull mark, gold, snow, souls...).
  Commons, Uncommons and Rares play as before.
- **Shellby** plays the cards he likes best (units, items, spells on good targets), then attacks: he goes for the win
  when he can, takes good trades, and otherwise hits you; then a Swiftness on a unit that's hit already.
- **First to 0 hearts loses.** A game that runs to 80 turns ends: more hearts wins. Esc, walking more than 8 blocks
  from the table or logging out leaves the game (Shellby wins it). No prizes yet.
- **The screen:** the play mat (`board.png`); each player's plate (their face: yours is your skin, Shellby's a shell;
  their hearts on a big heart, beating when low; their Nether as soul-fire flames, lit or spent); unit pieces with
  their art, name, attack and hearts (better than printed: green; hurt: red), keyword icons, Zzz, ice; item pieces
  with their turns left. Hover anything to see its card big with a panel of what it means and how it stands.
- **Seeing what happens** (every step says what caused it and how it looks: `CardGame.from` / `at`, `CardGamePacket.FX_...`):
  Shellby's doings play slower than yours. A card he plays shows big on the left ("SHELLBY PLAYS" / "CASTS") and then
  flies to its spot; a spell stays there while its effect flies from it. An attacker pulls back, then lunges (a Ranged
  one shoots: an arrow, a Blaze's fireball, a Stray's frost arrow). Abilities fly from the unit or item doing them to
  everything they hit (a Drowned's trident, a Chicken's egg, a Witch's or Harming's splash potion, healing hearts,
  glowstone for buffs, a feather for Swiftness, a card for a draw; TNT and a Creeper send out a blast); targets are
  bracketed while it's on its way, a burst where it lands, then the numbers. The caption shows the card doing it (his in
  violet); a banner sweeps across as each turn starts; H opens a list of everything that's happened.
- The opponent's name and face (Shellby's shell, or a challenger's face) come from the packet's `FOE` (`Challenger`
  ordinal; their faces `gui/cards/foe_<id>.png`); every caption names them (`CardGame.foe`).
- **Coming:** player against player, prizes.

## The Challengers (`cards/Challenger`, `cards/CardLadder`)

Four card players (`IslandNpc.Role` BOBBY, HOLLY, NIGEL, SLEEVES; skins by `tools/make_npc_skins.ps1`). **They're nowhere
until an admin places them** (`Role.placedOnly`): stand where one should stand, look the way they should face,
`/admin npc challenger <bobby|holly|nigel|sleeves>` (kept for good: `IslandData.placed`); `... <who> remove` takes
them away (so does `/admin npc removenearest`). **Right-click one to
play them** (`CardLadder.challenge`: the game is at them, like a Card Table). They're beaten **in order**: the next
one won't play you until you've beaten the one before. Each is harder than the last (`Challenger.deck`):

| # | Challenger | Their deck |
|---|---|---|
| 1 | **Booster Bobby** | Eight random Base Set packs: the deck Shellby's always played. |
| 2 | **Holo Holly** | Base Set, full of shiny ones: 14 Commons and Uncommons, 14 Rares, 4 Epics, all random. |
| 3 | **Netdeck Nigel** | A fixed, tuned Base Set + Miner Glory deck: a low curve, Ranged units, Poison, Harming, Blazes and Witches. |
| 4 | **Grandmaster Sleeves** | A fixed deck of the best of all three sets, mostly **one of each** good card: 10 Rares (Vampire Bat, Evoker, Warden... and 3 Efficiency Pickaxes) and 7 Epics (2 Pigbats, Chad-Steve, The Wither, Herobrine, Steve, the Ender Dragon); the rest a solid curve of Commons and Uncommons. |

**What beating them unlocks** (kept for good: `ModAttachments.CARD_LADDER`, a bit for each; a rematch is always on):
- Bobby and Holly: Shellby sells **Miner Glory** booster packs (`ModItems.CARD_PACK_MINER_GLORY`, 6 gold).
- Nigel and Sleeves: **End Stone** booster packs (`CARD_PACK_END_STONE`, 7 gold).

A win says so in chat ("You beat Holo Holly! (2 of 4)", who's next, and any unlock with a fanfare). Shellby himself
still plays you at any Card Table, with the Bobby-style deck, and isn't on the ladder. Admins: `/admin cards ladder
<player> <0-4>` sets how many they've beaten. Pack art: `tools/make_cards.ps1` (`DrawPack` takes each set's colours
and heads: Miner Glory stone to copper with a Goat, an Axolotl and the Warden; End Stone the void to purpur with an
Endermite, a Shulker and the Void Walker).

## Friendship Tokens

Friendsville's own money. Once the server is **Best Friends** with Friendsville (200 orders filled), **every order filled
at the Order Board gives a Friendship Token** too (on top of its gold), and every neighbour's wish granted gives one.
The Sand Crab and the Megalodon drop some. Tokens aren't gold and don't go through `NpcPricing`.

**The Friendly Mart** (`IslandMart`; Daisy, right-click her) sells fun things for tokens only. **Nothing is always
there: every calendar day she puts out 8 things** (`ITEMS_A_DAY`), picked from everything she has by a seed from the day,
so everyone sees the same shelves, and they rotate the next morning.

- **Everyday things** (`IslandMart.WARES`, as many as you like on a day they're out): fireworks, a name tag, pineapples,
  coconuts (4 a token: for the tiki drinks), jungle saplings, sea pickles, tube coral, a cake, the three whetstones
  (Whetstone, Pickaxe Whetstone, Armor Whetstone) (1 each); a spyglass, a bucket of tropical fish, a jukebox (2); a music
  disc (3); a bucket of axolotl (4); turtle eggs (5); a parrot spawn egg (6).
- **Specials** (`IslandMart.SPECIALS`, better things, not too good, nothing with effects): a Diamond (1), 8 Iron Ingots
  (1), a whole uncut meat slab (Beef Rib or Pork Loin 3, Mutton Rack or Chicken Breast 2), 3 cooked meals the Cook NPC sells
  too (Lamb Chops or Chicken Pot Pie 3, Seafood Chowder 2: no effects), a stack of 64 glazed terracotta (cyan, light
  blue, lime or yellow, 2), 8 Glow Item Frames (2) or 2 Nautilus Shells (3). Each player can buy **one of each special
  a day** (saved in `IslandMart.MartStock`, so a restart doesn't reset it).
- On 15% of days one of the 8 is a **booster pack for 2 tokens**: one for the whole server, first come, first served.
  Usually the Base Set (14 in 20), sometimes Miner Glory (4) or End Stone (2), which only someone who's unlocked that set
  at the Card Shop can buy (it shows LOCKED to the others).
- One day in 200 (0.5%, `IslandMart.LEGENDARY_CHANCE`, its own roll) one of the 8 is a **Legendary Pack for 15 tokens**:
  one for the whole server, first come, first served.

Its screen (`client/MartScreen`, yellow and white like her awning) has the name on its own line, then "Tokens only" and
the tokens you carry; the ones with a limit come first (a gold edge, how many are left, SOLD OUT or LOCKED), then
the everyday things, each with Daisy's note and a Buy button, lit when you can buy it. A buy carries the day its list
was for: if the day's turned over, Daisy shows the new shelves instead. Long names end in "..." (hover the item).

## The neighbours' wishes (`IslandWishes`)

Coral, Sandy and Old Marlin each want one thing a day (picked from the Order Board's catalogue, so it's always
something some job can make). **Right-click** them to hear it; **sneak + right-click** to hand it over. They pay
**1.25x** what the Order Board would, in whole gold, **plus a Friendship Token**. First come, first served: once
someone grants a neighbour's wish, it's done for the day.

## Pineapples and the tiki drinks

- **Pineapples** grow on Friendsville's palms (jungle leaves there): every 20 seconds, near each player on the island,
  the sea breeze may shake one loose (never more than 4 lying about near you); breaking palm leaves there would drop
  one a quarter of the time, but only ops in creative can break blocks in Friendsville (Protection, below) (`Pineapples`). They're food, too.
- **Pineapple Juice**: pineapples in a Juicer, like any juice (`JuiceType.PINEAPPLE`).
- **Coconuts**: sold at the Friendly Mart (4 a token). In a Juicer they make **Coconut Water** (`JuiceType.COCONUT`);
  at the Bartending Table, 2 coconuts + milk + sugar make 4 **Coconut Cream**; a Coco Loco is served in one.
- **The tiki cocktails** (Bartenders, `Bartending.md`), 19 of them: Piña Colada, Mai Tai, Blue Hawaiian, Volcano Bowl,
  Jungle Bird, Green Fairy, Bahama Mama, Lava Flow, Blue Lagoon, Painkiller, Hurricane, Lava Bowl (shared with everyone
  nearby), Shark Bite, Test Pilot, Suffering Bastard, Rum Runner, Coco Loco, Beachcomber's Gold, Coconut Cooler (no
  alcohol). They need pineapple juice, coconuts and/or the Coconut Shack's ingredients, so they're only made with things
  from the island. Their recipes are secret: the Bartender's Guide hides each until it's been made once.

## Island fish (`fishing/RareCatch`, the last twelve)

Ten rare fish, and two finds (the Postcard in a Bottle and the Sunken Tiki Chest: Salty's Bait & Tackle, below), that
bite **only in Friendsville's sea** (and none of the mainland's bite there). Same rules as every rare catch (Luck of
the Sea on your rod, weights, bragging: `Fishing.md`). **Only Salty buys them** (his Sell tab: `SaltyMenu`). The town's
Fisherman won't, and they're not in his Collection but in **Salty's Logbook**. **Salty mounts them** on island plaques:
bamboo and rope, teak and pearl, carved tiki wood and gold, pink coral and gold by tier (`Fishing.md` > Island plaques).

| Fish | Bites | Tier |
|---|---|---|
| Friendly Grouper | by day | Uncommon |
| Pineapple Parrotfish | by day | Uncommon |
| Sandy Sole | any time | Uncommon |
| Pen Pal Puffer | any time | Rare |
| Twin Seahorses | at night | Rare |
| Tiki Tang | on a clear day | Rare |
| Green Fairy Eel | at night | Epic |
| Jackpot Jack | any time | Epic |
| Reef Manta Ray | by day | Legendary |
| Fountain Koi | any time, very rarely | Mythic |

## Salty's Bait & Tackle (`SaltyMenu`, `client/SaltyScreen`, `SaltyCommands`)

Salty is Friendsville's Fisherman: the town Fisherman's three tabs (`Town.md` > The Fisherman), made for the island
and kept apart from his (copies, so nothing here changes the mainland's). Right-click him; your gold by the tabs, your
inventory along the bottom; a deep lagoon-green panel in a bamboo frame.
- **Sell:** nine slots for what only he buys: Friendsville's fish (the heavier, the more: `FishMarket.valueOf`) and
  **Island Postcards** (the gold written on them). Never the mainland's catches, cod or junk. **Sell** pays it all.
- **Mount:** an island fish onto a wall plaque (its island look: `Fishing.md` > Plaques), or five Meg Teeth into the
  Megalodon Jaws (the Fisherman does those too). The price is the Fisherman's fair price
  (`FishMarket.plaqueFair`), but Salty is a special NPC: `NpcPricing.specialNpcPrice` (+50% and the discounts, never
  `townNpcPriceMultiplier`). Creative players mount free.
- **Logbook:** Salty's Logbook, the island's own collection: all 12 of Friendsville's catches (the ten fish, the
  Postcard in a Bottle, the Sunken Tiki Chest), the ones you've fished up yourself in colour (how many, the heaviest),
  the rest "???" silhouettes with hints; "Logged 7 / 12". Kept in the same record as the Fisherman's Collection
  (`fishing/CatchCollection`: only landing one counts), but counted apart; each new one says "📖 New for Salty's
  Logbook". All 12: **Claim** gives the **Outrigger Canoe** (`Boats.md`: never sold; ordinary fish caught from it come
  up x2, like the Shrimp Boat; in Friendsville's sea rare catches bite more often from her, like 3 more points of Luck, `RareCatchModifier.CANOE_LUCK`; and the Megalodon leaves anyone in her alone unless they hurt it, then for 3 minutes after their last hit: `Megalodon.canoeSafe`), **100 gold**, **25 Friendship Tokens** and **3 Legendary Packs** (`CatchCollection.ISLAND_LEGENDARY`), once per player, with a fanfare and "📖 X filled Salty's
  Logbook in Friendsville!" to everyone.
- Admins: `/admin npc salty logbook <player>` shows it; `... reset` wipes the Logbook and its prize (their Fisherman's
  Collection is kept; and `/admin npc fisherman collection <player> reset` now keeps the Logbook). Never done
  automatically.

**His look** (`textures/entity/npc/island_fisher.png`, painted by `tools/make_salty.ps1` over `make_npc_skins.ps1`'s
base): a sun-browned old beach bum, bushy white brows and white stubble, an open teal Hawaiian shirt with red hibiscus
over a tanned chest, a shark-tooth necklace, khaki shorts, bare shins and orange flip-flops, his straw hat with a red
band and a frayed brim.

**Island finds** (`IslandFinds`; rare catches like the mainland's bottle and chest, only in Friendsville's sea, with
Luck of the Sea; right-click to open):
- **Postcard in a Bottle** (Uncommon, 1 in 120): uncork it for the glass bottle and an **Island Postcard** worth 2 to 6
  gold (written on it). Only Salty redeems it.
- **Sunken Tiki Chest** (Rare, 1 in 350): crack it open for 2 to 6 gold and **a booster pack** (Base Set 14 in 20,
  Miner Glory 4, End Stone 2; a pack found is yours to open, unlocked or not), or 8% of the time a **whole Base Set
  booster box** instead; a third of the time (33%) a **Legendary Pack** as well; and by chance raw fish that swam in (50%: tropical fish, cod or salmon), **a diamond** (15%),
  pineapples or coconuts (30%), and now and then (5%) one of the island's rare fish, weighed and dated.

## The Lucky Shell's slot machines (`SlotMachine`, `SlotMachineBlock`, `client/SlotScreen`)

A red-and-gold cabinet a block and a half tall: three reels behind glass, a lit marquee, a lever. Eight are built
into the casino; admins can place more (creative tab). Only an op in creative can break one. Right-click: bet **1, 5
or 10 gold** and spin. The server decides the spin (the screen just rolls to it, the reels stopping left to right).

- Symbols, by weight out of 40 on each reel: Shell 14, Pineapple 10, Coconut 7, Fish 4, Tiki 3, Jackpot 2.
- **Three alike** pay: Shell 5x, Pineapple 8x, Coconut 15x, Fish 40x, Tiki 100x, **Jackpot 50x + the jackpot**.
  **Exactly two Shells** pay 1.5x.
- **The jackpot**: 4% of every bet on every machine goes into it (shared, saved). Three Jackpots win all of it on a
  10-gold bet, half on 5, a tenth on 1; the rest stays. It starts again at 25 gold, and `/admin world start` resets it to 25 (`SlotMachine.resetJackpot`). Hitting it is told to the server.
- Over time about 90% of what's bet comes back. One spin every 2 seconds at most (the screen's shortest spin is about
  2.6 s, so spinning again as soon as it stops is never refused). A refused spin (too soon, not enough gold, walked
  away) still gets an answer, so the screen's reels stop. It's gambling, not an NPC shop: nothing here goes through
  `NpcPricing`.

**The screen** (`client/SlotScreen`): the symbols are drawn by `tools/make_slot_symbols.ps1`
(`textures/gui/slot_symbols.png`: a scallop shell, a pineapple, a coconut, a clownfish, a tiki mask, a red lucky 7).
Each reel is an endless strip scrolling down past a red payline, with the symbols above and below the line showing.
Pick a bet chip (1g / 5g / 10g, remembered), then pull the **lever** (click its red ball), click **SPIN** or press
Space. All three reels spin up at once, before the server has answered. When the answer comes, each reel cruises,
then slows at a steady rate and lands **exactly** on its symbol, left to right, with a little bounce and a thunk.
The square it lands on is set to the server's symbol about 10 squares ahead, so it's never seen early. A tick plays
as each symbol passes the line, with motion blur while it's fast. If the first two reels match (not Shells), the third
**teases**: it spins about a second longer, its frame flashing, the ticks rising. Then the winning symbols pulse in
gold, the payline flashes, and the win counts up with coin sounds. A **big win** (10x the bet or more) rains coins;
the **jackpot** also turns the marquee's bulbs to rainbow lights. If no answer comes in 4 seconds, the reels stop
where they are ("The machine jammed").

## The roulette table (`Roulette`, `RouletteTableBlock`, `client/RouletteScreen`)

A big casino table, **3 blocks wide and 2 long**: green felt in a gold-edged wooden rail on six legs, the wheel in a
well at the left end, the betting layout along the rest (`models/block/roulette_table.json`, textures by
`tools/make_roulette.ps1`). It's six blocks placed and broken together (`RouletteTableBlock.PART`): placed with its
front middle where you click, only if all six spots are free; the front middle block draws the whole table, the
others nothing. Admins place them from the creative tab (none are built into the casino yet). Only an op in creative
can break one. Right-click any part: the table's screen. **European roulette**: one zero, 37 pockets.

**Played together**: everyone at a table bets on the same spin, and nobody presses Spin. The server runs each
table's round (`Roulette.onServerTick`):
- **Waiting**: no bets yet. The first chip down starts the round.
- **Place your bets**: 20 seconds (a draining bar, red in the last 5, ticking). Pick a chip (1, 5, 10 or 25 gold) and
  click squares to stack it; right-click takes that much back off; **Clear** takes all yours back; **Same again**
  lays your last round's bets. The gold is taken as each chip goes down and handed back if it comes off. At most
  **100 gold** each a spin. Your chips sit in a square's bottom-right corner; everyone else's together (grey) in the
  top-left. "Playing:" lists who has bets on.
- **No more bets**: the server picks the pocket; every screen at the table rolls the ball to it (7 seconds).
- **The result**: everyone's paid (now, or at their next login if they've left: `casino/CasinoRefunds`), the number
  shows for 6 seconds, then it's back to Waiting.
- **Pays** (as in a real casino): a single number **35 to 1**; a dozen or a column **2 to 1**; red/black, odd/even,
  1-18/19-36 **1 to 1**. The zero loses every outside bet. About 97.3% of what's bet comes back over time. A single
  number won on 5 gold or more is told to the server.
- The tables live in memory. A table that's taken away, or the server stopping, hands every open bet back. Each table
  keeps its last 12 results (until a restart). Only players within 8 blocks can bet. It's gambling, not an NPC shop:
  nothing here goes through `NpcPricing`.

**The screen**: the wheel (`textures/gui/roulette_wheel.png`, the pockets in the real European order) turns slowly
clockwise in its still bowl (`roulette_bowl.png`). When bets close, the ball is thrown anticlockwise from a pocket the
server picks. It cruises for a second, then slows at a steady rate (against the wheel) so that it comes to rest
**exactly** in the server's pocket: it rolls round the track, then for the last third drops off it, hopping over the
number ring with a click per fret, and settles to ride round with the wheel.

**Everyone at a table sees the same thing.** Every update carries the server's clock (`RoulettePacket.clock`: its tick
count x 50 ms); each screen keeps its own clock in step with it (setting it again only if it's drifted over 150 ms,
so nothing twitches). The wheel's angle is worked out from that clock (once round every 8 s), the ball is thrown at
the spin's start on that clock (the tick it began, the same for everyone however late their packet came) from the
same pocket, and bets close at the same moment. So the wheel, the ball, the countdown and the result are the same
on every screen, even for someone who opens the table mid-spin; only a player's own chips and winnings are theirs.
Then the number shows big, the winning bets flash, your
losing chips dim, and what you won counts up. The history only takes the new number once the spin's over.

## The Sand Crab (`SandCrab`, `SandCrabDen`; `client/SandCrabModel`)

Right-click the fountain and it **opens up**, step by step over about 3 seconds (`IslandFountain` OPENING): the
bowl's water spills away, the basin's water swirls down toward the middle like water down a plughole (shrinking in
from the rim, a whirl of splashes going round), the column sinks into the floor block by block with a grinding of
stone, and the drain falls open, the middle first, then the rest, with a breath of cold air out of the dark. It stays
open 5 seconds (wisps of air still rising), then closes the same way backwards: the drain shuts, the column rises, the
water spreads back out from the middle. Drop through and you fall down a shaft into the **island's core**: a great
domed cave of sand, bone and prismarine lit by sea lanterns, 53 blocks across. A pool breaks your
fall. **Nothing hostile spawns down there but the crab** (`SandCrabDen`: a monster that would spawn in the den
doesn't, and any that wanders in is gone within 2 seconds).

**There's no way out while the crab lives.** The way out is the **geyser** at the side, but it's choked with sand
(stand on it: "Beat the Sand Crab to open the way home!") until the crab's beaten (`SandCrabDen.exitOpen`). Nobody
(not in creative) can break or place blocks in the den or its shaft then, ender pearls and chorus fruit don't work,
and anyone going up the shaft (flying, swimming, however) is dragged back down to the pool. Beat it and the geyser
**bursts out of the sand** (a bubble column again): step in and it shoots you back up beside the fountain. It stays
open the whole **40 minutes** until the crab is due back, so anyone who drops in meanwhile finds the den quiet ("the
Sand Crab is growing a new shell (n min)") and can take it home; once it's due, the geyser chokes up again and the
crab rises the moment someone's down there.

When someone (not in creative) is down there, the **Sand Crab** digs up out of the sand: a giant, furious crab near
five blocks across with a 450-health boss bar, heavy armour, amber eyes on stalks and two huge crusher claws. It
scuttles after the nearest player and every few seconds does one of these:

Every move is keyframed in the model (`SandCrabModel`: wind-ups, overshoots, settling) off the timings in `SandCrab`.

- **Snap**: a combo. Its right claw cocks back wide (a red ring grows where it'll land) and crashes shut ahead of it
  with a lunge, then its left; enraged, a third with both claws together (a bigger ring, more damage).
- **Slam**: rears up, claws high, and pounds the sand three times (four enraged): a shockwave rolls out of each
  pound, and sand sifts down from the roof onto everyone. **Jump them** (in the air, they miss you).
- **Burrow**: digs down, legs and claws scooping; then **only its eyes stick up out of the sand**, racing along
  after someone in a spray of sand. It stops, a red ring tightens there, and it bursts up out of it (shooting up past
  the floor and crashing back), flinging them into the air, and **5 silverfish** it dragged up from underneath scatter out of the hole after them (tagged `SandCrab.BROOD` so the den lets them be; they and the crab never target or hurt each other, `SandCrabDen.onTarget`/`onDamage`; each is gone after a minute, and all of them when the crab dies). Under the sand it can't be hurt, but **hit its eyes**
  (a small target, about knee-high) and it pops up where it is, **dizzy for 3 seconds**.
- **Whirl**: crouches, claws out, turning faster and faster, then spins like a top across the den after its
  target, battering all round it; afterwards it reels about **dizzy** (2.25 seconds; 1.5 enraged).
- **Bubbles**: froths at the mouth, claws clacking; foam rings mark where everyone stands, shrinking as bubbles boil
  up; then it slams its claws down and **geysers** burst there, throwing you up (slowing). Enraged: a second volley.
- **Grab** (someone within 7.5 blocks): cocks its left claw far back (a red line to its target), then lunges. Caught,
  you're **held up high in its claw** and shaken (a little damage each half second) for 2 seconds, then **hurled**
  across the den. Your friends free you by hitting it for 30: it drops you and is **dizzy** for 2.5 seconds.
- **Rage** (once, at half health): stamps its legs in turn, rears and roars a blast that throws everyone back, then
  clashes its claws overhead in sparks. From then on its shell glows with molten cracks (its boss bar turns red),
  it's faster, hits harder, rests less between moves, and its Snap, Slam and Bubbles have more to them.
- **Dig to heal** (`MEND`): shot by players' arrows (or other projectiles) **10 times within 30 seconds**, then once
  it finishes what it's doing it digs down out of sight ("digging down to lick its wounds!") where nothing can hurt
  it, heals **22.5** (half of one of its bar's ten notches) over about 3 seconds as green sparks bubble up, then a red
  ring warns where it'll come up, somewhere random in the den at least 8 blocks off, and it bursts up there.
- **Dizzy**: rolling side to side, slumped, claws drooping, eyes wobbling, stars circling its head. It takes **1.5x
  damage**: the moment to pile in.

It never leaves its den, and heals back up if nobody's been down there for 30 seconds. Beaten: the **Crab Eyes**,
half the time (50%) a **booster box of a random set** (Base Set, Miner Glory or End Stone: `ModItems.CARD_BOX_*`), a
quarter of the time (25%) a **Legendary Pack**, **50 gold**, and as
before 5 Friendship Tokens, nautilus shells, pineapples and maybe a Heart of the Sea; the server is told, and the
geyser home opens. Then the den is quiet for **40 minutes** (anyone down there is told how long).
`/admin friendsville crab` lets it rise again now.

**The Crab Eyes** (`ModItems.CRAB_EYES`, epic): the crab's own eyes on their stalks, worn in the head slot instead of
a helmet (`client/CosmeticHatLayer`: a sandy band round the head, two stalks leaning out, an ember-orange eye with a
slit pupil on each, drawn at full brightness so they glow in the dark). **Night vision for as long as you wear them**
(`friendsville/CrabEyes`: topped up every second, never flickering; taken off, it goes, but a potion's is left
alone). Icon by `tools/make_island_bosses.ps1`.

## The Megalodon (`Megalodon`; `client/MegalodonModel`)

A colossal prehistoric shark, some fourteen blocks long (it glides through anything, kept in the water), patrolling
Friendsville's sea in a loop that wanders in and out just off the reef (1.4 to 1.8 times the island's size, about 10 blocks further out than it first was, pushed
out a little where the water's shallow). **Out on the open water** (in a boat, or swimming, over water at least 5 deep,
off the island) within 56 blocks of it, you're prey:

- **Stalking**: its fin cuts the surface as it circles you, closer and closer, the "dun-dun" quickening. Then, from
  under you or out of the sky:
- **The ram**: the fin's gone, it's deep under you, and it shoots straight up and smashes into you. **A boat is
  smashed**: it breaks apart and floats there as its item (with anything that was in a chest boat), so nobody loses it,
  but now you're swimming. You're flung into the air and hurt.
- **The leap**: "the water goes very still": it's sunk away to the side. Then it bursts out of the sea in a huge arc
  and crashes down where you were: **a red ring marks the spot, get out of it**. Everyone within 9 blocks is hurt and
  flung; boats within 4 are smashed, further out capsized.
- **The bites**: while you're in the water it lunges and bites again and again. Get back in a boat and it rams again;
  get out of the water and it gives up.
- **Dragged under**: a bite can become a grab (30%, 45% in a frenzy; not again for 20 seconds). It death-rolls you
  down to the sea floor in the dark (Darkness, Slowness, your air draining, bites every half second) for up to 3.5
  seconds. **Hit it for 30 damage (you or anyone) and it lets go**, stunned.
- **The shore lunge**: wading in the shallows, in a boat there, or standing on the beach's bare sand with the sea a
  step or three away (not the dock, not a building) isn't safe either. Its fin comes straight at the beach, then it
  hurls itself up out of the water at you, bites, and **drags you into the sea**. It's beached a moment after. At most
  once every 45 seconds (25 in a frenzy). Shooting it from the beach brings it in too.
- **Stunned**: after a ram, a leap or a lunge (or letting go when hit) it lies rolled half over at the surface for 2.5
  seconds: **it takes half again the damage**. This is the time to hit it.
- **Frenzy** (once, at half health): the water round it turns red and its boss bar goes red. It's faster, hits 30%
  harder, stalks for less time and is stunned for less.

**Only players can hurt it** (and their tamed pets, their arrows; `/kill` still works): never the sea's pufferfish
and their poison, guardians, the blocks it glides through, fire or drowning.
**It only heals when nobody has hurt it for 10 seconds**, and slowly then (1 health a second; a full heal calms the
frenzy). **Shooting it from land**: a player's arrow or other projectile always counts for at least 6 damage (arrows
crawl through water); shot by someone up on the island's edge (anywhere on the outer half, not just the sand), it
charges that beach. If it reaches them, or beaches itself within 14 blocks of them, it **snatches them** (6 damage),
**hauls them 50 ticks straight out to sea** at the surface, then death-rolls them like its drag (hit it hard enough
and it lets go, stunned). Out of reach, it **beaches itself** on the sand ("BEACHED itself!") and lies there stunned.
Stunned lasts 4 seconds (2.5 in a frenzy) and it takes 1.5x damage. Its boss bar shows while it
hunts or has just been hurt. Hurt while patrolling, it comes for whoever did it. After a hunt (or 70 seconds of one, but never while it's still being hit: only once nobody has hurt it for 10 seconds) it
swims off on its loop and leaves you be for a while. Only one is ever in the sea. Killed: a **Meg Tooth** (its trophy),
**50 gold, 4 Friendship Tokens, prismarine**, and maybe a **Heart of the Sea** (35%) or a **Legendary Pack** (10%), all dropped where it died (at the surface
over it if it died beached in the sand); the server is told; a new one comes **30 minutes** later.
`/admin friendsville megalodon` puts it in the water 24 blocks ahead of you, to test it (ready to lunge at once).

### The Meg Tooth (`ModItems.MEG_TOOTH`)

One drops every time the Megalodon dies (it stacks to 16). The Banker pays **35 gold** for one (`BankPricesV11.ADDED`, Banker list version 13). Or three things to do with them:

- **A socket gem**: a Weaponsmith or Armorsmith sets it in a socketed sword or armour piece (`Sockets.md`): a sword
  makes every hit bleed and hits what's bleeding harder; armour swims faster and hits harder in the water.
- **The Megalodon Jaws**: the Fisherman mounts **five** into the whole jaw, a big 3 x 3 trophy plaque for a wall
  (`Fishing.md` > The Megalodon Jaws).
- **The Shark Whistle**: a Pet Trainer makes one from **two** (below).

### The Shark Whistle and the Megalodon Pup (`SharkWhistleItem`, `MegalodonPup`; `client/MegalodonPupClient`, `MegalodonPupRenderer`)

A **Pet Trainer** makes the Shark Whistle (`shark_whistle.json`, job-only): Prismarine Shard, Meg Tooth, Prismarine
Shard / Nautilus Shell, Meg Tooth, Nautilus Shell / _, String, _. Never used up. **Blow it in the water** (swimming,
wading, or in a boat: the boat's left behind) and a **Megalodon Pup** (the Megalodon's model, small, about two blocks
long) rises under you with you on its back. Anywhere else: "Nothing answers. Blow it in the water." Blow it again while
riding, or sneak, to get off. It answers only **once every 3.5 minutes** (sending it off is free; the wait is kept on you, so relogging doesn't reset it; blow it early and it says how long is left).

- **Swimming**: it goes where you look, fast (about 10 blocks a second): look down to dive, up to come back up. It
  keeps its back at the surface unless you dive. While you ride you have **Conduit Power** (you breathe and see under
  water). Like a horse, your own game moves it, so it's smooth.
- **Bite** (left-click): it lunges ahead and bites what's in front of its jaws, **8 damage** (yours: kills count as
  yours), every 0.7 seconds. Players only where you could hurt them anyway. Left-click never swings or breaks blocks
  while you ride.
- **Breach** (hold Jump, the jump bar charges like a horse's): it leaps out of the water with you, 3 to 10 blocks
  high; where it comes back down the splash **hurts (5) and knocks back** everything within 4.5 blocks.
- **Hunter**: while you ride, everything alive in the water within 32 blocks **glows** (on your screen only:
  `mixin/MinecraftMixin`).
- **Stops at the shore**: ride it out onto land (not mid-breach) and after a moment it drops you off ("Your pup can't
  leave the water.") and sinks away. Nobody on it, it sinks away too. It's only ever there while ridden; nothing but
  `/kill` hurts it. The Megalodon still hunts you while you ride one.

## The sea (`IslandSea`)

The flat sea round the island is dressed once, a chunk a tick (about half a minute) while someone's on the island (out to 176 x
160 blocks; saved, so it carries on where it left off): seagrass everywhere, a **coral reef** round the shallows and
in patches further out (coral heads of all five corals, fans, sea pickles), **kelp forests** out in the deep, mossy
boulders, then **sunken ships** (their chests with shipwreck loot) and **warm ocean ruins** further out. Only ever
over the sea's own sand, in open water (nothing under the dock or the fish hut). `/admin friendsville sea` shows how
far it's got; `... sea again` starts it over (only bare sand gets anything new).

And it's alive: round everyone on the island (every 5 seconds, from 16-40 blocks off) there are always **tropical
fish** (all their patterns), **cod**, **pufferfish**, **squid** and **glow squid** in the deep, **dolphin** pods, and
**sea turtles**, swimming and up on the beaches.

## The welcome sign (`WelcomeSignBlock`)

**Welcome To Friendsville Sign** (creative tab): two carved tiki posts (painted faces, leafy crowns) holding a
driftwood board under a strip of thatch, 3 blocks wide and 2 tall from one block (its model reaches a block out either
side: `models/block/welcome_sign.json`; textures by `tools/make_welcome_sign.ps1`). The front, facing whoever placed
it, says **WELCOME TO FRIENDSVILLE** with hibiscus flowers; the back says **COME BACK SOON!** Plain decoration: it
breaks like wood and drops itself. Only the board over the middle block is solid; the outline shows the whole sign.
Put it where the ferry lands, facing the dock.

## The island's land (`IslandLand`)

`/admin friendsville tropics` (ops, in Friendsville) livens up the land, once, after the town's built: over the open
sand it puts **palms** (some in leaning pairs, ferns at their feet), lush **jungle patches** inland (grass, ferns and tall
ferns, blue orchids, alliums, tulips, torchflowers, azaleas, a bamboo clump), and by the water **beach hangouts** (a
striped umbrella on a birch pole, two towels, two deck chairs, sometimes a pot), **beach bonfires** (a campfire with three
log seats), **tiki torches** (bamboo posts with a torch) and **driftwood**; then a flock of **parrots** (10 on the island,
kept). Each piece needs open sand with only air and beach plants round it (palms count as taken), so it never touches
a building, path, garden or anything built. Its 900 spots come from a fixed seed: running it again only fills spots
that were blocked the first time (and tops the parrots back up to 10).

## Art

- Items (the drinks, the Coconut Shack's bottles, the pineapple, the token, the ten fish) and the slot machine's block
  textures: `tools/make_friendsville_items.ps1`.
- The islanders' skins: `tools/make_npc_skins.ps1` (needs the vanilla villager textures unzipped, see there).
- The Sand Crab and the Megalodon: `tools/make_island_bosses.ps1` (`tools/BoatTex.cs`, BoatKit's layout); the same
  script draws the Meg Tooth's item texture.
