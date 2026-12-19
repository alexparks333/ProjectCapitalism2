package com.alexh.capitalism.core;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.designer.RichWife;
import com.alexh.capitalism.designer.VillagerLook;
import com.alexh.capitalism.occupation.Job;
import com.alexh.capitalism.occupation.JobData;
import com.alexh.capitalism.occupation.JobEvents;
import com.alexh.capitalism.player.Intoxication;
import com.alexh.capitalism.player.ThirstData;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.npc.villager.Villager;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

// Admin tools for fixing things during a live game (operators only):
//  /admin player <player>                         what they have: jobs and slots, water, food, health, drinks, death tax
//  /admin player <player> heal                     health, food, water and every gold drop full; sober; fire out
//  /admin jobs give <player> <job>                 puts a job straight into a free slot (no /pick, no Changing Star)
//  /admin jobs take <player> <job>                 takes one job away (the slot stays, free)
//  /admin jobs slot <player> <essential|fun> add|remove   one job slot more (a lost Wishing Star) or less (only a free one)
//  /admin stock restock                            every NPC shop's stock back to full now
//  /admin villager look <look|random|clear>        the nearest grown villager (6 blocks) gets that Gender Hat look; clear = none
//  /admin villager richwife paid                   the nearest Rich Wife counts as paid today
@EventBusSubscriber(modid = Capitalism.MODID)
public final class AdminPlayerCommands {

