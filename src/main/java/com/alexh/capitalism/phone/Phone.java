package com.alexh.capitalism.phone;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModAttachments;
import com.alexh.capitalism.network.PhoneSyncPacket;
import com.alexh.capitalism.network.PhoneThreadPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

// Everyone's phone (Phone.md): free, in the inventory's Phone tab (or the Phone key). Text anyone (offline too: it waits
// for them), find people by job, and call whoever's online. A call rings for RING_TICKS (the phone rings out loud where
// the player stands, so people nearby hear it too), then it's a missed call. While a call is on, Simple Voice Chat (if
// the server has it: phone/PhoneVoice) carries each side's voice straight to the other, wherever they are; nearby
// players still hear your side as normal. Without voice, a call is a private line of text (CALL_LINE).
@EventBusSubscriber(modid = Capitalism.MODID)
public final class Phone {

    public static final int MAX_TEXT = 200;
    public static final int RING_TICKS = 30 * 20;
    public static final UUID NOBODY = new UUID(0L, 0L);

    // PhoneActionPacket actions
    public static final int SYNC = 0;
    public static final int OPEN_THREAD = 1;
    public static final int TEXT = 2;
    public static final int CALL = 3;
    public static final int ANSWER = 4;
    public static final int DECLINE = 5;
    public static final int HANG_UP = 6;
    public static final int CALL_LINE = 7;
    // adding someone to your own Contacts (only someone online: picked from the players on now), and taking them off
    public static final int ADD_CONTACT = 8;
    public static final int REMOVE_CONTACT = 9;

    // call states, as each side sees it
    public static final int NONE = 0;
    public static final int CALLING = 1;
    public static final int RINGING = 2;
    public static final int ACTIVE = 3;

    // A call: rings from `startTick` until answered (answeredMillis > 0) or RING_TICKS pass.
    record Call(UUID caller, UUID callee, long startTick, long answeredMillis) {
        boolean active() {
            return this.answeredMillis > 0;
        }

        UUID other(UUID id) {
            return id.equals(this.caller) ? this.callee : this.caller;
        }
    }

    // both sides of every call, by player. Read by Simple Voice Chat's own thread (PhoneVoice), hence concurrent.
    private static final Map<UUID, Call> CALLS = new ConcurrentHashMap<>();

    // Set by PhoneVoice while Simple Voice Chat's server runs: is this player's voice chat connected? null: no voice.
    static volatile @Nullable Predicate<UUID> voiceReady;

    private Phone() {
    }

    // ---- for PhoneVoice ----

    // who this player is talking to on an answered call (null: not on one)
    static @Nullable UUID activePartner(UUID id) {
        Call call = CALLS.get(id);
        return call != null && call.active() ? call.other(id) : null;
    }

    public static boolean voice(UUID id) {
        Predicate<UUID> ready = voiceReady;
        return ready != null && ready.test(id);
    }

