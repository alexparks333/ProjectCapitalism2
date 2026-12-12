package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.List;

// Server -> client: Daisy's Island Mart in Friendsville (friendsville/IslandMart, client/MartScreen): each thing she
// sells (today's 8, the ones with a limit first), its price in Friendship Tokens and a note; for one with a limit, how many are left for the
// whole island today (`left`; -1 for as many as you like) and whether this player can't buy it yet (`locked`: a pack
// of a set they haven't unlocked). How many tokens this player carries, and the calendar day the list is for (buying
// sends it back: MartActionPacket).
public record MartPacket(List<Ware> wares, int tokens, long day) implements CustomPacketPayload {

    public record Ware(ItemStack item, int tokens, String note, int left, boolean special, boolean locked) {
        static final StreamCodec<RegistryFriendlyByteBuf, Ware> STREAM_CODEC = StreamCodec.composite(
            ItemStack.STREAM_CODEC, Ware::item,
            ByteBufCodecs.VAR_INT, Ware::tokens,
            ByteBufCodecs.STRING_UTF8, Ware::note,
            ByteBufCodecs.INT, Ware::left,
            ByteBufCodecs.BOOL, Ware::special,
            ByteBufCodecs.BOOL, Ware::locked,
            Ware::new
        );
    }

    public static final Type<MartPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "island_mart"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MartPacket> STREAM_CODEC = StreamCodec.composite(
        Ware.STREAM_CODEC.apply(ByteBufCodecs.list()), MartPacket::wares,
        ByteBufCodecs.VAR_INT, MartPacket::tokens,
        ByteBufCodecs.VAR_LONG, MartPacket::day,
        MartPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
