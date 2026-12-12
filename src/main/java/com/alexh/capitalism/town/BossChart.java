package com.alexh.capitalism.town;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModBlocks;
import com.alexh.capitalism.network.BossChartPacket;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// The Boss Chart (Town.md > The Boss Chart): a billboard in town, a checklist of every boss the SERVER has beaten (the
// mod's five and Minecraft's four: the Ender Dragon, the Wither, the Warden, the Elder Guardian).
// Each boss has a frame on it: until someone kills it, only its black silhouette (so nobody can tell which is which)
// and "???"; the first time it dies anywhere on the server, its frame is painted in full colour, its name shows with
// who felled it, and its box is ticked. Kept with the world (here: boss id -> the first one to fell it), sent to every
// player (network/BossChartPacket) when they join and when a boss falls, drawn by client/BossChartRenderer on the
// board's block (town/BossChartBlock). An admin builds the billboard with /admin npc bosschart and starts the chart
// over with /admin bosschart reset confirm.
@EventBusSubscriber(modid = Capitalism.MODID)
public class BossChart extends SavedData {

    // the bosses, in the order they hang on the board (their entity ids): the mod's five across the top, Minecraft's own
    // four under them
    public enum Boss {
        CRIMSON_REVENANT("crimson_revenant", "Crimson Revenant"),
        GOREFANG("gorefang", "Gorefang"),
        SANGUINE_WITCH("sanguine_witch", "Sanguine Witch"),
        MEGALODON("megalodon", "The Megalodon"),
        SAND_CRAB("sand_crab", "The Sand Crab"),
        ENDER_DRAGON("minecraft", "ender_dragon", "Ender Dragon"),
        WITHER("minecraft", "wither", "The Wither"),
        WARDEN("minecraft", "warden", "The Warden"),
        ELDER_GUARDIAN("minecraft", "elder_guardian", "Elder Guardian");

        public final String ns, id, title;

        Boss(String id, String title) {
            this(Capitalism.MODID, id, title);
        }

        Boss(String ns, String id, String title) {
            this.ns = ns;
            this.id = id;
            this.title = title;
        }

        public static @Nullable Boss of(String id) {
            for (Boss b : values()) if (b.id.equals(id)) return b;
            return null;
        }
    }

