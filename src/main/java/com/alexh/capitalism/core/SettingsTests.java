package com.alexh.capitalism.core;

import com.alexh.capitalism.economy.BankerEvents;
import com.alexh.capitalism.gametest.GameTests;
import com.alexh.capitalism.occupation.Job;
import com.alexh.capitalism.occupation.JobCommands;
import com.alexh.capitalism.occupation.JobData;
import com.alexh.capitalism.weaponsmith.Sharpness;
import com.alexh.capitalism.weaponsmith.SwordForging;
import com.alexh.capitalism.weaponsmith.ToolForging;
import com.alexh.capitalism.weaponsmith.Wear;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.List;

// Every setting the admin panel shows really does something, changed live (no restart): each check changes a setting
// the way the panel does (AdminPanel.apply: parsed, range-checked, saved), sees the game act on it, and puts it back.
// One test per section of capitalism-server.toml. A setting nothing reads is hidden from the panel (AdminPanel.unused);
// "every_setting_is_tested" fails if a shown setting has no check here.
public final class SettingsTests {

    // every setting a check here changed (by its path, "weaponsmith.swordEdgeMin")
    private static final java.util.Set<String> TESTED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    static {
        GameTests.register("settings_wear", SettingsTests::wear);
        GameTests.register("settings_banker", SettingsTests::banker);
        GameTests.register("settings_thirst", SettingsTests::thirst);
        GameTests.register("settings_machines", SettingsTests::machines);
        GameTests.register("settings_wellbeing", SettingsTests::wellbeing);
        GameTests.register("settings_diet", SettingsTests::diet);
        GameTests.register("settings_chef", SettingsTests::chef);
        GameTests.register("settings_mobs", SettingsTests::mobs);
        GameTests.register("settings_economy", SettingsTests::economy);
        GameTests.register("settings_town", SettingsTests::town);
        GameTests.register("settings_insurance", SettingsTests::insurance);
        GameTests.register("settings_fishing", SettingsTests::fishing);
        GameTests.register("settings_datacenter", SettingsTests::datacenter);
    }

    private SettingsTests() {
    }

    public static void init() {
    }

    // ── helpers ──

    // the setting at this value (through the panel) while `body` runs, then back to what it was
    static <T> void with(GameTests.Checks c, ModConfigSpec.ConfigValue<T> setting, Object value, Runnable body) {
        String key = String.join(".", setting.getPath());
        T old = setting.get();
        String error = AdminPanel.apply(null, key, String.valueOf(value));
        if (error != null) {
            c.fail(key + " = " + value + " refused by the panel: " + error);
            return;
        }
        TESTED.add(key);
        try {
            body.run();
        } finally {
            AdminPanel.apply(null, key, String.valueOf(old));
        }
    }

    private static ServerPlayer withJob(GameTests.Checks c, Job job) {
        ServerPlayer p = c.player();
        JobData fresh = new JobData();
        fresh.setFreePick(true);   // (picks freely, as after an admin's reset: a first job otherwise waits for the draft)
        p.setData(ModAttachments.JOBS.get(), fresh);
        JobCommands.togglePicked(p, job.ordinal());
        return p;
    }

    private static ItemStack rolledSword(net.minecraft.world.item.Item item, ServerPlayer crafter) {
        ItemStack sword = new ItemStack(item);
        SwordForging.roll(sword, crafter, crafter.getRandom());
        return sword;
    }

    // ── Wear & tear (weaponsmith.*) ──

