package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.Capitalism;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

// What's been built on Friendsville's island (Friendsville.md): each building's door spot and facing (so its marks,
// like where its NPC stands, can be found again), and the slot machines' shared jackpot. Kept with the overworld's
// saved data.
public class IslandData extends SavedData {

    public record Built(long origin, int facing) {
        static final Codec<Built> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("origin").forGetter(Built::origin),
            Codec.INT.fieldOf("facing").forGetter(Built::facing)
        ).apply(i, Built::new));

        public BlockPos pos() {
            return BlockPos.of(this.origin);
        }

        public Direction direction() {
            return Direction.from2DDataValue(this.facing);
        }
    }

    static final Codec<IslandData> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.unboundedMap(Codec.STRING, Built.CODEC).optionalFieldOf("built", Map.of()).forGetter(d -> d.built),
        Codec.LONG.optionalFieldOf("jackpot", 0L).forGetter(d -> d.jackpot),
        Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("wish_done", Map.of()).forGetter(d -> d.wishDone),
        Codec.LONG.optionalFieldOf("crab_down", -1000000L).forGetter(d -> d.crabDown),
        Codec.LONG.optionalFieldOf("shark_down", -1000000L).forGetter(d -> d.sharkDown),
        Codec.INT.optionalFieldOf("sea_dressed", 0).forGetter(d -> d.seaDone),
        Codec.unboundedMap(Codec.STRING, Built.CODEC).optionalFieldOf("placed", Map.of()).forGetter(d -> d.placed),
        Codec.STRING.listOf().optionalFieldOf("hidden", List.of()).forGetter(d -> List.copyOf(d.hidden))
    ).apply(i, IslandData::new));

    static final SavedDataType<IslandData> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "friendsville_island"), IslandData::new, CODEC);

    final Map<String, Built> built = new HashMap<>();
    // the slot machines' jackpot, in nuggets
    long jackpot;
    // each neighbour's wish: the day it was last granted (IslandWishes)
    final Map<String, Long> wishDone = new HashMap<>();
    // the game time the Sand Crab was last beaten (SandCrabDen: it comes back a while after)
    long crabDown = -1000000L;
    // the game time the Megalodon was last killed (Megalodon: a new one comes a while after)
    long sharkDown = -1000000L;
    // how far IslandSea has got dressing the sea floor (chunks, then wrecks)
    int seaDone;
    // islanders an admin stood somewhere by hand (/admin npc challenger): role id -> the spot and its facing (yaw in
    // degrees, in Built.facing); over their building's mark
    final Map<String, Built> placed = new HashMap<>();
    // islanders an admin took away for good (/admin npc islander <who> remove): role ids
    final java.util.Set<String> hidden = new java.util.HashSet<>();

    public IslandData() {
    }

    private IslandData(Map<String, Built> built, long jackpot, Map<String, Long> wishDone, long crabDown, long sharkDown, int seaDone, Map<String, Built> placed, List<String> hidden) {
        this.placed.putAll(placed);
        this.hidden.addAll(hidden);
        this.seaDone = seaDone;
        this.sharkDown = sharkDown;
        this.crabDown = crabDown;
        this.wishDone.putAll(wishDone);
        this.built.putAll(built);
        this.jackpot = jackpot;
    }

    public static IslandData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public void built(IslandBuildings.Kind kind, BlockPos origin, Direction facing) {
        this.built.put(kind.id, new Built(origin.asLong(), facing.get2DDataValue()));
        this.setDirty();
    }


    // where an admin placed this islander by hand, or null (then: their building's mark)
    public @Nullable Built placed(IslandNpc.Role role) {
        return this.placed.get(role.id);
    }

    public boolean hidden(IslandNpc.Role role) {
        return this.hidden.contains(role.id);
    }

    // gone for good (true), or back (false)
    public void hide(IslandNpc.Role role, boolean hide) {
        if (hide ? this.hidden.add(role.id) : this.hidden.remove(role.id)) this.setDirty();
    }

    public void place(IslandNpc.Role role, @Nullable BlockPos at, float yaw) {
        if (at == null) this.placed.remove(role.id);
        else this.placed.put(role.id, new Built(at.asLong(), Math.round(yaw)));
        this.setDirty();
    }

    // forgets a building (IslandClear took it down)
    public void forget(IslandBuildings.Kind kind) {
        if (this.built.remove(kind.id) != null) this.setDirty();
    }
    public @Nullable Built where(IslandBuildings.Kind kind) {
        return this.built.get(kind.id);
    }

    // a building's marks (in the world), or none if it isn't built
    public List<BlockPos> marks(IslandBuildings.Kind kind, String name) {
        Built b = this.where(kind);
        if (b == null) return List.of();
        List<BlockPos> local = kind.plan().marks.getOrDefault(name, List.of());
        return local.stream().map(p -> IslandPlan.world(b.pos(), b.direction(), p)).toList();
    }

    public long sharkDown() {
        return this.sharkDown;
    }

    public void sharkDown(long gameTime) {
        this.sharkDown = gameTime;
        this.setDirty();
    }

    public long crabDown() {
        return this.crabDown;
    }

    public void crabDown(long gameTime) {
        this.crabDown = gameTime;
        this.setDirty();
    }

    public long jackpot() {
        return this.jackpot;
    }

    public void jackpot(long nuggets) {
        this.jackpot = Math.max(0, nuggets);
        this.setDirty();
    }
}
