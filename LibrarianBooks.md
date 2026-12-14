# Librarian Skill Books: every book, what it does, and the odds

Every skill book in the game (`Librarian.md` > Skill books has how the tables work; the code is `librarian/Skill`). Each
book has its own cover. **Keep this matching `Skill` when a book changes.**

## How a book is picked (two steps, plus the Blood Moon Books: see below)
1. **Lesson or trait?** A Rough Book is a trait **1%** of the time, a Delicate Book **12.5%** (it costs a
   Diamond). A Librarian with **Lucky Librarian** on doubles that, and a fine Knowledge Piece raises it more, but a book
   is **never more than 15% likely to be a trait** (`Skill.MAX_TRAIT_CHANCE`): so **2% / 15%** with Lucky Librarian.
2. **Which one?** Within lessons, or within traits, by weight:
   **common 10, rare 4**.

**Knowledge Pieces multiply the trait chance too** (Librarian.md > Knowledge Pieces): Faded x1, Clear x1.5, Bright
x2, Radiant x3, and Lucky Librarian doubles that again (no cap). The tables below are for a Faded piece.

Each percentage below is both steps multiplied together: the real chance that one written book is that book. Each
column adds up to 100%.

## Lessons (timed) — 24 books (16 common, 8 rare), plus 1 instant book (common) drawn with them
Read it and you get an effect. **Rough Book: level I for 1 Minecraft day (20 minutes). Delicate Book: level II (the
numbers in brackets) for 2 days (40 minutes).** Gone on death, but milk and Totems don't clear them. Bookworm makes them last longer.

| Lesson                 | Tier   | Effect: level I (level II)                                               | Rough | Delicate | Rough + Lucky Librarian | Delicate + Lucky Librarian |
|------------------------|--------|--------------------------------------------------------------------------|-------|----------|-------------------------|----------------------------|
| Running Club           | common | Walk 10% faster (20%)                                                    | 4.90% | 4.33%    | 4.85%                   | 3.71%                      |
| Swimming Lessons       | common | Swim 33% faster (66%)                                                    | 4.90% | 4.33%    | 4.85%                   | 3.71%                      |
| Soft Landings          | common | 25% less fall damage (50%)                                               | 4.90% | 4.33%    | 4.85%                   | 3.71%                      |
| Holding Your Breath    | common | Air lasts about twice as long underwater (3x)                            | 4.90% | 4.33%    | 4.85%                   | 3.71%                      |
| The Angler's Almanac   | common | +1 Luck: better fishing and loot (+2)                                    | 4.90% | 4.33%    | 4.85%                   | 3.71%                      |
| Butchery Basics        | common | 25% chance of extra meat from animals you kill (50%)                     | 4.90% | 4.33%    | 4.85%                   | 3.71%                      |
| Lumberjack's Log       | common | Chop logs 25% faster (50%)                                               | 4.90% | 4.33%    | 4.85%                   | 3.71%                      |
| Archery Drills         | common | Your arrows hit 15% harder (30%)                                         | 4.90% | 4.33%    | 4.85%                   | 3.71%                      |
| Horse Whispering       | common | Horses you ride run 15% faster (30%)                                     | 4.90% | 4.33%    | 4.85%                   | 3.71%                      |
| Quiet Steps            | common | Mobs notice you from 20% closer (40%)                                    | 4.90% | 4.33%    | 4.85%                   | 3.71%                      |
| Fisherman's Patience   | common | Fish bite faster, like Lure I (Lure II)                                  | 4.90% | 4.33%    | 4.85%                   | 3.71%                      |
| Stonemason's Guide     | common | Stone, deepslate and other rock break 25% faster (50%)                   | 4.90% | 4.33%    | 4.85%                   | 3.71%                      |
| Trail Rations          | common | Sprinting makes you 30% less hungry (60%)                                | 4.90% | 4.33%    | 4.85%                   | 3.71%                      |
| Beekeeper's Notes      | common | Bees never get angry at you (same)                                       | 4.90% | 4.33%    | 4.85%                   | 3.71%                      |
| Ice In The Pants       | common | You never get hot (same)                                                 | 4.90% | 4.33%    | 4.85%                   | 3.71%                      |
| Hot Pepper             | common | You never get cold (same)                                                | 4.90% | 4.33%    | 4.85%                   | 3.71%                      |
| Mining Monthly         | RARE   | Mine everything 15% faster (30%)                                         | 1.96% | 1.73%    | 1.94%                   | 1.49%                      |
| Water Rationing        | RARE   | Thirst drains 25% slower (50%)                                           | 1.96% | 1.73%    | 1.94%                   | 1.49%                      |
| First Aid Basics       | RARE   | Heal 25% faster on your own (50%)                                        | 1.96% | 1.73%    | 1.94%                   | 1.49%                      |
| Lucky Librarian        | RARE   | Librarians only: books you write are twice as likely to be traits (same) | 1.96% | 1.73%    | 1.94%                   | 1.49%                      |
| Merchant's Ledger      | RARE   | NPC shop prices 7.5% cheaper (15%)                                       | 1.96% | 1.73%    | 1.94%                   | 1.49%                      |
| The Brawler's Handbook | RARE   | +1 attack damage (+2)                                                    | 1.96% | 1.73%    | 1.94%                   | 1.49%                      |
| Reaching Further       | RARE   | Reach 1 block further when mining and building (2)                      | 1.96% | 1.73%    | 1.94%                   | 1.49%                      |
| Lucky Card             | RARE   | Card packs you open: Rare and better cards, and numbered Epics, 1.5x as often (same) | 1.96% | 1.73%    | 1.94%                   | 1.49%                      |

