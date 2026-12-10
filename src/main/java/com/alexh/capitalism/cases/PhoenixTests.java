package com.alexh.capitalism.cases;

import com.alexh.capitalism.calendar.Calendar;
import com.alexh.capitalism.core.ModBlocks;
import com.alexh.capitalism.core.ModEntities;
import com.alexh.capitalism.core.ModItems;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.economy.NpcPricing;
import com.alexh.capitalism.gametest.GameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.entity.monster.spider.CaveSpider;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

// Grandpa Phoenix and his crates (Cases.md): Boot Camp is each player's own, eight fights; each counts only its own
// monster (skeletons only by arrow, spiders only at night), can't be reported short, and pays; its end gives the
// Terrorist Room Key and opens his Key Shop (every key an NPC price through npcPrice, each its own; a cart bought all at
// once). Each other key has its crate's mission (a Blood Moon boss, the Wither: for everyone who hurt it). A crate opens
// only with its own key and the Terrorist Room Key, uses up the key (never the crate), rolls the tiers by their odds;
// the prize waits until it's claimed. The Terrorist Room Door opens only with its key (or from inside) and shuts itself.
public final class PhoenixTests {

    static {
        GameTests.register("phoenix_boot_camp", PhoenixTests::bootCamp);
        GameTests.register("phoenix_crates", PhoenixTests::crates);
        GameTests.register("phoenix_rooms", PhoenixTests::rooms);
    }

    public static void init() {
    }

    private static int count(ServerPlayer p, Item item) {
        return Crates.count(p, item);
    }

    private static void setTime(ServerLevel level, long timeOfDay) {
        Calendar.setClock(level, Calendar.DAY_TICKS + timeOfDay);
        level.updateSkyBrightness();
    }

    // n kills of this, by this damage
    private static void kill(ServerPlayer p, LivingEntity victim, DamageSource how, int n) {
        for (int i = 0; i < n; i++) PhoenixQuest.counted(p, victim, how);
    }

    private static LivingEntity mob(ServerLevel level, EntityType<? extends LivingEntity> type) {
        return type.create(level, EntitySpawnReason.COMMAND);
    }

