package com.alexh.capitalism.town;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModEntities;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.List;

// Admin commands for the Ol' Mayor (OlMayor.md), under /admin npc (ops):
//  - /admin npc olmayor: he sits exactly where you stand, facing the way you face (any other Ol' Mayor goes)
//  - /admin npc olmayor remove: every Ol' Mayor goes
//  - /admin npc olmayor trunk: his Old Trunk sits exactly where you stand, facing your way (any other goes); trunk remove
//  - /admin npc olmayor key <player>: a new Ol' Mayor's Key (for a lost one)
//  - /admin npc olmayor progress <player>: which chapter they're on; reset (they've never met him); set <chapter> (1-8:
//    8 = the story's done). Only ever by hand.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class OlMayorCommands {

    private static final PermissionCheck OPS = new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER);

    private OlMayorCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("admin").requires(Commands.hasPermission(OPS)).then(Commands.literal("npc")
            .then(Commands.literal("olmayor").executes(OlMayorCommands::place)
                .then(Commands.literal("remove").executes(OlMayorCommands::remove))
                .then(Commands.literal("trunk").executes(OlMayorCommands::placeTrunk)
                    .then(Commands.literal("remove").executes(OlMayorCommands::removeTrunk)))
                .then(Commands.literal("key").then(Commands.argument("player", EntityArgument.player()).executes(OlMayorCommands::key)))
                .then(Commands.literal("progress")
                    .then(Commands.argument("player", EntityArgument.player()).executes(OlMayorCommands::show)
                        .then(Commands.literal("reset").executes(context -> set(context, -1)))
                        .then(Commands.literal("set").then(Commands.argument("chapter", IntegerArgumentType.integer(1, OlMayorQuest.CHAPTERS.size() + 1))
                            .executes(context -> set(context, IntegerArgumentType.getInteger(context, "chapter") - 1)))))))));
    }

    private static List<OlMayor> all(CommandSourceStack source) {
        List<OlMayor> found = new ArrayList<>();
        for (ServerLevel level : source.getServer().getAllLevels()) found.addAll(level.getEntities(ModEntities.OL_MAYOR.get(), m -> true));
        return found;
    }

    private static int place(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        int removed = 0;
        for (OlMayor old : all(context.getSource())) {
            old.leave();
            removed++;
        }
        ServerLevel level = player.level();
        OlMayor mayor = new OlMayor(ModEntities.OL_MAYOR.get(), level);
        mayor.placeAt(player.position(), player.getYRot());
        level.addFreshEntity(mayor);
        int moved = removed;
        context.getSource().sendSuccess(() -> Component.literal(moved > 0 ? "The Ol' Mayor moved here." : "The Ol' Mayor will rock right here.")
            .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int remove(CommandContext<CommandSourceStack> context) {
        List<OlMayor> found = all(context.getSource());
        if (found.isEmpty()) {
            context.getSource().sendFailure(Component.literal("No Ol' Mayor here (he has to be in a loaded area)."));
            return 0;
        }
        for (OlMayor m : found) m.leave();
        context.getSource().sendSuccess(() -> Component.literal("The Ol' Mayor is gone.").withStyle(ChatFormatting.YELLOW), true);
        return found.size();
    }

    private static List<OlMayorTrunk> trunks(CommandSourceStack source) {
        List<OlMayorTrunk> found = new ArrayList<>();
        for (ServerLevel level : source.getServer().getAllLevels()) found.addAll(level.getEntities(ModEntities.OL_MAYOR_TRUNK.get(), t -> true));
        return found;
    }

    private static int placeTrunk(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        int removed = 0;
        for (OlMayorTrunk old : trunks(context.getSource())) {
            old.leave();
            removed++;
        }
        ServerLevel level = player.level();
        OlMayorTrunk trunk = new OlMayorTrunk(ModEntities.OL_MAYOR_TRUNK.get(), level);
        trunk.placeAt(player.position(), Math.round(player.getYRot() / 90.0F) * 90.0F);
        level.addFreshEntity(trunk);
        // step off it: it's solid
        player.teleportTo(player.getX(), player.getY() + 1.2, player.getZ());
        int moved = removed;
        context.getSource().sendSuccess(() -> Component.literal(moved > 0 ? "The Ol' Mayor's Old Trunk moved here." : "The Ol' Mayor's Old Trunk is here.")
            .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int removeTrunk(CommandContext<CommandSourceStack> context) {
        List<OlMayorTrunk> found = trunks(context.getSource());
        if (found.isEmpty()) {
            context.getSource().sendFailure(Component.literal("No Old Trunk here (it has to be in a loaded area)."));
            return 0;
        }
        for (OlMayorTrunk t : found) t.leave();
        context.getSource().sendSuccess(() -> Component.literal("The Old Trunk is gone.").withStyle(ChatFormatting.YELLOW), true);
        return found.size();
    }

    private static int key(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        OlMayorQuest.giveKey(target);
        String name = target.getGameProfile().name();
        context.getSource().sendSuccess(() -> Component.literal(name + " got a new Ol' Mayor's Key.").withStyle(ChatFormatting.YELLOW), true);
        return 1;
    }

    private static int show(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        int at = OlMayorQuest.chapter(target);
        int total = OlMayorQuest.CHAPTERS.size();
        String text = at < 0 ? target.getGameProfile().name() + " hasn't found the Ol' Mayor yet."
            : at >= total ? target.getGameProfile().name() + " finished his story (" + total + " / " + total + "): his trunk is open."
            : target.getGameProfile().name() + " is on chapter " + (at + 1) + " of " + total + ": " + OlMayorQuest.CHAPTERS.get(at).title();
        context.getSource().sendSuccess(() -> Component.literal(text).withStyle(ChatFormatting.GOLD), false);
        return Math.max(0, at);
    }

    private static int set(CommandContext<CommandSourceStack> context, int chapter) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        OlMayorQuest.setChapter(target, chapter);
        String name = target.getGameProfile().name();
        context.getSource().sendSuccess(() -> Component.literal(chapter < 0 ? name + "'s Ol' Mayor story was reset."
            : name + " is now on chapter " + (chapter + 1) + ".").withStyle(ChatFormatting.YELLOW), true);
        return 1;
    }
}
