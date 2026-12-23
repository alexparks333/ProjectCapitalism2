package com.alexh.capitalism.player;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModEffects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

// What the specialty sushi's effects do (core/ModEffects, Cook.md > Specialty sushi). The rest is elsewhere: Angler's
// Luck, Twin Catch and Jackpot in fishing/RareCatchModifier, Feeding Time in mixin/FishingRodItemMixin, Deep Diver and
// Predator's swimming are attribute modifiers, Sunbathe heals in its own effect tick.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class SushiEffects {

    // Swordfish Strike: your melee hits while you're in water
    public static final float SWORDFISH_BONUS = 1.30F;
    // Predator: anything you hit that lives in or is in the water (the Megalodon most of all: it always counts)
    public static final float PREDATOR_BONUS = 1.50F;
    // Lantern: how far round you water mobs glow
    public static final double LANTERN_RANGE = 24.0;
    // Reef Buddy: how close a swimming friend has to be
    public static final double REEF_BUDDY_RANGE = 8.0;

    private SushiEffects() {
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker)) return;
        boolean melee = event.getSource().getDirectEntity() == attacker;
        if (melee && attacker.hasEffect(ModEffects.SWORDFISH_STRIKE) && attacker.isInWater()) {
            event.setAmount(event.getAmount() * SWORDFISH_BONUS);
        }
        if (attacker.hasEffect(ModEffects.PREDATOR) && seaCreature(event.getEntity())) {
            event.setAmount(event.getAmount() * PREDATOR_BONUS);
        }
    }

    // the Megalodon, Guardians (Elder ones too), Drowned, fish and squid, or anything that's in the water when hit
    public static boolean seaCreature(LivingEntity target) {
        return target instanceof com.alexh.capitalism.friendsville.Megalodon || target instanceof Guardian
            || target instanceof Drowned || target instanceof WaterAnimal || target.isInWater();
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0) return;
        ServerLevel level = player.level();
        // Lantern: mobs in the water near you glow (seen through walls) for a little longer than the next check
        if (player.hasEffect(ModEffects.LANTERN)) {
            for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(LANTERN_RANGE), m -> m.isAlive() && m.isInWater())) {
                mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 50, 0, false, false));
            }
        }
        // Reef Buddy: you and every player swimming near you
        if (player.hasEffect(ModEffects.REEF_BUDDY)) {
            for (ServerPlayer buddy : level.getEntitiesOfClass(ServerPlayer.class, player.getBoundingBox().inflate(REEF_BUDDY_RANGE), ServerPlayer::isInWater)) {
                buddy.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 60, 0, false, true));
                buddy.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 60, 0, false, true));
            }
        }
    }
}
