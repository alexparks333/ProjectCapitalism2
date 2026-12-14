package com.alexh.capitalism.cards;

import com.alexh.capitalism.network.CardGamePacket;

import java.util.ArrayList;
import java.util.List;

import static com.alexh.capitalism.network.CardGamePacket.*;

// What every card DOES in the card game (CardGame; Friendsville.md > The Card Game): its keywords, what it aims at,
// and its hooks. A new card's ability goes here (and its words in TradingCard). The game calls:
//   played       a card was played: a unit (it's on the board at `index`), an item (in spot `index`), or a spell (at
//                its target: `targetSide`, `targetIndex`, -1 a player)
//   unitPlayed   any unit of yours was played (your items' auras, like the Crafting Table)
//   died         a unit was knocked out (it's gone from the board; it stood at `index`)
//   unitTurnStart, itemTurnStart   the start of its owner's turn; itemTurnEnd   the end of it
//   itemBroke    an item's turns ran out (or something destroyed it)
//   extraSlots   unit spots an item adds while it stands
// The tools they use are CardGame's: hurt, heal, buff, draw, destroyItem, randomEnemy, event, say.
public final class CardAbilities {

    private CardAbilities() {
    }

    // what a spell (or one day a unit's "when played") needs dropping on
    public enum Target {
        // anywhere on the table
        NONE,
        FRIENDLY_UNIT,
        ENEMY_UNIT,
        ANY_UNIT,
        // a unit or a player
        ANY,
        // an enemy unit or the enemy player
        ENEMY
    }

    public static Target target(TradingCard card) {
        return switch (card) {
            case SPLASH_POTION_OF_HARMING -> Target.ANY_UNIT;
            case LIGHTNING_STRIKE -> Target.ENEMY;
            case BREEDING -> Target.FRIENDLY_UNIT;
            case HEROBRINE, LEVITATION, DRAGONS_BREATH, EXILE, ENDER_SNATCH, TRAPPED_CHEST, FIREBALL, NETHER_SILENCE, MACE_SLAM -> Target.ENEMY_UNIT;
            case FALLING_DRIPSTONE -> Target.ANY_UNIT;
            case POTION_OF_LEAPING, CHORUS_FRUIT, ELYTRA, RAW_IRON, EFFICIENCY_PICKAXE -> Target.FRIENDLY_UNIT;
            case POTION_OF_STRENGTH, POTION_OF_SWIFTNESS, ENCHANTED_GOLDEN_APPLE, NETHERITE_SWORD -> Target.FRIENDLY_UNIT;
            default -> Target.NONE;
        };
    }

    // ── keywords ──

    // must be attacked first
    // Home Sweet Home's attack for each Passive unit of yours while it stands (Unit.homed)
    public static final int HOME_ATK = 4;

    public static boolean guard(TradingCard card) {
        return card != null && card == TradingCard.ZOMBIE || card == TradingCard.SHEEP || card == TradingCard.IRON_GOLEM || card == TradingCard.ELDER_GUARDIAN
            || card == TradingCard.BRAWLER || card == TradingCard.ARMADILLO || card == TradingCard.POLAR_BEAR || card == TradingCard.CREAKING
            || card == TradingCard.GUARDIAN || card == TradingCard.SHULKER || card == TradingCard.SHULKER_SENTRY || card == TradingCard.LLAMA_CARAVAN
            || card == TradingCard.UNBROKEN_OAK;
    }

    // the most attack a unit can have for this spell to take it (Falling Dripstone, Mace Slam); any if none
    public static int maxAttack(TradingCard card) {
        return card == TradingCard.FALLING_DRIPSTONE ? 3 : card == TradingCard.MACE_SLAM ? 5 : Integer.MAX_VALUE;
    }

    // a spell can't be cast on it (random hits and every-unit spells still reach it)
    public static boolean spellProof(TradingCard card) {
        return card == TradingCard.UNBROKEN_OAK;
    }

    // only Ranged units can attack it (and they deal it double damage)
    public static boolean flying(TradingCard card) {
        return card == TradingCard.GHAST_MOTHER;
    }

    // takes no damage back when it attacks
    public static boolean ranged(TradingCard card) {
        return card != null && card == TradingCard.SKELETON || card == TradingCard.STRAY || card == TradingCard.PILLAGER || card == TradingCard.BLAZE
            || card == TradingCard.SPIDER_JOCKEY || card == TradingCard.SNOW_GOLEM || card == TradingCard.BOGGED || card == TradingCard.ILLUSIONER
            || card == TradingCard.HAWKEYE_WITHER;
    }

    // extra damage past the unit it attacks hits that unit's player (and Efficiency Pickaxe's Unit.trample)
    public static boolean trample(TradingCard card) {
        return card == TradingCard.RAVAGER || card == TradingCard.HOGLIN || card == TradingCard.ZOGLIN || card == TradingCard.ZOMBIE_HORSE || card == TradingCard.KILLER_BUNNY;
    }

    // not asleep the turn it's played
    public static boolean quick(TradingCard card) {
        return card == TradingCard.SPIDER || card == TradingCard.ENDERMAN || card == TradingCard.SPIDER_JOCKEY || card == TradingCard.CHICKEN_JOCKEY
            || card == TradingCard.VEX || card == TradingCard.ENDER_DRAGON || card == TradingCard.SILVERFISH || card == TradingCard.BREEZE
            || card == TradingCard.PHANTOM || card == TradingCard.SKELETON_HORSE || card == TradingCard.NIGHT_RUNNER || card == TradingCard.ALPHA_WOLF;
    }

    // +1 attack every time it's hurt and still standing
    public static boolean rage(TradingCard card) {
        return card != null && card == TradingCard.PIGLIN_BRUTE || card == TradingCard.ZOGLIN;
    }

    // what a card's keywords mean (the screen's hover help)
    public static List<String> keywords(TradingCard card) {
        List<String> out = new ArrayList<>();
        if (guard(card)) out.add("Guard: must be attacked before anything else.");
        if (ranged(card)) out.add("Ranged: takes no damage back when it attacks.");
        if (quick(card)) out.add("Quick: never asleep, attacks the turn it's played.");
        if (card.isPassive()) out.add("Passive: never attacks (unless Home Sweet Home stands).");
        switch (card) {
            case RAVAGER, HOGLIN, EFFICIENCY_PICKAXE, ZOMBIE_HORSE, KILLER_BUNNY -> out.add("Trample: damage past the hearts of a unit it attacks hits that unit's player.");
            case CAVE_SPIDER, BOGGED -> out.add("Poison: 1 damage at the start of each of its next 3 turns.");
            case AXOLOTL -> out.add("Play Dead: the first time it would die, it lives on 1 heart.");
            case CREAKING -> out.add("Spell-proof: spells can't hurt it.");
            case RAIL -> out.add("Quick: never asleep, attacks the turn it's played.");
            case PIGLIN_BRUTE -> out.add("Rage: +1 attack every time it's hurt and still standing.");
            case ZOGLIN -> {
                out.add("Rage: +1 attack every time it's hurt and still standing.");
                out.add("Trample: damage past the hearts of a unit it attacks hits that unit's player.");
            }
            case BRAWLER -> out.add("Payback: every bit of damage he takes hits the enemy hero too.");
            case WITHER_SKELETON, HAWKEYE_WITHER -> out.add("Wither: 1 damage at the start of each of its turns, for good.");
            case LINGERING_POISON -> out.add("Poison: 1 damage at the start of each of its turns, for 3 turns.");
            case STEVE -> out.add("Respawn: the first time he'd die, he gets back up with 1 heart.");
            case HEROBRINE -> out.add("Erase: it isn't killed or hurt, it's gone. No Death Knell, and no Respawn, Totem or Respawn Anchor saves it. Works on a Creaking too.");
            case EVOKER -> out.add("Vex: a 1/1 Quick unit. Summoned units appear beside it (if there's room).");
            case NETHERITE_SWORD -> out.add("Past Guards: it can attack anything, Guard or not.");
            case VAMPIRE_BAT -> out.add("Lifesteal: the damage it deals when it attacks heals your player.");
            case BED -> out.add("Asleep: a unit can't attack the turn it's played. The Bed makes even Quick enemies sleep.");
            case OLD_CREEPER -> out.add("Deadly: a unit it hits dies, and so does one that attacks it up close (Ranged ones are safe).");
            case GHAST_MOTHER -> out.add("Flying: only Ranged units can attack her, and they deal her double damage.");
            case HEROBRINES_SHADOW -> out.add("Copy: it becomes the last spell your opponent cast (aimed like that spell). None cast yet: it can't be played.");
            case WARDENS_HEARTBEAT -> out.add("Only playable if your opponent played 2 or more cards on their last turn. Spell-proof units are skipped.");
            case LOST_MINER -> out.add("Dig: you pick from the top 3 cards of your deck. Out of time: picked at random. A card that can't be played goes to your hand.");
            case ENDLESS_MINECART -> out.add("Lucky draw: 3 random units from every set, not your deck. Out of time: picked at random.");
            case FOX -> out.add("Sneaky: it can attack anything, Guard or not.");
            case SHEPHERD, FLETCHER, RAID_CAPTAIN -> out.add("Leader: the bonus is for good. Units that join later (played, summoned, taken) get it too while he's on your side.");
            case FARMER -> out.add("Harvest: one card for each Passive unit of yours that dies (not Small ones, not erased).");
            case BELL -> out.add("Fighters: your units that can attack (not Passive ones, unless Home Sweet Home stands).");
            case ILLUSIONER -> out.add("Small: a Small unit's own Death Knell doesn't happen.");
            case LIGHTNING_STRIKE -> out.add("Drop it on an enemy unit, or on the enemy player's name.");
            default -> {
            }
        }
        if (card.moveText.contains("Death Knell")) out.add("Death Knell: happens when it dies.");
        if (card.isItem()) out.add("Item: sits in an item spot for " + card.turns() + " of your turns, then breaks.");
        if (card.isSpell()) out.add("Spell: drag it onto " + switch (target(card)) {
            case NONE -> "the table";
            case FRIENDLY_UNIT -> "a unit of yours";
            case ENEMY_UNIT -> "an enemy unit";
            case ANY_UNIT -> "any unit";
            case ANY -> "a unit or a player";
            case ENEMY -> "an enemy unit or the enemy player";
        } + " to cast it.");
        int slots = extraSlots(card);
        if (slots > 0) out.add("+" + slots + " unit spot while it stands.");
        return out;
    }

