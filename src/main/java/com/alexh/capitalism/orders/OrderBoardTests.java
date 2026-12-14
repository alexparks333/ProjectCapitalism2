package com.alexh.capitalism.orders;

import com.alexh.capitalism.bounty.Standings;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.gametest.GameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// The Order Board (OrderBoard.md): every catalogue entry is a real thing with a price (at least 2x the Banker, never
// more than an NPC sells it for); a batch is 8-12 orders, nothing twice, at most 2 of a kind; Big Orders when due (2-3
// things from one Friendsville shop, paying 1.5x); filling takes exactly the items and pays, once, first come; damaged
// gear doesn't count; XP orders take levels; the per-player limit; every orderBoardBigEvery filled makes a Big Order due;
// the Orders filled standings; the board goes up as six blocks and comes down whole.
public final class OrderBoardTests {

    static {
        GameTests.register("order_board", OrderBoardTests::orders);
    }

    private OrderBoardTests() {
    }

    public static void init() {
    }

    private static int count(ServerPlayer p, Item item) {
        return p.getInventory().countItem(item);
    }

    private static void orders(GameTests.Checks c) {
        ServerLevel level = c.level();
        MinecraftServer server = level.getServer();
        OrderBoard board = OrderBoard.get(server);
        // (put the server's board back afterwards)
        List<OrderBoard.Order> keepOrders = new ArrayList<>(board.orders);
        long keepDay = board.batchDay;
        int keepTotal = board.filledTotal;
        int keepBig = board.bigDue;
        Map<java.util.UUID, Integer> keepBatch = new HashMap<>(board.thisBatch);
        boolean keepAnnounce = board.announce;
        board.announce = false;
        try {
            catalogue(c);
            batches(c, server, board);
            filling(c, server, board);
            blocks(c, level);
        } finally {
            board.orders.clear();
            board.orders.addAll(keepOrders);
            board.batchDay = keepDay;
            board.filledTotal = keepTotal;
            board.bigDue = keepBig;
            board.thisBatch.clear();
            board.thisBatch.putAll(keepBatch);
            board.announce = keepAnnounce;
            board.setDirty();
        }
    }

    // ── the catalogue ──
    private static void catalogue(GameTests.Checks c) {
        StringBuilder missing = new StringBuilder();
        StringBuilder unpriced = new StringBuilder();
        StringBuilder cheap = new StringBuilder();
        StringBuilder dear = new StringBuilder();
        Set<String> keys = new HashSet<>();
        for (OrderCatalogue.Entry e : OrderCatalogue.all()) {
            if (!keys.add(e.key())) missing.append(" twice:").append(e.key());
            if (!e.real()) {
                missing.append(' ').append(e.key());
                continue;
            }
            long pay = OrderCatalogue.pay(e, e.max());
            if (pay <= 0) unpriced.append(' ').append(e.key());
            Item item = e.item();
            if (item == null) continue;
            double bank = OrderCatalogue.bankEach(item) * e.max();
            double npc = OrderCatalogue.npcLowestEach(item) * e.max();
            // at least 2x the Banker (unless an NPC sells it for less), never more than an NPC's lowest price
            // (under an NPC's price it rounds DOWN to whole gold, so the cap there is the whole gold under the NPC price)
            double floor = npc > 0 ? Math.min(2 * bank, Math.max(9, Math.floor(npc / 9) * 9)) : 2 * bank;
            if (pay % 9 != 0) unpriced.append(" not-whole-gold:").append(e.key());
            // (to whole gold: up to half a gold either way)
            if (pay + 5 < floor) cheap.append(' ').append(e.key()).append('=').append(pay);
            if (npc > 0 && pay > Math.max(9, npc) + 1) dear.append(' ').append(e.key()).append('=').append(pay);
        }
        c.check(missing.isEmpty(), "every Order Board entry is something the game has (" + OrderCatalogue.all().size() + " entries)" + missing);
        c.check(unpriced.isEmpty(), "every entry has a price, in whole gold" + unpriced);
        c.check(cheap.isEmpty(), "every order pays at least 2x the Banker" + cheap);
        c.check(dear.isEmpty(), "no order pays more than an NPC would sell it for" + dear);
        OrderCatalogue.Entry bread = OrderCatalogue.byKey("minecraft:bread");
        c.check(bread != null && OrderCatalogue.pay(bread, 32) > OrderCatalogue.bankEach(Items.BREAD) * 32 + 9,
            "32 Bread pays better than the Banker by more than a gold (" + GoldMoney.format(bread == null ? 0 : OrderCatalogue.pay(bread, 32)) + ")");
    }

