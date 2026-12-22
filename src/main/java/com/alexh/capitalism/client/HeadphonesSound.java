package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModBlocks;
import com.alexh.capitalism.core.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

// Noise-Cancelling Headphones (designer/Headphones, Designer.md): while you wear them you hear no note blocks and no
// jukeboxes (vanilla plays both on the RECORDS channel: the data centers bang their racket out on them) and no Cooling
// Vents (decor/CoolingVentBlock: its sounds are known by the vent block they come from). Only for you: everyone else
// still hears it all. Putting them on also cuts off what's already playing.
@EventBusSubscriber(modid = Capitalism.MODID, value = Dist.CLIENT)
public final class HeadphonesSound {

    private static boolean wasWearing;

    private HeadphonesSound() {
    }

    public static boolean wearing() {
        var player = Minecraft.getInstance().player;
        return player != null && player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.NOISE_CANCELLING_HEADPHONES.get());
    }

    @SubscribeEvent
    public static void onPlaySound(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        if (sound == null || !wearing()) return;
        if (sound.getSource() == SoundSource.RECORDS || fromCoolingVent(sound)) event.setSound(null);
    }

    private static boolean fromCoolingVent(SoundInstance sound) {
        var level = Minecraft.getInstance().level;
        if (level == null || sound.getSource() != SoundSource.BLOCKS || sound.isRelative()) return false;
        return level.getBlockState(BlockPos.containing(sound.getX(), sound.getY(), sound.getZ())).is(ModBlocks.COOLING_VENT.get());
    }

    // the moment they go on: silence what's already playing (a jukebox's song)
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        boolean now = wearing();
        if (now && !wasWearing) Minecraft.getInstance().getSoundManager().stop(null, SoundSource.RECORDS);
        wasWearing = now;
    }
}
