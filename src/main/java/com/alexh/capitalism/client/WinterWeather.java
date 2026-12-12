package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.calendar.Calendar;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

// Winter on this side (Calendar.md): once a tick, whether it's winter in the overworld you're in. While it is:
//  - mixin/BiomeWinterMixin draws whatever falls from the sky as snow, in every biome (the server makes it snow often in
//    winter: calendar/CalendarEvents);
//  - the world is frosted: client/WinterFrost lays snow over grass blocks and frost on the tips of leaves, and
//    mixin/ClientLevelFrostMixin gives grass, leaves and water a slight chill (ClientModEvents for spruce and birch);
//  - client/WinterAmbience: frosty breath and gusts of wind.
// When it turns winter (or stops being winter) the world you can see is redrawn once with the new colours.
@EventBusSubscriber(modid = Capitalism.MODID, value = Dist.CLIENT)
public final class WinterWeather {

    // frosty white-blue the colours fade towards, and how far each kind goes
    private static final int FROST_GRASS = 0xEEF4FA;
    private static final int FROST_LEAVES = 0xDCE8F0;
    private static final int FROST_WATER = 0xB4D6EA;
    // only a touch of chill: the snow itself is drawn over the blocks (WinterFrost), they keep their green
    public static final float GRASS = 0.15F;
    public static final float LEAVES = 0.12F;
    public static final float WATER = 0.3F;

    private static volatile boolean winter;
    private static Level lastLevel;

    private WinterWeather() {
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        boolean now = mc.level != null && mc.level.dimension() == Level.OVERWORLD && Calendar.date(mc.level).season() == Calendar.Season.WINTER;
        boolean changed = now != winter;
        winter = now;
        // the season turned with this level loaded: redraw what's on screen so the frost comes (or goes) everywhere
        if (changed && mc.level != null && mc.level == lastLevel) mc.levelExtractor.allChanged();
        lastLevel = mc.level;
    }

    // is it winter here? (any thread: chunks are drawn on worker threads)
    public static boolean winter() {
        return winter;
    }

    // should the sky's rain be drawn as snow now? (only asked on the render thread: the client's own drawing)
    public static boolean snowNow() {
        return winter && Minecraft.getInstance().isSameThread();
    }

    public static int frostGrass(int color) {
        return fade(color, FROST_GRASS, GRASS);
    }

    public static int frostLeaves(int color) {
        return fade(color, FROST_LEAVES, LEAVES);
    }

    public static int frostWater(int color) {
        return fade(color, FROST_WATER, WATER);
    }

    // fades an (A)RGB colour towards an RGB one, keeping its alpha
    private static int fade(int color, int to, float amount) {
        int r = mix((color >> 16) & 0xFF, (to >> 16) & 0xFF, amount);
        int g = mix((color >> 8) & 0xFF, (to >> 8) & 0xFF, amount);
        int b = mix(color & 0xFF, to & 0xFF, amount);
        return (color & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    private static int mix(int a, int b, float t) {
        return Math.round(a + (b - a) * t);
    }
}