    // ── hooks ──

    // Each effect first says where it comes from and how it looks (g.from: the screen flies it from there to what it
    // hits), then does it, then g.event / g.say shows it.
    static void played(CardGame g, int p, TradingCard card, int index, int targetSide, int targetIndex) {
        int e = 1 - p;
        String who = g.mine(p) ? "you" : g.name(p) + "";
        switch (card) {
            case FLINT_AND_STEEL -> {
                g.from(p, CardGamePacket.CAST, card, FX_FIRE);
                g.hurt(e, -1, 2);
                g.event("Flint and Steel! 2 damage to " + (g.mine(e) ? "you." : g.name(e) + "."), -1, -1);
            }
            case LIGHTNING_STRIKE -> {
                g.from(p, CardGamePacket.CAST, card, FX_BOOM);
                g.hurt(targetSide, targetIndex, 3);
                g.event("Lightning Strike! 3 damage to " + (targetIndex < 0 ? (g.mine(targetSide) ? "you." : g.name(targetSide) + ".") : g.side(targetSide).units.get(targetIndex).name() + "."), -1, -1);
            }
            case BREEDING -> {
                TradingCard kind = g.side(targetSide).units.get(targetIndex).card;
                g.from(p, CardGamePacket.CAST, card, FX_HEAL);
                int at = g.summon(p, kind, targetIndex + 1);
                if (at >= 0) {
                    g.at(p, at);
                    g.event("Breeding: a baby " + kind.title + " joins " + (g.mine(p) ? "your" : g.name(p) + "'s") + " side!", -1, -1);
                } else {
                    g.say("Breeding: ...but there's no room.");
                }
            }
            case SHEPHERD, FLETCHER, RAID_CAPTAIN -> {
                CardGame.Unit me = findUnit(g, p, card, index);
                int n = 0;
                for (int i = 0; i < g.side(p).units.size(); i++) {
                    CardGame.Unit u = g.side(p).units.get(i);
                    int[] lift = lift(card, u);
                    if (u == me || lift == null) continue;
                    g.buff(p, i, lift[0], lift[1]);
                    n++;
                }
                g.from(p, g.side(p).units.indexOf(me), card, FX_BUFF);
                String what = card == TradingCard.SHEPHERD ? "Passive units +2 hearts" : card == TradingCard.FLETCHER ? "Ranged units +1/+1" : "other units +1/+1";
                if (n > 0) g.event(card.title + ": " + (g.mine(p) ? "your " : g.name(p) + "'s ") + what + "!", -1, -1);
                else g.say(card.title + ": " + (g.mine(p) ? "your " : g.name(p) + "'s ") + what + ", from now on.");
            }
            case HAWKEYE_WITHER -> {
                int i = strongest(g, e);
                if (i >= 0) {
                    g.from(p, index, card, FX_CURSE);
                    CardGame.Unit hit = g.side(e).units.get(i);
                    String name = hit.name();
                    g.hurt(e, i, 3);
                    if (hit.hp > 0) hit.withered = true;
                    g.event("Wither Arrow! The Hawkeye Wither shoots " + name + " for 3" + (hit.hp > 0 ? ": it's Withered!" : "."), -1, -1);
                } else {
                    g.say("The Hawkeye Wither draws his bow... but there's nothing to shoot.");
                }
            }
            case ILLUSIONER -> {
                int made = 0;
                for (int k = 0; k < 2; k++) {
                    int at = g.summon(p, TradingCard.ILLUSIONER, Math.min(index + 1 + k, g.side(p).units.size()));
                    if (at < 0) break;
                    CardGame.Unit m = g.side(p).units.get(at);
                    m.small = true;
                    m.atk = 2 + m.bonus();
                    m.hp = 1 + m.ledHp;
                    m.maxHp = 1 + m.ledHp;
                    made++;
                }
                g.from(p, index, card, FX_CURSE);
                g.say(made == 2 ? "Mirror Image! Two Small Illusioners appear. Which one is real?" : made == 1 ? "Mirror Image! A Small Illusioner appears (no room for two)." : "Mirror Image! ...but there's no room.");
            }
            case FALLING_DRIPSTONE, MACE_SLAM -> {
                CardGame.Unit u = g.side(targetSide).units.get(targetIndex);
                g.from(p, CardGamePacket.CAST, card, card == TradingCard.MACE_SLAM ? FX_HIT : FX_ARROW);
                int before = u.hp;
                g.hurt(targetSide, targetIndex, Math.max(1, u.hp));
                g.event(u.hp < before ? (card == TradingCard.MACE_SLAM ? "Mace Slam! " : "Falling Dripstone! ") + u.name() + " is destroyed." : u.name() + " shrugs off the spell!", -1, -1);
            }
            case NETHER_SILENCE -> {
                g.from(p, CardGamePacket.CAST, card, FX_CURSE);
                String name = g.side(targetSide).units.get(targetIndex).name();
                g.silence(targetSide, targetIndex);
                g.event("Nether Silence: " + name + " goes quiet. Its abilities stop working.", -1, -1);
            }
            case PARCHED_COLOSSUS -> {
                CardGame.Side mine = g.side(p);
                int n = mine.hand.size();
                if (n > 0 && index >= 0 && index < mine.units.size()) {
                    CardGame.Unit u = mine.units.get(index);
                    u.atk = Math.max(0, u.atk - n);
                    u.hp -= n;
                    u.maxHp = Math.max(1, u.maxHp - n);
                    g.mark(p, index, -n);
                    g.event("Sandstorm: " + n + (n == 1 ? " card" : " cards") + " in hand, the Parched Colossus shrinks by -" + n + "/-" + n + ".", -1, -1);
                }
            }
            case PLAGUE_VILLAGER -> {
                g.from(p, index, card, FX_CURSE);
                int killed = 0;
                for (int side = 0; side < 2; side++) {
                    List<CardGame.Unit> us = g.side(side).units;
                    for (int i = 0; i < us.size(); i++) {
                        CardGame.Unit u = us.get(i);
                        if (u.hp > 0 && u.atk <= 2) {
                            g.hurt(side, i, Math.max(1, u.hp));
                            killed++;
                        }
                    }
                }
                g.event("Outbreak! The plague takes " + killed + (killed == 1 ? " unit" : " units") + " with 2 attack or less.", -1, -1);
            }
            case ALPHA_WOLF -> {
                CardGame.Side mine = g.side(p);
                int n = 0;
                for (int i = 0; i < mine.units.size(); i++) {
                    if (i == index) continue;
                    g.buff(p, i, 1, 0);
                    n++;
                }
                g.from(p, index, card, FX_BUFF);
                if (n > 0) g.event("Pack Howl! " + n + (n == 1 ? " unit gets" : " units get") + " +1 attack.", -1, -1);
            }
            case ALEX -> {
                g.from(p, index, card, FX_DRAW);
                g.draw(p, 2);
                g.event("Alex came prepared: " + (g.mine(p) ? "you draw" : g.name(p) + " draws") + " 2 cards.", -1, -1);
            }
            case FIREBALL -> {
                // 8 damage; what the unit didn't need burns on to its right, then (at the end of the row) its left
                g.from(p, CardGamePacket.CAST, card, FX_FIRE);
                CardGame.Side s = g.side(targetSide);
                List<Integer> order = new ArrayList<>();
                for (int i = targetIndex; i < s.units.size(); i++) order.add(i);
                for (int i = targetIndex - 1; i >= 0; i--) order.add(i);
                int left = 8, hit = 0;
                for (int i : order) {
                    if (left <= 0) break;
                    CardGame.Unit u = s.units.get(i);
                    if (u.hp <= 0) continue;
                    int dealt = Math.min(left, u.hp);
                    left -= dealt;
                    hit++;
                    g.hurt(targetSide, i, dealt);
                    // (the Creaking shrugs spells off: the fire stops there)
                    if (u.card == TradingCard.CREAKING) break;
                }
                g.event("Fireball! It burns through " + hit + (hit == 1 ? " unit." : " units."), -1, -1);
            }
            case TRAPPED_CHEST -> {
                // it eats the chosen enemy unit (gone from the table, no Death Knell) and takes its stats on top of its own
                CardGame.Side mine = g.side(p), theirs = g.side(1 - p);
                if (targetIndex >= 0 && targetIndex < theirs.units.size() && index >= 0 && index < mine.units.size()) {
                    CardGame.Unit food = theirs.units.remove(targetIndex);
                    CardGame.Unit chest = mine.units.get(index);
                    int atk = Math.max(0, food.atk), hp = Math.max(0, food.hp);
                    chest.atk += atk;
                    chest.hp += hp;
                    chest.maxHp += hp;
                    chest.swallowed = food.small ? null : food.card;
                    chest.swallowTurns = 0;
                    g.from(p, index, card, FX_BUFF);
                    g.event("Gulp! The Trapped Chest eats " + food.name() + ": +" + atk + "/+" + hp + "!", -1, -1);
                }
            }
            case LOST_MINER -> g.minerDig(p, index);
            case VOLCANO -> {
                g.from(p, -10 - index, card, FX_BOOM);
                g.say("The Volcano rumbles... it spits lava at the end of each of " + (g.mine(p) ? "your" : g.name(p) + "'s") + " turns, and blows its top at the start of the third!");
            }
            case ENDLESS_MINECART -> {
                g.from(p, -10 - index, card, FX_DRAW);
                g.say("The Endless Minecart rattles in: 3 random units at the start of each of " + (g.mine(p) ? "your" : g.name(p) + "'s") + " turns, pick one.");
            }
            case WARDENS_HEARTBEAT -> {
                int i = g.heartbeatTarget(p);
                g.from(p, CardGamePacket.CAST, card, FX_CURSE);
                if (i >= 0) {
                    CardGame.Unit u = g.side(e).units.get(i);
                    int before = u.hp;
                    g.hurt(e, i, Math.max(1, u.hp));
                    g.event(u.hp < before ? "Warden's Heartbeat: too much noise! The Warden takes " + u.name() + "." : u.name() + " shrugs off the spell!", -1, -1);
                } else {
                    g.say("Warden's Heartbeat: nothing for the Warden to take.");
                }
            }
            case GUARDIANS_TROVE -> {
                // every Nether left goes into it: +1/+1 each
                CardGame.Side mine = g.side(p);
                int n = mine.nether;
                if (n > 0 && index >= 0 && index < mine.units.size()) {
                    CardGame.Unit u = mine.units.get(index);
                    mine.nether = 0;
                    u.atk += n;
                    u.hp += n;
                    u.maxHp += n;
                    g.from(p, index, card, FX_BUFF);
                    g.event("Hoard! The Guardian's Trove soaks up " + n + " Nether: +" + n + "/+" + n + "!", -1, -1);
                }
            }
            case BREEZE -> {
                g.from(p, index, card, FX_SWIFT);
                String gone = bounce(g, e);
                if (gone != null) g.event("Wind Charge! " + gone + " is blown back into its owner's hand.", -1, -1);
            }
            // End Stone
            case ENDERMITE -> {
                int i = randomUnit(g, e);
                if (i >= 0) {
                    g.from(p, index, card, FX_CURSE);
                    g.weaken(e, i, 1);
                    g.event("The Endermite nibbles: " + g.side(e).units.get(i).name() + " loses 1 attack.", -1, -1);
                }
            }
            case SCRAPPER -> {
                CardGame.Side s = g.side(p);
                int spot = g.randomItem(p);
                if (spot >= 0) {
                    String scrap = s.items[spot].card.title;
                    g.destroyItem(p, spot);
                    int at = s.units.indexOf(findUnit(g, p, card, index));
                    if (at >= 0) {
                        g.from(p, at, card, FX_BUFF);
                        g.buff(p, at, 2, 2);
                    }
                    g.event("The Scrapper scraps " + scrap + ": +2 attack and +2 hearts!", -1, -1);
                }
            }
            case POTION_OF_LEAPING -> {
                CardGame.Unit u = g.side(targetSide).units.get(targetIndex);
                g.from(p, CardGamePacket.CAST, card, FX_SWIFT);
                if (u.asleep) {
                    u.asleep = false;
                    u.ready = true;
                }
                g.event(u.name() + " leaps up, ready to attack!", -1, -1);
            }
            case CHORUS_FRUIT -> {
                CardGame.Side s = g.side(p);
                CardGame.Unit u = s.units.remove(targetIndex);
                g.from(p, CardGamePacket.CAST, card, FX_VOID);
                if (!u.small && !u.card.isToken() && s.hand.size() < CardGame.HAND_MAX) {
                    s.hand.add(u.card);
                    g.say(u.name() + " teleports back into " + (g.mine(p) ? "your" : g.name(p) + "'s") + " hand.");
                } else {
                    g.say(u.name() + " teleports away... " + (u.small || u.card.isToken() ? "and is gone." : "but " + (g.mine(p) ? "your" : g.name(p) + "'s") + " hand is full: it's lost!"));
                }
            }
            case ENDER_PEARL -> {
                g.from(p, CardGamePacket.CAST, card, FX_DRAW);
                g.draw(p, 2);
                g.hurt(p, -1, 2);
                g.event("Ender Pearl: " + who + " draw" + (g.mine(p) ? "" : "s") + " 2 cards and take" + (g.mine(p) ? "" : "s") + " 2 damage.", -1, -1);
            }
            case EYE_OF_ENDER -> {
                g.from(p, CardGamePacket.CAST, card, FX_DRAW);
                g.draw(p, 1);
                boolean more = g.side(p).hand.size() < g.side(e).hand.size();
                if (more) g.draw(p, 1);
                g.say("Eye of Ender: " + who + " draw" + (g.mine(p) ? "" : "s") + (more ? " 2 cards." : " a card."));
            }
            case SPLASH_REGENERATION -> {
                g.from(p, CardGamePacket.CAST, card, FX_HEAL);
                for (int i = 0; i < g.side(p).units.size(); i++) g.heal(p, i, 3);
                g.event("Regeneration: " + (g.mine(p) ? "your" : g.name(p) + "'s") + " units heal 3 hearts.", -1, -1);
            }
            case GOLDEN_CARROT_FEAST -> {
                g.from(p, CardGamePacket.CAST, card, FX_HEAL);
                g.heal(p, -1, 12);
                g.event("A Golden Carrot Feast: +12 hearts!", -1, -1);
            }
            // Infest: a random enemy item loses a turn (at none it runs out, as if its time were up)
            case SILVERFISH -> {
                int spot = g.randomItem(e);
                if (spot >= 0) {
                    CardGame.Item item = g.side(e).items[spot];
                    g.from(p, index, card, FX_NONE);
                    item.turns--;
                    if (item.turns <= 0) {
                        g.side(e).items[spot] = null;
                        g.mark(e, -10 - spot, 0);
                        g.event("The Silverfish chews through " + item.card.title + ": it's done!", -1, -1);
                        itemBroke(g, e, spot, item.card, false);
                    } else {
                        g.mark(e, -10 - spot, 0);
                        g.event("The Silverfish chews on " + item.card.title + ": 1 turn off it.", -1, -1);
                    }
                }
            }
            case PILLAGER_SCOUT -> {
                int spot = g.randomItem(e);
                if (spot >= 0) {
                    String gone = g.side(e).items[spot].card.title;
                    g.from(p, index, card, FX_ARROW);
                    g.destroyItem(e, spot);
                    g.event("The Pillager Scout sabotages " + gone + "!", -1, -1);
                }
            }
            case COPYCAT -> {
                int i = randomUnit(g, e);
                int at = g.side(p).units.indexOf(findUnit(g, p, card, index));
                if (i >= 0 && at >= 0) {
                    CardGame.Unit them = g.side(e).units.get(i), me = g.side(p).units.get(at);
                    // their attack (less their side's bonuses), plus ours
                    me.atk = Math.max(0, them.atk - them.bonus()) + me.bonus();
                    me.hp = Math.max(1, them.hp);
                    me.maxHp = me.hp;
                    g.from(p, at, card, FX_VOID);
                    g.event("The Copycat becomes " + them.name() + ": " + me.atk + "/" + me.hp + "!", -1, -1);
                }
            }
            case TSUNAMI -> {
                g.from(p, CardGamePacket.CAST, card, FX_FLOOD);
                for (int side = 0; side < 2; side++) for (int i = 0; i < g.side(side).units.size(); i++) g.hurt(side, i, 3);
                g.event("TSUNAMI! 3 damage to every unit.", -1, -1);
            }
            case MILK_BUCKET -> {
                g.from(p, CardGamePacket.CAST, card, FX_HEAL);
                for (int i = 0; i < g.side(p).units.size(); i++) {
                    CardGame.Unit u = g.side(p).units.get(i);
                    u.poison = 0;
                    u.withered = false;
                    // (thawed on its own turn: it can attack after all, unless it's asleep)
                    if (u.frozen && g.turnOf(p) && !u.asleep) u.ready = true;
                    u.frozen = false;
                    u.stayFrozen = false;
                    g.heal(p, i, 2);
                }
                g.event("Milk Bucket: " + (g.mine(p) ? "your" : g.name(p) + "'s") + " units are cleansed and heal 2 hearts.", -1, -1);
            }
            case LEVITATION -> {
                CardGame.Unit u = g.side(targetSide).units.get(targetIndex);
                g.from(p, CardGamePacket.CAST, card, FX_FROST);
                boolean froze = g.freeze(targetSide, targetIndex);
                g.draw(p, 1);
                g.event(u.name() + (froze ? " floats away, Frozen! " : " shrugs off the cold. ") + (g.mine(p) ? "You draw" : g.name(p) + " draws") + " a card.", -1, -1);
            }
            case ELYTRA -> {
                CardGame.Unit u = g.side(targetSide).units.get(targetIndex);
                g.from(p, CardGamePacket.CAST, card, FX_SWIFT);
                g.buff(targetSide, targetIndex, 2, 0);
                if (u.asleep) {
                    u.asleep = false;
                    u.ready = true;
                }
                g.event(u.name() + " takes flight: +2 attack, and it can attack now!", -1, -1);
            }
            case PIGLIN_THIEF -> {
                g.hurt(p, -1, 2);
                List<Integer> cheap = new ArrayList<>();
                for (int s = 0; s < CardGame.ITEM_SLOTS; s++) {
                    CardGame.Item it = g.side(e).items[s];
                    if (it != null && it.card.cost <= 3) cheap.add(s);
                }
                int free = -1;
                for (int s = 0; s < CardGame.ITEM_SLOTS && free < 0; s++) if (g.side(p).items[s] == null) free = s;
                if (cheap.isEmpty()) {
                    g.event("The Piglin Thief finds nothing worth stealing.", -1, -1);
                } else if (free < 0) {
                    g.event("The Piglin Thief has nowhere to put it: no free item spot!", -1, -1);
                } else {
                    int from = cheap.get(g.random().nextInt(cheap.size()));
                    CardGame.Item it = g.side(e).items[from];
                    // it leaves their side (its lasting effects go with it), then lands on ours with its turns left
                    g.side(e).items[from] = null;
                    g.mark(e, -10 - from, 0);
                    itemBroke(g, e, from, it.card, true);
                    g.side(p).items[free] = it;
                    g.mark(p, -10 - free, 0);
                    g.from(p, index, card, FX_RAID);
                    g.event("The Piglin Thief steals " + it.card.title + "!", -1, -1);
                    // (what it does while it stands comes over with it; a Chest's one card doesn't come again)
                    if (it.card != TradingCard.CHEST) played(g, p, it.card, free, -1, -1);
                }
            }
            case WANDERING_TRADER -> {
                List<TradingCard> mine = g.side(p).hand, theirs = g.side(e).hand;
                if (!mine.isEmpty() && !theirs.isEmpty()) {
                    int a = g.random().nextInt(mine.size()), b = g.random().nextInt(theirs.size());
                    TradingCard give = mine.get(a), get = theirs.get(b);
                    mine.set(a, get);
                    theirs.set(b, give);
                    g.from(p, index, card, FX_DRAW);
                    g.say("The Wandering Trader swaps a card from each hand. Fair trade!");
                }
            }
            case MAD_BREWER -> {
                List<TradingCard> deck = g.side(p).deck;
                List<Integer> spells = new ArrayList<>();
                for (int i = 0; i < deck.size(); i++) if (deck.get(i).isSpell()) spells.add(i);
                if (!spells.isEmpty() && g.side(p).hand.size() < CardGame.HAND_MAX) {
                    TradingCard c = deck.remove((int) spells.get(g.random().nextInt(spells.size())));
                    g.side(p).hand.add(c);
                    g.from(p, index, card, FX_POTION);
                    g.say("The Mad Brewer brews up a spell: it goes into " + (g.mine(p) ? "your" : g.name(p) + "'s") + " hand.");
                }
            }
            case VOID -> {
                g.from(p, CardGamePacket.CAST, card, FX_VOID);
                for (int side = 0; side < 2; side++) {
                    for (int i = 0; i < g.side(side).units.size(); i++) {
                        CardGame.Unit u = g.side(side).units.get(i);
                        if (u.atk <= 3) g.hurt(side, i, Math.max(1, u.hp));
                    }
                }
                g.event("THE VOID: every unit with 3 or less attack falls in!", -1, -1);
            }
            case DRAGONS_BREATH -> {
                g.from(p, CardGamePacket.CAST, card, FX_BREATH);
                g.hurt(targetSide, targetIndex, 4);
                if (targetIndex > 0) g.hurt(targetSide, targetIndex - 1, 2);
                g.hurt(targetSide, targetIndex + 1, 2);
                g.event("Dragon's Breath: 4 damage, and 2 to the units beside it!", -1, -1);
            }
            case ENDERMITE_SWARM -> {
                g.from(p, CardGamePacket.CAST, card, FX_VOID);
                int came = 0;
                for (int k = 0; k < 3; k++) {
                    int at = g.summon(p, TradingCard.ENDERMITE, g.side(p).units.size());
                    if (at < 0) break;
                    CardGame.Unit m = g.side(p).units.get(at);
                    m.atk = 1 + m.bonus();
                    m.hp = 1 + m.ledHp;
                    m.maxHp = 1 + m.ledHp;
                    if (!g.has(e, TradingCard.BED)) {
                        m.ready = true;
                        m.asleep = false;
                    }
                    g.from(p, at, TradingCard.ENDERMITE, FX_NONE);
                    came++;
                }
                g.say(came > 0 ? came + " Endermites swarm out!" : "No room for the Endermites.");
            }
            case ENDER_CHEST_HEIST -> {
                g.from(p, CardGamePacket.CAST, card, FX_RAID);
                g.hurt(p, -1, 3);
                g.draw(p, 1);
                List<TradingCard> theirs = g.side(e).deck;
                String stole = "";
                if (!theirs.isEmpty() && g.side(p).hand.size() < CardGame.HAND_MAX) {
                    g.side(p).hand.add(theirs.removeLast());
                    stole = " and one from " + (g.mine(e) ? "your" : g.name(e) + "'s") + " deck";
                }
                g.event("Ender Chest Heist: " + (g.mine(p) ? "you take" : g.name(p) + " takes") + " 3 damage, draw" + (g.mine(p) ? "" : "s") + " a card" + stole + "!", -1, -1);
            }
            case END_CITY_LOOTER -> {
                List<TradingCard> deck = g.side(p).deck;
                List<Integer> items = new ArrayList<>();
                for (int i = 0; i < deck.size(); i++) if (deck.get(i).isItem()) items.add(i);
                if (!items.isEmpty() && g.side(p).hand.size() < CardGame.HAND_MAX) {
                    TradingCard c = deck.remove((int) items.get(g.random().nextInt(items.size())));
                    g.side(p).hand.add(c);
                    g.from(p, index, card, FX_RAID);
                    g.say("The End City Looter finds an item: it goes into " + (g.mine(p) ? "your" : g.name(p) + "'s") + " hand.");
                }
            }
            case GRAVITY_FLIP -> {
                g.from(p, CardGamePacket.CAST, card, FX_VOID);
                for (int side = 0; side < 2; side++) {
                    for (int i = 0; i < g.side(side).units.size(); i++) {
                        CardGame.Unit u = g.side(side).units.get(i);
                        // (its own attack swaps; what its side's items give it stays on top, and comes off right later)
                        int base = u.atk - u.bonus();
                        u.atk = Math.max(0, u.hp) + u.bonus();
                        u.hp = Math.max(1, base);
                        u.maxHp = u.hp;
                        g.mark(side, i, 0);
                        if (base <= 0) g.hurt(side, i, 1);
                    }
                }
                g.event("GRAVITY FLIP! Every unit swaps its attack and hearts.", -1, -1);
            }
            case EXILE -> {
                CardGame.Unit u = g.side(targetSide).units.get(targetIndex);
                g.from(p, CardGamePacket.CAST, card, FX_VOID);
                int before = u.hp;
                g.hurt(targetSide, targetIndex, Math.max(1, u.hp));
                // (a spell-proof unit shrugs it off: then nobody draws)
                if (u.hp < before) {
                    g.draw(targetSide, 1);
                    g.event(u.name() + " is exiled to the End. " + (g.mine(targetSide) ? "You draw" : g.name(targetSide) + " draws") + " a card.", -1, -1);
                } else {
                    g.event(u.name() + " can't be exiled by a spell!", -1, -1);
                }
            }
            case ECHO_SHARD -> {
                List<TradingCard> theirs = g.side(e).hand;
                g.from(p, CardGamePacket.CAST, card, FX_DRAW);
                if (!theirs.isEmpty() && g.side(p).hand.size() < CardGame.HAND_MAX) {
                    TradingCard c = theirs.get(g.random().nextInt(theirs.size()));
                    g.side(p).hand.add(c);
                    g.say("Echo Shard: " + (g.mine(p) ? "you copy" : g.name(p) + " copies") + " a card from " + (g.mine(e) ? "your" : g.name(e) + "'s") + " hand" + (g.mine(p) ? ": " + c.title + "." : "."));
                } else {
                    g.say("Echo Shard: nothing to echo.");
                }
            }
            case ENDER_SNATCH -> {
                CardGame.Side mine = g.side(p);
                CardGame.Unit u = g.side(targetSide).units.remove(targetIndex);
                g.from(p, CardGamePacket.CAST, card, FX_VOID);
                // bonuses from the other side's items stay there; ours it gets
                changeSides(g, p, u);
                u.extraAttacks = 0;
                u.stayFrozen = false;
                u.ready = false;
                u.asleep = true;
                mine.units.add(u);
                g.mark(p, mine.units.size() - 1, 0);
                g.event("Ender Snatch: " + u.name() + " is taken to " + (g.mine(p) ? "your" : g.name(p) + "'s") + " side!", -1, -1);
            }
            case LLAMA_CARAVAN -> {
                int made = 0;
                for (int k = 0; k < 2; k++) {
                    int at = g.summon(p, TradingCard.LLAMA_CARAVAN, g.side(p).units.size());
                    if (at < 0) break;
                    CardGame.Unit l = g.side(p).units.get(at);
                    l.small = true;
                    l.atk = 1 + l.bonus();
                    l.hp = 2 + l.ledHp;
                    l.maxHp = 2 + l.ledHp;
                    g.from(p, at, card, FX_NONE);
                    made++;
                }
                if (made > 0) g.say(made == 2 ? "Two Small Llama Caravans join the caravan!" : "A Small Llama Caravan joins the caravan!");
            }
            case SKELETON_TRAP -> {
                g.from(p, CardGamePacket.CAST, card, FX_FIRE);
                g.hurt(e, -1, 3);
                TradingCard[] riders = {TradingCard.SKELETON_HORSE, TradingCard.SKELETON, TradingCard.SKELETON_HORSE, TradingCard.SKELETON};
                int came = 0;
                for (TradingCard r : riders) {
                    int at = g.summon(p, r, g.side(p).units.size());
                    if (at < 0) break;
                    CardGame.Unit u = g.side(p).units.get(at);
                    if (!g.has(e, TradingCard.BED)) {
                        u.ready = true;
                        u.asleep = false;
                    }
                    g.from(p, at, r, FX_NONE);
                    came++;
                }
                g.event("Lightning! 3 damage to " + (g.mine(e) ? "you" : g.name(e) + "") + (came > 0 ? ", and " + came + " skeleton riders appear!" : "."), -1, -1);
            }
            case NIGHT_RUNNER -> {
                // two Quick Creepers chase it in (asleep after all if the enemy has a Bed, like Skeleton Trap's riders)
                int came = 0;
                for (int k = 0; k < 2; k++) {
                    int at = g.summon(p, TradingCard.CREEPER, g.side(p).units.size());
                    if (at < 0) break;
                    CardGame.Unit u = g.side(p).units.get(at);
                    if (!g.has(e, TradingCard.BED)) {
                        u.ready = true;
                        u.asleep = false;
                    }
                    g.from(p, at, TradingCard.CREEPER, FX_NONE);
                    came++;
                }
                if (came > 0) g.say(came == 2 ? "Two Creepers chase the Night Runner onto the table, ready to go!" : "A Creeper chases the Night Runner onto the table, ready to go!");
            }
            // Miner Glory
            case BAT -> {
                g.from(p, index, card, FX_DRAW);
                g.draw(p, 1);
                g.say("The Bat flutters off: " + who + " draw" + (g.mine(p) ? "" : "s") + " a card.");
            }
            case GOAT -> {
                int i = randomUnit(g, e);
                if (i >= 0) {
                    g.from(p, index, card, FX_HIT);
                    String hit = g.side(e).units.get(i).name();
                    g.hurt(e, i, 2);
                    g.event("The Goat rams " + hit + ": 2 damage!", -1, -1);
                }
            }
            case WARDEN -> {
                int i = strongest(g, e);
                if (i >= 0) {
                    g.from(p, index, card, FX_BOOM);
                    String hit = g.side(e).units.get(i).name();
                    g.hurt(e, i, 5);
                    g.event("Sonic Boom! The Warden hits " + hit + " for 5.", -1, -1);
                }
            }
            case STRIP_MINE -> {
                g.from(p, CardGamePacket.CAST, card, FX_DRAW);
                g.draw(p, 2);
                g.say("Strip Mine: " + who + " draw" + (g.mine(p) ? "" : "s") + " 2 cards.");
            }
            case LUCKY_FIND -> {
                g.from(p, CardGamePacket.CAST, card, FX_DRAW);
                g.draw(p, 3);
                g.say("Lucky Find: " + who + " draw" + (g.mine(p) ? "" : "s") + " 3 cards.");
            }
            case DIAMONDS -> {
                g.from(p, CardGamePacket.CAST, card, FX_HEAL);
                g.draw(p, 3);
                g.heal(p, -1, 3);
                g.event("Diamonds! " + (g.mine(p) ? "You draw" : g.name(p) + " draws") + " 3 cards and heal" + (g.mine(p) ? "" : "s") + " 3 hearts.", -1, -1);
            }
            case COAL -> {
                g.from(p, CardGamePacket.CAST, card, FX_FIRE);
                g.side(p).nether += 2;
                g.say("Coal: +2 Nether this turn.");
            }
            case RAW_IRON -> {
                g.from(p, CardGamePacket.CAST, card, FX_BUFF);
                g.buff(targetSide, targetIndex, 1, 1);
                g.draw(p, 1);
                g.event("Raw Iron: +1 attack and +1 heart, and " + (g.mine(p) ? "you draw" : g.name(p) + " draws") + " a card.", -1, -1);
            }
            case EFFICIENCY_PICKAXE -> {
                g.from(p, CardGamePacket.CAST, card, FX_BUFF);
                g.side(targetSide).units.get(targetIndex).trample = true;
                g.buff(targetSide, targetIndex, 2, 0);
                g.event("Efficiency: +2 attack, and Trample: what it hits through goes on to the player.", -1, -1);
            }
            case SMELT -> {
                g.from(p, CardGamePacket.CAST, card, FX_FIRE);
                int spot = g.randomItem(e);
                String gone = spot >= 0 ? g.side(e).items[spot].card.title : null;
                if (spot >= 0) g.destroyItem(e, spot);
                g.draw(p, 1);
                g.event("Smelt: " + (gone != null ? gone + " melts down, and " : "nothing to melt, but ") + (g.mine(p) ? "you draw" : g.name(p) + " draws") + " a card.", -1, -1);
            }
            case CAVE_IN -> {
                g.from(p, CardGamePacket.CAST, card, FX_BOOM);
                for (int side = 0; side < 2; side++) for (int i = 0; i < g.side(side).units.size(); i++) g.hurt(side, i, 2);
                g.event("CAVE-IN! 2 damage to every unit.", -1, -1);
            }
            case TORCH -> {
                g.from(p, -10 - index, card, FX_BUFF);
                int n = 0;
                for (int i = 0; i < g.side(p).units.size(); i++) {
                    CardGame.Unit u = g.side(p).units.get(i);
                    if (!u.torched && ranged(u.card)) {
                        u.torched = true;
                        g.buff(p, i, 1, 0);
                        n++;
                    }
                }
                g.event("The Torch lights up: " + (n > 0 ? "Ranged units get +1 attack." : "Ranged units will get +1 attack."), -1, -1);
            }
            case HEAVY_CORE -> {
                g.from(p, -10 - index, card, FX_BUFF);
                for (int i = 0; i < g.side(p).units.size(); i++) {
                    CardGame.Unit u = g.side(p).units.get(i);
                    if (!u.cored) {
                        u.cored = true;
                        g.buff(p, i, 1, 0);
                    }
                }
                g.event("The Heavy Core hums: " + (g.mine(p) ? "your" : g.name(p) + "'s") + " units get +1 attack.", -1, -1);
            }
            // Miner Glory's Epics
            case THE_WITHER -> {
                List<Integer> spots = new ArrayList<>();
                for (int i = 0; i < g.side(e).units.size(); i++) spots.add(i);
                if (!spots.isEmpty()) {
                    g.from(p, index, card, FX_BOOM);
                    for (int k = 0; k < 3 && !spots.isEmpty(); k++) g.hurt(e, spots.remove(g.random().nextInt(spots.size())), 3);
                    g.event("TRIPLE SKULL! The Wither's three heads each hit an enemy unit for 3.", -1, -1);
                }
            }
            case GENTLE_ENDERMAN -> {
                g.from(p, index, card, FX_DRAW);
                g.draw(p, 1);
                g.say("The Gentle Enderman brings a gift: " + (g.mine(p) ? "you draw" : g.name(p) + " draws") + " a card.");
            }
            case BRING_THE_NIGHT -> {
                List<TradingCard> night = new ArrayList<>();
                for (TradingCard c : TradingCard.values()) {
                    if (c.set() == TradingCard.CardSet.BASE && c.rarity() == CardRarity.COMMON && c.kind == TradingCard.Kind.HOSTILE) night.add(c);
                }
                g.from(p, CardGamePacket.CAST, card, FX_CURSE);
                int came = 0;
                CardGame.Side s = g.side(p);
                while (s.units.size() < s.slots() && !night.isEmpty()) {
                    TradingCard c = night.get(g.random().nextInt(night.size()));
                    int at = g.summon(p, c, s.units.size());
                    if (at < 0) break;
                    g.from(p, at, c, FX_NONE);
                    came++;
                }
                g.say(came > 0 ? "Bring the Night: " + came + " monsters crawl out of the dark!" : "Bring the Night: no room for the monsters.");
            }
            case DROWNED -> {
                g.from(p, index, card, FX_TRIDENT);
                g.hurt(e, g.randomEnemy(p), 1);
                g.event("Trident Toss!", -1, -1);
            }
            case WITCH -> {
                g.from(p, index, card, FX_POTION);
                for (int i = 0; i < g.side(e).units.size(); i++) g.hurt(e, i, 1);
                g.event("Potion Splash: 1 damage to every enemy unit.", -1, -1);
            }
            case BLAZE -> {
                for (int k = 0; k < 3 && !g.isOver(); k++) {
                    g.from(p, g.side(p).units.indexOf(findUnit(g, p, card, index)), card, FX_FIRE);
                    g.hurt(e, g.randomEnemy(p), 1);
                    g.event("Fireball Volley! (" + (k + 1) + " of 3)", -1, -1);
                }
            }
            case GHAST -> {
                g.from(p, index, card, FX_FIRE);
                g.hurt(e, -1, 4);
                g.event("Fireball! 4 damage to " + (g.mine(e) ? "you." : g.name(e) + "."), -1, -1);
            }
            case PIGLIN -> {
                g.draw(p, 1);
                g.from(p, index, card, FX_DRAW);
                g.say("Golden Barter: " + who + " draw" + (g.mine(p) ? "" : "s") + " a card.");
            }
            case PILLAGER -> {
                int spot = g.randomItem(e);
                g.from(p, index, card, FX_RAID);
                if (spot < 0) {
                    g.say("Raid! ...but there's no item to destroy.");
                } else {
                    TradingCard item = g.side(e).items[spot].card;
                    g.destroyItem(e, spot);
                    g.event("Raid! The Pillager destroys " + (g.mine(e) ? "your " : g.name(e) + "'s ") + item.title + ".", -1, -1);
                }
            }
            case CHEST -> {
                g.draw(p, 1);
                g.from(p, -10 - index, card, FX_DRAW);
                g.say("Stash: +1 unit spot, and " + who + " draw" + (g.mine(p) ? "" : "s") + " a card.");
            }
            case POTION_OF_HEALING -> {
                g.from(p, CardGamePacket.CAST, card, FX_HEAL);
                for (int i = 0; i < g.side(p).units.size(); i++) g.heal(p, i, 2);
                g.event("Healing: every unit of " + (g.mine(p) ? "yours" : g.name(p) + "'s") + " heals 2 hearts.", -1, -1);
            }
            case SPLASH_POTION_OF_HARMING -> {
                g.from(p, CardGamePacket.CAST, card, FX_POTION);
                g.hurt(targetSide, targetIndex, 3);
                g.event("Harming! 3 damage.", -1, -1);
            }
            case POTION_OF_STRENGTH -> {
                g.from(p, CardGamePacket.CAST, card, FX_BUFF);
                g.buff(targetSide, targetIndex, 2, 0);
                g.event("Strength: +2 attack.", -1, -1);
            }
            case EVOKER -> {
                g.from(p, index, card, FX_CURSE);
                int a = g.summon(p, TradingCard.VEX, index + 1);
                int b = g.summon(p, TradingCard.VEX, index + 2);
                if (a >= 0 || b >= 0) g.at(p, a >= 0 ? a : b);
                g.say(a >= 0 && b >= 0 ? "Summon Vexes! Two Vexes appear." : a >= 0 || b >= 0 ? "Summon Vexes! A Vex appears (no room for two)." : "Summon Vexes! ...but there's no room.");
            }
            case RAVAGER -> {
                int spot = g.randomItem(e);
                g.from(p, index, card, FX_RAID);
                if (spot < 0) {
                    g.say("Rampage! ...but there's no item to wreck.");
                } else {
                    TradingCard item = g.side(e).items[spot].card;
                    g.destroyItem(e, spot);
                    g.event("Rampage! The Ravager wrecks " + (g.mine(e) ? "your " : g.name(e) + "'s ") + item.title + ".", -1, -1);
                }
            }
            case ENDER_DRAGON -> {
                g.from(p, index, card, FX_BREATH);
                for (int i = 0; i < g.side(e).units.size(); i++) g.hurt(e, i, 3);
                g.hurt(e, -1, 3);
                g.event("DRAGON'S BREATH! 3 damage to every enemy unit and to " + (g.mine(e) ? "you!" : g.name(e) + "!"), -1, -1);
            }
            case ELDER_GUARDIAN -> {
                g.from(p, index, card, FX_CURSE);
                for (int i = 0; i < g.side(e).units.size(); i++) g.weaken(e, i, 1);
                g.event("Mining Fatigue: every enemy unit loses 1 attack.", -1, -1);
            }
            case STEVE -> {
                g.from(p, index, card, FX_RAID);
                int broke = 0;
                for (int spot = 0; spot < CardGame.ITEM_SLOTS; spot++) {
                    if (g.side(e).items[spot] != null) {
                        g.destroyItem(e, spot);
                        broke++;
                    }
                }
                g.event(broke > 0 ? "Strip Mine! Steve breaks " + (broke == 1 ? "an enemy item." : "every enemy item.") : "Strip Mine! (No enemy items to break.)", -1, -1);
                g.draw(p, 1);
                g.from(p, CardGamePacket.DECK, null, FX_DRAW);
                g.say("Steve finds something: " + who + " draw" + (g.mine(p) ? "" : "s") + " a card.");
            }
            case BEACON -> {
                g.from(p, -10 - index, card, FX_BUFF);
                for (int i = 0; i < g.side(p).units.size(); i++) {
                    CardGame.Unit u = g.side(p).units.get(i);
                    if (!u.beacon) {
                        u.beacon = true;
                        g.buff(p, i, 1, 0);
                    }
                }
                g.event("Beacon Power: " + g.your(p) + " units get +1 attack.", -1, -1);
            }
            case HOME_SWEET_HOME -> {
                g.from(p, -10 - index, card, FX_HEAL);
                int n = 0;
                for (int i = 0; i < g.side(p).units.size(); i++) {
                    CardGame.Unit u = g.side(p).units.get(i);
                    if (u.card.isPassive() && !u.homed) {
                        u.homed = true;
                        g.buff(p, i, HOME_ATK, 0);
                        n++;
                    }
                }
                g.event("Home Sweet Home: " + g.your(p) + (n > 0 ? " Passive units get +" + HOME_ATK + " attack and stand up to fight!" : " Passive units will fight for it."), -1, -1);
            }
            case ENCHANTED_GOLDEN_APPLE -> {
                g.from(p, CardGamePacket.CAST, card, FX_BUFF);
                g.buff(targetSide, targetIndex, 3, 3);
                g.heal(p, -1, 4);
                g.event("Notch's Blessing: +3 attack, +3 hearts, and 4 hearts back.", -1, -1);
            }
            case LINGERING_POISON -> {
                g.from(p, CardGamePacket.CAST, card, FX_POISON);
                for (CardGame.Unit u : g.side(e).units) u.poison = Math.max(u.poison, 3);
                if (!g.side(e).units.isEmpty()) g.at(e, 0);
                g.say("Poison Cloud: every enemy unit is Poisoned for 3 turns.");
            }
            case NETHERITE_SWORD -> {
                g.from(p, CardGamePacket.CAST, card, FX_BUFF);
                g.side(targetSide).units.get(targetIndex).pierce = true;
                g.buff(targetSide, targetIndex, 3, 0);
                g.event("Netherite Edge: +3 attack, and it can attack past Guards.", -1, -1);
            }
            case HEROBRINE -> {
                CardGame.Unit u = g.side(targetSide).units.get(targetIndex);
                g.from(p, CardGamePacket.CAST, card, FX_VOID);
                // not damage: it's just gone (so a Creaking's no help, Chad-Steve's Payback never fires, and as erased no
                // Death Knell, Respawn, Totem or Respawn Anchor happens: CardGame.event)
                u.erased = true;
                u.hp = 0;
                g.mark(targetSide, targetIndex, 0);
                g.heal(p, -1, u.card.cost);
                g.event("Herobrine erases " + u.name() + ". " + (g.mine(p) ? "You heal " : g.name(p) + " heals ") + u.card.cost + " hearts.", -1, -1);
            }
            case POTION_OF_SWIFTNESS -> {
                CardGame.Unit u = g.side(targetSide).units.get(targetIndex);
                u.extraAttacks++;
                g.from(p, CardGamePacket.CAST, card, FX_SWIFT);
                g.at(targetSide, targetIndex);
                g.say("Swiftness: " + u.name() + " can attack again this turn!");
            }
            default -> {
            }
        }
    }

