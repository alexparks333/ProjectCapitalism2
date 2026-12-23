package com.alexh.capitalism.core;

import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

public class CapitalismConfig {

    // ── Thirst ──────────────────────────────────────────────────────────────
    public static ModConfigSpec.IntValue THIRST_MAX;
    public static ModConfigSpec.DoubleValue THIRST_DRAIN_PER_TICK;
    public static ModConfigSpec.DoubleValue THIRST_DRAIN_SPRINT_MULTIPLIER;
    public static ModConfigSpec.DoubleValue THIRST_RAW_WATER_RESTORE;
    public static ModConfigSpec.DoubleValue THIRST_PURIFIED_WATER_RESTORE;
    public static ModConfigSpec.DoubleValue THIRST_MAX_HYDRATION;
    public static ModConfigSpec.IntValue PURIFICATION_TICKS;
    public static ModConfigSpec.IntValue PURIFICATION_USES_PER_FUEL;
    public static ModConfigSpec.IntValue JUICER_TICKS;
    public static ModConfigSpec.IntValue FERMENTER_TICKS;
    public static ModConfigSpec.IntValue FERMENTER_SUGAR_TICKS;

    // ── Chef ─────────────────────────────────────────────────────────────────
    public static ModConfigSpec.DoubleValue CHEF_GOURMET_HUNGER_MULTIPLIER;
    public static ModConfigSpec.DoubleValue CHEF_GOURMET_SPEED_MULTIPLIER;
    public static ModConfigSpec.DoubleValue CHEF_NERF_HUNGER_MULTIPLIER;
    public static ModConfigSpec.DoubleValue CHEF_NERF_SPEED_MULTIPLIER;

    // ── Economy ──────────────────────────────────────────────────────────────
    public static ModConfigSpec.IntValue STARTING_BALANCE;
    public static ModConfigSpec.ConfigValue<List<? extends String>> BANK_PRICES;
    public static ModConfigSpec.IntValue INVESTMENT_DAILY_PERCENT;
    public static ModConfigSpec.BooleanValue INVESTMENT_MARKET;
    public static ModConfigSpec.BooleanValue LEADERBOARD_ENABLED;
    public static ModConfigSpec.IntValue LEADERBOARD_INTERVAL_TICKS;

    // ── Wellness ─────────────────────────────────────────────────────────────
    public static ModConfigSpec.DoubleValue DIET_KEEP_PER_MINUTE;
    public static ModConfigSpec.DoubleValue DIET_MIN_POINTS;
    public static ModConfigSpec.DoubleValue DIET_BALANCED_SCORE;
    public static ModConfigSpec.DoubleValue DIET_POOR_SCORE;
    public static ModConfigSpec.DoubleValue DIET_EXCELLENT_SCORE;
    public static ModConfigSpec.IntValue DIET_STARVED_GROUP_PERCENT;
    public static ModConfigSpec.IntValue DIET_BALANCED_FOOD_BONUS;
    public static ModConfigSpec.DoubleValue DIET_START_POINTS;
    public static ModConfigSpec.DoubleValue DIET_WINDOW_POINTS;
    public static ModConfigSpec.IntValue DIET_MEALS_BEFORE_EFFECTS;
    public static ModConfigSpec.DoubleValue WATER_SIP_RESTORE;
    public static ModConfigSpec.DoubleValue RAW_WATER_SICK_CHANCE;
    public static ModConfigSpec.IntValue RAW_WATER_SICK_TICKS;
    public static ModConfigSpec.DoubleValue PURITY_START;
    public static ModConfigSpec.DoubleValue PURITY_SHIFT;
    public static ModConfigSpec.IntValue PURITY_LOW_WATER_LOSS;
    public static ModConfigSpec.IntValue PURITY_EXCELLENT_WATER_BONUS;
    public static ModConfigSpec.DoubleValue WELLBEING_HEALTH;
    public static ModConfigSpec.IntValue WELLBEING_BUFF_MINUTES;
    public static ModConfigSpec.IntValue WELLBEING_GRACE_MINUTES;
    public static ModConfigSpec.IntValue WELLBEING_DEBUFF_MINUTES;
    public static ModConfigSpec.IntValue WELLNESS_GRACE_SECONDS;
    public static ModConfigSpec.IntValue WELLNESS_FADE_SECONDS;
    public static ModConfigSpec.IntValue DIET_POOR_FOOD_LOSS;

    // ── Occupations ──────────────────────────────────────────────────────────
    public static ModConfigSpec.IntValue SWORD_HITS_BEFORE_DULL;
    public static ModConfigSpec.DoubleValue DULL_DAMAGE_MULTIPLIER;
    public static ModConfigSpec.IntValue PICKAXE_BLOCKS_BEFORE_DULL;
    public static ModConfigSpec.IntValue ARMOR_HITS_BEFORE_DENTED;
    public static ModConfigSpec.DoubleValue BANK_PRICE_MULTIPLIER, NPC_PRICE_MULTIPLIER;
    // the Order Board (OrderBoard.md)
    public static ModConfigSpec.IntValue ORDER_BOARD_DAYS, ORDER_BOARD_MAX_PER_PLAYER, ORDER_BOARD_BIG_EVERY;
    // what a crafted (or found) sword rolls: weaponsmith/SwordForging
    public static ModConfigSpec.IntValue SWORD_EDGE_MIN, SWORD_EDGE_MAX, SMITH_SWORD_EDGE_MIN, SMITH_SWORD_EDGE_MAX, SWORD_GRAIL_EDGE;
    public static ModConfigSpec.IntValue SWORD_SHARPNESS_MIN, SWORD_SHARPNESS_MAX, SMITH_SWORD_SHARPNESS_MIN, SMITH_SWORD_SHARPNESS_MAX, SWORD_GRAIL_SHARPNESS;
    public static ModConfigSpec.IntValue SWORD_GRAIL_ODDS;
    // a sword's edge by material (x its rolled edge): weaponsmith/Sharpness
    public static ModConfigSpec.DoubleValue SWORD_EDGE_WOOD, SWORD_EDGE_STONE, SWORD_EDGE_COPPER, SWORD_EDGE_GOLD, SWORD_EDGE_IRON, SWORD_EDGE_DIAMOND, SWORD_EDGE_NETHERITE;
    // what a crafted (or found) pickaxe, shovel or axe rolls: weaponsmith/ToolForging
    public static ModConfigSpec.IntValue TOOL_EFFICIENCY_MIN, TOOL_EFFICIENCY_MAX, SMITH_TOOL_EFFICIENCY_MIN, SMITH_TOOL_EFFICIENCY_MAX, TOOL_GRAIL_EFFICIENCY, TOOL_GRAIL_ODDS;
    public static ModConfigSpec.IntValue ARMOR_PROTECTION_MIN, ARMOR_PROTECTION_MAX, SMITH_ARMOR_PROTECTION_MIN, SMITH_ARMOR_PROTECTION_MAX, ARMOR_GRAIL_PROTECTION, ARMOR_GRAIL_ODDS;
    // tool and armor wear by material (x the iron figure), and what being worn out does: weaponsmith/Wear
    public static ModConfigSpec.DoubleValue TOOL_WEAR_WOOD, TOOL_WEAR_STONE, TOOL_WEAR_COPPER, TOOL_WEAR_GOLD, TOOL_WEAR_DIAMOND, TOOL_WEAR_NETHERITE;
    public static ModConfigSpec.DoubleValue ARMOR_WEAR_LEATHER, ARMOR_WEAR_CHAINMAIL, ARMOR_WEAR_COPPER, ARMOR_WEAR_GOLD, ARMOR_WEAR_TURTLE, ARMOR_WEAR_DIAMOND, ARMOR_WEAR_NETHERITE;
    public static ModConfigSpec.IntValue OBSIDIAN_WEAR;
    public static ModConfigSpec.IntValue STONE_WEAR;
    public static ModConfigSpec.IntValue DEEPSLATE_WEAR;
    public static ModConfigSpec.DoubleValue DULL_TOOL_SPEED, DENTED_ARMOR_SHARE;
    public static ModConfigSpec.DoubleValue HOSTILE_MOB_HEALTH_MULTIPLIER, LEVEL1_MOB_DAMAGE;
    public static ModConfigSpec.DoubleValue BOSS_EXTRA_FIGHTER_HEALTH;
    public static ModConfigSpec.IntValue BOSS_MAX_FIGHTERS;
    public static ModConfigSpec.IntValue BLOOD_MOON_MINUTES;
    public static ModConfigSpec.BooleanValue NATURAL_EVENTS;
    public static ModConfigSpec.BooleanValue RARE_FISH_ANYWHERE;
    public static ModConfigSpec.IntValue DATA_CENTER_GOLD_PER_RACK, DATA_CENTER_AREA;
    public static ModConfigSpec.BooleanValue DATA_CENTER_COOLING;
    public static ModConfigSpec.DoubleValue FISH_PAY_MULTIPLIER;
    public static ModConfigSpec.IntValue BLOOD_MOON_MIN_DAYS, BLOOD_MOON_MAX_DAYS, PURGE_MIN_DAYS, PURGE_MAX_DAYS, BLOOD_MOON_WINNER_GOLD;
    public static ModConfigSpec.DoubleValue LEVEL2_MOB_CHANCE;
    public static ModConfigSpec.DoubleValue BOSS_MOB_CHANCE;
    public static ModConfigSpec.DoubleValue LEVEL2_MOB_DAMAGE, BOSS_MOB_DAMAGE;
    public static ModConfigSpec.DoubleValue GOURMET_GOLD_HAND;
    public static ModConfigSpec.DoubleValue GOURMET_GOLD_SILVER_PLATE;
    public static ModConfigSpec.DoubleValue GOURMET_GOLD_GOLDEN_PLATE;
    public static ModConfigSpec.IntValue JOB_CHANGE_COST;
    public static ModConfigSpec.IntValue JOB_CHANGE_COOLDOWN_DAYS;
    public static ModConfigSpec.IntValue NEW_PLAYER_GRACE_MINUTES;

