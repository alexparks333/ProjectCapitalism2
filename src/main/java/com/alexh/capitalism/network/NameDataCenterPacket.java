package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

// Client -> server, from a Data Center Core's screen (client/DataCenterCoreScreen): name the core whose screen is open
// ("" = no name: back to where it is). The server checks it's whoever built it (datacenter/DataCenters.rename).
public record NameDataCenterPacket(String name) implements CustomPacketPayload {

    public static final Type<NameDataCenterPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "name_data_center"));
    public static final StreamCodec<ByteBuf, NameDataCenterPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.stringUtf8(com.alexh.capitalism.datacenter.DataCenters.MAX_NAME * 4), NameDataCenterPacket::name,
        NameDataCenterPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
