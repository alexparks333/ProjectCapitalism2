# Launch Checklist: playtest with friends, 2026-12-17

Everything in Project Capitalism 2, section by section. We go through it together: you test, tick boxes, tell me what
to change. Under each section, **Balance and loopholes** lists what the code review found (🔴 fix before launch,
🟡 should fix, 🟢 nice to have), with where it lives. Decisions we make get written under **Decided**.

Parts:
1. Jobs and the economy (jobs, gold, Banker, shops, investment, NPCs, death tax, bounties, town, real estate, mail, phone, admin)
2. Crafting jobs and gear (smith recipes, tables, stats, wear, repairs, sockets, enchanter, librarian, designer)
3. Food, survival and outdoor life (wellness, cook, bartender, cravings, farmer, pets, fishing, boats, back slot)
4. The world, events, crates and the casino (calendar, Blood Moon, Purge, decorations, Ol' Mayor, Phoenix, Big Wheel)

## Top fixes before the playtest (ranked across all four parts)

**Break the game (dupes, infinite money/XP, theft):**
1. [ ] 🔴 **Infinite XP on Harvest Festival**: the Transfer Tube's give-back gets the festival's 1.5x (Part 2 §7).
2. [ ] 🔴 **Gamble Case prints gold** once discounts stack; **NPC discounts reach 75% off** with no cap (Part 4 §5, Part 1 §6).
3. [ ] 🔴 **Hopper minecarts drain locked chests** (Part 1 §2).
4. [ ] 🔴 **Forced leases**: an agent can make anyone pay daily rent, forever (Part 1 §10).
5. [ ] 🔴 **Death tax dodged by a friend's punch** before dying (Part 1 §7).

**Undo the "players need each other" design:**
6. [ ] 🔴 **Villager trades and Mending** replace the smiths and the Enchanter (Part 2 §1, §5).
7. [ ] 🔴 **Spears** skip every smith rule (Part 2 §1).
8. [ ] 🔴 **Investment Chest ≈ 35 gold/hour idle** and **AFK fish farms ≈ 50-70 gold/hour** (Part 1 §5, Part 3 §7).

**Unfair or miserable in play:**
9. [ ] 🔴 **Wear counted before damage cooldowns**: armor dents in seconds in lava/fire/cactus, shield blocks dent,
   spam-clicks dull swords (Part 2 §4).
10. [ ] 🔴 **Gold-rush heal spam** with Gourmet kelp ≈ Regeneration III on demand (Part 3 §2).

**Next tier (🟡):** pet buff chaining; NPC Bartender alcohol warms (breaks the no-effects rule) and the NPC Cook's 30
Gourmet meats; rain freezes new players; town protection gaps (frames, stands, fire, liquids); shoves and Firebird fire
through the safe town; grenades too cheap and strong; Mayor switches with no cooldown; Purge farming with a friend;
Christmas presents re-claimed by dying; unrepairable Elytra; trait book odds uncapped; unkillable "Banker" name tags;
City Chest deposit sniping; Big Wheel `remove` loses offline players' gold; Transfer Tube without the giver's consent;
gold hidden in chest boats/donkeys; anyone claiming an unowned trained pet; Fermenter/Oven run by non-jobs via hoppers.

**Before the session:** decide `/gamerule pvp` (Part 4), and tell everyone the house rules (no AFK farms, no hacked clients).

## Decided
_(what we agree as we go: fixed, changed, or left as it is)_

**2026-12-09 (top 10):**
- **#1 XP dupe: fixed.** The Transfer Tube moves XP exactly; the festival bonus skips it (`XpTransfer.moving`).
- **#2 Gamble Case: fixed.** All NPC discounts together capped at 30% (`NpcPricing.MAX_TOTAL_DISCOUNT`: an NPC never
  sells below fair x1.05); Gamble prizes lowered (1/2/4/6, 12/16, 35/50, 120/200, 400/800): about 8.8 gold a case on
  average, under the cheapest key (10.5).
- **#3 Hopper minecarts: fixed.** A locked container only feeds hoppers its own owner owns (`mixin/HopperItemsMixin`);
  minecarts and other players' hoppers get nothing. (The owner unlocks the chest to use a hopper minecart.)
- **#4 Leases: changed to a handshake deal.** No rent is ever charged by the mod. Leasing lets the player build and
  use the lot; rent (daily, weekly, monthly) is agreed and paid by hand (`/pay`); the agent ends the lease (`evict`)
  whenever. The `rent` command is just the asking price on the sign.
- **#5 Death tax: fixed.** Untaxed only when a player (their arrow, their pet) landed the killing blow.
- **#6 Villagers and Mending: left as they are** (your call: villagers are fine).
- **#7 Spears: fixed.** Iron/diamond spears from plain material are Weaponsmith-only (others use Compacted); Netherite
  Spears Weaponsmith-only. (They still don't roll stats or go dull, like before.)
- **#8 Investment Chest: fine as it is** (your call). AFK fishing not decided yet.
- **#9 Wear: fixed.** Counted only when damage lands (after the hurt cooldown and shields); fire, lava, hot floors,
  cactus and berry bushes never dent armor. The sword-dull note moved above the hotbar.
- **#10 Gold rush: fixed by taking kelp out.** Cook-made Dried Kelp is never Gourmet any more (`CookMadeFood.makeCookMade`), so it
  can't be chain-eaten on a full bar. Other Gourmet food keeps the rush as it was.

**2026-12-09 (next tier):**
- **Town protection: fixed.** In town (not your own lot, not an op): item frames, paintings and armor stands can't be
  hit or used; flint and steel, fire charges, buckets (lava, water, powder snow...), axes, hoes and shovels do nothing
  on town blocks (doors, chests, buttons still work).
- **"Banker" name tags: fixed.** Only a /banker villager (named Banker AND standing still) is protected.
- **Chest boats / chest minecarts: fixed.** The first player to use one owns it; others can't open, ride or break it;
  its gold counts for its owner (net worth, death tax) (`economy/VehicleLocks`). Donkeys and llamas are not covered.
- **City Chest: left as it is** (see the note: the code does let deposits wait between trips).
- **Unclaimed trained pets: left as they are** (the trainer gives the buyer an Ownership Tag and watches them claim it).
- **Safe town vs shoves and fire: fixed.** Players, pets and animals in town are never hit, shoved or set on fire by the
  Cod Cannon, Grenades or Firebird gear (`Purge.sheltered`). Monsters in town still are.
- **Big Wheel refunds: fixed.** Taken away any way (the command, broken in Creative), everyone gets their bets and
  winnings back: now if online, at next login if not (`casino/CasinoRefunds`).
- **Transfer Tube: left as it is** (you want it exactly like that).
- **Pet buffs: left as they are** (chaining is fine).
- **Mayor's switches: fixed.** After its event is over, each kind of switch rests 2 days before it can be thrown again.
- **Purge: "No Rules" needs 2 player kills** (was 3). **Crate keys never drop any more** (monsters, Blood Moon,
  bosses, the Purge, fishing, bounties: `CaseDrops.FOUND_KEYS = false`): they're only bought (and given for Boot Camp
  and missions).
