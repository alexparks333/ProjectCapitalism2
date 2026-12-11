package com.alexh.capitalism.cards;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.friendsville.IslandNpcs;
import com.alexh.capitalism.network.CardPackPacket;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// Admin commands for the trading cards' numbered pools (Friendsville.md > Numbered cards), under /admin (ops):
//  - /admin cards pool <card>: how many of each tier are left, and which numbers are out
//  - /admin cards give <card> <tier>: you get the next free numbered copy (25, 10, 5 or 1), taken from its pool
//  - /admin cards pack <card> [tier]: open a pack with that card last (numbered if a tier's given, from its pool):
//    to see a reveal
@EventBusSubscriber(modid = Capitalism.MODID)
public final class CardCommands {

    private static final PermissionCheck OPS = new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER);

    private CardCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("admin").requires(Commands.hasPermission(OPS))
            .then(Commands.literal("cards")
                .then(Commands.literal("pool").then(card().executes(CardCommands::pool)))
                .then(Commands.literal("give").then(card().then(Commands.argument("tier", IntegerArgumentType.integer(1, 25))
                    .suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("25", "10", "5", "1"), b)).executes(CardCommands::give))))
                .then(Commands.literal("pack").then(card().executes(c -> pack(c, 0))
                    .then(Commands.argument("tier", IntegerArgumentType.integer(1, 25))
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("25", "10", "5", "1"), b))
                        .executes(c -> pack(c, IntegerArgumentType.getInteger(c, "tier"))))))
                .then(Commands.literal("ladder").then(Commands.argument("player", net.minecraft.commands.arguments.EntityArgument.player())
                    .then(Commands.argument("beaten", IntegerArgumentType.integer(0, 4)).executes(CardCommands::ladder))))));
    }

    // /admin cards ladder <player> <beaten>: how many of the Card Shop's challengers they've beaten, in order (CardLadder)
    private static int ladder(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        net.minecraft.server.level.ServerPlayer target = net.minecraft.commands.arguments.EntityArgument.getPlayer(context, "player");
        int beaten = IntegerArgumentType.getInteger(context, "beaten");
        CardLadder.set(target, beaten);
        context.getSource().sendSuccess(() -> Component.literal(target.getName().getString() + " has beaten " + beaten + " of 4 challengers. Packs: Base Set"
            + (CardLadder.unlocked(target, TradingCard.CardSet.MINER_GLORY) ? ", Miner Glory" : "")
            + (CardLadder.unlocked(target, TradingCard.CardSet.END_STONE) ? ", End Stone" : "") + "."), true);
        return beaten;
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> card() {
        return Commands.argument("card", StringArgumentType.word())
            .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(TradingCard.values()).filter(t -> !t.isToken()).map(t -> t.id), b));
    }

    private static TradingCard card(CommandContext<CommandSourceStack> context) {
        TradingCard card = TradingCard.byId(StringArgumentType.getString(context, "card"));
        if (card == null || card.isToken()) context.getSource().sendFailure(Component.literal("No such card."));
        return card == null || card.isToken() ? null : card;
    }

    private static boolean tier(CommandContext<CommandSourceStack> context, int tier) {
        for (int t : Serial.TIERS) if (t == tier) return true;
        context.getSource().sendFailure(Component.literal("The tiers are 25, 10, 5 and 1."));
        return false;
    }

    private static int pool(CommandContext<CommandSourceStack> context) {
        TradingCard card = card(context);
        if (card == null) return 0;
        if (!SerialPool.numbered(card)) {
            context.getSource().sendFailure(Component.literal(card.title + " is " + card.rarity().title + ": only Epics come numbered."));
            return 0;
        }
        SerialPool pool = SerialPool.get(context.getSource().getServer());
        context.getSource().sendSuccess(() -> Component.literal(card.title + "'s numbered pool:").withStyle(ChatFormatting.GOLD), false);
        for (int t : Serial.TIERS) {
            List<Integer> out = pool.out(card, t);
            context.getSource().sendSuccess(() -> Component.literal("  /" + t + " " + Serial.name(t) + ": " + pool.left(card, t) + " of " + t + " left"
                + (out.isEmpty() ? "" : "  (out: " + out + ")")).withColor(Serial.color(t)), false);
        }
        return 1;
    }

    private static int give(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        TradingCard card = card(context);
        int tier = IntegerArgumentType.getInteger(context, "tier");
        if (card == null || !tier(context, tier)) return 0;
        if (!SerialPool.numbered(card)) {
            context.getSource().sendFailure(Component.literal("Only Epics come numbered."));
            return 0;
        }
        Serial serial = SerialPool.get(context.getSource().getServer()).take(card, tier);
        if (serial == null) {
            context.getSource().sendFailure(Component.literal("All " + tier + " of " + card.title + " /" + tier + " are out."));
            return 0;
        }
        IslandNpcs.give(player, SerialPool.stack(card, serial));
        context.getSource().sendSuccess(() -> Component.literal("You get " + card.title + " " + serial.label() + ".").withColor(serial.color()), true);
        return 1;
    }

    private static int pack(CommandContext<CommandSourceStack> context, int tier) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        TradingCard card = card(context);
        if (card == null || (tier != 0 && !tier(context, tier))) return 0;
        Serial serial = null;
        if (tier != 0) {
            if (!SerialPool.numbered(card)) {
                context.getSource().sendFailure(Component.literal("Only Epics come numbered."));
                return 0;
            }
            serial = SerialPool.get(context.getSource().getServer()).take(card, tier);
            if (serial == null) {
                context.getSource().sendFailure(Component.literal("All " + tier + " of " + card.title + " /" + tier + " are out."));
                return 0;
            }
        }
        TradingCard.CardSet set = card.set() == null ? TradingCard.CardSet.BASE : card.set();
        List<TradingCard> cards = new ArrayList<>(set.roll(player.getRandom()).subList(0, set.perPack - 1));
        cards.add(card);
        List<Integer> serials = new ArrayList<>();
        for (int i = 0; i < cards.size(); i++) {
            Serial s = i == cards.size() - 1 ? serial : null;
            serials.add(s == null ? 0 : s.pack());
            IslandNpcs.give(player, SerialPool.stack(cards.get(i), s));
        }
        CardCollection.add(player, cards);
        PacketDistributor.sendToPlayer(player, new CardPackPacket(set.id, cards.stream().map(c -> c.id).toList(), serials));
        return 1;
    }
}