## Instant — 1 book (common, drawn with the lessons: same odds as a common lesson, 4.90% / 4.33% / 4.85% / 3.71%)
**A Fresh Start**: your body starts over. Diet back to the balanced head start, water full at the starting purity,
body heat 70% and dry (`WellnessEvents.freshStart`). Happens once, right away, when read; Rough and Delicate are the same.

## Traits (permanent) — 15 books (8 common, 7 rare)
Read it and it's yours until you die (dying forgets every trait, unless you know **Knowledge Never Lost**: then only it is forgotten). Each can be learned once (a book of a trait you already have
isn't used up). Trait books shimmer and have a gold name.

| Trait        | Tier   | Effect                                                     | Rough              | Delicate         | Rough + Lucky Librarian | Delicate + Lucky Librarian |
|--------------|--------|------------------------------------------------------------|--------------------|------------------|-------------------------|----------------------------|
| Iron Stomach | common | Raw food and Rotten Flesh never give you Hunger            | 0.09% (1 in 1,080) | 1.16% (1 in 86)  | 0.19% (1 in 540)        | 1.39% (1 in 72)            |
| Nimble       | common | Falls of up to 5 blocks don't hurt (normally 3)            | 0.09% (1 in 1,080) | 1.16% (1 in 86)  | 0.19% (1 in 540)        | 1.39% (1 in 72)            |
| Night Owl    | common | Phantoms leave you alone                                   | 0.09% (1 in 1,080) | 1.16% (1 in 86)  | 0.19% (1 in 540)        | 1.39% (1 in 72)            |
| Bookworm     | common | Lessons you read last 50% longer                           | 0.09% (1 in 1,080) | 1.16% (1 in 86)  | 0.19% (1 in 540)        | 1.39% (1 in 72)            |
| Steady Aim   | common | Bows and crossbows shoot dead straight (no spread)         | 0.09% (1 in 1,080) | 1.16% (1 in 86)  | 0.19% (1 in 540)        | 1.39% (1 in 72)            |
| Sure Footed  | common | Walk on Powder Snow without sinking, and 20% faster on ice | 0.09% (1 in 1,080) | 1.16% (1 in 86)  | 0.19% (1 in 540)        | 1.39% (1 in 72)            |
| Light Footed | common | Walk 5% faster                                             | 0.09% (1 in 1,080) | 1.16% (1 in 86)  | 0.19% (1 in 540)        | 1.39% (1 in 72)            |
| Deep Lungs   | common | Air lasts about 3 times as long underwater                 | 0.09% (1 in 1,080) | 1.16% (1 in 86)  | 0.19% (1 in 540)        | 1.39% (1 in 72)            |
| Born Miner   | RARE   | Mine everything 10% faster                                 | 0.04% (1 in 2,700) | 0.46% (1 in 216) | 0.07% (1 in 1,350)      | 0.56% (1 in 180)           |
| Lucky Star   | RARE   | +1 Luck: better fishing and loot                           | 0.04% (1 in 2,700) | 0.46% (1 in 216) | 0.07% (1 in 1,350)      | 0.56% (1 in 180)           |
| Fast Learner | RARE   | 25% more XP from XP orbs                                   | 0.04% (1 in 2,700) | 0.46% (1 in 216) | 0.07% (1 in 1,350)      | 0.56% (1 in 180)           |
| Camel        | RARE   | Thirst drains 25% slower, for good                         | 0.04% (1 in 2,700) | 0.46% (1 in 216) | 0.07% (1 in 1,350)      | 0.56% (1 in 180)           |
| Used To Hell | RARE   | Your body never goes above 70°: the heat can't touch you   | 0.04% (1 in 2,700) | 0.46% (1 in 216) | 0.07% (1 in 1,350)      | 0.56% (1 in 180)           |
| Winter Survival | RARE | The cold can't touch you: rain, snow and icy water never chill you | 0.04% (1 in 2,700) | 0.46% (1 in 216) | 0.07% (1 in 1,350)      | 0.56% (1 in 180)           |
| Knowledge Never Lost | RARE | When you die, only this trait is lost: you keep all your others. Also sold by the Traveling Merchant (75 gold) | 0.04% (1 in 2,700) | 0.46% (1 in 216) | 0.07% (1 in 1,350)      | 0.56% (1 in 180)           |

