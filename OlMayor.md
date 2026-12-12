# The Ol' Mayor

A hidden character: the town's founder, rocking in a secret room under the Town Hall. Each player follows his story
on their own; finishing it gives them **his Key**, which opens his **Old Trunk**, a big chest where he sells his things
for **Raw Cod**: his blessing, a rocking chair, his old fishing rod, his hat, his ear trumpet, his lantern, a cod
cannon, his spectacles and a Molten Socket.

## Him (`town/OlMayor`, `client/OlMayorModel`, `OlMayorRenderer`)
- An old man with a bald head and a white fringe, bushy white brows, round gold spectacles and a big white beard; a red
  plaid flannel shirt under faded denim overalls (bib, pocket, straps, brass buttons); brown work boots. He sits in an
  oak **rocking chair** (curved rockers, a tall slatted backrest, armrests, a quilted red leather cushion) that's part of
  his model, and **rocks back and forth** (one rock every 3.5 seconds, `OlMayor.ROCK_TICKS`). He makes **no sound at all**
  (no voice, no chair creaks: he's hidden). His head follows you (up to 70 degrees each way); his chair never turns.
- Texture: `textures/entity/ol_mayor.png`, drawn by `tools/make_ol_mayor.ps1`.
- **Hidden:** his name shows only when you look right at him, and **never through walls** (`isDiscrete`, like a
  sneaking player's).
- Can't be hurt or pushed, never despawns, never leaves his spot.

## Admin commands (ops only, under `/admin npc`: nobody else sees them)
- `/admin npc olmayor`: he sits exactly where you stand, facing the way you face. Any other Ol' Mayor goes.
  `/admin npc olmayor remove` takes him away.
- `/admin npc olmayor trunk`: his Old Trunk sits where you stand, facing your way (snapped to a side), and you're lifted
  on top of it. Any other trunk goes. `/admin npc olmayor trunk remove` takes it away.
- `/admin npc olmayor key <player>`: a new key, for a player who lost theirs.
- `/admin npc olmayor progress <player>`: their chapter; `reset` forgets they ever met him; `set <1-8>` puts them on
  a chapter (8: the story's done; no key is given that way, use `key`).

## His story (`town/OlMayorQuest`)
Right-click him: his screen (`client/OlMayorScreen`), an old letter: the chapter, a dot per chapter, what he says, and
"What he needs" with what you have of each thing, the reward and the button (Hand it over / Tell him / Give 10 gold),
lit only when it's all there. **Each player has their own progress** (saved with the world, `capitalism:ol_mayor`).
Meeting him starts chapter 1.

| # | Chapter | Task | Reward |
|---|---|---|---|
| 1 | A Hungry Old Man | He's starving, hasn't had a good fish in ages: bring **5 raw Cod or Salmon** (any mix) | 1 gold |
| 2 | The Creaky Chair | The leather on his chair's worn through: bring **8 Leather** | 1 gold |
| 3 | Time Slips Away | He can't tell day from night down there: bring a **Clock** | 2 gold |
| 4 | Noises Above | Moaning and scratching above him every night: defeat **10 zombies at night** | 3 gold |
| 5 | The First Tax | "Hand me ten gold. No questions." **Give him 10 gold** (he pockets it) | nothing... yet |
| 6 | The Founder's Seal | Bring a **Diamond** | **15 gold** (your tax back, with interest) and a signed book, *The Founding of the Town* (`BOOK_CHAPTER`; one page hints at Grandpa Phoenix under the docks, `Cases.md`) |
| 7 | The Lock From Below | His trunk's lock is netherite; he lost the key down a lava crack: bring a **Netherite Ingot** and he forges a new one | **the Ol' Mayor's Key** |

- **Kinds of task** (`OlMayorQuest.Task`): bring him things (taken from your inventory; a need can take any of a few
  items, like Cod or Salmon), defeat something (`Hunt`: counted from when the chapter started, kills by you or your
  arrows; Noises Above counts only zombies killed **at night**: every kind of zombie, husk, drowned, zombie villager,
  not zombified piglins; the action bar shows "Night zombies: 3 / 10"; a daytime kill says he only hears them at night),
  or give him gold (from your inventory).
- Everything can be done without a job.
- The story: he founded the town sixty years ago; when the gold came, neighbours became customers and he stepped down
  and hid. His last words: a town's worth is its people, not its gold.
- Change the story, tasks, rewards or trunk in `OlMayorQuest.CHAPTERS` / `EPILOGUE` / `TRUNK` (one place).

## His Old Trunk (`town/OlMayorTrunk`, `client/OlMayorTrunkRenderer`, `client/OlMayorTrunkScreen`)
- A big old-school chest, about **twice a chest's size** (28 x 19 x 16 pixels): dark oak boards, iron bands over the
  body and the lid, brass corners, a brass lock with a keyhole, iron handles, little brass feet, red velvet inside.
  Texture `textures/entity/ol_mayor_trunk.png`, drawn by `tools/make_ol_mayor_things.ps1`.
- It's solid (you walk into it), can't be hurt, pushed or moved. An admin places it (above).
- **Right-click it with the Ol' Mayor's Key anywhere in your inventory**: the lid swings up (and shuts a few seconds
  later) and his shop opens. Without the key: "Locked tight", and the locked-chest sound.
- **He only takes Raw Cod.** The shop (two things to a row, four to a page: Back / More) shows each thing with his note, its price in cod, and how much cod you're carrying.
  (Not an NPC gold price, so not `npcPrice`: like the Whisperer's emeralds, CLAUDE.md.) The key isn't used up.

| Item | Price | What it does |
|---|---|---|
| **Mayoral Blessing** | 96 Raw Cod | A book, read like a Librarian's skill book (hold right-click, 25 seconds). Then **for good, even through death**: in the town area your **food, thirst and hearts all come back on their own** |
| **Rocking Chair** | 32 Raw Cod | The twin of his. Place it, sit in it, rock it with **forward / back** |
| **Old Faithful** | 10 Raw Cod | His fishing rod: fish bite faster, and it only ever catches **Cod and Salmon**. Never breaks, can't be enchanted |
| **Founder's Hat** | 45 Raw Cod | A cosmetic straw boater (head slot) |
| **Ear Trumpet** | 150 Raw Cod | Hold it to your ear: everything alive within 20 blocks shows **through walls** for a few seconds. Rests a minute |
| **Daylight Lantern** | 120 Raw Cod | Hold it underground: **glowing dust lights the way you came**, back to where you last saw the sky |
| **Cod Cannon** | 99 Raw Cod | A cod-loaded blunderbuss: aim with right-click, fire with left-click, reload with R (uses a Raw Cod, 2.5 s) |
| **Founder's Spectacles** | 75 Raw Cod | His gold reading glasses (head slot): **the health of whatever you look at**, up to 32 blocks |
| **Molten Socket** | 80 Raw Cod | One Molten Socket (`Sockets.md`). **One per player, ever** (`Ware.once`, remembered in `ModAttachments.OL_MAYOR_BOUGHT`, kept through death): bought, its button says "Bought" |

### The Mayoral Blessing (`town/MayoralBlessing`, `OlMayorItems.Blessing`)
- Saved on the player (`ModAttachments.MAYORAL_BLESSING`, kept through death). Can only be read once (a second copy
  stays in your hand). Shows in Wellness > Buffs & Debuffs (Traits card, "Blessing").
- While you're in the **town area** (the protected town center, `Town.protectedArea`, any height, Overworld), **every
  5 seconds** (`MayoralBlessing.EVERY_TICKS`): half a heart, half a drumstick and half a water drop back, each only up
  to its full bar (a bar a Poor diet or Low purity lowered stays lowered).

### The Rocking Chair (`town/RockingChair`, `OlMayorItems.Chair`, `client/RockingChairRenderer`)
- Right-click the ground to place it, facing you. Right-click it to sit (you face the way it faces; your head turns).
- **Hold forward (W) to rock forward, back (S) to rock back**: each push swings it further (up to `MAX_TIP`), and
  it rocks itself to rest when you let go. It creaks at the end of a good swing. Sneak to get up (you step out in
  front of it). The rock is worked out on the server from your keys, so everyone sees you rock.
- Sitting in it in first person, you don't see its backrest (`RockingChairRenderer`: rocked forward it would swing
  through your head and fill the view). Everyone else, and you in third person, sees all of it.
- Its owner picks it back up with **sneak + right-click** or a punch (back into their inventory). Nobody else can.
  If the floor under it goes, it drops as an item.
- Drawn with the Ol' Mayor's own chair (`OlMayorModel.chair`, the same texture).

### Old Faithful (`OlMayorItems.OldFaithful`)
- His fishing rod, a real fishing rod in every other way. **Fish bite 10 seconds sooner** (like Lure II, on top of
  Fisherman's Patience and Quick Bite: `mixin/FishingRodItemMixin`, `OldFaithful.LURE_SECONDS`).
- **Only ever Cod (70%) or Salmon (30%)**: no junk, no treasure, no rare catches (`fishing/RareCatchModifier`,
  `OldFaithful.haul`).
- **Never breaks. Can't be enchanted**: not at an enchanting table (it isn't enchantable), not with a book at an anvil
  (`supportsEnchantment` is false).

### The Founder's Hat
- A cosmetic hat like the Traveling Merchant's (`client/CosmeticHatLayer`, head slot, no armour, no effect): a
  flat-topped straw boater with a navy band, a red stripe and a gold town pin. Icon in `tools/make_cosmetic_hats.ps1`.

### The Ol' Mayor's Key (`OlMayorItems.Key`)
- From the last chapter (The Lock From Below, a Netherite Ingot). Doesn't stack. Opens the trunk while it's anywhere in your inventory. It's an item like any
  other: it can be dropped, lost or given away (a friend holding your key could shop before finishing the story).

### The Ear Trumpet (`OlMayorItems.EarTrumpet`, `client/EarTrumpetClient`, `network/EarTrumpetPacket`)
- **Hold right-click for a second** (held up like a spyglass). The server finds everything alive within **20 blocks**
  (`RANGE`: mobs, animals, players, him; not you, spectators or armour stands) and tells only your client.
- On your screen: a ring of pale dust rolls out from you (`WAVE_SPEED` 1.25 blocks a tick), and each thing it reaches gets
  an **outline you see through walls** (like Glowing, but only you see it: `mixin/MinecraftMixin`), coloured by
  `mixin/EntityRendererMixin`: **monsters pale red, players pale gold, everything else pale blue**. It lasts 6 seconds
  (`HEAR_TICKS`) and flickers out at the end. The action bar says how many things you heard.
- Then it **rests for a minute** (`COOLDOWN_TICKS`, the item cooldown).

### The Daylight Lantern (`OlMayorItems.DaylightLantern`, `town/DaylightTrail`)
- **Every player's way back is remembered, lantern or not** (`ModAttachments.SKY_TRAIL`, saved: logging out underground
  keeps it): seeing the sky (from your eyes) starts it fresh where you stand; out of the sky, a crumb every 1.5 blocks you
  move. Coming back within 2 blocks of an older crumb (a loop, a dead end you walked out of) **cuts everything after
  it**, so the trail is always the shortest way you've actually walked, never a circle; walking back out shortens it.
  A jump of more than 48 blocks (a teleport) or another dimension loses it until you see the sky again.
- **Hold it (either hand) where you can't see the sky**: every half second, glowing orange dust (only you see it) from
  your feet along the next 28 crumbs back, white sparkles at the sky end when it's in reach, and on the action bar
  "Daylight: 84 blocks back the way you came". No trail yet: "The lantern hasn't seen the sky with you yet."

### The Cod Cannon (`OlMayorItems.CodCannon`, `town/CodShot`, `client/CodCannonClient`, `network/CodCannonPacket`)
- **Ammo is Raw Cod from your inventory, like arrows for a crossbow: no Raw Cod, no shots.** One cod in the barrel at
  a time (`ModComponents.COD_CANNON_LOADED`, kept on the item).
- **R (the Reload key, Controls > Gameplay): reload.** Takes 2.5 seconds (`RELOAD_TICKS`, `COD_CANNON_RELOAD` on the
  item), uses up one Raw Cod when it's done (creative: free). Switch away mid-reload and it's lost (the cod stays yours).
- **Hold right-click: aim.** The view zooms in (`CodCannonClient.AIM_ZOOM`, straight on the camera like the spyglass,
  so the FOV Effects setting can't turn it off) and both arms hold it up (the crossbow-holding pose). Aimed shots fly
  fast and true (`AIMED_SPEED`, `AIMED_SPREAD`); from the hip they're slower and spray wide (`HIP_SPEED`, `HIP_SPREAD`).
- **Left-click: fire** (aiming or not). It never breaks a block or swings at a mob. Empty: a click and "Empty! Press R".
- Bottom middle, above the hotbar, while it's in your hand (out of the way of the shot): "Loaded" (green), "Empty:
  press R to reload" (red), or "Reloading..." with a yellow bar filling up.
- The muzzle smoke is shown to everyone else, never in the shooter's own eyes.
- The shot flies like a fast snowball. Hits something: a wet slap, **1 heart** of damage, a **big shove** away and up
  (`CodShot.SHOVE`, `LIFT`); the cod's gone. Hits a block: it flops down as a Raw Cod you can pick back up.

### The Founder's Spectacles (`client/SpectaclesHud`, `client/CosmeticHatLayer`)
- Worn in the head slot (no armour): little round gold rims on your face.
- Under the crosshair: the **name and health** (hearts, armour if any; green, yellow under 60%, red under 30%) of the
  living thing you're looking at, up to **32 blocks**, if no block is in the way. Unlike the health bars over hurt mobs
  (`NPCs.md`), it shows before the fight.

## Tests and photos
- `town/OlMayorTests`: `ol_mayor` (own progress per player, fish of either kind, short deliveries refused, zombies only
  at night and only after the chapter started, the gold chapter, the payback and the book, the Netherite Ingot for the key, reset, the hidden name
  tag) and `ol_mayor_trunk` (only with the key, only for cod, gold untouched; the Blessing once, food / water / hearts
  back in town but not outside, never past a full bar; the chair tips with pushes, never past its limit, comes to rest;
  Old Faithful for 10 cod, never enchantable, unbreakable, Lure II, 300 casts of the real fishing loot: only Cod and
  Salmon) and `ol_mayor_gadgets` (prices; the trumpet hears within 20 blocks, not further, not you, then rests; the
  lantern's trail: starts at the sky, a crumb a step, cuts loops, shrinks walking back, lost by a teleport or another
  dimension; the cannon: no cod no load, a 2.5 s reload using up one cod, no firing while reloading, one load one shot, a
  reload lost when put away; one Molten Socket each; the shove).
- `gradlew runPhoto -Pphoto=olmayor`: him in a cellar (front, side, rocking, face, back) with his trunk and a rocking
  chair, his story screen (chapter 1, Noises Above, the last chapter, done), the trunk shut / opening / its shop, the
  chair empty / sat in / rocked back / rocked forward in first person, the Founder's Hat worn, the items, the trunk's second page, the Spectacles (worn, and their
  readout on him), a cod in flight, the Ear Trumpet hearing mobs through the wall, and the Lantern's trail out.