    static final Codec<BossChart> CODEC = Codec.unboundedMap(Codec.STRING, Codec.STRING).xmap(m -> {
        BossChart c = new BossChart();
        c.felled.putAll(m);
        return c;
    }, c -> Map.copyOf(c.felled));
    static final SavedDataType<BossChart> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "boss_chart"), BossChart::new, CODEC);
    private static final PermissionCheck OPS = new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER);

    // boss id -> who felled it first ("" if nobody in particular)
    final Map<String, String> felled = new LinkedHashMap<>();

    public static BossChart get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    BossChartPacket packet() {
        List<String> ids = new ArrayList<>(), by = new ArrayList<>();
        for (var e : this.felled.entrySet()) {
            ids.add(e.getKey());
            by.add(e.getValue());
        }
        return new BossChartPacket(ids, by);
    }

    static void syncAll(MinecraftServer server) {
        PacketDistributor.sendToAllPlayers(get(server).packet());
    }

    // a boss is down: the first time, it goes up on the chart and everyone hears
    public static void felled(MinecraftServer server, Boss boss, String by) {
        BossChart chart = get(server);
        if (chart.felled.containsKey(boss.id)) return;
        chart.felled.put(boss.id, by);
        chart.setDirty();
        syncAll(server);
        com.alexh.capitalism.core.Notices.broadcast(server, com.alexh.capitalism.core.Notices.Kind.BOSSES, Component.literal("📋 The Boss Chart: " + boss.title + " has been defeated for the first time"
            + (by.isEmpty() ? "" : ", by " + by) + "! (" + chart.felled.size() + " / " + Boss.values().length + ")")
            .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.level().isClientSide() || dead.level().getServer() == null) return;
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(dead.getType());
        if (id == null) return;
        Boss boss = Boss.of(id.getPath());
        if (boss != null && !boss.ns.equals(id.getNamespace())) boss = null;
        if (boss == null) return;
        LivingEntity killer = dead.getKillCredit();
        felled(dead.level().getServer(), boss, killer instanceof ServerPlayer p ? p.getGameProfile().name() : "");
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) PacketDistributor.sendToPlayer(player, get(player.level().getServer()).packet());
    }

    // ── commands ──

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("admin").requires(Commands.hasPermission(OPS))
            .then(Commands.literal("npc").then(Commands.literal("bosschart").executes(BossChart::build)
                .then(Commands.literal("remove").executes(c -> remove(c, false))
                    .then(Commands.literal("confirm").executes(c -> remove(c, true))))))
            .then(Commands.literal("bosschart").executes(c -> status(c.getSource()))
                .then(Commands.literal("reset").executes(c -> reset(c.getSource(), false))
                    .then(Commands.literal("confirm").executes(c -> reset(c.getSource(), true))))
                .then(Commands.literal("mark").then(Commands.argument("boss", StringArgumentType.word())
                    .suggests((c, b) -> {
                        for (Boss boss : Boss.values()) b.suggest(boss.id);
                        return b.buildFuture();
                    })
                    .executes(c -> mark(c.getSource(), StringArgumentType.getString(c, "boss")))))));
    }

    static int status(CommandSourceStack source) {
        BossChart chart = get(source.getServer());
        StringBuilder sb = new StringBuilder("The Boss Chart: " + chart.felled.size() + " / " + Boss.values().length + " defeated.");
        for (Boss b : Boss.values()) {
            String by = chart.felled.get(b.id);
            sb.append("\n ").append(by == null ? "☐ " : "☑ ").append(b.title).append(by == null ? "" : by.isEmpty() ? " (defeated)" : " (first felled by " + by + ")");
        }
        source.sendSuccess(() -> Component.literal(sb.toString()).withStyle(ChatFormatting.AQUA), false);
        source.sendSuccess(() -> Component.literal("/admin bosschart reset: start it over (every boss back to a silhouette). /admin bosschart mark <boss>: tick one by hand.")
            .withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    // /admin world start (core/WorldStart): the chart wiped, every boss a silhouette again
    public static void resetForStart(MinecraftServer server) {
        BossChart chart = get(server);
        chart.felled.clear();
        chart.setDirty();
        syncAll(server);
    }

    // Starts the chart over: every boss a silhouette again. Without `confirm` it only says what it would do.
    static int reset(CommandSourceStack source, boolean confirm) {
        BossChart chart = get(source.getServer());
        int n = chart.felled.size();
        if (!confirm) {
            source.sendSuccess(() -> Component.literal("This wipes the Boss Chart: the " + n + " boss" + (n == 1 ? "" : "es") + " on it go back to black silhouettes, "
                + "and who felled them first is forgotten. It can't be undone. To go ahead: /admin bosschart reset confirm").withStyle(ChatFormatting.YELLOW), false);
            return 1;
        }
        chart.felled.clear();
        chart.setDirty();
        syncAll(source.getServer());
        source.sendSuccess(() -> Component.literal("The Boss Chart is wiped: every boss is a silhouette again (" + n + " cleared).").withStyle(ChatFormatting.YELLOW), true);
        return 1;
    }

    static int mark(CommandSourceStack source, String id) {
        Boss boss = Boss.of(id);
        if (boss == null) {
            source.sendFailure(Component.literal("No boss called " + id + ". One of: crimson_revenant, gorefang, sanguine_witch, megalodon, sand_crab, ender_dragon, wither, warden, elder_guardian."));
            return 0;
        }
        if (get(source.getServer()).felled.containsKey(boss.id)) {
            source.sendFailure(Component.literal(boss.title + " is already ticked on the Boss Chart."));
            return 0;
        }
        felled(source.getServer(), boss, "");
        source.sendSuccess(() -> Component.literal(boss.title + " is ticked on the Boss Chart.").withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    // ── the billboard ──

    // its blocks: {across (+ the viewer's right), up from the ground, the block}; the board's own block at (0, 3)
    record Piece(int s, int y, BlockState state) {
    }

    // the billboard as it's built now (version 2): two posts 6 tall with a lantern on each, the board 7 wide and 4 tall
    // between them from a block up (its middle bottom block is the chart itself), a slab cap. 9 wide, 7 tall.
    static final int CHART_Y = 1, CHART_Y_V1 = 3;

    static List<Piece> design(Direction front) {
        List<Piece> out = new ArrayList<>();
        BlockState post = Blocks.DARK_OAK_LOG.defaultBlockState();
        BlockState board = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        for (int s = -4; s <= 4; s += 8) {
            for (int y = 0; y <= 5; y++) out.add(new Piece(s, y, post));
            out.add(new Piece(s, 6, Blocks.LANTERN.defaultBlockState()));
        }
        for (int s = -3; s <= 3; s++) for (int y = CHART_Y; y <= CHART_Y + 3; y++) {
            out.add(new Piece(s, y, s == 0 && y == CHART_Y ? ModBlocks.BOSS_CHART.get().defaultBlockState().setValue(BossChartBlock.FACING, front) : board));
        }
        for (int s = -3; s <= 3; s++) out.add(new Piece(s, CHART_Y + 4, Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM)));
        return out;
    }

    // the first, bigger billboard (version 1: 11 wide and 11 tall), kept so one already built can still be taken down
    static List<Piece> designV1(Direction front) {
        List<Piece> out = new ArrayList<>();
        BlockState post = Blocks.DARK_OAK_LOG.defaultBlockState();
        BlockState board = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        // the two big posts, a lantern on each
        for (int s = -5; s <= 5; s += 10) {
            for (int y = 0; y <= 9; y++) out.add(new Piece(s, y, post));
            out.add(new Piece(s, 10, Blocks.LANTERN.defaultBlockState()));
        }
        // the board, 9 wide and 6 tall, three blocks up (its middle bottom block is the chart itself)
        for (int s = -4; s <= 4; s++) for (int y = 3; y <= 8; y++) {
            out.add(new Piece(s, y, s == 0 && y == 3 ? ModBlocks.BOSS_CHART.get().defaultBlockState().setValue(BossChartBlock.FACING, front) : board));
        }
        // a cap along the top, and a step under the board
        for (int s = -4; s <= 4; s++) {
            out.add(new Piece(s, 9, Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM)));
            out.add(new Piece(s, 2, Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP)));
        }
        return out;
    }

    static BlockPos at(BlockPos base, Direction front, Piece p) {
        return base.relative(front.getCounterClockWise(), p.s).above(p.y);
    }

    // /admin npc bosschart: the billboard 4 blocks ahead of the admin, its face toward them, on the ground they stand
    // on. Only built where every block is open (air, grass, flowers...): it never replaces anything.
    static int build(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ServerLevel level = player.level();
        Direction look = player.getDirection();
        Direction front = look.getOpposite();
        BlockPos base = player.blockPosition().relative(look, 4);
        List<Piece> pieces = design(front);
        for (Piece p : pieces) {
            BlockPos pos = at(base, front, p);
            if (!level.getBlockState(pos).canBeReplaced()) {
                context.getSource().sendFailure(Component.literal("The Boss Chart doesn't fit there: it needs an open space 9 wide and 7 tall, 4 blocks ahead of you"
                    + " (it never replaces anything). In the way: " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + "."));
                return 0;
            }
        }
        for (Piece p : pieces) {
            BlockState state = p.state;
            if (state.hasProperty(BlockStateProperties.AXIS)) state = state.setValue(BlockStateProperties.AXIS, Direction.Axis.Y);
            level.setBlock(at(base, front, p), state, Block.UPDATE_ALL);
        }
        context.getSource().sendSuccess(() -> Component.literal("📋 The Boss Chart stands here, facing you. Its bosses show as they're beaten on this server ("
            + get(level.getServer()).felled.size() + " / " + Boss.values().length + " so far). Start it over: /admin bosschart reset").withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    // /admin npc bosschart remove [confirm]: the nearest billboard (its chart block within 16 blocks), either size.
    // Without confirm it only says what it would do; with it, the billboard's own blocks go (back to air: anything else,
    // a player's blocks, the ground, stays). The chart itself (who's beaten) is kept.
    static int remove(CommandContext<CommandSourceStack> context, boolean confirm) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ServerLevel level = player.level();
        BlockPos near = player.blockPosition(), chartPos = null;
        double best = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(near.offset(-16, -12, -16), near.offset(16, 12, 16))) {
            if (level.getBlockState(p).is(ModBlocks.BOSS_CHART.get()) && p.distSqr(near) < best) {
                best = p.distSqr(near);
                chartPos = p.immutable();
            }
        }
        if (chartPos == null) {
            context.getSource().sendFailure(Component.literal("No Boss Chart within 16 blocks."));
            return 0;
        }
        Direction front = level.getBlockState(chartPos).getValue(BossChartBlock.FACING);
        // which size it is: the one more of whose blocks are there
        BlockPos baseNew = chartPos.below(CHART_Y), baseOld = chartPos.below(CHART_Y_V1);
        List<Piece> now = design(front), old = designV1(front);
        boolean isOld = matches(level, baseOld, front, old) > matches(level, baseNew, front, now);
        BlockPos base = isOld ? baseOld : baseNew;
        List<Piece> pieces = isOld ? old : now;
        if (!confirm) {
            BlockPos c = chartPos;
            context.getSource().sendSuccess(() -> Component.literal("This takes down the Boss Chart billboard at " + c.getX() + " " + c.getY() + " " + c.getZ()
                + (isOld ? " (the old big one)" : "") + ": its posts, board, cap and lanterns go (nothing else). Who's beaten is kept. To go ahead: /admin npc bosschart remove confirm")
                .withStyle(ChatFormatting.YELLOW), false);
            return 1;
        }
        int n = 0;
        // the chart block last, so its renderer never draws a half-taken board
        for (Piece p : pieces) {
            BlockPos pos = at(base, front, p);
            if (p.state.is(ModBlocks.BOSS_CHART.get()) || !level.getBlockState(pos).is(p.state.getBlock())) continue;
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            n++;
        }
        level.setBlock(chartPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        int gone = n + 1;
        context.getSource().sendSuccess(() -> Component.literal("The Boss Chart billboard is down (" + gone + " blocks). Put one up again with /admin npc bosschart.")
            .withStyle(ChatFormatting.YELLOW), true);
        return 1;
    }

    private static int matches(ServerLevel level, BlockPos base, Direction front, List<Piece> pieces) {
        int hits = 0;
        for (Piece p : pieces) if (level.getBlockState(at(base, front, p)).is(p.state.getBlock())) hits++;
        return hits;
    }
}
