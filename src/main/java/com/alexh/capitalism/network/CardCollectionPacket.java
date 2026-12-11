package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;

// A player's card collection (cards/CardCollection), to open its screen (client/CardCollectionScreen): the ids of every
// card they've pulled
public record CardCollectionPacket(List<String> cards) implements CustomPacketPayload {

    public static final Type<CardCollectionPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "card_collection"));
    public static final StreamCodec<ByteBuf, CardCollectionPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(1024)), CardCollectionPacket::cards,
        CardCollectionPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
