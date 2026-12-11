package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.orders.Friendsville;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// Building Friendsville's town (Friendsville.md > The town), ops only, in Friendsville:
//  - /admin friendsville build town: stand where the fountain's middle goes, looking the way the town's "front" faces.
//    The fountain plaza goes at your feet (and the Crab's Den under it), four avenues run out from it with the
//    buildings along and at the ends of them (LOTS), then the paving, lamps, gardens and the walk to the dock (streets).
//  - /admin friendsville build <piece>: one piece, its door 3 blocks ahead of you facing you (the fountain: its middle
//    at your feet; the fisherman's hut: stand at the water's edge looking out to sea).
// Nothing is ever built over anything but the island's own sand, water, plants and palms: a building in the way of
// something you built is skipped, with where it was blocked. Their NPCs are placed with them (IslandNpcs).
@EventBusSubscriber(modid = Capitalism.MODID)
public final class IslandTown {

    private static final PermissionCheck OPS = new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER);

    private IslandTown() {
    }

    // the island's ground there: the top block that isn't a palm or a plant
    public static int groundY(ServerLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y, z);
        while (p.getY() > level.getMinY()) {
            BlockState s = level.getBlockState(p);
            if (!s.isAir() && !s.is(net.minecraft.world.level.block.Blocks.JUNGLE_LOG) && !s.is(net.minecraft.world.level.block.Blocks.JUNGLE_LEAVES)
                && !s.is(net.minecraft.tags.BlockTags.REPLACEABLE) && !s.is(net.minecraft.world.level.block.Blocks.WATER)) break;
            if (s.is(net.minecraft.world.level.block.Blocks.WATER)) break;
            p.move(Direction.DOWN);
        }
        return p.getY();
    }

    // Builds one piece with its door spot (x, z) at ground level, facing `facing`; null if built, else why not.
    public static String build(ServerLevel level, IslandBuildings.Kind kind, int x, int z, Direction facing) {
        int y = kind == IslandBuildings.Kind.FISH_HUT ? Friendsville.SEA + 1 : groundY(level, x, z);
        BlockPos origin = new BlockPos(x, y, z);
        IslandPlan.Result r = kind.plan().place(level, origin, facing);
        if (!r.built()) {
            BlockPos b = r.blocked();
            return kind.title + ": something's in the way at " + b.getX() + " " + b.getY() + " " + b.getZ()
                + " (" + level.getBlockState(b).getBlock().getName().getString() + ")";
        }
        IslandData.get(level.getServer()).built(kind, origin, facing);
        if (kind == IslandBuildings.Kind.FOUNTAIN) IslandFountain.dig(level, origin);
        IslandNpcs.placeFor(level, kind);
        return null;
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        List<String> pieces = new ArrayList<>(Arrays.stream(IslandBuildings.Kind.values()).map(k -> k.id).toList());
        pieces.add("town");
        event.getDispatcher().register(Commands.literal("admin").requires(Commands.hasPermission(OPS))
            .then(Commands.literal("friendsville").then(Commands.literal("build")
                .then(Commands.argument("piece", StringArgumentType.word())
                    .suggests((c, b) -> SharedSuggestionProvider.suggest(pieces, b))
                    .executes(IslandTown::buildCommand)))));
        event.getDispatcher().register(Commands.literal("admin").requires(Commands.hasPermission(OPS))
            .then(Commands.literal("friendsville")
                .then(Commands.literal("crab").executes(c -> {
                    IslandData.get(c.getSource().getServer()).crabDown(-1000000L);
                    c.getSource().sendSuccess(() -> Component.literal("The Sand Crab will rise the next time someone (not in creative) is down in its den."), true);
                    return 1;
                }))
                .then(Commands.literal("megalodon").executes(c -> {
                    ServerPlayer player = c.getSource().getPlayerOrException();
                    if (!Friendsville.in(player)) {
                        c.getSource().sendFailure(Component.literal("Go to Friendsville first (/admin friendsville)."));
                        return 0;
                    }
                    BlockPos at = BlockPos.containing(player.position().add(player.getLookAngle().multiply(1, 0, 1).normalize().scale(24))).atY(Friendsville.SEA - 8);
                    if (!Megalodon.summon(player.level(), at)) {
                        c.getSource().sendFailure(Component.literal("Look out to sea: 24 blocks ahead of you must be deep water."));
                        return 0;
                    }
                    c.getSource().sendSuccess(() -> Component.literal("The Megalodon is in the water, 24 blocks out. Get in a boat (not in creative) and it'll come for you."), true);
                    return 1;
                }))));
    }

    private static int buildCommand(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        if (!Friendsville.in(player)) {
            context.getSource().sendFailure(Component.literal("Go to Friendsville first (/admin friendsville)."));
            return 0;
        }
        ServerLevel level = player.level();
        String piece = StringArgumentType.getString(context, "piece");
        Direction look = player.getDirection();
        BlockPos at = player.blockPosition();
        if (piece.equals("town")) return town(context, player, level, at, look);
        IslandBuildings.Kind kind = IslandBuildings.Kind.byId(piece);
        if (kind == null) {
            context.getSource().sendFailure(Component.literal("No such piece: " + piece));
            return 0;
        }
        String why;
        if (kind == IslandBuildings.Kind.FOUNTAIN) {
            why = build(level, kind, at.getX(), at.getZ(), look.getOpposite());
            if (why == null) stepBack(player, at, look);
        } else if (kind == IslandBuildings.Kind.FISH_HUT) {
            BlockPos o = at.relative(look, 1);
            why = build(level, kind, o.getX(), o.getZ(), look.getOpposite());
        } else {
            BlockPos o = at.relative(look, 3);
            why = build(level, kind, o.getX(), o.getZ(), look.getOpposite());
        }
        if (why != null) {
            context.getSource().sendFailure(Component.literal(why + ". Nothing was built: move, or clear it."));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("Built " + kind.title + ".").withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    // ── the town's layout ──
    // Offsets from the fountain's middle: `ahead` toward the town's front, `side` to its right. Four avenues 5 wide
    // run out from the plaza; the Card Shop and The Coconut Shack face each other across the front one, the Casino
    // closes the left one, the Friendly Mart the right one, Coral and Old Marlin face each other across the back one
    // and Sandy's cottage closes it.
    public static final int AVENUE = 2;            // half the avenues' width, less the middle
    static final int FRONT_END = 40, BACK_END = 38, LEFT_END = 30, RIGHT_END = 28;

    record Lot(IslandBuildings.Kind kind, int ahead, int side, int faces) {
        // faces: 0 = front, 1 = right, 2 = back, 3 = left
    }

    static final List<Lot> LOTS = List.of(
        new Lot(IslandBuildings.Kind.CARD_SHOP, 26, -9, 1),
        new Lot(IslandBuildings.Kind.TIKI_BAR, 26, 11, 3),
        new Lot(IslandBuildings.Kind.CASINO, 0, -(LEFT_END + 2), 1),
        new Lot(IslandBuildings.Kind.MART, 0, RIGHT_END + 2, 3),
        new Lot(IslandBuildings.Kind.HOUSE_CORAL, -24, -11, 1),
        new Lot(IslandBuildings.Kind.HOUSE_MARLIN, -24, 11, 3),
        new Lot(IslandBuildings.Kind.HOUSE_SANDY, -(BACK_END + 2), 0, 0));

    static BlockPos at(BlockPos center, Direction front, int ahead, int side) {
        return center.relative(front, ahead).relative(front.getClockWise(), side);
    }

    static Direction turn(Direction front, int faces) {
        Direction d = front;
        for (int i = 0; i < faces; i++) d = d.getClockWise();
        return d;
    }

    // the whole town round the fountain at `center`, its front toward `front`
    private static int town(CommandContext<CommandSourceStack> context, ServerPlayer player, ServerLevel level, BlockPos center, Direction front) {
        for (int cx = (center.getX() - 64) >> 4; cx <= (center.getX() + 64) >> 4; cx++)
            for (int cz = (center.getZ() - 64) >> 4; cz <= (center.getZ() + 64) >> 4; cz++) level.getChunk(cx, cz);
        List<String> built = new ArrayList<>(), skipped = new ArrayList<>();
        String why = build(level, IslandBuildings.Kind.FOUNTAIN, center.getX(), center.getZ(), front.getOpposite());
        if (why == null) built.add(IslandBuildings.Kind.FOUNTAIN.title);
        else skipped.add(why);
        for (Lot lot : LOTS) {
            BlockPos door = at(center, front, lot.ahead, lot.side);
            why = build(level, lot.kind, door.getX(), door.getZ(), turn(front, lot.faces));
            if (why == null) built.add(lot.kind.title);
            else skipped.add(why);
        }
        int plazaY = groundY(level, center.getX(), center.getZ());
        streets(level, center, front, plazaY);
        stepBack(player, center, front);
        context.getSource().sendSuccess(() -> Component.literal("Built: " + String.join(", ", built) + ", the avenues, paths, lamps and gardens.").withStyle(ChatFormatting.GREEN), true);
        for (String s : skipped) context.getSource().sendFailure(Component.literal("Skipped " + s + "."));
        context.getSource().sendSuccess(() -> Component.literal("The fisherman's hut goes on the shore: stand at the water's edge looking out to sea, then /admin friendsville build fishhut.")
            .withStyle(ChatFormatting.GRAY), false);
        return built.size();
    }

    // The avenues, a path to every door, lamp posts along them, palm gardens between them and a walk down to the
    // ferry's dock. Paving only ever replaces the island's own sand (never anything built), following the ground.
    static void streets(ServerLevel level, BlockPos center, Direction front, int plazaY) {
        int start = (int) IslandBuildings.PLAZA_R - 1;
        // the avenues
        avenue(level, center, front, start, FRONT_END, 0);
        avenue(level, center, front, start, BACK_END, 2);
        avenue(level, center, front, start, LEFT_END, 3);
        avenue(level, center, front, start, RIGHT_END, 1);
        // a path from each door out to its avenue
        for (Lot lot : LOTS) {
            Direction faces = turn(front, lot.faces);
            BlockPos door = at(center, front, lot.ahead, lot.side);
            for (int k = 1; k <= 12; k++) {
                BlockPos c = door.relative(faces, k);
                for (int w = -1; w <= 1; w++) pave(level, c.relative(faces.getClockWise(), w), w == 0 ? 0 : 1);
            }
        }
        // the walk down to the dock, from the end of the avenue nearest it
        BlockPos dock = Friendsville.dockFoot(level.getServer());
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (int[] end : new int[][]{{FRONT_END, 0}, {-BACK_END, 0}, {0, -LEFT_END}, {0, RIGHT_END}}) {
            BlockPos e = at(center, front, end[0], end[1]);
            double d = e.distSqr(dock);
            if (d < bestD) {
                bestD = d;
                best = e;
            }
        }
        if (best != null && bestD < 140 * 140) walk(level, best, dock.relative(Direction.NORTH));
        // palm gardens in the corners between the avenues
        for (int[] g : new int[][]{{13, 17}, {13, -17}, {-14, 18}, {-14, -18}}) {
            BlockPos c = at(center, front, g[0], g[1]);
            garden(level, c, g[0] * 7 + g[1]);
        }
        // a signpost at each avenue's mouth
        signpost(level, at(center, front, start + 1, AVENUE + 2), front, "Card Shop", "Coconut Shack", "Dock this way");
        signpost(level, at(center, front, -start - 1, -AVENUE - 2), front.getOpposite(), "Coral", "Sandy", "Old Marlin");
        signpost(level, at(center, front, -AVENUE - 2, -start - 1), front.getCounterClockWise(), "The Lucky Shell", "Casino");
        signpost(level, at(center, front, AVENUE + 2, start + 1), front.getClockWise(), "Friendly Mart");
    }

    // One avenue, `dir` (0 front, 1 right, 2 back, 3 left), from `from` to `to` out from the fountain: cut sandstone
    // kerbs, smooth sandstone down the middle with a band of end stone brick every 6 blocks; a lamp post either side
    // every 8 blocks, just off the paving.
    static void avenue(ServerLevel level, BlockPos center, Direction front, int from, int to, int dir) {
        Direction out = turn(front, dir), side = out.getClockWise();
        for (int k = from; k <= to; k++) {
            BlockPos c = center.relative(out, k);
            for (int w = -AVENUE; w <= AVENUE; w++) {
                int kind = Math.abs(w) == AVENUE ? 1 : k % 6 == 0 ? 2 : 0;
                pave(level, c.relative(side, w), kind);
            }
            if (k % 8 == 4) {
                lamp(level, c.relative(side, AVENUE + 1));
                lamp(level, c.relative(side, -AVENUE - 1));
            }
        }
    }

    // a winding-free walk, 3 wide, in a straight line between two spots
    static void walk(ServerLevel level, BlockPos a, BlockPos b) {
        double dx = b.getX() - a.getX(), dz = b.getZ() - a.getZ(), len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1) return;
        java.util.Set<Long> done = new java.util.HashSet<>();
        for (double t = 0; t <= len; t += 0.5) {
            double x = a.getX() + dx * t / len, z = a.getZ() + dz * t / len;
            for (int ox = -1; ox <= 1; ox++) for (int oz = -1; oz <= 1; oz++) {
                BlockPos p = new BlockPos((int) Math.round(x) + ox, 0, (int) Math.round(z) + oz);
                if (done.add(p.asLong())) pave(level, p, ox == 0 && oz == 0 ? 0 : 1);
            }
            if (((int) t) % 10 == 5 && t == Math.floor(t)) lamp(level, new BlockPos((int) Math.round(x - dz / len * 2.6), 0, (int) Math.round(z + dx / len * 2.6)));
        }
    }

    // Paves the ground at (x, z) (any y): 0 smooth sandstone, 1 cut sandstone (the kerb), 2 end stone bricks; only over
    // the island's own sand and sandstone, clearing beach plants off it. Never over water or anything built.
    static void pave(ServerLevel level, BlockPos xz, int kind) {
        int y = groundY(level, xz.getX(), xz.getZ());
        BlockPos g = new BlockPos(xz.getX(), y, xz.getZ());
        BlockState s = level.getBlockState(g);
        if (!s.is(Blocks.SAND) && !s.is(Blocks.SANDSTONE) && !s.is(Blocks.GRASS_BLOCK) && !s.is(Blocks.DIRT)) return;
        BlockState pave = switch (kind) {
            case 1 -> Blocks.CUT_SANDSTONE.defaultBlockState();
            case 2 -> Blocks.END_STONE_BRICKS.defaultBlockState();
            default -> Blocks.SMOOTH_SANDSTONE.defaultBlockState();
        };
        level.setBlock(g, pave, Block.UPDATE_CLIENTS);
        if (level.getBlockState(g.below()).is(Blocks.AIR) || level.getBlockState(g.below()).is(Blocks.WATER))
            level.setBlock(g.below(), Blocks.SANDSTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        for (int k = 1; k <= 3; k++) {
            BlockState above = level.getBlockState(g.above(k));
            if (above.is(BlockTags.REPLACEABLE) && !above.isAir() && !above.is(Blocks.WATER)) level.setBlock(g.above(k), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // a lamp post on the ground at (x, z) if it's the island's own sand and there's room
    static void lamp(ServerLevel level, BlockPos xz) {
        int y = groundY(level, xz.getX(), xz.getZ());
        BlockPos g = new BlockPos(xz.getX(), y, xz.getZ());
        if (!level.getBlockState(g).is(Blocks.SAND) && !level.getBlockState(g).is(Blocks.SANDSTONE)) return;
        for (int k = 1; k <= 4; k++) {
            BlockState s = level.getBlockState(g.above(k));
            if (!s.isAir() && !(s.is(BlockTags.REPLACEABLE) && !s.is(Blocks.WATER))) return;
        }
        IslandPlan p = new IslandPlan();
        IslandBuildings.lampPost(p, 0, 0);
        p.place(level, g.above(0), Direction.NORTH);
    }

    // a little palm garden: a grass bed of flowers and ferns with two palms (only where it's all open sand)
    static void garden(ServerLevel level, BlockPos c, int seed) {
        IslandPlan p = new IslandPlan();
        Block[] flowers = {Blocks.PINK_TULIP, Blocks.ORANGE_TULIP, Blocks.OXEYE_DAISY, Blocks.FERN, Blocks.CORNFLOWER};
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            if (x * x + z * z > 11) continue;
            p.soft(x, 0, z, Blocks.GRASS_BLOCK.defaultBlockState());
            int h = Math.floorMod(x * 31 + z * 17 + seed, 5);
            if (h < 2) p.set(x, 1, z, flowers[Math.floorMod(x * 7 + z * 13 + seed, flowers.length)]);
            else if (h == 2) p.set(x, 1, z, Blocks.SHORT_GRASS);
        }
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            double r = Math.sqrt(x * x + z * z);
            if (r > 3.4 && r <= 4.4) p.set(x, 1, z, IslandBuildings.slab(Blocks.SMOOTH_SANDSTONE_SLAB, false));
        }
        IslandBuildings.palm(p, -1, 1, 6, 0, 1);
        IslandBuildings.palm(p, 2, -1, 4, 1, 0);
        p.set(0, 1, -2, Blocks.AZALEA);
        int y = groundY(level, c.getX(), c.getZ());
        p.place(level, new BlockPos(c.getX(), y, c.getZ()), Direction.NORTH);
    }

    // a signpost: a fence post with a sign on top, facing `toward` (the way you'd walk)
    static void signpost(ServerLevel level, BlockPos xz, Direction toward, String... text) {
        int y = groundY(level, xz.getX(), xz.getZ());
        IslandPlan p = new IslandPlan();
        p.set(0, 1, 0, Blocks.DARK_OAK_FENCE);
        p.sign(0, 2, 0, Blocks.DARK_OAK_SIGN.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.ROTATION_16, 8), text);
        p.place(level, new BlockPos(xz.getX(), y, xz.getZ()), toward);
    }

    // out of the fountain, onto the plaza
    private static void stepBack(ServerPlayer player, BlockPos center, Direction front) {
        BlockPos to = center.relative(front.getOpposite(), 7);
        int y = groundY(player.level(), to.getX(), to.getZ()) + 1;
        player.teleport(new TeleportTransition(player.level(), new Vec3(to.getX() + 0.5, y, to.getZ() + 0.5), Vec3.ZERO,
            player.getYRot(), player.getXRot(), TeleportTransition.DO_NOTHING));
    }
}