- **AFK fishing: fixed.** Rare catches only in open water (`RareCatchModifier`, Minecraft's treasure rule). No daily
  cap; the house rule is "no AFK fishing".

**2026-12-09 (Part 1 walkthrough):**
- **Starting jobs: (replaced 2026-12-09: no draft; jobs open at `/admin world start`, see Part 1 "Starting the world".)** Was: draft only (`JobDraft.starting`): no
  "/pick" on joining, the job screen greys a first job out until the draft. Wishing Star slots, Changing Stars and
  `/admin jobs reset` pick freely.
- **Guides reviewed** (every crafting grid matched the real recipes). Fixed: General (draft wording, a "Your Jobs"
  Getting Started page, Compacted only for iron and diamond, no numbers or selling tip, "open water" for rare fish);
  Weaponsmith (spears, Netherite Spear, Lava Creator, no stats); Toolsmith (whetstone does shovels/axes/knives,
  repairs shears/rods/Scythes, Lava Creator, no stats); Armorsmith (Elytra repair, shields shared with Weaponsmiths,
  dents only from hits that land, Lava Creator); Cook (Grill/Oven/Training Feed debuffs, plates without numbers);
  Bartender (Fermenter craft + Osmosis Machine debuffs, filters without counts); Pet Trainer (shorter entries);
  Farmer, Designer, Enchanter (polish); Librarian (the Whisperer stays a secret); Real Estate (command arguments,
  /pay); Insurance terms (the 10-gold pity rule, the 75-gold cap, Investment Chest and vehicles counted); the Real
  Estate job description (rent by hand).
- **Insurance:** Premium 10 gold a day (was 20), Blood Moon Insurance 15 gold (was 30), the death tax cap 90 gold (was
  75; now `deathTaxCap` in the admin panel, like the plan prices). The Investment Chest is no longer mentioned in the
  guides (players discover it).
- **Town Hall guide:** "The town will have a Mayor...". **Seared cuts:** every cut cooked perfectly gives Strength I for 1
  minute (Prime: 2). **Freezer Sling:** 14 slots (was 10).
- **Smith tables:** each is craftable only by its own smith. **Maces and spears** roll Sharpness and Edge and go dull
  (Sword Whetstone); **axes** dull from fighting too (Tool Whetstone; a dull axe hits for half). **Armor rolls
  Protection** (75-105, Armorsmith 85-110, Grail 125; admin panel settings), rerollable at the Armorsmith Table.
- **Ench-Removal:** the enchantment taken off comes back as an Enchanted Book of it (curses just burn away).
- **Librarian machines take fuel:** the Stitching Table burns coal (16 a book), the Knowledge Creator Ender Pearls (one
  makes 2 pieces). Ghost pictures show what goes in the Stitching Table's slots.
- **Seared cuts spoil:** 30 minutes from the Grill (a freshness bar like raw cuts). **Designer's Guide:** "Tell Your
  Customers!" first under Wearing Bags (bags spill when taken off; destroyed on death).
- **Grill:** a steak can only be flipped while FLIP! shows (early: "Not yet!"), so spam-flipping no longer saves it.
  Each steak rolls a hidden pace of 70-110% when it goes on. **1 coal per steak** (was 4 steaks a coal); no "steaks of
  heat" text, just "Add coal" when it's out.
  No Blaze Rods in the Grill (coal or charcoal only).
- **Water:** a lone source (a poured-out bucket, not endless water) is used up by a sip or a bottle: the "bucket of
  water in a cave" trick is closed.
- **Food / water audit fixes:** the gold rush has a 10 s cooldown (cookies and plates can't chain-heal); relogging no
  longer deletes a Balanced player's 11th drumstick, an Excellent one's bonus drop or the bonus-heart health; seared and
  raw fine cuts now count as protein in the diet; `/cravings` is `/admin cravings`.
- **Food / water decisions:** thirst never takes you below half a heart; Hot drain retuned (a full bar: 7:30 in the
  desert sun, 5:00 in the Nether); Purified Water = bucket + 3 Glass Bottles -> 3 bottles (was 8); bread and baked potato fill
  3, carrots 2 (was 2, 2, 1); the +2 hearts need a 95%+ diet (`dietExcellentScore`) with Excellent water. Cake, Poor
  diet's lost fast-healing and ocean water in a cauldron: left as they are.
- **Hammered:** 7 drinks in a day: 6 minutes of a big wobble, the view swimming in and out, staggering, Nausea waves.
- **Poor diet widened:** Poor is now 0-70% (was 0-44%) or any food group at 2% or less (was 0%; `dietStarvedGroupPercent`). Okay 71-89%. Spring Water bottles 3 per bucket (was 6). Phantoms stay vanilla.
- **Potions:** only Bartenders brew longer (Redstone) or level II (Glowstone) potions; everyone can brew level I. Dry-aging 20 / 40 min; Dry-Aged and Prime steaks can be craved.
- **Plates:** only Cooks can place them now (it was only checked for breaking and serving). Every seared cut counts as
  Gourmet (one from the creative menu too), so it can be plated. Vanilla food still has to be Cook-made (the gold "G").
- **Trait book odds: capped.** A book is never more than 15% likely to be a trait (`Skill.MAX_TRAIT_CHANCE`).
  Blood Moon Book odds still scale with the piece (not capped).
- **Molten Sockets from Endermen: kept** (no End farm planned).
- **Grenades vs bosses: fixed.** Blasts (Grenades, TNT) do 40% to Blood Moon bosses (a Grenade ≈ 8).
- **NPC drinks warming you: kept. NPC Cook's 30 meats: kept.**
- **Fermenter / Oven: fixed.** Only Bartenders can craft the Fermenter, only Cooks the Oven (`job_shaped`).
- **Rain freezing: kept** (2 minutes in the rain freezes you: get inside or get warm). **New-player warmth: no.** **Tool wear: kept** (it's there to fight strip mining).
- **Repairs: fixed.** Elytra at the Armorsmith (Phantom Membrane); shears (Iron Ingot) and fishing rods (String) at the Toolsmith.
- **Holiday gifts: fixed.** The Christmas present and festival gifts are remembered through death (`CalendarEvents.kept`).
- **Grenade recipe: makes 1, fine as it is.**


# Part 1: Jobs and the economy

## 1. Jobs

### Picking jobs (`/pick`)
- [ ] Join fresh: told to `/pick`; the screen shows Essential (left) and Fun (right), "0 of 1 picked" each.
- [ ] Pick one of each: the "This is for good" Yes/No bar; a full column greys out.
- [ ] Clicking a job you already have: "Your jobs are for good".
- [ ] As a Cook, Farmer is greyed out (and the other way round).
- [ ] Hover a job: its pros and cons.
- [ ] `/guides` shows only your jobs' guides plus the General Guide; each job guide has a Player Debuffs tab.

### Starting the world (admin, `Town.md` > Starting the world)
- [ ] (admin) `/admin world park <from> <to>` around the park; `/admin world spawn add` on each spawn spot; `status` shows both.
- [ ] Before the start: a new player arrives at a spawn point; can't walk, pearl or ride out of the park; job screen locked; food and water don't move.
- [ ] (admin) `/admin world start`: Fall 18 6:00 am, job screen opens for everyone, food and water full then draining; still held in the park.
- [ ] (admin) `/admin world release`: everyone can leave. A brand-new player joining now arrives at a spawn point and can leave and pick jobs straight away.
- [ ] Server restart after start + release: still started and released (nobody held, jobs open).
- [ ] (admin) `/admin world restart`: everyone online back at the park and held; a player who was offline is sent there on login; jobs and items kept.
- [ ] (admin) `/admin jobs reset <p>` asks `confirm` if they have extra slots; `/admin jobs clear <p>` keeps slots.

### Wishing Well and stars
- [ ] Fun/Essential Wishing Star at the well: a new slot; at 2 of a kind it refuses and keeps the star; empty hand: "bring a star".
- [ ] The well can't be broken in survival.
- [ ] Changing Star (at the well or anywhere): drop one job, pick one of the same kind, the change ends.

### Job perks and the food debuff
- [ ] Plain vanilla food fills half (Steak 2 drumsticks); Cook-made food is full.
- [ ] Spot-check one perk per job (Fermenter Bartender-only, Farmers' full harvest...).

**Balance and loopholes**
- 🟢 With an unused free slot, a Changing Star fills the free slot without ending the change and skips the draft check
  (`occupation/JobCommands.java:38,43,64`): an extra change, a way round the draft. Fix: block the star while a slot is free.

## 2. Gold, locks and the leaderboard

### Gold commands
- [ ] `/balance` (carried + storage); `/price` with an item in hand.
- [ ] `/pay <p> 5` holding only a Gold Block: 4 ingots change. Paying yourself / overpaying refused. Change drops if full.
- [ ] `/toggle leaderboard` hides/shows the sidebar.

### Dropped gold is its owner's
- [ ] Toss gold (Q): others, hoppers and foxes can't pick it up; "X's gold" when looked at; despawns after 5 minutes.
- [ ] A piglin still takes an ingot to barter.

### Container locks
- [ ] Place a chest: "Locked to you"; others can't open or break it; shift + right-click with an empty hand unlocks.
- [ ] Can't join a chest onto someone's chest or put a hopper under theirs; TNT doesn't break a locked chest.
- [ ] (admin) An op opens a locked chest with an "Admin: opening..." message.

### Leaderboard (net worth)
- [ ] Sidebar updates ~10 s; counts Ender Chest, owned chests, shulkers, bundles, backpack, Investment vault, Shopfront earnings.

**Balance and loopholes**
- 🔴 A hopper MINECART under someone's locked chest drains it (only block hoppers are checked:
  `economy/ContainerLocks.java:131-138`). Fix: refuse transfers out of a locked container into anything not its owner's.
- 🟡 Entity containers aren't locked or counted: chest boats (Boat Master sells them), chest minecarts, donkeys/llamas,
  allays, item frames (`economy/GoldMoney.java:110-116`). Gold there dodges the death tax and can be stolen.
  Fix: count + lock owned chest boats/minecarts, or warn in the guide.
- 🟡 Gold in unowned containers (structure chests, pre-lock containers) counts for nobody: a free tax-dodge stash.
  Fix: owner on first use.
- 🟢 Locks only check the main hand (`ContainerLocks.java:152`): a hacked client could open with the off hand. Fix: both hands.

## 3. The Banker
- [ ] (admin) `/admin npc banker` / `/admin npc banker remove`; he can't be hurt, not even `/kill`.
- [ ] Right-click sells one lot, shift + right-click the stack; paid in blocks, ingots, nuggets; leftover "N for M" pieces stay in hand.
- [ ] "I don't buy that" for arrows and gold. `/price` on a few items.
- [ ] (admin) `/admin panel` Banker tab: change a price, Save, it applies; the x2 multiplier; red "Pays..." capped rows.

**Balance and loopholes**
- 🟡 ANY mob named "Banker" (a name tag) is invulnerable to everything (`economy/BankerEvents.java:42-51`): an
  unkillable pet wolf for the Purge, an unkillable zombie by someone's base. Fix: only `/admin npc banker`-spawned ones (a tag).
- 🟡 Auto farms are a job-free money tap: sugar cane, cactus (1 nugget for 2), pumpkins (1 each) aren't touched by the
  Farmer harvest rule (`farmer/FarmHarvestModifier.java:88-89`). Fix: ~1 for 8, or the one-crop rule for non-player breaks.
- 🟢 The price map is rebuilt on every Banker click / `/price` / bounty roll (`BankerEvents.java:117`). Cache it.

## 4. Shopfronts
- [ ] Craft one; the owner copies a listing (click with an item on the cursor), stocks Storage, sets amount and price.
- [ ] A customer buys and gets change; the owner sees earnings and Collects.
- [ ] Price changed while a customer has it open: "This offer just changed".
- [ ] Sold out when storage is empty; exact match only (enchantments too).
- [ ] The owner can't buy from their own; shift + right-click shows the customer view; hoppers/explosions can't touch it.
- [ ] Break it (owner only): storage and earnings drop, never the listing pictures.

**Balance and loopholes**
- 🟢 Two friends can do each other's "Buy from / Sell from a Shopfront" bounties with 1 dirt for 1 nugget (one task a day: fine).

## 5. The Investment Chest
- [ ] (admin) Place from creative; unbreakable in survival.
- [ ] Gold ingots only, 3 slots (192 gold max), shift-click both ways.
- [ ] Next morning: a chat line, Ready goes up, Collect pays.
- [ ] Ready at 64 gold: "READY IS FULL", stops earning.
- [ ] `/admin calendar set` backwards pays nothing; a skipped night pays once.
- [ ] Vault gold counts in `/balance` and the death tax; gold waiting in Ready doesn't.

**Balance and loopholes**
- 🔴 A big free tap: 6% of 192 gold ≈ 11.5 gold per 20-minute day (`economy/InvestmentBank.java:101-107,235`) ≈ 35
  gold an hour per player, offline included, faster with sleeping. Work earns 25-60/hour. Fix: a lower rate (~1%),
  a lower cap, or pay per real hour / every 3 days.

## 6. NPC shops (job NPCs, Butcher, Boat Master, Traveling Merchant, Whisperer)

### Job NPCs
- [ ] (admin) `/admin npc setspot cook` (and the others), `list`, `removespot`.
- [ ] The NPC is there when nobody with the job is online; leaves ~10 min after one logs in (except its "in town" days).
- [ ] Can't be hit, pushed or killed; the shop closes past 8 blocks.
- [ ] Cook: Meals, Bites, Cooked, Pets tabs; fair x1.5 (Steak 3 nuggets); shared stock, SOLD OUT, restock after 20 min.
- [ ] Bartender: Cocktails, Shots, Water (75 bottles). Smiths: Repair tab (+30% durability, 2-50 gold) and Shop tab.
- [ ] Emerald-socketed armor: the discount line, 7.5% off per piece.

### Butcher and Boat Master
- [ ] Butcher (35% of days): 4 random cuts, the same all day; cuts start rotting when bought.
- [ ] Boat Master: boats and Premium boats; Legendary boats run out for good.

### Traveling Merchant (admin places)
- [ ] (admin) `/admin npc travelingmerchant` + `arrive`, `leave`, `status`; 5-8 shared wares, stamped SOLD.
- [ ] The Traveler's Lantern lights the day before he's due.

### Whisperer
- [ ] Walks the stone-brick streets; advice 1 gold; Knowledge Pieces 1-4 emeralds, 5 an hour server-wide, a restock countdown.

**Balance and loopholes**
- 🟡 NPC discounts stack with no cap: 4 Emerald pieces (30%) + Merchant's Ledger II (15%) + festival (20%) + Silver Tongue
  (10%) = 75% off, so 0.375x the fair price (`economy/NpcPricing.java:20-35`): NPCs undercut real players. Fix: cap ~30%.
- 🟡 The Cook NPC sells 30 of each full-strength cooked food every 20 min (`npc/NpcShops.java:63,144-151`): enough
  to feed the server, so the food debuff and the Cook job matter less. Fix: ~5 stock, or sell them as plain (half) food.
- 🟢 Traveling Merchant to Banker with a big discount: his Netherite Ingot can cost less than the Banker pays (at most ~22 gold a visit).

## 7. Death tax, Purgatory and insurance

### The death tax
- [ ] Die with 64 gold (32 carried, 32 in a chest): owe 16; the chat line; the top strip "☠ Death Tax: ... · /pay death".
- [ ] 10 gold or less: no tax. Very rich: capped at 75 gold.
- [ ] Phoenix Feather in the off hand: no tax, the feather's used up.
- [ ] Killed by a player outside The Purge: no tax.

### Purgatory
- [ ] Owing anything: ☠ before your name; can't mine, can't hit mobs, your pet does no damage; eating, chests, the
  Banker and `/pay` still work; monsters still hurt you.

### Paying
- [ ] `/pay death 3` pays part; `/pay death` takes from inventory, Ender Chest, your chests, then your dropped gold. Raw Gold refused.
- [ ] Gold in an unloaded chest: "Paid X of Y". `/deathtax` shows what you owe.
- [ ] (admin) `/admin deathtax <p>` and `forgive`.

### Insurance
- [ ] `/insurance quotes`, `buy silver` (starts next morning, premium taken that morning), `cancel`, `status`, `guide`.
- [ ] No gold carried at dawn: the plan lapses, no debt.
- [ ] `buy BloodMoonInsurance` (30 gold): a second refused; covers the next Blood Moon.

**Balance and loopholes**
- 🔴 A friend's punch within ~5 s of dying makes it a "player kill": no tax (`deathtax/DeathTax.java:139-142,180-185`,
  `getKillCredit`). Lava, falls, Blood Moon deaths all dodge the tax, insurance and Purgatory. Fix: outside The Purge,
  only skip the tax if a player landed the killing blow.
- 🟡 The 75-gold cap makes plans worthless for the rich (above 375 gold Bronze = no plan; above 500 Silver too:
  `DeathTax.java:106`). Fix: a cap per plan, or say so on the quotes.
- 🟡 Gold an agent puts in a City Chest counts for nobody (`economy/GoldLeaderboard.java:76-79`): up to 576 gold
  hidden from the tax. Fix: count deposits for the agent.
- 🟢 Premiums come only from carried gold: keep it all in a chest and the plan quietly lapses. Fix: warn the evening before.

## 8. Bounties (the Bounty Clerk)
- [ ] (admin) `/admin npc bountyclerk`.
- [ ] Today's Task shows the tier fee (Easy 2 nuggets, Medium 6, Hard 1 gold, Heroic 2 gold); take it, a new one appears for others.
- [ ] A second take the same day refused (countdown); replacing asks first; Abandon needs two clicks.
- [ ] A kill before taking doesn't count, one after does; deliveries take exactly the items; Turn In pays with a stamp.
- [ ] Ledger tab: boards with ◀ ▶; the race to 50 for a Fun Wishing Star.
- [ ] (admin) `tasks <p> [reset]`, `winners [reset]`.

**Balance and loopholes**
- 🟢 Cheap deliveries: 10-16 Raw Beef (pays 10-13 gold) costs ~5 gold at the Cook NPC; 2-3 Emeralds (16-22 gold) are
  near free from villagers. Fix: drop the emerald delivery, or no NPC-sold items in deliveries.

## 9. Town and Town Hall
- [ ] No breaking/placing in town (y 53 up) except ops, and a lot's owner/tenant on their lot. TNT does nothing. No PvP in town.
- [ ] `/townhall`; (admin) `/townhall appoint mayor <p>` (fanfare, a title), `remove <office>`.
- [ ] Mayor: `/townannounce hi`, `/townhall meeting`; Mayor or op: `/startvote`, vote yes/no ([Yes] button, `/vote no`), `/endvote`.
- [ ] Mayoral Chest: Mayor and Vice Mayor (not the Treasurer). Mayoral Door: Mayor only.
- [ ] (admin) `/admin teleport town`.

**Balance and loopholes**
- 🟡 Protection only stops block break/place (`town/TownProtection.java:36-50`): players can knock down item frames,
  paintings, armor stands, light fires, strip logs, till grass, likely pour lava/water. Fix: block buckets, flint and
  steel, tool right-clicks and hits on frames/stands in town for non-ops.

## 10. Real Estate
- [ ] (admin) Survey Stake corners, `/admin property create <name>`, green boxes while holding it; a City Chest and a For Sale by the City sign.
- [ ] An agent fills the City Chest over trips: slots red to green, the lot's theirs, change back, the chest vanishes. Non-agents can't open it.
- [ ] For Sale / For Lease signs only on your own lot; `price`, `rent`, `sell <p>`, `lease <p>`, `evict`, `list`, `/properties <name>`.
- [ ] Rent: paid daily; an offline agent is paid at login; a tenant who can't pay loses the lease.

**Balance and loopholes**
- 🔴 An agent can lease a lot to ANY online player without asking; they pay rent daily from their gold, can't leave,
  and the rent can be raised after (`realestate/Properties.java:117-120,152-162,186-207`; `PropertyCommands.java:153-163`).
  Fix: the tenant must accept, rent locked while leased, `/properties <name> leave`.
- 🟡 City Chest deposits belong to nobody: any agent can take another's deposit, or add the last item and get the lot
  plus all the change (`realestate/CityChestMenu.java:57`, `CityChestBlockEntity.java:98-119`). Fix: track who put what.
- 🟢 After an eviction the tenant can't break their own chests on the lot (they can still empty them).

## 11. Mailbox
- [ ] Craft (chest over two fences); others see 3 slots + **Drop Mail In**; the owner gets a chat line and chime, the
  flag goes up, "✉ 5" over it (owner only).
- [ ] Full box: leftovers come back when the menu closes. Owner-only break; hoppers can't touch it.
- [ ] Town Hall Mailbox: Mayor and Vice Mayor open it; everyone posts.

**Balance and loopholes**
- 🟢 Anyone can fill someone's 27 slots with junk (`mail/MailboxMenu.java:87`). Fix: an owner toggle to close the slot.

## 12. Phone
- [ ] Phone tab under Wellness or P: Messages, Contacts (online first), Yellow Pages by job, Settings.
- [ ] Text someone offline: an unread count at login.
- [ ] Call: rings out loud 30 s, a top card; answer; close the phone and the "On Call" bar stays; hang up.
- [ ] With Simple Voice Chat: proximity voice, calls at any distance, no port needed.
- ✅ `/admin phonedemo` removed for launch (2026-12-09); the demo stays for game tests and the photo shoot.

**Balance and loopholes**
- 🟢 No rate limit or block list on texts/calls (`phone/Phone.java:134,174`): spam chimes and ringing. Fix: a cooldown and a per-contact mute.

## 13. Admin tools
- [ ] (admin) `/admin panel`: Settings, Banker, Commands tabs; Edit, Save, Undo, Reset, search; changes logged.
- [ ] A non-op can't see `/admin` in tab-complete; the panel's save is checked server-side (`core/AdminPanel.java:212`).

**Balance and loopholes**
- 🟢 Several op commands live outside `/admin` (`/admin npc banker`, `/townhall appoint|remove`, `/admin property create|delete`,
  `/admin teleport town`, `/admin calendar set|next`, `/admin decorations`, `/admin discoveries`, `/admin event`, `/cravings`, `/admin fishlog`, `/dev`, `/dmg`).
  All op-gated (no hole), but against the CLAUDE.md rule.

## Docs that disagree with the code (Part 1)
- `NPCs.md` still says "(planned)" and that only the Cook is stocked (the Bartender and smiths are too); it lists 7
  cocktails (the code sells 14, all effect-free); it says the only discount is Emerald armor (also Merchant's Ledger,
  festivals, Silver Tongue).
- `Town.md` says the Bounty Clerk fee is a flat 2 nuggets (it's by tier, as `Bounties.md` says).
- Stale comments: `network/PickJobPacket` "Ops only"; `BankerEvents` mentions `bankPricesV4`.

---

# Part 2: Crafting jobs and gear

## 1. Who can craft what (job recipes, Compacted metals)

### Compacted Iron / Diamond
- [ ] Anyone: 2 Iron Ingots side by side (2x2 too) = 1 Compacted Iron; same with Diamonds. 1 Compacted alone = 2 back.

### Job-only vanilla recipes (`data/minecraft/recipe/` overrides)
- [ ] Iron/diamond sword from plain material: Weaponsmith yes; a non-smith gets nothing, the Compacted recipe works.
- [ ] Axes from plain material: Weaponsmith and Toolsmith; everyone else needs Compacted.
- [ ] Pickaxe, shovel, hoe from plain material: Toolsmith only.
- [ ] Helmet, chestplate, leggings, boots from plain material: Armorsmith only; others need Compacted (double cost).
- [ ] Shield: Weaponsmith/Armorsmith 1 Iron Ingot; everyone else 1 Compacted Iron.
- [ ] Bow and Crossbow: Weaponsmith only.
- [ ] Arrows: Weaponsmith 4, others 2; Spectral 4 vs 2; Tipped 16 vs 8.
- [ ] A Crafter block counts as "everyone else". Creative skips the rules.
- [ ] The recipe book as a non-smith on a job recipe: items placed, no result.

### Netherite (Smithing Table)
- [ ] Netherite Sword: Weaponsmith only ("Only Weaponsmiths can make Netherite Swords."). Axe: Weaponsmith or
  Toolsmith. Pickaxe, Shovel, Hoe: Toolsmith only. Netherite armor: anyone (on purpose).
- [ ] A rolled Diamond Sword upgraded to Netherite keeps its Sharpness and Edge.

**Balance and loopholes**
- 🔴 Spears skip every smith rule: no spear overrides in `data/minecraft/recipe/`, the Netherite Spear isn't gated
  (`WeaponsmithRules.java:267-277`), and spears never roll stats or dull (`Sharpness.java:253`). Fix: job_shaped spear
  recipes, gate `NETHERITE_SPEAR`, decide whether spears wear.
- 🔴 Vanilla villager trades are untouched: Armorers sell iron/diamond armor, Weapon/Toolsmiths enchanted diamond
  swords, axes, pickaxes, Fletchers bows and crossbows, Librarians Mending. A trading hall replaces three smiths and
  much of the Enchanter. Fix: remove/replace those trades (`VillagerTradesEvent`), or keep villages out of the world.
- 🟡 Iron/diamond horse armor and copper gear are vanilla for everyone (copper's fine; `Smiths.md:22` doesn't mention it).

## 2. Smith tables, lava and the Lava Creator

### Weaponsmith, Toolsmith and Armorsmith Tables
- [ ] Only that smith crafts it (`ISI / PMP / P P` with a sword, pickaxe or chestplate) and opens it.
- [ ] Lava Bucket in the fuel slot pours in (sizzle, empty bucket stays); Refined Lava = 2 buckets; the tank holds 4;
  with a full tank the bucket waits. Shift-click sends a lava bucket to the fuel slot.
- [ ] Empty tank: "Needs Lava" in red. Breaking the table loses the lava; closing gives items back.
- [ ] Grindstone + Compacted Iron = the table's Whetstone (250 lava). Name Tag + Iron/Diamond/Netherite = a Reroll Token (100 lava).
- [ ] Visuals: embers, the lava gauge tooltip, the arrow glowing when valid. Each smith's Guide in `/guides`.

### Lava Creator
- [ ] Only smiths craft (`IBI / ICI / III`) and use it.
- [ ] Water Bucket fills the tank (holds 4); Blaze Powder + an empty Bucket, 1 minute: a Refined Bucket of Lava (half a bucket of water used).
- [ ] Hoppers: water and powder in the top, buckets the sides, refined out the bottom. Breaking it loses the water.

**Balance and loopholes**
- 🟢 The Lava Creator's job lock is only on right-click (`JobEvents.java:89-95`): a non-smith can run one through
  hoppers. Harmless (refined lava only matters to smiths).

## 3. Rolled stats and rerolls

### Sword Sharpness and Edge
- [ ] Non-smith sword: the preview shows "?/110" and "?/169"; it rolls 60-110 and 113-169. Weaponsmith: "?/120",
  "?/225", rolls 78-120 / 150-225. Grail values never show in the preview.
- [ ] Shift-click, click, drop the result: each rolls exactly once; shuffling the grid doesn't re-roll.
- [ ] Loot swords come rolled; a creative-menu sword rolls within a second.
- [ ] Tooltip colours (green, yellow, orange), "★ Grail" in purple.

### Tool Efficiency
- [ ] Toolsmith pickaxe 85-110, non-smith 75-105; hoes no stat; a Weaponsmith's axe rolls the everyone-else range.
- [ ] Two pickaxes on stone with `/devpanel`: the speed difference.

### Reroll Tokens
- [ ] Weaponsmith Table: sword + its material's token shows "?/max"; taking it rerolls with smith ranges (enchants and
  name stay), 100 lava + the token. Toolsmith Table: the same for pickaxe, shovel, axe.
- [ ] Wood, stone, gold, copper can't be rerolled; the wrong token shows nothing.

**Balance and loopholes**
- 🟡 Swords are the only weapon with stats or wear (`Sharpness.java:253,333`): axes (more damage), spears and maces
  never dull in a fight, so players drop swords and skip the Weaponsmith's best perk. Fix: axes dull from melee too.
- 🟢 Name Tags are craftable, so a Diamond Reroll Token ≈ 1 diamond; ~150 diamonds on average for a Grail. Fine.

## 4. Wear: dull swords, dull tools, dented armor
- [ ] Swords: hit until the Edge runs out: "Dull Iron Sword", half damage (enchant bonuses stay); the edge bar under
  the durability bar (teal, yellow, red, grey). Creative doesn't wear.
- [ ] Pickaxes/shovels/axes: iron 450 blocks (diamond 675, netherite 900): "Dull" (a note above the hotbar), half speed. Obsidian uses 100.
- [ ] Armor: every worn piece dents per hit; iron after 90: "Dented", half armor; "Condition: x/90 hits" tooltip.
- [ ] Whetstones (Sword, Tool, Armor): anyone places; right-click with the item and a Water Bucket: fixed, bucket
  emptied, stone breaks. No water: the message. Already sharp: says so, no water used. Tool Whetstone sharpens Butcher
  Knives. An unused one can be mined back. Ironworker's Stew halves wear.

**Balance and loopholes**
- 🔴 Wear counts BEFORE the damage cooldown and shield blocking (`Wear.java:190-202`, `Sharpness.java:328-336` on
  `LivingIncomingDamageEvent`): lava, fire, campfire, magma, cactus try every tick, so iron armor dents in ~4-5 s in
  lava; shield-blocked hits still dent; spam-clicking a mob in its hurt cooldown dulls the sword (Redstone socket 4x
  faster). Fix: count in `LivingDamageEvent.Post` (only damage that landed), skip blocked hits and hazards.
- 🟡 Tool wear may feel like a chore: an iron pickaxe dulls after 450 blocks (~5 minutes of strip mining), each sharpen
  costs a one-use Whetstone + a Water Bucket. Fix: ~1000 blocks for the playtest, or Whetstones with a few uses.

## 5. Repairs (the dent game) and Salvage

### Forge repairs
- [ ] Damaged weapon + 1 repair material at the Weaponsmith Table: Forge lights with the XP cost.
- [ ] The dent game: dents only on the item's pixels; more damage = more, faster dents (4-14); "Forged! 6/8 dents: +N durability".
- [ ] Esc mid-game uses nothing. XP: Iron 1, Diamond 2, Netherite 5; Compacted Iron 2 XP for a double repair; "Needs 2 XP levels", "Needs more lava".
- [ ] Bow / crossbow / trident + another of the same; shields with planks (Weaponsmith or Armorsmith); tools and Scythes
  at the Toolsmith; armor at the Armorsmith; axes at Weaponsmith or Toolsmith.
- [ ] Anvil + material: "Repairs are done at a smith table." Grindstone and crafting-grid repairs: nothing.
- [ ] No smith online: the smith NPC repairs 30% for gold.

### Salvage
- [ ] Only smiths craft the Salvage Hammer (`III / .I. / .I.`, 35 uses).
- [ ] Gear + hammer: Salvage gives 1 of its material for 100 lava + 1 use; a socketed item gives its gem back too.
- [ ] Leather, wood, stone gear: no Salvage.

**Balance and loopholes**
- 🔴 Mending is untouched: one Mending book and gear never needs a smith again (`WeaponRepairs.java:301-307` says every
  other repair path is off). Books come from villagers, fishing, loot; the Lapis Compressor feeds XP. Fix: remove
  Mending from tables/trades/loot, or cancel its repair.
- 🟡 Some items can't be repaired by anyone: Elytra, shears, fishing rods, flint and steel, brushes, wolf armor
  (`SmithTable.java:202-209`). Elytra matters most. Fix: Elytra (Phantom Membrane) at the Armorsmith, small tools at the Toolsmith.
- 🟡 On a non-Enchanter's anvil two identical unenchanted items aren't blocked (`WeaponRepairs.java:328-329`): XP and
  an item lost for no repair. Fix: block it.
- 🟢 Salvage turns mob golden swords into 1 Gold Ingot (smelting gives a nugget): a small money tap with a gold farm.
  Fix: nuggets for gold gear.

## 6. Molten Sockets and gems
- [ ] Wither Skeletons, Endermen etc. (1%); the Wither and Ender Dragon always. Purple name, "Mysterious Item", survives lava.
- [ ] Matching table (sword/mace/trident Weaponsmith; pickaxe/axe Toolsmith; armor Armorsmith) + a Molten Socket: an
  empty socket for 30 levels (can't take it below 30).
- [ ] Set a gem (1 level); the item alone in the big slot breaks the gem out (gem destroyed).
- [ ] Right-click a gem onto an item: "Gems are set by...". A damaged socketed diamond axe + a Diamond = a repair, not a gem.
- [ ] Smith's Chisel (Traveling Merchant): socket and gem back, chisel used up.
- [ ] Each gem in `Sockets.md` (Redstone sword "+300% Attack Speed", Lapis XP, 4 Emerald pieces 30% off, Echo helmet
  glow, Slime boots no fall damage, Diamond axe 8 planks, Blaze light/charcoal...). The socket icon and tooltip lines.

**Balance and loopholes**
- 🟡 NPC discounts stack with no floor (75% off: see Part 1 §6). Cap ~30-40%.
- 🟡 Endermen are on the 1% list (`Socketing.java:90-92`): an End farm makes sockets common; a Wither farm one every
  time. Fix: drop Endermen, or lower it.
- 🟢 Redstone sword (4x swing) is held back by the hurt cooldown; its cost is dulling faster (see §4).

## 7. Enchanter

### Enchanting perks
- [ ] Non-Enchanter at a table with 15 bookshelves: options capped at 10; Enchanter: up to 30.
- [ ] A Book in the table: only a Librarian gets options.
- [ ] Anvil: Enchanted Book onto gear works for the Enchanter; a non-Enchanter: "Only an Enchanter..."; renaming works for all.
- [ ] No Enchanter online: the Enchanter NPC (options up to 30, no lapis, 10/20/50 gold), "Come back with the gold",
  closes past 8 blocks, closing gives the item back.

### Enchanter's Table
- [ ] Enchanter-only craft (`CBC/BIB/PPP`) and use. Book + Blaze Rod = Ench-Removal (16, fireproof).
- [ ] Enchanted item + Ench-Removal lists its enchantments (curses red); remove one for 5 levels; scrolling with 5+; books with 2+.
- [ ] Bamboo + Potion of Poison = Apprentice Wand (4 uses), the bottle back.

### Lapis Compressor
- [ ] Enchanter-only craft, anyone uses: 1 Lapis = 4 XP every 2 s, holds 64, hopper input, press animation, drops lapis when broken.

### Transfer Tube
- [ ] Needs 3x2; breaking any part breaks it all, drops once.
- [ ] Only the Enchanter flips the arrow and presses the button; preview message; the transfer 2 s later.
- [ ] Empty booth, crowded booth, a giver with 0 XP: each its message.

### Apprentices
- [ ] Full matching armor set on an armor stand + the wand (Enchanter) = an Apprentice; non-Enchanter / mixed set: the messages.
- [ ] Fill/empty through the Tube; partial fills; a full Apprentice stops it.
- [ ] Name it (owner, 24 characters); shift + empty hand picks it up (owner, keeps XP and name); placed by another player = their own.
- [ ] Nothing hurts, blows up or pushes it.

**Balance and loopholes**
- 🔴 Infinite XP on Harvest Festival day: the Tube gives XP back with `giveExperiencePoints`, which the festival
  multiplies by 1.5 (`enchanter/XpTransfer.java:55-64`, `calendar/CalendarEvents.java:177-180`). Bounce XP between a
  player and an Apprentice and it grows forever. Fix: set levels directly in `XpTransfer`, or skip the multiplier for it.
- 🟡 No consent from the giver: whoever's in the "from" booth gives ALL their XP, and the Enchanter can flip the arrow
  on a friend who came to receive (`XpTransfer.java:81-97`). Fix: the giver confirms (sneak), or no flipping while occupied.
- 🟢 Ench-Removal overlaps the vanilla grindstone (which strips all non-curses for anyone). Fine.

## 8. Librarian

### Stitching Table
- [ ] Librarian-only craft and use. Paper + 12 covers (Leather / Rabbit Hide) + Iron or Diamond thread: a 15-minute
  sew, the countdown plaque, the needle animation. Iron = Rough Book, Diamond = Delicate Book; the ring is used up.
- [ ] Missing-item messages ("Needs Paper", "Fill the ring: 3 empty", "Needs thread", "Take the books out"); hoppers; breaking drops all.

### Knowledge Creator
- [ ] Enchanted Book → Knowledge Piece in 30 s; preview ("Power 7: Bright Piece (x2)"); Faded/Clear/Bright/Radiant
  (treasure enchants +3). Waits if the output holds another quality.

### Librarian Table
- [ ] Rough/Delicate Book + a Knowledge Piece shows "Unwritten Book", written only when taken (a gold message for a
  trait); shift-click; Lucky Librarian with a Radiant piece.

### Skill books
- [ ] Hold right-click to read: 10 s a lesson, 25 a trait; letting go early does nothing; the reading HUD.
- [ ] Lessons show in Wellness > Buffs/Debuffs, not the vanilla HUD; milk and Totems don't clear them; death does.
- [ ] A known trait: "You already know X.", the book stays. Dying forgets every trait. Blood Moon Books last one night.
- [ ] Spot-check with `/devpanel` (Running Club speed, Mining Monthly).
- [ ] Anvil: only a Librarian combines two Enchanted Books.

**Balance and loopholes**
- 🟡 Trait books get much easier than the docs say: `Skill.roll` multiplies the trait and Blood Moon chances by piece
  quality x Lucky Librarian with no cap (`librarian/Skill.java:185-191`): Delicate + Radiant + Lucky = a trait 75% of
  the time, ordinary lessons almost never. Radiant pieces are 4 emeralds from the Whisperer. Fix: cap the multiplier (~x3).
- ✅ FIXED (2026-12-09: the written book now drops at your feet). Shift-clicking a result with a full inventory wrote the
  book but left it in the slot (`LibrarianTableMenu`); adding new inputs then overwrote it (book lost).

## 9. Designer

### Sewing Machine
- [ ] Designer-only craft and use; needles 6 a craft; Iron needles sew Generic patches, Diamond Fancy/Luxury/Utility.
- [ ] Tier tabs lock mid-patch; hovering an empty slot names what goes there.
- [ ] The needle game per material (wool sway, leather wander, iron/gold jumps, diamond twitch, ice frost); a slip
  breaks a needle, keeps the material; Esc uses nothing; Unpick restarts.
- [ ] One of every patch, including the Frozen Patch.

### Designer Table
- [ ] Each bag and hat with the right patches, 1 Leather, 2 needles (Iron for Standard bags, Diamond for the rest).
- [ ] A wrong patch gets a red edge; the wrong needle can't stitch; shift-click sends a patch where it's wanted.

### Wearing bags
- [ ] A bag in the Back slot: the pouch panel; only allowed items (seeds-only satchel...); no bags in bags.
- [ ] Shift-click from the inventory fills the bag first.
- [ ] Taking it off any way spills the contents; on death the bag's destroyed.
- [ ] Freezer Sling: meat rots 6x slower. Others see the bag on your back. A Backpack fits in the Animal Bjorn. Pet hats.

**Balance and loopholes**
- 🟢 Needle slips are reported by the client (`SewingMachineMenu.java:129-130`): a hacked client never breaks
  needles (like the dent game). No bag dupe found.

## Docs that disagree with the code (Part 2) — ✅ all fixed 2026-12-09
(Smiths.md: Bow row, Lava Creator smiths-only, the gem table now points to Sockets.md, the Emerald discount, known
limits brought up to date; Weaponsmith.md: SmithTable* code, Reroll Token recipe, swordHitsBeforeDull 150, spears, the
whetstone also does spears and the mace, the table smith-only to craft; `/dmg` is now `/admin dmg`.)
- `Smiths.md`: no Bow row in "Who makes what"; line 99 says anyone uses the Lava Creator (smiths only); the gem table
  (89-96) misses Bone, Ice, Blaze, Amethyst, Glowstone, Ghast Tear, Slime, Rabbit Foot, Diamond, Flint, Prismarine;
  line 114 says the Emerald discount "waits for NPC shops".
- `Weaponsmith.md`: its Code section lists `WeaponsmithTableBlock/Menu/Screen` (now `SmithTable*`); the recipe table
  misses the Reroll Tokens; says `swordHitsBeforeDull` is 200 (the default is 150).
- `/dmg` (`TestCommands.java:31`) is an ops root command, not under `/admin`.

# Part 3: Food, survival and outdoor life

## 1. Survival basics (Wellness)

### Thirst and water
- [ ] Sip a fresh river with an empty hand: 2 drops a sip, at most one a second, none when full.
- [ ] Ocean/beach water: sipping and bottling refused ("salt water").
- [ ] An ocean bucket poured inland counts as fresh (a known gap).
- [ ] Plain water bottles: 3 drops, Hunger about half the time.
- [ ] Purification Table (anyone crafts): a bucket in ~20 s (1 coal = 2 buckets), then 8 Purified Water bottles.
- [ ] NPC Bartender sells Purified Water (2 nuggets).
- [ ] Sprinting drains thirst ~2x; a full bar lasts ~21 minutes at rest. Air bubbles sit above the water drops.

### Water Purity
- [ ] New players start at Good (70).
- [ ] ~8 raw bottles: Low, a water drop lost, then a heart ~3 minutes later. ~4 Purified Waters back to Good.
- [ ] Spring Water (Bartender) reaches Excellent in 2-3: the 11th gold drop.
- [ ] Alcohol, juices and cocktails don't change purity.

### Diet
- [ ] Food tooltips: Diet, Hunger, Thirst lines.
- [ ] New players start balanced; no bonus/penalty until 20 meals.
- [ ] Balanced (90%+): an 11th drumstick; Poor: 9 drumsticks.
- [ ] Ordinary food can't be eaten into a full smaller bar; Gourmet always can.
- [ ] Die: diet, purity and the wellbeing meter carry over; full food and water, body heat 70.

### Wellbeing hearts
- [ ] Balanced + Good water for 5 minutes: +1 heart; with Excellent water +2 (gold).
- [ ] Neglect (a group at 0%, Low water, heat under 10 / over 95): -1 heart after 3 minutes; the "back in m:ss" text.
- [ ] No screen shake when a bonus heart fades.

### Body heat
- [ ] Rain with no roof: Cold after ~15 s, Freezing ~2¼ min, frost damage (never under 1 heart).
- [ ] Snowy biome at night, barefoot on ice, powder snow, swimming at night.
- [ ] Warm up by fire, campfire, lit furnace, lava/magma (4 blocks), the Blood Crystal Fireplace (10 blocks).
- [ ] Leather blocks some cold; soaked leather does nothing; dry in 5 s by a fire.
- [ ] Desert by day and the Nether: sweating, thirst 3-5x; water cools you.
- [ ] Hand Warmer (Traveling Merchant) in the offhand; Ice and Blaze Molten Sockets.
- [ ] Hover the temperature ball (HUD and inventory) for the reasons.

### Intoxication
- [ ] 3 drinks in a day: Tipsy (view rocks); 5: Drunk (drifting walk).
- [ ] Milk clears it; the Overworld Mojito doesn't. The "Drinks N" tag on the Wellness screen.

### Wellness screen
- [ ] Wellness tab: purity tube, diet donut and badge, food groups, wellbeing bar, temperature card, the (i) tooltip.
- [ ] Buffs/Debuffs tab: traits, lessons, effects. Tasks tab: your bounty and today's cravings.

**Balance and loopholes**
- 🟡 Rain alone freezes you (`player/BodyTemperature.java:185`, target 25): ~2¼ min of any rain = Freezing and frost
  damage. New players without leather or a roof get chipped down in their first hour. Fix: rain target ~40 (Cold,
  not Freezing) unless also wet or snowy.
- 🟡 Snowy places at night pull you to -5 (`BodyTemperature.java:175`): spawn on a snowy mountain at night = frost
  damage and a lost heart. Fix: a grace period for new players (Warmed Up for their first 20 minutes).
- 🟢 Raw water gives Hunger 50% of the time on EVERY sip (`player/WaterDrinking.java:88`): harmless but alarming.
  **Decided: 35% per sip** (`rawWaterSickChance` 0.35, was 0.5).

## 2. Cook

### Kitchen stations (only Cooks use them; anyone can craft them)
- [ ] Sushi Table: hold ROLL, release in the green; too early / too late / held to the end = Squashed Sushi; output kept in the table.
- [ ] Cooking Table: exact clockwise slots; a Milk Bucket gives its bucket back; Fruit Salad and Frosty Melon Sorbet come out Gourmet.
- [ ] Oven: 3 rows at once, the ding, fuel times, hoppers; a meal left in a lit Oven burns (pulsing red, Burnt Food).
- [ ] A non-Cook right-clicking each: "Only Cooks..."
- [ ] A Cook trying raw meat / fine cuts: "you won't eat that raw!"; after a Zombie's Hangover Cure (Iron Stomach) they can.

### Meals
- [ ] All 16 sushi and all Oven meals in `Cook.md`: hunger, diet line, stacks of 16. Bowls and skewer sticks come back.
- [ ] Each Specialty effect: Fiery Mushroom Bowl (Fire Resistance + Lava Swimmer), Miner's Casserole (Night Vision +
  Haste), Nether Dragon Pot Pie (Ender Leap), Ocean Sovereign Roll, Sugar Rush Crepe, Harvest Loaf (Green Thumb),
  Brain Stew (double XP), Campfire Chili, Frosty Sorbet, Ironworker's Stew (Tempered), Flapjacks (Timber), Pizza
  (Long Reach), Prime Rib (+1 heart), Angler's Fish Pie (Quick Bite), Comfort Soup (cures raw-water sickness, holds
  at 70), Trail Mix (sprinting costs no hunger), Night Watch Hotpot.

### Cook-made vanilla food and the gold bar
- [ ] A Cook's furnace makes Gourmet food (gold "G"); a Cook taking food out of anyone's furnace makes it Gourmet; hoppered food doesn't.
- [ ] Cook-crafted bread or cookies are Gourmet.
- [ ] Gourmet on a full bar: gold drumsticks x0.5 by hand, x1 off a Silver Plate, x1.5 off a Golden Plate; gold drains first.
- [ ] Gold rush: on a full bar with no saturation, each bite gives a short fast heal.

### Plates and the Sink
- [ ] Only Cooks place, break and serve on plates; anyone eats off one (instant, a gold message).
- [ ] An eaten plate turns dirty; wash it in the Sink.

### Grill and dry-aging
- [ ] Age a fine cut in a running Fridge 20 / 40 minutes (was 8 / 16; only uncommon and rare cuts last to Prime) (Dry-Aged, then Prime). (It does work: seared, Dry-Aged +2 food,
  Prime +4 and Strength for 2 min instead of 1. Not in a Freezer; the tooltip shows the aging %.)
- [ ] Grill: 3 steaks, FLIP! prompts, PULL at Medium Rare; doneness letters, Burnt results, food poisoning from undercooked.
- [ ] A Prime cut seared Medium Rare: Strength I.

### Rice
- [ ] Wild rice in swamps and rivers; plant in 1-deep water, 4 stages, smelt Cooked Rice.

### Cook's Guide
- [ ] Silhouettes until had once (names always shown; having it in your inventory unlocks it), recipe still shown. (admin) `/admin discoveries all|reset`.

**Balance and loopholes**
- 🔴 Gold-rush heal spam (`core/ModServerEvents.java:153-156`, `player/ThirstData.java:148-153`): every Gourmet bite
  on a full bar sets saturation to 6 for 30 ticks, even with the gold bar full. Cook-made Dried Kelp is always edible
  and eaten in 0.8 s (`occupation/FoodNerf.java:48,88-89`): chain-eating it heals ~2 HP/s, like Regeneration III on
  demand in PvP and boss fights. Fix: a ~10 s cooldown on the rush, or none when the gold bar is full.
- 🟡 The NPC Cook sells Gourmet cooked meat cheap: 30 of each per restock at 2-3 nuggets (`npc/NpcShops.java:63,143-151`):
  undercuts real Cooks and feeds the heal spam. Fix: ~5 stock, or sell them ordinary.

## 3. Bartender

### Machines
- [ ] Juicer (anyone): 6 fruit + a bucket, 30 s, colours, hoppers.
- [ ] Fermenter (only Bartenders open it): 2 tall, 6 crops + sugar fuel, 10 minutes; pauses without sugar.
- [ ] Bartending Table: any slot order, one glass bottle per drink, buckets/bottles back, shift-click makes the most.
- [ ] Advanced Osmosis Machine (Bartenders only): a filter, a Purified Water Bucket, 1 minute: Spring Water; filters
  wear out after 2 / 4 buckets; bottle it at the table.

### Drinks
- [ ] All 6 shots, juices, Simple Syrup, Bitters.
- [ ] Glass of wine, Beet Nightcap, all 15 classic cocktails: 6 drops each, gold when full.
- [ ] Each Specialty effect: Luminescent Aura, Magma Trail, Phase Step (back 5 s), Treasure Vision (near a shipwreck),
  Fortune Boost, Life Siphon, Mojito (clears bad effects), Phantom's Nightcap, Iron Stomach, Spatial Dislocation (take
  a big hit), Berserker's Rage, Steady Forge, Lucky Line, Steady Hands, Hot Toddy (8 minutes warm), Quick Study,
  Silver Tongue (10% off NPCs), Quenched, Moonstalker.
