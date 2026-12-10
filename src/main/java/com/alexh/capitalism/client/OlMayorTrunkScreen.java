package com.alexh.capitalism.client;

import com.alexh.capitalism.network.OlMayorActionPacket;
import com.alexh.capitalism.network.OlMayorTrunkPacket;
import com.alexh.capitalism.town.OlMayorQuest;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;

// The Ol' Mayor's Old Trunk, opened with his key (OlMayor.md, town/OlMayorTrunk): the inside of an old wooden chest.
// Each thing he sells on a card, two to a row (its picture, its name, his note) with its price in Raw Cod and a Buy button (lit
// when you've got the cod on you), and how much Raw Cod you're carrying. Everything comes from the server
// (OlMayorTrunkPacket); Buy asks the server (OlMayorActionPacket BUY), which answers with a fresh packet.
public class OlMayorTrunkScreen extends Screen {

    private static final int W = 420;
    private static final int ROW = 72;

    private static final int WOOD = 0xFF4A2E18;
    private static final int IRON = 0xFF5A5C60;
    private static final int BRASS = 0xFFC8A040;
    private static final int LINING = 0xFF6E1E1E;
    private static final int LINING_DARK = 0xFF541616;
    private static final int TEXT = 0xFFF3E6C8;
    private static final int DIM = 0xFFC8A890;
    private static final int GOLD = 0xFFF0C850;

    private OlMayorTrunkPacket data;

    private record Spot(int x0, int y0, int x1, int y1, Runnable action) {
    }

    private final List<Spot> spots = new ArrayList<>();

    private OlMayorTrunkScreen(OlMayorTrunkPacket data) {
        super(Component.literal("The Ol' Mayor's Old Trunk"));
        this.data = data;
    }

    // a fresh packet: update the open screen, or open it
    public static void receive(OlMayorTrunkPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() instanceof OlMayorTrunkScreen open) open.data = packet;
        else mc.gui.setScreen(new OlMayorTrunkScreen(packet));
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

    // two things to a row, two rows to a page (Back / More along the bottom)
    private static final int COLS = 2;
    private static final int PER_PAGE = 4;
    private int page;

    // (the photo harness: show the next page)
    public void nextPage() {
        if (this.page < this.pages() - 1) this.page++;
    }

    private int pages() {
        return Math.max(1, (this.data.wares().size() + PER_PAGE - 1) / PER_PAGE);
    }

    private int rows() {
        return Math.min(PER_PAGE / COLS, (this.data.wares().size() + COLS - 1) / COLS);
    }

    private int height() {
        return 52 + this.rows() * (ROW + 4) + 26;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        this.spots.clear();
        int h = this.height();
        int l = (this.width - W) / 2;
        int t = (this.height - h) / 2;
        int r = l + W;
        int b = t + h;
        // the chest: dark wood, iron bands down the sides, brass corners
        g.fill(l - 4, t - 4, r + 4, b + 4, 0xFF20140A);
        g.fill(l - 3, t - 3, r + 3, b + 3, WOOD);
        for (int y = t - 3; y < b + 3; y += 7) g.fill(l - 3, y, r + 3, y + 1, 0xFF3C2412);
        for (int x : new int[]{l + 30, r - 34}) g.fill(x, t - 3, x + 4, b + 3, IRON);
        for (int[] c : new int[][]{{l - 4, t - 4}, {r - 4, t - 4}, {l - 4, b - 4}, {r - 4, b - 4}}) g.fill(c[0], c[1], c[0] + 8, c[1] + 8, BRASS);
        // the red velvet lining inside
        int il = l + 8;
        int ir = r - 8;
        int it = t + 34;
        int ib = b - 24;
        g.fill(il - 1, it - 1, ir + 1, ib + 1, 0xFF2A0C0C);
        g.fill(il, it, ir, ib, LINING);
        for (int y = it; y < ib; y += 4) g.fill(il, y, ir, y + 1, LINING_DARK);
        // the title on a brass plate
        String title = "The Ol' Mayor's Old Trunk";
        int tw = this.font.width(title) + 16;
        g.fill(l + (W - tw) / 2 - 1, t + 5, l + (W + tw) / 2 + 1, t + 19, 0xFF7A5A1C);
        g.fill(l + (W - tw) / 2, t + 6, l + (W + tw) / 2, t + 18, BRASS);
        g.centeredText(this.font, title, l + W / 2, t + 8, 0xFF3A2408);
        g.centeredText(this.font, "\"I only take Raw Cod.\"", l + W / 2, t + 22, DIM);

        int cardW = (ir - il - 8 - 4) / COLS;
        this.page = Math.min(this.page, this.pages() - 1);
        int first = this.page * PER_PAGE;
        for (int i = first; i < Math.min(first + PER_PAGE, this.data.wares().size()); i++) {
            int x0 = il + 4 + ((i - first) % COLS) * (cardW + 4);
            int y = it + 4 + ((i - first) / COLS) * (ROW + 4);
            this.drawWare(g, x0, y, x0 + cardW, this.data.wares().get(i), i, mouseX, mouseY);
        }

        // what you've got
        String have = "You have " + this.data.cod() + " Raw Cod";
        g.item(new ItemStack(Items.COD), l + W / 2 - this.font.width(have) / 2 - 12, b - 20);
        g.text(this.font, have, l + W / 2 - this.font.width(have) / 2 + 6, b - 16, TEXT, false);
        // the pages
        if (this.pages() > 1) {
            this.pageButton(g, l + 12, b - 20, "◀ Back", this.page > 0, mouseX, mouseY, () -> this.page--);
            this.pageButton(g, r - 72, b - 20, "More ▶", this.page < this.pages() - 1, mouseX, mouseY, () -> this.page++);
            String of = (this.page + 1) + " / " + this.pages();
            g.text(this.font, of, l + 70, b - 16, DIM, false);
        }
    }

