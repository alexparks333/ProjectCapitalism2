package com.alexh.capitalism.event;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.network.TrailBatchPacket;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.IdentityHashMap;
import java.util.Map;

// The Blood Moon bosses' attack visuals (Events.md > The bosses), so every attack has its own crisp, readable look.
// Built from trail particles (TrailParticleOption): each glides in a straight line to a target in an exact number of
// ticks, glows, then is gone. So rings, lines and waves stay sharp and in their own colour, instead of dust, which
// hangs about for seconds and smears into puddles. A "still" one (target = where it starts) is a glowing dot for that
// many ticks: redrawn each tick, a telegraph on the ground.
//
// The dots aren't sent one packet each (a ring is hundreds, redrawn every tick: thousands of packets a tick in a fight):
// a tick's dots are gathered and each player within 32 blocks of some of them (where vanilla would have sent them) gets
// one TrailBatchPacket at the end of the tick, drawn the same on the client (client/BossFxClient).
@EventBusSubscriber(modid = Capitalism.MODID)
public final class BossFx {

    // how near a player must be to see a dot (vanilla's range for particles sent this way)
    private static final double SEE_RANGE = 32.0;

    // this tick's dots, per world (server thread only)
    private static final Map<ServerLevel, Pending> PENDING = new IdentityHashMap<>();

    private static final class Pending {
        double[] points = new double[256 * 6];
        int[] colors = new int[256];
        int[] ticks = new int[256];
        int n;

        void add(double x, double y, double z, Vec3 to, int color, int t) {
            if (this.n == this.colors.length) {
                this.points = java.util.Arrays.copyOf(this.points, this.points.length * 2);
                this.colors = java.util.Arrays.copyOf(this.colors, this.colors.length * 2);
                this.ticks = java.util.Arrays.copyOf(this.ticks, this.ticks.length * 2);
            }
            int i = this.n * 6;
            this.points[i] = x;
            this.points[i + 1] = y;
            this.points[i + 2] = z;
            this.points[i + 3] = to.x;
            this.points[i + 4] = to.y;
            this.points[i + 5] = to.z;
            this.colors[this.n] = color;
            this.ticks[this.n] = t;
            this.n++;
        }
    }

    private BossFx() {
    }

    // a speck gliding from `from` to `to` in `ticks`
    public static void streak(ServerLevel level, Vec3 from, Vec3 to, int color, int ticks) {
        trail(level, from.x, from.y, from.z, to, color, Math.max(1, ticks));
    }

    // a trail particle starting at (x, y, z), gliding to `to` in `ticks` (sent with the rest of this tick's, see above)
    public static void trail(ServerLevel level, double x, double y, double z, Vec3 to, int color, int ticks) {
        PENDING.computeIfAbsent(level, l -> new Pending()).add(x, y, z, to, color, ticks);
    }

