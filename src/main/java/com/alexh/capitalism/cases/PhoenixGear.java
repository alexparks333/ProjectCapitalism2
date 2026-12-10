package com.alexh.capitalism.cases;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.back.Back;
import com.alexh.capitalism.core.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

// Phoenix Wings (Cases.md, a crate-only Rare Special, worn in the Back slot; drawn by client/WingsLayer). They DON'T
// let you fly: wearing them gives constant Slow Falling (topped up every second, no swirls; it wears off a couple of
// seconds after you take them off), and while you drift down they spread and flap.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class PhoenixGear {

    // how long each top-up lasts (ticks); topped up every REFRESH ticks
    static final int SLOW_FALL_TICKS = 60;
    private static final int REFRESH = 20;

    private PhoenixGear() {
    }

    public static boolean wearingWings(ServerPlayer player) {
        return Back.peek(player).is(ModItems.PHOENIX_WINGS.get());
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % REFRESH != 0) return;
        if (wearingWings(player)) slowFall(player);
    }

    static void slowFall(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SLOW_FALL_TICKS, 0, true, false, true));
    }
}
