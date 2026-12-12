package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

// Client -> server, from a roulette table's screen (client/RouletteScreen): lay a chip of `gold` on bet `bet`
// (friendsville/Roulette: 0-36 a number, then the outside bets), take that much back off, clear all of theirs, lay last
// round's bets again, or close the screen. The server checks everything (Roulette.act).
public record RouletteActionPacket(int action, int bet, int gold) implements CustomPacketPayload {

    public static final int LAY = 0, TAKE = 1, CLEAR = 2, REBET = 3, LEAVE = 4;

    public static final Type<RouletteActionPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "roulette_action"));
    public static final StreamCodec<ByteBuf, RouletteActionPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, RouletteActionPacket::action,
        ByteBufCodecs.VAR_INT, RouletteActionPacket::bet,
        ByteBufCodecs.VAR_INT, RouletteActionPacket::gold,
        RouletteActionPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