    // the unit a card's still standing as (after earlier effects moved things), else the one at `index`
    private static CardGame.Unit findUnit(CardGame g, int p, TradingCard card, int index) {
        List<CardGame.Unit> units = g.side(p).units;
        if (index >= 0 && index < units.size() && units.get(index).card == card) return units.get(index);
        for (CardGame.Unit u : units) if (u.card == card) return u;
        return null;
    }

    static void unitPlayed(CardGame g, int p, int index) {
        CardGame.Side s = g.side(p);
        CardGame.Unit played = s.units.get(index);
        if (g.has(p, TradingCard.BEACON) && !played.beacon) played.beacon = true;
        if (played.beacon) played.atk++;
        if (g.has(p, TradingCard.END_ROD)) {
            played.hp++;
            played.maxHp++;
        }
        if (played.card.isPassive() && !played.homed && g.has(p, TradingCard.HOME_SWEET_HOME)) {
            played.homed = true;
            played.atk += HOME_ATK;
        }
        auras(g, p, played);
        for (int spot = 0; spot < s.items.length; spot++) {
            CardGame.Item item = s.items[spot];
            if (item != null && item.card == TradingCard.CRAFTING_TABLE) {
                g.from(p, -10 - spot, item.card, FX_BUFF);
                g.buff(p, index, 1, 1);
                g.event("Crafting Table: +1 attack and +1 heart.", -1, -1);
            }
        }
    }

