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
// and you sail home (Friendsville.home). 23 long, 9 wide: a dark oak hull with a spruce stripe, a planked deck with
// fence rails, a stern cabin with windows, lanterns and a ship's wheel, two masts with white sails and a red pennant,
// a bowsprit, and a little anchor. Only built where everything is air or water (it never replaces anything).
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

    private static List<Piece> design(Direction facing) {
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
            int w = half(f);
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
    // Anything else (a dock, the sea bed, a player's blocks) stays. How many blocks went.
    public static int unbuild(ServerLevel level, BlockPos stern, Direction facing) {
        int n = 0;
        for (Piece p : design(facing)) {
            BlockPos pos = at(stern, facing, p);
            if (!level.getBlockState(pos).is(p.state.getBlock())) continue;
            level.setBlock(pos, p.y <= 0 ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            n++;
        }
        return n;
    }

    // The stern and facing of the ferry built in `box` (an island ferry only keeps its box): of the ways it could lie,
    // the one whose blocks are most there. Null if none looks like a ferry.
    public record Placement(BlockPos stern, Direction facing) {
    }

    public static @Nullable Placement fromBox(ServerLevel level, BoundingBox box) {
        Placement best = null;
        int bestHits = 0;
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BoundingBox rel = box(BlockPos.ZERO, facing);
            if (rel.getXSpan() != box.getXSpan() || rel.getZSpan() != box.getZSpan() || rel.getYSpan() != box.getYSpan()) continue;
            BlockPos stern = new BlockPos(box.minX() - rel.minX(), box.minY() - rel.minY(), box.minZ() - rel.minZ());
            int hits = 0, all = 0;
            for (Piece p : design(facing)) {
                all++;
                if (level.getBlockState(at(stern, facing, p)).is(p.state.getBlock())) hits++;
            }
            if (hits > bestHits && hits * 2 > all) {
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
            server.getPlayerList().broadcastSystemMessage(net.minecraft.network.chat.Component.literal("⛵ We're Best Friends with Friendsville! A ferry to the island has docked at "
                + s.getX() + ", " + s.getZ() + ". Right-click it to sail!").withStyle(net.minecraft.ChatFormatting.AQUA, net.minecraft.ChatFormatting.BOLD), false);
        }
        return n;
    }

    @SubscribeEvent
    public static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 100 != 61) return;
        for (Friendsville.Mooring m : Friendsville.get(event.getServer()).moorings()) {
            if (!m.built) {
                reveal(event.getServer(), false);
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