    // ── batches ──
    private static void batches(GameTests.Checks c, MinecraftServer server, OrderBoard board) {
        RandomSource random = RandomSource.create(5);
        board.bigDue = 0;
        board.newBatch(server, random, 100, true);
        List<OrderBoard.Order> orders = board.orders();
        Set<String> keys = new HashSet<>();
        Map<OrderCatalogue.Kind, Integer> kinds = new HashMap<>();
        boolean twice = false;
        for (OrderBoard.Order o : orders) {
            if (!keys.add(o.lines.getFirst().key())) twice = true;
            OrderCatalogue.Entry e = OrderCatalogue.byKey(o.lines.getFirst().key());
            if (e != null) kinds.merge(e.kind(), 1, Integer::sum);
        }
        c.check(orders.size() >= OrderBoard.MIN_ORDERS && orders.size() <= OrderBoard.MAX_ORDERS && orders.stream().noneMatch(OrderBoard.Order::big),
            "a batch is 10-16 everyday orders (" + orders.size() + ")");
        c.check(!twice && kinds.values().stream().allMatch(n -> n <= OrderBoard.PER_KIND), "nothing asked for twice, at most 2 of a kind");
        c.check(orders.stream().allMatch(o -> o.pay >= 9 && !o.requester.isEmpty() && !o.reason.isEmpty() && !o.filled()),
            "every order has someone asking, a reason and at least a gold of pay");
        c.check(board.batchDay() == 100, "the batch remembers its day");

        // Big Orders when due: from different shops, 2-3 things each, paying 1.5x their parts
        board.bigDue = 2;
        board.newBatch(server, random, 102, true);
        List<OrderBoard.Order> big = board.orders().stream().filter(OrderBoard.Order::big).toList();
        boolean shape = big.stream().allMatch(o -> o.lines.size() >= 2 && o.lines.size() <= 3 && o.requester.equals(o.shop));
        boolean pays = big.stream().allMatch(o -> {
            long parts = 0;
            for (OrderBoard.Line l : o.lines) parts += OrderCatalogue.pay(OrderCatalogue.byKey(l.key()), l.count());
            return o.pay == OrderCatalogue.wholeGold(parts * OrderBoard.BIG_BONUS, 0);
        });
        c.check(big.size() == 2 && shape && pays && big.get(0).shop != null && !big.get(0).shop.equals(big.get(1).shop),
            "2 Big Orders due: 2 from different Friendsville shops, 2-3 things each, paying 1.5x (" + big.stream().map(o -> o.shop).toList() + ")");
        c.check(board.bigDue() == 0, "...and none due after");
    }