    static void died(CardGame g, int p, int index, TradingCard card) {
        CardGame.Side owner = g.side(p);
        switch (card) {
            case CREEPER -> {
                // it blows up its own side too
                g.from(p, index, card, FX_BOOM);
                for (int side = 0; side < 2; side++) {
                    for (int i = 0; i < g.side(side).units.size(); i++) g.hurt(side, i, 2);
                }
                g.event("The Creeper explodes! 2 damage to EVERY unit, its own side too.", -1, -1);
            }
            case SLIME -> {
                if (owner.units.size() < owner.slots()) {
                    // (summoned: it gets its side's item auras, like every other unit)
                    int at = g.summon(p, TradingCard.SLIME, Math.min(index, owner.units.size()));
                    CardGame.Unit small = owner.units.get(at);
                    small.small = true;
                    small.atk = 1 + small.bonus();
                    small.hp = 1 + small.ledHp;
                    small.maxHp = 1 + small.ledHp;
                    g.from(p, at, card, FX_NONE);
                    g.say("A Small Slime bounces out!");
                }
            }
            case DRUNK_CREEPER -> {
                List<int[]> all = new ArrayList<>();
                for (int side = 0; side < 2; side++) for (int i = 0; i < g.side(side).units.size(); i++) all.add(new int[] {side, i});
                if (!all.isEmpty()) {
                    int[] hit = all.get(g.random().nextInt(all.size()));
                    g.from(p, index, card, FX_BOOM);
                    g.hurt(hit[0], hit[1], 3);
                    g.event("Death Knell: the Drunk Creeper stumbles and blows up... on " + g.side(hit[0]).units.get(hit[1]).name() + "! 3 damage.", -1, -1);
                }
            }
            case VOID_WALKER -> {
                g.from(p, index, card, FX_DRAW);
                g.draw(p, 1);
                g.say("Death Knell: the Void Walker falls into the void. " + (g.mine(p) ? "You draw" : g.name(p) + " draws") + " a card.");
            }
            case LOST_VILLAGER -> {
                g.from(p, index, card, FX_HEAL);
                g.heal(p, -1, 4);
                g.event("Death Knell: the Lost Villager leaves an emerald. +4 hearts.", -1, -1);
            }
            case SHULKER_SENTRY -> {
                int e = 1 - p, i = randomUnit(g, e);
                if (i >= 0) {
                    g.from(p, index, card, FX_FROST);
                    boolean froze = g.freeze(e, i);
                    g.event("Death Knell: a last Shulker bullet. " + g.side(e).units.get(i).name() + (froze ? " is Frozen!" : " shrugs off the cold."), -1, -1);
                }
            }
            case BUSY_BEE -> {
                int e = 1 - p, i = randomUnit(g, e);
                if (i >= 0) {
                    g.from(p, index, card, FX_ARROW);
                    String hit = g.side(e).units.get(i).name();
                    g.hurt(e, i, 4);
                    g.event("Death Knell: the Busy Bee stings " + hit + " for 4!", -1, -1);
                }
            }
            case UNDYING_CAPTAIN -> {
                // (with a Respawn Anchor he also comes back onto the table: a combo, on purpose)
                if (owner.hand.size() < CardGame.HAND_MAX) {
                    owner.hand.add(card);
                    g.from(p, index, card, FX_RAID);
                    g.say("Death Knell: the Undying Captain goes back to " + (g.mine(p) ? "your" : g.name(p) + "'s") + " hand. He always comes back.");
                }
            }
            case PIGBAT -> {
                // only this turn: the Nether refills to its most at the start of every turn, so dying on the other's
                // turn, it's lost (it would only show more Nether than the most until it refills)
                if (!g.turnOf(p)) {
                    g.from(p, index, card, FX_NONE);
                    g.say("Death Knell: the Pigbat drops its gold, but it's not " + (g.mine(p) ? "your" : g.name(p) + "'s") + " turn: it rolls away.");
                    break;
                }
                owner.nether += 2;
                g.from(p, index, card, FX_BUFF);
                g.say("Death Knell: the Pigbat drops its gold. " + (g.mine(p) ? "You get" : g.name(p) + " gets") + " +2 Nether this turn!");
            }
            // the Death Knell Rares
            case MAGMA_CUBE -> {
                int made = 0;
                for (int k = 0; k < 2 && owner.units.size() < owner.slots(); k++) {
                    int at = g.summon(p, TradingCard.MAGMA_CUBE, Math.min(index, owner.units.size()));
                    if (at < 0) break;
                    CardGame.Unit small = owner.units.get(at);
                    small.small = true;
                    small.atk = 1 + small.bonus();
                    small.hp = 1 + small.ledHp;
                    small.maxHp = 1 + small.ledHp;
                    g.from(p, at, card, FX_FIRE);
                    made++;
                }
                if (made > 0) g.say("Death Knell: the Magma Cube splits into " + (made == 2 ? "two Small Magma Cubes!" : "a Small Magma Cube!"));
            }
            case PHANTOM -> {
                g.from(p, index, card, FX_HEAL);
                g.heal(p, -1, 4);
                g.event("Death Knell: the Phantom drops a Phantom Membrane. +4 hearts.", -1, -1);
            }
            case SKELETON_HORSE -> {
                int at = g.summon(p, TradingCard.SKELETON, index);
                if (at >= 0) {
                    g.from(p, at, TradingCard.SKELETON, FX_NONE);
                    g.say("Death Knell: the horse falls, but its Skeleton rider stays to fight!");
                }
            }
            case GUARDIAN -> {
                int e = 1 - p;
                g.from(p, index, card, FX_CURSE);
                for (int i = 0; i < g.side(e).units.size(); i++) g.weaken(e, i, 1);
                g.event("Death Knell: the Guardian's last laser! Every enemy unit loses 1 attack.", -1, -1);
            }
            case ALLAY -> {
                g.from(p, index, card, FX_DRAW);
                g.draw(p, 2);
                g.event("Death Knell: the Allay brings back what it found. " + (g.mine(p) ? "You draw" : g.name(p) + " draws") + " 2 cards.", -1, -1);
            }
            case CHARGED_CREEPER -> {
                // an Epic: it blows up everything, its own side too
                g.from(p, index, card, FX_BOOM);
                for (int side = 0; side < 2; side++) {
                    for (int i = 0; i < g.side(side).units.size(); i++) g.hurt(side, i, 4);
                    g.hurt(side, -1, 3);
                }
                g.event("SUPERCHARGED! 4 damage to EVERY unit, and 3 to " + g.both() + "!", -1, -1);
            }
            case SPIDER_JOCKEY, CHICKEN_JOCKEY -> {
                TradingCard mount = card == TradingCard.SPIDER_JOCKEY ? TradingCard.SPIDER : TradingCard.CHICKEN;
                int at = g.summon(p, mount, index);
                if (at >= 0) {
                    g.from(p, at, mount, FX_NONE);
                    g.say("The rider falls, but its " + mount.title + " stays to fight!");
                }
            }
            case PIG -> {
                g.from(p, index, card, FX_HEAL);
                g.heal(p, -1, 3);
                g.event("The Pig leaves a Porkchop: +3 hearts.", -1, -1);
            }
            default -> {
            }
        }
    }

