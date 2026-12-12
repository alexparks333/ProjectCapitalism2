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
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;

// Daisy's Island Mart in Friendsville (Friendsville.md > The Friendly Mart, friendsville/IslandMart): a sunny little
// shop, yellow and white like her shack's awning. Up top the awning, then the name on its own line, then a line with
// "Tokens only" on the left and the tokens you carry on the right (nothing overlaps). Each thing she sells on a shelf
// card, three across, nine to a page: today's 8 things (she rotates them every morning), the ones with a limit first
// (a gold edge, how many are left, SOLD OUT or LOCKED), then the as-many-as-you-like ones. Flat text, no shadows. Everything comes from the server
// (MartPacket); Buy asks it (MartActionPacket, with the day the list is for), which answers with a fresh one.
public class MartScreen extends Screen {

    private static final int W = 420;
    private static final int COLS = 3;
    private static final int PER_PAGE = 9;
    private static final int CARD_H = 52;
    private static final int TOP = 50;

    private static final int SUN = 0xFFF2C230;
    private static final int SUN_DARK = 0xFFB07E10;
    private static final int LEAF = 0xFF3C8A3A;
    private static final int LEAF_DARK = 0xFF24602A;
    private static final int PAPER = 0xFFFBF8EE;
    private static final int INK = 0xFF2E2A1C;
    private static final int DIM = 0xFF7A7260;
    private static final int TOKEN = 0xFFB0602A;
    private static final int GOLD = 0xFFE0A820;

    private MartPacket data;
    private int page;

    private record Spot(int x0, int y0, int x1, int y1, Runnable action) {
    }

    private final List<Spot> spots = new ArrayList<>();

    private MartScreen(MartPacket data) {
        super(Component.literal("Daisy's Island Mart"));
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
        int h = TOP + 3 * (CARD_H + 4) + 26;
        int l = (this.width - W) / 2, t = (this.height - h) / 2, r = l + W, b = t + h;
        g.fill(l - 3, t - 3, r + 3, b + 3, LEAF_DARK);
        g.fill(l - 2, t - 2, r + 2, b + 2, 0xFFFFFDF4);
        // the awning: yellow and white stripes with a scalloped edge
        for (int x = l - 2, i = 0; x < r + 2; x += 14, i++) {
            int c = (i & 1) == 0 ? SUN : 0xFFFFFFFF;
            g.fill(x, t - 2, Math.min(r + 2, x + 14), t + 12, c);
            g.fill(x + 2, t + 12, Math.min(r + 2, x + 12), t + 14, c);
            g.fill(x + 4, t + 14, Math.min(r + 2, x + 10), t + 15, c);
        }
        g.fill(l - 2, t + 11, r + 2, t + 12, 0x30000000);
        // the name on its own line, then tokens-only on the left and what you carry on the right
        g.pose().pushMatrix();
        g.pose().translate(l + W / 2.0F, t + 18);
        g.pose().scale(1.25F, 1.25F);
        String name = "DAISY'S ISLAND MART";
        g.text(this.font, name, -this.font.width(name) / 2, 0, LEAF_DARK, false);
        g.pose().popMatrix();
        g.text(this.font, "Tokens only!  New things every morning", l + 8, t + 34, DIM, false);
        String have = this.data.tokens() + " Friendship Token" + (this.data.tokens() == 1 ? "" : "s");
        int hx = r - 8 - this.font.width(have);
        g.text(this.font, have, hx, t + 34, TOKEN, false);
        g.pose().pushMatrix();
        g.pose().translate(hx - 13, t + 31.5F);
        g.pose().scale(0.75F, 0.75F);
        g.item(new ItemStack(ModItems.FRIENDSHIP_TOKEN.get()), 0, 0);
        g.pose().popMatrix();
        g.fill(l + 6, t + 45, r - 6, t + 46, 0x20000000);

        int cardW = (W - 16 - (COLS - 1) * 4) / COLS;
        this.page = Math.min(this.page, this.pages() - 1);
        int first = this.page * PER_PAGE;
        for (int i = first; i < Math.min(first + PER_PAGE, this.data.wares().size()); i++) {
            int x0 = l + 8 + ((i - first) % COLS) * (cardW + 4);
            int y0 = t + TOP + ((i - first) / COLS) * (CARD_H + 4);
            this.card(g, x0, y0, x0 + cardW, this.data.wares().get(i), i, mouseX, mouseY);
        }
        if (this.pages() > 1) {
            this.button(g, l + 8, b - 20, 54, "◀ Back", this.page > 0, mouseX, mouseY, () -> this.page--);
            this.button(g, r - 62, b - 20, 54, "More ▶", this.page < this.pages() - 1, mouseX, mouseY, () -> this.page++);
            this.center(g, (this.page + 1) + " / " + this.pages(), l + W / 2, b - 16, DIM);
        }
    }

