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

// A Card Table (Friendsville.md > The Card Game, The Card Tables): a round-legged dark oak table with a green felt
// top, or one of the themed tables (ThemedCardTableBlock). Shellby sells them and admins place them in his shop.
// Right-click it to play the trading card game (CardGame.table): a table an admin put by Shellby or a challenger in
// the Card Shop plays them; any other table is Player vs Player (two players right-click the same table). They all
// play the same; a themed table's game is played on its own mat (MATS: textures/gui/cards/mat_<id>.png, tools/make_card_mats.ps1).
public class CardTableBlock extends Block {

    // the mats by number (the game packet's CardGamePacket.MAT): 0 the classic play mat (board.png)
    public static final String[] MATS = {"", "cathedral", "turtle", "grotto", "moss_monster", "cottage", "adventure", "bumblebee"};

    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 12, 0, 16, 15, 16), Block.box(6, 2, 6, 10, 12, 10), Block.box(3, 0, 3, 13, 2, 13));

    // its mat (an index in MATS)
    public final int mat;

    public CardTableBlock(Properties properties) {
        this(properties, 0);
    }

    public CardTableBlock(Properties properties, int mat) {
        super(properties);
        this.mat = mat;
    }

    // the mat of the table at pos (0 if it isn't one: a challenger's game)
    public static int matAt(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof CardTableBlock t ? t.mat : 0;
    }

    // broken: whoever sat there gets up, and a game on it ends (nobody wins)
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        CardGame.tableGone(level, pos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp) CardGame.table(sp, pos);
        return InteractionResult.SUCCESS;
    }
}
