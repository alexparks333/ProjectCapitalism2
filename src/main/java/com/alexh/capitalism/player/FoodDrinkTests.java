package com.alexh.capitalism.player;

import com.alexh.capitalism.core.CapitalismConfig;
import com.alexh.capitalism.core.GoldenBonus;
import com.alexh.capitalism.core.ModAttachments;
import com.alexh.capitalism.core.ModEffects;
import com.alexh.capitalism.core.ModItems;
import com.alexh.capitalism.block.LiquorType;
import com.alexh.capitalism.gametest.GameTests;
import com.alexh.capitalism.npc.NpcShops;
import com.alexh.capitalism.occupation.Job;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.UseRemainder;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.ConsumeEffect;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

// Automated checks for the buffs from food and drinks (Cook.md, Bartending.md), run by the game test server
// (gametest/GameTests, `gradlew runGameTestServer`):
//  - every meal / drink with effects, eaten or drunk the real way: it gives exactly the effects it lists (level and
//    time) and hands back its bowl / bottle / stick
//  - gold bars: cocktails and shots overflow into gold water, Gourmet food into gold drumsticks
//  - the special effects: Scholar's Focus, Green Thumb Aura, Ender Leap, Luminescent Aura, Magma Trail, Phase Step,
//    Overworld Mojito, Phantom's Nightcap, Zombie's Hangover Cure (and Cooks eating raw food), Berserker's Rage,
//    Dolphin's Grace skimming, Life Siphon, Spatial Dislocation, Fortune Boost
//  - the rule that NPC shops never sell anything with effects
// Not testable here: Lava Swimmer (your own client moves you in lava) and Treasure Sight (needs a real shipwreck).
public final class FoodDrinkTests {

    static {
        GameTests.register("food_effects", FoodDrinkTests::itemEffects);
        GameTests.register("intoxication", FoodDrinkTests::intoxication);
        GameTests.register("specialty_drinks_2", FoodDrinkTests::specialtyDrinks2);
        GameTests.register("specialty_meals_2", FoodDrinkTests::specialtyMeals2);
        GameTests.register("food_gold_bars", FoodDrinkTests::goldBars);
        GameTests.register("food_meal_specials", FoodDrinkTests::mealSpecials);
        GameTests.register("food_drink_specials", FoodDrinkTests::drinkSpecials);
        GameTests.register("food_drink_combat", FoodDrinkTests::drinkCombat);
        GameTests.register("food_npc_rule", FoodDrinkTests::npcRule);
        GameTests.register("food_bar_top", FoodDrinkTests::foodBarTop);
        GameTests.register("tiki_drinks", FoodDrinkTests::tikiDrinks);
        GameTests.register("specialty_sushi", FoodDrinkTests::specialtySushi);
    }

    // The tiki drinks (Bartending.md > The tiki drinks): each has one Bartending Table recipe and no two recipes take
    // the same things; coconuts (4 a token at the Friendly Mart) juice into Coconut Water and make Coconut Cream; the
    // Coconut Cooler has no alcohol; the Coco Loco needs no glass and hands nothing back; and the special effects:
    // Suffering Bastard sobers you up, Lava Bowl is shared, Test Pilot stops fall damage, Shark Bite hits harder in
    // water, Island Time halves hunger, Beachcomber finds at most one thing at a time
    private static void tikiDrinks(GameTests.Checks c) {
        List<com.alexh.capitalism.block.BartenderRecipe> recipes = com.alexh.capitalism.block.BartenderRecipe.RECIPES;
        for (var tiki : ModItems.TIKI_DRINKS) {
            long n = recipes.stream().filter(r -> r.result().get() == tiki.get()).count();
            c.check(n == 1, name(new ItemStack(tiki.get())) + " has one Bartending Table recipe (" + n + ")");
        }
        String clash = null;
        for (int i = 0; i < recipes.size() && clash == null; i++) {
            for (int j = i + 1; j < recipes.size(); j++) {
                if (sameIngredients(recipes.get(i), recipes.get(j))) {
                    clash = name(new ItemStack(recipes.get(i).result().get())) + " / " + name(new ItemStack(recipes.get(j).result().get()));
                    break;
                }
            }
        }
        c.check(clash == null, "no two Bartending Table recipes take the same ingredients" + (clash == null ? "" : " (" + clash + ")"));
        c.check(com.alexh.capitalism.block.JuiceType.COCONUT.fruit() == ModItems.COCONUT.get()
            && com.alexh.capitalism.block.JuiceType.COCONUT.result() == ModItems.JUICE_BUCKETS.get(com.alexh.capitalism.block.JuiceType.COCONUT).get(),
            "6 coconuts in a Juicer make a Bucket o' Coconut Water");
        c.check(recipes.stream().anyMatch(r -> r.result().get() == ModItems.COCONUT_CREAM.get() && r.count() == 4
            && r.ingredients().stream().filter(s -> s.get() == ModItems.COCONUT.get()).count() == 2), "2 coconuts, milk and sugar make 4 Coconut Cream");
        c.check(com.alexh.capitalism.friendsville.IslandMart.WARES.stream().anyMatch(w -> w.tokens() == 1
            && w.stack().get().is(ModItems.COCONUT.get()) && w.stack().get().getCount() == 4), "the Friendly Mart sells 4 coconuts for 1 token");
        c.check(recipes.stream().anyMatch(r -> r.result().get() == ModItems.COCO_LOCO.get() && r.bottles() == 0), "a Coco Loco needs no glass bottle");

        // the Coconut Cooler: no alcohol, no warmth, nothing toward getting tipsy
        ItemStack cooler = new ItemStack(ModItems.COCONUT_COOLER.get());
        c.check(!ModItems.isAlcoholic(cooler) && Intoxication.strength(cooler) == 0, "the Coconut Cooler has no alcohol");
        c.check(ModItems.isAlcoholic(new ItemStack(ModItems.COCO_LOCO.get())), "the Coco Loco does");
        ServerPlayer loco = c.player();
        c.check(c.consume(loco, new ItemStack(ModItems.COCO_LOCO.get())).isEmpty(), "a Coco Loco hands nothing back (the coconut was the cup)");

        // Suffering Bastard: Hammered -> sober, and drinks don't count while Clear Head lasts
        ServerPlayer drunk = c.player();
        Intoxication.drink(drunk, Intoxication.HAMMERED_AT);
        c.check(drunk.hasEffect(ModEffects.HAMMERED), "(set up: hammered)");
        c.consume(drunk, new ItemStack(ModItems.SUFFERING_BASTARD.get()));
        c.check(!drunk.hasEffect(ModEffects.HAMMERED) && Intoxication.today(drunk) == 0 && drunk.hasEffect(ModEffects.CLEAR_HEAD),
            "Suffering Bastard: sobered up, the day's count back to 0, Clear Head");
        for (int i = 0; i < 4; i++) c.consume(drunk, new ItemStack(ModItems.SHOTS.get(LiquorType.TEQUILA).get()));
        c.check(Intoxication.today(drunk) == 0 && !drunk.hasEffect(ModEffects.TIPSY), "Clear Head: 4 shots don't count");

        // Lava Bowl: everyone within 6 blocks gets its Regeneration (35 s) and Luck (5 min), not someone far off
        ServerPlayer host = c.player();
        ServerPlayer friend = c.player();
        friend.snapTo(host.getX() + 3, host.getY(), host.getZ(), 0, 0);
        ServerPlayer faraway = c.player();
        faraway.snapTo(host.getX() + 20, host.getY(), host.getZ(), 0, 0);
        c.consume(host, new ItemStack(ModItems.LAVA_BOWL.get()));
        MobEffectInstance regen = friend.getEffect(MobEffects.REGENERATION);
        MobEffectInstance luck = friend.getEffect(MobEffects.LUCK);
        c.check(regen != null && regen.getDuration() == 35 * 20 && luck != null && luck.getDuration() == 5 * 60 * 20,
            "Lava Bowl: a friend 3 blocks away gets 35 s of Regeneration and 5 min of Luck");
        c.check(!faraway.hasEffect(MobEffects.REGENERATION) && !faraway.hasEffect(MobEffects.LUCK), "Lava Bowl: someone 20 blocks away doesn't");

        // Test Pilot: no fall damage (other damage still hurts)
        ServerPlayer pilot = c.player();
        pilot.addEffect(new MobEffectInstance(ModEffects.TEST_PILOT, 400));
        pilot.hurtServer(c.level(), c.level().damageSources().fall(), 10.0F);
        c.check(pilot.getHealth() == pilot.getMaxHealth(), "Test Pilot: a fall doesn't hurt (health " + pilot.getHealth() + ")");
        pilot.hurtServer(c.level(), c.level().damageSources().generic(), 2.0F);
        c.check(pilot.getHealth() < pilot.getMaxHealth(), "Test Pilot: other damage still hurts");

        // Shark Bite: +25% damage while you're in water, none on land
        BlockPos pool = BlockPos.containing(c.at(5, 1, 5));
        for (boolean wet : new boolean[]{false, true}) {
            ServerPlayer shark = c.player();
            shark.addEffect(new MobEffectInstance(ModEffects.FRENZY, 400));
            c.level().setBlockAndUpdate(pool, wet ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState());
            shark.snapTo(pool.getX() + 0.5, pool.getY(), pool.getZ() + 0.5, 0, 0);
            shark.doTick();   // the real entity tick: it notices the water (tick() alone doesn't)
            LivingEntity target = EntityTypes.ZOMBIE.create(c.level(), EntitySpawnReason.MOB_SUMMONED);
            target.snapTo(shark.getX() + 1, shark.getY(), shark.getZ(), 0, 0);
            c.level().addFreshEntity(target);
            float before = target.getHealth();
            target.hurtServer(c.level(), c.level().damageSources().playerAttack(shark), 4.0F);
            float dealt = before - target.getHealth();
            c.near(dealt, wet ? 5.0 : 4.0, 0.3, "Shark Bite: " + (wet ? "in water, 4 damage becomes 5" : "on land, 4 stays 4"));
            target.discard();
        }
        c.level().setBlockAndUpdate(pool, Blocks.AIR.defaultBlockState());

        // Island Time: hunger goes down half as fast
        ServerPlayer islander = c.player();
        islander.addEffect(new MobEffectInstance(ModEffects.ISLAND_TIME, 400));
        float hungerBefore = exhaustion(islander);
        islander.causeFoodExhaustion(1.0F);
        c.near(exhaustion(islander) - hungerBefore, 0.5, 1e-4, "Island Time: half the hunger");

        // Beachcomber: digging lots of sand at once finds at most one thing (then a cooldown), so it's no money farm
        ServerPlayer comber = c.player();
        comber.addEffect(new MobEffectInstance(ModEffects.BEACHCOMBER, 20000));
        BlockPos sand = BlockPos.containing(c.at(1, 1, 1));
        int extra = 0;
        for (int i = 0; i < 300; i++) {
            c.level().setBlockAndUpdate(sand, Blocks.SAND.defaultBlockState());
            comber.gameMode.destroyBlock(sand);
            for (ItemEntity drop : c.level().getEntitiesOfClass(ItemEntity.class, new AABB(sand).inflate(2))) {
                if (!drop.getItem().is(Items.SAND)) extra += drop.getItem().getCount() > 0 ? 1 : 0;
                drop.discard();
            }
        }
        c.check(extra == 1, "Beachcomber: 300 sand dug in one go turns up exactly one find (got " + extra + ")");
    }

