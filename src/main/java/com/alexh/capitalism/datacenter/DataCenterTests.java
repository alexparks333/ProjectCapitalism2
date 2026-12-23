package com.alexh.capitalism.datacenter;

import com.alexh.capitalism.core.ModBlocks;
import com.alexh.capitalism.economy.GoldLeaderboard;
import com.alexh.capitalism.economy.GoldLedger;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.gametest.GameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

// Data centers (DataCenters.md, `gradlew runGameTestServer -Ptests=datacenter`):
//  - a Server Rack is two halves, and one half going takes the other;
//  - a core counts the racks round it (each once), and each player can keep goldPerRack gold a rack in it;
//  - putting gold in takes it from the inventory, only as much as there's room for; it counts in net worth;
//  - the E-Wallet takes it out anywhere ("all" or an amount), into the inventory;
//  - racks count only when cooled (a Coolant Pipe from the back to water); small pools are drunk dry;
//  - fewer racks never loses anybody's gold (nothing more goes in); a DESTROYED core loses everyone's (ALL DATA WAS LOST);
//  - two cores can't share racks (coreNear).
public final class DataCenterTests {

    static {
        GameTests.register("datacenter_core", DataCenterTests::core);
        GameTests.register("datacenter_rack", DataCenterTests::rack);
        GameTests.register("datacenter_cooling", DataCenterTests::cooling);
        GameTests.register("datacenter_pump_limit", DataCenterTests::pumpLimit);
        GameTests.register("datacenter_markets", DataCenterTests::markets);
    }

    private DataCenterTests() {
    }

    public static void init() {
    }

