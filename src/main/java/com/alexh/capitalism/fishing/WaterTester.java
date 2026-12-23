package com.alexh.capitalism.fishing;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.List;

// The Water Tester (Fishing.md > The Water Tester), sold by the Fisherman for about 2 gold (Shop tab, through
// NpcPricing): held in either hand, it reads the water you're looking at (or standing in) above the hotbar, twice a
// second: what kind of water it is (deep ocean, warm ocean, river, swamp...) and the weather and Blood Moon, the
// things the rare catches care about (RareCatch.Where).
@EventBusSubscriber(modid = Capitalism.MODID)
public final class WaterTester {

    // its fair price (nuggets) before NpcPricing: with the town NPC markup, about 2 gold
    public static final long FAIR = 7;

    private WaterTester() {
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 0) return;
        if (!player.getMainHandItem().is(ModItems.WATER_TESTER.get()) && !player.getOffhandItem().is(ModItems.WATER_TESTER.get())) return;
        ServerLevel level = player.level();
        BlockPos water = waterAt(player);
        if (water == null) {
            player.sendOverlayMessage(Component.literal("Water Tester: point it at some water").withStyle(ChatFormatting.GRAY));
            return;
        }
        player.sendOverlayMessage(Component.literal("Water Tester: ").withStyle(ChatFormatting.GRAY)
            .append(Component.literal(read(RareCatch.Where.at(level, water))).withStyle(ChatFormatting.AQUA)));
    }

    // the water block looked at (up to 12 blocks off), else the one they're standing in
    static BlockPos waterAt(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(12));
        BlockHitResult hit = player.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.WATER, player));
        if (hit.getType() == HitResult.Type.BLOCK && player.level().getFluidState(hit.getBlockPos()).is(FluidTags.WATER)) return hit.getBlockPos();
        if (player.isInWater()) return player.blockPosition();
        return null;
    }

    // "Deep Ocean · Thunderstorm", "Warm Ocean", "River", "Swamp · Blood Moon", "Pond or lake"...
    public static String read(RareCatch.Where where) {
        List<String> parts = new ArrayList<>();
        if (where.friendsville()) parts.add("Friendsville's sea");
        else if (where.warmOcean()) parts.add(where.deepOcean() ? "Deep Warm Ocean" : "Warm Ocean");
        else if (where.deepOcean()) parts.add("Deep Ocean");
        else if (where.ocean()) parts.add("Ocean");
        else if (where.river()) parts.add("River");
        else if (where.swamp()) parts.add("Swamp");
        else parts.add("Pond or lake");
        parts.add(where.day() ? "Day" : "Night");
        if (where.thunder()) parts.add("Thunderstorm");
        else if (where.raining()) parts.add("Rain");
        if (where.bloodMoon()) parts.add("Blood Moon");
        return String.join(" · ", parts);
    }
}