    // the same ingredients, in any order (the table matches either way)
    private static boolean sameIngredients(com.alexh.capitalism.block.BartenderRecipe a, com.alexh.capitalism.block.BartenderRecipe b) {
        List<Item> left = new ArrayList<>();
        for (var s : a.ingredients()) left.add(s.get());
        if (left.size() != b.ingredients().size()) return false;
        for (var s : b.ingredients()) {
            if (!left.remove(s.get())) return false;
        }
        return true;
    }

    // Ordinary food stops at YOUR food bar's top (mixin/PlayerMixin): a Poor diet's smaller bar is full at 16, not 20
    // (eating there was wasted: the bar is cut straight back). A Balanced diet's 22 still has room at 20. Gourmet and
    // Cook-made food can always be eaten (it fills the gold drumsticks).
    private static void foodBarTop(GameTests.Checks c) {
        ServerPlayer p = c.player();
        ThirstData data = p.getData(ModAttachments.THIRST.get());

        data.foodCap = 16;
        p.getFoodData().setFoodLevel(16);
        c.check(!startsEating(c, p, new ItemStack(Items.COOKED_BEEF)), "Poor diet, bar full at 16: ordinary food can't be eaten");
        p.getFoodData().setFoodLevel(15);
        c.check(startsEating(c, p, new ItemStack(Items.COOKED_BEEF)), "...one point below its top, it can");

        p.getFoodData().setFoodLevel(16);
        ItemStack cookMade = new ItemStack(Items.COOKED_BEEF);
        com.alexh.capitalism.occupation.CookMadeFood.makeCookMade(cookMade);
        c.check(!startsEating(c, p, cookMade), "Cook-made food stops at the bar's top like ordinary food (only full strength, no gold)");
        p.getFoodData().setFoodLevel(15);
        c.check(startsEating(c, p, cookMade), "...below it, it can be eaten");
        p.getFoodData().setFoodLevel(4);
        c.check(!startsEating(c, p, new ItemStack(Items.CARROT)) && !startsEating(c, p, new ItemStack(Items.DRIED_KELP)), "raw vegetables and Dried Kelp can't be eaten");
        c.check(!com.alexh.capitalism.occupation.GourmetFood.givesGold(cookMade) && com.alexh.capitalism.occupation.GourmetFood.givesGold(new ItemStack(ModItems.MINERS_CASSEROLE.get())), "Cook-made steak never fills gold drumsticks; a Gourmet dish does");
        p.getFoodData().setFoodLevel(16);
        c.check(startsEating(c, p, new ItemStack(ModItems.MINERS_CASSEROLE.get())), "a Gourmet dish can be eaten with the bar full");

        data.foodCap = 22;
        p.getFoodData().setFoodLevel(20);
        c.check(startsEating(c, p, new ItemStack(Items.COOKED_BEEF)), "Balanced diet: at 20 of 22 there's still room");
        data.foodCap = 20;
        c.check(!startsEating(c, p, new ItemStack(Items.COOKED_BEEF)), "a normal full bar (20): ordinary food can't be eaten");
    }

