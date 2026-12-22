package com.alexh.capitalism.npc;

import com.alexh.capitalism.block.LiquorType;
import com.alexh.capitalism.core.ModItems;
import com.alexh.capitalism.farmer.MeatCut;
import com.alexh.capitalism.occupation.CookMadeFood;
import com.alexh.capitalism.occupation.Job;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.function.Supplier;

// What each job's NPC sells (NPCs.md). Prices here are the FAIR price a real player with the job might ask, in gold
// nuggets (9 = 1 gold); the shop charges economy/NpcPricing.npcPrice of it (+50% NPC markup, minus Emerald discounts).
// Stock is limited (maxStock, shared by everyone) and refills every 20 minutes (NpcStock). Each shop has tabs (sections).
// RULE: NPCs never sell anything with effects (meals or drinks that give an effect when eaten / drunk): those are
// only made by real Cooks and Bartenders, so players still need them. Jobs without stock yet: their NPC just says so.
public final class NpcShops {

    // maxStock: how many there are per restock, shared by everyone (NpcStock); 0 = no limit.
    // cookMade: vanilla food sold as Cook-made (full strength, Gourmet; occupation/CookMadeFood).
    // per: how many come in one purchase (a bundle; fairNuggets and maxStock count bundles).
    // forever: maxStock is all there will ever be, shared by everyone; it never restocks (the Legendary boats).
    public record Offer(Supplier<? extends Item> item, long fairNuggets, int maxStock, boolean cookMade, int per, boolean forever) {
        public Offer(Supplier<? extends Item> item, long fairNuggets, int maxStock, boolean cookMade, int per) {
            this(item, fairNuggets, maxStock, cookMade, per, false);
        }

        public Offer(Supplier<? extends Item> item, long fairNuggets, int maxStock) {
            this(item, fairNuggets, maxStock, false, 1);
        }

        public Offer(Supplier<? extends Item> item, long fairNuggets, int maxStock, boolean cookMade) {
            this(item, fairNuggets, maxStock, cookMade, 1);
        }

        public ItemStack stack() {
            ItemStack stack = new ItemStack(this.item.get(), this.per);
            if (this.cookMade) CookMadeFood.makeCookMade(stack);
            return stack;
        }
    }

    // repairs = the smiths' Repair tab (NpcRepairs): no offers, it lists what you carry that the NPC can fix
    public record Section(String title, List<Offer> offers, boolean repairs) {
        public Section(String title, List<Offer> offers) {
            this(title, offers, false);
        }

        public static Section repairTab() {
            return new Section("Repair", List.of(), true);
        }
    }

    private static final int GOLD = 9;
    // A third of a gold ingot (3 nuggets): Cook prices are counted in these
    private static final int THIRD = GOLD / 3;
    // per restock: 1 of each big meal, 3 of each bite, so nobody can stock up and skip the real Cook for good
    private static final int MEAL_STOCK = 1;
    private static final int BITE_STOCK = 3;
    private static final int COOKED_STOCK = 30;
    // Training Feed: bundles of 5, 8 bundles per restock, 6 nuggets fair (1 gold at the NPC)
    private static final int FEED_PER = 5;
    private static final int FEED_STOCK = 8;
    private static final int FEED_FAIR = 6;
    // Wheat, Raw Beef, Raw Salmon and Seeds for animals: 16 bundles of each per restock
    private static final int ANIMAL_FOOD_STOCK = 16;
    // the Bartender: 3 of each drink, 75 bottles of Purified Water per restock
    private static final int DRINK_STOCK = 3;
    private static final int WATER_STOCK = 75;
    // the smiths: 8 Whetstones per restock, 3 gold each at the NPC
    private static final int WHETSTONE_STOCK = 8;
    private static final int WHETSTONE_FAIR = 2 * GOLD;
    // the Weaponsmith: 8 Bows per restock, 3 gold each at the NPC
    private static final int BOW_STOCK = 8;
    private static final int BOW_FAIR = 2 * GOLD;
    // the Toolsmith: 4 (iron) Scythes per restock for Farmers, 6 gold each at the NPC (scythes are Toolsmith-only to craft)
    private static final int SCYTHE_STOCK = 4;
    private static final int SCYTHE_FAIR = 4 * GOLD;
    // ...and 4 iron Butcher Knives (Farmers cut slabs with them; Toolsmith-only to craft), 4 gold each at the NPC
    private static final int KNIFE_STOCK = 4;
    private static final int KNIFE_FAIR = 3 * GOLD - 3;
    // the Butcher: raw fine cuts by rarity (MeatCut.rarity 0 / 1 / 2): fair nuggets each, how many per restock
    private static final int[] CUT_FAIR = {6, 12, 18};
    private static final int[] CUT_STOCK = {4, 2, 1};

