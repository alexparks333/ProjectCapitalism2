package com.alexh.capitalism.datacenter;

import com.alexh.capitalism.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

// The Coolant Pipe (DataCenters.md): joins up like pipes in games: to the pipes next to it, to the coolant port on the
// back of a Server Rack's BOTTOM half, and to the top of a Water Pump (WaterPumpBlock: the only way water gets in).
// It looks like a glass tube between copper ends: a glass joint in the middle, a copper flange where each arm meets the
// next thing, glass between. While its run reaches a pump in water, water flows through the glass (FILLED, kept up to
// date along the whole run by refresh). A rack only counts round a core while a run from its back reaches a pump in water
// (DataCenters.cooled).
public class CoolantPipeBlock extends Block {

    public static final Map<Direction, BooleanProperty> SIDES = new EnumMap<>(Map.of(
        Direction.NORTH, BlockStateProperties.NORTH, Direction.EAST, BlockStateProperties.EAST,
        Direction.SOUTH, BlockStateProperties.SOUTH, Direction.WEST, BlockStateProperties.WEST,
        Direction.UP, BlockStateProperties.UP, Direction.DOWN, BlockStateProperties.DOWN));
    // water flowing through it (the run reaches a pump in water)
    public static final BooleanProperty FILLED = BooleanProperty.create("filled");
    // each arm with water running through it (all of them in a run with water, except the arm into a rack its pumps can't water: DataCenters.Scan.wetArms)
    public static final Map<Direction, BooleanProperty> WET = new EnumMap<>(Map.of(
        Direction.NORTH, BooleanProperty.create("wet_north"), Direction.EAST, BooleanProperty.create("wet_east"),
        Direction.SOUTH, BooleanProperty.create("wet_south"), Direction.WEST, BooleanProperty.create("wet_west"),
        Direction.UP, BooleanProperty.create("wet_up"), Direction.DOWN, BooleanProperty.create("wet_down")));
    // the biggest pool a pump drinks dry (a 3x3)
    public static final int SMALL_POOL = 9;
    // how long a pump takes to drink a small pool dry (30 seconds)
    public static final int DRAIN_TICKS = 600;

    private static final VoxelShape CORE = Block.box(5, 5, 5, 11, 11, 11);
    private static final Map<Direction, VoxelShape> ARMS = new EnumMap<>(Map.of(
        Direction.NORTH, Block.box(5, 5, 0, 11, 11, 5), Direction.SOUTH, Block.box(5, 5, 11, 11, 11, 16),
        Direction.WEST, Block.box(0, 5, 5, 5, 11, 11), Direction.EAST, Block.box(11, 5, 5, 16, 11, 11),
        Direction.DOWN, Block.box(5, 0, 5, 11, 5, 11), Direction.UP, Block.box(5, 11, 5, 11, 16, 11)));
    private static final VoxelShape[] SHAPES = new VoxelShape[64];

    static {
        for (int mask = 0; mask < 64; mask++) {
            VoxelShape shape = CORE;
            for (Direction d : Direction.values()) if ((mask & (1 << d.ordinal())) != 0) shape = Shapes.or(shape, ARMS.get(d));
            SHAPES[mask] = shape;
        }
    }

    public CoolantPipeBlock(Properties properties) {
        super(properties);
        BlockState state = this.stateDefinition.any().setValue(FILLED, false);
        for (BooleanProperty p : SIDES.values()) state = state.setValue(p, false);
        for (BooleanProperty p : WET.values()) state = state.setValue(p, false);
        this.registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        SIDES.values().forEach(builder::add);
        builder.add(FILLED);
        WET.values().forEach(builder::add);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int mask = 0;
        for (Direction d : Direction.values()) if (state.getValue(SIDES.get(d))) mask |= 1 << d.ordinal();
        return SHAPES[mask];
    }

    // ── joining up ──

    // water a pump can draw: a water source block, or anything waterlogged
    public static boolean isWaterSource(BlockState state) {
        return state.getFluidState().isSource() && state.getFluidState().is(FluidTags.WATER);
    }

    // a Server Rack's BOTTOM half whose back is the side facing a pipe at pos.relative(dir.getOpposite()): the rack
    // faces `dir` (its lights point away from the pipe)
    public static boolean rackBackFaces(BlockState rack, Direction dir) {
        return rack.is(ModBlocks.SERVER_RACK.get()) && rack.getValue(ServerRackBlock.HALF) == DoubleBlockHalf.LOWER
            && dir.getAxis().isHorizontal() && rack.getValue(ServerRackBlock.FACING) == dir;
    }

