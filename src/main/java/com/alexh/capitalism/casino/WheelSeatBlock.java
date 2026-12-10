package com.alexh.capitalism.casino;

import com.alexh.capitalism.decor.DecorSeat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

// A betting seat at the Big Wheel (Casino.md): a pedestal armchair in tufted leather and brass, with a little BETTING
// BOX on its left arm (a felt top with a coin slot). Right-click it: you sit, and
// the betting screen opens (client/WheelScreen). Sitting in it is the ONLY way to bet: nobody else can reach your bets
// (the gold's taken when you bet and winnings go straight to you). Right-click it again while you sit to open the
// screen again; sneak to stand up. It works with the nearest Big Wheel within 16 blocks. An admin places it (only an op
// in Creative places or breaks it, cases/Bunker).
public class WheelSeatBlock extends Block implements com.alexh.capitalism.cases.Bunker.Part {

    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape SHAPE = Shapes.or(Block.box(3, 0, 3, 13, 8, 13), Block.box(1.5, 8, 1.5, 14.5, 10.5, 14.5),
        Block.box(0, 10.5, 0, 16, 16, 16));   // (the arms, the back and the box: the same whichever way it faces)

    public WheelSeatBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    // it faces the way the placer looked (toward the wheel)
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection());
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
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        WheelBlockEntity wheel = WheelBlockEntity.near(level, pos);
        if (wheel == null) {
            sp.sendOverlayMessage(Component.literal("There's no Big Wheel near this seat.").withStyle(ChatFormatting.GRAY));
            return InteractionResult.SUCCESS;
        }
        boolean here = sp.getVehicle() instanceof DecorSeat seat && seat.seatBlock().equals(pos);
        if (!here) {
            Vec3 at = Vec3.atBottomCenterOf(pos).add(0.0, 0.62, 0.0);
            if (!DecorSeat.sit(level, pos, sp, at, state.getValue(FACING))) {
                sp.sendOverlayMessage(Component.literal("Someone's already sitting there.").withStyle(ChatFormatting.GRAY));
                return InteractionResult.SUCCESS;
            }
        }
        wheel.open(sp);
        return InteractionResult.SUCCESS;
    }
}