    // a random unit of side's, -1 if it has none
    static int randomUnit(CardGame g, int side) {
        int n = g.side(side).units.size();
        return n == 0 ? -1 : g.random().nextInt(n);
    }

    // blows a random unit of side's back into its owner's hand (lost if the hand's full); its name, or null if none
    static String bounce(CardGame g, int side) {
        int i = randomUnit(g, side);
        if (i < 0) return null;
        CardGame.Side s = g.side(side);
        CardGame.Unit u = s.units.remove(i);
        if (u.card.isToken() || u.small) return u.name();
        if (s.hand.size() < CardGame.HAND_MAX) s.hand.add(u.card);
        return u.name();
    }

    // the end of its owner's turn
    static void unitTurnEnd(CardGame g, int p, int index, TradingCard card) {
        String whose = g.mine(p) ? "Your " : g.name(p) + "'s ";
        String draws = g.mine(p) ? "you draw" : g.name(p) + " draws";
        switch (card) {
            case MOUNTAIN_GOAT -> {
                g.from(p, index, card, FX_HEAL);
                g.heal(p, -1, 3);
                g.draw(p, 1);
                g.event(whose + "Mountain Goat: +3 hearts, and " + draws + " a card.", -1, -1);
            }
            case GHAST_MOTHER -> {
                int e = 1 - p;
                if (!g.side(e).units.isEmpty()) {
                    int i = g.random().nextInt(g.side(e).units.size());
                    String name = g.side(e).units.get(i).name();
                    g.from(p, index, card, FX_FIRE);
                    g.hurt(e, i, 2);
                    g.event(whose + "Ghast Mother cries a fireball: 2 damage to " + name + "!", -1, -1);
                }
            }
            case GENTLE_ENDERMAN, SNIFFER -> {
                g.from(p, index, card, FX_DRAW);
                g.draw(p, 1);
                g.say(whose + card.title + ": " + draws + " a card.");
            }
            case COPPER_GOLEM -> {
                if (g.side(p).hand.size() <= 2) {
                    g.from(p, index, card, FX_DRAW);
                    g.draw(p, 1);
                    g.say(whose + "Copper Golem sorts the chests: " + draws + " a card.");
                }
            }
            case LLAMA_CARAVAN -> {
                int e = 1 - p, i = randomUnit(g, e);
                if (i >= 0) {
                    g.from(p, index, card, FX_ARROW);
                    String hit = g.side(e).units.get(i).name();
                    g.hurt(e, i, 2);
                    g.event(whose + (g.side(p).units.get(index).small ? "Small " : "") + "Llama Caravan spits at " + hit + ": 2 damage.", -1, -1);
                }
            }
            case BUSY_BEE -> {
                g.from(p, index, card, FX_HEAL);
                for (int i = 0; i < g.side(p).units.size(); i++) g.heal(p, i, 2);
                g.heal(p, -1, 2);
                g.event(whose + "Busy Bee pollinates: its side's units and player heal 2.", -1, -1);
            }
            case GLOW_SQUID -> {
                g.from(p, index, card, FX_HEAL);
                g.heal(p, -1, 2);
                g.event(whose + "Glow Squid's ink glows: +2 hearts.", -1, -1);
            }
            default -> {
            }
        }
    }

