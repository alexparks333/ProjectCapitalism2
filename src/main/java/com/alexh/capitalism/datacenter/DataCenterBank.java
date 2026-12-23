package com.alexh.capitalism.datacenter;

import com.alexh.capitalism.Capitalism;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// Saved with the world (DataCenters.md): the gold each player keeps in each Data Center Core, in nuggets, by the
// core's exact place. It lives HERE, not in the core block, so a core in an unloaded chunk can still be withdrawn
// from by phone (E-Wallet). But the core IS the data: when a core is destroyed, everything everyone kept in it is
// gone (wipe: "ALL DATA WAS LOST"). Also who built each core (only they can take it down: DataCenters.onBreak), and
// gold lost while its owner was offline (told when they log in).
public class DataCenterBank extends SavedData {

    private record Row(UUID owner, GlobalPos core, long nuggets) {
        static final Codec<Row> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            UUIDUtil.CODEC.fieldOf("owner").forGetter(Row::owner),
            GlobalPos.CODEC.fieldOf("core").forGetter(Row::core),
            Codec.LONG.fieldOf("nuggets").forGetter(Row::nuggets)
        ).apply(inst, Row::new));
    }

    private record Named(GlobalPos core, String name) {
        static final Codec<Named> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            GlobalPos.CODEC.fieldOf("core").forGetter(Named::core),
            Codec.STRING.fieldOf("name").forGetter(Named::name)
        ).apply(inst, Named::new));
    }

    private record Cooled(GlobalPos core, int racks) {
        static final Codec<Cooled> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            GlobalPos.CODEC.fieldOf("core").forGetter(Cooled::core),
            Codec.INT.fieldOf("racks").forGetter(Cooled::racks)
        ).apply(inst, Cooled::new));
    }

    private record Builder(GlobalPos core, UUID owner) {
        static final Codec<Builder> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            GlobalPos.CODEC.fieldOf("core").forGetter(Builder::core),
            UUIDUtil.CODEC.fieldOf("builder").forGetter(Builder::owner)
        ).apply(inst, Builder::new));
    }

    private static final Codec<DataCenterBank> CODEC = RecordCodecBuilder.create(inst -> inst.group(
        Row.CODEC.listOf().fieldOf("deposits").forGetter(DataCenterBank::rows),
        Builder.CODEC.listOf().optionalFieldOf("builders", List.of()).forGetter(b -> {
            List<Builder> list = new ArrayList<>();
            b.builders.forEach((core, owner) -> list.add(new Builder(core, owner)));
            return list;
        }),
        Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG).optionalFieldOf("lost", Map.of()).forGetter(b -> new HashMap<>(b.lostOffline)),
        Cooled.CODEC.listOf().optionalFieldOf("cooled", List.of()).forGetter(b -> {
            List<Cooled> list = new ArrayList<>();
            b.cooled.forEach((core, n) -> list.add(new Cooled(core, n)));
            return list;
        }),
        Named.CODEC.listOf().optionalFieldOf("names", List.of()).forGetter(b -> {
            List<Named> list = new ArrayList<>();
            b.names.forEach((core, name) -> list.add(new Named(core, name)));
            return list;
        })
    ).apply(inst, DataCenterBank::new));

    public static final SavedDataType<DataCenterBank> TYPE = new SavedDataType<>(
        Identifier.fromNamespaceAndPath(Capitalism.MODID, "data_centers"), DataCenterBank::new, CODEC);

    // owner -> core -> nuggets (only above 0)
    private final Map<UUID, Map<GlobalPos, Long>> deposits = new HashMap<>();
    // core -> whoever placed it
    private final Map<GlobalPos, UUID> builders = new HashMap<>();
    // gold lost in destroyed cores while its owner was offline, to tell them when they log in
    private final Map<UUID, Long> lostOffline = new HashMap<>();
    // core -> how many of its racks were cooled when last checked (DataCenters.checkFrozen): a player with more gold in
    // it than those hold has it frozen (isFrozen); it isn't lost
    private final Map<GlobalPos, Integer> cooled = new HashMap<>();
    // core -> the name its builder gave it (DataCenters.label: shown instead of where it is)
    private final Map<GlobalPos, String> names = new HashMap<>();

    public DataCenterBank() {
    }

    private DataCenterBank(List<Row> rows, List<Builder> builders, Map<UUID, Long> lost, List<Cooled> cooled, List<Named> names) {
        for (Named n : names) this.names.put(n.core(), n.name());
        for (Cooled c : cooled) this.cooled.put(c.core(), c.racks());
        for (Row row : rows) {
            if (row.nuggets() > 0) this.deposits.computeIfAbsent(row.owner(), k -> new LinkedHashMap<>()).merge(row.core(), row.nuggets(), Long::sum);
        }
        for (Builder b : builders) this.builders.put(b.core(), b.owner());
        this.lostOffline.putAll(lost);
    }

    // ── who built each core ──

    public void setBuilder(GlobalPos core, UUID owner) {
        this.builders.put(core, owner);
        this.setDirty();
    }

    // the cores this player built
    public Set<GlobalPos> built(UUID owner) {
        Set<GlobalPos> mine = new java.util.HashSet<>();
        this.builders.forEach((core, who) -> { if (who.equals(owner)) mine.add(core); });
        return mine;
    }

    public @org.jspecify.annotations.Nullable UUID builder(GlobalPos core) {
        return this.builders.get(core);
    }

    // ── names ──

    public @org.jspecify.annotations.Nullable String name(GlobalPos core) {
        return this.names.get(core);
    }

    // (blank: no name, back to where it is)
    public void setName(GlobalPos core, String name) {
        if (name.isBlank()) this.names.remove(core);
        else this.names.put(core, name.strip());
        this.setDirty();
    }

    // ── a core destroyed: ALL DATA WAS LOST ──

    // everyone's gold in this core: owner -> nuggets
    public Map<UUID, Long> holders(GlobalPos core) {
        Map<UUID, Long> out = new LinkedHashMap<>();
        this.deposits.forEach((owner, cores) -> {
            Long n = cores.get(core);
            if (n != null && n > 0) out.put(owner, n);
        });
        return out;
    }

    // Wipes this core: everyone's gold in it is gone, and who built it. Returns what each player lost.
    public Map<UUID, Long> wipe(GlobalPos core) {
        Map<UUID, Long> lost = this.holders(core);
        for (UUID owner : lost.keySet()) this.set(owner, core, 0);
        this.builders.remove(core);
        this.cooled.remove(core);
        this.names.remove(core);
        this.setDirty();
        return lost;
    }

    public void addLostOffline(UUID owner, long nuggets) {
        if (nuggets <= 0) return;
        this.lostOffline.merge(owner, nuggets, Long::sum);
        this.setDirty();
    }

    // what they lost while away (and forgets it: they're being told)
    public long takeLostOffline(UUID owner) {
        Long n = this.lostOffline.remove(owner);
        if (n != null) this.setDirty();
        return n == null ? 0 : n;
    }

    private List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        this.deposits.forEach((owner, cores) -> cores.forEach((core, n) -> rows.add(new Row(owner, core, n))));
        return rows;
    }

    public static DataCenterBank get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    // what this player has in this core
    public long at(UUID owner, GlobalPos core) {
        Map<GlobalPos, Long> cores = this.deposits.get(owner);
        return cores == null ? 0 : cores.getOrDefault(core, 0L);
    }

    // everything this player has in every core (their E-Wallet balance)
    public long total(UUID owner) {
        Map<GlobalPos, Long> cores = this.deposits.get(owner);
        if (cores == null) return 0;
        long total = 0;
        for (long n : cores.values()) total += n;
        return total;
    }

    // this player's cores with gold in them, the fullest first
    public List<Map.Entry<GlobalPos, Long>> cores(UUID owner) {
        Map<GlobalPos, Long> cores = this.deposits.get(owner);
        if (cores == null) return List.of();
        List<Map.Entry<GlobalPos, Long>> list = new ArrayList<>(cores.entrySet());
        list.sort(Comparator.comparingLong((Map.Entry<GlobalPos, Long> e) -> e.getValue()).reversed());
        return list;
    }

    public Set<UUID> owners() {
        return Set.copyOf(this.deposits.keySet());
    }

    public void add(UUID owner, GlobalPos core, long nuggets) {
        if (nuggets <= 0) return;
        this.deposits.computeIfAbsent(owner, k -> new LinkedHashMap<>()).merge(core, nuggets, Long::sum);
        this.setDirty();
    }

    // sets what this player has in this core (0 takes the entry away)
    public void set(UUID owner, GlobalPos core, long nuggets) {
        Map<GlobalPos, Long> cores = this.deposits.computeIfAbsent(owner, k -> new LinkedHashMap<>());
        if (nuggets > 0) cores.put(core, nuggets);
        else cores.remove(core);
        if (cores.isEmpty()) this.deposits.remove(owner);
        this.setDirty();
    }

    // ── frozen gold: more in a core than its cooled racks hold ──

    // the cooled racks this core had when last checked (null: not checked yet)
    public @org.jspecify.annotations.Nullable Integer cooledRacks(GlobalPos core) {
        return this.cooled.get(core);
    }

    // records how many of its racks are cooled; what it was before (null: not known)
    public @org.jspecify.annotations.Nullable Integer setCooledRacks(GlobalPos core, int racks) {
        Integer was = this.cooled.put(core, racks);
        if (was == null || was != racks) this.setDirty();
        return was;
    }

    // how much each player can keep here with its cooled racks (no limit till it's been checked)
    public long limit(GlobalPos core) {
        Integer racks = this.cooled.get(core);
        return racks == null ? Long.MAX_VALUE : DataCenters.capacity(racks);
    }

    // Is this player's gold here frozen: more than the core's cooled racks hold (racks too hot, or gone)? Then all of it
    // here is stuck (not lost) till enough racks are cooled again; their other data centers work as normal.
    public boolean isFrozen(UUID owner, GlobalPos core) {
        return this.at(owner, core) > this.limit(core);
    }

    // every core anyone has gold in, that has a builder, or that's been checked
    public Set<GlobalPos> allCores() {
        Set<GlobalPos> all = new java.util.HashSet<>(this.builders.keySet());
        this.deposits.values().forEach(cores -> all.addAll(cores.keySet()));
        all.addAll(this.cooled.keySet());
        return all;
    }

    // what this player can take out or spend: their gold in the cores where it isn't frozen
    public long available(UUID owner) {
        Map<GlobalPos, Long> cores = this.deposits.get(owner);
        if (cores == null) return 0;
        long total = 0;
        for (Map.Entry<GlobalPos, Long> e : cores.entrySet()) if (e.getValue() <= this.limit(e.getKey())) total += e.getValue();
        return total;
    }

    // Takes up to `nuggets` from this player's cores, the fullest first, never where it's frozen; returns how much it
    // took (never more than they have)
    public long take(UUID owner, long nuggets) {
        Map<GlobalPos, Long> cores = this.deposits.get(owner);
        if (cores == null || nuggets <= 0) return 0;
        long left = nuggets;
        for (Map.Entry<GlobalPos, Long> entry : this.cores(owner)) {
            if (left <= 0) break;
            if (entry.getValue() > this.limit(entry.getKey())) continue;
            long from = Math.min(left, entry.getValue());
            long rest = entry.getValue() - from;
            if (rest > 0) cores.put(entry.getKey(), rest);
            else cores.remove(entry.getKey());
            left -= from;
        }
        if (cores.isEmpty()) this.deposits.remove(owner);
        this.setDirty();
        return nuggets - left;
    }
}
