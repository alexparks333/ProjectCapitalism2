package com.alexh.capitalism.weaponsmith;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

// A smith's crafting table (Weaponsmith / Toolsmith / Armorsmith Crafting Table: SmithCraftingMenu). Only its smith opens
// it (JobEvents). Built to stay where it's put: it takes almost as long as Obsidian to break (an iron pickaxe will do)
// and drops nothing (no loot table), so a smith can't carry one round to people's houses or the mines. Its lava tank
// (SmithTableBlockEntity) goes with it.
public class SmithCraftingTableBlock extends BaseEntityBlock {

    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    private final SmithTable kind;

    public SmithCraftingTableBlock(SmithTable kind, Properties properties) {
        super(properties);
        this.kind = kind;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public SmithTable kind() {
        return this.kind;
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

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SmithTableBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide()) {
            SmithTableBlockEntity tank;
            if (level.getBlockEntity(pos) instanceof SmithTableBlockEntity existing) {
                tank = existing;
            } else {
                tank = new SmithTableBlockEntity(pos, state);
                level.setBlockEntity(tank);
            }
            player.openMenu(new SimpleMenuProvider(
                (id, inventory, who) -> new SmithCraftingMenu(this.kind, id, inventory, ContainerLevelAccess.create(level, pos), tank),
                Component.literal(this.kind.craftingTitle())));
        }
        return InteractionResult.SUCCESS;
    }
}
