package com.alexh.capitalism.town;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModAttachments;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.List;

// The way back to daylight, for the Ol' Mayor's Daylight Lantern (OlMayor.md, OlMayorItems.DaylightLantern). Every
// player's way is remembered (ModAttachments.SKY_TRAIL, saved, so logging out underground keeps it), lantern or not:
//  - seeing the sky (from your eyes) starts it fresh: one crumb, where you stand
//  - out of the sky, a crumb every STEP blocks you move. Coming back near an older crumb (a loop, a dead end you walked
//    back out of) cuts everything after it: the trail is always the shortest way you've actually walked, never a circle
//  - a jump of more than LOST blocks (a teleport) or another dimension: it's lost, until you see the sky again
// Holding the lantern out of the sky: glowing dust along the next SHOW crumbs back toward the sky (only you see it),
// a sparkle at the sky end when it's in reach, and how far it is on the action bar.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class DaylightTrail {

    public static final int EVERY_TICKS = 10;
    public static final double STEP = 1.5;
    // an older crumb this near: you've come back round to it
    public static final double LOOP = 2.0;
    // the last few crumbs aren't loops, just where you've been walking
    static final int RECENT = 4;
    public static final double LOST = 48.0;
    public static final int MAX_CRUMBS = 4000;
    // how many crumbs back the dust shows, and how far apart its specks are (blocks)
    public static final int SHOW = 28;
    static final double SPECK = 0.6;

    public record Trail(String dimension, List<BlockPos> crumbs) {
        public static final Trail NONE = new Trail("", List.of());
        public static final MapCodec<Trail> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.fieldOf("dimension").forGetter(Trail::dimension),
            BlockPos.CODEC.listOf().fieldOf("crumbs").forGetter(Trail::crumbs)
        ).apply(i, Trail::new));

        public boolean known() {
            return !this.crumbs.isEmpty();
        }
    }

    private DaylightTrail() {
    }

    // one step of remembering: where you are now, and whether you can see the sky
    public static Trail step(Trail trail, String dimension, BlockPos pos, boolean sky) {
        if (sky) {
            if (trail.crumbs.size() == 1 && trail.crumbs.getFirst().equals(pos) && trail.dimension.equals(dimension)) return trail;
            return new Trail(dimension, List.of(pos));
        }
        if (!trail.known()) return trail;
        if (!trail.dimension.equals(dimension)) return Trail.NONE;
        BlockPos last = trail.crumbs.getLast();
        if (last.distSqr(pos) > LOST * LOST) return Trail.NONE;
        if (last.distSqr(pos) < STEP * STEP) return trail;
        List<BlockPos> crumbs = trail.crumbs;
        // back near an older crumb: cut the loop off there
        for (int i = 0; i < crumbs.size() - RECENT; i++) {
            if (crumbs.get(i).distSqr(pos) <= LOOP * LOOP) {
                List<BlockPos> cut = new ArrayList<>(crumbs.subList(0, i + 1));
                return new Trail(dimension, List.copyOf(cut));
            }
        }
        if (crumbs.size() >= MAX_CRUMBS) return trail;
        List<BlockPos> more = new ArrayList<>(crumbs);
        more.add(pos);
        return new Trail(dimension, List.copyOf(more));
    }

    // the crumb nearest to where you stand
    public static int nearest(List<BlockPos> crumbs, Vec3 at) {
        int best = 0;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < crumbs.size(); i++) {
            double d = Vec3.atBottomCenterOf(crumbs.get(i)).distanceToSqr(at);
            if (d <= bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    // how far it is back along the trail from crumb n to the sky (blocks)
    public static double distanceBack(List<BlockPos> crumbs, int n) {
        double total = 0.0;
        for (int i = n; i > 0; i--) total += Math.sqrt(crumbs.get(i).distSqr(crumbs.get(i - 1)));
        return total;
    }

    public static Trail of(ServerPlayer player) {
        return player.getData(ModAttachments.SKY_TRAIL.get());
    }

    public static boolean seesSky(ServerPlayer player) {
        return player.level().canSeeSky(BlockPos.containing(player.getEyePosition()));
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % EVERY_TICKS != 0 || player.isSpectator()) return;
        boolean sky = seesSky(player);
        Trail before = of(player);
        Trail after = step(before, player.level().dimension().identifier().toString(), player.blockPosition(), sky);
        if (after != before) player.setData(ModAttachments.SKY_TRAIL.get(), after);
        if (!sky && OlMayorItems.DaylightLantern.held(player)) show(player, after);
    }

    // the glowing dust back toward the sky, for this player only
    static void show(ServerPlayer player, Trail trail) {
        ServerLevel level = player.level();
        if (!trail.known()) {
            if (player.tickCount % 60 == 0) {
                player.sendOverlayMessage(Component.literal("☀ The lantern hasn't seen the sky with you yet.").withStyle(ChatFormatting.GRAY));
            }
            return;
        }
        List<BlockPos> crumbs = trail.crumbs;
        int n = nearest(crumbs, player.position());
        // from your feet to the nearest crumb, then crumb to crumb back toward the sky
        Vec3 from = player.position().add(0.0, 0.25, 0.0);
        int end = Math.max(0, n - SHOW);
        // (every speck in one packet, not one packet each)
        var specksOut = new com.alexh.capitalism.network.ParticleBatchPacket.Batch(player, ParticleTypes.WAX_ON, true, true);
        for (int i = n; i >= end; i--) {
            Vec3 to = Vec3.atBottomCenterOf(crumbs.get(i)).add(0.0, 0.25, 0.0);
            double len = from.distanceTo(to);
            int specks = Math.max(1, (int) (len / SPECK));
            for (int s = 0; s < specks; s++) {
                Vec3 p = from.lerp(to, (s + level.getRandom().nextDouble() * 0.5) / specks);
                specksOut.add(p.x, p.y + level.getRandom().nextDouble() * 0.2, p.z);
            }
            from = to;
        }
        specksOut.send();
        if (end == 0) {
            Vec3 sky = Vec3.atBottomCenterOf(crumbs.getFirst());
            level.sendParticles(player, ParticleTypes.END_ROD, true, true, sky.x, sky.y + 1.0, sky.z, 4, 0.25, 0.5, 0.25, 0.02);
        }
        if (player.tickCount % 40 == 0) {
            int blocks = (int) Math.round(distanceBack(crumbs, n) + Math.sqrt(Vec3.atBottomCenterOf(crumbs.get(n)).distanceToSqr(player.position())));
            player.sendOverlayMessage(Component.literal(blocks <= 2 ? "☀ The sky's right here." : "☀ Daylight: " + blocks + " blocks back the way you came")
                .withStyle(ChatFormatting.GOLD));
        }
    }
}
