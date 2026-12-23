package com.alexh.capitalism.datacenter;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.CapitalismConfig;
import com.alexh.capitalism.core.ModBlocks;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.network.EWalletSyncPacket;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Data centers (DataCenters.md): Server Racks round a Data Center Core, and the E-Wallet.
//  - A core's AREA: a square areaSize (10) blocks each way round it (10x10: 4 rows west and north of the core, 5 east
//    and south), on its floor: a rack counts when its BOTTOM half is from one below the core to one above it...
//  - ...and it's COOLED (needsCooling): a run of Coolant Pipes from its back to a water source block (cooled).
//  - Each player keeps their own gold in each core, up to goldPerRack (8) gold a rack (10 racks: 80 gold each).
//    Gold goes in only at the core (its screen); it comes out there, or ANYWHERE through the E-Wallet (the phone's
//    E-Wallet app, /ewallet). The E-Wallet's gold also buys into the markets (Markets: Bitcoin and AI).
//  - Gold in cores counts in your net worth (leaderboard, /balance, the death tax: economy/GoldLeaderboard.recount),
//    but /pay, Shopfronts and NPCs can't spend it: take it out first. It earns nothing: it's a wallet, not a bank.
//  - Fewer racks later never takes gold away: it stays, you just can't put more in there. But a DESTROYED core takes
//    everything everyone kept in it with it: ALL DATA WAS LOST (coreLost). So only its builder can break it, and only
//    by breaking it twice (onBreak), and it shrugs off explosions.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class DataCenters {

    private DataCenters() {
    }

    public static int areaSize() {
        return CapitalismConfig.get(CapitalismConfig.DATA_CENTER_AREA);
    }

    // how far the area reaches west/north (lo) and east/south (hi) of the core: 10 -> 4 and 5, 9 -> 4 and 4
    public static int areaLo() {
        return (areaSize() - 1) / 2;
    }

    public static int areaHi() {
        return areaSize() / 2;
    }

    public static long goldPerRack() {
        return CapitalismConfig.get(CapitalismConfig.DATA_CENTER_GOLD_PER_RACK);
    }

    public static boolean needsCooling() {
        return CapitalismConfig.get(CapitalismConfig.DATA_CENTER_COOLING);
    }

    // The racks in this core's area: all of them, and the ones that count (cooled; all of them with needsCooling off)
    public record RackCount(int all, int cooled) {
        public int hot() {
            return this.all - this.cooled;
        }
    }

    // the Server Racks in this core's area that count (each once, by its bottom half; only cooled ones)
    public static int countRacks(Level level, BlockPos core) {
        return rackCount(level, core).cooled();
    }

    public static RackCount rackCount(Level level, BlockPos core) {
        return rackCount(level, core, false);
    }

    // (`look`: also sets each rack's look: its port's light, its front red and blinking when hot: ServerRackBlock.look)
    public static RackCount rackCount(Level level, BlockPos core, boolean look) {
        int lo = areaLo(), hi = areaHi();
        boolean cooling = needsCooling();
        int all = 0, cooled = 0;
        Map<BlockPos, Network> seen = new java.util.HashMap<>();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -lo; dx <= hi; dx++) {
                for (int dz = -lo; dz <= hi; dz++) {
                    at.set(core.getX() + dx, core.getY() + dy, core.getZ() + dz);
                    BlockState state = level.getBlockState(at);
                    if (!state.is(ModBlocks.SERVER_RACK.get()) || state.getValue(ServerRackBlock.HALF) != DoubleBlockHalf.LOWER) continue;
                    all++;
                    boolean wet = cooled(level, at.immutable(), state, seen);
                    if (!cooling || wet) cooled++;
                    if (look) ServerRackBlock.look(level, at.immutable(), wet);
                }
            }
        }
        return new RackCount(all, cooled);
    }

    // is this spot in the core's area (across; the floor check is separate)?
    public static boolean inArea(BlockPos core, BlockPos pos) {
        int dx = pos.getX() - core.getX(), dz = pos.getZ() - core.getZ();
        return dx >= -areaLo() && dx <= areaHi() && dz >= -areaLo() && dz <= areaHi();
    }

    // ── cooling: Coolant Pipes from a rack's back to a Water Pump ──

    // how many racks one Water Pump keeps cool: more on the run than its pumps can water stay hot
    public static final int RACKS_PER_PUMP = 5;

    // A joined-up run of pipes: how many, whether it reaches a Water Pump that's in water, how many rack backs it's
    // joined to, how many pumps in water, and which racks (bottom halves) actually get water: the nearest to the pumps
    // along the pipes, RACKS_PER_PUMP for each pump
    public record Network(int pipes, boolean water, int racks, int pumps, java.util.Set<BlockPos> cooledRacks) {
    }

    // ...and the pipes themselves (CoolantPipeBlock.refresh fills them all)
    public record Scan(java.util.Set<BlockPos> pipes, boolean water, int racks, int pumps, java.util.Set<BlockPos> cooledRacks, java.util.Set<BlockPos> allRacks,
                       java.util.Set<BlockPos> wetPipes, Map<BlockPos, java.util.Set<net.minecraft.core.Direction>> wetArms) {
        // the arms of this pipe the water runs through (none if it's dry)
        public java.util.Set<net.minecraft.core.Direction> armsOf(BlockPos pipe) {
            return this.wetArms.getOrDefault(pipe, java.util.Set.of());
        }
    }

    public static final int MAX_PIPES = 512;

    // the run of pipes `start` is in (start must be a pipe); never loads a chunk
    public static Network network(Level level, BlockPos start) {
        return network(level, start, null);
    }

    private static Network network(Level level, BlockPos start, @Nullable Map<BlockPos, Network> seen) {
        Scan scan = scan(level, start);
        Network net = new Network(scan.pipes().size(), scan.water(), scan.racks(), scan.pumps(), scan.cooledRacks());
        if (seen != null) for (BlockPos p : scan.pipes()) seen.put(p, net);
        return net;
    }

    public static Scan scan(Level level, BlockPos start) {
        java.util.Set<BlockPos> pipes = new java.util.HashSet<>();
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
        pipes.add(start.immutable());
        queue.add(start.immutable());
        java.util.Set<BlockPos> racks = new java.util.HashSet<>();
        Map<BlockPos, BlockPos> ports = new java.util.HashMap<>();   // rack (bottom half) -> the pipe in its port
        List<BlockPos> outlets = new ArrayList<>();   // pipes sitting on a pump in water
        if (level.getBlockState(start.below()).getBlock() instanceof WaterPumpBlock && level.getBlockState(start.below()).getValue(WaterPumpBlock.WATERLOGGED)) {
            outlets.add(start.immutable());
        }
        while (!queue.isEmpty()) {
            BlockPos at = queue.poll();
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                BlockPos next = at.relative(d);
                if (pipes.contains(next) || !level.isLoaded(next)) continue;
                BlockState state = level.getBlockState(next);
                if (state.getBlock() instanceof CoolantPipeBlock) {
                    if (pipes.size() < MAX_PIPES) {
                        pipes.add(next);
                        queue.add(next);
                        BlockState below = level.getBlockState(next.below());
                        if (below.getBlock() instanceof WaterPumpBlock && below.getValue(WaterPumpBlock.WATERLOGGED)) outlets.add(next);
                    }
                } else if (CoolantPipeBlock.rackBackFaces(state, d)) {
                    racks.add(next.immutable());
                    ports.put(next.immutable(), at);
                }
            }
        }
        // Each pump's water spreads out from its outlet along the pipes (a search of its own: how far each pipe is).
        // Every pump waters the racks nearest it, RACKS_PER_PUMP at most: all the (distance, pump, rack)
        // pairs, nearest first, each rack to the first pump that reaches it with room left. So one pump or many, joined
        // anywhere on the run, each serves its own nearest 5, and a rack two pumps can reach goes to the nearer one.
        outlets.sort(null);
        int pumps = outlets.size();
        record Reach(int dist, int pump, BlockPos rack) {
        }
        List<Reach> reaches = new ArrayList<>();
        for (int i = 0; i < pumps; i++) {
            Map<BlockPos, Integer> dist = new java.util.HashMap<>();
            java.util.ArrayDeque<BlockPos> wave = new java.util.ArrayDeque<>();
            dist.put(outlets.get(i), 0);
            wave.add(outlets.get(i));
            while (!wave.isEmpty()) {
                BlockPos at = wave.poll();
                for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                    BlockPos next = at.relative(d);
                    if (pipes.contains(next) && !dist.containsKey(next)) {
                        dist.put(next, dist.get(at) + 1);
                        wave.add(next);
                    }
                }
            }
            for (Map.Entry<BlockPos, BlockPos> rack : ports.entrySet()) {
                Integer far = dist.get(rack.getValue());
                if (far != null) reaches.add(new Reach(far, i, rack.getKey()));
            }
        }
        reaches.sort(java.util.Comparator.comparingInt(Reach::dist).thenComparingInt(Reach::pump).thenComparingLong(r -> r.rack().asLong()));
        java.util.Set<BlockPos> cooled = new java.util.LinkedHashSet<>();
        int[] used = new int[pumps];
        for (Reach r : reaches) {
            if (used[r.pump()] >= RACKS_PER_PUMP || cooled.contains(r.rack())) continue;
            used[r.pump()]++;
            cooled.add(r.rack());
        }
        // Water fills the whole run while it reaches a pump in water: every arm between pipes and down into each pump.
        // Only the arm into a rack's port shows whether that rack takes it: water into the racks the pumps water, an
        // empty stub into the ones past their 5 each (their red port light and blinking front say the same).
        java.util.Set<BlockPos> wet = pumps > 0 ? pipes : java.util.Set.of();
        Map<BlockPos, java.util.Set<net.minecraft.core.Direction>> arms = new java.util.HashMap<>();
        if (pumps > 0) {
            for (BlockPos p : pipes) {
                for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                    BlockPos next = p.relative(d);
                    if (pipes.contains(next) || (d == net.minecraft.core.Direction.DOWN && outlets.contains(p))) {
                        arms.computeIfAbsent(p, k -> java.util.EnumSet.noneOf(net.minecraft.core.Direction.class)).add(d);
                    }
                }
            }
            for (BlockPos rack : cooled) arm(arms, ports.get(rack), rack);
        }
        return new Scan(pipes, pumps > 0, racks.size(), pumps, cooled, racks, wet, arms);
    }

    // marks the arm of pipe `from` that points at the block `to` (next to it) as carrying water
    private static void arm(Map<BlockPos, java.util.Set<net.minecraft.core.Direction>> arms, BlockPos from, BlockPos to) {
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
            if (from.relative(d).equals(to)) arms.computeIfAbsent(from, k -> java.util.EnumSet.noneOf(net.minecraft.core.Direction.class)).add(d);
        }
    }

    // Is this rack (its bottom half at `lower`) cooled: a pipe at the coolant port on the back of its bottom half, in a
    // run that reaches a Water Pump in water, and among the racks its pumps can water (RACKS_PER_PUMP each)?
    public static boolean cooled(Level level, BlockPos lower) {
        BlockState state = level.getBlockState(lower);
        return state.is(ModBlocks.SERVER_RACK.get()) && cooled(level, lower, state, new java.util.HashMap<>());
    }

    // (with `seen`: runs already followed, so racks on one run don't each follow it again)
    public static boolean cooled(Level level, BlockPos lower, BlockState state, Map<BlockPos, Network> seen) {
        BlockPos pipe = lower.relative(state.getValue(ServerRackBlock.FACING).getOpposite());
        if (!level.isLoaded(pipe) || !(level.getBlockState(pipe).getBlock() instanceof CoolantPipeBlock)) return false;
        Network net = seen.get(pipe);
        if (net == null) net = network(level, pipe, seen);
        return net.cooledRacks().contains(lower.immutable());
    }

    // how much gold (nuggets) EACH player can keep in a core with this many racks
    public static long capacity(int racks) {
        return racks * goldPerRack() * GoldMoney.INGOT;
    }

    // Another core whose area would overlap this spot's (their squares would touch: within areaSize across, 3 up or
    // down), else null
    public static @Nullable BlockPos coreNear(Level level, BlockPos pos, @Nullable BlockPos except) {
        int r = areaSize() - 1;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int dy = -3; dy <= 3; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    at.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                    if (at.equals(pos) || at.equals(except)) continue;
                    if (level.getBlockState(at).is(ModBlocks.DATA_CENTER_CORE.get())) return at.immutable();
                }
            }
        }
        return null;
    }

    public static GlobalPos key(Level level, BlockPos core) {
        return GlobalPos.of(level.dimension(), core.immutable());
    }

    // ── a core destroyed: ALL DATA WAS LOST ──

    // how long after the first warning the builder has to break it again
    static final long CONFIRM_TICKS = 200;
    private static final Map<java.util.UUID, BreakWarning> WARNED = new java.util.HashMap<>();

    private record BreakWarning(GlobalPos core, long at) {
    }

    // Breaking a core: only whoever built it (or an admin) can, and while anyone's gold is in it, only by breaking it
    // a second time within 10 seconds of the warning
    @SubscribeEvent
    public static void onBreak(net.neoforged.neoforge.event.level.block.BreakBlockEvent event) {
        if (!event.getState().is(ModBlocks.DATA_CENTER_CORE.get()) || !(event.getPlayer() instanceof ServerPlayer player)) return;
        ServerLevel level = player.level();
        GlobalPos key = key(level, event.getPos());
        DataCenterBank bank = DataCenterBank.get(level.getServer());
        java.util.UUID builder = bank.builder(key);
        boolean admin = player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);
        if (builder != null && !builder.equals(player.getUUID()) && !admin) {
            event.setCanceled(true);
            event.setNotifyClient(true);
            player.sendOverlayMessage(Component.literal("Only whoever built this Data Center Core can take it down").withStyle(ChatFormatting.RED));
            return;
        }
        Map<java.util.UUID, Long> held = bank.holders(key);
        if (held.isEmpty()) return;
        BreakWarning warned = WARNED.get(player.getUUID());
        long now = level.getGameTime();
        if (warned != null && warned.core().equals(key) && now - warned.at() <= CONFIRM_TICKS) {
            WARNED.remove(player.getUUID());
            return;   // they meant it
        }
        event.setCanceled(true);
        event.setNotifyClient(true);
        WARNED.put(player.getUUID(), new BreakWarning(key, now));
        long total = 0;
        for (long n : held.values()) total += n;
        player.sendSystemMessage(Component.literal("⚠ This core holds " + GoldMoney.format(total) + " of " + held.size()
            + (held.size() == 1 ? " player's gold" : " players' gold") + ". Destroy it and ALL DATA WILL BE LOST: nobody gets it back.")
            .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        player.sendSystemMessage(Component.literal("Break it again within 10 seconds to pull the plug.").withStyle(ChatFormatting.GRAY));
        level.playSound(null, event.getPos(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 1.0F, 0.5F);
    }

    // The core at `pos` is gone (broken, blown up, replaced: DataCenterCoreBlock.affectNeighborsAfterRemoval):
    // everyone's gold in it is wiped. Each owner is told (now, or when they next log in).
    public static void coreLost(ServerLevel level, BlockPos pos) {
        MinecraftServer server = level.getServer();
        DataCenterBank bank = DataCenterBank.get(server);
        String where = where(key(level, pos));   // (its name goes with it)
        Map<java.util.UUID, Long> lost = bank.wipe(key(level, pos));
        if (lost.isEmpty()) return;
        level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.6F, 1.6F);
        level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.5F, 0.6F);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 40, 0.5, 0.5, 0.5, 0.2);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.02);
        lost.forEach((owner, nuggets) -> {
            ServerPlayer player = server.getPlayerList().getPlayer(owner);
            if (player == null) bank.addLostOffline(owner, nuggets);
            else tellLost(player, nuggets, where);
        });
    }

    private static void tellLost(ServerPlayer player, long nuggets, @Nullable String where) {
        player.sendSystemMessage(Component.literal("⚠ ALL DATA WAS LOST ⚠").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        player.sendSystemMessage(tag().append(Component.literal((where == null ? "A Data Center Core of yours" : "The Data Center Core at " + where)
            + " was destroyed. Your ").withStyle(ChatFormatting.RED))
            .append(Component.literal(GoldMoney.format(nuggets)).withStyle(ChatFormatting.GOLD))
            .append(Component.literal(" in it is gone.").withStyle(ChatFormatting.RED)));
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(5, 50, 20));
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
            Component.literal("ALL DATA WAS LOST").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
            Component.literal("-" + GoldMoney.format(nuggets)).withStyle(ChatFormatting.GOLD)));
        player.level().playSound(null, player.blockPosition(), SoundEvents.WITHER_HURT, SoundSource.PLAYERS, 0.5F, 0.6F);
    }

    @SubscribeEvent
    public static void onLogin(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        long lost = DataCenterBank.get(player.level().getServer()).takeLostOffline(player.getUUID());
        if (lost > 0) tellLost(player, lost, null);
    }

    // ── frozen: more of your gold in a core than its cooled racks hold (safe, but stuck) ──

    // Works out (the core's chunk loaded) how many of this core's racks are cooled, records it (DataCenterBank: each
    // player's share there is frozen while it's more than those hold), sets each rack's look (red blinking when hot),
    // and tells whoever has gold in it when their share freezes or thaws. How many are cooled.
    public static int checkCooling(ServerLevel level, BlockPos core) {
        GlobalPos key = key(level, core);
        DataCenterBank bank = DataCenterBank.get(level.getServer());
        if (!level.getBlockState(core).is(ModBlocks.DATA_CENTER_CORE.get())) return 0;
        int cooled = rackCount(level, core, true).cooled();
        Map<java.util.UUID, Long> holders = bank.holders(key);
        Map<java.util.UUID, Boolean> before = new java.util.HashMap<>();
        for (java.util.UUID id : holders.keySet()) before.put(id, bank.isFrozen(id, key));
        bank.setCooledRacks(key, cooled);
        for (Map.Entry<java.util.UUID, Long> e : holders.entrySet()) {
            boolean frozen = bank.isFrozen(e.getKey(), key);
            if (frozen == before.get(e.getKey())) continue;
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(e.getKey());
            if (player == null) continue;
            player.sendSystemMessage(tag().append(frozen
                ? Component.literal("Your " + Markets.nuggetsText(e.getValue()) + " in the data center at " + where(key) + " is FROZEN: its cooled racks only hold "
                    + Markets.nuggetsText(capacity(cooled)) + ". It's safe, but you can't take it out or spend it till more racks are cooled.").withStyle(ChatFormatting.RED)
                : Component.literal("The data center at " + where(key) + " has enough cooled racks again: your " + Markets.nuggetsText(e.getValue())
                    + " there is unfrozen.").withStyle(ChatFormatting.GREEN)));
            sync(player);
        }
        return cooled;
    }

    // every 5 seconds, each core whose chunk is loaded (an unloaded one keeps what it last was)
    @SubscribeEvent
    public static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 100 != 37) return;
        for (GlobalPos core : DataCenterBank.get(server).allCores()) {
            ServerLevel level = server.getLevel(core.dimension());
            if (level != null && level.isLoaded(core.pos())) checkCooling(level, core.pos());
        }
        // market cash waiting for room: in as room turns up (racks cooled, a core put to use)
        for (java.util.UUID id : Markets.data(server).waiting()) {
            if (settle(server, id) <= 0) continue;
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) sync(player);
        }
    }

    // Market cash (Bitcoin sold, startups that made it) goes into the E-Wallet, but it has to fit in their data
    // centers: as much as there's room for moves into their cores (the ones they have gold in or built, each up to
    // what its cooled racks hold for them: never frozen by it). The rest WAITS (safe, counted in their balance and on
    // the leaderboard, but not spendable) and comes in as room turns up: they take some out, cool more racks, or put
    // gold in at another core. How much moved.
    public static long settle(MinecraftServer server, java.util.UUID id) {
        Markets.Data markets = Markets.data(server);
        long cash = markets.cash(id);
        if (cash <= 0) return 0;
        DataCenterBank bank = DataCenterBank.get(server);
        java.util.Set<GlobalPos> cores = new java.util.LinkedHashSet<>();
        for (Map.Entry<GlobalPos, Long> e : bank.cores(id)) cores.add(e.getKey());
        cores.addAll(bank.built(id));
        long moved = 0;
        for (GlobalPos core : cores) {
            Integer racks = bank.cooledRacks(core);
            if (racks == null || !running(server, core)) continue;
            long room = capacity(racks) - bank.at(id, core);
            if (room <= 0) continue;
            long took = markets.takeCash(id, Math.min(room, cash - moved));
            bank.add(id, core, took);
            moved += took;
            if (moved >= cash) break;
        }
        return moved;
    }

    // market cash still waiting for room in their data centers
    public static long waiting(ServerPlayer player) {
        return Markets.data(player.level().getServer()).cash(player.getUUID());
    }

    static final String WAITING_TEXT = "Your market cash is waiting for room: it has to fit in your data centers (8 gold a cooled rack each). Put gold in at a Data Center Core, or cool more racks; as you take gold out, more comes in.";
    private static final String FROZEN_TEXT = "That gold is frozen: its data center's racks are too hot. Fix the cooling (Coolant Pipes to a Water Pump) and it's yours again.";

    // ── putting gold in, taking it out ──

    // Puts up to `nuggets` of the gold they carry into this core (as much as there's room for them); how much went in
    public static long deposit(ServerPlayer player, BlockPos core, long nuggets) {
        ServerLevel level = player.level();
        if (!level.getBlockState(core).is(ModBlocks.DATA_CENTER_CORE.get())) return 0;
        DataCenterBank bank = DataCenterBank.get(level.getServer());
        GlobalPos key = key(level, core);
        long room = Math.max(0, capacity(countRacks(level, core)) - bank.at(player.getUUID(), key));
        long amount = Math.min(Math.min(nuggets, room), GoldMoney.carried(player));
        if (amount <= 0 || !GoldMoney.take(player, amount)) return 0;
        bank.add(player.getUUID(), key, amount);
        settle(level.getServer(), player.getUUID());
        return amount;
    }

    // Takes up to `nuggets` of their gold out of this one core, into their inventory; how much came out
    public static long withdrawAt(ServerPlayer player, BlockPos core, long nuggets) {
        DataCenterBank bank = DataCenterBank.get(player.level().getServer());
        GlobalPos key = key(player.level(), core);
        long amount = Math.min(nuggets, bank.at(player.getUUID(), key));
        if (amount <= 0) return 0;
        checkCooling(player.level(), core);
        if (bank.isFrozen(player.getUUID(), key)) {
            player.sendSystemMessage(tag().append(Component.literal(FROZEN_TEXT).withStyle(ChatFormatting.RED)));
            return 0;
        }
        long took = takeFrom(bank, player, key, amount);
        GoldMoney.give(player, took);
        return took;
    }

    private static long takeFrom(DataCenterBank bank, ServerPlayer player, GlobalPos key, long amount) {
        long here = bank.at(player.getUUID(), key);
        long took = Math.min(here, amount);
        bank.set(player.getUUID(), key, here - took);
        return took;
    }

    // The E-Wallet: up to `nuggets` of their gold out of ANY of their cores (the fullest first), into their inventory,
    // wherever they are; how much came out
    public static long withdraw(ServerPlayer player, long nuggets) {
        long took = spend(player, nuggets);
        GoldMoney.give(player, took);
        return took;
    }

    // Takes up to `nuggets` out of their E-Wallet (their cores, the fullest first, never what's frozen or waiting), into
    // nothing: the caller puts it somewhere (the inventory, the markets); then waiting market cash fills the room it
    // left. How much it took.
    public static long spend(ServerPlayer player, long nuggets) {
        MinecraftServer server = player.level().getServer();
        long took = DataCenterBank.get(server).take(player.getUUID(), nuggets);
        settle(server, player.getUUID());
        return took;
    }

    // their whole E-Wallet: gold in their cores, and market cash (Markets)
    public static long balance(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        return DataCenterBank.get(server).total(player.getUUID()) + Markets.data(server).cash(player.getUUID());
    }

    // what they can take out or spend now: their whole E-Wallet but what's frozen and what's waiting for room
    public static long available(ServerPlayer player) {
        return DataCenterBank.get(player.level().getServer()).available(player.getUUID());
    }

    // ── the E-Wallet (phone/PhoneScreen's E-Wallet app) ──

    // ── names: whoever built a core can name it; the name shows instead of where it is (the E-Wallet, messages) ──

    public static final int MAX_NAME = 24;

    // did this player build the core (or nobody's recorded as its builder)?
    public static boolean canName(ServerPlayer player, BlockPos core) {
        java.util.UUID builder = DataCenterBank.get(player.level().getServer()).builder(key(player.level(), core));
        return builder == null || builder.equals(player.getUUID());
    }

    // From the core's screen (NameDataCenterPacket): names the core whose screen this player has open. Blank: no name.
    public static void rename(ServerPlayer player, String name) {
        if (!(player.containerMenu instanceof CoreMenu menu) || menu.core() == null) return;
        BlockPos core = menu.core();
        if (!level(player, core)) return;
        if (!canName(player, core)) {
            player.sendSystemMessage(tag().append(Component.literal("Only whoever built this data center can name it.").withStyle(ChatFormatting.RED)));
            return;
        }
        // (plain text only, no colour codes)
        String clean = net.minecraft.util.StringUtil.filterText(name.replace("\u00a7", "")).strip();
        if (clean.length() > MAX_NAME) clean = clean.substring(0, MAX_NAME).strip();
        GlobalPos key = key(player.level(), core);
        DataCenterBank.get(player.level().getServer()).setName(key, clean);
        player.sendSystemMessage(tag().append(Component.literal(clean.isEmpty() ? "Name taken off: it's shown by where it is again."
            : "This data center is now called \"" + clean + "\".").withStyle(ChatFormatting.GREEN)));
        // everyone with gold in it sees the new name on their E-Wallet
        for (java.util.UUID id : DataCenterBank.get(player.level().getServer()).holders(key).keySet()) {
            ServerPlayer holder = player.level().getServer().getPlayerList().getPlayer(id);
            if (holder != null) sync(holder);
        }
        CoreMenu.open(player, core);   // (its title shows the new name)
    }

    private static boolean level(ServerPlayer player, BlockPos core) {
        return player.level().getBlockState(core).is(ModBlocks.DATA_CENTER_CORE.get());
    }

    // the data center's name, if its builder gave it one (DataCenterBank.name); otherwise "Overworld 120, 64, -30"
    static String where(GlobalPos pos) {
        MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        String named = server == null ? null : DataCenterBank.get(server).name(pos);
        if (named != null) return named;
        return coords(pos);
    }

    static String coords(GlobalPos pos) {
        String dim = pos.dimension().identifier().getPath();
        String name = switch (dim) {
            case "overworld" -> "Overworld";
            case "the_nether" -> "Nether";
            case "the_end" -> "The End";
            default -> dim.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + dim.substring(1).replace('_', ' ');
        };
        return name + " " + pos.pos().getX() + ", " + pos.pos().getY() + ", " + pos.pos().getZ();
    }

    // is the core still there? (an unloaded one is taken to be)
    public static boolean running(MinecraftServer server, GlobalPos pos) {
        ServerLevel level = server.getLevel(pos.dimension());
        if (level == null) return false;
        if (!level.isLoaded(pos.pos())) return true;
        return level.getBlockState(pos.pos()).is(ModBlocks.DATA_CENTER_CORE.get());
    }

    // what their phone's E-Wallet shows
    public static void sync(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        DataCenterBank bank = DataCenterBank.get(server);
        settle(server, player.getUUID());
        List<EWalletSyncPacket.Entry> entries = new ArrayList<>();
        for (Map.Entry<GlobalPos, Long> e : bank.cores(player.getUUID())) {
            entries.add(new EWalletSyncPacket.Entry(where(e.getKey()), e.getValue(), running(server, e.getKey()), bank.isFrozen(player.getUUID(), e.getKey())));
        }
        PacketDistributor.sendToPlayer(player, new EWalletSyncPacket(balance(player), available(player), waiting(player), GoldMoney.carried(player), entries));
    }

    // from the phone: "all", or a number of nuggets
    public static void phoneWithdraw(ServerPlayer player, String amount) {
        long want;
        if (amount.equals("all")) want = Long.MAX_VALUE;
        else {
            try {
                want = Long.parseLong(amount.trim());
            } catch (NumberFormatException e) {
                return;
            }
        }
        long took = withdrawWithMessage(player, want);
        if (took > 0) player.level().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6F, 1.3F);
        sync(player);
    }

    private static long withdrawWithMessage(ServerPlayer player, long want) {
        if (want <= 0) return 0;
        long took = withdraw(player, want);
        if (took <= 0 && available(player) <= 0 && waiting(player) > 0 && balance(player) == waiting(player)) {
            player.sendSystemMessage(tag().append(Component.literal(WAITING_TEXT).withStyle(ChatFormatting.GOLD)));
        } else if (took <= 0 && balance(player) > 0) {
            player.sendSystemMessage(tag().append(Component.literal(FROZEN_TEXT).withStyle(ChatFormatting.RED)));
        } else if (took <= 0) {
            player.sendSystemMessage(tag().append(Component.literal("Your E-Wallet is empty. Put gold in at a Data Center Core.").withStyle(ChatFormatting.GRAY)));
        } else {
            player.sendSystemMessage(tag().append(Component.literal("Withdrew ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(GoldMoney.format(took)).withStyle(ChatFormatting.GOLD))
                .append(Component.literal(" (" + GoldMoney.format(balance(player)) + " left)").withStyle(ChatFormatting.GRAY)));
        }
        return took;
    }

    static MutableComponent tag() {
        return Component.literal("[E-Wallet] ").withStyle(ChatFormatting.AQUA);
    }

    // ── /ewallet: everyone (Phone.md > E-Wallet) ──

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ewallet")
            .executes(c -> show(c.getSource()))
            .then(Commands.literal("withdraw")
                .then(Commands.literal("all").executes(c -> withdrawCommand(c.getSource(), Long.MAX_VALUE)))
                .then(Commands.argument("gold", IntegerArgumentType.integer(1))
                    .executes(c -> withdrawCommand(c.getSource(), GoldMoney.fromGold(IntegerArgumentType.getInteger(c, "gold")))))));
    }

    private static int show(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        DataCenterBank bank = DataCenterBank.get(source.getServer());
        long total = balance(player);
        long cash = Markets.data(source.getServer()).cash(player.getUUID());
        player.sendSystemMessage(tag().append(Component.literal("Balance: ").withStyle(ChatFormatting.GRAY))
            .append(Component.literal(GoldMoney.format(total)).withStyle(ChatFormatting.GOLD)));
        for (Map.Entry<GlobalPos, Long> e : bank.cores(player.getUUID())) {
            boolean up = running(source.getServer(), e.getKey());
            player.sendSystemMessage(Component.literal("  " + where(e.getKey()) + ": ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(GoldMoney.format(e.getValue())).withStyle(ChatFormatting.GOLD))
                .append(Component.literal(!up ? " (offline)" : bank.isFrozen(player.getUUID(), e.getKey()) ? " (FROZEN: not enough cooled racks)" : "").withStyle(ChatFormatting.RED)));
        }
        if (cash > 0) player.sendSystemMessage(Component.literal("  Waiting for room: ").withStyle(ChatFormatting.GRAY)
            .append(Component.literal(GoldMoney.format(cash)).withStyle(ChatFormatting.GOLD))
            .append(Component.literal(" (comes in as you take gold out or cool more racks)").withStyle(ChatFormatting.DARK_GRAY)));
        if (total <= 0) player.sendSystemMessage(Component.literal("  Put gold in at a Data Center Core. Take it out anywhere: /ewallet withdraw <gold>").withStyle(ChatFormatting.DARK_GRAY));
        return 1;
    }

    private static int withdrawCommand(CommandSourceStack source, long nuggets) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return withdrawWithMessage(source.getPlayerOrException(), nuggets) > 0 ? 1 : 0;
    }
}
