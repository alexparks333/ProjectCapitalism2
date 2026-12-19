package com.alexh.capitalism.event;

import com.alexh.capitalism.Capitalism;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

// When the natural events come (Events.md > When): The Purge once every events.purgeMinDays-purgeMaxDays days (10-12
// by default), a Blood Moon once every events.bloodMoonMinDays-bloodMoonMaxDays nights (5-8; settings, the admin panel), each day picked at random. The natural ones NEVER land on the same night: a day that
// would clash (with the other's natural day, or with an event already on that night) moves on a day. The Purge is
// announced the morning before, as always (Purge.schedule); a Blood Moon rises at dusk on its day (BloodMoon.scheduleTonight).
// The Mayor's switches (EventSwitchBlock) and the Blood Moon Altar are outside this: the Mayor CAN put both on one night.
// After /admin world start (core/WorldStart) there are START_BUFFER (5) quiet days, then the countdowns start; nothing
// comes before the start. The next days are saved with the world.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class EventSchedule extends SavedData {

    // quiet days before the countdowns start (from /admin world start: core/WorldStart): no natural Purge or Blood Moon in them
    public static final int START_BUFFER = com.alexh.capitalism.core.WorldStart.EVENT_BUFFER;

    private static final Codec<EventSchedule> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.LONG.optionalFieldOf("purge_night", -1L).forGetter(s -> s.purgeNight),
        Codec.LONG.optionalFieldOf("blood_night", -1L).forGetter(s -> s.bloodNight)
    ).apply(i, EventSchedule::new));
    public static final SavedDataType<EventSchedule> TYPE = new SavedDataType<>(
        Identifier.fromNamespaceAndPath(Capitalism.MODID, "event_schedule"), EventSchedule::new, CODEC);

    // the calendar day of the next natural Purge night / Blood Moon night (-1: not picked yet)
    long purgeNight = -1;
    long bloodNight = -1;

    public EventSchedule() {
    }

    private EventSchedule(long purgeNight, long bloodNight) {
        this.purgeNight = purgeNight;
        this.bloodNight = bloodNight;
    }

    public static EventSchedule get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    // (tests) set the next natural nights
    public void set(long purgeNight, long bloodNight) {
        this.purgeNight = purgeNight;
        this.bloodNight = bloodNight;
    }

    public long purgeNight() {
        return this.purgeNight;
    }

    public long bloodNight() {
        return this.bloodNight;
    }

    public static int gap(RandomSource random, int min, int max) {
        return min + random.nextInt(Math.max(0, max - min) + 1);
    }

    // The next natural Purge night after `from`, never on the natural Blood Moon night
    public long pickPurge(long from, RandomSource random) {
        int min = com.alexh.capitalism.core.CapitalismConfig.PURGE_MIN_DAYS.get();
        long night = from + gap(random, min, Math.max(min, com.alexh.capitalism.core.CapitalismConfig.PURGE_MAX_DAYS.get()));
        while (night == this.bloodNight) night++;
        return night;
    }

    public long pickBlood(long from, RandomSource random) {
        int min = com.alexh.capitalism.core.CapitalismConfig.BLOOD_MOON_MIN_DAYS.get();
        long night = from + gap(random, min, Math.max(min, com.alexh.capitalism.core.CapitalismConfig.BLOOD_MOON_MAX_DAYS.get()));
        while (night == this.purgeNight) night++;
        return night;
    }


    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        // (not on the headless game-test server: tests set the calendar themselves and natural events would get in the way)
        if (server.getTickCount() % 100 != 0 || server instanceof net.minecraft.gametest.framework.GameTestServer) return;
        advance(server);
    }

    // picks the next natural nights and starts what's due today (every 5 seconds; the settings tests call it straight)
    public static void advance(MinecraftServer server) {
        // nothing comes before the admin starts the game (/admin world start picks the first nights from then)
        if (!com.alexh.capitalism.core.WorldStart.started(server)) return;
        // the admin turned natural events off (events.naturalEvents)
        if (!com.alexh.capitalism.core.CapitalismConfig.NATURAL_EVENTS.get()) return;
        long today = Purge.today(server);
        EventSchedule s = get(server);
        RandomSource random = server.overworld().getRandom();
        boolean changed = false;
        if (s.purgeNight < 0) {
            s.purgeNight = s.pickPurge(today + START_BUFFER, random);
            changed = true;
        }
        if (s.bloodNight < 0) {
            s.bloodNight = s.pickBlood(today + START_BUFFER, random);
            changed = true;
        }
        // nights that slipped by while the server was off: pick again from today
        if (s.purgeNight < today) {
            s.purgeNight = s.pickPurge(today, random);
            changed = true;
        }
        if (s.bloodNight < today) {
            s.bloodNight = s.pickBlood(today, random);
            changed = true;
        }
        // the morning before a natural Purge: announce it (unless a Blood Moon already has that night: then a day later)
        if (today == s.purgeNight - 1) {
            boolean bloodThatNight = s.bloodNight == s.purgeNight;
            if (bloodThatNight) {
                s.purgeNight++;
            } else {
                Purge.schedule(server);   // false if one is already on or announced: then this one's skipped
                s.purgeNight = s.pickPurge(s.purgeNight, random);
            }
            changed = true;
        }
        // a natural Blood Moon's day: it rises at dusk (a day later if The Purge has tonight)
        if (today == s.bloodNight) {
            if (Purge.claimsTonight(server)) {
                s.bloodNight++;
            } else {
                BloodMoon.scheduleTonight(server);   // false if one is already on or coming: then this one's skipped
                s.bloodNight = s.pickBlood(s.bloodNight, random);
            }
            changed = true;
        }
        if (changed) s.setDirty();
    }

    // /admin event disable|enable, /admin event postpone <days> [bloodmoon|purge] (below)
    // /admin event schedule: the next natural Blood Moon and Purge nights; reroll: picks both again from today with the
    // panel's gaps (events.bloodMoonMinDays...), e.g. after changing them
    @SubscribeEvent
    public static void onRegisterCommands(net.neoforged.neoforge.event.RegisterCommandsEvent event) {
        event.getDispatcher().register(net.minecraft.commands.Commands.literal("admin")
            .requires(net.minecraft.commands.Commands.hasPermission(new net.minecraft.server.permissions.PermissionCheck.Require(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)))
            .then(net.minecraft.commands.Commands.literal("event")
                .then(net.minecraft.commands.Commands.literal("schedule")
                    .executes(c -> schedule(c.getSource(), false))
                    .then(net.minecraft.commands.Commands.literal("reroll").executes(c -> schedule(c.getSource(), true))))
                .then(net.minecraft.commands.Commands.literal("disable").executes(c -> natural(c.getSource(), false)))
                .then(net.minecraft.commands.Commands.literal("enable").executes(c -> natural(c.getSource(), true)))
                .then(net.minecraft.commands.Commands.literal("postpone")
                    .then(net.minecraft.commands.Commands.argument("days", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 100))
                        .executes(c -> postpone(c.getSource(), com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "days"), true, true))
                        .then(net.minecraft.commands.Commands.literal("bloodmoon")
                            .executes(c -> postpone(c.getSource(), com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "days"), true, false)))
                        .then(net.minecraft.commands.Commands.literal("purge")
                            .executes(c -> postpone(c.getSource(), com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "days"), false, true)))))));
    }

    // /admin event disable | enable: natural Blood Moons and Purges off / on again (the panel's events.naturalEvents).
    // Back on, nights that went by while off are picked again from today.
    private static int natural(net.minecraft.commands.CommandSourceStack source, boolean on) {
        if (com.alexh.capitalism.core.CapitalismConfig.NATURAL_EVENTS.get() == on) {
            source.sendFailure(net.minecraft.network.chat.Component.literal("Natural events are already " + (on ? "on." : "off.")));
            return 0;
        }
        com.alexh.capitalism.core.CapitalismConfig.NATURAL_EVENTS.set(on);
        com.alexh.capitalism.core.CapitalismConfig.spec().save();
        String text = on ? "Natural Blood Moons and Purges are back on (/admin event schedule shows when)."
            : "Natural Blood Moons and Purges are off: none come till /admin event enable. A Purge already announced or a Blood Moon already rising still happens (/admin event purge end, /admin event bloodmoon end).";
        source.sendSuccess(() -> net.minecraft.network.chat.Component.literal(text).withStyle(net.minecraft.ChatFormatting.YELLOW), true);
        return 1;
    }

    // /admin event postpone <days> [bloodmoon|purge]: the next natural night(s) come that many days later (both if neither named).
    // Still never both on one night: the one moved steps on a day.
    private static int postpone(net.minecraft.commands.CommandSourceStack source, int days, boolean blood, boolean purge) {
        MinecraftServer server = source.getServer();
        if (!com.alexh.capitalism.core.WorldStart.started(server)) {
            source.sendFailure(net.minecraft.network.chat.Component.literal("The game hasn't started (/admin world start): nothing natural is coming yet."));
            return 0;
        }
        EventSchedule s = get(server);
        if ((!blood || s.bloodNight < 0) && (!purge || s.purgeNight < 0)) {
            source.sendFailure(net.minecraft.network.chat.Component.literal("Nothing's picked yet: try again in a few seconds."));
            return 0;
        }
        if (blood && s.bloodNight >= 0) {
            s.bloodNight += days;
            while (s.bloodNight == s.purgeNight && !purge) s.bloodNight++;
        }
        if (purge && s.purgeNight >= 0) {
            s.purgeNight += days;
            while (s.purgeNight == s.bloodNight) s.purgeNight++;
        }
        s.setDirty();
        long today = Purge.today(server);
        StringBuilder out = new StringBuilder("Postponed " + days + (days == 1 ? " day. " : " days. "));
        if (blood) out.append("Natural Blood Moon: ").append(when(s.bloodNight, today, false)).append(". ");
        if (purge) out.append("Natural Purge: ").append(when(s.purgeNight, today, true)).append(". ");
        out.append("(Doesn't stop a Purge already announced or a Blood Moon already up: /admin event purge end, /admin event bloodmoon end.)");
        String text = out.toString();
        source.sendSuccess(() -> net.minecraft.network.chat.Component.literal(text).withStyle(net.minecraft.ChatFormatting.YELLOW), true);
        return 1;
    }

    private static int schedule(net.minecraft.commands.CommandSourceStack source, boolean reroll) {
        MinecraftServer server = source.getServer();
        EventSchedule s = get(server);
        long today = Purge.today(server);
        boolean started = com.alexh.capitalism.core.WorldStart.started(server);
        if (reroll) {
            if (!started) {
                source.sendFailure(net.minecraft.network.chat.Component.literal("The game hasn't started (/admin world start): nothing natural comes yet."));
                return 0;
            }
            RandomSource random = server.overworld().getRandom();
            s.purgeNight = -2;
            s.bloodNight = s.pickBlood(today, random);
            s.purgeNight = s.pickPurge(today, random);
            s.setDirty();
        }
        StringBuilder out = new StringBuilder(reroll ? "Picked again. " : "");
        if (!started) out.append("The game hasn't started: natural events start ").append(START_BUFFER).append(" days after /admin world start.");
        else {
            out.append("Natural Blood Moon: ").append(when(s.bloodNight, today, false)).append(". Natural Purge: ").append(when(s.purgeNight, today, true)).append(".");
            if (!com.alexh.capitalism.core.CapitalismConfig.NATURAL_EVENTS.get()) out.append(" (Natural events are OFF in the panel: neither comes till they're on again.)");
        }
        String text = out.toString();
        source.sendSuccess(() -> net.minecraft.network.chat.Component.literal(text).withStyle(net.minecraft.ChatFormatting.YELLOW), reroll);
        return 1;
    }

    private static String when(long night, long today, boolean purge) {
        if (night < 0) return "not picked yet";
        long days = night - today;
        String at = days <= 0 ? "tonight" : days == 1 ? "tomorrow night" : "in " + days + " days";
        return at + (purge ? " (announced the morning before)" : "");
    }
}
