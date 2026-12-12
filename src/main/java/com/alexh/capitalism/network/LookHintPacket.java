package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

// Server -> client: a short line shown small just above the hotbar (client/LookHintHud) for `ticks` ticks, in place
// of the big action-bar message: who owns the chest you're looking at, "Locked - owned by ..." (economy/ContainerLocks).
public record LookHintPacket(String text, int color, int ticks) implements CustomPacketPayload {

    public static final Type<LookHintPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "look_hint"));
    public static final StreamCodec<ByteBuf, LookHintPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.STRING_UTF8, LookHintPacket::text,
        ByteBufCodecs.INT, LookHintPacket::color,
        ByteBufCodecs.VAR_INT, LookHintPacket::ticks,
        LookHintPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
