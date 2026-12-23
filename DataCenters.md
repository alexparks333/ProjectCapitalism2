# Data Centers, the E-Wallet and the Markets

The lore: a Real Estate agent bought up land in town and built loud, ugly data centers (`Decorations.md` > Cooling
Vent: their smog). Now anyone can build one: **Server Racks** round a **Data Center Core**, cooled with **Coolant
Pipes** to a **Water Pump**, where every player keeps their own gold, takes it out anywhere with the phone's **E-Wallet**, and
gambles it on **Bitcoin** and **AI startups**. But the core IS the data: destroy it and everyone's gold in it is gone.

## The Server Rack (`datacenter/ServerRackBlock`)
- **Two blocks tall**, like a door: a black cabinet of drive bays, blade servers and a network switch, a little blue
  status screen up top. Its **lights blink** (green, some blue, the odd amber, each on its own rhythm: an animated
  glowing layer, `models/block/server_rack_lower` / `_upper`), and it gives off a little light (6).
- **Its back** (the side opposite its lights) has a round **copper coolant port** on its **bottom half** (only there),
  where a pipe plugs in. Its look shows whether it's working (`PORT`, set by the pipe run: `CoolantPipeBlock.refresh`):
  **open** (nothing plugged in: the bare port); **dry** (a pipe plugged in but no water reaching it: a bolted copper
  coupling and collar out to the pipe, an empty sight glass, a **red light**); **wet** (water flowing: the sight glass
  full of moving water, a **green light**) (`server_rack_lower` / `_dry` / `_wet`, `coolant_coupling`).
- Faces whoever places it. Breaking either half breaks both; only the bottom drops it. Pickaxe. Pistons can't move it.
- **Anyone can craft it** (an ordinary crafting table): Iron Ingot, Glass Pane, Iron Ingot / Redstone, Copper Ingot,
  Redstone / Iron Ingot, Glass Pane, Iron Ingot makes **1**.
- **It has to be cooled** (`needsCooling`, on by default): a run of Coolant Pipes from its port to the top of a
  Water Pump that's in water (`DataCenters.cooled`). A **hot** rack doesn't count round a core; it **smokes** out of the top, now and
  then a little flame flickers on its front.
- Tooltip: "Around a Data Center Core: everyone can keep 8 more gold in it. Needs cooling: a Coolant Pipe from the port
  on its back to a Water Pump in water."

## The Coolant Pipe (`datacenter/CoolantPipeBlock`)
- **Joins up like pipes in games**: to the pipes next to it (any side, up and down too), to the coolant port on a Server
  Rack's bottom half, and to the **top** of a Water Pump (from above only). Nothing else: not straight to water.
- **Its look:** a glass tube between copper ends: a glass joint in the middle, a copper flange where each arm meets the
  next thing, glass between (`models/block/coolant_pipe_*`, cutout). **While the run reaches a pump in water, water
  flows through the glass** (`FILLED`, animated `coolant_water`), the whole run at once (`CoolantPipeBlock.refresh`, a
  moment after anything next to a pipe changes); pull the pump or let it run dry and the water drains out of them.
- **Crafting:** Copper Ingot, Glass, Copper Ingot in a row makes **1**. Pickaxe.
- A run of up to 512 pipes is followed (never into unloaded chunks). One run can cool many racks.
- **Anyone can lay pipes in the town center** (and take them up): the one thing besides pumps that can be placed there off
  your own lot (`Town.md`, `TownProtection.coolingBlock`).

## The Water Pump (`datacenter/WaterPumpBlock`)
- **One pump cools at most 5 racks** (`DataCenters.RACKS_PER_PUMP`). On a run with more racks than its pumps can
  water, each pump takes the racks **nearest it along the pipes** (5 each; a rack only once, by whichever pump is
  nearest), the rest stay hot. Two pumps on a run water 10, and so on, wherever they join it (`DataCenters.scan`: a
  walk from each pump, the nearest pairs first). **Water fills the whole run**, but **the pipe's arm into a rack's port
  is empty glass for the racks its pumps can't water** (per-arm `wet_*` states, `Scan.wetArms`), so no water looks to go in.
- **A hot rack** (cooling on, not watered): its port's light red, smoke, and **every light on its front red and
  blinking** (both halves: `ServerRackBlock.HOT`, `server_rack_glow_*_hot`, `tools/make_coolant_pipe.ps1`). Set by
  the pipes (`CoolantPipeBlock.refresh`), when it's placed, and every 5 seconds round each loaded core
  (`DataCenters.checkCooling`).
