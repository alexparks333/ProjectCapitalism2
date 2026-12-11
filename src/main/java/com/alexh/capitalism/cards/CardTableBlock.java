package com.alexh.capitalism.cards;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

// A Card Table (Friendsville.md > The Card Game): a round-legged dark oak table with a green felt top. Shellby sells
// them and admins place them in his shop. Right-click it to play the trading card game against Shellby (CardGame).
public class CardTableBlock extends Block {

    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 12, 0, 16, 15, 16), Block.box(6, 2, 6, 10, 12, 10), Block.box(3, 0, 3, 13, 2, 13));

    public CardTableBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp) CardGame.start(sp, pos);
        return InteractionResult.SUCCESS;
    }
}
