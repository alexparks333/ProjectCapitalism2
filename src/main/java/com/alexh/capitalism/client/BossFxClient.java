package com.alexh.capitalism.client;

import com.alexh.capitalism.network.TrailBatchPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.TrailParticleOption;
import net.minecraft.world.phys.Vec3;

// The client end of TrailBatchPacket (event/BossFx): each dot drawn exactly as a vanilla particle packet with one
// particle, no spread and no speed would have drawn it.
public final class BossFxClient {

    private BossFxClient() {
    }

    // ParticleBatchPacket: each spot as a vanilla packet with one particle, no spread and no speed would have drawn it
    public static void receive(com.alexh.capitalism.network.ParticleBatchPacket packet) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        float[] s = packet.spots();
        for (int i = 0; i + 2 < s.length; i += 3) {
            level.addParticle(packet.particle(), packet.overrideLimiter(), packet.alwaysShow(), packet.ox() + s[i], packet.oy() + s[i + 1], packet.oz() + s[i + 2], 0.0, 0.0, 0.0);
        }
    }

    public static void receive(TrailBatchPacket packet) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        float[] p = packet.points();
        for (int i = 0; i < packet.colors().length; i++) {
            int k = i * 6;
            Vec3 to = new Vec3(packet.ox() + p[k + 3], packet.oy() + p[k + 4], packet.oz() + p[k + 5]);
            level.addParticle(new TrailParticleOption(to, packet.colors()[i], packet.ticks()[i]),
                packet.ox() + p[k], packet.oy() + p[k + 1], packet.oz() + p[k + 2], 0.0, 0.0, 0.0);
        }
    }
}
