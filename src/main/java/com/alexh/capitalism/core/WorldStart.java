package com.alexh.capitalism.core;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.calendar.Calendar;
import com.alexh.capitalism.town.Town;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// How the server's game begins (Town.md > Starting the world, /admin world ...). A new world waits in "pre-game":
//  - everyone spawns at the park's spawn points and can't leave the park (a box set with /admin world park) until
//    /admin world release (creative and spectator players are free);
//  - nobody can pick a job, and food and water don't go down.
// /admin world start: the calendar jumps to Fall 18 (6:00 am), jobs open (everyone gets the job screen), food and water
// start going down (everyone is topped up first), and the Blood Moon / Purge countdowns start after EVENT_BUFFER quiet
// days (event/EventSchedule).
// /admin world release: the park opens. /admin world restart: back to pre-game, everyone online sent to the park (jobs,
// gold and items are NOT touched).
// Once started and released, nothing here applies to anyone, late joiners included: they just play. A brand-new player
// still arrives at a park spawn point. Saved with the world. Game tests and the photo shoot always run started and
// released (a fresh world there starts that way).
@EventBusSubscriber(modid = Capitalism.MODID)
public final class WorldStart extends SavedData {

    // quiet days after the start before any natural Blood Moon or Purge
    public static final int EVENT_BUFFER = 5;
    public static final Calendar.Season START_SEASON = Calendar.Season.FALL;
    public static final int START_DAY = 18;
    // the server's town park (its two corners, measured in game; x to 557920 so every spawn point is inside), used until
    // /admin world park sets another
    public static final Town.Area DEFAULT_PARK = Town.Area.of(557888, -849859, 557920, -849824);

    public record Spawn(BlockPos pos, float yaw) {
        static final Codec<Spawn> CODEC = RecordCodecBuilder.create(i -> i.group(
            BlockPos.CODEC.fieldOf("pos").forGetter(Spawn::pos),
            Codec.FLOAT.optionalFieldOf("yaw", 0F).forGetter(Spawn::yaw)
        ).apply(i, Spawn::new));
    }

