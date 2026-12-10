package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.List;

// Server -> client: the Ol' Mayor's Old Trunk, opened with his key (client/OlMayorTrunkScreen, town/OlMayorTrunk):
// each thing he sells, its price in Raw Cod and his note, whether this player already has their one (one-each things), and how much Raw Cod this player has on them.
public record OlMayorTrunkPacket(List<Ware> wares, int cod) implements CustomPacketPayload {

    public record Ware(ItemStack item, int cod, String note, boolean soldOut) {
        static final StreamCodec<RegistryFriendlyByteBuf, Ware> STREAM_CODEC = StreamCodec.composite(
            ItemStack.STREAM_CODEC, Ware::item,
            ByteBufCodecs.VAR_INT, Ware::cod,
            ByteBufCodecs.STRING_UTF8, Ware::note,
            ByteBufCodecs.BOOL, Ware::soldOut,
            Ware::new
        );
    }

    public static final Type<OlMayorTrunkPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "ol_mayor_trunk"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OlMayorTrunkPacket> STREAM_CODEC = StreamCodec.composite(
        Ware.STREAM_CODEC.apply(ByteBufCodecs.list()), OlMayorTrunkPacket::wares,
        ByteBufCodecs.VAR_INT, OlMayorTrunkPacket::cod,
        OlMayorTrunkPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
