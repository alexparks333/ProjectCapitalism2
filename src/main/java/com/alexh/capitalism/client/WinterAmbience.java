package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.cases.GrandpaPhoenix;
import com.alexh.capitalism.npc.JobNpc;
import com.alexh.capitalism.town.BloodMerchant;
import com.alexh.capitalism.town.BountyClerk;
import com.alexh.capitalism.town.Fisherman;
import com.alexh.capitalism.town.OlMayor;
import com.alexh.capitalism.town.TravelingMerchant;
import com.alexh.capitalism.town.Whisperer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

// Winter (Calendar.md, client/WinterWeather): little touches drawn on each player's own game, nothing on the server
// (frosty breath, wind, and floating sparkles rising off the snow: glints()).
//  - Frosty breath: every 2 to 3 seconds people out in the open (players, villagers, the town's NPCs) within 16 blocks
//    breathe out a small white puff. Not your own in first person (it'd be in your face), none with particles on Minimal.
//  - Wind: while you're outdoors, a quiet gust of wind every 20 to 50 seconds, a little louder while it's snowing
//    (vanilla's desert wind sounds, pitched down; Ambient volume slider).
@EventBusSubscriber(modid = Capitalism.MODID, value = Dist.CLIENT)
public final class WinterAmbience {

    private static final double BREATH_RANGE = 16.0;
    private static final RandomSource RANDOM = RandomSource.create();
    private static int windIn = 400;

    private WinterAmbience() {
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.isPaused() || !WinterWeather.winter()) return;
        breath(mc, level);
        wind(mc, level);
        glints(mc, level);
    }

    // Floating sparkles: now and then a soft glowing mote rises slowly off the snow somewhere within 14 blocks of you
    // (on the open ground or a treetop), more of them at night. About one a second by day, three at night.
    private static void glints(Minecraft mc, ClientLevel level) {
        if (mc.options.particles().get() == ParticleStatus.MINIMAL || mc.player.isUnderWater()) return;
        boolean night = level.getSkyDarken() > 6;
        if (RANDOM.nextInt(night ? 7 : 20) != 0) return;
        int x = mc.player.getBlockX() + RANDOM.nextInt(29) - 14;
        int z = mc.player.getBlockZ() + RANDOM.nextInt(29) - 14;
        int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z);
        if (Math.abs(top - mc.player.getBlockY()) > 20) return;
        level.addParticle(ParticleTypes.END_ROD, x + RANDOM.nextDouble(), top + 0.1 + RANDOM.nextDouble() * 0.6, z + RANDOM.nextDouble(),
                (RANDOM.nextDouble() - 0.5) * 0.01, 0.01 + RANDOM.nextDouble() * 0.015, (RANDOM.nextDouble() - 0.5) * 0.01);
    }

    private static void breath(Minecraft mc, ClientLevel level) {
        if (mc.options.particles().get() == ParticleStatus.MINIMAL) return;
        Vec3 me = mc.player.position();
        for (Entity e : level.entitiesForRendering()) {
            // each one breathes on its own beat (every 50 ticks, offset by its id), so the puffs don't sync up
            if ((e.tickCount + e.getId() * 13) % 50 != 0) continue;
            if (!(e instanceof LivingEntity living) || !breathes(living) || !living.isAlive() || living.isInvisible()) continue;
            if (living.distanceToSqr(me) > BREATH_RANGE * BREATH_RANGE) continue;
            if (living == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
            if (living.isUnderWater() || living.isSleeping()) continue;
            Vec3 eye = living.getEyePosition();
            if (!level.canSeeSky(BlockPos.containing(eye))) continue;
            Vec3 look = living.getViewVector(1.0F);
            double scale = living.getScale();
            double x = eye.x + look.x * 0.3 * scale;
            double y = eye.y - 0.15 * scale;
            double z = eye.z + look.z * 0.3 * scale;
            for (int i = 0; i < 3; i++) {
                level.addParticle(ParticleTypes.WHITE_SMOKE,
                        x + (RANDOM.nextDouble() - 0.5) * 0.05, y, z + (RANDOM.nextDouble() - 0.5) * 0.05,
                        look.x * 0.03 + (RANDOM.nextDouble() - 0.5) * 0.01, 0.005, look.z * 0.03 + (RANDOM.nextDouble() - 0.5) * 0.01);
            }
        }
    }

    // people: players, villagers and illagers, and the mod's townsfolk (not mobs like the Megalodon Pup)
    private static boolean breathes(LivingEntity e) {
        return e instanceof Player || e instanceof AbstractVillager || e instanceof AbstractIllager || e instanceof JobNpc
                || e instanceof Fisherman || e instanceof BountyClerk || e instanceof OlMayor || e instanceof GrandpaPhoenix
                || e instanceof TravelingMerchant || e instanceof BloodMerchant || e instanceof Whisperer;
    }

    private static void wind(Minecraft mc, ClientLevel level) {
        if (--windIn > 0) return;
        windIn = 400 + RANDOM.nextInt(600);
        if (mc.player.isUnderWater() || !level.canSeeSky(BlockPos.containing(mc.player.getEyePosition()))) return;
        float volume = (0.25F + RANDOM.nextFloat() * 0.15F) * (level.isRaining() ? 1.5F : 1.0F);
        float pitch = 0.7F + RANDOM.nextFloat() * 0.2F;
        mc.getSoundManager().play(SimpleSoundInstance.forLocalAmbience(RANDOM.nextBoolean() ? SoundEvents.DRY_GRASS : SoundEvents.SAND_IDLE, pitch, volume));
    }
}
