package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.network.CodCannonPacket;
import com.alexh.capitalism.town.OlMayorItems;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

// The Ol' Mayor's Cod Cannon in your hand (OlMayor.md, town/OlMayorItems.CodCannon), on the client:
//  - left-click fires it (the server's told: network/CodCannonPacket); it never breaks a block or swings at a mob
//  - the Reload key (R) reloads it
//  - aiming (holding right-click) zooms the view in (AIM_ZOOM); both arms raise it (ClientModEvents' arm pose)
//  - bottom middle, above the hotbar: "Loaded", "Empty: press R to reload", or "Reloading..." and a bar
@EventBusSubscriber(modid = Capitalism.MODID, value = Dist.CLIENT)
public final class CodCannonClient {

    public static final KeyMapping RELOAD = new KeyMapping("key.capitalism.reload", InputConstants.KEY_R, KeyMapping.Category.GAMEPLAY);
    public static final float AIM_ZOOM = 0.7F;

    private CodCannonClient() {
    }

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(RELOAD);
    }

    private static boolean holding(Minecraft mc) {
        return mc.player != null && mc.player.getMainHandItem().getItem() instanceof OlMayorItems.CodCannon;
    }

    // before the game handles its keys: a left-click with the cannon in hand is a shot (even while aiming, when the
    // game would otherwise drop the click)
    @SubscribeEvent
    public static void onTick(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        zoomO = zoom;
        float target = mc.player != null && OlMayorItems.CodCannon.aiming(mc.player) ? AIM_ZOOM : 1.0F;
        zoom += (target - zoom) * 0.5F;
        if (Math.abs(zoom - target) < 0.002F) zoom = target;
        boolean holding = holding(mc) && mc.gui.screen() == null;
        while (RELOAD.consumeClick()) {
            if (holding) ClientPacketDistributor.sendToServer(new CodCannonPacket(CodCannonPacket.RELOAD));
        }
        if (!holding) return;
        while (mc.options.keyAttack.consumeClick()) {
            ClientPacketDistributor.sendToServer(new CodCannonPacket(CodCannonPacket.FIRE));
        }
    }

    // holding left-click with it: no block breaking, no swing
    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isAttack() && holding(Minecraft.getInstance())) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    // the zoom, easing in and out (1 = none); straight on the camera's field of view, like the spyglass, so the "FOV
    // Effects" setting can't turn it off
    private static float zoom = 1.0F;
    private static float zoomO = 1.0F;

    @SubscribeEvent
    public static void onFov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.options.getCameraType().isFirstPerson()) return;
        float z = zoomO + (zoom - zoomO) * event.getPartialTick();
        if (z < 0.999F) event.setFOV(event.getFOV() * z);
    }

    // bottom middle, above the hotbar, hearts and action bar (out of the way of the shot), while it's in your hand
    public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!holding(mc) || mc.gui.hud.isHidden() || mc.gui.screen() != null || mc.level == null) return;
        ItemStack cannon = mc.player.getMainHandItem();
        int cx = g.guiWidth() / 2;
        int y = g.guiHeight() - 88;
        long done = OlMayorItems.CodCannon.reloadDone(cannon);
        if (done >= 0) {
            float left = Math.max(0.0F, (done - mc.level.getGameTime() - delta.getGameTimeDeltaPartialTick(false)) / OlMayorItems.CodCannon.RELOAD_TICKS);
            g.centeredText(mc.font, "Reloading...", cx, y, 0xFFE8C44A);
            int w = 60;
            int bx = cx - w / 2;
            int by = y + 11;
            g.fill(bx - 1, by - 1, bx + w + 1, by + 4, 0xC0000000);
            g.fill(bx, by, bx + Math.round(w * (1.0F - left)), by + 3, 0xFFE8C44A);
        } else if (OlMayorItems.CodCannon.loaded(cannon)) {
            g.centeredText(mc.font, "Loaded", cx, y + 6, 0xFF7FD06A);
        } else {
            g.centeredText(mc.font, "Empty: press " + RELOAD.getTranslatedKeyMessage().getString() + " to reload", cx, y + 6, 0xFFE05A4A);
        }
    }
}
