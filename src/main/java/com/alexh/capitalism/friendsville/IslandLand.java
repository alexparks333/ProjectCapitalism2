package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.orders.Friendsville;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BambooLeaves;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.LinkedHashMap;
import java.util.Map;

// Friendsville's land, made livelier (Friendsville.md > The island's land): /admin friendsville tropics (ops, in
// Friendsville) dresses the island's open sand with palm groves, lush jungle patches (ferns, orchids, azaleas,
// bamboo...), beach hangouts by the water (a striped umbrella, towels and deck chairs), tiki torches, driftwood,
// beach bonfires with log seats, and a flock of parrots.
// Safe to run on a finished town: every piece needs open island sand with nothing but air, sand and beach plants
// round it (palms count as taken), so it never touches a building, path, garden or anything anyone built. The spots
// come from a fixed seed, so running it again only fills spots that were blocked before (nothing doubles up).
@EventBusSubscriber(modid = Capitalism.MODID)
public final class IslandLand {

    private static final PermissionCheck OPS = new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER);
    // how far out to look (the island's sand is well inside this)
    static final int EX = 96, EZ = 88;
    static final int TRIES = 900;
    static final int PARROTS = 10;

    private IslandLand() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("admin").requires(Commands.hasPermission(OPS))
            .then(Commands.literal("friendsville").then(Commands.literal("tropics").executes(c -> {
                ServerPlayer player = c.getSource().getPlayerOrException();
                if (!Friendsville.in(player)) {
                    c.getSource().sendFailure(Component.literal("Go to Friendsville first (/admin friendsville)."));
                    return 0;
                }
                Map<String, Integer> made = dress(player.level());
                StringBuilder sb = new StringBuilder();
                made.forEach((what, n) -> {
                    if (n > 0) sb.append(sb.isEmpty() ? "" : ", ").append(n).append(' ').append(what);
                });
                c.getSource().sendSuccess(() -> Component.literal(sb.isEmpty() ? "Nothing new: every spot is already dressed (or taken)."
                    : "Dressed the island: " + sb + ".").withStyle(ChatFormatting.GREEN), true);
                return 1;
            }))));
    }

    // Everything, in one go. Returns how many of each were made.
    public static Map<String, Integer> dress(ServerLevel level) {
        for (int cx = (-EX) >> 4; cx <= EX >> 4; cx++) for (int cz = (-EZ) >> 4; cz <= EZ >> 4; cz++) level.getChunk(cx, cz);
        Map<String, Integer> made = new LinkedHashMap<>();
        for (String k : new String[]{"palms", "jungle patches", "beach hangouts", "bonfires", "tiki torches", "driftwood logs", "parrots"}) made.put(k, 0);
        RandomSource random = RandomSource.create(26_12_2026L);
        for (int i = 0; i < TRIES; i++) {
            int x = random.nextInt(2 * EX + 1) - EX, z = random.nextInt(2 * EZ + 1) - EZ;
            int pick = random.nextInt(100);
            int seed = random.nextInt();
            int y = IslandTown.groundY(level, x, z);
            BlockPos ground = new BlockPos(x, y, z);
            if (y <= Friendsville.SEA || !level.getBlockState(ground).is(Blocks.SAND)) continue;
            boolean beach = waterWithin(level, x, z, 7);
            String what = null;
            if (beach) {
                if (pick < 30 && free(level, ground, 3, 5)) what = hangout(level, ground, seed) ? "beach hangouts" : null;
                else if (pick < 38 && free(level, ground, 3, 3)) what = bonfire(level, ground, seed) ? "bonfires" : null;
                else if (pick < 70 && free(level, ground, 1, 3)) what = torch(level, ground) ? "tiki torches" : null;
                else if (pick < 85 && free(level, ground, 2, 2)) what = driftwood(level, ground, seed) ? "driftwood logs" : null;
                else if (free(level, ground, 3, 10)) what = palm(level, ground, seed) ? "palms" : null;
            } else {
                if (pick < 45 && free(level, ground, 3, 10)) what = palm(level, ground, seed) ? "palms" : null;
                else if (pick < 85 && free(level, ground, 3, 3)) what = jungle(level, ground, seed) ? "jungle patches" : null;
                else if (free(level, ground, 1, 3)) what = torch(level, ground) ? "tiki torches" : null;
            }
            if (what != null) made.merge(what, 1, Integer::sum);
        }
        made.put("parrots", parrots(level, random));
        return made;
    }

    // ── where things may go ──

    // Open island sand round `ground`: within r blocks every column's top is plain sand (at about the same height) with
    // only air or beach plants above it, `up` blocks high. Palms, paving, gardens, anything built: taken.
    static boolean free(ServerLevel level, BlockPos ground, int r, int up) {
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            int x = ground.getX() + dx, z = ground.getZ() + dz;
            int y = IslandTown.groundY(level, x, z);
            if (Math.abs(y - ground.getY()) > 2) return false;
            if (!level.getBlockState(new BlockPos(x, y, z)).is(Blocks.SAND)) return false;
            for (int k = 1; k <= up + 2; k++) {
                BlockState s = level.getBlockState(new BlockPos(x, y + k, z));
                if (!(s.isAir() || s.is(Blocks.SHORT_GRASS) || s.is(Blocks.DEAD_BUSH) || s.is(Blocks.TALL_GRASS))) return false;
            }
        }
        return true;
    }

    static boolean waterWithin(ServerLevel level, int x, int z, int r) {
        for (int dx = -r; dx <= r; dx += 2) for (int dz = -r; dz <= r; dz += 2) {
            int y = IslandTown.groundY(level, x + dx, z + dz);
            if (level.getBlockState(new BlockPos(x + dx, y, z + dz)).is(Blocks.WATER)) return true;
        }
        return false;
    }

    private static boolean place(ServerLevel level, IslandPlan p, BlockPos ground) {
        return p.place(level, ground, Direction.NORTH).built();
    }

    // ── the pieces (drawn facing north, so no turning: states are set as they should stand) ──

    // a palm (sometimes two, leaning apart)
    static boolean palm(ServerLevel level, BlockPos ground, int seed) {
        IslandPlan p = new IslandPlan();
        int[][] leans = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        int[] lean = leans[Math.floorMod(seed, 4)];
        IslandBuildings.palm(p, 0, 0, 5 + Math.floorMod(seed >> 3, 4), lean[0], lean[1]);
        if (Math.floorMod(seed >> 6, 3) == 0) IslandBuildings.palm(p, -lean[0] * 2 + lean[1], -lean[1] * 2 + lean[0], 4 + Math.floorMod(seed >> 9, 3), -lean[0], -lean[1]);
        // a few beach plants round its foot
        p.set(1, 1, 1, Blocks.FERN);
        p.set(-1, 1, -1, Blocks.SHORT_GRASS);
        return place(level, p, ground);
    }

    // a lush little patch: grass, ferns, tall ferns, orchids, alliums, azaleas, a clump of bamboo
    static boolean jungle(ServerLevel level, BlockPos ground, int seed) {
        IslandPlan p = new IslandPlan();
        Block[] small = {Blocks.FERN, Blocks.FERN, Blocks.BLUE_ORCHID, Blocks.ALLIUM, Blocks.SHORT_GRASS, Blocks.ORANGE_TULIP, Blocks.PINK_TULIP, Blocks.TORCHFLOWER};
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            double r = Math.sqrt(x * x + z * z) + (Math.floorMod(seed + x * 7 + z * 3, 5)) * 0.15;
            if (r > 3.1) continue;
            p.soft(x, 0, z, Blocks.GRASS_BLOCK.defaultBlockState());
            int h = Math.floorMod(x * 31 + z * 17 + seed, 9);
            if (h == 0) tall(p, x, z, Blocks.LARGE_FERN);
            else if (h == 1) tall(p, x, z, Blocks.TALL_GRASS);
            else if (h == 2) p.set(x, 1, z, Math.floorMod(seed, 2) == 0 ? Blocks.FLOWERING_AZALEA : Blocks.AZALEA);
            else if (h < 7) p.set(x, 1, z, small[Math.floorMod(x * 5 + z * 11 + seed, small.length)]);
        }
        // a bamboo clump on one side
        int bx = Math.floorMod(seed >> 4, 2) == 0 ? 2 : -2;
        for (int[] b : new int[][]{{bx, 0}, {bx, 1}, {bx + (bx > 0 ? -1 : 1), -1}}) {
            int height = 4 + Math.floorMod(seed + b[1] * 13, 4);
            // (taller than any plant drawn there, so it replaces it whole)
            for (int k = 1; k <= height; k++) {
                BambooLeaves leaves = k >= height - 1 ? BambooLeaves.LARGE : k == height - 2 ? BambooLeaves.SMALL : BambooLeaves.NONE;
                p.set(b[0], k, b[1], Blocks.BAMBOO.defaultBlockState().setValue(BlockStateProperties.BAMBOO_LEAVES, leaves).setValue(BlockStateProperties.AGE_1, 1));
            }
        }
        return place(level, p, ground);
    }

    private static void tall(IslandPlan p, int x, int z, Block plant) {
        BlockState s = plant.defaultBlockState();
        p.set(x, 1, z, s.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
        p.set(x, 2, z, s.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
    }

    // a beach hangout: a striped umbrella on a pole, two towels and two deck chairs under it
    static boolean hangout(ServerLevel level, BlockPos ground, int seed) {
        Block[][] stripes = {
            {Blocks.WOOL.red(), Blocks.WOOL.white()}, {Blocks.WOOL.blue(), Blocks.WOOL.white()},
            {Blocks.WOOL.yellow(), Blocks.WOOL.orange()}, {Blocks.WOOL.pink(), Blocks.WOOL.lightBlue()},
            {Blocks.WOOL.lime(), Blocks.WOOL.yellow()}};
        Block[] towels = {Blocks.CARPET.red(), Blocks.CARPET.lightBlue(), Blocks.CARPET.yellow(), Blocks.CARPET.pink(),
            Blocks.CARPET.lime(), Blocks.CARPET.orange(), Blocks.CARPET.purple()};
        Block[] s = stripes[Math.floorMod(seed, stripes.length)];
        IslandPlan p = new IslandPlan();
        for (int k = 1; k <= 3; k++) p.set(0, k, 0, Blocks.BIRCH_FENCE);
        // the canopy: a 3x3 of stripes, its edges a step lower
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) p.set(x, 4, z, s[Math.floorMod(x + z, 2)]);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (int w = -1; w <= 1; w++) {
                int x = d.getStepX() * 2 + (d.getAxis() == Direction.Axis.Z ? w : 0);
                int z = d.getStepZ() * 2 + (d.getAxis() == Direction.Axis.X ? w : 0);
                p.set(x, 3, z, Blocks.WOOL_SLAB.white().defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
            }
        }
        // two towels side by side, and two deck chairs facing the same way
        Block t1 = towels[Math.floorMod(seed >> 3, towels.length)], t2 = towels[Math.floorMod((seed >> 3) + 3, towels.length)];
        p.set(-1, 1, 1, t1).set(-1, 1, 2, t1).set(1, 1, 1, t2).set(1, 1, 2, t2);
        BlockState chair = Blocks.BIRCH_STAIRS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        p.set(-1, 1, -1, chair).set(1, 1, -1, chair);
        // now and then a clay pot between the towels (the cooler)
        if (Math.floorMod(seed >> 7, 2) == 0) p.set(0, 1, 2, Blocks.DECORATED_POT);
        return place(level, p, ground);
    }

    // a beach bonfire: a campfire in a ring of sandstone with three log seats round it
    static boolean bonfire(ServerLevel level, BlockPos ground, int seed) {
        IslandPlan p = new IslandPlan();
        p.set(0, 1, 0, Blocks.CAMPFIRE);
        BlockState logX = Blocks.STRIPPED_OAK_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X);
        BlockState logZ = Blocks.STRIPPED_OAK_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z);
        p.set(-1, 1, -2, logX).set(0, 1, -2, logX);
        p.set(-2, 1, 0, logZ).set(-2, 1, 1, logZ);
        p.set(2, 1, -1, logZ).set(2, 1, 0, logZ);
        if (Math.floorMod(seed, 2) == 0) p.set(1, 1, 2, Blocks.BARREL);
        return place(level, p, ground);
    }

    // a tiki torch: two bamboo fence posts and a torch
    static boolean torch(ServerLevel level, BlockPos ground) {
        IslandPlan p = new IslandPlan();
        p.set(0, 1, 0, Blocks.BAMBOO_FENCE).set(0, 2, 0, Blocks.BAMBOO_FENCE).set(0, 3, 0, Blocks.TORCH);
        return place(level, p, ground);
    }

    // driftwood: a weathered log lying on the sand, with a bit of seagrass-green moss
    static boolean driftwood(ServerLevel level, BlockPos ground, int seed) {
        IslandPlan p = new IslandPlan();
        boolean alongX = Math.floorMod(seed, 2) == 0;
        BlockState log = Blocks.STRIPPED_BIRCH_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, alongX ? Direction.Axis.X : Direction.Axis.Z);
        int len = 2 + Math.floorMod(seed >> 2, 2);
        for (int k = 0; k < len; k++) p.set(alongX ? k - 1 : 0, 1, alongX ? 0 : k - 1, log);
        p.set(alongX ? len - 1 : 1, 1, alongX ? 1 : len - 1, Blocks.MOSS_CARPET);
        return place(level, p, ground);
    }

    // a flock of parrots round the palms (only as many as it takes to make PARROTS on the island)
    static int parrots(ServerLevel level, RandomSource random) {
        AABB island = new AABB(-EX, Friendsville.SEA - 4, -EZ, EX, Friendsville.SEA + 60, EZ);
        int have = level.getEntities(EntityTypes.PARROT, island, e -> true).size();
        int made = 0;
        for (int i = 0; i < 600 && have + made < PARROTS; i++) {
            int x = random.nextInt(2 * EX + 1) - EX, z = random.nextInt(2 * EZ + 1) - EZ;
            int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
            if (!level.getBlockState(new BlockPos(x, top, z)).is(Blocks.JUNGLE_LEAVES)) continue;
            BlockPos at = new BlockPos(x, top + 1, z);
            if (!level.getBlockState(at).isAir()) continue;
            Mob parrot = EntityTypes.PARROT.create(level, EntitySpawnReason.COMMAND);
            if (parrot == null) continue;
            parrot.snapTo(x + 0.5, top + 1, z + 0.5, random.nextFloat() * 360, 0);
            parrot.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.COMMAND, null);
            parrot.setPersistenceRequired();
            level.addFreshEntity(parrot);
            made++;
        }
        return made;
    }
}