    private static final PermissionCheck OPS = new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER);
    private static final double VILLAGER_RANGE = 6.0;

    private AdminPlayerCommands() {
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("admin").requires(Commands.hasPermission(OPS))
            .then(Commands.literal("player")
                .then(Commands.argument("player", EntityArgument.player())
                    .executes(AdminPlayerCommands::info)
                    .then(Commands.literal("heal").executes(AdminPlayerCommands::heal))))
            .then(Commands.literal("jobs")
                .then(Commands.literal("give")
                    .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("job", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(jobIds(), b))
                            .executes(c -> giveJob(c, true)))))
                .then(Commands.literal("take")
                    .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("job", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(jobIds(), b))
                            .executes(c -> giveJob(c, false)))))
                .then(Commands.literal("slot")
                    .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("kind", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("essential", "fun"), b))
                            .then(Commands.literal("add").executes(c -> slot(c, true)))
                            .then(Commands.literal("remove").executes(c -> slot(c, false)))))))
            .then(Commands.literal("stock")
                .then(Commands.literal("restock").executes(AdminPlayerCommands::restock)))
            .then(Commands.literal("villager")
                .then(Commands.literal("look")
                    .then(Commands.argument("look", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(lookIds(), b))
                        .executes(AdminPlayerCommands::look)))
                .then(Commands.literal("richwife")
                    .then(Commands.literal("paid").executes(AdminPlayerCommands::richWifePaid)))));
    }

    private static List<String> jobIds() {
        return Arrays.stream(Job.values()).map(Job::id).toList();
    }

    private static List<String> lookIds() {
        List<String> ids = new java.util.ArrayList<>(Arrays.stream(VillagerLook.values()).map(l -> l.id).toList());
        ids.add("random");
        ids.add("clear");
        return ids;
    }

    private static int fail(CommandContext<CommandSourceStack> c, String why) {
        c.getSource().sendFailure(Component.literal(why));
        return 0;
    }

    private static void ok(CommandContext<CommandSourceStack> c, String what) {
        c.getSource().sendSuccess(() -> Component.literal(what).withStyle(ChatFormatting.GREEN), true);
    }

    // 31 nuggets -> "3 gold 4 nuggets"
    static String gold(long nuggets) {
        long ingots = nuggets / 9, rest = nuggets % 9;
        if (ingots == 0) return rest + " nugget" + (rest == 1 ? "" : "s");
        return ingots + " gold" + (rest == 0 ? "" : " " + rest + " nugget" + (rest == 1 ? "" : "s"));
    }

    // ── players ──

    private static int info(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        JobData jobs = p.getData(ModAttachments.JOBS.get());
        ThirstData thirst = p.getData(ModAttachments.THIRST.get());
        StringBuilder out = new StringBuilder(p.getGameProfile().name()).append(":");
        for (Job.Category kind : Job.Category.values()) {
            List<String> held = jobs.jobs().stream().filter(j -> j.category == kind).map(j -> j.title).toList();
            out.append("\n ").append(kind.title).append(" jobs (").append(jobs.count(kind)).append(" of ").append(jobs.slots(kind))
                .append(" slots): ").append(held.isEmpty() ? "none" : String.join(", ", held));
        }
        if (jobs.changing()) out.append("\n Changing a job (Changing Star)").append(jobs.released() == null ? "" : ": picking a new " + jobs.released().title + " job");
        out.append("\n Health ").append(Math.round(p.getHealth())).append("/").append(Math.round(p.getMaxHealth()))
            .append(", food ").append(p.getFoodData().getFoodLevel()).append("/20, water ").append(thirst.getThirstInt()).append("/").append(thirst.thirstCap);
        int drinks = Intoxication.today(p);
        if (drinks > 0) out.append(", drinks today ").append(Intoxication.drinks(drinks));
        long owed = com.alexh.capitalism.deathtax.DeathTax.owed(p);
        out.append("\n Death tax owed: ").append(owed > 0 ? gold(owed) : "nothing");
        out.append("\n In ").append(p.level().dimension().identifier()).append(" at ").append(p.blockPosition().toShortString());
        String text = out.toString();
        c.getSource().sendSuccess(() -> Component.literal(text).withStyle(ChatFormatting.YELLOW), false);
        return 1;
    }

    private static int heal(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        if (!p.isAlive()) return fail(c, p.getGameProfile().name() + " is dead: wait till they respawn.");
        p.setHealth(p.getMaxHealth());
        p.clearFire();
        ThirstData thirst = p.getData(ModAttachments.THIRST.get());
        thirst.fillCompletely();
        thirst.resetDamageTimer();
        thirst.fillFoodCompletely(p.getFoodData());
        p.setData(ModAttachments.THIRST.get(), thirst);
        Intoxication.soberUp(p);
        p.sendSystemMessage(Component.literal("An admin patched you up: health, food and water full.").withStyle(ChatFormatting.GOLD));
        ok(c, p.getGameProfile().name() + " is healed: health, food and water full, sober.");
        return 1;
    }

    // ── jobs ──

    private static @Nullable Job job(CommandContext<CommandSourceStack> c) {
        return Job.byId(StringArgumentType.getString(c, "job").toLowerCase(Locale.ROOT));
    }

    private static void saveJobs(ServerPlayer p, JobData data) {
        p.setData(ModAttachments.JOBS.get(), data);
        JobEvents.sync(p);
        com.alexh.capitalism.occupation.JobGate.sync(p);
    }

    private static int giveJob(CommandContext<CommandSourceStack> c, boolean give) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        Job job = job(c);
        if (job == null) return fail(c, "No job called " + StringArgumentType.getString(c, "job") + ". Jobs: " + String.join(", ", jobIds()));
        String name = p.getGameProfile().name();
        JobData data = p.getData(ModAttachments.JOBS.get());
        if (!give) {
            if (!data.remove(job)) return fail(c, name + " isn't a " + job.title + ".");
            saveJobs(p, data);
            p.sendSystemMessage(Component.literal("An admin took away your " + job.title + " job.").withStyle(ChatFormatting.GOLD));
            ok(c, name + " is no longer a " + job.title + " (the " + job.category.title + " slot is free: /admin jobs give, or they pick in /pick).");
            return 1;
        }
        if (data.has(job)) return fail(c, name + " is already a " + job.title + ".");
        if (job.clashesWith() != null && data.has(job.clashesWith())) {
            return fail(c, name + " is a " + job.clashesWith().title + ": they can't also be a " + job.title + ". Take that one first (/admin jobs take).");
        }
        if (!data.hasFreeSlot(job.category)) {
            return fail(c, name + " has no free " + job.category.title + " slot. Take a job first (/admin jobs take) or add a slot (/admin jobs slot "
                + name + " " + job.category.name().toLowerCase(Locale.ROOT) + " add).");
        }
        data.add(job);
        if (data.freePick() && data.full()) data.setFreePick(false);
        saveJobs(p, data);
        p.sendSystemMessage(Component.literal("An admin made you a " + job.title + "!").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
        ok(c, name + " is now a " + job.title + ".");
        return 1;
    }

    private static int slot(CommandContext<CommandSourceStack> c, boolean add) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        String kindName = StringArgumentType.getString(c, "kind").toLowerCase(Locale.ROOT);
        Job.Category kind = kindName.equals("essential") ? Job.Category.ESSENTIAL : kindName.equals("fun") ? Job.Category.FUN : null;
        if (kind == null) return fail(c, "essential or fun.");
        String name = p.getGameProfile().name();
        JobData data = p.getData(ModAttachments.JOBS.get());
        int had = data.slots(kind);
        if (add) {
            if (!data.addSlot(kind)) return fail(c, name + " already has the most " + kind.title + " slots (" + JobData.MAX_SLOTS + ").");
        } else {
            if (had <= 1) return fail(c, name + " has only one " + kind.title + " slot: that one stays.");
            if (data.count(kind) >= had) return fail(c, "Both of " + name + "'s " + kind.title + " slots hold a job. Take one first (/admin jobs take).");
            data.setSlots(kind, had - 1);
        }
        saveJobs(p, data);
        p.sendSystemMessage(Component.literal(add ? "An admin gave you another " + kind.title + " job slot: pick it in /pick."
            : "An admin took away your empty " + kind.title + " job slot.").withStyle(ChatFormatting.GOLD));
        ok(c, name + " now has " + data.slots(kind) + " " + kind.title + " slot" + (data.slots(kind) == 1 ? "" : "s") + ".");
        return 1;
    }

    // ── shops ──

    private static int restock(CommandContext<CommandSourceStack> c) {
        com.alexh.capitalism.npc.NpcStock.get(c.getSource().getServer()).restockNow();
        ok(c, "Every NPC shop is restocked.");
        return 1;
    }

    // ── villagers ──

    private static @Nullable Villager nearestVillager(CommandContext<CommandSourceStack> c) {
        var at = c.getSource().getPosition();
        return c.getSource().getLevel().getEntitiesOfClass(Villager.class, new net.minecraft.world.phys.AABB(at, at).inflate(VILLAGER_RANGE),
                v -> v.isAlive() && !v.isBaby() && v.position().distanceTo(at) <= VILLAGER_RANGE)
            .stream().min(Comparator.comparingDouble(v -> v.position().distanceTo(at))).orElse(null);
    }

    private static int look(CommandContext<CommandSourceStack> c) {
        Villager villager = nearestVillager(c);
        if (villager == null) return fail(c, "Stand within " + (int) VILLAGER_RANGE + " blocks of a grown villager.");
        String id = StringArgumentType.getString(c, "look").toLowerCase(Locale.ROOT);
        VillagerLook had = VillagerLook.of(villager);
        if (id.equals("clear")) {
            if (had == null) return fail(c, "That villager has no Gender Hat look.");
            villager.removeData(ModAttachments.VILLAGER_LOOK);
            villager.removeData(ModAttachments.RICH_WIFE_PAID);
            villager.getOffers().removeIf(o -> o.getResult().is(ModItems.LOYALTY.get()));
            villager.setCustomName(null);
            ok(c, "The villager is back to normal (no look, no name).");
            return 1;
        }
        VillagerLook look = id.equals("random") ? VillagerLook.pick(villager.getRandom())
            : Arrays.stream(VillagerLook.values()).filter(l -> l.id.equals(id)).findFirst().orElse(null);
        if (look == null) return fail(c, "No look called " + id + ". Looks: " + String.join(", ", lookIds()));
        if (had == VillagerLook.RICH_WIFE && look != VillagerLook.RICH_WIFE) {
            villager.removeData(ModAttachments.RICH_WIFE_PAID);
            villager.getOffers().removeIf(o -> o.getResult().is(ModItems.LOYALTY.get()));
        }
        villager.setData(ModAttachments.VILLAGER_LOOK, look.ordinal());
        villager.setCustomName(Component.literal(look.names.get(villager.getRandom().nextInt(look.names.size()))));
        if (look == VillagerLook.RICH_WIFE && had != VillagerLook.RICH_WIFE) RichWife.married(villager);
        ok(c, "The villager is now " + villager.getName().getString() + " (" + look.title + ").");
        return 1;
    }

    private static int richWifePaid(CommandContext<CommandSourceStack> c) {
        Villager villager = nearestVillager(c);
        if (villager == null || !RichWife.is(villager)) return fail(c, "Stand within " + (int) VILLAGER_RANGE + " blocks of a Rich Wife.");
        RichWife.paid(villager);
        ok(c, villager.getName().getString() + " counts as paid today.");
        return 1;
    }
}
