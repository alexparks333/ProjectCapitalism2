package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;

// Server -> client: the Ol' Mayor's Ear Trumpet was just listened through (town/OlMayorItems.EarTrumpet): the entities
// (by id) within earshot. The client sends a sound wave out and outlines each as it reaches them (client/EarTrumpetClient).
public record EarTrumpetPacket(List<Integer> heard) implements CustomPacketPayload {

    public static final Type<EarTrumpetPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "ear_trumpet"));
    public static final StreamCodec<RegistryFriendlyByteBuf, EarTrumpetPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), EarTrumpetPacket::heard,
        EarTrumpetPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
