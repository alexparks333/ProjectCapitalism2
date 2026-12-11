package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

// Client -> server, from the Order Board's screen (client/OrderBoardScreen): fill order `index`. The server checks
// everything, and that they're at a board (orders/OrderBoardBlock.near).
public record OrderBoardActionPacket(int index) implements CustomPacketPayload {

    public static final Type<OrderBoardActionPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "order_board_action"));
    public static final StreamCodec<ByteBuf, OrderBoardActionPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, OrderBoardActionPacket::index,
        OrderBoardActionPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
