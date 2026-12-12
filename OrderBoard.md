# The Order Board: helping Friendsville

Something to do when you're bored, and a reason to trade: a big cork **Order Board** in town where the people of
**Friendsville**, our sister town down the road, pin up what they need. Bob needs 32 Bread for the harvest supper,
Margaret wants a Gucci Bag for her daughter's birthday, Phil's forge is out of iron. Fill an order and Friendsville
pays you **better than the Banker would** (about double). Like a Township order board: a fresh batch of requests
comes in every delivery, everyone races to fill them, and the whole server builds up its friendship with Friendsville.

Code: `src/main/java/com/alexh/capitalism/orders/` (`OrderCatalogue` everything that can be ordered and its pay,
`OrderBoard` the board's orders and rules, saved with the world, `OrderBoardBlock` / `OrderBoardPartBlock` the six
blocks, its screen data and Fill, `OrderBoardCommands`, `OrderBoardTests`), `client/OrderBoardScreen`,
`network/OrderBoardPacket` and `OrderBoardActionPacket`; the 3D model `models/block/order_board.json` (built by
`tools/make_order_board_model.js`: posts with feet, a raised frame, notes and pins standing off the cork, a hanging
sign on chains, a stepped shingle roof, two lanterns, a shelf with paper, an ink pot and a quill), its texture by
`tools/make_order_board.ps1`. Settings (admin panel, economy): `orderBoardDays` 2, `orderBoardMaxPerPlayer` 3,
`orderBoardBigEvery` 25.

## The board

- **A big bulletin board** (3 wide x 2 tall: cork in an oak frame on two posts, a red shingle roof, an "ORDERS" sign,
  paper notes pinned all over it). Six blocks: its bottom middle draws the whole board, the other five are invisible
  Parts so a click anywhere on it works. Put up by an admin: `/admin npc orderboard` (2 blocks in front of you, facing
  you; `remove` takes the nearest down; `/admin orderboard newbatch` posts a new batch now; ops only,
  listed in the admin panel's Commands tab). Only an op in creative breaks it, and then the whole board goes.
  Right-click opens its screen.
- **One board for the whole server**, saved with the world: everyone sees the same orders.
- **A new batch every 2 calendar days (40 minutes)** (`orderBoardDays`, a server setting): **10 to 16 orders** (the board holds 16, Big Orders included), the old ones taken down
  (filled or not), with a chat line once a board is up: "📮 A new batch of orders from Friendsville is up on the Order
  Board!" A batch mixes kinds of things (at most 2 orders of a kind: crops, meals, gear...), never the same thing twice,
  and every job's things can turn up whoever is online.
- The screen counts down to the next batch.

## An order

- **Who's asking and why:** a Friendsville name (Bob, Phil, Margaret, Doris, Earl, Gus, Mabel, Otis, Ruth, Walt...)
  and a short line of what it's for ("for the harvest supper", "my old sword finally snapped"). Flavor only.
- **What:** one item and an amount: "32 Bread", "3 Iron Swords", "1 Prada Bag", "10 levels of XP".
- **The pay:** always **whole gold** (rounded to the nearest gold, at least 1), shown with a gold ingot. **2x what the Banker would pay**, or 1.25x the fair price an NPC shop sells it
  for, whichever is more (and always at least 2 gold more than the Banker; at least a gold). Things neither buys nor
  sells, and things the Banker only pays scrap for (meals 1.6 gold each, cocktails 1.6, a Knowledge Book 10, a
  designer bag 30, an iron sword 3, a diamond pickaxe 45, XP 1 gold a level...), are priced by hand in the catalogue.
- **Never more than an NPC shop's lowest price** for anything an NPC sells (so buying from an NPC to fill an order never
  makes money). Orders only BUY, so `NpcPricing` doesn't apply to them, the same way it doesn't to the Banker.
- **Filling it:** you hand over the whole amount at once from your inventory (gear must be undamaged; meals and
  drinks any quality) and get the gold on the spot, with a stamp, a "FILLED" mark on the note and your name on it
  ("FILLED · Sam") until the next batch. **First come, first served:** once filled, it's done for everyone.
- **Up to 3 orders per player per batch** (`orderBoardMaxPerPlayer`, a server setting), so one person can't take the lot.

## What gets ordered (`OrderCatalogue`)

Every job's work turns up, so every job has customers. Each batch mixes kinds (never two orders for the same
item; at most 2 of a kind). Any job's orders can go up whether or not anyone with that job is online.

