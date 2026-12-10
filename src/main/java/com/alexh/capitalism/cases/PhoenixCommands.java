package com.alexh.capitalism.cases;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModEntities;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

// Admin commands for Grandpa Phoenix, his rooms and his crates (Cases.md), under /admin (ops):
//  - /admin npc phoenix: he sits exactly where you stand, facing the way you face (any other Grandpa Phoenix goes)
//  - /admin npc phoenix remove: every Grandpa Phoenix goes
//  - /admin npc phoenix progress: YOU go one step on: Boot Camp's chapters, then each crate mission (it counts as done
//    and is reported in, rewards and room keys too); progress <player> next: the same for them
//  - /admin npc phoenix progress <player>: where they are; reset (everything); set <1-9> (Boot Camp's chapter, 9 = done)
//  - /admin npc phoenix roomkey <player>: a new Terrorist Room Key, for someone who lost theirs
//  - crate keys and crate blocks (to place in his rooms) come from the creative menu (the /admin case command is gone)
@EventBusSubscriber(modid = Capitalism.MODID)
public final class PhoenixCommands {

    private static final PermissionCheck OPS = new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER);

    private PhoenixCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("admin").requires(Commands.hasPermission(OPS))
            .then(Commands.literal("npc")
                .then(Commands.literal("phoenix").executes(PhoenixCommands::place)
                    .then(Commands.literal("remove").executes(PhoenixCommands::remove))
                    .then(Commands.literal("roomkey").then(Commands.argument("player", EntityArgument.player())
                        .executes(PhoenixCommands::roomKey)))
                    .then(Commands.literal("progress")
                        .executes(context -> advance(context, context.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player()).executes(PhoenixCommands::show)
                            .then(Commands.literal("next").executes(context -> advance(context, EntityArgument.getPlayer(context, "player"))))
                            .then(Commands.literal("reset").executes(context -> set(context, -1)))
                            .then(Commands.literal("set").then(Commands.argument("chapter", IntegerArgumentType.integer(1, PhoenixQuest.CHAPTERS.size() + 1))
                                .executes(context -> set(context, IntegerArgumentType.getInteger(context, "chapter") - 1)))))))));
    }

    private static List<GrandpaPhoenix> all(CommandSourceStack source) {
        List<GrandpaPhoenix> found = new ArrayList<>();
        for (ServerLevel level : source.getServer().getAllLevels()) found.addAll(level.getEntities(ModEntities.GRANDPA_PHOENIX.get(), m -> true));
        return found;
    }

    private static int place(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        int removed = 0;
        for (GrandpaPhoenix old : all(context.getSource())) {
            old.leave();
            removed++;
        }
        ServerLevel level = player.level();
        GrandpaPhoenix phoenix = new GrandpaPhoenix(ModEntities.GRANDPA_PHOENIX.get(), level);
        phoenix.placeAt(player.position(), player.getYRot());
        level.addFreshEntity(phoenix);
        int moved = removed;
        context.getSource().sendSuccess(() -> Component.literal(moved > 0 ? "Grandpa Phoenix moved here." : "Grandpa Phoenix digs in right here.")
            .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int remove(CommandContext<CommandSourceStack> context) {
        List<GrandpaPhoenix> found = all(context.getSource());
        if (found.isEmpty()) {
            context.getSource().sendFailure(Component.literal("No Grandpa Phoenix here (he has to be in a loaded area)."));
            return 0;
        }
        for (GrandpaPhoenix p : found) p.leave();
        context.getSource().sendSuccess(() -> Component.literal("Grandpa Phoenix is gone.").withStyle(ChatFormatting.YELLOW), true);
        return found.size();
    }

    private static int show(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        int at = PhoenixQuest.chapter(target);
        String name = target.getGameProfile().name();
        String text = at < 0 ? name + " hasn't found Grandpa Phoenix yet."
            : at < PhoenixQuest.CHAPTERS.size() ? name + ": " + PhoenixQuest.describe(target) + " (" + PhoenixQuest.tally(target) + " / " + PhoenixQuest.CHAPTERS.get(at).count() + ")"
            : name + ": " + PhoenixQuest.describe(target);
        context.getSource().sendSuccess(() -> Component.literal(text).withStyle(ChatFormatting.GOLD), false);
        return Math.max(0, PhoenixQuest.steps(target));
    }

    // one step on: a Boot Camp chapter, then each crate mission in turn, counted as done and reported in (rewards too)
    private static int advance(CommandContext<CommandSourceStack> context, ServerPlayer target) {
        String name = target.getGameProfile().name();
        int now = PhoenixQuest.advance(target);
        String text = now < 0 ? name + " already did everything Grandpa Phoenix has (Boot Camp and every crate mission)."
            : name + " is one step on (" + now + " of " + PhoenixQuest.STEPS + "): " + PhoenixQuest.describe(target) + ".";
        if (now < 0) context.getSource().sendFailure(Component.literal(text));
        else context.getSource().sendSuccess(() -> Component.literal(text).withStyle(ChatFormatting.YELLOW), true);
        return Math.max(0, now);
    }

    private static int set(CommandContext<CommandSourceStack> context, int chapter) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        PhoenixQuest.setChapter(target, chapter);
        String name = target.getGameProfile().name();
        context.getSource().sendSuccess(() -> Component.literal(chapter < 0 ? name + "'s progress with Grandpa Phoenix was reset."
            : name + ": " + PhoenixQuest.describe(target) + " (no rewards or room keys given that way).").withStyle(ChatFormatting.YELLOW), true);
        return 1;
    }

    private static int roomKey(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        Crates.give(target, new ItemStack(com.alexh.capitalism.core.ModItems.TERRORIST_ROOM_KEY.get()));
        String name = target.getGameProfile().name();
        context.getSource().sendSuccess(() -> Component.literal(name + " got the " + Crates.ROOM_KEY_NAME + ".").withStyle(ChatFormatting.YELLOW), true);
        return 1;
    }
}
