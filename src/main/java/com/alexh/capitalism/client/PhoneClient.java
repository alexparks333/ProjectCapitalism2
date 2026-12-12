package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.phone.Phone;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

// The phone on the client (Phone.md): the Phone key (P), the Phone tab on the inventory, and the little card at the
// top of the screen while a call rings in or is on ("â Sam is calling: press P", "â On a call with Sam 1:23").
@EventBusSubscriber(modid = Capitalism.MODID, value = Dist.CLIENT)
public final class PhoneClient {

    public static final KeyMapping KEY = new KeyMapping("key.capitalism.phone", InputConstants.KEY_P, KeyMapping.Category.MISC);

    // the "set up voice chat" chat line was shown this session
    private static boolean nudged;

    private PhoneClient() {
    }

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(KEY);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!keysChecked && mc.options != null) moveToP(mc);
        VoiceSettings.tick(mc);
        // once a session: voice chat is installed but was never set up → point at the phone's Settings
        if (!nudged && mc.player != null && VoiceSettings.status() == VoiceSettings.Status.NEEDS_SETUP) {
            nudged = true;
            mc.player.sendSystemMessage(net.minecraft.network.chat.Component.literal("☎ Voice chat isn't set up yet: open your Phone (" + KEY.getTranslatedKeyMessage().getString() + ") > Settings > Set up voice chat.")
                .withStyle(net.minecraft.ChatFormatting.YELLOW));
        }
        while (KEY.consumeClick()) {
            if (mc.player != null && mc.gui.screen() == null) PhoneScreen.open(false);
        }
    }

    // Simple Voice Chat's V key opens its little "Voice Chat" panel: everything on it is in the phone's Settings, so it
    // never opens (V does nothing; the phone is P). Phone.md > Settings
    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening event) {
        if (VoiceSettings.isVoicePanel(event.getNewScreen())) event.setCanceled(true);
    }

    // Once per game folder: the phone key used to be K and vanilla's Social Interactions sits on P. Move a phone key
    // still on K to P, and take P off Social Interactions so the two don't fight (players can bind it again in
    // Controls). A marker file means it never runs again, so a key someone chose themselves is left alone.
    private static boolean keysChecked;

    private static void moveToP(Minecraft mc) {
        keysChecked = true;
        java.io.File marker = new java.io.File(mc.gameDirectory, "config/capitalism-phone-key-p.done");
        if (marker.exists()) return;
        InputConstants.Key p = InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_P);
        if (KEY.getKey().equals(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_K))) KEY.setKey(p);
        if (KEY.getKey().equals(p) && mc.options.keySocialInteractions.getKey().equals(p)) {
            mc.options.keySocialInteractions.setKey(InputConstants.UNKNOWN);
        }
        KeyMapping.resetMapping();
        mc.options.save();
        try {
            marker.getParentFile().mkdirs();
            marker.createNewFile();
        } catch (java.io.IOException ignored) {
            // (tries again next start)
        }
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof InventoryScreen inventory) event.addListener(new PhoneTabButton(inventory));
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientPhoneData.clear();
        nudged = false;
    }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CHAT, Identifier.fromNamespaceAndPath(Capitalism.MODID, "phone_call"), PhoneClient::render);
    }

    private static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        int state = ClientPhoneData.callState;
        if (state == Phone.NONE || mc.gui.screen() instanceof PhoneScreen) return;
        String name = ClientPhoneData.callName;
        // a group call: the first name and how many more (the whole list runs long)
        int more = name.split(", ").length - 1;
        if (more > 0) name = name.split(", ")[0] + " +" + more;
        String text = switch (state) {
            case Phone.RINGING -> name + " is calling: press " + KEY.getTranslatedKeyMessage().getString();
            case Phone.CALLING -> "Calling " + name + "...";
            default -> "On Call: " + name + "  " + Phone.duration(System.currentTimeMillis() - ClientPhoneData.callStartLocal);
        };
        var font = mc.font;
        int w = font.width(text) + 24;
        int x = (g.guiWidth() - w) / 2;
        int y = 4;
        boolean flash = state == Phone.RINGING && (System.currentTimeMillis() / 400) % 2 == 0;
        PhoneScreen.round(g, x, y, x + w, y + 15, flash ? 0xE02E9A55 : 0xC0101520, 4);
        PhoneScreen.handset(g, x + 10, y + 7, 0xFFFFFFFF);
        g.text(font, text, x + 18, y + 4, 0xFFFFFFFF, false);
    }
}