    private void card(GuiGraphicsExtractor g, int x0, int y0, int x1, MartPacket.Ware ware, int index, int mouseX, int mouseY) {
        boolean special = ware.special();
        boolean soldOut = special && ware.left() <= 0;
        boolean shine = special && !soldOut && !ware.locked() && (Util.getMillis() / 400) % 2 == 0;
        g.fill(x0, y0, x1, y0 + CARD_H, special ? (shine ? 0xFFFFD84A : GOLD) : 0xFF9ACB6E);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + CARD_H - 1, special ? 0xFFFFF7DC : PAPER);
        g.item(ware.item(), x0 + 5, y0 + 5);
        g.itemDecorations(this.font, ware.item(), x0 + 5, y0 + 5);
        if (soldOut || ware.locked()) g.fill(x0 + 4, y0 + 4, x0 + 22, y0 + 22, 0x90FFF7DC);
        if (mouseX >= x0 + 5 && mouseX < x0 + 21 && mouseY >= y0 + 5 && mouseY < y0 + 21) g.setTooltipForNextFrame(this.font, ware.item(), mouseX, mouseY);
        // the text starts clear of the item's stack count; long names and notes end in "..." (hover the item for all of it)
        int tx = x0 + 28;
        int textW = x1 - tx - 4;
        g.text(this.font, this.fit(ware.item().getHoverName().getString(), textW), tx, y0 + 5, soldOut ? DIM : INK, false);
        g.text(this.font, this.fit(ware.note(), textW), tx, y0 + 16, DIM, false);
        if (special) {
            // how many are left, on its own line under the note
            String left = ware.locked() ? "LOCKED" : soldOut ? "SOLD OUT" : ware.left() + " left";
            g.text(this.font, left, tx, y0 + 26, ware.locked() || soldOut ? 0xFFB04040 : LEAF, false);
        }
        String price = ware.tokens() + " token" + (ware.tokens() == 1 ? "" : "s");
        g.text(this.font, price, x0 + 6, y0 + CARD_H - 13, TOKEN, false);
        boolean can = this.data.tokens() >= ware.tokens() && !soldOut && !ware.locked();
        this.button(g, x1 - 44, y0 + CARD_H - 18, 40, "Buy", can, mouseX, mouseY,
            () -> ClientPacketDistributor.sendToServer(new MartActionPacket(index, this.data.day())));
    }

    private String fit(String s, int w) {
        if (this.font.width(s) <= w) return s;
        return this.font.plainSubstrByWidth(s, w - this.font.width("...")).stripTrailing() + "...";
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, String label, boolean on, int mouseX, int mouseY, Runnable action) {
        boolean hover = on && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 15;
        g.fill(x, y, x + w, y + 15, on ? LEAF_DARK : 0x30000000);
        g.fill(x + 1, y + 1, x + w - 1, y + 14, on ? (hover ? 0xFF5AAE4A : LEAF) : 0x40FFFFFF);
        this.center(g, label, x + w / 2, y + 4, on ? 0xFFFFFFFF : 0xFF8A8A8A);
        if (on) this.spots.add(new Spot(x, y, x + w, y + 15, action));
    }
}
