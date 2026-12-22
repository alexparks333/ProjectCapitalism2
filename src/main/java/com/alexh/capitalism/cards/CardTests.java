package com.alexh.capitalism.cards;

import com.alexh.capitalism.gametest.GameTests;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

// The card game (Friendsville.md > The Card Game): hundreds of random games with every card of every set, played
// both by Shellby and at random; any crash or broken table (a dead unit left standing, too many cards in hand,
// an item with no turns left...) fails, with what was being done. Also checks that every playable card got played.
public final class CardTests {

    static {
        GameTests.register("card_game_fuzz", CardTests::fuzz);
        GameTests.register("card_challenger_decks", CardTests::decks);
        GameTests.register("card_first_player_odds", CardTests::firstOdds);
        GameTests.register("card_new_epics", CardTests::newEpics);
        GameTests.register("card_new_cards", CardTests::newCards);
        GameTests.register("card_box_opens", CardTests::boxOpens);
    }

    private CardTests() {
    }

    public static void init() {
    }

    // Right-clicking a booster box (through the real right-click path, ServerPlayerGameMode.useItem) uses it up and puts its
    // 12 packs in the inventory: with the box the first free slot, with free slots before it, and in the off hand
    private static void boxOpens(GameTests.Checks c) {
        net.minecraft.world.item.Item pack = com.alexh.capitalism.core.ModItems.CARD_PACK_BASE.get();
        for (int at : new int[]{0, 3, -1}) {
            net.minecraft.server.level.ServerPlayer p = c.player();
            p.getInventory().setSelectedSlot(at < 0 ? 0 : at);
            for (int i = 0; i < at; i++) p.getInventory().setItem(i, net.minecraft.world.item.ItemStack.EMPTY);
            net.minecraft.world.InteractionHand hand = at < 0 ? net.minecraft.world.InteractionHand.OFF_HAND : net.minecraft.world.InteractionHand.MAIN_HAND;
            p.setItemInHand(hand, new net.minecraft.world.item.ItemStack(com.alexh.capitalism.core.ModItems.CARD_BOX_BASE.get()));
            p.gameMode.useItem(p, c.level(), p.getItemInHand(hand), hand);
            int packs = 0, boxes = 0;
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                net.minecraft.world.item.ItemStack s = p.getInventory().getItem(i);
                if (s.is(pack)) packs += s.getCount();
                if (s.is(com.alexh.capitalism.core.ModItems.CARD_BOX_BASE.get())) boxes += s.getCount();
            }
            String where = at < 0 ? "in the off hand" : at == 0 ? "the first free slot" : "with free slots before it";
            c.check(boxes == 0 && packs == CardItems.BOX_PACKS, "a box opened " + where + " is used up and gives 12 packs (got " + packs + " packs, " + boxes + " boxes left)");
        }
    }

    private static void fuzz(GameTests.Checks c) {
        Map<TradingCard, Integer> played = new EnumMap<>(TradingCard.class);
        List<String> problems = CardGame.selfTest(1500, played);
        for (String p : problems) c.fail(p);
        c.check(problems.isEmpty(), "1500 random games with every card: no crash, no broken table");
        StringBuilder never = new StringBuilder();
        for (TradingCard t : TradingCard.values()) if (!t.isArt() && !t.isToken() && !played.containsKey(t)) never.append(' ').append(t);
        c.check(never.isEmpty(), "every card got played at least once" + (never.isEmpty() ? "" : " (never:" + never + ")"));
    }

    // a fresh table: side 0's deck, top card LAST in the list (the next drawn), and its hand
    private static CardGame table(List<TradingCard> deck, List<TradingCard> hand) {
        CardGame g = CardGame.testGame();
        g.side(0).deck.addAll(deck);
        g.side(0).hand.addAll(hand);
        return g;
    }

    private static int count(List<TradingCard> list, TradingCard c) {
        int n = 0;
        for (TradingCard t : list) if (t == c) n++;
        return n;
    }

    private static boolean onTable(CardGame g, int side, TradingCard c) {
        for (CardGame.Unit u : g.side(side).units) if (u.card == c) return true;
        return false;
    }

    // a unit already on side's table, awake
    private static CardGame.Unit put(CardGame g, int side, TradingCard card) {
        CardGame.Unit u = new CardGame.Unit(card);
        u.ready = true;
        g.side(side).units.add(u);
        return u;
    }

    // The aggro, Ranged and Passive cards (2026-12-13), one by one
    private static void newCards(GameTests.Checks c) {
        // Flint and Steel: 2 to the enemy player
        CardGame g = table(List.of(), List.of(TradingCard.FLINT_AND_STEEL));
        g.testPlay(0, 0, -1, -1);
        c.check(g.side(1).life == CardGame.START_HP - 2, "Flint and Steel: 2 damage to the enemy player (" + g.side(1).life + ")");

        // Lightning Strike: the enemy player, or an enemy unit; never your own
        g = table(List.of(), List.of(TradingCard.LIGHTNING_STRIKE, TradingCard.LIGHTNING_STRIKE, TradingCard.LIGHTNING_STRIKE));
        put(g, 0, TradingCard.PIG);
        put(g, 1, TradingCard.IRON_GOLEM);
        g.testPlay(0, 0, 0, 0);
        c.check(g.side(0).hand.size() == 3 && g.side(0).units.getFirst().hp == 3, "Lightning Strike: can't hit your own unit");
        g.testPlay(0, 0, 1, -1);
        c.check(g.side(1).life == CardGame.START_HP - 3, "Lightning Strike: 3 to the enemy player (" + g.side(1).life + ")");
        g.testPlay(0, 0, 1, 0);
        c.check(g.side(1).units.getFirst().hp == 8 - 3, "Lightning Strike: 3 to an enemy unit");

        // the Fox: past a Guard, straight at the player
        g = CardGame.testGame();
        put(g, 0, TradingCard.FOX);
        put(g, 1, TradingCard.ZOMBIE);
        g.testAttack(0, 0, -1);
        c.check(g.side(1).life == CardGame.START_HP - 2, "Fox: attacks the player past a Guard (" + g.side(1).life + ")");
        g = CardGame.testGame();
        put(g, 0, TradingCard.SPIDER);
        put(g, 1, TradingCard.ZOMBIE);
        g.testAttack(0, 0, -1);
        c.check(g.side(1).life == CardGame.START_HP, "...a Spider can't");

        // Trample: the Zombie Horse and the Killer Bunny
        for (TradingCard t : List.of(TradingCard.ZOMBIE_HORSE, TradingCard.KILLER_BUNNY)) {
            g = CardGame.testGame();
            put(g, 0, t);
            put(g, 1, TradingCard.SPIDER);
            g.testAttack(0, 0, 0);
            c.check(g.side(1).life == CardGame.START_HP - (t.power - 1), t.title + ": Trample, " + (t.power - 1) + " through to the player (" + g.side(1).life + ")");
        }

        // the Raid Captain: the ones there, and the ones that come later (a Small summon too)
        g = table(List.of(), List.of(TradingCard.RAID_CAPTAIN, TradingCard.ILLUSIONER));
        CardGame.Unit zombie = put(g, 0, TradingCard.ZOMBIE);
        g.testPlay(0, 0, 1, -1);
        CardGame.Unit captain = g.side(0).units.get(1);
        c.check(zombie.atk == 3 && zombie.hp == 4 && captain.atk == 4 && captain.hp == 4, "Raid Captain: the Zombie +1/+1, not himself (" + zombie.atk + "/" + zombie.hp + ")");
        g.testEndTurn(0);
        g.testEndTurn(1);
        g.testPlay(0, 0, 2, -1);
        c.check(g.side(0).units.size() == 5, "Illusioner: two Small Illusioners join (" + g.side(0).units.size() + " units)");
        int smalls = 0;
        for (CardGame.Unit u : g.side(0).units) {
            if (u.card == TradingCard.ILLUSIONER && !u.small) c.check(u.atk == 4 && u.hp == 5, "Raid Captain: the Illusioner played later +1/+1 (" + u.atk + "/" + u.hp + ")");
            if (u.small) {
                smalls++;
                c.check(u.atk == 3 && u.hp == 2 && CardAbilities.ranged(u.ability()), "Raid Captain: a Small Illusioner keeps it, 3/2 and Ranged (" + u.atk + "/" + u.hp + ")");
            }
        }
        c.check(smalls == 2, "Illusioner: 2 Small ones");

        // the Fletcher: Ranged units only
        g = table(List.of(), List.of(TradingCard.FLETCHER));
        CardGame.Unit skeleton = put(g, 0, TradingCard.SKELETON);
        zombie = put(g, 0, TradingCard.ZOMBIE);
        g.testPlay(0, 0, 2, -1);
        c.check(skeleton.atk == 3 && skeleton.hp == 3 && zombie.atk == 2 && zombie.hp == 3, "Fletcher: the Skeleton +1/+1, the Zombie nothing");

        // the Shepherd: Passive units +2 hearts, also one that comes later
        g = table(List.of(), List.of(TradingCard.SHEPHERD, TradingCard.COW));
        CardGame.Unit pig = put(g, 0, TradingCard.PIG);
        g.testPlay(0, 0, 1, -1);
        g.testPlay(0, 0, 2, -1);
        c.check(pig.hp == 5 && g.side(0).units.get(2).hp == 6, "Shepherd: the Pig 3 -> 5 hearts, a Cow played after 4 -> 6");

        // a Silenced leader gives nothing more
        g = table(List.of(), List.of(TradingCard.ZOMBIE));
        put(g, 0, TradingCard.RAID_CAPTAIN);
        g.side(0).units.getFirst().silenced = true;
        g.testPlay(0, 0, 1, -1);
        c.check(g.side(0).units.get(1).atk == 2, "Raid Captain Silenced: no more bonus");

        // the Farmer: a Passive unit of his side dies, a card
        g = table(List.of(TradingCard.ZOMBIE, TradingCard.ZOMBIE), List.of(TradingCard.SPLASH_POTION_OF_HARMING));
        put(g, 0, TradingCard.FARMER);
        put(g, 0, TradingCard.PIG);
        g.testPlay(0, 0, 0, 1);
        c.check(!onTable(g, 0, TradingCard.PIG) && g.side(0).hand.size() == 1, "Farmer: the Pig dies, a card drawn (" + g.side(0).hand + ")");

        // the Bell: +1 attack per unit, over the fighters (the Pig gets none)
        g = table(List.of(), List.of(TradingCard.BELL));
        CardGame.Unit z1 = put(g, 0, TradingCard.ZOMBIE), z2 = put(g, 0, TradingCard.ZOMBIE);
        pig = put(g, 0, TradingCard.PIG);
        g.testPlay(0, 0, 0, 0);
        g.testEndTurn(0);
        c.check(z1.atk + z2.atk == 4 + 3 && pig.atk == 0, "Bell: +3 attack (3 units) spread over the 2 Zombies (" + z1.atk + ", " + z2.atk + ", Pig " + pig.atk + ")");

        // the Sculk Shrieker: at the END of your turn, not the start
        g = table(List.of(), List.of(TradingCard.SCULK_SHRIEKER));
        CardGame.Unit loud = put(g, 1, TradingCard.ZOMBIE);
        g.testPlay(0, 0, 0, 0);
        c.check(!loud.silenced, "Sculk Shrieker: nothing Silenced when it's played");
        g.testEndTurn(0);
        c.check(loud.silenced, "Sculk Shrieker: the end of your turn, a random enemy unit Silenced");
        c.check(TradingCard.SCULK_SHRIEKER.cost == 3 && TradingCard.LIGHTNING_STRIKE.cost == 2, "the Sculk Shrieker costs 3, Lightning Strike 2");

        // the Hawkeye Wither: when played, 3 to the strongest enemy unit and it's Withered; his attacks Wither too
        g = table(List.of(), List.of(TradingCard.HAWKEYE_WITHER));
        CardGame.Unit golem = put(g, 1, TradingCard.IRON_GOLEM);
        CardGame.Unit small = put(g, 1, TradingCard.PIG);
        int golemHp = golem.hp;
        g.testPlay(0, 0, 0, -1);
        c.check(golem.hp == golemHp - 3 && golem.withered && !small.withered, "Hawkeye Wither: 3 to the Iron Golem (the strongest), Withered (" + golem.hp + "/" + golemHp + ")");
        CardGame.Unit hawk = g.side(0).units.getFirst();
        c.check(hawk.atk == 5 && hawk.hp == 5 && CardAbilities.ranged(hawk.ability()), "Hawkeye Wither: a 5/5, Ranged");
        g = table(List.of(), List.of());
        put(g, 0, TradingCard.HAWKEYE_WITHER);
        CardGame.Unit shot = put(g, 1, TradingCard.IRON_GOLEM);
        g.testAttack(0, 0, 0);
        c.check(shot.withered, "Hawkeye Wither: whatever he attacks is Withered");
        g = table(List.of(), List.of(TradingCard.HAWKEYE_WITHER));
        g.testPlay(0, 0, 0, -1);
        c.check(g.side(0).units.size() == 1, "Hawkeye Wither: played with no enemy units, no crash");

        // Breeding: a fresh Passive copy; not on a fighter, not with a full row
        g = table(List.of(), List.of(TradingCard.BREEDING, TradingCard.BREEDING));
        put(g, 0, TradingCard.ZOMBIE);
        CardGame.Unit cow = put(g, 0, TradingCard.COW);
        cow.hp = 1;
        g.testPlay(0, 0, 0, 0);
        c.check(g.side(0).units.size() == 2, "Breeding: not on a Zombie");
        g.testPlay(0, 0, 0, 1);
        c.check(g.side(0).units.size() == 3 && g.side(0).units.get(2).card == TradingCard.COW && g.side(0).units.get(2).hp == 4, "Breeding: a fresh Cow beside it (4 hearts)");
        g = table(List.of(), List.of(TradingCard.BREEDING));
        for (int i = 0; i < 5; i++) put(g, 0, TradingCard.PIG);
        g.testPlay(0, 0, 0, 0);
        c.check(g.side(0).units.size() == 5 && g.side(0).hand.size() == 1, "Breeding: not with a full row");
    }

    // The Epics added 2026-12-13, rule by rule (the Lost Miner's every case, the Endless Minecart, Herobrine's Shadow,
    // Warden's Heartbeat, the Ghast Mother, the Volcano, Raging Charles)
    private static void newEpics(GameTests.Checks c) {
        TradingCard Z = TradingCard.ZOMBIE, S = TradingCard.SKELETON, CR = TradingCard.CREEPER, MINER = TradingCard.LOST_MINER;

        // ── the Lost Miner: 3 cards, play one, draw one, discard one ──
        CardGame g = table(List.of(TradingCard.PIG, CR, S, Z), List.of(MINER));
        g.testPlay(0, 0, 0, -1);
        CardGame.Pick pick = g.testPick();
        c.check(pick != null && pick.kind() == CardGame.PICK_MINER && pick.cards().equals(List.of(Z, S, CR)), "Lost Miner: a pick of the top 3 cards, in order (" + (pick == null ? "none" : pick.cards()) + ")");
        c.check(g.side(0).deck.equals(List.of(TradingCard.PIG)), "Lost Miner: the 3 leave the deck at once (the rest stays)");
        g.testPlay(0, 0, 0, -1);
        g.testAttack(0, 0, -1);
        c.check(g.testPick() == pick, "Lost Miner: nothing else can be done while the pick waits");
        g.testChoose(0, 1, 1);
        c.check(g.testPick() == pick, "Lost Miner: playing and drawing the same card is refused");
        g.testChoose(0, 3, 0);
        g.testChoose(0, -1, 0);
        g.testChoose(1, 0, 1);
        c.check(g.testPick() == pick, "Lost Miner: out-of-range picks, and the other side's, are refused");
        g.testChoose(0, 1, 2);
        c.check(g.testPick() == null, "Lost Miner: a right pick goes through");
        c.check(onTable(g, 0, S) && onTable(g, 0, MINER) && g.side(0).units.size() == 2, "Lost Miner: the PLAY card (Skeleton) is on the table beside him");
        c.check(g.side(0).hand.equals(List.of(CR)), "Lost Miner: the DRAW card (Creeper) is in the hand");
        c.check(!onTable(g, 0, Z) && count(g.side(0).hand, Z) == 0 && count(g.side(0).deck, Z) == 0, "Lost Miner: the third (Zombie) is discarded");
        c.check(g.side(0).nether == CardGame.MAX_NETHER - MINER.cost, "Lost Miner: the PLAY card is free (only the Miner's 7 paid)");
        c.check(g.testBroken() == null, "Lost Miner: the table's fine after (" + g.testBroken() + ")");

        // 2 cards left: play one, the other's drawn (b ignored)
        g = table(List.of(S, Z), List.of(MINER));
        g.testPlay(0, 0, 0, -1);
        c.check(g.testPick() != null && g.testPick().cards().size() == 2, "Lost Miner, 2 left: a pick of 2");
        g.testChoose(0, 1, 1);
        c.check(g.testPick() == null && onTable(g, 0, S) && g.side(0).hand.equals(List.of(Z)), "Lost Miner, 2 left: one played, the other drawn");
        // 1 card left: played, no pick
        g = table(List.of(S), List.of(MINER));
        g.testPlay(0, 0, 0, -1);
        c.check(g.testPick() == null && onTable(g, 0, S), "Lost Miner, 1 left: it's played at once, no pick");
        // none left: nothing, no fatigue
        g = table(List.of(), List.of(MINER));
        g.testPlay(0, 0, 0, -1);
        c.check(g.testPick() == null && g.side(0).life == CardGame.START_HP && g.side(0).units.size() == 1, "Lost Miner, empty deck: nothing happens (no pick, no damage)");

        // a full row: the PLAY unit goes to the hand instead
        g = table(List.of(CR, S, Z), List.of(MINER));
        for (int i = 0; i < 4; i++) g.side(0).units.add(new CardGame.Unit(TradingCard.COW));
        g.testPlay(0, 0, 4, -1);
        g.testChoose(0, 0, 1);
        c.check(g.testPick() == null && !onTable(g, 0, Z) && g.side(0).hand.contains(Z) && g.side(0).hand.contains(S), "Lost Miner, row full: the PLAY unit goes to the hand");
        c.check(g.testBroken() == null, "Lost Miner, row full: the table's fine (" + g.testBroken() + ")");

        // an item: into the free item spot
        g = table(List.of(CR, S, TradingCard.TNT), List.of(MINER));
        g.testPlay(0, 0, 0, -1);
        g.testChoose(0, 0, 1);
        c.check(g.side(0).items[0] != null && g.side(0).items[0].card == TradingCard.TNT, "Lost Miner: a PLAY item goes in the free item spot");

        // a spell needing a target, with 2 enemies: a target pick; a wrong target refused; then it's cast
        g = table(List.of(CR, S, TradingCard.MACE_SLAM), List.of(MINER));
        g.side(1).units.add(new CardGame.Unit(TradingCard.COW));
        g.side(1).units.add(new CardGame.Unit(TradingCard.PIG));
        g.testPlay(0, 0, 0, -1);
        g.testChoose(0, 0, 1);
        pick = g.testPick();
        c.check(pick != null && pick.kind() == CardGame.PICK_TARGET && pick.cards().getFirst() == TradingCard.MACE_SLAM, "Lost Miner: a spell with a target asks for its target");
        g.testChoose(0, 0, 0);
        c.check(g.testPick() == pick, "Lost Miner: a target the spell can't take (your own unit) is refused");
        g.testChoose(0, 1, 1);
        c.check(g.testPick() == null && g.side(1).units.size() == 1 && g.side(1).units.getFirst().card == TradingCard.COW, "Lost Miner: the free Mace Slam destroys the picked unit (Pig)");
        // ...with no target at all: to the hand
        g = table(List.of(CR, S, TradingCard.MACE_SLAM), List.of(MINER));
        g.testPlay(0, 0, 0, -1);
        g.testChoose(0, 0, 1);
        c.check(g.testPick() == null && g.side(0).hand.contains(TradingCard.MACE_SLAM), "Lost Miner: a spell with nothing to hit goes to the hand");

        // the clock runs out mid-pick: picked at random, nothing lost or doubled, the turn moves on
        for (int n = 0; n < 40; n++) {
            g = table(List.of(CR, S, Z), List.of(MINER));
            g.testPlay(0, 0, 0, -1);
            g.testEndTurn(0);
            int seen = count(g.side(0).hand, CR) + count(g.side(0).hand, S) + count(g.side(0).hand, Z);
            int played = (onTable(g, 0, CR) ? 1 : 0) + (onTable(g, 0, S) ? 1 : 0) + (onTable(g, 0, Z) ? 1 : 0);
            if (g.testPick() != null || seen != 1 || played != 1 || g.testCurrent() != 1 || g.testBroken() != null) {
                c.fail("Lost Miner, out of time: picked at random (pick " + g.testPick() + ", drawn " + seen + ", played " + played + ", turn " + g.testCurrent() + ", " + g.testBroken() + ")");
                break;
            }
            if (n == 39) c.check(true, "Lost Miner, out of time (40 tries): one played, one drawn, one discarded, the turn passes");
        }
        // two Miners in a row (the second picked for free): both picks come, in turn
        g = table(List.of(CR, S, Z, CR, S, MINER), List.of(MINER));
        g.testPlay(0, 0, 0, -1);
        g.testChoose(0, 0, 1);
        pick = g.testPick();
        c.check(pick != null && pick.kind() == CardGame.PICK_MINER && pick.cards().equals(List.of(Z, S, CR)), "Lost Miner playing a Lost Miner: its own dig comes next");
        g.testChoose(0, 0, 1);
        c.check(g.testPick() == null && g.side(0).units.size() == 3 && g.testBroken() == null, "Lost Miner playing a Lost Miner: both done, 3 on the table");
        // Shellby's (side 1 picks at once): never left waiting
        g = CardGame.testGame();
        g.side(1).deck.addAll(List.of(CR, S, Z));
        g.side(1).hand.add(MINER);
        g.testEndTurn(0);
        g.testPlay(1, 0, 0, -1);
        c.check(g.testPick() == null && g.side(1).units.size() == 2 && g.side(1).hand.size() == 1 + 1, "Lost Miner (picking at once): done straight away");

        // ── the Endless Minecart: 3 different random units each of your turns, keep one; 3 turns ──
        g = table(List.of(), List.of(TradingCard.ENDLESS_MINECART));
        g.testPlay(0, 0, 0, 0);
        int kept = 0;
        for (int turn = 0; turn < 3; turn++) {
            g.testEndTurn(0);
            g.testEndTurn(1);
            pick = g.testPick();
            boolean ok = pick != null && pick.kind() == CardGame.PICK_CART && pick.cards().size() == 3 && pick.cards().stream().distinct().count() == 3
                && pick.cards().stream().allMatch(t -> t.isUnit() && !t.isToken());
            if (!ok) {
                c.fail("Endless Minecart: turn " + (turn + 1) + " brings 3 different units (" + pick + ")");
                break;
            }
            TradingCard want = pick.cards().get(2);
            g.testChoose(0, 2, 0);
            if (g.side(0).hand.contains(want)) kept++;
        }
        c.check(kept == 3, "Endless Minecart: 3 turns, 3 units kept (" + kept + ")");
        c.check(g.side(0).items[0] == null, "Endless Minecart: gone after its 3 turns");

        // ── Herobrine's Shadow: the other side's last spell ──
        g = table(List.of(), List.of(TradingCard.HEROBRINES_SHADOW));
        g.side(1).units.add(new CardGame.Unit(TradingCard.COW));
        g.testPlay(0, 0, 1, 0);
        c.check(g.side(0).hand.size() == 1, "Herobrine's Shadow: can't be played before the other side casts a spell");
        g.testEndTurn(0);
        g.side(1).hand.add(TradingCard.SPLASH_POTION_OF_HARMING);
        g.side(0).units.add(new CardGame.Unit(TradingCard.IRON_GOLEM));
        g.testPlay(1, 0, 0, 0);
        g.testEndTurn(1);
        int hp = g.side(1).units.getFirst().hp;
        g.testPlay(0, 0, 1, 0);
        c.check(g.side(0).hand.isEmpty() && (g.side(1).units.isEmpty() || g.side(1).units.getFirst().hp < hp), "Herobrine's Shadow: cast as the Splash Potion of Harming, on its target");

        // ── Warden's Heartbeat: only after 2+ cards; their strongest ──
        g = table(List.of(), List.of(TradingCard.WARDENS_HEARTBEAT));
        g.side(1).units.add(new CardGame.Unit(TradingCard.COW));
        g.side(1).units.add(new CardGame.Unit(TradingCard.IRON_GOLEM));
        g.testPlayedLastTurn(1, 1);
        g.testPlay(0, 0, -1, -1);
        c.check(g.side(0).hand.size() == 1, "Warden's Heartbeat: not after only 1 card");
        g.testPlayedLastTurn(1, 2);
        g.testPlay(0, 0, -1, -1);
        c.check(g.side(0).hand.isEmpty() && g.side(1).units.size() == 1 && g.side(1).units.getFirst().card == TradingCard.COW, "Warden's Heartbeat: after 2 cards, the strongest (Iron Golem) is destroyed");

        // ── the Ghast Mother: only Ranged reach her, double damage ──
        g = CardGame.testGame();
        g.side(1).units.add(new CardGame.Unit(TradingCard.GHAST_MOTHER));
        CardGame.Unit melee = new CardGame.Unit(TradingCard.IRON_GOLEM), archer = new CardGame.Unit(TradingCard.SKELETON);
        melee.ready = archer.ready = true;
        g.side(0).units.add(melee);
        g.side(0).units.add(archer);
        g.testAttack(0, 0, 0);
        c.check(g.side(1).units.getFirst().hp == 10 && melee.ready, "Ghast Mother: a melee unit can't attack her");
        g.testAttack(0, 1, 0);
        c.check(g.side(1).units.getFirst().hp == 10 - archer.atk * 2, "Ghast Mother: a Ranged unit deals her double (" + g.side(1).units.getFirst().hp + ")");

        // ── the Volcano: 1 at the end of the turn it's played, 1 the next, then 4 at the start of the third ──
        g = table(List.of(), List.of(TradingCard.VOLCANO));
        g.testPlay(0, 0, 0, 0);
        g.side(0).units.add(new CardGame.Unit(TradingCard.UNBROKEN_OAK));
        g.side(1).units.add(new CardGame.Unit(TradingCard.PARCHED_COLOSSUS));
        int[] oak = new int[3];
        g.testEndTurn(0);
        oak[0] = g.side(0).units.getFirst().hp;
        g.testEndTurn(1);
        g.testEndTurn(0);
        oak[1] = g.side(0).units.getFirst().hp;
        c.check(g.side(0).items[0] != null, "Volcano: still standing after 2 of its owner's turns");
        g.testEndTurn(1);
        oak[2] = g.side(0).units.isEmpty() ? -1 : g.side(0).units.getFirst().hp;
        c.check(oak[0] == 9 && oak[1] == 8 && oak[2] == 4, "Volcano: 1 at the end of the turn, 1 the next, then 4 at the start of the third (the Oak: " + oak[0] + ", " + oak[1] + ", " + oak[2] + ")");
        c.check(g.side(0).items[0] == null && g.side(1).units.getFirst().hp == 13 - 6, "Volcano: gone, and it hit the other side too");

        // ── Raging Charles: a kill, a spell ──
        g = CardGame.testGame();
        CardGame.Unit charles = new CardGame.Unit(TradingCard.RAGING_CHARLES);
        charles.ready = true;
        g.side(0).units.add(charles);
        g.side(1).units.add(new CardGame.Unit(TradingCard.PIG));
        g.testAttack(0, 0, 0);
        c.check(g.side(0).hand.size() == 1 && g.side(0).hand.getFirst().isSpell(), "Raging Charles: killing a unit gets a random spell (" + g.side(0).hand + ")");

        // the Lucky Card book: Rare-or-better 1.5x as likely in every slot, still 100% in all
        float[] base = {0.70F, 0.20F, 0.08F, 0.015F, 0.005F, 0F}, luck = TradingCard.CardSet.lucky(base, CardItems.LUCKY_CARD_LUCK, CardRarity.RARE.ordinal());
        float sum = 0, high = 0;
        for (int i = 0; i < luck.length; i++) { sum += luck[i]; if (i >= CardRarity.RARE.ordinal()) high += luck[i]; }
        c.check(Math.abs(sum - 1) < 1e-4F && Math.abs(high - 0.15F) < 1e-4F && Math.abs(luck[3] / base[3] - 1.5F) < 1e-3F, "Lucky Card: Rare and better 10% -> 15%, the rest still adds up (sum " + sum + ", Rare+ " + high + ")");
        float[] legend = TradingCard.CardSet.lucky(CardItems.LEGENDARY_ODDS, CardItems.LUCKY_CARD_LUCK, 1);
        c.check(Math.abs(legend[1] + legend[2] - 0.75F) < 1e-4F && Math.abs(legend[0] - 0.25F) < 1e-4F, "Lucky Card: Legendary Pack Epic + Secret 50% -> 75%");
        c.check(TradingCard.CardSet.lucky(base, 1, 2) == base, "no Lucky Card: odds unchanged");
    }

    // Going first or second: Shellby plays both sides, 3000 games under each opening rule. Only reports (always passes):
    // around 50% is fair. Read the numbers in the test log ("FIRST PLAYER").
    private static void firstOdds(GameTests.Checks c) {
        int n = 3000;
        Object[][] rules = {
            {"now: 4 and 4 cards, second +1 Nether and +1 draw turn one", CardGame.START_HAND, CardGame.START_HAND, 1, 1},
            {"4 and 4 cards, second +1 Nether turn one (no extra draw)", CardGame.START_HAND, CardGame.START_HAND, 1, 0},
            {"old: 3 and 4 cards, no bonus", 3, 4, 0, 0},
            {"4 and 4 cards, no bonus", CardGame.START_HAND, CardGame.START_HAND, 0, 0},
        };
        for (Object[] rule : rules) {
            int[] w = CardGame.firstPlayerOdds(n, (Integer) rule[1], (Integer) rule[2], (Integer) rule[3], (Integer) rule[4]);
            int decided = Math.max(1, w[0] + w[1]);
            String line = String.format("FIRST PLAYER wins %.1f%% (%d first, %d second, %d draws) with %s", 100.0 * w[0] / decided, w[0], w[1], w[2], rule[0]);
            com.alexh.capitalism.Capitalism.LOGGER.info(line);
            c.check(true, line);
        }
    }

    // every challenger's deck (Challenger.deck) is a legal one: 32 cards, no art or tokens, MAX_COPIES at most of a card
    private static void decks(GameTests.Checks c) {
        net.minecraft.util.RandomSource r = net.minecraft.util.RandomSource.create();
        for (Challenger foe : Challenger.values()) {
            for (int n = 0; n < 20; n++) {
                List<TradingCard> deck = foe.deck(r);
                Map<TradingCard, Integer> count = new EnumMap<>(TradingCard.class);
                String bad = deck.size() != 32 ? deck.size() + " cards" : null;
                for (TradingCard t : deck) {
                    if (t.isArt() || t.isToken()) bad = "holds " + t;
                    if (count.merge(t, 1, Integer::sum) > CardGame.MAX_COPIES) bad = count.get(t) + " of " + t;
                }
                if (bad != null || n == 19) {
                    c.check(bad == null, foe.title + "'s deck is legal" + (bad == null ? "" : " (" + bad + ")"));
                    break;
                }
            }
        }
    }
}