    // ── Events ───────────────────────────────────────────────────────────────

    // The death tax (deathtax/DeathTax, Insurance.md): its rate (0 = off) and its cap
    public static ModConfigSpec.IntValue DEATH_TAX_PERCENT;
    public static ModConfigSpec.IntValue DEATH_TAX_CAP;

    // Banker prices (Economy.md), in gold NUGGETS (9 = 1 gold): "N" a piece, or "N/M" for N nuggets per M pieces.
    // Priced by the time it takes to get one and how farmable it is, aiming at about 25 to 60 gold an hour for steady
    // work (chopping, mining, farming, fighting), more for rare or risky things (diamonds, the Nether, the End), less
    // for things automatic farms pour out (bamboo, sugar cane, melons, iron). For scale: Steak is 3 nuggets at the Cook,
    // a feast 8 gold, the River Queen 350 gold. No money loops: anything craftable sells for less than what it's made
    // from (a Golden Apple costs 8 gold, Raw Gold smelts into a whole ingot, 4 Rabbit Hide make a Leather, Netherite = 4
    // scrap + 4 gold), Arrows aren't bought (4 from a flint, a feather and a stick), and nothing pays more than an NPC
    // shop could sell it for (BankerEvents caps that).
    // (the list as it shipped up to version 5; DEFAULT_BANK_PRICES below is this with BANK_PRICE_CHANGES_V6 and
    // BANK_PRICES_ADDED_V6 applied, and economy/BankPriceUpgrade brings an existing server's list up to date the same way)
    private static final List<String> BANK_PRICES_V5 = List.of(
        // Wood: a log a nugget (a tree is 4 to 7 logs; 25-35 gold an hour chopping). Bamboo grows like mad
        "minecraft:oak_log=1", "minecraft:spruce_log=1", "minecraft:birch_log=1", "minecraft:jungle_log=1",
        "minecraft:acacia_log=1", "minecraft:dark_oak_log=1", "minecraft:mangrove_log=1", "minecraft:cherry_log=1",
        "minecraft:bamboo_block=1/3",
        // Stone & mining: flint from gravel, clay 4 to a block, quartz all over the Nether
        "minecraft:flint=1/2", "minecraft:clay_ball=1/2", "minecraft:quartz=1",
        // Ores & metals, by what one ore brings (with Fortune III): coal ~2 nuggets, copper ~3 (huge veins), lapis ~5
        // (4-9 a block, ~14 with Fortune), redstone ~2, iron 2-3, gold ~13, a diamond ore ~13 gold. Emerald 5 gold, Diamond
        // 6, Netherite Scrap 14, so a Netherite Ingot (4 scrap + 4 gold) 60
        "minecraft:coal=1", "minecraft:raw_copper=1/3", "minecraft:copper_ingot=1/3", "minecraft:raw_iron=2",
        "minecraft:iron_ingot=3", "minecraft:lapis_lazuli=1/3", "minecraft:redstone=1/3", "minecraft:raw_gold=6",
        "minecraft:diamond=54", "minecraft:emerald=45", "minecraft:amethyst_shard=1/2",
        "minecraft:netherite_scrap=126", "minecraft:netherite_ingot=540",
        // Mob drops: common drops by the pair, the dangerous ones (creepers, the Nether, the End) worth the fight
        "minecraft:bone=1/2", "minecraft:string=1/2", "minecraft:spider_eye=1", "minecraft:gunpowder=3",
        "minecraft:feather=1/2", "minecraft:leather=2", "minecraft:rabbit_hide=1/2",
        "minecraft:ender_pearl=9", "minecraft:blaze_rod=6", "minecraft:ghast_tear=18", "minecraft:slime_ball=2",
        "minecraft:magma_cream=4", "minecraft:nether_wart=1/3", "minecraft:shulker_shell=36",
        "minecraft:phantom_membrane=6", "minecraft:turtle_scute=6", "minecraft:prismarine_shard=1",
        "minecraft:prismarine_crystals=2",
        // Food & farming: every crop 1 nugget for 2 (apples and pumpkins, one a tree or a vine, 1 each). A Farmer
        // can grow a mountain of it, so the bank pays little on
        // purpose: crops are worth more sold to a Cook (or another player). Cooked food is the Cook's to sell to players
        // (the bank pays little, never above the Cook NPC)
        "minecraft:wheat=1/2", "minecraft:beetroot=1/2", "minecraft:carrot=1/2", "minecraft:potato=1/2",
        "minecraft:melon_slice=1/2", "minecraft:pumpkin=1", "minecraft:sugar_cane=1/2", "minecraft:apple=1",
        "minecraft:bread=1", "minecraft:cooked_beef=1", "minecraft:cooked_porkchop=1", "minecraft:cooked_chicken=1/2",
        "minecraft:cooked_mutton=1/2", "minecraft:cooked_rabbit=1/2", "minecraft:cooked_salmon=1/2",
        "minecraft:cooked_cod=1/2", "minecraft:golden_apple=54", "minecraft:enchanted_golden_apple=180",
        // (V5) almost everything else you pick up, cheaply: raw meat and fish below cooked (the Cook's), more plants
        "minecraft:cod=1/3", "minecraft:salmon=1/3", "minecraft:tropical_fish=1", "minecraft:pufferfish=1",
        "minecraft:beef=1/2", "minecraft:porkchop=1/2", "minecraft:chicken=1/3", "minecraft:mutton=1/3", "minecraft:rabbit=1/3",
        "minecraft:rotten_flesh=1/8", "minecraft:egg=1/3", "minecraft:sweet_berries=1/4", "minecraft:glow_berries=1/2",
        "minecraft:cocoa_beans=1/2", "minecraft:cactus=1/2", "minecraft:kelp=1/4", "minecraft:dried_kelp=1/4",
        "minecraft:brown_mushroom=1/2", "minecraft:red_mushroom=1/2", "minecraft:chorus_fruit=1/2", "minecraft:honeycomb=1",
        "minecraft:honey_bottle=2", "minecraft:wheat_seeds=1/8", "minecraft:beetroot_seeds=1/8", "minecraft:pumpkin_seeds=1/8",
        "minecraft:melon_seeds=1/8", "minecraft:vine=1/8", "minecraft:lily_pad=1/4", "minecraft:sea_pickle=1/2",
        // more mob drops (Blaze Powder under half a rod: no loop), the sea's treasures
        "minecraft:blaze_powder=2", "minecraft:ink_sac=1/2", "minecraft:glow_ink_sac=1", "minecraft:white_wool=1/2",
        "minecraft:breeze_rod=6", "minecraft:armadillo_scute=2", "minecraft:nautilus_shell=9", "minecraft:echo_shard=18",
        "minecraft:totem_of_undying=45", "minecraft:sponge=9", "minecraft:wet_sponge=9", "minecraft:name_tag=1/2", "minecraft:saddle=7",
        // more wood: the Nether's stems, pale oak, planks four to a log, saplings
        "minecraft:pale_oak_log=1", "minecraft:crimson_stem=1", "minecraft:warped_stem=1", "minecraft:oak_planks=1/8",
        "minecraft:spruce_planks=1/8", "minecraft:birch_planks=1/8", "minecraft:oak_sapling=1/4", "minecraft:spruce_sapling=1/4",
        "minecraft:birch_sapling=1/4", "minecraft:jungle_sapling=1/4", "minecraft:acacia_sapling=1/4", "minecraft:dark_oak_sapling=1/4",
        // stone, earth and the like: a mountain of it is barely worth carrying (so it never beats real work)
        "minecraft:cobblestone=1/32", "minecraft:cobbled_deepslate=1/32", "minecraft:stone=1/16", "minecraft:dirt=1/32",
        "minecraft:sand=1/16", "minecraft:red_sand=1/16", "minecraft:gravel=1/16", "minecraft:netherrack=1/32",
        "minecraft:end_stone=1/8", "minecraft:obsidian=1", "minecraft:crying_obsidian=2", "minecraft:glowstone_dust=1/2",
        "minecraft:snowball=1/8", "minecraft:ice=1/4", "minecraft:packed_ice=2", "minecraft:blue_ice=18",
        "minecraft:soul_sand=1/8", "minecraft:basalt=1/16", "minecraft:blackstone=1/16", "minecraft:calcite=1/8",
        "minecraft:tuff=1/16", "minecraft:mud=1/16", "minecraft:moss_block=1/4", "minecraft:copper_ore=1/2", "minecraft:iron_ore=2",
        "minecraft:coal_ore=1", "minecraft:gold_ore=6", "minecraft:nether_quartz_ore=1"
    );

