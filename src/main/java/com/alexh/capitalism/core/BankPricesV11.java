package com.alexh.capitalism.core;

import java.util.Map;
import java.util.Set;

// Version 11 of the Banker's list (Economy.md > The Banker): the Banker pays DOUBLE what version 10 paid for everything
// (the new standard: bankPriceMultiplier 1.0 means this), and TRIPLE for what monsters drop (MOB). Applied by
// CapitalismConfig.upgradeBankPrices to every line still at its version 10 price (an admin's own price stays).
// A few can't simply double without letting gold make gold (SET): raw gold smelts into an ingot (9 nuggets), so it pays
// under one; a Golden Apple is 8 gold ingots, so it stays under them; a Netherite Ingot is 4 scrap + 4 gold ingots, so it
// pays exactly that and its block 9 of them. The Totem of Undying only doubles (raid farms pour them out).
// BankerEvents still caps everything at the lowest price any NPC sells it for, the Traveling Merchant included (his own
// things: a Wishing Star pays at most what he'd sell one for at the biggest discount).
public final class BankPricesV11 {

    private BankPricesV11() {
    }

    // what monsters drop: x3
    public static final Set<String> MOB = Set.of(
        "minecraft:rotten_flesh", "minecraft:bone", "minecraft:bone_block", "minecraft:string", "minecraft:spider_eye",
        "minecraft:gunpowder", "minecraft:ender_pearl", "minecraft:blaze_rod", "minecraft:blaze_powder", "minecraft:ghast_tear",
        "minecraft:slime_ball", "minecraft:slime_block", "minecraft:magma_cream", "minecraft:shulker_shell",
        "minecraft:phantom_membrane", "minecraft:prismarine_shard", "minecraft:prismarine_crystals", "minecraft:breeze_rod",
        "minecraft:skeleton_skull", "minecraft:wither_skeleton_skull", "minecraft:zombie_head", "minecraft:creeper_head",
        "minecraft:piglin_head", "minecraft:dragon_head", "minecraft:dragon_breath", "minecraft:nether_star",
        "minecraft:rabbit_foot", "minecraft:nautilus_shell", "minecraft:trident", "minecraft:ink_sac", "minecraft:glow_ink_sac",
        "minecraft:resin_clump", "capitalism:blood_shard");

    // crops only go up a quarter (x1.25), not double: Farmers should sell to Cooks and Bartenders, not the bank. Their
    // storage blocks and the plain foods made from them come along, so nothing crafted pays more than its crops
    public static final Set<String> CROP = Set.of(
        "minecraft:wheat", "minecraft:wheat_seeds", "minecraft:hay_block", "minecraft:bread", "minecraft:carrot",
        "minecraft:potato", "minecraft:baked_potato", "minecraft:poisonous_potato", "minecraft:beetroot",
        "minecraft:beetroot_seeds", "minecraft:beetroot_soup", "minecraft:melon_slice", "minecraft:melon",
        "minecraft:melon_seeds", "minecraft:pumpkin", "minecraft:carved_pumpkin", "minecraft:pumpkin_seeds",
        "minecraft:pumpkin_pie", "minecraft:sugar_cane", "minecraft:sugar", "minecraft:cocoa_beans", "minecraft:cookie",
        "minecraft:nether_wart", "minecraft:nether_wart_block", "minecraft:sweet_berries", "minecraft:glow_berries",
        "minecraft:cactus", "minecraft:cactus_flower", "minecraft:kelp", "minecraft:dried_kelp", "minecraft:dried_kelp_block",
        "minecraft:torchflower", "minecraft:torchflower_seeds", "minecraft:pitcher_plant", "minecraft:pitcher_pod",
        "minecraft:apple", "minecraft:brown_mushroom", "minecraft:red_mushroom", "minecraft:mushroom_stew");

    // new in version 11: the Farmer's Meat Slabs and their raw fine cuts (farmer/MeatCut). A cut pays 3 / 5 / 8 nuggets
    // by rarity (under the Butcher's fair 6 / 12 / 18, so players still sell them to Cooks); a whole slab pays three
    // quarters of the cuts it makes (cutting it up is a Farmer's work). Plain raw meat is 1 nugget.
    // (and new in version 13: the Megalodon's Meg Tooth, 35 gold)
    public static final java.util.List<String> ADDED = withMegTooth(meat());

    private static java.util.List<String> withMegTooth(java.util.List<String> meat) {
        java.util.List<String> out = new java.util.ArrayList<>(meat);
        out.add("capitalism:meg_tooth=315");
        return java.util.List.copyOf(out);
    }

    private static java.util.List<String> meat() {
        // id, rarity, yield (MeatCut: kept here so the config doesn't load the item classes early)
        Object[][] cuts = {
            {"beef_chuck", 0, 3}, {"beef_brisket", 0, 3}, {"beef_round", 1, 4}, {"beef_rib", 2, 5},
            {"pork_shoulder", 0, 3}, {"pork_belly", 0, 3}, {"pork_ham", 1, 4}, {"pork_loin", 2, 5},
            {"mutton_shoulder", 0, 2}, {"mutton_leg", 1, 3}, {"mutton_rack", 2, 4},
            {"chicken_leg_quarter", 0, 2}, {"chicken_breast", 1, 3}, {"rabbit_hind_legs", 0, 2}, {"rabbit_saddle", 1, 3}};
        int[] each = {3, 5, 8};
        java.util.List<String> out = new java.util.ArrayList<>();
        for (Object[] c : cuts) {
            int cut = each[(int) c[1]];
            out.add("capitalism:raw_" + c[0] + "=" + cut);
            out.add("capitalism:" + c[0] + "_slab=" + (cut * (int) c[2] * 3 / 4));
        }
        return java.util.List.copyOf(out);
    }

    // set prices (nuggets), not doubled
    public static final Map<String, String> SET = Map.of(
        "minecraft:raw_gold", "8", "minecraft:raw_gold_block", "72", "minecraft:gold_ore", "8",
        "minecraft:deepslate_gold_ore", "8", "minecraft:golden_apple", "63",
        "minecraft:netherite_ingot", "1044", "minecraft:netherite_block", "9396",
        "minecraft:totem_of_undying", "36");

    // a version 10 line at its version 11 price (version 12: crops x1.25 instead of x2)
    public static String scale(String line) {
        return scale(line, false);
    }

    // old = the first version 11, where crops doubled too (version 12 brings a line still at that back to x1.25)
    public static String scale(String line, boolean old) {
        int split = line.lastIndexOf('=');
        if (split <= 0) return line;
        String id = line.substring(0, split).trim();
        if (SET.containsKey(id)) return id + "=" + SET.get(id);
        String value = line.substring(split + 1).trim();
        try {
            int slash = value.indexOf('/');
            long n = Long.parseLong((slash < 0 ? value : value.substring(0, slash)).trim());
            long per = slash < 0 ? 1 : Long.parseLong(value.substring(slash + 1).trim());
            if (MOB.contains(id)) n *= 3;
            else if (CROP.contains(id) && !old) {
                n *= 5;
                per *= 4;
            } else n *= 2;
            long g = gcd(n, per);
            n /= g;
            per /= g;
            return id + "=" + n + (per == 1 ? "" : "/" + per);
        } catch (NumberFormatException bad) {
            return line;
        }
    }

    private static long gcd(long a, long b) {
        return b == 0 ? Math.max(1, a) : gcd(b, a % b);
    }
}
