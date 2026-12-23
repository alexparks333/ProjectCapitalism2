# The Smiths

Three smith jobs: **Weaponsmith**, **Toolsmith**, **Armorsmith**. They share one set of systems (tables, lava,
repairs, rerolls, sockets, salvage, wear). This page is the overview; the details live in `Weaponsmith.md`,
`Toolsmith.md`, `Armorsmith.md`, `Sockets.md` and `LavaCreator.md`. Most of the code is in `weaponsmith/`.

## Who makes what
| Gear (iron / diamond) | Weaponsmith | Toolsmith | Armorsmith | Everyone else |
|---|---|---|---|---|
| Swords | plain material | Compacted | Compacted | Compacted (double cost) |
| Spears (iron, diamond) | plain material | Compacted | Compacted | Compacted (double cost) |
| Axes | plain | plain | Compacted | Compacted |
| Pickaxes, Shovels, Hoes | Compacted | plain | Compacted | Compacted |
| Helmets, Chestplates, Leggings, Boots | Compacted | Compacted | plain | Compacted |
| Bows, Crossbows | yes | no | no | no |
| Arrows / Spectral / Tipped | 4 / 4 / 16 | 2 / 2 / 8 | 2 / 2 / 8 | 2 / 2 / 8 |
| Netherite Sword, Netherite Spear | yes | no | no | no |
| Netherite Axe | yes | yes | no | no |
| Netherite Pickaxe / Shovel / Hoe | no | yes | no | no |
| Netherite armor | no | no | yes | no |

- **"plain material" / "plain" = only at that smith's own crafting table** (below). Anywhere else (any ordinary
  crafting table, the 2x2 grid, a Crafter) a smith uses the Compacted recipe like everyone else.
- **Netherite** is made the vanilla way, at the Smithing Table (template + diamond item + Netherite Ingot); only the smiths in the
  table above get a result (`WeaponsmithRules.checkSmithing`), everyone else sees nothing and "Only ... can make ...".
- **Compacted Iron / Diamond:** 2 of the material side by side, anyone can make them. And back: one in any crafting
  slot gives the 2 back (`iron_ingot_from_compacted_iron`, `diamond_from_compacted_diamond`). Gold, wood, stone, leather gear is vanilla for everyone.
- Recipes are `capitalism:job_shaped` (`"job"` = one job or a list) and `capitalism:job_imbue` (Tipped Arrows) overriding `data/minecraft/recipe/`. They only win because `neoforge.mods.toml` loads this mod AFTER NeoForge.
- Creative mode skips the crafting rules, but not the stat rolls (those follow your real job).

## Rolled stats (every sword, spear, mace, tool and piece of armor in the world)
| | Everyone else / loot / trades | Weaponsmith / Toolsmith / Armorsmith | Grail (1 in 150, smith only) |
|---|---|---|---|
| **Sharpness** (swords, spears, the mace: damage %) | 60-110 | 78-120 | 135 |
| **Edge** (swords, spears, the mace: hits before dull) | 113-169 | 150-225 | 263 |
| **Tool Efficiency** (pickaxe, shovel, axe mining speed %) | 75-105 | 85-110 | 125 |
| **Armor Protection** (helmet, chestplate, leggings, boots: armor and toughness %) | 75-105 | 85-110 | 125 |

- Rolled once: as the item leaves the crafting result slot, when loot is generated, or within a second of landing in an inventory. The result slot shows "?/max" (the best **you** can roll, Grails hidden).
- Sharpness scales the weapon's own Attack Damage; Efficiency scales the tool's own speed; Protection scales the piece's own armor and toughness (`weaponsmith/ArmorForging`, settings `armorProtection*`, `smithArmorProtection*`, `armorGrail*`). Enchantments, Strength and Haste add on top in full. A dented piece loses its share on top.
- **Axes go dull from fighting too:** each landed hit wears them 3 (a block mined wears 1; `Sharpness.AXE_HIT_WEAR`); a dull axe mines slower AND hits for half (a Tool Whetstone fixes both). Swords, spears and the mace are sharpened at a Sword Whetstone.
- **Reroll Tokens** (Iron / Diamond / Netherite; any smith table: Name Tag + the gem, 100 lava): item + the token of its material at its smith table = brand new stats, rolled with the smith's ranges, 100 lava.

## Wear: dull swords, dull pickaxes, dented armor
| | Wears by | Lasts | Worn out | Fixed at |
|---|---|---|---|---|
| Sword | each hit | its rolled Edge | half its damage | **Sword Whetstone** (Weaponsmith) |
| Pickaxe, Shovel, Axe | each block: ores and most blocks 1, plain stone / cobblestone 2, deepslate 3, Obsidian 100 | wood 113, gold 158, stone 225, copper 270, iron 450, diamond 675, netherite 900 | half its mining speed | **Tool Whetstone** (Toolsmith) |
| Armor (each piece) | each hit you take that armor blocks | leather 45, gold 54, chain/copper 68, iron 90, diamond 135, netherite 180 | half its armor & toughness | **Armor Whetstone** (Armorsmith) |