- **Sounds:** a working rack chirps quietly now and then (a high note-block bit); **a hot one beeps an alarm**, louder,
  high and low by turns (`ServerRackBlock.animateTick`, client only). **Noise-Cancelling Headphones silence both**
  (`HeadphonesSound`, like the Cooling Vent).
- **Goes IN water:** placed into water it stays waterlogged ("A Water Pump goes in water" anywhere else). A squat iron
  casing with copper bands and intake grates, a copper neck and **one outlet, on top**, for a Coolant Pipe.
- **Crafting:** _, Copper Ingot, _ / Iron Ingot, Piston, Iron Ingot / Iron Ingot, Bucket, Iron Ingot makes **1**. Pickaxe.
- **Small pools get drunk dry:** every 30 seconds while it's cooling a rack, if its water is a **small pool (9 water
  blocks or fewer counting the pump: a 3x3)**, the whole pool is gone at once (a slurp, a splash: all of it, so it can't
  refill itself), the pump runs dry and its racks heat up. A lake, a river or the sea lasts for ever. A pump cooling
  nothing drinks nothing.
- **Anyone can put pumps in the town center** (and take them up), like pipes.

## The Data Center Core (`datacenter/DataCenterCoreBlock`, `DataCenters`)
- A steel casing round a black port with a **pulsing cyan ring** (a bright dot runs round it) and light channels up its
  sides (animated glow); light 10. Faces whoever places it. Pickaxe; pistons can't move it; explosions can't break it.
- **Anyone can craft it:** Gold Ingot, Redstone Block, Gold Ingot / Diamond, Comparator, Diamond / Gold Ingot, Redstone
  Block, Gold Ingot makes **1**.
- **It counts the racks round it:** every **cooled** Server Rack in the **10x10 square** round it (`areaSize`: 4 rows
  west and north of the core, 5 east and south, since an even square has no middle block) whose bottom half is from one
  below the core to one above it, each counted once.
- **Look at a core to see its area** (`client/DataCenterRangeRing`): a glowing cyan ring on the ground round the edge, a
  glowing band rising from it over and over, and a light on top of every rack in it: **green** if it counts, **red** if
  it's too hot. Only you see it.
- **Every player keeps their OWN gold in it, up to 8 gold a rack** (`goldPerRack`): 10 racks = 80 gold each. Nobody sees
  or touches anyone else's.
- **Naming it:** whoever built a core (`DataCenterBank.builder`; anyone, for an old core with none recorded) gets a
  **Name** button on its screen: type a name (up to 24 letters, plain text), Enter or Save (`NameDataCenterPacket`,
  `DataCenters.rename`; blank takes it off). The name is the screen's title and shows **instead of where it is** on
  everyone's E-Wallet, `/ewallet` and the messages (`DataCenters.where`, saved in `DataCenterBank.names`; gone with
  the core).
- **Two cores can't share racks:** their squares can't overlap (a core can't go within 9 blocks across, 3 up or down,
  of another: "Too close to another Data Center Core").
