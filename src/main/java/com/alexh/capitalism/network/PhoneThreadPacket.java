package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.UUID;

// Server -> client: one conversation, oldest first, for the phone's Messages app (client/PhoneScreen). mine: this
// player sent it; kind: PhoneData.TEXT or a call note (MISSED / ENDED / DECLINED).
public record PhoneThreadPacket(UUID other, List<Line> lines) implements CustomPacketPayload {

    public record Line(boolean mine, String text, long time, int kind) {
        static final StreamCodec<ByteBuf, Line> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, Line::mine,
            ByteBufCodecs.STRING_UTF8, Line::text,
            ByteBufCodecs.VAR_LONG, Line::time,
            ByteBufCodecs.VAR_INT, Line::kind,
            Line::new
        );
    }

    public static final Type<PhoneThreadPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "phone_thread"));
    public static final StreamCodec<ByteBuf, PhoneThreadPacket> STREAM_CODEC = StreamCodec.composite(
        UUIDUtil.STREAM_CODEC, PhoneThreadPacket::other,
        Line.STREAM_CODEC.apply(ByteBufCodecs.list()), PhoneThreadPacket::lines,
        PhoneThreadPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