- **All of these numbers are server settings** (`[weaponsmith]` in `capitalism-server.toml`, the admin panel's Wear &
  tear tab), the defaults are what's shown above: the roll ranges and Grail values and odds (`swordEdgeMin`...,
  `smithSwordSharpnessMax`..., `swordGrailOdds`, `toolEfficiencyMin`..., `toolGrailOdds`), the iron figures
  (`pickaxeBlocksBeforeDull`, `armorHitsBeforeDented`) with each material as a multiplier of iron (`toolWearWood` 0.25,
  `toolWearStone` 0.5, `toolWearCopper` 0.6, `toolWearGold` 0.35, `toolWearDiamond` 1.5, `toolWearNetherite` 2;
  `armorWearLeather` 0.5, `armorWearGold` 0.6, `armorWearChainmail`/`Copper` 0.75, `armorWearTurtle` 1,
  `armorWearDiamond` 1.5, `armorWearNetherite` 2), `obsidianWear` (100), `stoneWear` (2: stone, cobblestone, granite, diorite, andesite, tuff, calcite, dripstone,
  basalt, blackstone, end stone; not netherrack: it's mined so much, 1; so strip-mining dulls a pickaxe faster than mining ores), `deepslateWear` (3:
  deepslate and cobbled deepslate; `Wear.wearFor`), and what worn out does (`dullDamageMultiplier`,
  `dullToolSpeed`, `dentedArmorShare`, all 0.5). **Swords by material:** `swordEdgeWood` ... `swordEdgeNetherite`
  multiply a sword's rolled edge (all 1 by default: a sword's edge doesn't depend on its material unless you set one).
  Material multipliers and the worn-out shares work on gear already out there; roll ranges only on new rolls.
- Signs: red chat message, "Dull" / "Dented" in front of the name, red tooltip lines, the hairline bar under the durability bar turns grey, and a small red **"D"** shows in the bottom-left corner of the icon (swords, pickaxes, axes, shovels, hoes, armor; `client/ClientModEvents` DULL_D).
- Whetstones: Grindstone + Compacted Iron at that smith's table. **Only that smith can make one; anyone can place and use it** (right-click with the item and a Water Bucket in your inventory). **One use:** the Whetstone breaks (no drop) after it sharpens / un-dents something, so you need a new one each time (creative keeps it).

## The smith crafting tables
**Weaponsmith Crafting Table, Toolsmith Crafting Table, Armorsmith Crafting Table** (`SmithCraftingTableBlock`,
`SmithCraftingMenu`, `client/SmithCraftingScreen`; textures `tools/make_smith_crafting.ps1`). The only place a smith's cheap
iron and diamond gear (the "plain" column above: 3 Diamonds for a pickaxe, not 3 Compacted) can be made, so people come
to the shop for it: a smith can't make it at someone's house or down a mine.
- **Recipe** (that smith only): **4 Compacted Iron in the top-left 2x2, and an Iron Sword / Iron Pickaxe / Iron Helmet in the
  bottom-right corner.**
- **Only that smith opens it** (`JobEvents`). It's a full 3x3 crafting table: every ordinary recipe works too.
- **Runs on lava** like the smith tables: a fuel slot under the result (Lava Bucket = 1 bucket, Refined Bucket of Lava = 2),
  a tank of 4 buckets shown as the glowing column on the right. **Each piece of cheap gear burns 0.5 bucket (iron) or 1 bucket
  (diamond)** (`SmithCraftingMenu.IRON_LAVA` / `DIAMOND_LAVA`), taken as it leaves the result slot. Too little lava: no
  result, "Needs Lava" in red under the arrow. Ordinary recipes burn nothing.
- **Stays where it's placed:** strength 40 (Obsidian is 50), an **iron pickaxe** or better mines it (`needs_iron_tool`), and
  it **drops nothing** (no loot table; its lava goes with it).
- **The look:** the smith tables' molten forge: a 3x3 grid in an ember-cornered tray, a forged arrow that lights up (a light
  sweeps along it), the result well that glows and throws sparks when it's the smith's cheap gear, the lava it'll burn
  under the arrow, the faded emblem of the smith's gear behind the grid, embers rising off the lava column.
- How it works: the 20 iron/diamond gear recipes in `data/minecraft/recipe/` are `job_shaped` with `"smith_table": true`;
  `JobShapedRecipe.assemble` asks `SmithCraftingMenu.smithCraft`, which only gives the item when the crafter's open menu is
  their own smith crafting table with the lava for it (creative: anywhere, free, except at the table where it needs lava).

