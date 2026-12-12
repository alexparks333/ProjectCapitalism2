package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModItems;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

// The Crab Eyes (the Sand Crab's trophy, Friendsville.md > The Sand Crab): worn in the head slot, night vision for as
// long as they're on. Topped up every second, long enough that it never starts its flickering; taken off, it goes.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class CrabEyes {

    // 20 seconds, topped up below 15: night vision flickers in its last 10 seconds (200 ticks), so it never gets there
    static final int TICKS = 400, TOP_UP = 300;

    private CrabEyes() {
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        Player p = event.getEntity();
        if (p.level().isClientSide() || p.tickCount % 20 != 0) return;
        boolean worn = p.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.CRAB_EYES.get());
        MobEffectInstance now = p.getEffect(MobEffects.NIGHT_VISION);
        if (worn) {
            if (now == null || now.getDuration() < TOP_UP && now.isAmbient()) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, TICKS, 0, true, false, true));
        } else if (now != null && now.isAmbient() && now.getDuration() <= TICKS) {
            // (only the one the eyes gave: ambient and short; a potion's is left alone)
            p.removeEffect(MobEffects.NIGHT_VISION);
        }
    }
}
