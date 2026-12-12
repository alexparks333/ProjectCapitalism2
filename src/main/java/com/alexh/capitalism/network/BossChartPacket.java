package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;

// Server -> client: the Boss Chart (town/BossChart): the bosses the server has beaten, and who felled each first ("" if
// nobody in particular). Sent on joining and whenever it changes; client/BossChartRenderer draws from it.
public record BossChartPacket(List<String> ids, List<String> by) implements CustomPacketPayload {

    public static final Type<BossChartPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "boss_chart"));
    public static final StreamCodec<ByteBuf, BossChartPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), BossChartPacket::ids,
        ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), BossChartPacket::by,
        BossChartPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