    // Version 6 (2026-11-20): old line -> new line.
    //  - Emerald 45 -> 1: villagers hand emeralds out for next to nothing (a Fletcher gives one for 32 sticks, a nugget's
    //    worth of logs), so 5 gold each was a money printer; at any more than a nugget a village of Fletchers still
    //    prints. (Emeralds are for the Whisperer's Knowledge Pieces.) Its block follows.
    //  - Totem of Undying 45 -> 18: a raid farm pours them out.
    //  - Rare and dangerous things up: Echo Shard (the Warden's city) 18 -> 45, Shulker Shell (shulkers never come back)
    //    36 -> 54, Turtle Scute 6 -> 9, Lapis 1 for 3 -> 1 for 2 (it's rarer than redstone or copper).
    public static final java.util.Map<String, String> BANK_PRICE_CHANGES_V6 = java.util.Map.of(
        "minecraft:emerald=45", "minecraft:emerald=1",
        "minecraft:totem_of_undying=45", "minecraft:totem_of_undying=18",
        "minecraft:echo_shard=18", "minecraft:echo_shard=45",
        "minecraft:shulker_shell=36", "minecraft:shulker_shell=54",
        "minecraft:turtle_scute=6", "minecraft:turtle_scute=9",
        "minecraft:lapis_lazuli=1/3", "minecraft:lapis_lazuli=1/2");

    // Version 6: new things the Banker buys. Storage blocks pay what their 9 (or 4) pieces do, never more; the rare
    // finds (bosses, trial vaults, the deep ocean, bastions, ancient cities) pay for the trip; everything a farm or bone
    // meal pours out (flowers, dyes' wool, vines) by the handful.
    public static final List<String> BANK_PRICES_ADDED_V6 = List.of(
        // storage blocks (9 of the piece, or 4 for quartz / amethyst / glowstone / clay / honeycomb / honey)
        "minecraft:coal_block=9", "minecraft:iron_block=27", "minecraft:raw_iron_block=18", "minecraft:copper_block=3",
        "minecraft:raw_copper_block=3", "minecraft:raw_gold_block=54", "minecraft:lapis_block=4", "minecraft:redstone_block=3",
        "minecraft:diamond_block=486", "minecraft:emerald_block=9", "minecraft:netherite_block=4860",
        "minecraft:quartz_block=4", "minecraft:amethyst_block=2", "minecraft:glowstone=2", "minecraft:clay=2",
        "minecraft:snow_block=1/2", "minecraft:slime_block=18", "minecraft:honey_block=8", "minecraft:honeycomb_block=4",
        "minecraft:hay_block=4", "minecraft:melon=4", "minecraft:dried_kelp_block=2", "minecraft:bone_block=1",
        // bosses and rare finds
        "minecraft:nether_star=180", "minecraft:wither_skeleton_skull=45", "minecraft:elytra=180", "minecraft:dragon_head=90",
        "minecraft:dragon_breath=9", "minecraft:heart_of_the_sea=45", "minecraft:trident=27", "minecraft:heavy_core=180",
        "minecraft:ancient_debris=126", "minecraft:sniffer_egg=27", "minecraft:trial_key=9", "minecraft:ominous_trial_key=18",
        "minecraft:ominous_bottle=9", "minecraft:goat_horn=9", "minecraft:rabbit_foot=6",
        "minecraft:skeleton_skull=9", "minecraft:zombie_head=9", "minecraft:creeper_head=18", "minecraft:piglin_head=18",
        // smithing templates (copying one costs 7 diamonds, so these never pay for that)
        "minecraft:netherite_upgrade_smithing_template=90", "minecraft:sentry_armor_trim_smithing_template=9",
        "minecraft:dune_armor_trim_smithing_template=9", "minecraft:coast_armor_trim_smithing_template=9",
        "minecraft:wild_armor_trim_smithing_template=9", "minecraft:ward_armor_trim_smithing_template=18",
        "minecraft:eye_armor_trim_smithing_template=18", "minecraft:vex_armor_trim_smithing_template=18",
        "minecraft:tide_armor_trim_smithing_template=9", "minecraft:snout_armor_trim_smithing_template=9",
        "minecraft:rib_armor_trim_smithing_template=9", "minecraft:spire_armor_trim_smithing_template=18",
        "minecraft:silence_armor_trim_smithing_template=27", "minecraft:wayfinder_armor_trim_smithing_template=9",
        "minecraft:shaper_armor_trim_smithing_template=9", "minecraft:raiser_armor_trim_smithing_template=9",
        "minecraft:host_armor_trim_smithing_template=9", "minecraft:flow_armor_trim_smithing_template=18",
        "minecraft:bolt_armor_trim_smithing_template=18",
        // music discs (a creeper shot by a skeleton, or a trip somewhere)
        "minecraft:music_disc_13=9", "minecraft:music_disc_cat=9", "minecraft:music_disc_blocks=9", "minecraft:music_disc_chirp=9",
        "minecraft:music_disc_far=9", "minecraft:music_disc_mall=9", "minecraft:music_disc_mellohi=9", "minecraft:music_disc_stal=9",
        "minecraft:music_disc_strad=9", "minecraft:music_disc_ward=9", "minecraft:music_disc_11=9", "minecraft:music_disc_wait=9",
        "minecraft:music_disc_otherside=45", "minecraft:music_disc_pigstep=45", "minecraft:music_disc_relic=27",
        "minecraft:music_disc_creator=45", "minecraft:music_disc_creator_music_box=27", "minecraft:music_disc_precipice=27",
        // archaeology
        "minecraft:angler_pottery_sherd=4", "minecraft:archer_pottery_sherd=4", "minecraft:arms_up_pottery_sherd=4",
        "minecraft:blade_pottery_sherd=4", "minecraft:brewer_pottery_sherd=4", "minecraft:burn_pottery_sherd=4",
        "minecraft:danger_pottery_sherd=4", "minecraft:explorer_pottery_sherd=4", "minecraft:flow_pottery_sherd=4",
        "minecraft:friend_pottery_sherd=4", "minecraft:guster_pottery_sherd=4", "minecraft:heart_pottery_sherd=4",
        "minecraft:heartbreak_pottery_sherd=4", "minecraft:howl_pottery_sherd=4", "minecraft:miner_pottery_sherd=4",
        "minecraft:mourner_pottery_sherd=4", "minecraft:plenty_pottery_sherd=4", "minecraft:prize_pottery_sherd=4",
        "minecraft:scrape_pottery_sherd=4", "minecraft:sheaf_pottery_sherd=4", "minecraft:shelter_pottery_sherd=4",
        "minecraft:skull_pottery_sherd=4", "minecraft:snort_pottery_sherd=4",
        // the Nether and the End
        "minecraft:shroomlight=1", "minecraft:crimson_fungus=1/4", "minecraft:warped_fungus=1/4", "minecraft:weeping_vines=1/8",
        "minecraft:twisting_vines=1/8", "minecraft:soul_soil=1/8", "minecraft:gilded_blackstone=2", "minecraft:magma_block=1/2",
        "minecraft:nether_wart_block=1/4", "minecraft:warped_wart_block=1/4", "minecraft:chorus_flower=1",
        "minecraft:popped_chorus_fruit=1/2",
        // the sea
        "minecraft:sea_lantern=4", "minecraft:prismarine=1", "minecraft:tube_coral_block=1/2", "minecraft:brain_coral_block=1/2",
        "minecraft:bubble_coral_block=1/2", "minecraft:fire_coral_block=1/2", "minecraft:horn_coral_block=1/2",
        "minecraft:seagrass=1/16", "minecraft:turtle_egg=2",
        // caves
        "minecraft:pointed_dripstone=1/8", "minecraft:dripstone_block=1/8", "minecraft:glow_lichen=1/8",
        "minecraft:spore_blossom=2", "minecraft:small_amethyst_bud=1/4", "minecraft:large_amethyst_bud=1/2",
        "minecraft:amethyst_cluster=1", "minecraft:sculk=1/8", "minecraft:sculk_sensor=4", "minecraft:sculk_catalyst=9",
        "minecraft:sculk_shrieker=9", "minecraft:ochre_froglight=2", "minecraft:verdant_froglight=2",
        "minecraft:pearlescent_froglight=2",
        // more wood: the rest of the logs, planks and saplings
        "minecraft:stripped_oak_log=1", "minecraft:stripped_spruce_log=1", "minecraft:stripped_birch_log=1",
        "minecraft:stripped_jungle_log=1", "minecraft:stripped_acacia_log=1", "minecraft:stripped_dark_oak_log=1",
        "minecraft:stripped_mangrove_log=1", "minecraft:stripped_cherry_log=1", "minecraft:stripped_pale_oak_log=1",
        "minecraft:jungle_planks=1/8", "minecraft:acacia_planks=1/8", "minecraft:dark_oak_planks=1/8",
        "minecraft:mangrove_planks=1/8", "minecraft:cherry_planks=1/8", "minecraft:pale_oak_planks=1/8",
        "minecraft:crimson_planks=1/8", "minecraft:warped_planks=1/8", "minecraft:bamboo_planks=1/8",
        "minecraft:cherry_sapling=1/4", "minecraft:pale_oak_sapling=1/4", "minecraft:mangrove_propagule=1/4",
        "minecraft:azalea=1/4", "minecraft:flowering_azalea=1/2", "minecraft:stick=1/32",
        // stone and earth (barely worth carrying, like cobblestone)
        "minecraft:andesite=1/16", "minecraft:diorite=1/16", "minecraft:granite=1/16", "minecraft:deepslate=1/16",
        "minecraft:sandstone=1/8", "minecraft:red_sandstone=1/8", "minecraft:terracotta=1/8", "minecraft:mossy_cobblestone=1/8",
        "minecraft:smooth_basalt=1/16", "minecraft:coarse_dirt=1/32", "minecraft:rooted_dirt=1/16", "minecraft:podzol=1/8",
        "minecraft:mycelium=1/4", "minecraft:packed_mud=1/8", "minecraft:pale_moss_block=1/4", "minecraft:mud_bricks=1/8",
        // flowers and plants (bone meal makes these by the stack)
        "minecraft:dandelion=1/8", "minecraft:poppy=1/8", "minecraft:blue_orchid=1/8", "minecraft:allium=1/8",
        "minecraft:azure_bluet=1/8", "minecraft:red_tulip=1/8", "minecraft:orange_tulip=1/8", "minecraft:white_tulip=1/8",
        "minecraft:pink_tulip=1/8", "minecraft:oxeye_daisy=1/8", "minecraft:cornflower=1/8", "minecraft:lily_of_the_valley=1/8",
        "minecraft:sunflower=1/8", "minecraft:lilac=1/8", "minecraft:rose_bush=1/8", "minecraft:peony=1/8",
        "minecraft:torchflower=1", "minecraft:pitcher_plant=1", "minecraft:torchflower_seeds=1", "minecraft:pitcher_pod=1",
        "minecraft:wither_rose=2", "minecraft:pink_petals=1/8", "minecraft:fern=1/16", "minecraft:short_grass=1/32",
        "minecraft:big_dripleaf=1/4", "minecraft:bamboo=1/32", "minecraft:sugar=1/2", "minecraft:paper=1/2",
        // wool in every colour (as white: the dye is the cost)
        "minecraft:orange_wool=1/2", "minecraft:magenta_wool=1/2", "minecraft:light_blue_wool=1/2", "minecraft:yellow_wool=1/2",
        "minecraft:lime_wool=1/2", "minecraft:pink_wool=1/2", "minecraft:gray_wool=1/2", "minecraft:light_gray_wool=1/2",
        "minecraft:cyan_wool=1/2", "minecraft:purple_wool=1/2", "minecraft:blue_wool=1/2", "minecraft:brown_wool=1/2",
        "minecraft:green_wool=1/2", "minecraft:red_wool=1/2", "minecraft:black_wool=1/2",
        // a few more drops and odds and ends
        "minecraft:cobweb=1", "minecraft:baked_potato=1/2", "minecraft:poisonous_potato=1/8",
        "minecraft:fermented_spider_eye=1", "minecraft:book=3", "minecraft:experience_bottle=4");

