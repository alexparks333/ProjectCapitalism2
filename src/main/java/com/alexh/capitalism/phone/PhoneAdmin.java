package com.alexh.capitalism.phone;

import com.alexh.capitalism.Capitalism;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// /admin phone (ops): the phone book everyone shares (Phone.md). list: everyone in it; forget <name>: takes someone out
// with every conversation they're in (for players who'll never be back, like test accounts). Someone online can't be
// forgotten (they'd come straight back).
@EventBusSubscriber(modid = Capitalism.MODID)
public final class PhoneAdmin {

    private static final PermissionCheck OPS = new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER);

    private PhoneAdmin() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("admin").requires(Commands.hasPermission(OPS))
            .then(Commands.literal("phone")
                .then(Commands.literal("list").executes(PhoneAdmin::list))
                .then(Commands.literal("forget").then(Commands.argument("name", StringArgumentType.word())
                    .suggests((c, b) -> SharedSuggestionProvider.suggest(names(c.getSource().getServer()), b))
                    .executes(PhoneAdmin::forget)))));
    }

    private static List<String> names(MinecraftServer server) {
        List<String> out = new ArrayList<>();
        for (PhoneData.Contact c : PhoneData.get(server).contacts().values()) out.add(c.name());
        out.sort(String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    private static int list(CommandContext<CommandSourceStack> context) {
        MinecraftServer server = context.getSource().getServer();
        List<Map.Entry<UUID, PhoneData.Contact>> all = new ArrayList<>(PhoneData.get(server).contacts().entrySet());
        all.sort(Comparator.comparing(e -> e.getValue().name(), String.CASE_INSENSITIVE_ORDER));
        context.getSource().sendSuccess(() -> Component.literal("Phone book: " + all.size() + " people").withStyle(ChatFormatting.GOLD), false);
        for (Map.Entry<UUID, PhoneData.Contact> e : all) {
            boolean online = server.getPlayerList().getPlayer(e.getKey()) != null;
            String note = PhoneDemo.isDemo(e.getKey()) ? " (made-up demo person)" : online ? " (online)" : "";
            context.getSource().sendSuccess(() -> Component.literal("  " + e.getValue().name() + note).withStyle(ChatFormatting.GRAY), false);
        }
        return all.size();
    }

    private static int forget(CommandContext<CommandSourceStack> context) {
        MinecraftServer server = context.getSource().getServer();
        String name = StringArgumentType.getString(context, "name");
        PhoneData data = PhoneData.get(server);
        List<UUID> matches = new ArrayList<>();
        for (Map.Entry<UUID, PhoneData.Contact> e : data.contacts().entrySet()) {
            if (e.getValue().name().equalsIgnoreCase(name)) matches.add(e.getKey());
        }
        if (matches.isEmpty()) {
            context.getSource().sendFailure(Component.literal("Nobody called " + name + " is in the phone book (/admin phone list)."));
            return 0;
        }
        for (UUID id : matches) {
            if (server.getPlayerList().getPlayer(id) != null) {
                context.getSource().sendFailure(Component.literal(name + " is online: they'd be back in the phone book straight away."));
                return 0;
            }
        }
        for (UUID id : matches) data.forget(id);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) Phone.sync(p);
        int n = matches.size();
        context.getSource().sendSuccess(() -> Component.literal("Took " + name + " out of the phone book" + (n > 1 ? " (" + n + " entries)" : "")
            + ", with their texts.").withStyle(ChatFormatting.GREEN), true);
        return n;
    }
}