- [ ] Every alcoholic drink: Warmed Up for 2 minutes.

**Balance and loopholes**
- 🟡 NPC drinks DO carry an effect: every alcoholic drink gives Warmed Up 2 min + intoxication
  (`player/WellnessEvents.java:44-45`), and the NPC Bartender sells cocktails, shots, wine (`npc/NpcShops.java:161-185`).
  Breaks "NPC shops never sell anything with effects"; undercuts the Hot Toddy and Campfire Chili. Fix: only
  Bartender-made alcohol warms (mark it like `COOK_MADE`), or the NPC sells only non-alcoholic drinks.
- 🟡 Fermenter and Oven work for anyone through hoppers: plain `crafting_shaped` recipes, the job check is only on
  right-click (`occupation/JobEvents.java:75-87`, `block/FermenterBlockEntity.java:214-232`). A non-Bartender can run a
  hopper Fermenter. Fix: `job_shaped` recipes, or the machine only runs for a placer with the job.
- 🟡 Vanilla brewing is open to everyone: Strength II, Regeneration II, 8-min Fire Resistance, Night Vision, Water
  Breathing, Swiftness overlap many Cook/Bartender Specialty effects. Fix: Bartender-only brewing stand, or shorter potions.
- 🟡 Magma Trail burns other players with no attacker (`player/DrinkEffects.java:284-299`): ignores PvP rules, griefs
  people at spawn, the death counts as fire (taxed). Fix: hostile mobs only, or respect PvP.