    // Version 7: the mod's own rare things (none can be crafted). Well under what the Traveling Merchant asks for them (a
    // Wishing Star is 1,400 / 1,000 gold from him), so buying from him to sell here never pays.
    public static final List<String> BANK_PRICES_ADDED_V7 = List.of(
        "capitalism:essential_wishing_star=5400", "capitalism:fun_wishing_star=3600", "capitalism:changing_star=1620",
        "capitalism:molten_socket=1080", "capitalism:bottomless_waterskin=2700", "capitalism:smiths_chisel=675",
        "capitalism:travelers_bag=675", "capitalism:phoenix_feather=540", "capitalism:return_to_fear=405",
        "capitalism:revenant_crest=270", "capitalism:sanguine_crest=270", "capitalism:gorefang_crest=270");

    // Version 8: the Smith's Chisel and Traveler's Bag down to 75 gold (the Traveling Merchant now sells them for 175, and as
    // little as ~122 with every discount: the bank must stay under that). Only lines still at version 7's price change.
    public static final java.util.Map<String, String> BANK_PRICE_CHANGES_V8 = java.util.Map.of(
        "capitalism:smiths_chisel=1350", "capitalism:smiths_chisel=675",
        "capitalism:travelers_bag=1350", "capitalism:travelers_bag=675");

    // version 10's default list, exactly (version 11 doubles the lines still at these: BankPricesV11)
    private static final java.util.Set<String> V10_DEFAULTS = new java.util.HashSet<>(upgradeToV10(BANK_PRICES_V5));

    // version 13's default list, exactly (version 14 sets new prices on the lines still at these: BankPricesV14)
    private static final java.util.Set<String> V13_DEFAULTS = new java.util.HashSet<>(upgradeToV13(BANK_PRICES_V5));

    // the Banker's default prices (a new server's list): version 5 with every later version's changes and additions
    private static final List<String> DEFAULT_BANK_PRICES = upgradeBankPrices(BANK_PRICES_V5);

    // A price list brought up to date (version 14): up to version 13 (below), then the gold armor and the gold and diamond
    // horse armor (BankPricesV14): a line still at its version 13 default takes the new price, a missing one goes on the
    // end. A line an admin changed stays as it is.
    public static List<String> upgradeBankPrices(List<? extends String> old) {
        List<String> out = new java.util.ArrayList<>();
        java.util.Set<String> priced = new java.util.HashSet<>();
        for (String line : upgradeToV13(old)) {
            String t = line.trim();
            int split = t.lastIndexOf('=');
            String id = split > 0 ? t.substring(0, split).trim() : t;
            String now = V13_DEFAULTS.contains(t) && BankPricesV14.SET.containsKey(id) ? id + "=" + BankPricesV14.SET.get(id) : line;
            out.add(now);
            if (split > 0) priced.add(id);
        }
        for (String line : BankPricesV14.ADDED) {
            if (priced.add(line.substring(0, line.lastIndexOf('=')))) out.add(line);
        }
        return out;
    }

    // A price list brought up to version 13: up to version 10, then every line still at its version 10 price
    // doubles (monster drops triple, crops x1.25, a few set: BankPricesV11); a crop line still at the first version 11's
    // double goes to x1.25 too. The Meat Slabs and cuts go on the end. A line an admin changed stays as it is.
    private static List<String> upgradeToV13(List<? extends String> old) {
        java.util.Map<String, String> firstV11 = new java.util.HashMap<>();
        for (String line : V10_DEFAULTS) firstV11.put(BankPricesV11.scale(line, true), BankPricesV11.scale(line));
        List<String> out = new java.util.ArrayList<>();
        java.util.Set<String> priced = new java.util.HashSet<>();
        for (String line : upgradeToV10(old)) {
            String t = line.trim();
            String now = V10_DEFAULTS.contains(t) ? BankPricesV11.scale(t) : firstV11.getOrDefault(t, line);
            out.add(now);
            int split = now.lastIndexOf('=');
            if (split > 0) priced.add(now.substring(0, split).trim());
        }
        for (String line : BankPricesV11.ADDED) {
            if (priced.add(line.substring(0, line.lastIndexOf('=')))) out.add(line);
        }
        return out;
    }

