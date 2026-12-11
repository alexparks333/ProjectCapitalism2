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

## The buildings and their people (`IslandNpc`: invulnerable, in their own outfits)

| Building | Who | What they do |
|---|---|---|
| **The Fountain** (the middle) | | The plaza's basin and its column with a spilling bowl. Right-click the basin: the water stops for 5 seconds and you can drop through into the island's core (The Sand Crab, below). |
| **The Card Shop** (two storeys, display windows, a giant card on the roof) | Shellby | Sells booster packs of trading cards and Card Tables (The Card Shop, The Card Game, below). |
| **The Coconut Shack** (the bar: open-air under a tall thatch roof, umbrellas and deck chairs out front) | Coco | Sells Bartenders (only) the island's ingredients: **Absinthe**, **Coconut Cream**, **Grenadine**, **Blue Curaçao** (NPC prices: `NpcShops.ISLAND_BAR`). |
| **The Lucky Shell** (the casino: art deco, a lit marquee, a great scallop shell on top) | | Ten slot machines, and the jackpot sign over the stage. |
| **The Friendly Mart** (striped awning, produce crates, aisles of shelves) | Daisy | The Friendship Token shop. |
| **Three cottages** (Coral, Sandy, Old Marlin: pastel timber frames, gable roofs, shutters, porches, front gardens; Old Marlin's has a smoking chimney) | Coral, Sandy, Old Marlin (on their porches) | Each wants something different every day. |
| **Salty's Bait & Tackle** (the fish hut) | Salty | Buys the island's fish. |

## The Card Shop (`cards/`; `client/PackScreen`, `client/CardArt`, `client/CardViewScreen`)

Shellby sells **booster packs** of Friendsville trading cards (right-click him: an NPC shop, `NpcShops.ISLAND_CARDS`,
priced through `npcPrice`, 2 gold fair). **Right-click a pack to open it:** the cards are rolled there and then and
go straight into your inventory, **each card its own item**; then the pack-opening screen:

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
  cards may look alike**: cards sharing a mob get `props` (flat items around it: the Pillager Scout's crossbow and
  spyglass, the Drunk Creeper's drinks), `tilt` (degrees), their own `sky = @(top, bottom)`, or a see-through copy
  (the Copycat); the icon shows the tilt, sky and first prop too. A card's name, its
  tooltip, its icon's edge and its glow and sound when revealed all follow its rarity.
- **A pack** (`CardSet.roll`, `SLOTS`): 4 cards, revealed in slot order, each slot a little better than the one before:
  slot 1 Common 70% / Uncommon 30%; slot 2 Common 55% / Uncommon 35% / Rare 10%; slot 3 Common 40% / Uncommon 40% /
  Rare 20%; slot 4 (anything) Common 30% / Uncommon 35% / Rare 31% / Epic 4%. No card twice in a pack (a rarity with
  none left falls back to the one below).
- **Secret Rares (SSPs)** (`CardRarity.SECRET`, `TradingCard.Kind.ART`): art cards, to collect, **never played** (not in
  a deck, `TradingCard.isArt`; Shellby's deck skips them). Numbered past the set: The Burning Skull 050/049, Overworld
  Sunset 051/049, The Miner 052/049 (the set's total leaves them out). **One pack in 400 (0.25%,
  `CardSet.SECRET_ODDS`)** has one as its last card. Made from the user's art, barely touched (`bits = 32`, `secret` in
  `make_cards.ps1`, `DrawSecret`): the art fills the card in a rainbow prism frame, a slim name plate, a "SECRET RARE"
  ribbon, its flavour and number in a dark band. Revealed with an even longer build-up and a rainbow "SECRET RARE"
  banner; every one pulled is announced to the server.
- **Numbered cards** (`cards/Serial`, `cards/SerialPool`; Epics and Secret Rares): every Epic or Secret Rare pulled
  rolls 8% **Silver /25**, 4% **Diamond /10**, 2% **Molten /5**, 0.5% **Gold 1/1** (else a plain one). Each card has
  exactly 25, 10, 5 and 1 of them, **for the whole server, ever** (`SerialPool`, saved with the world): a pull takes
  the lowest number still free ("4/25"); a tier all out falls to the next tier down with one left, then plain. A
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
- **Selling back to Shellby** (`cards/CardSellBack`): hold cards and right-click him for his price; sneak and
  right-click to sell the whole stack. Common 2 nuggets, Uncommon 3, Rare 2 gold, Epic 30 gold, Secret Rare 50 gold (a pack sells back for about 80% of what it cost, on average);
  numbered (`Serial.sellPrice`): a Secret Rare /25 100 gold, /10 200, /5 400, 1/1 800; an Epic 3/4 of that (/25 75,
  /10 150, /5 300, 1/1 600); and its number goes back in the pool. (Not a shop price: it's what he pays.)
- **Admin:** `/admin cards pool <card>` (each tier's left and which numbers are out), `/admin cards give <card> <tier>`
  (the next free numbered copy), `/admin cards pack <card> [tier]` (a pack with that card last, to see a reveal).

## The Card Game (`cards/CardGame`, `cards/CardAbilities`, `cards/CardTableBlock`, `client/CardGameScreen`)

Played at a **Card Table** (a dark oak table with green felt; Shellby sells them, 5 gold fair, and admins place them in
his shop; breaks with an axe and drops itself) **against Shellby**. Right-click the table. The rules run on the server
(`CardGame`); **what every card does is `CardAbilities`** (its keywords, what a spell aims at, and its hooks: when
played, when it dies, start of turn, an item's start of turn / when it breaks / extra unit spots): a new card's ability
goes there, its words in `TradingCard`. The screen only shows it and sends what you do (`CardGamePacket` steps that
play out one by one, `CardGameActionPacket`).

**The cards** (`TradingCard`): every card costs **Nether** to play (the blue soul fire, top right).
- **Units** (hostile and neutral mobs) fight: attack (the sword, bottom left) and **hearts** (the heart, bottom right).
- **Passive Units** (Pig, Cow, Sheep, Chicken) never attack, but help (hearts only).
- **Items** (the blocks) go in an **item spot** and stand there for their **turns** (the clock): one comes off at the
  start of each of your turns, at none it breaks. No hearts: they can't be attacked, but some cards destroy them.
- **Spells** (the potions) are cast by dropping them on what they need (the table, or a unit) and are gone.
- Keywords: **Guard** (must be attacked first; a steel border and a shield), **Ranged** (takes no damage back when it
  attacks; a bow), **Quick** (never asleep; a feather), **Frozen** (can't attack its next turn; iced over), **Death Knell** (happens when it dies; Creeper, Slime, Pig, Charged Creeper, the Jockeys).

| Card | Nether | Attack/Hearts | Ability |
|---|---|---|---|
| Zombie | 2 | 2/3 | Guard |
| Husk | 2 | 2/3 | A unit it attacks loses 1 attack |
| Drowned | 3 | 3/3 | When played: 1 damage to a random enemy |
| Skeleton | 2 | 2/2 | Ranged |
| Stray | 3 | 2/3 | Ranged; a unit it attacks is Frozen |
| Creeper | 3 | 3/2 | Death Knell: 2 damage to every enemy unit |
| Spider | 1 | 2/1 | Quick |
| Enderman | 4 | 4/4 | Quick |
| Slime | 2 | 1/3 | Death Knell: a 1/1 Small Slime takes its place |
| Witch | 4 | 3/4 | When played: 1 damage to every enemy unit |
| Blaze | 4 | 3/3 | Ranged; when played: 1 damage to a random enemy, three times |
| Ghast | 5 | 4/4 | When played: 4 damage to the enemy player |
| Piglin | 3 | 3/4 | When played: draw a card |
| Pillager | 3 | 3/3 | Ranged; when played: destroy a random enemy item |
| Pig | 1 | -/3 | Passive; Death Knell: heal your player 3 hearts |
| Cow | 2 | -/4 | Passive; start of your turn: heal your player 2 hearts |
| Sheep | 2 | -/5 | Passive; Guard |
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
| Mooshroom | 3 | -/5 | Passive; start of your turn: heal your player 2 and a random unit of yours 2 |
| Totem of Undying | 3 | item, 3 turns | The first unit of yours that would die lives on 1 heart instead; then it's used up |
| Beacon | 5 | item, 4 turns | Your units +1 attack while it stands; start of your turn: heal your units 2 |
| Respawn Anchor | 4 | item, 3 turns | When a unit of yours dies: it comes back with 1 heart (if there's room); then it's used up |
| Enchanted Golden Apple | 4 | spell | A unit of yours +3 attack and +3 hearts, and you heal 4 |
| Lingering Poison | 3 | spell | Every enemy unit Poisoned: 1 damage at the start of its next 3 turns |
| Netherite Sword | 3 | spell | A unit of yours +3 attack for good, and it can attack past Guards |
| **Epics** (the user's art, pixelated full art: `tools/epic_art/`, `DrawEpic`; gold and purple frame, gold shine) | | | |
| Steve | 7 | 5/5 | Respawn: the first time he'd die he gets back up with 3 hearts; when played: destroy every enemy item and draw a card |
| Weeping Shrine | 6 | item, 4 turns | End of your turn: heal your hero 5 and each of your units 2; when its time runs out: a flood, 2 damage to every enemy unit (destroyed first: no flood) |
| Herobrine | 6 | spell | Erase an enemy unit (no Respawn, Totem or Respawn Anchor saves it; its "when it dies" never happens), then heal your hero that unit's Nether cost |
| Ender Dragon | 10 | 7/9 | Quick; when played: Dragon's Breath, 3 damage to every enemy unit and 3 to the enemy player |
| Chad-Steve | 6 | 4/8 | Guard; Payback: whatever damage he takes, the enemy hero takes too |
| Charged Creeper (a Rare made an Epic; art: its 3D model, `make_cards.ps1 model charged_creeper`, until the user sends art) | 5 | 3/3 | Death Knell: 4 damage to EVERY unit, its own side too, and 3 to both players |
| **Rares added later** (Death Knell; numbered after the Epics, 050-052, before the Secret Rares) | | | |
| Phantom | 4 | 3/2 | Quick; Death Knell: heal your player 4 |
| Skeleton Horse | 3 | 2/3 | Quick; Death Knell: a Skeleton joins your side |
| Guardian | 5 | 3/5 | Guard; Death Knell: every enemy unit loses 1 attack |
| Sculk Horror (Epic, the user's art) | 4 | 1/9 | While it's on your side, your units' Death Knells happen twice (`CardGame.hasUnit`) |

**Set 2, Miner Glory** (`CardSet.MINER_GLORY`, the cards from `SILVERFISH` on in `TradingCard`; set mark a pickaxe; 14
Common, 9 Uncommon, 13 Rare, 8 Epic; card draw at every rarity, many end-of-turn effects). Their words are in
`TradingCard` and the gallery (`tools/card_gallery.html`, which has a set toggle). Working so far: their keywords
(Guard: Armadillo, Polar Bear, Creaking, Guardian, Mountain Goat; Ranged: Bogged; Quick: Silverfish, Breeze; Rage:
Zoglin); the Breeze's Wind Charge (when played: a random enemy unit back to its owner's hand); end of turn (the
`unitTurnEnd` hook): Sniffer and Gentle Enderman draw, Copper Golem draws with 2 or fewer in hand, Glow Squid heals 2;
the Death Knell Rares: Magma Cube (two 1/1 Small Magma Cubes), Allay (draw 2), Creaking Heart (item, 3 turns: start of
turn heal a unit 2; runs out: a 3/3 Creaking). Its Epics (the user's art in `tools/epic_art/`):

| Epic | Nether | Attack/Hearts | Ability |
|---|---|---|---|
| The Wither | 6 | 3/3 | When played: 3 damage to 3 different random enemy units |
| Pigbat | 2 | 2/1 | Death Knell: +3 Nether this turn |
| Old Creeper | 6 | 1/8 | Deadly: a unit it hits dies, and so does one that attacks it up close (not Ranged) |
| Mountain Goat | 5 | -/9 | Passive; Guard; end of your turn: heal your player 3 and draw a card |
| Bring the Night | 6 | spell | Fill your empty unit spots with random Base Set Hostile Commons |
| Gentle Enderman | 3 | 1/4 | When played: draw a card; end of your turn: draw a card |
| Sword in the Stone | 5 | item, 3 turns | While it stands, your units' "When played" happens twice (`CardGame` play) |
| Home Sweet Home | 3 | item, 3 turns | Your Passive units +2 attack and can attack while it stands (`Unit.homed`) |

Its **Secret Rares** (the user's art, 045-048/044): The End Awaits, Into the Deep, Note Block Kid, The Key Keeper (names are Claude's).

Not yet: the rest of Miner Glory's abilities (the other Commons'/Uncommons'/Rares' effects), and a way to get its packs.

**Set 3, End Stone** (`CardSet.END_STONE`, the cards from `ENDERMITE` on in `TradingCard`; set mark an End Stone
block; 14 Common, 9 Uncommon, 14 Rare, 7 Epic, 3 Secret Rares; tech and meta: stealing, recycling, tutoring, paying hearts for cards,
Death Knells). Every ability works (`CardAbilities` / `CardGame`). Shellby's deck is still Base Set only, but the
Wandering Trader and the Ender Chest Heist can hand him End Stone cards: he plays the easy spells (`consider`).

| Card | Rarity | Nether | Attack/Hearts | Ability |
|---|---|---|---|---|
| Endermite | C | 1 | 1/2 | When played: a random enemy unit -1 attack |
| Drunk Creeper | C | 3 | 3/3 | Death Knell: 3 damage to a random unit, either side |
| Shulker | C | 2 | 1/4 | Guard |
| Void Walker | C | 2 | 2/2 | Death Knell: draw a card |
| Lost Villager | C | 2 | 0/4 | Passive; Death Knell: heal your player 4 |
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
| Busy Bee | Epic | 4 | 0/5 | Passive; end of your turn: heal your units 2 and your player 2; Death Knell: 4 to a random enemy unit |
| Night Runner | Epic | 6 | 4/3 | Quick; when played: two Creepers join your side |
| Ender Snatch | Epic | 8 | spell | Take control of an enemy unit (asleep this turn; can't be cast with a full side; Beacon/Home Sweet Home bonuses stay behind) |
| Cursed Tome | Epic | 5 | item, 3 turns | Start of your turn: Wither a random enemy unit and draw a card |
| End City Looter | R | 4 | 3/3 | When played: a random item from your deck into your hand |
| Chorus Plant | R | 4 | item, 3 turns | Start of your turn: draw a card |
| Gravity Flip | R | 4 | spell | Every unit swaps attack and hearts; 0 attack: it dies |
| Exile to the End | R | 5 | spell | Destroy an enemy unit; its owner draws a card |
| Echo Shard | R | 3 | spell | Copy a random card from the enemy's hand into yours |

The Epics are the user's art (`tools/epic_art/`). Its **Secret Rares** (the user's art): Technoblade Never Dies,
The Chicken King, Street Art Jockey.

Not yet: a way to get End Stone packs.

**A game:**
- **Your deck** is every trading card in your inventory (at least 25, at most 40: with more, put some away first). Playing never costs you a card.
  Shellby's deck is eight of his packs (32 cards).
- **An arrow spins** to pick who goes first: pointing up, Shellby; down, you. The first player starts with 3 cards,
  the other with 4.
- Both start on **25 hearts**. Every turn you **draw a card** (hand of 10 at most: more are lost; deck empty: Fatigue,
  1 damage, then 2, then 3...) and your **Nether refills**: going first **2, 4, 6, 8, 10**; going second **3, 4, 6,
  8, 10** (10 at most).
- **The table:** each side has **5 unit spots** (a Chest or Shulker Box adds one while it stands; if one breaks with
  the row full, the units stay but no more fit) and **2 item spots** on the left.
- **Your turn:** play cards for their Nether by dragging them (or clicking, then where): a unit into your row (where
  you drop it), an item into an empty item spot, a spell onto what it needs (it lights up). A unit is **asleep** (Zzz)
  the turn it's played and wakes on your next turn (Quick units never sleep). Then **attack** with each awake unit
  once (they glow green): drag it onto Shellby's plate or one of his units (lit red; a Guard first). Two units hit
  each other (a Ranged one takes none back); a unit at 0 hearts is knocked out. Then **End Turn** (or Space).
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
- **Coming:** player against player, prizes, Rare and Epic cards.

## Friendship Tokens

Friendsville's own money. Once the server is **Best Friends** with Friendsville (300 orders filled), **every order filled
at the Order Board gives a Friendship Token** too (on top of its gold), and every neighbour's wish granted gives one.
The Sand Crab and the Megalodon drop some. Tokens aren't gold and don't go through `NpcPricing`.

**The Friendly Mart** (`IslandMart`; Daisy, right-click her) sells fun things for tokens only: fireworks, a name tag,
pineapples, jungle saplings, sea pickles, tube coral, a cake (1 each); a spyglass, a bucket of tropical fish, a
jukebox (2); a music disc (3); a bucket of axolotl (4); turtle eggs (5); a parrot spawn egg (6). Its screen
(`client/MartScreen`) shows each with Daisy's note and a Buy button, lit when you have the tokens.

## The neighbours' wishes (`IslandWishes`)

Coral, Sandy and Old Marlin each want one thing a day (picked from the Order Board's catalogue, so it's always
something some job can make). **Right-click** them to hear it; **sneak + right-click** to hand it over. They pay
**1.25x** what the Order Board would, in whole gold, **plus a Friendship Token**. First come, first served: once
someone grants a neighbour's wish, it's done for the day.

## Pineapples and the tiki drinks

- **Pineapples** grow on Friendsville's palms (jungle leaves there): every 20 seconds, near each player on the island,
  the sea breeze may shake one loose (never more than 4 lying about near you), and breaking palm leaves there drops
  one a quarter of the time (`Pineapples`). They're food, too.
- **Pineapple Juice**: pineapples in a Juicer, like any juice (`JuiceType.PINEAPPLE`).
- **The tiki cocktails** (Bartenders, `Bartending.md`): Piña Colada, Mai Tai, Blue Hawaiian, Volcano Bowl, Jungle
  Bird, Green Fairy. They need pineapple juice and/or the Coconut Shack's ingredients, so they're only made with
  things from the island.

## Island fish (`fishing/RareCatch`, the last ten)

Ten rare catches that bite **only in Friendsville's sea** (and none of the mainland's bite there). Same rules as every
rare catch (Luck of the Sea on your rod, weights, bragging: `Fishing.md`). **Only Salty buys them** (`IslandFish`;
right-click him and he buys every one on you; without any, he lists them and when they bite). The town's Fisherman
won't, they're not in the Collection, and they can't be mounted.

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

## The Lucky Shell's slot machines (`SlotMachine`, `SlotMachineBlock`, `client/SlotScreen`)

A red-and-gold cabinet a block and a half tall: three reels behind glass, a lit marquee, a lever. Eight are built
into the casino; admins can place more (creative tab). Only an op in creative can break one. Right-click: bet **1, 5
or 10 gold** and spin. The server decides the spin (the screen just rolls to it, the reels stopping left to right).

- Symbols, by weight out of 40 on each reel: Shell 14, Pineapple 10, Coconut 7, Fish 4, Tiki 3, Jackpot 2.
- **Three alike** pay: Shell 5x, Pineapple 8x, Coconut 15x, Fish 40x, Tiki 100x, **Jackpot 50x + the jackpot**.
  **Exactly two Shells** pay 1.5x.
- **The jackpot**: 4% of every bet on every machine goes into it (shared, saved). Three Jackpots win all of it on a
  10-gold bet, half on 5, a tenth on 1; the rest stays. It starts again at 50 gold. Hitting it is told to the server.
- Over time about 90% of what's bet comes back. One spin every 2.5 seconds at most. It's gambling, not an NPC shop:
  nothing here goes through `NpcPricing`.

## The Sand Crab (`SandCrab`, `SandCrabDen`; `client/SandCrabModel`)

Right-click the fountain: the water stops for 5 seconds and you drop down a shaft into the **island's core**: a great
domed cave of sand, bone and prismarine lit by sea lanterns, 53 blocks across (`IslandFountain`). A pool breaks your
fall. **Nothing hostile spawns down there but the crab** (`SandCrabDen`: a monster that would spawn in the den
doesn't, and any that wanders in is gone within 2 seconds). The way out is
the **geyser** at the side (a bubble column): step in and it shoots you back up beside the fountain.

When someone (not in creative) is down there, the **Sand Crab** digs up out of the sand: a giant, furious crab near
five blocks across with a 450-health boss bar, heavy armour, amber eyes on stalks and two huge crusher claws. It
scuttles after the nearest player and every few seconds does one of these:

- **Snap**: claws spread wide (a red ring warns where), then crash shut on everything in front of it.
- **Slam**: rears up, claws high, and pounds the sand: three shockwaves roll out across the den. **Jump them**
  (in the air, they miss you).
- **Burrow**: digs down out of sight; a ring of churning sand races after someone, turns red, and it bursts up out of
  it, flinging them into the air. It can't be hurt while it's under.
- **Whirl**: claws out, it spins like a top across the den after its target, battering all round it.
- **Bubbles**: froths, marks where everyone stands with a ring of foam, and the bubbles burst there (slowing).
- **Rage** (once, at half health): a roar that blasts everyone back. From then on its shell glows with molten cracks,
  it's faster, hits harder and rests less between moves.

It never leaves its den, and heals back up if nobody's been down there for 30 seconds. Beaten: **60 gold, 5
Friendship Tokens, nautilus shells, pineapples**, and maybe a **Heart of the Sea**; the server is told. Then the den
is quiet for **20 minutes** (anyone down there is told how long). `/admin friendsville crab` lets it rise again now.

## The Megalodon (`Megalodon`; `client/MegalodonModel`)

A colossal prehistoric shark, some fourteen blocks long (it glides through anything, kept in the water), patrolling Friendsville's sea in a wide loop round the island.
**Out on the open water** (in a boat, or swimming, over water at least 7 deep, off the island: the shallows are safe) within 40 blocks of it, you're
prey:

- **Stalking**: its fin cuts the surface as it circles you, closer and closer, the "dun-dun" quickening.
- **The dive**: the fin's gone. It's deep under you.
- **The ram**: it shoots straight up and smashes into you. **A boat is smashed**: it breaks apart and floats there as
  its item (with anything that was in a chest boat), so nobody loses it, but now you're swimming. You're flung into
  the air and hurt.
- **The bites**: while you're in the water it lunges and bites again and again. Get back in a boat and it rams again;
  get out of the water and it gives up.

Its boss bar shows while it hunts. After a hunt (or hurt down to a third) it swims off on its loop and leaves you be
for a while, healing as it goes. Only one is ever in the sea. Killed: **50 gold, 4 Friendship Tokens, prismarine**,
and maybe a **Heart of the Sea**; the server is told; a new one comes **30 minutes** later.
`/admin friendsville megalodon` puts it in the water 24 blocks ahead of you, to test it.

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

## Art

- Items (the drinks, the Coconut Shack's bottles, the pineapple, the token, the ten fish) and the slot machine's block
  textures: `tools/make_friendsville_items.ps1`.
- The islanders' skins: `tools/make_npc_skins.ps1` (needs the vanilla villager textures unzipped, see there).
- The Sand Crab and the Megalodon: `tools/make_island_bosses.ps1` (`tools/BoatTex.cs`, BoatKit's layout).
