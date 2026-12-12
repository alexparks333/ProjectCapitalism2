package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.casino.CasinoRefunds;
import com.alexh.capitalism.core.ModBlocks;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.network.RouletteActionPacket;
import com.alexh.capitalism.network.RoulettePacket;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// The Lucky Shell's roulette tables (Friendsville.md > The roulette table): European roulette, one zero, 37 pockets,
// played TOGETHER: everyone at a table bets on the same spin. A table's round:
//  WAITING  nobody has bet yet. The first chip down starts the round.
//  BETTING  BET_TICKS (20 s) to lay chips (1, 5, 10 or 25 gold; up to MAX_TOTAL gold each). The gold is taken as each
//           chip goes down, and handed back if it's taken off.
//  SPINNING no more bets: the server has picked the pocket; every screen at the table rolls the ball to it.
//  RESULT   everyone's paid (now, or at their next login if they've gone: CasinoRefunds), the number shows; then it
//           starts again, WAITING. Last round's bets can be laid again with one click (REBET).
// Pays as in a real casino: a number 35 to 1, a dozen or a column 2 to 1, red/black, odd/even, 1-18/19-36 1 to 1; the
// zero loses every outside bet. About 97.3% comes back over time. The tables live in memory (`TABLES`), each by its
// main block; a table that's taken away, or the server stopping, hands every open bet back.
// Gambling isn't an NPC shop: nothing here goes through NpcPricing.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class Roulette {

    // the bets, by id: 0-36 a single number, then the outside bets
    public static final int RED = 37, BLACK = 38, ODD = 39, EVEN = 40, LOW = 41, HIGH = 42, DOZEN_1 = 43, COLUMN_1 = 46, BET_KINDS = 49;
    // the wheel's pockets, clockwise from the zero (the screen's wheel texture: tools/make_roulette.ps1)
    public static final List<Integer> WHEEL = List.of(0, 32, 15, 19, 4, 21, 2, 25, 17, 34, 6, 27, 13, 36, 11, 30, 8, 23, 10, 5, 24,
        16, 33, 1, 20, 14, 31, 9, 22, 18, 29, 7, 28, 12, 35, 3, 26);
    private static final Set<Integer> REDS = Set.of(1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36);
    public static final List<Integer> CHIPS = List.of(1, 5, 10, 25);
    public static final int MAX_TOTAL = 100;
    public static final int WAITING = 0, BETTING = 1, SPINNING = 2, RESULT = 3;
    // the screen's ball takes at most about 6.6 s (client/RouletteScreen): the spin phase is a little longer
    static final int BET_TICKS = 400, SPIN_TICKS = 140, RESULT_TICKS = 120;
    // how near a player must be to play at a table, and to keep watching it
    static final double REACH = 8;
    // a single number won on this many gold (or more) is told to the server
    static final int ANNOUNCE_GOLD = 5;

    private record Key(ResourceKey<Level> dimension, BlockPos pos) {
    }

    private static final class Table {
        final Key key;
        int phase = WAITING;
        int phaseStart;
        int round;
        int number = -1;
        int ballStart;
        // everyone's bets this round: player -> bet id -> gold
        final Map<UUID, LinkedHashMap<Integer, Integer>> bets = new LinkedHashMap<>();
        final Map<UUID, String> names = new HashMap<>();
        final Map<UUID, Long> won = new HashMap<>();
        final Set<UUID> viewers = new HashSet<>();

        Table(Key key) {
            this.key = key;
        }

        int totalOf(UUID player) {
            int sum = 0;
            for (int g : this.bets.getOrDefault(player, new LinkedHashMap<>()).values()) sum += g;
            return sum;
        }
    }

    private static final Map<Key, Table> TABLES = new HashMap<>();
    // the last results at each table (newest first), kept while the server runs
    private static final Map<Key, Deque<Integer>> RECENT = new HashMap<>();
    // which table each player has open
    private static final Map<UUID, Key> VIEWING = new HashMap<>();
    // each player's last round of bets, for REBET
    private static final Map<UUID, Map<Integer, Integer>> LAST_BETS = new HashMap<>();

    private Roulette() {
    }

    public static boolean red(int number) {
        return REDS.contains(number);
    }

    // does bet `id` win when the ball lands on `number`
    public static boolean wins(int id, int number) {
        if (id <= 36) return id == number;
        if (number == 0) return false;
        return switch (id) {
            case RED -> red(number);
            case BLACK -> !red(number);
            case ODD -> number % 2 == 1;
            case EVEN -> number % 2 == 0;
            case LOW -> number <= 18;
            case HIGH -> number >= 19;
            case DOZEN_1, DOZEN_1 + 1, DOZEN_1 + 2 -> (number - 1) / 12 == id - DOZEN_1;
            case COLUMN_1, COLUMN_1 + 1, COLUMN_1 + 2 -> (number - 1) % 3 == id - COLUMN_1;
            default -> false;
        };
    }

    // what a winning bet hands back, stake included, as a multiple of the stake
    public static int returns(int id) {
        if (id <= 36) return 36;
        if (id >= DOZEN_1) return 3;
        return 2;
    }

    // one player's bets on `number`: what comes back (nuggets)
    public static long payout(Map<Integer, Integer> bets, int number) {
        long back = 0;
        for (Map.Entry<Integer, Integer> e : bets.entrySet()) {
            if (wins(e.getKey(), number)) back += GoldMoney.fromGold(e.getValue()) * returns(e.getKey());
        }
        return back;
    }

    // ── opening, betting ────────────────────────────────────────────────────

    // From the block: `main` is the table's main block (RouletteTableBlock.main).
    public static void open(ServerPlayer player, BlockPos main) {
        Key key = new Key(player.level().dimension(), main.immutable());
        Table table = TABLES.computeIfAbsent(key, k -> {
            Table t = new Table(k);
            t.phaseStart = player.level().getServer().getTickCount();
            return t;
        });
        Key before = VIEWING.put(player.getUUID(), key);
        if (before != null && !before.equals(key)) {
            Table old = TABLES.get(before);
            if (old != null) old.viewers.remove(player.getUUID());
        }
        table.viewers.add(player.getUUID());
        send(player, table);
    }

    public static void act(ServerPlayer player, RouletteActionPacket packet) {
        Key key = VIEWING.get(player.getUUID());
        Table table = key == null ? null : TABLES.get(key);
        if (table == null) return;
        if (packet.action() == RouletteActionPacket.LEAVE) {
            table.viewers.remove(player.getUUID());
            VIEWING.remove(player.getUUID());
            return;
        }
        if (!near(player, table)) {
            send(player, table);
            return;
        }
        boolean open = table.phase == WAITING || table.phase == BETTING;
        UUID id = player.getUUID();
        switch (packet.action()) {
            case RouletteActionPacket.LAY -> {
                if (open && packet.bet() >= 0 && packet.bet() < BET_KINDS && CHIPS.contains(packet.gold())) lay(player, table, packet.bet(), packet.gold());
            }
            case RouletteActionPacket.TAKE -> {
                LinkedHashMap<Integer, Integer> mine = table.bets.get(id);
                if (open && mine != null && mine.containsKey(packet.bet()) && packet.gold() > 0) {
                    int had = mine.get(packet.bet());
                    int back = Math.min(had, packet.gold());
                    if (had - back > 0) mine.put(packet.bet(), had - back);
                    else mine.remove(packet.bet());
                    if (mine.isEmpty()) table.bets.remove(id);
                    GoldMoney.give(player, GoldMoney.fromGold(back));
                }
            }
            case RouletteActionPacket.CLEAR -> {
                LinkedHashMap<Integer, Integer> mine = table.bets.get(id);
                if (open && mine != null) {
                    GoldMoney.give(player, GoldMoney.fromGold(table.totalOf(id)));
                    table.bets.remove(id);
                }
            }
            case RouletteActionPacket.REBET -> {
                Map<Integer, Integer> last = LAST_BETS.get(id);
                if (open && last != null) {
                    int cost = 0;
                    for (int g : last.values()) cost += g;
                    if (table.totalOf(id) + cost > MAX_TOTAL) {
                        player.sendSystemMessage(Component.literal("🎡 That's over the table limit of " + MAX_TOTAL + " gold a spin.").withStyle(ChatFormatting.RED));
                    } else if (GoldMoney.carried(player) < GoldMoney.fromGold(cost)) {
                        player.sendSystemMessage(Component.literal("🎡 You need " + cost + " gold on you to bet the same again.").withStyle(ChatFormatting.RED));
                    } else {
                        for (Map.Entry<Integer, Integer> e : last.entrySet()) lay(player, table, e.getKey(), e.getValue());
                    }
                }
            }
            default -> {
            }
        }
        broadcast(player.level().getServer(), table);
    }

    private static void lay(ServerPlayer player, Table table, int bet, int gold) {
        UUID id = player.getUUID();
        if (table.totalOf(id) + gold > MAX_TOTAL) {
            player.sendSystemMessage(Component.literal("🎡 The table limit is " + MAX_TOTAL + " gold a spin.").withStyle(ChatFormatting.RED));
            return;
        }
        if (!GoldMoney.take(player, GoldMoney.fromGold(gold))) {
            player.sendSystemMessage(Component.literal("🎡 You need " + gold + " gold on you for that chip.").withStyle(ChatFormatting.RED));
            return;
        }
        table.bets.computeIfAbsent(id, k -> new LinkedHashMap<>()).merge(bet, gold, Integer::sum);
        table.names.put(id, player.getGameProfile().name());
        if (table.phase == WAITING) {
            table.phase = BETTING;
            table.phaseStart = player.level().getServer().getTickCount();
        }
    }

    private static boolean near(ServerPlayer player, Table table) {
        return player.level().dimension() == table.key.dimension()
            && player.position().distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(table.key.pos())) <= REACH * REACH;
    }

    // ── the round ───────────────────────────────────────────────────────────

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (TABLES.isEmpty()) return;
        MinecraftServer server = event.getServer();
        int now = server.getTickCount();
        for (Iterator<Table> it = TABLES.values().iterator(); it.hasNext(); ) {
            Table table = it.next();
            ServerLevel level = server.getLevel(table.key.dimension());
            // the table's gone: every open bet back
            if (level == null || (level.isLoaded(table.key.pos()) && !level.getBlockState(table.key.pos()).is(ModBlocks.ROULETTE_TABLE.get()))) {
                if (table.phase != RESULT) refundAll(server, table);
                for (UUID v : table.viewers) VIEWING.remove(v);
                it.remove();
                continue;
            }
            // watchers who left, logged off or walked away
            if (now % 20 == 0) {
                table.viewers.removeIf(v -> {
                    ServerPlayer p = server.getPlayerList().getPlayer(v);
                    boolean gone = p == null || !near(p, table) || !table.key.equals(VIEWING.get(v));
                    if (gone && p != null && table.key.equals(VIEWING.get(v))) VIEWING.remove(v);
                    return gone;
                });
            }
            int elapsed = now - table.phaseStart;
            if (table.phase == BETTING && elapsed >= BET_TICKS) {
                if (table.bets.isEmpty()) {
                    table.phase = WAITING;
                } else {
                    table.phase = SPINNING;
                    table.round++;
                    table.number = level.getRandom().nextInt(37);
                    table.ballStart = level.getRandom().nextInt(37);
                    level.playSound(null, table.key.pos(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.BLOCKS, 0.6F, 1.6F);
                }
                table.phaseStart = now;
                broadcast(server, table);
            } else if (table.phase == SPINNING && elapsed >= SPIN_TICKS) {
                settle(server, level, table);
                table.phase = RESULT;
                table.phaseStart = now;
                broadcast(server, table);
            } else if (table.phase == RESULT && elapsed >= RESULT_TICKS) {
                table.phase = WAITING;
                table.phaseStart = now;
                table.bets.clear();
                table.won.clear();
                table.number = -1;
                broadcast(server, table);
            } else if (table.phase == WAITING && table.viewers.isEmpty() && table.bets.isEmpty()) {
                // nobody here and nothing on it: forget it until someone opens it again
                it.remove();
            }
        }
    }

    private static void settle(MinecraftServer server, ServerLevel level, Table table) {
        int n = table.number;
        Deque<Integer> recent = RECENT.computeIfAbsent(table.key, k -> new ArrayDeque<>());
        recent.addFirst(n);
        while (recent.size() > 12) recent.removeLast();
        for (Map.Entry<UUID, LinkedHashMap<Integer, Integer>> e : table.bets.entrySet()) {
            UUID who = e.getKey();
            long won = payout(e.getValue(), n);
            table.won.put(who, won);
            LAST_BETS.put(who, new LinkedHashMap<>(e.getValue()));
            if (won > 0) {
                ServerPlayer p = server.getPlayerList().getPlayer(who);
                if (p != null) GoldMoney.give(p, won);
                else CasinoRefunds.pay(server, who, won);
            }
            Integer straight = e.getValue().get(n);
            if (straight != null && straight >= ANNOUNCE_GOLD) {
                com.alexh.capitalism.core.Notices.broadcast(server, com.alexh.capitalism.core.Notices.Kind.CASINO, Component.literal("🎡 " + table.names.getOrDefault(who, "Someone")
                    + " hit " + n + " straight up at the Lucky Shell's roulette table for " + GoldMoney.format(won) + "!")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
            }
        }
        level.playSound(null, table.key.pos(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.7F, 1.2F);
    }

    private static void refundAll(MinecraftServer server, Table table) {
        for (UUID who : table.bets.keySet()) {
            long back = GoldMoney.fromGold(table.totalOf(who));
            ServerPlayer p = server.getPlayerList().getPlayer(who);
            if (p != null) {
                GoldMoney.give(p, back);
                p.sendSystemMessage(Component.literal("🎡 The roulette table closed: your " + GoldMoney.format(back) + " of bets are back.").withStyle(ChatFormatting.YELLOW));
            } else {
                CasinoRefunds.pay(server, who, back);
            }
        }
        table.bets.clear();
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        for (Table table : TABLES.values()) if (table.phase != RESULT) refundAll(event.getServer(), table);
        TABLES.clear();
        VIEWING.clear();
    }

    // ── to the screens ──────────────────────────────────────────────────────

    private static void broadcast(MinecraftServer server, Table table) {
        for (UUID v : table.viewers) {
            ServerPlayer p = server.getPlayerList().getPlayer(v);
            if (p != null) send(p, table);
        }
    }

    private static void send(ServerPlayer player, Table table) {
        int elapsed = player.level().getServer().getTickCount() - table.phaseStart;
        int ms = switch (table.phase) {
            case BETTING -> Math.max(0, BET_TICKS - elapsed) * 50;
            case SPINNING, RESULT -> elapsed * 50;
            default -> 0;
        };
        boolean known = table.phase == SPINNING || table.phase == RESULT;
        List<Integer> mine = new ArrayList<>();
        table.bets.getOrDefault(player.getUUID(), new LinkedHashMap<>()).forEach((k, g) -> {
            mine.add(k);
            mine.add(g);
        });
        Map<Integer, Integer> sums = new LinkedHashMap<>();
        for (Map<Integer, Integer> b : table.bets.values()) b.forEach((k, g) -> sums.merge(k, g, Integer::sum));
        List<Integer> all = new ArrayList<>();
        sums.forEach((k, g) -> {
            all.add(k);
            all.add(g);
        });
        List<String> players = new ArrayList<>();
        for (UUID who : table.bets.keySet()) players.add(table.names.getOrDefault(who, "?"));
        // (the number only goes in the history once the spin's over, so it never gives the ball away)
        List<Integer> recent = new ArrayList<>(RECENT.getOrDefault(table.key, new ArrayDeque<>()));
        PacketDistributor.sendToPlayer(player, new RoulettePacket(player.level().getServer().getTickCount() * 50L, table.phase, ms, table.round, known ? table.number : -1, table.ballStart,
            mine, all, players, GoldMoney.carried(player), table.phase == RESULT ? table.won.getOrDefault(player.getUUID(), 0L) : 0L,
            table.phase == RESULT && table.bets.containsKey(player.getUUID()), recent));
    }
}