| From | Orders like |
|---|---|
| Farmer | Fertilizer, Super / Fast Fertilizer, rice, Meat Slabs, raw fine cuts |
| Cook | cooked meals, seared fine cuts |
| Bartender | cocktails and drinks |
| Librarian | Knowledge Books, Knowledge Pieces |
| Weaponsmith / Toolsmith / Armorsmith | swords, axes, pickaxes, shovels, hoes, bows, armor pieces |
| Designer | bags (Gucci, Burberry, Louis Vuitton, Prada), backpacks and satchels |
| Pet Trainer | Ownership Tags, Training Sticks, Training Feed |
| Anyone | crops and seeds, bread, raw meat, leather, wool, arrows, monster parts (bones, string, gunpowder, ender pearls, blaze rods...), Blood Shards, ingots, coal, logs, books, **XP levels** |

Amounts scale with how easy the thing is: 32-64 of a crop, 4-8 of a meal, 1-3 of a sword, 1 bag. The catalogue is
one list in code, like the Bounty Clerk's, so adding an order is one line.

## Friendsville friendship and Big Orders (the tracking)

- **Your Ledger:** orders you've filled, gold earned from them, and your favorite customer (who you've helped most).
- **Standings:** an **Orders filled** board in the existing Standings (`bounty/Standings`), top 10 for the server.
- **The town's friendship:** every order anyone fills adds to a server-wide **Friendship** count, with named levels
  (Strangers, then Neighbors at 15, Friends at 40, Good Friends at 80, Sister Towns at 160, **Best Friends at 300**:
  sized for a server of 13-15 players, a few days of play), announced
  in chat when it goes up.
- **Big Orders:** **every 25 orders filled** (`orderBoardBigEvery`), the NEXT batch has **1 to 3 Big Orders** (within the 16). A Big Order
  comes from one of Friendsville's shops and wants several things at once from that trade, paying **1.5x** what they'd
  pay separately: "**Mitchell's Butcher Shop** Big Order: 2 Beef Rib Slabs, 16 Raw Pork Belly, 32 Raw Mutton".
  Each shop has its own trade: Mitchell's Butcher Shop (meat), Rosie's Bakery (bread, cakes, wheat), The Rusty Anvil
  (swords, tools, iron), Hartley's Hunting Lodge (bows, arrows, monster parts), Granny Pearl's Kitchen (meals),
  The Tipsy Toad tavern (cocktails), Friendsville Library (Knowledge Books and Pieces), Bloom & Co. Boutique (bags),
  Green Thumb Farm Supply (seeds, crops, Fertilizer), Paws & Claws Pet Parlor (Pet Tags, Training Sticks). A Big Order
  is pinned bigger, on gold-edged paper with the shop's name across the top, and filled all at once like any order
  (it counts as one order toward your 3).

## The screen