    private NpcShops() {
    }

    // The Boat Master's shop key (npc/BoatMaster; not a job)
    public static final String BOAT_MASTER = "boat_master";
    // The Butcher's shop key (npc/Butcher; not a job)
    public static final String BUTCHER = "butcher";
    // Every shopkeeper who isn't a job's NPC (npc/Shopkeeper)
    public static final List<String> SHOPKEEPERS = List.of(BOAT_MASTER, BUTCHER);

    // Coco's bar in Friendsville, The Coconut Shack (friendsville/IslandNpc; Friendsville.md): tiki ingredients, sold to
    // Bartenders only (IslandNpc checks before opening it). No effects: just ingredients.
    public static final String ISLAND_BAR = "island_bar";
    private static final List<Section> ISLAND_BAR_STOCK = List.of(new Section("Tiki Bar", List.of(
        new Offer(ModItems.ABSINTHE, 18, 16),
        new Offer(ModItems.COCONUT_CREAM, 9, 16),
        new Offer(ModItems.GRENADINE, 9, 16),
        new Offer(ModItems.BLUE_CURACAO, 9, 16)), false),
        // a few plain tiki drinks (no effects), dearer for the island ingredients. Buying one doesn't unlock it in the
        // Bartender's Guide (only making it does)
        new Section("Drinks", List.of(
            new Offer(ModItems.PINA_COLADA, 12, DRINK_STOCK),
            new Offer(ModItems.MAI_TAI, 12, DRINK_STOCK),
            new Offer(ModItems.BAHAMA_MAMA, 12, DRINK_STOCK)), false));

    // Shellby's Card Shop in Friendsville (friendsville/IslandNpc; Friendsville.md > The Card Shop): booster packs of
    // trading cards (cards/TradingCard), for anyone
    // Every set's packs and boxes are listed for everyone; Miner Glory's sell to a player once THEY'VE beaten the first two
    // challengers, End Stone's the last two (cards/CardLadder; greyed out till then: NpcShopMenu.locked)
    public static final String ISLAND_CARDS = "island_cards";
    // a booster box: 12 packs, for 12 packs' price (cards/CardItems.Box). Fair prices in nuggets, x1.5 at Shellby's: a pack
    // costs 5 gold (a box 60), an End Stone pack 6 (a box 72)
    // fair prices (the shop adds 50%): a pack 6 gold, an End Stone pack 7
    private static final long PACK = 36, PACK_END = 42, BOX = PACK * com.alexh.capitalism.cards.CardItems.BOX_PACKS,
        BOX_END = PACK_END * com.alexh.capitalism.cards.CardItems.BOX_PACKS;
    // a day's stock for the whole server (NpcStock.daily: Shellby restocks once a calendar day): 12 packs and 1 box of each set
    private static final List<Section> ISLAND_CARDS_STOCK = List.of(new Section("Booster Packs", List.of(
        new Offer(ModItems.CARD_PACK_BASE, PACK, 12),
        new Offer(ModItems.CARD_BOX_BASE, BOX, 1),
        new Offer(ModItems.CARD_PACK_MINER_GLORY, PACK, 12),
        new Offer(ModItems.CARD_BOX_MINER_GLORY, BOX, 1),
        new Offer(ModItems.CARD_PACK_END_STONE, PACK_END, 12),
        new Offer(ModItems.CARD_BOX_END_STONE, BOX_END, 1)), false),
        new Section("Tables", List.of(
        new Offer(ModItems.CARD_TABLE, 45, 4),
        // the themed tables, cheapest first: a player pays 500 to 2000 gold (fair x 1.5: Shellby is a special NPC, NpcPricing.specialShop)
        new Offer(ModItems.CARD_TABLE_ADVENTURE, 3000, 2),
        new Offer(ModItems.CARD_TABLE_BUMBLEBEE, 4200, 2),
        new Offer(ModItems.CARD_TABLE_COTTAGE, 5100, 2),
        new Offer(ModItems.CARD_TABLE_GROTTO, 6000, 2),
        new Offer(ModItems.CARD_TABLE_TURTLE, 7200, 2),
        new Offer(ModItems.CARD_TABLE_MOSS_MONSTER, 9000, 2),
        new Offer(ModItems.CARD_TABLE_CATHEDRAL, 12000, 2)), false));

