package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;

// Server -> client: what Grandpa Phoenix's screen shows this player (client/PhoenixScreen, cases/PhoenixQuest): their
// Boot Camp mission, whether Boot Camp's done (then his screen is the Key Shop), and the shop with each crate's mission.
public record PhoenixPacket(Mission mission, boolean shopOpen, Shop shop) implements CustomPacketPayload {

    // Boot Camp: the chapter (0 = the first; total = done, the rest empty), its title,
    // what he says, the task, the kills so far (have / need), the reward (as text), whether it can be handed in now
    public record Mission(int chapter, int total, String title, List<String> story, String task,
                          List<OlMayorPacket.Need> needs, String reward, boolean ready) {
        static final StreamCodec<RegistryFriendlyByteBuf, Mission> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Mission::chapter,
            ByteBufCodecs.VAR_INT, Mission::total,
            ByteBufCodecs.STRING_UTF8, Mission::title,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Mission::story,
            ByteBufCodecs.STRING_UTF8, Mission::task,
            OlMayorPacket.Need.STREAM_CODEC.apply(ByteBufCodecs.list()), Mission::needs,
            ByteBufCodecs.STRING_UTF8, Mission::reward,
            ByteBufCodecs.BOOL, Mission::ready,
            Mission::new
        );
    }

    // one key on his shelf: which (Crates.Kind ordinal), its price for this player (nuggets, through NpcPricing), how
    // many they have, whether they may buy it yet; if not: its mission ("Breach: Defeat 3 ravagers and 3 evokers"), how
    // far along ("Ravagers 1/3  Evokers 0/3"; `done` of `goal` kills in all, for its bar), and whether it can be reported in now
    public record Offer(int kind, long price, int have, boolean unlocked, String task, String status, int done, int goal, boolean ready) {
        static final StreamCodec<RegistryFriendlyByteBuf, Offer> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Offer::kind,
            ByteBufCodecs.VAR_LONG, Offer::price,
            ByteBufCodecs.VAR_INT, Offer::have,
            ByteBufCodecs.BOOL, Offer::unlocked,
            ByteBufCodecs.STRING_UTF8, Offer::task,
            ByteBufCodecs.STRING_UTF8, Offer::status,
            ByteBufCodecs.VAR_INT, Offer::done,
            ByteBufCodecs.VAR_INT, Offer::goal,
            ByteBufCodecs.BOOL, Offer::ready,
            Offer::new
        );
    }

    // how much gold they carry, and his keys
    public record Shop(long carried, List<Offer> offers) {
        static final StreamCodec<RegistryFriendlyByteBuf, Shop> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, Shop::carried,
            Offer.STREAM_CODEC.apply(ByteBufCodecs.list()), Shop::offers,
            Shop::new
        );
    }

    public static final Type<PhoenixPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "phoenix"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PhoenixPacket> STREAM_CODEC = StreamCodec.composite(
        Mission.STREAM_CODEC, PhoenixPacket::mission,
        ByteBufCodecs.BOOL, PhoenixPacket::shopOpen,
        Shop.STREAM_CODEC, PhoenixPacket::shop,
        PhoenixPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
