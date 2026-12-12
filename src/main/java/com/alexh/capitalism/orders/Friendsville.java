package com.alexh.capitalism.orders;

import com.alexh.capitalism.Capitalism;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Friendsville (OrderBoard.md > Friendsville): our sister town, a world of its own (data/capitalism/dimension/
// friendsville.json: a warm turquoise ocean, 10 blocks deep, forever). It starts as a sandy desert island about the
// size of our town (generate(), once, the first time anyone goes): dunes over a sandstone core, shallows fading out
// to deep water, a few palms, dead bushes, seagrass, and a wooden dock on the south shore where the ferry lands, with
// an Order Board on it. Admins build the town on it in creative.
// Nobody can find it by exploring. Players go by the ferry: a ship admins moor on the mainland (FerryBoat: hidden
// until the town is Best Friends with Friendsville, OrderBoard.LEVELS, 300 orders), and the board on the dock (or
// the ferry moored there) brings them home, to where they left from.
// Ops go any time: /admin friendsville (and /admin friendsville home).
public class Friendsville extends SavedData {

    public static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath(Capitalism.MODID, "friendsville"));
    // the Friendship level that opens the ferry (Best Friends)
    public static final int FERRY_LEVEL = 5;

    // the island: half its size east-west and north-south, the sea's surface, the sea floor's top
    static final int RX = 70;
    static final int RZ = 62;
    public static final int SEA = 63;
    static final int FLOOR = 53;
    // the dock: from the south shore out to sea; the ferry lands at its end
    static final int DOCK_X = 0;

    public record Return(String dimension, double x, double y, double z, float yaw) {
        static final Codec<Return> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("dim").forGetter(Return::dimension),
            Codec.DOUBLE.fieldOf("x").forGetter(Return::x),
            Codec.DOUBLE.fieldOf("y").forGetter(Return::y),
            Codec.DOUBLE.fieldOf("z").forGetter(Return::z),
            Codec.FLOAT.optionalFieldOf("yaw", 0F).forGetter(Return::yaw)
        ).apply(i, Return::new));
    }

    static final Codec<Friendsville> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.BOOL.optionalFieldOf("generated", false).forGetter(f -> f.generated),
        Codec.INT.optionalFieldOf("dock_z", 0).forGetter(f -> f.dockZ),
        Codec.INT.optionalFieldOf("dock_y", SEA + 1).forGetter(f -> f.dockY),
        Codec.unboundedMap(UUIDUtil.STRING_CODEC, Return.CODEC).optionalFieldOf("returns", Map.of()).forGetter(f -> f.returns),
        Codec.LONG.listOf().optionalFieldOf("ferries", List.of()).forGetter(f -> f.ferries),
        Mooring.CODEC.listOf().optionalFieldOf("moorings", List.of()).forGetter(f -> f.moorings)
    ).apply(i, Friendsville::new));

    // A ferry on the mainland (FerryBoat): where it's moored (its dimension, stern, the way its bow points) and, once
    // it's been built (when the town became Best Friends with Friendsville), its box. Until then it's hidden.
    public static final class Mooring {
        static final Codec<Mooring> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("dim").forGetter(m -> m.dim),
            Codec.LONG.fieldOf("stern").forGetter(m -> m.stern),
            Codec.INT.fieldOf("facing").forGetter(m -> m.facing),
            Codec.BOOL.optionalFieldOf("built", false).forGetter(m -> m.built),
            Codec.LONG.optionalFieldOf("lo", 0L).forGetter(m -> m.lo),
            Codec.LONG.optionalFieldOf("hi", 0L).forGetter(m -> m.hi)
        ).apply(i, Mooring::new));

        public final String dim;
        public final long stern;
        public final int facing;
        public boolean built;
        public long lo, hi;

        public Mooring(String dim, long stern, int facing, boolean built, long lo, long hi) {
            this.dim = dim;
            this.stern = stern;
            this.facing = facing;
            this.built = built;
            this.lo = lo;
            this.hi = hi;
        }

        public BlockPos sternPos() {
            return BlockPos.of(this.stern);
        }

        public Direction direction() {
            return Direction.from2DDataValue(this.facing);
        }

        boolean contains(String dim, BlockPos pos) {
            if (!this.built || !this.dim.equals(dim)) return false;
            BlockPos a = BlockPos.of(this.lo), b = BlockPos.of(this.hi);
            return pos.getX() >= a.getX() && pos.getX() <= b.getX() && pos.getY() >= a.getY() && pos.getY() <= b.getY()
                && pos.getZ() >= a.getZ() && pos.getZ() <= b.getZ();
        }
    }

    static final SavedDataType<Friendsville> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "friendsville"), Friendsville::new, CODEC);

    boolean generated;
    // where the ferry lands: the dock's end (x = DOCK_X), standing height
    int dockZ;
    int dockY = SEA + 1;
    final Map<UUID, Return> returns = new HashMap<>();
    // the ferries (FerryBoat): each one's box as two packed block positions, its low corner then its high one
    final List<Long> ferries = new ArrayList<>();
    // the ferries on the mainland (FerryBoat), hidden until the town is Best Friends with Friendsville
    final List<Mooring> moorings = new ArrayList<>();

    public Friendsville() {
    }

    private Friendsville(boolean generated, int dockZ, int dockY, Map<UUID, Return> returns, List<Long> ferries, List<Mooring> moorings) {
        this.ferries.addAll(ferries);
        this.moorings.addAll(moorings);
        this.generated = generated;
        this.dockZ = dockZ;
        this.dockY = dockY;
        this.returns.putAll(returns);
    }

    // the dock's land end (its first plank, on the beach), for the town's path down to it (IslandTown)
    public static BlockPos dockFoot(MinecraftServer server) {
        Friendsville f = get(server);
        return new BlockPos(DOCK_X, f.dockY - 1, f.dockZ - 25);
    }

    // (kept with the overworld's saved data, so it's there whatever dimension asks)
    public static Friendsville get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public static @Nullable ServerLevel level(MinecraftServer server) {
        return server.getLevel(KEY);
    }

    public static boolean in(ServerPlayer player) {
        return player.level().dimension() == KEY;
    }

    public boolean generated() {
        return this.generated;
    }

    // ── the ferries (FerryBoat) ──

    public void addFerry(net.minecraft.world.level.levelgen.structure.BoundingBox box) {
        this.ferries.add(new BlockPos(box.minX(), box.minY(), box.minZ()).asLong());
        this.ferries.add(new BlockPos(box.maxX(), box.maxY(), box.maxZ()).asLong());
        this.setDirty();
    }

    public boolean onFerry(BlockPos pos) {
        for (int i = 0; i + 1 < this.ferries.size(); i += 2) {
            BlockPos lo = BlockPos.of(this.ferries.get(i)), hi = BlockPos.of(this.ferries.get(i + 1));
            if (pos.getX() >= lo.getX() && pos.getX() <= hi.getX() && pos.getY() >= lo.getY() && pos.getY() <= hi.getY()
                && pos.getZ() >= lo.getZ() && pos.getZ() <= hi.getZ()) return true;
        }
        return false;
    }

    // ── the mainland's ferries ──

    public List<Mooring> moorings() {
        return this.moorings;
    }

    public void moor(String dim, BlockPos stern, Direction facing) {
        this.moorings.add(new Mooring(dim, stern.asLong(), facing.get2DDataValue(), false, 0L, 0L));
        this.setDirty();
    }

    // a docked mainland ferry hidden again (its blocks taken away by FerryBoat.hide): back to a mooring only
    public void unbuilt(Mooring m) {
        m.built = false;
        m.lo = 0L;
        m.hi = 0L;
        this.setDirty();
    }

    public void built(Mooring m, net.minecraft.world.level.levelgen.structure.BoundingBox box) {
        m.built = true;
        m.lo = new BlockPos(box.minX(), box.minY(), box.minZ()).asLong();
        m.hi = new BlockPos(box.maxX(), box.maxY(), box.maxZ()).asLong();
        this.setDirty();
    }

    public @Nullable Mooring mooringAt(String dim, BlockPos pos) {
        for (Mooring m : this.moorings) if (m.contains(dim, pos)) return m;
        return null;
    }

    // the mainland ferry in `dim` moored nearest `pos` within `range`, null if there's none; `forget`: and forgets it
    // (taking its blocks away is FerryBoat.unbuild's job)
    public @Nullable Mooring forgetMooring(String dim, BlockPos pos, double range, boolean forget) {
        Mooring best = null;
        double bestD = range * range;
        for (Mooring m : this.moorings) {
            if (!m.dim.equals(dim)) continue;
            double d = pos.distSqr(m.sternPos());
            if (d < bestD) {
                bestD = d;
                best = m;
            }
        }
        if (best != null && forget) {
            this.moorings.remove(best);
            this.setDirty();
        }
        return best;
    }

    // the box of the island ferry nearest `pos` within `range` blocks, null if there's none; `forget`: and forgets it
    public net.minecraft.world.level.levelgen.structure.@Nullable BoundingBox forgetFerry(BlockPos pos, double range, boolean forget) {
        int best = -1;
        double bestD = range * range;
        for (int i = 0; i + 1 < this.ferries.size(); i += 2) {
            BlockPos lo = BlockPos.of(this.ferries.get(i)), hi = BlockPos.of(this.ferries.get(i + 1));
            double d = pos.distSqr(new BlockPos((lo.getX() + hi.getX()) / 2, (lo.getY() + hi.getY()) / 2, (lo.getZ() + hi.getZ()) / 2));
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        if (best < 0) return null;
        BlockPos lo = BlockPos.of(this.ferries.get(best)), hi = BlockPos.of(this.ferries.get(best + 1));
        if (forget) {
            this.ferries.remove(best + 1);
            this.ferries.remove(best);
            this.setDirty();
        }
        return net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(lo, hi);
    }

    // ── the ferry ──

    // the town is Best Friends with Friendsville (or they're an op)
    public static boolean mayGo(ServerPlayer player) {
        return OrderBoard.level(OrderBoard.get(player.level().getServer()).filledTotal()) >= FERRY_LEVEL
            || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    // To Friendsville (remembering where they left from), or home from it. False if they may not go.
    public static boolean ferry(ServerPlayer player) {
        return in(player) ? home(player) : visit(player, false);
    }

    public static boolean visit(ServerPlayer player, boolean admin) {
        MinecraftServer server = player.level().getServer();
        ServerLevel fv = level(server);
        if (fv == null || (!admin && !mayGo(player))) return false;
        Friendsville data = get(server);
        if (!data.generated) data.generate(fv);
        if (!in(player)) {
            data.returns.put(player.getUUID(), new Return(player.level().dimension().identifier().toString(), player.getX(), player.getY(), player.getZ(), player.getYRot()));
            data.setDirty();
        }
        Vec3 to = new Vec3(DOCK_X + 0.5, data.dockY, data.dockZ - 1.5);
        player.teleport(new TeleportTransition(fv, to, Vec3.ZERO, 0F, 0F, TeleportTransition.DO_NOTHING));
        fv.playSound(null, BlockPos.containing(to), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.8F, 1.2F);
        player.sendSystemMessage(Component.literal("⛵ The ferry pulls up to Friendsville's dock. Welcome, neighbor!").withStyle(ChatFormatting.AQUA));
        return true;
    }

    // back to where they left from (the overworld's spawn if that's gone)
    public static boolean home(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        Friendsville data = get(server);
        Return back = data.returns.remove(player.getUUID());
        data.setDirty();
        ServerLevel level = null;
        Vec3 to;
        float yaw = player.getYRot();
        if (back != null) {
            Identifier id = Identifier.tryParse(back.dimension());
            level = id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        }
        if (level != null && level.dimension() != KEY) {
            to = new Vec3(back.x(), back.y(), back.z());
            yaw = back.yaw();
        } else {
            level = server.overworld();
            BlockPos spawn = level.getRespawnData().pos();
            to = Vec3.atBottomCenterOf(level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn));
        }
        player.teleport(new TeleportTransition(level, to, Vec3.ZERO, yaw, 0F, TeleportTransition.DO_NOTHING));
        player.sendSystemMessage(Component.literal("⛵ The ferry brings you home. Friendsville waves goodbye!").withStyle(ChatFormatting.AQUA));
        return true;
    }

    // ── the island ──

    // how far out a column is: under 1 the island, 1 to SHORE the shallows (the island's edge wobbles: a few waves
    // round the coast, so it's no perfect oval)
    static final double SHORE = 1.4;

    static double reach(int x, int z) {
        double a = Math.atan2(z, x);
        double wobble = 1.0 + 0.10 * Math.sin(3 * a + 0.7) + 0.06 * Math.sin(5 * a + 2.1) + 0.04 * Math.sin(9 * a + 4.0);
        double dx = x / (double) RX, dz = z / (double) RZ;
        return Math.sqrt(dx * dx + dz * dz) / wobble;
    }

    // the sand's height there: dunes rising to the middle, rolling a little
    static int landHeight(int x, int z, double d) {
        double rise = 5.5 * Math.pow(Math.max(0, 1 - d), 0.8);
        double dunes = 1.2 * Math.sin(x * 0.13 + 1.3) * Math.cos(z * 0.11 + 0.4) + 0.7 * Math.sin((x + z) * 0.07);
        return SEA + 1 + (int) Math.round(rise + Math.max(0, dunes) * Math.min(1, (1 - d) * 4));
    }

    // Builds the island (once): sand, sandstone under it, the shallows, palms, dead bushes, seagrass, the dock and
    // its Order Board.
    void generate(ServerLevel level) {
        int ex = (int) Math.ceil(RX * 1.25 * SHORE), ez = (int) Math.ceil(RZ * 1.25 * SHORE);
        for (int cx = (-ex) >> 4; cx <= ex >> 4; cx++) for (int cz = (-ez) >> 4; cz <= ez >> 4; cz++) level.getChunk(cx, cz);
        RandomSource random = RandomSource.create(1957L);
        BlockState sand = Blocks.SAND.defaultBlockState();
        BlockState sandstone = Blocks.SANDSTONE.defaultBlockState();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = -ex; x <= ex; x++) {
            for (int z = -ez; z <= ez; z++) {
                double d = reach(x, z);
                if (d >= SHORE) continue;
                if (d < 1) {
                    int top = landHeight(x, z, d);
                    for (int y = FLOOR - 2; y <= top; y++) level.setBlock(p.set(x, y, z), y < top - 3 ? sandstone : sand, 2);
                } else {
                    // the shallows: the sea floor rises toward the beach, so the water fades from deep blue to turquoise
                    double t = (SHORE - d) / (SHORE - 1);
                    int top = FLOOR + (int) Math.round(t * t * (SEA - 1 - FLOOR));
                    for (int y = FLOOR - 2; y <= top; y++) level.setBlock(p.set(x, y, z), sand, 2);
                    if (top < SEA - 1 && random.nextInt(9) == 0) level.setBlock(p.set(x, top + 1, z), Blocks.SEAGRASS.defaultBlockState(), 2);
                }
            }
        }
        // a few palms and dead bushes on the sand
        for (int i = 0, palms = 0; i < 400 && palms < 9; i++) {
            int x = random.nextInt(2 * RX) - RX, z = random.nextInt(2 * RZ) - RZ;
            double d = reach(x, z);
            if (d > 0.85 || d < 0.25 || Math.abs(x - DOCK_X) < 8) continue;
            this.palm(level, new BlockPos(x, landHeight(x, z, d) + 1, z), random);
            palms++;
        }
        for (int i = 0; i < 60; i++) {
            int x = random.nextInt(2 * RX) - RX, z = random.nextInt(2 * RZ) - RZ;
            double d = reach(x, z);
            if (d > 0.95) continue;
            BlockPos at = new BlockPos(x, landHeight(x, z, d) + 1, z);
            if (level.getBlockState(at).isAir()) level.setBlock(at, Blocks.DEAD_BUSH.defaultBlockState(), 2);
        }
        // the dock: from the south beach straight out to sea, three planks wide, on posts; an Order Board at the end
        int shoreZ = 0;
        for (int z = 0; z < RZ * 2; z++) if (reach(DOCK_X, z) >= 1) {
            shoreZ = z;
            break;
        }
        int deck = SEA + 1;
        int end = shoreZ + 22;
        for (int z = shoreZ - 4; z <= end; z++) {
            for (int x = DOCK_X - 1; x <= DOCK_X + 1; x++) {
                for (int y = deck; y <= deck + 3; y++) level.setBlock(p.set(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                level.setBlock(p.set(x, deck, z), Blocks.SPRUCE_PLANKS.defaultBlockState(), 2);
            }
            if ((z - shoreZ) % 4 == 0) {
                for (int x : new int[]{DOCK_X - 2, DOCK_X + 2}) {
                    for (int y = FLOOR; y <= deck; y++) level.setBlock(p.set(x, y, z), Blocks.SPRUCE_LOG.defaultBlockState(), 2);
                    level.setBlock(p.set(x, deck + 1, z), Blocks.SPRUCE_FENCE.defaultBlockState(), 2);
                    if ((z - shoreZ) % 8 == 0) level.setBlock(p.set(x, deck + 2, z), Blocks.LANTERN.defaultBlockState(), 2);
                }
            }
        }
        this.dockZ = end - 1;
        this.dockY = deck + 1;
        // the board at the dock's end, facing back toward the island (where people walk up from)
        OrderBoardBlock.place(level, new BlockPos(DOCK_X, deck + 1, end), Direction.NORTH);
        this.generated = true;
        this.setDirty();
    }

    // a palm: a trunk leaning a little, a crown of fronds drooping out four ways, and a few cocoa pods
    private void palm(ServerLevel level, BlockPos base, RandomSource random) {
        Direction lean = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        int height = 6 + random.nextInt(3);
        BlockPos at = base;
        BlockState log = Blocks.JUNGLE_LOG.defaultBlockState();
        for (int i = 0; i < height; i++) {
            level.setBlock(at, log, 2);
            at = at.above();
            if (i == 3 || i == 5) at = at.relative(lean);
        }
        BlockPos top = at.below();
        BlockState leaves = Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
        level.setBlock(top.above(), leaves, 2);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (int i = 1; i <= 3; i++) {
                BlockPos f = top.relative(d, i).below(i == 3 ? 1 : 0);
                if (level.getBlockState(f).isAir()) level.setBlock(f, leaves, 2);
            }
            BlockPos side = top.relative(d).relative(d.getClockWise());
            if (level.getBlockState(side).isAir()) level.setBlock(side, leaves, 2);
        }
    }
}