    // A price list brought up to version 10: lines still at an old default take the new price; the new items (versions 6, 7
    // 9: BankPricesV9, almost everything, and 10: BankPricesV10, the rare NPC things) go on the
    // end, unless the list already prices that item (a server's own price always stays). Lines an admin changed are kept.
    private static List<String> upgradeToV10(List<? extends String> old) {
        List<String> out = new java.util.ArrayList<>();
        java.util.Set<String> priced = new java.util.HashSet<>();
        for (String line : old) {
            String now = BANK_PRICE_CHANGES_V6.getOrDefault(line.trim(), line);
            now = BANK_PRICE_CHANGES_V8.getOrDefault(now.trim(), now);
            now = BankPricesV10.CHANGES.getOrDefault(now.trim(), now);
            out.add(now);
            int split = now.lastIndexOf('=');
            if (split > 0) priced.add(now.substring(0, split).trim());
        }
        for (String line : java.util.stream.Stream.of(BANK_PRICES_ADDED_V6, BANK_PRICES_ADDED_V7, BankPricesV9.ADDED, BankPricesV10.ADDED).flatMap(List::stream).toList()) {
            String id = line.substring(0, line.lastIndexOf('='));
            if (priced.add(id)) out.add(line);
        }
        return out;
    }

    // the mod's own price for an item ("54", "1/2"), or "" if it isn't on the default list (the admin panel's reset)
    public static String defaultBankPrice(String id) {
        for (String line : DEFAULT_BANK_PRICES) {
            int split = line.lastIndexOf('=');
            if (line.substring(0, split).trim().equals(id)) return line.substring(split + 1).trim();
        }
        return "";
    }

    // the version of the Banker's list a server has (economy/BankPriceUpgrade brings it up to this)
    public static final int BANK_PRICES_LATEST = 14;
    public static ModConfigSpec.IntValue BANK_PRICES_VERSION;

    // the whole spec (the admin panel, core/AdminPanel, walks it to show and change every setting)
    public static ModConfigSpec spec() {
        return SPEC;
    }

    // a setting's value, or its default while the config isn't loaded (a client before joining a world)
    public static int get(ModConfigSpec.IntValue value) {
        try {
            return value.get();
        } catch (IllegalStateException notLoaded) {
            return value.getDefault();
        }
    }

    public static double get(ModConfigSpec.DoubleValue value) {
        try {
            return value.get();
        } catch (IllegalStateException notLoaded) {
            return value.getDefault();
        }
    }

    public static boolean get(ModConfigSpec.BooleanValue value) {
        try {
            return value.get();
        } catch (IllegalStateException notLoaded) {
            return value.getDefault();
        }
    }

    // The town (town/Town): where the Whisperer walks, and the protected town center (no breaking blocks)
    public static ModConfigSpec.IntValue TOWN_WALK_MIN_X;
    public static ModConfigSpec.IntValue TOWN_WALK_MAX_X;
    public static ModConfigSpec.IntValue TOWN_WALK_MIN_Z;
    public static ModConfigSpec.IntValue TOWN_WALK_MAX_Z;
    public static ModConfigSpec.IntValue TOWN_PROTECT_MIN_X;
    public static ModConfigSpec.IntValue TOWN_PROTECT_MAX_X;
    public static ModConfigSpec.IntValue TOWN_PROTECT_MIN_Z;
    public static ModConfigSpec.IntValue TOWN_PROTECT_MAX_Z;
    public static ModConfigSpec.IntValue TOWN_PROTECT_MIN_Y;

    private static final ModConfigSpec SPEC;