- **Right-click: its screen** (`datacenter/CoreMenu`, `client/DataCenterCoreScreen`), a server console: the racks (a
  tiny blinking cabinet each; hot ones red, "3 too hot!" flashing, and a line taking turns with the room line: "Pipe hot
  racks' backs to water"), what each player can keep here, **your gold here** as a bar ("12 gold / 80 gold"), what you
  carry, your whole E-Wallet, and the buttons:
  - **DEPOSIT +1 / +10 / MAX** (gold, from your inventory: nuggets, ingots and blocks, with change; MAX = as much as you
    carry and there's room for),
  - **WITHDRAW -1 / -10 / ALL** (of your gold in THIS core, into your inventory; what doesn't fit drops at your feet,
    locked to you).
- **The gold isn't in the block** (`datacenter/DataCenterBank`, saved with the world, by player and core position), so
  a core in an unloaded chunk can still be withdrawn from by phone.
  - **Fewer racks (or hot ones) never take gold away:** it stays (the bar shows red "Over the limit"), you just can't put
    more in till there's room.
- **FROZEN (not enough cooled racks), not lost:** a core remembers how many of its racks are **cooled**
  (`DataCenterBank.cooledRacks`, checked every 5 seconds while its chunk is loaded: `DataCenters.checkCooling`; an
  unloaded one keeps what it last was). **Your** gold there is **frozen** only while it's **more than those hold** (8
  gold a cooled rack): still yours and still counted (balance, net worth), but it **can't be taken out or spent**
  (E-Wallet, the markets, the core itself) till enough racks are cooled again. Hot racks alone freeze nothing: 3
  cooled racks hold 24 gold, so 2.5 gold there is fine with any number hot. Per player, per core: someone with less
  there isn't frozen; your other data centers work as normal. You're told when your share freezes and thaws. The core
  screen says "Your gold here is FROZEN: cool more racks to hold it" only then.
- **ALL DATA WAS LOST:** when a core is **destroyed** (broken, or removed any other way), **everyone's gold in it is
  gone** (`DataCenters.coreLost`). Each owner gets a big red title "ALL DATA WAS LOST" and "-73 gold", and a chat line
  saying which core; someone offline is told when they next log in. So:
  - **Only whoever built it can break it** (or an admin); anyone else: "Only whoever built this Data Center Core can take
    it down" (`DataCenters.onBreak`).
  - While anyone's gold is in it, **breaking it takes two goes**: the first stops with a red warning ("This core holds
    230 gold of 4 players' gold. Destroy it and ALL DATA WILL BE LOST") and the builder has 10 seconds to break it again.
  - It's blast-proof, and pistons can't move it.
- It earns nothing itself (a wallet, not a bank: the Investment Chest earns; the markets gamble).

## The E-Wallet (the phone, `client/PhoneScreen`; `/ewallet`)
Your gold in every Data Center Core, plus your **market cash waiting for room**, **taken out anywhere** (gold goes IN only at a core).
The E-Wallet app has three tabs at the top: **Wallet**, **Bitcoin**, **AI**.
- **The E-Wallet is every data center you're in, added up**, each one's share **tracked on its own**
  (`DataCenterBank`: owner -> core -> gold): a destroyed core loses only its share, a frozen one locks only its share.
- **Wallet:** the **balance** (big, with a decimal: "32.6 g"), what's frozen ("10.0 g frozen (too hot)", red), what's
  waiting ("12.0 g waiting for room", gold), what you carry; then pick an amount: **1 g, 5 g, 10 g, 25 g, 64 g, All** (a tap puts it in the box) or **type** whole
  gold, then the **Withdraw** button ("Withdraw 10 g"; Enter does the same). Below: **each data center, two lines**:
  where, and its amount, "FROZEN" or "GONE" in red. Taking out comes from your fullest core that isn't frozen.
- **Winnings have to fit in your data centers** (`DataCenters.settle`): Bitcoin sold and startups that made it are
  **market cash**; as much as there's room for moves straight into your cores (the ones you have gold in or built,
  each up to what its cooled racks hold for you: 8 gold a cooled rack, so it never freezes them). The rest **waits**:
  safe, in your balance and net worth, but not spendable or withdrawable. **It comes in as room turns up**: take some
  gold out and that much flows in, cool more racks, or put gold in at another core (checked every 5 seconds too). With
  nothing to take out, withdrawing says so ("Your market cash is waiting for room..."); the phone says how.
- **`/ewallet`**: your balance, each core and what's waiting for room; **`/ewallet withdraw <gold>`** or **`/ewallet withdraw all`**.
- Phone actions `Phone.EWALLET` (show) and `EWALLET_WITHDRAW` (`text` = nuggets or "all"); the server checks everything
  (`DataCenters.phoneWithdraw`); `network/EWalletSyncPacket` carries the balance, what's available (not frozen, not waiting), what's waiting, gold carried and the cores
  (each with `running` and `frozen`).

