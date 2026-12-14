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
    }

    private CardTests() {
    }

    public static void init() {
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
