package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;

// Server -> client: what the phone's E-Wallet shows (datacenter/DataCenters.sync, client/ClientPhoneData): the
// balance (nuggets), what of it they can take out now (not frozen, not waiting), market cash waiting for room in their data centers, the gold they carry, and each core they have
// gold in (where, how much, whether it's still there, whether it's frozen: its racks too hot).
public record EWalletSyncPacket(long total, long available, long waiting, long carried, List<Entry> cores) implements CustomPacketPayload {

    public record Entry(String where, long nuggets, boolean running, boolean frozen) {
        public static final StreamCodec<ByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(128), Entry::where,
            ByteBufCodecs.VAR_LONG, Entry::nuggets,
            ByteBufCodecs.BOOL, Entry::running,
            ByteBufCodecs.BOOL, Entry::frozen,
            Entry::new
        );
    }

    public static final Type<EWalletSyncPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "ewallet_sync"));
    public static final StreamCodec<ByteBuf, EWalletSyncPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_LONG, EWalletSyncPacket::total,
        ByteBufCodecs.VAR_LONG, EWalletSyncPacket::available,
        ByteBufCodecs.VAR_LONG, EWalletSyncPacket::waiting,
        ByteBufCodecs.VAR_LONG, EWalletSyncPacket::carried,
        Entry.STREAM_CODEC.apply(ByteBufCodecs.list(64)), EWalletSyncPacket::cores,
        EWalletSyncPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
