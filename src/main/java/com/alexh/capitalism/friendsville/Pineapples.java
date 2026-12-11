package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModItems;
import com.alexh.capitalism.orders.Friendsville;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

// Pineapples (Friendsville.md > Pineapples): Friendsville's palms (jungle leaves there, whoever planted them) drop
// them. Every 20 seconds, near each player on the island, a few palm tops are shaken by the sea breeze and now and then
// one lets a Pineapple fall (with a thump), never more than a few lying about at once. Breaking palm leaves there
// gives one a quarter of the time. Pineapples juice into Pineapple Juice (the Juicer), for the Bartenders' tiki drinks.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class Pineapples {

    static final int EVERY = 400;
    static final int TRIES = 6;
    static final float FALL = 0.35F;
    static final int MAX_LYING = 4;
    static final float FROM_LEAVES = 0.25F;

    private Pineapples() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY != 13) return;
        ServerLevel level = Friendsville.level(event.getServer());
        if (level == null) return;
        RandomSource random = level.getRandom();
        for (ServerPlayer player : level.players()) {
            BlockPos at = player.blockPosition();
            if (level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(24), e -> e.getItem().is(ModItems.PINEAPPLE.get())).size() >= MAX_LYING) continue;
            for (int i = 0; i < TRIES; i++) {
                int x = at.getX() + random.nextInt(41) - 20, z = at.getZ() + random.nextInt(41) - 20;
                if (!level.isLoaded(new BlockPos(x, 0, z))) continue;
                BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
                if (!level.getBlockState(top).is(Blocks.JUNGLE_LEAVES) || random.nextFloat() >= FALL) continue;
                BlockPos under = top.below();
                while (under.getY() > top.getY() - 4 && !level.getBlockState(under).isAir()) under = under.below();
                ItemEntity fruit = new ItemEntity(level, x + 0.5, under.getY() + 0.5, z + 0.5, new ItemStack(ModItems.PINEAPPLE.get()));
                fruit.setDeltaMovement(0, -0.1, 0);
                level.addFreshEntity(fruit);
                level.playSound(null, under, SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.BLOCKS, 0.8F, 0.7F);
                break;
            }
        }
    }

    @SubscribeEvent
    public static void onBlockDrops(BlockDropsEvent event) {
        if (event.getLevel().dimension() != Friendsville.KEY || !event.getState().is(Blocks.JUNGLE_LEAVES)) return;
        if (event.getLevel().getRandom().nextFloat() >= FROM_LEAVES) return;
        BlockPos p = event.getPos();
        event.getDrops().add(new ItemEntity(event.getLevel(), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, new ItemStack(ModItems.PINEAPPLE.get())));
    }
}
