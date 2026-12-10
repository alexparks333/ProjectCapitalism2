package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

// Client -> server: the Cod Cannon in your hand (town/OlMayorItems.CodCannon): fire it (left-click) or reload it (R)
// (client/CodCannonClient). The server checks everything.
public record CodCannonPacket(int action) implements CustomPacketPayload {

    public static final int FIRE = 0;
    public static final int RELOAD = 1;

    public static final Type<CodCannonPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "cod_cannon"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CodCannonPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, CodCannonPacket::action,
        CodCannonPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