    // a Water Pump right below (its one outlet is on top)
    public static boolean pumpBelow(BlockState neighbour, Direction dir) {
        return dir == Direction.DOWN && neighbour.getBlock() instanceof WaterPumpBlock;
    }

    static boolean joins(BlockState neighbour, Direction dir) {
        return neighbour.getBlock() instanceof CoolantPipeBlock || pumpBelow(neighbour, dir) || rackBackFaces(neighbour, dir);
    }

    private BlockState joined(LevelReader level, BlockPos pos, BlockState state) {
        for (Direction d : Direction.values()) state = state.setValue(SIDES.get(d), joins(level.getBlockState(pos.relative(d)), d));
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.joined(context.getLevel(), context.getClickedPos(), this.defaultBlockState());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction toNeighbour,
                                     BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        // something next to it changed: the run's water is worked out again in a moment
        ticks.scheduleTick(pos, this, 2);
        return state.setValue(SIDES.get(toNeighbour), joins(neighbour, toNeighbour));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean movedByPiston) {
        super.onPlace(state, level, pos, old, movedByPiston);
        if (!level.isClientSide() && !old.is(this)) level.scheduleTick(pos, this, 2);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        refresh(level, pos);
    }

    // Water flows through the whole run while it reaches a pump in water, and drains out of it when it doesn't
    public static void refresh(Level level, BlockPos pos) {
        if (!(level.getBlockState(pos).getBlock() instanceof CoolantPipeBlock)) return;
        DataCenters.Scan scan = DataCenters.scan(level, pos);
        for (BlockPos p : scan.pipes()) {
            BlockState s = level.getBlockState(p);
            if (!(s.getBlock() instanceof CoolantPipeBlock)) continue;
            BlockState now = s.setValue(FILLED, scan.wetPipes().contains(p));
            Set<Direction> arms = scan.armsOf(p);
            for (Direction d : Direction.values()) now = now.setValue(WET.get(d), arms.contains(d));
            // (clients only and the shape known: no chain of updates down the run)
            if (now != s) level.setBlock(p, now, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        // each rack plugged into the run: green light when the water reaches it (its pumps not already watering 5
        // racks each), red when it doesn't; and its front's lights red and blinking when it's hot
        for (BlockPos rack : scan.allRacks()) ServerRackBlock.look(level, rack, scan.cooledRacks().contains(rack));
    }

    // ── pools ──

    // the water source blocks (and waterlogged blocks) joined to `start` (up to `limit`: past that it's big enough)
    public static Set<BlockPos> pool(BlockGetter level, BlockPos start, int limit) {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty() && seen.size() <= limit) {
            BlockPos at = queue.poll();
            for (Direction d : Direction.values()) {
                BlockPos next = at.relative(d);
                if (seen.contains(next)) continue;
                if (level instanceof Level loaded && !loaded.isLoaded(next)) continue;
                if (!isWaterSource(level.getBlockState(next))) continue;
                seen.add(next);
                queue.add(next);
                if (seen.size() > limit) break;
            }
        }
        return seen;
    }

    // the whole pool, gone at once (so the rest can't fill it back in): water blocks to air, waterlogged blocks dried
    static void drain(ServerLevel level, Set<BlockPos> pool) {
        for (BlockPos at : pool) {
            BlockState s = level.getBlockState(at);
            if (s.hasProperty(BlockStateProperties.WATERLOGGED)) level.setBlock(at, s.setValue(BlockStateProperties.WATERLOGGED, false), Block.UPDATE_ALL);
            else level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        BlockPos first = pool.iterator().next();
        level.playSound(null, first, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0F, 0.7F);
        for (BlockPos at : pool) {
            level.sendParticles(ParticleTypes.SPLASH, at.getX() + 0.5, at.getY() + 0.3, at.getZ() + 0.5, 6, 0.3, 0.1, 0.3, 0.0);
            level.sendParticles(ParticleTypes.CLOUD, at.getX() + 0.5, at.getY() + 0.3, at.getZ() + 0.5, 1, 0.2, 0.1, 0.2, 0.01);
        }
    }
}
