package com.alexh.capitalism.client;

import com.alexh.capitalism.core.ModItems;
import com.alexh.capitalism.network.MartActionPacket;
import com.alexh.capitalism.network.MartPacket;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;

// The Friendly Mart in Friendsville (Friendsville.md, friendsville/IslandMart): a cheerful little shop, green and white.
// Each thing Daisy sells on a shelf card, three across (its picture, its name, her note, its price in Friendship
// Tokens and Buy, lit when you've got the tokens), nine to a page, and how many tokens you carry. Flat text, no
// shadows. Everything comes from the server (MartPacket); Buy asks it (MartActionPacket), which answers with a fresh one.
public class MartScreen extends Screen {

    private static final int W = 420;
    private static final int COLS = 3;
    private static final int PER_PAGE = 9;
    private static final int CARD_H = 52;

    private static final int GREEN = 0xFF2E7A3A;
    private static final int GREEN_DARK = 0xFF1C5426;
    private static final int LIME = 0xFF8ACB4E;
    private static final int PAPER = 0xFFFBF8EE;
    private static final int INK = 0xFF243024;
    private static final int DIM = 0xFF6A786A;
    private static final int TOKEN = 0xFFB0602A;

    private MartPacket data;
    private int page;

    private record Spot(int x0, int y0, int x1, int y1, Runnable action) {
    }

    private final List<Spot> spots = new ArrayList<>();

    private MartScreen(MartPacket data) {
        super(Component.literal("The Friendly Mart"));
        this.data = data;
    }

    public static void receive(MartPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() instanceof MartScreen open) open.data = packet;
        else mc.gui.setScreen(new MartScreen(packet));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            for (Spot s : List.copyOf(this.spots)) {
                if (event.x() >= s.x0 && event.x() < s.x1 && event.y() >= s.y0 && event.y() < s.y1) {
                    Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    s.action.run();
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private int pages() {
        return Math.max(1, (this.data.wares().size() + PER_PAGE - 1) / PER_PAGE);
    }

    private void center(GuiGraphicsExtractor g, String s, int cx, int y, int color) {
        g.text(this.font, s, cx - this.font.width(s) / 2, y, color, false);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        this.spots.clear();
        int h = 40 + 3 * (CARD_H + 4) + 28;
        int l = (this.width - W) / 2, t = (this.height - h) / 2, r = l + W, b = t + h;
        g.fill(l - 3, t - 3, r + 3, b + 3, GREEN_DARK);
        g.fill(l - 2, t - 2, r + 2, b + 2, 0xFFFFFFFF);
        // the awning: green and white stripes
        for (int x = l - 2, i = 0; x < r + 2; x += 14, i++) g.fill(x, t - 2, Math.min(r + 2, x + 14), t + 14, (i & 1) == 0 ? GREEN : 0xFFF4F4F4);
        g.fill(l - 2, t + 14, r + 2, t + 16, GREEN_DARK);
        this.center(g, "THE FRIENDLY MART", l + W / 2, t + 20, GREEN_DARK);
        String have = "You have " + this.data.tokens() + " Friendship Token" + (this.data.tokens() == 1 ? "" : "s");
        g.item(new ItemStack(ModItems.FRIENDSHIP_TOKEN.get()), r - this.font.width(have) - 26, t + 16);
        g.text(this.font, have, r - this.font.width(have) - 8, t + 20, TOKEN, false);
        g.text(this.font, "Tokens only!", l + 8, t + 20, DIM, false);

        int cardW = (W - 16 - (COLS - 1) * 4) / COLS;
        this.page = Math.min(this.page, this.pages() - 1);
        int first = this.page * PER_PAGE;
        for (int i = first; i < Math.min(first + PER_PAGE, this.data.wares().size()); i++) {
            int x0 = l + 8 + ((i - first) % COLS) * (cardW + 4);
            int y0 = t + 34 + ((i - first) / COLS) * (CARD_H + 4);
            this.card(g, x0, y0, x0 + cardW, this.data.wares().get(i), i, mouseX, mouseY);
        }
        if (this.pages() > 1) {
            this.button(g, l + 8, b - 22, 54, "◀ Back", this.page > 0, mouseX, mouseY, () -> this.page--);
            this.button(g, r - 62, b - 22, 54, "More ▶", this.page < this.pages() - 1, mouseX, mouseY, () -> this.page++);
            this.center(g, (this.page + 1) + " / " + this.pages(), l + W / 2, b - 18, DIM);
        }
    }

    private void card(GuiGraphicsExtractor g, int x0, int y0, int x1, MartPacket.Ware ware, int index, int mouseX, int mouseY) {
        g.fill(x0, y0, x1, y0 + CARD_H, LIME);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + CARD_H - 1, PAPER);
        g.item(ware.item(), x0 + 5, y0 + 5);
        g.itemDecorations(this.font, ware.item(), x0 + 5, y0 + 5);
        if (mouseX >= x0 + 5 && mouseX < x0 + 21 && mouseY >= y0 + 5 && mouseY < y0 + 21) g.setTooltipForNextFrame(this.font, ware.item(), mouseX, mouseY);
        g.text(this.font, this.font.plainSubstrByWidth(ware.item().getHoverName().getString(), x1 - x0 - 28), x0 + 24, y0 + 5, INK, false);
        g.text(this.font, this.font.plainSubstrByWidth(ware.note(), x1 - x0 - 28), x0 + 24, y0 + 15, DIM, false);
        String price = ware.tokens() + " token" + (ware.tokens() == 1 ? "" : "s");
        g.text(this.font, price, x0 + 6, y0 + CARD_H - 14, TOKEN, false);
        boolean can = this.data.tokens() >= ware.tokens();
        this.button(g, x1 - 44, y0 + CARD_H - 18, 40, "Buy", can, mouseX, mouseY,
            () -> ClientPacketDistributor.sendToServer(new MartActionPacket(index)));
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, String label, boolean on, int mouseX, int mouseY, Runnable action) {
        boolean hover = on && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 15;
        g.fill(x, y, x + w, y + 15, on ? GREEN_DARK : 0x30000000);
        g.fill(x + 1, y + 1, x + w - 1, y + 14, on ? (hover ? 0xFF4EA04A : GREEN) : 0x40FFFFFF);
        this.center(g, label, x + w / 2, y + 4, on ? 0xFFFFFFFF : 0xFF8A8A8A);
        if (on) this.spots.add(new Spot(x, y, x + w, y + 15, action));
    }
}
