package com.alexh.capitalism.friendsville;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

// Friendsville's buildings (Friendsville.md > The town), each an IslandPlan drawn facing north: its door in the front
// wall at x = 0, z = 0, looking out to -z, the building running back to +z; y = 0 is the floor (the ground there).
// The town's layout round the fountain, its avenues and gardens are IslandTown. (The first, plainer versions are
// OldIslandBuildings, kept only to take old towns down.)
public final class IslandBuildings {

    private IslandBuildings() {
    }

    public enum Kind {
        FOUNTAIN("fountain", "the Fountain"),
        CARD_SHOP("cardshop", "Shellby's Card Shop"),
        TIKI_BAR("bar", "The Coconut Shack (the bar)"),
        CASINO("casino", "the Lucky Shell Casino"),
        MART("mart", "the Friendly Mart"),
        HOUSE_CORAL("house_coral", "Coral's house"),
        HOUSE_SANDY("house_sandy", "Sandy's house"),
        HOUSE_MARLIN("house_marlin", "Old Marlin's house"),
        FISH_HUT("fishhut", "Salty's Bait & Tackle (the fisherman's hut)");

        public final String id;
        public final String title;

        Kind(String id, String title) {
            this.id = id;
            this.title = title;
        }

        public static Kind byId(String id) {
            for (Kind k : values()) if (k.id.equals(id)) return k;
            return null;
        }

        public IslandPlan plan() {
            return switch (this) {
                case FOUNTAIN -> fountain();
                case CARD_SHOP -> cardShop();
                case TIKI_BAR -> tikiBar();
                case CASINO -> casino();
                case MART -> mart();
                case HOUSE_CORAL -> house(new Cottage("Coral's Cottage", Blocks.DYED_TERRACOTTA.pink(), Blocks.STRIPPED_BIRCH_LOG, Blocks.BIRCH_PLANKS,
                    Blocks.BIRCH_SLAB, Blocks.BIRCH_FENCE, Blocks.BIRCH_DOOR, Blocks.BIRCH_WALL_SIGN, Blocks.BIRCH_TRAPDOOR,
                    Blocks.MANGROVE_STAIRS, Blocks.MANGROVE_PLANKS, Blocks.BED.pink(), Blocks.CARPET.pink(), false,
                    new Block[]{Blocks.POTTED_POPPY, Blocks.POTTED_PINK_TULIP, Blocks.POTTED_ALLIUM},
                    new Block[]{Blocks.PINK_TULIP, Blocks.ALLIUM, Blocks.POPPY, Blocks.PEONY}));
                case HOUSE_SANDY -> house(new Cottage("Sandy's Cottage", Blocks.DYED_TERRACOTTA.white(), Blocks.STRIPPED_OAK_LOG, Blocks.OAK_PLANKS,
                    Blocks.OAK_SLAB, Blocks.OAK_FENCE, Blocks.OAK_DOOR, Blocks.OAK_WALL_SIGN, Blocks.WARPED_TRAPDOOR,
                    Blocks.DARK_PRISMARINE_STAIRS, Blocks.DARK_PRISMARINE, Blocks.BED.lightBlue(), Blocks.CARPET.lightBlue(), false,
                    new Block[]{Blocks.POTTED_CORNFLOWER, Blocks.POTTED_BLUE_ORCHID, Blocks.POTTED_AZURE_BLUET},
                    new Block[]{Blocks.CORNFLOWER, Blocks.BLUE_ORCHID, Blocks.AZURE_BLUET, Blocks.OXEYE_DAISY}));
                case HOUSE_MARLIN -> house(new Cottage("Old Marlin's Place", Blocks.DYED_TERRACOTTA.yellow(), Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_PLANKS,
                    Blocks.SPRUCE_SLAB, Blocks.SPRUCE_FENCE, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_WALL_SIGN, Blocks.SPRUCE_TRAPDOOR,
                    Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_PLANKS, Blocks.BED.orange(), Blocks.CARPET.orange(), true,
                    new Block[]{Blocks.POTTED_DANDELION, Blocks.POTTED_ORANGE_TULIP, Blocks.POTTED_FERN},
                    new Block[]{Blocks.DANDELION, Blocks.ORANGE_TULIP, Blocks.SUNFLOWER, Blocks.TORCHFLOWER}));
                case FISH_HUT -> fishHut();
            };
        }
    }

    // ── block helpers ──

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

    static BlockState along(Block log, Direction.Axis axis) {
        return log.defaultBlockState().setValue(BlockStateProperties.AXIS, axis);
    }

