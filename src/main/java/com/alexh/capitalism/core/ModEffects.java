package com.alexh.capitalism.core;

import com.alexh.capitalism.Capitalism;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.resources.Identifier;
import com.alexh.capitalism.librarian.Skill;
import java.util.EnumMap;
import java.util.Map;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

// Our own potion effects (shown with the vanilla ones, icon in textures/mob_effect/).
public final class ModEffects {

    public static final DeferredRegister<MobEffect> MOB_EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, Capitalism.MODID);

    // Lava Swimmer (Fiery Mushroom Bowl): move 3x faster through lava. The movement itself is in player/MealEffects.
    public static final DeferredHolder<MobEffect, MobEffect> LAVA_SWIMMER = MOB_EFFECTS.register("lava_swimmer",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xFF7A1E) {
        });

    // Ender Leap (Nether Dragon Pot Pie): sneak + hold jump to blink a few blocks forward, for a little hunger.
    // See player/MealEffects (server) and client/ClientMealEffects (the keys).
    public static final DeferredHolder<MobEffect, MobEffect> ENDER_LEAP = MOB_EFFECTS.register("ender_leap",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x8E3BD6) {
        });

    // Green Thumb Aura (Hearty Harvest Loaf): crops and saplings around you grow like they're being bone-mealed.
    // See player/MealEffects.
    public static final DeferredHolder<MobEffect, MobEffect> GREEN_THUMB = MOB_EFFECTS.register("green_thumb",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x59C93C) {
        });

    // Scholar's Focus (Scholar's Brain Stew): mobs you kill drop double experience. See player/MealEffects.
    public static final DeferredHolder<MobEffect, MobEffect> SCHOLARS_FOCUS = MOB_EFFECTS.register("scholars_focus",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x7FD34E) {
        });

    // Bleeding (a Flint-socketed axe, weaponsmith/SocketEffects): 1 damage a second while it lasts.
    public static final DeferredHolder<MobEffect, MobEffect> BLEEDING = MOB_EFFECTS.register("bleeding",
        () -> new MobEffect(MobEffectCategory.HARMFUL, 0x8A0E0E) {
            @Override
            public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
                return duration % 20 == 0;
            }

            @Override
            public boolean applyEffectTick(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.LivingEntity mob, int amplification) {
                mob.hurtServer(level, level.damageSources().generic(), 1.0F);
                return true;
            }
        });

    // Warmed Up (Campfire Chili): the cold can't reach you. Cooled Off (Frosty Melon Sorbet): you can't get hot.
    // See player/BodyTemperature.
    public static final DeferredHolder<MobEffect, MobEffect> WARMED_UP = MOB_EFFECTS.register("warmed_up",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xE85C1C) {
        });
    public static final DeferredHolder<MobEffect, MobEffect> COOLED_OFF = MOB_EFFECTS.register("cooled_off",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x96D6FF) {
        });

    // ── Intoxication (player/Intoxication, client/IntoxicationClient): 3 drinks in a day = Tipsy, 5 = Drunk, 7 = Hammered ──
    // Neutral, so an Overworld Mojito (clears bad effects) doesn't sober you up; milk does.
    public static final DeferredHolder<MobEffect, MobEffect> TIPSY = MOB_EFFECTS.register("tipsy",
        () -> new MobEffect(MobEffectCategory.NEUTRAL, 0xE8B04A) {
        });
    public static final DeferredHolder<MobEffect, MobEffect> DRUNK = MOB_EFFECTS.register("drunk",
        () -> new MobEffect(MobEffectCategory.NEUTRAL, 0xB0402C) {
        });
    // 7 drinks in a day: Hammered (the world spins, the view swims in and out)
    public static final DeferredHolder<MobEffect, MobEffect> HAMMERED = MOB_EFFECTS.register("hammered",
        () -> new MobEffect(MobEffectCategory.NEUTRAL, 0x7A1A40) {
        });

    // ── The second round of Specialty cocktails (Bartending.md > Cocktail effects; icons: tools/make_effect_icons.ps1).
    // Each one helps a job, so they buy drinks from the Bartender. ──
    // Steady Forge (Forgefire Old Fashioned): dents in the smith tables' repair game stay hot 50% longer (client/DentGame).
    public static final DeferredHolder<MobEffect, MobEffect> STEADY_FORGE = MOB_EFFECTS.register("steady_forge",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xFF8A2A) {
        });
    // Lucky Line (Angler's Sunrise): rare catches come more often, like 3 more points of Luck (fishing/RareCatchModifier).
    public static final DeferredHolder<MobEffect, MobEffect> LUCKY_LINE = MOB_EFFECTS.register("lucky_line",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x3CB4E6) {
        });
    // Steady Hands (Butcher's Bloody Mary): the butchery game's scanner lasts 50% longer and trimming may take a bit
    // more meat before it's botched (client/ButcheryGame).
    public static final DeferredHolder<MobEffect, MobEffect> STEADY_HANDS = MOB_EFFECTS.register("steady_hands",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xC83C3C) {
        });
    // Quick Study (Midnight Oil Martini): skill books read in half the time; Temporary lessons last 25% longer
    // (librarian/SkillBookItem).
    public static final DeferredHolder<MobEffect, MobEffect> QUICK_STUDY = MOB_EFFECTS.register("quick_study",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x6A4AC8) {
        });
    // Silver Tongue (Haggler's Highball): 10% off at NPC shops (economy/NpcPricing).
    public static final DeferredHolder<MobEffect, MobEffect> SILVER_TONGUE = MOB_EFFECTS.register("silver_tongue",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xD8D8E8) {
        });
    // Quenched (Desert Rose): thirst drains half as fast (core/ModServerEvents).
    public static final DeferredHolder<MobEffect, MobEffect> QUENCHED = MOB_EFFECTS.register("quenched",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x46A0E8) {
        });
    // Moonstalker (Moonstalker Sangria): +15% damage to hostile mobs at night, and to Blood Moon bosses any time
    // (player/DrinkEffects).
    public static final DeferredHolder<MobEffect, MobEffect> MOONSTALKER = MOB_EFFECTS.register("moonstalker",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x8A1E3C) {
        });

    // ── The tiki drinks' own effects (Friendsville's Coconut Shack ingredients; Bartending.md > The tiki drinks;
    // the behaviour is in player/TikiEffects unless said otherwise) ──
    // Gale Force (Hurricane): your melee hits knock mobs much further.
    public static final DeferredHolder<MobEffect, MobEffect> GALE_FORCE = MOB_EFFECTS.register("gale_force",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x9ADCE8) {
        }.addAttributeModifier(Attributes.ATTACK_KNOCKBACK, Identifier.fromNamespaceAndPath(Capitalism.MODID, "gale_force"),
            1.5, AttributeModifier.Operation.ADD_VALUE));
    // Frenzy (Shark Bite): +25% damage while you're in water.
    public static final DeferredHolder<MobEffect, MobEffect> FRENZY = MOB_EFFECTS.register("frenzy",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x3A6A9A) {
        });
    // Test Pilot (Test Pilot): no fall damage.
    public static final DeferredHolder<MobEffect, MobEffect> TEST_PILOT = MOB_EFFECTS.register("test_pilot",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xD8E0E8) {
        });
    // Clear Head (Suffering Bastard): sobers you up when drunk, and drinks don't count toward getting tipsy while it
    // lasts (player/Intoxication).
    public static final DeferredHolder<MobEffect, MobEffect> CLEAR_HEAD = MOB_EFFECTS.register("clear_head",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xE8D8A0) {
        });
    // Smuggler's Wind (Rum Runner): your boat goes about 30% faster on water (client/TikiClient: boats are moved by
    // the rider's own game).
    public static final DeferredHolder<MobEffect, MobEffect> SMUGGLERS_WIND = MOB_EFFECTS.register("smugglers_wind",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x6A8AB0) {
        });
    // Island Time (Coco Loco): you get hungry half as fast (mixin/PlayerMixin).
    public static final DeferredHolder<MobEffect, MobEffect> ISLAND_TIME = MOB_EFFECTS.register("island_time",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xC89A5A) {
        });
    // Beachcomber (Beachcomber's Gold): digging sand or gravel now and then turns up a little beach find.
    public static final DeferredHolder<MobEffect, MobEffect> BEACHCOMBER = MOB_EFFECTS.register("beachcomber",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xE8C878) {
        });

    // ── The second round of Specialty meals (Cook.md > Meal effects; the behaviour is in player/MealEffects unless
    // said otherwise; icons: tools/make_effect_icons.ps1) ──
    // Tempered (Ironworker's Stew): swords, tools and armor wear down half as fast (weaponsmith/Wear, Sharpness).
    public static final DeferredHolder<MobEffect, MobEffect> TEMPERED = MOB_EFFECTS.register("tempered",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x8A9AAA) {
        });
    // Timber (Lumberjack Flapjacks): axes chop wood 25% faster.
    public static final DeferredHolder<MobEffect, MobEffect> TIMBER = MOB_EFFECTS.register("timber",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x8A6236) {
        });
    // Long Reach (Builder's Brick-Oven Pizza): reach 1.5 blocks further when mining and building.
    public static final DeferredHolder<MobEffect, MobEffect> LONG_REACH = MOB_EFFECTS.register("long_reach",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xE8A040) {
        }.addAttributeModifier(Attributes.BLOCK_INTERACTION_RANGE, Identifier.fromNamespaceAndPath(Capitalism.MODID, "long_reach"),
            1.5, AttributeModifier.Operation.ADD_VALUE));
    // Hearty (Prime Rib Dinner): +1 heart (its own modifier, so it stacks with the Wellness hearts).
    public static final DeferredHolder<MobEffect, MobEffect> HEARTY = MOB_EFFECTS.register("hearty",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xD83A3A) {
        }.addAttributeModifier(Attributes.MAX_HEALTH, Identifier.fromNamespaceAndPath(Capitalism.MODID, "hearty"),
            2.0, AttributeModifier.Operation.ADD_VALUE));
    // Quick Bite (Angler's Fish Pie): fish bite faster, like Lure I (mixin/FishingRodItemMixin).
    public static final DeferredHolder<MobEffect, MobEffect> QUICK_BITE = MOB_EFFECTS.register("quick_bite",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x4AA0C8) {
        });
    // Comforted (Comfort Soup), 3 minutes: body heat pulled fast to a perfect 70 and held there (player/BodyTemperature),
    // and the Wellbeing meter fills twice as fast while you're thriving (player/WellnessEvents).
    public static final DeferredHolder<MobEffect, MobEffect> COMFORTED = MOB_EFFECTS.register("comforted",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xF0C878) {
        });
    // Second Wind (Trail Mix Bar): sprinting costs no hunger (mixin/PlayerMixin).
    public static final DeferredHolder<MobEffect, MobEffect> SECOND_WIND = MOB_EFFECTS.register("second_wind",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x78C8E8) {
        });
    // Night Watch (Night Watch Hotpot): hostile mobs only notice you from half as far away.
    public static final DeferredHolder<MobEffect, MobEffect> NIGHT_WATCH = MOB_EFFECTS.register("night_watch",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x2A3A6A) {
        });

    // ── Bartender cocktails (see player/DrinkEffects and client/TreasureSightClient) ──
    // Luminescent Aura (Glowberry Gold Rush): a bright light follows you around.
    public static final DeferredHolder<MobEffect, MobEffect> LUMINESCENT_AURA = MOB_EFFECTS.register("luminescent_aura",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xFFE070) {
        });
    // Magma Trail (Nether Fireball Shot): you leave harmless flames behind that set hostile mobs on fire.
    public static final DeferredHolder<MobEffect, MobEffect> MAGMA_TRAIL = MOB_EFFECTS.register("magma_trail",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xE8501C) {
        });
    // Treasure Sight (Pirate's High Seas Grog): unopened buried-treasure and shipwreck chests glow through walls.
    public static final DeferredHolder<MobEffect, MobEffect> TREASURE_SIGHT = MOB_EFFECTS.register("treasure_sight",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x3CC8C8) {
        });
    // Fortune Boost (Miner's Moonshine): ores sometimes drop an extra item, on top of Fortune.
    public static final DeferredHolder<MobEffect, MobEffect> FORTUNE_BOOST = MOB_EFFECTS.register("fortune_boost",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x4AE8D0) {
        });
    // Life Siphon (Vampiric Mulled Wine): melee hits on hostile mobs heal you.
    public static final DeferredHolder<MobEffect, MobEffect> LIFE_SIPHON = MOB_EFFECTS.register("life_siphon",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x9C1028) {
        });
    // Phantom Camouflage (Phantom's Nightcap): phantoms can't target you.
    public static final DeferredHolder<MobEffect, MobEffect> PHANTOM_CAMOUFLAGE = MOB_EFFECTS.register("phantom_camouflage",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x6E7CB4) {
        });
    // Iron Stomach (Zombie's Hangover Cure): no Hunger (food poisoning), and Cooks can eat raw food.
    public static final DeferredHolder<MobEffect, MobEffect> IRON_STOMACH = MOB_EFFECTS.register("iron_stomach",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x8A9098) {
        });

    // Spatial Dislocation (Ender Twilight Fizz): a heavy or fatal hit teleports you a short way away (a fatal one is
    // cancelled). See player/DrinkEffects.
    public static final DeferredHolder<MobEffect, MobEffect> SPATIAL_DISLOCATION = MOB_EFFECTS.register("spatial_dislocation",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xA45CE0) {
        });
    // Berserker's Rage (Drunken Brawler's Stout): you can't be knocked back. Comes with Strength II and Nausea (the
    // drink gives those).
    public static final DeferredHolder<MobEffect, MobEffect> BERSERKERS_RAGE = MOB_EFFECTS.register("berserkers_rage",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xB0281C) {
        }.addAttributeModifier(Attributes.KNOCKBACK_RESISTANCE, Identifier.fromNamespaceAndPath(Capitalism.MODID, "berserkers_rage"),
            1.0, AttributeModifier.Operation.ADD_VALUE));

    // ── Pet buffs (pets/PetTraits, the Camel) ──
    // Refill Thirst Bar: instant, fills the thirst bar to the top (not past it).
    public static final DeferredHolder<MobEffect, MobEffect> REFILL_THIRST = MOB_EFFECTS.register("refill_thirst",
        () -> new net.minecraft.world.effect.InstantaneousMobEffect(MobEffectCategory.BENEFICIAL, 0x3C8CE6) {
            @Override
            public boolean applyEffectTick(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.LivingEntity mob, int amplification) {
                if (mob instanceof net.minecraft.world.entity.player.Player player) {
                    com.alexh.capitalism.player.ThirstData thirst = player.getData(ModAttachments.THIRST.get());
                    thirst.restore(Math.max(0f, thirst.thirstCap - thirst.getThirstF()));
                }
                return true;
            }
        });
    // No Water Draining: the thirst bar doesn't go down (core/ModServerEvents).
    public static final DeferredHolder<MobEffect, MobEffect> NO_WATER_DRAINING = MOB_EFFECTS.register("no_water_draining",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xE8B83C) {
        });

    // ── Specialty sushi, made from rare catches (Cook.md > Specialty sushi; the behaviour is in player/SushiEffects
    // unless said otherwise; icons: tools/make_effect_icons.ps1). Each roll has its own effect, so they all stack with
    // each other and with the drinks and meals that do something alike. ──
    // Angler's Luck (Golden Koi Roll): rare catches come more often, like 3 more points of Luck, and the most Luck can
    // add goes from x3 to x3.5 (fishing/RareCatch.multiplier), so it still helps on a Luck of the Sea III rod.
    public static final DeferredHolder<MobEffect, MobEffect> ANGLERS_LUCK = MOB_EFFECTS.register("anglers_luck",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xF0C030) {
        });
    // Feeding Time (Catfish Roll): fish bite 5 seconds sooner (mixin/FishingRodItemMixin; under the 25 s cap).
    public static final DeferredHolder<MobEffect, MobEffect> FEEDING_TIME = MOB_EFFECTS.register("feeding_time",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x8A7050) {
        });
    // Deep Diver (Blobfish Roll): air lasts 3x as long underwater, and you dig at full speed there.
    public static final DeferredHolder<MobEffect, MobEffect> DEEP_DIVER = MOB_EFFECTS.register("deep_diver",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xE8A0B8) {
        }.addAttributeModifier(Attributes.OXYGEN_BONUS, Identifier.fromNamespaceAndPath(Capitalism.MODID, "deep_diver"),
            2.0, AttributeModifier.Operation.ADD_VALUE)
        .addAttributeModifier(Attributes.SUBMERGED_MINING_SPEED, Identifier.fromNamespaceAndPath(Capitalism.MODID, "deep_diver_mining"),
            0.8, AttributeModifier.Operation.ADD_VALUE));
    // Swordfish Strike (Swordfish Roll): +30% melee damage while you're in water.
    public static final DeferredHolder<MobEffect, MobEffect> SWORDFISH_STRIKE = MOB_EFFECTS.register("swordfish_strike",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x8AA0C8) {
        });
    // Sunbathe (Sunfish Roll): Regeneration II, but only while you're in water.
    public static final DeferredHolder<MobEffect, MobEffect> SUNBATHE = MOB_EFFECTS.register("sunbathe",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xF0D040) {
            @Override
            public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
                return duration % 25 == 0;   // Regeneration II's pace: half a heart every 1.25 s
            }

            @Override
            public boolean applyEffectTick(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.LivingEntity mob, int amplification) {
                if (mob.isInWater() && mob.getHealth() < mob.getMaxHealth()) mob.heal(1.0F);
                return true;
            }
        });
    // Predator (Mako Roll): swim much faster (like Depth Strider II), and +50% damage to sea creatures: the Megalodon,
    // Guardians, Drowned, and anything else that's in the water when you hit it.
    public static final DeferredHolder<MobEffect, MobEffect> PREDATOR = MOB_EFFECTS.register("predator",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x5A6E8C) {
        }.addAttributeModifier(Attributes.WATER_MOVEMENT_EFFICIENCY, Identifier.fromNamespaceAndPath(Capitalism.MODID, "predator"),
            0.66, AttributeModifier.Operation.ADD_VALUE));
    // Lantern (Angler Roll): with its Night Vision, every mob in the water near you glows, seen through walls.
    public static final DeferredHolder<MobEffect, MobEffect> LANTERN = MOB_EFFECTS.register("lantern",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x80F0DC) {
        });
    // Reef Buddy (Grouper Roll): you and every player swimming near you get Dolphin's Grace and Water Breathing.
    public static final DeferredHolder<MobEffect, MobEffect> REEF_BUDDY = MOB_EFFECTS.register("reef_buddy",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xC8784A) {
        });
    // Twin Catch (Seahorse Roll): ordinary fish you reel in come up doubled (fishing/RareCatchModifier.haul).
    public static final DeferredHolder<MobEffect, MobEffect> TWIN_CATCH = MOB_EFFECTS.register("twin_catch",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xF08C50) {
        });
    // Jackpot (Jackpot Jack Roll): 1 cast in 8 also brings up 1-3 gold nuggets (fishing/RareCatchModifier.haul).
    public static final DeferredHolder<MobEffect, MobEffect> JACKPOT = MOB_EFFECTS.register("jackpot",
        () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xFAC828) {
        });

    // ── Skill book lessons (librarian/Skill, not the traits): one effect each, "book_running_club" ... An attribute
    // lesson carries its modifier; the rest are done in librarian/SkillEffects. A Delicate Book gives level II (twice as
    // much). Hidden from the vanilla effect icons (client/ClientModEvents): they show in Wellness > Buffs & Debuffs. ──
    public static final Map<Skill, DeferredHolder<MobEffect, MobEffect>> BOOK_LESSONS = new EnumMap<>(Skill.class);

    static {
        for (Skill skill : Skill.values()) {
            if (skill.trait || skill.instant) continue;
            BOOK_LESSONS.put(skill, MOB_EFFECTS.register("book_" + skill.id(), () -> {
                MobEffect effect = new MobEffect(MobEffectCategory.BENEFICIAL, skill.color) {
                };
                return skill.attribute == null ? effect : effect.addAttributeModifier(skill.attribute, skill.modifierId(), skill.amount, skill.operation);
            }));
        }
    }

    private ModEffects() {
    }
}
