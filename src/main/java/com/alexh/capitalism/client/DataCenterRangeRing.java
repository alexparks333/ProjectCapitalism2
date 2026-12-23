package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModBlocks;
import com.alexh.capitalism.datacenter.DataCenters;
import com.alexh.capitalism.datacenter.ServerRackBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

// While you look at a Data Center Core (DataCenters.md): a glowing ring on the ground round the edge of the area its
// Server Racks count in (areaSize: 10x10 by default), with a glowing band rising up from it and starting again, so you
// can see where to build. Every rack in it gets a light on top: green if it counts, red if it's too hot (no Coolant
// Pipe from its back to water). Only you see it. (areaSize is a SYNCED setting, so the client knows the server's value.)
@EventBusSubscriber(modid = Capitalism.MODID, value = Dist.CLIENT)
public final class DataCenterRangeRing {

    private static final DustParticleOptions GROUND = new DustParticleOptions(0x38E8FF, 1.1F);
    private static final DustParticleOptions COUNTED = new DustParticleOptions(0x50FF70, 0.9F);
    private static final DustParticleOptions HOT = new DustParticleOptions(0xFF4030, 1.0F);
    private static final ParticleOptions RISING = ParticleTypes.ELECTRIC_SPARK;
    private static final int RISE_TICKS = 40;       // the band goes from the ground to RISE_HEIGHT in this long
    private static final double RISE_HEIGHT = 2.5;

    private DataCenterRangeRing() {
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.isPaused()) return;
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos core = hit.getBlockPos();
        if (!level.getBlockState(core).is(ModBlocks.DATA_CENTER_CORE.get())) return;

        long time = level.getGameTime();
        int lo = DataCenters.areaLo(), hi = DataCenters.areaHi();
        // the area's outer edge: from the far side of the block lo west/north to the far side of the block hi east/south
        double x0 = core.getX() - lo, x1 = core.getX() + hi + 1.0, z0 = core.getZ() - lo, z1 = core.getZ() + hi + 1.0;
        double ground = core.getY() + 0.06;

        // the ring on the ground, every other tick, its dots shifting along so it shimmers
        if (time % 2 == 0) {
            double shift = (time / 2 % 2) * 0.25;
            edge(level, GROUND, x0, x1, z0, z1, ground, 0.5, shift);
        }
        // the band rising up from it, sparser
        if (time % 2 == 1) {
            double up = (time % RISE_TICKS) / (double) RISE_TICKS * RISE_HEIGHT;
            edge(level, RISING, x0, x1, z0, z1, ground + up, 1.0, 0.5);
        }
        // the racks in it (the same rule as DataCenters.rackCount: bottom half from one below to one above), green if they
        // count, red if they're too hot
        if (time % 10 == 0) {
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            java.util.Map<BlockPos, DataCenters.Network> seen = new java.util.HashMap<>();
            for (int dx = -lo; dx <= hi; dx++) for (int dz = -lo; dz <= hi; dz++) for (int dy = -1; dy <= 1; dy++) {
                at.set(core.getX() + dx, core.getY() + dy, core.getZ() + dz);
                BlockState state = level.getBlockState(at);
                if (state.is(ModBlocks.SERVER_RACK.get()) && state.getValue(ServerRackBlock.HALF) == DoubleBlockHalf.LOWER) {
                    boolean cool = !DataCenters.needsCooling() || DataCenters.cooled(level, at.immutable(), state, seen);
                    level.addParticle(cool ? COUNTED : HOT, at.getX() + 0.5, at.getY() + 2.15, at.getZ() + 0.5, 0.0, 0.0, 0.0);
                }
            }
        }
    }

    // dots every `step` blocks round the square's four sides, starting `shift` along each
    private static void edge(ClientLevel level, ParticleOptions p, double x0, double x1, double z0, double z1, double y, double step, double shift) {
        for (double x = x0 + shift; x < x1; x += step) {
            level.addParticle(p, x, y, z0, 0.0, 0.0, 0.0);
            level.addParticle(p, x1 - (x - x0), y, z1, 0.0, 0.0, 0.0);
        }
        for (double z = z0 + shift; z < z1; z += step) {
            level.addParticle(p, x1, y, z, 0.0, 0.0, 0.0);
            level.addParticle(p, x0, y, z1 - (z - z0), 0.0, 0.0, 0.0);
        }
    }
}
