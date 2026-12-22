package com.alexh.capitalism.decor;

import com.alexh.capitalism.core.ModBlockEntities;
import com.alexh.capitalism.core.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

// The Cooling Vent (Decorations.md > Cooling Vent): the lore's data centers, built on land a Real Estate agent bought up
// in town, cover their roofs in these. It does NOTHING useful: it only pollutes.
//  - Smog: every vent, wherever it is (a client-side ticker, Vent), shoots a huge dirty puff (client/SmogParticle) up
//    every third of a second or so; the puffs hang 15-20 blocks up for half a minute, spreading and drifting downwind,
//    so a roof of vents builds a smog cloud over the block that shows from across town (the smog ignores the particle
//    distance limit).
//  - Up close (animateTick, the game's random nearby blocks): soot spitting out of the grille, and the racket: a low
//    machine hum, hisses of hot air, clanks in the ducts.
// Noise-Cancelling Headphones (designer/Headphones) mute it (client/HeadphonesSound knows its sounds by where they come from).
public class CoolingVentBlock extends Block implements EntityBlock {

    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 11, 16);
    // a vent puffs smog on about 1 tick in this many
    public static final int PUFF_EVERY = 7;

    public CoolingVentBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Vent(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() && type == ModBlockEntities.COOLING_VENT.get() ? (l, p, s, be) -> puff(l, p) : null;
    }

    private static void puff(Level level, BlockPos pos) {
        RandomSource random = level.getRandom();
        if (random.nextInt(PUFF_EVERY) != 0) return;
        level.addAlwaysVisibleParticle(ModParticles.SMOG.get(), true,
            pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.4, pos.getY() + 0.9, pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.4,
            (random.nextDouble() - 0.5) * 0.03, 0.24 + random.nextDouble() * 0.1, (random.nextDouble() - 0.5) * 0.03);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double x = pos.getX() + 0.5, y = pos.getY() + 0.75, z = pos.getZ() + 0.5;
        // soot spitting out of the grille
        for (int i = 0; i < 3; i++)
            level.addParticle(ParticleTypes.LARGE_SMOKE, x + (random.nextDouble() - 0.5) * 0.6, y, z + (random.nextDouble() - 0.5) * 0.6, 0, 0.12, 0);
        level.addParticle(ParticleTypes.SQUID_INK, x, y + 0.1, z, (random.nextDouble() - 0.5) * 0.05, 0.15, (random.nextDouble() - 0.5) * 0.05);

        // the racket: a low machine hum, a hiss of hot air, now and then a clank in the ducts
        if (random.nextInt(2) == 0)
            level.playLocalSound(x, y, z, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.9F, 0.5F + random.nextFloat() * 0.1F, false);
        if (random.nextInt(4) == 0)
            level.playLocalSound(x, y, z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.35F, 0.6F + random.nextFloat() * 0.3F, false);
        if (random.nextInt(10) == 0)
            level.playLocalSound(x, y, z, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.6F, 0.5F + random.nextFloat() * 0.2F, false);
    }

    // No data: only there so the vent can tick on the client (puff)
    public static class Vent extends BlockEntity {
        public Vent(BlockPos pos, BlockState state) {
            super(ModBlockEntities.COOLING_VENT.get(), pos, state);
        }
    }
}
