package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

// Server -> client: a tick's worth of the Blood Moon bosses' trail-particle dots near this player (event/BossFx), in one
// packet. Each used to be a vanilla particle packet of its own: a boss's ring telegraph is hundreds of dots, redrawn every
// tick, so a fight sent thousands of packets a tick to everyone watching. The client draws exactly the same particles
// (client/BossFxClient).
//
// Positions are offsets (floats) from one origin (doubles), so they stay exact at any distance from the world's middle.
// Each dot: from (x, y, z), to (x, y, z), its colour, its ticks.
public record TrailBatchPacket(double ox, double oy, double oz, float[] points, int[] colors, int[] ticks) implements CustomPacketPayload {

    public static final Type<TrailBatchPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "trail_batch"));

    // the most dots in one packet (a busy fight's tick is a few hundred to a thousand)
    public static final int MAX_DOTS = 4096;

    public static final StreamCodec<ByteBuf, TrailBatchPacket> STREAM_CODEC = StreamCodec.of(
        (buf, p) -> {
            buf.writeDouble(p.ox);
            buf.writeDouble(p.oy);
            buf.writeDouble(p.oz);
            int n = p.colors.length;
            writeVarInt(buf, n);
            for (int i = 0; i < n; i++) {
                for (int k = 0; k < 6; k++) buf.writeFloat(p.points[i * 6 + k]);
                buf.writeInt(p.colors[i]);
                writeVarInt(buf, p.ticks[i]);
            }
        },
        buf -> {
            double ox = buf.readDouble(), oy = buf.readDouble(), oz = buf.readDouble();
            int n = readVarInt(buf);
            if (n < 0 || n > MAX_DOTS) throw new IllegalArgumentException("too many trail dots: " + n);
            float[] points = new float[n * 6];
            int[] colors = new int[n];
            int[] ticks = new int[n];
            for (int i = 0; i < n; i++) {
                for (int k = 0; k < 6; k++) points[i * 6 + k] = buf.readFloat();
                colors[i] = buf.readInt();
                ticks[i] = readVarInt(buf);
            }
            return new TrailBatchPacket(ox, oy, oz, points, colors, ticks);
        });

    private static void writeVarInt(ByteBuf buf, int value) {
        while ((value & ~0x7F) != 0) {
            buf.writeByte((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        buf.writeByte(value);
    }

    private static int readVarInt(ByteBuf buf) {
        int value = 0, shift = 0;
        byte b;
        do {
            b = buf.readByte();
            value |= (b & 0x7F) << shift;
            shift += 7;
            if (shift > 35) throw new IllegalArgumentException("VarInt too big");
        } while ((b & 0x80) != 0);
        return value;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