## The Markets (`datacenter/Markets`; the E-Wallet's Bitcoin and AI tabs)
Two ways to gamble E-Wallet gold, each risky in its own way. Buying takes E-Wallet gold (from the cores); what comes back is **market cash**, part of the E-Wallet, moved into your
cores as there's room (above: the rest waits; once moved it's core gold like any other).
Prices and gold here show **with a decimal** ("47,213.9 g", "58.1 g": a tenth of a gold is about a nugget).
- **The trading day:** Bitcoin trades **6:00 am to 7:00 pm** (game time). At **nightfall (7:00 pm) the closing bell
  rings**: Bitcoin's final price for the day, every AI startup has its night, **tomorrow's pitches**, and the whole
  server sees "[Markets] Closing bell! Bitcoin 47,213.9 g +8.4%" and the headline (`/notifications markets off` hides
  it). Everyone holding anything gets **their report** in chat ("Your Bitcoin: 58.1 g (+4.2 g today). ChatGPA MADE IT!
  Paid 105.0 g (x2.1). Overfit Labs went bust. Your 10.0 g is gone. 2 startups still running."), no sound; if they were
  away, when they log in. A night slept through still rings the bell (as soon as it's noticed).
- **Bitcoin** (one price for the whole server; **starts at 47,000 gold a coin**, so you buy a bit of one):
  - **Random, from a seed** (`seed`, saved; each step draws its own generator from the seed and a counter, so the same
    seed walks the same path). **It swings hard day to day but never rides one way for weeks.** A step every 500
    clock ticks while open (26 a day, `btcStep`):
    - a **trend**, up or down, runs 13 to 39 steps (half a day to a day and a half), then another, **3 times in 4 the
      other way** (a run up, then a sell-off; a dip, then a bounce);
    - a **pull back toward its anchor** (`anchor`, saved: where it's been the last couple of days, following it slowly;
      `PULL` 0.05 a step): a run that goes too far snaps back, but the anchor moves, so over weeks it can still wander;
      `/admin markets bitcoin <gold>` moves the anchor there too;
    - the noise **clusters** (GARCH: about 3% a step when calm; a wild move makes the next ones wilder);
    - **fat tails** (now and then a step 2.5x as big);
    - **jumps**: rare **crashes** (-10% to -30%), rare **spikes** (+8% to +28%), very rarely a **collapse** (-78% to -98%).
  - All told (simulated, 3000 runs of 100 days): **very volatile day to day**, about **20% a day** on average, but a
    whole week only about 34% (90% before the pull), 1 week in 15 doubles or halves, and 5 days running the same way
    is about the longest streak. After 100 days the middle half is between 17,000 and 64,000. No riding it for weeks.
  - At the closing bell, sometimes (8%) **a news shock**: "Bitcoin ETF approved!" (+25%), "The halving hits" (+20%), "A
    big company puts its savings in Bitcoin" (+15%), "A billionaire tweets a rocket emoji" (+10%), "...a dog picture"
    (-10%), "A whale dumps everything" (-15%), "A country bans Bitcoin mining" (-20%), "A huge exchange gets hacked"
    (-25%), "A big exchange goes bankrupt overnight" (-40%). Otherwise the headline says how the day went.
  - **BITCOIN IS DEAD** if it ever falls **under 1 gold** (only by a collapse now: rare): worth 0, no trading,
    "DEAD" on the tab, until an admin brings it back: `/admin markets bitcoin reset [seed]` (47,000 gold, a new random
    seed or the one given; the dead coins people held are gone) or `/admin markets bitcoin <gold>` (that price, coins
    kept).
  - Pick an amount (**10 / 100 / 500 gold**: a tap puts it in the box, or type gold), then press **Buy** (that much
    gold of Bitcoin), **Sell** (that much gold's worth) or **Sell all**: buttons only, Enter doesn't trade. Only
    while it's open. **1% fee** each way. **Only E-Wallet gold** (in data centers, not frozen; not what's waiting),
    never gold you carry: the tab says "E-Wallet to invest: 120.0 g", or in red "E-Wallet empty: put gold in a data
    center". At most **5000 gold's worth** held.
  - The tab, **one thing to a line**: "₿ Bitcoin" and OPEN / CLOSED / DEAD; the price (big); today's change; **today's
    chart** (left to right, a dashed line at the open, green when up, red when down, a white dot now; "Closed · opens
    6:00 am" over it at night); "You hold 0.002106 ₿", "Worth 99.0 g", your gain "+4.2 g (+4.4%)"; the buttons; the
    headline. It refreshes every 2 seconds.
- **AI** (**fund a startup**):
  - **3 pitches a day** (new at every closing bell), from a list of silly startups ("ChatGPA: Does your homework
    (badly)", "HallucinAItion", "Llama Drama", "Gradient Dissent", "Quantum Toaster", "Villager GPT"...), each with a
    **% of success** (25% to 80% when it pitches).
  - Pick one and **1, 3, 5, 7 or 9 nights**. **Each length has one price, no other amounts** (no mixing, no typing):
    **1 night 25 gold, 3 nights 75, 5 nights 150, 7 nights 250, 9 nights 500** (`Markets.stakeGold`). **Each pitch
    rolls its own pay for each length** (`Pitch.mults`, fixed when it pitches): the length's usual (0.95, 1.0, 1.04, 1.07,
    1.1: about fair) divided by its % of success, times the startup's deal (x0.8 to x1.22) and a bit more luck per
    length (x0.92 to x1.08); x1.1 to x30. At 50%: 1 night about x1.4 to x2.5, 9 nights about x1.6 to x2.9. So **a broad
    spread: some pitches bad, some okay, some great**; the player has to judge. Longer runs pay a little more for their odds (the reward for locking the gold up while its
    odds wander). Fund as many as you like, the same one again too, **up to 10**. E-Wallet gold only, like Bitcoin.
  - **Every closing bell its % of success moves** (a little, give or take 7%; 1 night in 6 news hits: "Raised money
    from a guy named Chad." +10 to +25, "Its chatbot told a customer to eat glue." -10 to -25), 2% to 98%.
  - **When its nights are up: ALL OR NOTHING.** A roll against its % of success: it **made it** (stake x multiplier
    into market cash) or it **went bust** (the gold is gone).
  - The tab: "Pitches today" (each name and its % of success, green / yellow / red; tap one), its line, the night
    buttons ("Nights 1 3 5 7 9"), "3 nights: pays x2.5 if it makes it", and one **Fund** button saying the price and the win ("Fund 150 g, win 375 g"); then **Your startups** (n/10; scrolls): each
    name, its % of success and last night's move, "50.0 g pays x2.1", nights left, its news.
  - A startup doesn't count in net worth (nor does Bitcoin): only gold sitting in the E-Wallet.
- Phone actions `MARKET` (show), `BTC_BUY` (nuggets), `BTC_SELL` ("all", "gold:<nuggets>", "pct:25"), `AI_FUND` ("name|nights");
  `network/MarketSyncPacket`. Saved in `capitalism:markets`.
- **Admin:** `/admin markets close` (ring the closing bell now), `/admin markets bitcoin <gold>`, `/admin markets
  bitcoin reset [seed]`.

## The money stays honest
- E-Wallet gold **counts in your net worth** (the leaderboard, `/balance`'s storage, the death tax), like a chest: the gold
  sitting in it (your cores, frozen too, and market cash), **not** what's invested (Bitcoin, AI startups), counted in the same recount as your inventory
  (`economy/GoldLeaderboard.recount`, `GoldLedger.ewallet`), so moving it in or out is never counted twice or missed; an
  emptied (or lost) E-Wallet counts 0.
- **`/pay`, Shopfronts and NPCs can't spend it** (they only take from your inventory), nor does `/pay death` collect it:
  take it out first.

## Settings (admin panel > Data centers, `[datacenter]`)
| Setting | Default | Meaning |
|---|---|---|
| `goldPerRack` | `8` | Gold each player can keep in a core for every rack round it |
| `areaSize` | `10` | The square round a core where its racks count (10 = 10x10; even sizes have the extra row east and south); cores' squares can't overlap |
| `needsCooling` | `true` | Racks only count when a Coolant Pipe runs from their port to a Water Pump in water. Off: every rack counts |

## Files
- Textures: `tools/make_server_rack.ps1` (the rack's fronts, side, top, item icon and animated glow; the core's front,
  side, top and animated glow); `tools/make_coolant_pipe.ps1` (the pipe's copper, glass and flowing water; the pump; the rack's back with the
  port, empty and piped).
- Tests: `datacenter/DataCenterTests` (`datacenter_rack`, `datacenter_core`: counting, room, the E-Wallet, ALL DATA WAS
  LOST; `datacenter_cooling`: pipes, the port on the bottom half only,
  pumps (top only, dry or in water), water through the run, small pools drunk dry; `datacenter_markets`: Bitcoin open and closed, the fee, the same seed the same path, dead under 1 gold and reset,
  selling, pitches, multipliers, startups all or nothing, net worth), `core/SettingsTests` ("settings_datacenter").
- Photos: `-Pphoto=datacenter` (`dc_wide` down the aisle at night, `dc_aisle`, `dc_core` (the ring), `dc_pipes` (behind the
  back row: the pipes over the water trench and its pump, the one hot rack smoking), `dc_screen`); the phone's tabs are
  `phone_ewallet`, `phone_bitcoin`, `phone_ai` in `-Pphoto=phone`.
