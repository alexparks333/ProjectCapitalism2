package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.List;

// Server -> client: the Friendly Mart in Friendsville (friendsville/IslandMart, client/MartScreen): each thing Daisy
// sells, its price in Friendship Tokens and a note, and how many tokens this player carries.
public record MartPacket(List<Ware> wares, int tokens) implements CustomPacketPayload {

    public record Ware(ItemStack item, int tokens, String note) {
        static final StreamCodec<RegistryFriendlyByteBuf, Ware> STREAM_CODEC = StreamCodec.composite(
            ItemStack.STREAM_CODEC, Ware::item,
            ByteBufCodecs.VAR_INT, Ware::tokens,
            ByteBufCodecs.STRING_UTF8, Ware::note,
            Ware::new
        );
    }

    public static final Type<MartPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "island_mart"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MartPacket> STREAM_CODEC = StreamCodec.composite(
        Ware.STREAM_CODEC.apply(ByteBufCodecs.list()), MartPacket::wares,
        ByteBufCodecs.VAR_INT, MartPacket::tokens,
        MartPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
