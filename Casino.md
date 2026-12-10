# The Casino: the Big Wheel

A betting wheel that never stops (code: `casino/`). An admin builds the casino: a **Big Wheel**, placed with
**`/admin npc bigwheel`** (exactly where you stand, even between two blocks, facing exactly the way you look: stand where
its middle goes, look toward the seats; `/admin npc bigwheel remove` takes the nearest away and gives everyone
their bets and winnings back (now if online, at their next login if not: `casino/CasinoRefunds`; the same if it's broken in Creative); `casino/CasinoCommands`), or from the creative tab (`casino/WheelBlock`, its base block is
invisible), and **Betting Seats** (`casino/WheelSeatBlock`) round it from the creative tab; only an op in Creative places
or breaks them (`cases/Bunker`). The look is our own (not copied from any game).
- **Out of step?** `/admin bigwheel reset` (the nearest wheel within 8 blocks) starts it over as if just placed: a new
  betting round from the start, the wheel at rest, no results shown, this spin's locked bets let go (still in everyone's
  bet slots), open betting screens closed, and it's put back where its seats look for it, so they find it again
  (`WheelBlockEntity.resetRounds`). Bets, winnings and what it owes anyone are kept.

## The wheel (`casino/Wheel`, `casino/WheelBlockEntity`, drawn by `client/WheelRenderer`)
- **An old pub wheel**, made for a gloomy wooden bar: **3 blocks across** in a frame of dark, knotted, cracked oak with
  old iron fittings (posts on plinths, iron capitals and ball finials, a crest on the beam), its feet on the floor.
  **25 segments** in faded, chipped paint on dark wood: **1** (twelve, bone), **3** (six, moss green), **5** (four, slate
  blue), **10** (two, plum), **20** (one, ochre), spread so the big ones are apart (`Wheel.SEGMENTS`); hand-painted
  numbers, thin iron dividers nailed down, scratches, tankard rings and pipe-smoke grime (textures by
  `tools/make_casino.ps1`, at 8x). A raised oak rim banded with iron, a peg between every two segments, a ring of iron
  studs, a tarnished brass hub. No lights, no shine.
- A **flapper** hangs at the top: every peg that passes flicks it aside with a **clack** (higher while it's fast).
- **Rounds, forever:** **bets open for 30 seconds**, then it **spins**, then shows **where it landed for 4 seconds**,
  and the next round starts.
- **Every spin is random:** how far it goes (5 to 8 whole turns plus any part of one more) AND how long it takes (11 to 15
  seconds) are picked fresh each spin, and it eases out slower and slower, the last pegs creeping past the flapper, so
  nobody can tell from how it starts where it'll stop. Nothing is scripted per number: the result is simply where that
  random spin leaves it (it always settles well inside a segment, never on a peg). The wheel turns clockwise as you look
  at it; the number under the flapper is the result (`Wheel.segmentAt`).
- **Where it landed** goes in chat only to bettors within 32 blocks of the wheel. The spin is drawn on its own smooth
  clock (the world's clock jumps when the server corrects it).
- **Payouts:** bet on the number it lands on and you get **your bet back plus your bet times that number** (10 gold on
  5: 60 back). Each number pays back about 96% on average (10: 88%, 20: 84%): the house's edge.

## Betting (only from a seat)
- **The Betting Seat:** an old pub chair, worn buttoned brown leather (cracked, scuffed) on dark oak with iron fittings, with a little **betting box**
  on its left arm (a felt top with a coin slot). **Right-click it:** you sit, facing the way it was placed (toward the
  wheel), and the **betting screen** opens. Right-click it again to reopen the screen; sneak to stand up (the screen
  closes). A seat works with the **nearest Big Wheel within 16 blocks**.
- **The betting screen** (`casino/WheelMenu`, `client/WheelScreen`): an old gambling table, worn green baize in dark oak and tarnished brass,
  no blur so you still watch the wheel.
  - Along the top, the round: a draining bar "BETS CLOSE IN 23s" (red in the last 5), "SPINNING...", "LANDED ON 5!"; the
    last 8 results as coloured chips; what you've got on the table.
  - **A card per number** (its colour, what it pays, how often it's on the wheel) with its **BET SLOT**: drop gold in
    (nuggets, ingots, blocks). Whatever's in a slot when the wheel spins is your bet on that number.
  - **The slots LOCK** (a padlock over them) the moment it spins, and stay locked until the next round's bets open:
    nobody can take a bet back once it's rolling. Then the bets are used up and the winning card lights up.
  - **YOUR WINNINGS:** a tray of six slots your winnings land in, as gold (blocks, ingots, nuggets). Take them when you
    like; anything that doesn't fit goes straight into your pockets (or waits for you if you've left).
- **Nobody can take your bets:** the screen only opens from a seat at that wheel (`WheelBlockEntity.seated`), and it
  shows YOUR spot only (`WheelBlockEntity.spot`): everyone has their own bet slots and winnings at each wheel, even
  sitting in the same seat. Your spot (bets and winnings) is saved with the world.

## Tests
- `gradlew runPhoto -Pphoto=phoenix` (shots `phoenix_wheel*`): the wheel and three seats, mid-spin, landed, the betting
  screen from a seat.
