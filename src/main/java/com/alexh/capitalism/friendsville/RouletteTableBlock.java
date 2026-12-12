package com.alexh.capitalism.friendsville;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

// A roulette table (Friendsville.md > The roulette table; friendsville/Roulette): 3 blocks wide, 2 long. Green felt
// on a wooden rail and legs, the wheel at the left end, the betting layout along the rest. Six blocks placed and broken
// together: PART 0-5 (dx -1..1 across, dz 0..1 away from whoever placed it); PART 1 is the main block, front middle,
// which draws the whole table (models/block/roulette_table.json); the others draw nothing. FACING points at the
// player who placed it. Admins place them from the creative tab; unbreakable but by an op in creative.
// Right-click any part: the table's screen (all six are one table).
public class RouletteTableBlock extends Block {

    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 5);
    public static final int MAIN = 1;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 15, 16);

    public RouletteTableBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, MAIN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    // where part `part` sits, for a table whose main block is `main`
    static BlockPos at(BlockPos main, Direction facing, int part) {
        int dx = part % 3 - 1, dz = part / 3;
        return main.relative(facing.getClockWise(), dx).relative(facing.getOpposite(), dz);
    }

    public static BlockPos main(BlockPos pos, BlockState state) {
        Direction facing = state.getValue(FACING);
        int part = state.getValue(PART);
        int dx = part % 3 - 1, dz = part / 3;
        return pos.relative(facing.getClockWise(), -dx).relative(facing.getOpposite(), -dz);
    }

    // Placed with its front middle where it's clicked; only if all six spots are free.
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        for (int part = 0; part < 6; part++) {
            BlockPos p = at(context.getClickedPos(), facing, part);
            if (!context.getLevel().getBlockState(p).canBeReplaced(context) || !context.getLevel().getWorldBorder().isWithinBounds(p)) return null;
        }
        return this.defaultBlockState().setValue(FACING, facing).setValue(PART, MAIN);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        Direction facing = state.getValue(FACING);
        for (int part = 0; part < 6; part++) {
            if (part != MAIN) level.setBlock(at(pos, facing, part), state.setValue(PART, part), Block.UPDATE_ALL);
        }
    }

    // When any part goes, the rest go with it.
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction toNeighbour,
                                     BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        BlockPos main = main(pos, state);
        Direction facing = state.getValue(FACING);
        for (int part = 0; part < 6; part++) {
            if (!at(main, facing, part).equals(neighbourPos)) continue;
            boolean ours = neighbourState.is(this) && neighbourState.getValue(FACING) == facing && neighbourState.getValue(PART) == part;
            if (!ours) return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, toNeighbour, neighbourPos, neighbourState, random);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp) Roulette.open(sp, main(pos, state));
        return InteractionResult.SUCCESS;
    }
}