## 4. Cravings
- [ ] Wellness > Tasks: one food and one drink craving, a countdown to next morning.
- [ ] Eat the craved food: the food bar and all gold drumsticks fill (its own effects still apply), "✔ Craving
  satisfied!", a chime, +1 on the Ledger.
- [ ] A seared-cut craving counts only at the exact doneness. A second craved item the same day does nothing extra.
- [ ] (admin) `/cravings <player>` and `reroll`.

**Balance and loopholes**
- 🟢 `/cravings`, `/admin fishlog`, `/admin discoveries` are root commands, not under `/admin` (`craving/Cravings.java:250`,
  `fishing/FishWatch.java:344`, `guide/Discoveries.java:79`). Op-gated, harmless; against the CLAUDE.md rule.

## 5. Farmer
- [ ] Harvests: a non-Farmer gets 1 wheat + 1 seed from ripe wheat (carrots/potatoes 2), 2 melon slices, 2 berries; a Farmer the full harvest. (Was 1 and 1.)
- [ ] Animals killed by a non-Farmer drop 1 meat; by a Farmer the full amount. The Hay Bale → Wheat recipe is gone.
- [ ] Decomposter (Farmer only): 3 recipes, 10 s each, bubbling.
- [ ] Fertilizer: Yield (2 harvests, +50-90%), Super Yield (3), Fast (1.75x growth); no stacking; Fertilized Farmland
  shows its colour; trampling loses it.