    private static void bootCamp(GameTests.Checks c) {
        ServerPlayer p = c.player("phoenix-recruit", UUID.randomUUID());
        ServerPlayer other = c.player("phoenix-other", UUID.randomUUID());
        ServerLevel level = c.level();
        DamageSource sword = level.damageSources().playerAttack(p);
        DamageSource arrow = level.damageSources().arrow(new Arrow(EntityTypes.ARROW, level), p);
        int total = PhoenixQuest.CHAPTERS.size();
        c.check(total == 8, "eight chapters of Boot Camp");
        for (Crates.Kind k : Crates.Kind.values()) {
            boolean free = k == Crates.Kind.SUPPLY;
            c.check(free == (PhoenixQuest.contract(k) == null), k.keyLabel + (free ? ": Boot Camp unlocks it" : ": its own mission"));
        }

        GrandpaPhoenix phoenix = new GrandpaPhoenix(ModEntities.GRANDPA_PHOENIX.get(), level);
        c.check(phoenix.isDiscrete(), "his name tag never shows through walls (discrete)");
        c.check(phoenix.getCustomName() != null && phoenix.getCustomName().getString().equals("Grandpa Phoenix"), "his name: Grandpa Phoenix");

        c.check(PhoenixQuest.chapter(p) == -1, "nobody's met him at first");
        c.check(!PhoenixQuest.buyKeys(p, Crates.Kind.SUPPLY, 1), "no keys for strangers");
        PhoenixQuest.open(p);
        c.check(PhoenixQuest.chapter(p) == 0 && PhoenixQuest.chapter(other) == -1, "meeting him starts Boot Camp (for that player only)");

        // 1: fifteen zombies
        Zombie zombie = new Zombie(EntityTypes.ZOMBIE, level);
        c.check(!PhoenixQuest.counted(p, new Skeleton(EntityTypes.SKELETON, level), sword), "a skeleton isn't a zombie");
        kill(p, zombie, sword, 14);
        c.check(!PhoenixQuest.turnIn(p) && PhoenixQuest.chapter(p) == 0, "fourteen zombies isn't enough");
        kill(p, zombie, sword, 1);
        c.check(!PhoenixQuest.counted(p, zombie, sword), "past fifteen, they stop counting");
        c.check(PhoenixQuest.turnIn(p) && PhoenixQuest.chapter(p) == 1 && GoldMoney.carried(p) == GoldMoney.fromGold(2),
            "fifteen zombies: chapter 2 and 2 gold");

        // 2: ten skeletons, arrows only
        Skeleton skeleton = new Skeleton(EntityTypes.SKELETON, level);
        c.check(!PhoenixQuest.counted(p, skeleton, sword), "a skeleton killed with a sword doesn't count");
        c.check(!PhoenixQuest.counted(p, new WitherSkeleton(EntityTypes.WITHER_SKELETON, level), arrow), "a wither skeleton isn't one yet");
        kill(p, skeleton, arrow, 10);
        c.check(PhoenixQuest.turnIn(p) && PhoenixQuest.chapter(p) == 2, "ten skeletons by arrow: chapter 3");

        // 3: eight creepers
        kill(p, new Creeper(EntityTypes.CREEPER, level), sword, 8);
        c.check(PhoenixQuest.turnIn(p) && PhoenixQuest.chapter(p) == 3, "eight creepers: chapter 4");

        // 4: twelve spiders, at night
        Spider spider = new Spider(EntityTypes.SPIDER, level);
        setTime(level, 6000L);
        c.check(!PhoenixQuest.counted(p, spider, sword), "a spider at noon doesn't count");
        setTime(level, 18000L);
        c.check(PhoenixQuest.counted(p, new CaveSpider(EntityTypes.CAVE_SPIDER, level), sword), "a cave spider at midnight counts");
        kill(p, spider, sword, 11);
        setTime(level, 6000L);
        c.check(PhoenixQuest.turnIn(p) && PhoenixQuest.chapter(p) == 4, "twelve night spiders: chapter 5 (reported in by day)");

        // 5-8: pillagers, endermen, blazes, wither skeletons
        kill(p, new Pillager(EntityTypes.PILLAGER, level), sword, 10);
        c.check(PhoenixQuest.turnIn(p) && PhoenixQuest.chapter(p) == 5, "ten pillagers: chapter 6");
        kill(p, new Enderman(EntityTypes.ENDERMAN, level), sword, 5);
        c.check(PhoenixQuest.turnIn(p) && PhoenixQuest.chapter(p) == 6, "five endermen: chapter 7");
        kill(p, new Blaze(EntityTypes.BLAZE, level), arrow, 10);
        c.check(PhoenixQuest.turnIn(p) && PhoenixQuest.chapter(p) == 7, "ten blazes: chapter 8, the last round");
        c.check(!PhoenixQuest.finished(p) && !PhoenixQuest.buyKeys(p, Crates.Kind.SUPPLY, 1), "no keys before the last round");
        kill(p, new WitherSkeleton(EntityTypes.WITHER_SKELETON, level), sword, 4);
        c.check(!PhoenixQuest.turnIn(p), "four wither skeletons isn't enough");
        kill(p, new WitherSkeleton(EntityTypes.WITHER_SKELETON, level), sword, 1);
        long before = GoldMoney.carried(p);
        c.check(!PhoenixQuest.countedContracts(p, mob(level, EntityTypes.DROWNED), false), "no crate missions before Boot Camp's done");
        c.check(PhoenixQuest.turnIn(p) && PhoenixQuest.finished(p), "five wither skeletons: Boot Camp passed");
        c.check(GoldMoney.carried(p) - before == GoldMoney.fromGold(10), "the last round pays 10 gold");
        int paid = 0;
        for (PhoenixQuest.Chapter ch : PhoenixQuest.CHAPTERS) paid += ch.rewardGold();
        c.check(GoldMoney.carried(p) == GoldMoney.fromGold(paid), "all of Boot Camp paid " + paid + " gold");
        c.check(count(p, ModItems.TERRORIST_ROOM_KEY.get()) == 1 && count(p, ModItems.SUPPLY_KEY.get()) == 1,
            "...and the Terrorist Room Key and a free Supply Key");
        c.check(PhoenixQuest.chapter(other) == -1, "(the other player still hasn't met him)");

        // his Key Shop: every key its own NPC price, paid from the gold carried; the rest locked until their missions
        long supply = PhoenixQuest.keyPrice(p, Crates.Kind.SUPPLY);
        c.check(supply == NpcPricing.npcPrice(Crates.Kind.SUPPLY.keyFairNuggets, p) && supply == GoldMoney.fromGold(6),
            "a Supply Key costs his NPC price: " + GoldMoney.format(supply));
        java.util.Set<Long> prices = new java.util.HashSet<>();
        for (Crates.Kind k : Crates.Kind.values()) prices.add(PhoenixQuest.keyPrice(p, k));
        c.check(prices.size() == Crates.Kind.values().length, "every key costs a different amount");
        GoldMoney.give(p, GoldMoney.fromGold(100));
        long gold = GoldMoney.carried(p);
        c.check(PhoenixQuest.buyKeys(p, Crates.Kind.SUPPLY, 1) && count(p, ModItems.SUPPLY_KEY.get()) == 2 && GoldMoney.carried(p) == gold - supply, "bought a Supply Key");
        for (Crates.Kind k : Crates.Kind.values()) {
            if (k != Crates.Kind.SUPPLY) c.check(!PhoenixQuest.buyKeys(p, k, 1) && count(p, k.key.get()) == 0, k.keyLabel + ": locked until its mission's done");
        }

        // Man Overboard: twenty drowned unlocks the Waterlogged Key (one on the house)
        LivingEntity drowned = mob(level, EntityTypes.DROWNED);
        for (int i = 0; i < 19; i++) PhoenixQuest.countedContracts(p, drowned, false);
        c.check(!PhoenixQuest.turnInContract(p, Crates.Kind.WATERLOGGED), "nineteen drowned isn't enough");
        PhoenixQuest.countedContracts(p, drowned, false);
        c.check(!PhoenixQuest.countedContracts(p, drowned, false), "past twenty, they stop counting");
        c.check(PhoenixQuest.turnInContract(p, Crates.Kind.WATERLOGGED) && PhoenixQuest.unlocked(p, Crates.Kind.WATERLOGGED)
            && count(p, ModItems.WATERLOGGED_KEY.get()) == 1, "twenty drowned: Waterlogged Keys for sale, one free");
        long water = PhoenixQuest.keyPrice(p, Crates.Kind.WATERLOGGED);
        long g2 = GoldMoney.carried(p);
        c.check(PhoenixQuest.buyKeys(p, Crates.Kind.WATERLOGGED, 5) && count(p, ModItems.WATERLOGGED_KEY.get()) == 6
            && GoldMoney.carried(p) == g2 - 5 * water, "bought five Waterlogged Keys at their own price");

        // No Rules: players only count during The Purge
        ServerPlayer rival = c.player("phoenix-rival", UUID.randomUUID());
        c.check(!PhoenixQuest.countedContracts(p, rival, false), "a player killed outside The Purge doesn't count");
        for (int i = 0; i < 3; i++) PhoenixQuest.countedContracts(p, rival, true);
        c.check(PhoenixQuest.turnInContract(p, Crates.Kind.PURGE) && PhoenixQuest.unlocked(p, Crates.Kind.PURGE), "three players in The Purge: Purge Keys for sale");

        // Red Night: a Blood Moon boss, not ordinary monsters
        c.check(!PhoenixQuest.countedContracts(p, zombie, false), "a zombie doesn't count for Red Night");
        LivingEntity boss = mob(level, ModEntities.GOREFANG.get());
        c.check(PhoenixQuest.sharedKill(boss) && PhoenixQuest.sharedKill(mob(level, EntityTypes.WITHER)) && !PhoenixQuest.sharedKill(zombie),
            "a Blood Moon boss and the Wither count for everyone who hurt them");
        c.check(PhoenixQuest.countedContracts(p, boss, false) && PhoenixQuest.turnInContract(p, Crates.Kind.BLOOD)
            && PhoenixQuest.unlocked(p, Crates.Kind.BLOOD), "a Blood Moon boss: Blood Moon Keys for sale");

        // Breach needs both ravagers and evokers; The Big One is open from the start (the Wither, any time after Boot Camp)
        c.check(PhoenixQuest.contractOpen(p, Crates.Kind.STASH), "The Big One is open right after Boot Camp");
        LivingEntity ravager = mob(level, EntityTypes.RAVAGER);
        for (int i = 0; i < 3; i++) PhoenixQuest.countedContracts(p, ravager, false);
        c.check(!PhoenixQuest.turnInContract(p, Crates.Kind.BOMB_SITE), "three ravagers but no evokers isn't enough");
        for (int i = 0; i < 3; i++) PhoenixQuest.countedContracts(p, mob(level, EntityTypes.EVOKER), false);
        c.check(PhoenixQuest.turnInContract(p, Crates.Kind.BOMB_SITE) && count(p, ModItems.BOMB_SITE_KEY.get()) == 1, "Breach: a Bomb Site Key");
        c.check(!PhoenixQuest.turnInContract(p, Crates.Kind.STASH), "no Wither yet: no Stash Keys");
        c.check(PhoenixQuest.countedContracts(p, mob(level, EntityTypes.WITHER), false)
            && PhoenixQuest.turnInContract(p, Crates.Kind.STASH) && PhoenixQuest.unlocked(p, Crates.Kind.STASH), "the Wither: Stash Keys for sale");

        // Purchase: a cart of several keys, paid all at once; all or nothing
        GoldMoney.take(p, GoldMoney.carried(p));
        GoldMoney.give(p, GoldMoney.fromGold(200));
        long g3 = GoldMoney.carried(p);
        java.util.List<Integer> cart = new java.util.ArrayList<>(java.util.Collections.nCopies(Crates.Kind.values().length, 0));
        cart.set(Crates.Kind.SUPPLY.ordinal(), 2);
        cart.set(Crates.Kind.STASH.ordinal(), 1);
        long bill = 2 * PhoenixQuest.keyPrice(p, Crates.Kind.SUPPLY) + PhoenixQuest.keyPrice(p, Crates.Kind.STASH);
        int supplyHad = count(p, ModItems.SUPPLY_KEY.get());
        c.check(PhoenixQuest.purchase(p, cart) && GoldMoney.carried(p) == g3 - bill && count(p, ModItems.SUPPLY_KEY.get()) == supplyHad + 2
            && count(p, ModItems.STASH_KEY.get()) == 2, "Purchase: 2 Supply + 1 Stash, " + GoldMoney.format(bill) + " in one go");
        c.check(!PhoenixQuest.purchase(p, java.util.Collections.nCopies(Crates.Kind.values().length, 0)), "an empty cart buys nothing");
        java.util.List<Integer> tooMuch = new java.util.ArrayList<>(java.util.Collections.nCopies(Crates.Kind.values().length, 0));
        tooMuch.set(Crates.Kind.STASH.ordinal(), PhoenixQuest.MAX_BUY);
        long g4 = GoldMoney.carried(p);
        c.check(!PhoenixQuest.purchase(p, tooMuch) && GoldMoney.carried(p) == g4 && count(p, ModItems.STASH_KEY.get()) == 2, "can't afford the lot: nothing bought, nothing paid");
        ServerPlayer fresh = c.player("phoenix-fresh", UUID.randomUUID());
        PhoenixQuest.setChapter(fresh, PhoenixQuest.CHAPTERS.size());
        GoldMoney.give(fresh, GoldMoney.fromGold(200));
        java.util.List<Integer> mixed = new java.util.ArrayList<>(java.util.Collections.nCopies(Crates.Kind.values().length, 0));
        mixed.set(Crates.Kind.SUPPLY.ordinal(), 1);
        mixed.set(Crates.Kind.BLOOD.ordinal(), 1);
        c.check(!PhoenixQuest.purchase(fresh, mixed) && count(fresh, ModItems.SUPPLY_KEY.get()) == 0, "a locked key in the cart: nothing bought");
        GoldMoney.take(p, GoldMoney.carried(p));
        int supplyNow = count(p, ModItems.SUPPLY_KEY.get());
        c.check(!PhoenixQuest.buyKeys(p, Crates.Kind.SUPPLY, 1) && count(p, ModItems.SUPPLY_KEY.get()) == supplyNow, "no gold, no key");

        // the admin step (/admin npc phoenix progress): met him, each chapter reported in, then each crate mission
        ServerPlayer admin = c.player("phoenix-admin", UUID.randomUUID());
        c.check(PhoenixQuest.advance(admin) == 0 && PhoenixQuest.chapter(admin) == 0, "admin step: meets him, chapter 1");
        c.check(PhoenixQuest.advance(admin) == 1 && GoldMoney.carried(admin) == GoldMoney.fromGold(2), "admin step: chapter 1 passed, 2 gold");
        for (int i = 1; i < total; i++) PhoenixQuest.advance(admin);
        c.check(PhoenixQuest.finished(admin) && count(admin, ModItems.TERRORIST_ROOM_KEY.get()) == 1, "admin steps through Boot Camp: the Terrorist Room Key");
        for (int i = 0; i < PhoenixQuest.CONTRACTS.size(); i++) PhoenixQuest.advance(admin);
        boolean all = true;
        for (Crates.Kind k : Crates.Kind.values()) all &= PhoenixQuest.unlocked(admin, k);
        c.check(all && PhoenixQuest.steps(admin) == PhoenixQuest.STEPS && PhoenixQuest.advance(admin) == -1,
            "admin steps through every crate mission: every key (and no step past the end)");
    }

