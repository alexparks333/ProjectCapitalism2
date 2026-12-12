package com.alexh.capitalism.phone;

import com.alexh.capitalism.Capitalism;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Everything the phones remember, saved with the world (Phone.md):
//  - the phone book: everyone who has ever logged in, their name and jobs (as of their last login / job change), so
//    offline players can still be texted and found in the job directory;
//  - every conversation between two players (texts and call notes, the last MAX_PER_THREAD of them);
//  - when each player last read each conversation (for the unread counts);
//  - who each player has blocked (Phone.BLOCK: they can't text, call or ring them into a call).
public class PhoneData extends SavedData {

    public static final int MAX_PER_THREAD = 100;

    // A line in a conversation. kind: TEXT, or one of the call notes (text = how long the call lasted, for ENDED)
    public static final int TEXT = 0;
    public static final int MISSED = 1;
    public static final int ENDED = 2;
    public static final int DECLINED = 3;

    public record Contact(String name, int jobs, long lastSeen) {
        static final Codec<Contact> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("name").forGetter(Contact::name),
            Codec.INT.optionalFieldOf("jobs", 0).forGetter(Contact::jobs),
            Codec.LONG.optionalFieldOf("last_seen", 0L).forGetter(Contact::lastSeen)
        ).apply(i, Contact::new));
    }

    public record Message(UUID from, String text, long time, int kind) {
        static final Codec<Message> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("from").forGetter(Message::from),
            Codec.STRING.optionalFieldOf("text", "").forGetter(Message::text),
            Codec.LONG.fieldOf("time").forGetter(Message::time),
            Codec.INT.optionalFieldOf("kind", TEXT).forGetter(Message::kind)
        ).apply(i, Message::new));
    }

    private record Saved(Map<UUID, Contact> contacts, Map<String, List<Message>> threads, Map<UUID, Map<UUID, Long>> read,
                         Map<UUID, List<UUID>> added, Map<UUID, List<UUID>> blocked) {
    }

    static final Codec<PhoneData> CODEC = RecordCodecBuilder.<Saved>create(i -> i.group(
        Codec.unboundedMap(UUIDUtil.STRING_CODEC, Contact.CODEC).optionalFieldOf("contacts", Map.of()).forGetter(Saved::contacts),
        Codec.unboundedMap(Codec.STRING, Message.CODEC.listOf()).optionalFieldOf("threads", Map.of()).forGetter(Saved::threads),
        Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG))
            .optionalFieldOf("read", Map.of()).forGetter(Saved::read),
        Codec.unboundedMap(UUIDUtil.STRING_CODEC, UUIDUtil.STRING_CODEC.listOf())
            .optionalFieldOf("added", Map.of()).forGetter(Saved::added),
        Codec.unboundedMap(UUIDUtil.STRING_CODEC, UUIDUtil.STRING_CODEC.listOf())
            .optionalFieldOf("blocked", Map.of()).forGetter(Saved::blocked)
    ).apply(i, Saved::new)).xmap(PhoneData::new, PhoneData::saved);

    static final SavedDataType<PhoneData> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "phones"), PhoneData::new, CODEC);

    private final Map<UUID, Contact> contacts = new HashMap<>();
    private final Map<String, List<Message>> threads = new HashMap<>();
    private final Map<UUID, Map<UUID, Long>> read = new HashMap<>();
    // each player's own contacts: the people they added (Contacts shows only these)
    private final Map<UUID, java.util.LinkedHashSet<UUID>> added = new HashMap<>();
    // who each player has blocked
    private final Map<UUID, java.util.LinkedHashSet<UUID>> blocked = new HashMap<>();

    public PhoneData() {
    }

    private PhoneData(Saved saved) {
        this.contacts.putAll(saved.contacts());
        saved.threads().forEach((key, list) -> this.threads.put(key, new ArrayList<>(list)));
        saved.read().forEach((id, m) -> this.read.put(id, new HashMap<>(m)));
        saved.added().forEach((id, list) -> this.added.put(id, new java.util.LinkedHashSet<>(list)));
        saved.blocked().forEach((id, list) -> this.blocked.put(id, new java.util.LinkedHashSet<>(list)));
    }

    private Saved saved() {
        Map<UUID, List<UUID>> added = new HashMap<>();
        this.added.forEach((id, set) -> added.put(id, List.copyOf(set)));
        Map<UUID, List<UUID>> blocked = new HashMap<>();
        this.blocked.forEach((id, set) -> blocked.put(id, List.copyOf(set)));
        return new Saved(this.contacts, this.threads, this.read, added, blocked);
    }

    public static PhoneData get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    // The conversation between two players has one key, whoever started it.
    static String key(UUID a, UUID b) {
        String x = a.toString();
        String y = b.toString();
        return x.compareTo(y) < 0 ? x + ":" + y : y + ":" + x;
    }

    // ---- phone book ----

    public void remember(UUID id, String name, int jobs, long now) {
        Contact old = this.contacts.get(id);
        if (old != null && old.name().equals(name) && old.jobs() == jobs && now - old.lastSeen() < 60_000L) return;
        this.contacts.put(id, new Contact(name, jobs, now));
        this.setDirty();
    }

    public Map<UUID, Contact> contacts() {
        return this.contacts;
    }

    public String name(UUID id) {
        Contact c = this.contacts.get(id);
        return c == null ? "Unknown" : c.name();
    }

    // ---- each player's own contacts ----

    public boolean hasAdded(UUID me, UUID other) {
        var mine = this.added.get(me);
        return mine != null && mine.contains(other);
    }

    public void addContact(UUID me, UUID other) {
        if (this.added.computeIfAbsent(me, k -> new java.util.LinkedHashSet<>()).add(other)) this.setDirty();
    }

    public void removeContact(UUID me, UUID other) {
        var mine = this.added.get(me);
        if (mine != null && mine.remove(other)) this.setDirty();
    }

    // ---- blocking ----

    // has me blocked other?
    public boolean isBlocked(UUID me, UUID other) {
        var mine = this.blocked.get(me);
        return mine != null && mine.contains(other);
    }

    public void setBlocked(UUID me, UUID other, boolean block) {
        boolean changed = block ? this.blocked.computeIfAbsent(me, k -> new java.util.LinkedHashSet<>()).add(other)
            : this.blocked.containsKey(me) && this.blocked.get(me).remove(other);
        if (changed) this.setDirty();
    }

    // ---- conversations ----

    public void add(UUID a, UUID b, Message message) {
        List<Message> list = this.threads.computeIfAbsent(key(a, b), k -> new ArrayList<>());
        list.add(message);
        while (list.size() > MAX_PER_THREAD) list.removeFirst();
        // your own messages are read the moment you send them
        this.markRead(message.from(), message.from().equals(a) ? b : a, message.time());
        this.setDirty();
    }

    public List<Message> thread(UUID a, UUID b) {
        return this.threads.getOrDefault(key(a, b), List.of());
    }

    public void markRead(UUID reader, UUID other, long time) {
        Map<UUID, Long> mine = this.read.computeIfAbsent(reader, k -> new HashMap<>());
        if (mine.getOrDefault(other, 0L) >= time) return;
        mine.put(other, time);
        this.setDirty();
    }

    // takes someone out of the phone book with every conversation they're in (only for PhoneDemo.clear clear)
    void forget(UUID id) {
        this.contacts.remove(id);
        String me = id.toString();
        this.threads.keySet().removeIf(key -> key.startsWith(me + ":") || key.endsWith(":" + me));
        this.read.remove(id);
        this.read.values().forEach(m -> m.remove(id));
        this.added.remove(id);
        this.added.values().forEach(s -> s.remove(id));
        this.setDirty();
    }

    // lines from `other` that `reader` hasn't seen yet
    public int unread(UUID reader, UUID other) {
        long seen = this.read.getOrDefault(reader, Map.of()).getOrDefault(other, 0L);
        int n = 0;
        for (Message m : this.thread(reader, other)) {
            if (!m.from().equals(reader) && m.time() > seen) n++;
        }
        return n;
    }
}
