package com.alexh.capitalism.friendsville;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

// The FIRST version of Friendsville's buildings (kept only so /admin friendsville clear oldtown can find and take down
// towns built with them: IslandClear). Not built any more: the town is IslandBuildings. Each drawn facing north (door at z = 0,
// the building running south). The town's layout round the fountain is IslandTown.
public final class OldIslandBuildings {

    private OldIslandBuildings() {
    }

    // how each building looked in the first version
    public static IslandPlan plan(IslandBuildings.Kind kind) {
        return switch (kind) {
            case FOUNTAIN -> fountain();
            case CARD_SHOP -> cardShop();
            case TIKI_BAR -> tikiBar();
            case CASINO -> casino();
            case MART -> mart();
            case HOUSE_CORAL -> house(Blocks.DYED_TERRACOTTA.pink(), Blocks.STRIPPED_BIRCH_LOG, Blocks.BIRCH_PLANKS, Blocks.BIRCH_STAIRS,
                Blocks.BIRCH_SLAB, Blocks.BIRCH_DOOR, Blocks.BIRCH_WALL_SIGN, Blocks.BED.pink(), Blocks.POTTED_POPPY, "Coral's House");
            case HOUSE_SANDY -> house(Blocks.DYED_TERRACOTTA.lightBlue(), Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_STAIRS,
                Blocks.SPRUCE_SLAB, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_WALL_SIGN, Blocks.BED.lightBlue(), Blocks.POTTED_CORNFLOWER, "Sandy's House");
            case HOUSE_MARLIN -> house(Blocks.DYED_TERRACOTTA.yellow(), Blocks.STRIPPED_JUNGLE_LOG, Blocks.JUNGLE_PLANKS, Blocks.JUNGLE_STAIRS,
                Blocks.JUNGLE_SLAB, Blocks.JUNGLE_DOOR, Blocks.JUNGLE_WALL_SIGN, Blocks.BED.orange(), Blocks.POTTED_DANDELION, "Old Marlin's House");
            case FISH_HUT -> fishHut();
        };
    }

    // The first town's layout round its fountain (IslandTown then): each building's door spot (steps ahead, steps to
    // the left) and which way it faced (0 back toward the fountain from ahead, 1 right, 2 left, 3 ahead)
    record Spot(IslandBuildings.Kind kind, int ahead, int left, int faces) {
    }

    static final java.util.List<Spot> TOWN = java.util.List.of(
        new Spot(IslandBuildings.Kind.CARD_SHOP, 16, 12, 0),
        new Spot(IslandBuildings.Kind.TIKI_BAR, 16, -12, 0),
        new Spot(IslandBuildings.Kind.CASINO, 0, 18, 1),
        new Spot(IslandBuildings.Kind.MART, 0, -18, 2),
        new Spot(IslandBuildings.Kind.HOUSE_CORAL, -16, 13, 3),
        new Spot(IslandBuildings.Kind.HOUSE_SANDY, -16, 0, 3),
        new Spot(IslandBuildings.Kind.HOUSE_MARLIN, -16, -13, 3));

    // the old den's size
    static final int DEN_R = 20, DEN_H = 13, DEN_Y = 12;

    // ── helpers ──

    static BlockState stairs(Block b, Direction facing) {
        return b.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
    }

    static BlockState upsideDown(Block b, Direction facing) {
        return stairs(b, facing).setValue(BlockStateProperties.HALF, Half.TOP);
    }

