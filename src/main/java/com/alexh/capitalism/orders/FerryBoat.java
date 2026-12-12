package com.alexh.capitalism.orders;

import com.alexh.capitalism.Capitalism;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

// The Ferry (OrderBoard.md > Friendsville): a big wooden sailing ship moored in Friendsville, built from blocks by
// /admin npc ferry (stern 2 blocks in front of the admin, bow pointing the way they look). Right-click any block of it
// and you sail home (Friendsville.home). A little galleon, 26 long with its bowsprit, 9 wide: a dark oak hull with a
// pale stripe, a flared wale and gunport lids, a raised sterncastle over the captain's cabin (a stern window gallery,
// a door, stairs up, the wheel, lanterns), a forecastle, three masts with bellied sails (red bands on the big ones), a
// crow's nest, red pennants, chain shrouds, a jib and bowsprit with a lantern, barrels, a hatch and an anchor. Only built
// where everything is air or water (it never replaces anything). The first ferries' plainer design (designV1) is kept
// so ones already built can still be found and taken away.
// Its box is kept in Friendsville's saved data (Friendsville.ferries); `/admin npc ferry remove` forgets the nearest
// one (its blocks stay: break them by hand).
// The same ship moored on the MAINLAND (/admin npc ferry there) sails TO Friendsville, but it's hidden: only its
// mooring is kept (Friendsville.moorings) until the town is Best Friends with Friendsville (300 orders), and then it
// appears (built the moment someone's near enough to have it loaded) and the server's told where it's docked.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class FerryBoat {

    static final int LENGTH = 23;

    private FerryBoat() {
    }

    // the hull's half-width at each row from the stern (0) to the bow
    static int half(int f) {
        if (f == 0) return 2;
        if (f < LENGTH - 6) return 3;
        return new int[]{3, 3, 2, 2, 1, 0}[f - (LENGTH - 6)];
    }

    // one block of the ship, in its own coordinates: f along (0 stern), s across (+ starboard), y up from the
    // sea's surface (0 = the top water block)
    private record Piece(int f, int s, int y, BlockState state) {
    }

    // ── the ship as it's built now (version 2) ──

    // the deck's height above the sea at row f: the sterncastle (rows 0 to CASTLE) highest, the forecastle a step up
    static final int CASTLE = 5, FORE = 18;

    static int deckY(int f) {
        return f <= CASTLE ? 5 : f >= FORE ? 3 : 2;
    }

    private static List<Piece> design(Direction facing) {
        List<Piece> out = new ArrayList<>();
        Direction.Axis along = facing.getAxis();
        Direction.Axis across = facing.getClockWise().getAxis();
        Direction back = facing.getOpposite();
        BlockState hull = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        BlockState fill = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState deck = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState rail = Blocks.DARK_OAK_FENCE.defaultBlockState();
        BlockState pane = Blocks.GLASS_PANE.defaultBlockState();
        BlockState lantern = Blocks.LANTERN.defaultBlockState();
        BlockState mastLog = Blocks.SPRUCE_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y);
        for (int f = 0; f < LENGTH; f++) {
            int w = half(f), top = deckY(f);
            boolean castle = f <= CASTLE;
            // the stern's face runs across the ship, its sides along it
            Direction.Axis grain = f == 0 ? across : along;
            BlockState stripe = Blocks.STRIPPED_OAK_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, grain);
            BlockState trim = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, grain);
            if (f > 0 && f < LENGTH - 1) out.add(new Piece(f, 0, -4, hull));
            for (int s = -w; s <= w; s++) {
                boolean side = Math.abs(s) == w || f == 0;
                if (Math.abs(s) < w) out.add(new Piece(f, s, -3, hull));
                for (int y = -2; y < top; y++) {
                    if (side) {
                        boolean window = castle && (f == 0 ? Math.abs(s) <= 1 && y >= 3 : y == 4 && (f == 2 || f == 4));
                        // a pale stripe along the hull just above the water
                        out.add(new Piece(f, s, y, window ? pane : y == 1 ? stripe : hull));
                    } else if (castle && y >= 3) {
                        // the captain's cabin under the sterncastle: hollow, its front wall with a door
                        if (f == CASTLE) {
                            if (s == 0) out.add(new Piece(f, s, y, Blocks.SPRUCE_DOOR.defaultBlockState()
                                .setValue(BlockStateProperties.HORIZONTAL_FACING, facing)
                                .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, y == 3 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)));
                            else out.add(new Piece(f, s, y, hull));
                        }
                    } else {
                        out.add(new Piece(f, s, y, fill));
                    }
                }
                out.add(new Piece(f, s, top, side ? trim : deck));
                // rails round the edge, a gap amidships each side for boarding, none at the bow's tip (the bowsprit)
                if (side && f != 7 && f != LENGTH - 1) out.add(new Piece(f, s, top + 1, rail));
            }
            // a heavy wale flaring out along each side where the hull runs straight
            if (w == 3 && f > 0) for (int s = -1; s <= 1; s += 2) {
                Direction in = s > 0 ? facing.getCounterClockWise() : facing.getClockWise();
                out.add(new Piece(f, s * 4, 2, Blocks.DARK_OAK_STAIRS.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, in).setValue(BlockStateProperties.HALF, Half.TOP)));
            }
        }
        // the cabin's lantern, and the sterncastle's front rail (open at its two stairs)
        out.add(new Piece(2, 0, 4, lantern.setValue(BlockStateProperties.HANGING, true)));
        for (int s = -1; s <= 1; s++) out.add(new Piece(CASTLE, s, deckY(0) + 1, rail));
        // stairs up to the sterncastle each side of the cabin door
        for (int s = -2; s <= 2; s += 4) {
            BlockState stair = Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, back);
            out.add(new Piece(CASTLE + 2, s, 3, stair));
            out.add(new Piece(CASTLE + 1, s, 3, hull));
            out.add(new Piece(CASTLE + 1, s, 4, stair));
        }
        // a step up to the forecastle, and its back rail
        for (int s = -1; s <= 1; s++) out.add(new Piece(FORE - 1, s, 3, Blocks.DARK_OAK_STAIRS.defaultBlockState()
            .setValue(BlockStateProperties.HORIZONTAL_FACING, facing)));
        for (int s = -2; s <= 2; s += 4) {
            out.add(new Piece(FORE, s, 4, rail));
            out.add(new Piece(FORE, s, 5, lantern));
        }
        // lanterns on the sterncastle's corners and its stern, and on the rails amidships
        for (int[] c : new int[][]{{0, -2}, {0, 0}, {0, 2}, {CASTLE, -3}, {CASTLE, 3}}) out.add(new Piece(c[0], c[1], deckY(0) + 2, lantern));
        for (int[] c : new int[][]{{9, -3}, {9, 3}, {16, -3}, {16, 3}}) out.add(new Piece(c[0], c[1], 4, lantern));
        // gunport lids down each side, under the wale
        for (int f = 8; f <= 16; f += 2) for (int s = -1; s <= 1; s += 2) {
            out.add(new Piece(f, s * 4, 1, Blocks.SPRUCE_TRAPDOOR.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, s > 0 ? facing.getClockWise() : facing.getCounterClockWise())
                .setValue(BlockStateProperties.OPEN, true)));
        }
        // the ship's wheel on the sterncastle
        out.add(new Piece(1, 0, 6, Blocks.DARK_OAK_FENCE.defaultBlockState()));
        out.add(new Piece(1, 0, 7, Blocks.SPRUCE_TRAPDOOR.defaultBlockState()
            .setValue(BlockStateProperties.HORIZONTAL_FACING, facing).setValue(BlockStateProperties.OPEN, true)));
        // three masts: {row, deck, top, lower yard, its half-width, lower sail bottom, top yard (0: none), its half-width}
        int[][] masts = {{3, 5, 13, 10, 3, 7, 0, 0}, {10, 2, 18, 9, 4, 5, 14, 3}, {15, 2, 15, 9, 3, 5, 13, 2}};
        for (int[] m : masts) {
            int f = m[0], top = m[2];
            for (int y = m[1] + 1; y <= top; y++) out.add(new Piece(f, 0, y, mastLog));
            yardAndSail(out, across, f, m[3], m[4], m[5], true);
            if (m[6] > 0) yardAndSail(out, across, f, m[6], m[7], m[3] + 2, false);
            // shrouds: chains from the rail up to the lower yard's ends
            for (int s = -3; s <= 3; s += 6) for (int y = m[1] + 2; y < m[3]; y++) out.add(new Piece(f, s, y, Blocks.IRON_CHAIN.defaultBlockState()));
            // a red pennant on top, flying back along the ship
            out.add(new Piece(f, 0, top + 1, Blocks.BANNER.red().defaultBlockState()
                .setValue(BlockStateProperties.ROTATION_16, ((int) (facing.getClockWise().toYRot() / 22.5F)) & 15)));
        }
        // the crow's nest on the mainmast
        for (int df = -1; df <= 1; df++) for (int s = -1; s <= 1; s++) {
            if (df == 0 && s == 0) continue;
            out.add(new Piece(10 + df, s, 15, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP)));
            out.add(new Piece(10 + df, s, 16, Blocks.SPRUCE_FENCE.defaultBlockState()));
        }
        // the bowsprit rising off the bow, a lantern hung from its end, and a jib sail under it back to the foremast
        out.add(new Piece(LENGTH - 1, 0, 4, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, along)));
        out.add(new Piece(LENGTH, 0, 4, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, along)));
        out.add(new Piece(LENGTH + 1, 0, 5, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, along)));
        out.add(new Piece(LENGTH + 2, 0, 5, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, along)));
        out.add(new Piece(LENGTH + 2, 0, 4, lantern.setValue(BlockStateProperties.HANGING, true)));
        int[][] jib = {{FORE + 1, 10}, {FORE + 2, 9}, {FORE + 3, 7}, {FORE + 4, 6}};
        for (int[] j : jib) for (int y = 5; y <= j[1]; y++) out.add(new Piece(j[0], 0, y, Blocks.WOOL.white().defaultBlockState()));
        // cargo: barrels on deck, a hatch amidships
        BlockState barrel = Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);
        for (int[] b : new int[][]{{13, -2, 3}, {14, -2, 3}, {14, -2, 4}, {13, 2, 3}}) out.add(new Piece(b[0], b[1], b[2], barrel));
        for (int s = -1; s <= 1; s++) out.add(new Piece(8, s, 3, Blocks.SPRUCE_TRAPDOOR.defaultBlockState()
            .setValue(BlockStateProperties.HORIZONTAL_FACING, facing)));
        // the anchor, hanging off the bow
        out.add(new Piece(LENGTH - 3, 3, 2, Blocks.IRON_CHAIN.defaultBlockState()));
        out.add(new Piece(LENGTH - 3, 3, 1, Blocks.IRON_CHAIN.defaultBlockState()));
        out.add(new Piece(LENGTH - 3, 3, 0, Blocks.ANVIL.defaultBlockState()));
        return out;
    }

    // a yard (a beam across the mast at `yard`, `half` either side) and the sail hanging from it down to `bottom`,
    // bellied forward in the wind: its edges and its top and bottom rows a block ahead of the mast, its middle two;
    // the big lower sails have a red band across them
    private static void yardAndSail(List<Piece> out, Direction.Axis across, int f, int yard, int half, int bottom, boolean band) {
        for (int s = -half; s <= half; s++) out.add(new Piece(f, s, yard, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState()
            .setValue(BlockStateProperties.AXIS, across)));
        int sw = half - 1, mid = (bottom + yard - 1) / 2;
        for (int y = bottom; y < yard; y++) {
            boolean edgeRow = y == bottom || y == yard - 1;
            BlockState wool = band && y == mid ? Blocks.WOOL.red().defaultBlockState() : Blocks.WOOL.white().defaultBlockState();
            for (int s = -sw; s <= sw; s++) out.add(new Piece(edgeRow || Math.abs(s) == sw ? f + 1 : f + 2, s, y, wool));
        }
    }

    // ── the first ferries' design (version 1): kept so the ones already built can still be found and taken away ──

    static int halfV1(int f) {
        if (f == 0) return 2;
        if (f < LENGTH - 6) return 3;
        return new int[]{3, 3, 2, 2, 1, 0}[f - (LENGTH - 6)];
    }

    private static List<Piece> designV1(Direction facing) {
        List<Piece> out = new ArrayList<>();
        Direction.Axis along = facing.getAxis();
        Direction.Axis across = facing.getClockWise().getAxis();
        BlockState hull = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        BlockState stripe = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, along);
        BlockState fill = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState deck = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState rail = Blocks.DARK_OAK_FENCE.defaultBlockState();
        BlockState log = Blocks.SPRUCE_LOG.defaultBlockState();
        BlockState sail = Blocks.WOOL.white().defaultBlockState();
        for (int f = 0; f < LENGTH; f++) {
            int w = halfV1(f);
            // the keel
            if (f > 0 && f < LENGTH - 1) out.add(new Piece(f, 0, -4, hull));
            for (int s = -w; s <= w; s++) {
                boolean side = Math.abs(s) == w || f == 0;
                // the bottom, narrower than the deck
                if (Math.abs(s) < w) out.add(new Piece(f, s, -3, hull));
                for (int y = -2; y <= 0; y++) out.add(new Piece(f, s, y, side ? (y == -1 ? stripe : hull) : fill));
                // the deck (its edge a darker trim)
                out.add(new Piece(f, s, 1, side ? hull : deck));
                // the rails round the edge (an opening at the stern for boarding)
                if (side && !(f == 0 && Math.abs(s) <= 1)) out.add(new Piece(f, s, 2, rail));
            }
        }
        // the bowsprit
        for (int i = 0; i < 3; i++) out.add(new Piece(LENGTH + i, 0, 2 + (i == 2 ? 1 : 0), Blocks.SPRUCE_FENCE.defaultBlockState()));
        // the stern cabin: spruce walls with glass windows, a slab roof, lanterns on its corners
        for (int f = 1; f <= 5; f++) for (int s = -2; s <= 2; s++) {
            boolean wall = f == 1 || f == 5 || Math.abs(s) == 2;
            for (int y = 2; y <= 4; y++) {
                if (!wall) continue;
                boolean window = y == 3 && ((Math.abs(s) == 2 && (f == 2 || f == 4)) || (f == 1 && Math.abs(s) == 1));
                boolean door = f == 5 && s == 0 && y <= 3;
                if (door) continue;
                out.add(new Piece(f, s, y, window ? Blocks.GLASS_PANE.defaultBlockState() : Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState()
                    .setValue(BlockStateProperties.AXIS, Direction.Axis.Y)));
            }
            out.add(new Piece(f, s, 5, Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM)));
        }
        for (int[] c : new int[][]{{1, -2}, {1, 2}, {5, -2}, {5, 2}}) out.add(new Piece(c[0], c[1], 6, Blocks.LANTERN.defaultBlockState()));
        // the ship's wheel in front of the cabin
        out.add(new Piece(7, 0, 2, log.setValue(BlockStateProperties.AXIS, Direction.Axis.Y)));
        out.add(new Piece(7, 0, 3, Blocks.DARK_OAK_FENCE.defaultBlockState()));
        // two masts with yards and sails (the sail hangs just ahead of its mast), a red pennant on top
        int[][] masts = {{11, 14, 5}, {17, 11, 4}};
        for (int[] m : masts) {
            int f = m[0], top = m[1], width = m[2] / 2 + 1;
            for (int y = 2; y <= top; y++) out.add(new Piece(f, 0, y, log.setValue(BlockStateProperties.AXIS, Direction.Axis.Y)));
            for (int s = -width; s <= width; s++) out.add(new Piece(f, s, top - 1, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState()
                .setValue(BlockStateProperties.AXIS, across)));
            for (int y = 5; y <= top - 2; y++) {
                int sw = y == 5 ? width - 1 : width;
                for (int s = -sw; s <= sw; s++) out.add(new Piece(f + 1, s, y, sail));
            }
            out.add(new Piece(f, 0, top + 1, Blocks.WOOL.red().defaultBlockState()));
        }
        // barrels and a crate of goods on deck, an anchor hanging off the bow
        out.add(new Piece(8, -2, 2, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP)));
        out.add(new Piece(8, 2, 2, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP)));
        out.add(new Piece(9, -2, 2, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP)));
        out.add(new Piece(14, 2, 2, Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing.getClockWise())));
        out.add(new Piece(LENGTH - 2, 2, 0, Blocks.IRON_CHAIN.defaultBlockState()));
        out.add(new Piece(LENGTH - 2, 2, -1, Blocks.ANVIL.defaultBlockState()));
        return out;
    }

    private static BlockPos at(BlockPos stern, Direction facing, Piece p) {
        return stern.relative(facing, p.f).relative(facing.getClockWise(), p.s).above(p.y);
    }

    private static boolean free(BlockState there) {
        return there.isAir() || there.getFluidState().is(Fluids.WATER) && there.canBeReplaced()
            || there.is(Blocks.SEAGRASS) || there.is(Blocks.TALL_SEAGRASS) || there.is(Blocks.KELP) || there.is(Blocks.KELP_PLANT);
    }

    // the sea bed in shallow water (sand, gravel, dirt, clay, stone...): the hull below the waterline just sits in it
    private static boolean seabed(BlockState there) {
        return !there.hasBlockEntity() && (there.is(net.minecraft.tags.BlockTags.SAND) || there.is(net.minecraft.tags.BlockTags.DIRT)
            || there.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD) || there.is(Blocks.GRAVEL) || there.is(Blocks.CLAY)
            || there.is(Blocks.MUD) || there.is(Blocks.SANDSTONE));
    }

    // The first block in the way of a ferry at `stern` facing `facing`, or null if it fits: above the waterline only
    // air and water will do; below it the sea bed is fine too (nothing is ever replaced).
    public static @Nullable BlockPos blocker(ServerLevel level, BlockPos stern, Direction facing) {
        for (Piece p : design(facing)) {
            BlockPos pos = at(stern, facing, p);
            BlockState there = level.getBlockState(pos);
            if (!free(there) && !(p.y < 0 && seabed(there))) return pos;
        }
        return null;
    }

    // Near a dock: the nearest stern to `start` (its bow toward `facing`) where the ferry fits, sliding it further out
    // (up to 12 blocks) and sideways (up to 5 either way). Null if there's nowhere.
    public static @Nullable BlockPos findFit(ServerLevel level, BlockPos start, Direction facing) {
        BlockPos best = null;
        int bestCost = Integer.MAX_VALUE;
        for (int out = 0; out <= 12; out++) {
            for (int side = -5; side <= 5; side++) {
                int cost = out * 2 + Math.abs(side) * 3;
                if (cost >= bestCost) continue;
                BlockPos stern = start.relative(facing, out).relative(facing.getClockWise(), side);
                if (blocker(level, stern, facing) == null) {
                    best = stern;
                    bestCost = cost;
                }
            }
        }
        return best;
    }

    // its whole box (every piece, whether or not it's built)
    private static BoundingBox box(BlockPos stern, Direction facing) {
        List<BlockPos> spots = new ArrayList<>();
        for (Piece p : design(facing)) spots.add(at(stern, facing, p));
        return BoundingBox.encapsulatingPositions(spots).orElseThrow();
    }

    // Builds the ferry with its stern at `stern` (the sea's top water block level), the bow toward `facing`.
    // Returns its box, or null (nothing changed) if something's in the way (blocker).
    public static @Nullable BoundingBox build(ServerLevel level, BlockPos stern, Direction facing) {
        if (blocker(level, stern, facing) != null) return null;
        for (Piece p : design(facing)) {
            BlockPos pos = at(stern, facing, p);
            if (!free(level.getBlockState(pos))) continue;
            BlockState state = p.state;
            if (state.hasProperty(BlockStateProperties.WATERLOGGED)) state = state.setValue(BlockStateProperties.WATERLOGGED, false);
            level.setBlock(pos, state, Block.UPDATE_ALL);
        }
        return box(stern, facing);
    }

    // Takes a ferry away: every block of it still there goes back to water (at and below the waterline) or air.
    // Anything else (a dock, the sea bed, a player's blocks) stays. How many blocks went. Works on a ferry of either
    // design (the one more of whose blocks are there).
    public static int unbuild(ServerLevel level, BlockPos stern, Direction facing) {
        List<Piece> now = design(facing), old = designV1(facing);
        List<Piece> pieces = hits(level, stern, facing, old) > hits(level, stern, facing, now) ? old : now;
        int n = 0;
        for (Piece p : pieces) {
            BlockPos pos = at(stern, facing, p);
            if (!level.getBlockState(pos).is(p.state.getBlock())) continue;
            level.setBlock(pos, p.y <= 0 ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            n++;
        }
        return n;
    }

    private static int hits(ServerLevel level, BlockPos stern, Direction facing, List<Piece> pieces) {
        int hits = 0;
        for (Piece p : pieces) if (level.getBlockState(at(stern, facing, p)).is(p.state.getBlock())) hits++;
        return hits;
    }

    // The stern and facing of the ferry built in `box` (an island ferry only keeps its box): of the ways it could lie
    // (either design), the one whose blocks are most there. Null if none looks like a ferry.
    public record Placement(BlockPos stern, Direction facing) {
    }

    public static @Nullable Placement fromBox(ServerLevel level, BoundingBox box) {
        Placement best = null;
        int bestHits = 0;
        for (int version = 1; version <= 2; version++) for (Direction facing : Direction.Plane.HORIZONTAL) {
            List<Piece> pieces = version == 2 ? design(facing) : designV1(facing);
            List<BlockPos> spots = new ArrayList<>();
            for (Piece p : pieces) spots.add(at(BlockPos.ZERO, facing, p));
            BoundingBox rel = BoundingBox.encapsulatingPositions(spots).orElseThrow();
            if (rel.getXSpan() != box.getXSpan() || rel.getZSpan() != box.getZSpan() || rel.getYSpan() != box.getYSpan()) continue;
            BlockPos stern = new BlockPos(box.minX() - rel.minX(), box.minY() - rel.minY(), box.minZ() - rel.minZ());
            int hits = hits(level, stern, facing, pieces);
            if (hits > bestHits && hits * 2 > pieces.size()) {
                bestHits = hits;
                best = new Placement(stern, facing);
            }
        }
        return best;
    }

    // ── the mainland's hidden ferries ──

    // builds every mainland ferry that's still hidden (when the town's Best Friends with Friendsville, or `force`);
    // how many appeared
    public static int reveal(net.minecraft.server.MinecraftServer server, boolean force) {
        if (!force
            && OrderBoard.level(OrderBoard.get(server).filledTotal()) < Friendsville.FERRY_LEVEL) return 0;
        Friendsville data = Friendsville.get(server);
        int n = 0;
        for (Friendsville.Mooring m : data.moorings()) {
            if (m.built) continue;
            net.minecraft.resources.Identifier id = net.minecraft.resources.Identifier.tryParse(m.dim);
            ServerLevel level = id == null ? null : server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, id));
            if (level == null || !level.isLoaded(m.sternPos())) continue;
            BoundingBox box = build(level, m.sternPos(), m.direction());
            if (box == null) continue;
            data.built(m, box);
            n++;
            BlockPos s = m.sternPos();
            com.alexh.capitalism.core.Notices.broadcast(server, com.alexh.capitalism.core.Notices.Kind.FRIENDSVILLE, net.minecraft.network.chat.Component.literal("⛵ We're Best Friends with Friendsville! A ferry to the island has docked at "
                + s.getX() + ", " + s.getZ() + ". Right-click it to sail!").withStyle(net.minecraft.ChatFormatting.AQUA, net.minecraft.ChatFormatting.BOLD), false);
        }
        return n;
    }

    // When the town drops below Best Friends (an admin setting the count back): every docked mainland ferry is taken
    // down again (only its own blocks: back to water and air; anything in its barrels drops) and goes back to a hidden
    // mooring, to appear again at Best Friends. How many were hidden.
    public static int hide(net.minecraft.server.MinecraftServer server) {
        if (OrderBoard.level(OrderBoard.get(server).filledTotal()) >= Friendsville.FERRY_LEVEL) return 0;
        Friendsville data = Friendsville.get(server);
        int n = 0;
        for (Friendsville.Mooring m : data.moorings()) {
            if (!m.built) continue;
            net.minecraft.resources.Identifier id = net.minecraft.resources.Identifier.tryParse(m.dim);
            ServerLevel level = id == null ? null : server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, id));
            if (level == null) continue;
            BlockPos lo = BlockPos.of(m.lo), hi = BlockPos.of(m.hi);
            for (int cx = lo.getX() >> 4; cx <= hi.getX() >> 4; cx++) for (int cz = lo.getZ() >> 4; cz <= hi.getZ() >> 4; cz++) level.getChunk(cx, cz);
            unbuild(level, m.sternPos(), m.direction());
            data.unbuilt(m);
            n++;
        }
        return n;
    }

    // an admin's /admin npc ferry show: the ferries it docked stay up below Best Friends, till the server restarts
    public static boolean previewing;

    // Every 5 seconds the mainland ferries match the Friendship: at Best Friends the hidden ones dock (once their spot
    // is loaded); below it the docked ones hide again, however the count got there (a command, /admin world start, the
    // board's data reset by hand), unless an admin is previewing them
    @SubscribeEvent
    public static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 100 != 61) return;
        boolean open = OrderBoard.level(OrderBoard.get(event.getServer()).filledTotal()) >= Friendsville.FERRY_LEVEL;
        for (Friendsville.Mooring m : Friendsville.get(event.getServer()).moorings()) {
            if (open && !m.built) {
                reveal(event.getServer(), false);
                return;
            }
            if (!open && m.built && !previewing) {
                hide(event.getServer());
                return;
            }
        }
    }

    // a right-click on any block of a ferry: home from Friendsville, to it from the mainland
    @SubscribeEvent
    public static void onClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!Friendsville.in(player)) {
            if (Friendsville.get(player.level().getServer()).mooringAt(player.level().dimension().identifier().toString(), event.getPos()) == null) return;
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            if (event.getHand() != InteractionHand.MAIN_HAND) return;
            if (!Friendsville.visit(player, false)) player.sendOverlayMessage(net.minecraft.network.chat.Component.literal(
                "The ferry only sails for Friendsville's best friends. Keep filling their orders!"));
            return;
        }
        if (!Friendsville.get(player.level().getServer()).onFerry(event.getPos())) return;
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        player.level().playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.BELL_BLOCK, net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 0.8F);
        Friendsville.home(player);
    }
}
