package com.alexh.capitalism.casino;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModBlocks;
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

// Admin commands for the casino (Casino.md), under /admin (ops):
//  - /admin npc bigwheel: a Big Wheel exactly where you stand (even between two blocks), facing exactly the way you
//    look (so stand where its middle goes and look toward where people will sit)
//  - /admin npc bigwheel remove: the nearest Big Wheel within 8 blocks goes (its round's bets are given back)
//  - /admin bigwheel reset: the nearest Big Wheel (8 blocks) starts over as if just placed, and its seats find it again
//    (if it ever gets out of step). Bets and winnings are kept.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class CasinoCommands {

    private static final PermissionCheck OPS = new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER);

    private CasinoCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("admin").requires(Commands.hasPermission(OPS))
            .then(Commands.literal("npc")
                .then(Commands.literal("bigwheel").executes(CasinoCommands::place)
                    .then(Commands.literal("remove").executes(CasinoCommands::remove))))
            // /admin bigwheel reset: the nearest wheel starts over as if just placed, and its seats find it again
            .then(Commands.literal("bigwheel").then(Commands.literal("reset").executes(CasinoCommands::reset))));
    }

    private static int place(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ServerLevel level = player.level();
        BlockPos at = player.blockPosition();
        if (!level.getBlockState(at).canBeReplaced()) {
            context.getSource().sendFailure(Component.literal("Stand somewhere open: the Big Wheel's base goes where your feet are."));
            return 0;
        }
        Direction facing = Direction.fromYRot(player.getYRot());
        level.setBlock(at, ModBlocks.BIG_WHEEL.get().defaultBlockState().setValue(WheelBlock.FACING, facing), 3);
        if (level.getBlockEntity(at) instanceof WheelBlockEntity wheel) {
            wheel.place((float) (player.getX() - (at.getX() + 0.5)), (float) (player.getZ() - (at.getZ() + 0.5)), player.getYRot());
        }
        context.getSource().sendSuccess(() -> Component.literal("A Big Wheel stands here, facing the way you look. Put Betting Seats within 16 blocks of it.")
            .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ServerLevel level = player.level();
        WheelBlockEntity wheel = nearest(level, player.blockPosition());
        if (wheel == null) {
            context.getSource().sendFailure(Component.literal("No Big Wheel within 8 blocks."));
            return 0;
        }
        // anyone with its betting screen open: closed (they reopen it from their seat)
        for (ServerPlayer p : level.players()) {
            if (p.containerMenu instanceof WheelMenu && p.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(wheel.getBlockPos())) <= Wheel.SEAT_RANGE * Wheel.SEAT_RANGE * 4) {
                p.closeContainer();
            }
        }
        wheel.resetRounds(level);
        context.getSource().sendSuccess(() -> Component.literal("The Big Wheel starts over: a new betting round, and its seats find it again. Nobody's bets or winnings were touched.")
            .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static WheelBlockEntity nearest(ServerLevel level, BlockPos at) {
        WheelBlockEntity best = null;
        double bestD = 64.0;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-8, -4, -8), at.offset(8, 4, 8))) {
            if (level.getBlockEntity(p) instanceof WheelBlockEntity w && p.distSqr(at) < bestD) {
                best = w;
                bestD = p.distSqr(at);
            }
        }
        return best;
    }

    private static int remove(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ServerLevel level = player.level();
        WheelBlockEntity best = null;
        double bestD = 64.0;
        for (BlockPos p : BlockPos.betweenClosed(player.blockPosition().offset(-8, -4, -8), player.blockPosition().offset(8, 4, 8))) {
            if (level.getBlockEntity(p) instanceof WheelBlockEntity w && p.distSqr(player.blockPosition()) < bestD) {
                best = w;
                bestD = p.distSqr(player.blockPosition());
            }
        }
        if (best == null) {
            context.getSource().sendFailure(Component.literal("No Big Wheel within 8 blocks."));
            return 0;
        }
        best.refundAll(level);
        level.removeBlock(best.getBlockPos(), false);
        context.getSource().sendSuccess(() -> Component.literal("The Big Wheel is gone.").withStyle(ChatFormatting.YELLOW), true);
        return 1;
    }
}