    private static void crates(GameTests.Checks c) {
        ServerPlayer p = c.player("crate-opener", UUID.randomUUID());
        ServerLevel level = c.level();

        // every crate has a prize of every tier
        for (Crates.Kind kind : Crates.Kind.values()) {
            EnumMap<Crates.Tier, Integer> tiers = new EnumMap<>(Crates.Tier.class);
            for (Crates.Prize prize : kind.prizes) tiers.merge(prize.tier(), 1, Integer::sum);
            c.check(tiers.size() == Crates.Tier.values().length, kind.label + ": a prize in every tier (" + tiers.keySet() + ")");
        }

        // never in a crate: Elytra, Blood Moon crests; each star in exactly one crate
        Map<Item, Integer> starCrates = new java.util.HashMap<>();
        boolean banned = false;
        for (Crates.Kind kind : Crates.Kind.values()) {
            java.util.Set<Item> inThis = new java.util.HashSet<>();
            for (Crates.Prize prize : kind.prizes) inThis.add(prize.stack().get().getItem());
            for (Item item : inThis) {
                if (item == net.minecraft.world.item.Items.ELYTRA || item == ModItems.BLOOD_MOON_CREST.get() || item == ModItems.REVENANT_CREST.get()
                    || item == ModItems.SANGUINE_CREST.get() || item == ModItems.GOREFANG_CREST.get()) banned = true;
                if (item == ModItems.FUN_WISHING_STAR.get() || item == ModItems.ESSENTIAL_WISHING_STAR.get() || item == ModItems.CHANGING_STAR.get()) starCrates.merge(item, 1, Integer::sum);
            }
        }
        c.check(!banned, "no Elytra or Blood Moon crests in any crate");
        c.check(starCrates.size() == 3 && starCrates.values().stream().allMatch(n -> n == 1), "each star is in exactly one crate (" + starCrates.values() + ")");

        // Grandpa Phoenix's own things: each in ONE crate only (a skin kit per skin, the recipe, the book, the headwrap,
        // the wings, the Firebird Sword and Bow)
        Map<String, Integer> where = new java.util.HashMap<>();
        for (Crates.Kind kind : Crates.Kind.values()) {
            java.util.Set<String> inThis = new java.util.HashSet<>();
            for (Crates.Prize prize : kind.prizes) {
                ItemStack st = prize.stack().get();
                WeaponSkins.Skin sk = WeaponSkins.skin(st);
                if (sk != null) inThis.add(st.getItem() + ":" + sk);
                else if (st.is(ModItems.GRENADE_RECIPE.get()) || st.is(ModItems.SKILL_BOOK.get()) || st.is(ModItems.PHOENIX_HEADWRAP.get()) || st.is(ModItems.PHOENIX_WINGS.get()) || st.is(ModItems.RETURN_TO_FEAR.get()) || Knives.isKnife(st)) inThis.add(st.getItem().toString());
            }
            for (String k : inThis) where.merge(k, 1, Integer::sum);
        }
        c.check(where.size() >= 13 && where.values().stream().allMatch(n2 -> n2 == 1), "his own things are each in one crate only (" + where + ")");

        // weapon skins: a Skin Kit on a sword at the anvil keeps its enchantments; a kit doesn't go on a pickaxe
        ItemStack sharp = Crates.enchanted(net.minecraft.world.item.Items.IRON_SWORD, net.minecraft.world.item.enchantment.Enchantments.SHARPNESS, 3);
        ItemStack skinned = WeaponSkins.applied(sharp, WeaponSkins.kit(WeaponSkins.Skin.DESERT_CAMO));
        c.check(WeaponSkins.skin(skinned) == WeaponSkins.Skin.DESERT_CAMO && skinned.is(net.minecraft.world.item.Items.IRON_SWORD)
            && skinned.getEnchantments().equals(sharp.getEnchantments()), "a Skin Kit on a sword: Desert Camo, enchantments kept");
        ItemStack pick = WeaponSkins.applied(new ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE), WeaponSkins.kit(WeaponSkins.Skin.DEMOLITION));
        ItemStack helmet = WeaponSkins.applied(new ItemStack(net.minecraft.world.item.Items.IRON_HELMET), WeaponSkins.kit(WeaponSkins.Skin.ABYSSAL));
        c.check(WeaponSkins.skin(pick) == WeaponSkins.Skin.DEMOLITION && WeaponSkins.skin(helmet) == WeaponSkins.Skin.ABYSSAL
            && helmet.get(net.minecraft.core.component.DataComponents.EQUIPPABLE).assetId().get().identifier().getPath().equals("skin_abyssal"), "a Skin Kit goes on a pickaxe and on armour (worn, it shows the skin too)");
        c.check(WeaponSkins.applied(new ItemStack(net.minecraft.world.item.Items.STICK), WeaponSkins.kit(WeaponSkins.Skin.FIREBIRD)).isEmpty() && WeaponSkins.applied(new ItemStack(ModItems.KARAMBIT.get()), WeaponSkins.kit(WeaponSkins.Skin.FIREBIRD)).isEmpty(),
            "a Skin Kit doesn't go on a stick or a knife");
        c.check(WeaponSkins.skin(WeaponSkins.firebirdBow()) == WeaponSkins.Skin.FIREBIRD && WeaponSkins.firebirdSword().is(net.minecraft.world.item.Items.DIAMOND_SWORD),
            "the Firebird Sword (a diamond sword) and Bow wear the Firebird skin");

