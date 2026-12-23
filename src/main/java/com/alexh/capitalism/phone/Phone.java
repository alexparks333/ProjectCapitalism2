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
// Group calls: anyone on an answered call can ring someone else in (CALL while on it), up to MAX_ON_CALL people; voice
// and call lines go to everyone on it. Blocking (BLOCK / UNBLOCK, PhoneData.blocked): someone you've blocked can't text
// you, call you or ring you into a call; to them it looks like you just didn't pick up.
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
    // blocking someone (they can't text, call or add you to a call) and unblocking them
    public static final int BLOCK = 10;
    public static final int UNBLOCK = 11;
    // the E-Wallet app (datacenter/DataCenters): show it; take out `text` nuggets ("all": everything)
    public static final int EWALLET = 12;
    public static final int EWALLET_WITHDRAW = 13;
    // the markets (DataCenters.md > Markets): ask for them; buy Bitcoin (nuggets); sell it ("all", "pct:25"); fund an AI
    // startup ("nights:nuggets")
    public static final int MARKET = 14;
    public static final int BTC_BUY = 15;
    public static final int BTC_SELL = 16;
    public static final int AI_FUND = 17;
    // the most people on one call
    public static final int MAX_ON_CALL = 6;

    // call states, as each side sees it
    public static final int NONE = 0;
    public static final int CALLING = 1;
    public static final int RINGING = 2;
    public static final int ACTIVE = 3;

    // A call: whoever's on it (members, with when each joined and who rang them in) and whoever's being rung into it
    // (ringing, with the tick it started). It's active once two people are on it: a 1-to-1 call is a call with two
    // members. Simple Voice Chat's thread reads the members (PhoneVoice): concurrent maps.
    static final class Call {
        final UUID host;
        final Map<UUID, Long> members = new ConcurrentHashMap<>();
        final Map<UUID, UUID> invitedBy = new ConcurrentHashMap<>();
        final Map<UUID, Long> ringing = new ConcurrentHashMap<>();
        volatile long answeredMillis;

        Call(UUID host) {
            this.host = host;
            this.members.put(host, now());
        }

        boolean active() {
            return this.members.size() >= 2;
        }

        int size() {
            return this.members.size() + this.ringing.size();
        }

        // everyone on it or being rung in, but this one
        List<UUID> others(UUID me) {
            List<UUID> out = new ArrayList<>();
            for (UUID id : this.members.keySet()) if (!id.equals(me)) out.add(id);
            for (UUID id : this.ringing.keySet()) if (!id.equals(me)) out.add(id);
            return out;
        }
    }

    // both sides of every call, by player. Read by Simple Voice Chat's own thread (PhoneVoice), hence concurrent.
    private static final Map<UUID, Call> CALLS = new ConcurrentHashMap<>();

    // Set by PhoneVoice while Simple Voice Chat's server runs: is this player's voice chat connected? null: no voice.
    static volatile @Nullable Predicate<UUID> voiceReady;

    private Phone() {
    }

    // ---- for PhoneVoice ----

    // everyone else this player is talking to on an answered call (empty: not on one)
    static List<UUID> partners(UUID id) {
        Call call = CALLS.get(id);
        if (call == null || !call.active() || !call.members.containsKey(id)) return List.of();
        List<UUID> out = new ArrayList<>();
        for (UUID m : call.members.keySet()) if (!m.equals(id)) out.add(m);
        return out;
    }

    // (tests) the other person on a 1-to-1 answered call (null: not on one)
    static @Nullable UUID activePartner(UUID id) {
        List<UUID> p = partners(id);
        return p.isEmpty() ? null : p.getFirst();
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
            case EWALLET -> com.alexh.capitalism.datacenter.DataCenters.sync(player);
            case EWALLET_WITHDRAW -> com.alexh.capitalism.datacenter.DataCenters.phoneWithdraw(player, text);
            case MARKET -> com.alexh.capitalism.datacenter.Markets.sync(player);
            case BTC_BUY -> com.alexh.capitalism.datacenter.Markets.phoneBuy(player, text);
            case BTC_SELL -> com.alexh.capitalism.datacenter.Markets.phoneSell(player, text);
            case AI_FUND -> com.alexh.capitalism.datacenter.Markets.phoneFund(player, text);
            case ADD_CONTACT -> addContact(player, target);
            case BLOCK, UNBLOCK -> {
                // (only someone in the phone book: a made-up id would just grow the save)
                PhoneData book = PhoneData.get(player.level().getServer());
                if (!target.equals(player.getUUID()) && (action == UNBLOCK || book.contacts().containsKey(target))) book.setBlocked(player.getUUID(), target, action == BLOCK);
                sync(player);
            }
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
        if (data.isBlocked(from.getUUID(), to)) {
            from.sendSystemMessage(Component.literal("✉ You blocked " + data.name(to) + ". Unblock them to text.").withStyle(ChatFormatting.GRAY));
            return false;
        }
        // blocked by them: it shows as sent on your side, but never reaches them (no alert, never unread)
        boolean blockedByThem = data.isBlocked(to, from.getUUID());
        data.add(from.getUUID(), to, new PhoneData.Message(from.getUUID(), text, now(), PhoneData.TEXT));
        if (blockedByThem) data.markRead(to, from.getUUID(), now());
        openThread(from, to);
        ServerPlayer receiver = online(from.level().getServer(), to);
        if (receiver != null && !blockedByThem) notifyText(receiver, from.getName().getString(), text);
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

    // Calls someone, or (already on an answered call) rings them into it.
    public static boolean call(ServerPlayer caller, UUID to) {
        MinecraftServer server = caller.level().getServer();
        PhoneData data = data(caller);
        UUID me = caller.getUUID();
        if (to.equals(me) || !data.contacts().containsKey(to)) return false;
        if (data.isBlocked(me, to)) {
            caller.sendSystemMessage(Component.literal("☎ You blocked " + data.name(to) + ". Unblock them to call.").withStyle(ChatFormatting.GRAY));
            return false;
        }
        Call call = CALLS.get(me);
        if (call != null) {
            // adding someone: only from an answered call you're on, while there's room
            if (!call.active() || !call.members.containsKey(me) || call.members.containsKey(to) || call.ringing.containsKey(to)) return false;
            if (call.size() >= MAX_ON_CALL) {
                caller.sendSystemMessage(Component.literal("☎ A call can have " + MAX_ON_CALL + " people at most.").withStyle(ChatFormatting.GRAY));
                return false;
            }
            return invite(server, call, me, to);
        }
        call = new Call(me);
        CALLS.put(me, call);
        if (!invite(server, call, me, to)) {
            CALLS.remove(me, call);
            sync(caller);
            return false;
        }
        return true;
    }

    // Rings someone into the call. Offline or busy: a missed call for them, and false. Blocked by them: it just
    // rings out on the caller's side and nothing reaches them.
    private static boolean invite(MinecraftServer server, Call call, UUID from, UUID to) {
        PhoneData data = PhoneData.get(server);
        ServerPlayer caller = online(server, from);
        String name = data.name(to);
        ServerPlayer callee = online(server, to);
        boolean demo = callee == null && PhoneDemo.isDemo(to);
        if (data.isBlocked(to, from)) {
            if (caller != null) caller.sendSystemMessage(Component.literal("☎ " + name + " didn't pick up.").withStyle(ChatFormatting.GRAY));
            return false;
        }
        if ((callee == null && !demo) || CALLS.containsKey(to)) {
            if (caller != null) caller.sendSystemMessage(Component.literal("☎ " + name + (callee == null && !demo ? "'s phone is off (offline)." : " is on another call."))
                .withStyle(ChatFormatting.GRAY));
            data.add(from, to, new PhoneData.Message(from, "", now(), PhoneData.MISSED));
            if (callee != null) sync(callee);
            if (caller != null) sync(caller);
            return false;
        }
        call.ringing.put(to, (long) server.getTickCount());
        call.invitedBy.put(to, from);
        CALLS.put(to, call);
        if (callee != null) {
            String who = data.name(from);
            List<String> on = new ArrayList<>();
            for (UUID m : call.members.keySet()) if (!m.equals(from)) on.add(data.name(m));
            callee.sendSystemMessage(Component.literal("☎ " + who + (on.isEmpty() ? " is calling!" : " is adding you to a call with " + String.join(", ", on) + "!")
                + " Open your phone to answer.").withStyle(ChatFormatting.GREEN));
            ring(callee);
        }
        syncAll(server, call);
        return true;
    }

    private static void ring(ServerPlayer player) {
        player.level().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
    }

    public static boolean answer(ServerPlayer player) {
        Call call = CALLS.get(player.getUUID());
        if (call == null || !call.ringing.containsKey(player.getUUID())) return false;
        join(player.level().getServer(), call, player.getUUID());
        return true;
    }

    // Someone picks up: they're on the call, and everyone on it hears.
    private static void join(MinecraftServer server, Call call, UUID who) {
        PhoneData data = PhoneData.get(server);
        call.ringing.remove(who);
        call.members.put(who, now());
        if (call.answeredMillis == 0) call.answeredMillis = now();
        for (UUID id : call.members.keySet()) {
            ServerPlayer p = online(server, id);
            if (p == null) continue;
            if (id.equals(who) || call.members.size() == 2) {
                List<String> on = new ArrayList<>();
                for (UUID m : call.members.keySet()) if (!m.equals(id)) on.add(data.name(m));
                p.sendSystemMessage(Component.literal("☎ Connected with " + String.join(", ", on)
                    + (voice(id) ? ". Just talk!" : ". Voice chat isn't on: type on the call screen.")).withStyle(ChatFormatting.GREEN));
            } else {
                p.sendSystemMessage(Component.literal("☎ " + data.name(who) + " joined the call.").withStyle(ChatFormatting.GREEN));
            }
            // a made-up person (PhoneDemo) says a line when the call connects
            UUID demo = PhoneDemo.isDemo(who) ? who : PhoneDemo.isDemo(call.host) && id.equals(who) ? call.host : null;
            if (demo != null && !id.equals(demo)) {
                p.sendSystemMessage(Component.literal("☎ ").withStyle(ChatFormatting.GREEN)
                    .append(Component.literal(data.name(demo) + ": ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD))
                    .append(Component.literal(PhoneDemo.CALL_LINE).withStyle(ChatFormatting.WHITE)));
            }
        }
        syncAll(server, call);
    }

    // A made-up person (PhoneDemo: game tests and the photo shoot) calls this player.
    static boolean demoIncoming(ServerPlayer callee, UUID from) {
        if (CALLS.containsKey(callee.getUUID()) || CALLS.containsKey(from)) return false;
        Call call = new Call(from);
        CALLS.put(from, call);
        call.ringing.put(callee.getUUID(), (long) callee.level().getServer().getTickCount());
        call.invitedBy.put(callee.getUUID(), from);
        CALLS.put(callee.getUUID(), call);
        callee.sendSystemMessage(Component.literal("☎ " + PhoneData.get(callee.level().getServer()).name(from)
            + " is calling! Open your phone to answer.").withStyle(ChatFormatting.GREEN));
        ring(callee);
        sync(callee);
        return true;
    }

    public static boolean decline(ServerPlayer player) {
        Call call = CALLS.get(player.getUUID());
        if (call == null || !call.ringing.containsKey(player.getUUID())) return false;
        unring(player.level().getServer(), call, player.getUUID(), PhoneData.DECLINED);
        return true;
    }

    // Someone stops ringing (declined, no answer, or the call ended first): noted in their chat with whoever rang them
    private static void unring(MinecraftServer server, Call call, UUID who, int kind) {
        if (call.ringing.remove(who) == null) return;
        CALLS.remove(who, call);
        UUID from = call.invitedBy.getOrDefault(who, call.host);
        PhoneData data = PhoneData.get(server);
        data.add(from, who, new PhoneData.Message(from, "", now(), kind));
        ServerPlayer p = online(server, who);
        ServerPlayer inviter = online(server, from);
        if (p != null) {
            p.sendSystemMessage(Component.literal("☎ " + (kind == PhoneData.DECLINED ? "Call declined." : "Missed call from " + data.name(from) + "."))
                .withStyle(ChatFormatting.GRAY));
            sync(p);
        }
        if (inviter != null && call.members.containsKey(from)) {
            inviter.sendSystemMessage(Component.literal("☎ " + data.name(who) + (kind == PhoneData.DECLINED ? " declined your call." : " didn't pick up."))
                .withStyle(ChatFormatting.GRAY));
        }
        settle(server, call);
    }

    public static boolean hangUp(ServerPlayer player) {
        Call call = CALLS.get(player.getUUID());
        if (call == null) return false;
        MinecraftServer server = player.level().getServer();
        if (call.ringing.containsKey(player.getUUID())) unring(server, call, player.getUUID(), PhoneData.DECLINED);
        else leave(server, call, player.getUUID());
        return true;
    }

    // Someone leaves the call (hangs up, logs out). Before anyone answered: everyone still ringing gets a missed call.
    private static void leave(MinecraftServer server, Call call, UUID who) {
        PhoneData data = PhoneData.get(server);
        Long joined = call.members.remove(who);
        if (joined == null) return;
        CALLS.remove(who, call);
        if (call.answeredMillis > 0) noteCall(data, call, who, joined);
        ServerPlayer p = online(server, who);
        if (p != null) {
            List<String> on = new ArrayList<>();
            for (UUID m : call.members.keySet()) on.add(data.name(m));
            p.sendSystemMessage(Component.literal("☎ " + (call.answeredMillis == 0 ? "Call cancelled." : "You left the call"
                + (on.isEmpty() ? "" : " with " + String.join(", ", on)) + " (" + duration(now() - joined) + ").")).withStyle(ChatFormatting.GRAY));
            sync(p);
        }
        if (call.members.size() >= 2) {
            for (UUID id : call.members.keySet()) {
                ServerPlayer o = online(server, id);
                if (o != null) o.sendSystemMessage(Component.literal("☎ " + data.name(who) + " left the call.").withStyle(ChatFormatting.GRAY));
            }
        }
        // whoever was being rung in, with nobody on the call who wanted them any more: missed
        if (call.members.isEmpty() || call.answeredMillis == 0) {
            for (UUID r : List.copyOf(call.ringing.keySet())) {
                call.ringing.remove(r);
                CALLS.remove(r, call);
                UUID from = call.invitedBy.getOrDefault(r, call.host);
                data.add(from, r, new PhoneData.Message(from, "", now(), PhoneData.MISSED));
                ServerPlayer rp = online(server, r);
                if (rp != null) {
                    rp.sendSystemMessage(Component.literal("☎ Missed call from " + data.name(from) + ".").withStyle(ChatFormatting.GRAY));
                    sync(rp);
                }
            }
        }
        settle(server, call);
    }

    // A call note for someone leaving an answered call, in their chat with whoever rang them in ("☎ Call, 3:12"). The
    // one who started it gets no note of their own: everyone they rang in has one in their chat with them.
    private static void noteCall(PhoneData data, Call call, UUID who, long joined) {
        UUID with = call.invitedBy.get(who);
        if (with == null) return;
        data.add(with, who, new PhoneData.Message(with, duration(now() - joined), now(), PhoneData.ENDED));
    }

    // After someone left or stopped ringing: one person alone with nobody being rung in, or nobody at all, is over (one
    // person still ringing someone in stays on, waiting for them to pick up)
    private static void settle(MinecraftServer server, Call call) {
        boolean over = call.members.isEmpty() || (call.members.size() == 1 && call.ringing.isEmpty());
        if (!over) {
            syncAll(server, call);
            return;
        }
        PhoneData data = PhoneData.get(server);
        for (UUID r : List.copyOf(call.ringing.keySet())) {
            call.ringing.remove(r);
            CALLS.remove(r, call);
            UUID from = call.invitedBy.getOrDefault(r, call.host);
            data.add(from, r, new PhoneData.Message(from, "", now(), PhoneData.MISSED));
            ServerPlayer p = online(server, r);
            if (p != null) sync(p);
        }
        for (UUID last : List.copyOf(call.members.keySet())) {
            Long joined = call.members.remove(last);
            CALLS.remove(last, call);
            if (joined != null && call.answeredMillis > 0) noteCall(data, call, last, joined);
            ServerPlayer p = online(server, last);
            if (p != null) {
                p.sendSystemMessage(Component.literal("☎ " + (call.answeredMillis > 0 ? "Call ended (" + duration(now() - call.answeredMillis) + ")."
                    : "Nobody picked up.")).withStyle(ChatFormatting.GRAY));
                sync(p);
            }
        }
    }

    private static void syncAll(MinecraftServer server, Call call) {
        for (UUID id : call.members.keySet()) {
            ServerPlayer p = online(server, id);
            if (p != null) sync(p);
        }
        for (UUID id : call.ringing.keySet()) {
            ServerPlayer p = online(server, id);
            if (p != null) sync(p);
        }
    }

    public static String duration(long millis) {
        long s = Math.max(0, millis / 1000);
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    // a line of text on a call (for when voice chat isn't on): everyone on it sees it
    public static boolean callLine(ServerPlayer player, String raw) {
        String text = clean(raw);
        Call call = CALLS.get(player.getUUID());
        if (text.isEmpty() || call == null || !call.active() || !call.members.containsKey(player.getUUID())) return false;
        Component line = Component.literal("☎ ").withStyle(ChatFormatting.GREEN)
            .append(Component.literal(player.getName().getString() + ": ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD))
            .append(Component.literal(text).withStyle(ChatFormatting.WHITE));
        for (UUID id : call.members.keySet()) {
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
                last == null ? "" : preview(last, me), last == null ? 0L : last.time(), data.hasAdded(me, id), data.isBlocked(me, id)));
        });
        entries.sort(Comparator.comparing(e -> e.name().toLowerCase(java.util.Locale.ROOT)));
        Call call = CALLS.get(me);
        int state = state(me);
        // who it's with. Ringing you: whoever's ringing you in, then who's on it. Otherwise: everyone else on it, then
        // whoever's being rung in ("(ringing)")
        UUID with = NOBODY;
        String name = "";
        List<UUID> people = new ArrayList<>();
        if (call != null) {
            List<String> names = new ArrayList<>();
            if (state == RINGING) {
                with = call.invitedBy.getOrDefault(me, call.host);
                names.add(data.name(with));
                for (UUID m : call.members.keySet()) if (!m.equals(with)) names.add(data.name(m));
            } else {
                for (UUID m : call.members.keySet()) {
                    if (m.equals(me)) continue;
                    if (with.equals(NOBODY)) with = m;
                    names.add(data.name(m));
                }
                for (UUID r : call.ringing.keySet()) {
                    if (with.equals(NOBODY)) with = r;
                    names.add(data.name(r) + (state == ACTIVE ? " (ringing)" : ""));
                }
            }
            name = String.join(", ", names);
            people = call.others(me);
        }
        PacketDistributor.sendToPlayer(player, new PhoneSyncPacket(entries, voice(me), with, name, state,
            call == null ? 0L : call.answeredMillis, people));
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
        if (call == null) return NONE;
        if (call.ringing.containsKey(id)) return RINGING;
        return call.active() ? ACTIVE : CALLING;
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
            if (call.ringing.containsKey(player.getUUID())) unring(player.level().getServer(), call, player.getUUID(), PhoneData.MISSED);
            else leave(player.level().getServer(), call, player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        long tick = server.getTickCount();
        if (tick % 20 != 0) return;
        PhoneDemo.tick(server);
        if (CALLS.isEmpty()) return;
        // (an answered call stays on until people hang up: closing the phone doesn't end it; only ringing runs out)
        for (Call call : List.copyOf(new java.util.HashSet<>(CALLS.values()))) {
            for (Map.Entry<UUID, Long> r : List.copyOf(call.ringing.entrySet())) {
                long rang = tick - r.getValue();
                if (rang >= RING_TICKS) {
                    unring(server, call, r.getKey(), PhoneData.MISSED);
                } else if (PhoneDemo.isDemo(r.getKey()) && rang >= PhoneDemo.PICK_UP_TICKS) {
                    join(server, call, r.getKey());
                } else if ((rang / 20) % 2 == 0) {
                    // every 2 seconds (this runs once a second, from whatever tick the ringing started on)
                    ServerPlayer callee = online(server, r.getKey());
                    if (callee != null) ring(callee);
                }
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
            for (UUID r : List.copyOf(call.ringing.keySet())) unring(server, call, r, PhoneData.MISSED);
        }
    }

    // (tests) the phone book entry for a player who isn't on right now
    static void rememberOffline(MinecraftServer server, UUID id, String name) {
        PhoneData.get(server).remember(id, name, 0, now());
    }
}