    // right-click with it, like a player: does eating start? (the "can you eat now" check is in here, not in finishing)
    private static boolean startsEating(GameTests.Checks c, ServerPlayer p, ItemStack stack) {
        p.stopUsingItem();
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
        stack.use(c.level(), p, net.minecraft.world.InteractionHand.MAIN_HAND);
        boolean started = p.isUsingItem();
        p.stopUsingItem();
        return started;
    }

    private FoodDrinkTests() {
    }

    // Loaded by GameTests.init (runs the static block above)
    public static void init() {
    }

    private static List<MobEffectInstance> listedEffects(ItemStack stack) {
        List<MobEffectInstance> effects = new ArrayList<>();
        Consumable consumable = stack.get(DataComponents.CONSUMABLE);
        if (consumable == null) return effects;
        for (ConsumeEffect effect : consumable.onConsumeEffects()) {
            if (effect instanceof ApplyStatusEffectsConsumeEffect apply) effects.addAll(apply.effects());
        }
        return effects;
    }

    private static String name(ItemStack stack) {
        return stack.getHoverName().getString();
    }

    // Every one of our items with effects: eat / drink it, get exactly those effects, get the bowl / bottle back
    private static void itemEffects(GameTests.Checks c) {
        int tested = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            if (!BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(com.alexh.capitalism.Capitalism.MODID)) continue;
            ItemStack stack = new ItemStack(item);
            // (raw chicken cuts only have raw chicken's chance of Hunger: not a meal's effect)
            if (com.alexh.capitalism.farmer.MeatCut.isCut(stack)) continue;
            List<MobEffectInstance> listed = listedEffects(stack);
            if (listed.isEmpty()) continue;
            tested++;
            ServerPlayer player = c.player();
            player.getFoodData().setFoodLevel(10);
            UseRemainder remainder = stack.get(DataComponents.USE_REMAINDER);
            ItemStack left = c.consume(player, stack.copy());
            for (MobEffectInstance expected : listed) {
                MobEffectInstance got = player.getEffect(expected.getEffect());
                String what = name(stack) + " gives " + expected.getEffect().value().getDisplayName().getString()
                    + (expected.getAmplifier() > 0 ? " " + (expected.getAmplifier() + 1) : "");
                if (got == null) {
                    c.fail(what + ": not there after eating / drinking");
                    continue;
                }
                c.check(got.getAmplifier() == expected.getAmplifier(), what + ": level " + (expected.getAmplifier() + 1) + " (got " + (got.getAmplifier() + 1) + ")");
                c.check(got.getDuration() == expected.getDuration(), what + ": " + expected.getDuration() / 20 + " s (got " + got.getDuration() / 20 + " s)");
            }
            if (remainder != null) {
                Item back = remainder.convertInto().item().value();
                c.check(left.is(back), name(stack) + " hands back " + name(new ItemStack(back)) + " (got " + name(left) + ")");
            }
        }
        // 20 first-round meals and drinks + 8 second-round Specialty drinks + 8 second-round Specialty meals + 4 tiki
        // drinks + 10 second-round tiki drinks
        c.check(tested == 50, "found all 50 meals and drinks with effects (got " + tested + ")");
    }

    // Overflow: cocktails / shots into gold water, Gourmet food into gold drumsticks (by hand: half)
    private static void goldBars(GameTests.Checks c) {
        for (var drink : List.of(ModItems.GLOWBERRY_GOLD_RUSH.get(), ModItems.CLASSIC_OLD_FASHIONED.get(), ModItems.SHOTS.get(LiquorType.TEQUILA).get())) {
            ItemStack stack = new ItemStack(drink);
            int water = GoldenBonus.of(stack).water();
            ServerPlayer full = c.player();
            ThirstData data = full.getData(ModAttachments.THIRST.get());
            c.consume(full, stack.copy());
            c.check(data.getGoldThirstInt() == water, name(stack) + " at full thirst: " + water + " gold water (got " + data.getGoldThirstInt() + ")");
            ServerPlayer thirsty = c.player();
            ThirstData thirst = thirsty.getData(ModAttachments.THIRST.get());
            thirst.drain(6);
            c.consume(thirsty, stack.copy());
            int intoBar = Math.min(6, water);
            c.check(thirst.getThirstInt() == 14 + intoBar && thirst.getGoldThirstInt() == water - intoBar,
                name(stack) + " 6 short: bar " + (14 + intoBar) + ", gold " + (water - intoBar) + " (got " + thirst.getThirstInt() + ", " + thirst.getGoldThirstInt() + ")");
        }
        double hand = CapitalismConfig.GOURMET_GOLD_HAND.get();
        ItemStack steak = new ItemStack(ModItems.STEAK_ROLL.get());
        int hunger = steak.get(DataComponents.FOOD).nutrition();
        ServerPlayer full = c.player();
        full.getFoodData().setFoodLevel(20);
        c.consume(full, steak.copy());
        int gold = full.getData(ModAttachments.THIRST.get()).getGoldFood();
        c.check(gold == (int) Math.round(hunger * hand), "Steak Roll when full: " + Math.round(hunger * hand) + " gold drumstick points (got " + gold + ")");
        // gold rush (Cook.md): gold-only Gourmet food gives 1.5 s of fast healing, not the meal's saturation...
        ServerPlayer rush = c.player();
        ThirstData rushData = rush.getData(ModAttachments.THIRST.get());
        rush.getFoodData().setFoodLevel(20);
        rush.getFoodData().setSaturation(0f);
        c.consume(rush, steak.copy());
        c.check(rush.getFoodData().getSaturationLevel() == ThirstData.GOLD_RUSH_SATURATION && rushData.goldRushTicks == ThirstData.GOLD_RUSH_TICKS,
            "gold-only Steak Roll: a gold rush (saturation " + rush.getFoodData().getSaturationLevel() + ", " + rushData.goldRushTicks + " ticks)");
        for (int i = 0; i < ThirstData.GOLD_RUSH_TICKS; i++) rushData.tickGoldRush(rush.getFoodData());
        c.check(rush.getFoodData().getSaturationLevel() == 0f, "...and after 1.5 s its saturation is gone (got " + rush.getFoodData().getSaturationLevel() + ")");
        // ...and doesn't stack with saturation from a normal meal
        ServerPlayer fed = c.player();
        fed.getFoodData().setFoodLevel(20);
        fed.getFoodData().setSaturation(3f);
        c.consume(fed, steak.copy());
        c.check(fed.getFoodData().getSaturationLevel() == 3f && fed.getData(ModAttachments.THIRST.get()).goldRushTicks == 0,
            "gold-only Steak Roll with saturation left: no change, no rush (got " + fed.getFoodData().getSaturationLevel() + ")");
        ServerPlayer half = c.player();
        half.getFoodData().setFoodLevel(10);
        c.consume(half, steak.copy());
        int over = 10 + hunger - 20;
        c.check(half.getFoodData().getFoodLevel() == 20, "Steak Roll at 10: the bar fills (got " + half.getFoodData().getFoodLevel() + ")");
        c.check(half.getData(ModAttachments.THIRST.get()).getGoldFood() == (int) Math.round(over * hand),
            "Steak Roll at 10: the rest is gold (" + Math.round(over * hand) + ", got " + half.getData(ModAttachments.THIRST.get()).getGoldFood() + ")");
        ServerPlayer plain = c.player();
        plain.getFoodData().setFoodLevel(16);
        c.consume(plain, new ItemStack(Items.BREAD));
        c.check(plain.getData(ModAttachments.THIRST.get()).getGoldFood() == 0, "plain bread never makes gold");
    }

    // Scholar's Focus, Green Thumb Aura, Ender Leap
    private static void mealSpecials(GameTests.Checks c) {
        Mob zombie = EntityTypes.ZOMBIE.create(c.level(), EntitySpawnReason.MOB_SUMMONED);
        for (boolean focus : new boolean[]{false, true}) {
            ServerPlayer player = c.player();
            if (focus) player.addEffect(new MobEffectInstance(ModEffects.SCHOLARS_FOCUS, 200));
            LivingExperienceDropEvent event = new LivingExperienceDropEvent(zombie, player, 5);
            MealEffects.onExperienceDrop(event);
            c.check(event.getDroppedExperience() == (focus ? 10 : 5), (focus ? "Scholar's Focus" : "no effect") + ": a 5-XP kill drops " + event.getDroppedExperience());
        }

        // Green Thumb: wheat on farmland next to you grows; grass doesn't sprout
        BlockPos farm = BlockPos.containing(c.at(1, 1, 1));
        BlockPos grass = BlockPos.containing(c.at(3, 1, 3));
        for (boolean thumb : new boolean[]{false, true}) {
            c.level().setBlockAndUpdate(farm, Blocks.FARMLAND.defaultBlockState());
            c.level().setBlockAndUpdate(farm.above(), Blocks.WHEAT.defaultBlockState());
            c.level().setBlockAndUpdate(grass, Blocks.GRASS_BLOCK.defaultBlockState());
            c.level().setBlockAndUpdate(grass.above(), Blocks.SHORT_GRASS.defaultBlockState());
            ServerPlayer farmer = c.player();
            if (thumb) farmer.addEffect(new MobEffectInstance(ModEffects.GREEN_THUMB, 2000));
            for (int second = 1; second <= 40; second++) {
                farmer.tickCount = second * 20;
                MealEffects.onServerPlayerTick(new PlayerTickEvent.Post(farmer));
            }
            BlockState wheat = c.level().getBlockState(farm.above());
            int age = wheat.getBlock() instanceof CropBlock crop ? crop.getAge(wheat) : -1;
            if (thumb) c.check(age == 7, "Green Thumb Aura: wheat next to you is ripe in 40 seconds (age " + age + ")");
            else c.check(age == 0, "no Green Thumb: wheat doesn't grow on its own here (age " + age + ")");
            c.check(c.level().getBlockState(grass.above()).is(Blocks.SHORT_GRASS), (thumb ? "Green Thumb" : "no effect") + ": grass isn't bone-mealed");
        }

        // Ender Leap: blink forward, half a hunger point, once a second; not without food or the effect
        for (int setup = 0; setup < 3; setup++) {
            ServerPlayer leaper = c.player();
            if (setup > 0) leaper.addEffect(new MobEffectInstance(ModEffects.ENDER_LEAP, 2000));
            leaper.getFoodData().setFoodLevel(setup == 2 ? 0 : 20);
            leaper.setYRot(0);
            // up in open air, away from blocks other tests put down
            Vec3 sky = c.at(2.5, 40, 2.5);
            leaper.snapTo(sky.x, sky.y, sky.z, 0, 0);
            Vec3 before = leaper.position();
            float exhausted = exhaustion(leaper);
            MealEffects.enderLeap(leaper);
            double moved = leaper.position().distanceTo(before);
            if (setup == 1) {
                c.check(moved > 6, "Ender Leap: blinked forward " + String.format("%.1f", moved) + " blocks");
                c.near(exhaustion(leaper) - exhausted, 2.0, 1e-4, "Ender Leap costs half a hunger point");
                Vec3 landed = leaper.position();
                MealEffects.enderLeap(leaper);
                c.check(leaper.position().distanceTo(landed) < 1e-6, "Ender Leap: not again right away (cooldown)");
            } else {
                c.check(moved < 1e-6, (setup == 0 ? "no effect" : "no food") + ": no leap");
            }
        }
    }

    // Luminescent Aura, Magma Trail, Phase Step, Overworld Mojito, Phantom's Nightcap, Hangover Cure, Berserker's
    // Rage, Dolphin's Grace skimming
    // Intoxication (Wellness.md): every alcoholic drink counts; 3 in a day = Tipsy (2 min), 5 = Drunk (4 min);
    // non-alcoholic drinks don't count; a new day starts over
    private static void intoxication(GameTests.Checks c) {
        ServerPlayer p = c.player();
        p.setData(ModAttachments.INTOXICATION.get(), new Intoxication.Data());
        p.removeEffect(ModEffects.TIPSY);
        p.removeEffect(ModEffects.DRUNK);
        // (the Coconut Cooler has no alcohol, on purpose: Bartending.md)
        java.util.List<String> dry = new java.util.ArrayList<>();
        for (GoldenBonus bonus : GoldenBonus.ALL) {
            if (bonus.item().get() == ModItems.COCONUT_COOLER.get()) continue;
            if (Intoxication.strength(new ItemStack(bonus.item().get())) <= 0) dry.add(bonus.item().get().toString());
        }
        c.check(dry.isEmpty(), "every shot, wine and cocktail counts as a drink" + (dry.isEmpty() ? "" : " (not: " + dry + ")"));
        c.check(Intoxication.strength(new ItemStack(ModItems.COCONUT_COOLER.get())) == 0, "the Coconut Cooler has no alcohol");
        // the Bartending Table takes ingredients in any order: no two recipes may use the very same ones
        java.util.Set<java.util.List<String>> seen = new java.util.HashSet<>();
        String clash = null;
        for (com.alexh.capitalism.block.BartenderRecipe recipe : com.alexh.capitalism.block.BartenderRecipe.RECIPES) {
            java.util.List<String> key = new java.util.ArrayList<>();
            for (var ingredient : recipe.ingredients()) key.add(BuiltInRegistries.ITEM.getKey(ingredient.get()).toString());
            java.util.Collections.sort(key);
            if (!seen.add(key)) clash = BuiltInRegistries.ITEM.getKey(recipe.result().get()).toString();
        }
        c.check(clash == null, "no two Bartending Table recipes use the same ingredients" + (clash == null ? "" : " (" + clash + ")"));
        // every Oven meal counts toward the diet (DietValues), and its Cooking Table recipe makes what goes in the Oven
        String noDiet = null;
        for (com.alexh.capitalism.block.KitchenRecipes.Baking baking : com.alexh.capitalism.block.KitchenRecipes.OVEN) {
            if (DietValues.sharesFor(new ItemStack(baking.result().get())) == null) noDiet = BuiltInRegistries.ITEM.getKey(baking.result().get()).toString();
            boolean madeAtTable = com.alexh.capitalism.block.KitchenRecipes.COOKING.stream().anyMatch(a -> a.result().get() == baking.input().get());
            if (!madeAtTable) noDiet = "no Cooking Table recipe for " + BuiltInRegistries.ITEM.getKey(baking.input().get());
        }
        c.check(noDiet == null, "every Oven meal has diet values and a Cooking Table recipe" + (noDiet == null ? "" : " (" + noDiet + ")"));
        c.check(Intoxication.strength(new ItemStack(ModItems.PURIFIED_WATER.get())) == 0, "Purified Water doesn't");
        ItemStack tequila = new ItemStack(ModItems.SHOTS.get(LiquorType.TEQUILA).get());
        c.consume(p, tequila.copy());
        c.consume(p, tequila.copy());
        c.check(!p.hasEffect(ModEffects.TIPSY) && Intoxication.today(p) == 20, "2 shots: not tipsy yet");
        c.consume(p, tequila.copy());
        MobEffectInstance tipsy = p.getEffect(ModEffects.TIPSY);
        c.check(tipsy != null && tipsy.getDuration() > Intoxication.TIPSY_TICKS - 40, "3 shots: Tipsy for 2 minutes");
        c.consume(p, tequila.copy());
        c.consume(p, tequila.copy());
        MobEffectInstance drunk = p.getEffect(ModEffects.DRUNK);
        c.check(drunk != null && drunk.getDuration() > Intoxication.DRUNK_TICKS - 40 && !p.hasEffect(ModEffects.TIPSY),
            "5 shots: Drunk for 4 minutes (instead of Tipsy)");
        p.setData(ModAttachments.INTOXICATION.get(), new Intoxication.Data(-5L, 50));
        c.check(Intoxication.today(p) == 0, "a new day starts the count over");
        p.setData(ModAttachments.INTOXICATION.get(), new Intoxication.Data());
        p.removeEffect(ModEffects.DRUNK);
    }

    // The second round of Specialty cocktails (Bartending.md): each gives its effect for its time; Silver Tongue
    // takes 10% off NPC prices; Quick Study halves a skill book's reading time
    private static void specialtyDrinks2(GameTests.Checks c) {
        ServerPlayer p = c.player();
        Object[][] drinks = {
            {ModItems.FORGEFIRE_OLD_FASHIONED, ModEffects.STEADY_FORGE, 5 * 60},
            {ModItems.ANGLERS_SUNRISE, ModEffects.LUCKY_LINE, 5 * 60},
            {ModItems.BUTCHERS_BLOODY_MARY, ModEffects.STEADY_HANDS, 5 * 60},
            {ModItems.HOT_TODDY, ModEffects.WARMED_UP, 8 * 60},
            {ModItems.MIDNIGHT_OIL_MARTINI, ModEffects.QUICK_STUDY, 3 * 60},
            {ModItems.HAGGLERS_HIGHBALL, ModEffects.SILVER_TONGUE, 5 * 60},
            {ModItems.DESERT_ROSE, ModEffects.QUENCHED, 4 * 60},
            {ModItems.MOONSTALKER_SANGRIA, ModEffects.MOONSTALKER, 5 * 60}};
        long before = com.alexh.capitalism.economy.NpcPricing.npcPrice(90, p);
        for (Object[] d : drinks) {
            @SuppressWarnings("unchecked") var item = (java.util.function.Supplier<Item>) d[0];
            @SuppressWarnings("unchecked") var effect = (net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>) d[1];
            int seconds = (Integer) d[2];
            c.consume(p, new ItemStack(item.get()));
            MobEffectInstance got = p.getEffect(effect);
            c.check(got != null && got.getDuration() > (seconds - 2) * 20 && got.getDuration() <= seconds * 20,
                BuiltInRegistries.ITEM.getKey(item.get()).getPath() + " gives its effect for " + seconds + " s");
        }
        long after = com.alexh.capitalism.economy.NpcPricing.npcPrice(90, p);
        c.check(after == Math.round(90 * com.alexh.capitalism.economy.NpcPricing.markup() * (1.0 - com.alexh.capitalism.economy.NpcPricing.discount(p))) && after < before,
            "Silver Tongue: NPC prices 10% cheaper (" + before + " -> " + after + " nuggets)");
        ItemStack book = com.alexh.capitalism.librarian.SkillBookItem.write(new ItemStack(ModItems.SKILL_BOOK.get()),
            com.alexh.capitalism.librarian.Skill.FISHERMANS_PATIENCE, false);
        com.alexh.capitalism.librarian.SkillBookItem bookItem = (com.alexh.capitalism.librarian.SkillBookItem) book.getItem();
        int fast = bookItem.getUseDuration(book, p);
        p.removeEffect(ModEffects.QUICK_STUDY);
        int slow = bookItem.getUseDuration(book, p);
        c.check(slow > 1 && fast * 2 == slow, "Quick Study: a skill book reads in half the time (" + slow + " -> " + fast + " ticks)");
        for (Object[] d : drinks) {
            @SuppressWarnings("unchecked") var effect = (net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>) d[1];
            p.removeEffect(effect);
        }
    }

    // The second round of Specialty meals (Cook.md): Hearty adds a heart on top of the Wellness hearts and takes it off
    // again; Long Reach adds 1.5 blocks; Comfort Soup cures Hunger and warms you; Second Wind: sprinting costs no hunger
    private static void specialtyMeals2(GameTests.Checks c) {
        ServerPlayer p = c.player();
        float maxBefore = p.getMaxHealth();
        c.consume(p, new ItemStack(ModItems.PRIME_RIB_DINNER.get()));
        c.check(p.hasEffect(ModEffects.HEARTY) && Math.abs(p.getMaxHealth() - (maxBefore + 2)) < 0.01,
            "Prime Rib Dinner: +1 heart (" + maxBefore + " -> " + p.getMaxHealth() + ")");
        p.removeEffect(ModEffects.HEARTY);
        c.check(Math.abs(p.getMaxHealth() - maxBefore) < 0.01, "...and it comes off again when Hearty ends");
        double reach = p.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE);
        c.consume(p, new ItemStack(ModItems.BRICK_OVEN_PIZZA.get()));
        c.check(Math.abs(p.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE) - (reach + 1.5)) < 0.01, "Brick-Oven Pizza: reach 1.5 blocks further");
        p.removeEffect(ModEffects.LONG_REACH);
        p.addEffect(new MobEffectInstance(MobEffects.HUNGER, 600));
        WellbeingData wellbeing = p.getData(ModAttachments.WELLBEING.get());
        wellbeing.bodyHeat = 40f;
        c.consume(p, new ItemStack(ModItems.COMFORT_SOUP.get()));
        c.check(!p.hasEffect(MobEffects.HUNGER) && p.getData(ModAttachments.WELLBEING.get()).bodyHeat >= BodyTemperature.NORMAL
            && p.hasEffect(ModEffects.COMFORTED), "Comfort Soup: cures Hunger, warms you back to normal, Comforted");
        // Comforted holds you at a perfect 70 whatever the weather: too hot comes down fast too
        p.getData(ModAttachments.WELLBEING.get()).bodyHeat = 95f;
        for (int i = 0; i < 3; i++) BodyTemperature.tick(p, p.getData(ModAttachments.WELLBEING.get()));
        c.check(Math.abs(p.getData(ModAttachments.WELLBEING.get()).bodyHeat - BodyTemperature.NORMAL) < 0.01
                && p.getEffect(ModEffects.COMFORTED).getDuration() <= 3 * 60 * 20,
            "Comforted (3 min): body heat pulled to 70 within seconds and held there");
        p.removeEffect(ModEffects.COMFORTED);
        p.addEffect(new MobEffectInstance(ModEffects.SECOND_WIND, 200));
        p.setSprinting(true);
        float before = p.getFoodData().getSaturationLevel();
        int food = p.getFoodData().getFoodLevel();
        p.causeFoodExhaustion(40.0F);
        c.check(p.getFoodData().getSaturationLevel() == before && p.getFoodData().getFoodLevel() == food, "Second Wind: sprinting costs no hunger");
        p.setSprinting(false);
        p.removeEffect(ModEffects.SECOND_WIND);
    }

    private static void drinkSpecials(GameTests.Checks c) {
        // Luminescent Aura: a light block at your head, gone when the effect ends
        ServerPlayer glow = c.player();
        glow.addEffect(new MobEffectInstance(ModEffects.LUMINESCENT_AURA, 200));
        glow.tickCount = 2;
        DrinkEffects.onPlayerTick(new PlayerTickEvent.Post(glow));
        BlockPos head = BlockPos.containing(glow.getEyePosition());
        c.check(c.level().getBlockState(head).is(Blocks.LIGHT), "Luminescent Aura: a light at your head");
        glow.removeEffect(ModEffects.LUMINESCENT_AURA);
        glow.tickCount = 4;
        DrinkEffects.onPlayerTick(new PlayerTickEvent.Post(glow));
        c.check(c.level().getBlockState(head).isAir(), "Luminescent Aura: the light goes when the effect ends");

        // Magma Trail: flames where you walk burn a zombie and another player, not you
        ServerPlayer walker = c.player();
        walker.addEffect(new MobEffectInstance(ModEffects.MAGMA_TRAIL, 200));
        walker.setOnGround(true);
        Mob zombie = EntityTypes.ZOMBIE.create(c.level(), EntitySpawnReason.MOB_SUMMONED);
        zombie.snapTo(walker.getX(), walker.getY(), walker.getZ(), 0, 0);
        c.level().addFreshEntity(zombie);
        ServerPlayer other = c.player();
        float zombieHealth = zombie.getHealth();
        float otherHealth = other.getHealth();
        float walkerHealth = walker.getHealth();
        walker.tickCount = 4;
        DrinkEffects.onPlayerTick(new PlayerTickEvent.Post(walker));
        c.check(zombie.getHealth() < zombieHealth && zombie.isOnFire(), "Magma Trail: a zombie in your trail burns");
        c.check(other.getHealth() < otherHealth, "Magma Trail: another player in your trail is hurt");
        c.check(walker.getHealth() == walkerHealth && !walker.isOnFire(), "Magma Trail: your own trail doesn't burn you");
        zombie.discard();

        // Phase Step (Ender Tele-Tini): back to where you were 10 seconds ago, then Slow Falling
        ServerPlayer phaser = c.player();
        Vec3 start = phaser.position();
        phaser.tickCount = 20;
        DrinkEffects.onPlayerTick(new PlayerTickEvent.Post(phaser));
        Vec3 away = c.at(4.5, 2, 4.5);
        phaser.teleportTo(away.x, away.y, away.z);
        phaser.tickCount = 40;
        DrinkEffects.onPlayerTick(new PlayerTickEvent.Post(phaser));
        c.consume(phaser, new ItemStack(ModItems.ENDER_TELE_TINI.get()));
        c.check(phaser.position().distanceTo(start) < 0.01, "Ender Tele-Tini: back to where you stood before");

        // Overworld Mojito: every bad effect gone, good ones stay
        ServerPlayer sick = c.player();
        sick.addEffect(new MobEffectInstance(MobEffects.POISON, 400));
        sick.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 400));
        sick.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400));
        c.consume(sick, new ItemStack(ModItems.OVERWORLD_MOJITO.get()));
        c.check(!sick.hasEffect(MobEffects.POISON) && !sick.hasEffect(MobEffects.WEAKNESS), "Overworld Mojito: Poison and Weakness gone");
        c.check(sick.hasEffect(MobEffects.NIGHT_VISION), "Overworld Mojito: good effects stay (Night Vision)");

        // Phantom's Nightcap: rested (no phantoms coming, no Tired), and phantoms can't target you
        ServerPlayer tired = c.player();
        tired.getStats().setValue(tired, Stats.CUSTOM.get(Stats.TIME_SINCE_REST), 100000);
        c.consume(tired, new ItemStack(ModItems.PHANTOMS_NIGHTCAP.get()));
        c.check(tired.getStats().getValue(Stats.CUSTOM.get(Stats.TIME_SINCE_REST)) == 0, "Phantom's Nightcap: counts as rested");
        Mob phantom = EntityTypes.PHANTOM.create(c.level(), EntitySpawnReason.MOB_SUMMONED);
        phantom.snapTo(tired.getX(), tired.getY() + 3, tired.getZ(), 0, 0);
        c.level().addFreshEntity(phantom);
        phantom.setTarget(tired);
        c.check(phantom.getTarget() != tired, "Phantom's Nightcap: a phantom can't target you");
        phantom.discard();

        // Zombie's Hangover Cure: Hunger gone and can't come back; a Cook can eat raw meat while it lasts
        ServerPlayer hungover = c.player();
        hungover.addEffect(new MobEffectInstance(MobEffects.HUNGER, 400));
        hungover.getData(ModAttachments.JOBS.get()).add(Job.COOK);
        hungover.getFoodData().setFoodLevel(10);
        c.consume(hungover, new ItemStack(Items.BEEF));
        c.check(hungover.getFoodData().getFoodLevel() == 10, "a Cook can't eat raw beef");
        c.consume(hungover, new ItemStack(ModItems.ZOMBIES_HANGOVER_CURE.get()));
        c.check(!hungover.hasEffect(MobEffects.HUNGER), "Zombie's Hangover Cure: Hunger gone");
        hungover.addEffect(new MobEffectInstance(MobEffects.HUNGER, 400));
        c.check(!hungover.hasEffect(MobEffects.HUNGER), "Zombie's Hangover Cure: no new Hunger");
        int food = hungover.getFoodData().getFoodLevel();
        c.consume(hungover, new ItemStack(Items.BEEF));
        c.check(hungover.getFoodData().getFoodLevel() > food, "Zombie's Hangover Cure: a Cook can eat raw beef now");

        // Berserker's Rage: can't be knocked back
        for (boolean rage : new boolean[]{false, true}) {
            ServerPlayer brawler = c.player();
            if (rage) brawler.addEffect(new MobEffectInstance(ModEffects.BERSERKERS_RAGE, 200));
            c.near(brawler.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), rage ? 1.0 : 0.0, 1e-6, (rage ? "Berserker's Rage" : "no effect") + ": knockback resistance");
            brawler.setDeltaMovement(Vec3.ZERO);
            brawler.knockback(1.0, 1.0, 0.0, c.level().damageSources().generic(), 1.0F);
            c.check((brawler.getDeltaMovement().length() < 1e-6) == rage, (rage ? "Berserker's Rage: not knocked back" : "no effect: knocked back"));
        }

        // Dolphin's Grace over water: the server's "flying" counter is forgiven
        for (boolean grace : new boolean[]{false, true}) {
            ServerPlayer swimmer = c.player();
            BlockPos below = swimmer.blockPosition().below();
            c.level().setBlockAndUpdate(below, Blocks.WATER.defaultBlockState());
            if (grace) swimmer.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 200));
            try {
                Field ticks = net.minecraft.server.network.ServerGamePacketListenerImpl.class.getDeclaredField("aboveGroundTickCount");
                ticks.setAccessible(true);
                ticks.setInt(swimmer.connection, 60);
                swimmer.tickCount = 1;
                DrinkEffects.onPlayerTick(new PlayerTickEvent.Post(swimmer));
                c.check((ticks.getInt(swimmer.connection) == 0) == grace, (grace ? "Dolphin's Grace: skimming water isn't flying" : "no effect: the fly counter stays"));
            } catch (ReflectiveOperationException e) {
                c.fail("can't read the fly counter: " + e);
            }
            c.level().setBlockAndUpdate(below, Blocks.AIR.defaultBlockState());
        }
    }

    // Life Siphon, Spatial Dislocation, Fortune Boost
    private static void drinkCombat(GameTests.Checks c) {
        // Life Siphon: melee hits on hostile mobs heal you for a quarter of the damage; not on animals
        for (int setup = 0; setup < 3; setup++) {
            ServerPlayer vampire = c.player();
            if (setup > 0) vampire.addEffect(new MobEffectInstance(ModEffects.LIFE_SIPHON, 400));
            vampire.setHealth(10);
            LivingEntity target = (setup == 2 ? EntityTypes.PIG : EntityTypes.ZOMBIE).create(c.level(), EntitySpawnReason.MOB_SUMMONED);
            target.snapTo(vampire.getX() + 1, vampire.getY(), vampire.getZ(), 0, 0);
            c.level().addFreshEntity(target);
            float before = target.getHealth();
            target.hurtServer(c.level(), c.level().damageSources().playerAttack(vampire), 8.0F);
            float dealt = before - target.getHealth();
            double healed = vampire.getHealth() - 10;
            if (setup == 1) c.near(healed, dealt * 0.25, 1e-3, "Life Siphon: healed a quarter of " + dealt + " damage to a zombie");
            else c.near(healed, 0, 1e-6, setup == 0 ? "no effect: no healing" : "Life Siphon: no healing from hitting a pig");
            target.discard();
        }

        // Spatial Dislocation: a killing blow is cancelled and you're thrown away; a heavy hit throws you too; small
        // hits don't; not twice in 2 seconds
        BlockPos floor = BlockPos.containing(c.at(2, 0, 2));
        for (int dx = -10; dx <= 10; dx++) {
            for (int dz = -10; dz <= 10; dz++) c.level().setBlockAndUpdate(floor.offset(dx, 0, dz), Blocks.STONE.defaultBlockState());
        }
        Mob attacker = EntityTypes.ZOMBIE.create(c.level(), EntitySpawnReason.MOB_SUMMONED);
        for (boolean fizz : new boolean[]{false, true}) {
            ServerPlayer player = c.player();
            if (fizz) player.addEffect(new MobEffectInstance(ModEffects.SPATIAL_DISLOCATION, 400));
            player.setHealth(4);
            Vec3 before = player.position();
            player.hurtServer(c.level(), c.level().damageSources().mobAttack(attacker), 10.0F);
            if (fizz) {
                c.check(player.isAlive() && player.getHealth() == 4, "Ender Twilight Fizz: a killing blow is cancelled (health " + player.getHealth() + ")");
                c.check(player.position().distanceTo(before) > 0.5, "Ender Twilight Fizz: you're thrown somewhere else");
            } else {
                c.check(player.isDeadOrDying(), "no effect: a 10-damage hit at 4 health kills");
            }
        }
        ServerPlayer heavy = c.player();
        heavy.addEffect(new MobEffectInstance(ModEffects.SPATIAL_DISLOCATION, 400));
        Vec3 spot = heavy.position();
        heavy.hurtServer(c.level(), c.level().damageSources().mobAttack(attacker), 7.0F);
        c.check(heavy.position().distanceTo(spot) > 0.5 && heavy.getHealth() < 20, "Ender Twilight Fizz: a heavy hit hurts and throws you");
        Vec3 landed = heavy.position();
        heavy.setInvulnerableTime(0);
        heavy.hurtServer(c.level(), c.level().damageSources().mobAttack(attacker), 7.0F);
        c.check(heavy.position().distanceTo(landed) < 1e-6, "Ender Twilight Fizz: not again within 2 seconds");
        ServerPlayer light = c.player();
        light.addEffect(new MobEffectInstance(ModEffects.SPATIAL_DISLOCATION, 400));
        Vec3 stood = light.position();
        light.hurtServer(c.level(), c.level().damageSources().mobAttack(attacker), 2.0F);
        c.check(light.position().distanceTo(stood) < 1e-6, "Ender Twilight Fizz: a small hit doesn't throw you");

        // Fortune Boost (Miner's Moonshine): about 1 in 3 ore drops get one more; stone doesn't
        BlockPos ore = BlockPos.containing(c.at(1, 1, 1));
        for (boolean boost : new boolean[]{false, true}) {
            ServerPlayer miner = c.player();
            miner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
            if (boost) miner.addEffect(new MobEffectInstance(ModEffects.FORTUNE_BOOST, 20000));
            int breaks = 300;
            int raw = 0;
            for (int i = 0; i < breaks; i++) {
                c.level().setBlockAndUpdate(ore, Blocks.IRON_ORE.defaultBlockState());
                miner.gameMode.destroyBlock(ore);
                raw += collect(c, ore, Items.RAW_IRON);
            }
            c.near(raw / (double) breaks, boost ? 4.0 / 3 : 1.0, boost ? 0.1 : 1e-6, (boost ? "Miner's Moonshine" : "no effect") + ": raw iron per iron ore");
            int cobble = 0;
            for (int i = 0; i < 30; i++) {
                c.level().setBlockAndUpdate(ore, Blocks.STONE.defaultBlockState());
                miner.gameMode.destroyBlock(ore);
                cobble += collect(c, ore, Items.COBBLESTONE);
            }
            c.check(cobble == 30, (boost ? "Miner's Moonshine" : "no effect") + ": stone still gives one cobblestone (" + cobble + " from 30)");
        }
    }

    // Picks up (removes) the dropped items of this kind around a spot; how many there were
    private static int collect(GameTests.Checks c, BlockPos pos, Item item) {
        int count = 0;
        for (ItemEntity drop : c.level().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2))) {
            if (drop.getItem().is(item)) count += drop.getItem().getCount();
            drop.discard();
        }
        return count;
    }

    // NPC shops never sell anything with effects (CLAUDE.md)
    // Specialty sushi from rare catches (Cook.md > Specialty sushi): each made from its fish, 2 a fish, gives its
    // effect for its time, and they all stack; what the effects do; none of them is a craving
    private static void specialtySushi(GameTests.Checks c) {
        Object[][] rolls = {
            {ModItems.GOLDEN_KOI_ROLL, ModEffects.ANGLERS_LUCK, 10 * 60},
            {ModItems.CATFISH_ROLL, ModEffects.FEEDING_TIME, 10 * 60},
            {ModItems.BLOBFISH_ROLL, ModEffects.DEEP_DIVER, 8 * 60},
            {ModItems.SWORDFISH_ROLL, ModEffects.SWORDFISH_STRIKE, 5 * 60},
            {ModItems.SUNFISH_ROLL, ModEffects.SUNBATHE, 90},
            {ModItems.FUGU_ROLL, MobEffects.RESISTANCE, 5 * 60},
            {ModItems.EEL_ROLL, MobEffects.CONDUIT_POWER, 4 * 60},
            {ModItems.MAKO_ROLL, ModEffects.PREDATOR, 5 * 60},
            {ModItems.ANGLER_ROLL, ModEffects.LANTERN, 6 * 60},
            {ModItems.GROUPER_ROLL, ModEffects.REEF_BUDDY, 5 * 60},
            {ModItems.SEAHORSE_ROLL, ModEffects.TWIN_CATCH, 10 * 60},
            {ModItems.JACKPOT_JACK_ROLL, ModEffects.JACKPOT, 10 * 60}};
        ServerPlayer p = c.player();
        for (Object[] r : rolls) {
            @SuppressWarnings("unchecked") var item = (java.util.function.Supplier<Item>) r[0];
            @SuppressWarnings("unchecked") var effect = (net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>) r[1];
            int seconds = (Integer) r[2];
            String name = BuiltInRegistries.ITEM.getKey(item.get()).getPath();
            var recipe = com.alexh.capitalism.block.KitchenRecipes.SUSHI.stream().filter(a -> a.result().get() == item.get()).findFirst().orElse(null);
            c.check(recipe != null && recipe.count() == 2 && com.alexh.capitalism.block.KitchenRecipes.needsRareCatch(recipe),
                name + ": made at the Sushi Table from a rare catch, 2 at a time");
            c.consume(p, new ItemStack(item.get()));
            MobEffectInstance got = p.getEffect(effect);
            c.check(got != null && got.getDuration() > (seconds - 2) * 20 && got.getDuration() <= seconds * 20, name + " gives its effect for " + seconds + " s");
        }
        int active = 0;
        for (Object[] r : rolls) {
            @SuppressWarnings("unchecked") var effect = (net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>) r[1];
            if (p.hasEffect(effect)) active++;
        }
        c.check(active == rolls.length, "all " + rolls.length + " rolls' effects stack (" + active + " active)");
        MobEffectInstance resistance = p.getEffect(MobEffects.RESISTANCE);
        c.check(resistance != null && resistance.getAmplifier() == 1 && p.hasEffect(MobEffects.WATER_BREATHING), "Fugu Roll: Resistance II and Water Breathing");
        c.check(p.hasEffect(MobEffects.NIGHT_VISION), "Angler Roll: Night Vision too");
        c.check(p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.OXYGEN_BONUS) >= 2.0
            && p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.SUBMERGED_MINING_SPEED) >= 0.99, "Blobfish Roll: 3x air, full digging speed underwater");
        c.check(com.alexh.capitalism.craving.Cravings.foods().stream().noneMatch(cr -> ModItems.SPECIALTY_SUSHI.stream()
            .anyMatch(roll -> roll != ModItems.OCEAN_SOVEREIGN_ROLL && cr.item().equals(BuiltInRegistries.ITEM.getKey(roll.get())))), "no rare-catch roll is ever a craving");

        // Angler's Luck: on Luck of the Sea III the cap goes from x3 to x3.5
        c.near(com.alexh.capitalism.fishing.RareCatch.multiplier(3, 6), 3.0, 1e-9, "without it, Luck of the Sea III tops out at x3");
        c.near(com.alexh.capitalism.fishing.RareCatch.multiplier(3, 6, com.alexh.capitalism.fishing.RareCatch.MAX_MULTIPLIER_ANGLERS_LUCK), 3.5, 1e-9, "with it, x3.5");

        // Twin Catch: ordinary fish come up doubled, rare catches don't; Jackpot is tested by its odds only
        ServerPlayer fisher = c.player();
        fisher.addEffect(new MobEffectInstance(ModEffects.TWIN_CATCH, 400));
        var loot = new it.unimi.dsi.fastutil.objects.ObjectArrayList<ItemStack>();
        loot.add(new ItemStack(net.minecraft.world.item.Items.COD));
        com.alexh.capitalism.fishing.RareCatchModifier.haul(loot, fisher);
        c.check(loot.get(0).getCount() == 2, "Twin Catch: a cod comes up as 2 (" + loot.get(0).getCount() + ")");

        // Swordfish Strike: +30% in water; Predator: +50% to anything in the water
        BlockPos pool = BlockPos.containing(c.at(5, 1, 5));
        c.level().setBlockAndUpdate(pool, Blocks.WATER.defaultBlockState());
        for (int which = 0; which < 2; which++) {
            ServerPlayer hunter = c.player();
            hunter.addEffect(new MobEffectInstance(which == 0 ? ModEffects.SWORDFISH_STRIKE : ModEffects.PREDATOR, 400));
            hunter.snapTo(pool.getX() + 0.5, pool.getY(), pool.getZ() + 0.5, 0, 0);
            hunter.doTick();
            LivingEntity target = EntityTypes.DROWNED.create(c.level(), EntitySpawnReason.MOB_SUMMONED);
            target.snapTo(hunter.getX() + 1, hunter.getY(), hunter.getZ(), 0, 0);
            c.level().addFreshEntity(target);
            float before = target.getHealth();
            target.hurtServer(c.level(), c.level().damageSources().playerAttack(hunter), 4.0F);
            c.near(before - target.getHealth(), which == 0 ? 5.2 : 6.0, 0.3, which == 0 ? "Swordfish Strike: 4 damage in water becomes 5.2" : "Predator: 4 damage to a Drowned becomes 6");
            target.discard();
        }
        c.level().setBlockAndUpdate(pool, Blocks.AIR.defaultBlockState());
    }

    private static void npcRule(GameTests.Checks c) {
        int offers = 0;
        for (Job job : Job.values()) {
            for (NpcShops.Offer offer : NpcShops.all(job)) {
                offers++;
                ItemStack stack = new ItemStack(offer.item().get());
                c.check(listedEffects(stack).isEmpty(), job.title + " NPC sells " + name(stack) + ": no effects");
            }
        }
        c.check(offers > 0, "NPC shops have stock (" + offers + " offers)");
    }

    private static float exhaustion(ServerPlayer player) {
        try {
            Field field = net.minecraft.world.food.FoodData.class.getDeclaredField("exhaustionLevel");
            field.setAccessible(true);
            return field.getFloat(player.getFoodData());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
