package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModBlocks;
import com.alexh.capitalism.core.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import java.util.concurrent.CompletableFuture;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

// Noise-Cancelling Headphones (designer/Headphones, Designer.md): while you wear them you hear no note blocks and no
// jukeboxes (vanilla plays both on the RECORDS channel: the data centers bang their racket out on them) and no Cooling
// Vents or data center Server Racks' beeps (decor/CoolingVentBlock, datacenter/ServerRackBlock: their sounds are known by the block they come from). Only for you: everyone else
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
        if (sound.getSource() == SoundSource.RECORDS || fromNoisyBlock(sound)) {
            event.setSound(null);
            return;
        }
        if (!muffles(sound)) return;
        event.setSound(sound instanceof TickableSoundInstance tickable ? new MuffledTickable(tickable) : new Muffled(sound));
    }

    // The price of wearing them: everything else comes through quiet and dull, like your ears are stuffed. Music, menu
    // clicks and voice chat stay as they are (the music player also keeps hold of its sound to know when it ends, so a
    // wrapped copy would make it start over and over).
    static final float VOLUME = 0.3F;
    static final float PITCH = 0.88F;

    static boolean muffles(SoundInstance sound) {
        SoundSource source = sound.getSource();
        return source != SoundSource.MUSIC && source != SoundSource.UI && source != SoundSource.VOICE
            && source != SoundSource.MASTER && !(sound instanceof Muffled) && !(sound instanceof MuffledTickable);
    }

    // a sound played as it is, only quieter and a little lower
    private static class Muffled implements SoundInstance {
        final SoundInstance inner;

        Muffled(SoundInstance inner) {
            this.inner = inner;
        }

        @Override public Identifier getIdentifier() { return inner.getIdentifier(); }
        @Override public @Nullable WeighedSoundEvents getOrResolve(SoundManager manager) { return inner.getOrResolve(manager); }
        @Override public @Nullable Sound getSound() { return inner.getSound(); }
        @Override public @Nullable WeighedSoundEvents getSoundEvent() { return inner.getSoundEvent(); }
        @Override public SoundSource getSource() { return inner.getSource(); }
        @Override public boolean isLooping() { return inner.isLooping(); }
        @Override public boolean isRelative() { return inner.isRelative(); }
        @Override public int getDelay() { return inner.getDelay(); }
        @Override public float getVolume() { return inner.getVolume() * VOLUME; }
        @Override public float getPitch() { return inner.getPitch() * PITCH; }
        @Override public double getX() { return inner.getX(); }
        @Override public double getY() { return inner.getY(); }
        @Override public double getZ() { return inner.getZ(); }
        @Override public Attenuation getAttenuation() { return inner.getAttenuation(); }
        @Override public boolean canStartSilent() { return inner.canStartSilent(); }
        @Override public boolean canPlaySound() { return inner.canPlaySound(); }
        @Override public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers, Sound sound, boolean looping) {
            return inner.getStream(buffers, sound, looping);
        }
    }

    // a moving or fading sound (a minecart, bees, the underwater hum): still moves and stops by itself
    private static final class MuffledTickable extends Muffled implements TickableSoundInstance {
        MuffledTickable(TickableSoundInstance inner) {
            super(inner);
        }

        @Override public boolean isStopped() { return ((TickableSoundInstance) inner).isStopped(); }
        @Override public void tick() { ((TickableSoundInstance) inner).tick(); }
    }

    private static boolean fromNoisyBlock(SoundInstance sound) {
        var level = Minecraft.getInstance().level;
        if (level == null || sound.getSource() != SoundSource.BLOCKS || sound.isRelative()) return false;
        var state = level.getBlockState(BlockPos.containing(sound.getX(), sound.getY(), sound.getZ()));
        return state.is(ModBlocks.COOLING_VENT.get()) || state.is(ModBlocks.SERVER_RACK.get());
    }

    // the moment they go on: silence what's already playing (a jukebox's song)
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        boolean now = wearing();
        if (now && !wasWearing) Minecraft.getInstance().getSoundManager().stop(null, SoundSource.RECORDS);
        wasWearing = now;
    }
}
