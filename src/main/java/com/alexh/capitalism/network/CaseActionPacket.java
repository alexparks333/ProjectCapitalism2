package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

// Client -> server, from the crate screen (client/CaseScreen): Crates.OPEN (open one of this kind of crate) or CLAIM
// (take the prize). The server checks everything.
public record CaseActionPacket(int action, int kind) implements CustomPacketPayload {

    public static final Type<CaseActionPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "case_action"));
    public static final StreamCodec<ByteBuf, CaseActionPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, CaseActionPacket::action,
        ByteBufCodecs.VAR_INT, CaseActionPacket::kind,
        CaseActionPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