    static {
        var builder = new ModConfigSpec.Builder();

        builder.comment("Thirst system settings").push("thirst");
        THIRST_MAX = builder.comment("Max thirst points: the size of the thirst bar (20 = 10 drops, like hunger's 20). Water purity adds or takes a drop on top. Lowering it takes effect at once").defineInRange("maxThirst", 20, 2, 40);
        THIRST_DRAIN_PER_TICK = builder.comment("Thirst drained per game tick (1/20s)").defineInRange("drainPerTick", 0.0008, 0.0, 1.0);
        THIRST_DRAIN_SPRINT_MULTIPLIER = builder.comment("Extra drain multiplier while sprinting").defineInRange("sprintMultiplier", 2.0, 1.0, 10.0);
        THIRST_RAW_WATER_RESTORE = builder.comment("Thirst restored by raw/unpurified water").defineInRange("rawWaterRestore", 6.0, 0.0, 20.0);
        THIRST_PURIFIED_WATER_RESTORE = builder.comment("Thirst restored by purified water").defineInRange("purifiedWaterRestore", 14.0, 0.0, 20.0);
        THIRST_MAX_HYDRATION = builder.comment("Max hidden hydration from drinking past full (like hunger saturation). Drains before the bar does. 8 = 4 drops").defineInRange("maxHydration", 8.0, 0.0, 20.0);
        WATER_SIP_RESTORE = builder.comment("Thirst restored per sip when drinking straight from fresh water with an empty hand (2 = 1 drop)").defineInRange("waterSipRestore", 4.0, 0.0, 20.0);
        RAW_WATER_SICK_CHANCE = builder.comment("Chance that unpurified water (sips or plain water bottles) gives you Hunger (0-1)").defineInRange("rawWaterSickChance", 0.35, 0.0, 1.0);
        RAW_WATER_SICK_TICKS = builder.comment("How long that Hunger lasts (20 ticks = 1 second)").defineInRange("rawWaterSickTicks", 200, 1, 72000);
        PURITY_START = builder.comment("Water Purity everyone starts at (0-100). Low 0-24, Medium 25-54, Good 55-89, Excellent 90-100").defineInRange("purityStart", 70.0, 0.0, 100.0);
        PURITY_SHIFT = builder.comment("How hard a full bar (20 points) of one kind of water pulls the purity meter toward that water's target (0-1). Smaller drinks pull less").defineInRange("purityShift", 0.3, 0.0, 1.0);
        PURITY_LOW_WATER_LOSS = builder.comment("Max thirst lost while Water Purity is Low (2 = 1 drop)").defineInRange("purityLowWaterLoss", 2, 0, 18);
        PURITY_EXCELLENT_WATER_BONUS = builder.comment("Extra thirst bar room while Water Purity is Excellent (2 = 1 drop)").defineInRange("purityExcellentWaterBonus", 2, 0, 2);
        WELLBEING_HEALTH = builder.comment("Max health gained for keeping a Balanced diet and Good water a while (2 = 1 heart)").defineInRange("wellbeingHealth", 2.0, 0.0, 20.0);
        WELLBEING_BUFF_MINUTES = builder.comment("Real minutes of a Balanced diet and Good water (starting from neutral) to earn the bonus heart").defineInRange("wellbeingBuffMinutes", 5, 1, 1440);
        WELLBEING_DEBUFF_MINUTES = builder.comment("Real minutes of neglect (a food group at 0%, Low water, or body heat under 10 / over 95) starting from neutral before you lose a heart").defineInRange("wellbeingDebuffMinutes", 3, 1, 1440);
        WELLBEING_GRACE_MINUTES = builder.comment("Real minutes a fully topped-up player keeps the bonus heart after the diet or water slips").defineInRange("wellbeingGraceMinutes", 5, 0, 1440);
        WELLNESS_GRACE_SECONDS = builder.comment("Grace period: diet (food), purity (water) and wellbeing (hearts) bonuses/penalties only switch on or off after the new state has held this many seconds in a row").defineInRange("wellnessGraceSeconds", 60, 0, 3600);
        WELLNESS_FADE_SECONDS = builder.comment("Seconds a removed bonus heart / drumstick / water drop takes to fade away").defineInRange("wellnessFadeSeconds", 4, 1, 600);
        PURIFICATION_TICKS = builder.comment("Ticks for the Purification Table to purify one water bucket (20 ticks = 1 second)").defineInRange("purificationTicks", 400, 1, 72000);
        PURIFICATION_USES_PER_FUEL = builder.comment("Water buckets purified per piece of coal or charcoal").defineInRange("purificationUsesPerFuel", 2, 1, 64);
        JUICER_TICKS = builder.comment("Ticks for the Juicer to make one bucket of juice (20 ticks = 1 second)").defineInRange("juicerTicks", 600, 1, 72000);
        FERMENTER_TICKS = builder.comment("Ticks for the Fermenter to make one bucket of liquor (12000 = half a Minecraft day = 10 real minutes)").defineInRange("fermenterTicks", 12000, 1, 240000);
        FERMENTER_SUGAR_TICKS = builder.comment("Ticks of fermenting one sugar lasts (1800 = 1 minute 30 seconds)").defineInRange("fermenterSugarTicks", 1800, 1, 240000);
        builder.pop();

        builder.comment("Weaponsmith settings").push("weaponsmith");
        SWORD_HITS_BEFORE_DULL = builder.comment("Edge (hits before dull) of a sword that somehow has no rolled stats yet. Crafted, looted and traded swords roll their own edge (weaponsmith/SwordForging); anyone sharpens them at a Sword Whetstone").defineInRange("swordHitsBeforeDull", 150, 1, 100000);
        DULL_DAMAGE_MULTIPLIER = builder.comment("Damage a dull sword does, as a share of normal (0.5 = half)").defineInRange("dullDamageMultiplier", 0.5, 0.0, 1.0);
        PICKAXE_BLOCKS_BEFORE_DULL = builder.comment("Blocks an IRON pickaxe, shovel or axe mines before it goes dull (slower until a Tool Whetstone sharpens it: dullToolSpeed). Other materials are this times their toolWear setting; obsidian counts as obsidianWear blocks").defineInRange("pickaxeBlocksBeforeDull", 450, 1, 1000000);
        ARMOR_HITS_BEFORE_DENTED = builder.comment("Hits an IRON armor piece takes before it's dented (less protection until an Armor Whetstone fixes it: dentedArmorShare). Other materials are this times their armorWear setting").defineInRange("armorHitsBeforeDented", 90, 1, 1000000);
        // swords: what a new sword rolls (once, when it's crafted, looted or first lands in an inventory)
        SWORD_EDGE_MIN = builder.comment("Lowest edge (hits before dull) a sword rolls when anyone but a Weaponsmith makes it (and every looted or traded sword)").defineInRange("swordEdgeMin", 113, 1, 100000);
        SWORD_EDGE_MAX = builder.comment("Highest edge a sword rolls when anyone but a Weaponsmith makes it").defineInRange("swordEdgeMax", 169, 1, 100000);
        SMITH_SWORD_EDGE_MIN = builder.comment("Lowest edge a Weaponsmith's sword rolls").defineInRange("smithSwordEdgeMin", 150, 1, 100000);
        SMITH_SWORD_EDGE_MAX = builder.comment("Highest edge a Weaponsmith's sword rolls (not counting a Grail)").defineInRange("smithSwordEdgeMax", 225, 1, 100000);
        SWORD_GRAIL_EDGE = builder.comment("Edge of a Grail sword (a Weaponsmith's rare roll)").defineInRange("swordGrailEdge", 263, 1, 100000);
        SWORD_SHARPNESS_MIN = builder.comment("Lowest sharpness (damage, % of normal) a sword rolls when anyone but a Weaponsmith makes it").defineInRange("swordSharpnessMin", 60, 1, 1000);
        SWORD_SHARPNESS_MAX = builder.comment("Highest sharpness a sword rolls when anyone but a Weaponsmith makes it").defineInRange("swordSharpnessMax", 110, 1, 1000);
        SMITH_SWORD_SHARPNESS_MIN = builder.comment("Lowest sharpness a Weaponsmith's sword rolls").defineInRange("smithSwordSharpnessMin", 78, 1, 1000);
        SMITH_SWORD_SHARPNESS_MAX = builder.comment("Highest sharpness a Weaponsmith's sword rolls (not counting a Grail)").defineInRange("smithSwordSharpnessMax", 120, 1, 1000);
        SWORD_GRAIL_SHARPNESS = builder.comment("Sharpness of a Grail sword").defineInRange("swordGrailSharpness", 135, 1, 1000);
        SWORD_GRAIL_ODDS = builder.comment("A Weaponsmith's sword is a Grail 1 time in this many, rolled for edge and sharpness separately").defineInRange("swordGrailOdds", 150, 1, 1000000);
        // swords by material: x the sword's rolled edge (works on swords already out there too)
        SWORD_EDGE_WOOD = builder.comment("Wooden sword edge, x its rolled edge (1 = no change)").defineInRange("swordEdgeWood", 1.0, 0.01, 100.0);
        SWORD_EDGE_STONE = builder.comment("Stone sword edge, x its rolled edge").defineInRange("swordEdgeStone", 1.0, 0.01, 100.0);
        SWORD_EDGE_COPPER = builder.comment("Copper sword edge, x its rolled edge").defineInRange("swordEdgeCopper", 1.0, 0.01, 100.0);
        SWORD_EDGE_GOLD = builder.comment("Golden sword edge, x its rolled edge").defineInRange("swordEdgeGold", 1.0, 0.01, 100.0);
        SWORD_EDGE_IRON = builder.comment("Iron sword edge, x its rolled edge").defineInRange("swordEdgeIron", 1.0, 0.01, 100.0);
        SWORD_EDGE_DIAMOND = builder.comment("Diamond sword edge, x its rolled edge").defineInRange("swordEdgeDiamond", 1.0, 0.01, 100.0);
        SWORD_EDGE_NETHERITE = builder.comment("Netherite sword edge, x its rolled edge").defineInRange("swordEdgeNetherite", 1.0, 0.01, 100.0);
        // tools: what a new pickaxe, shovel or axe rolls
        TOOL_EFFICIENCY_MIN = builder.comment("Lowest efficiency (mining speed, % of normal) a tool rolls when anyone but a Toolsmith makes it (and every looted tool)").defineInRange("toolEfficiencyMin", 75, 1, 1000);
        TOOL_EFFICIENCY_MAX = builder.comment("Highest efficiency a tool rolls when anyone but a Toolsmith makes it").defineInRange("toolEfficiencyMax", 105, 1, 1000);
        SMITH_TOOL_EFFICIENCY_MIN = builder.comment("Lowest efficiency a Toolsmith's tool rolls").defineInRange("smithToolEfficiencyMin", 85, 1, 1000);
        SMITH_TOOL_EFFICIENCY_MAX = builder.comment("Highest efficiency a Toolsmith's tool rolls (not counting a Grail)").defineInRange("smithToolEfficiencyMax", 110, 1, 1000);
        TOOL_GRAIL_EFFICIENCY = builder.comment("Efficiency of a Grail tool (a Toolsmith's rare roll)").defineInRange("toolGrailEfficiency", 125, 1, 1000);
        TOOL_GRAIL_ODDS = builder.comment("A Toolsmith's tool is a Grail 1 time in this many").defineInRange("toolGrailOdds", 150, 1, 1000000);
        // armor: what a new helmet, chestplate, leggings or boots rolls (Protection: its armor, % of normal)
        ARMOR_PROTECTION_MIN = builder.comment("Lowest protection (armor, % of normal) a piece rolls when anyone but an Armorsmith makes it (and every looted piece)").defineInRange("armorProtectionMin", 75, 1, 1000);
        ARMOR_PROTECTION_MAX = builder.comment("Highest protection a piece rolls when anyone but an Armorsmith makes it").defineInRange("armorProtectionMax", 105, 1, 1000);
        SMITH_ARMOR_PROTECTION_MIN = builder.comment("Lowest protection an Armorsmith's piece rolls").defineInRange("smithArmorProtectionMin", 85, 1, 1000);
        SMITH_ARMOR_PROTECTION_MAX = builder.comment("Highest protection an Armorsmith's piece rolls (not counting a Grail)").defineInRange("smithArmorProtectionMax", 110, 1, 1000);
        ARMOR_GRAIL_PROTECTION = builder.comment("Protection of a Grail piece (an Armorsmith's rare roll)").defineInRange("armorGrailProtection", 125, 1, 1000);
        ARMOR_GRAIL_ODDS = builder.comment("An Armorsmith's piece is a Grail 1 time in this many").defineInRange("armorGrailOdds", 150, 1, 1000000);
        // tools by material: x pickaxeBlocksBeforeDull (iron)
        TOOL_WEAR_WOOD = builder.comment("Wooden pickaxe/shovel/axe: blocks before dull, x the iron figure").defineInRange("toolWearWood", 0.25, 0.01, 100.0);
        TOOL_WEAR_STONE = builder.comment("Stone tools: blocks before dull, x the iron figure").defineInRange("toolWearStone", 0.5, 0.01, 100.0);
        TOOL_WEAR_COPPER = builder.comment("Copper tools: blocks before dull, x the iron figure").defineInRange("toolWearCopper", 0.6, 0.01, 100.0);
        TOOL_WEAR_GOLD = builder.comment("Golden tools: blocks before dull, x the iron figure").defineInRange("toolWearGold", 0.35, 0.01, 100.0);
        TOOL_WEAR_DIAMOND = builder.comment("Diamond tools: blocks before dull, x the iron figure").defineInRange("toolWearDiamond", 1.5, 0.01, 100.0);
        TOOL_WEAR_NETHERITE = builder.comment("Netherite tools: blocks before dull, x the iron figure").defineInRange("toolWearNetherite", 2.0, 0.01, 100.0);
        OBSIDIAN_WEAR = builder.comment("Blocks of a tool's edge one obsidian (or crying obsidian) block uses up").defineInRange("obsidianWear", 100, 1, 100000);
        STONE_WEAR = builder.comment("Blocks of a tool's edge one plain stone block uses up (stone, cobblestone, granite, diorite, andesite, tuff, basalt, blackstone, end stone...; not netherrack): strip-mining wears a pickaxe faster than mining ores (1)").defineInRange("stoneWear", 2, 1, 100000);
        DEEPSLATE_WEAR = builder.comment("Blocks of a tool's edge one deepslate or cobbled deepslate block uses up").defineInRange("deepslateWear", 3, 1, 100000);
        DULL_TOOL_SPEED = builder.comment("Mining speed of a dull tool, as a share of its own (0.5 = half, Efficiency enchantments included)").defineInRange("dullToolSpeed", 0.5, 0.0, 1.0);
        // armor by material: x armorHitsBeforeDented (iron)
        ARMOR_WEAR_LEATHER = builder.comment("Leather armor: hits before dented, x the iron figure").defineInRange("armorWearLeather", 0.5, 0.01, 100.0);
        ARMOR_WEAR_CHAINMAIL = builder.comment("Chainmail armor: hits before dented, x the iron figure").defineInRange("armorWearChainmail", 0.75, 0.01, 100.0);
        ARMOR_WEAR_COPPER = builder.comment("Copper armor: hits before dented, x the iron figure").defineInRange("armorWearCopper", 0.75, 0.01, 100.0);
        ARMOR_WEAR_GOLD = builder.comment("Golden armor: hits before dented, x the iron figure").defineInRange("armorWearGold", 0.6, 0.01, 100.0);
        ARMOR_WEAR_TURTLE = builder.comment("Turtle shell: hits before dented, x the iron figure").defineInRange("armorWearTurtle", 1.0, 0.01, 100.0);
        ARMOR_WEAR_DIAMOND = builder.comment("Diamond armor: hits before dented, x the iron figure").defineInRange("armorWearDiamond", 1.5, 0.01, 100.0);
        ARMOR_WEAR_NETHERITE = builder.comment("Netherite armor: hits before dented, x the iron figure").defineInRange("armorWearNetherite", 2.0, 0.01, 100.0);
        DENTED_ARMOR_SHARE = builder.comment("Armor and toughness a dented piece gives, as a share of normal (0.5 = half)").defineInRange("dentedArmorShare", 0.5, 0.0, 1.0);
        builder.pop();

        builder.comment("Difficulty settings").push("difficulty");
        HOSTILE_MOB_HEALTH_MULTIPLIER = builder.comment("Max health of Level I hostile mobs (most of them) and the real bosses (Wither, Ender Dragon, Warden, Elder Guardian), as a share of normal (1.1 = 10% more; 1.0 = vanilla). Mobs keep the value they spawned with").defineInRange("hostileMobHealthMultiplier", 1.1, 0.1, 100.0);
        LEVEL1_MOB_DAMAGE = builder.comment("How hard a Level I mob (most of them, and the real bosses: Wither, Ender Dragon, Warden, Elder Guardian) hits, as a share of normal (1.0 = vanilla; 0.75 = a quarter less). Takes effect at once, on mobs already out too").defineInRange("level1MobDamage", 1.0, 0.1, 10.0);
        LEVEL2_MOB_CHANCE = builder.comment("Chance a hostile mob spawns as Level II: 30% more health, hits harder (level2MobDamage), 1.4x the XP (0.3 = 30%)").defineInRange("level2MobChance", 0.30, 0.0, 1.0);
        LEVEL2_MOB_DAMAGE = builder.comment("How hard a Level II mob hits, as a share of normal (1.125 = an eighth harder). Takes effect at once").defineInRange("level2MobDamage", 1.125, 0.1, 10.0);
        BOSS_MOB_DAMAGE = builder.comment("How hard a Boss mob hits, as a share of normal (1.25 = a quarter harder). Takes effect at once").defineInRange("bossMobDamage", 1.25, 0.1, 10.0);
        BOSS_MOB_CHANCE = builder.comment("Chance a hostile mob spawns as a Boss: twice the health, hits harder (bossMobDamage), double loot and XP; a Boss skeleton shoots 1.5x as fast, a zombie walks 1.5x as fast, a spider poisons (0.1 = 10%)").defineInRange("bossMobChance", 0.10, 0.0, 1.0);
        BOSS_EXTRA_FIGHTER_HEALTH = builder.comment("Bosses fought together (the Blood Moon's three, the Sand Crab, the Megalodon): how much tougher for each fighter past the first (0.75: 1 fighter 100%, 2 175%, 3 250%). Its health stays the same; the damage it takes is divided. A fighter: a player who hit it in the last minute and is within 64 blocks").defineInRange("bossExtraFighterHealth", 0.75, 0.0, 5.0);
        BOSS_MAX_FIGHTERS = builder.comment("Bosses fought together: the most fighters counted (more than this still count as this many)").defineInRange("bossMaxFighters", 8, 1, 50);
        builder.pop();

        builder.comment("Chef occupation settings").push("chef");
        GOURMET_GOLD_HAND = builder.comment("Gourmet food: share of the drumsticks that don't fit your bar that become GOLD drumsticks when eaten by hand").defineInRange("gourmetGoldHand", 0.5, 0.0, 5.0);
        GOURMET_GOLD_SILVER_PLATE = builder.comment("... when eaten off a Silver Plate").defineInRange("gourmetGoldSilverPlate", 1.0, 0.0, 5.0);
        GOURMET_GOLD_GOLDEN_PLATE = builder.comment("... when eaten off a Golden Plate").defineInRange("gourmetGoldGoldenPlate", 1.5, 0.0, 5.0);
        CHEF_GOURMET_HUNGER_MULTIPLIER = builder.comment("Hunger multiplier for Gourmet food (1.25 = 25% more)").defineInRange("gourmetHungerMult", 1.25, 1.0, 5.0);
        CHEF_GOURMET_SPEED_MULTIPLIER = builder.comment("Eat-speed multiplier for Gourmet food (1.25 = 25% faster)").defineInRange("gourmetSpeedMult", 1.25, 1.0, 5.0);
        CHEF_NERF_HUNGER_MULTIPLIER = builder.comment("Hunger multiplier for non-chef food when a chef is online (0.5 = half)").defineInRange("nerfHungerMult", 0.5, 0.1, 1.0);
        CHEF_NERF_SPEED_MULTIPLIER = builder.comment("Eat-speed multiplier for non-chef food when a chef is online (0.5 = twice as slow)").defineInRange("nerfSpeedMult", 0.5, 0.1, 1.0);
        builder.pop();

        builder.comment("Economy settings").push("economy");
        STARTING_BALANCE = builder.comment("Starting money for new players").defineInRange("startingBalance", 100, 0, Integer.MAX_VALUE);
        BANK_PRICES = builder.comment(
                "What the Banker pays, in gold NUGGETS (9 nuggets = 1 ingot, 81 = 1 block). \"item_id=N\" (N a piece) or \"item_id=N/M\" (N for M).",
                "Items not listed (or priced 0) can't be sold. Payouts come as blocks, then ingots, then nuggets.")
            .defineListAllowEmpty("bankPricesV5", DEFAULT_BANK_PRICES, () -> "minecraft:stone=0",
                o -> o instanceof String s && s.contains("="));
        BANK_PRICES_VERSION = builder.comment("Leave this alone: which version of the Banker's list the server has. When the mod adds new prices it brings the list up to date once (prices you changed are kept) and sets this")
            .defineInRange("bankPricesVersion", 0, 0, 1000);
        BANK_PRICE_MULTIPLIER = builder.comment("Everything the Banker pays, times this (0.5 = half, 2 = double). NPC shop prices and crafting caps still limit it, so buying from an NPC to sell to the bank never makes money").defineInRange("bankPriceMultiplier", 1.0, 0.1, 10.0);
        NPC_PRICE_MULTIPLIER = builder.comment("The regular town NPCs' prices (job NPCs, the Butcher, the Boat Master, the Enchanter's table, the Fisherman's plaques), times this. At 1 they charge 2.625x the fair player price. Not the Traveling Merchant, Friendsville's shops or Grandpa Phoenix's keys (those keep the 50% NPC markup). At least 1, so buying from an NPC to sell to the Banker never makes money").defineInRange("townNpcPriceMultiplier", 1.0, 1.0, 10.0);
        ORDER_BOARD_DAYS = builder.comment("The Order Board: a new batch of Friendsville orders every this many calendar days (1 day = 20 minutes)").defineInRange("orderBoardDays", 2, 1, 30);
        ORDER_BOARD_MAX_PER_PLAYER = builder.comment("The Order Board: how many orders one player may fill from each batch").defineInRange("orderBoardMaxPerPlayer", 3, 1, 15);
        ORDER_BOARD_BIG_EVERY = builder.comment("The Order Board: every this many orders filled (all players together), the next batch has a Big Order from a Friendsville shop").defineInRange("orderBoardBigEvery", 25, 1, 1000);
        LEADERBOARD_ENABLED = builder.comment("Show the Gold Leaderboard on the sidebar (gold in inventory + ender chest)").define("leaderboardEnabled", true);
        LEADERBOARD_INTERVAL_TICKS = builder.comment("How often the Gold Leaderboard updates (200 ticks = 10 seconds)").defineInRange("leaderboardIntervalTicks", 200, 20, 72000);
        INVESTMENT_MARKET = builder.comment("The Investment Chest's stock market: its daily rate rerolls every 3 days (usually 4 to 7%, rarely a bull run of 8 or 9%, rarely a crash of 2 or 3%). False: always investmentDailyPercent").define("investmentMarket", true);
        INVESTMENT_DAILY_PERCENT = builder.comment("The Investment Chest's daily rate when investmentMarket is off: a percent of what's in the vault each morning (6: 50 gold earns 3 a day). Paid at the next morning").defineInRange("investmentDailyPercent", 6, 0, 100);
        builder.pop();

        builder.comment("Wellness settings (diet)").push("wellness");
        DIET_KEEP_PER_MINUTE = builder.comment("How much of each food group is kept every minute (1.0 = never fades; the diet window already keeps it recent. 0.97 = fades 3% a minute)").defineInRange("dietKeepPerMinute", 1.0, 0.5, 1.0);
        DIET_MIN_POINTS = builder.comment("Diet points needed before a bonus or penalty kicks in (1 hunger point eaten = 1 diet point)").defineInRange("dietMinPoints", 12.0, 0.0, 1000.0);
        DIET_BALANCED_SCORE = builder.comment("Balance at or above this = Balanced diet bonus (0-1, 1 = exactly the ideal 10% veg / 10% fruit / 65% protein / 15% carbs)").defineInRange("dietBalancedScore", 0.90, 0.0, 1.0);
        DIET_POOR_SCORE = builder.comment("Balance at or below this = Poor diet penalty (0-1)").defineInRange("dietPoorScore", 0.70, 0.0, 1.0);
        DIET_STARVED_GROUP_PERCENT = builder.comment("A food group at this percent of the diet or less makes it Poor (and drags the wellbeing meter toward a lost heart), whatever the balance").defineInRange("dietStarvedGroupPercent", 2, 0, 100);
        DIET_EXCELLENT_SCORE = builder.comment("Balance at or above this, with Excellent water, gives the +2 wellbeing hearts (Balanced and Good water: +1)").defineInRange("dietExcellentScore", 0.95, 0.0, 1.0);
        DIET_BALANCED_FOOD_BONUS = builder.comment("Extra food bar room with a Balanced diet (2 = 1 drumstick)").defineInRange("dietBalancedFoodBonus", 2, 0, 2);
        DIET_START_POINTS = builder.comment("New players start with this many diet points, split into the ideal mix (a balanced head start, so a couple of apples do not wreck the chart)").defineInRange("dietStartPoints", 200.0, 0.0, 1000.0);
        DIET_WINDOW_POINTS = builder.comment("The diet remembers the last this-many diet points (1 hunger point eaten = 1 diet point). Bigger = each food moves the chart less (a 2-point melon slice is 1% of 200)").defineInRange("dietWindowPoints", 200.0, 10.0, 10000.0);
        DIET_MEALS_BEFORE_EFFECTS = builder.comment("Meals a new player must eat before diet buffs/debuffs start (the head start alone gives nothing)").defineInRange("dietMealsBeforeEffects", 20, 0, 10000);
        DIET_POOR_FOOD_LOSS = builder.comment("Max food lost with a Poor diet (2 = 1 drumstick)").defineInRange("dietPoorFoodLoss", 2, 0, 18);
        builder.pop();

        builder.comment("Occupation settings").push("occupations");
        JOB_CHANGE_COST = builder.comment("Money cost to change jobs").defineInRange("jobChangeCost", 500, 0, Integer.MAX_VALUE);
        JOB_CHANGE_COOLDOWN_DAYS = builder.comment("Real-life days before a player can change jobs again").defineInRange("jobChangeCooldownDays", 7, 0, 365);
        NEW_PLAYER_GRACE_MINUTES = builder.comment("Minutes after first join during which global nerfs don't apply").defineInRange("newPlayerGraceMinutes", 120, 0, 1440);
        builder.pop();

        builder.comment("The town (Overworld). Corners are inclusive; either order works.").push("town");
        TOWN_WALK_MIN_X = builder.comment("Where the Whisperer wanders: one corner x").defineInRange("walkX1", 557828, -30000000, 30000000);
        TOWN_WALK_MIN_Z = builder.comment("Where the Whisperer wanders: one corner z").defineInRange("walkZ1", -849933, -30000000, 30000000);
        TOWN_WALK_MAX_X = builder.comment("Where the Whisperer wanders: the other corner x").defineInRange("walkX2", 557917, -30000000, 30000000);
        TOWN_WALK_MAX_Z = builder.comment("Where the Whisperer wanders: the other corner z").defineInRange("walkZ2", -849826, -30000000, 30000000);
        TOWN_PROTECT_MIN_X = builder.comment("Protected town center (nobody but ops breaks blocks): one corner x").defineInRange("protectX1", 557796, -30000000, 30000000);
        TOWN_PROTECT_MIN_Z = builder.comment("Protected town center: one corner z").defineInRange("protectZ1", -849948, -30000000, 30000000);
        TOWN_PROTECT_MAX_X = builder.comment("Protected town center: the other corner x").defineInRange("protectX2", 557966, -30000000, 30000000);
        TOWN_PROTECT_MAX_Z = builder.comment("Protected town center: the other corner z").defineInRange("protectZ2", -849791, -30000000, 30000000);
        TOWN_PROTECT_MIN_Y = builder.comment("Protected from this height up to the sky (the town is at about y 63, so 53 = 10 blocks under the surface)").defineInRange("protectMinY", 53, -64, 320);
        builder.pop();

        builder.comment("World event settings").push("events");
        BLOOD_MOON_MINUTES = builder.comment("How long a Blood Moon night lasts, in real minutes (a normal night is about 8; the clock runs slower during it, then normal again at dawn)").defineInRange("bloodMoonMinutes", 12, 4, 60);
        NATURAL_EVENTS = builder.comment("Blood Moons and Purges come on their own every few days (off: only /admin event, the Mayor's switches and the Blood Moon Altar start them)").define("naturalEvents", true);
        BLOOD_MOON_MIN_DAYS = builder.comment("A natural Blood Moon comes every this many days at the least (a new gap counts from the next one picked; /admin event schedule reroll picks again now)").defineInRange("bloodMoonMinDays", 5, 1, 100);
        BLOOD_MOON_MAX_DAYS = builder.comment("... and at the most (less than the least counts as the least)").defineInRange("bloodMoonMaxDays", 8, 1, 100);
        PURGE_MIN_DAYS = builder.comment("A natural Purge comes every this many days at the least").defineInRange("purgeMinDays", 10, 1, 100);
        PURGE_MAX_DAYS = builder.comment("... and at the most (less than the least counts as the least)").defineInRange("purgeMaxDays", 12, 1, 100);
        BLOOD_MOON_WINNER_GOLD = builder.comment("Gold for the Blood Moon's top hunter at dawn").defineInRange("bloodMoonWinnerGold", 25, 0, 10000);
        builder.pop();

        // (the section keeps its old name, "insurance", so existing config files still line up; the panel calls it "Death tax")
        builder.comment("The death tax (Insurance.md): the percent of a player's gold owed when they die. 0 turns it off: no tax, no Purgatory").push("insurance");
        DEATH_TAX_PERCENT = builder.comment("The death tax, percent of all a player's gold. 0 = off: no tax and no Purgatory (debts already owed wait, unenforced, till it's on again)").defineInRange("deathTaxPercent", 0, 0, 100);
        DEATH_TAX_CAP = builder.comment("The most gold one death can ever cost (the death tax is capped here)").defineInRange("deathTaxCap", 90, 0, 100000);
        builder.pop();

        builder.comment("Data centers (DataCenters.md): Server Racks round a Data Center Core, and the E-Wallet").push("datacenter");
        DATA_CENTER_GOLD_PER_RACK = builder.comment("Gold each player can keep in a Data Center Core for every Server Rack round it (10 racks x 8 = 80 gold each)").defineInRange("goldPerRack", 8, 1, 1000);
        DATA_CENTER_AREA = builder.comment("How big the square round a core is where its racks count, in blocks each way (10 = 10x10; an even size has one more row east and south of the core than west and north; on its floor, one up or down). Two cores' squares can't overlap").defineInRange("areaSize", 10, 3, 17);
        DATA_CENTER_COOLING = builder.comment("Server Racks only count when cooled: a Coolant Pipe from the back of the rack to water. Off: every rack counts").define("needsCooling", true);
        builder.pop();

        builder.comment("Fishing (Fishing.md): the rare catches").push("fishing");
        RARE_FISH_ANYWHERE = builder.comment("Every rare catch can bite anywhere, any time: no ocean, river, night, weather or Blood Moon needed (Friendsville's island fish still only bite in Friendsville's sea, and the mainland ones only on the mainland). Luck of the Sea is still needed").define("rareFishAnywhere", false);
        FISH_PAY_MULTIPLIER = builder.comment("What the Fisherman and Salty pay for a rare catch, times this (1 = as listed; Soggy Notes and plaque mounting don't change)").defineInRange("fishPayMultiplier", 1.0, 0.1, 20.0);
        builder.pop();

        SPEC = builder.build();
    }

    public static void register(ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SYNCED, SPEC, "capitalism-server.toml");
    }
}
