package com.alexh.capitalism.realestate;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.occupation.Job;
import com.alexh.capitalism.occupation.JobEvents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

// Every lot of town land (RealEstate.md), saved with the world, and the rules about them: who can build where, buying
// a lot off the city, selling and leasing it, and the rent. Rent paid to someone who's offline waits for them (owed)
// and is handed over when they next log in. Lots are in the Overworld only.
public class Properties extends SavedData {

    public static final int DAY = 24000;

    private static final Codec<Properties> CODEC = RecordCodecBuilder.create(inst -> inst.group(
        Property.CODEC.listOf().fieldOf("properties").forGetter(p -> p.all),
        Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG).optionalFieldOf("owed", Map.of()).forGetter(p -> p.owed),
        Codec.unboundedMap(Codec.STRING, BlockPos.CODEC).optionalFieldOf("homes", Map.of()).forGetter(p -> p.homes)
    ).apply(inst, Properties::new));

    public static final SavedDataType<Properties> TYPE = new SavedDataType<>(
        Identifier.fromNamespaceAndPath(Capitalism.MODID, "properties"), Properties::new, CODEC);

    private final List<Property> all = new ArrayList<>();
    private final Map<UUID, Long> owed = new HashMap<>();
    // where /home lands on each lot (its name, lower case), if its owner or tenant set one (/home set: RealEstate.md)
    private final Map<String, BlockPos> homes = new HashMap<>();

    public Properties() {
    }

    private Properties(List<Property> all, Map<UUID, Long> owed, Map<String, BlockPos> homes) {
        this.all.addAll(all);
        this.owed.putAll(owed);
        this.homes.putAll(homes);
    }

    // where /home lands on this lot (null: not set, the middle of the lot on top)
    public @Nullable BlockPos home(Property p) {
        BlockPos at = this.homes.get(p.name.toLowerCase(Locale.ROOT));
        return at != null && p.contains(at) ? at : null;
    }

    public void setHome(Property p, BlockPos at) {
        this.homes.put(p.name.toLowerCase(Locale.ROOT), at.immutable());
        this.setDirty();
    }

    public static Properties get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    public static long today(MinecraftServer server) {
        return server.overworld().getGameTime() / DAY;
    }

    public List<Property> all() {
        return List.copyOf(this.all);
    }

    public @Nullable Property byName(String name) {
        for (Property p : this.all) if (p.name.equalsIgnoreCase(name)) return p;
        return null;
    }

    public @Nullable Property at(BlockPos pos) {
        for (Property p : this.all) if (p.contains(pos)) return p;
        return null;
    }

    public static @Nullable Property at(Level level, BlockPos pos) {
        if (level.isClientSide() || level.dimension() != Level.OVERWORLD || level.getServer() == null) return null;
        return get(level.getServer()).at(pos);
    }

    // Can this player build at this spot (it's in a lot they own or lease)?
    public static boolean canBuild(Player player, Level level, BlockPos pos) {
        Property p = at(level, pos);
        return p != null && p.canBuild(player);
    }

    public static boolean isAgent(Player player) {
        return JobEvents.has(player, Job.REAL_ESTATE_AGENT);
    }

    // ── making and removing lots (ops) ──

    // A new lot: null if done, else what's wrong
    public @Nullable String create(String name, BlockPos a, BlockPos b) {
        if (!name.matches("[A-Za-z0-9_\\-]{1,32}")) return "A lot's name is one word: letters, numbers, - and _.";
        if (List.of("create", "delete", "list", "set").contains(name.toLowerCase(Locale.ROOT))) return "That name is taken by a command.";
        if (this.byName(name) != null) return "There's already a lot called " + name + ".";
        Property lot = new Property(name, a.getX(), a.getZ(), b.getX(), b.getZ());
        for (Property p : this.all) if (p.overlaps(lot)) return "That overlaps " + p.name + ".";
        this.all.add(lot);
        this.setDirty();
        return null;
    }

    public boolean delete(String name) {
        Property p = this.byName(name);
        if (p == null) return false;
        this.all.remove(p);
        this.homes.remove(p.name.toLowerCase(Locale.ROOT));
        this.setDirty();
        return true;
    }

    public void setSalePrice(Property p, long nuggets) {
        p.salePrice = nuggets;
        this.setDirty();
    }

    public void setRent(Property p, long nuggets) {
        p.rent = nuggets;
        this.setDirty();
    }

    // ── buying, selling, leasing ──

    // A Real Estate Agent paid the City Chest everything it wanted (CityChestBlockEntity): the lot is theirs
    public @Nullable String claimFromCity(ServerPlayer agent, Property p) {
        if (!isAgent(agent)) return "Only a Real Estate Agent can unlock city land.";
        if (!p.cityOwned()) return p.name + " isn't city land any more.";
        this.giveTo(p, agent);
        this.setDirty();
        return null;
    }

    private void giveTo(Property p, Player player) {
        p.owner = player.getUUID();
        p.ownerName = player.getName().getString();
        p.salePrice = -1;
    }

    // Can this owner sell it to that player? null if so, else what's wrong. Any owner can (an agent, or a player who bought
    // it and needs the gold fast); only agents lease
    public @Nullable String canSell(ServerPlayer seller, Property p, ServerPlayer buyer) {
        if (!p.ownedBy(seller)) return "Only the owner of " + p.name + " can sell it.";
        if (buyer == seller) return "You already own it.";
        if (p.leased()) return p.name + " is leased to " + p.tenantName + ": end the lease first (/properties " + p.name + " evict).";
        return null;
    }

    // Hands it to the buyer (PropertyCommands: once they accept and pay the price): null if done, else what's wrong
    public @Nullable String sell(ServerPlayer agent, Property p, ServerPlayer buyer) {
        String wrong = this.canSell(agent, p, buyer);
        if (wrong != null) return wrong;
        this.giveTo(p, buyer);
        p.rent = -1;
        this.setDirty();
        return null;
    }

    // ... or leases it to one: they can build on it (and use it) until the agent ends the lease. The rent is a deal between
    // them, paid by hand: the mod never takes it
    public @Nullable String lease(ServerPlayer agent, Property p, ServerPlayer tenant, long today) {
        if (!p.ownedBy(agent) || !isAgent(agent)) return "Only the Real Estate Agent who owns " + p.name + " can lease it.";
        if (tenant == agent) return "You can't lease your own lot to yourself.";
        if (p.leased()) return p.name + " is already leased to " + p.tenantName + ".";
        p.tenant = tenant.getUUID();
        p.tenantName = tenant.getName().getString();
        p.paidThrough = today;
        this.setDirty();
        return null;
    }

    public @Nullable String evict(ServerPlayer agent, Property p) {
        if (!p.ownedBy(agent)) return "Only the owner of " + p.name + " can end its lease.";
        if (!p.leased()) return p.name + " isn't leased.";
        this.endLease(p);
        return null;
    }

    private void endLease(Property p) {
        p.tenant = null;
        p.tenantName = "";
        p.paidThrough = -1;
        this.setDirty();
    }

    // Rent isn't charged by the mod: it's agreed between the agent and the tenant (a day, a week, a month: paid by hand,
    // /pay), and the agent ends the lease (/properties <name> evict) whenever a tenant stops paying. (owed: rent the old
    // automatic rent paid to an agent while they were away, still handed over at login.)

    // Logging in: any rent paid to them while they were away
    public void payOwed(ServerPlayer player) {
        Long due = this.owed.remove(player.getUUID());
        if (due == null || due <= 0) return;
        GoldMoney.give(player, due);
        player.sendSystemMessage(Component.literal("[Real Estate] Rent paid to you while you were away: " + GoldMoney.format(due) + "."));
        this.setDirty();
    }

    // What a lot is up to, in a few words
    public static String status(Property p) {
        if (p.cityOwned()) return "city land (bought at its City Chest)";
        String s = "owned by " + p.ownerName;
        if (p.leased()) s += ", leased to " + p.tenantName;
        else if (p.rent >= 0) s += ", for lease: asking " + GoldMoney.format(p.rent) + " a day";
        if (p.salePrice >= 0) s += ", for sale: " + GoldMoney.format(p.salePrice);
        return s;
    }
}
