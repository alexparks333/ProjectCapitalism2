package com.alexh.capitalism.orders;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.bounty.Standings;
import com.alexh.capitalism.calendar.Calendar;
import com.alexh.capitalism.core.CapitalismConfig;
import com.alexh.capitalism.core.ModAttachments;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.occupation.Job;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

// The Order Board (OrderBoard.md): Friendsville's orders, one board for the whole server, saved with the world.
//  - Every orderBoardDays calendar days a new batch: 10-16 orders, Big Orders included (the old ones come down, filled or not); 1-3 Big Orders
//    from a Friendsville shop on top when one is due (every orderBoardBigEvery orders filled, all told).
//  - An order is filled whole, by one player, first come first served; at most orderBoardMaxPerPlayer per player a batch.
//  - Kept: every player's orders filled, the gold they earned and who they helped (their Ledger; the Orders filled
//    Standings board), and the town's total (its Friendship with Friendsville).
@EventBusSubscriber(modid = Capitalism.MODID)
public class OrderBoard extends SavedData {

    public static final int MIN_ORDERS = 10;
    // (Big Orders included: the board holds 16)
    public static final int MAX_ORDERS = 16;
    // a Big Order pays this much more than its parts would
    public static final double BIG_BONUS = 1.5;
    // at most this many orders of one kind (crops, meals...) in a batch
    static final int PER_KIND = 2;

    public static final List<String> NAMES = List.of("Bob", "Phil", "Margaret", "Doris", "Earl", "Gus", "Mabel", "Otis", "Ruth", "Walt",
        "Edna", "Hank", "Irene", "Clyde", "Agnes", "Floyd", "Hazel", "Lloyd", "Myrtle", "Vern", "Opal", "Chester", "Bea", "Homer",
        "Pearl", "Rusty", "Dot", "Wendell", "Lou", "Marge");

    // the Friendship levels: orders filled, all told, for each
    public static final int[] LEVELS = {0, 10, 25, 55, 110, 200};
    public static final String[] LEVEL_NAMES = {"Strangers", "Neighbors", "Friends", "Good Friends", "Sister Towns", "Best Friends"};

