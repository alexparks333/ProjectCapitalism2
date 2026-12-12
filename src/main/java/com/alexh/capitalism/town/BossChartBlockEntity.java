package com.alexh.capitalism.town;

import com.alexh.capitalism.core.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

// The Boss Chart's block (town/BossChartBlock): holds nothing; it's here so client/BossChartRenderer can draw the whole
// board's face from it.
public class BossChartBlockEntity extends BlockEntity {

    public BossChartBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BOSS_CHART.get(), pos, state);
    }
}
