package com.alexh.capitalism.core;

import com.alexh.capitalism.economy.BankerEvents;
import com.alexh.capitalism.gametest.GameTests;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Map;

// The admin panel (core/AdminPanel) and the Banker's version 6 prices (CapitalismConfig, economy/BankPriceUpgrade):
// settings change live, within their range, and are put back; Banker prices change; an old price list is brought up
// to date without losing a server's own prices; every price names a real item; no storage block pays more than its 9
// pieces; the emerald money loop is closed.
public final class AdminPanelTests {

    static {
        GameTests.register("admin_panel", AdminPanelTests::panel);
    }

    private AdminPanelTests() {
    }

    public static void init() {
    }

    private static void panel(GameTests.Checks c) {
        // ── the Banker's list ──
        c.check(CapitalismConfig.BANK_PRICES_VERSION.get() == CapitalismConfig.BANK_PRICES_LATEST, "the server's Banker list is up to date (version 14)");
        int bad = 0;
        StringBuilder which = new StringBuilder();
        for (String line : CapitalismConfig.BANK_PRICES.get()) {
            int split = line.lastIndexOf('=');
            Identifier id = split > 0 ? Identifier.tryParse(line.substring(0, split)) : null;
            if (id == null || !BuiltInRegistries.ITEM.containsKey(id) || !line.substring(split + 1).matches("\\d+(/\\d+)?")) {
                bad++;
                which.append(' ').append(line);
            }
        }
        c.check(bad == 0, "every Banker price names a real item and a real price (" + bad + ":" + which + ")");
        Map<Item, BankerEvents.Price> prices = BankerEvents.prices();
        c.check(prices.size() > 300, "the Banker buys a lot more now (" + prices.size() + " items)");
        c.check(eachPays(prices, Items.EMERALD) <= 2, "an Emerald pays 2 nuggets at most: villagers give them away for 32 sticks");
        c.check(eachPays(prices, Items.ECHO_SHARD) >= 45 && eachPays(prices, Items.SHULKER_SHELL) >= 54,
            "rare finds pay more: Echo Shard 5 gold, Shulker Shell 6");
        Item[][] blocks = {{Items.IRON_BLOCK, Items.IRON_INGOT}, {Items.COAL_BLOCK, Items.COAL}, {Items.DIAMOND_BLOCK, Items.DIAMOND},
            {Items.EMERALD_BLOCK, Items.EMERALD}, {Items.LAPIS_BLOCK, Items.LAPIS_LAZULI}, {Items.REDSTONE_BLOCK, Items.REDSTONE},
            {Items.RAW_IRON_BLOCK, Items.RAW_IRON}, {Items.RAW_GOLD_BLOCK, Items.RAW_GOLD},
            {Items.HAY_BLOCK, Items.WHEAT}, {Items.MELON, Items.MELON_SLICE}, {Items.SLIME_BLOCK, Items.SLIME_BALL},
            {Items.DRIED_KELP_BLOCK, Items.DRIED_KELP}, {Items.NETHERITE_BLOCK, Items.NETHERITE_INGOT}};
        int loops = 0;
        for (Item[] pair : blocks) if (eachPays(prices, pair[0]) > 9 * eachPays(prices, pair[1]) + 1e-9) loops++;
        c.check(loops == 0, "no storage block pays more than its 9 pieces");
        // version 9: almost everything, never more than what it's made of; compacted metals exactly their 2 pieces
        c.check(prices.size() > 1400, "the Banker buys almost everything (" + prices.size() + " items)");
        c.check(eachPays(prices, ModItems.COMPACTED_IRON.get()) == 2 * eachPays(prices, Items.IRON_INGOT)
                && eachPays(prices, ModItems.COMPACTED_DIAMOND.get()) == 2 * eachPays(prices, Items.DIAMOND),
            "Compacted Iron and Compacted Diamond pay exactly their 2 ingots / diamonds");
        Item[][] made = {{Items.OAK_SLAB, Items.OAK_PLANKS}, {Items.STONE_SLAB, Items.STONE}, {Items.COBBLESTONE_STAIRS, Items.COBBLESTONE},
            {Items.MOSS_CARPET, Items.MOSS_BLOCK}, {Items.GLASS, Items.SAND}, {Items.IRON_BARS, Items.IRON_INGOT}, {Items.STONE_BRICK_WALL, Items.STONE_BRICKS}};
        int dearer = 0;
        for (Item[] pair : made) if (eachPays(prices, pair[0]) > eachPays(prices, pair[1]) + 1e-9) dearer++;
        c.check(dearer == 0, "a crafted block never pays more than one of what it's made from");
        c.check(eachPays(prices, Items.DIAMOND_CHESTPLATE) <= 8 && eachPays(prices, Items.WATER_BUCKET) <= eachPays(prices, Items.BUCKET),
            "gear pays a scrap price (villagers sell it for emeralds); a full bucket no more than an empty one");
        c.check(!prices.containsKey(Items.POTION) && !prices.containsKey(Items.ARROW) && !prices.containsKey(Items.GOLD_INGOT)
                && !prices.containsKey(Items.GOLDEN_SWORD),
            "still not bought: potions (a water bottle is one), arrows, anything gold");
        // version 10: the rare NPC things pay real money (Grandpa Phoenix's Rare Specials 120 gold, the Firebird Sword too)
        c.check(eachPays(prices, ModItems.KARAMBIT.get()) == 2160 && eachPays(prices, ModItems.BUTTERFLY_KNIFE.get()) == 2160
                && eachPays(prices, ModItems.PHOENIX_WINGS.get()) == 2160,
            "the Karambit, the Butterfly Knife and Phoenix Wings pay 240 gold (version 11 doubled them)");
        var firebird = BankerEvents.priceOf(com.alexh.capitalism.cases.WeaponSkins.firebirdSword());
        c.check(firebird != null && firebird.nuggets() == 2160 && BankerEvents.priceOf(new net.minecraft.world.item.ItemStack(Items.DIAMOND_SWORD)).nuggets() < 18,
            "the Firebird Sword pays what the Karambit does; a plain diamond sword stays scrap");
        c.check(eachPays(prices, ModItems.EAR_TRUMPET.get()) <= 3.6 * 150 && eachPays(prices, ModItems.EAR_TRUMPET.get()) > 9 * 40,
            "the Ol' Mayor's things pay well but at most 0.4 gold per Raw Cod they cost (his trunk has no limit)");
        // version 11: double, monster drops triple, raw gold still under an ingot
        c.check(eachPays(prices, Items.GUNPOWDER) == 9 && eachPays(prices, Items.IRON_INGOT) == 6 && eachPays(prices, Items.RAW_GOLD) < 9,
            "version 11: monster drops x3 (Gunpowder 9 nuggets), the rest x2 (Iron 6), Raw Gold under an ingot");
        // version 12: crops only x1.25 (Wheat 1/2 -> 5/8 a nugget); the Farmer's Meat Slabs and cuts are bought, a slab
        // under the cuts it makes, a cut under the Butcher's fair price
        c.near(eachPays(prices, Items.WHEAT), 0.625, 1e-9, "version 12: crops x1.25 (Wheat 5/8 of a nugget)");
        c.check(eachPays(prices, Items.HAY_BLOCK) <= 9 * eachPays(prices, Items.WHEAT) + 1e-9 && eachPays(prices, Items.BREAD) <= 3 * eachPays(prices, Items.WHEAT) + 1e-9,
            "a Hay Bale and Bread pay no more than their wheat");
        int meat = 0;
        for (com.alexh.capitalism.farmer.MeatCut cut : com.alexh.capitalism.farmer.MeatCut.values()) {
            double each = eachPays(prices, cut.cut()), slab = eachPays(prices, cut.slab());
            if (each > 0 && each < 6 * (cut.rarity + 1) && slab > 0 && slab < cut.yield * each) meat++;
        }
        c.check(meat == com.alexh.capitalism.farmer.MeatCut.values().length,
            "the Banker buys every Meat Slab and raw cut (" + meat + "): a cut under the Butcher's fair price, a slab under its cuts");
        c.check(CapitalismConfig.upgradeBankPrices(List.of("minecraft:wheat=7", "minecraft:carrot=1")).subList(0, 2).equals(List.of("minecraft:wheat=7", "minecraft:carrot=5/8")),
            "a server on the first version 11 (Carrot doubled to 1) gets crops at x1.25; an admin's own price stays");
        // no crate key prints money: a crate pays less at the Banker on average than its key at the biggest discount
        for (com.alexh.capitalism.cases.Crates.Kind kind : com.alexh.capitalism.cases.Crates.Kind.values()) {
            double total = 0;
            for (com.alexh.capitalism.cases.Crates.Tier t : com.alexh.capitalism.cases.Crates.Tier.values()) {
                List<com.alexh.capitalism.cases.Crates.Prize> in = kind.prizes.stream().filter(p -> p.tier() == t).toList();
                if (in.isEmpty()) continue;
                total += t.weight;
            }
            double ev = 0;
            for (com.alexh.capitalism.cases.Crates.Prize p : kind.prizes) {
                long same = kind.prizes.stream().filter(q -> q.tier() == p.tier()).count();
                net.minecraft.world.item.ItemStack stack = p.stack().get();
                BankerEvents.Price price = BankerEvents.priceOf(stack);
                double pays = price == null ? 0 : (double) price.nuggets() / price.per() * stack.getCount();
                ev += pays * p.tier().weight / total / same;
            }
            long key = com.alexh.capitalism.economy.NpcPricing.lowestKeyPrice(kind.keyFairNuggets);
            c.check(ev < key, kind.label + " pays " + String.format("%.1f", ev / 9) + " gold on average at the Banker, under its cheapest key " + String.format("%.1f", key / 9.0));
        }

        // ── bringing an old list up to date ──
        List<String> old = List.of("minecraft:emerald=45", "minecraft:echo_shard=20", "minecraft:diamond=60", "minecraft:nether_star=500");
        List<String> now = CapitalismConfig.upgradeBankPrices(old);
        c.check(now.get(0).equals("minecraft:emerald=2"), "a price still at the old default takes the new one");
        c.check(now.get(1).equals("minecraft:echo_shard=20") && now.get(2).equals("minecraft:diamond=60"),
            "prices the server changed stay as they are");
        c.check(now.contains("minecraft:nether_star=500") && now.stream().filter(l -> l.startsWith("minecraft:nether_star=")).count() == 1,
            "an item the server already prices isn't added again");
        c.check(now.contains("minecraft:heart_of_the_sea=90") && now.size() == old.size() + CapitalismConfig.BANK_PRICES_ADDED_V6.size() + CapitalismConfig.BANK_PRICES_ADDED_V7.size()
            + BankPricesV9.ADDED.size() + BankPricesV10.ADDED.size() + com.alexh.capitalism.core.BankPricesV11.ADDED.size() + BankPricesV14.ADDED.size() - 2,
            "the new items are added on the end");
        c.check(CapitalismConfig.upgradeBankPrices(now).equals(now), "running it again changes nothing");

        // ── the panel: settings ──
        List<String> rows = AdminPanel.settings();
        c.check(rows.stream().anyMatch(r -> r.contains(AdminPanel.SEP + "economy.investmentDailyPercent" + AdminPanel.SEP))
                && rows.stream().noneMatch(r -> r.contains("bankPricesVersion") || r.contains("bankPricesV5")),
            "the Settings tab has every setting (" + rows.size() + ") but the Banker's list and its version");
        c.check(rows.stream().anyMatch(r -> r.contains(AdminPanel.SEP + "economy.investmentDailyPercent" + AdminPanel.SEP) && r.endsWith(AdminPanel.SEP + "6"))
                && AdminPanel.banker().stream().anyMatch(r -> r.startsWith("minecraft:diamond" + AdminPanel.SEP) && r.endsWith(AdminPanel.SEP + "108")),
            "each row carries its default, for the reset button (investment rate 6, Diamond 108)");
        int rate = CapitalismConfig.INVESTMENT_DAILY_PERCENT.get();
        int other = rate == 7 ? 8 : 7;
        c.check(AdminPanel.apply(null, "economy.investmentDailyPercent", String.valueOf(other)) == null
            && CapitalismConfig.INVESTMENT_DAILY_PERCENT.get() == other, "a setting changes live (" + rate + " -> " + other + ")");
        c.check(AdminPanel.apply(null, "economy.investmentDailyPercent", "500") != null
            && AdminPanel.apply(null, "economy.investmentDailyPercent", "lots") != null
            && CapitalismConfig.INVESTMENT_DAILY_PERCENT.get() == other, "out of range or not a number: refused, nothing changes");
        AdminPanel.apply(null, "economy.investmentDailyPercent", String.valueOf(rate));
        c.check(CapitalismConfig.INVESTMENT_DAILY_PERCENT.get() == rate, "...and put back");
        boolean market = CapitalismConfig.INVESTMENT_MARKET.get();
        AdminPanel.apply(null, "economy.investmentMarket", String.valueOf(!market));
        boolean flipped = CapitalismConfig.INVESTMENT_MARKET.get() == !market;
        AdminPanel.apply(null, "economy.investmentMarket", String.valueOf(market));
        c.check(flipped && CapitalismConfig.INVESTMENT_MARKET.get() == market, "an on/off setting flips (and back)");
        double drain = CapitalismConfig.THIRST_DRAIN_PER_TICK.get();
        c.check(AdminPanel.apply(null, "thirst.drainPerTick", "0.001") == null && CapitalismConfig.THIRST_DRAIN_PER_TICK.get() == 0.001,
            "decimal settings too");
        AdminPanel.apply(null, "thirst.drainPerTick", String.valueOf(drain));
        c.check(AdminPanel.apply(null, "economy.bankPricesV5", "x") != null && AdminPanel.apply(null, "nope.nothing", "1") != null,
            "the list itself and made-up names can't be set");

        // ── the panel: Banker prices ──
        String diamond = rawPrice("minecraft:diamond");
        c.check(AdminPanel.apply(null, AdminPanel.BANK + "minecraft:diamond", "60") == null && eachPays(BankerEvents.prices(), Items.DIAMOND) == 60,
            "a Banker price changes live");
        c.check(AdminPanel.apply(null, AdminPanel.BANK + "minecraft:diamond", "five") != null
            && AdminPanel.apply(null, AdminPanel.BANK + "minecraft:diamond", "1/0") != null
            && AdminPanel.apply(null, AdminPanel.BANK + "minecraft:not_a_thing", "1") != null, "bad prices and made-up items are refused");
        AdminPanel.apply(null, AdminPanel.BANK + "minecraft:diamond", diamond);
        c.check(diamond.equals(rawPrice("minecraft:diamond")), "...and put back (" + diamond + ")");
        c.check(AdminPanel.banker().size() >= prices.size(),
            "the Banker tab lists every item");
    }

    // nuggets one of the item brings (0 if not bought)
    private static double eachPays(Map<Item, BankerEvents.Price> prices, Item item) {
        BankerEvents.Price p = prices.get(item);
        return p == null ? 0 : (double) p.nuggets() / p.per();
    }

    private static String rawPrice(String id) {
        for (String line : CapitalismConfig.BANK_PRICES.get()) if (line.startsWith(id + "=")) return line.substring(id.length() + 1);
        return "0";
    }
}
