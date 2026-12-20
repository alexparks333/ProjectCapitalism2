package com.alexh.capitalism.core;

import java.util.List;
import java.util.Map;

// Version 14 of the Banker's list (Economy.md > The Banker; applied by CapitalismConfig.upgradeBankPrices): the Banker
// buys gold armor, and pays well for gold and diamond horse armor (2026-12-20, after the first playthrough).
//  - Gold armor is crafted from gold ingots, so it must pay LESS than the gold in it or crafting armor to sell would
//    print money: helmet 4 gold (made of 5), chestplate 6 (of 8), leggings 5 (of 7), boots 3 (of 4). Still far better
//    than smelting it (1 nugget).
//  - Gold and diamond horse armor can't be crafted (chest loot only), so they can pay well: 8 and 15 gold.
// A line an admin changed stays as it is (only one still at its old default takes the new price).
public final class BankPricesV14 {

    private BankPricesV14() {
    }

    // whole gold, in nuggets
    public static final Map<String, String> SET = Map.of(
        "minecraft:golden_helmet", "36",
        "minecraft:golden_chestplate", "54",
        "minecraft:golden_leggings", "45",
        "minecraft:golden_boots", "27",
        "minecraft:golden_horse_armor", "72",
        "minecraft:diamond_horse_armor", "135");

    public static final List<String> ADDED = SET.entrySet().stream().sorted(Map.Entry.comparingByKey()).map(e -> e.getKey() + "=" + e.getValue()).toList();
}