## Blood Moon Books — 5 books (added 2026-11-19)
For the Blood Moon and its three bosses (`Events.md`). Read one and it lasts **one night** (11,000 ticks, about 9
minutes: read it at dusk and it lasts till dawn), **the same from a Rough or a Delicate Book** (no level II), not made
longer by Bookworm or Quick Study. Gone on death. A crimson spine on the cover, "Blood Moon Book: lasts one night" on the
tooltip and "Blood Moon" in red while reading. The effects are in `librarian/SkillEffects.onBloodMoonDamage` (arrows count
for whoever shot them).

| Book            | Effect                                              | Rough              | Delicate         | Rough + Lucky Librarian | Delicate + Lucky Librarian |
|-----------------|-----------------------------------------------------|--------------------|------------------|-------------------------|----------------------------|
| Revenant's Bane | Hit the Crimson Revenant 75% harder                 | 0.30% (1 in 337)   | 2.80% (1 in 36)  | 0.59% (1 in 170)        | 4.80% (1 in 21)            |
| Witch's Bane    | Hit the Sanguine Witch 75% harder                   | 0.30% (1 in 337)   | 2.80% (1 in 36)  | 0.59% (1 in 170)        | 4.80% (1 in 21)            |
| Wolfsbane       | Hit Gorefang 75% harder                             | 0.30% (1 in 337)   | 2.80% (1 in 36)  | 0.59% (1 in 170)        | 4.80% (1 in 21)            |
| Blood Fury      | Hit monsters 15% harder while a Blood Moon is up    | 0.30% (1 in 337)   | 2.80% (1 in 36)  | 0.59% (1 in 170)        | 4.80% (1 in 21)            |
| Blood Ward      | Take 10% less damage while a Blood Moon is up (a 5-heart hit takes 4.5) | 0.30% (1 in 337) | 2.80% (1 in 36) | 0.59% (1 in 170) | 4.80% (1 in 21) |

How they're picked: traits are rolled first (so their odds are exactly as before); a book that isn't a trait is then a
Blood Moon Book **1.5%** of the time from a Rough Book, **16%** from a Delicate Book (times the same multiplier as traits:
Knowledge Piece quality, Lucky Librarian), which comes to **1.49% / 14%** of all books (2.94% / 24% with Lucky
Librarian), a little less rare than traits; then one of the five, all alike. The lesson percentages above were worked out
before these were added: each lesson is now that much less likely (x0.985 Rough, x0.84 Delicate, x0.97 / x0.68 with
Lucky Librarian).

## In short
|                               | Rough            | Delicate        | Rough + Lucky Librarian | Delicate + Lucky Librarian |
|-------------------------------|------------------|-----------------|-------------------------|----------------------------|
| Any lesson                    | 97.5%            | 73.5%           | 95.1%                   | 51%                        |
| Any Blood Moon Book           | 1.49% (1 in 67)  | 14% (1 in 7)    | 2.94% (1 in 34)         | 24% (1 in 4)               |
| Any trait                     | 1% (1 in 100)    | 12.5% (1 in 8)  | 2% (1 in 50)            | 15% (the cap)              |
| Any rare trait                | 0.23% (1 in 433) | 2.88% (1 in 35) | 0.46% (1 in 217)        | 5.77% (1 in 17)            |

A Delicate Book is a little *less* likely to give any one lesson, because more of its chance goes to traits. Diamonds
buy trait chances, and stronger, longer lessons.

## Not picked
Iron Constitution (+1 heart, trait), Night Shift (lesson), Thick Skin and Green Thumb (traits).
