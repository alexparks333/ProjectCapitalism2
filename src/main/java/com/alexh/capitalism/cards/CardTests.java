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
