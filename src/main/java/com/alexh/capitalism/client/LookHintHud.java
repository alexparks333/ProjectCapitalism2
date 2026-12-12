package com.alexh.capitalism.client;

import com.alexh.capitalism.network.LookHintPacket;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

// A short line, small, just above the hotbar (network/LookHintPacket): whose chest or table you're looking at, and
// "Locked - owned by ..." (economy/ContainerLocks). Smaller than the action bar so it doesn't shout.
public final class LookHintHud {

    private static final float SCALE = 0.6F;
    private static String text = "";
    private static int color = 0xFFFFFFFF;
    private static long until = 0;

    private LookHintHud() {
    }

    public static void receive(LookHintPacket packet) {
        text = packet.text();
        color = 0xFF000000 | packet.color();
        until = System.currentTimeMillis() + packet.ticks() * 50L;
    }

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        long left = until - System.currentTimeMillis();
        if (left <= 0 || text.isEmpty() || mc.player == null) return;
        // fades out over its last quarter second
        int alpha = (int) (255 * Math.min(1.0, left / 250.0));
        if (alpha < 8) return;
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        float cx = w / 2F, y = h - 62;
        graphics.pose().pushMatrix();
        graphics.pose().translate(cx, y);
        graphics.pose().scale(SCALE, SCALE);
        graphics.text(mc.font, text, -mc.font.width(text) / 2, 0, (alpha << 24) | (color & 0xFFFFFF), true);
        graphics.pose().popMatrix();
    }
}
