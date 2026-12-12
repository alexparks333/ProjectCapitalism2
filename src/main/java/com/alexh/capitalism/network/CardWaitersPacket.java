package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.UUID;

// Server -> every client: who's sat at a Player vs Player card table waiting for an opponent (cards/CardGame.SEATS),
// so everyone sees a little card bobbing over their head (client/CardWaitIcon). Sent when it changes, and on joining.
public record CardWaitersPacket(List<UUID> waiting) implements CustomPacketPayload {

    public static final Type<CardWaitersPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "card_waiters"));
    public static final StreamCodec<ByteBuf, CardWaitersPacket> STREAM_CODEC = StreamCodec.composite(
        UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list(64)), CardWaitersPacket::waiting,
        CardWaitersPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
