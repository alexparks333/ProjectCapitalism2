package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

// Server -> client: you sat down at a Player vs Player card table and are waiting for an opponent (open), or you've got
// up (closed: walked away, logged out...). Opens / closes client/CardTableWaitScreen (cards/CardGame.sit).
public record CardTableWaitPacket(boolean open) implements CustomPacketPayload {

    public static final Type<CardTableWaitPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "card_table_wait"));
    public static final StreamCodec<ByteBuf, CardTableWaitPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, CardTableWaitPacket::open,
        CardTableWaitPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
