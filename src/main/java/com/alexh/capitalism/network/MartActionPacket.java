package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

// Client -> server, from the Friendly Mart's screen (client/MartScreen): buy ware `index` from the list for calendar day
// `day` (MartPacket.day: if the day's turned over, the server shows the new list instead). The server checks
// everything, and that they're near Daisy (friendsville/IslandMart.handle).
public record MartActionPacket(int index, long day) implements CustomPacketPayload {

    public static final Type<MartActionPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "island_mart_action"));
    public static final StreamCodec<ByteBuf, MartActionPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, MartActionPacket::index,
        ByteBufCodecs.VAR_LONG, MartActionPacket::day,
        MartActionPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
