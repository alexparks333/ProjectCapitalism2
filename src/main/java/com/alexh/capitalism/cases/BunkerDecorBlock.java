package com.alexh.capitalism.cases;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

// Grandpa Phoenix's bunker decorations (Cases.md): only for looks, nothing in them works.
//  - Dud TNT: looks exactly like TNT, never goes off (flint and steel, fire, redstone, explosions: nothing; it fizzles)
//  - Planted Bomb: a brick of plastic explosive on the floor with a keypad; it beeps and its red light blinks every
//    two seconds, forever. It never goes off either.
//  - Sandbags: a half-height wall of sandbags
//  - Explosive Barrel: a red drum with a flame warning
//  - Ammo Box: a little olive ammo can
// Placed and broken like his crates (cases/Bunker: an op in Creative). Textures by tools/make_bunker.ps1.
public class BunkerDecorBlock extends Block implements Bunker.Part {

    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    // the Planted Bomb's beep (ticks)
    public static final int BEEP_TICKS = 40;

    public enum Deco {
        DUD_TNT(Block.box(0, 0, 0, 16, 16, 16)),
        PLANTED_BOMB(Block.box(3, 0, 4, 13, 3, 12)),
        SANDBAGS(Block.box(0, 0, 0, 16, 8, 16)),
        EXPLOSIVE_BARREL(Block.box(2, 0, 2, 14, 16, 14)),
        AMMO_BOX(Block.box(3, 0, 5, 13, 7, 11));

        final VoxelShape shape;

        Deco(VoxelShape shape) {
            this.shape = shape;
        }
    }

    public final Deco deco;

    public BunkerDecorBlock(Deco deco, Properties properties) {
        super(properties);
        this.deco = deco;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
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
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = this.deco.shape;
        Direction facing = state.getValue(FACING);
        if (facing.getAxis() == Direction.Axis.X && shape.bounds().getXsize() != shape.bounds().getZsize()) {
            var b = shape.bounds();
            return Block.box(b.minZ * 16, b.minY * 16, b.minX * 16, b.maxZ * 16, b.maxY * 16, b.maxX * 16);
        }
        return shape;
    }

    // Dud TNT: light it and it only fizzles
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (this.deco == Deco.DUD_TNT && (stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE))) {
            if (level instanceof ServerLevel server) {
                server.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 1.4F);
                server.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 6, 0.2, 0.05, 0.2, 0.01);
                player.sendOverlayMessage(Component.literal("Pfft. It's a dud.").withStyle(ChatFormatting.GRAY));
            }
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    // the Planted Bomb's beep: starts when it's placed (or loaded) and goes on forever
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean movedByPiston) {
        if (this.deco == Deco.PLANTED_BOMB && !old.is(this)) level.scheduleTick(pos, this, BEEP_TICKS);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (this.deco != Deco.PLANTED_BOMB) return;
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.35F, 1.9F);
        level.sendParticles(new DustParticleOptions(0xFF2020, 0.6F), pos.getX() + 0.5, pos.getY() + 0.32, pos.getZ() + 0.5, 2, 0.02, 0.02, 0.02, 0.0);
        level.scheduleTick(pos, this, BEEP_TICKS);
    }
}
