package com.alexh.capitalism.player;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.CapitalismConfig;
import com.alexh.capitalism.core.ModAttachments;
import com.alexh.capitalism.network.ThirstSyncPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

// Drinking straight from water with an empty hand, and salt water.
//  - Right-click a fresh water source with an empty hand to take a sip (config waterSipRestore). A LONE source (fewer
//    than 2 sources beside it: a bucket poured out, not endless water) is used up by the sip.
//  - Unpurified water (sips and plain water bottles) has a chance to give Hunger (config rawWaterSick*).
//    It also lowers your Water Purity (see WaterPurity).
//  - Salt water = water in an ocean or beach biome. You can't drink it or fill a glass bottle from it.
//    (Buckets still work, so it can be taken to the Purification Table.)
@EventBusSubscriber(modid = Capitalism.MODID)
public final class WaterDrinking {

    private static final int SIP_COOLDOWN_TICKS = 20;

    private WaterDrinking() {
    }

    // Minecraft has no salt water, so the biome decides: oceans (deep, warm, frozen...) and beaches are salty.
    // Rivers, lakes, ponds and swamps are fresh.
    public static boolean isSaltWater(Level level, BlockPos pos) {
        var biome = level.getBiome(pos);
        return biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_BEACH);
    }

    // The water source the player is looking at, within reach, or null. Never with their head underwater: then the
    // water's all round them, and a right-click is for the chest or door they're looking at.
    public static @Nullable BlockPos lookedAtWater(Player player) {
        if (player.isEyeInFluid(FluidTags.WATER)) return null;
        double reach = player.blockInteractionRange();
        Vec3 from = player.getEyePosition();
        Vec3 to = from.add(player.getViewVector(1f).scale(reach));
        BlockHitResult hit = player.level().clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, player));
        if (hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos pos = hit.getBlockPos();
        return player.level().getFluidState(pos).is(FluidTags.WATER) ? pos : null;
    }

    // Called from DrinkWaterPacket.
    public static void drinkFromSource(ServerPlayer player) {
        if (!player.getMainHandItem().isEmpty() || player.isSpectator()) return;
        BlockPos pos = lookedAtWater(player);
        if (pos == null) return;
        if (isSaltWater(player.level(), pos)) {
            player.sendOverlayMessage(Component.literal("That's salt water! You can't drink it."));
            return;
        }

        ThirstData data = player.getData(ModAttachments.THIRST.get());
        if (data.getThirstInt() >= data.thirstCap && !player.isCreative()) return;
        if (player.tickCount - data.lastSipTick < SIP_COOLDOWN_TICKS && data.lastSipTick <= player.tickCount) return;
        data.lastSipTick = player.tickCount;

        float sip = (float) CapitalismConfig.WATER_SIP_RESTORE.get().doubleValue();
        data.restore(sip);
        data.setPurity(WaterPurity.afterDrink(data.getPurity(), sip, WaterPurity.Source.RAW));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 0.5f, 0.9f + player.getRandom().nextFloat() * 0.2f);
        // a lone source (a bucket poured out somewhere: not endless water) is used up by the sip
        if (!player.isCreative() && lone(player.level(), pos)) useUp(player.level(), pos);
        maybeGetSick(player);
        PacketDistributor.sendToPlayer(player, ThirstSyncPacket.of(data, player));
    }

    // A water source that isn't endless: fewer than 2 other sources beside it (Minecraft's own rule for when water
    // refills itself). Rivers, lakes, the sea and a 2x2 pool are endless; one bucket poured into a hole isn't.
    public static boolean lone(Level level, BlockPos pos) {
        int sources = 0;
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var fluid = level.getFluidState(pos.relative(d));
            if (fluid.is(FluidTags.WATER) && fluid.isSource()) sources++;
        }
        return sources < 2;
    }

    // Drunk dry: the water block goes, or a waterlogged block dries out
    private static void useUp(Level level, BlockPos pos) {
        var state = level.getBlockState(pos);
        if (state.is(net.minecraft.world.level.block.Blocks.WATER)) {
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
        } else if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED)) {
            level.setBlock(pos, state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, false), net.minecraft.world.level.block.Block.UPDATE_ALL);
        }
    }

    // Unpurified water: a chance of Hunger for a while.
    public static void maybeGetSick(ServerPlayer player) {
        if (player.getRandom().nextFloat() < CapitalismConfig.RAW_WATER_SICK_CHANCE.get()) {
            player.addEffect(new MobEffectInstance(MobEffects.HUNGER, CapitalismConfig.RAW_WATER_SICK_TICKS.get(), 0));
        }
    }

    // No filling glass bottles from the ocean. And a bottle filled from a LONE source uses it up (right after the bottle
    // fills), like a sip does.
    @SubscribeEvent
    public static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (!event.getItemStack().is(Items.GLASS_BOTTLE)) return;
        Player player = event.getEntity();
        BlockPos pos = lookedAtWater(player);
        if (pos == null) return;
        if (!isSaltWater(player.level(), pos)) {
            if (player instanceof ServerPlayer sp && !sp.isCreative() && lone(sp.level(), pos)) {
                BlockPos at = pos.immutable();
                sp.level().getServer().execute(() -> useUp(sp.level(), at));
            }
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendOverlayMessage(Component.literal("That's salt water! Purify a bucket of it instead."));
        }
    }
}