    // A shop by its key: a job's id, or a SHOPKEEPERS key
    public static List<Section> sections(String shop) {
        if (BOAT_MASTER.equals(shop)) return BOATS;
        if (ISLAND_BAR.equals(shop)) return ISLAND_BAR_STOCK;
        if (ISLAND_CARDS.equals(shop)) return ISLAND_CARDS_STOCK;
        List<Section> butcher = butcherShop(shop);
        if (butcher != null) return butcher;
        Job job = Job.byId(shop);
        return job == null ? List.of() : sections(job);
    }

    public static List<Offer> all(String shop) {
        return sections(shop).stream().flatMap(section -> section.offers().stream()).toList();
    }

    public static List<Section> sections(Job job) {
        return switch (job) {
            case COOK -> COOK;
            case BARTENDER -> BARTENDER;
            // bows are Weaponsmith-only to craft, so his NPC sells them (3 gold at the NPC)
            case WEAPONSMITH -> smith(ModItems.WHETSTONE, new Offer(() -> Items.BOW, BOW_FAIR, BOW_STOCK));
            // scythes and butcher knives are Toolsmith-only to craft, so his NPC sells the iron ones (6 and 4 gold at the NPC)
            case TOOLSMITH -> smith(ModItems.PICKAXE_WHETSTONE, new Offer(ModItems.SCYTHE, SCYTHE_FAIR, SCYTHE_STOCK),
                new Offer(ModItems.IRON_BUTCHER_KNIFE, KNIFE_FAIR, KNIFE_STOCK));
            case ARMORSMITH -> smith(ModItems.ARMOR_WHETSTONE);
            default -> List.of();
        };
    }

    // ── The Cook: big Oven meals for a lot of gold, smaller Gourmet bites and Cook-made cooked food for a little. ──
    private static final List<Section> COOK = List.of(
        new Section("Meals", List.of(
            new Offer(ModItems.GOLDEN_GLAZED_FEAST, 16 * THIRD, MEAL_STOCK), // 8 gold at the NPC
            new Offer(ModItems.STUFFED_PUMPKIN, 12 * THIRD, MEAL_STOCK),
            new Offer(ModItems.LAMB_CHOPS, 10 * THIRD, MEAL_STOCK),
            new Offer(ModItems.CHICKEN_POT_PIE, 10 * THIRD, MEAL_STOCK),
            new Offer(ModItems.SEAFOOD_CHOWDER, 8 * THIRD, MEAL_STOCK))),
        new Section("Bites", List.of(
            new Offer(ModItems.BEEF_SKEWER, 4 * THIRD, BITE_STOCK),
            new Offer(ModItems.CHICKEN_SKEWER, 3 * THIRD, BITE_STOCK),
            new Offer(ModItems.VEGETABLE_ROLL, 3 * THIRD, BITE_STOCK),
            new Offer(ModItems.FRUIT_SALAD, 3 * THIRD, BITE_STOCK),
            new Offer(ModItems.SALMON_NIGIRI, 2 * THIRD, BITE_STOCK),
            new Offer(ModItems.COD_NIGIRI, 2 * THIRD, BITE_STOCK),
            new Offer(ModItems.KELP_ROLL, 2 * THIRD, BITE_STOCK))),
        // ordinary food a Cook cooked: full strength, Gourmet (a real Cook's cooking beats everyone else's)
        // (NPC price after the +50%: 3 nuggets for Steak / Cooked Porkchop, 2 for the rest)
        new Section("Cooked", List.of(
            cooked(Items.COOKED_BEEF, 2),
            cooked(Items.COOKED_PORKCHOP, 2),
            cooked(Items.COOKED_CHICKEN, 1),
            cooked(Items.COOKED_MUTTON, 1),
            cooked(Items.COOKED_SALMON, 1),
            cooked(Items.COOKED_COD, 1),
            cooked(Items.BAKED_POTATO, 1))),
        // for Pet Trainers: Training Feed (5 a bundle: 1 gold at the NPC) and plain animal food (raw, not Cook-made, none
        // with effects; Wheat 6 nuggets for 4, Seeds 2 nuggets a bundle, Raw Beef and Salmon 3 nuggets each at the NPC)
        new Section("Pets", List.of(
            new Offer(ModItems.TRAINING_FEED, FEED_FAIR, FEED_STOCK, false, FEED_PER),
            new Offer(() -> Items.WHEAT, 4, ANIMAL_FOOD_STOCK, false, 4),    // 4 for 6 nuggets: never under the Banker's 1 per 2
            new Offer(() -> Items.BEEF, 2, ANIMAL_FOOD_STOCK, false, 1),     // raw, not Cook-made: 3 nuggets at the NPC
            new Offer(() -> Items.SALMON, 2, ANIMAL_FOOD_STOCK, false, 1),   // 3 nuggets
            new Offer(() -> Items.WHEAT_SEEDS, 1, ANIMAL_FOOD_STOCK, false, 8))));

