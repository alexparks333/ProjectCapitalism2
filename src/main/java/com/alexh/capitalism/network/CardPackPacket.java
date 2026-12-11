package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;

// Server -> client: a booster pack was opened (cards/CardItems.Pack): its set and the cards in it, in order (they're
// already in the player's inventory), and each one's serial if it came out numbered (cards/Serial.pack; 0 = not).
// Opens the pack-opening screen (client/PackScreen).
public record CardPackPacket(String set, List<String> cards, List<Integer> serials) implements CustomPacketPayload {

    public static final Type<CardPackPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "card_pack"));
    public static final StreamCodec<ByteBuf, CardPackPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.STRING_UTF8, CardPackPacket::set,
        ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(32)), CardPackPacket::cards,
        ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(32)), CardPackPacket::serials,
        CardPackPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