    static void unitTurnStart(CardGame g, int p, int index, TradingCard card) {
        String whose = g.mine(p) ? "Your " : g.name(p) + "'s ";
        switch (card) {
            case COW -> {
                g.from(p, index, card, FX_HEAL);
                g.heal(p, -1, 2);
                g.event(whose + "Cow gives milk: +2 hearts.", -1, -1);
            }
            case EVOKER -> {
                g.from(p, index, card, FX_FANGS);
                g.hurt(1 - p, g.randomEnemy(p), 2);
                g.event(whose + "Evoker summons Fangs: 2 damage!", -1, -1);
            }
            case MOOSHROOM -> {
                g.from(p, index, card, FX_HEAL);
                g.heal(p, -1, 2);
                CardGame.Side s = g.side(p);
                g.heal(p, g.random().nextInt(s.units.size()), 2);
                g.event(whose + "Mooshroom shares Suspicious Stew: +2 hearts.", -1, -1);
            }
            case CHICKEN -> {
                g.from(p, index, card, FX_EGG);
                g.hurt(1 - p, g.randomEnemy(p), 1);
                g.event(whose + "Chicken throws an egg!", -1, -1);
            }
            default -> {
            }
        }
    }

    static void itemTurnStart(CardGame g, int p, int spot, TradingCard card) {
        switch (card) {
            case ENDLESS_MINECART -> g.cartPick(p, spot);
            case ENDER_CHEST -> {
                g.draw(p, 1);
                g.from(p, -10 - spot, card, FX_DRAW);
                g.say("Ender Chest: " + (g.mine(p) ? "you draw" : g.name(p) + " draws") + " a card.");
            }
            case BEACON -> {
                CardGame.Side s = g.side(p);
                if (!s.units.isEmpty()) {
                    g.from(p, -10 - spot, card, FX_HEAL);
                    for (int i = 0; i < s.units.size(); i++) g.heal(p, i, 2);
                    g.event("The Beacon shines: " + g.your(p) + " units heal 2 hearts.", -1, -1);
                }
            }
            case SHULKER_BOX -> {
                CardGame.Side s = g.side(p);
                if (!s.units.isEmpty()) {
                    int i = g.random().nextInt(s.units.size());
                    g.from(p, -10 - spot, card, FX_BUFF);
                    g.buff(p, i, 0, 1);
                    g.event("Shulker Box: " + s.units.get(i).name() + " gets +1 heart.", -1, -1);
                }
            }
            case CHORUS_PLANT -> {
                g.from(p, -10 - spot, card, FX_DRAW);
                g.draw(p, 1);
                g.say("The Chorus Plant grows: " + (g.mine(p) ? "you draw" : g.name(p) + " draws") + " a card.");
            }
            case CURSED_TOME -> {
                int e = 1 - p, i = randomUnit(g, e);
                g.from(p, -10 - spot, card, FX_CURSE);
                String cursed = i >= 0 ? g.side(e).units.get(i).name() : null;
                if (i >= 0) {
                    g.side(e).units.get(i).withered = true;
                    g.mark(e, i, 0);
                }
                g.draw(p, 1);
                g.event("The Cursed Tome opens" + (cursed != null ? ": " + cursed + " is Withered" : "") + ", and " + (g.mine(p) ? "you draw" : g.name(p) + " draws") + " a card.", -1, -1);
            }
            case END_CRYSTAL -> {
                g.from(p, -10 - spot, card, FX_HEAL);
                g.heal(p, -1, 3);
                g.event("The End Crystal heals " + (g.mine(p) ? "you" : g.name(p) + "") + " 3 hearts.", -1, -1);
            }
            case PURPUR_PILLAR -> {
                CardGame.Side s = g.side(p);
                if (!s.units.isEmpty()) {
                    int weak = 0;
                    for (int i = 1; i < s.units.size(); i++) if (s.units.get(i).hp < s.units.get(weak).hp) weak = i;
                    g.from(p, -10 - spot, card, FX_BUFF);
                    g.buff(p, weak, 0, 1);
                    g.event("The Purpur Pillar shores up " + s.units.get(weak).name() + ": +1 heart.", -1, -1);
                }
            }
            case CREAKING_HEART -> {
                CardGame.Side s = g.side(p);
                if (!s.units.isEmpty()) {
                    int i = g.random().nextInt(s.units.size());
                    g.from(p, -10 - spot, card, FX_HEAL);
                    g.heal(p, i, 2);
                    g.event("The Creaking Heart beats: " + s.units.get(i).name() + " heals 2 hearts.", -1, -1);
                }
            }
            default -> {
            }
        }
    }

