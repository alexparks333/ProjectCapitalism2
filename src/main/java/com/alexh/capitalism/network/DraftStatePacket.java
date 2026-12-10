package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

// Server -> client: the job gate (occupation/JobGate: no jobs before the game starts) as the job screen shows it. Per kind: the line to show
// ("" = none) and whether that column is out of reach for this player right now. And whether the game has started
// (core/WorldStart): the clock and calendar (client/ClockHud) stay hidden until it has.
public record DraftStatePacket(String essentialLine, boolean essentialLocked, String funLine, boolean funLocked, boolean started) implements CustomPacketPayload {

    public static final Type<DraftStatePacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "draft_state"));
    public static final StreamCodec<ByteBuf, DraftStatePacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.STRING_UTF8, DraftStatePacket::essentialLine,
        ByteBufCodecs.BOOL, DraftStatePacket::essentialLocked,
        ByteBufCodecs.STRING_UTF8, DraftStatePacket::funLine,
        ByteBufCodecs.BOOL, DraftStatePacket::funLocked,
        ByteBufCodecs.BOOL, DraftStatePacket::started,
        DraftStatePacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