    // ── The Bartender: ordinary cocktails, shots and wine (none with effects), and Purified Water by the bottle. NPC prices after the +50% in the comments. ──
    private static final List<Section> BARTENDER = List.of(
        new Section("Cocktails", List.of(
            new Offer(ModItems.CLASSIC_OLD_FASHIONED, 9, DRINK_STOCK),         // 1 gold 5 nuggets each
            new Offer(ModItems.WHISKEY_SOUR, 9, DRINK_STOCK),
            new Offer(ModItems.WATERMELON_BREEZE, 9, DRINK_STOCK),
            new Offer(ModItems.SANGRIA_PITCHER, 9, DRINK_STOCK),
            new Offer(ModItems.TROPICAL_KELP_COOLER, 9, DRINK_STOCK),
            new Offer(ModItems.WHITE_WINE_SPRITZER, 9, DRINK_STOCK),
            new Offer(ModItems.BEETROOT_VELVET_SOUR, 9, DRINK_STOCK),
            new Offer(ModItems.MARGARITA, 9, DRINK_STOCK),
            new Offer(ModItems.BERRY_DAIQUIRI, 9, DRINK_STOCK),
            new Offer(ModItems.COSMOPOLITAN, 9, DRINK_STOCK),
            new Offer(ModItems.TEQUILA_SUNRISE, 9, DRINK_STOCK),
            new Offer(ModItems.MOSCOW_MULE, 9, DRINK_STOCK),
            new Offer(ModItems.RUM_PUNCH, 9, DRINK_STOCK),
            new Offer(ModItems.ROSE_SPRITZ, 9, DRINK_STOCK),
            new Offer(ModItems.PUMPKIN_SPICE_FLIP, 9, DRINK_STOCK))),
        new Section("Shots", List.of(
            new Offer(ModItems.SHOTS.get(LiquorType.TEQUILA), 6, DRINK_STOCK), // 1 gold each
            new Offer(ModItems.SHOTS.get(LiquorType.VODKA), 6, DRINK_STOCK),
            new Offer(ModItems.SHOTS.get(LiquorType.RUM), 6, DRINK_STOCK),
            new Offer(ModItems.SHOTS.get(LiquorType.WHISKEY), 6, DRINK_STOCK),
            new Offer(ModItems.GLASS_OF_RED_WINE, 6, DRINK_STOCK),
            new Offer(ModItems.GLASS_OF_WHITE_WINE, 6, DRINK_STOCK),
            new Offer(ModItems.BEET_NIGHTCAP, 9, DRINK_STOCK))),               // 1 gold 5 nuggets
        new Section("Water", List.of(
            new Offer(ModItems.PURIFIED_WATER, 1, WATER_STOCK))));             // 2 nuggets a bottle

    // ── The Boat Master (Boats.md): ordinary boats for next to nothing, and the Premium boats: luxuries for players
    // with gold to burn. Boats have no stock limit; each Premium boat has a few per restock. NPC prices in the
    // comments (after the +50%). ──
    private static final long BOAT_FAIR = 2;          // 3 nuggets at the NPC
    private static final long CHEST_BOAT_FAIR = 4;    // 6 nuggets
    private static final int PREMIUM_STOCK = 2;
    public static final int LEGENDARY_STOCK = 2;
    private static final List<Section> BOATS = List.of(
        new Section("Boats", List.of(
            boat(Items.OAK_BOAT), boat(Items.SPRUCE_BOAT), boat(Items.BIRCH_BOAT), boat(Items.JUNGLE_BOAT),
            boat(Items.ACACIA_BOAT), boat(Items.DARK_OAK_BOAT), boat(Items.MANGROVE_BOAT))),
        new Section("More Boats", List.of(
            boat(Items.CHERRY_BOAT), boat(Items.PALE_OAK_BOAT), boat(Items.BAMBOO_RAFT),
            new Offer(() -> Items.OAK_CHEST_BOAT, CHEST_BOAT_FAIR, 0),
            new Offer(() -> Items.SPRUCE_CHEST_BOAT, CHEST_BOAT_FAIR, 0),
            new Offer(() -> Items.BAMBOO_CHEST_RAFT, CHEST_BOAT_FAIR, 0))),
        new Section("Premium", List.of(
            premium(ModItems.CASTAWAY_TUB, 50),
            premium(ModItems.SPEEDBOAT, 100),
            premium(ModItems.SWAMP_RAFT, 150),
            premium(ModItems.YACHT, 300))),
        new Section("Legendary", List.of(
            legendary(ModItems.STEAMBOAT, 350),
            legendary(ModItems.LONGSHIP, 400),
            legendary(ModItems.PADDLEWHEELER, 450),
            legendary(ModItems.PIRATE_SHIP, 500),
            legendary(ModItems.TEAPOT, 550))),
        new Section("Legendary II", List.of(
            legendary(ModItems.GHOST_SHIP, 666),
            legendary(ModItems.SUBMERSIBLE, 750),
            legendary(ModItems.FAIRY_BOAT, 800),
            legendary(ModItems.LEVIATHAN, 900))));

