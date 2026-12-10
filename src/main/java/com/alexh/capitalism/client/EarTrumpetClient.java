package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.network.EarTrumpetPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.HashMap;
import java.util.Map;

// The Ol' Mayor's Ear Trumpet, on your screen only (OlMayor.md, town/OlMayorItems.EarTrumpet). The server says who's
// within earshot (network/EarTrumpetPacket); a ring of pale dust rolls out from you at WAVE_SPEED, and each one it
// reaches gets an outline you see through walls (mixin/MinecraftMixin, coloured by mixin/EntityRendererMixin):
// monsters pale red, players pale gold, everything else pale blue. It lasts HEAR_TICKS and flickers out at the end.
@EventBusSubscriber(modid = Capitalism.MODID, value = Dist.CLIENT)
public final class EarTrumpetClient {

    // blocks per tick
    public static final double WAVE_SPEED = 1.25;
    public static final int HEAR_TICKS = 120;
    static final int FLICKER_TICKS = 30;

    public static final int MONSTER = 0xE0857A;
    public static final int PLAYER = 0xF0DC96;
    public static final int OTHER = 0x96C8EE;

    // entity id -> the game time the wave reaches it
    private static final Map<Integer, Long> REACHED = new HashMap<>();
    private static long started = -1;
    private static double startX, startY, startZ;

    private EarTrumpetClient() {
    }

    public static void receive(EarTrumpetPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        long now = mc.level.getGameTime();
        REACHED.clear();
        for (int id : packet.heard()) {
            Entity e = mc.level.getEntity(id);
            if (e != null) REACHED.put(id, now + (long) Math.ceil(e.distanceTo(mc.player) / WAVE_SPEED));
        }
        started = now;
        startX = mc.player.getX();
        startY = mc.player.getY() + 0.9;
        startZ = mc.player.getZ();
    }

    // is this one showing through walls right now
    public static boolean heard(Entity entity) {
        if (REACHED.isEmpty()) return false;
        Long at = REACHED.get(entity.getId());
        Minecraft mc = Minecraft.getInstance();
        if (at == null || mc.level == null || !entity.isAlive()) return false;
        long age = mc.level.getGameTime() - at;
        if (age < 0 || age > HEAR_TICKS) return false;
        // flickering out
        return age < HEAR_TICKS - FLICKER_TICKS || (age / 3) % 2 == 0;
    }

    public static int color(Entity entity) {
        return entity instanceof Enemy ? MONSTER : entity instanceof Player ? PLAYER : OTHER;
    }

    // the wave: a ring of pale dust rolling out from where you listened, out to the trumpet's range
    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || started < 0) return;
        long age = mc.level.getGameTime() - started;
        double radius = age * WAVE_SPEED;
        if (radius > com.alexh.capitalism.town.OlMayorItems.EarTrumpet.RANGE) {
            if (age > HEAR_TICKS + 40) {
                started = -1;
                REACHED.clear();
            }
            return;
        }
        int points = Math.max(12, (int) (radius * 5));
        DustParticleOptions dust = new DustParticleOptions(OTHER, 1.2F);
        for (int i = 0; i < points; i++) {
            float a = (float) (i * Mth.TWO_PI / points);
            mc.level.addParticle(dust, startX + Mth.cos(a) * radius, startY, startZ + Mth.sin(a) * radius, 0.0, 0.0, 0.0);
        }
    }
}
