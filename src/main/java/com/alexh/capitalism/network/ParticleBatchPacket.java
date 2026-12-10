package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

// Server -> client: one kind of particle at many spots at once, each still and alone (what a vanilla particle packet
// with one particle, no spread and no speed draws), in one packet instead of one each. For outlines drawn every half
// second (the Survey Stake's lot boxes: hundreds of spots). The client draws exactly the same particles.
//
// Spots are offsets (floats) from one origin (doubles), so they stay exact far from the world's middle.
public record ParticleBatchPacket(ParticleOptions particle, boolean overrideLimiter, boolean alwaysShow, double ox, double oy, double oz, float[] spots)
    implements CustomPacketPayload {

    public static final Type<ParticleBatchPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "particle_batch"));

    public static final int MAX_SPOTS = 8192;

    public static final StreamCodec<RegistryFriendlyByteBuf, ParticleBatchPacket> STREAM_CODEC = StreamCodec.of(
        (buf, p) -> {
            ParticleTypes.STREAM_CODEC.encode(buf, p.particle);
            buf.writeBoolean(p.overrideLimiter);
            buf.writeBoolean(p.alwaysShow);
            buf.writeDouble(p.ox);
            buf.writeDouble(p.oy);
            buf.writeDouble(p.oz);
            buf.writeVarInt(p.spots.length / 3);
            for (float f : p.spots) buf.writeFloat(f);
        },
        buf -> {
            ParticleOptions particle = ParticleTypes.STREAM_CODEC.decode(buf);
            boolean override = buf.readBoolean();
            boolean always = buf.readBoolean();
            double ox = buf.readDouble(), oy = buf.readDouble(), oz = buf.readDouble();
            int n = buf.readVarInt();
            if (n < 0 || n > MAX_SPOTS) throw new IllegalArgumentException("too many particle spots: " + n);
            float[] spots = new float[n * 3];
            for (int i = 0; i < spots.length; i++) spots[i] = buf.readFloat();
            return new ParticleBatchPacket(particle, override, always, ox, oy, oz, spots);
        });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    // Gathers spots for everyone, then each player gets the ones within 32 blocks of them (where vanilla sends a particle
    // packet that isn't forced), in one packet (server side). Spots can be of a few particle kinds: one packet per kind.
    public static final class Broadcast {
        private final net.minecraft.server.level.ServerLevel level;
        private final java.util.List<ParticleOptions> kinds = new java.util.ArrayList<>();
        private final java.util.List<double[]> spots = new java.util.ArrayList<>();

        public Broadcast(net.minecraft.server.level.ServerLevel level) {
            this.level = level;
        }

        public void add(ParticleOptions particle, double x, double y, double z) {
            this.kinds.add(particle);
            this.spots.add(new double[]{x, y, z});
        }

        public void send() {
            if (this.spots.isEmpty()) return;
            for (ServerPlayer player : this.level.players()) {
                java.util.Map<ParticleOptions, Batch> batches = new java.util.IdentityHashMap<>();
                for (int i = 0; i < this.spots.size(); i++) {
                    double[] s = this.spots.get(i);
                    if (!player.blockPosition().closerToCenterThan(new net.minecraft.world.phys.Vec3(s[0], s[1], s[2]), 32.0)) continue;
                    batches.computeIfAbsent(this.kinds.get(i), k -> new Batch(player, k, false)).add(s[0], s[1], s[2]);
                }
                for (Batch b : batches.values()) b.send();
            }
            this.kinds.clear();
            this.spots.clear();
        }
    }

    // Gathers spots for one player and sends them in as few packets as it can (server side)
    public static final class Batch {
        private final ServerPlayer player;
        private final ParticleOptions particle;
        private final boolean overrideLimiter, alwaysShow;
        private final double ox, oy, oz;
        private float[] spots = new float[96];
        private int n;

        public Batch(ServerPlayer player, ParticleOptions particle, boolean overrideLimiter) {
            this(player, particle, overrideLimiter, false);
        }

        public Batch(ServerPlayer player, ParticleOptions particle, boolean overrideLimiter, boolean alwaysShow) {
            this.player = player;
            this.particle = particle;
            this.overrideLimiter = overrideLimiter;
            this.alwaysShow = alwaysShow;
            this.ox = Math.floor(player.getX());
            this.oy = Math.floor(player.getY());
            this.oz = Math.floor(player.getZ());
        }

        public void add(double x, double y, double z) {
            // (the same range vanilla sends a particle to this player in: 512 blocks when forced, else 32)
            if (!this.player.blockPosition().closerToCenterThan(new net.minecraft.world.phys.Vec3(x, y, z), this.overrideLimiter ? 512.0 : 32.0)) return;
            if (this.n == MAX_SPOTS) this.send();
            if (this.n * 3 == this.spots.length) this.spots = java.util.Arrays.copyOf(this.spots, this.spots.length * 2);
            this.spots[this.n * 3] = (float) (x - this.ox);
            this.spots[this.n * 3 + 1] = (float) (y - this.oy);
            this.spots[this.n * 3 + 2] = (float) (z - this.oz);
            this.n++;
        }

        public void send() {
            if (this.n == 0) return;
            PacketDistributor.sendToPlayer(this.player, new ParticleBatchPacket(this.particle, this.overrideLimiter, this.alwaysShow, this.ox, this.oy, this.oz,
                java.util.Arrays.copyOf(this.spots, this.n * 3)));
            this.n = 0;
        }
    }
}