    static BlockState slab(Block b, boolean top) {
        return b.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, top ? SlabType.TOP : SlabType.BOTTOM);
    }

    static BlockState facing(Block b, Direction d) {
        BlockState s = b.defaultBlockState();
        if (s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return s.setValue(BlockStateProperties.HORIZONTAL_FACING, d);
        if (s.hasProperty(BlockStateProperties.FACING)) return s.setValue(BlockStateProperties.FACING, d);
        return s;
    }

    static BlockState upright(Block log) {
        return log.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y);
    }

    static BlockState hanging() {
        return Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true);
    }

    static void door(IslandPlan p, int x, int z, Block door) {
        BlockState lower = door.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)
            .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER);
        p.set(x, 1, z, lower);
        p.set(x, 2, z, lower.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
    }

    static void bed(IslandPlan p, int x, int z, Block bed) {
        // its head to the south (z + 1)
        BlockState foot = bed.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH).setValue(BlockStateProperties.BED_PART, BedPart.FOOT);
        p.set(x, 1, z, foot);
        p.set(x, 1, z + 1, foot.setValue(BlockStateProperties.BED_PART, BedPart.HEAD));
    }

    // Four walls round x -hx..hx, z 0..d-1, from y 1 to h: corners of `corner`, windows (glass panes) at y 2 (and 3
    // when tall) every other block, a floor at y 0, the inside cleared up to `top`.
    static void shell(IslandPlan p, int hx, int d, int h, int top, BlockState wall, BlockState corner, BlockState floor) {
        p.clear(-hx - 1, 1, -2, hx + 1, top, d);
        p.softBox(-hx, 0, -2, hx, 0, d - 1, floor);
        for (int y = 1; y <= h; y++) {
            for (int x = -hx; x <= hx; x++) {
                p.set(x, y, 0, Math.abs(x) == hx ? corner : wall);
                p.set(x, y, d - 1, Math.abs(x) == hx ? corner : wall);
            }
            for (int z = 1; z < d - 1; z++) {
                p.set(-hx, y, z, wall);
                p.set(hx, y, z, wall);
            }
        }
        BlockState pane = Blocks.GLASS_PANE.defaultBlockState();
        for (int y = 2; y <= Math.min(3, h - 1); y++) {
            for (int z = 2; z < d - 2; z += 2) {
                p.set(-hx, y, z, pane);
                p.set(hx, y, z, pane);
            }
            for (int x = -hx + 2; x <= hx - 2; x += 2) if (x != 0) p.set(x, y, d - 1, pane);
        }
    }

    // a gable roof of `stairs` over walls hx wide and d deep (its ridge running back from the door), eaves a block
    // out all round, the gable ends filled with `fill`
    static void gable(IslandPlan p, int hx, int d, int h, Block stairs, Block slab, BlockState fill) {
        for (int k = 0; k <= hx; k++) {
            int y = h + 1 + k;
            int xl = -hx - 1 + k, xr = hx + 1 - k;
            for (int z = -1; z <= d; z++) {
                p.set(xl, y, z, stairs(stairs, Direction.EAST));
                p.set(xr, y, z, stairs(stairs, Direction.WEST));
            }
            for (int x = xl + 1; x <= xr - 1; x++) {
                p.set(x, y, 0, fill);
                p.set(x, y, d - 1, fill);
            }
        }
        for (int z = -1; z <= d; z++) p.set(0, h + 2 + hx, z, slab(slab, false));
    }

    // a flat roof with a low wall round it
    static void flat(IslandPlan p, int hx, int d, int h, BlockState roof, BlockState trim) {
        p.box(-hx, h + 1, 0, hx, h + 1, d - 1, roof);
        for (int x = -hx; x <= hx; x++) {
            p.set(x, h + 2, 0, trim);
            p.set(x, h + 2, d - 1, trim);
        }
        for (int z = 0; z < d; z++) {
            p.set(-hx, h + 2, z, trim);
            p.set(hx, h + 2, z, trim);
        }
    }

    // a striped awning over the front (wool slabs, two colours), a block out
    static void awning(IslandPlan p, int hx, int y, BlockState a, BlockState b) {
        for (int x = -hx; x <= hx; x++) p.set(x, y, -1, (x & 1) == 0 ? a : b);
    }

    // ── the fountain ──
    // Its origin is its middle. A round plaza of smooth sandstone (cut sandstone ring), a basin of prismarine bricks
    // with water in it on a dark prismarine floor lit by sea lanterns, a quartz pillar with a bowl on top spilling
    // water down, and four lamp posts. The middle 3x3 of the basin floor is the drain (IslandFountain opens it).
    public static IslandPlan fountain() {
        IslandPlan p = new IslandPlan();
        p.clear(-6, 1, -6, 6, 7, 6);
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
            double r = Math.sqrt(x * x + z * z);
            if (r > 6.5) continue;
            if (r <= 3.6) {
                p.set(x, 0, z, Blocks.DARK_PRISMARINE);
                p.set(x, 1, z, Blocks.WATER);
            } else if (r <= 4.7) {
                p.set(x, 0, z, Blocks.PRISMARINE_BRICKS);
                p.set(x, 1, z, Blocks.PRISMARINE_BRICKS);
                p.set(x, 2, z, slab(Blocks.PRISMARINE_BRICK_SLAB, false));
            } else {
                p.soft(x, 0, z, (r > 5.6 ? Blocks.CUT_SANDSTONE : Blocks.SMOOTH_SANDSTONE).defaultBlockState());
            }
        }
        for (int[] c : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) p.set(c[0], 0, c[1], Blocks.SEA_LANTERN);
        // the pillar and its bowl
        for (int y = 1; y <= 3; y++) p.set(0, y, 0, upright(Blocks.QUARTZ_PILLAR));
        p.set(0, 4, 0, Blocks.PRISMARINE_BRICKS);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (x != 0 || z != 0) p.set(x, 4, z, slab(Blocks.PRISMARINE_BRICK_SLAB, false));
        p.set(0, 5, 0, Blocks.WATER);
        // lamp posts
        for (int[] c : new int[][]{{4, 4}, {-4, 4}, {4, -4}, {-4, -4}}) {
            p.set(c[0], 1, c[1], Blocks.SMOOTH_SANDSTONE);
            p.set(c[0], 2, c[1], Blocks.BIRCH_FENCE);
            p.set(c[0], 3, c[1], Blocks.BIRCH_FENCE);
            p.set(c[0], 4, c[1], Blocks.LANTERN);
        }
        p.mark("drain", 0, 0, 0);
        return p;
    }

    // ── the Card Shop ──
    // White with blue corners, a blue-and-white awning, big front windows, a flat roof; inside, card binders
    // (chiseled bookshelves) down both walls, a counter across the back with the shopkeeper behind it.
    public static IslandPlan cardShop() {
        IslandPlan p = new IslandPlan();
        int hx = 5, d = 9, h = 5;
        shell(p, hx, d, h, h + 2, Blocks.CONCRETE.white().defaultBlockState(), Blocks.CONCRETE.blue().defaultBlockState(), Blocks.BIRCH_PLANKS.defaultBlockState());
        flat(p, hx, d, h, Blocks.SMOOTH_QUARTZ.defaultBlockState(), Blocks.CONCRETE.lightBlue().defaultBlockState());
        for (int y = 2; y <= 3; y++) for (int x : new int[]{-4, -3, -2, 2, 3, 4}) p.set(x, y, 0, Blocks.GLASS_PANE);
        door(p, 0, 0, Blocks.BIRCH_DOOR);
        awning(p, hx, 4, slab(Blocks.WOOL_SLAB.white(), false), slab(Blocks.WOOL_SLAB.lightBlue(), false));
        p.sign(0, 5, -1, facing(Blocks.BIRCH_WALL_SIGN, Direction.NORTH), "~ CARD SHOP ~", "Pull a pack!", "Rare cards", "bought back");
        // inside
        for (int z = 2; z <= 5; z++) for (int y = 1; y <= 2; y++) {
            p.set(-4, y, z, facing(Blocks.CHISELED_BOOKSHELF, Direction.EAST));
            p.set(4, y, z, facing(Blocks.CHISELED_BOOKSHELF, Direction.WEST));
        }
        for (int x = -3; x <= 2; x++) p.set(x, 1, 6, Blocks.BIRCH_PLANKS);
        for (int x = -3; x <= 2; x++) p.set(x, 2, 6, slab(Blocks.SMOOTH_QUARTZ_SLAB, false));
        p.softBox(-4, 1, 2, 4, 1, 5, Blocks.CARPET.lightBlue().defaultBlockState());
        p.set(-3, 1, 7, facing(Blocks.BARREL, Direction.UP));
        p.set(3, 1, 7, facing(Blocks.BARREL, Direction.UP));
        p.set(-2, 5, 3, hanging());
        p.set(2, 5, 3, hanging());
        p.set(0, 5, 7, hanging());
        p.mark("npc", 0, 1, 7);
        p.mark("counter", 0, 2, 6);
        return p;
    }

    // ── the bar: The Coconut Shack ──
    // Open on three sides under a thatched (hay) hip roof on bamboo posts, a bamboo floor, a bar counter with stools,
    // shelves and barrels behind, tiki torches out front, a hanging sign.
    public static IslandPlan tikiBar() {
        IslandPlan p = new IslandPlan();
        p.clear(-6, 1, -2, 6, 9, 9);
        p.softBox(-5, 0, -1, 5, 0, 8, Blocks.BAMBOO_MOSAIC.defaultBlockState());
        for (int[] c : new int[][]{{-5, 0}, {5, 0}, {-5, 4}, {5, 4}, {-5, 8}, {5, 8}}) for (int y = 1; y <= 4; y++) p.set(c[0], y, c[1], upright(Blocks.BAMBOO_BLOCK));
        for (int x = -4; x <= 4; x++) for (int y = 1; y <= 4; y++) p.set(x, y, 8, Blocks.BAMBOO_PLANKS);
        // the thatch
        p.box(-6, 5, -1, 6, 5, 9, Blocks.HAY_BLOCK);
        p.box(-5, 6, 0, 5, 6, 8, Blocks.HAY_BLOCK);
        p.box(-3, 7, 2, 3, 7, 6, Blocks.HAY_BLOCK);
        p.box(-1, 8, 3, 1, 8, 5, Blocks.HAY_BLOCK);
        // the bar
        for (int x = -3; x <= 3; x++) p.set(x, 1, 5, Blocks.BAMBOO_PLANKS);
        p.set(-3, 1, 6, Blocks.BAMBOO_PLANKS);
        p.set(3, 1, 6, Blocks.BAMBOO_PLANKS);
        p.set(-2, 2, 5, Blocks.BREWING_STAND);
        p.set(2, 2, 5, Blocks.DECORATED_POT);
        for (int x = -2; x <= 2; x += 2) p.set(x, 1, 3, slab(Blocks.BAMBOO_SLAB, false));
        for (int x = -3; x <= 3; x++) p.set(x, 2, 7, facing(Blocks.BAMBOO_SHELF, Direction.NORTH));
        p.set(-4, 1, 7, facing(Blocks.BARREL, Direction.UP));
        p.set(4, 1, 7, facing(Blocks.BARREL, Direction.UP));
        p.set(-4, 2, 7, facing(Blocks.BARREL, Direction.UP));
        for (int[] c : new int[][]{{-3, 2}, {3, 2}, {-3, 6}, {3, 6}}) p.set(c[0], 4, c[1], hanging());
        // tiki torches
        for (int x : new int[]{-6, 6}) {
            p.set(x, 1, -2, Blocks.BAMBOO_FENCE);
            p.set(x, 2, -2, Blocks.BAMBOO_FENCE);
            p.set(x, 3, -2, Blocks.TORCH);
        }
        p.sign(0, 4, -1, Blocks.BAMBOO_HANGING_SIGN.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, 8),
            "THE COCONUT", "SHACK", "Bar & Spirits", "Bartenders only");
        p.mark("npc", 0, 1, 6);
        return p;
    }

    // ── the Lucky Shell Casino ──
    // Red with yellow trim, a flat quartz roof, red carpet, eight slot machines down the sides, lanterns.
    public static IslandPlan casino() {
        IslandPlan p = new IslandPlan();
        int hx = 6, d = 11, h = 5;
        shell(p, hx, d, h, h + 2, Blocks.CONCRETE.red().defaultBlockState(), Blocks.CONCRETE.yellow().defaultBlockState(), Blocks.DARK_OAK_PLANKS.defaultBlockState());
        flat(p, hx, d, h, Blocks.SMOOTH_QUARTZ.defaultBlockState(), Blocks.CONCRETE.yellow().defaultBlockState());
        for (int x = -hx; x <= hx; x++) p.set(x, h, 0, Blocks.CONCRETE.yellow().defaultBlockState());
        for (int y = 2; y <= 3; y++) for (int x : new int[]{-4, -3, -2, 2, 3, 4}) p.set(x, y, 0, Blocks.STAINED_GLASS_PANE.yellow());
        door(p, 0, 0, Blocks.DARK_OAK_DOOR);
        p.sign(0, 4, -1, facing(Blocks.DARK_OAK_WALL_SIGN, Direction.NORTH), "LUCKY SHELL", "~ CASINO ~", "Slots &", "a Jackpot!");
        p.softBox(-5, 1, 1, 5, 1, 9, Blocks.CARPET.red().defaultBlockState());
        for (int z = 2; z <= 8; z += 2) {
            p.set(-5, 1, z, facing(com.alexh.capitalism.core.ModBlocks.SLOT_MACHINE.get(), Direction.EAST));
            p.set(5, 1, z, facing(com.alexh.capitalism.core.ModBlocks.SLOT_MACHINE.get(), Direction.WEST));
        }
        // the jackpot board on the back wall, and the change counter
        p.sign(0, 3, 9, facing(Blocks.DARK_OAK_WALL_SIGN, Direction.NORTH), "~ JACKPOT ~", "grows with", "every spin");
        p.mark("jackpot", 0, 3, 9);
        for (int[] c : new int[][]{{0, 3}, {0, 7}, {-3, 5}, {3, 5}}) p.set(c[0], 5, c[1], hanging());
        return p;
    }

    // ── the Friendly Mart (the Friendship Token shop) ──
    // White with a lime band and green corners, a green-and-white awning, aisles of shelves and barrels, a checkout
    // at the back with the clerk behind it.
    public static IslandPlan mart() {
        IslandPlan p = new IslandPlan();
        int hx = 6, d = 11, h = 5;
        shell(p, hx, d, h, h + 2, Blocks.CONCRETE.white().defaultBlockState(), Blocks.CONCRETE.green().defaultBlockState(), Blocks.SMOOTH_QUARTZ.defaultBlockState());
        flat(p, hx, d, h, Blocks.SMOOTH_QUARTZ.defaultBlockState(), Blocks.CONCRETE.lime().defaultBlockState());
        for (int x = -hx + 1; x <= hx - 1; x++) p.set(x, h, 0, Blocks.CONCRETE.lime().defaultBlockState());
        for (int y = 2; y <= 3; y++) for (int x : new int[]{-5, -4, -3, -2, 2, 3, 4, 5}) p.set(x, y, 0, Blocks.GLASS_PANE);
        door(p, 0, 0, Blocks.BIRCH_DOOR);
        awning(p, hx, 4, slab(Blocks.WOOL_SLAB.white(), false), slab(Blocks.WOOL_SLAB.lime(), false));
        p.sign(0, 5, -1, facing(Blocks.BIRCH_WALL_SIGN, Direction.NORTH), "FRIENDLY MART", "Fun things for", "Friendship", "Tokens only!");
        // aisles: barrels with shelves on top
        for (int z = 2; z <= 6; z++) for (int x : new int[]{-3, 3}) {
            p.set(x, 1, z, facing(Blocks.BARREL, Direction.UP));
            p.set(x, 2, z, facing(x < 0 ? Blocks.OAK_SHELF : Blocks.OAK_SHELF, x < 0 ? Direction.WEST : Direction.EAST));
        }
        for (int z = 2; z <= 8; z++) {
            p.set(-5, 2, z, facing(Blocks.OAK_SHELF, Direction.EAST));
            p.set(5, 2, z, facing(Blocks.OAK_SHELF, Direction.WEST));
        }
        // the checkout
        for (int x = -2; x <= 2; x++) p.set(x, 1, 8, Blocks.QUARTZ_BLOCK);
        p.set(-2, 2, 8, Blocks.LANTERN);
        for (int[] c : new int[][]{{0, 3}, {0, 6}, {-3, 8}, {3, 8}}) p.set(c[0], 5, c[1], hanging());
        p.mark("npc", 0, 1, 9);
        return p;
    }

    // ── a cottage (the three NPC houses) ──
    // 7x7 with coloured terracotta walls, log corners, a gable roof, a porch with flower pots, a bed, a table with a
    // lantern, a chest; the neighbour waits on the porch, their name on a sign by the door.
    public static IslandPlan house(Block wall, Block corner, Block planks, Block stairs, Block slab, Block door, Block wallSign, Block bed,
                                   Block pot, String name) {
        IslandPlan p = new IslandPlan();
        int hx = 3, d = 7, h = 4;
        shell(p, hx, d, h, h + hx + 3, wall.defaultBlockState(), upright(corner), planks.defaultBlockState());
        gable(p, hx, d, h, stairs, slab, planks.defaultBlockState());
        door(p, 0, 0, door);
        bed(p, -2, 4, bed);
        p.set(2, 1, 4, Blocks.OAK_FENCE);
        p.set(2, 2, 4, Blocks.LANTERN);
        p.set(2, 1, 5, stairs(stairs, Direction.NORTH));
        p.set(-2, 1, 1, facing(Blocks.CHEST, Direction.EAST));
        p.softBox(-2, 1, 1, 2, 1, 5, Blocks.CARPET.white().defaultBlockState());
        p.set(-2, 1, -1, pot);
        p.set(2, 1, -1, pot);
        p.sign(1, 3, -1, facing(wallSign, Direction.NORTH), name);
        p.mark("npc", -1, 1, -2);
        return p;
    }

    // ── Salty's Bait & Tackle (the fisherman's hut) ──
    // Its origin is the shore end of its pier, at deck height: a 5-wide pier out to a spruce hut on stilts, a gable
    // roof, barrels of fish, a counter with the fisherman behind it, a back deck to fish from.
    public static IslandPlan fishHut() {
        IslandPlan p = new IslandPlan();
        BlockState plank = Blocks.SPRUCE_PLANKS.defaultBlockState();
        p.clear(-4, 1, 0, 4, 10, 17);
        // the pier
        p.box(-2, 0, 0, 2, 0, 6, plank);
        for (int z = 0; z <= 6; z++) {
            p.set(-2, 1, z, Blocks.SPRUCE_FENCE);
            p.set(2, 1, z, Blocks.SPRUCE_FENCE);
        }
        for (int z = 0; z <= 6; z += 3) {
            p.pillar(-2, -1, z, upright(Blocks.SPRUCE_LOG));
            p.pillar(2, -1, z, upright(Blocks.SPRUCE_LOG));
        }
        p.set(-2, 2, 0, Blocks.LANTERN);
        p.set(2, 2, 0, Blocks.LANTERN);
        // the hut
        int hx = 3, z0 = 7, d = 7, h = 4;
        p.box(-hx, 0, z0, hx, 0, z0 + d - 1, plank);
        for (int y = 1; y <= h; y++) {
            for (int x = -hx; x <= hx; x++) {
                BlockState w = Math.abs(x) == hx ? upright(Blocks.STRIPPED_SPRUCE_LOG) : plank;
                p.set(x, y, z0, w);
                p.set(x, y, z0 + d - 1, w);
            }
            for (int z = z0 + 1; z < z0 + d - 1; z++) {
                p.set(-hx, y, z, plank);
                p.set(hx, y, z, plank);
            }
        }
        for (int z = z0 + 2; z <= z0 + 4; z += 2) {
            p.set(-hx, 2, z, Blocks.GLASS_PANE);
            p.set(hx, 2, z, Blocks.GLASS_PANE);
        }
        door(p, 0, z0, Blocks.SPRUCE_DOOR);
        door(p, 0, z0 + d - 1, Blocks.SPRUCE_DOOR);
        // its roof (drawn as a gable on a building whose door is at z0)
        for (int k = 0; k <= hx; k++) {
            int y = h + 1 + k;
            for (int z = z0 - 1; z <= z0 + d; z++) {
                p.set(-hx - 1 + k, y, z, stairs(Blocks.DARK_OAK_STAIRS, Direction.EAST));
                p.set(hx + 1 - k, y, z, stairs(Blocks.DARK_OAK_STAIRS, Direction.WEST));
            }
            for (int x = -hx + k; x <= hx - k; x++) {
                p.set(x, y, z0, plank);
                p.set(x, y, z0 + d - 1, plank);
            }
        }
        for (int z = z0 - 1; z <= z0 + d; z++) p.set(0, h + 2 + hx, z, slab(Blocks.DARK_OAK_SLAB, false));
        for (int[] c : new int[][]{{-hx, z0}, {hx, z0}, {-hx, z0 + d - 1}, {hx, z0 + d - 1}, {0, z0 + 3}}) p.pillar(c[0], -1, c[1], upright(Blocks.SPRUCE_LOG));
        // inside: the counter, barrels of fish, a hanging lantern
        for (int x = -2; x <= 1; x++) p.set(x, 1, z0 + 3, Blocks.SPRUCE_PLANKS);
        p.set(-2, 1, z0 + 5, facing(Blocks.BARREL, Direction.UP));
        p.set(2, 1, z0 + 5, facing(Blocks.BARREL, Direction.UP));
        p.set(2, 1, z0 + 1, facing(Blocks.BARREL, Direction.UP));
        p.set(-2, 1, z0 + 1, Blocks.WATER_CAULDRON);
        p.set(0, 4, z0 + 2, hanging());
        p.sign(2, 3, z0 - 1, facing(Blocks.SPRUCE_WALL_SIGN, Direction.NORTH), "SALTY'S", "BAIT & TACKLE", "Island fish", "bought here!");
        // the back deck
        p.box(-hx, 0, z0 + d, hx, 0, z0 + d + 3, plank);
        for (int x = -hx; x <= hx; x++) p.set(x, 1, z0 + d + 3, Blocks.SPRUCE_FENCE);
        for (int z = z0 + d; z <= z0 + d + 3; z++) {
            p.set(-hx, 1, z, Blocks.SPRUCE_FENCE);
            p.set(hx, 1, z, Blocks.SPRUCE_FENCE);
        }
        p.pillar(-hx, -1, z0 + d + 3, upright(Blocks.SPRUCE_LOG));
        p.pillar(hx, -1, z0 + d + 3, upright(Blocks.SPRUCE_LOG));
        p.mark("npc", 0, 1, z0 + 4);
        return p;
    }
}