    static BlockState hanging() {
        return Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true);
    }

    static BlockState leaves(Block b) {
        return b.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    // an open trapdoor standing flat against the wall behind it (the wall is the way `out` points back to)
    static BlockState shutter(Block trapdoor, Direction out) {
        return trapdoor.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, out).setValue(BlockStateProperties.OPEN, true);
    }

    static void door(IslandPlan p, int x, int y, int z, Block door, Direction facing, boolean rightHinge) {
        BlockState lower = door.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing)
            .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER)
            .setValue(BlockStateProperties.DOOR_HINGE, rightHinge ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT);
        p.set(x, y, z, lower);
        p.set(x, y + 1, z, lower.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
    }

    static void door(IslandPlan p, int x, int z, Block door) {
        door(p, x, 1, z, door, Direction.SOUTH, false);
    }

    // a bed, its foot at (x, z), its head `toward`
    static void bed(IslandPlan p, int x, int z, Block bed, Direction toward) {
        BlockState foot = bed.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, toward).setValue(BlockStateProperties.BED_PART, BedPart.FOOT);
        p.set(x, 1, z, foot);
        p.set(x + toward.getStepX(), 1, z + toward.getStepZ(), foot.setValue(BlockStateProperties.BED_PART, BedPart.HEAD));
    }

    // ── drawing helpers ──

    // Four walls round x0..x1, z0..z1 from y0 to y1: `fill`, with `post` (a log, upright) at the corners and every
    // `every` blocks along each wall
    static void walls(IslandPlan p, int x0, int x1, int z0, int z1, int y0, int y1, BlockState fill, BlockState post, int every) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                boolean isPost = x == x0 || x == x1 || every > 0 && (x - x0) % every == 0;
                p.set(x, y, z0, isPost ? post : fill);
                p.set(x, y, z1, isPost ? post : fill);
            }
            for (int z = z0 + 1; z < z1; z++) {
                boolean isPost = every > 0 && (z - z0) % every == 0;
                p.set(x0, y, z, isPost ? post : fill);
                p.set(x1, y, z, isPost ? post : fill);
            }
        }
    }

    // a ring of `log` lying along each wall at height y (a beam round the top of a timber frame)
    static void beam(IslandPlan p, int x0, int x1, int z0, int z1, int y, Block log) {
        for (int x = x0; x <= x1; x++) {
            p.set(x, y, z0, along(log, Direction.Axis.X));
            p.set(x, y, z1, along(log, Direction.Axis.X));
        }
        for (int z = z0 + 1; z < z1; z++) {
            p.set(x0, y, z, along(log, Direction.Axis.Z));
            p.set(x1, y, z, along(log, Direction.Axis.Z));
        }
        p.set(x0, y, z0, upright(log));
        p.set(x1, y, z0, upright(log));
        p.set(x0, y, z1, upright(log));
        p.set(x1, y, z1, upright(log));
    }

    // A window in a wall: `h` panes up from (x, y, z); `out` is the way the wall faces. With shutters (open trapdoors
    // flat on the wall either side) and a sill with a potted flower when `shutter` / `pot` aren't null.
    static void window(IslandPlan p, int x, int y, int z, int h, Direction out, BlockState pane, Block shutter, Block sill, Block pot) {
        for (int k = 0; k < h; k++) p.set(x, y + k, z, pane);
        int ox = x + out.getStepX(), oz = z + out.getStepZ();
        Direction side = out.getClockWise();
        if (shutter != null) for (int k = 0; k < h; k++) {
            p.set(ox + side.getStepX(), y + k, oz + side.getStepZ(), shutter(shutter, out));
            p.set(ox - side.getStepX(), y + k, oz - side.getStepZ(), shutter(shutter, out));
        }
        if (sill != null && y > 1) p.set(ox, y - 1, oz, upsideDown(sill, out.getOpposite()));
        if (pot != null) p.set(ox, y, oz, pot.defaultBlockState());
    }

    // A gable roof over walls x0..x1, z0..z1, its ridge running front to back, its first course at y; eaves a block
    // out all round, the triangles at the front and back walls filled with `gableFill`, a ridge of `ridge`.
    static void gable(IslandPlan p, int x0, int x1, int z0, int z1, int y, Block stairs, BlockState ridge, BlockState gableFill) {
        for (int k = 0; ; k++) {
            int l = x0 - 1 + k, r = x1 + 1 - k, yy = y + k;
            if (l > r) break;
            if (l == r) {
                for (int z = z0 - 1; z <= z1 + 1; z++) p.set(l, yy, z, ridge);
                break;
            }
            for (int z = z0 - 1; z <= z1 + 1; z++) {
                p.set(l, yy, z, stairs(stairs, Direction.EAST));
                p.set(r, yy, z, stairs(stairs, Direction.WEST));
            }
            for (int x = l + 1; x < r; x++) {
                p.set(x, yy, z0, gableFill);
                p.set(x, yy, z1, gableFill);
            }
            if (r - l == 1) break;
        }
    }

    // A hip roof (sloping up from all four sides) over x0..x1, z0..z1, first course at y, eaves `over` out; capped
    // along the top with `cap`. Returns the height of its top.
    static int hip(IslandPlan p, int x0, int x1, int z0, int z1, int y, int over, Block stairs, BlockState cap) {
        for (int k = 0; ; k++) {
            int xa = x0 - over + k, xb = x1 + over - k, za = z0 - over + k, zb = z1 + over - k, yy = y + k;
            if (xa > xb || za > zb) return yy - 1;
            if (xa == xb || za == zb) {
                for (int x = xa; x <= xb; x++) for (int z = za; z <= zb; z++) p.set(x, yy, z, cap);
                return yy;
            }
            for (int z = za; z <= zb; z++) {
                p.set(xa, yy, z, stairs(stairs, Direction.EAST));
                p.set(xb, yy, z, stairs(stairs, Direction.WEST));
            }
            for (int x = xa + 1; x < xb; x++) {
                p.set(x, yy, za, stairs(stairs, Direction.SOUTH));
                p.set(x, yy, zb, stairs(stairs, Direction.NORTH));
            }
            if (xb - xa == 1 || zb - za == 1) {
                for (int x = xa + 1; x < xb; x++) for (int z = za + 1; z < zb; z++) p.set(x, yy, z, cap);
                return yy;
            }
        }
    }

    // a lamp post: a sandstone wall foot, a dark oak post, a lantern on top
    static void lampPost(IslandPlan p, int x, int z) {
        p.set(x, 1, z, Blocks.SANDSTONE_WALL);
        p.set(x, 2, z, Blocks.DARK_OAK_FENCE);
        p.set(x, 3, z, Blocks.DARK_OAK_FENCE);
        p.set(x, 4, z, Blocks.LANTERN);
    }

    // a little palm: a leaning trunk and a crown of fronds drooping at the tips (persistent leaves)
    static void palm(IslandPlan p, int x, int z, int height, int leanX, int leanZ) {
        int tx = x, tz = z;
        for (int y = 1; y <= height; y++) {
            if (y == height - 1) {
                tx += leanX;
                tz += leanZ;
            }
            p.set(tx, y, tz, upright(Blocks.JUNGLE_LOG));
        }
        int top = height + 1;
        BlockState leaf = leaves(Blocks.JUNGLE_LEAVES);
        p.set(tx, top, tz, leaf);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (int k = 1; k <= 3; k++) p.set(tx + d.getStepX() * k, k == 3 ? top - 1 : top, tz + d.getStepZ() * k, leaf);
            p.set(tx + d.getStepX() + d.getClockWise().getStepX(), top - 1, tz + d.getStepZ() + d.getClockWise().getStepZ(), leaf);
        }
        p.set(tx + 1, height, tz, Blocks.COCOA.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST).setValue(BlockStateProperties.AGE_2, 2));
    }

    // a flower bed of grass from x0..x1, z0..z1 at ground level with flowers on it
    static void flowerBed(IslandPlan p, int x0, int x1, int z0, int z1, Block[] flowers) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            p.soft(x, 0, z, Blocks.GRASS_BLOCK.defaultBlockState());
            int h = Math.floorMod(x * 31 + z * 17, 7);
            if (h < flowers.length + 1) {
                Block f = flowers[Math.floorMod(x * 7 + z * 13, flowers.length)];
                BlockState s = f.defaultBlockState();
                if (s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
                    p.set(x, 1, z, s);
                    p.set(x, 2, z, s.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
                } else {
                    p.set(x, 1, z, s);
                }
            } else if (h == 6) {
                p.set(x, 1, z, Blocks.SHORT_GRASS);
            }
        }
    }

    // a striped awning `deep` blocks out from the wall at z = 0 across x0..x1, top at y (two colours of wool slabs,
    // stepping down as they go out)
    static void awning(IslandPlan p, int x0, int x1, int y, int deep, Block a, Block b) {
        for (int x = x0; x <= x1; x++) {
            Block c = Math.floorMod(x, 2) == 0 ? a : b;
            for (int k = 1; k <= deep; k++) p.set(x, y - (k - 1) / 2, -k, slab(c, k % 2 == 1));
        }
    }

    // ══════════════════════ the fountain and its plaza ══════════════════════
    // Its origin is its middle. A round plaza 25 across: a cut-sandstone ring round the basin, smooth sandstone
    // patterned with eight end-stone-brick spokes and a ring of light blue, a cut sandstone edge. The basin: a
    // quartz rim to sit on, water over dark prismarine lit by sea lanterns; in the middle a quartz column with a
    // bowl on top, water spilling over it, a sea lantern glowing under it. Benches with armrests face it from four
    // sides, palms in planters at the four corners. The middle 3x3 of the basin floor is the drain (IslandFountain).
    public static final double BASIN_R = 5.5, RIM_R = 6.5, PLAZA_R = 12.5;

    public static IslandPlan fountain() {
        IslandPlan p = new IslandPlan();
        int out = (int) Math.ceil(PLAZA_R);
        p.softClear(-out, 1, -out, out, 8, out);
        for (int x = -out; x <= out; x++) for (int z = -out; z <= out; z++) {
            double r = Math.sqrt(x * x + z * z);
            if (r > PLAZA_R) continue;
            if (r <= BASIN_R) {
                p.set(x, 0, z, Blocks.DARK_PRISMARINE);
                p.set(x, 1, z, Blocks.WATER);
            } else if (r <= RIM_R) {
                p.set(x, 0, z, Blocks.PRISMARINE_BRICKS);
                p.set(x, 1, z, Blocks.QUARTZ_BRICKS);
                p.set(x, 2, z, slab(Blocks.SMOOTH_QUARTZ_SLAB, false));
            } else {
                double a = Math.atan2(z, x);
                double toSpoke = Math.abs(Math.sin(4 * a)) * r;   // distance to the nearest of 8 spokes
                BlockState ground;
                if (r <= 7.6) ground = Blocks.CUT_SANDSTONE.defaultBlockState();
                else if (r > 11.5) ground = (toSpoke < 1.0 ? Blocks.CHISELED_SANDSTONE : Blocks.CUT_SANDSTONE).defaultBlockState();
                else if (toSpoke < 0.75) ground = Blocks.END_STONE_BRICKS.defaultBlockState();
                else if (r > 9.3 && r <= 10.2) ground = Blocks.DYED_TERRACOTTA.lightBlue().defaultBlockState();
                else ground = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
                p.soft(x, 0, z, ground);
            }
        }
        // sea lanterns under the water
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            p.set((int) Math.round(Math.cos(a) * 3.5), 0, (int) Math.round(Math.sin(a) * 3.5), Blocks.SEA_LANTERN);
        }
        // the column, the bowl and its spilling water
        for (int y = 1; y <= 3; y++) p.set(0, y, 0, upright(Blocks.QUARTZ_PILLAR));
        p.set(0, 4, 0, Blocks.SEA_LANTERN);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (x != 0 || z != 0) p.set(x, 4, z, slab(Blocks.SMOOTH_QUARTZ_SLAB, false));
        p.set(0, 5, 0, Blocks.WATER);
        // benches facing the fountain (dark oak, spruce armrests), on four sides between the spokes
        for (Direction d : Direction.Plane.HORIZONTAL) {
            int fx = d.getStepX(), fz = d.getStepZ();
            Direction side = d.getClockWise();
            for (int s = -1; s <= 1; s++) {
                for (int sign = -1; sign <= 1; sign += 2) {
                    int bx = fx * 10 + side.getStepX() * (5 + s) * sign, bz = fz * 10 + side.getStepZ() * (5 + s) * sign;
                    p.set(bx, 1, bz, stairs(Blocks.DARK_OAK_STAIRS, d));
                }
            }
            for (int sign = -1; sign <= 1; sign += 2) {
                int ax = fx * 10 + side.getStepX() * 3 * sign, az = fz * 10 + side.getStepZ() * 3 * sign;
                int bx = fx * 10 + side.getStepX() * 7 * sign, bz = fz * 10 + side.getStepZ() * 7 * sign;
                Direction toward = sign > 0 ? side.getOpposite() : side;
                p.set(ax, 1, az, shutter(Blocks.SPRUCE_TRAPDOOR, toward.getOpposite()));
                p.set(bx, 1, bz, shutter(Blocks.SPRUCE_TRAPDOOR, toward));
            }
        }
        // palms in round planters at the corners
        for (int[] c : new int[][]{{8, 8}, {-8, 8}, {8, -8}, {-8, -8}}) {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                if (x == 0 && z == 0) p.soft(c[0], 0, c[1], Blocks.ROOTED_DIRT.defaultBlockState());
                else p.set(c[0] + x, 1, c[1] + z, slab(Blocks.SMOOTH_SANDSTONE_SLAB, false));
            }
            palm(p, c[0], c[1], 5, Integer.signum(c[0]) * 0, 0);
        }
        p.mark("drain", 0, 0, 0);
        return p;
    }

    // ══════════════════════ Shellby's Card Shop ══════════════════════
    // A smart two-storey beach shop: cream walls on quartz pillars, light blue bands, a striped awning over big
    // display windows, a giant playing card on the roof. Inside: binders of cards (chiseled bookshelves) round the
    // walls, two card tables with chairs, a glass display counter with Shellby behind it, lanterns on chains.
    public static IslandPlan cardShop() {
        IslandPlan p = new IslandPlan();
        int hx = 6, d = 11, top = 9;
        BlockState wall = Blocks.DYED_TERRACOTTA.white().defaultBlockState(), band = Blocks.CONCRETE.lightBlue().defaultBlockState();
        p.clear(-hx - 1, 1, -3, hx + 1, top + 7, d + 1);
        p.softClear(-hx - 2, 1, -5, hx + 2, top + 2, -4);
        p.softBox(-hx - 1, 0, -3, hx + 1, 0, -1, Blocks.SMOOTH_SANDSTONE.defaultBlockState());
        for (int x = -hx; x <= hx; x++) for (int z = 0; z < d; z++)
            p.soft(x, 0, z, ((x + z) & 1) == 0 ? Blocks.CONCRETE.white().defaultBlockState() : Blocks.CONCRETE.lightBlue().defaultBlockState());
        walls(p, -hx, hx, 0, d - 1, 1, top, wall, upright(Blocks.QUARTZ_PILLAR), 5);
        for (int x = -hx; x <= hx; x++) for (int z : new int[]{0, d - 1}) {
            p.set(x, 5, z, band);
            p.set(x, top, z, band);
        }
        for (int z = 1; z < d - 1; z++) for (int x : new int[]{-hx, hx}) {
            p.set(x, 5, z, band);
            p.set(x, top, z, band);
        }
        // the shop front: big display windows, the door, transoms of light blue glass
        for (int x = -5; x <= 5; x++) {
            if (Math.abs(x) <= 0) continue;
            for (int y = 1; y <= 3; y++) if (x != -hx + 5 && x != hx - 5) p.set(x, y, 0, Blocks.GLASS_PANE);
            p.set(x, 4, 0, Blocks.STAINED_GLASS_PANE.lightBlue());
        }
        door(p, 0, 0, Blocks.BIRCH_DOOR);
        p.set(0, 3, 0, Blocks.STAINED_GLASS_PANE.lightBlue());
        awning(p, -hx, hx, 5, 3, Blocks.WOOL_SLAB.white(), Blocks.WOOL_SLAB.lightBlue());
        p.sign(0, 6, -1, facing(Blocks.BIRCH_WALL_SIGN, Direction.NORTH), "~ SHELLBY'S ~", "CARD SHOP", "Pull a pack!", "Rares bought back");
        // upstairs windows all round
        for (int x : new int[]{-4, -2, 2, 4}) window(p, x, 6, 0, 2, Direction.NORTH, Blocks.GLASS_PANE.defaultBlockState(), null, Blocks.QUARTZ_STAIRS, null);
        for (int x : new int[]{-4, -2, 0, 2, 4}) window(p, x, 6, d - 1, 2, Direction.SOUTH, Blocks.GLASS_PANE.defaultBlockState(), null, Blocks.QUARTZ_STAIRS, null);
        for (int z : new int[]{2, 3, 7, 8}) {
            window(p, -hx, 6, z, 2, Direction.WEST, Blocks.GLASS_PANE.defaultBlockState(), null, null, null);
            window(p, hx, 6, z, 2, Direction.EAST, Blocks.GLASS_PANE.defaultBlockState(), null, null, null);
            window(p, -hx, 2, z, 2, Direction.WEST, Blocks.GLASS_PANE.defaultBlockState(), null, null, null);
            window(p, hx, 2, z, 2, Direction.EAST, Blocks.GLASS_PANE.defaultBlockState(), null, null, null);
        }
        // the roof: flat, a parapet, and the giant card (an ace of hearts) standing on it
        p.box(-hx, top + 1, 0, hx, top + 1, d - 1, Blocks.SMOOTH_QUARTZ);
        for (int x = -hx; x <= hx; x++) {
            p.set(x, top + 2, 0, slab(Blocks.SMOOTH_QUARTZ_SLAB, false));
            p.set(x, top + 2, d - 1, slab(Blocks.SMOOTH_QUARTZ_SLAB, false));
        }
        for (int z = 1; z < d - 1; z++) {
            p.set(-hx, top + 2, z, slab(Blocks.SMOOTH_QUARTZ_SLAB, false));
            p.set(hx, top + 2, z, slab(Blocks.SMOOTH_QUARTZ_SLAB, false));
        }
        int cy = top + 2;
        for (int x = -2; x <= 2; x++) for (int y = 0; y <= 5; y++) {
            boolean edge = Math.abs(x) == 2 || y == 0 || y == 5;
            boolean heart = (y == 3 && Math.abs(x) <= 1 && x != 0) || (y == 2 && Math.abs(x) <= 1) || (y == 1 && x == 0) || (y == 3 && x == 0);
            Block b = edge ? Blocks.CONCRETE.lightBlue() : heart ? Blocks.CONCRETE.red() : Blocks.CONCRETE.white();
            p.set(x, cy + y, 2, b);
        }
        p.set(-1, cy + 4, 2, Blocks.CONCRETE.red());
        p.set(1, cy + 4, 2, Blocks.CONCRETE.white());
        // inside: binders round the walls, card tables, the counter
        for (int z = 1; z <= 8; z++) {
            if (z == 5) continue;
            for (int y = 1; y <= 3; y++) {
                if (z >= 2 && z <= 3 || z >= 7 && z <= 8) if (y >= 2) continue;
                p.set(-hx + 1, y, z, facing(Blocks.CHISELED_BOOKSHELF, Direction.EAST));
                p.set(hx - 1, y, z, facing(Blocks.CHISELED_BOOKSHELF, Direction.WEST));
            }
        }
        for (int tx : new int[]{-3, 3}) {
            p.set(tx, 1, 3, Blocks.BIRCH_FENCE);
            p.set(tx, 2, 3, Blocks.CARPET.green());
            p.set(tx, 1, 2, stairs(Blocks.BIRCH_STAIRS, Direction.NORTH));
            p.set(tx, 1, 4, stairs(Blocks.BIRCH_STAIRS, Direction.SOUTH));
        }
        for (int x = -3; x <= 3; x++) {
            p.set(x, 1, 7, Blocks.CONCRETE.white());
            p.set(x, 2, 7, Blocks.GLASS);
        }
        p.set(-4, 1, 7, Blocks.CONCRETE.white());
        p.set(4, 1, 7, Blocks.CONCRETE.white());
        for (int x = -4; x <= 4; x++) p.set(x, 2, 9, facing(Blocks.OAK_SHELF, Direction.NORTH));
        p.set(-3, 3, 9, Blocks.POTTED_FERN);
        p.set(3, 3, 9, Blocks.POTTED_FERN);
        p.softBox(-1, 1, 1, 1, 1, 5, Blocks.CARPET.lightBlue().defaultBlockState());
        for (int[] c : new int[][]{{0, 3}, {-3, 6}, {3, 6}}) {
            for (int y = top - 2; y <= top; y++) p.set(c[0], y, c[1], Blocks.IRON_CHAIN.defaultBlockState());
            p.set(c[0], top - 3, c[1], hanging());
        }
        p.set(-3, 4, -1, hanging());
        p.set(3, 4, -1, hanging());
        // planters out front
        for (int x : new int[]{-hx - 1, hx + 1}) {
            p.set(x, 1, -2, Blocks.CUT_SANDSTONE);
            p.set(x, 2, -2, Blocks.POTTED_FLOWERING_AZALEA);
        }
        p.mark("npc", 0, 1, 8);
        return p;
    }

    // ══════════════════════ The Coconut Shack (the tiki bar) ══════════════════════
    // An open-air bar under a tall, steep thatch roof (bamboo mosaic) on stripped jungle posts and beams, thatch
    // fringes hanging off the eaves, a bamboo deck. A long bar with stools, Coco behind it in front of shelves of
    // bottles and barrels, a chandelier of lanterns, tiki torches, and two beach umbrellas with deck chairs out front.
    public static IslandPlan tikiBar() {
        IslandPlan p = new IslandPlan();
        int hx = 7, d = 13;
        p.clear(-hx - 1, 1, -1, hx + 1, 14, d);
        p.softClear(-hx - 3, 1, -8, hx + 3, 6, -2);
        for (int x = -hx; x <= hx; x++) for (int z = 0; z < d; z++) {
            boolean edge = Math.abs(x) == hx || z == 0 || z == d - 1;
            p.soft(x, 0, z, (edge ? Blocks.BAMBOO_PLANKS : Blocks.BAMBOO_MOSAIC).defaultBlockState());
        }
        // posts and the beam round the top
        for (int x : new int[]{-hx, -3, 3, hx}) for (int z : new int[]{0, 6, d - 1}) {
            if (Math.abs(x) == 3 && z != 0) continue;
            for (int y = 1; y <= 3; y++) p.set(x, y, z, upright(Blocks.STRIPPED_JUNGLE_LOG));
        }
        beam(p, -hx, hx, 0, d - 1, 4, Blocks.STRIPPED_JUNGLE_LOG);
        // the thatch
        int capY = hip(p, -hx, hx, 0, d - 1, 5, 1, Blocks.BAMBOO_MOSAIC_STAIRS, Blocks.BAMBOO_MOSAIC.defaultBlockState());
        for (int x = -hx - 1; x <= hx + 1; x += 2) {
            p.set(x, 4, -1, Blocks.HANGING_ROOTS);
            p.set(x, 4, d, Blocks.HANGING_ROOTS);
        }
        for (int z = 1; z < d; z += 2) {
            p.set(-hx - 1, 4, z, Blocks.HANGING_ROOTS);
            p.set(hx + 1, 4, z, Blocks.HANGING_ROOTS);
        }
        // the chandelier
        for (int y = 6; y < capY; y++) p.set(0, y, d / 2, Blocks.IRON_CHAIN.defaultBlockState());
        p.set(0, 5, d / 2, hanging());
        for (int x : new int[]{-4, 4}) {
            p.set(x, 3, 0, hanging());
            p.set(x, 3, d - 1, hanging());
        }
        // the back wall of shelves and barrels
        for (int x = -hx + 1; x <= hx - 1; x++) for (int y = 1; y <= 3; y++) p.set(x, y, d - 1, Blocks.BAMBOO_PLANKS);
        for (int x = -4; x <= 4; x++) {
            p.set(x, 2, d - 2, facing(Blocks.BAMBOO_SHELF, Direction.NORTH));
            p.set(x, 3, d - 2, facing(Blocks.BAMBOO_SHELF, Direction.NORTH));
        }
        for (int x : new int[]{-6, -5, 5, 6}) p.set(x, 1, d - 2, facing(Blocks.BARREL, Direction.UP));
        p.set(-6, 2, d - 2, facing(Blocks.BARREL, Direction.UP));
        p.set(6, 2, d - 2, Blocks.DECORATED_POT);
        // the bar: a counter across and down both sides, bottles on it, stools in front
        for (int x = -4; x <= 4; x++) p.set(x, 1, 7, Blocks.STRIPPED_BAMBOO_BLOCK.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        for (int z = 8; z <= 9; z++) {
            p.set(-4, 1, z, Blocks.STRIPPED_BAMBOO_BLOCK.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
            p.set(4, 1, z, Blocks.STRIPPED_BAMBOO_BLOCK.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        }
        p.set(-3, 2, 7, Blocks.BREWING_STAND);
        p.set(0, 2, 7, Blocks.POTTED_CACTUS);
        p.set(3, 2, 7, Blocks.DECORATED_POT);
        for (int x = -4; x <= 4; x += 2) p.set(x, 1, 5, slab(Blocks.BAMBOO_MOSAIC_SLAB, false));
        // tiki torches at the front corners and steps
        for (int x : new int[]{-hx - 2, -2, 2, hx + 2}) {
            int z = Math.abs(x) == 2 ? -2 : -1;
            p.set(x, 1, z, Blocks.BAMBOO_FENCE);
            p.set(x, 2, z, Blocks.BAMBOO_FENCE);
            p.set(x, 3, z, Blocks.TORCH);
        }
        p.sign(0, 4, -1, Blocks.BAMBOO_HANGING_SIGN.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, 8),
            "THE COCONUT", "SHACK", "Island Bar", "Bartenders only");
        // beach umbrellas and deck chairs out front
        for (int ux : new int[]{-6, 6}) {
            int uz = -5;
            for (int y = 1; y <= 3; y++) p.set(ux, y, uz, Blocks.BAMBOO_FENCE);
            p.set(ux, 4, uz, Blocks.WOOL.yellow());
            for (Direction d2 : Direction.Plane.HORIZONTAL) {
                p.set(ux + d2.getStepX(), 4, uz + d2.getStepZ(), slab(Blocks.WOOL_SLAB.orange(), false));
                p.set(ux + d2.getStepX() + d2.getClockWise().getStepX(), 4, uz + d2.getStepZ() + d2.getClockWise().getStepZ(), slab(Blocks.WOOL_SLAB.yellow(), false));
            }
            p.set(ux - 1, 1, uz - 1, stairs(Blocks.JUNGLE_STAIRS, Direction.SOUTH));
            p.set(ux + 1, 1, uz - 1, stairs(Blocks.JUNGLE_STAIRS, Direction.SOUTH));
        }
        p.mark("npc", 0, 1, 9);
        return p;
    }

    // ══════════════════════ The Lucky Shell Casino ══════════════════════
    // Art deco: deep red walls on black stone, a black base, gold, a marquee of glowing lights over a canopy at the
    // door, a stepped crown topped by a great pink-and-white scallop shell edged in gold. Inside: red carpet bordered
    // gold, ten slot machines down the walls, quartz columns, chandeliers, a stage at the back under the jackpot.
    public static IslandPlan casino() {
        IslandPlan p = new IslandPlan();
        int hx = 8, d = 15, top = 9;
        BlockState wall = Blocks.DYED_TERRACOTTA.red().defaultBlockState(), black = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        p.clear(-hx - 1, 1, -3, hx + 1, top + 8, d);
        p.softClear(-hx - 1, 1, -6, hx + 1, 8, -4);
        p.softBox(-hx - 1, 0, -4, hx + 1, 0, -1, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
        p.softBox(-1, 1, -4, 1, 1, -1, Blocks.CARPET.red().defaultBlockState());
        p.softBox(-hx, 0, 0, hx, 0, d - 1, Blocks.DARK_OAK_PLANKS.defaultBlockState());
        walls(p, -hx, hx, 0, d - 1, 1, top, wall, black, 4);
        for (int x = -hx; x <= hx; x++) for (int z : new int[]{0, d - 1}) {
            p.set(x, 1, z, black);
            p.set(x, top, z, black);
        }
        for (int z = 1; z < d - 1; z++) for (int x : new int[]{-hx, hx}) {
            p.set(x, 1, z, black);
            p.set(x, top, z, black);
        }
        // the marquee: lights and gold across the front, a canopy over the door
        for (int x = -hx + 1; x <= hx - 1; x++) p.set(x, 5, 0, (x & 1) == 0 ? Blocks.OCHRE_FROGLIGHT.defaultBlockState() : Blocks.GOLD_BLOCK.defaultBlockState());
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= -1; z++) p.set(x, 4, z, slab(Blocks.POLISHED_BLACKSTONE_SLAB, true));
            p.set(x, 4, -4, (x & 1) == 0 ? Blocks.OCHRE_FROGLIGHT.defaultBlockState() : Blocks.GOLD_BLOCK.defaultBlockState());
        }
        for (int x : new int[]{-3, 3}) for (int y = 1; y <= 3; y++) p.set(x, y, -4, Blocks.GOLD_BLOCK);
        // the entrance: a door between gold-framed glass
        door(p, 0, 0, Blocks.DARK_OAK_DOOR);
        for (int x : new int[]{-1, 1}) for (int y = 1; y <= 3; y++) p.set(x, y, 0, Blocks.STAINED_GLASS_PANE.yellow());
        p.set(0, 3, 0, Blocks.STAINED_GLASS_PANE.yellow());
        p.sign(0, 6, -1, facing(Blocks.DARK_OAK_WALL_SIGN, Direction.NORTH), "~ THE ~", "LUCKY SHELL", "CASINO", "Slots & Jackpot");
        // upstairs windows, gold-sashed
        for (int x : new int[]{-6, -5, 5, 6}) for (int y = 6; y <= 7; y++) p.set(x, y, 0, Blocks.STAINED_GLASS_PANE.yellow());
        for (int x : new int[]{-6, -5, 5, 6}) p.set(x, 8, 0, Blocks.GOLD_BLOCK);
        // the roof, its parapet, the stepped crown and the scallop shell
        p.box(-hx, top + 1, 0, hx, top + 1, d - 1, Blocks.POLISHED_BLACKSTONE);
        for (int x = -hx; x <= hx; x++) {
            p.set(x, top + 2, 0, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
            p.set(x, top + 2, d - 1, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
        }
        for (int z = 1; z < d - 1; z++) {
            p.set(-hx, top + 2, z, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
            p.set(hx, top + 2, z, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
        }
        int sy = top + 1;
        for (int x = -6; x <= 6; x++) for (int y = 0; y <= 6; y++) {
            double r = Math.sqrt(x * x + y * y * 1.0);
            if (r > 6.4) continue;
            double a = Math.atan2(y, x);
            int ray = (int) Math.floor(a / (Math.PI / 9));
            Block b = r > 5.5 ? Blocks.GOLD_BLOCK : r < 1.3 ? Blocks.GOLD_BLOCK : (ray & 1) == 0 ? Blocks.DYED_TERRACOTTA.pink() : Blocks.DYED_TERRACOTTA.white();
            p.set(x, sy + y, 0, b);
        }
        // inside: the carpet, columns, slot machines, the stage, chandeliers
        for (int x = -hx + 1; x <= hx - 1; x++) for (int z = 1; z <= d - 2; z++) {
            boolean border = Math.abs(x) == hx - 1 || z == 1 || z == d - 2 || Math.abs(x) == 3;
            p.soft(x, 1, z, (border ? Blocks.CARPET.yellow() : Blocks.CARPET.red()).defaultBlockState());
        }
        for (int z = 2; z <= 10; z += 2) {
            p.set(-hx + 1, 1, z, facing(com.alexh.capitalism.core.ModBlocks.SLOT_MACHINE.get(), Direction.EAST));
            p.set(hx - 1, 1, z, facing(com.alexh.capitalism.core.ModBlocks.SLOT_MACHINE.get(), Direction.WEST));
        }
        for (int[] c : new int[][]{{-3, 4}, {3, 4}, {-3, 9}, {3, 9}}) for (int y = 1; y <= top - 1; y++) p.set(c[0], y, c[1], upright(Blocks.QUARTZ_PILLAR));
        for (int x = -4; x <= 4; x++) for (int z = d - 3; z <= d - 2; z++) p.set(x, 1, z, slab(Blocks.POLISHED_BLACKSTONE_SLAB, false));
        for (int x : new int[]{-5, 5}) for (int y = 1; y <= 4; y++) p.set(x, y, d - 2, Blocks.GOLD_BLOCK);
        p.sign(0, 4, d - 2, facing(Blocks.DARK_OAK_WALL_SIGN, Direction.NORTH), "~ JACKPOT ~", "grows with", "every spin!");
        for (int x = -3; x <= 3; x++) p.set(x, 6, d - 2, (x & 1) == 0 ? Blocks.OCHRE_FROGLIGHT.defaultBlockState() : Blocks.GOLD_BLOCK.defaultBlockState());
        for (int[] c : new int[][]{{0, 3}, {0, 7}, {0, 11}, {-5, 6}, {5, 6}}) {
            for (int y = top - 2; y <= top; y++) p.set(c[0], y, c[1], Blocks.IRON_CHAIN.defaultBlockState());
            p.set(c[0], top - 3, c[1], hanging());
        }
        p.set(-hx + 1, 1, 1, Blocks.POTTED_BAMBOO);
        p.set(hx - 1, 1, 1, Blocks.POTTED_BAMBOO);
        p.mark("jackpot", 0, 4, d - 2);
        return p;
    }

    // ══════════════════════ The Friendly Mart: Daisy's Island Mart ══════════════════════
    // A little island shopping shack (not a supermarket): bamboo walls between stripped jungle posts on a bamboo deck,
    // a steep thatch roof with fringes hanging off the eaves, and a yellow-and-white striped awning (Daisy's colours)
    // over an open shop front: the door in the middle, a display counter either side with lanterns and flowers.
    // Windows with shutters and daisy boxes down the sides. Inside: a little counter with Daisy behind it, shelves
    // and barrels of stock on the back wall, produce in the corners, a yellow rug, a lantern on a chain. Out front:
    // a porch with potted daisies and two tiki torches. (The first mart, a big grocery, is bigMart: /admin friendsville
    // rebuild mart swaps a standing one for this, IslandLand.)
    public static IslandPlan mart() {
        IslandPlan p = new IslandPlan();
        int hx = 4, d = 8;
        BlockState plank = Blocks.BAMBOO_PLANKS.defaultBlockState(), post = upright(Blocks.STRIPPED_JUNGLE_LOG), air = Blocks.AIR.defaultBlockState();
        BlockState counterX = Blocks.STRIPPED_BAMBOO_BLOCK.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X);
        p.clear(-hx - 1, 1, -1, hx + 1, 11, d);
        p.softClear(-hx - 2, 1, -4, hx + 2, 6, -2);
        // the deck: bamboo planks round the edge and the porch, a mosaic inside
        for (int x = -hx - 1; x <= hx + 1; x++) for (int z = -3; z <= d; z++) {
            boolean inside = Math.abs(x) < hx && z > 0 && z < d - 1;
            p.soft(x, 0, z, (inside ? Blocks.BAMBOO_MOSAIC : Blocks.BAMBOO_PLANKS).defaultBlockState());
        }
        // the walls, posts at the corners and halfway down the sides, the beam round the top
        walls(p, -hx, hx, 0, d - 1, 1, 3, plank, post, 0);
        for (int y = 1; y <= 3; y++) for (int x : new int[]{-hx, hx}) {
            p.set(x, y, 0, post);
            p.set(x, y, d - 1, post);
            p.set(x, y, 4, post);
        }
        beam(p, -hx, hx, 0, d - 1, 4, Blocks.STRIPPED_JUNGLE_LOG);
        // the open shop front: the doorway in the middle, a display counter either side, open above
        for (int x = -hx + 1; x <= hx - 1; x++) for (int y = 1; y <= 3; y++) p.set(x, y, 0, air);
        for (int x : new int[]{-3, -2, 2, 3}) p.set(x, 1, 0, counterX);
        p.set(-3, 2, 0, Blocks.LANTERN);
        p.set(3, 2, 0, Blocks.LANTERN);
        p.set(-2, 2, 0, Blocks.POTTED_OXEYE_DAISY);
        p.set(2, 2, 0, Blocks.DECORATED_POT);
        // windows with shutters and daisy boxes down both sides
        BlockState pane = Blocks.GLASS_PANE.defaultBlockState();
        for (int z : new int[]{2, 6}) {
            window(p, -hx, 2, z, 1, Direction.WEST, pane, Blocks.BAMBOO_TRAPDOOR, Blocks.BAMBOO_STAIRS, Blocks.POTTED_OXEYE_DAISY);
            window(p, hx, 2, z, 1, Direction.EAST, pane, Blocks.BAMBOO_TRAPDOOR, Blocks.BAMBOO_STAIRS, Blocks.POTTED_OXEYE_DAISY);
        }
        // the thatch, fringes off the sides and back
        int capY = hip(p, -hx, hx, 0, d - 1, 5, 1, Blocks.BAMBOO_MOSAIC_STAIRS, Blocks.BAMBOO_MOSAIC.defaultBlockState());
        for (int z = 1; z < d; z += 2) {
            p.set(-hx - 1, 4, z, Blocks.HANGING_ROOTS);
            p.set(hx + 1, 4, z, Blocks.HANGING_ROOTS);
        }
        for (int x = -hx; x <= hx; x += 2) p.set(x, 4, d, Blocks.HANGING_ROOTS);
        // the striped awning over the front, the name on the beam above it
        awning(p, -hx, hx, 3, 2, Blocks.WOOL_SLAB.yellow(), Blocks.WOOL_SLAB.white());
        p.sign(0, 4, -1, facing(Blocks.BAMBOO_WALL_SIGN, Direction.NORTH), "~ DAISY'S ~", "ISLAND MART", "Fun things for", "Friendship Tokens");
        // inside: Daisy's counter, stock on the back wall, produce in the front corners, a rug, a lantern on a chain
        for (int x = -2; x <= 2; x++) p.set(x, 1, 4, counterX);
        p.set(-2, 2, 4, Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.CANDLES, 3).setValue(BlockStateProperties.LIT, true));
        p.set(2, 2, 4, Blocks.POTTED_BAMBOO);
        for (int x : new int[]{-3, -2, 2, 3}) p.set(x, 1, d - 2, facing(Blocks.BARREL, Direction.UP));
        for (int x = -3; x <= 3; x++) for (int y = 2; y <= 3; y++) p.set(x, y, d - 2, facing(Blocks.BAMBOO_SHELF, Direction.NORTH));
        p.set(-3, 1, 1, facing(Blocks.BARREL, Direction.UP));
        p.set(-3, 1, 2, Blocks.MELON);
        p.set(3, 1, 1, Blocks.PUMPKIN);
        p.set(3, 1, 2, facing(Blocks.BARREL, Direction.UP));
        p.set(3, 2, 2, Blocks.POTTED_FLOWERING_AZALEA);
        p.softBox(-1, 1, 1, 1, 1, 2, Blocks.CARPET.yellow().defaultBlockState());
        for (int y = 5; y < capY; y++) p.set(0, y, 2, Blocks.IRON_CHAIN.defaultBlockState());
        p.set(0, 4, 2, hanging());
        // the porch: potted daisies and two tiki torches
        for (int x : new int[]{-3, 3}) p.set(x, 1, -3, Blocks.POTTED_OXEYE_DAISY);
        for (int x : new int[]{-hx - 1, hx + 1}) {
            p.set(x, 1, -3, Blocks.BAMBOO_FENCE);
            p.set(x, 2, -3, Blocks.BAMBOO_FENCE);
            p.set(x, 3, -3, Blocks.TORCH);
        }
        p.set(-hx - 1, 1, d - 1, facing(Blocks.BARREL, Direction.UP));
        p.set(hx + 1, 1, d - 1, Blocks.DECORATED_POT);
        p.mark("npc", 0, 1, 5);
        return p;
    }

    // the plan a building had before (only the mart has one: bigMart), so a standing old one can still be found and
    // swapped for the new (IslandLand: /admin friendsville rebuild mart); null if it never changed
    static IslandPlan previous(Kind kind) {
        return kind == Kind.MART ? bigMart() : null;
    }

    // The first Friendly Mart, a bright little grocery (no longer built: kept so a standing one can be found and taken
    // down): white walls with a green base and lime band, green corners, a big green-and-white striped awning over
    // wide windows, produce crates out front, flower boxes. Inside: a checkered floor, aisles of shelves, wall
    // shelves, a fridge wall, the checkout with Daisy behind it.
    static IslandPlan bigMart() {
        IslandPlan p = new IslandPlan();
        int hx = 7, d = 13, top = 6;
        BlockState wall = Blocks.CONCRETE.white().defaultBlockState(), green = Blocks.CONCRETE.green().defaultBlockState(), lime = Blocks.CONCRETE.lime().defaultBlockState();
        p.clear(-hx - 1, 1, -4, hx + 1, top + 4, d);
        p.softClear(-hx - 1, 1, -6, hx + 1, 6, -5);
        p.softBox(-hx - 1, 0, -4, hx + 1, 0, -1, Blocks.SMOOTH_STONE.defaultBlockState());
        for (int x = -hx; x <= hx; x++) for (int z = 0; z < d; z++)
            p.soft(x, 0, z, ((x + z) & 1) == 0 ? Blocks.CONCRETE.white().defaultBlockState() : Blocks.CONCRETE.lightGray().defaultBlockState());
        walls(p, -hx, hx, 0, d - 1, 1, top, wall, green, 0);
        for (int x = -hx; x <= hx; x++) for (int z : new int[]{0, d - 1}) {
            p.set(x, 1, z, green);
            p.set(x, 5, z, lime);
            p.set(x, top, z, green);
        }
        for (int z = 1; z < d - 1; z++) for (int x : new int[]{-hx, hx}) {
            p.set(x, 1, z, green);
            p.set(x, 5, z, lime);
            p.set(x, top, z, green);
        }
        for (int x = -6; x <= 6; x++) {
            if (x == 0) continue;
            for (int y = 2; y <= 4; y++) p.set(x, y, 0, Math.abs(x) == 1 && y == 4 ? lime : Blocks.GLASS_PANE.defaultBlockState());
        }
        door(p, 0, 0, Blocks.BIRCH_DOOR);
        p.set(0, 3, 0, Blocks.GLASS_PANE);
        p.set(0, 4, 0, lime);
        awning(p, -hx - 1, hx + 1, 5, 3, Blocks.WOOL_SLAB.white(), Blocks.WOOL_SLAB.green());
        p.sign(0, 6, -1, facing(Blocks.BIRCH_WALL_SIGN, Direction.NORTH), "~ FRIENDLY ~", "MART", "Fun things for", "Friendship Tokens");
        for (int z = 3; z <= 9; z += 3) {
            window(p, -hx, 2, z, 2, Direction.WEST, Blocks.GLASS_PANE.defaultBlockState(), null, Blocks.BIRCH_STAIRS, Blocks.POTTED_RED_TULIP);
            window(p, hx, 2, z, 2, Direction.EAST, Blocks.GLASS_PANE.defaultBlockState(), null, Blocks.BIRCH_STAIRS, Blocks.POTTED_WHITE_TULIP);
        }
        // the roof
        p.box(-hx, top + 1, 0, hx, top + 1, d - 1, Blocks.SMOOTH_STONE);
        for (int x = -hx; x <= hx; x++) {
            p.set(x, top + 2, 0, slab(Blocks.SMOOTH_STONE_SLAB, false));
            p.set(x, top + 2, d - 1, slab(Blocks.SMOOTH_STONE_SLAB, false));
        }
        for (int z = 1; z < d - 1; z++) {
            p.set(-hx, top + 2, z, slab(Blocks.SMOOTH_STONE_SLAB, false));
            p.set(hx, top + 2, z, slab(Blocks.SMOOTH_STONE_SLAB, false));
        }
        // produce crates out front
        Block[] produce = {Blocks.MELON, Blocks.PUMPKIN, Blocks.HAY_BLOCK, Blocks.MELON};
        for (int i = 0; i < 4; i++) {
            int x = i < 2 ? -6 + i * 2 : 4 + (i - 2) * 2;
            p.set(x, 1, -3, facing(Blocks.BARREL, Direction.UP));
            p.set(x + 1, 1, -3, produce[i]);
        }
        p.set(-hx - 1, 1, -1, Blocks.POTTED_FLOWERING_AZALEA);
        p.set(hx + 1, 1, -1, Blocks.POTTED_FLOWERING_AZALEA);
        // inside: aisles, wall shelves, the fridge wall, the checkout
        for (int z = 3; z <= 8; z++) for (int y = 1; y <= 2; y++) {
            for (int ax : new int[]{-3, 3}) {
                p.set(ax - 1, y, z, facing(Blocks.OAK_SHELF, Direction.WEST));
                p.set(ax, y, z, facing(Blocks.OAK_SHELF, Direction.EAST));
            }
            p.set(-hx + 1, y + 1, z, facing(Blocks.OAK_SHELF, Direction.EAST));
            p.set(hx - 1, y + 1, z, facing(Blocks.OAK_SHELF, Direction.WEST));
        }
        for (int x = -6; x <= 6; x++) {
            if (Math.abs(x) <= 3) continue;
            p.set(x, 1, d - 2, Blocks.CONCRETE.white());
            p.set(x, 2, d - 2, Blocks.GLASS);
        }
        for (int x = -2; x <= 2; x++) p.set(x, 1, 9, Blocks.SMOOTH_QUARTZ);
        p.set(-2, 2, 9, Blocks.LANTERN);
        p.set(2, 2, 9, Blocks.POTTED_FERN);
        for (int[] c : new int[][]{{0, 3}, {0, 7}, {-5, 5}, {5, 5}}) p.set(c[0], top, c[1], hanging());
        p.mark("npc", 0, 1, 10);
        return p;
    }

    // ══════════════════════ a cottage (Coral, Sandy, Old Marlin) ══════════════════════
    record Cottage(String name, Block wall, Block trim, Block planks, Block slab, Block fence, Block door, Block wallSign, Block shutter,
                   Block roofStairs, Block roofBlock, Block bed, Block carpet, boolean chimney, Block[] pots, Block[] flowers) {
    }

    // A pastel timber-frame cottage: walls of coloured terracotta between stripped-log posts and beams, windows with
    // shutters and flower sills, a steep gable roof with a round window in each gable end, a covered front porch with
    // railings, a rocking chair and a lantern; a front garden of flowers either side of the walk, hedges, a palm.
    // Inside, under the open roof: a bed and nightstand, a table and chairs, a kitchen corner, a rug, a lantern on a
    // chain. The neighbour waits on the porch; their name hangs over the door.
    public static IslandPlan house(Cottage c) {
        IslandPlan p = new IslandPlan();
        int hx = 4, d = 9, top = 4;
        BlockState wall = c.wall.defaultBlockState(), post = upright(c.trim), planks = c.planks.defaultBlockState();
        p.clear(-hx - 1, 1, -3, hx + 1, top + 8, d);
        p.softClear(-hx - 3, 1, -7, hx + 3, 8, -4);
        p.softBox(-hx, 0, -3, hx, 0, d - 1, planks);
        walls(p, -hx, hx, 0, d - 1, 1, top - 1, wall, post, 4);
        beam(p, -hx, hx, 0, d - 1, top, c.trim);
        door(p, 0, 0, c.door);
        p.sign(0, 3, -1, facing(c.wallSign, Direction.NORTH), c.name);
        // windows
        BlockState pane = Blocks.GLASS_PANE.defaultBlockState();
        window(p, -2, 2, 0, 2, Direction.NORTH, pane, c.shutter, null, null);
        window(p, 2, 2, 0, 2, Direction.NORTH, pane, c.shutter, null, null);
        for (int z : new int[]{2, 6}) {
            window(p, -hx, 2, z, 2, Direction.WEST, pane, c.shutter, c.roofStairs, c.pots[z == 2 ? 0 : 1]);
            window(p, hx, 2, z, 2, Direction.EAST, pane, c.shutter, c.roofStairs, c.pots[z == 2 ? 2 : 0]);
        }
        window(p, -2, 2, d - 1, 2, Direction.SOUTH, pane, c.shutter, null, null);
        window(p, 2, 2, d - 1, 2, Direction.SOUTH, pane, c.shutter, null, null);
        // the roof
        gable(p, -hx, hx, 0, d - 1, top + 1, c.roofStairs, c.roofBlock.defaultBlockState(), planks);
        p.set(0, top + 3, 0, pane);
        p.set(0, top + 3, d - 1, pane);
        // the porch
        for (int x = -hx; x <= hx; x++) for (int z = -3; z <= -1; z++) p.set(x, top, z, slab(c.slab, false));
        for (int x : new int[]{-hx, hx}) for (int y = 1; y <= top - 1; y++) p.set(x, y, -3, c.fence.defaultBlockState());
        for (int x = -hx + 1; x <= hx - 1; x++) if (Math.abs(x) >= 2) p.set(x, 1, -3, c.fence.defaultBlockState());
        for (int z = -2; z <= -1; z++) {
            p.set(-hx, 1, z, c.fence.defaultBlockState());
            p.set(hx, 1, z, c.fence.defaultBlockState());
        }
        p.set(-hx, top - 1 + 1, -3, slab(c.slab, false));
        p.set(-3, 2, -3, c.pots[1].defaultBlockState());
        p.set(3, 2, -3, c.pots[2].defaultBlockState());
        p.set(3, 1, -2, stairs(c.roofStairs == Blocks.DARK_PRISMARINE_STAIRS ? Blocks.OAK_STAIRS : Blocks.SPRUCE_STAIRS, Direction.EAST));
        p.set(0, top - 1, -2, hanging());
        // the front garden: flowers either side of the walk, hedges at the corners, a palm
        p.softBox(-1, 0, -7, 1, 0, -4, Blocks.SMOOTH_SANDSTONE.defaultBlockState());
        flowerBed(p, -hx, -2, -6, -4, c.flowers);
        flowerBed(p, 2, hx, -6, -4, c.flowers);
        for (int x : new int[]{-hx - 1, hx + 1}) for (int z = -6; z <= -4; z++) p.set(x, 1, z, leaves(Blocks.AZALEA_LEAVES));
        palm(p, hx + 3, -5, 6, 0, -1);
        // inside
        bed(p, -3, 6, c.bed, Direction.SOUTH);
        p.set(-2, 1, 7, facing(Blocks.BARREL, Direction.UP));
        p.set(-2, 2, 7, Blocks.LANTERN);
        p.set(-3, 1, 5, facing(Blocks.CHEST, Direction.EAST));
        p.set(2, 1, 4, c.fence.defaultBlockState());
        p.set(2, 2, 4, Blocks.CARPET.white());
        p.set(2, 1, 3, stairs(Blocks.OAK_STAIRS, Direction.NORTH));
        p.set(2, 1, 5, stairs(Blocks.OAK_STAIRS, Direction.SOUTH));
        p.set(3, 1, 7, facing(Blocks.SMOKER, Direction.WEST));
        p.set(2, 1, 7, Blocks.CRAFTING_TABLE);
        p.set(1, 1, 7, Blocks.WATER_CAULDRON.defaultBlockState().setValue(BlockStateProperties.LEVEL_CAULDRON, 3));
        p.set(3, 1, 1, Blocks.BOOKSHELF);
        p.set(3, 2, 1, Blocks.BOOKSHELF);
        p.set(-3, 1, 1, c.pots[0].defaultBlockState());
        p.softBox(-1, 1, 2, 1, 1, 5, c.carpet.defaultBlockState());
        for (int y = top + 1; y <= top + 4; y++) p.set(0, y, 4, Blocks.IRON_CHAIN.defaultBlockState());
        p.set(0, top, 4, hanging());
        if (c.chimney) {
            for (int y = 1; y <= top + 6; y++) p.set(hx - 1, y, d, Blocks.BRICKS);
            p.set(hx - 1, top + 7, d, Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, true));
        }
        p.mark("npc", -2, 1, -2);
        return p;
    }

    // ══════════════════════ Salty's Bait & Tackle ══════════════════════
    // Its origin is the shore end of its pier, at deck height: a railed pier with lanterns out to a weathered spruce
    // hut on stilts (stripped-log frame, shuttered windows, a dark oak gable roof), barrels and crates of fish, a
    // fish-drying rack, a counter with Salty behind it, and a back deck to fish from with a bench.
    public static IslandPlan fishHut() {
        IslandPlan p = new IslandPlan();
        BlockState plank = Blocks.SPRUCE_PLANKS.defaultBlockState();
        p.clear(-5, 1, 0, 5, 12, 19);
        // the pier
        p.box(-2, 0, 0, 2, 0, 6, plank);
        for (int z = 0; z <= 6; z++) {
            p.set(-2, 1, z, Blocks.SPRUCE_FENCE);
            p.set(2, 1, z, Blocks.SPRUCE_FENCE);
        }
        for (int z = 0; z <= 6; z += 3) {
            p.pillar(-2, -1, z, upright(Blocks.STRIPPED_SPRUCE_LOG));
            p.pillar(2, -1, z, upright(Blocks.STRIPPED_SPRUCE_LOG));
        }
        for (int x : new int[]{-2, 2}) {
            p.set(x, 2, 0, Blocks.SPRUCE_FENCE);
            p.set(x, 3, 0, Blocks.LANTERN);
            p.set(x, 2, 4, Blocks.LANTERN);
        }
        // the hut
        int hx = 4, z0 = 7, d = 8, h = 4;
        p.box(-hx - 1, 0, z0 - 1, hx + 1, 0, z0 + d, plank);
        walls(p, -hx, hx, z0, z0 + d - 1, 1, h - 1, plank, upright(Blocks.STRIPPED_SPRUCE_LOG), 4);
        beam(p, -hx, hx, z0, z0 + d - 1, h, Blocks.STRIPPED_SPRUCE_LOG);
        door(p, 0, z0, Blocks.SPRUCE_DOOR);
        door(p, 0, 1, z0 + d - 1, Blocks.SPRUCE_DOOR, Direction.NORTH, false);
        BlockState pane = Blocks.GLASS_PANE.defaultBlockState();
        for (int z : new int[]{z0 + 2, z0 + 5}) {
            window(p, -hx, 2, z, 2, Direction.WEST, pane, Blocks.SPRUCE_TRAPDOOR, null, null);
            window(p, hx, 2, z, 2, Direction.EAST, pane, Blocks.SPRUCE_TRAPDOOR, null, null);
        }
        window(p, -2, 2, z0, 2, Direction.NORTH, pane, Blocks.SPRUCE_TRAPDOOR, null, null);
        gable(p, -hx, hx, z0, z0 + d - 1, h + 1, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_PLANKS.defaultBlockState(), plank);
        p.set(0, h + 3, z0, pane);
        p.sign(2, 3, z0 - 1, facing(Blocks.SPRUCE_WALL_SIGN, Direction.NORTH), "SALTY'S", "BAIT & TACKLE", "Island fish", "bought here!");
        for (int[] c : new int[][]{{-hx, z0}, {hx, z0}, {-hx, z0 + d - 1}, {hx, z0 + d - 1}, {0, z0 + 3}, {-hx - 1, z0 - 1}, {hx + 1, z0 - 1}})
            p.pillar(c[0], -1, c[1], upright(Blocks.STRIPPED_SPRUCE_LOG));
        // the porch round the front: crates and a drying rack
        p.set(-hx, 1, z0 - 1, facing(Blocks.BARREL, Direction.UP));
        p.set(-hx + 1, 1, z0 - 1, facing(Blocks.BARREL, Direction.NORTH));
        p.set(hx, 1, z0 - 1, Blocks.SPRUCE_FENCE);
        p.set(hx, 2, z0 - 1, Blocks.SPRUCE_FENCE);
        p.set(hx - 1, 2, z0 - 1, slab(Blocks.SPRUCE_SLAB, true));
        p.set(hx - 2, 2, z0 - 1, Blocks.SPRUCE_FENCE);
        p.set(hx - 2, 1, z0 - 1, Blocks.SPRUCE_FENCE);
        // inside: the counter, barrels of fish, a tank, nets of rope (chains), a lantern
        for (int x = -2; x <= 2; x++) p.set(x, 1, z0 + 4, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        p.set(-3, 1, z0 + 6, facing(Blocks.BARREL, Direction.UP));
        p.set(3, 1, z0 + 6, facing(Blocks.BARREL, Direction.UP));
        p.set(3, 2, z0 + 6, facing(Blocks.BARREL, Direction.UP));
        p.set(-3, 1, z0 + 1, Blocks.WATER_CAULDRON.defaultBlockState().setValue(BlockStateProperties.LEVEL_CAULDRON, 3));
        p.set(3, 1, z0 + 1, Blocks.COMPOSTER);
        p.set(-1, 2, z0 + 4, Blocks.LANTERN);
        for (int y = h + 1; y <= h + 2; y++) p.set(0, y, z0 + 3, Blocks.IRON_CHAIN.defaultBlockState());
        p.set(0, h, z0 + 3, hanging());
        // the back deck
        p.box(-hx - 1, 0, z0 + d, hx + 1, 0, z0 + d + 3, plank);
        for (int x = -hx - 1; x <= hx + 1; x++) p.set(x, 1, z0 + d + 3, Blocks.SPRUCE_FENCE);
        for (int z = z0 + d; z <= z0 + d + 3; z++) {
            p.set(-hx - 1, 1, z, Blocks.SPRUCE_FENCE);
            p.set(hx + 1, 1, z, Blocks.SPRUCE_FENCE);
        }
        p.set(-2, 1, z0 + d + 2, stairs(Blocks.SPRUCE_STAIRS, Direction.NORTH));
        p.set(-1, 1, z0 + d + 2, stairs(Blocks.SPRUCE_STAIRS, Direction.NORTH));
        p.pillar(-hx - 1, -1, z0 + d + 3, upright(Blocks.STRIPPED_SPRUCE_LOG));
        p.pillar(hx + 1, -1, z0 + d + 3, upright(Blocks.STRIPPED_SPRUCE_LOG));
        p.mark("npc", 0, 1, z0 + 5);
        return p;
    }
}
