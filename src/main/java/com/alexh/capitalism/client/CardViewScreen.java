package com.alexh.capitalism.client;

import com.alexh.capitalism.cards.Serial;
import com.alexh.capitalism.cards.TradingCard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

// One trading card, close up (right-click a card: cards/CardItems.Card): it flips over into view, big, and tilts a
// little toward the mouse. Esc closes.
public class CardViewScreen extends Screen {

    private final TradingCard card;
    private final Serial serial;
    private final long opened = Util.getMillis();

    private CardViewScreen(TradingCard card, Serial serial) {
        super(Component.literal(card.title));
        this.card = card;
        this.serial = serial;
    }

    public static void open(TradingCard card) {
        open(card, null);
    }

    // (a numbered one: serial, cards/Serial)
    public static void open(TradingCard card, Serial serial) {
        Minecraft.getInstance().gui.setScreen(new CardViewScreen(card, serial));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        g.fill(0, 0, this.width, this.height, 0xB0000000);
        float t = Math.min(1F, (Util.getMillis() - this.opened) / 450F);
        float ease = 1 - (1 - t) * (1 - t) * (1 - t);
        float scale = Math.min(2.2F, (this.height - 50) / (float) CardArt.H);
        float cx = this.width / 2F + (mouseX - this.width / 2F) * 0.02F, cy = this.height / 2F - 8 + (mouseY - this.height / 2F) * 0.02F;
        PackScreen.glow(g, cx, cy, CardArt.W * scale, CardArt.H * scale, 0x40FFF4C8);
        CardArt.draw(g, this.font, this.card, this.serial, cx, cy + (1 - ease) * 30, scale * (0.85F + 0.15F * ease), 0.5F + 0.5F * ease, 1, true);
        if (this.serial != null) {
            String tag = this.serial.name().toUpperCase() + "  Â·  " + (this.serial.tier() == 1 ? "ONE OF ONE" : "No. " + this.serial.number() + " of " + this.serial.tier());
            g.text(this.font, tag, (this.width - this.font.width(tag)) / 2, 6, this.serial.color(), false);
        }
        String hint = "Esc to close";
        g.text(this.font, hint, (this.width - this.font.width(hint)) / 2, this.height - 16, 0xFFB0B0B0, false);
    }
}