- A cork board with the notes pinned on it, 6 to a page, 3 across (so names fit, on two lines if needed) (Big Orders first, on gold-edged paper: "★ BIG ORDER ★" and the
  shop's name). Each: a pin, the requester's name and why, the item's icon and amount,
  "have 12/32" (red when short), the pay in gold, and **Fill** (lit when you have it all and haven't filled your 3).
- Filled notes get a red **FILLED** stamp and the filler's name.
- Tabs: **Orders** and **Ledger** (your orders filled, gold earned, favorite customer, ranking and the top 5 fillers;
  the town's Friendship level with a bar to the next, orders filled by everyone, orders to go till the next Big Order).
  Along the top a countdown to the next batch; along the bottom "Filled this batch: 1 / 3" and the Friendship level, with a bar and the count to the next standing under it ("12 / 15").
- The Bounty Clerk's Ledger shows the **Orders filled** standings too (`bounty/Standings`).
- No text on the screen has a drop shadow (dark ink on parchment, flat light text on the frame).

## How big it is in the economy

With 10-16 orders each paying about 5-40 gold, a batch puts about **130-330 gold** into the server. At one batch every
2 calendar days (40 minutes of play) that's about 150-375 gold an hour for the whole server, small next to what 20
players earn working (~35 gold an hour each = ~700) but a nice bonus for whoever fills them. Every order pays about
double the Banker, so players who make things earn more filling orders than selling to the bank, and the people who
need ingredients (Cooks need crops, smiths need iron) buy from other players to fill their own.

## Testing (`town/OrderBoardTests`)

A batch has 10-16 orders, no duplicate items, nothing the server can't make; every catalogue entry pays whole gold, at least 2x the
Banker and never more than the lowest NPC price; filling takes exactly the items and pays the gold; a filled order
can't be filled twice; the per-player limit; a new batch replaces the old; Friendship levels and the Big Order;
Standings update.

## Friendsville (the secret town, `orders/Friendsville`)

Friendsville is a real place: a world of its own (`data/capitalism/dimension/friendsville.json`: a flat world of
warm-ocean water 10 blocks deep over sand, forever, with no structures and nothing generated). Nobody can walk, fly or
sail there, and it never shows up on a map.

- **The island** is made the first time anyone goes (`Friendsville.generate`, saved so it's never made twice). It's a
  sandy desert island about our town's size (about 140 x 125 blocks, with a wobbly coast, not an oval). Dunes rise
  gently to the middle over a sandstone core, and the shallows fade out to the deep turquoise sea, with seagrass on
  the sand. It has 9 leaning palms (jungle logs and leaves), dead bushes, and a spruce **dock** out from the south
  beach with lanterns on its posts and **an Order Board at its end**. Admins build the town on it in creative.
- **The ferry there** (`orders/FerryBoat`): admins moor it on the mainland with `/admin npc ferry` (stand at the
  water's edge looking out over open water). It's **hidden**: only its mooring is kept until the town is **Best
  Friends** with Friendsville (300 orders filled). Then the ship appears there (as soon as that spot is loaded) and
  the whole server's told where it's docked. **Right-click any block of it to sail to Friendsville.** It remembers
  where you left from. Every 5 seconds the mainland ferries are matched to the Friendship
  (`FerryBoat.onServerTick`): docked at Best Friends, hidden again below it however the count got there.
  `/admin npc ferry show` makes the hidden ones appear now (to see it; they stay up till a restart or the Friendship
  is set, `FerryBoat.previewing`); `/admin npc ferry remove`
  shows the nearest one and `remove confirm` takes it away (its blocks go back to water and air) and forgets it. The mainland's Order Board no longer sails anyone: its Ledger points
  best friends to the ferry at the harbor.
- **Home:** on Friendsville's dock board the button is **⛵ Ferry home**, and it brings you back where you left from
  (to the overworld's spawn if that place is gone).
- **Ops** go any time with `/admin friendsville` (and `/admin friendsville home`), to build it.
- **The Friendship by hand:** `/admin friendsville friendship` shows the town's orders filled, its level and how
  far to the next; `add <n>`, `remove <n>` and `set <n>` move it (no level-up messages, no Big Orders; reaching Best
  Friends docks the hidden mainland ferries, as filling orders would; dropping below it hides docked ones again (`FerryBoat.hide`: their blocks go, the mooring stays, it comes back at
  Best Friends). **`/admin world start` resets the board** (`OrderBoard.resetForStart`): the Friendship back to 0 (Strangers),
  no Big Orders due, everyone's standings cleared, docked mainland ferries hidden again, the playtest batch taken down (a fresh one goes up within 5
  seconds); where boards stand is kept.
- **DEV: `/admin friendsville complete`** (`friendsville/IslandLand`) sets the town's orders filled straight to 300
  (Best Friends: no level-up messages, no Big Orders) and docks every hidden mainland ferry now (one whose spot isn't
  loaded docks as soon as it is; with none moored yet, the next `/admin npc ferry` docks at once). It says what the
  count was; **`/admin friendsville complete undo`** puts it back (plain `undo` remembers the count from the last `complete` until the server restarts; `undo <orders>` sets any count), hiding the docked ferries again.
- **The ferry home** (`orders/FerryBoat`): a big wooden sailing ship moored in Friendsville, built from blocks by
  `/admin npc ferry` (stand at the water's edge looking out to sea; its stern goes 2 blocks ahead of you). It's
  a little galleon, 26 blocks long with its bowsprit, 9 wide and about 24 tall: a dark oak hull with a pale stripe, a flared
  wale and gunport lids, a raised sterncastle over the captain's cabin (stern window gallery, door, stairs, the wheel,
  lanterns), a forecastle, three masts with bellied sails (red bands on the big ones), a crow's nest, red pennants,
  chain shrouds, a jib and bowsprit with a hanging lantern, barrels, a hatch and an anchor (no chest). Ferries built
  before this redesign are still recognised by `remove`: take one away and place it again to get the new ship.
  It's only built in open air and water and never replaces anything. **Right-click any block of it to sail home.**
  `/admin npc ferry remove confirm` takes the nearest one away. **Placing it by a dock:** it looks for the first open
  water ahead (up to 16 blocks, so you can stand on the dock), then slides the ship out and sideways as little as it
  takes to clear the dock. Above the waterline only air and water will do; below it, shallow sea bed is fine.
- **What's on the island** (the town admins build with `/admin friendsville build`, Friendship Tokens: one per order
  filled once the town is Best Friends, the Mart, the wishes, the island fish, the slot machines, the Sand Crab and the
  Megalodon): `Friendsville.md`.