    public record Line(String key, int count) {
        static final Codec<Line> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("key").forGetter(Line::key),
            Codec.INT.fieldOf("count").forGetter(Line::count)
        ).apply(i, Line::new));
    }

    // one order: who's asking and why (shop: a Big Order's Friendsville shop, "" for an everyday one), what, the pay in
    // nuggets, and who filled it (null: still open)
    public static final class Order {
        static final Codec<Order> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("requester").forGetter(o -> o.requester),
            Codec.STRING.optionalFieldOf("reason", "").forGetter(o -> o.reason),
            Codec.STRING.optionalFieldOf("shop", "").forGetter(o -> o.shop),
            Line.CODEC.listOf().fieldOf("lines").forGetter(o -> o.lines),
            Codec.LONG.fieldOf("pay").forGetter(o -> o.pay),
            UUIDUtil.CODEC.optionalFieldOf("filled_by").forGetter(o -> Optional.ofNullable(o.filledBy)),
            Codec.STRING.optionalFieldOf("filled_name", "").forGetter(o -> o.filledName)
        ).apply(i, (r, why, shop, lines, pay, by, name) -> new Order(r, why, shop, lines, pay, by.orElse(null), name)));

        public final String requester;
        public final String reason;
        public final String shop;
        public final List<Line> lines;
        public final long pay;
        @Nullable UUID filledBy;
        String filledName;

        Order(String requester, String reason, String shop, List<Line> lines, long pay, @Nullable UUID filledBy, String filledName) {
            this.requester = requester;
            this.reason = reason;
            this.shop = shop;
            this.lines = List.copyOf(lines);
            this.pay = pay;
            this.filledBy = filledBy;
            this.filledName = filledName;
        }

        public boolean big() {
            return !this.shop.isEmpty();
        }

        public boolean filled() {
            return this.filledBy != null;
        }

        public String filledName() {
            return this.filledName;
        }
    }

    // a player's Ledger: orders filled, gold earned (nuggets), and how many orders they filled for each requester
    public static final class Stats {
        static final Codec<Stats> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("name", "").forGetter(s -> s.name),
            Codec.INT.optionalFieldOf("filled", 0).forGetter(s -> s.filled),
            Codec.LONG.optionalFieldOf("gold", 0L).forGetter(s -> s.gold),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("customers", Map.of()).forGetter(s -> s.customers)
        ).apply(i, Stats::new));

        String name;
        public int filled;
        public long gold;
        final Map<String, Integer> customers = new HashMap<>();

        Stats(String name, int filled, long gold, Map<String, Integer> customers) {
            this.name = name;
            this.filled = filled;
            this.gold = gold;
            this.customers.putAll(customers);
        }

        // who they've helped most ("" for nobody yet)
        public String favorite() {
            String best = "";
            int most = 0;
            for (Map.Entry<String, Integer> e : this.customers.entrySet()) {
                if (e.getValue() > most || (e.getValue() == most && e.getKey().compareTo(best) < 0)) {
                    best = e.getKey();
                    most = e.getValue();
                }
            }
            return best;
        }
    }

    static final Codec<OrderBoard> CODEC = RecordCodecBuilder.create(i -> i.group(
        Order.CODEC.listOf().optionalFieldOf("orders", List.of()).forGetter(b -> b.orders),
        Codec.LONG.optionalFieldOf("batch_day", -1L).forGetter(b -> b.batchDay),
        Codec.INT.optionalFieldOf("filled_total", 0).forGetter(b -> b.filledTotal),
        Codec.INT.optionalFieldOf("big_due", 0).forGetter(b -> b.bigDue),
        Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT).optionalFieldOf("this_batch", Map.of()).forGetter(b -> b.thisBatch),
        Codec.unboundedMap(UUIDUtil.STRING_CODEC, Stats.CODEC).optionalFieldOf("stats", Map.of()).forGetter(b -> b.stats),
        Codec.BOOL.optionalFieldOf("announce", false).forGetter(b -> b.announce)
    ).apply(i, OrderBoard::new));

    static final SavedDataType<OrderBoard> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "order_board"), OrderBoard::new, CODEC);

    final List<Order> orders = new ArrayList<>();
    // the calendar day (days since the world began) this batch went up; -1: none yet
    long batchDay = -1;
    // orders filled, all told (the Friendship); Big Orders due in the next batch (1 every orderBoardBigEvery filled)
    int filledTotal;
    int bigDue;
    // orders each player filled from this batch
    final Map<UUID, Integer> thisBatch = new HashMap<>();
    final Map<UUID, Stats> stats = new HashMap<>();
    // a board stands somewhere (/admin npc orderboard): a new batch is announced in chat
    boolean announce;

    public OrderBoard() {
    }

    private OrderBoard(List<Order> orders, long batchDay, int filledTotal, int bigDue, Map<UUID, Integer> thisBatch, Map<UUID, Stats> stats, boolean announce) {
        this.orders.addAll(orders);
        this.batchDay = batchDay;
        this.filledTotal = filledTotal;
        this.bigDue = bigDue;
        this.thisBatch.putAll(thisBatch);
        this.stats.putAll(stats);
        this.announce = announce;
    }

    public static OrderBoard get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    public List<Order> orders() {
        return List.copyOf(this.orders);
    }

    public int filledTotal() {
        return this.filledTotal;
    }

    // Sets the town's orders filled straight to `n` (no level-up messages, no Big Orders): only for the dev command
    // /admin friendsville complete (friendsville/IslandLand)
    public void setFilledTotal(int n) {
        this.filledTotal = Math.max(0, n);
        this.setDirty();
    }

    public int bigDue() {
        return this.bigDue;
    }

    public long batchDay() {
        return this.batchDay;
    }

    public int filledThisBatch(UUID id) {
        return this.thisBatch.getOrDefault(id, 0);
    }

    public Stats stats(UUID id) {
        return this.stats.getOrDefault(id, new Stats("", 0, 0, Map.of()));
    }

    void setAnnounce(boolean on) {
        this.announce = on;
        this.setDirty();
    }

    // the Friendship level (0 Strangers .. 5 Best Friends) for so many orders filled
    public static int level(int filled) {
        int level = 0;
        for (int i = 0; i < LEVELS.length; i++) if (filled >= LEVELS[i]) level = i;
        return level;
    }

    // ── settings ──

    public static int days() {
        return CapitalismConfig.get(CapitalismConfig.ORDER_BOARD_DAYS);
    }

    public static int maxPerPlayer() {
        return CapitalismConfig.get(CapitalismConfig.ORDER_BOARD_MAX_PER_PLAYER);
    }

    public static int bigEvery() {
        return CapitalismConfig.get(CapitalismConfig.ORDER_BOARD_BIG_EVERY);
    }

    // ── a new batch ──

    // every job's things go up whether or not anyone with the job is on (anyJob is kept for callers; it changes nothing)
    private static boolean makeable(OrderCatalogue.Entry entry, MinecraftServer server, boolean anyJob) {
        return entry.real();
    }

    // an amount between min and max, in eights when it's big (32, 40, 48...)
    private static int amount(OrderCatalogue.Entry entry, RandomSource random) {
        int n = entry.min() + random.nextInt(entry.max() - entry.min() + 1);
        if (entry.min() >= 16) n = Math.max(entry.min(), n / 8 * 8);
        return n;
    }

    // Takes the old orders down and puts up a new batch: MIN_ORDERS-MAX_ORDERS everyday orders (at most PER_KIND of a
    // kind, never the same thing twice, every job's things), plus the Big Orders due; MAX_ORDERS in all. Each player's count for the batch starts over.
    public void newBatch(MinecraftServer server, RandomSource random, long day, boolean anyJob) {
        this.orders.clear();
        this.thisBatch.clear();
        Map<OrderCatalogue.Kind, List<OrderCatalogue.Entry>> byKind = new HashMap<>();
        for (OrderCatalogue.Entry e : OrderCatalogue.all()) {
            if (makeable(e, server, anyJob) && OrderCatalogue.pay(e, e.min()) > 0) byKind.computeIfAbsent(e.kind(), k -> new ArrayList<>()).add(e);
        }
        List<String> names = new ArrayList<>(NAMES);
        Set<String> used = new HashSet<>();
        Map<OrderCatalogue.Kind, Integer> kinds = new HashMap<>();
        int want = Math.min(MAX_ORDERS - Math.min(3, this.bigDue), MIN_ORDERS + random.nextInt(MAX_ORDERS - MIN_ORDERS + 1));
        for (int tries = 0; this.orders.size() < want && tries < 200; tries++) {
            List<OrderCatalogue.Kind> open = new ArrayList<>();
            for (OrderCatalogue.Kind k : byKind.keySet()) if (kinds.getOrDefault(k, 0) < PER_KIND) open.add(k);
            if (open.isEmpty()) break;
            open.sort(java.util.Comparator.comparingInt(Enum::ordinal));
            OrderCatalogue.Kind kind = open.get(random.nextInt(open.size()));
            List<OrderCatalogue.Entry> pool = byKind.get(kind);
            OrderCatalogue.Entry pick = pool.get(random.nextInt(pool.size()));
            if (!used.add(pick.key())) continue;
            int count = amount(pick, random);
            String name = names.isEmpty() ? "A neighbor" : names.remove(random.nextInt(names.size()));
            String reason = kind.reasons.get(random.nextInt(kind.reasons.size()));
            this.orders.add(new Order(name, reason, "", List.of(new Line(pick.key(), count)), OrderCatalogue.pay(pick, count), null, ""));
            kinds.merge(kind, 1, Integer::sum);
        }
        // the Big Orders: each from a Friendsville shop, 2-3 things of its trade at once, paying BIG_BONUS more
        int bigs = Math.min(3, this.bigDue);
        Set<String> shops = new HashSet<>();
        for (int b = 0, tries = 0; b < bigs && tries < 50; tries++) {
            List<OrderCatalogue.Kind> open = new ArrayList<>();
            for (Map.Entry<OrderCatalogue.Kind, List<OrderCatalogue.Entry>> e : byKind.entrySet()) {
                if (e.getValue().size() >= 2 && !shops.contains(e.getKey().shop)) open.add(e.getKey());
            }
            if (open.isEmpty()) break;
            open.sort(java.util.Comparator.comparingInt(Enum::ordinal));
            OrderCatalogue.Kind kind = open.get(random.nextInt(open.size()));
            List<OrderCatalogue.Entry> pool = new ArrayList<>(byKind.get(kind));
            int n = Math.min(pool.size(), 2 + random.nextInt(2));
            List<Line> lines = new ArrayList<>();
            long pay = 0;
            for (int i = 0; i < n; i++) {
                OrderCatalogue.Entry pick = pool.remove(random.nextInt(pool.size()));
                int count = amount(pick, random);
                lines.add(new Line(pick.key(), count));
                pay += OrderCatalogue.pay(pick, count);
            }
            shops.add(kind.shop);
            this.orders.add(new Order(kind.shop, "Big Order", kind.shop, lines, OrderCatalogue.wholeGold(pay * BIG_BONUS, 0), null, ""));
            b++;
        }
        this.bigDue = Math.max(0, this.bigDue - bigs);
        this.batchDay = day;
        this.setDirty();
        if (this.announce) {
            Component line = Component.literal("📮 A new batch of orders from Friendsville is up on the Order Board!"
                + (bigs > 0 ? " Including " + (bigs == 1 ? "a Big Order" : bigs + " Big Orders") + "!" : "")).withStyle(ChatFormatting.GOLD);
            com.alexh.capitalism.core.Notices.broadcast(server, com.alexh.capitalism.core.Notices.Kind.FRIENDSVILLE, line, false);
        }
    }

    // ── filling an order ──

    public enum Result { OK, NO_ORDER, ALREADY_FILLED, LIMIT, MISSING }

    // what this player has toward a line (XP: their level; gear: only undamaged)
    public static int has(ServerPlayer player, Line line) {
        if (line.key().equals(OrderCatalogue.XP)) return player.experienceLevel;
        OrderCatalogue.Entry entry = OrderCatalogue.byKey(line.key());
        Item item = entry == null ? null : entry.item();
        if (item == null) return 0;
        int n = 0;
        Inventory inv = player.getInventory();
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            ItemStack s = inv.getItem(i);
            if (counts(s, item)) n += s.getCount();
        }
        return n;
    }

    private static boolean counts(ItemStack stack, Item item) {
        return stack.is(item) && !(stack.isDamageableItem() && stack.isDamaged());
    }

    // Fills order `index` for this player: takes everything it asks for, pays its gold, marks it filled with their
    // name, and keeps their Ledger, the Standings and the town's Friendship. Every orderBoardBigEvery orders filled, all
    // told, a Big Order is due in the next batch.
    public Result fill(ServerPlayer player, int index) {
        if (index < 0 || index >= this.orders.size()) return Result.NO_ORDER;
        Order order = this.orders.get(index);
        if (order.filled()) return Result.ALREADY_FILLED;
        if (this.filledThisBatch(player.getUUID()) >= maxPerPlayer()) return Result.LIMIT;
        for (Line line : order.lines) if (has(player, line) < line.count()) return Result.MISSING;
        for (Line line : order.lines) take(player, line);
        GoldMoney.give(player, order.pay);
        // once the town is Best Friends with Friendsville, every order also earns a Friendship Token (spent at its Friendly Mart)
        boolean token = level(this.filledTotal) >= Friendsville.FERRY_LEVEL;
        if (token) com.alexh.capitalism.friendsville.IslandNpcs.give(player, new net.minecraft.world.item.ItemStack(com.alexh.capitalism.core.ModItems.FRIENDSHIP_TOKEN.get()));
        order.filledBy = player.getUUID();
        order.filledName = player.getGameProfile().name();
        this.thisBatch.merge(player.getUUID(), 1, Integer::sum);
        Stats s = this.stats.computeIfAbsent(player.getUUID(), id -> new Stats("", 0, 0, Map.of()));
        s.name = player.getGameProfile().name();
        s.filled++;
        s.gold += order.pay;
        s.customers.merge(order.requester, 1, Integer::sum);
        int before = level(this.filledTotal);
        this.filledTotal++;
        if (this.filledTotal % bigEvery() == 0) this.bigDue++;
        this.setDirty();
        Standings.get(player.level().getServer()).set(Standings.Category.ORDERS, player.getUUID(), s.name, s.filled,
            GoldMoney.toGold(s.gold), player.level().getGameTime());
        player.level().playSound(null, player.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 0.8F, 1.1F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6F, 0.8F);
        player.sendSystemMessage(Component.literal("📮 " + (order.big() ? order.shop + "'s Big Order" : order.requester + "'s order")
            + " is on its way to Friendsville! +" + GoldMoney.format(order.pay) + (token ? " and a Friendship Token" : "")).withStyle(ChatFormatting.GOLD));
        int after = level(this.filledTotal);
        if (after > before) {
            com.alexh.capitalism.core.Notices.broadcast(player.level().getServer(), com.alexh.capitalism.core.Notices.Kind.FRIENDSVILLE, Component.literal("🤝 Friendsville and our town are now "
                + LEVEL_NAMES[after] + "! (" + this.filledTotal + " orders filled)").withStyle(ChatFormatting.GREEN), false);
        }
        if (this.filledTotal % bigEvery() == 0) {
            com.alexh.capitalism.core.Notices.broadcast(player.level().getServer(), com.alexh.capitalism.core.Notices.Kind.FRIENDSVILLE, Component.literal("📦 " + this.filledTotal
                + " orders filled! Friendsville's shops will send a Big Order with the next batch.").withStyle(ChatFormatting.GOLD), false);
        }
        return Result.OK;
    }

    public static void take(ServerPlayer player, Line line) {
        if (line.key().equals(OrderCatalogue.XP)) {
            player.giveExperienceLevels(-line.count());
            return;
        }
        OrderCatalogue.Entry entry = OrderCatalogue.byKey(line.key());
        Item item = entry == null ? null : entry.item();
        if (item == null) return;
        int left = line.count();
        Inventory inv = player.getInventory();
        for (int i = 0; i < Inventory.INVENTORY_SIZE && left > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!counts(s, item)) continue;
            int n = Math.min(left, s.getCount());
            s.shrink(n);
            left -= n;
        }
        inv.setChanged();
    }

    // ── time ──

    // the calendar day it is (days since the world began)
    public static long today(MinecraftServer server) {
        return Math.floorDiv(Calendar.clock(server.overworld()), Calendar.DAY_TICKS);
    }

    // ticks until the next batch (real ones: a Blood Moon's slower night counted, Calendar.realTicks)
    public long ticksLeft(MinecraftServer server) {
        long next = (this.batchDay + days()) * Calendar.DAY_TICKS;
        return Calendar.realTicks(server.overworld(), Math.max(0, next - Calendar.clock(server.overworld())));
    }

    // a new batch when it's due (or there's never been one, or the calendar went back)
    void tick(MinecraftServer server) {
        long day = today(server);
        if (this.batchDay < 0 || day < this.batchDay || day - this.batchDay >= days()) {
            this.newBatch(server, server.overworld().getRandom(), day, false);
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 100 != 0) return;
        get(server).tick(server);
    }

    // The game's starting (core/WorldStart.start): everything from playtesting goes. The Friendship back to Strangers
    // (no orders filled, no Big Orders due), everyone's standings (orders filled, gold, customers) cleared, and the
    // batch on the board taken down: a fresh one goes up within 5 seconds (tick: there's none), on the start day.
    // Where boards stand (announce) is kept.
    public static void resetForStart(MinecraftServer server) {
        OrderBoard board = get(server);
        board.orders.clear();
        board.batchDay = -1;
        board.filledTotal = 0;
        board.bigDue = 0;
        board.thisBatch.clear();
        board.stats.clear();
        board.setDirty();
        // back to Strangers: the mainland ferries hide again until Best Friends
        FerryBoat.previewing = false;
        FerryBoat.hide(server);
    }

    // (admin) a new batch right now
    public void newBatchNow(MinecraftServer server) {
        this.newBatch(server, server.overworld().getRandom(), today(server), false);
    }
}