    // the end of its owner's turn
    static void itemTurnEnd(CardGame g, int p, int spot, TradingCard card) {
        CardGame.Side s = g.side(p);
        // the Sculk Shrieker: a random enemy unit Silenced
        if (card == TradingCard.SCULK_SHRIEKER) {
            int e = 1 - p;
            List<Integer> loud = new ArrayList<>();
            for (int i = 0; i < g.side(e).units.size(); i++) if (!g.side(e).units.get(i).silenced) loud.add(i);
            g.from(p, -10 - spot, card, FX_CURSE);
            if (loud.isEmpty()) {
                g.event("The Sculk Shrieker shrieks, but nothing's left to silence.", -1, -1);
            } else {
                int i = loud.get(g.random().nextInt(loud.size()));
                String name = g.side(e).units.get(i).name();
                g.silence(e, i);
                g.event("The Sculk Shrieker shrieks: " + name + " is Silenced!", -1, -1);
            }
            return;
        }
        // the Bell: +1 attack for each unit you have, one at a time to a random fighter (not a Passive one)
        if (card == TradingCard.BELL) {
            List<Integer> fighters = new ArrayList<>();
            for (int i = 0; i < s.units.size(); i++) if (!s.units.get(i).card.isPassive() || s.units.get(i).homed) fighters.add(i);
            if (!fighters.isEmpty()) {
                int rings = s.units.size();
                g.from(p, -10 - spot, card, FX_BUFF);
                for (int k = 0; k < rings; k++) g.buff(p, fighters.get(g.random().nextInt(fighters.size())), 1, 0);
                g.event("The Bell rings: +" + rings + " attack spread over " + (g.mine(p) ? "your" : g.name(p) + "'s") + " units!", -1, -1);
            }
        }
        // the Volcano: lava, 1 damage to every unit (both sides) at the end of each of its owner's turns, the one it's
        // played on too; at the start of the third it breaks and blows its top (itemBroke)
        if (card == TradingCard.VOLCANO) {
            g.from(p, -10 - spot, card, FX_BOOM);
            everyUnit(g, 1);
            g.event("The Volcano spits lava: 1 damage to every unit!", -1, -1);
            if (g.isOver()) return;
        }
        if (card == TradingCard.FURNACE && !s.units.isEmpty()) {
            int i = g.random().nextInt(s.units.size());
            g.from(p, -10 - spot, card, FX_FIRE);
            g.buff(p, i, 1, 0);
            g.event("The Furnace forges: " + s.units.get(i).name() + " gets +1 attack.", -1, -1);
        }
        if (card == TradingCard.CAMPFIRE && !s.units.isEmpty()) {
            g.from(p, -10 - spot, card, FX_HEAL);
            for (int i = 0; i < s.units.size(); i++) g.heal(p, i, 1);
            g.event("The Campfire warms " + (g.mine(p) ? "your" : g.name(p) + "'s") + " units: +1 heart.", -1, -1);
        }
        if (card == TradingCard.MOB_SPAWNER || card == TradingCard.TRIAL_SPAWNER) {
            int came = 0;
            for (int k = 0; k < (card == TradingCard.TRIAL_SPAWNER ? 2 : 1); k++) {
                int at = g.summon(p, TradingCard.SILVERFISH, s.units.size());
                if (at < 0) break;
                g.from(p, at, TradingCard.SILVERFISH, FX_NONE);
                came++;
            }
            if (came > 0) g.say("The " + card.title + " spins: " + (came == 2 ? "two Silverfish crawl out!" : "a Silverfish crawls out!"));
        }
        if (card == TradingCard.WEEPING_SHRINE) {
            g.from(p, -10 - spot, card, FX_HEAL);
            g.heal(p, -1, 5);
            for (int i = 0; i < g.side(p).units.size(); i++) g.heal(p, i, 2);
            g.event("The Weeping Shrine's tears heal: +5 hearts, and 2 for every unit.", -1, -1);
        }
    }

