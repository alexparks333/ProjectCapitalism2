package com.alexh.capitalism.orders;

import com.alexh.capitalism.Capitalism;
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
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

// Admin commands for the Order Board (OrderBoard.md), under /admin (ops):
//  - /admin npc orderboard: an Order Board 2 blocks in front of you, facing you (3 wide, 2 tall: stand back and look
//    at where its bottom middle goes)
//  - /admin npc orderboard remove: the nearest Order Board within 8 blocks comes down (the orders stay: they're the
//    server's, not the board's)
//  - /admin orderboard newbatch: a new batch of orders right now (the old ones come down, filled or not)
//  - /admin npc ferry: in Friendsville, moors the ferry home (FerryBoat) in the first open water ahead, bow the way you look, slid clear of a dock; remove [confirm] takes the nearest away
//    on the mainland, moors the ferry TO Friendsville there: hidden until the town is Best Friends (300 orders); show makes the hidden ones appear now
//  - /admin friendsville: to Friendsville (orders/Friendsville) any time; /admin friendsville home: back to where you left from
@EventBusSubscriber(modid = Capitalism.MODID)
public final class OrderBoardCommands {

    private static final PermissionCheck OPS = new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER);

    private OrderBoardCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("admin").requires(Commands.hasPermission(OPS))
            .then(Commands.literal("npc")
                .then(Commands.literal("ferry").executes(OrderBoardCommands::ferry)
                    .then(Commands.literal("remove").executes(c -> ferryRemove(c, false))
                        .then(Commands.literal("confirm").executes(c -> ferryRemove(c, true))))
                    .then(Commands.literal("show").executes(c -> {
                        FerryBoat.previewing = true;
                        int n = FerryBoat.reveal(c.getSource().getServer(), true);
                        c.getSource().sendSuccess(() -> Component.literal(n + " hidden ferr" + (n == 1 ? "y" : "ies") + " appeared (only where it's loaded and there's open water). They stay up till the server restarts or the Friendship is set (then they hide again below Best Friends).")
                            .withStyle(ChatFormatting.GREEN), true);
                        return n;
                    })))
                .then(Commands.literal("orderboard").executes(OrderBoardCommands::place)
                    .then(Commands.literal("remove").executes(OrderBoardCommands::remove))))
            .then(Commands.literal("orderboard").then(Commands.literal("newbatch").executes(OrderBoardCommands::newBatch)))
            .then(Commands.literal("friendsville").executes(OrderBoardCommands::friendsville)
                .then(Commands.literal("home").executes(OrderBoardCommands::friendsvilleHome))));
    }

    private static int friendsville(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        if (Friendsville.in(player)) {
            context.getSource().sendFailure(Component.literal("You're already in Friendsville. (/admin friendsville home to go back.)"));
            return 0;
        }
        if (!Friendsville.visit(player, true)) {
            context.getSource().sendFailure(Component.literal("Friendsville's world isn't loaded (data/capitalism/dimension/friendsville.json)."));
            return 0;
        }
        return 1;
    }

    private static int friendsvilleHome(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        if (!Friendsville.in(player)) {
            context.getSource().sendFailure(Component.literal("You're not in Friendsville."));
            return 0;
        }
        return Friendsville.home(player) ? 1 : 0;
    }

    private static int ferry(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        Direction look = player.getDirection();
        ServerLevel level = player.level();
        boolean island = Friendsville.in(player);
        // the water ahead: the first open water surface from 2 blocks out (past a dock you're standing on)
        BlockPos water = null;
        for (int d = 2; d <= 16 && water == null; d++) {
            BlockPos ahead = player.blockPosition().relative(look, d);
            if (island) {
                BlockPos p = ahead.atY(Friendsville.SEA);
                if (level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER) && level.getBlockState(p.above()).isAir()) water = p;
                continue;
            }
            for (int y = ahead.getY() + 2; y >= ahead.getY() - 6; y--) {
                BlockPos p = ahead.atY(y);
                if (level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER) && level.getBlockState(p.above()).isAir()) {
                    water = p;
                    break;
                }
            }
        }
        if (water == null) {
            context.getSource().sendFailure(Component.literal("No open water ahead: stand at the water's edge (or on the dock) looking out over the water."));
            return 0;
        }
        // where it fits: slid out from the dock, or sideways along it, as little as it takes
        BlockPos stern = FerryBoat.findFit(level, water, look);
        if (stern == null) {
            BlockPos in = FerryBoat.blocker(level, water, look);
            context.getSource().sendFailure(Component.literal("The ferry doesn't fit anywhere near there: it needs about 26 x 9 blocks of water and air"
                + " (it never replaces anything)" + (in == null ? "." : "; the first thing in the way is at " + in.getX() + " " + in.getY() + " " + in.getZ() + ".")
                + " Try further along the dock, or looking out to more open water."));
            return 0;
        }
        BlockPos w = stern;
        String moved = stern.equals(water) ? "" : " (moved a little to clear the dock)";
        if (!island) {
            // the mainland: a hidden mooring, the ship appears when the town's Best Friends with Friendsville
            Friendsville data = Friendsville.get(level.getServer());
            data.moor(level.dimension().identifier().toString(), stern, look);
            boolean open = OrderBoard.level(OrderBoard.get(level.getServer()).filledTotal()) >= Friendsville.FERRY_LEVEL;
            if (open) FerryBoat.reveal(level.getServer(), false);
            context.getSource().sendSuccess(() -> Component.literal(open
                ? "⛵ The ferry to Friendsville is moored, its stern at " + w.getX() + " " + w.getY() + " " + w.getZ() + moved + " (the town's already Best Friends with Friendsville)."
                : "⛵ The ferry's mooring is set at " + w.getX() + " " + w.getY() + " " + w.getZ() + moved + ". It stays HIDDEN until the town is Best Friends with Friendsville ("
                    + OrderBoard.LEVELS[Friendsville.FERRY_LEVEL] + " orders), then it appears. (/admin npc ferry show: make it appear now, to see it.)")
                .withStyle(ChatFormatting.GREEN), true);
            return 1;
        }
        net.minecraft.world.level.levelgen.structure.BoundingBox box = FerryBoat.build(level, stern, look);
        if (box == null) {
            context.getSource().sendFailure(Component.literal("Something's in the way of the ferry there."));
            return 0;
        }
        Friendsville.get(level.getServer()).addFerry(box);
        context.getSource().sendSuccess(() -> Component.literal("⛵ The ferry is moored" + moved + ". Right-click any part of it to sail home.")
            .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    // /admin npc ferry remove [confirm]: the nearest ferry. Without confirm it only says what it would do; with it, the
    // ship's blocks go (back to water and air: anything in its barrels drops) and it's forgotten.
    private static int ferryRemove(CommandContext<CommandSourceStack> context, boolean confirm) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ServerLevel level = player.level();
        Friendsville data = Friendsville.get(level.getServer());
        BlockPos stern;
        Direction facing;
        boolean built;
        if (!Friendsville.in(player)) {
            Friendsville.Mooring m = data.forgetMooring(level.dimension().identifier().toString(), player.blockPosition(), 48, false);
            if (m == null) {
                context.getSource().sendFailure(Component.literal("No ferry moored within 48 blocks."));
                return 0;
            }
            stern = m.sternPos();
            facing = m.direction();
            built = m.built;
        } else {
            net.minecraft.world.level.levelgen.structure.BoundingBox box = data.forgetFerry(player.blockPosition(), 32, false);
            if (box == null) {
                context.getSource().sendFailure(Component.literal("No ferry within 32 blocks."));
                return 0;
            }
            FerryBoat.Placement at = FerryBoat.fromBox(level, box);
            stern = at == null ? null : at.stern();
            facing = at == null ? null : at.facing();
            built = at != null;
        }
        if (!confirm) {
            BlockPos s = stern;
            context.getSource().sendSuccess(() -> Component.literal((built
                ? "This takes the nearest ferry away" + (s == null ? "" : " (its stern at " + s.getX() + " " + s.getY() + " " + s.getZ() + ")")
                    + ": its blocks go back to water and air (anything in its barrels drops), and it's forgotten."
                : "This forgets the nearest ferry" + (s == null ? "" : " (its stern at " + s.getX() + " " + s.getY() + " " + s.getZ() + ")") + ".")
                + " To go ahead: /admin npc ferry remove confirm").withStyle(ChatFormatting.YELLOW), false);
            return 1;
        }
        int gone = built && stern != null ? FerryBoat.unbuild(level, stern, facing) : 0;
        if (Friendsville.in(player)) data.forgetFerry(player.blockPosition(), 32, true);
        else data.forgetMooring(level.dimension().identifier().toString(), player.blockPosition(), 48, true);
        context.getSource().sendSuccess(() -> Component.literal(gone > 0 ? "The ferry's gone: " + gone + " blocks taken away." : "That ferry is forgotten (there were no blocks of it to take away).")
            .withStyle(ChatFormatting.YELLOW), true);
        return 1;
    }

    private static int place(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ServerLevel level = player.level();
        Direction look = player.getDirection();
        BlockPos center = player.blockPosition().relative(look, 2);
        if (!OrderBoardBlock.place(level, center, look.getOpposite())) {
            context.getSource().sendFailure(Component.literal("Not enough room: the Order Board needs a free space 3 wide and 2 tall, 2 blocks in front of you."));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("An Order Board is up, facing you. Friendsville's orders are on it.")
            .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int remove(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ServerLevel level = player.level();
        BlockPos best = null;
        double bestD = 64.0;
        for (BlockPos p : BlockPos.betweenClosed(player.blockPosition().offset(-8, -4, -8), player.blockPosition().offset(8, 4, 8))) {
            if (level.getBlockState(p).getBlock() instanceof OrderBoardBlock && p.distSqr(player.blockPosition()) < bestD) {
                best = p.immutable();
                bestD = p.distSqr(player.blockPosition());
            }
        }
        if (best == null) {
            context.getSource().sendFailure(Component.literal("No Order Board within 8 blocks."));
            return 0;
        }
        OrderBoardBlock.removeAll(level, best);
        context.getSource().sendSuccess(() -> Component.literal("The Order Board is down. (Its orders are kept: put a board back up to see them.)")
            .withStyle(ChatFormatting.YELLOW), true);
        return 1;
    }

    private static int newBatch(CommandContext<CommandSourceStack> context) {
        OrderBoard.get(context.getSource().getServer()).newBatchNow(context.getSource().getServer());
        context.getSource().sendSuccess(() -> Component.literal("A new batch of Friendsville orders is up.").withStyle(ChatFormatting.GREEN), true);
        return 1;
    }
}