    private static final Codec<WorldStart> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.BOOL.optionalFieldOf("started", false).forGetter(s -> s.started),
        Codec.BOOL.optionalFieldOf("released", false).forGetter(s -> s.released),
        Codec.INT.listOf().optionalFieldOf("park", List.of()).forGetter(s -> s.park == null ? List.of()
            : List.of(s.park.minX(), s.park.minZ(), s.park.maxX(), s.park.maxZ())),
        Spawn.CODEC.listOf().optionalFieldOf("spawns", List.of()).forGetter(s -> s.spawns),
        Codec.INT.optionalFieldOf("yearBase", 0).forGetter(s -> s.yearBase)
    ).apply(i, WorldStart::new));
    public static final SavedDataType<WorldStart> TYPE = new SavedDataType<>(
        Identifier.fromNamespaceAndPath(Capitalism.MODID, "world_start"), WorldStart::new, CODEC);

    boolean started;
    boolean released;
    // the park (overworld, the whole column), null = not set: then nobody is held anywhere
    Town.Area park;
    final List<Spawn> spawns = new ArrayList<>();
    // the years the calendar skips so the game began in Year 1 (calendar/Calendar.yearBase), set by start
    int yearBase;
    // (not saved) a game test / photo server's data was opened: it's put straight into the started, released state
    private boolean checkedBypass;

    public WorldStart() {
        this.park = DEFAULT_PARK;
    }

    private WorldStart(boolean started, boolean released, List<Integer> park, List<Spawn> spawns, int yearBase) {
        this.yearBase = yearBase;
        this.started = started;
        this.released = released;
        this.park = park.size() == 4 ? Town.Area.of(park.get(0), park.get(1), park.get(2), park.get(3)) : DEFAULT_PARK;
        this.spawns.addAll(spawns);
    }

    public static WorldStart get(MinecraftServer server) {
        WorldStart data = server.getDataStorage().computeIfAbsent(TYPE);
        if (!data.checkedBypass) {
            data.checkedBypass = true;
            com.alexh.capitalism.calendar.Calendar.yearBase = data.yearBase;
            if (bypass(server) && !(data.started && data.released)) {
                data.started = true;
                data.released = true;
                data.setDirty();
            }
        }
        return data;
    }

    // the headless game-test server and the photo shoot never wait for an admin
    private static boolean bypass(MinecraftServer server) {
        return server instanceof net.minecraft.gametest.framework.GameTestServer || System.getProperty("capitalism.photo") != null;
    }

    // ── what the rest of the mod asks ──

    public static boolean started(MinecraftServer server) {
        return server != null && get(server).started;
    }

    public static boolean released(MinecraftServer server) {
        return server != null && get(server).released;
    }

    // food and water stand still before the start
    public static boolean needsFrozen(Player player) {
        return player instanceof ServerPlayer sp && !started(sp.level().getServer());
    }

    // is this player held in the park right now?
    public static boolean held(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) return false;
        WorldStart data = get(player.level().getServer());
        return !data.released && data.park != null;
    }

    // (game tests) set the state straight, without moving the calendar or anyone
    public static void testState(MinecraftServer server, boolean started, boolean released, Town.Area park) {
        WorldStart data = get(server);
        data.started = started;
        data.released = released;
        data.park = park;
        data.setDirty();
    }

    public Town.Area park() {
        return this.park;
    }

    public List<Spawn> spawns() {
        return List.copyOf(this.spawns);
    }

    // ── the admin's commands (core/AdminCommands: /admin world ...); each returns the line to show ──

    public static String start(MinecraftServer server) {
        WorldStart data = get(server);
        if (data.started) return null;
        data.started = true;
        data.setDirty();
        ServerLevel overworld = server.overworld();
        // the calendar to Fall 18, 6:00 am: this year's if it's still ahead, else next year's (the clock never goes
        // backwards: daily things remember the last day they happened)
        // (worked out on the clock's own years; then that year is called Year 1: Calendar.yearBase)
        Calendar.yearBase = 0;
        Calendar.Date now = Calendar.date(overworld);
        int year = now.year();
        if (Calendar.startOf(year, START_SEASON, START_DAY) < Calendar.clock(overworld)) year++;
        Calendar.setClock(overworld, Calendar.startOf(year, START_SEASON, START_DAY));
        data.yearBase = year - 1;
        Calendar.yearBase = data.yearBase;
        net.neoforged.neoforge.network.PacketDistributor.sendToAllPlayers(new com.alexh.capitalism.network.CalendarYearPacket(data.yearBase));
        // no event left over from before, and the countdowns start over from today (EventSchedule: after EVENT_BUFFER days)
        clearEvents(server);
        com.alexh.capitalism.town.TravelingMerchantShop.resetSchedule(server);
        // the Lucky Shell's slot jackpot starts fresh at 25 gold (Friendsville.md)
        com.alexh.capitalism.friendsville.SlotMachine.resetJackpot(server);
        // the Order Board from scratch: the Friendship back to Strangers, standings cleared, a fresh batch (OrderBoard.md)
        com.alexh.capitalism.orders.OrderBoard.resetForStart(server);
        // the Boss Chart wiped: every boss back to a silhouette (Town.md > The Boss Chart)
        com.alexh.capitalism.town.BossChart.resetForStart(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            topUp(p);
            p.sendSystemMessage(Component.literal("The game has begun! It's Fall 18. Pick your jobs: type /pick.")
                .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
            if (data.park != null && !data.released) {
                p.sendSystemMessage(Component.literal("Stay in the park until the admin opens it.").withStyle(ChatFormatting.GOLD));
            }
            p.level().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 0.9F, 1.0F);
            com.alexh.capitalism.occupation.JobGate.sync(p);
            if (!p.getData(ModAttachments.JOBS.get()).full()) {
                PacketDistributor.sendToPlayer(p, new com.alexh.capitalism.network.OpenJobPickPacket());
            }
        }
        return "Started: Fall 18, year " + year + ". Jobs are open; food and water go down from now. No natural Blood Moon or Purge for "
            + EVENT_BUFFER + " days." + (data.released ? "" : " Players are still held in the park: /admin world release.");
    }

    public static String release(MinecraftServer server) {
        WorldStart data = get(server);
        if (data.released) return null;
        data.released = true;
        data.setDirty();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.sendSystemMessage(Component.literal("The park is open: go explore!").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
            p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.MASTER, 0.9F, 1.0F);
        }
        return "Released: everyone can leave the park." + (data.started ? "" : " (The game hasn't started: /admin world start.)");
    }

    // back to pre-game: held in the park, no jobs to pick, food and water frozen. Jobs, gold and items stay as they are.
    public static String restart(MinecraftServer server) {
        WorldStart data = get(server);
        data.started = false;
        data.released = false;
        data.setDirty();
        clearEvents(server);
        LAST_INSIDE.clear();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            topUp(p);
            if (!p.isCreative() && !p.isSpectator()) sendToSpawn(p);
            com.alexh.capitalism.occupation.JobGate.sync(p);
            p.sendSystemMessage(Component.literal("Back to the start! Wait in the park for the game to begin.")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        }
        return "Back to pre-game: everyone online is in the park (offline players go there when they log in). Jobs, gold "
            + "and items were not touched (/admin jobs reset <player> clears someone's jobs)." + warnings(data);
    }

    public static String setPark(MinecraftServer server, BlockPos a, BlockPos b) {
        WorldStart data = get(server);
        data.park = Town.Area.of(a.getX(), a.getZ(), b.getX(), b.getZ());
        data.setDirty();
        LAST_INSIDE.clear();
        Town.Area p = data.park;
        String outside = "";
        for (Spawn s : data.spawns) if (!p.contains(s.pos())) outside = " Warning: some spawn points are outside it.";
        return "The park is x " + p.minX() + " to " + p.maxX() + ", z " + p.minZ() + " to " + p.maxZ() + " (" + (p.maxX() - p.minX() + 1)
            + " x " + (p.maxZ() - p.minZ() + 1) + ")." + outside;
    }

    public static String addSpawn(ServerPlayer at) {
        if (at.level().dimension() != Level.OVERWORLD) return "Spawn points go in the overworld.";
        WorldStart data = get(at.level().getServer());
        BlockPos pos = at.blockPosition();
        data.spawns.add(new Spawn(pos, at.getYRot()));
        data.setDirty();
        return null;
    }

    // removes the spawn point nearest this player (within 5 blocks)
    public static String removeSpawn(ServerPlayer at) {
        WorldStart data = get(at.level().getServer());
        Spawn nearest = null;
        double best = 25.0;
        for (Spawn s : data.spawns) {
            double d = s.pos().distToCenterSqr(at.position());
            if (d <= best) {
                best = d;
                nearest = s;
            }
        }
        if (nearest == null) return "No spawn point within 5 blocks of you.";
        data.spawns.remove(nearest);
        data.setDirty();
        return null;
    }

    public static void clearSpawns(MinecraftServer server) {
        WorldStart data = get(server);
        data.spawns.clear();
        data.setDirty();
    }

    public static String status(MinecraftServer server) {
        WorldStart data = get(server);
        String park = data.park == null ? "not set"
            : "x " + data.park.minX() + " to " + data.park.maxX() + ", z " + data.park.minZ() + " to " + data.park.maxZ();
        return "Game: " + (data.started ? "started" : "NOT started (pre-game)") + ". Park: " + (data.released ? "open" : "players held") + " ("
            + park + "). Spawn points: " + data.spawns.size() + "." + warnings(data);
    }

    private static String warnings(WorldStart data) {
        String out = "";
        if (data.park == null) out += " Warning: no park set (/admin world park <from> <to>): nobody is held anywhere.";
        if (data.spawns.isEmpty()) out += " Warning: no spawn points (/admin world spawn add): players go to the park's middle.";
        return out;
    }

    private static void clearEvents(MinecraftServer server) {
        if (com.alexh.capitalism.event.BloodMoon.isActive()) com.alexh.capitalism.event.BloodMoon.end(server, false);
        if (com.alexh.capitalism.event.Purge.isActive()) com.alexh.capitalism.event.Purge.end(server, false);
        com.alexh.capitalism.event.BloodMoon.unschedule(server);
        com.alexh.capitalism.event.Purge.unschedule(server);
        com.alexh.capitalism.event.EventSchedule s = com.alexh.capitalism.event.EventSchedule.get(server);
        s.set(-1, -1);
        s.setDirty();
    }

    private static void topUp(ServerPlayer p) {
        var thirst = p.getData(ModAttachments.THIRST.get());
        thirst.fillCompletely();
        thirst.fillFoodCompletely(p.getFoodData());
    }

    // ── spawning and being held in the park ──

    // the last spot each held player stood inside the park (not saved: a fresh login starts at a spawn point if outside)
    private static final Map<UUID, Vec3> LAST_INSIDE = new HashMap<>();
    private static int nextSpawn;

    // to a spawn point (taking turns round them), or the park's middle, or (nothing set) left where they are
    public static void sendToSpawn(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        WorldStart data = get(server);
        ServerLevel overworld = server.overworld();
        Vec3 to;
        float yaw = player.getYRot();
        // (a spawn point outside the park would bounce a held player back every tick: only the ones inside count then)
        List<Spawn> usable = new ArrayList<>();
        for (Spawn s : data.spawns) if (data.park == null || data.released || data.park.contains(s.pos())) usable.add(s);
        if (!usable.isEmpty()) {
            Spawn s = usable.get(Math.floorMod(nextSpawn++, usable.size()));
            to = Vec3.atBottomCenterOf(s.pos());
            yaw = s.yaw();
        } else if (data.park != null) {
            BlockPos c = data.park.center(0);
            overworld.getChunk(c.getX() >> 4, c.getZ() >> 4);
            int y = overworld.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ());
            to = new Vec3(c.getX() + 0.5, y, c.getZ() + 0.5);
        } else {
            return;
        }
        teleport(player, overworld, to, yaw, 0F);
    }

    private static void teleport(ServerPlayer player, ServerLevel level, Vec3 to, float yaw, float pitch) {
        player.stopRiding();
        if (player.isSleeping()) player.stopSleeping();
        player.teleport(new TeleportTransition(level, to, Vec3.ZERO, yaw, pitch, TeleportTransition.DO_NOTHING));
        player.fallDistance = 0;
        LAST_INSIDE.put(player.getUUID(), to);
    }

    private static boolean inPark(ServerPlayer player, Town.Area park) {
        return player.level().dimension() == Level.OVERWORLD && park.contains(player.getBlockX(), player.getBlockZ());
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive()) return;
        if (!held(player)) return;
        Town.Area park = get(player.level().getServer()).park;
        if (inPark(player, park)) {
            if (player.tickCount % 5 == 0 && player.onGround()) LAST_INSIDE.put(player.getUUID(), player.position());
            return;
        }
        // stepped out (or never was in): back to the last spot inside, else a spawn point
        Vec3 back = LAST_INSIDE.get(player.getUUID());
        if (back != null && player.level().dimension() == Level.OVERWORLD && park.contains((int) Math.floor(back.x), (int) Math.floor(back.z))) {
            teleport(player, player.level().getServer().overworld(), back, player.getYRot(), player.getXRot());
        } else {
            sendToSpawn(player);
        }
        player.sendOverlayMessage(Component.literal("You can't leave the park yet: wait for the admin to open it.").withStyle(ChatFormatting.GOLD));
    }

    // before the start, players held in the park can't be hurt (a skeleton shooting in at night); /kill and the void still
    // work. Mobs don't pick them as a target. From /admin world start on it's normal Minecraft.
    private static boolean safe(ServerPlayer player) {
        return held(player) && !started(player.level().getServer());
    }

    @SubscribeEvent
    public static void onHurt(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && safe(player)
            && !event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onTarget(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof ServerPlayer player && safe(player)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
            new com.alexh.capitalism.network.CalendarYearPacket(get(player.level().getServer()).yearBase));
        // a brand-new player always arrives at a park spawn point (before or after the start)
        boolean firstTime = !player.getData(ModAttachments.ARRIVED.get());
        if (firstTime) {
            player.setData(ModAttachments.ARRIVED.get(), true);
            int played = player.getStats().getValue(net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.PLAY_TIME));
            if (played < 200 && !player.isCreative() && !player.isSpectator()) sendToSpawn(player);
        }
        WorldStart data = get(player.level().getServer());
        if (!data.started) {
            player.sendSystemMessage(Component.literal("Welcome! The game hasn't started yet: hang out in the park. Jobs open when it starts.")
                .withStyle(ChatFormatting.GOLD));
        }
    }

    // the calendar's Year 1 (Calendar.yearBase) as soon as the world loads; back to none when it closes
    @SubscribeEvent
    public static void onServerStarted(net.neoforged.neoforge.event.server.ServerStartedEvent event) {
        get(event.getServer());
    }

    @SubscribeEvent
    public static void onServerStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        com.alexh.capitalism.calendar.Calendar.yearBase = 0;
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_INSIDE.remove(event.getEntity().getUUID());
    }
}
