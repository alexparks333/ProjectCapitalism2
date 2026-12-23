package com.alexh.capitalism.datacenter;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

// The Data Center Core (DataCenters.md): the brain in the middle of a data center. It counts the Server Racks round it
// (DataCenters.countRacks) and every player keeps their OWN gold in it, up to goldPerRack for each rack (8 gold a
// rack: 10 racks hold 80 gold each). Right-click: its screen (CoreMenu), to put gold in or take it out. The gold
// isn't in the block (DataCenterBank), but the core IS the data: destroy it and everyone's gold in it is gone ("ALL DATA
// WAS LOST", DataCenters.coreLost). Only its builder can break it, twice to be sure (DataCenters.onBreak).
// Two cores can't share racks: a core can't go within another's area (DataCenters.coreNear).
public class DataCenterCoreBlock extends Block {

    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

    public DataCenterCoreBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos other = DataCenters.coreNear(context.getLevel(), context.getClickedPos(), null);
        if (other != null) {
            if (context.getPlayer() instanceof ServerPlayer player) {
                player.sendOverlayMessage(Component.literal("Too close to another Data Center Core (at " + other.toShortString()
                    + "): they'd share racks").withStyle(ChatFormatting.RED));
            }
            return null;
        }
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    // remember who built it: only they can take it down (DataCenters.onBreak)
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.@Nullable LivingEntity by, net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (level instanceof net.minecraft.server.level.ServerLevel server && by instanceof ServerPlayer player) {
            DataCenterBank.get(server.getServer()).setBuilder(DataCenters.key(level, pos), player.getUUID());
        }
    }

    // gone (broken, or anything else): ALL DATA WAS LOST, everyone's gold in it goes with it
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        if (!level.getBlockState(pos).is(this)) DataCenters.coreLost(level, pos);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer serverPlayer) CoreMenu.open(serverPlayer, pos);
        return InteractionResult.CONSUME;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