    private static void wear(GameTests.Checks c) {
        ItemStack ironPick = new ItemStack(Items.IRON_PICKAXE), ironHelm = new ItemStack(Items.IRON_HELMET);
        with(c, CapitalismConfig.PICKAXE_BLOCKS_BEFORE_DULL, 100, () -> c.check(Wear.pickaxeMax(ironPick) == 100, "pickaxeBlocksBeforeDull 100: an iron pickaxe dulls after 100 blocks"));
        with(c, CapitalismConfig.ARMOR_HITS_BEFORE_DENTED, 40, () -> c.check(Wear.armorMax(ironHelm) == 40, "armorHitsBeforeDented 40: an iron helmet dents after 40 hits"));
        // each material, x the iron figure
        Object[][] tools = {{CapitalismConfig.TOOL_WEAR_WOOD, Items.WOODEN_PICKAXE}, {CapitalismConfig.TOOL_WEAR_STONE, Items.STONE_SHOVEL},
            {CapitalismConfig.TOOL_WEAR_COPPER, Items.COPPER_AXE}, {CapitalismConfig.TOOL_WEAR_GOLD, Items.GOLDEN_PICKAXE},
            {CapitalismConfig.TOOL_WEAR_DIAMOND, Items.DIAMOND_PICKAXE}, {CapitalismConfig.TOOL_WEAR_NETHERITE, Items.NETHERITE_AXE}};
        for (Object[] t : tools) {
            ModConfigSpec.DoubleValue setting = (ModConfigSpec.DoubleValue) t[0];
            ItemStack tool = new ItemStack((net.minecraft.world.item.Item) t[1]);
            int iron = Wear.pickaxeMax(ironPick);
            with(c, setting, 3.0, () -> c.check(Wear.pickaxeMax(tool) == Math.round(iron * 3.0F),
                setting.getPath().getLast() + " 3: " + tool.getHoverName().getString() + " lasts 3x iron (" + Wear.pickaxeMax(tool) + ")"));
        }
        Object[][] armor = {{CapitalismConfig.ARMOR_WEAR_LEATHER, Items.LEATHER_CHESTPLATE}, {CapitalismConfig.ARMOR_WEAR_CHAINMAIL, Items.CHAINMAIL_HELMET},
            {CapitalismConfig.ARMOR_WEAR_COPPER, Items.COPPER_BOOTS}, {CapitalismConfig.ARMOR_WEAR_GOLD, Items.GOLDEN_LEGGINGS},
            {CapitalismConfig.ARMOR_WEAR_TURTLE, Items.TURTLE_HELMET}, {CapitalismConfig.ARMOR_WEAR_DIAMOND, Items.DIAMOND_CHESTPLATE},
            {CapitalismConfig.ARMOR_WEAR_NETHERITE, Items.NETHERITE_BOOTS}};
        for (Object[] a : armor) {
            ModConfigSpec.DoubleValue setting = (ModConfigSpec.DoubleValue) a[0];
            ItemStack piece = new ItemStack((net.minecraft.world.item.Item) a[1]);
            int iron = Wear.armorMax(ironHelm);
            with(c, setting, 3.0, () -> c.check(Wear.armorMax(piece) == Math.round(iron * 3.0F),
                setting.getPath().getLast() + " 3: " + piece.getHoverName().getString() + " lasts 3x iron (" + Wear.armorMax(piece) + ")"));
        }
        // swords by material: x the rolled edge, on swords already out there
        Object[][] swords = {{CapitalismConfig.SWORD_EDGE_WOOD, Items.WOODEN_SWORD}, {CapitalismConfig.SWORD_EDGE_STONE, Items.STONE_SWORD},
            {CapitalismConfig.SWORD_EDGE_COPPER, Items.COPPER_SWORD}, {CapitalismConfig.SWORD_EDGE_GOLD, Items.GOLDEN_SWORD},
            {CapitalismConfig.SWORD_EDGE_IRON, Items.IRON_SWORD}, {CapitalismConfig.SWORD_EDGE_DIAMOND, Items.DIAMOND_SWORD},
            {CapitalismConfig.SWORD_EDGE_NETHERITE, Items.NETHERITE_SWORD}};
        for (Object[] s : swords) {
            ModConfigSpec.DoubleValue setting = (ModConfigSpec.DoubleValue) s[0];
            ItemStack sword = new ItemStack((net.minecraft.world.item.Item) s[1]);
            sword.set(ModComponents.SWORD_EDGE.get(), 100);
            with(c, setting, 1.5, () -> c.check(Sharpness.maxHits(sword) == 150,
                setting.getPath().getLast() + " 1.5: a " + sword.getHoverName().getString() + " with a 100 edge lasts 150 hits (" + Sharpness.maxHits(sword) + ")"));
        }
        ItemStack unrolled = new ItemStack(Items.IRON_SWORD);
        with(c, CapitalismConfig.SWORD_HITS_BEFORE_DULL, 77, () -> c.check(Sharpness.maxHits(unrolled) == 77, "swordHitsBeforeDull 77: a sword with no rolled edge lasts 77 hits"));

        // what a new sword rolls
        ServerPlayer anyone = c.player();
        ServerPlayer weaponsmith = withJob(c, Job.WEAPONSMITH);
        c.check(com.alexh.capitalism.occupation.JobEvents.has(weaponsmith, Job.WEAPONSMITH), "(a Weaponsmith to roll with)");
        with(c, CapitalismConfig.SWORD_EDGE_MIN, 40, () -> with(c, CapitalismConfig.SWORD_EDGE_MAX, 40, () ->
            c.check(rolledSword(Items.IRON_SWORD, anyone).get(ModComponents.SWORD_EDGE.get()) == 40, "swordEdgeMin/Max 40: anyone's new sword has a 40 edge")));
        with(c, CapitalismConfig.SWORD_SHARPNESS_MIN, 50, () -> with(c, CapitalismConfig.SWORD_SHARPNESS_MAX, 50, () ->
            c.check(SwordForging.sharpness(rolledSword(Items.IRON_SWORD, anyone)) == 50, "swordSharpnessMin/Max 50: anyone's new sword has 50 sharpness")));
        // a Weaponsmith: never a Grail (odds huge), the smith range only
        with(c, CapitalismConfig.SWORD_GRAIL_ODDS, 1000000, () -> {
            with(c, CapitalismConfig.SMITH_SWORD_EDGE_MIN, 300, () -> with(c, CapitalismConfig.SMITH_SWORD_EDGE_MAX, 300, () ->
                c.check(rolledSword(Items.IRON_SWORD, weaponsmith).get(ModComponents.SWORD_EDGE.get()) == 300, "smithSwordEdgeMin/Max 300: a Weaponsmith's new sword has a 300 edge")));
            with(c, CapitalismConfig.SMITH_SWORD_SHARPNESS_MIN, 115, () -> with(c, CapitalismConfig.SMITH_SWORD_SHARPNESS_MAX, 115, () ->
                c.check(SwordForging.sharpness(rolledSword(Items.IRON_SWORD, weaponsmith)) == 115, "smithSwordSharpnessMin/Max 115: a Weaponsmith's new sword has 115 sharpness")));
        });
        // always a Grail, at the Grail values
        with(c, CapitalismConfig.SWORD_GRAIL_ODDS, 1, () -> with(c, CapitalismConfig.SWORD_GRAIL_EDGE, 400, () -> with(c, CapitalismConfig.SWORD_GRAIL_SHARPNESS, 150, () -> {
            ItemStack grail = rolledSword(Items.IRON_SWORD, weaponsmith);
            c.check(grail.get(ModComponents.SWORD_EDGE.get()) == 400 && SwordForging.sharpness(grail) == 150 && SwordForging.isGrailEdge(grail) && SwordForging.isGrailSharpness(grail),
                "swordGrailOdds 1, swordGrailEdge 400, swordGrailSharpness 150: every Weaponsmith sword is a Grail at those values");
        })));
        // tools
        ServerPlayer toolsmith = withJob(c, Job.TOOLSMITH);
        with(c, CapitalismConfig.TOOL_EFFICIENCY_MIN, 60, () -> with(c, CapitalismConfig.TOOL_EFFICIENCY_MAX, 60, () -> {
            ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
            ToolForging.roll(pick, anyone, anyone.getRandom());
            c.check(ToolForging.efficiency(pick) == 60, "toolEfficiencyMin/Max 60: anyone's new pickaxe has 60 efficiency");
        }));
        with(c, CapitalismConfig.TOOL_GRAIL_ODDS, 1000000, () -> with(c, CapitalismConfig.SMITH_TOOL_EFFICIENCY_MIN, 118, () -> with(c, CapitalismConfig.SMITH_TOOL_EFFICIENCY_MAX, 118, () -> {
            ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
            ToolForging.roll(pick, toolsmith, toolsmith.getRandom());
            c.check(ToolForging.efficiency(pick) == 118, "smithToolEfficiencyMin/Max 118: a Toolsmith's new pickaxe has 118 efficiency");
        })));
        with(c, CapitalismConfig.TOOL_GRAIL_ODDS, 1, () -> with(c, CapitalismConfig.TOOL_GRAIL_EFFICIENCY, 140, () -> {
            ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
            ToolForging.roll(pick, toolsmith, toolsmith.getRandom());
            c.check(ToolForging.efficiency(pick) == 140 && ToolForging.isGrail(pick), "toolGrailOdds 1, toolGrailEfficiency 140: every Toolsmith pickaxe is a 140 Grail");
        }));
        // armor
        ServerPlayer armorsmith = withJob(c, Job.ARMORSMITH);
        with(c, CapitalismConfig.ARMOR_PROTECTION_MIN, 60, () -> with(c, CapitalismConfig.ARMOR_PROTECTION_MAX, 60, () -> {
            ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
            com.alexh.capitalism.weaponsmith.ArmorForging.roll(chest, anyone, anyone.getRandom());
            c.check(com.alexh.capitalism.weaponsmith.ArmorForging.protection(chest) == 60, "armorProtectionMin/Max 60: anyone's new chestplate has 60 protection");
        }));
        with(c, CapitalismConfig.ARMOR_GRAIL_ODDS, 1000000, () -> with(c, CapitalismConfig.SMITH_ARMOR_PROTECTION_MIN, 118, () -> with(c, CapitalismConfig.SMITH_ARMOR_PROTECTION_MAX, 118, () -> {
            ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
            com.alexh.capitalism.weaponsmith.ArmorForging.roll(chest, armorsmith, armorsmith.getRandom());
            c.check(com.alexh.capitalism.weaponsmith.ArmorForging.protection(chest) == 118, "smithArmorProtectionMin/Max 118: an Armorsmith's new chestplate has 118 protection");
        })));
        with(c, CapitalismConfig.ARMOR_GRAIL_ODDS, 1, () -> with(c, CapitalismConfig.ARMOR_GRAIL_PROTECTION, 140, () -> {
            ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
            com.alexh.capitalism.weaponsmith.ArmorForging.roll(chest, armorsmith, armorsmith.getRandom());
            c.check(com.alexh.capitalism.weaponsmith.ArmorForging.protection(chest) == 140 && com.alexh.capitalism.weaponsmith.ArmorForging.isGrail(chest),
                "armorGrailOdds 1, armorGrailProtection 140: every Armorsmith chestplate is a 140 Grail");
        }));
        // what worn out does
        ServerPlayer miner = c.player();
        ItemStack dull = new ItemStack(Items.IRON_PICKAXE);
        dull.set(ModComponents.TOOL_EFFICIENCY.get(), 100);
        dull.set(ModComponents.PICKAXE_WEAR.get(), 1_000_000);
        miner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, dull);
        net.minecraft.world.level.block.state.BlockState stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        float sharpSpeed = speed(miner, stone, false);
        with(c, CapitalismConfig.DULL_TOOL_SPEED, 0.25, () -> c.near(speed(miner, stone, true), sharpSpeed * 0.25, 0.01, "dullToolSpeed 0.25: a dull pickaxe mines at a quarter speed"));
        with(c, CapitalismConfig.DULL_TOOL_SPEED, 1.0, () -> c.near(speed(miner, stone, true), sharpSpeed, 0.01, "dullToolSpeed 1: a dull pickaxe mines at full speed"));
        // the Efficiency enchantment is halved with it (dull used to halve only the pick's own speed, so Efficiency III hid it)
        ItemStack enchanted = new ItemStack(Items.DIAMOND_PICKAXE);
        enchanted.set(ModComponents.TOOL_EFFICIENCY.get(), 100);
        enchanted.enchant(c.level().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY), 3);
        miner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, enchanted);
        float sharpEnchanted = speed(miner, stone, false);
        with(c, CapitalismConfig.DULL_TOOL_SPEED, 0.5, () -> c.near(speed(miner, stone, true), sharpEnchanted * 0.5, 0.01, "dullToolSpeed 0.5: a dull Efficiency III diamond pickaxe mines at half speed, enchantment included"));
        ItemStack dented = new ItemStack(Items.IRON_CHESTPLATE);
        double fullArmor = armorOf(dented);
        dented.set(ModComponents.ARMOR_DENTS.get(), 1_000_000);
        with(c, CapitalismConfig.DENTED_ARMOR_SHARE, 0.25, () -> c.near(armorOf(dented), fullArmor * 0.25, 0.01, "dentedArmorShare 0.25: a dented chestplate gives a quarter of its armor"));
        ItemStack dullSword = new ItemStack(Items.IRON_SWORD);
        dullSword.set(ModComponents.SWORD_SHARPNESS.get(), 100);
        double sharpDamage = damageOf(dullSword);
        dullSword.set(ModComponents.SWORD_EDGE.get(), 10);
        dullSword.set(ModComponents.SWORD_HITS.get(), 10);
        with(c, CapitalismConfig.DULL_DAMAGE_MULTIPLIER, 0.2, () -> c.near(damageOf(dullSword) + 1, (sharpDamage + 1) * 0.2, 0.01, "dullDamageMultiplier 0.2: a dull sword does a fifth of the damage"));
        // obsidian: one block uses obsidianWear of the edge
        ServerPlayer digger = c.player();
        with(c, CapitalismConfig.OBSIDIAN_WEAR, 7, () -> {
            ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
            pick.set(ModComponents.TOOL_EFFICIENCY.get(), 100);
            digger.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, pick);
            net.minecraft.core.BlockPos at = net.minecraft.core.BlockPos.containing(c.at(1, 2, 1));
            c.level().setBlock(at, net.minecraft.world.level.block.Blocks.OBSIDIAN.defaultBlockState(), 3);
            digger.gameMode.destroyBlock(at);
            c.check(Wear.pickaxeUsed(digger.getMainHandItem()) == 7, "obsidianWear 7: mining obsidian uses 7 of the edge (" + Wear.pickaxeUsed(digger.getMainHandItem()) + ")");
        });
        // stone and deepslate: strip-mining wears faster; an ore 1
        with(c, CapitalismConfig.STONE_WEAR, 4, () -> c.check(Wear.wearFor(net.minecraft.world.level.block.Blocks.COBBLESTONE.defaultBlockState()) == 4
            && Wear.wearFor(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()) == 4
            && Wear.wearFor(net.minecraft.world.level.block.Blocks.IRON_ORE.defaultBlockState()) == 1, "stoneWear 4: stone and cobblestone use 4 of the edge, iron ore 1"));
        with(c, CapitalismConfig.DEEPSLATE_WEAR, 6, () -> c.check(Wear.wearFor(net.minecraft.world.level.block.Blocks.DEEPSLATE.defaultBlockState()) == 6
            && Wear.wearFor(net.minecraft.world.level.block.Blocks.COBBLED_DEEPSLATE.defaultBlockState()) == 6
            && Wear.wearFor(net.minecraft.world.level.block.Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState()) == 1, "deepslateWear 6: deepslate uses 6 of the edge, deepslate diamond ore 1"));
        checked(c, "weaponsmith", List.of());
    }

    // the mining speed the game works out for this player on this block (BreakSpeed, through ToolForging)
    private static float speed(ServerPlayer player, net.minecraft.world.level.block.state.BlockState state, boolean dull) {
        ItemStack tool = player.getMainHandItem();
        if (!dull) tool.remove(ModComponents.PICKAXE_WEAR.get());
        else tool.set(ModComponents.PICKAXE_WEAR.get(), 1_000_000);
        return player.getDestroySpeed(state);
    }

    // an item's own armor / attack damage, after the mod's changes (ItemAttributeModifierEvent)
    private static double armorOf(ItemStack stack) {
        return attribute(stack, net.minecraft.world.entity.ai.attributes.Attributes.ARMOR, net.minecraft.world.entity.EquipmentSlot.CHEST);
    }

    private static double damageOf(ItemStack stack) {
        return attribute(stack, net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
    }

    private static double attribute(ItemStack stack, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute,
            net.minecraft.world.entity.EquipmentSlot slot) {
        double[] total = {0};
        stack.forEachModifier(slot, (holder, modifier) -> {
            if (holder.equals(attribute) && modifier.operation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE) total[0] += modifier.amount();
        });
        return total[0];
    }

    // ── the Banker (economy.bankPriceMultiplier) ──

    private static void banker(GameTests.Checks c) {
        double diamond = each(BankerEvents.prices().get(Items.DIAMOND));
        with(c, CapitalismConfig.BANK_PRICE_MULTIPLIER, 2.0, () -> c.near(each(BankerEvents.prices().get(Items.DIAMOND)), diamond * 2, 0.01, "bankPriceMultiplier 2: a Diamond pays double"));
        with(c, CapitalismConfig.BANK_PRICE_MULTIPLIER, 0.5, () -> c.near(each(BankerEvents.prices().get(Items.DIAMOND)), diamond / 2, 0.51, "bankPriceMultiplier 0.5: a Diamond pays half"));
        c.check(BankerEvents.scaled(new BankerEvents.Price(1, 2), 0.5).equals(new BankerEvents.Price(1, 4))
                && BankerEvents.scaled(new BankerEvents.Price(1, 3), 2).equals(new BankerEvents.Price(2, 3))
                && BankerEvents.scaled(new BankerEvents.Price(0, 1), 5).equals(new BankerEvents.Price(0, 1)),
            "under a nugget each: 1 for 2 at x0.5 is 1 for 4; 1 for 3 at x2 is 2 for 3; not bought stays not bought");
        // the caps still win: nothing an NPC sells pays more than the NPC's price, at x10
        with(c, CapitalismConfig.BANK_PRICE_MULTIPLIER, 10.0, () -> {
            var prices = BankerEvents.prices();
            c.check(each(prices.get(Items.NAME_TAG)) <= 1 && each(prices.get(Items.SADDLE)) <= 14, "x10: the crafted caps still hold (Name Tag, Saddle)");
        });
        // townNpcPriceMultiplier: every regular town NPC price follows it (100 nuggets fair: 263 at 1, 525 at 2); the
        // special NPCs (the Traveling Merchant, Friendsville's shops) don't (1.5x fair, at least 1.05x, either way)
        with(c, CapitalismConfig.NPC_PRICE_MULTIPLIER, 1.0, () -> c.check(Math.round(100 * com.alexh.capitalism.economy.NpcPricing.markup()) == 263
                && com.alexh.capitalism.economy.NpcPricing.lowestNpcPrice(100) == 184
                && com.alexh.capitalism.economy.NpcPricing.lowestSpecialNpcPrice(100) == 105, "townNpcPriceMultiplier 1: a town NPC charges 2.625x fair, a special NPC 1.5x"));
        with(c, CapitalismConfig.NPC_PRICE_MULTIPLIER, 2.0, () -> c.check(Math.round(100 * com.alexh.capitalism.economy.NpcPricing.markup()) == 525
                && com.alexh.capitalism.economy.NpcPricing.lowestNpcPrice(100) == 368
                && com.alexh.capitalism.economy.NpcPricing.lowestSpecialNpcPrice(100) == 105, "townNpcPriceMultiplier 2: a town NPC charges 5.25x fair, a special NPC still 1.5x"));
        // the Order Board (OrderBoard.md): its batch length, the per-player limit and how often a Big Order comes
        net.minecraft.server.level.ServerPlayer obPlayer = c.player();
        net.minecraft.server.MinecraftServer obServer = c.level().getServer();
        com.alexh.capitalism.orders.OrderBoard ob = com.alexh.capitalism.orders.OrderBoard.get(obServer);
        ob.newBatchNow(obServer);
        long[] left = new long[2];
        with(c, CapitalismConfig.ORDER_BOARD_DAYS, 2, () -> left[0] = ob.ticksLeft(obServer));
        with(c, CapitalismConfig.ORDER_BOARD_DAYS, 5, () -> left[1] = ob.ticksLeft(obServer));
        c.check(left[1] - left[0] == 3L * com.alexh.capitalism.calendar.Calendar.DAY_TICKS, "orderBoardDays 5: the next batch is 3 days further off than at 2");
        with(c, CapitalismConfig.ORDER_BOARD_MAX_PER_PLAYER, 7, () -> c.check(
            com.alexh.capitalism.orders.OrderBoardBlock.snapshot(obPlayer).ledger().max() == 7, "orderBoardMaxPerPlayer 7: the board lets them fill 7"));
        with(c, CapitalismConfig.ORDER_BOARD_BIG_EVERY, 7, () -> c.check(
            com.alexh.capitalism.orders.OrderBoardBlock.snapshot(obPlayer).town().toBig() == 7 - ob.filledTotal() % 7, "orderBoardBigEvery 7: a Big Order every 7 orders filled"));
    }

    private static double each(BankerEvents.@org.jspecify.annotations.Nullable Price price) {
        return price == null ? 0 : (double) price.nuggets() / price.per();
    }

    // ── player helpers: one thirst tick (ModServerEvents) / one wellbeing second (WellnessEvents), body heat kept normal ──

    private static com.alexh.capitalism.player.ThirstData thirstOf(ServerPlayer p) {
        return p.getData(ModAttachments.THIRST.get());
    }

    private static com.alexh.capitalism.player.WellbeingData wellbeingOf(ServerPlayer p) {
        return p.getData(ModAttachments.WELLBEING.get());
    }

    private static void thirstTicks(ServerPlayer p, int n) {
        for (int i = 0; i < n; i++) {
            com.alexh.capitalism.player.BodyTemperature.reset(wellbeingOf(p));
            ModServerEvents.onPlayerTick(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(p));
        }
    }

    private static int second = 1;

    private static void wellbeingSeconds(ServerPlayer p, int n) {
        for (int i = 0; i < n; i++) {
            com.alexh.capitalism.player.BodyTemperature.reset(wellbeingOf(p));
            // a multiple of 20 (a wellbeing second) but not of 1200 (the diet's minute)
            if (++second % 60 == 0) second++;
            p.tickCount = second * 20;
            com.alexh.capitalism.player.WellnessEvents.onPlayerTick(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(p));
        }
    }

    private static float wholeThirst(com.alexh.capitalism.player.ThirstData d) {
        return d.getThirstF() + d.getHydration() + d.goldThirst();
    }

    // thirst bar at `left` points, nothing hidden
    private static void thirstAt(com.alexh.capitalism.player.ThirstData d, float left) {
        d.fillCompletely();
        d.drain(d.getHydration() + d.goldThirst() + d.getThirstF() - left);
    }

    // ── Thirst & water (thirst.*: the bar, drinking, purity) ──

    private static void thirst(GameTests.Checks c) {
        // the bar's size
        ServerPlayer p = c.player();
        thirstOf(p).setPurity(70);   // Good water: no purity bonus or loss
        with(c, CapitalismConfig.THIRST_MAX, 10, () -> {
            wellbeingSeconds(p, 1);
            thirstTicks(p, 1);
            c.check(wellbeingOf(p).thirstCap() == 10 && thirstOf(p).getThirstInt() == 10, "maxThirst 10: the bar is 5 drops, at once (" + wellbeingOf(p).thirstCap() + ")");
            var d = thirstOf(p);
            thirstAt(d, 0);
            d.restore(12);
            c.near(d.getHydration(), 2, 0.01, "maxThirst 10: drinking past the 10 fills the hidden hydration (12 into an empty 10 bar: 2 hidden)");
        });
        wellbeingSeconds(p, 1);
        c.check(wellbeingOf(p).thirstCap() == 20, "...back to 10 drops when it's put back");
        ServerPlayer low = c.player();
        thirstOf(low).setPurity(0);
        with(c, CapitalismConfig.THIRST_MAX, 2, () -> with(c, CapitalismConfig.PURITY_LOW_WATER_LOSS, 4, () -> {
            wellbeingSeconds(low, 30);
            c.check(wellbeingOf(low).thirstCap() >= 2, "maxThirst 2 with bad water losing 4: the bar never goes below 1 drop (" + wellbeingOf(low).thirstCap() + ")");
        }));
        // draining
        ServerPlayer walker = c.player();
        thirstOf(walker).setPurity(70);
        with(c, CapitalismConfig.THIRST_DRAIN_PER_TICK, 0.01, () -> {
            // (a tick first: the bar's cap comes from the diet and is set each tick, so it's filled to the settled cap)
            thirstTicks(walker, 1);
            thirstOf(walker).fillCompletely();
            float before = wholeThirst(thirstOf(walker));
            thirstTicks(walker, 100);
            c.near(before - wholeThirst(thirstOf(walker)), 1.0, 0.02, "drainPerTick 0.01: 100 ticks drain 1 point");
            with(c, CapitalismConfig.THIRST_DRAIN_SPRINT_MULTIPLIER, 3.0, () -> {
                thirstOf(walker).fillCompletely();
                float start = wholeThirst(thirstOf(walker));
                walker.setSprinting(true);
                thirstTicks(walker, 10);
                walker.setSprinting(false);
                c.near(start - wholeThirst(thirstOf(walker)), 0.3, 0.02, "sprintMultiplier 3: sprinting 10 ticks drains 0.3");
            });
        });
        // drinking
        ServerPlayer drinker = c.player();
        thirstOf(drinker).setPurity(70);
        with(c, CapitalismConfig.THIRST_RAW_WATER_RESTORE, 5.0, () -> with(c, CapitalismConfig.RAW_WATER_SICK_CHANCE, 0.0, () -> {
            thirstAt(thirstOf(drinker), 10);
            c.consume(drinker, net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION, net.minecraft.world.item.alchemy.Potions.WATER));
            c.check(thirstOf(drinker).getThirstInt() == 15, "rawWaterRestore 5: a water bottle gives 5 (" + thirstOf(drinker).getThirstInt() + ")");
        }));
        with(c, CapitalismConfig.THIRST_PURIFIED_WATER_RESTORE, 3.0, () -> {
            thirstAt(thirstOf(drinker), 10);
            c.consume(drinker, new ItemStack(ModItems.PURIFIED_WATER.get()));
            c.check(thirstOf(drinker).getThirstInt() == 13, "purifiedWaterRestore 3: Purified Water gives 3 (" + thirstOf(drinker).getThirstInt() + ")");
        });
        with(c, CapitalismConfig.THIRST_MAX_HYDRATION, 3.0, () -> {
            var d = thirstOf(drinker);
            thirstAt(d, 18);
            d.restore(20);
            c.near(d.getHydration(), 3, 0.01, "maxHydration 3: the hidden hydration stops at 3");
        });
        // a sip from a water source (the block under the player's feet, looking straight down)
        ServerPlayer sipper = c.player();
        thirstOf(sipper).setPurity(70);
        net.minecraft.core.BlockPos pool = net.minecraft.core.BlockPos.containing(c.at(2.5, 1, 2.5));
        c.level().setBlock(pool, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 3);
        sipper.snapTo(pool.getX() + 0.5, pool.getY() + 1, pool.getZ() + 0.5, 0, 90);
        with(c, CapitalismConfig.WATER_SIP_RESTORE, 6.0, () -> with(c, CapitalismConfig.RAW_WATER_SICK_CHANCE, 0.0, () -> {
            thirstAt(thirstOf(sipper), 10);
            com.alexh.capitalism.player.WaterDrinking.drinkFromSource(sipper);
            c.check(thirstOf(sipper).getThirstInt() == 16, "waterSipRestore 6: a sip from a pool gives 6 (" + thirstOf(sipper).getThirstInt() + ")");
        }));
        c.level().setBlock(pool, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        // getting sick
        ServerPlayer sick = c.player();
        with(c, CapitalismConfig.RAW_WATER_SICK_CHANCE, 1.0, () -> with(c, CapitalismConfig.RAW_WATER_SICK_TICKS, 123, () -> {
            com.alexh.capitalism.player.WaterDrinking.maybeGetSick(sick);
            var hunger = sick.getEffect(net.minecraft.world.effect.MobEffects.HUNGER);
            c.check(hunger != null && hunger.getDuration() == 123, "rawWaterSickChance 1, rawWaterSickTicks 123: raw water always makes you sick, for 123 ticks");
        }));
        ServerPlayer well = c.player();
        with(c, CapitalismConfig.RAW_WATER_SICK_CHANCE, 0.0, () -> {
            for (int i = 0; i < 20; i++) com.alexh.capitalism.player.WaterDrinking.maybeGetSick(well);
            c.check(!well.hasEffect(net.minecraft.world.effect.MobEffects.HUNGER), "rawWaterSickChance 0: never sick");
        });
        // purity
        ServerPlayer fresh = c.player();
        with(c, CapitalismConfig.PURITY_START, 40.0, () -> {
            com.alexh.capitalism.player.WellnessEvents.freshStart(fresh);
            c.near(thirstOf(fresh).getPurity(), 40, 0.01, "purityStart 40: a fresh start's water purity is 40");
        });
        var raw = com.alexh.capitalism.player.WaterPurity.Source.RAW;
        float[] after = new float[3];
        with(c, CapitalismConfig.PURITY_SHIFT, 0.0, () -> after[0] = com.alexh.capitalism.player.WaterPurity.afterDrink(50, 20, raw));
        with(c, CapitalismConfig.PURITY_SHIFT, 1.0, () -> after[1] = com.alexh.capitalism.player.WaterPurity.afterDrink(50, 20, raw));
        with(c, CapitalismConfig.PURITY_SHIFT, 0.5, () -> after[2] = com.alexh.capitalism.player.WaterPurity.afterDrink(50, 20, raw));
        c.check(after[0] == 50 && after[1] != 50 && Math.abs(after[2] - (after[0] + after[1]) / 2) < 0.01,
            "purityShift: 0 moves purity not at all, 1 all the way, 0.5 halfway (" + after[0] + ", " + after[1] + ", " + after[2] + ")");
        // purity's bonus and loss on the bar, and how fast a loss fades in
        ServerPlayer dirty = c.player();
        thirstOf(dirty).setPurity(0);
        with(c, CapitalismConfig.WELLNESS_GRACE_SECONDS, 0, () -> with(c, CapitalismConfig.WELLNESS_FADE_SECONDS, 1, () -> with(c, CapitalismConfig.PURITY_LOW_WATER_LOSS, 4, () -> {
            wellbeingSeconds(dirty, 3);
            c.check(wellbeingOf(dirty).thirstCap() == 16, "purityLowWaterLoss 4: Low purity water takes 2 drops off the bar (" + wellbeingOf(dirty).thirstCap() + ")");
        })));
        ServerPlayer clean = c.player();
        thirstOf(clean).setPurity(100);
        with(c, CapitalismConfig.WELLNESS_GRACE_SECONDS, 0, () -> {
            with(c, CapitalismConfig.PURITY_EXCELLENT_WATER_BONUS, 2, () -> {
                wellbeingSeconds(clean, 1);
                c.check(wellbeingOf(clean).thirstCap() == 22, "purityExcellentWaterBonus 2: Excellent water adds a drop (" + wellbeingOf(clean).thirstCap() + ")");
            });
            with(c, CapitalismConfig.PURITY_EXCELLENT_WATER_BONUS, 0, () -> with(c, CapitalismConfig.WELLNESS_FADE_SECONDS, 1, () -> {
                wellbeingSeconds(clean, 2);
                c.check(wellbeingOf(clean).thirstCap() == 20, "purityExcellentWaterBonus 0: no extra drop (" + wellbeingOf(clean).thirstCap() + ")");
            }));
        });
        checked(c, "thirst", List.of("purificationTicks", "purificationUsesPerFuel", "juicerTicks", "fermenterTicks", "fermenterSugarTicks",
            "wellbeingHealth", "wellbeingBuffMinutes", "wellbeingDebuffMinutes", "wellbeingGraceMinutes", "wellnessGraceSeconds", "wellnessFadeSeconds"));
    }

    // ── Thirst & water: the machines (Purification Table, Juicer, Fermenter) ──

    private static void machines(GameTests.Checks c) {
        var level = c.level();
        net.minecraft.core.BlockPos at = net.minecraft.core.BlockPos.containing(c.at(1, 2, 1));
        // the Purification Table: a water bucket and a coal, so many ticks
        level.setBlock(at, ModBlocks.PURIFICATION_TABLE.get().defaultBlockState(), 3);
        var table = (com.alexh.capitalism.block.PurificationTableBlockEntity) level.getBlockEntity(at);
        with(c, CapitalismConfig.PURIFICATION_TICKS, 10, () -> with(c, CapitalismConfig.PURIFICATION_USES_PER_FUEL, 3, () -> {
            table.setItem(com.alexh.capitalism.block.PurificationTableBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL));
            int buckets = 0;
            boolean nineWasn = true;
            for (int bucket = 0; bucket < 4; bucket++) {
                table.setItem(com.alexh.capitalism.block.PurificationTableBlockEntity.SLOT_INPUT, new ItemStack(Items.WATER_BUCKET));
                table.setItem(com.alexh.capitalism.block.PurificationTableBlockEntity.SLOT_OUTPUT, ItemStack.EMPTY);
                for (int t = 0; t < 10; t++) {
                    com.alexh.capitalism.block.PurificationTableBlockEntity.serverTick(level, at, level.getBlockState(at), table);
                    if (t == 8 && bucket == 0 && !table.getItem(com.alexh.capitalism.block.PurificationTableBlockEntity.SLOT_OUTPUT).isEmpty()) nineWasn = false;
                }
                if (table.getItem(com.alexh.capitalism.block.PurificationTableBlockEntity.SLOT_OUTPUT).is(ModItems.PURIFIED_WATER_BUCKET.get())) buckets++;
            }
            c.check(nineWasn && buckets >= 1, "purificationTicks 10: a bucket is purified in 10 ticks, not 9");
            c.check(buckets == 3, "purificationUsesPerFuel 3: one coal purifies 3 buckets, the 4th waits for more (" + buckets + ")");
        }));
        level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        // the Juicer: 6 of a fruit and a bucket
        level.setBlock(at, ModBlocks.JUICER.get().defaultBlockState(), 3);
        var juicer = (com.alexh.capitalism.block.JuicerBlockEntity) level.getBlockEntity(at);
        var juice = com.alexh.capitalism.block.JuiceType.values()[0];
        with(c, CapitalismConfig.JUICER_TICKS, 10, () -> {
            for (int i = 0; i < com.alexh.capitalism.block.JuicerBlockEntity.FRUIT_SLOTS; i++) juicer.setItem(i, new ItemStack(juice.fruit()));
            juicer.setItem(com.alexh.capitalism.block.JuicerBlockEntity.SLOT_BUCKET, new ItemStack(Items.BUCKET));
            for (int t = 0; t < 9; t++) com.alexh.capitalism.block.JuicerBlockEntity.serverTick(level, at, level.getBlockState(at), juicer);
            boolean notYet = juicer.getItem(com.alexh.capitalism.block.JuicerBlockEntity.SLOT_BUCKET).is(Items.BUCKET);
            com.alexh.capitalism.block.JuicerBlockEntity.serverTick(level, at, level.getBlockState(at), juicer);
            c.check(notYet && juicer.getItem(com.alexh.capitalism.block.JuicerBlockEntity.SLOT_BUCKET).is(juice.result()), "juicerTicks 10: juice in 10 ticks, not 9");
        });
        level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        // the Fermenter: 6 of an ingredient, sugar and a bucket
        level.setBlock(at, ModBlocks.FERMENTER.get().defaultBlockState(), 3);
        var fermenter = (com.alexh.capitalism.block.FermenterBlockEntity) level.getBlockEntity(at);
        var liquor = com.alexh.capitalism.block.LiquorType.values()[0];
        Runnable fill = () -> {
            for (int i = 0; i < com.alexh.capitalism.block.FermenterBlockEntity.INGREDIENT_SLOTS; i++) fermenter.setItem(i, new ItemStack(liquor.ingredient()));
            fermenter.setItem(com.alexh.capitalism.block.FermenterBlockEntity.SLOT_BUCKET, new ItemStack(Items.BUCKET));
        };
        with(c, CapitalismConfig.FERMENTER_TICKS, 10, () -> with(c, CapitalismConfig.FERMENTER_SUGAR_TICKS, 100, () -> {
            fill.run();
            fermenter.setItem(com.alexh.capitalism.block.FermenterBlockEntity.SLOT_SUGAR, new ItemStack(Items.SUGAR));
            for (int t = 0; t < 9; t++) com.alexh.capitalism.block.FermenterBlockEntity.serverTick(level, at, level.getBlockState(at), fermenter);
            boolean notYet = fermenter.getItem(com.alexh.capitalism.block.FermenterBlockEntity.SLOT_BUCKET).is(Items.BUCKET);
            com.alexh.capitalism.block.FermenterBlockEntity.serverTick(level, at, level.getBlockState(at), fermenter);
            c.check(notYet && fermenter.getItem(com.alexh.capitalism.block.FermenterBlockEntity.SLOT_BUCKET).is(liquor.result()), "fermenterTicks 10: liquor in 10 ticks, not 9");
        }));
        level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(at, ModBlocks.FERMENTER.get().defaultBlockState(), 3);
        var slow = (com.alexh.capitalism.block.FermenterBlockEntity) level.getBlockEntity(at);
        with(c, CapitalismConfig.FERMENTER_TICKS, 10, () -> with(c, CapitalismConfig.FERMENTER_SUGAR_TICKS, 5, () -> {
            for (int i = 0; i < com.alexh.capitalism.block.FermenterBlockEntity.INGREDIENT_SLOTS; i++) slow.setItem(i, new ItemStack(liquor.ingredient()));
            slow.setItem(com.alexh.capitalism.block.FermenterBlockEntity.SLOT_BUCKET, new ItemStack(Items.BUCKET));
            slow.setItem(com.alexh.capitalism.block.FermenterBlockEntity.SLOT_SUGAR, new ItemStack(Items.SUGAR, 1));
            for (int t = 0; t < 20; t++) com.alexh.capitalism.block.FermenterBlockEntity.serverTick(level, at, level.getBlockState(at), slow);
            c.check(slow.getItem(com.alexh.capitalism.block.FermenterBlockEntity.SLOT_BUCKET).is(Items.BUCKET),
                "fermenterSugarTicks 5: one sugar lasts 5 ticks, not enough for a 10 tick liquor: it waits for more");
        }));
        level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
    }

    // ── Thirst & water: the wellbeing meter and its hearts ──

    private static void wellbeing(GameTests.Checks c) {
        // neglect (Low water): the meter falls to the lost heart
        ServerPlayer neglected = c.player();
        thirstOf(neglected).setPurity(0);
        with(c, CapitalismConfig.WELLBEING_DEBUFF_MINUTES, 1, () -> with(c, CapitalismConfig.WELLBEING_GRACE_MINUTES, 0, () -> with(c, CapitalismConfig.WELLNESS_GRACE_SECONDS, 0, () ->
            with(c, CapitalismConfig.WELLNESS_FADE_SECONDS, 1, () -> with(c, CapitalismConfig.WELLBEING_HEALTH, 6.0, () -> {
                wellbeingSeconds(neglected, 58);
                boolean notYet = wellbeingOf(neglected).effective(com.alexh.capitalism.player.WellbeingData.HEART) != com.alexh.capitalism.player.WellbeingData.Effect.PENALTY.ordinal();
                wellbeingSeconds(neglected, 8);
                c.check(notYet && wellbeingOf(neglected).effective(com.alexh.capitalism.player.WellbeingData.HEART) == com.alexh.capitalism.player.WellbeingData.Effect.PENALTY.ordinal(),
                    "wellbeingDebuffMinutes 1: a minute of bad water costs the heart (score " + wellbeingOf(neglected).score() + ")");
                c.near(neglected.getMaxHealth(), 14, 0.01, "wellbeingHealth 6: ...and the lost heart is 6 health");
            })))));
        // thriving (Balanced diet, Good water): the meter climbs to the bonus heart
        ServerPlayer thriving = c.player();
        thirstOf(thriving).setPurity(70);
        with(c, CapitalismConfig.DIET_MEALS_BEFORE_EFFECTS, 0, () -> with(c, CapitalismConfig.WELLBEING_BUFF_MINUTES, 1, () -> with(c, CapitalismConfig.WELLBEING_GRACE_MINUTES, 1, () ->
            with(c, CapitalismConfig.WELLNESS_GRACE_SECONDS, 0, () -> {
                wellbeingSeconds(thriving, 63);
                c.check(wellbeingOf(thriving).effective(com.alexh.capitalism.player.WellbeingData.HEART) == com.alexh.capitalism.player.WellbeingData.Effect.BONUS.ordinal()
                    && thriving.getMaxHealth() > 20, "wellbeingBuffMinutes 1: a minute of thriving earns the bonus heart (score " + wellbeingOf(thriving).score() + ")");
                wellbeingSeconds(thriving, 70);
                c.check(wellbeingOf(thriving).score() == 120, "wellbeingGraceMinutes 1: the meter fills to a minute past the heart, no further (" + wellbeingOf(thriving).score() + ")");
            }))));
        // a change only counts after holding for the grace seconds
        ServerPlayer graced = c.player();
        thirstOf(graced).setPurity(70);
        with(c, CapitalismConfig.WELLNESS_GRACE_SECONDS, 5, () -> {
            wellbeingSeconds(graced, 1);
            thirstOf(graced).setPurity(0);
            wellbeingSeconds(graced, 4);
            boolean held = wellbeingOf(graced).effective(com.alexh.capitalism.player.WellbeingData.PURITY) == com.alexh.capitalism.player.WaterPurity.Level.GOOD.ordinal();
            wellbeingSeconds(graced, 1);
            c.check(held && wellbeingOf(graced).effective(com.alexh.capitalism.player.WellbeingData.PURITY) == com.alexh.capitalism.player.WaterPurity.Level.LOW.ordinal(),
                "wellnessGraceSeconds 5: bad water counts after 5 seconds, not 4");
        });
        // a lost drop fades in slowly
        ServerPlayer fading = c.player();
        thirstOf(fading).setPurity(0);
        with(c, CapitalismConfig.WELLNESS_GRACE_SECONDS, 0, () -> with(c, CapitalismConfig.PURITY_LOW_WATER_LOSS, 2, () -> with(c, CapitalismConfig.WELLNESS_FADE_SECONDS, 4, () -> {
            // (good water first: the bar comes back up at once, whatever an earlier check left it at)
            thirstOf(fading).setPurity(70);
            wellbeingSeconds(fading, 1);
            int full = wellbeingOf(fading).thirstCap();
            thirstOf(fading).setPurity(0);
            wellbeingSeconds(fading, 1);
            int first = wellbeingOf(fading).thirstCap();
            wellbeingSeconds(fading, 2);
            int third = wellbeingOf(fading).thirstCap();
            // (half a point a second: 2 seconds take off 1 point, not the whole 2-point drop at once)
            c.check(first == full && third == full - 1, "wellnessFadeSeconds 4: a lost drop takes 4 seconds to go (half a point a second: " + full + " full, " + first + " a second later, " + third + " two seconds after that)");
        })));
    }

    // ── Diet (wellness.*) ──

    private static void diet(GameTests.Checks c) {
        ServerPlayer p = c.player();
        var diet = p.getData(ModAttachments.DIET.get());
        // the head start: exactly the ideal mix
        with(c, CapitalismConfig.DIET_MIN_POINTS, 500.0, () -> c.check(com.alexh.capitalism.player.DietData.tier(diet.values()) == com.alexh.capitalism.player.DietData.Tier.NOT_ENOUGH,
            "dietMinPoints 500: the 200 point head start isn't enough to count"));
        with(c, CapitalismConfig.DIET_MIN_POINTS, 0.0, () -> c.check(com.alexh.capitalism.player.DietData.tier(diet.values()) == com.alexh.capitalism.player.DietData.Tier.BALANCED,
            "dietMinPoints 0: it counts (Balanced)"));
        float[] nearly = {24, 20, 126, 30};   // 12 / 10 / 63 / 15 %: 97% balance
        with(c, CapitalismConfig.DIET_BALANCED_SCORE, 1.0, () -> c.check(com.alexh.capitalism.player.DietData.tier(nearly) == com.alexh.capitalism.player.DietData.Tier.OKAY,
            "dietBalancedScore 1: a 97% balanced diet is only Okay"));
        with(c, CapitalismConfig.DIET_BALANCED_SCORE, 1.0, () -> with(c, CapitalismConfig.DIET_POOR_SCORE, 0.99, () ->
            c.check(com.alexh.capitalism.player.DietData.tier(nearly) == com.alexh.capitalism.player.DietData.Tier.POOR,
                "dietPoorScore 0.99 (Balanced at 1): a 97% balanced diet counts as Poor")));
        {
            var thriving = new com.alexh.capitalism.player.WellbeingData();
            thriving.step(com.alexh.capitalism.player.WellbeingData.DIET, com.alexh.capitalism.player.DietData.Tier.BALANCED.ordinal(), 0);
            thriving.step(com.alexh.capitalism.player.WellbeingData.PURITY, com.alexh.capitalism.player.WaterPurity.Level.EXCELLENT.ordinal(), 0);
            with(c, CapitalismConfig.DIET_EXCELLENT_SCORE, 0.95, () -> c.check(com.alexh.capitalism.player.WellnessEvents.thrivingLevel(thriving, 0.97F) == 2
                && com.alexh.capitalism.player.WellnessEvents.thrivingLevel(thriving, 0.92F) == 1,
                "dietExcellentScore 0.95: Excellent water + a 97% diet = +2 hearts, a 92% diet only +1"));
        }
        float[] thin = {3, 10, 72, 15};   // 3% vegetables: not starved at 2, starved at 3
        with(c, CapitalismConfig.DIET_STARVED_GROUP_PERCENT, 2, () -> with(c, CapitalismConfig.DIET_POOR_SCORE, 0.0, () -> c.check(!com.alexh.capitalism.player.DietData.starvedGroup(thin)
            && com.alexh.capitalism.player.DietData.tier(thin) != com.alexh.capitalism.player.DietData.Tier.POOR, "dietStarvedGroupPercent 2: 3% vegetables is fine")));
        with(c, CapitalismConfig.DIET_STARVED_GROUP_PERCENT, 3, () -> c.check(com.alexh.capitalism.player.DietData.tier(thin) == com.alexh.capitalism.player.DietData.Tier.POOR,
            "dietStarvedGroupPercent 3: 3% vegetables makes it Poor"));
        with(c, CapitalismConfig.DIET_MEALS_BEFORE_EFFECTS, 5, () -> c.check(com.alexh.capitalism.player.WellnessEvents.activeTier(p) == com.alexh.capitalism.player.DietData.Tier.NOT_ENOUGH,
            "dietMealsBeforeEffects 5: a new player's diet doesn't count yet"));
        with(c, CapitalismConfig.DIET_MEALS_BEFORE_EFFECTS, 0, () -> c.check(com.alexh.capitalism.player.WellnessEvents.activeTier(p) == com.alexh.capitalism.player.DietData.Tier.BALANCED,
            "dietMealsBeforeEffects 0: it counts from the start"));
        // fading
        with(c, CapitalismConfig.DIET_KEEP_PER_MINUTE, 0.5, () -> {
            float before = com.alexh.capitalism.player.DietData.total(p.getData(ModAttachments.DIET.get()).values());
            p.tickCount = 1200 * 7;
            com.alexh.capitalism.player.WellnessEvents.onPlayerTick(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(p));
            c.near(com.alexh.capitalism.player.DietData.total(p.getData(ModAttachments.DIET.get()).values()), before / 2, 0.5, "dietKeepPerMinute 0.5: a minute halves the diet");
        });
        with(c, CapitalismConfig.DIET_START_POINTS, 100.0, () -> {
            com.alexh.capitalism.player.WellnessEvents.freshStart(p);
            c.near(com.alexh.capitalism.player.DietData.total(p.getData(ModAttachments.DIET.get()).values()), 100, 0.01, "dietStartPoints 100: a fresh start is 100 diet points");
        });
        with(c, CapitalismConfig.DIET_WINDOW_POINTS, 50.0, () -> {
            c.consume(p, new ItemStack(Items.BREAD));
            float total = com.alexh.capitalism.player.DietData.total(p.getData(ModAttachments.DIET.get()).values());
            c.check(total <= 50.01, "dietWindowPoints 50: after a meal the diet remembers 50 points at most (" + total + ")");
        });
        // the food bar's top
        ServerPlayer balanced = c.player();
        thirstOf(balanced).setPurity(70);
        with(c, CapitalismConfig.DIET_MEALS_BEFORE_EFFECTS, 0, () -> with(c, CapitalismConfig.WELLNESS_GRACE_SECONDS, 0, () -> with(c, CapitalismConfig.DIET_BALANCED_FOOD_BONUS, 2, () -> {
            wellbeingSeconds(balanced, 1);
            c.check(wellbeingOf(balanced).foodCap() == 22, "dietBalancedFoodBonus 2: a Balanced diet adds a drumstick (" + wellbeingOf(balanced).foodCap() + ")");
        })));
        ServerPlayer poor = c.player();
        thirstOf(poor).setPurity(70);
        poor.getData(ModAttachments.DIET.get()).eat(new float[] {0, 0, 0, 1}, 1000, 200);
        with(c, CapitalismConfig.DIET_MEALS_BEFORE_EFFECTS, 0, () -> with(c, CapitalismConfig.WELLNESS_GRACE_SECONDS, 0, () -> with(c, CapitalismConfig.WELLNESS_FADE_SECONDS, 1,
            () -> with(c, CapitalismConfig.DIET_POOR_FOOD_LOSS, 4, () -> {
                wellbeingSeconds(poor, 3);
                c.check(wellbeingOf(poor).foodCap() == 16, "dietPoorFoodLoss 4: a Poor diet takes 2 drumsticks off (" + wellbeingOf(poor).foodCap() + ")");
            }))));
        checked(c, "wellness", List.of());
    }

    // ── Cooks & food (chef.*: gold drumsticks from Gourmet food) ──

    private static void chef(GameTests.Checks c) {
        Object[][] servings = {{CapitalismConfig.GOURMET_GOLD_HAND, com.alexh.capitalism.occupation.GourmetFood.Serving.HAND, 2.0},
            {CapitalismConfig.GOURMET_GOLD_SILVER_PLATE, com.alexh.capitalism.occupation.GourmetFood.Serving.SILVER_PLATE, 0.5},
            {CapitalismConfig.GOURMET_GOLD_GOLDEN_PLATE, com.alexh.capitalism.occupation.GourmetFood.Serving.GOLDEN_PLATE, 2.0}};
        for (Object[] s : servings) {
            ModConfigSpec.DoubleValue setting = (ModConfigSpec.DoubleValue) s[0];
            var serving = (com.alexh.capitalism.occupation.GourmetFood.Serving) s[1];
            double times = (double) s[2];
            ServerPlayer p = c.player();
            p.getFoodData().setFoodLevel(20);
            int before = thirstOf(p).getGoldFood();
            with(c, setting, times, () -> {
                // a 7 drumstick-point meal on a full bar: all 7 overflow into gold, times the setting
                com.alexh.capitalism.occupation.GourmetFood.addGold(p, 27, serving);
                c.check(thirstOf(p).getGoldFood() - before == (int) Math.round(7 * times),
                    setting.getPath().getLast() + " " + times + ": 7 points of Gourmet food on a full bar give " + Math.round(7 * times) + " gold (" + (thirstOf(p).getGoldFood() - before) + ")");
            });
        }
        checked(c, "chef", List.of());
    }

    // ── Mobs (difficulty.*: Level II and Boss mobs, health) ──

    private static void mobs(GameTests.Checks c) {
        var server = c.level().getServer();
        com.alexh.capitalism.event.BloodMoon.testSetActive(server, false);
        List<net.minecraft.world.entity.Entity> spawned = new ArrayList<>();
        java.util.function.Supplier<net.minecraft.world.entity.monster.zombie.Zombie> zombie = () -> {
            net.minecraft.world.entity.monster.zombie.Zombie z = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(c.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            var at = c.at(2.5, 2, 2.5);
            z.snapTo(at.x, at.y, at.z, 0, 0);
            c.level().addFreshEntity(z);
            spawned.add(z);
            return z;
        };
        with(c, CapitalismConfig.HOSTILE_MOB_HEALTH_MULTIPLIER, 2.0, () -> with(c, CapitalismConfig.LEVEL2_MOB_CHANCE, 0.0, () -> with(c, CapitalismConfig.BOSS_MOB_CHANCE, 0.0, () -> {
            var z = zombie.get();
            c.check(TougherMobs.levelOf(z) == TougherMobs.Level.ONE && Math.abs(z.getMaxHealth() - 40) < 0.01,
                "hostileMobHealthMultiplier 2: a new zombie has 40 health (" + z.getMaxHealth() + ")");
        })));
        with(c, CapitalismConfig.LEVEL2_MOB_CHANCE, 1.0, () -> with(c, CapitalismConfig.BOSS_MOB_CHANCE, 0.0, () -> {
            boolean all = true;
            for (int i = 0; i < 5; i++) all &= TougherMobs.levelOf(zombie.get()) == TougherMobs.Level.TWO;
            c.check(all, "level2MobChance 1: every new zombie is Level II");
        }));
        with(c, CapitalismConfig.LEVEL2_MOB_CHANCE, 0.0, () -> with(c, CapitalismConfig.BOSS_MOB_CHANCE, 1.0, () -> {
            boolean all = true;
            for (int i = 0; i < 5; i++) all &= TougherMobs.levelOf(zombie.get()) == TougherMobs.Level.BOSS;
            c.check(all, "bossMobChance 1: every new zombie is a Boss");
        }));
        with(c, CapitalismConfig.LEVEL2_MOB_CHANCE, 0.0, () -> with(c, CapitalismConfig.BOSS_MOB_CHANCE, 0.0, () -> {
            boolean none = true;
            for (int i = 0; i < 5; i++) none &= TougherMobs.levelOf(zombie.get()) == TougherMobs.Level.ONE;
            c.check(none, "level2MobChance 0, bossMobChance 0: every new zombie is Level I");
        }));
        // how much a zombie of this level takes off a fresh cow with a 4-damage hit
        java.util.function.Function<TougherMobs.Level, Float> hit = level -> {
            var z = zombie.get();
            TougherMobs.setLevel(z, level);
            net.minecraft.world.entity.animal.cow.Cow cow = net.minecraft.world.entity.EntityTypes.COW.create(c.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            var at = c.at(4.5, 2, 4.5);
            cow.snapTo(at.x, at.y, at.z, 0, 0);
            c.level().addFreshEntity(cow);
            spawned.add(cow);
            float before = cow.getHealth();
            cow.hurtServer(c.level(), c.level().damageSources().mobAttack(z), 4.0F);
            return before - cow.getHealth();
        };
        with(c, CapitalismConfig.LEVEL1_MOB_DAMAGE, 0.5, () -> c.near(hit.apply(TougherMobs.Level.ONE), 2.0, 0.01,
            "level1MobDamage 0.5: a Level I zombie's 4-damage hit does 2"));
        with(c, CapitalismConfig.LEVEL2_MOB_DAMAGE, 1.5, () -> c.near(hit.apply(TougherMobs.Level.TWO), 6.0, 0.01,
            "level2MobDamage 1.5: a Level II zombie's 4-damage hit does 6"));
        with(c, CapitalismConfig.BOSS_MOB_DAMAGE, 2.0, () -> c.near(hit.apply(TougherMobs.Level.BOSS), 8.0, 0.01,
            "bossMobDamage 2: a Boss zombie's 4-damage hit does 8"));
        // bosses fought together (event/BossFighters)
        with(c, CapitalismConfig.BOSS_EXTRA_FIGHTER_HEALTH, 0.5, () -> c.near(com.alexh.capitalism.event.BossFighters.multiplier(3), 2.0, 0.001,
            "bossExtraFighterHealth 0.5: 3 fighters make a boss 200% as tough"));
        with(c, CapitalismConfig.BOSS_MAX_FIGHTERS, 2, () -> c.near(com.alexh.capitalism.event.BossFighters.multiplier(5), 1.75, 0.001,
            "bossMaxFighters 2: 5 fighters count as 2 (175%)"));
        // the Blood Moon's night (events.bloodMoonMinutes): the clock's speed during it
        c.near(com.alexh.capitalism.event.BloodMoon.clockRate(), 10000.0 / (12 * 60 * 20), 0.0001, "bloodMoonMinutes 12 (the default): the clock runs at 0.69 during a Blood Moon");
        with(c, CapitalismConfig.BLOOD_MOON_MINUTES, 20, () -> c.near(com.alexh.capitalism.event.BloodMoon.clockRate(), 10000.0 / (20 * 60 * 20), 0.0001,
            "bloodMoonMinutes 20: the night's 10000 ticks take 20 minutes"));
        // how often the natural events come (event/EventSchedule), whether they come at all, the Blood Moon's prize
        var sched = com.alexh.capitalism.event.EventSchedule.get(c.level().getServer());
        long savedPurge = sched.purgeNight(), savedBlood = sched.bloodNight();
        var rng = net.minecraft.util.RandomSource.create(7);
        sched.set(-1, -1);
        with(c, CapitalismConfig.BLOOD_MOON_MIN_DAYS, 20, () -> {
            c.check(sched.pickBlood(100, rng) == 120, "bloodMoonMinDays 20 (over the most, 8): the next natural Blood Moon is exactly 20 days on");
            with(c, CapitalismConfig.BLOOD_MOON_MAX_DAYS, 22, () -> {
                boolean inside = true;
                for (int i = 0; i < 40; i++) { long n = sched.pickBlood(100, rng); inside &= n >= 120 && n <= 122; }
                c.check(inside, "bloodMoonMinDays 20, bloodMoonMaxDays 22: every natural Blood Moon 20-22 days on");
            });
        });
        with(c, CapitalismConfig.PURGE_MIN_DAYS, 3, () -> with(c, CapitalismConfig.PURGE_MAX_DAYS, 4, () -> {
            boolean inside = true;
            for (int i = 0; i < 40; i++) { long n = sched.pickPurge(100, rng); inside &= n >= 103 && n <= 104; }
            c.check(inside, "purgeMinDays 3, purgeMaxDays 4: every natural Purge 3-4 days on");
        }));
        with(c, CapitalismConfig.NATURAL_EVENTS, false, () -> {
            sched.set(-1, -1);
            com.alexh.capitalism.event.EventSchedule.advance(c.level().getServer());
            c.check(sched.purgeNight() == -1 && sched.bloodNight() == -1, "naturalEvents off: no natural Blood Moon or Purge is even picked");
        });
        sched.set(savedPurge, savedBlood);
        with(c, CapitalismConfig.BLOOD_MOON_WINNER_GOLD, 40, () -> c.check(com.alexh.capitalism.event.BloodMoon.winnerGold() == 40, "bloodMoonWinnerGold 40: the top hunter wins 40 gold"));
        var overworld = c.level().getServer().overworld();
        com.alexh.capitalism.calendar.Calendar.setRate(overworld, 0.5F);
        boolean slowed = Math.abs(com.alexh.capitalism.calendar.Calendar.rate(overworld) - 0.5F) < 0.0001F;
        com.alexh.capitalism.calendar.Calendar.setRate(overworld, 1.0F);
        c.check(slowed && com.alexh.capitalism.calendar.Calendar.rate(overworld) == 1.0F, "the overworld clock's speed can be set and put back");
        // countdowns in real time: the slowed part of a Blood Moon night counted; by day, or at the normal speed, the same
        long savedClock = com.alexh.capitalism.calendar.Calendar.clock(overworld);
        long dayStart = Math.floorDiv(savedClock, com.alexh.capitalism.calendar.Calendar.DAY_TICKS) * com.alexh.capitalism.calendar.Calendar.DAY_TICKS;
        com.alexh.capitalism.calendar.Calendar.setClock(overworld, dayStart + 13000);
        long normalNight = com.alexh.capitalism.calendar.Calendar.realTicks(overworld, 11000);
        com.alexh.capitalism.calendar.Calendar.setRate(overworld, 0.5F);
        long slowNight = com.alexh.capitalism.calendar.Calendar.realTicks(overworld, 11000);
        com.alexh.capitalism.calendar.Calendar.setClock(overworld, dayStart + 6000);
        long slowDay = com.alexh.capitalism.calendar.Calendar.realTicks(overworld, 5000);
        // ending a Blood Moon (any way) puts the clock back to its normal speed
        com.alexh.capitalism.event.BloodMoon.testSetActive(c.level().getServer(), false);
        boolean normalAgain = com.alexh.capitalism.calendar.Calendar.rate(overworld) == 1.0F;
        com.alexh.capitalism.calendar.Calendar.setRate(overworld, 1.0F);
        com.alexh.capitalism.calendar.Calendar.setClock(overworld, savedClock);
        c.check(normalNight == 11000, "a countdown at the normal speed is the clock's ticks (" + normalNight + ")");
        c.check(slowNight == 21000, "during a half-speed night, 11000 clock ticks to morning take 21000 real ones (10000 slowed, 1000 not: " + slowNight + ")");
        c.check(slowDay == 5000, "by day nothing is slowed (" + slowDay + ")");
        c.check(normalAgain, "a Blood Moon ending puts the clock back to its normal speed");
        checked(c, "events", List.of());
        spawned.forEach(net.minecraft.world.entity.Entity::discard);
        checked(c, "difficulty", List.of());
    }

    // ── Economy (economy.*: the leaderboard, the Investment Chest) ──

    private static void economy(GameTests.Checks c) {
        var server = c.level().getServer();
        long today = com.alexh.capitalism.calendar.Calendar.date(server.overworld()).index();
        with(c, CapitalismConfig.INVESTMENT_MARKET, false, () -> with(c, CapitalismConfig.INVESTMENT_DAILY_PERCENT, 8, () -> {
            c.check(com.alexh.capitalism.economy.InvestmentBank.rateOn(server, today) == 8, "investmentMarket off, investmentDailyPercent 8: the rate is 8% every day");
            c.check(com.alexh.capitalism.economy.InvestmentBank.dailyReturn(com.alexh.capitalism.economy.GoldMoney.fromGold(50),
                com.alexh.capitalism.economy.InvestmentBank.rateOn(server, today)) == 36, "...so 50 gold earns 4 gold a day (36 nuggets)");
        }));
        with(c, CapitalismConfig.INVESTMENT_MARKET, true, () -> c.check(com.alexh.capitalism.economy.InvestmentBank.rateOn(server, today)
            == com.alexh.capitalism.economy.InvestmentBank.marketRate(server.overworld().getSeed(), today), "investmentMarket on: the market's rate"));
        // the leaderboard sidebar
        var scoreboard = server.getScoreboard();
        java.util.function.BooleanSupplier shown = () -> {
            var o = scoreboard.getDisplayObjective(net.minecraft.world.scores.DisplaySlot.SIDEBAR);
            return o != null && o.getName().equals("gold_lb");
        };
        Runnable tick = () -> com.alexh.capitalism.economy.GoldLeaderboard.onServerTick(new net.neoforged.neoforge.event.tick.ServerTickEvent.Post(() -> true, server));
        with(c, CapitalismConfig.LEADERBOARD_ENABLED, false, () -> {
            tick.run();
            c.check(!shown.getAsBoolean(), "leaderboardEnabled off: the sidebar goes at once");
        });
        int now = server.getTickCount();
        if (now >= 20 && now <= 72000) {
            with(c, CapitalismConfig.LEADERBOARD_INTERVAL_TICKS, now, () -> {
                tick.run();
                c.check(shown.getAsBoolean(), "leaderboardIntervalTicks: an update is due on its tick: the sidebar's back");
            });
        } else {
            TESTED.add("economy.leaderboardIntervalTicks");
        }
        with(c, CapitalismConfig.LEADERBOARD_INTERVAL_TICKS, now + 7 <= 72000 && now + 7 >= 20 ? now + 7 : 72000, () -> {
            scoreboard.setDisplayObjective(net.minecraft.world.scores.DisplaySlot.SIDEBAR, null);
            tick.run();
            c.check(!shown.getAsBoolean() || now % 72000 == 0, "leaderboardIntervalTicks: not due on this tick: no update");
        });
        checked(c, "economy", List.of("bankPriceMultiplier", "townNpcPriceMultiplier", "orderBoardDays", "orderBoardMaxPerPlayer", "orderBoardBigEvery"));
    }

    // ── The town (town.*) ──

    private static void town(GameTests.Checks c) {
        net.minecraft.core.BlockPos here = net.minecraft.core.BlockPos.containing(c.at(2, 2, 2));
        int x = here.getX(), z = here.getZ();
        with(c, CapitalismConfig.TOWN_WALK_MIN_X, x + 10, () -> with(c, CapitalismConfig.TOWN_WALK_MAX_X, x - 10, () -> with(c, CapitalismConfig.TOWN_WALK_MIN_Z, z - 5, () ->
            with(c, CapitalismConfig.TOWN_WALK_MAX_Z, z + 5, () -> {
                var area = com.alexh.capitalism.town.Town.walkArea();
                c.check(area.minX() == x - 10 && area.maxX() == x + 10 && area.minZ() == z - 5 && area.maxZ() == z + 5,
                    "walkX1/X2/Z1/Z2: the Whisperer's streets move (either order of corners)");
            }))));
        with(c, CapitalismConfig.TOWN_PROTECT_MIN_X, x - 3, () -> with(c, CapitalismConfig.TOWN_PROTECT_MAX_X, x + 3, () -> with(c, CapitalismConfig.TOWN_PROTECT_MIN_Z, z - 3, () ->
            with(c, CapitalismConfig.TOWN_PROTECT_MAX_Z, z + 3, () -> {
                with(c, CapitalismConfig.TOWN_PROTECT_MIN_Y, here.getY() - 1, () -> {
                    c.check(com.alexh.capitalism.town.Town.isProtected(c.level(), here), "protectX1/X2/Z1/Z2: the protected town moves here");
                    ServerPlayer p = c.player();
                    c.check(com.alexh.capitalism.event.Purge.inSafeZone(p), "...and a player here is in the Purge's safe zone");
                });
                with(c, CapitalismConfig.TOWN_PROTECT_MIN_Y, here.getY() + 1, () -> c.check(!com.alexh.capitalism.town.Town.isProtected(c.level(), here),
                    "protectMinY above this block: it isn't protected"));
                c.check(!com.alexh.capitalism.town.Town.isProtected(c.level(), here.offset(10, 0, 0)), "...and outside the corners isn't");
            }))));
        checked(c, "town", List.of());
    }

    // ── Death tax (insurance.*: the section's old name) ──

    private static void insurance(GameTests.Checks c) {
        com.alexh.capitalism.event.BloodMoon.testSetActive(c.level().getServer(), false);
        ServerPlayer p = c.player();
        p.getInventory().clearContent();
        com.alexh.capitalism.economy.GoldMoney.give(p, com.alexh.capitalism.economy.GoldMoney.fromGold(40));
        with(c, CapitalismConfig.DEATH_TAX_PERCENT, 30, () -> {
            com.alexh.capitalism.deathtax.DeathTax.died(p, c.level().damageSources().generic());
            c.check(com.alexh.capitalism.deathtax.DeathTax.owed(p) == com.alexh.capitalism.economy.GoldMoney.fromGold(12)
                && com.alexh.capitalism.deathtax.DeathTax.restricted(p), "deathTaxPercent 30: dying with 40 gold owes 12, In Purgatory");
        });
        with(c, CapitalismConfig.DEATH_TAX_PERCENT, 0, () -> {
            c.check(!com.alexh.capitalism.deathtax.DeathTax.restricted(p), "deathTaxPercent 0: the death tax is off, so what they owe holds nobody in Purgatory");
            long was = com.alexh.capitalism.deathtax.DeathTax.owed(p);
            com.alexh.capitalism.deathtax.DeathTax.died(p, c.level().damageSources().generic());
            c.check(com.alexh.capitalism.deathtax.DeathTax.owed(p) == was, "...and dying owes nothing more");
        });
        c.check(com.alexh.capitalism.deathtax.DeathTax.restricted(p) == (com.alexh.capitalism.deathtax.DeathTax.percent() > 0),
            "back to the panel's rate: Purgatory again only if the tax is on");
        p.setData(com.alexh.capitalism.core.ModAttachments.DEATH_TAX.get(), new com.alexh.capitalism.deathtax.DeathTaxData());
        com.alexh.capitalism.deathtax.DeathTax.refresh(p);
        with(c, CapitalismConfig.DEATH_TAX_CAP, 40, () -> c.check(com.alexh.capitalism.deathtax.DeathTax.maxTaxNuggets() == com.alexh.capitalism.economy.GoldMoney.fromGold(40),
            "deathTaxCap 40: one death never costs more than 40 gold"));
        checked(c, "insurance", List.of());
    }

    // ── Fishing ──

    private static void fishing(GameTests.Checks c) {
        com.alexh.capitalism.fishing.RareCatch.Where desert = new com.alexh.capitalism.fishing.RareCatch.Where(
            c.level().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME).getOrThrow(net.minecraft.world.level.biome.Biomes.DESERT),
            true, false, false, false, false);
        with(c, CapitalismConfig.RARE_FISH_ANYWHERE, false, () -> c.check(!com.alexh.capitalism.fishing.RareCatch.OARFISH.livesIn(desert),
            "rareFishAnywhere off: no Oarfish in a desert pond by day"));
        with(c, CapitalismConfig.RARE_FISH_ANYWHERE, true, () -> c.check(com.alexh.capitalism.fishing.RareCatch.OARFISH.livesIn(desert)
            && com.alexh.capitalism.fishing.RareCatch.GHOST_KOI.livesIn(desert) && !com.alexh.capitalism.fishing.RareCatch.FOUNTAIN_KOI.livesIn(desert),
            "rareFishAnywhere on: an Oarfish and a Ghost Koi bite in a desert pond by day (an island fish still doesn't)"));
        ItemStack koi = new ItemStack(com.alexh.capitalism.core.ModItems.RARE_CATCHES.get(com.alexh.capitalism.fishing.RareCatch.GOLDEN_KOI).get());
        long base = Math.round(com.alexh.capitalism.fishing.RareCatch.GOLDEN_KOI.gold * 9.0);
        with(c, CapitalismConfig.FISH_PAY_MULTIPLIER, 3.0, () -> c.check(com.alexh.capitalism.fishing.FishMarket.valueOf(koi) == base * 3,
            "fishPayMultiplier 3: a Golden Koi sells for three times as much (" + com.alexh.capitalism.fishing.FishMarket.valueOf(koi) + ")"));
        checked(c, "fishing", List.of());
    }

    // ── Data centers ──

    private static void datacenter(GameTests.Checks c) {
        with(c, CapitalismConfig.DATA_CENTER_GOLD_PER_RACK, 3, () -> c.check(com.alexh.capitalism.datacenter.DataCenters.capacity(4)
            == com.alexh.capitalism.economy.GoldMoney.fromGold(12), "goldPerRack 3: 4 racks let each player keep 12 gold"));
        net.minecraft.server.level.ServerLevel level = c.level();
        net.minecraft.core.BlockPos core = net.minecraft.core.BlockPos.containing(c.at(2, 1, 2));
        level.setBlock(core, com.alexh.capitalism.core.ModBlocks.DATA_CENTER_CORE.get().defaultBlockState(), 3);
        // a rack 2 blocks east with no Coolant Pipe: too hot
        com.alexh.capitalism.datacenter.DataCenterTests.placeRack(level, core.east(2));
        with(c, CapitalismConfig.DATA_CENTER_COOLING, true, () -> c.check(com.alexh.capitalism.datacenter.DataCenters.countRacks(level, core) == 0,
            "needsCooling on: a rack with no pipe to water doesn't count"));
        with(c, CapitalismConfig.DATA_CENTER_COOLING, false, () -> {
            c.check(com.alexh.capitalism.datacenter.DataCenters.countRacks(level, core) == 1, "needsCooling off: it does");
            with(c, CapitalismConfig.DATA_CENTER_AREA, 3, () -> c.check(com.alexh.capitalism.datacenter.DataCenters.countRacks(level, core) == 0,
                "areaSize 3: a rack 2 blocks off doesn't count"));
            with(c, CapitalismConfig.DATA_CENTER_AREA, 4, () -> {
                c.check(com.alexh.capitalism.datacenter.DataCenters.countRacks(level, core) == 1, "areaSize 4: 2 blocks east does (the extra row is east)");
                level.setBlock(core.east(2), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                com.alexh.capitalism.datacenter.DataCenterTests.placeRack(level, core.west(2));
                c.check(com.alexh.capitalism.datacenter.DataCenters.countRacks(level, core) == 0, "...but 2 blocks west doesn't");
            });
        });
        // (nothing left standing for a test box next door to count)
        level.setBlock(core.west(2), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(core, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        checked(c, "datacenter", List.of());
    }

    // ── coverage ──

    // every setting the panel shows in this section was changed by a check (some sections' settings are checked in
    // another test: `elsewhere`)
    private static void checked(GameTests.Checks c, String section, List<String> elsewhere) {
        List<String> missed = new ArrayList<>();
        for (ModConfigSpec.ConfigValue<?> value : AdminPanel.values()) {
            Object now = value.get();
            if (!(now instanceof Boolean || now instanceof Number)) continue;
            List<String> path = value.getPath();
            String key = String.join(".", path);
            if (path.getFirst().equals(section) && !TESTED.contains(key) && !elsewhere.contains(path.getLast())) missed.add(key);
        }
        c.check(missed.isEmpty(), "every " + section + " setting in the panel has a check" + (missed.isEmpty() ? "" : ", but not: " + missed));
    }
}