    // a Server Rack standing at `at` (both halves), facing north
    public static void placeRack(ServerLevel level, BlockPos at) {
        var lower = ModBlocks.SERVER_RACK.get().defaultBlockState().setValue(ServerRackBlock.FACING, Direction.NORTH);
        level.setBlock(at, lower, Block.UPDATE_ALL);
        level.setBlock(at.above(), lower.setValue(ServerRackBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    // ...and cooled: a Coolant Pipe on its back (south), on top of a Water Pump in water under it
    public static void placeCooledRack(ServerLevel level, BlockPos at) {
        placeRack(level, at);
        pump(level, at.south().below());
        pipe(level, at.south());
    }

    // a Water Pump, in water
    public static void pump(ServerLevel level, BlockPos at) {
        level.setBlock(at, ModBlocks.WATER_PUMP.get().defaultBlockState().setValue(WaterPumpBlock.WATERLOGGED, true), Block.UPDATE_ALL);
    }

    // a Coolant Pipe, joined up to what's round it (as if a player put it there), its water worked out
    public static void pipe(ServerLevel level, BlockPos at) {
        level.setBlock(at, ModBlocks.COOLANT_PIPE.get().getStateForPlacement(new net.minecraft.world.item.context.DirectionalPlaceContext(
            level, at, Direction.NORTH, net.minecraft.world.item.ItemStack.EMPTY, Direction.UP)), Block.UPDATE_ALL);
        CoolantPipeBlock.refresh(level, at);
    }

    // takes away a rack and its pipe and pump (placeCooledRack)
    static void clearRack(ServerLevel level, BlockPos at) {
        for (BlockPos p : new BlockPos[] {at, at.above(), at.south(), at.south().below()}) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    // Cooling: a rack counts only with a run of Coolant Pipes from its bottom half's back to a Water Pump in water;
    // water flows through the run (FILLED); small pools are drunk dry
    private static void cooling(GameTests.Checks c) {
        ServerLevel level = c.level();
        BlockPos rack = BlockPos.containing(c.at(2, 1, 1));
        placeRack(level, rack);
        BlockPos a = rack.south(), b = rack.south(2), pumpAt = b.below();
        pipe(level, a);
        pipe(level, b);
        c.check(!DataCenters.cooled(level, rack), "pipes that reach no pump don't cool it");
        c.check(level.getBlockState(a).getValue(CoolantPipeBlock.SIDES.get(Direction.NORTH))
            && level.getBlockState(a).getValue(CoolantPipeBlock.SIDES.get(Direction.SOUTH)), "a pipe joins to the rack's port and the next pipe");
        c.check(level.getBlockState(rack).getValue(ServerRackBlock.PORT) == ServerRackBlock.Port.DRY, "the rack shows the pipe plugged in, no water: the red light");
        // a pipe on the TOP half's back does nothing
        BlockPos high = rack.above().south();
        pipe(level, high);
        c.check(!level.getBlockState(high).getValue(CoolantPipeBlock.SIDES.get(Direction.NORTH)), "the top half has no port: a pipe there doesn't join it");
        level.setBlock(high, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        // a pump that isn't in water gives nothing
        level.setBlock(pumpAt, ModBlocks.WATER_PUMP.get().defaultBlockState(), Block.UPDATE_ALL);
        CoolantPipeBlock.refresh(level, b);
        c.check(!DataCenters.cooled(level, rack) && !level.getBlockState(a).getValue(CoolantPipeBlock.FILLED), "a dry pump: no water, the rack's still hot");
        pump(level, pumpAt);
        CoolantPipeBlock.refresh(level, b);
        c.check(level.getBlockState(b).getValue(CoolantPipeBlock.SIDES.get(Direction.DOWN)), "the pipe joins the pump's top");
        c.check(DataCenters.cooled(level, rack), "a run from its back to a pump in water cools it");
        c.check(level.getBlockState(a).getValue(CoolantPipeBlock.FILLED) && level.getBlockState(b).getValue(CoolantPipeBlock.FILLED),
            "water flows through every pipe in the run");
        c.check(level.getBlockState(rack).getValue(ServerRackBlock.PORT) == ServerRackBlock.Port.WET, "...and into the rack: the green light");
        DataCenters.Network net = DataCenters.network(level, a);
        c.check(net.pipes() == 2 && net.water() && net.racks() == 1, "the run: 2 pipes, water, 1 rack (" + net + ")");
        // a pipe beside the pump (not on top) doesn't draw from it
        BlockPos side = pumpAt.east();
        pipe(level, side);
        c.check(!level.getBlockState(side).getValue(CoolantPipeBlock.SIDES.get(Direction.WEST)), "a pump's only outlet is its top");
        level.setBlock(side, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);

        // a lake lasts: the pump and 9 more water blocks along the far side
        for (int x = 0; x < 5; x++) {
            level.setBlock(BlockPos.containing(c.at(x, 0, 4)), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(BlockPos.containing(c.at(x, 1, 4)), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.setBlock(BlockPos.containing(c.at(2, 1, 4)), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        c.check(!WaterPumpBlock.drinkIfSmall(level, pumpAt) && DataCenters.cooled(level, rack), "a pool of more than 9 isn't drunk dry");
        // a small pool is: all of it at once, the pump runs dry, the water drains out of the pipes
        for (int x = 0; x < 5; x++) {
            level.setBlock(BlockPos.containing(c.at(x, 1, 4)), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            if (x != 2) level.setBlock(BlockPos.containing(c.at(x, 0, 4)), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        c.check(CoolantPipeBlock.pool(level, pumpAt, 10).size() == 2, "the pump and one water block left");
        c.check(WaterPumpBlock.drinkIfSmall(level, pumpAt), "a small pool is drunk dry");
        CoolantPipeBlock.refresh(level, b);
        c.check(!CoolantPipeBlock.isWaterSource(level.getBlockState(BlockPos.containing(c.at(2, 0, 4)))) && !level.getBlockState(pumpAt).getValue(WaterPumpBlock.WATERLOGGED)
            && !DataCenters.cooled(level, rack) && !level.getBlockState(a).getValue(CoolantPipeBlock.FILLED), "...the pump runs dry and the rack heats up");
        // a pump cooling nothing drinks nothing
        level.setBlock(rack, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        pump(level, pumpAt);
        c.check(!WaterPumpBlock.drinkIfSmall(level, pumpAt) && level.getBlockState(pumpAt).getValue(WaterPumpBlock.WATERLOGGED), "a pump joined to no rack drinks nothing");
        for (BlockPos p : new BlockPos[] {a, b, pumpAt}) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    // does the pipe at `pipe` show water in its arm toward `to` (next to it)?
    private static boolean wetInto(ServerLevel level, BlockPos pipe, BlockPos to) {
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
            if (pipe.relative(d).equals(to)) return level.getBlockState(pipe).getValue(CoolantPipeBlock.WET.get(d));
        }
        return false;
    }

    // One Water Pump waters 5 racks: a run with 7 racks on one pump cools the 5 nearest it (green lights), the far 2
    // stay hot (red); a second pump on the run cools them all
    private static void pumpLimit(GameTests.Checks c) {
        ServerLevel level = c.level();
        BlockPos[] racks = new BlockPos[7];
        for (int x = 0; x < 7; x++) {
            racks[x] = BlockPos.containing(c.at(x, 1, 1));
            placeRack(level, racks[x]);
        }
        pump(level, BlockPos.containing(c.at(0, 0, 2)));
        for (int x = 0; x < 7; x++) pipe(level, BlockPos.containing(c.at(x, 1, 2)));
        CoolantPipeBlock.refresh(level, BlockPos.containing(c.at(0, 1, 2)));
        int cooled = 0;
        for (BlockPos r : racks) if (DataCenters.cooled(level, r)) cooled++;
        c.check(cooled == DataCenters.RACKS_PER_PUMP, "one pump cools " + DataCenters.RACKS_PER_PUMP + " racks (" + cooled + ")");
        c.check(DataCenters.cooled(level, racks[0]) && !DataCenters.cooled(level, racks[6]), "the nearest the pump get the water, the farthest don't");
        c.check(level.getBlockState(racks[6]).getValue(ServerRackBlock.PORT) == ServerRackBlock.Port.DRY
            && level.getBlockState(racks[0]).getValue(ServerRackBlock.PORT) == ServerRackBlock.Port.WET, "green lights on the watered ones, red on the rest");
        c.check(level.getBlockState(BlockPos.containing(c.at(4, 1, 2))).getValue(CoolantPipeBlock.FILLED)
            && level.getBlockState(BlockPos.containing(c.at(6, 1, 2))).getValue(CoolantPipeBlock.FILLED)
            && wetInto(level, BlockPos.containing(c.at(4, 1, 2)), racks[4])
            && !wetInto(level, BlockPos.containing(c.at(6, 1, 2)), racks[6])
            && wetInto(level, BlockPos.containing(c.at(5, 1, 2)), BlockPos.containing(c.at(6, 1, 2))), "water fills the whole run, but none goes into the racks past the 5th");
        c.check(level.getBlockState(racks[6]).getValue(ServerRackBlock.HOT) && !level.getBlockState(racks[0]).getValue(ServerRackBlock.HOT),
            "the unwatered racks' fronts blink red");
        pump(level, BlockPos.containing(c.at(6, 0, 2)));
        CoolantPipeBlock.refresh(level, BlockPos.containing(c.at(0, 1, 2)));
        cooled = 0;
        for (BlockPos r : racks) if (DataCenters.cooled(level, r)) cooled++;
        c.check(cooled == 7 && level.getBlockState(racks[6]).getValue(ServerRackBlock.PORT) == ServerRackBlock.Port.WET, "a second pump on the run: all 7 cooled");
        for (int x = 0; x < 7; x++) {
            for (BlockPos p : new BlockPos[] {racks[x], racks[x].above(), BlockPos.containing(c.at(x, 1, 2)), BlockPos.containing(c.at(x, 0, 2))}) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    // The markets (Markets): Bitcoin bought and sold only while open, at the price, with the fee; AI startups locked for
    // their nights, paid out into market cash; all of it in the E-Wallet and net worth
    private static void markets(GameTests.Checks c) {
        ServerLevel level = c.level();
        var server = level.getServer();
        ServerLevel overworld = server.overworld();
        long clock = com.alexh.capitalism.calendar.Calendar.clock(overworld);
        long dayStart = Math.floorDiv(clock, com.alexh.capitalism.calendar.Calendar.DAY_TICKS) * com.alexh.capitalism.calendar.Calendar.DAY_TICKS;
        try {
            ServerPlayer p = c.player();
            p.getInventory().clearContent();
            DataCenterBank bank = DataCenterBank.get(server);
            var somewhere = DataCenters.key(level, BlockPos.containing(c.at(0, 1, 0)));
            bank.add(p.getUUID(), somewhere, GoldMoney.fromGold(200));
            Markets.Data d = Markets.data(server);

            // closed at night
            com.alexh.capitalism.calendar.Calendar.setClock(overworld, dayStart + 15000);
            Markets.update(server);
            c.check(!Markets.isOpen(overworld) && Markets.buyBitcoin(p, GoldMoney.fromGold(10)) == 0, "nothing is bought at night: the market's closed");

            // open: buy 100 gold at 47,000 g a coin, less the 1% fee
            com.alexh.capitalism.calendar.Calendar.setClock(overworld, dayStart + com.alexh.capitalism.calendar.Calendar.DAY_TICKS + 2000);   // the next morning
            Markets.update(server);
            d.price = 47000.0;
            c.check(Markets.isOpen(overworld), "open in the day");
            long spent = Markets.buyBitcoin(p, GoldMoney.fromGold(100));
            double bought = 100 * 0.99 / 47000.0;
            c.check(spent == GoldMoney.fromGold(100) && Math.abs(d.coins(p.getUUID()) - bought) < 1e-12, "100 gold buys 0.0021 Bitcoin at 47,000 g (" + d.coins(p.getUUID()) + ")");
            c.check(DataCenters.balance(p) == GoldMoney.fromGold(100), "it came out of the E-Wallet");
            c.check(Markets.buyBitcoin(p, GoldMoney.fromGold(500)) == GoldMoney.fromGold(100) && DataCenters.balance(p) == 0,
                "buying more than the E-Wallet has buys what it has");
            GoldLeaderboard.recount(server, GoldLedger.get(server));
            long worth = (long) Math.floor(d.coins(p.getUUID()) * 47000.0 * GoldMoney.INGOT);
            c.check(worth > 0 && GoldLedger.get(server).ewallet(p.getUUID()) == 0, "Bitcoin doesn't count in net worth: only gold sitting in the E-Wallet does");

            // the price doubles: sell half, then the rest, into market cash
            d.price = 94000.0;
            double coins = d.coins(p.getUUID());
            long half = Markets.sellBitcoin(p, 0.5);
            long expect = (long) Math.floor(coins * 0.5 * 94000.0 * GoldMoney.INGOT * (1 - Markets.FEE));
            c.check(half == expect && d.cash(p.getUUID()) == half, "selling half at 94,000 g pays " + Markets.nuggetsText(half) + " into market cash");
            long rest = Markets.sellBitcoin(p, 1.0);
            c.check(d.coins(p.getUUID()) == 0 && rest > 0 && DataCenters.balance(p) == half + rest, "selling all: nothing held, it's all E-Wallet gold");
            c.check(Markets.sellBitcoin(p, 1.0) == 0, "nothing left to sell");

            // the walk: random from the seed (the same seed, the same path), never below 0, and dead under 1 gold
            long seed = d.seed;
            Markets.resetBitcoin(d, 1234L);
            java.util.List<Double> path = new java.util.ArrayList<>();
            for (int i = 0; i < 300; i++) { Markets.stepForPhoto(d); path.add(d.price); }
            Markets.resetBitcoin(d, 1234L);
            boolean same = true, moved = false;
            for (int i = 0; i < 300; i++) {
                Markets.stepForPhoto(d);
                same &= d.price == path.get(i);
                moved |= Math.abs(d.price - Markets.START_PRICE) > 1000;
            }
            c.check(same && moved, "the same seed walks the same path, and it moves");
            Markets.resetBitcoin(d, 99L);
            double lo = Double.MAX_VALUE, hi = 0;
            for (int i = 0; i < 2600; i++) { Markets.stepForPhoto(d); if (d.price > 0) { lo = Math.min(lo, d.price); hi = Math.max(hi, d.price); } }
            c.check(hi / lo > 1.3, "100 days of it swing a lot (" + Markets.priceText(lo) + " to " + Markets.priceText(hi) + ")");
            Markets.buyBitcoin(p, GoldMoney.fromGold(5));
            d.price = 0.5;
            Markets.stepForPhoto(d);
            c.check(d.dead() && Markets.buyBitcoin(p, GoldMoney.fromGold(1)) == 0 && Markets.sellBitcoin(p, 1.0) == 0, "under 1 gold it's dead: no trading");
            Markets.resetBitcoin(d, seed);
            c.check(!d.dead() && d.price == Markets.START_PRICE && d.coins(p.getUUID()) == 0, "a reset brings it back at 47,000 g; the dead coins are gone");

            // AI: a pitch, funded for 3 nights; all or nothing when it ends
            c.check(d.pitches.size() == Markets.PITCHES, "three pitches a day");
            String name = d.pitches.getFirst().name();
            bank.add(p.getUUID(), somewhere, GoldMoney.fromGold(75));   // (the Bitcoin sales wait: this test's core is pretend)
            long before = DataCenters.balance(p);
            c.check(!Markets.fundStartup(p, name, 2), "a startup is 1, 3, 5, 7 or 9 nights");
            c.check(!Markets.fundStartup(p, "Not A Pitch", 3), "only today's pitches can be funded");
            c.check(Markets.fundStartup(p, name, 3) && DataCenters.balance(p) == before - GoldMoney.fromGold(75),
                "a 3-night startup costs 75 gold, from the E-Wallet");
            Markets.Run run = d.runs(p.getUUID()).getFirst();
            c.check(run.name().equals(name) && Math.abs(run.mult() - d.pitches.getFirst().mult(3)) < 1e-9,
                "it pays what the pitch offered for 3 nights (x" + Markets.multText(run.mult()) + ")");
            c.check(Markets.stakeGold(1) == 25 && Markets.stakeGold(3) == 75 && Markets.stakeGold(5) == 150 && Markets.stakeGold(7) == 250
                && Markets.stakeGold(9) == 500 && Markets.stakeGold(2) == 0, "one price a length: 25, 75, 150, 250, 500 gold");
            // the deals are rolled: at the same odds, some pitches pay much better than others; longer runs pay more
            double worst = Double.MAX_VALUE, best = 0, shortRuns = 0, longRuns = 0;
            for (int i = 0; i < 200; i++) {
                Markets.newPitches(d);
                for (Markets.Pitch pitch : d.pitches) {
                    double value = pitch.mult(3) * pitch.chance();
                    worst = Math.min(worst, value);
                    best = Math.max(best, value);
                    shortRuns += pitch.mult(1) * pitch.chance();
                    longRuns += pitch.mult(9) * pitch.chance();
                }
            }
            c.check(best / worst > 1.2, "some deals are much better than others (gold back per gold, 3 nights: " + Markets.multText(worst) + " to " + Markets.multText(best) + ")");
            c.check(longRuns > shortRuns * 1.05 && longRuns / 600 < 1.25, "9 nights pays a bit more for the odds than 1 night, but no easy money");
            bank.add(p.getUUID(), somewhere, GoldMoney.fromGold(25L * Markets.MAX_RUNS));
            String today = d.pitches.getFirst().name();   // (the pitches above were rolled again)
            for (int i = 0; i < Markets.MAX_RUNS - 1; i++) Markets.fundStartup(p, today, 1);
            boolean extra = Markets.fundStartup(p, today, 1);
            c.check(!extra && d.runs(p.getUUID()).size() == Markets.MAX_RUNS, Markets.MAX_RUNS + " startups at most (" + d.runs(p.getUUID()).size() + (extra ? ", the extra one went through" : "") + ")");
            Markets.closingBell(server, d);
            c.check(d.runs(p.getUUID()).size() == 1 && d.runs(p.getUUID()).getFirst().left() == 2, "after a night: the 1-night ones ended, the 3-night one has 2 left");
            c.check(d.runs(p.getUUID()).getFirst().chance() != run.chance(), "its % of success moved in the night");
            c.check(d.pitches.size() == Markets.PITCHES, "new pitches for the new day");
            long cashBefore = d.cash(p.getUUID());
            Markets.Run last = d.runs(p.getUUID()).getFirst();
            Markets.closingBell(server, d);
            Markets.closingBell(server, d);
            long paid = d.cash(p.getUUID()) - cashBefore;
            c.check(d.runs(p.getUUID()).isEmpty() && (paid == 0 || paid == (long) Math.floor(last.stake() * last.mult())),
                "after three nights: all or nothing (" + Markets.nuggetsText(paid) + ")");
            GoldLeaderboard.recount(server, GoldLedger.get(server));
            c.check(GoldLedger.get(server).ewallet(p.getUUID()) == DataCenters.balance(p), "market cash counts in net worth, once");
            long all = DataCenters.balance(p);
            long waits = DataCenters.waiting(p);
            c.check(waits > 0 && DataCenters.withdraw(p, Long.MAX_VALUE) == all - waits && DataCenters.balance(p) == waits,
                "market cash with no room in a data center waits in the E-Wallet: none comes out yet, none is lost");
            d.takeCash(p.getUUID(), Long.MAX_VALUE);
        } finally {
            com.alexh.capitalism.calendar.Calendar.setClock(overworld, clock);
        }
    }

    private static void rack(GameTests.Checks c) {
        ServerLevel level = c.level();
        BlockPos at = BlockPos.containing(c.at(1, 1, 1));
        placeRack(level, at);
        c.check(level.getBlockState(at.above()).is(ModBlocks.SERVER_RACK.get()), "a rack is two blocks tall");
        level.setBlock(at.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        c.check(level.getBlockState(at).isAir(), "breaking its top half takes the bottom too");
        placeRack(level, at);
        level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        c.check(level.getBlockState(at.above()).isAir(), "...and the bottom half the top");
    }

    private static void core(GameTests.Checks c) {
        ServerLevel level = c.level();
        BlockPos core = BlockPos.containing(c.at(2, 1, 2));
        level.setBlock(core, ModBlocks.DATA_CENTER_CORE.get().defaultBlockState(), Block.UPDATE_ALL);
        c.check(DataCenters.countRacks(level, core) == 0, "a core alone has no racks");
        placeRack(level, core.east());
        c.check(DataCenters.rackCount(level, core).equals(new DataCenters.RackCount(1, 0)), "a rack with no Coolant Pipe is too hot: it doesn't count");
        placeCooledRack(level, core.east());
        placeCooledRack(level, core.west(2));
        placeCooledRack(level, core.north(2));
        c.check(DataCenters.countRacks(level, core) == 3, "three cooled racks round it count 3, each once (" + DataCenters.countRacks(level, core) + ")");
        long perRack = DataCenters.goldPerRack();
        c.check(DataCenters.capacity(3) == GoldMoney.fromGold(3 * perRack), "each player can keep " + perRack + " gold a rack");

        // putting gold in: only as much as fits
        ServerPlayer p = c.player();
        p.getInventory().clearContent();
        long cap = DataCenters.capacity(3);
        GoldMoney.give(p, cap + GoldMoney.fromGold(6));
        long in = DataCenters.deposit(p, core, Long.MAX_VALUE);
        c.check(in == cap && GoldMoney.carried(p) == GoldMoney.fromGold(6), "MAX puts in what fits (" + GoldMoney.format(in) + "), the rest stays carried");
        c.check(DataCenters.deposit(p, core, GoldMoney.INGOT) == 0, "a full core takes no more from them");
        ServerPlayer other = c.player();
        other.getInventory().clearContent();
        GoldMoney.give(other, GoldMoney.fromGold(5));
        c.check(DataCenters.deposit(other, core, GoldMoney.fromGold(5)) == GoldMoney.fromGold(5), "but someone else has their own room in the same core");
        DataCenterBank bank = DataCenterBank.get(level.getServer());
        c.check(bank.total(p.getUUID()) == cap && bank.total(other.getUUID()) == GoldMoney.fromGold(5), "each player's gold is kept apart");

        // it counts in net worth
        GoldLedger ledger = GoldLedger.get(level.getServer());
        GoldLeaderboard.recount(level.getServer(), ledger);
        c.check(ledger.netWorth(p.getUUID()) == cap + GoldMoney.fromGold(6), "gold in a core counts in net worth, once (" + GoldMoney.format(ledger.netWorth(p.getUUID())) + ")");

        // the E-Wallet: out anywhere
        long took = DataCenters.withdraw(p, GoldMoney.fromGold(5));
        c.check(took == GoldMoney.fromGold(5) && GoldMoney.carried(p) == GoldMoney.fromGold(11) && DataCenters.balance(p) == cap - GoldMoney.fromGold(5),
            "the E-Wallet takes 5 gold out into the inventory");
        c.check(DataCenters.withdraw(p, 0) == 0, "taking out nothing does nothing");

        // a hot rack beside cooled ones: its front blinks red, but your gold's fine while the cooled racks hold it
        long held = DataCenters.balance(p);
        var key = DataCenters.key(level, core);
        placeRack(level, core.south(2));
        c.check(DataCenters.checkCooling(level, core) == 3 && !bank.isFrozen(p.getUUID(), key) && DataCenters.available(p) == held,
            "one hot rack, 3 cooled: " + GoldMoney.format(held) + " is within what they hold, nothing frozen");
        c.check(level.getBlockState(core.south(2)).getValue(ServerRackBlock.HOT) && level.getBlockState(core.south(2).above()).getValue(ServerRackBlock.HOT)
            && !level.getBlockState(core.east()).getValue(ServerRackBlock.HOT), "the hot rack's front blinks red (both halves); the cooled ones don't");
        clearRack(level, core.south(2));

        // fewer cooled racks than your gold here needs: FROZEN (still yours, still counted) till there are enough again
        long before = DataCenters.balance(p);
        clearRack(level, core.east());
        clearRack(level, core.west(2));
        c.check(DataCenters.checkCooling(level, core) == 1 && DataCenters.balance(p) == before, "racks taken away: their gold is still all there");
        c.check(bank.isFrozen(p.getUUID(), key) && !bank.isFrozen(other.getUUID(), key), "...frozen for whoever has more there than 1 rack holds, not for the rest");
        c.check(DataCenters.withdraw(p, GoldMoney.fromGold(1)) == 0 && DataCenters.withdrawAt(p, core, Long.MAX_VALUE) == 0
            && DataCenters.available(p) == 0 && DataCenters.balance(p) == before, "frozen: nothing comes out, nothing is lost");
        c.check(DataCenters.deposit(p, core, GoldMoney.INGOT) == 0, "...and nothing more goes in while it's over the limit");
        placeCooledRack(level, core.east());
        placeCooledRack(level, core.west(2));
        c.check(DataCenters.checkCooling(level, core) == 3 && !bank.isFrozen(p.getUUID(), key) && DataCenters.available(p) == before, "racks cooled again: it thaws");

        // market cash (Bitcoin sold, a startup that made it) fills the room in their cores; the rest waits, and comes in
        // as they take gold out
        Markets.Data md = Markets.data(level.getServer());
        long room = DataCenters.capacity(3) - bank.at(p.getUUID(), key);
        md.addCash(p.getUUID(), room + GoldMoney.fromGold(3));
        c.check(room > 0 && DataCenters.settle(level.getServer(), p.getUUID()) == room && DataCenters.waiting(p) == GoldMoney.fromGold(3)
            && !bank.isFrozen(p.getUUID(), key), "winnings fill the cooled room in their core, never freezing it; 3 g waits");
        DataCenters.withdraw(p, GoldMoney.fromGold(2));
        c.check(DataCenters.waiting(p) == GoldMoney.fromGold(1) && bank.at(p.getUUID(), key) == DataCenters.capacity(3),
            "taking 2 g out lets 2 g of the waiting cash in");
        md.takeCash(p.getUUID(), Long.MAX_VALUE);
        before = DataCenters.balance(p);

        // two cores can't share racks: their squares can't overlap
        c.check(core.equals(DataCenters.coreNear(level, core.east(3), null)), "a second core can't go 3 blocks away (it'd share racks)");
        c.check(DataCenters.inArea(core, core.offset(DataCenters.areaHi(), 0, -DataCenters.areaLo()))
            && !DataCenters.inArea(core, core.offset(DataCenters.areaHi() + 1, 0, 0)) && !DataCenters.inArea(core, core.west(DataCenters.areaLo() + 1)),
            "the area is areaSize across (" + DataCenters.areaSize() + ")");

        // the phone: out from anywhere
        long carried = GoldMoney.carried(p);
        DataCenters.phoneWithdraw(p, "all");
        c.check(DataCenters.balance(p) == 0 && GoldMoney.carried(p) == carried + before, "the phone's All takes everything out, from anywhere");
        DataCenters.phoneWithdraw(other, "not a number");
        c.check(DataCenters.balance(other) == GoldMoney.fromGold(5), "a bad amount from the phone takes nothing");
        GoldLeaderboard.recount(level.getServer(), ledger);
        c.check(ledger.ewallet(p.getUUID()) == 0, "an emptied E-Wallet counts 0 in net worth");

        // the core destroyed: ALL DATA WAS LOST, everyone's
        DataCenters.deposit(p, core, GoldMoney.fromGold(3));
        c.check(bank.holders(DataCenters.key(level, core)).size() == 2, "two players' gold in it");
        bank.setBuilder(DataCenters.key(level, core), p.getUUID());
        level.setBlock(core, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        c.check(DataCenters.balance(p) == 0 && DataCenters.balance(other) == 0 && bank.holders(DataCenters.key(level, core)).isEmpty(),
            "a destroyed core takes everyone's gold in it with it");
        c.check(bank.builder(DataCenters.key(level, core)) == null, "...and forgets who built it");
        bank.takeLostOffline(p.getUUID());
        bank.takeLostOffline(other.getUUID());
        GoldLeaderboard.recount(level.getServer(), ledger);
        c.check(ledger.ewallet(other.getUUID()) == 0, "lost gold counts 0 in net worth");
        c.check(DataCenters.deposit(p, core, GoldMoney.INGOT) == 0, "a destroyed core takes nothing in");
        // (nothing left standing for a test box next door to count)
        clearRack(level, core.north(2));
    }
}
