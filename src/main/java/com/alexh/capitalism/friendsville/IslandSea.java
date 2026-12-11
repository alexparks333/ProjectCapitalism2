package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.orders.Friendsville;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;
import java.util.Optional;

// Friendsville's sea (Friendsville.md > The sea). The flat sea round the island gets dressed, a chunk at a time while
// someone's on the island (saved, so it's done once): seagrass everywhere, a fringing coral reef in the shallows round
// the beach (coral blocks, corals, fans, sea pickles), kelp forests out in the deep, mossy boulders, and then sunken
// ships (with loot) and warm ocean ruins further out. Only ever over the sea's own sand floor, in its own water.
// And the sea's alive: round everyone on the island there are always schools of tropical fish, cod, pufferfish,
// squid and glow squid, pods of dolphins, and sea turtles in the water and on the beaches.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class IslandSea {

    private static final PermissionCheck OPS = new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER);
    // how far out it's dressed (the Megalodon's loop is 150 x 135)
    static final int EX = 176, EZ = 160;
    static final int CX0 = -EX >> 4, CX1 = EX >> 4, CZ0 = -EZ >> 4, CZ1 = EZ >> 4;
    static final int CHUNKS = (CX1 - CX0 + 1) * (CZ1 - CZ0 + 1);

    // the wrecks and ruins: where round the island (an angle, how far out as a share of the island's size), and which
    record Wreck(double angle, double out, String template) {
    }

    static final List<Wreck> WRECKS = List.of(
        new Wreck(0.3, 1.75, "shipwreck/rightsideup_full"),
        new Wreck(2.2, 1.85, "shipwreck/sideways_full"),
        new Wreck(3.6, 1.7, "shipwreck/upsidedown_full"),
        new Wreck(5.0, 1.95, "shipwreck/rightsideup_backhalf"),
        new Wreck(1.0, 1.55, "underwater_ruin/warm_1"),
        new Wreck(2.7, 1.6, "underwater_ruin/big_warm_4"),
        new Wreck(4.2, 1.55, "underwater_ruin/warm_5"),
        new Wreck(4.6, 2.0, "underwater_ruin/big_warm_6"),
        new Wreck(5.7, 1.6, "underwater_ruin/warm_3"),
        new Wreck(0.8, 2.05, "underwater_ruin/warm_7"));

    private IslandSea() {
    }

    // ══════════════ dressing the sea floor ══════════════

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel level = Friendsville.level(server);
        if (level == null || level.players().isEmpty()) return;
        IslandData data = IslandData.get(server);
        if (data.seaDone < CHUNKS + WRECKS.size()) {
            int i = data.seaDone;
            if (i < CHUNKS) {
                int w = CX1 - CX0 + 1;
                dress(level, CX0 + i % w, CZ0 + i / w);
            } else {
                wreck(level, WRECKS.get(i - CHUNKS), i);
            }
            data.seaDone = i + 1;
            data.setDirty();
        }
        if (server.getTickCount() % 100 == 33) for (ServerPlayer p : level.players()) if (!p.isSpectator()) life(level, p);
    }

    // The sea floor's top at (x, z): the first block under the water from the surface down; null if that column
    // isn't open sea (something's on or over the water there, or it's land). The sea's top water block is at SEA.
    static BlockPos floor(ServerLevel level, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, Friendsville.SEA, z);
        for (int k = 1; k <= 3; k++) if (!level.getBlockState(p.setY(Friendsville.SEA + k)).isAir()) return null;
        p.setY(Friendsville.SEA);
        if (!level.getBlockState(p).is(Blocks.WATER)) return null;
        while (p.getY() > level.getMinY() && level.getBlockState(p).is(Blocks.WATER)) p.move(Direction.DOWN);
        return p.immutable();
    }

    static double reach(double x, double z) {
        double dx = x / 70.0, dz = z / 62.0;
        return Math.sqrt(dx * dx + dz * dz);
    }

    static final Block[][] CORALS = {
        {Blocks.TUBE_CORAL_BLOCK, Blocks.TUBE_CORAL, Blocks.TUBE_CORAL_FAN, Blocks.TUBE_CORAL_WALL_FAN},
        {Blocks.BRAIN_CORAL_BLOCK, Blocks.BRAIN_CORAL, Blocks.BRAIN_CORAL_FAN, Blocks.BRAIN_CORAL_WALL_FAN},
        {Blocks.BUBBLE_CORAL_BLOCK, Blocks.BUBBLE_CORAL, Blocks.BUBBLE_CORAL_FAN, Blocks.BUBBLE_CORAL_WALL_FAN},
        {Blocks.FIRE_CORAL_BLOCK, Blocks.FIRE_CORAL, Blocks.FIRE_CORAL_FAN, Blocks.FIRE_CORAL_WALL_FAN},
        {Blocks.HORN_CORAL_BLOCK, Blocks.HORN_CORAL, Blocks.HORN_CORAL_FAN, Blocks.HORN_CORAL_WALL_FAN}};

    static void dress(ServerLevel level, int cx, int cz) {
        level.getChunk(cx, cz);
        RandomSource random = RandomSource.create(cx * 341873128712L + cz * 132897987541L);
        for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
            int x = (cx << 4) + lx, z = (cz << 4) + lz;
            BlockPos f = floor(level, x, z);
            if (f == null || !level.getBlockState(f).is(Blocks.SAND)) continue;
            int depth = Friendsville.SEA - f.getY();
            if (depth < 2) continue;
            double r = reach(x, z);
            // a reef: in the shallows round the island and in patches further out
            double reefNoise = Math.sin(x * 0.11 + 0.5) * Math.cos(z * 0.13 + 1.7) + 0.6 * Math.sin((x - z) * 0.05);
            boolean reef = r > 1.02 && r < 1.5 && reefNoise > -0.6 || r >= 1.5 && reefNoise > 0.7;
            double kelpNoise = Math.sin(x * 0.07 + 2.0) + Math.cos(z * 0.06 + 0.3) + 0.5 * Math.sin((x + z) * 0.11);
            boolean kelp = r > 1.35 && depth >= 6 && kelpNoise > 0.6;
            if (reef && random.nextInt(2) == 0) {
                coral(level, f, random, depth);
            } else if (kelp && random.nextInt(2) == 0) {
                int h = Math.max(2, depth - 1 - random.nextInt(4));
                for (int k = 1; k < h; k++) level.setBlock(f.above(k), Blocks.KELP_PLANT.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(f.above(h), Blocks.KELP.defaultBlockState().setValue(BlockStateProperties.AGE_25, 25), Block.UPDATE_CLIENTS);
            } else if (random.nextInt(900) == 0 && depth >= 4) {
                boulder(level, f, random);
            } else {
                int k = random.nextInt(100);
                if (k < (reef ? 35 : 30)) level.setBlock(f.above(), Blocks.SEAGRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
                else if (k < (reef ? 45 : 40) && depth >= 3) {
                    level.setBlock(f.above(), Blocks.TALL_SEAGRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
                    level.setBlock(f.above(2), Blocks.TALL_SEAGRASS.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
                } else if (reef && k < 42) {
                    pickles(level, f.above(), random);
                }
            }
        }
    }

    // a little coral head: a mound of coral blocks with corals and fans on top, fans on its sides, sea pickles
    static void coral(ServerLevel level, BlockPos f, RandomSource random, int depth) {
        Block[] kind = CORALS[random.nextInt(CORALS.length)];
        int h = 1 + random.nextInt(Math.max(1, Math.min(4, depth - 2)));
        level.setBlock(f, kind[0].defaultBlockState(), Block.UPDATE_CLIENTS);
        for (int k = 1; k < h; k++) level.setBlock(f.above(k), kind[0].defaultBlockState(), Block.UPDATE_CLIENTS);
        BlockPos top = f.above(h);
        if (level.getBlockState(top).is(Blocks.WATER) && top.getY() < Friendsville.SEA) {
            int c = random.nextInt(4);
            if (c < 3) level.setBlock(top, (c == 0 ? kind[2] : kind[1]).defaultBlockState(), Block.UPDATE_CLIENTS);
            else pickles(level, top, random);
        }
        for (int k = 1; k < h; k++) for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos side = f.above(k).relative(d);
            if (random.nextInt(3) == 0 && level.getBlockState(side).is(Blocks.WATER))
                level.setBlock(side, kind[3].defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, d), Block.UPDATE_CLIENTS);
        }
    }

    static void pickles(ServerLevel level, BlockPos at, RandomSource random) {
        if (!level.getBlockState(at).is(Blocks.WATER)) return;
        level.setBlock(at, Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, 1 + random.nextInt(4)), Block.UPDATE_CLIENTS);
    }

    // a mossy boulder half sunk in the sand
    static void boulder(ServerLevel level, BlockPos f, RandomSource random) {
        BlockState[] stone = {Blocks.MOSSY_COBBLESTONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(), Blocks.ANDESITE.defaultBlockState(), Blocks.STONE.defaultBlockState()};
        double rad = 1.2 + random.nextDouble() * 1.3;
        int n = (int) Math.ceil(rad);
        for (int x = -n; x <= n; x++) for (int y = -1; y <= n; y++) for (int z = -n; z <= n; z++) {
            if (x * x + y * y * 1.6 + z * z > rad * rad) continue;
            BlockPos at = f.offset(x, y, z);
            BlockState s = level.getBlockState(at);
            if (s.is(Blocks.WATER) || s.is(Blocks.SAND) || s.is(Blocks.SEAGRASS)) level.setBlock(at, stone[random.nextInt(stone.length)], Block.UPDATE_CLIENTS);
        }
    }

    // ── wrecks and ruins ──

    static void wreck(ServerLevel level, Wreck w, int seed) {
        Optional<StructureTemplate> t = level.getServer().getStructureTemplateManager().get(Identifier.withDefaultNamespace(w.template));
        if (t.isEmpty()) return;
        RandomSource random = RandomSource.create(seed * 9137L);
        int x = (int) Math.round(Math.cos(w.angle) * 70 * w.out), z = (int) Math.round(Math.sin(w.angle) * 62 * w.out);
        for (int cx = (x - 24) >> 4; cx <= (x + 24) >> 4; cx++) for (int cz = (z - 24) >> 4; cz <= (z + 24) >> 4; cz++) level.getChunk(cx, cz);
        BlockPos f = floor(level, x, z);
        if (f == null) return;
        boolean ruin = w.template.startsWith("underwater_ruin");
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(Rotation.getRandom(random))
            .addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR);
        BlockPos at = f.below(ruin ? 1 : 2);
        BoundingBox box = t.get().getBoundingBox(settings, at);
        // only into the sea: every spot it'd fill is water, the sea's sand, or what this dressed it with
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            BlockState s = level.getBlockState(p);
            if (!s.is(Blocks.WATER) && !s.is(Blocks.SAND) && !s.is(Blocks.SANDSTONE) && !s.is(Blocks.SEAGRASS) && !s.is(Blocks.TALL_SEAGRASS)
                && !s.is(Blocks.KELP) && !s.is(Blocks.KELP_PLANT) && !s.is(Blocks.SEA_PICKLE) && !s.is(net.minecraft.tags.BlockTags.CORALS)
                && !s.is(net.minecraft.tags.BlockTags.CORAL_BLOCKS) && !s.is(net.minecraft.tags.BlockTags.WALL_CORALS)
                && !s.is(Blocks.STONE) && !s.is(Blocks.COBBLESTONE) && !s.is(Blocks.MOSSY_COBBLESTONE) && !s.is(Blocks.ANDESITE)) return;
            if (p.getY() >= Friendsville.SEA) return;
        }
        t.get().placeInWorld(level, at, at, settings, random, Block.UPDATE_CLIENTS);
        // loot in its chests
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (level.getBlockEntity(p) instanceof RandomizableContainerBlockEntity chest) {
                chest.setLootTable(ruin ? BuiltInLootTables.UNDERWATER_RUIN_SMALL : switch (Math.floorMod(p.getX() + p.getZ(), 3)) {
                    case 0 -> BuiltInLootTables.SHIPWRECK_TREASURE;
                    case 1 -> BuiltInLootTables.SHIPWRECK_SUPPLY;
                    default -> BuiltInLootTables.SHIPWRECK_MAP;
                }, random.nextLong());
            }
        }
    }

    // ══════════════ the sea's creatures ══════════════

    record Life(EntityType<? extends Mob> type, int cap, int groupMin, int groupMax, int minDepth, boolean beach) {
    }

    static List<Life> life() {
        return List.of(
            new Life(EntityTypes.TROPICAL_FISH, 18, 4, 7, 2, false),
            new Life(EntityTypes.COD, 8, 3, 5, 3, false),
            new Life(EntityTypes.PUFFERFISH, 3, 1, 2, 2, false),
            new Life(EntityTypes.SQUID, 4, 1, 2, 5, false),
            new Life(EntityTypes.GLOW_SQUID, 2, 1, 1, 7, false),
            new Life(EntityTypes.DOLPHIN, 5, 2, 3, 5, false),
            new Life(EntityTypes.TURTLE, 3, 1, 2, 3, false),
            new Life(EntityTypes.TURTLE, 4, 1, 2, 0, true));
    }

    // round one player: anything short of its numbers comes swimming in from 16-40 blocks off (beach turtles crawl up
    // on the sand round the shore)
    static void life(ServerLevel level, ServerPlayer player) {
        RandomSource random = level.getRandom();
        AABB near = player.getBoundingBox().inflate(48, 24, 48);
        int turtlesHere = level.getEntities(EntityTypes.TURTLE, near, e -> true).size();
        for (Life life : life()) {
            int have = life.type == EntityTypes.TURTLE ? turtlesHere : level.getEntities(life.type, near, e -> true).size();
            int cap = life.type == EntityTypes.TURTLE ? 6 : life.cap;
            if (have >= cap || random.nextInt(3) != 0) continue;
            for (int tries = 0; tries < 6; tries++) {
                double a = random.nextDouble() * Math.PI * 2, d = 16 + random.nextDouble() * 24;
                int x = (int) Math.floor(player.getX() + Math.cos(a) * d), z = (int) Math.floor(player.getZ() + Math.sin(a) * d);
                BlockPos at = life.beach ? beach(level, x, z) : water(level, x, z, life.minDepth, random);
                if (at == null) continue;
                int n = life.groupMin + random.nextInt(life.groupMax - life.groupMin + 1);
                for (int i = 0; i < n; i++) {
                    Mob mob = life.type.create(level, EntitySpawnReason.NATURAL);
                    if (mob == null) break;
                    mob.snapTo(at.getX() + 0.5 + random.nextDouble() - 0.5, at.getY() + 0.1, at.getZ() + 0.5 + random.nextDouble() - 0.5, random.nextFloat() * 360F, 0F);
                    mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.NATURAL, null);
                    level.addFreshEntity(mob);
                }
                if (life.type == EntityTypes.TURTLE) turtlesHere += n;
                break;
            }
        }
    }

    // a spot in open water (off the island), between the floor and the surface, at least `depth` deep
    static BlockPos water(ServerLevel level, int x, int z, int depth, RandomSource random) {
        if (reach(x, z) < 1.02 || !level.isLoaded(new BlockPos(x, Friendsville.SEA, z))) return null;
        BlockPos f = floor(level, x, z);
        if (f == null) return null;
        int deep = Friendsville.SEA - f.getY();
        if (deep < Math.max(2, depth)) return null;
        BlockPos at = f.above(1 + random.nextInt(deep - 1));
        return level.getBlockState(at).is(Blocks.WATER) ? at : null;
    }

    // a spot on the beach near the water's edge: open sand with air over it
    static BlockPos beach(ServerLevel level, int x, int z) {
        double r = reach(x, z);
        if (r < 0.88 || r > 1.12 || !level.isLoaded(new BlockPos(x, Friendsville.SEA, z))) return null;
        int y = IslandTown.groundY(level, x, z);
        BlockPos g = new BlockPos(x, y, z);
        if (!level.getBlockState(g).is(Blocks.SAND) || !level.getBlockState(g.above()).isAir() || !level.getBlockState(g.above(2)).isAir()) return null;
        return g.above();
    }

    // ══════════════ /admin friendsville sea ══════════════

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("admin").requires(Commands.hasPermission(OPS))
            .then(Commands.literal("friendsville").then(Commands.literal("sea")
                .executes(c -> {
                    IslandData data = IslandData.get(c.getSource().getServer());
                    int total = CHUNKS + WRECKS.size();
                    c.getSource().sendSuccess(() -> Component.literal("The sea's dressing: " + Math.min(data.seaDone, total) + " / " + total
                        + " (chunks of reef, kelp and seagrass, then the wrecks and ruins; it goes on while someone's on the island).")
                        .withStyle(ChatFormatting.AQUA), false);
                    return 1;
                })
                .then(Commands.literal("again").executes(c -> {
                    IslandData data = IslandData.get(c.getSource().getServer());
                    data.seaDone = 0;
                    data.setDirty();
                    c.getSource().sendSuccess(() -> Component.literal("The sea will be dressed again from the start (only bare sand gets anything: what's there stays)."), true);
                    return 1;
                })))));
    }
}
