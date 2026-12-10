package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

// Client -> server, from the Ol' Mayor's screen (client/OlMayorScreen): OlMayorQuest.TURN_IN (hand in this chapter's
// task) or BUY (`index`: which thing in his trunk). The server checks everything, and that they're near him.
public record OlMayorActionPacket(int action, int index) implements CustomPacketPayload {

    public static final Type<OlMayorActionPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "ol_mayor_action"));
    public static final StreamCodec<ByteBuf, OlMayorActionPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, OlMayorActionPacket::action,
        ByteBufCodecs.VAR_INT, OlMayorActionPacket::index,
        OlMayorActionPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