    // a Premium boat that costs this many gold at the NPC (its fair price is two thirds of that: the NPC adds 50%)
    // a Legendary boat: LEGENDARY_STOCK of each, ever, shared by everyone on the server; they never restock
    private static Offer legendary(Supplier<? extends Item> boat, int npcGold) {
        return new Offer(boat, npcGold * 9L * 2 / 3, LEGENDARY_STOCK, false, 1, true);
    }

    private static Offer premium(Supplier<? extends Item> boat, int npcGold) {
        return new Offer(boat, npcGold * 9L * 2 / 3, PREMIUM_STOCK);
    }

    private static Offer boat(Item item) {
        return new Offer(() -> item, BOAT_FAIR, 0);
    }

    // ── The Butcher (npc/Butcher): raw fine cuts so Cooks can make the cut meals without a Farmer. Only CUTS_A_DAY
    // random cuts each day he's in town (Butcher.todaysCuts), in one Cuts tab. His menu's shop key is "butcher:<mask>"
    // (bit i = MeatCut i), so the client shows the same cuts and NpcStock keeps that day's stock apart; plain "butcher"
    // is every cut (the bank's price check). NPC prices after the +50%: 1 gold for a common cut, 2 for a better one, 3
    // for a rare one. ──
    public static final int CUTS_A_DAY = 4;
    private static final java.util.Map<Integer, List<Section>> BUTCHER_SHOPS = new java.util.concurrent.ConcurrentHashMap<>();

    // The Butcher's shop key for these cuts
    public static String butcherKey(int mask) {
        return BUTCHER + ":" + mask;
    }

    private static @org.jspecify.annotations.Nullable List<Section> butcherShop(String shop) {
        int mask;
        if (BUTCHER.equals(shop)) {
            mask = (1 << MeatCut.values().length) - 1;
        } else if (shop.startsWith(BUTCHER + ":")) {
            try {
                mask = Integer.parseInt(shop.substring(BUTCHER.length() + 1));
            } catch (NumberFormatException e) {
                return List.of();
            }
        } else {
            return null;
        }
        return BUTCHER_SHOPS.computeIfAbsent(mask, m -> {
            List<Offer> offers = new java.util.ArrayList<>();
            for (MeatCut cut : MeatCut.values()) {
                if ((m & (1 << cut.ordinal())) != 0) {
                    offers.add(new Offer(() -> ModItems.MEAT_CUTS.get(cut).get(), CUT_FAIR[cut.rarity], CUT_STOCK[cut.rarity]));
                }
            }
            return List.of(new Section("Cuts", List.copyOf(offers)));
        });
    }

    // ── The smiths: a Repair tab (NpcRepairs), their Whetstone, and any extra goods (the Weaponsmith's Bow). ──
    private static List<Section> smith(Supplier<? extends Item> whetstone, Offer... extra) {
        List<Offer> shop = new java.util.ArrayList<>();
        shop.add(new Offer(whetstone, WHETSTONE_FAIR, WHETSTONE_STOCK));
        shop.addAll(List.of(extra));
        return List.of(Section.repairTab(), new Section("Shop", List.copyOf(shop)));
    }

    // A Cook-made vanilla food, fairNuggets each, COOKED_STOCK per restock
    private static Offer cooked(Item item, long fairNuggets) {
        return new Offer(() -> item, fairNuggets, COOKED_STOCK, true);
    }

    // Every offer of a job, in one list (the order the menu's buy buttons count in)
    public static List<Offer> all(Job job) {
        return sections(job).stream().flatMap(section -> section.offers().stream()).toList();
    }
}
