package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

// Server -> client: a roulette table's round, for its screen (client/RouletteScreen, friendsville/Roulette).
//  clock     the server's clock (its tick count x 50, ms): every screen at a table runs its wheel and ball on it
//  phase     Roulette.WAITING / BETTING / SPINNING / RESULT
//  ms        BETTING: ms until bets close; SPINNING, RESULT: ms since the spin started (the ball's clock)
//  round     which spin this is (the screen rolls each spin once)
//  number    where the ball lands (SPINNING and RESULT; else -1); ballStart: the pocket it's thrown from
//  mine      this player's bets (pairs: bet id, gold); all: everyone's together (pairs)
//  players   who has bets on this round; carried: the gold they carry
//  won       what this player got back (RESULT; nuggets); played: whether they had bets on it
//  recent    the table's last results, newest first
public record RoulettePacket(long clock, int phase, int ms, int round, int number, int ballStart, List<Integer> mine, List<Integer> all,
                             List<String> players, long carried, long won, boolean played, List<Integer> recent) implements CustomPacketPayload {

    public static final Type<RoulettePacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "roulette"));
    public static final StreamCodec<FriendlyByteBuf, RoulettePacket> STREAM_CODEC = StreamCodec.of(RoulettePacket::write, RoulettePacket::read);

    private static void write(FriendlyByteBuf buf, RoulettePacket p) {
        buf.writeVarLong(p.clock);
        buf.writeVarInt(p.phase);
        buf.writeVarInt(p.ms);
        buf.writeVarInt(p.round);
        buf.writeVarInt(p.number + 1);
        buf.writeVarInt(p.ballStart);
        ints(buf, p.mine);
        ints(buf, p.all);
        buf.writeVarInt(p.players.size());
        for (String s : p.players) buf.writeUtf(s, 64);
        buf.writeVarLong(p.carried);
        buf.writeVarLong(p.won);
        buf.writeBoolean(p.played);
        ints(buf, p.recent);
    }

    private static RoulettePacket read(FriendlyByteBuf buf) {
        long clock = buf.readVarLong();
        int phase = buf.readVarInt(), ms = buf.readVarInt(), round = buf.readVarInt(), number = buf.readVarInt() - 1, ballStart = buf.readVarInt();
        List<Integer> mine = ints(buf), all = ints(buf);
        int n = Math.min(buf.readVarInt(), 64);
        List<String> players = new ArrayList<>();
        for (int i = 0; i < n; i++) players.add(buf.readUtf(64));
        long carried = buf.readVarLong(), won = buf.readVarLong();
        boolean played = buf.readBoolean();
        return new RoulettePacket(clock, phase, ms, round, number, ballStart, mine, all, players, carried, won, played, ints(buf));
    }

    private static void ints(FriendlyByteBuf buf, List<Integer> list) {
        buf.writeVarInt(list.size());
        for (int v : list) buf.writeVarInt(v);
    }

    private static List<Integer> ints(FriendlyByteBuf buf) {
        int n = Math.min(buf.readVarInt(), 256);
        List<Integer> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) list.add(buf.readVarInt());
        return list;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
