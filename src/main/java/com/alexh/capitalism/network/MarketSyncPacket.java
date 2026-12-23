package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

// Server -> client: what the phone's market tabs show (datacenter/Markets.sync, client/ClientPhoneData): Bitcoin's price
// now and at today's open (0: dead), today's steps (the chart), whether the market's open, the last headline; the
// Bitcoin this player holds and what they paid; today's AI pitches and this player's startups; the E-Wallet gold they
// can spend.
public record MarketSyncPacket(double price, double open, List<Float> points, boolean marketOpen, String btcNews,
                               double coins, long cost, List<PitchEntry> pitches, List<RunEntry> runs, long spendable) implements CustomPacketPayload {

    public static final int MAX_RUNS = 16;

    // a startup asking for money: its name, its line, its % of success (0 to 1), what it pays for each length
    // (Markets.RUN_NIGHTS)
    public record PitchEntry(String name, String tagline, float chance, List<Float> mults) {
    }

    // a startup they funded: its name, what was put in (nuggets), its % of success now, what it pays if it makes it,
    // its length and nights left, its last night's news and how its odds moved
    public record RunEntry(String name, long stake, float chance, float mult, int nights, int left, String news, float moved) {
    }

    public static final Type<MarketSyncPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "market_sync"));
    public static final StreamCodec<FriendlyByteBuf, MarketSyncPacket> STREAM_CODEC = StreamCodec.ofMember(MarketSyncPacket::write, MarketSyncPacket::read);

    private void write(FriendlyByteBuf buf) {
        buf.writeDouble(this.price);
        buf.writeDouble(this.open);
        buf.writeVarInt(Math.min(this.points.size(), 64));
        for (int i = Math.max(0, this.points.size() - 64); i < this.points.size(); i++) buf.writeFloat(this.points.get(i));
        buf.writeBoolean(this.marketOpen);
        buf.writeUtf(this.btcNews, 256);
        buf.writeDouble(this.coins);
        buf.writeVarLong(this.cost);
        buf.writeVarInt(Math.min(this.pitches.size(), 8));
        for (int i = 0; i < Math.min(this.pitches.size(), 8); i++) {
            PitchEntry p = this.pitches.get(i);
            buf.writeUtf(p.name(), 64);
            buf.writeUtf(p.tagline(), 128);
            buf.writeFloat(p.chance());
            buf.writeVarInt(Math.min(p.mults().size(), 8));
            for (int k = 0; k < Math.min(p.mults().size(), 8); k++) buf.writeFloat(p.mults().get(k));
        }
        buf.writeVarInt(Math.min(this.runs.size(), MAX_RUNS));
        for (int i = 0; i < Math.min(this.runs.size(), MAX_RUNS); i++) {
            RunEntry r = this.runs.get(i);
            buf.writeUtf(r.name(), 64);
            buf.writeVarLong(r.stake());
            buf.writeFloat(r.chance());
            buf.writeFloat(r.mult());
            buf.writeVarInt(r.nights());
            buf.writeVarInt(r.left());
            buf.writeUtf(r.news(), 256);
            buf.writeFloat(r.moved());
        }
        buf.writeVarLong(this.spendable);
    }

    private static MarketSyncPacket read(FriendlyByteBuf buf) {
        double price = buf.readDouble();
        double open = buf.readDouble();
        int n = Math.min(buf.readVarInt(), 64);
        List<Float> points = new ArrayList<>();
        for (int i = 0; i < n; i++) points.add(buf.readFloat());
        boolean marketOpen = buf.readBoolean();
        String btcNews = buf.readUtf(256);
        double coins = buf.readDouble();
        long cost = buf.readVarLong();
        int p = Math.min(buf.readVarInt(), 8);
        List<PitchEntry> pitches = new ArrayList<>();
        for (int i = 0; i < p; i++) {
            String name = buf.readUtf(64), tagline = buf.readUtf(128);
            float chance = buf.readFloat();
            int m = Math.min(buf.readVarInt(), 8);
            List<Float> mults = new ArrayList<>();
            for (int k = 0; k < m; k++) mults.add(buf.readFloat());
            pitches.add(new PitchEntry(name, tagline, chance, mults));
        }
        int r = Math.min(buf.readVarInt(), MAX_RUNS);
        List<RunEntry> runs = new ArrayList<>();
        for (int i = 0; i < r; i++) {
            runs.add(new RunEntry(buf.readUtf(64), buf.readVarLong(), buf.readFloat(), buf.readFloat(), buf.readVarInt(), buf.readVarInt(),
                buf.readUtf(256), buf.readFloat()));
        }
        long spendable = buf.readVarLong();
        return new MarketSyncPacket(price, open, points, marketOpen, btcNews, coins, cost, pitches, runs, spendable);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