    // the end of the tick: each player gets the dots near them, in one packet (or a few, in a huge tick)
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) return;
        for (Map.Entry<ServerLevel, Pending> e : PENDING.entrySet()) {
            Pending p = e.getValue();
            if (p.n == 0) continue;
            for (ServerPlayer player : e.getKey().players()) send(player, p);
            p.n = 0;
        }
    }

    private static void send(ServerPlayer player, Pending p) {
        double ox = Math.floor(player.getX()), oy = Math.floor(player.getY()), oz = Math.floor(player.getZ());
        float[] points = null;
        int[] colors = null, ticks = null;
        int k = 0;
        for (int i = 0; i < p.n; i++) {
            double x = p.points[i * 6], y = p.points[i * 6 + 1], z = p.points[i * 6 + 2];
            if (!player.blockPosition().closerToCenterThan(new Vec3(x, y, z), SEE_RANGE)) continue;
            if (points == null) {
                int room = Math.min(p.n - i, TrailBatchPacket.MAX_DOTS);
                points = new float[room * 6];
                colors = new int[room];
                ticks = new int[room];
            }
            if (k == colors.length) {
                PacketDistributor.sendToPlayer(player, new TrailBatchPacket(ox, oy, oz, points, colors, ticks));
                int room = Math.min(p.n - i, TrailBatchPacket.MAX_DOTS);
                points = new float[room * 6];
                colors = new int[room];
                ticks = new int[room];
                k = 0;
            }
            points[k * 6] = (float) (x - ox);
            points[k * 6 + 1] = (float) (y - oy);
            points[k * 6 + 2] = (float) (z - oz);
            points[k * 6 + 3] = (float) (p.points[i * 6 + 3] - ox);
            points[k * 6 + 4] = (float) (p.points[i * 6 + 4] - oy);
            points[k * 6 + 5] = (float) (p.points[i * 6 + 5] - oz);
            colors[k] = p.colors[i];
            ticks[k] = p.ticks[i];
            k++;
        }
        if (k == 0) return;
        if (k < colors.length) {
            points = java.util.Arrays.copyOf(points, k * 6);
            colors = java.util.Arrays.copyOf(colors, k);
            ticks = java.util.Arrays.copyOf(ticks, k);
        }
        PacketDistributor.sendToPlayer(player, new TrailBatchPacket(ox, oy, oz, points, colors, ticks));
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        PENDING.clear();
    }

    // a glowing dot that stays put for `ticks`
    public static void dot(ServerLevel level, Vec3 at, int color, int ticks) {
        streak(level, at, at, color, ticks);
    }

    // a still ring, flat, `up` above `centre` (redraw it every tick or two while it should show)
    public static void ring(ServerLevel level, Vec3 centre, double radius, int points, int color, int ticks, double up) {
        // dense enough to read as a solid line (a dot every ~0.22 blocks), and a second row inside on the big ones
        points = Math.max(points, (int) Math.ceil(radius * Math.PI * 2 / 0.22));
        if (radius >= 2.0) ringRow(level, centre, radius - 0.16, points, color, ticks, up);
        ringRow(level, centre, radius, points, color, ticks, up);
    }

    private static void ringRow(ServerLevel level, Vec3 centre, double radius, int points, int color, int ticks, double up) {
        for (int i = 0; i < points; i++) {
            double a = i * Math.PI * 2 / points;
            dot(level, new Vec3(centre.x + Math.cos(a) * radius, centre.y + up, centre.z + Math.sin(a) * radius), color, ticks);
        }
    }

    // a still line of dots
    public static void line(ServerLevel level, Vec3 from, Vec3 to, int points, int color, int ticks) {
        points = Math.max(points, (int) Math.ceil(from.distanceTo(to) / 0.22));
        for (int i = 0; i <= points; i++) dot(level, from.lerp(to, i / (double) points), color, ticks);
    }

    // a ring rolling outward along the ground from radius `from` to `to` in `ticks`: a wall, one row of points per
    // {height, colour} in `rows`. Sent once.
    public static void wave(ServerLevel level, Vec3 centre, double from, double to, int ticks, int points, double[][] rows) {
        for (int i = 0; i < points; i++) {
            double a = i * Math.PI * 2 / points;
            double cos = Math.cos(a), sin = Math.sin(a);
            for (double[] row : rows) {
                streak(level, new Vec3(centre.x + cos * from, centre.y + row[0], centre.z + sin * from),
                    new Vec3(centre.x + cos * to, centre.y + row[0], centre.z + sin * to), (int) row[1], ticks);
            }
        }
    }

    // spikes shooting up out of the ground in a circle of `radius`: n streaks, up to `height`, alternating two colours
    public static void spikes(ServerLevel level, RandomSource random, Vec3 at, double radius, int n, double height, int color, int tip) {
        for (int i = 0; i < n; i++) {
            double a = random.nextDouble() * Math.PI * 2, r = Math.sqrt(random.nextDouble()) * radius;
            Vec3 foot = new Vec3(at.x + Math.cos(a) * r, at.y + 0.05, at.z + Math.sin(a) * r);
            double h = height * (0.6 + random.nextDouble() * 0.4);
            streak(level, foot, foot.add(0, h, 0), i % 3 == 0 ? tip : color, 4 + random.nextInt(3));
        }
    }

    // specks flung out in every direction from `at`, `dist` blocks in `ticks`
    public static void burst(ServerLevel level, RandomSource random, Vec3 at, int n, double dist, int color, int ticks) {
        for (int i = 0; i < n; i++) {
            Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
            if (dir.lengthSqr() < 1.0E-4) continue;
            streak(level, at, at.add(dir.normalize().scale(dist * (0.5 + random.nextDouble() * 0.5))), color, ticks);
        }
    }

    // specks flung out flat along the ground, a ring of debris
    public static void groundBurst(ServerLevel level, RandomSource random, Vec3 at, int n, double dist, int color, int ticks) {
        for (int i = 0; i < n; i++) {
            double a = random.nextDouble() * Math.PI * 2, d = dist * (0.5 + random.nextDouble() * 0.5);
            streak(level, at.add(0, 0.15, 0), at.add(Math.cos(a) * d, 0.15 + random.nextDouble() * 0.6, Math.sin(a) * d), color, ticks);
        }
    }
}