    // damage to every unit on the table, both sides
    static void everyUnit(CardGame g, int n) {
        for (int side = 0; side < 2; side++) for (int i = 0; i < g.side(side).units.size(); i++) g.hurt(side, i, n);
    }

    static void itemBroke(CardGame g, int p, int spot, TradingCard card, boolean destroyed) {
        // the Volcano, its time up: it blows its top (broken early, it just goes out)
        if (card == TradingCard.VOLCANO && !destroyed) {
            g.from(p, -10 - spot, card, FX_BOOM);
            everyUnit(g, 4);
            g.event("The Volcano blows its top: 4 damage to every unit!", -1, -1);
        }
        // the Chorus Plant, its time up: 2 Chorus Fruits into its owner's hand
        if (card == TradingCard.CHORUS_PLANT && !destroyed) {
            int n = 0;
            while (n < 2 && g.side(p).hand.size() < CardGame.HAND_MAX) {
                g.side(p).hand.add(TradingCard.CHORUS_FRUIT);
                n++;
            }
            if (n > 0) g.say("The Chorus Plant drops " + n + " Chorus Fruit" + (n == 1 ? "" : "s") + " into " + (g.mine(p) ? "your" : g.name(p) + "'s") + " hand.");
        }
        if (card == TradingCard.BEACON && !g.has(p, TradingCard.BEACON)) {
            // its +1 attack goes with it
            for (CardGame.Unit u : g.side(p).units) {
                if (u.beacon) {
                    u.beacon = false;
                    u.atk = Math.max(0, u.atk - 1);
                }
            }
        }
        if (card == TradingCard.TORCH && !g.has(p, TradingCard.TORCH)) {
            for (CardGame.Unit u : g.side(p).units) if (u.torched) { u.torched = false; u.atk = Math.max(0, u.atk - 1); }
        }
        if (card == TradingCard.HEAVY_CORE && !g.has(p, TradingCard.HEAVY_CORE)) {
            for (CardGame.Unit u : g.side(p).units) if (u.cored) { u.cored = false; u.atk = Math.max(0, u.atk - 1); }
        }
        if (card == TradingCard.HEAVY_CORE && !destroyed) {
            int e = 1 - p;
            g.from(p, -10 - spot, card, FX_BOOM);
            for (int i = 0; i < g.side(e).units.size(); i++) g.hurt(e, i, 3);
            g.event("The Heavy Core drops: 3 damage to every enemy unit!", -1, -1);
        }
        if (card == TradingCard.CHEST_MINECART && !destroyed) {
            g.from(p, -10 - spot, card, FX_DRAW);
            g.draw(p, 2);
            g.say("The Chest Minecart rolls in: " + (g.mine(p) ? "you draw" : g.name(p) + " draws") + " 2 cards.");
        }
        if (card == TradingCard.ANVIL && !destroyed) {
            int e = 1 - p, i = strongest(g, e);
            if (i >= 0) {
                g.from(p, -10 - spot, card, FX_BOOM);
                String hit = g.side(e).units.get(i).name();
                g.hurt(e, i, 5);
                g.event("The Anvil falls on " + hit + ": 5 damage!", -1, -1);
            }
        }
        if (card == TradingCard.HOME_SWEET_HOME && !g.has(p, TradingCard.HOME_SWEET_HOME)) {
            // its attack goes with it, and they stop fighting
            for (CardGame.Unit u : g.side(p).units) {
                if (u.homed) {
                    u.homed = false;
                    u.atk = Math.max(0, u.atk - HOME_ATK);
                }
            }
        }
        if (card == TradingCard.WEEPING_SHRINE && !destroyed) {
            int e = 1 - p;
            g.from(p, -10 - spot, card, FX_FLOOD);
            for (int i = 0; i < g.side(e).units.size(); i++) g.hurt(e, i, 2);
            g.event("The Weeping Shrine floods! 2 damage to every enemy unit.", -1, -1);
        }
        if (card == TradingCard.DRAGON_EGG && !destroyed) {
            List<TradingCard> big = new ArrayList<>();
            for (TradingCard c : TradingCard.values()) if (c.isUnit() && !c.isToken() && c.cost >= 5) big.add(c);
            TradingCard hatch = big.get(g.random().nextInt(big.size()));
            int at = g.summon(p, hatch, g.side(p).units.size());
            if (at >= 0) {
                g.from(p, at, hatch, FX_EGG);
                g.say("The Dragon Egg hatches... a " + hatch.title + "!");
            }
        }
        if (card == TradingCard.CREAKING_HEART && !destroyed) {
            int at = g.summon(p, TradingCard.CREAKING, g.side(p).units.size());
            if (at >= 0) {
                CardGame.Unit c = g.side(p).units.get(at);
                c.atk = 3 + c.bonus();
                c.hp = 3 + c.ledHp;
                c.maxHp = 3 + c.ledHp;
                g.from(p, at, TradingCard.CREAKING, FX_NONE);
                g.say("The Creaking Heart wakes: a 3/3 Creaking joins " + (g.mine(p) ? "your" : g.name(p) + "'s") + " side!");
            }
        }
        if (card == TradingCard.TNT && !destroyed) {
            g.from(p, -10 - spot, card, FX_BOOM);
            for (int side = 0; side < 2; side++) for (int i = 0; i < g.side(side).units.size(); i++) g.hurt(side, i, 3);
            g.event("KABOOM! The TNT goes off: 3 damage to every unit.", -1, -1);
        }
    }

    public static int extraSlots(TradingCard card) {
        return card == TradingCard.CHEST || card == TradingCard.SHULKER_BOX || card == TradingCard.CHEST_MINECART ? 1 : 0;
    }

    // A unit joins side: the +attack of side's Torch (Ranged units) and Heavy Core (the Beacon and Home Sweet Home
    // are done where units come in)
    static void auras(CardGame g, int side, CardGame.Unit u) {
        // the leaders on its side (not Silenced): Raid Captain, Fletcher, Shepherd. Theirs for good (Unit.ledAtk/ledHp)
        for (CardGame.Unit l : new ArrayList<>(g.side(side).units)) {
            if (l == u || l.ability() == null) continue;
            int[] lift = lift(l.ability(), u);
            if (lift == null) continue;
            u.atk += lift[0];
            u.hp += lift[1];
            u.maxHp += lift[1];
            u.ledAtk += lift[0];
            u.ledHp += lift[1];
        }
        if (!u.torched && ranged(u.card) && g.has(side, TradingCard.TORCH)) {
            u.torched = true;
            u.atk++;
        }
        if (!u.cored && g.has(side, TradingCard.HEAVY_CORE)) {
            u.cored = true;
            u.atk++;
        }
    }

    // A unit changes sides (Ender Snatch): the bonuses of the side it left stay there, the new side's it gets
    static void changeSides(CardGame g, int side, CardGame.Unit u) {
        if (u.beacon && !g.has(side, TradingCard.BEACON)) { u.beacon = false; u.atk = Math.max(0, u.atk - 1); }
        if (u.homed && !g.has(side, TradingCard.HOME_SWEET_HOME)) { u.homed = false; u.atk = Math.max(0, u.atk - HOME_ATK); }
        if (u.torched && !g.has(side, TradingCard.TORCH)) { u.torched = false; u.atk = Math.max(0, u.atk - 1); }
        if (u.cored && !g.has(side, TradingCard.HEAVY_CORE)) { u.cored = false; u.atk = Math.max(0, u.atk - 1); }
        if (!u.beacon && g.has(side, TradingCard.BEACON)) { u.beacon = true; u.atk++; }
        if (!u.homed && u.card.isPassive() && g.has(side, TradingCard.HOME_SWEET_HOME)) { u.homed = true; u.atk += HOME_ATK; }
        auras(g, side, u);
    }

    // what a leader gives a unit of its side: {attack, hearts}, or null if nothing
    static int[] lift(TradingCard leader, CardGame.Unit u) {
        if (leader == TradingCard.RAID_CAPTAIN) return new int[]{1, 1};
        if (leader == TradingCard.FLETCHER && ranged(u.ability())) return new int[]{1, 1};
        if (leader == TradingCard.SHEPHERD && u.card.isPassive()) return new int[]{0, 2};
        return null;
    }

    // the strongest (most attack) unit of side's, -1 if none
    static int strongest(CardGame g, int side) {
        List<CardGame.Unit> units = g.side(side).units;
        int best = -1;
        for (int i = 0; i < units.size(); i++) if (best < 0 || units.get(i).atk > units.get(best).atk) best = i;
        return best;
    }
}
