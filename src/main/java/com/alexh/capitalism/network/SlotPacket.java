package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;

// Server -> client: a slot machine's screen (client/SlotScreen, friendsville/SlotMachine). The jackpot now (nuggets),
// the gold they carry, and when `spun` the reels' three symbols (SlotMachine.SYMBOLS), what they won (nuggets) and
// whether it was the jackpot: the screen spins to them, then shows the win.
public record SlotPacket(long jackpot, long carried, boolean spun, List<Integer> reels, long won, boolean jackpotHit) implements CustomPacketPayload {

    public static final Type<SlotPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "slot"));
    public static final StreamCodec<ByteBuf, SlotPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_LONG, SlotPacket::jackpot,
        ByteBufCodecs.VAR_LONG, SlotPacket::carried,
        ByteBufCodecs.BOOL, SlotPacket::spun,
        ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(3)), SlotPacket::reels,
        ByteBufCodecs.VAR_LONG, SlotPacket::won,
        ByteBufCodecs.BOOL, SlotPacket::jackpotHit,
        SlotPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
