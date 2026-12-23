package com.alexh.capitalism.core;

import com.alexh.capitalism.Capitalism;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

// Server-wide announcements in chat, by kind, so each player can switch the kinds they don't want off for themselves:
// /notifications (what's on and off), /notifications <kind> on|off, /notifications all on|off. Kept for good
// (ModAttachments.NOTIFICATIONS_OFF). Warnings that matter to play (Blood Moon, the Purge, the morning card...) aren't
// announcements and always come through.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class Notices {

    public enum Kind {
        FRIENDSVILLE("Friendsville: new order batches, the Friendship, the ferry, the Megalodon and the Sand Crab"),
        CASINO("Jackpots and big wins at the slots and the roulette table"),
        CARDS("Rare card pulls and numbered cards destroyed"),
        CRATES("Crate wins from Grandpa Phoenix's keys"),
        FISHING("Rare catches and finished logbooks"),
        BOUNTIES("Bounty standings"),
        BOSSES("First kills on the Boss Chart"),
        TOWN("Town Hall: offices, meetings and votes"),
        MARKETS("The markets' closing bell at nightfall: Bitcoin and AI");

        public final String about;

        Kind(String about) {
            this.about = about;
        }

        public String key() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    private Notices() {
    }

    public static boolean wants(ServerPlayer player, Kind kind) {
        return !player.getData(ModAttachments.NOTIFICATIONS_OFF.get()).contains(kind.key());
    }

    // to every player online who hasn't switched this kind off
    public static void broadcast(MinecraftServer server, Kind kind, Component message, boolean overlay) {
        server.sendSystemMessage(message);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (wants(player, kind)) player.sendSystemMessage(message, overlay);
        }
    }

    private static void set(ServerPlayer player, Kind kind, boolean on) {
        List<String> off = new ArrayList<>(player.getData(ModAttachments.NOTIFICATIONS_OFF.get()));
        off.remove(kind.key());
        if (!on) off.add(kind.key());
        player.setData(ModAttachments.NOTIFICATIONS_OFF.get(), List.copyOf(off));
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        List<String> names = new ArrayList<>(Arrays.stream(Kind.values()).map(Kind::key).toList());
        names.add("all");
        event.getDispatcher().register(Commands.literal("notifications")
            .executes(Notices::list)
            .then(Commands.argument("kind", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(names, b))
                .then(Commands.literal("on").executes(c -> toggle(c, true)))
                .then(Commands.literal("off").executes(c -> toggle(c, false)))));
    }

    private static int list(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        player.sendSystemMessage(Component.literal("Notifications (/notifications <kind> on|off, or all on|off):").withStyle(ChatFormatting.GOLD));
        for (Kind kind : Kind.values()) {
            boolean on = wants(player, kind);
            MutableComponent line = Component.literal("  " + kind.key() + " ").withStyle(ChatFormatting.WHITE)
                .append(Component.literal(on ? "on" : "off").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED))
                .append(Component.literal(": " + kind.about).withStyle(ChatFormatting.GRAY));
            player.sendSystemMessage(line);
        }
        return 1;
    }

    private static int toggle(CommandContext<CommandSourceStack> context, boolean on) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        String which = StringArgumentType.getString(context, "kind").toLowerCase(Locale.ROOT);
        if (which.equals("all")) {
            for (Kind kind : Kind.values()) set(player, kind, on);
            player.sendSystemMessage(Component.literal("All notifications " + (on ? "on." : "off.")).withStyle(ChatFormatting.GOLD));
            return 1;
        }
        for (Kind kind : Kind.values()) {
            if (kind.key().equals(which)) {
                set(player, kind, on);
                player.sendSystemMessage(Component.literal(kind.key() + " notifications " + (on ? "on." : "off.")).withStyle(ChatFormatting.GOLD));
                return 1;
            }
        }
        context.getSource().sendFailure(Component.literal("No notifications called \"" + which + "\". Type /notifications to see them."));
        return 0;
    }
}
