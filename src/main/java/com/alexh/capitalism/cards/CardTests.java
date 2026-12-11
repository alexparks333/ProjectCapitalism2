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
