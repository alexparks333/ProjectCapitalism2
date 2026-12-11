package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

// Client -> server: the rider of a Megalodon Pup left-clicked: it bites (friendsville/MegalodonPup.bite;
// client/MegalodonPupClient). The server checks they're really riding one.
public record SharkBitePacket() implements CustomPacketPayload {

    public static final Type<SharkBitePacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "shark_bite"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SharkBitePacket> STREAM_CODEC = StreamCodec.unit(new SharkBitePacket());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
