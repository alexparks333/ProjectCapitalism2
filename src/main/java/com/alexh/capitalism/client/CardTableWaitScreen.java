package com.alexh.capitalism.client;

import com.alexh.capitalism.network.CardGameActionPacket;
import com.alexh.capitalism.network.CardTableWaitPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

// Sitting at a Player vs Player card table, waiting for someone to play you (cards/CardGame.sit): a small panel with
// your face, "Waiting for an opponent...", how long you've waited. You can't walk away while it's open (it's a screen);
// Esc gets you up (CardGameActionPacket.GET_UP). When someone sits down the game's screen takes its place.
public class CardTableWaitScreen extends Screen {

    private final long since = Util.getMillis();

    private CardTableWaitScreen() {
        super(Component.literal("Card Table"));
    }

    public static void receive(CardTableWaitPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (packet.open()) {
            if (!(mc.gui.screen() instanceof CardTableWaitScreen)) mc.gui.setScreen(new CardTableWaitScreen());
        } else if (mc.gui.screen() instanceof CardTableWaitScreen) {
            // (the server got you up already: just close, nothing to send)
            mc.gui.setScreen(null);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // Esc: get up from the table (only Esc: a game starting replaces this screen without getting you up)
    @Override
    public void onClose() {
        ClientPacketDistributor.sendToServer(new CardGameActionPacket(CardGameActionPacket.GET_UP, 0, 0, 0));
        super.onClose();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int w = 220, h = 92, x0 = (this.width - w) / 2, y0 = (this.height - h) / 2;
        g.fill(0, 0, this.width, this.height, 0x70000000);
        g.fill(x0, y0, x0 + w, y0 + h, 0xF0140C24);
        g.fill(x0, y0, x0 + w, y0 + 1, 0xFFE3B44C);
        g.fill(x0, y0 + h - 1, x0 + w, y0 + h, 0xFFE3B44C);
        g.fill(x0, y0, x0 + 1, y0 + h, 0xFFE3B44C);
        g.fill(x0 + w - 1, y0, x0 + w, y0 + h, 0xFFE3B44C);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) PlayerFaceExtractor.extractRenderState(g, mc.player.getSkin(), x0 + 12, y0 + 14, 32);
        long ms = Util.getMillis() - this.since;
        String dots = ".".repeat((int) (ms / 400 % 4));
        g.text(this.font, "Waiting for an opponent" + dots, x0 + 54, y0 + 16, 0xFFF4D58A, true);
        long s = ms / 1000;
        g.text(this.font, "Waiting " + (s / 60) + ":" + String.format("%02d", s % 60), x0 + 54, y0 + 30, 0xFFB8C8D8, false);
        String a = "Another player right-clicks this", b = "table to play you.";
        g.text(this.font, a, x0 + (w - this.font.width(a)) / 2, y0 + 54, 0xFFE0D8F0, false);
        g.text(this.font, b, x0 + (w - this.font.width(b)) / 2, y0 + 64, 0xFFE0D8F0, false);
        String esc = "Esc: get up";
        g.text(this.font, esc, x0 + (w - this.font.width(esc)) / 2, y0 + 78, 0xFF8A8098, false);
    }
}
