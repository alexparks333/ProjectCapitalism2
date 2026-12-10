package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.List;

// Server -> client: a crate was opened (cases/Crates.open): the reel to spin (items and their tiers), where the prize
// is on it (already picked by the server), and where under the marker the reel stops (0-1 across the prize's cell).
public record CaseSpinPacket(List<ItemStack> reel, List<Integer> tiers, int win, float stop) implements CustomPacketPayload {

    public static final Type<CaseSpinPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "case_spin"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CaseSpinPacket> STREAM_CODEC = StreamCodec.composite(
        ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list()), CaseSpinPacket::reel,
        ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), CaseSpinPacket::tiers,
        ByteBufCodecs.VAR_INT, CaseSpinPacket::win,
        ByteBufCodecs.FLOAT, CaseSpinPacket::stop,
        CaseSpinPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
