package com.alexh.capitalism.friendsville;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

// "Welcome To Friendsville" (Friendsville.md > The welcome sign): two carved tiki posts with leafy crowns holding a
// driftwood board under a strip of thatch, 3 blocks wide and 2 tall, from ONE block (its model reaches a block out
// either side: models/block/welcome_sign.json; textures tools/make_welcome_sign.ps1). The front faces whoever placed
// it ("WELCOME TO FRIENDSVILLE"); the back says "COME BACK SOON!". Decoration: anyone can place it (creative tab),
// it breaks like wood and drops itself. Only the middle block is solid (the board over head height); the outline
// shows the whole sign.
public class WelcomeSignBlock extends Block {

    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape OUTLINE_NS = Shapes.box(-15 / 16.0, 0, 6 / 16.0, 31 / 16.0, 2, 10 / 16.0);
    private static final VoxelShape OUTLINE_EW = Shapes.box(6 / 16.0, 0, -15 / 16.0, 10 / 16.0, 2, 31 / 16.0);
    private static final VoxelShape SOLID_NS = Block.box(0, 15, 7.5, 16, 16, 9.5);
    private static final VoxelShape SOLID_EW = Block.box(6.5, 15, 0, 8.5, 16, 16);

    public WelcomeSignBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    private static boolean northSouth(BlockState state) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return northSouth(state) ? OUTLINE_NS : OUTLINE_EW;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return northSouth(state) ? SOLID_NS : SOLID_EW;
    }
}