    // this player's voice chat connected or dropped (Simple Voice Chat's thread): update their phone
    static void voiceChanged(UUID id) {
        MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) sync(player);
        });
    }

    // ---- actions (PhoneActionPacket) ----

    public static void handle(ServerPlayer player, int action, UUID target, String text) {
        switch (action) {
            case SYNC -> sync(player);
            case OPEN_THREAD -> openThread(player, target);
            case TEXT -> text(player, target, text);
            case CALL -> call(player, target);
            case ANSWER -> answer(player);
            case DECLINE -> decline(player);
            case HANG_UP -> hangUp(player);
            case CALL_LINE -> callLine(player, text);
            case ADD_CONTACT -> addContact(player, target);
            case REMOVE_CONTACT -> {
                PhoneData.get(player.level().getServer()).removeContact(player.getUUID(), target);
                sync(player);
            }
            default -> {
            }
        }
    }

    private static long now() {
        return System.currentTimeMillis();
    }

    private static PhoneData data(ServerPlayer player) {
        return PhoneData.get(player.level().getServer());
    }

    private static @Nullable ServerPlayer online(MinecraftServer server, UUID id) {
        return server.getPlayerList().getPlayer(id);
    }

    private static void remember(ServerPlayer player) {
        PhoneData.get(player.level().getServer()).remember(player.getUUID(), player.getName().getString(),
            player.getData(ModAttachments.JOBS.get()).mask(), now());
    }

    public static boolean text(ServerPlayer from, UUID to, String raw) {
        String text = clean(raw);
        PhoneData data = data(from);
        if (text.isEmpty() || to.equals(from.getUUID()) || !data.contacts().containsKey(to)) return false;
        data.add(from.getUUID(), to, new PhoneData.Message(from.getUUID(), text, now(), PhoneData.TEXT));
        openThread(from, to);
        ServerPlayer receiver = online(from.level().getServer(), to);
        if (receiver != null) notifyText(receiver, from.getName().getString(), text);
        // a made-up person (PhoneDemo: game tests and the photo shoot) texts back
        if (PhoneDemo.isDemo(to)) PhoneDemo.replyLater(to, from.getUUID());
        return true;
    }

    // A text arrived for someone online: a chat line, a chime where they stand, their phone updated.
    static void notifyText(ServerPlayer receiver, String fromName, String text) {
        receiver.sendSystemMessage(Component.literal("✉ ").withStyle(ChatFormatting.AQUA)
            .append(Component.literal(fromName + ": ").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
            .append(Component.literal(text).withStyle(ChatFormatting.WHITE)));
        receiver.level().playSound(null, receiver.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.5F, 1.8F);
        sync(receiver);
    }

    // no newlines or formatting codes, at most MAX_TEXT
    static String clean(String raw) {
        String s = raw.replaceAll("[\\p{Cntrl}§]", " ").strip();
        return s.length() > MAX_TEXT ? s.substring(0, MAX_TEXT) : s;
    }

    private static void openThread(ServerPlayer player, UUID other) {
        PhoneData data = data(player);
        List<PhoneData.Message> messages = data.thread(player.getUUID(), other);
        if (!messages.isEmpty()) data.markRead(player.getUUID(), other, messages.getLast().time());
        List<PhoneThreadPacket.Line> lines = new ArrayList<>();
        for (PhoneData.Message m : messages) {
            lines.add(new PhoneThreadPacket.Line(m.from().equals(player.getUUID()), m.text(), m.time(), m.kind()));
        }
        PacketDistributor.sendToPlayer(player, new PhoneThreadPacket(other, lines));
        sync(player);
    }

    public static boolean call(ServerPlayer caller, UUID to) {
        MinecraftServer server = caller.level().getServer();
        PhoneData data = data(caller);
        if (to.equals(caller.getUUID()) || !data.contacts().containsKey(to) || CALLS.containsKey(caller.getUUID())) return false;
        String name = data.name(to);
        ServerPlayer callee = online(server, to);
        if (callee == null && PhoneDemo.isDemo(to) && !CALLS.containsKey(to)) {
            // a made-up person (PhoneDemo: game tests and the photo shoot): picks up after a few rings (onServerTick)
            Call call = new Call(caller.getUUID(), to, server.getTickCount(), 0L);
            CALLS.put(caller.getUUID(), call);
            CALLS.put(to, call);
            sync(caller);
            return true;
        }
        if (callee == null || CALLS.containsKey(to)) {
            // offline or on another call: it goes down as a missed call for them
            caller.sendSystemMessage(Component.literal("☎ " + name + (callee == null ? "'s phone is off (offline)." : " is on another call."))
                .withStyle(ChatFormatting.GRAY));
            data.add(caller.getUUID(), to, new PhoneData.Message(caller.getUUID(), "", now(), PhoneData.MISSED));
            if (callee != null) sync(callee);
            sync(caller);
            return false;
        }
        Call call = new Call(caller.getUUID(), to, server.getTickCount(), 0L);
        CALLS.put(caller.getUUID(), call);
        CALLS.put(to, call);
        callee.sendSystemMessage(Component.literal("☎ " + caller.getName().getString() + " is calling! Open your phone to answer.")
            .withStyle(ChatFormatting.GREEN));
        ring(callee);
        sync(caller);
        sync(callee);
        return true;
    }

    private static void ring(ServerPlayer player) {
        player.level().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
    }

    public static boolean answer(ServerPlayer player) {
        Call call = CALLS.get(player.getUUID());
        if (call == null || call.active() || !call.callee().equals(player.getUUID())) return false;
        connect(player.level().getServer(), call);
        return true;
    }

    // The call is answered: both sides are on it.
    private static void connect(MinecraftServer server, Call call) {
        Call on = new Call(call.caller(), call.callee(), call.startTick(), now());
        CALLS.put(call.caller(), on);
        CALLS.put(call.callee(), on);
        for (UUID id : List.of(call.caller(), call.callee())) {
            ServerPlayer p = online(server, id);
            if (p == null) continue;
            String other = PhoneData.get(server).name(on.other(id));
            p.sendSystemMessage(Component.literal("☎ Connected with " + other
                + (voice(id) ? ". Just talk!" : ". Voice chat isn't on: type on the call screen.")).withStyle(ChatFormatting.GREEN));
            if (PhoneDemo.isDemo(on.other(id))) {
                p.sendSystemMessage(Component.literal("☎ ").withStyle(ChatFormatting.GREEN)
                    .append(Component.literal(other + ": ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD))
                    .append(Component.literal(PhoneDemo.CALL_LINE).withStyle(ChatFormatting.WHITE)));
            }
            sync(p);
        }
    }

    // A made-up person (PhoneDemo: game tests and the photo shoot) calls this player.
    static boolean demoIncoming(ServerPlayer callee, UUID from) {
        if (CALLS.containsKey(callee.getUUID()) || CALLS.containsKey(from)) return false;
        Call call = new Call(from, callee.getUUID(), callee.level().getServer().getTickCount(), 0L);
        CALLS.put(from, call);
        CALLS.put(callee.getUUID(), call);
        callee.sendSystemMessage(Component.literal("☎ " + PhoneData.get(callee.level().getServer()).name(from)
            + " is calling! Open your phone to answer.").withStyle(ChatFormatting.GREEN));
        ring(callee);
        sync(callee);
        return true;
    }

    public static boolean decline(ServerPlayer player) {
        Call call = CALLS.get(player.getUUID());
        if (call == null || call.active() || !call.callee().equals(player.getUUID())) return false;
        end(player.level().getServer(), call, PhoneData.DECLINED);
        return true;
    }

    public static boolean hangUp(ServerPlayer player) {
        Call call = CALLS.get(player.getUUID());
        if (call == null) return false;
        // hanging up before they answer: a missed call for them
        end(player.level().getServer(), call, call.active() ? PhoneData.ENDED : PhoneData.MISSED);
        return true;
    }

    // Ends a call, notes it in their conversation and tells both phones.
    private static void end(MinecraftServer server, Call call, int kind) {
        CALLS.remove(call.caller(), call);
        CALLS.remove(call.callee(), call);
        long now = now();
        String text = kind == PhoneData.ENDED ? duration(now - call.answeredMillis()) : "";
        PhoneData.get(server).add(call.caller(), call.callee(), new PhoneData.Message(call.caller(), text, now, kind));
        for (UUID id : List.of(call.caller(), call.callee())) {
            ServerPlayer p = online(server, id);
            if (p == null) continue;
            String other = PhoneData.get(server).name(call.other(id));
            String line = switch (kind) {
                case PhoneData.ENDED -> "Call with " + other + " ended (" + text + ").";
                case PhoneData.DECLINED -> id.equals(call.caller()) ? other + " declined your call." : "Call declined.";
                default -> id.equals(call.caller()) ? other + " didn't pick up." : "Missed call from " + other + ".";
            };
            p.sendSystemMessage(Component.literal("☎ " + line).withStyle(ChatFormatting.GRAY));
            sync(p);
        }
    }

    public static String duration(long millis) {
        long s = Math.max(0, millis / 1000);
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    // a line of text on a call (for when voice chat isn't on): only the two of them see it
    public static boolean callLine(ServerPlayer player, String raw) {
        String text = clean(raw);
        Call call = CALLS.get(player.getUUID());
        if (text.isEmpty() || call == null || !call.active()) return false;
        Component line = Component.literal("☎ ").withStyle(ChatFormatting.GREEN)
            .append(Component.literal(player.getName().getString() + ": ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD))
            .append(Component.literal(text).withStyle(ChatFormatting.WHITE));
        for (UUID id : List.of(call.caller(), call.callee())) {
            ServerPlayer p = online(player.level().getServer(), id);
            if (p != null) p.sendSystemMessage(line);
        }
        return true;
    }

    // Adds someone who is online right now (the phone's Add Contact list) to this player's own Contacts
    private static void addContact(ServerPlayer player, UUID target) {
        if (target.equals(player.getUUID()) || player.level().getServer().getPlayerList().getPlayer(target) == null) return;
        PhoneData.get(player.level().getServer()).addContact(player.getUUID(), target);
        sync(player);
    }

    // What this player's phone shows right now (PhoneSyncPacket).
    public static void sync(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        PhoneData data = PhoneData.get(server);
        UUID me = player.getUUID();
        List<PhoneSyncPacket.Entry> entries = new ArrayList<>();
        data.contacts().forEach((id, c) -> {
            if (id.equals(me)) return;
            List<PhoneData.Message> thread = data.thread(me, id);
            PhoneData.Message last = thread.isEmpty() ? null : thread.getLast();
            entries.add(new PhoneSyncPacket.Entry(id, c.name(), c.jobs(), online(server, id) != null || PhoneDemo.isDemo(id), data.unread(me, id),
                last == null ? "" : preview(last, me), last == null ? 0L : last.time(), data.hasAdded(me, id)));
        });
        entries.sort(Comparator.comparing(e -> e.name().toLowerCase(java.util.Locale.ROOT)));
        Call call = CALLS.get(me);
        UUID with = call == null ? NOBODY : call.other(me);
        int state = call == null ? NONE : call.active() ? ACTIVE : call.caller().equals(me) ? CALLING : RINGING;
        PacketDistributor.sendToPlayer(player, new PhoneSyncPacket(entries, voice(me), with,
            call == null ? "" : data.name(with), state, call == null ? 0L : call.answeredMillis()));
    }

    private static String preview(PhoneData.Message m, UUID me) {
        boolean mine = m.from().equals(me);
        return switch (m.kind()) {
            case PhoneData.MISSED -> mine ? "☎ No answer" : "☎ Missed call";
            case PhoneData.ENDED -> "☎ Call, " + m.text();
            case PhoneData.DECLINED -> "☎ Declined";
            default -> (mine ? "You: " : "") + m.text();
        };
    }

    // what state this player's call is in (tests)
    public static int state(UUID id) {
        Call call = CALLS.get(id);
        return call == null ? NONE : call.active() ? ACTIVE : call.caller().equals(id) ? CALLING : RINGING;
    }

    // ---- events ----

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        remember(player);
        sync(player);
        PhoneData data = PhoneData.get(player.level().getServer());
        int unread = 0;
        for (UUID id : data.contacts().keySet()) unread += data.unread(player.getUUID(), id);
        if (unread > 0) {
            player.sendSystemMessage(Component.literal("✉ You have " + unread + " unread text" + (unread == 1 ? "" : "s")
                + ". Open the Phone tab in your inventory.").withStyle(ChatFormatting.AQUA));
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        VoiceTunnel.forget(player.getUUID());
        remember(player);
        Call call = CALLS.get(player.getUUID());
        if (call != null) {
            end(player.level().getServer(), call, call.active() ? PhoneData.ENDED : PhoneData.MISSED);
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        long tick = server.getTickCount();
        if (tick % 20 != 0) return;
        PhoneDemo.tick(server);
        if (CALLS.isEmpty()) return;
        for (Call call : List.copyOf(new java.util.HashSet<>(CALLS.values()))) {
            // an answered call stays on until one of them hangs up (closing the phone doesn't end it)
            if (call.active()) continue;
            long rang = tick - call.startTick();
            if (rang >= RING_TICKS) {
                end(server, call, PhoneData.MISSED);
            } else if (PhoneDemo.isDemo(call.callee()) && rang >= PhoneDemo.PICK_UP_TICKS) {
                connect(server, call);
            } else if ((rang / 20) % 2 == 0) {
                // every 2 seconds (this runs once a second, from whatever tick the call started on)
                ServerPlayer callee = online(server, call.callee());
                if (callee != null) ring(callee);
            }
        }
    }

    // keeps the phone book's jobs current (called when a player's jobs change: occupation/JobData sync)
    public static void jobsChanged(ServerPlayer player) {
        remember(player);
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        CALLS.clear();
    }

    // a real server never keeps PhoneDemo's made-up people: any left in a world from testing go on start (the game
    // tests and the photo shoot fill them in after this)
    @SubscribeEvent
    public static void onServerStarted(net.neoforged.neoforge.event.server.ServerStartedEvent event) {
        int gone = PhoneDemo.clear(event.getServer());
        if (gone > 0) Capitalism.LOGGER.info("Phone: took {} made-up demo people out of the phone book", gone);
    }

    // (tests) let the ring run out now
    static void expireRinging(MinecraftServer server) {
        for (Call call : List.copyOf(new java.util.HashSet<>(CALLS.values()))) {
            if (!call.active()) end(server, call, PhoneData.MISSED);
        }
    }

    // (tests) the phone book entry for a player who isn't on right now
    static void rememberOffline(MinecraftServer server, UUID id, String name) {
        PhoneData.get(server).remember(id, name, 0, now());
    }
}
