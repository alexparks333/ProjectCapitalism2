package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;

// Server -> client: what the Ol' Mayor's screen shows this player (client/OlMayorScreen, town/OlMayorQuest): which
// chapter they're on (`chapter` == `total`: the story's done), this chapter's title, what he says, the task, what it
// needs (have / need), its reward, whether it can be handed in now, and what kind of task it is (DELIVER, HUNT, or
// PAY + the gold: the button's words).
public record OlMayorPacket(int chapter, int total, String title, List<String> story, String task,
                            List<Need> needs, int reward, boolean ready, int kind) implements CustomPacketPayload {

    public static final int DELIVER = 0;
    public static final int HUNT = 1;
    public static final int PAY = 2;

    public record Need(String what, long have, long need) {
        static final StreamCodec<RegistryFriendlyByteBuf, Need> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, Need::what,
            ByteBufCodecs.VAR_LONG, Need::have,
            ByteBufCodecs.VAR_LONG, Need::need,
            Need::new
        );
    }

    public static final Type<OlMayorPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "ol_mayor"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OlMayorPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, OlMayorPacket::chapter,
        ByteBufCodecs.VAR_INT, OlMayorPacket::total,
        ByteBufCodecs.STRING_UTF8, OlMayorPacket::title,
        ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), OlMayorPacket::story,
        ByteBufCodecs.STRING_UTF8, OlMayorPacket::task,
        Need.STREAM_CODEC.apply(ByteBufCodecs.list()), OlMayorPacket::needs,
        ByteBufCodecs.VAR_INT, OlMayorPacket::reward,
        ByteBufCodecs.BOOL, OlMayorPacket::ready,
        ByteBufCodecs.VAR_INT, OlMayorPacket::kind,
        OlMayorPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