## The smith tables
Weaponsmith Table (walnut), Toolsmith Table (oak), Armorsmith Table (crimson). Same block, same menu
(`SmithTable`, `SmithTableBlock`, `SmithTableBlockEntity`, `SmithTableMenu`, `client/SmithTableScreen`). Only that job can use it.
- **Look:** dark molten forge (`tools/make_smith_gui.ps1`), a faded emblem of the table's gear behind the slots, embers off the lava gauge.
- **Slots:** big slot (the item) + small slot (material / ingredient), result, fuel slot, lava gauge.
- **Lava:** Lava Bucket = 1 bucket, **Refined Bucket of Lava** = 2. Tank holds 4. Lost if the table is broken.

| Big + small | Weaponsmith | Toolsmith | Armorsmith | Cost |
|---|---|---|---|---|
| Grindstone + Compacted Iron | Sword Whetstone | Tool Whetstone | Armor Whetstone | 250 lava |
| Name Tag + Iron / Diamond / Netherite | Reroll Token | Reroll Token | Reroll Token | 100 lava |
| Item + its Reroll Token | swords | pickaxes, shovels, axes | | 100 lava |
| Item + Molten Socket | swords | pickaxes and axes | armor | 30 XP levels |
| Damaged item + its material, **Forge** | weapons | pickaxes, shovels, hoes, axes | armor | dent game, lava, XP |
| Gear + Salvage Hammer, **Salvage** | any gear | any gear | any gear | 100 lava, 1 hammer use |

### Repairs (the dent game)
The **only** way to repair gear (the anvil, grindstone and crafting grid don't repair anything; the anvil is for
enchanting). Damaged item + 1 of its material, press **Forge**: glowing dents pop up on the item's own pixels; click them
before they cool. More damaged = more dents (4-14), faster. All dents = a full anvil repair (25%); Compacted Iron /
Diamond = double the repair for double the XP. **XP:** Netherite 5, Diamond 2, else 1 (x2 Compacted). Lava: 100. The Armorsmith also mends **Elytra** (Phantom Membrane); the Toolsmith **shears** (Iron Ingot) and **fishing rods** (String).
While no smith of that job is online, their **NPC** repairs too: 30% per repair for 2-50 gold by material, and sells
that smith's Whetstone (3 gold, 8 per restock); the Weaponsmith NPC also sells Bows (3 gold, 8 per restock), the Toolsmith NPC Scythes (6 gold, 4 per restock); Scythes repair at the Toolsmith Table. See `NPCs.md`.

### Salvage
**Salvage Hammer** (iron T: `III / .I. / .I.`, only smiths can craft it, 35 uses). Gear + hammer -> 1 of its material
(gold, iron, diamond, netherite, copper), into your inventory, plus the gem from its socket.

## Molten Sockets (see `Sockets.md`)
1% drop from really hard mobs (2% with an Emerald sword); the Wither and Ender Dragon always drop one. A smith sets it
for 30 levels; the same smith sets gems in it at their table (1 level each), and breaks them out (the gem is lost).

**Every gem and what it does, per kind of item: `Sockets.md`** (Lapis, Redstone, Emerald, Quartz, Prismarine, Echo
Shard, Bone, Ice, Blaze, Amethyst, Glowstone, Ghast Tear, Slime, Rabbit Foot, Diamond, Flint...). Kept in one place so
it never goes out of date here.

## Lava Creator (see `LavaCreator.md`)
Only smiths craft it and use it (`occupation/JobEvents`; hoppers still feed one): water + Blaze Powder + an empty Bucket -> a Refined Bucket of Lava every minute.

## Testing helpers
- `/admin dmg <amount>` (ops): damages the item in your hand (never breaks it).
- `/pick` (a fresh player) and the creative tab have everything. Restart the server after the mod is rebuilt.

## Known limits / not done yet
- **Shields, bows and crossbows** have no stats or wear. The **mace** can't be rerolled (no Reroll Token matches its
  Breeze Rod).
- **Swords aren't tiered by material** (iron and diamond roll the same Edge); pickaxes and armor are.
- **Netherite armor** can be made by anyone (only weapons, axes and tools are job-locked).
- **The dent game runs on the player's computer:** a hacked client could fake a perfect score.
- **Lava in a smith table and water in a Lava Creator** are lost when the block is broken.
- A Weaponsmith crafting an axe rolls the everyone-else Efficiency (only Toolsmiths forge better tools).
- **Placeholder number:** repair lava (100). Everything else has been tuned.
- **Emerald armor discount** works at every NPC shop (`economy/NpcPricing`, all discounts capped at 30%); vanilla
  villagers aren't affected.
