# Grandpa Phoenix and his Crates

A hidden character: an old soldier in a bunker under the docks. Each player follows his **Boot Camp** (eight fights)
on their own; finishing it gives the **Terrorist Room Key** and turns his screen into his **Key Shop**. His crates are
**physical crate blocks** in one locked room behind his bunker: the **Terrorist Room**. Every crate has **its own key**, each with its own price; the Supply Key is for sale after Boot Camp, and every
other key is unlocked by **its own mission**. Opening a crate uses up one of its keys and spins a reel that lands on a prize.

## Him (`cases/GrandpaPhoenix`, `client/GrandpaPhoenixModel`, `GrandpaPhoenixRenderer`)
- **Look (an original design, not a copy of any game's character):** an old soldier hunched forward on an olive
  **ammo crate** (part of his model, stencilled "762"); a black balaclava rolled up like a beanie, tinted aviators
  pushed up under it, a weathered face with white stubble, grey brows and a missing tooth; a tan scarf; an olive
  tactical vest with pouches and a **bandolier of brass keys** over a stained white tank top; bare arms (an orange bird
  tattoo on his right) with fingerless gloves; desert-camo cargo pants; cracked black boots. His right forearm rests on
  his knee; **his left hand spins a brass key on one finger** (one turn every 16 ticks, `GrandpaPhoenix.SPIN_TICKS`).
  His head follows you (up to 70 degrees); he breathes.
- Texture: `textures/entity/grandpa_phoenix.png`, drawn by `tools/make_grandpa_phoenix.ps1`.
- **Name:** "Grandpa Phoenix" in burnt orange. **Hidden:** like the Ol' Mayor, it shows only up close and **never
  through walls** (`isDiscrete`).
- **Makes no sound at all** (no grumbles, no voice: he's hidden; `setSilent`).
- Can't be hurt or pushed, never despawns, never leaves his spot.
- Catchphrase: *"Every crate's got a winner in it, kid. Usually not you."*

## His story
- He was here before the town. A hired gun in a war nobody remembers, he came home with dozens of **sealed military
  supply crates** and no keys. He spent forty years cutting keys by hand, hooked on the click of the tumblers.
- When the Ol' Mayor founded the town, Phoenix blew the quarry open. Then the gold came, the town got respectable, and
  a man who blows things up wasn't welcome at the Town Hall. The Mayor quietly let him dig in under the docks and
  never told anyone. The two old men are still friends.
- His crates sit in the back room of his bunker. Only the people he trusts get the key to it.

## Where: the Smuggler's Bunker, under the docks
- On the docks (near the Boat Master), a stack of barrels; **one is a fake: a trapdoor**. A ladder goes down to a
  cramped concrete-and-sandbag bunker: one flickering lantern, crates to the ceiling, a key-cutting bench, a dartboard,
  "SITE B" spray-painted on the wall. Behind him, the **Terrorist Room Door**. **Built by hand by an admin** (nothing in the mod builds it; the blocks below are in the creative tab).
- Keep it at about y 55-60: inside the protected town center (y 53 and up, `Town.md`), so nobody can dig in.
- **Clues:** a Whisperer riddle (`town/WhispererAdvice.TIPS`, the first: *"Under the boards where the
  boats sleep, an old man counts keys instead of sheep."*); a page in the Ol' Mayor's book, *The Founding of the
  Town*, about "the boom man... under the boards by the boats" (`OlMayor.md`).

## His bunker's blocks (`cases/Bunker`)
Not craftable. **Only an op in Creative places or breaks them** (as hard as bedrock; explosions and pistons leave them
alone; anyone else: "That's Grandpa Phoenix's. Hands off."). Textures by `tools/make_bunker.ps1`.
- **The crates** (`cases/CrateBlock`): a crate a little smaller than a block, a lid on top, facing whoever places it.
  All in the Terrorist Room: **Supply Crate** (olive, a stencilled star), **Waterlogged Crate** (sea-worn, barnacles,
  kelp), **Purge Crate** (black, red and white stripes), **Blood Moon Crate** (dark red, glowing cracks), **Bomb Site
  Crate** (gunmetal, a yellow "B", hazard stripes), **Phoenix's Stash** (walnut, gold bands, an orange bird).
- **The Terrorist Room Door** (`cases/RoomDoorBlock`): olive riveted steel, rust, a barred slit, a red sprayed X, a
  padlock hasp. Right-click with the **Terrorist Room Key anywhere in your inventory**: it swings open and **shuts by
  itself after 3 seconds** (`OPEN_TICKS`). Without it: "Locked tight. It needs the Terrorist Room Key." **From the
  inside anyone can open it** (nobody gets trapped): inside is the side it faced when placed, so **place it standing
  outside, looking in**. Two side by side open together. No redstone, no mobs. An op in Creative always can.
- **Decorations** (`cases/BunkerDecorBlock`, only for looks): **Dud TNT** (looks just like TNT, never goes off: flint
  and steel only fizzles, "Pfft. It's a dud."), **Planted Bomb** (a brick of plastic explosive with a keypad: it beeps
  and blinks red every 2 seconds, forever, and never goes off), **Sandbags** (a half-height wall), **Explosive Barrel**
  (a red drum with a flame warning), **Ammo Box** (a little olive ammo can).

## Admin commands (ops only, `cases/PhoenixCommands`)
- `/admin npc phoenix`: he sits exactly where you stand, facing your way. Any other Grandpa Phoenix goes.
  `/admin npc phoenix remove` takes him away.
- **`/admin npc phoenix progress`** (no player): moves YOU one step on, as if you'd done it and reported in, rewards
  and all: Boot Camp's chapters, then each crate mission in turn (13 steps). `progress <player> next` does it for someone else.
- `/admin npc phoenix progress <player>`: where they are; `reset` forgets everything (Boot Camp and missions); `set
  <1-9>` puts them on a Boot Camp chapter (9: done; no rewards or keys given that way).
- `/admin npc phoenix roomkey <player>`: a new Terrorist Room Key, for someone who lost theirs.
- Crate keys and crate blocks: from the creative menu (there's no command for them).
  Kinds: `supply`, `blood`, `purge`, `waterlogged`, `bomb_site`, `stash`.

## Boot Camp (`cases/PhoenixQuest.CHAPTERS`, screen `client/PhoenixScreen`)
Right-click him: an olive army folder: "Mission 3 of 8", the title, a dot per chapter, what he says; on the right the
mission, the kills (with a bar), the reward and **Report in** (lit when it's done). Each player has their own progress
(saved with the world, `capitalism:grandpa_phoenix`); meeting him starts chapter 1. Kills count from when the chapter
started, by you or your arrows; the action bar shows "Zombies: 3 / 15". Doable without a job.

| # | Chapter | Task | Reward |
|---|---|---|---|
| 1 | Fresh Meat | **15 zombies** (any kind but zombified piglins) | 2 gold |
| 2 | Eyes Up | **10 skeletons with a bow or crossbow** (strays and bogged count; a sword kill says "bow or crossbow only") | 3 gold |
| 3 | Defuse | **8 creepers** | 3 gold |
| 4 | Night Op | **12 spiders at night** (cave spiders count) | 4 gold |
| 5 | The Other Team | **10 pillagers** | 5 gold |
| 6 | Tall Problems | **5 endermen** | 6 gold |
| 7 | Hot Zone | **10 blazes** | 8 gold |
| 8 | Last Round | **5 wither skeletons** | 10 gold, **the Terrorist Room Key, a Supply Key**, and his Key Shop |

41 gold in all.

## His Key Shop (after Boot Camp)
His screen is now the **Key Shop**, a cart: a row per crate key with **its own price**, his NPC price (fair price
`Crates.Kind.keyFairGold`, through `NpcPricing.npcPrice`: markup, Emerald sockets, festival sales), how many you have,
and **- [n] +** to pick how many (shift-click: 5 at a time, up to 64 each); the row shows its subtotal. At the bottom:
your gold, the **Total**, and **Purchase**, which buys the whole cart at once, paid from the gold you carry (all or
nothing: "Not enough gold" shows in red, and Purchase stays grey).

The **Supply Key** is on sale right away; **every other key is LOCKED** and its row shows **its mission** and a bar of
how far along you are (hover the row: the mission's name and each count). Once it's done the row says **READY** and
has **Report in**: that unlocks the key for good and gives one on the house. All missions are on at once after Boot
Camp; kills count only while a mission's open. **A boss (a Blood Moon boss, the Wither) counts for everyone who hurt
it**, not only whoever landed the last hit.

| Key | Fair / his price | Unlocked by | Mission |
|---|---|---|---|
| Supply Key | 6.8 / 10.2 gold | Boot Camp | |
| Waterlogged Key | 3.7 / 5.5 gold | Man Overboard | **20 drowned** |
| Purge Key | 6.1 / 9.2 gold | No Rules | **2 players during The Purge** |
| Blood Moon Key | 5.6 / 8.3 gold | Red Night | **a Blood Moon boss** (Crimson Revenant, Gorefang or the Sanguine Witch) |
| Bomb Site Key | 4.7 / 7 gold | Breach | **3 ravagers and 3 evokers** |
| Stash Key | 10 / 15 gold | The Big One | **the Wither** |

Change the missions in `PhoenixQuest.CONTRACTS`, the prices in `Crates.Kind` (one place each; fair prices are in nuggets there, his price = fair x 1.5, the same for everyone: keys skip `npcPriceMultiplier` AND every discount, `NpcPricing.keyPrice`). Prices set 2026-12-10 for the Banker's version 12 (`Economy.md`): each key costs 2 gold more than its crate pays at the Banker on average (10,000 simulated rolls agree with the exact odds), so keys never print money (`AdminPanelTests` checks every crate).

## Crates (`cases/Crates`, `cases/CrateBlock`, screen `client/CaseScreen`)
- **Right-click a crate** (with the Terrorist Room Key on you; without it: "Locked"): a dark screen with every prize on a tile,
  its tier's colour along the bottom, the odds, how many of its keys you have, and **Open (uses 1 Supply Key)** (lit
  with a key; otherwise "Need a Supply Key").
- **Open:** the server takes one of its keys (never the crate: it stays for the next person) and **picks the prize**
  first; a reel of 48 items (the others rolled with the same odds, only for show) slides under an orange marker, fast
  then slower and slower for about 6 seconds, ticking at every item, and stops on the prize. **Esc skips** to the end.
  Then the prize, big, on its tier's colour, and **Claim**. You must stay within 6 blocks of the crate you looked into.
- **The prize reaches your inventory when you claim it** (or close the screen), or by itself 5 seconds after the spin
  should have ended, or when you log out (`Crates.PENDING`, kept in memory: a server crash mid-spin loses it).
- **Tiers and odds** (`Crates.Tier`): Mil-Spec 79.92% (blue), Restricted 15.98% (purple), Classified 3.2% (pink),
  Covert 0.64% (red), Rare Special 0.26% (gold). A Covert or Rare Special prize is **announced to everyone** in chat.

| Crate | Mil-Spec | Restricted | Classified | Covert | Rare Special |
|---|---|---|---|---|---|
| Supply | 16 Arrows, 12 Gunpowder, 12 Cooked Beef, 6 Iron, 3 TNT | Crossbow, Shield, 2 Diamonds | 8 Ender Pearls, 6 Diamonds, **Grenade Recipe**, **Desert Camo** Skin Kit | Totem of Undying, Netherite Ingot | Fun Wishing Star, Molten Socket |
| Blood Moon | 4 Blood Shards, 16 Bones, 24 Redstone, 24 Arrows | 12 Blood Shards, 3 Diamonds | 5 Diamonds, 32 Blood Shards, **Crimson Fang** Skin Kit, a **Great lesson book** | Netherite Ingot, Totem of Undying | Changing Star |
| Purge | 32 Arrows, 4 TNT, 8 Iron, 12 Cooked Porkchops | Iron Sword, Crossbow, Shield | Diamond Sword, Diamond Helmet, **Purge Night** Skin Kit | Totem of Undying, Netherite Ingot, **Phoenix's Headwrap** | Essential Wishing Star |
| Waterlogged | 8 Cod, 8 Ink Sacs, 12 Prismarine Shards, 24 Kelp | 2 Nautilus Shells, Name Tag | Heart of the Sea, 5 Diamonds, **Abyssal** Skin Kit, Potion of Water Breathing (8:00) | 100 gold (paid as gold blocks and ingots) | Trident, Molten Socket |
| Bomb Site | 4 TNT, 2 Gunpowder, 8 Rotten Flesh, 1 Ender Pearl | Iron Chestplate, Iron Sword | 6 Diamonds, a Crossbow with Knockback II, **Demolition** Skin Kit | Netherite Ingot | **Firebird Sword**, **Firebird Bow**, **Karambit** |
| Phoenix's Stash | 10 Iron Ingots, a Diamond, 4 Ender Pearls | a random Enchanted Book, Diamond Sword, Diamond Leggings | a Netherite Ingot, **Gold Leaf** Skin Kit | 3 Netherite Ingots, Molten Socket | **Phoenix Wings**, **Butterfly Knife** |
| Gamble Case | 1, 2, 4 or 6 gold | 12 or 16 gold | 35 or 50 gold | 120 or 200 gold | **400 or 800 gold** |

**The Gamble Case** (black lacquer, gold trim, a gold "$", green felt and dice on the lid): **all gold**. Its key is on
sale once its mission, **High Roller: mine 25 gold ore** (any gold ore; Silk Touch breaks don't count), is done (9.3 fair / 14 gold from him, no discounts). A case pays about 8.8 gold on average: 5 gold less than the key, so the
house keeps an edge, but 1 in 400 pays 400 or 800. Gold prizes show as "400 Gold" ingots and are paid as gold blocks
and ingots (`Crates.give`).

**His own things are each in ONE crate only** (the bold ones above; `phoenix_crates` checks it).

**Never in a crate:** Elytra and the Blood Moon crests (too strong). **Each star is in exactly one crate:** the Fun
Wishing Star in the Supply Crate, the Changing Star in the Blood Moon Crate, the Essential Wishing Star in the Purge
Crate (all Rare Special). `phoenix_crates` checks both.

No food or drink with effects in a crate (CLAUDE.md). Change the prizes or odds in `Crates.Kind` / `Crates.Tier` (one place).
- The Knockback II crossbow (`Crates.enchanted`): crossbows can't normally take Knockback; its bolts fling what they hit.
- A Great lesson book (`Crates.greatLesson`): one of the Librarian's rare lessons (`Skill.rare`, no traits), Delicate (level II).
- **Phoenix's Headwrap** (crate-only): a cosmetic for the head slot, his dusty khaki cloth wound like a turban, a brass
  key-pin, the loose end down the back (`client/CosmeticHatLayer`, palette and icon by `tools/make_cosmetic_hats.ps1`).
- **Weapon skins** (crate-only, `cases/WeaponSkins`): a whole new LOOK for a sword or bow (its own shape, drawn at 32x32
  for the detail), nothing else (same stats, enchantments kept). **Every crate has its own skin, always Classified:**
  - **Firebird** (no kit: only the Firebird Sword and Bow wear it): a leaf-shaped blade of fire, white-hot down the core to red edges, flames licking off its
    back; a guard of spread phoenix wings; a red-wrapped grip; a ruby pommel. Bow: fiery feathered limbs, a burning string.
  - **Desert Camo** (Supply): a tactical tanto with a clipped tip and serrated spine, camo blotches, a bright edge bevel,
    a paracord grip. Bow: a camo compound bow with cams.
  - **Gold Leaf** (Phoenix's Stash): a slim obsidian blade with a gold filigree vine and gold edges, an ornate curled
    guard, a gold pommel with a violet gem. Bow: black limbs edged and tipped in gold.
  - **Crimson Fang** (Blood Moon): a jagged blood-red cleaver with bone teeth and drips, bone claw guard, vertebrae grip,
    a skull pommel. Bow: bone limbs with spikes, a red sinew string.
  - **Purge Night** (Purge): a black blade with neon-red edges and white hazard stripes, a chisel tip, a white diamond
    guard. Bow: black limbs with neon edges and a neon string.
  - **Abyssal** (Waterlogged): a wavy kris blade of deep-sea teal with glowing cyan veins, a coral guard, a pearl pommel.
    Bow: teal limbs with glowing veins and coral spikes, a cyan string.
  - **Demolition** (Bomb Site): a broad olive-drab blade with black stencil marks and a bright edge, a steel guard, the
    grip wound in yellow-and-black hazard tape with a red wire over it, a red detonator-cap pommel. Bow: olive limbs
    with hazard tape at the grip and tips.
  A skin is the first CUSTOM_MODEL_DATA string; the vanilla swords' and the bow's item definitions
  (`assets/minecraft/items`) pick its model, otherwise the normal look. The tooltip says "Skin: Firebird". Textures by
  `tools/make_weapon_skins.ps1` (all drawn from scratch: a little drawing engine per skin), which also writes their **3D
  models** (`models/item/skin_*.json`): every pixel a little box as thick as its part (a chunky pommel and guard, a round
  grip, the blade bevelled from a raised middle to thin edges; the bows' limbs thick, the string thin).
  **A skinned weapon IS the plain one** (the same item; the skin is one string): its damage, enchantments, durability,
  smith repairs, sharpening, sockets, rerolls, the netherite upgrade, the grindstone and everything else work and are
  kept exactly the same (checked through every system in the mod). It's only lost if the weapon itself is: salvaged,
  used up as the second bow in a bow repair, or the right-hand item of an anvil combine.
  - **Skin Kit** (a spray can in its skin's colours): at an anvil, a vanilla sword or the bow on the left and the kit on
    the right: it comes out with that skin, for 1 level; the kit is used up.
  - **Firebird Sword** (a diamond sword) and **Firebird Bow** (a bow), the Firebird skin on already (Bomb Site, Rare Special).
    Another Skin Kit on one gives it that skin and its plain name back ("Diamond Sword"), keeping everything else.
- **Recipes** (crate-only, `cases/CrateRecipes`): a rolled blueprint. **Right-click it to learn it** (it's used up);
  from then on **only that player** can craft its item, at a crafting table (3x3; the recipe type
  `capitalism:learned_shaped`, `cases/LearnedShapedRecipe`). Anyone else, or a Crafter block, gets nothing from the same
  grid. Learned recipes are kept for good (`ModAttachments.LEARNED_RECIPES`, through death). Already known: "You already
  know how to make...", and the recipe stays (give it to a friend). Icons by `tools/make_crate_recipes.ps1`.
  - **Grenade Recipe** (Classified, Supply Crate): **an Iron Ingot, a Gunpowder under it and an Iron Ingot under that (a
    column: crafting table only) makes a Grenade**. A **Grenade** (`cases/Grenade`, stacks to 16): **hold right-click** to pull the pin and aim (a dotted arc shows where it'll fly and a ring where it lands, `client/GrenadeAim`; it ticks as it cooks), **let go** to throw (1 s); **the fuse starts when the pin's out**, so holding it **cooks** it: it goes off sooner after it lands (held it in your hand, no wind-up pose); **held the full 3 seconds it goes off IN YOUR HAND**: you take half a point-blank blast (5 hearts), everyone near takes the blast as usual. It
    smokes, bounces off blocks and things, and **goes off 3 seconds after the pin's pulled**: a bang that **hits hard** (up to
    **10 hearts** right on top of it, nothing past 5 blocks) and a real shove, **breaks no blocks**, and **never hurts or moves the
    town's NPCs** (`Grenade.npc`: shopkeepers, the Fisherman, the Ol' Mayor, Grandpa Phoenix...).
  To add a recipe: a `CrateRecipes.Learnable`, its item (`ModItems`), its recipe JSON (`"learn": id`), a crate slot.
- **Skins on everything** (`WeaponSkins.skinnable`): any vanilla **sword, the bow, any vanilla pickaxe or axe, and every
  vanilla armour piece** (leather to netherite). Swords and bows have their own drawn shapes; pickaxes, axes and armour
  get the skin's **pattern painted over their real shape** (fire gradient, camo blotches, gold flecks, bone and blood,
  neon stripes, glowing veins, hazard olive), in 3D. **Armour shows its skin when worn too** (its equipment asset is
  swapped to `assets/capitalism/equipment/skin_<skin>.json`, both layers drawn from the diamond armour's shape). Every
  vanilla item definition keeps its own look as the fallback (tints, trims), written by `MakeGear` in the script.
  **Skinning keeps EXACTLY everything**: the whole item is copied (enchantments, damage, sockets and Molten Socket gems,
  sharpness, edge wear, stats rolled at the smith's, names) and only the look changes. The name reads **"Bow | Abyssal"**,
  and under it "A Bow with the Abyssal skin: everything else the same".
  **Skinned armour worn is 3D** (`client/SkinArmorLayer`): real pieces in the skin's pattern, plated, trimmed and riveted
  (`textures/entity/skin_armor/<skin>.png`): a crest, brow visor and cheek guards on the helmet; a breastplate, backplate
  and layered pauldrons with the chestplate; a belt and knee guards with the leggings; cuffs and toe caps with the
  boots. The worn armour itself is drawn at double detail with a bright trim along its edges and rivets; the armour
  icons have a raised rim.
- **Firebird powers** (only the Firebird Sword and Bow): what they kill **crumbles to ash** (the body's shape fills with
  falling grey ash, smoke and embers, then it's gone; drops kept) and **sets every monster within 3 blocks ablaze** (4
  damage, on fire 4 s; a kill by that fire does it again). The sword: a **full-strength hit sends a Flame Wave** forward
  6 blocks (a crescent of fire, 5 damage and fire to what it passes) on any strong hit (70% charged or more), at most once a second. The bow: a **fully drawn arrow is a
  Phoenix Arrow** (EVERY Firebird arrow bursts into fire where it lands; a fully drawn one flies on flapping wings of flame and bursts bigger: 4 damage and fire within 2.5
  blocks). Never breaks blocks, never hurts the town's NPCs or you.
- **Return To Fear** (`cases/ReturnToFear`; Classified in the Blood Moon Crate, and the Traveling Merchant sells it,
  `Town.md`): a little bone skull with glowing eyes. **Right-click: back to where you last died** (any dimension) with
  **1:00 each of Fire Resistance, Slow Falling and Water Breathing**, to get to your things. Used up. Never died, or died
  in the void: it stays in your hand. **You arrive rising out of a vortex of souls** (a ring of soul fire closing in, souls
  spiralling up round you, a deep whoosh, a moment of darkness, a burst of soul fire).
- **Knives** (crate-only Rare Specials, `cases/Knives`, `client/KnifeInspect`): the **Karambit** (Bomb Site: a steel finger
  ring, a curved black G10 grip with finger grooves, steel liners and screws, and a claw blade sweeping round a true arc,
  its edge on the inside of the curve, a ground bevel and jimping) and the **Butterfly Knife** (Phoenix's Stash: a satin
  clip-point blade with a hollow grind, a kick and a choil, between two channel handles full of round holes, torx pins and
  a black T-latch). Drawn at 64x64 (four times the skins' detail) as 3D models that thin to the edge. Real
  weapons, swords by tag (`data/minecraft/tags/item/swords.json`): enchanted, repaired (diamonds, at the Weaponsmith's
  table), sharpened, socketed and salvaged like any sword; diamond-grade durability.
  - **Left click: a fast, light slash** (4 damage, 3 attacks a second). **Right click: a heavy stab** (twice the damage,
    enchantments and all; a second before the next; it swings even if it misses). Its aim is forgiving (the server
    sees things a moment late): hitboxes count a little bigger, a little extra reach, and failing a straight hit, the
    nearest thing within 14 degrees of your crosshair.
  - **Very short reach: 1.75 blocks** (instead of 3): you have to be almost on top of them.
  - **Held in your hand** (`client/KnifeInspect.render`, called by `mixin/FirstPersonHandsMixin` instead of the game's
    held item): your arm, posed as an empty hand, and the knife in its fist (the grip `GRIP`, size `SIZE`), so every
    move is the hand's. **Two inspects each, the RARE one 1 time in 10:** the Karambit spins twice round your finger by
    its ring and the wrist rolls to show the blade (rare: three spins, flicked up tumbling, caught by the ring, spun
    back); the Butterfly Knife flicks shut and open handle by handle (rare: twice running, the second time thrown high
    tumbling and caught open).
  - **Your hand holds it** in first person (`mixin/FirstPersonHandsMixin` draws the arm, which the game leaves out when
    you hold an item), following every move. **Its own swings, not a sword's:** left click a quick slash swept right to
    left with a roll of the wrist; right click winds back and **drives the point forward** (0.48 s). **No knockback, ever**
    (`LivingKnockBackEvent` cancelled for knife hits), and no sword sweep.
  - **Backstab** (from behind them): the slash does double, the heavy stab four times (about 16: nearly a kill).
  - **F inspects it** instead of swapping it into your off hand (the server refuses that swap too), an animation only
    you see in first person; attacking, switching items or opening a screen stops it:
    - Karambit (2.4 s): lifted and turned toward you, a little wind-up, then thrown two and a half times round your
      finger, gliding to a stop, a flourish half a turn back, tipped over to see the other side, lowered.
    - Butterfly Knife (2.8 s): its handles swing shut one at a time (68 frames, a few degrees apart, so they move
      smoothly: `items/butterfly_knife.json` picks one by the item model property `capitalism:knife_inspect`), each with
      a flick of the wrist; tossed up and twirled once round while shut; flicked open again handle by handle; the blade
      turned to the light; lowered.
  - Smaller in the hand than a sword (their models' display). Textures, 3D models and the butterfly frames by
    `tools/make_weapon_skins.ps1` (`MakeKnives`; the flip's timeline is its `Flip`, matching `KnifeInspect.butterfly`).
- **Phoenix Wings** (crate-only, the Back slot, `client/WingsLayer`): fiery feathered wings, gold leading edges, orange
  coverts, red-to-dark-red flight feathers. Standing, they fold back along the body and breathe; sprinting, they half
  open and beat; in the air, they spread and flap and drip little embers. **They never let you fly:** wearing them gives
  **constant Slow Falling** (`cases/PhoenixGear`, topped up every second), so you drift down with them spread.

## Keys found around the world: OFF (`cases/CaseDrops.FOUND_KEYS = false`)
Keys are **only bought** in the Key Shop (or given for Boot Camp and the missions). Nothing drops one. When it was on:
- A **monster** a player kills: **0.3%** a Supply Key; on a **Blood Moon** night **1.5%** a Blood Moon Key instead.
- A **Blood Moon boss**: **always** a Blood Moon Key (dropped where it dies).
- A player killed by a player during **The Purge**: **10%** a Purge Key.
- **Fishing:** **0.5%** a Waterlogged Key, straight into your inventory.
- A **bounty** turned in (`bounty/Bounties.turnIn`): **10%** a Supply Key.
The action bar says "📦 A Supply Key dropped!" (or came up on your line / was thrown in with your pay). A found key
still needs the Terrorist Room Key to be used.

## Tests
- `cases/PhoenixTests` (`gradlew runGameTestServer`):
  - `phoenix_boot_camp`: all eight chapters (only the right monster, skeletons only by arrow, spiders only at night,
    no reporting in short, the rewards, the Terrorist Room Key and Supply Key; hidden name); the Key Shop (each key its
    own NPC price, all different, only the Supply Key at first); every crate mission (counts only its own kills, the
    Purge's only then, Red Night only a Blood Moon boss, bosses shared by everyone who hurt them, Breach needs both);
    Purchase (a cart of several keys paid at once; an empty cart, too little gold or a locked key buys nothing); the
    admin step through all 13.
  - `phoenix_crates`: a prize in every tier for every crate, no Elytra or crests, each star in one crate only, the
    Knockback II crossbow and the Great lesson book, a Skin Kit at the anvil (enchantments kept, not on a pickaxe), the
    Grenade Recipe (learned by right-click, only the learner crafts Grenades), a Grenade going off (hurts, breaks no block), the
    Firebird Sword and Bow, the odds over 50,000 rolls, locked without the Terrorist
    Room Key, its own key only, a key used but never the crate, Open only on the crate looked into and only within
    reach, the prize waits for its claim.
  - `phoenix_rooms`: the door stays locked without its key, opens with it (both halves), shuts by itself, opens from
    inside without a key; the Dud TNT.
- `gradlew runPhoto -Pphoto=phoenix`: him in a bunker (front, side, face, back), Boot Camp, the Key Shop (empty, then
  with a cart), the Terrorist Room (the crates, the door, the decorations), a crate's prizes, the reel spinning and
  slowing, the prize, the items, the Headwrap worn, the skins in the hotbar, the Wings folded and spread.
