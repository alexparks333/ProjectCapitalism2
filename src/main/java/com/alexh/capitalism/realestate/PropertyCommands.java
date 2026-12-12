package com.alexh.capitalism.realestate;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.economy.GoldMoney;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

// /properties (also /property), RealEstate.md:
//   create <name>              (ops) a new lot from the Survey Stake's two corners
//   delete <name>              (ops)
//   list                       every lot and what it's up to
//   <name>                     one lot: its size, owner, tenant, prices
//   <name> price <gold>        (its owner, an agent) the asking price on its For Sale sign
//   <name> rent <gold>         (its owner, an agent) the rent a day on its For Lease sign
//   <name> sell <player> <gold> (its owner, any owner) an offer: the buyer clicks [Accept] (pays the price) or [Decline]
//   <name> accept / decline     the buyer's answer to an offer (2 minutes)
//   <name> lease <player>      (its owner, an agent) let them build on it; they pay the rent every Minecraft day
//   <name> evict               (its owner) end the lease
@EventBusSubscriber(modid = Capitalism.MODID)
public final class PropertyCommands {

    private static final net.minecraft.server.permissions.PermissionCheck OPS =
        new net.minecraft.server.permissions.PermissionCheck.Require(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);

    private PropertyCommands() {
    }

    private static final SuggestionProvider<CommandSourceStack> NAMES = (context, builder) ->
        SharedSuggestionProvider.suggest(Properties.get(context.getSource().getServer()).all().stream().map(p -> p.name), builder);

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher(), "properties");
        register(event.getDispatcher(), "property");
        // making and removing properties: /admin property create <name> | delete <name> (ops)
        event.getDispatcher().register(Commands.literal("admin").requires(Commands.hasPermission(OPS)).then(Commands.literal("property")
            .then(Commands.literal("create")
                .then(Commands.argument("name", StringArgumentType.word()).executes(PropertyCommands::create)))
            .then(Commands.literal("delete")
                .then(Commands.argument("name", StringArgumentType.word()).suggests(NAMES).executes(PropertyCommands::delete)))));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher, String root) {
        LiteralArgumentBuilder<CommandSourceStack> command = Commands.literal(root)
            .then(Commands.literal("list").executes(PropertyCommands::list))
            .then(Commands.argument("name", StringArgumentType.word()).suggests(NAMES)
                .executes(PropertyCommands::info)
                .then(Commands.literal("price").then(Commands.argument("gold", IntegerArgumentType.integer(0)).executes(c -> price(c, Kind.SALE))))
                .then(Commands.literal("rent").then(Commands.argument("gold", IntegerArgumentType.integer(0)).executes(c -> price(c, Kind.RENT))))
                .then(Commands.literal("sell").then(Commands.argument("player", EntityArgument.player())
                    .then(Commands.argument("gold", IntegerArgumentType.integer(0)).executes(PropertyCommands::sell))))
                .then(Commands.literal("accept").executes(PropertyCommands::accept))
                .then(Commands.literal("decline").executes(PropertyCommands::decline))
                .then(Commands.literal("lease").then(Commands.argument("player", EntityArgument.player()).executes(PropertyCommands::lease)))
                .then(Commands.literal("evict").executes(PropertyCommands::evict)));
        dispatcher.register(command);
    }

    private enum Kind { SALE, RENT }

    // ── messages ──

    private static MutableComponent tag() {
        return Component.literal("[Real Estate] ").withStyle(ChatFormatting.DARK_GREEN);
    }

    private static int ok(CommandSourceStack source, String text) {
        source.sendSuccess(() -> tag().append(Component.literal(text).withStyle(ChatFormatting.WHITE)), false);
        return 1;
    }

    private static int no(CommandSourceStack source, String text) {
        source.sendFailure(tag().append(Component.literal(text).withStyle(ChatFormatting.RED)));
        return 0;
    }

    private static Properties data(CommandContext<CommandSourceStack> c) {
        return Properties.get(c.getSource().getServer());
    }

    // ── the commands ──

    private static int create(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        BlockPos[] corners = SurveyStakeItem.corners(player);
        if (corners[0] == null || corners[1] == null) return no(c.getSource(), "Mark both corners with the Survey Stake first (left-click one, right-click the other).");
        String name = StringArgumentType.getString(c, "name");
        String wrong = data(c).create(name, corners[0], corners[1]);
        if (wrong != null) return no(c.getSource(), wrong);
        Property p = data(c).byName(name);
        corners[0] = corners[1] = null;
        return ok(c.getSource(), "Made lot " + name + " (" + p.width() + " x " + p.length() + "). Put a City Chest on it with what the city wants.");
    }

    private static int delete(CommandContext<CommandSourceStack> c) {
        String name = StringArgumentType.getString(c, "name");
        return data(c).delete(name) ? ok(c.getSource(), "Deleted lot " + name + ".") : no(c.getSource(), "There's no lot called " + name + ".");
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        var all = data(c).all();
        if (all.isEmpty()) return ok(c.getSource(), "There are no lots yet.");
        ok(c.getSource(), all.size() + " lot" + (all.size() == 1 ? "" : "s") + ":");
        for (Property p : all) {
            c.getSource().sendSuccess(() -> Component.literal("  " + p.name + " (" + p.width() + " x " + p.length() + "): ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(Properties.status(p)).withStyle(ChatFormatting.GRAY)), false);
        }
        return all.size();
    }

    private static int info(CommandContext<CommandSourceStack> c) {
        Property p = data(c).byName(StringArgumentType.getString(c, "name"));
        if (p == null) return no(c.getSource(), "There's no lot called " + StringArgumentType.getString(c, "name") + ".");
        return ok(c.getSource(), p.name + ": " + p.width() + " x " + p.length() + " at " + p.minX + ", " + p.minZ + " to " + p.maxX + ", "
            + p.maxZ + "; " + Properties.status(p) + ".");
    }

    private static int price(CommandContext<CommandSourceStack> c, Kind kind) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        Property p = data(c).byName(StringArgumentType.getString(c, "name"));
        if (p == null) return no(c.getSource(), "There's no lot called " + StringArgumentType.getString(c, "name") + ".");
        long nuggets = GoldMoney.fromGold(IntegerArgumentType.getInteger(c, "gold"));
        ServerPlayer player = c.getSource().getPlayerOrException();
        if (!p.ownedBy(player) || !Properties.isAgent(player)) return no(c.getSource(), "Only the Real Estate Agent who owns " + p.name + " can price it.");
        if (kind == Kind.SALE) {
            data(c).setSalePrice(p, nuggets);
            return ok(c.getSource(), p.name + " is for sale for " + GoldMoney.format(nuggets) + " (on its For Sale sign).");
        }
        data(c).setRent(p, nuggets);
        return ok(c.getSource(), p.name + " is for lease, asking " + GoldMoney.format(nuggets) + " a day (on its For Lease sign). The rent is your deal with the tenant: collect it yourself.");
    }

    // ── selling: an offer the buyer accepts (paying the price) or declines ──

    // how long a buyer has to answer an offer (2 minutes)
    public static final long OFFER_TICKS = 2 * 60 * 20;

    // an owner's offer to sell a lot to a player at a price (in nuggets), until a game time
    private record Offer(String lot, java.util.UUID seller, long nuggets, long until) {
    }

    // the offers waiting for an answer, by buyer and lot (kept in memory: a restart drops them)
    private static final java.util.Map<java.util.UUID, java.util.Map<String, Offer>> OFFERS = new java.util.HashMap<>();

    private static MutableComponent button(String text, ChatFormatting color, String command, String hover) {
        return Component.literal(text).withStyle(s -> s.withColor(color).withBold(true)
            .withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand(command))
            .withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(Component.literal(hover))));
    }

    private static int sell(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer seller = c.getSource().getPlayerOrException();
        ServerPlayer buyer = EntityArgument.getPlayer(c, "player");
        Property p = data(c).byName(StringArgumentType.getString(c, "name"));
        if (p == null) return no(c.getSource(), "There's no lot called " + StringArgumentType.getString(c, "name") + ".");
        String wrong = data(c).canSell(seller, p, buyer);
        if (wrong != null) return no(c.getSource(), wrong);
        long nuggets = GoldMoney.fromGold(IntegerArgumentType.getInteger(c, "gold"));
        long now = c.getSource().getServer().overworld().getGameTime();
        OFFERS.computeIfAbsent(buyer.getUUID(), k -> new java.util.HashMap<>()).put(p.name, new Offer(p.name, seller.getUUID(), nuggets, now + OFFER_TICKS));
        buyer.sendSystemMessage(tag().append(Component.literal(seller.getName().getString() + " offers to sell you " + p.name
            + " (" + p.width() + " x " + p.length() + ") for ").withStyle(ChatFormatting.WHITE))
            .append(Component.literal(GoldMoney.format(nuggets)).withStyle(ChatFormatting.GOLD))
            .append(Component.literal(". ").withStyle(ChatFormatting.WHITE))
            .append(button("[Accept]", ChatFormatting.GREEN, "/properties " + p.name + " accept", "Buy it: the gold comes out of your inventory"))
            .append(Component.literal("  "))
            .append(button("[Decline]", ChatFormatting.RED, "/properties " + p.name + " decline", "Turn the offer down"))
            .append(Component.literal("  (2 minutes)").withStyle(ChatFormatting.GRAY)));
        return ok(c.getSource(), "Offered " + p.name + " to " + buyer.getName().getString() + " for " + GoldMoney.format(nuggets)
            + ". It's theirs once they accept (they have 2 minutes).");
    }

    // the buyer's answer: the offer for this lot, if it's still good (null and a message if not)
    private static @org.jspecify.annotations.Nullable Offer takeOffer(CommandContext<CommandSourceStack> c, ServerPlayer buyer, String lot) {
        var mine = OFFERS.get(buyer.getUUID());
        Offer offer = mine == null ? null : mine.remove(lot);
        if (mine != null && mine.isEmpty()) OFFERS.remove(buyer.getUUID());
        if (offer == null || c.getSource().getServer().overworld().getGameTime() > offer.until()) {
            no(c.getSource(), "No one is offering you " + lot + " right now" + (offer != null ? " (the offer ran out)." : "."));
            return null;
        }
        return offer;
    }

    private static int accept(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer buyer = c.getSource().getPlayerOrException();
        String lot = StringArgumentType.getString(c, "name");
        Offer offer = takeOffer(c, buyer, lot);
        if (offer == null) return 0;
        Property p = data(c).byName(lot);
        ServerPlayer seller = c.getSource().getServer().getPlayerList().getPlayer(offer.seller());
        if (p == null || seller == null) return no(c.getSource(), "The seller has to be online for the sale.");
        String wrong = data(c).canSell(seller, p, buyer);
        if (wrong != null) return no(c.getSource(), "The sale is off: " + wrong);
        if (GoldMoney.carried(buyer) < offer.nuggets()) {
            seller.sendSystemMessage(tag().append(Component.literal(buyer.getName().getString() + " couldn't pay for " + p.name + ".").withStyle(ChatFormatting.WHITE)));
            return no(c.getSource(), "You need " + GoldMoney.format(offer.nuggets()) + " on you to buy " + p.name + " (you have "
                + GoldMoney.format(GoldMoney.carried(buyer)) + "). Ask for a new offer once you have it.");
        }
        if (!GoldMoney.take(buyer, offer.nuggets())) return 0;
        GoldMoney.give(seller, offer.nuggets());
        data(c).sell(seller, p, buyer);
        seller.sendSystemMessage(tag().append(Component.literal(buyer.getName().getString() + " bought " + p.name + ": +").withStyle(ChatFormatting.WHITE))
            .append(Component.literal(GoldMoney.format(offer.nuggets())).withStyle(ChatFormatting.GOLD)));
        return ok(c.getSource(), "You now own " + p.name + ": you can build on it.");
    }

    private static int decline(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer buyer = c.getSource().getPlayerOrException();
        String lot = StringArgumentType.getString(c, "name");
        Offer offer = takeOffer(c, buyer, lot);
        if (offer == null) return 0;
        ServerPlayer seller = c.getSource().getServer().getPlayerList().getPlayer(offer.seller());
        if (seller != null) seller.sendSystemMessage(tag().append(Component.literal(buyer.getName().getString() + " turned down " + lot + ".").withStyle(ChatFormatting.WHITE)));
        return ok(c.getSource(), "You turned down " + lot + ".");
    }

    private static int lease(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer agent = c.getSource().getPlayerOrException();
        ServerPlayer tenant = EntityArgument.getPlayer(c, "player");
        Property p = data(c).byName(StringArgumentType.getString(c, "name"));
        if (p == null) return no(c.getSource(), "There's no lot called " + StringArgumentType.getString(c, "name") + ".");
        String wrong = data(c).lease(agent, p, tenant, Properties.today(c.getSource().getServer()));
        if (wrong != null) return no(c.getSource(), wrong);
        // the rent is their own deal (a day, a week, a month), paid by hand: the mod never takes it
        tenant.sendSystemMessage(tag().append(Component.literal("You're leasing " + p.name + " from " + agent.getName().getString()
            + ": you can build on it. Pay them the rent you agreed (/pay). They can end the lease any time.").withStyle(ChatFormatting.WHITE)));
        return ok(c.getSource(), "Leased " + p.name + " to " + tenant.getName().getString() + ". Collect the rent you agreed; end the lease with /properties " + p.name + " evict.");
    }

    private static int evict(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer owner = c.getSource().getPlayerOrException();
        Property p = data(c).byName(StringArgumentType.getString(c, "name"));
        if (p == null) return no(c.getSource(), "There's no lot called " + StringArgumentType.getString(c, "name") + ".");
        String tenant = p.tenantName();
        String wrong = data(c).evict(owner, p);
        if (wrong != null) return no(c.getSource(), wrong);
        return ok(c.getSource(), "Ended " + tenant + "'s lease on " + p.name + ".");
    }
}
