package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

// Client -> server, from a slot machine's screen (client/SlotScreen): spin for `bet` gold (1, 5 or 10). The server
// checks everything, and that they're at a slot machine (friendsville/SlotMachine.spin).
public record SlotActionPacket(int bet) implements CustomPacketPayload {

    public static final Type<SlotActionPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "slot_action"));
    public static final StreamCodec<ByteBuf, SlotActionPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, SlotActionPacket::bet,
        SlotActionPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