    private void pageButton(GuiGraphicsExtractor g, int x, int y, String label, boolean on, int mouseX, int mouseY, Runnable action) {
        boolean hover = on && mouseX >= x && mouseX < x + 52 && mouseY >= y && mouseY < y + 16;
        g.fill(x, y, x + 52, y + 16, on ? 0xFF2A1A0A : 0x40000000);
        g.fill(x + 1, y + 1, x + 51, y + 15, on ? (hover ? 0xFFB08A30 : 0xFF8A6A24) : 0x30FFFFFF);
        g.centeredText(this.font, label, x + 26, y + 4, on ? 0xFFFFF4D0 : 0xFF9A8070);
        if (on) this.spots.add(new Spot(x, y, x + 52, y + 16, action));
    }

    // one thing: its picture (twice the size, on a little cushion), its name and his note; its price and Buy underneath
    private void drawWare(GuiGraphicsExtractor g, int x0, int y, int x1, OlMayorTrunkPacket.Ware ware, int index, int mouseX, int mouseY) {
        g.fill(x0, y, x1, y + ROW, 0x50000000);
        g.fill(x0, y, x1, y + 1, 0x30FFFFFF);
        g.fill(x0 + 4, y + 5, x0 + 40, y + 41, 0xFF8A2A2A);
        g.pose().pushMatrix();
        g.pose().translate(x0 + 6, y + 7);
        g.pose().scale(2.0F, 2.0F);
        g.item(ware.item(), 0, 0);
        g.pose().popMatrix();
        int tx = x0 + 46;
        g.text(this.font, this.font.plainSubstrByWidth(ware.item().getHoverName().getString(), x1 - tx - 4), tx, y + 5, GOLD, false);
        int ny = y + 16;
        for (FormattedCharSequence line : this.font.split(Component.literal("\"" + ware.note() + "\""), x1 - tx - 4)) {
            if (ny > y + ROW - 29) break;
            g.text(this.font, line, tx, ny, DIM, false);
            ny += 9;
        }
        // the price and Buy, along the bottom
        boolean can = !ware.soldOut() && this.data.cod() >= ware.cod();
        int by = y + ROW - 21;
        g.item(new ItemStack(Items.COD), x0 + 6, by);
        g.text(this.font, ware.cod() + " Cod", x0 + 24, by + 4, can ? TEXT : ware.soldOut() ? DIM : 0xFFE07070, false);
        int bx = x1 - 60;
        boolean hover = can && mouseX >= bx && mouseX < x1 - 4 && mouseY >= by && mouseY < by + 16;
        g.fill(bx, by, x1 - 4, by + 16, can ? 0xFF2A1A0A : 0x40000000);
        g.fill(bx + 1, by + 1, x1 - 5, by + 15, can ? (hover ? 0xFFB08A30 : 0xFF8A6A24) : 0x30FFFFFF);
        g.centeredText(this.font, ware.soldOut() ? "Bought" : "Buy", (bx + x1 - 4) / 2, by + 4, can ? 0xFFFFF4D0 : 0xFF9A8070);
        if (can) this.spots.add(new Spot(bx, by, x1 - 4, by + 16,
            () -> ClientPacketDistributor.sendToServer(new OlMayorActionPacket(OlMayorQuest.BUY, index))));
        if (mouseX >= x0 + 4 && mouseX < x0 + 40 && mouseY >= y + 5 && mouseY < y + 41) {
            g.setTooltipForNextFrame(this.font, ware.item(), mouseX, mouseY);
        }
    }
}