    // ── filling ──
    private static void filling(GameTests.Checks c, MinecraftServer server, OrderBoard board) {
        ServerPlayer p = c.player();
        ServerPlayer other = c.player("Neighbor", java.util.UUID.randomUUID());
        OrderBoard.Order bread = new OrderBoard.Order("Bob", "for the supper", "", List.of(new OrderBoard.Line("minecraft:bread", 16)), 90, null, "");
        OrderBoard.Order sword = new OrderBoard.Order("Phil", "it snapped", "", List.of(new OrderBoard.Line("minecraft:iron_sword", 1)), 27, null, "");
        OrderBoard.Order xp = new OrderBoard.Order("Edna", "don't ask", "", List.of(new OrderBoard.Line(OrderCatalogue.XP, 5)), 45, null, "");
        OrderBoard.Order coal = new OrderBoard.Order("Gus", "cold", "", List.of(new OrderBoard.Line("minecraft:coal", 8)), 20, null, "");
        board.orders.clear();
        board.orders.addAll(List.of(bread, sword, xp, coal));
        board.thisBatch.clear();
        int before = board.filledTotal;

        c.check(board.fill(p, 0) == OrderBoard.Result.MISSING, "no bread: can't fill it");
        p.getInventory().add(new ItemStack(Items.BREAD, 20));
        long gold = GoldMoney.carried(p);
        c.check(board.fill(p, 0) == OrderBoard.Result.OK && count(p, Items.BREAD) == 4 && GoldMoney.carried(p) - gold == 90,
            "16 of their 20 bread taken, 10 gold paid");
        c.check(bread.filled() && bread.filledName().equals(p.getGameProfile().name()), "the note says who filled it");
        other.getInventory().add(new ItemStack(Items.BREAD, 16));
        c.check(board.fill(other, 0) == OrderBoard.Result.ALREADY_FILLED && count(other, Items.BREAD) == 16, "first come, first served: nothing taken from the second");
        c.check(board.filledTotal == before + 1 && board.stats(p.getUUID()).filled >= 1 && board.stats(p.getUUID()).favorite().equals("Bob"),
            "the town's count and their Ledger go up (favorite customer: Bob)");
        c.check(Standings.get(server).ranking(Standings.Category.ORDERS).stream().anyMatch(e -> e.id().equals(p.getUUID())),
            "they're on the Orders filled standings");

        // damaged gear doesn't count; a new one does
        ItemStack worn = new ItemStack(Items.IRON_SWORD);
        worn.setDamageValue(10);
        p.getInventory().add(worn);
        c.check(board.fill(p, 1) == OrderBoard.Result.MISSING, "a damaged sword doesn't count");
        p.getInventory().add(new ItemStack(Items.IRON_SWORD));
        c.check(board.fill(p, 1) == OrderBoard.Result.OK && count(p, Items.IRON_SWORD) == 1, "a new one does (the worn one stays)");

        // XP: levels taken
        p.setExperienceLevels(12);
        c.check(board.fill(p, 2) == OrderBoard.Result.OK && p.experienceLevel == 7, "an XP order takes 5 levels");

        // the limit: 3 a batch
        p.getInventory().add(new ItemStack(Items.COAL, 8));
        c.check(board.fill(p, 3) == OrderBoard.Result.LIMIT && count(p, Items.COAL) == 8, "a 4th order this batch: no (3 a player)");
        c.check(board.fill(other, 3) == OrderBoard.Result.MISSING, "(the neighbor has no coal)");

        // every orderBoardBigEvery filled: a Big Order due
        board.thisBatch.clear();
        board.filledTotal = OrderBoard.bigEvery() * 3 - 1;
        board.bigDue = 0;
        c.check(board.fill(p, 3) == OrderBoard.Result.OK && board.bigDue() == 1, "the " + OrderBoard.bigEvery() + "th order filled: a Big Order due next batch");
        c.check(OrderBoard.level(0) == 0 && OrderBoard.level(9) == 0 && OrderBoard.level(10) == 1 && OrderBoard.level(10000) == OrderBoard.LEVEL_NAMES.length - 1,
            "Friendship levels: Strangers, Neighbors at 10, ... Best Friends");
        c.check(OrderBoard.level(199) == com.alexh.capitalism.orders.Friendsville.FERRY_LEVEL - 1 && OrderBoard.level(200) == com.alexh.capitalism.orders.Friendsville.FERRY_LEVEL,
            "Best Friends (the ferry to Friendsville) at 200 orders, not 199");
    }

    // ── the blocks ──
    private static void blocks(GameTests.Checks c, ServerLevel level) {
        BlockPos center = BlockPos.containing(c.at(2, 2, 2));
        c.check(OrderBoardBlock.place(level, center, Direction.NORTH), "a board goes up");
        List<BlockPos> parts = OrderBoardBlock.parts(center, Direction.NORTH);
        c.check(level.getBlockState(center).getBlock() instanceof OrderBoardBlock
                && parts.stream().allMatch(p -> level.getBlockState(p).getBlock() instanceof OrderBoardPartBlock),
            "as six blocks: its bottom middle and five parts");
        c.check(parts.stream().allMatch(p -> center.equals(OrderBoardBlock.center(level, p))), "each part finds the board's middle");
        c.check(!OrderBoardBlock.place(level, center, Direction.NORTH), "not where something's in the way");
        OrderBoardBlock.removeAll(level, parts.get(4));
        c.check(level.getBlockState(center).isAir() && parts.stream().allMatch(p -> level.getBlockState(p).isAir()),
            "taking down any part takes the whole board down");
    }
}
