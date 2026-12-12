package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

// Client -> server: the booster pack on the pack-opening screen (client/PackScreen) was torn open, the one in this hand.
// Only now is it used up and its cards rolled (cards/CardItems.rip); the server answers with a CardPackPacket. Closing
// the screen before tearing it leaves the pack as it was.
public record CardPackRipPacket(boolean offhand) implements CustomPacketPayload {

    public static final Type<CardPackRipPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "card_pack_rip"));
    public static final StreamCodec<ByteBuf, CardPackRipPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, CardPackRipPacket::offhand, CardPackRipPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
