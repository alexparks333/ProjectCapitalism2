package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;

// Client -> server, from Grandpa Phoenix's screen (client/PhoenixScreen): PhoenixQuest.TURN_IN (hand in this Boot Camp
// chapter), TURN_IN_CONTRACT (`index`: which crate's mission, a Crates.Kind ordinal) or PURCHASE (`counts`: how many of
// each key, by Crates.Kind ordinal, all paid at once). The server checks everything, and that they're near him.
public record PhoenixActionPacket(int action, int index, List<Integer> counts) implements CustomPacketPayload {

    public PhoenixActionPacket(int action, int index) {
        this(action, index, List.of());
    }

    public static final Type<PhoenixActionPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "phoenix_action"));
    public static final StreamCodec<ByteBuf, PhoenixActionPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, PhoenixActionPacket::action,
        ByteBufCodecs.VAR_INT, PhoenixActionPacket::index,
        ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(16)), PhoenixActionPacket::counts,
        PhoenixActionPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
