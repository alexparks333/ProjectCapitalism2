package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.List;

// Server -> client: a crate's prizes (client/CaseScreen, cases/Crates): which kind of crate (Crates.Kind ordinal), its
// name, its key's name, each prize with its tier (Crates.Tier ordinal), and how many of its keys the player has.
public record CasePacket(int kind, String name, String keyName, List<PrizeView> prizes, int keys) implements CustomPacketPayload {

    public record PrizeView(ItemStack item, int tier) {
        static final StreamCodec<RegistryFriendlyByteBuf, PrizeView> STREAM_CODEC = StreamCodec.composite(
            ItemStack.STREAM_CODEC, PrizeView::item,
            ByteBufCodecs.VAR_INT, PrizeView::tier,
            PrizeView::new
        );
    }

    public static final Type<CasePacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "case"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CasePacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, CasePacket::kind,
        ByteBufCodecs.STRING_UTF8, CasePacket::name,
        ByteBufCodecs.STRING_UTF8, CasePacket::keyName,
        PrizeView.STREAM_CODEC.apply(ByteBufCodecs.list()), CasePacket::prizes,
        ByteBufCodecs.VAR_INT, CasePacket::keys,
        CasePacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