        // a recipe from a crate: right-click to learn it (used up); only that player can then craft it, at a crafting table
        ServerPlayer learner = c.player("recipe-learner", UUID.randomUUID());
        ServerPlayer stranger = c.player("recipe-stranger", UUID.randomUUID());
        CrateRecipes.forget(learner);
        learner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.GRENADE_RECIPE.get()));
        ModItems.GRENADE_RECIPE.get().use(level, learner, net.minecraft.world.InteractionHand.MAIN_HAND);
        c.check(CrateRecipes.knows(learner, "grenade") && learner.getMainHandItem().isEmpty(), "right-click the Grenade Recipe: learned, the recipe used up");
        learner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.GRENADE_RECIPE.get()));
        ModItems.GRENADE_RECIPE.get().use(level, learner, net.minecraft.world.InteractionHand.MAIN_HAND);
        c.check(!learner.getMainHandItem().isEmpty(), "already known: the second recipe stays in hand");
        var holder = level.getServer().getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,
            net.minecraft.resources.Identifier.fromNamespaceAndPath(com.alexh.capitalism.Capitalism.MODID, "grenade"))).orElse(null);
        c.check(holder != null && holder.value() instanceof LearnedShapedRecipe, "the Grenade recipe is a learned_shaped recipe");
        if (holder != null && holder.value() instanceof LearnedShapedRecipe grenadeRecipe) {
            ItemStack iron = new ItemStack(net.minecraft.world.item.Items.IRON_INGOT);
            var grid = net.minecraft.world.item.crafting.CraftingInput.of(1, 3, java.util.List.of(iron, new ItemStack(net.minecraft.world.item.Items.GUNPOWDER), iron));
            c.check(grenadeRecipe.matches(grid, level), "iron, gunpowder, iron (a column) matches it");
            net.neoforged.neoforge.common.CommonHooks.setCraftingPlayer(learner);
            ItemStack made = grenadeRecipe.assemble(grid);
            net.neoforged.neoforge.common.CommonHooks.setCraftingPlayer(stranger);
            ItemStack notMade = grenadeRecipe.assemble(grid);
            net.neoforged.neoforge.common.CommonHooks.setCraftingPlayer(null);
            ItemStack crafter = grenadeRecipe.assemble(grid);
            c.check(made.is(ModItems.GRENADE.get()) && made.getCount() == 1, "the learner crafts a Grenade");
            c.check(notMade.isEmpty() && crafter.isEmpty(), "anyone else (or a Crafter block) gets nothing");
        }

        // a Grenade: a bang that hurts what's near but breaks no blocks
        BlockPos wall = BlockPos.containing(c.at(6.5, 2, 6.5));
        level.setBlock(wall, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        net.minecraft.world.entity.monster.zombie.Zombie target = new net.minecraft.world.entity.monster.zombie.Zombie(EntityTypes.ZOMBIE, level);
        Vec3 near = Vec3.atBottomCenterOf(wall.east());
        target.snapTo(near.x, near.y, near.z, 0.0F, 0.0F);
        level.addFreshEntity(target);
        Grenade nade = new Grenade(level, learner);
        Vec3 by = Vec3.atBottomCenterOf(wall.above());
        nade.setPos(by.x, by.y, by.z);
        level.addFreshEntity(nade);
        nade.explode();
        c.check(nade.isRemoved() && level.getBlockState(wall).is(net.minecraft.world.level.block.Blocks.STONE), "the Grenade goes off and the stone next to it stays");
        c.check(target.getHealth() < target.getMaxHealth(), "...and hurts the zombie beside it (" + target.getHealth() + " / " + target.getMaxHealth() + ")");
        // ...but a town NPC right beside it isn't hurt or moved; the damage is only a little (3 hearts at most)
        c.check(target.getMaxHealth() - target.getHealth() <= Grenade.DAMAGE + 0.01, "its damage stays within its limit (at most " + Grenade.DAMAGE + ")");
        var butcher = ModEntities.BUTCHER.get().create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        if (butcher != null) {
            butcher.snapTo(near.x, near.y, near.z + 1.0, 0.0F, 0.0F);
            level.addFreshEntity(butcher);
            Grenade nade2 = new Grenade(level, learner);
            nade2.setPos(by.x, by.y, by.z);
            level.addFreshEntity(nade2);
            nade2.explode();
            c.check(Grenade.npc(butcher) && butcher.getHealth() == butcher.getMaxHealth() && butcher.getDeltaMovement().lengthSqr() < 1.0E-6,
                "a town NPC (the Butcher) isn't hurt or pushed by a Grenade");
            butcher.discard();
        }
        // Phoenix Wings: constant Slow Falling while worn (no flying)
        ServerPlayer winged = c.player("wings-wearer", UUID.randomUUID());
        com.alexh.capitalism.back.Back.set(winged, new ItemStack(ModItems.PHOENIX_WINGS.get()));
        PhoenixGear.slowFall(winged);
        c.check(PhoenixGear.wearingWings(winged) && winged.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING) && !winged.getAbilities().mayfly,
            "Phoenix Wings: Slow Falling, and no flying");
        // a Firebird Sword given another skin goes back to "Diamond Sword", keeping its enchantments
        ItemStack fire = WeaponSkins.firebirdSword();
        fire.enchant(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS), 2);
        fire.setDamageValue(100);
        ItemStack gold = WeaponSkins.applied(fire, WeaponSkins.kit(WeaponSkins.Skin.GOLD_LEAF));
        c.check(WeaponSkins.skin(gold) == WeaponSkins.Skin.GOLD_LEAF && gold.getHoverName().getString().equals(new ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD).getHoverName().getString())
            && gold.getDamageValue() == 100 && gold.getEnchantments().equals(fire.getEnchantments()), "re-skinned: its own name back, damage and enchantments kept");
        target.discard();

        // the knives: swords by tag (enchanting, smith repairs with diamonds), short reach, a heavy stab and a backstab
        for (ItemStack knife : java.util.List.of(new ItemStack(ModItems.KARAMBIT.get()), new ItemStack(ModItems.BUTTERFLY_KNIFE.get()))) {
            String name = knife.getHoverName().getString();
            c.check(knife.is(net.minecraft.tags.ItemTags.SWORDS) && knife.isValidRepairItem(new ItemStack(net.minecraft.world.item.Items.DIAMOND))
                && com.alexh.capitalism.weaponsmith.WeaponsmithTableRecipes.isWeapon(knife) && knife.isDamageableItem(), name + ": a sword (repaired with diamonds, at the Weaponsmith's)");
            c.check(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS).value().canEnchant(knife), name + ": takes Sharpness like a sword");
        }
        ServerPlayer stabber = c.player("knife-stabber", UUID.randomUUID());
        stabber.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.KARAMBIT.get()));
        // (what the game does on the player's next tick: the held knife's stats apply)
        stabber.getMainHandItem().getOrDefault(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS, net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY)
            .forEach(net.minecraft.world.entity.EquipmentSlot.MAINHAND, (attr, mod) -> { var inst = stabber.getAttribute(attr); if (inst != null) inst.addOrUpdateTransientModifier(mod); });
        c.check(Math.abs(stabber.entityInteractionRange() - Knives.REACH) < 0.01, "a knife's reach: " + stabber.entityInteractionRange() + " blocks");
        float[] lost = new float[2];
        for (int back = 0; back < 2; back++) {
            Vec3 spot = c.at(10.5, 2, 10.5 + back * 4);
            net.minecraft.world.entity.monster.zombie.Zombie z = new net.minecraft.world.entity.monster.zombie.Zombie(EntityTypes.ZOMBIE, level);
            z.setNoAi(true);
            z.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);      // facing +z
            z.setYHeadRot(0.0F);
            level.addFreshEntity(z);
            // in front of it (on its +z side) looking back at it, or behind it (-z) looking the same way it does
            if (back == 0) stabber.snapTo(spot.x, spot.y, spot.z + 1.2, 180.0F, 15.0F);
            else stabber.snapTo(spot.x, spot.y, spot.z - 1.2, 0.0F, 15.0F);
            float before = z.getHealth();
            Knives.heavyStab(level, stabber, stabber.getMainHandItem());
            lost[back] = before - z.getHealth();
            z.discard();
        }
        c.check(lost[0] > 4.0F, "the heavy stab from the front: " + lost[0] + " damage (a light slash is 4)");
        c.check(lost[1] > lost[0] * 1.6F, "a backstab: " + lost[1] + " damage, far more than from the front");
        Vec3 nowhere = c.at(10.5, 2, 30.5);
        stabber.snapTo(nowhere.x, nowhere.y, nowhere.z, 0.0F, 0.0F);
        c.check(!Knives.heavyStab(level, stabber, stabber.getMainHandItem()), "nothing within reach: the stab misses");

        // the Bomb Site Crate's made-up prizes: a Knockback II crossbow, a Great (rare, level II) lesson book
        ItemStack bow = Crates.enchanted(net.minecraft.world.item.Items.CROSSBOW, net.minecraft.world.item.enchantment.Enchantments.KNOCKBACK, 2);
        c.check(bow.getEnchantments().getLevel(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
            .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.KNOCKBACK)) == 2, "Bomb Site: a Knockback II crossbow");
        ItemStack lesson = Crates.greatLesson();
        var book = com.alexh.capitalism.librarian.SkillBookItem.book(lesson);
        var skill = com.alexh.capitalism.librarian.SkillBookItem.skill(lesson);
        c.check(book != null && book.delicate() && skill != null && skill.rare && !skill.trait,
            "Bomb Site: a Great lesson book, level II (" + (skill == null ? "?" : skill.title) + ")");

        // the odds: about 80% Mil-Spec, the rarest well under 1%
        RandomSource random = RandomSource.create(42L);
        Map<Crates.Tier, Integer> rolled = new EnumMap<>(Crates.Tier.class);
        int n = 50000;
        for (int i = 0; i < n; i++) rolled.merge(Crates.roll(Crates.Kind.SUPPLY, random).tier(), 1, Integer::sum);
        double milSpec = rolled.getOrDefault(Crates.Tier.MIL_SPEC, 0) / (double) n;
        double rare = rolled.getOrDefault(Crates.Tier.RARE_SPECIAL, 0) / (double) n;
        c.check(milSpec > 0.77 && milSpec < 0.83, "Mil-Spec about 80% (" + String.format("%.2f", milSpec * 100) + "%)");
        c.check(rare > 0.0005 && rare < 0.006, "Rare Special about 0.26% (" + String.format("%.2f", rare * 100) + "%)");

        // a Supply Crate block next to them
        BlockPos at = BlockPos.containing(c.at(3.5, 2, 4.5));
        level.setBlock(at, ModBlocks.SUPPLY_CRATE.get().defaultBlockState(), 3);
        BlockState crate = level.getBlockState(at);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false);

        // no Terrorist Room Key: locked, even with a crate key
        p.getInventory().add(new ItemStack(ModItems.SUPPLY_KEY.get(), 2));
        c.check(Crates.open(p, Crates.Kind.SUPPLY) == null && count(p, ModItems.SUPPLY_KEY.get()) == 2, "no Terrorist Room Key: the crate stays shut");
        p.getInventory().add(new ItemStack(ModItems.TERRORIST_ROOM_KEY.get()));
        c.check(Crates.open(p, Crates.Kind.BLOOD) == null, "no Blood Moon Key: a Blood Moon Crate stays shut");
        c.check(Crates.open(p, Crates.Kind.BOMB_SITE) == null, "no Bomb Site Key: a Bomb Site Crate stays shut");

        // right-click the crate, then Open (as its screen does): a Supply Key used, the crate still there
        crate.useWithoutItem(level, p, hit);
        Crates.handle(p, Crates.OPEN, Crates.Kind.SUPPLY.ordinal());
        c.check(Crates.pending(p) && count(p, ModItems.SUPPLY_KEY.get()) == 1 && level.getBlockState(at).is(ModBlocks.SUPPLY_CRATE.get()),
            "opening uses one Supply Key, never the crate");
        c.check(Crates.claim(p) && !Crates.pending(p), "claimed");
        c.check(!Crates.claim(p), "it can't be claimed twice");
        Crates.handle(p, Crates.OPEN, Crates.Kind.BLOOD.ordinal());
        c.check(!Crates.pending(p) && count(p, ModItems.SUPPLY_KEY.get()) == 1, "Open asks for the crate they looked into (not another kind)");

        // straight through: the prize waits, then comes
        Crates.Prize won = Crates.open(p, Crates.Kind.SUPPLY);
        Item prize = won == null ? null : won.stack().get().getItem();
        int had = prize == null ? 0 : count(p, prize);
        c.check(won != null && Crates.pending(p) && count(p, ModItems.SUPPLY_KEY.get()) == 0, "the last key opens it; the prize waits while the reel spins");
        c.check(Crates.claim(p) && prize != null && count(p, prize) > had,
            "claimed: " + (won == null ? "?" : won.stack().get().getHoverName().getString() + " (" + won.tier().label + ")"));
        c.check(Crates.open(p, Crates.Kind.SUPPLY) == null, "no keys left: nothing opens");

        // too far away: Open does nothing
        p.getInventory().add(new ItemStack(ModItems.SUPPLY_KEY.get()));
        crate.useWithoutItem(level, p, hit);
        Vec3 far = c.at(2.5, 2, 20.5);
        p.snapTo(far.x, far.y, far.z, 0.0F, 0.0F);
        Crates.handle(p, Crates.OPEN, Crates.Kind.SUPPLY.ordinal());
        c.check(!Crates.pending(p) && count(p, ModItems.SUPPLY_KEY.get()) == 1, "walked away from the crate: it doesn't open");
    }

    private static void rooms(GameTests.Checks c) {
        ServerLevel level = c.level();
        ServerPlayer p = c.player("room-guest", UUID.randomUUID());
        // a Terrorist Room Door facing south (placed from the north, looking south): the player stands outside it
        BlockPos lower = BlockPos.containing(c.at(2.5, 2, 4.5));
        BlockState door = ModBlocks.TERRORIST_DOOR.get().defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        level.setBlock(lower, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 3);
        level.setBlock(lower.above(), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(lower), Direction.NORTH, lower, false);

        c.check(!RoomDoorBlock.inside(level.getBlockState(lower), lower, p), "standing outside");
        level.getBlockState(lower).useWithoutItem(level, p, hit);
        c.check(!level.getBlockState(lower).getValue(DoorBlock.OPEN), "no key: the Terrorist Room Door stays locked");
        p.getInventory().add(new ItemStack(ModItems.TERRORIST_ROOM_KEY.get()));
        level.getBlockState(lower).useWithoutItem(level, p, hit);
        c.check(level.getBlockState(lower).getValue(DoorBlock.OPEN) && level.getBlockState(lower.above()).getValue(DoorBlock.OPEN),
            "with the Terrorist Room Key it opens (both halves)");
        level.getBlockState(lower).tick(level, lower, level.getRandom());
        c.check(!level.getBlockState(lower).getValue(DoorBlock.OPEN), "...and shuts by itself");

        // inside, without a key: it lets you out
        ServerPlayer stuck = c.player("room-stuck", UUID.randomUUID());
        Vec3 in = c.at(2.5, 2, 6.5);
        stuck.snapTo(in.x, in.y, in.z, 0.0F, 0.0F);
        c.check(RoomDoorBlock.inside(level.getBlockState(lower), lower, stuck), "standing inside");
        level.getBlockState(lower).useWithoutItem(level, stuck, hit);
        c.check(level.getBlockState(lower).getValue(DoorBlock.OPEN), "from inside it opens without a key (nobody's trapped)");
        level.getBlockState(lower).tick(level, lower, level.getRandom());

        // the Dud TNT is only for looks; the crates are only for those with the Terrorist Room Key
        level.setBlock(lower.east(3), ModBlocks.DUD_TNT.get().defaultBlockState(), 3);
        c.check(level.getBlockState(lower.east(3)).is(ModBlocks.DUD_TNT.get()), "a Dud TNT stays put");
        c.check(Crates.mayUse(p) && !Crates.mayUse(stuck), "the crates: only with the Terrorist Room Key");
    }
}
