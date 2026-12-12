package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.orders.Friendsville;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.List;

// Taking down the first, plainer towns (OldIslandBuildings), ops only, in Friendsville (Friendsville.md > The town):
//   /admin friendsville clear oldtown          looks within 64 blocks of you for old towns and says what it'd take down
//   /admin friendsville clear oldtown confirm  takes them down
// It finds each old fountain by its look (a quartz pillar under a prismarine bowl), then each old building round it
// where it stands (any of the four ways the town could have faced). Only blocks that are still exactly what the old
// plan put there go (anything changed or added since stays, and so does any chest with something in it): above the
// floor to air, the floor to sand. The old den under the fountain and its shaft are filled back in with sandstone,
// the old town's people leave, and the island forgets the buildings it took down.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class IslandClear {

    private static final PermissionCheck OPS = new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER);
    static final int RANGE = 64;

    private IslandClear() {
    }

    record Found(IslandBuildings.Kind kind, IslandPlan plan, BlockPos origin, Direction facing, double standing) {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("admin").requires(Commands.hasPermission(OPS))
            .then(Commands.literal("friendsville").then(Commands.literal("clear").then(Commands.literal("oldtown")
                .executes(c -> run(c, false))
                .then(Commands.literal("confirm").executes(c -> run(c, true))))
            .then(Commands.literal("npcs").executes(c -> {
                ServerPlayer player = c.getSource().getPlayerOrException();
                if (!Friendsville.in(player)) {
                    c.getSource().sendFailure(Component.literal("Go to Friendsville first (/admin friendsville)."));
                    return 0;
                }
                List<String> gone = prune(player.level());
                for (IslandNpc.Role role : IslandNpc.Role.values()) IslandNpcs.ensure(player.level(), role);
                c.getSource().sendSuccess(() -> Component.literal(gone.isEmpty() ? "Every building on record is still standing; any islander away from theirs has gone."
                    : "Forgot (no longer standing): " + String.join(", ", gone) + ". Their people have gone; everyone else is back at their door.")
                    .withStyle(ChatFormatting.GREEN), true);
                return 1;
            }))
            .then(Commands.literal("water").executes(c -> {
                ServerPlayer player = c.getSource().getPlayerOrException();
                if (!Friendsville.in(player)) {
                    c.getSource().sendFailure(Component.literal("Go to Friendsville first (/admin friendsville)."));
                    return 0;
                }
                int n = settle(player.level(), player.blockPosition(), 24);
                c.getSource().sendSuccess(() -> Component.literal("Woke " + n + " water blocks above the sea within 24 blocks: any with nothing feeding them dry up over the next few seconds.")
                    .withStyle(ChatFormatting.GREEN), true);
                return 1;
            })))));
    }

    private static int run(CommandContext<CommandSourceStack> context, boolean confirm) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        if (!Friendsville.in(player)) {
            context.getSource().sendFailure(Component.literal("Go to Friendsville first (/admin friendsville)."));
            return 0;
        }
        ServerLevel level = player.level();
        BlockPos me = player.blockPosition();
        for (int cx = (me.getX() - RANGE - 40) >> 4; cx <= (me.getX() + RANGE + 40) >> 4; cx++)
            for (int cz = (me.getZ() - RANGE - 40) >> 4; cz <= (me.getZ() + RANGE + 40) >> 4; cz++) level.getChunk(cx, cz);
        List<BlockPos> fountains = fountains(level, me);
        if (fountains.isEmpty()) {
            context.getSource().sendFailure(Component.literal("No old town within " + RANGE + " blocks of you (looking for the old fountain: a quartz pillar under a prismarine bowl)."));
            return 0;
        }
        int total = 0;
        for (BlockPos f : fountains) {
            List<Found> found = find(level, f);
            StringBuilder what = new StringBuilder();
            for (Found x : found) {
                if (!what.isEmpty()) what.append(", ");
                what.append(x.kind.title).append(" (").append((int) Math.round(x.standing * 100)).append("%)");
            }
            if (!confirm) {
                context.getSource().sendSuccess(() -> Component.literal("Old town at " + f.getX() + " " + f.getY() + " " + f.getZ() + ": " + what)
                    .withStyle(ChatFormatting.YELLOW), false);
                continue;
            }
            int blocks = 0;
            fill(level, f);
            for (Found x : found) blocks += x.plan.takeDown(level, x.origin, x.facing);
            settle(level, f, 12);
            IslandData data = IslandData.get(level.getServer());
            for (Found x : found) {
                IslandData.Built b = data.where(x.kind);
                if (b != null && b.pos().equals(x.origin)) data.forget(x.kind);
            }
            for (IslandNpc npc : level.getEntitiesOfClass(IslandNpc.class, new AABB(f).inflate(48, 24, 48))) npc.discard();
            prune(level);
            total += blocks;
            int n = blocks;
            context.getSource().sendSuccess(() -> Component.literal("Took down the old town at " + f.getX() + " " + f.getY() + " " + f.getZ() + ": " + what + " (" + n + " blocks).")
                .withStyle(ChatFormatting.GREEN), true);
        }
        if (!confirm) {
            context.getSource().sendSuccess(() -> Component.literal("Nothing's been touched yet. Only blocks still exactly as the old town built them go (your own builds stay, and chests with things in them). To take it down: /admin friendsville clear oldtown confirm")
                .withStyle(ChatFormatting.GRAY), false);
            return fountains.size();
        }
        context.getSource().sendSuccess(() -> Component.literal("Now stand where the new fountain's middle goes, look the way the town's front should face, and /admin friendsville build town.")
            .withStyle(ChatFormatting.GRAY), false);
        return Math.max(1, total);
    }

    // Forgets every building on record that isn't standing any more (neither the new plan nor the old one is a third
    // there), so nobody's put back at an empty spot; returns their names.
    static List<String> prune(ServerLevel level) {
        IslandData data = IslandData.get(level.getServer());
        List<String> gone = new ArrayList<>();
        for (IslandBuildings.Kind kind : IslandBuildings.Kind.values()) {
            IslandData.Built b = data.where(kind);
            if (b == null) continue;
            BlockPos at = b.pos();
            for (int cx = (at.getX() - 24) >> 4; cx <= (at.getX() + 24) >> 4; cx++)
                for (int cz = (at.getZ() - 24) >> 4; cz <= (at.getZ() + 24) >> 4; cz++) level.getChunk(cx, cz);
            double now = kind.plan().standing(level, at, b.direction(), 2);
            double old = OldIslandBuildings.plan(kind).standing(level, at, b.direction(), 2);
            // (a building whose plan's changed since, still standing as it was: the big mart before it's swapped)
            IslandPlan before = IslandBuildings.previous(kind);
            if (before != null) old = Math.max(old, before.standing(level, at, b.direction(), 2));
            if (Math.max(now, old) < 0.34) {
                data.forget(kind);
                gone.add(kind.title);
            }
        }
        return gone;
    }

    // Wakes the water above the sea within `r` of `at`, so any left with nothing feeding it (the fountain's spill,
    // once the fountain's gone) dries up as water does; water with a source stays as it is.
    static int settle(ServerLevel level, BlockPos at, int r) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(at.getX() - r, Friendsville.SEA, at.getZ() - r, at.getX() + r, Friendsville.SEA + 40, at.getZ() + r)) {
            net.minecraft.world.level.material.FluidState w = level.getFluidState(p);
            if (w.isEmpty() || !w.is(net.minecraft.tags.FluidTags.WATER)) continue;
            level.scheduleTick(p.immutable(), w.getType(), 2 + n % 5);
            n++;
        }
        return n;
    }

    // the old fountains near `me` (their origins: the middle of the basin floor)
    static List<BlockPos> fountains(ServerLevel level, BlockPos me) {
        List<BlockPos> out = new ArrayList<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = me.getX() - RANGE; x <= me.getX() + RANGE; x++) for (int z = me.getZ() - RANGE; z <= me.getZ() + RANGE; z++) {
            for (int y = Friendsville.SEA - 4; y <= Friendsville.SEA + 30; y++) {
                if (!level.getBlockState(p.set(x, y, z)).is(Blocks.QUARTZ_PILLAR)) continue;
                if (level.getBlockState(p.set(x, y + 1, z)).is(Blocks.QUARTZ_PILLAR) && level.getBlockState(p.set(x, y + 2, z)).is(Blocks.QUARTZ_PILLAR)
                    && level.getBlockState(p.set(x, y + 3, z)).is(Blocks.PRISMARINE_BRICKS) && level.getBlockState(p.set(x + 1, y + 3, z)).is(Blocks.PRISMARINE_BRICK_SLAB)) {
                    out.add(new BlockPos(x, y - 1, z));
                }
                break;
            }
        }
        return out;
    }

    // the old fountain and every old building still standing round it, each where it fits best
    static List<Found> find(ServerLevel level, BlockPos f) {
        List<Found> out = new ArrayList<>();
        IslandPlan fountain = OldIslandBuildings.plan(IslandBuildings.Kind.FOUNTAIN);
        out.add(new Found(IslandBuildings.Kind.FOUNTAIN, fountain, f, Direction.NORTH, fountain.standing(level, f, Direction.NORTH, 1)));
        for (OldIslandBuildings.Spot spot : OldIslandBuildings.TOWN) {
            IslandPlan plan = OldIslandBuildings.plan(spot.kind());
            Found best = null;
            for (Direction front : Direction.Plane.HORIZONTAL) {
                Direction left = front.getCounterClockWise();
                Direction facing = switch (spot.faces()) {
                    case 0 -> front.getOpposite();
                    case 1 -> front.getClockWise();
                    case 2 -> left;
                    default -> front;
                };
                BlockPos door = f.relative(front, spot.ahead()).relative(left, spot.left());
                for (int dy = -8; dy <= 8; dy++) {
                    BlockPos origin = door.atY(f.getY() + dy);
                    double s = plan.standing(level, origin, facing, 2);
                    if (best == null || s > best.standing) best = new Found(spot.kind(), plan, origin, facing, s);
                }
            }
            if (best != null && best.standing > 0.5) out.add(best);
        }
        return out;
    }

    // fills the old den and its shaft back in (their air and water to sandstone), before the floor over the shaft goes
    static void fill(ServerLevel level, BlockPos f) {
        BlockState stone = Blocks.SANDSTONE.defaultBlockState();
        int r = OldIslandBuildings.DEN_R, y0 = OldIslandBuildings.DEN_Y - 2, y1 = OldIslandBuildings.DEN_Y + OldIslandBuildings.DEN_H + 1;
        // (never into the new town's den, if it's already dug and they overlap)
        IslandData.Built now = IslandData.get(level.getServer()).where(IslandBuildings.Kind.FOUNTAIN);
        BlockPos keep = now == null || now.pos().equals(f) ? null : now.pos();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            if (x * x + z * z > r * r) continue;
            for (int y = y0; y <= y1; y++) blank(level, p.set(f.getX() + x, y, f.getZ() + z), stone, keep);
        }
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            for (int y = y1; y < f.getY(); y++) blank(level, p.set(f.getX() + x, y, f.getZ() + z), stone, keep);
    }

    private static void blank(ServerLevel level, BlockPos at, BlockState to, BlockPos keep) {
        if (keep != null && IslandFountain.inDen(keep, net.minecraft.world.phys.Vec3.atCenterOf(at))) return;
        BlockState s = level.getBlockState(at);
        if (s.isAir() || s.is(Blocks.WATER) || s.is(Blocks.BUBBLE_COLUMN)) level.setBlock(at, to, Block.UPDATE_CLIENTS);
    }
}
