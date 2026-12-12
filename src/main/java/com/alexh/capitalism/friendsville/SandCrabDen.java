package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModEntities;
import com.alexh.capitalism.orders.Friendsville;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

// The Sand Crab's den (Friendsville.md > The Sand Crab): every 2 seconds, when someone (not in creative) is down in
// the island's core under the fountain (IslandFountain) and the crab isn't there, it digs up out of the sand, unless
// it was beaten less than RESPAWN ago: then the den's quiet and they're told how long it'll be. Only one at a time.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class SandCrabDen {

    // 40 minutes (the geyser home stays open all that while: IslandFountain)
    static final long RESPAWN = 40 * 60 * 20;

    private SandCrabDen() {
    }

    // No monsters in Friendsville (Friendsville.md): nothing hostile but its own two (the Sand Crab, the Megalodon)
    // ever spawns anywhere in the island world, and any loaded from an old save is gone too. sweep() clears any
    // already about.
    @SubscribeEvent
    public static void onJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Friendsville.KEY) return;
        if (unwanted(event.getEntity())) event.setCanceled(true);
    }

    // the crab and its silverfish (SandCrab.BROOD) are on one side: neither ever goes for the other
    @SubscribeEvent
    public static void onTarget(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event) {
        net.minecraft.world.entity.LivingEntity target = event.getNewAboutToBeSetTarget(), who = event.getEntity();
        if (target != null && (target instanceof SandCrab && brood(who) || who instanceof SandCrab && brood(target))) event.setCanceled(true);
    }

    // and neither can hurt the other (a stray bite, or caught in its moves)
    @SubscribeEvent
    public static void onDamage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        net.minecraft.world.entity.Entity from = event.getSource().getEntity();
        if (event.getEntity() instanceof SandCrab && brood(from) || from instanceof SandCrab && brood(event.getEntity())) event.setCanceled(true);
    }

    static boolean brood(net.minecraft.world.entity.Entity e) {
        return e != null && e.entityTags().contains(SandCrab.BROOD);
    }

    static boolean unwanted(net.minecraft.world.entity.Entity e) {
        return e instanceof net.minecraft.world.entity.monster.Enemy && !(e instanceof SandCrab) && !(e instanceof Megalodon)
            && !e.entityTags().contains(SandCrab.BROOD);
    }

    // a living crab in its den
    static boolean crabHere(ServerLevel level, BlockPos home) {
        AABB den = new AABB(home.getX() - IslandFountain.DEN_R - 4, IslandFountain.DEN_Y - 4, home.getZ() - IslandFountain.DEN_R - 4,
            home.getX() + IslandFountain.DEN_R + 4, IslandFountain.DEN_Y + IslandFountain.DEN_H + 4, home.getZ() + IslandFountain.DEN_R + 4);
        return !level.getEntitiesOfClass(SandCrab.class, den, SandCrab::isAlive).isEmpty();
    }

    // The way out of the den (the geyser) is open only while the crab's beaten and not back yet: from its death until
    // RESPAWN has passed. Before it's ever been beaten, or once it's due back, it's shut (and it rises the moment
    // anyone's down there).
    public static boolean exitOpen(ServerLevel level, BlockPos home) {
        if (crabHere(level, home)) return false;
        return level.getGameTime() - IslandData.get(level.getServer()).crabDown() < RESPAWN;
    }

    static void sweep(ServerLevel level) {
        List<net.minecraft.world.entity.Entity> out = new ArrayList<>();
        for (net.minecraft.world.entity.Entity e : level.getAllEntities()) if (unwanted(e)) out.add(e);
        for (net.minecraft.world.entity.Entity e : out) e.discard();
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 40 != 21) return;
        ServerLevel level = Friendsville.level(event.getServer());
        if (level == null) return;
        sweep(level);
        IslandData data = IslandData.get(event.getServer());
        IslandData.Built fountain = data.where(IslandBuildings.Kind.FOUNTAIN);
        if (fountain == null) return;
        BlockPos home = fountain.pos();
        // the way home: open only while the crab's beaten and not yet back
        IslandFountain.geyserBlock(level, home, exitOpen(level, home));

        List<ServerPlayer> inDen = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            if (!p.isSpectator() && !p.isCreative() && IslandFountain.inDen(home, p.position())) inDen.add(p);
        }
        if (inDen.isEmpty()) return;
        BlockPos spot = IslandFountain.crabSpot(home);
        if (!level.isLoaded(spot)) return;
        if (crabHere(level, home)) return;
        long since = level.getGameTime() - data.crabDown();
        if (since < RESPAWN) {
            long minutes = Math.max(1, (RESPAWN - since + 1199) / 1200);
            if (event.getServer().getTickCount() % 400 == 21) for (ServerPlayer p : inDen) {
                p.sendOverlayMessage(Component.literal("The den is quiet... the Sand Crab is growing a new shell (" + minutes + " min)").withStyle(ChatFormatting.YELLOW));
            }
            return;
        }
        SandCrab crab = ModEntities.SAND_CRAB.get().create(level, EntitySpawnReason.EVENT);
        if (crab == null) return;
        crab.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 180.0F, 0.0F);
        crab.home(home);
        level.addFreshEntity(crab);
        IslandFountain.geyserBlock(level, home, false);
        level.playSound(null, spot, SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 3.0F, 0.5F);
        level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,
            net.minecraft.world.level.block.Blocks.SAND.defaultBlockState()), spot.getX() + 0.5, spot.getY() + 0.5, spot.getZ() + 0.5, 200, 2.5, 1.0, 2.5, 0.4);
        for (ServerPlayer p : inDen) p.sendSystemMessage(Component.literal("🦀 The sand heaves... THE SAND CRAB rises from the island's core!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
    }
}
