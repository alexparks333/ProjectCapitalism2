package com.alexh.capitalism.orders;

import com.alexh.capitalism.economy.BankerEvents;
import com.alexh.capitalism.economy.NpcPricing;
import com.alexh.capitalism.npc.NpcShops;
import com.alexh.capitalism.occupation.Job;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Everything Friendsville might order on the Order Board (OrderBoard.md), one line each. An entry: what (an item id, or
// "xp" for levels of experience), how many (min-max), which job makes it (null: anyone can get it; a job's order only goes
// up if someone online has that job), what kind of thing it is (the reason lines and the Big Order shops go by it) and
// its pay per item in nuggets: `each` set by hand, or 0 to work it out (OrderCatalogue.each):
//   2x what the Banker pays, or 1.25x the fair price an NPC shop sells it for, whichever is more; never more than the
//   lowest price any NPC sells it for (so buying from an NPC to fill an order never pays).
public final class OrderCatalogue {

    private OrderCatalogue() {
    }

    public static final String XP = "xp";

    // what kind of thing: why they want it, and which Friendsville shop puts in Big Orders for it
    public enum Kind {
        CROPS("Green Thumb Farm Supply", "for the harvest supper", "to plant the east field", "the goats got into my garden", "for the county fair"),
        MEAT("Mitchell's Butcher Shop", "for the Sunday roast", "the smokehouse is empty", "for the church barbecue", "my boys eat like wolves"),
        MEALS("Granny Pearl's Kitchen", "for the town picnic", "I can't cook to save my life", "for the night shift at the mill", "my mother-in-law is visiting"),
        DRINKS("The Tipsy Toad", "for the tavern's anniversary", "big wedding this weekend", "card night at my place", "to calm my nerves"),
        BOOKS("Friendsville Library", "for the library's new shelf", "my grandson wants to learn", "the school is short of books", "to read by the fire"),
        FASHION("Bloom & Co. Boutique", "for my daughter's birthday", "for the spring dance", "mine fell apart", "to impress the neighbors"),
        PETS("Paws & Claws Pet Parlor", "for my new puppy", "my old cat needs it", "for the pet show", "the parrot won't behave"),
        GEAR("The Rusty Anvil", "my old one finally snapped", "for the new town guard", "my son starts at the mine", "for the long road ahead"),
        HUNTING("Hartley's Hunting Lodge", "for the hunting season", "for the archery contest", "the wolves are getting bold", "to stock the lodge"),
        MONSTER("Hartley's Hunting Lodge", "for the alchemist", "for a science project", "don't ask what it's for", "for my collection"),
        MATERIALS("Friendsville Builders Co.", "for the new schoolhouse", "to fix the bridge", "the barn roof caved in", "for the clock tower"),
        XP("Friendsville Library", "for the old enchanting table", "to help the wizard next door", "the school's enchanting class", "don't ask");

        public final String shop;
        public final List<String> reasons;

        Kind(String shop, String... reasons) {
            this.shop = shop;
            this.reasons = List.of(reasons);
        }
    }

    // `key` = the item id (or "xp"); each = nuggets per item (0: worked out)
    public record Entry(String key, int min, int max, @Nullable Job job, Kind kind, int each) {
        public @Nullable Item item() {
            if (this.key.equals(XP)) return null;
            Identifier id = Identifier.tryParse(this.key);
            return id == null || !BuiltInRegistries.ITEM.containsKey(id) ? null : BuiltInRegistries.ITEM.getValue(id);
        }

        // something an order can ask for: XP, or an item the game has
        public boolean real() {
            return this.key.equals(XP) || this.item() != null;
        }
    }

    private static final List<Entry> ALL = build();

    public static List<Entry> all() {
        return ALL;
    }

    public static @Nullable Entry byKey(String key) {
        for (Entry e : ALL) if (e.key.equals(key)) return e;
        return null;
    }

    private static List<Entry> build() {
        List<Entry> out = new ArrayList<>();
        // ── anyone: crops, monster parts, materials, XP ──
        for (String crop : List.of("wheat", "carrot", "potato", "beetroot", "sugar_cane", "pumpkin", "melon_slice", "cocoa_beans", "sweet_berries", "apple"))
            out.add(new Entry("minecraft:" + crop, crop.equals("pumpkin") || crop.equals("apple") ? 16 : 32, crop.equals("pumpkin") || crop.equals("apple") ? 32 : 64, null, Kind.CROPS, 0));
        for (String seed : List.of("wheat_seeds", "beetroot_seeds", "pumpkin_seeds", "melon_seeds"))
            out.add(new Entry("minecraft:" + seed, 32, 64, null, Kind.CROPS, 0));
        out.add(new Entry("minecraft:bread", 16, 32, null, Kind.MEALS, 0));
        out.add(new Entry("minecraft:hay_block", 4, 12, null, Kind.CROPS, 0));
        for (String meat : List.of("beef", "porkchop", "mutton", "chicken"))
            out.add(new Entry("minecraft:" + meat, 16, 32, null, Kind.MEAT, 0));
        out.add(new Entry("minecraft:leather", 8, 24, null, Kind.MEAT, 0));
        out.add(new Entry("minecraft:white_wool", 16, 32, null, Kind.MATERIALS, 0));
        for (String part : List.of("bone", "string", "rotten_flesh", "spider_eye", "gunpowder"))
            out.add(new Entry("minecraft:" + part, 16, 32, null, Kind.MONSTER, 0));
        out.add(new Entry("minecraft:ender_pearl", 2, 6, null, Kind.MONSTER, 0));
        out.add(new Entry("minecraft:blaze_rod", 2, 6, null, Kind.MONSTER, 0));
        out.add(new Entry("minecraft:slime_ball", 4, 12, null, Kind.MONSTER, 0));
        out.add(new Entry("minecraft:phantom_membrane", 2, 6, null, Kind.MONSTER, 0));
        out.add(new Entry("capitalism:blood_shard", 4, 12, null, Kind.MONSTER, 9));
        out.add(new Entry("minecraft:arrow", 32, 64, null, Kind.HUNTING, 1));
        for (String log : List.of("oak_log", "spruce_log", "birch_log"))
            out.add(new Entry("minecraft:" + log, 32, 64, null, Kind.MATERIALS, 0));
        out.add(new Entry("minecraft:cobblestone", 64, 64, null, Kind.MATERIALS, 0));
        out.add(new Entry("minecraft:coal", 16, 32, null, Kind.MATERIALS, 0));
        out.add(new Entry("minecraft:iron_ingot", 8, 16, null, Kind.MATERIALS, 0));
        out.add(new Entry("minecraft:copper_ingot", 16, 32, null, Kind.MATERIALS, 0));
        out.add(new Entry("minecraft:redstone", 16, 32, null, Kind.MATERIALS, 0));
        out.add(new Entry("minecraft:lapis_lazuli", 8, 24, null, Kind.MATERIALS, 0));
        out.add(new Entry("minecraft:diamond", 1, 3, null, Kind.MATERIALS, 0));
        out.add(new Entry(XP, 5, 15, null, Kind.XP, 9));
        // ── the Farmer: Fertilizer, Meat Slabs and raw fine cuts ──
        out.add(new Entry("capitalism:fertilizer", 4, 8, Job.FARMER, Kind.CROPS, 9));
        out.add(new Entry("capitalism:fast_fertilizer", 2, 6, Job.FARMER, Kind.CROPS, 18));
        out.add(new Entry("capitalism:super_fertilizer", 1, 4, Job.FARMER, Kind.CROPS, 27));
        out.add(new Entry("capitalism:rice", 16, 32, Job.FARMER, Kind.CROPS, 2));
        for (String cut : List.of("beef_chuck", "beef_brisket", "beef_round", "beef_rib", "pork_shoulder", "pork_belly", "pork_ham", "pork_loin",
                "mutton_shoulder", "mutton_leg", "mutton_rack", "chicken_leg_quarter", "chicken_breast", "rabbit_hind_legs", "rabbit_saddle")) {
            out.add(new Entry("capitalism:raw_" + cut, 4, 8, Job.FARMER, Kind.MEAT, 0));
            out.add(new Entry("capitalism:" + cut + "_slab", 1, 2, Job.FARMER, Kind.MEAT, 0));
            out.add(new Entry("capitalism:seared_" + cut, 3, 6, Job.COOK, Kind.MEALS, 14));
        }
        // ── the Cook: meals ──
        for (String meal : List.of("chicken_pot_pie", "loaded_baked_potato", "chicken_and_rice", "lamb_chops", "seafood_pasta", "squid_ink_pasta",
                "fruit_salad", "seafood_chowder", "fiery_mushroom_bowl", "sweet_berry_tart", "stuffed_pumpkin", "garden_veggie_calzone",
                "beef_skewer", "chicken_skewer", "lamb_skewer", "fish_skewer", "farmers_harvest_loaf", "campfire_chili", "frosty_melon_sorbet",
                "pulled_pork_sandwich", "brisket_and_potatoes", "shepherds_pie", "ham_and_egg_breakfast", "hunters_rabbit_pie", "fish_tacos",
                "mushroom_risotto", "apple_crumble", "brick_oven_pizza", "prime_rib_dinner", "comfort_soup", "lumberjack_flapjacks"))
            out.add(new Entry("capitalism:" + meal, 4, 8, Job.COOK, Kind.MEALS, 14));
        // ── the Bartender: cocktails ──
        for (String drink : List.of("glowberry_gold_rush", "ender_tele_tini", "pirates_high_seas_grog", "overworld_mojito", "classic_old_fashioned",
                "whiskey_sour", "watermelon_breeze", "sangria_pitcher", "white_wine_spritzer", "tropical_kelp_cooler", "margarita", "berry_daiquiri",
                "cosmopolitan", "tequila_sunrise", "moscow_mule", "rum_punch", "rose_spritz", "pumpkin_spice_flip", "hot_toddy", "glass_of_red_wine",
                "glass_of_white_wine"))
            out.add(new Entry("capitalism:" + drink, 3, 6, Job.BARTENDER, Kind.DRINKS, 14));
        // ── the Librarian: Knowledge Books and Pieces ──
        out.add(new Entry("capitalism:skill_book", 1, 2, Job.LIBRARIAN, Kind.BOOKS, 90));
        out.add(new Entry("capitalism:knowledge_piece", 2, 4, Job.LIBRARIAN, Kind.BOOKS, 18));
        out.add(new Entry("minecraft:book", 8, 16, null, Kind.BOOKS, 0));
        // ── the Designer: bags ──
        for (String bag : List.of("gucci_bag", "burberry_bag", "louis_vuitton_bag", "prada_bag"))
            out.add(new Entry("capitalism:" + bag, 1, 1, Job.DESIGNER, Kind.FASHION, 270));
        out.add(new Entry("capitalism:backpack", 1, 2, Job.DESIGNER, Kind.FASHION, 90));
        out.add(new Entry("capitalism:food_satchel", 1, 2, Job.DESIGNER, Kind.FASHION, 90));
        out.add(new Entry("capitalism:seed_satchel", 1, 2, Job.DESIGNER, Kind.FASHION, 90));
        // ── the Pet Trainer ──
        out.add(new Entry("capitalism:ownership_tag", 1, 3, Job.PET_TRAINER, Kind.PETS, 27));
        out.add(new Entry("capitalism:training_stick", 1, 2, Job.PET_TRAINER, Kind.PETS, 36));
        out.add(new Entry("capitalism:training_feed", 4, 8, Job.PET_TRAINER, Kind.PETS, 9));
        // ── the smiths: weapons, tools, armor (any quality, but not worn) ──
        out.add(new Entry("minecraft:iron_sword", 1, 3, Job.WEAPONSMITH, Kind.GEAR, 27));
        out.add(new Entry("minecraft:diamond_sword", 1, 1, Job.WEAPONSMITH, Kind.GEAR, 270));
        out.add(new Entry("minecraft:bow", 1, 3, Job.WEAPONSMITH, Kind.HUNTING, 18));
        out.add(new Entry("minecraft:crossbow", 1, 2, Job.WEAPONSMITH, Kind.HUNTING, 36));
        out.add(new Entry("minecraft:iron_axe", 1, 3, Job.TOOLSMITH, Kind.GEAR, 36));
        out.add(new Entry("minecraft:iron_pickaxe", 1, 3, Job.TOOLSMITH, Kind.GEAR, 36));
        out.add(new Entry("minecraft:iron_shovel", 1, 3, Job.TOOLSMITH, Kind.GEAR, 18));
        out.add(new Entry("minecraft:iron_hoe", 1, 3, Job.TOOLSMITH, Kind.CROPS, 27));
        out.add(new Entry("minecraft:diamond_pickaxe", 1, 1, Job.TOOLSMITH, Kind.GEAR, 405));
        out.add(new Entry("minecraft:iron_helmet", 1, 2, Job.ARMORSMITH, Kind.GEAR, 54));
        out.add(new Entry("minecraft:iron_chestplate", 1, 2, Job.ARMORSMITH, Kind.GEAR, 81));
        out.add(new Entry("minecraft:iron_leggings", 1, 2, Job.ARMORSMITH, Kind.GEAR, 72));
        out.add(new Entry("minecraft:iron_boots", 1, 2, Job.ARMORSMITH, Kind.GEAR, 45));
        return List.copyOf(out);
    }

    // ── pay ──

    // the lowest fair price any NPC shop sells this item for, per item (0: no NPC sells it)
    private static Map<Item, Double> npcFair;

    private static Map<Item, Double> npcFair() {
        if (npcFair != null) return npcFair;
        Map<Item, Double> out = new HashMap<>();
        List<String> shops = new ArrayList<>();
        for (Job job : Job.values()) shops.add(job.id());
        shops.addAll(NpcShops.SHOPKEEPERS);
        for (String shop : shops) {
            for (NpcShops.Offer offer : NpcShops.all(shop)) {
                double each = (double) offer.fairNuggets() / Math.max(1, offer.per());
                out.merge(offer.item().get(), each, Math::min);
            }
        }
        npcFair = out;
        return out;
    }

    // what the Banker pays for one, in nuggets (0: not bought)
    static double bankEach(Item item) {
        BankerEvents.Price price = BankerEvents.priceOf(new ItemStack(item));
        return price == null ? 0 : (double) price.nuggets() / price.per();
    }

    // the least any NPC would ever sell one for (with every discount), in nuggets (0: no NPC sells it)
    static double npcLowestEach(Item item) {
        Double fair = npcFair().get(item);
        return fair == null ? 0 : fair * NpcPricing.markup() * (1.0 - NpcPricing.maxDiscount());
    }

    // what an order pays for `count` of this, in nuggets: always whole gold (at least 1; rounded down if rounding up
    // would go over an NPC's lowest price); 0 if there's no price for it
    public static long pay(Entry entry, int count) {
        if (entry.key.equals(XP)) return wholeGold(Math.max(9, (long) entry.each * count), 0);
        Item item = entry.item();
        if (item == null) return 0;
        double bank = bankEach(item);
        Double fair = npcFair().get(item);
        double each = entry.each > 0 ? entry.each : Math.max(2 * bank, fair == null ? 0 : 1.25 * fair);
        if (each <= 0) return 0;
        double total = each * count;
        if (bank > 0) total = Math.max(total, bank * count + 18);
        double lowest = npcLowestEach(item) * count;
        if (lowest > 0) total = Math.min(total, lowest);
        return wholeGold(total, lowest);
    }

    // nuggets to whole gold (nearest; at least 1; never over `cap` when there is one)
    public static long wholeGold(double nuggets, double cap) {
        long gold = Math.max(1, Math.round(nuggets / 9));
        if (cap > 0 && gold * 9 > cap) gold = Math.max(1, (long) Math.floor(cap / 9));
        return gold * 9;
    }

    // (an order's picture) what it asks for, as a stack (XP: a Bottle o' Enchanting)
    public static ItemStack icon(String key) {
        if (key.equals(XP)) return new ItemStack(Items.EXPERIENCE_BOTTLE);
        Entry e = byKey(key);
        Item item = e == null ? null : e.item();
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    // what it's called on a note ("Bread", "levels of XP")
    public static String name(String key) {
        if (key.equals(XP)) return "levels of XP";
        ItemStack icon = icon(key);
        return icon.isEmpty() ? key : icon.getHoverName().getString();
    }
}
