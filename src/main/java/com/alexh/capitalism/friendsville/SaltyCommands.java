package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.fishing.CatchCollection;
import com.alexh.capitalism.fishing.RareCatch;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

// Salty's Logbook for admins (Friendsville.md > Salty's Logbook), like the Fisherman's Collection command
// (town/FishermanCommands):
//  - /admin npc salty logbook <player>: what they've logged of Friendsville's catches, and whether they've had the prize;
//  - /admin npc salty logbook <player> reset: wipes their Logbook (the island catches and the prize; their Fisherman's
//    Collection is kept). Only ever by this command.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class SaltyCommands {

    private static final PermissionCheck OPS = new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER);

    private SaltyCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("admin").requires(Commands.hasPermission(OPS)).then(Commands.literal("npc")
            .then(Commands.literal("salty")
                .then(Commands.literal("logbook")
                    .then(Commands.argument("player", EntityArgument.player()).executes(SaltyCommands::show)
                        .then(Commands.literal("reset").executes(SaltyCommands::reset)))))));
    }

    private static int show(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        CatchCollection c = CatchCollection.of(target);
        StringBuilder sb = new StringBuilder();
        for (RareCatch kind : RareCatch.ISLAND) {
            var e = c.get(kind);
            if (e != null) sb.append("\n  ").append(kind.title).append(" x").append(e.count()).append(e.heaviest() > 0 ? ", heaviest " + e.heaviest() + " lb" : "");
        }
        String text = target.getGameProfile().name() + ": " + c.islandCount() + " / " + CatchCollection.islandTotal() + " in Salty's Logbook"
            + (c.islandClaimed() ? " (prize claimed)" : "") + sb;
        context.getSource().sendSuccess(() -> Component.literal(text).withStyle(ChatFormatting.AQUA), false);
        return c.islandCount();
    }

    private static int reset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        CatchCollection.resetIsland(target);
        context.getSource().sendSuccess(() -> Component.literal(target.getGameProfile().name() + "'s Salty's Logbook was reset.")
            .withStyle(ChatFormatting.YELLOW), true);
        return 1;
    }
}