- [ ] Scythe / Diamond Scythe (Toolsmith or NPC): a 5x3 patch, unripe crops left.
- [ ] Meat Slabs: a Farmer with a diamond/netherite blade ~15% (30% with a Bone socket; Luck raises it).
- [ ] Place every slab (3D); look at one for the HUD card; on ice / Butcher Shop Ice.
- [ ] Butcher's Table: knife sharpness (Iron 4 cuts, Diamond 10), trim, scan, cut game, botched results, sharpen at a Tool Whetstone.
- [ ] Freshness: timer and bar, cuts +25% time, rot into Rotten Meat; Fridge (coal), Freezer (ice, snow, Butcher Ice).
- [ ] Farmer's Guide: all pages.

**Balance and loopholes**
- 🟢 The Grill and Butcher's Table trust the client's result (`farmer/GrillMenu.java:143-146`): a hacked client could
  always send "perfect". Fine among friends.

## 6. Pets
- [ ] Training Stick (Pet Trainer only): 10 / 17 / 25 levels (Small / Good / Great animals; was 25 for all), 5 uses; horses/donkeys/mules refused, llamas and camels work;
  named "Pet X", never despawns.
- [ ] Ownership Tag: refused on an untrained animal; on a trained pet it claims it (the tag's used up).
- [ ] Another player can't hurt, leash, ride, shear or breed your pet; feeding and watering are fine.
- [ ] Hunger/thirst bars sized to the pet; healing and starving; frozen while the owner's offline.
- [ ] Food Trough and Water Bowl (3 sizes), hoppers, the pet walks over; Stay Still.
- [ ] Ctrl + right-click: the pet window (Traits, Status, Actions, Rename). Hats: Gucci, Santa, LV cap, Prada, Feeding Hat.
- [ ] Pet a pet: the first pat of the day gives its buff; another pet swaps it. Each animal in `PetAnimals.md`.
- [ ] Training Feed (Cook-made; Rotten Meat too): follows 10 s.
- [ ] Animal Bjorn: not for Pet Trainers; your own pet only; too-big refused; worn on the back, head poking out;
  sneak shortcuts; a carried pet still gets hungry.

**Balance and loopholes**
- 🟡 Pet buffs chain all day: "once a day" is per PET, not per owner (`pets/Pets.java:352-356`). 3 Hoglins = permanent
  Strength II; 3 Polar Bears = permanent Strength I + Resistance I (`pets/PetTraits.java:81-85`); Mooshrooms a free full
  food bar each. Fix: one buff per owner per day.
- 🟡 Anyone can claim a trained pet with no owner yet, and kill or lead it before then (`pets/Pets.java:104-125`): one
  Ownership Tag and a customer walks off with any pet in a trainer's pen. Fix: record the trainer; only the trainer's
  tag (handed over or sold) can claim it.
- 🟢 Nothing stops someone else's pet being put in a boat or minecart (kidnapping). Fix: cancel `EntityMountEvent` for
  owned pets unless the rider's the owner.

## 7. Fishing
- [ ] Luck of the Sea I/II/III in rivers, swamps, oceans, deep oceans, day and night, storms, Blood Moon; each catch's
  tooltip (weight, catcher, date, tier, odds).
- [ ] A rod without Luck of the Sea, and Old Faithful, never land rare catches.
- [ ] Pufferfish King poisons; Electric Eel zaps; Mako or rarer announced server-wide; Leviathan Scale fanfare.
- [ ] Message in a Bottle (Soggy Note, 1-5 gold); Sunken Pirate Chest (loot, Pirate Hat, Old Captain's Rod).
- [ ] Fisherman: sell catches (heavier pays more), redeem a Soggy Note, mount a plaque (`npcPrice`); 1/2/3-wide plaques;
  break one and get it back with its story.
- [ ] Collection tab: silhouettes, hints; all 15 claims an Essential Wishing Star.
- [ ] Lucky Line drink, Quick Bite pie.
- [ ] (admin) `/admin fishlog`, `restrict`, `unrestrict`, `clear`; `/admin npc fisherman collection <p> [reset]`.

**Balance and loopholes**
- 🔴 AFK fish farms pay: rare catches roll on every reel-in with no open-water check
  (`fishing/RareCatchModifier.java:52-70`); FishWatch only tells ops; the Fisherman has no daily cap. With LotS III in a
  deep ocean ≈ 0.3-0.4 gold a cast, ~180 casts/hour ≈ 50-70 gold an hour for nothing. Fix: vanilla "open water" for
  rare rolls and/or a daily rare cap; FishWatch auto-restricts at score 60 for the playtest.

## 8. Boats
- [ ] Boat Master: (admin) `/admin npc setspot boat_master`; ordinary boats (3 / 6 nuggets), Premium boats; Legendary stops at 2 sold, ever.
- [ ] Premium boats: 10% faster; locked to the owner (others can't ride, break, lead; shift + empty hand toggles);
  seats, glow and light, first-person ghosting.
- [ ] Spectral Galleon and Leviathan's Wake sail on lava, riders take no fire damage.
- [ ] Submersible: dives, Water Breathing aboard, F toggles the flashlight.
- [ ] Fairy Blossom: jump to flutter 2.5 blocks, no fall damage.

**Balance and loopholes**
- 🟢 The Fairy Blossom flutters from the ground too (`boats/FairyBoat.java:74`): climbs walls 2 blocks at a time. Test
  base walls; if needed, flutter only from water.

## 9. Back slot
- [ ] Slot 46 by the offhand: only the Animal Bjorn, Phoenix Wings and Designer bags fit.
- [ ] A worn bag adds slots; taking it off (click, shift-click, number key, Q) spills its contents.
- [ ] Die in a bag: the bag's destroyed, items drop; a bjorn drops; keepInventory keeps both.
- No dupe found (`back/BackSlot.java`, `mixin/InventoryMenuMixin.java`).

## Docs that disagree with the code (Part 3)
- `Wellness.md` still lists "A Fresh Start" (removed), and says "only meat never reaches Poor" (any group at 0% is Poor: `DietData.java:148`).
- `Farmer.md` says recipes for fine cuts "are coming" (they exist).
- `Cravings.md` misses the second-round meals and cocktails (the code includes them).
- `PetTrainer.md` says the Backpack "will come from the Designer" (it already exists).

# Part 4: The world, events, crates and the casino

**How PvP works (decided):** PvP is on everywhere outside the town (the vanilla `pvp` rule, on by default). What The
Purge changes is the death tax: killed by a player normally, you pay **no** death tax and skip Purgatory
(`DeathTax.byOtherPlayer`); killed by a player **in The Purge**, you pay the tax and it goes to your killer.

## 1. Calendar and festivals

### The date and the clock
- [ ] `/calendar` (date, time, next festival); `/calendar festivals`.
- [ ] The clock panel (top right): the sky dial follows the time, the date card and season icon; it moves below effect icons.
- [ ] Sleep through a night: the date moves on, the "Good morning!" card slides in.
- [ ] (admin) `/admin calendar set winter 1` keeps the time of day; `/admin calendar next`, `night`, `midnight` jump right.
- [ ] Winter: snow every few minutes (rain looks like snow even in a desert).

### Festivals (admin: `/admin calendar goto <festival>`)
- [ ] Founders' Day: NPC prices 20% lower (Grandpa Phoenix's keys too), and the Traveling Merchant always comes.
- [ ] Blossom Festival: crops grow noticeably faster.
- [ ] Angler's Derby: Luck III.
- [ ] Harvest Festival: 2x XP (was 1.5x).
- [ ] Spooky Night: monsters in pumpkins; every player gets a pumpkin pie and 4 cookies once.
- [ ] Christmas: the Grand Christmas Tree gives a present once (cookies, fireworks, snowballs, maybe cake, a golden
  apple, emeralds, a diamond); on other days it says when to come back.
- [ ] Winter Fest: snowflakes around you in town.
- [ ] New Year's Eve: `/admin calendar midnight`: "Happy New Year! Welcome to Year 2!", fireworks over town, Spring 1.

**Balance and loopholes**
- 🟡 Christmas presents and Spooky treats can be claimed again after dying: the "once" flags are in
  `getPersistentData()`, which isn't copied on respawn (`decor/SeasonalDecorBlock.java:234`,
  `calendar/CalendarEvents.java:130`). A poor player could die over and over for presents (30% golden apple, 8%
  diamond). Fix: a copy-on-death attachment or a saved set of UUIDs. (Confirm: claim, `/kill`, click again.)
- 🟢 New Year's rockets start at ground level at random spots in town (`CalendarEvents.java:152-162`): one spawning
  on a player hits for ~3.5 hearts. Fix: skip spots within 2 blocks of a player.

## 2. World events: Blood Moon, bosses, The Purge

### Blood Moon
- [ ] (admin) `/admin event bloodmoon start`: three tolls, the card, red moon/sky/fog, a red bar for the night left; "You can't sleep through a Blood Moon."
- [ ] Kills: Level I +1, Level II +2, a Boss mob +4; "Blood Moon Kills" sidebar; Blood Shards drop; XP doubled.
- [ ] Dawn (or `end`): top 3 in chat and on the card; the top hunter gets 25 gold (offline: at next login).
- [ ] `/admin event bloodmoon delay 60s`. Natural: every 5-8 nights (none before `/admin world start`, then 5 quiet days), never on a natural Purge night.

### The bosses (`start revenant|gorefang|witch`)
- [ ] Spawns 150-400 blocks from town; a red pillar of light; a heartbeat louder as you near; "X has found ...!" within 24 blocks.
- [ ] Health bar within 48 blocks; arrows do less; out of reach for 25 s (was 15) it slowly heals (1 a second, up to 2).
- [ ] Pillaring/hiding: it breaks in (never in town, on a lot, through chests or obsidian).
- [ ] Thralls at half and quarter health; thralls killed near it heal it.
- [ ] Revenant: slam, sweep, blood line, leap at anyone 9+ blocks away, geysers in water.
- [ ] Gorefang: bite (Wither), pounce, charge (dazed into a wall), howl, riptide in water, frenzy under 1/3.
- [ ] Witch: bolts, blood rain, spear storm, nova (jump it), drain, blink, maelstrom, the bubble after 5 shots (melee pops it).
- [ ] The kill: 75 gold (was 15), 20 shards, its crest piece, announced (no key: keys only come from Grandpa Phoenix). Not killed by dawn: it sinks away.

### The Purge
- [ ] (admin) `/admin event purge schedule`: sirens, the card, "begins at dusk tomorrow"; logging in meanwhile tells you.
- [ ] Dusk: the boss bar, PvP on outside town, no sleeping, town hits do nothing ("safe zone").
- [ ] Killing a friend outside town: their death tax goes to you; it counts on the Ledger's Purge standings.
- [ ] Dawn: a bell, the top 3 killers, the `pvp` rule back as it was.

### The Mayor's switches
- [ ] Non-Mayor: "Only the Mayor can throw this switch." Mayor: the Blood Moon Switch brings one tonight, the Purge
  Switch tomorrow; each stays down until its event's over.

**Balance and loopholes**
- 🟡 The Mayor can call a free Blood Moon every night and a Purge every other night: no cooldown or cost
  (`event/EventSwitchBlock.java:93`). Nightly boss loot, keys and double XP. Fix: a weekly cooldown, or a shard cost.
- 🟡 "No Rules" (3 Purge kills) and Purge keys farm with a friend: the same victim counts 3 times
  (`cases/PhoenixQuest.java:177`), 10% Purge Key per player kill (`cases/CaseDrops.java:48`), and the tax just moves
  between them. Fix: distinct victims; a per-victim cooldown on key drops.
- 🟡 Grenades and Firebird gear dodge the bosses' anti-cheese: a grenade isn't a "projectile" (full 20 damage, no 25%
  cut), 16 grenades nearly kill Gorefang (320 HP) from afar; the Firebird bow's burst uses a player-attack source so it
  counts as melee and stops the "out of reach, heal" timer (`event/BloodMoonBoss.java:443`, `cases/WeaponSkins.java:203`).
  Fix: explosions count as ranged; Firebird bursts use the arrow as the direct source.
- ✅ A boss's 35 points go to **everyone who hurt it in its last 30 seconds**, not just the killing blow (no kill-stealing).
- 🟢 `Events.md` says a Blood Moon at dusk calls the Purge off; the code starts it anyway (`event/Purge.java:237`).

## 3. Decorations

### Seasonal decorations (ops place them, creative tab)
- [ ] (admin) One of each: out of season it's packed away (not drawn, walk-through, no light); holding any decoration marks where they are.
- [ ] (admin) `/admin decorations up` (one at a time, sparkle and chime), `down`, `auto`; `/decorations` (anyone) lists them.
- [ ] Survival can't break them; explosions and pistons don't move them.
- [ ] String Lights: hook, pole, hook (up to 24 blocks); ctrl-click a holder clears its strands.
- [ ] Frost and Icicles come off with their block; the stash swap (Christmas Frost then a Pumpkin Pile on one spot).
- [ ] Each by day and night (tree, scarecrow, cauldron, fog, beach set, spring set).

### Blood Moon decorations (the Blood Merchant)
- [ ] Big pieces need their footprint free; breaking any part drops one item.
- [ ] Throne ("Lord of the Manor", bats at night). Coffin (sleep by day to dusk, everyone asleep; not in a Blood Moon; every 5 s lying in it: +1 heart, +1 drumstick, +1 water drop, only once it's been placed 5 minutes).
- [ ] Fountain (450 shards, was 350): bottles fill only in a Blood Moon; toss 3 nuggets ≈ 1 shard back (was 1 in 5).
- [ ] Bottle of Blood: in a Blood Moon Strength I + Speed II till dawn; otherwise nausea, hunger, weakness.
- [ ] Altar: feed shards by day ("87 / 150"); full = a Blood Moon tonight; short = everyone refunded at dusk (offline at
  login); the next that week costs 300.
- [ ] Grandfather Clock: the time and next Blood Moon; 13 tolls at one; redstone 15 at night.
- [ ] Chandelier lights/snuffs, gutters in a Blood Moon; the Organ plays; the Bookshelf Door opens for its owner only.
- [ ] Iron Maiden: a chest; armed (sneak + right-click) traps a mob, never a player.
- [ ] Fireplace: logs and planks, not coal; 5 s in front = Regeneration. Canopy Bed refills food, water and hearts after a full night.
- [ ] Blood Merchant (night only): Curios, Spooky tab (Fall 18-28), Mend the Crest (50 shards), the Essential Wishing
  Star once per player, pieces returned on close.
- [ ] Halloween pieces: jack-o'-lantern bats at night, the tombstone takes a name tag, the scarecrow's head follows you.

**Balance and loopholes**
- 🟢 The fountain sells shards for gold (5 nuggets each): ~83 gold buys a Blood Moon, ~833 the Witch's Broom. A gold sink, not a dupe.
- 🟢 Blood Moon mob farms can feed the altar (~0.5 shards a kill, ~300 kills = a Blood Moon). Watch it.

## 4. The Ol' Mayor
- [ ] Hidden: name only up close, never through walls; rocks; head follows you; can't be hurt.
- [ ] (admin) `/admin npc olmayor`, `trunk`, `key <p>`, `progress <p> set 7` / `reset`.
- [ ] Chapters 1-7: 5 cod/salmon, 8 leather, a clock, 10 zombies at night (day kills: "only at night"), pay 10 gold, a
  diamond (15 gold + the book, page 3 hints at Phoenix), a netherite ingot for the key. Rewards total 22 gold.
- [ ] Trunk: without the key "Locked tight"; with it the lid opens, only Raw Cod taken, gold untouched.
- [ ] Mayoral Blessing (96 cod): 25 s to read; in town food, water and hearts come back (not outside); survives death.
- [ ] Rocking Chair: place, sit, rock with W/S; owner-only pick up.
- [ ] Old Faithful: only cod and salmon, faster bites, never breaks, can't be enchanted.
- [ ] Ear Trumpet: hold 1 s: mobs within 20 blocks through walls (red monsters, gold players, blue the rest); 1-minute cooldown.
- [ ] Daylight Lantern: the orange trail back to where you last saw the sky; loops cut; teleporting loses it.
- [ ] Cod Cannon: R reloads (a cod, 2.5 s); aimed tight, hip spray; 1 heart + a big shove; "Empty! Press R".
- [ ] Founder's Hat and Spectacles (health up to 32 blocks); the Molten Socket once, then "Bought".

**Balance and loopholes**
- 🟡 The Cod Cannon and the Grenade SHOVE players inside the safe town (the shove's applied even when damage is
  cancelled: `town/CodShot.java:62-63`, `cases/Grenade.java:98-101`): launch people off roofs (fall damage isn't
  stopped). Fix: shove only when the hit landed.
- 🟢 The Ol' Mayor's Key can be lent (one finisher → everyone buys a Molten Socket for 80 cod). The docs allow it.

## 5. Grandpa Phoenix, crates and his items

### Him and Boot Camp
- [ ] (admin) `/admin npc phoenix`; hidden like the Mayor, spins a key; `progress` (13 steps), `progress <p> set 9`.
- [ ] Chapters: 15 zombies, 10 skeletons by bow (sword kills: "bow or crossbow only"), 8 creepers, 12 spiders at night,
  10 pillagers, 5 endermen, 10 blazes, 5 wither skeletons. Rewards: 41 gold, the Terrorist Room Key, a Supply Key.
- [ ] Key Shop: NPC prices, `- [n] +` (shift +5), Purchase charges all at once (fails short); locked rows show their
- ✅ Key prices set 2026-12-09 (what a player pays, before discounts): Supply 6, Waterlogged 5, Purge 7, Blood Moon 9, Gamble 14, Bomb Site 15, Stash 28 gold (`Crates.Kind`, fair prices in nuggets).
  mission bar, READY, "Report in" for a free key.
- [ ] Missions: 20 drowned; 3 players in the Purge; a Blood Moon boss (one hit counts); 3 ravagers + 3 evokers; the
  Wither (everyone who hurt it); 25 gold ore (no Silk Touch).

### The Terrorist Room and crates
- [ ] The door opens only with the room key, shuts after 3 s, opens from inside without one.
- [ ] Bunker blocks: "Hands off" for survival; dud TNT fizzles; the Planted Bomb beeps.
- [ ] A crate: right-click for prizes and odds; Open uses a key (the crate stays); the reel ~6 s (Esc skips); Claim;
  more than 6 blocks away Open does nothing; logging out mid-spin still gives the prize.
- [ ] Covert or Rare Special prizes announced; gold prizes arrive as blocks and ingots.
- [ ] Open each of the 7 crates 10+ times (keys from the creative menu).
- ✅ Keys never drop in the world (monsters, Blood Moon, fishing, bounties): only Grandpa Phoenix sells or gives them (`CaseDrops.FOUND_KEYS = false`, confirmed 2026-12-09).

### His items
- [ ] Skin Kit at an anvil: sword, pickaxe, axe, armor (worn armor shows the 3D skin); enchants and sockets kept.
- [ ] Firebird Sword: a full-strength hit sends a flame wave; kills crumble to ash and ignite monsters near. Firebird Bow: arrows burst into fire.
- [ ] Karambit and Butterfly: fast slash, right-click heavy stab (forgiving aim), 1.75 reach, backstab, no knockback,
  F inspects (rare 1 in 10); the 16x16 icons; the butterfly's roll.
- [ ] Grenade Recipe: learn it; iron/gunpowder/iron in a column; a friend crafting it gets nothing. Hold to aim (arc)
  and cook; held 3 s it goes off in your hand (half damage to you). Breaks no blocks, never NPCs. Stronger shove.
- [ ] Phoenix Wings: Slow Falling, the wings fold, beat, spread. The Headwrap worn.
- [ ] Return To Fear: die, respawn, right-click: back at the death spot (the soul vortex), 1:00 Fire Resistance, Slow
  Falling, Water Breathing; never died: it stays in your hand.

**Balance and loopholes**
- 🔴 The Gamble Case prints gold with discounts: it pays 11.62 gold on average; the key is fair 10, sold at 15, but
  `npcPrice` stacks uncapped discounts (`economy/NpcPricing.java:20-35`, `cases/PhoenixQuest.java:592-595`): 4 Emerald
  armor pieces alone ≈ 10.6 a key (+10% a case); all discounts (75% off) ≈ 3.8 a key, a 3x return. Phoenix's Stash
  also profits past ~50% off. Fix: cap the NPC discount, and/or average Gamble payouts below the cheapest key price, or
  flat key prices (note the exception in CLAUDE.md).
- 🟡 Firebird fire ignores every protection: the wave and bursts hit anything but NPCs (`cases/WeaponSkins.java:200`),
  fire lit before the damage check (`:210`, `:296`), fire damage has no attacker: burns players in town, with PvP off,
  pets, horses, farm animals. Fix: skip players/pets/passive animals; ignite only when the hit landed.
- 🟡 Grenades are very strong for the price: 10 hearts in 5 blocks for 2 iron + 1 gunpowder, one a second, stacks of
  16 (`cases/Grenade.java:15-16`, `CrateRecipes.java:123`); one learner can hand them out. Dominates Purge PvP and
  bosses. Fix: a harder recipe (TNT or gold), stacks of 4, or ~12 damage.
- 🟢 The Terrorist Room Key can be lent (Boot Camp is a soft gate). Looks intended.
- 🟢 A heavy knife backstab ≈ 16 damage (19 with Sharpness V): a one-hit kill on unarmored players in the Purge.
  Knives are 0.09% a crate: fine.
- 🟢 Phoenix Wings = permanent Slow Falling = no fall damage ever (even from cannon/grenade launches).
- 🟢 Memory is fine (pending lists cleaned at logout; `WAVE_READY` grows one entry per player, harmless).

## 6. The Casino: the Big Wheel
- [ ] (admin) `/admin npc bigwheel` facing the seats; Betting Seats within 16 blocks (op, creative).
- [ ] Sit (right-click): the screen opens; sneak closes it; a second player can't take your seat.
- [ ] 10 gold on 5: lands on 5 = 60 back in the tray (+ a chat line within 32 blocks).
- [ ] During the spin and result the bet slots are locked: try dragging, shift-click, number keys, Q.
- [ ] Same seat as a friend: each sees only their own spot. A full tray overflows to your pockets.
- [ ] Bet then log out: winnings wait. Restart mid-spin: bets and winnings survive.
- [ ] The bar (red in the last 5 s), the last results, flapper clacks, random spin length, the pub look, no text shadows.
- [ ] (admin) `/admin npc bigwheel remove`: online players get bets and winnings back.

**Balance and loopholes**
- 🟢 The odds check out (96/96/96/88/84% back); the landing is uniformly random; locks are enforced on the server
  (`casino/WheelMenu.java:55-61`); no dupe found.
- 🟡 `remove` only refunds ONLINE players (`casino/WheelBlockEntity.java:303-316`): offline players' bets and
  winnings vanish; breaking it in Creative refunds nobody. Fix: pay offline players later (or by mail), or refuse to
  remove while anyone's owed.

## 7. Guide discoveries
- [ ] Crafting, smelting or taking from a machine unlocks guide entries; (admin) `/admin discoveries all|reset [player]`.

## Docs that disagree with the code (Part 4)
- `Events.md`: the Blood Moon / Purge same-night rule (above).
- `Cases.md`: the Blood Moon Crate table misses Return To Fear (Classified: `Crates.java:154`); the `/admin case`
  kinds miss `gamble`; the key price table has no Gamble row.

## Performance pass for ~20 players (2026-12-09)

Behaviour kept the same; each change has a comment in the code saying why.
- **Server and network**
  - Boss attack visuals: one packet per player per tick (`network/TrailBatchPacket`, `event/BossFx`), was one per dot (thousands a tick in a fight).
  - Particles batched the same way (`network/ParticleBatchPacket`): Survey Stake outlines, the Blood Moon pillar, kill ash, Firebird wings, Return To Fear, the Daylight Lantern trail.
  - Pets sync only when their shown bars, hat or owner change (was every second for every pet). Their trough/bowl search reads chunk block entities, not 605 blocks.
  - Bounty progress is sent at most once a second (at once when a task completes); was the whole ~1 KB data on every block mined.
  - Body temperature's fireplace search reads chunk block entities (was 9,261 block reads per cold player per second).
  - Submersible beam rays are cached until its aim moves (or a second passes).
  - The Luminescent Aura light moves only when a block away; Jack-o'-Lantern bat sweeps are staggered and only run while bats may be out.
  - Fridges save only when something changed.
- **Client**
  - Blood Moon decorations tick only the kinds with effects, and only with a player within 32 blocks.
  - Per-tick (not per-frame) raycasts for the Spectacles and the dropped-gold name.
  - Cached textures, text layouts and settings lookups; old worlds let go on logout.
- **Bugs fixed on the way**
  - Blood Crystal Fireplace fuel was only saved for 1 in 20 fireplaces.
  - A boat light in an unloaded chunk was left behind for good.
  - The phone asked for a chat twice per new text.
  - The admin panel kept unsaved changes across servers.
  - Voice could be shut off by an old socket closing late.
- **Not done (bigger jobs, after launch)**
  - Glowing models still redraw the whole model for their glow.
  - Static decorations are drawn every frame (could be baked block models; view distance is still 96).
  - The Blood Moon boss spawn can generate chunks on the main thread (one spike per Blood Moon).
  - Aura light blocks would be left behind if the server crashes.
