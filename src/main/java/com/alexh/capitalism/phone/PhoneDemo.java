package com.alexh.capitalism.phone;

import com.alexh.capitalism.occupation.Job;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

// DEV: made-up people for trying the phone alone (Phone.md > Demo). PhoneDemo.fill fills a phone with them and
// their texts (some unread, a missed call); text one and they answer a few seconds later; call one and they pick up,
// say a line and hang up. PhoneDemo.call: one of them calls you. PhoneDemo.clear takes them all out again.
// They're never online for real, but show as online so they can be called.
public final class PhoneDemo {

    // every made-up person's id starts with this (a real player's matching it is a 1 in 4 billion chance)
    private static final long PREFIX = 0xDE30DE3000000000L;

    public static final String CALL_LINE = "Hi! This is a demo call, nobody's really here. I'll hang up in a moment.";
    static final int PICK_UP_TICKS = 3 * 20;
    private static final long REPLY_MILLIS = 3_000L;

    private record Person(String name, int jobs, String[][] chat) {
    }

    // each chat: {"them" or "me", the line}; the last few of "them" are left unread
    private static final List<Person> PEOPLE = List.of(
        new Person("SamTheCook", Job.COOK.bit() | Job.LIBRARIAN.bit(), new String[][]{
            {"me", "Hey, are you selling Miner's Casserole today?"},
            {"them", "Yes! 4 left. Come by the stall by the well"},
            {"them", "Saving you two. Bring 3 gold each, I'm out of change"}}),
        new Person("CaptainRook", Job.WEAPONSMITH.bit() | Job.PET_TRAINER.bit(), new String[][]{
            {"them", "Your diamond sword is ready. Socketed, like you asked"},
            {"me", "Amazing, on my way"},
            {"them", "Bring the ruby. And don't tell the Blacksmith guild I gave you a discount"}}),
        new Person("IvyGreen", Job.FARMER.bit() | Job.BARTENDER.bit(), new String[][]{
            {"them", "Harvest is in! 3 stacks of wheat, 2 of carrots"},
            {"them", "Want me to hold some for you?"}}),
        new Person("OldMarlowe", Job.REAL_ESTATE_AGENT.bit() | Job.DESIGNER.bit(), new String[][]{
            {"me", "Is the lot by the river still for sale?"},
            {"them", "It is. 40 gold, or lease it for 5 a week"},
            {"me", "Can I see it tomorrow?"},
            {"them", "Sure. Meet me at the Town Hall at noon"}}),
        new Person("Bramblebee", Job.ENCHANTER.bit(), new String[][]{
            {"them", "Got a Mending book if anyone wants it"}}),
        new Person("TinkerTess", Job.TOOLSMITH.bit() | Job.LIBRARIAN.bit(), new String[][]{}),
        new Person("Quill", Job.ARMORSMITH.bit(), new String[][]{})
    );

    private static final String[] REPLIES = {
        "Sounds good!", "On my way.", "Haha, sure thing.", "Let me check and get back to you.",
        "Deal. Meet at the well?", "I'm in the mines, text you later", "How much are you paying?", "Got it!",
        "Can't right now, Blood Moon prep", "Yes! Bring gold."
    };

    private record Reply(UUID from, UUID to, long at) {
    }

    private static final List<Reply> PENDING = new ArrayList<>();

    private PhoneDemo() {
    }

    public static boolean isDemo(UUID id) {
        return (id.getMostSignificantBits() & 0xFFFFFFFF00000000L) == PREFIX;
    }

    private static UUID id(int n) {
        return new UUID(PREFIX | n, n);
    }

    // Fills this player's phone with the made-up people and their conversations. Returns how many.
    public static int fill(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        PhoneData data = PhoneData.get(server);
        UUID me = player.getUUID();
        long now = System.currentTimeMillis();
        for (int i = 0; i < PEOPLE.size(); i++) {
            Person p = PEOPLE.get(i);
            UUID id = id(i + 1);
            data.remember(id, p.name(), p.jobs(), now);
            if (!data.thread(me, id).isEmpty()) continue;
            // spread over the last few hours, oldest first
            long t = now - (PEOPLE.size() - i) * 1_800_000L;
            for (String[] line : p.chat()) {
                t += 120_000L;
                UUID from = line[0].equals("me") ? me : id;
                data.add(me, id, new PhoneData.Message(from, line[1], t, PhoneData.TEXT));
            }
        }
        // a missed call from the Farmer, and one finished call
        data.add(me, id(3), new PhoneData.Message(id(3), "", now - 900_000L, PhoneData.MISSED));
        data.add(me, id(1), new PhoneData.Message(me, "2:07", now - 5_000_000L, PhoneData.ENDED));
        // Old Marlowe's chat is read; the others' last lines from them stay unread
        data.markRead(me, id(4), now);
        Phone.sync(player);
        return PEOPLE.size();
    }

    // One of them calls this player (it rings like a real call).
    public static boolean call(ServerPlayer player) {
        UUID from = id(1 + ThreadLocalRandom.current().nextInt(PEOPLE.size()));
        if (PhoneData.get(player.level().getServer()).contacts().get(from) == null) fill(player);
        return Phone.demoIncoming(player, from);
    }

    // Takes every made-up person (and their conversations) out of the phone book.
    public static int clear(MinecraftServer server) {
        PhoneData data = PhoneData.get(server);
        List<UUID> demo = new ArrayList<>();
        for (UUID id : data.contacts().keySet()) if (isDemo(id)) demo.add(id);
        demo.forEach(data::forget);
        synchronized (PENDING) {
            PENDING.clear();
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) Phone.sync(p);
        return demo.size();
    }

    // a made-up person was texted: they answer in a few seconds
    static void replyLater(UUID demo, UUID player) {
        synchronized (PENDING) {
            PENDING.add(new Reply(demo, player, System.currentTimeMillis() + REPLY_MILLIS));
        }
    }

    // once a second (Phone.onServerTick): send the replies that are due
    static void tick(MinecraftServer server) {
        List<Reply> due = new ArrayList<>();
        long now = System.currentTimeMillis();
        synchronized (PENDING) {
            if (PENDING.isEmpty()) return;
            PENDING.removeIf(r -> r.at() <= now && due.add(r));
        }
        PhoneData data = PhoneData.get(server);
        for (Reply r : due) {
            String text = REPLIES[ThreadLocalRandom.current().nextInt(REPLIES.length)];
            data.add(r.from(), r.to(), new PhoneData.Message(r.from(), text, now, PhoneData.TEXT));
            ServerPlayer player = server.getPlayerList().getPlayer(r.to());
            if (player != null) Phone.notifyText(player, data.name(r.from()), text);
        }
    }
}
