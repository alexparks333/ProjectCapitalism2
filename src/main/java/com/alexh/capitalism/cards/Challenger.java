package com.alexh.capitalism.cards;

import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static com.alexh.capitalism.cards.TradingCard.*;

// Who you play the card game against (Friendsville.md > The Challengers): Shellby at any Card Table, or one of the four
// challengers who sit at the tables in his shop, each harder than the last (CardLadder: beat them in order; the first
// two unlock Miner Glory packs, the last two End Stone). Shared with the screen (CardGamePacket.FOE: its ordinal).
public enum Challenger {
    SHELLBY("shellby", "Shellby", ""),
    BOBBY("bobby", "Booster Bobby", "Rips packs all day and plays whatever he pulls."),
    HOLLY("holly", "Holo Holly", "Only plays the shiny ones. Her deck is full of Rares."),
    NIGEL("nigel", "Netdeck Nigel", "Copied his deck off the top players. Knows every combo."),
    SLEEVES("sleeves", "Grandmaster Sleeves", "Triple-sleeved, never lost a tournament. The best on the island.");

    public final String id;
    public final String title;
    public final String blurb;

    Challenger(String id, String title, String blurb) {
        this.id = id;
        this.title = title;
        this.blurb = blurb;
    }

    // its place on the ladder: 1 to 4 (Shellby: 0, not on it)
    public int tier() {
        return this.ordinal();
    }

    // its 32-card deck (no more than CardGame.MAX_COPIES of a card)
    List<TradingCard> deck(RandomSource random) {
        return switch (this) {
            // the deck Shellby's always played: eight Base Set packs
            case SHELLBY, BOBBY -> packs(random);
            // Base Set, heavy on Rares and Epics: 14 Commons and Uncommons, 14 Rares, 4 Epics
            case HOLLY -> {
                List<TradingCard> out = new ArrayList<>();
                Map<TradingCard, Integer> n = new EnumMap<>(TradingCard.class);
                pick(out, n, random, c -> c.rarity() == CardRarity.COMMON || c.rarity() == CardRarity.UNCOMMON, 14);
                pick(out, n, random, c -> c.rarity() == CardRarity.RARE, 14);
                pick(out, n, random, c -> c.rarity() == CardRarity.EPIC, 4);
                yield out;
            }
            // a tuned Base Set and Miner Glory deck: a low curve, Ranged units, Poison, removal
            case NIGEL -> List.of(
                SPIDER, SPIDER, SILVERFISH, SILVERFISH,
                ZOMBIE, ZOMBIE, SKELETON, SKELETON, CAVE_SPIDER, CAVE_SPIDER, SPLASH_POTION_OF_HARMING, SPLASH_POTION_OF_HARMING,
                DROWNED, DROWNED, PIGLIN, PIGLIN, GOAT, GOAT, BOGGED, BOGGED,
                ENDERMAN, ENDERMAN, BLAZE, BLAZE, WITCH, PIGLIN_BRUTE, SPIDER_JOCKEY,
                MAGMA_CUBE, BREEZE, GUARDIAN,
                IRON_GOLEM, HOGLIN);
            // the best of all three sets: mostly ONE of each good card, a steady curve of Commons and Uncommons, 10 Rares
            // (3 of them Efficiency Pickaxes) and 7 Epics (2 Pigbats, Chad-Steve)
            case SLEEVES -> List.of(
                SPIDER, SPIDER, SKELETON, SKELETON, CAVE_SPIDER, SPLASH_POTION_OF_HARMING, SPLASH_POTION_OF_HARMING,
                ZOMBIE, PIGLIN, PIGLIN, GOAT, DROWNED, ENDERMAN, ENDERMAN, WITCH,
                VAMPIRE_BAT, WITHER_SKELETON, EVOKER, PIGLIN_BRUTE, SPIDER_JOCKEY, BREEZE, WARDEN,
                EFFICIENCY_PICKAXE, EFFICIENCY_PICKAXE, EFFICIENCY_PICKAXE,
                PIGBAT, PIGBAT, BRAWLER, THE_WITHER, HEROBRINE, STEVE, ENDER_DRAGON);
        };
    }

    // Shellby's packs: Base Set, up to 32 cards, MAX_COPIES at most
    private static List<TradingCard> packs(RandomSource random) {
        List<TradingCard> out = new ArrayList<>();
        Map<TradingCard, Integer> n = new EnumMap<>(TradingCard.class);
        for (int i = 0; i < 40 && out.size() < 32; i++) {
            for (TradingCard c : CardSet.BASE.roll(random)) {
                if (c.isArt() || out.size() >= 32 || n.getOrDefault(c, 0) >= CardGame.MAX_COPIES) continue;
                n.merge(c, 1, Integer::sum);
                out.add(c);
            }
        }
        return out;
    }

    // `count` random Base Set cards that fit `what`, MAX_COPIES at most
    private static void pick(List<TradingCard> out, Map<TradingCard, Integer> n, RandomSource random, java.util.function.Predicate<TradingCard> what, int count) {
        List<TradingCard> pool = new ArrayList<>();
        for (TradingCard c : CardSet.BASE.cards()) if (!c.isArt() && !c.isToken() && what.test(c)) pool.add(c);
        for (int k = 0, tries = 0; k < count && tries < 500 && !pool.isEmpty(); tries++) {
            TradingCard c = pool.get(random.nextInt(pool.size()));
            if (n.getOrDefault(c, 0) >= CardGame.MAX_COPIES) continue;
            n.merge(c, 1, Integer::sum);
            out.add(c);
            k++;
        }
    }
}
