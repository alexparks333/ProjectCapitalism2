package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

// Server -> client: the years the calendar skips, so the game started in Year 1 (calendar/Calendar.yearBase, set by
// core/WorldStart.start). Sent on login and when the game starts.
public record CalendarYearPacket(int yearBase) implements CustomPacketPayload {

    public static final Type<CalendarYearPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "calendar_year"));
    public static final StreamCodec<ByteBuf, CalendarYearPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, CalendarYearPacket::yearBase, CalendarYearPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
