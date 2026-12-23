package com.alexh.capitalism.datacenter;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

// The Water Pump (DataCenters.md): goes IN water (placed into a water source block; it stays waterlogged), and has ONE
// outlet, on top, for a Coolant Pipe. It's where a run of pipes gets its water: a rack is cooled while a run from its
// back reaches a pump that's in water (DataCenters.cooled).
// A small pool (9 water blocks or fewer, a 3x3, the pump's own counted) gets drunk dry: DRAIN_TICKS after the pump starts
// cooling a rack, the whole pool is gone at once (so it can't refill itself) and the pump runs dry. A lake, a river or
// the sea lasts for ever.
public class WaterPumpBlock extends Block implements SimpleWaterloggedBlock {

    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final VoxelShape SHAPE = Shapes.or(Block.box(1, 0, 1, 15, 11, 15), Block.box(4, 11, 4, 12, 13, 12), Block.box(5, 13, 5, 11, 16, 11));

    public WaterPumpBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATERLOGGED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    // only into water
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        FluidState fluid = context.getLevel().getFluidState(context.getClickedPos());
        if (fluid.getType() != Fluids.WATER) {
            if (context.getPlayer() instanceof ServerPlayer player) {
                player.sendOverlayMessage(Component.literal("A Water Pump goes in water: put it in a water source block").withStyle(ChatFormatting.RED));
            }
            return null;
        }
        return this.defaultBlockState().setValue(WATERLOGGED, true);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction toNeighbour,
                                     BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        if (state.getValue(WATERLOGGED)) ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return state;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean movedByPiston) {
        super.onPlace(state, level, pos, old, movedByPiston);
        if (!level.isClientSide() && state.getValue(WATERLOGGED)) level.scheduleTick(pos, this, CoolantPipeBlock.DRAIN_TICKS);
    }

    // every 30 seconds while it's in water: if it's cooling a rack and its pool is small, it drinks the pool dry
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(WATERLOGGED)) return;
        drinkIfSmall(level, pos);
        if (level.getBlockState(pos).getValue(WATERLOGGED)) level.scheduleTick(pos, this, CoolantPipeBlock.DRAIN_TICKS);
    }

    // (tests call this straight away) whether it drank its pool dry
    public static boolean drinkIfSmall(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof WaterPumpBlock) || !state.getValue(WATERLOGGED)) return false;
        BlockPos outlet = pos.above();
        if (!(level.getBlockState(outlet).getBlock() instanceof CoolantPipeBlock)) return false;
        if (DataCenters.network(level, outlet).racks() <= 0) return false;   // cooling nothing: drinks nothing
        var pool = CoolantPipeBlock.pool(level, pos, CoolantPipeBlock.SMALL_POOL + 1);
        if (pool.size() > CoolantPipeBlock.SMALL_POOL) return false;         // a lake: it lasts
        CoolantPipeBlock.drain(level, pool);
        return true;
    }
}
