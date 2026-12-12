package com.alexh.capitalism.client;

import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.network.OrderBoardActionPacket;
import com.alexh.capitalism.network.OrderBoardPacket;
import com.alexh.capitalism.orders.OrderBoard;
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

// The Order Board (OrderBoard.md, orders/OrderBoardBlock): a cork board with Friendsville's orders pinned on it as paper
// notes, six to a page (three across, so names fit; all text flat, no shadows) (Big Orders first, on gold-edged paper with their shop's name). Each note: who's asking and
// why, what they want (with how much of it you have), the pay, and Fill (lit when you have it all and haven't filled
// your share of this batch); a filled one is stamped FILLED with who filled it. The Ledger tab: yours, the town's
// Friendship with Friendsville and the top fillers. Everything comes from the server (OrderBoardPacket); Fill asks the
// server (OrderBoardActionPacket), which answers with a fresh packet.
public class OrderBoardScreen extends Screen {

    private static final int W = 440;
    private static final int H = 250;
    private static final int COLS = 3;
    private static final int PER_PAGE = 6;
    private static final int NOTE_W = 136;
    private static final int NOTE_H = 92;

    private static final int FRAME = 0xFF5A3A1E;
    private static final int FRAME_DARK = 0xFF3A2410;
    private static final int CORK = 0xFFB98A55;
    private static final int CORK_DOT = 0xFF9E7040;
    private static final int PAPER = 0xFFF3EBD2;
    private static final int PAPER_BIG = 0xFFF8E7A4;
    private static final int INK = 0xFF2E2418;
    private static final int INK_DIM = 0xFF6E5E48;
    private static final int GOLD = 0xFFB07A10;
    private static final int RED = 0xFFB02A20;
    private static final int GREEN = 0xFF2E7A2A;

    private OrderBoardPacket data;
    // when the packet came (the countdown keeps going between packets)
    private long receivedAt;
    private boolean ledger;
    private int page;

    private record Spot(int x0, int y0, int x1, int y1, Runnable action) {
    }

    private final List<Spot> spots = new ArrayList<>();

    private OrderBoardScreen(OrderBoardPacket data) {
        super(Component.literal("Friendsville Orders"));
        this.data = data;
        this.receivedAt = System.currentTimeMillis();
    }

    // a fresh packet: update the open screen, or open it
    public static void receive(OrderBoardPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() instanceof OrderBoardScreen open) {
            open.data = packet;
            open.receivedAt = System.currentTimeMillis();
        } else {
            mc.gui.setScreen(new OrderBoardScreen(packet));
        }
    }

    // (the photo harness) the Ledger tab
    public void showLedger() {
        this.ledger = true;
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

    // the notes in the order they're shown: Big Orders first (their index on the server stays with them)
    private List<Integer> shown() {
        List<Integer> out = new ArrayList<>();
        List<OrderBoardPacket.Note> notes = this.data.notes();
        for (int i = 0; i < notes.size(); i++) if (!notes.get(i).shop().isEmpty()) out.add(i);
        for (int i = 0; i < notes.size(); i++) if (notes.get(i).shop().isEmpty()) out.add(i);
        return out;
    }

    private int pages() {
        return Math.max(1, (this.data.notes().size() + PER_PAGE - 1) / PER_PAGE);
    }

    // "1:05:30" / "23:14" of real time for so many clock ticks, counting down since the packet came
    private String countdown() {
        long ticks = this.data.town().ticksLeft() - (System.currentTimeMillis() - this.receivedAt) / 50;
        long s = Math.max(0, ticks / 20);
        return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format("%d:%02d", s / 60, s % 60);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        this.spots.clear();
        int l = (this.width - W) / 2;
        int t = (this.height - H) / 2;
        int r = l + W;
        int b = t + H;
        // the frame and the cork
        g.fill(l - 6, t - 6, r + 6, b + 6, FRAME_DARK);
        g.fill(l - 5, t - 5, r + 5, b + 5, FRAME);
        for (int y = t - 5; y < b + 5; y += 5) g.fill(l - 5, y, r + 5, y + 1, 0xFF4E3218);
        g.fill(l, t + 26, r, b - 22, CORK);
        for (int y = t + 28; y < b - 22; y += 3) {
            for (int x = l + ((y / 3) % 2) * 2; x < r; x += 5) g.fill(x, y, x + 1, y + 1, CORK_DOT);
        }
        // the sign along the top, and the countdown
        String title = "FRIENDSVILLE ORDERS";
        int tw = this.font.width(title) + 20;
        g.fill(l + (W - tw) / 2 - 1, t - 2, l + (W + tw) / 2 + 1, t + 20, FRAME_DARK);
        g.fill(l + (W - tw) / 2, t - 1, l + (W + tw) / 2, t + 19, 0xFFE6CFA0);
        this.center(g, title, l + W / 2, t + 5, INK);
        g.text(this.font, "New orders in " + this.countdown(), r - 4 - this.font.width("New orders in " + this.countdown()), t + 8, 0xFFF3E6C8, false);
        // the tabs
        this.tab(g, l + 4, t + 4, "Orders", !this.ledger, mouseX, mouseY, () -> this.ledger = false);
        this.tab(g, l + 58, t + 4, "Ledger", this.ledger, mouseX, mouseY, () -> this.ledger = true);

        if (this.ledger) this.drawLedger(g, l, t + 26, r, b - 22, mouseX, mouseY);
        else this.drawOrders(g, l, t + 26, r, mouseX, mouseY);

        // along the bottom: your share of this batch, the pages
        OrderBoardPacket.Ledger me = this.data.ledger();
        String share = "Filled this batch: " + me.mine() + " / " + me.max();
        g.text(this.font, share, l + 4, b - 15, 0xFFF3E6C8, false);
        // the Friendship, and under it a bar and the count to the next standing ("12 / 15")
        OrderBoardPacket.Town town = this.data.town();
        int level = Math.min(OrderBoard.LEVEL_NAMES.length - 1, town.level());
        String ft = "Friendsville: " + OrderBoard.LEVEL_NAMES[level];
        int ftw = this.font.width(ft);
        g.text(this.font, ft, r - 4 - ftw, b - 20, 0xFFF3E6C8, false);
        int from = OrderBoard.LEVELS[level];
        int to = level + 1 < OrderBoard.LEVELS.length ? OrderBoard.LEVELS[level + 1] : from;
        String count = to > from ? town.total() + " / " + to : "Best Friends!";
        int cw = this.font.width(count);
        g.text(this.font, count, r - 4 - cw, b - 9, 0xFFF3E6C8, false);
        int bx = r - 4 - ftw, bw = Math.max(20, ftw - cw - 5);
        g.fill(bx, b - 9, bx + bw, b - 2, 0xFF2E1E0E);
        g.fill(bx + 1, b - 8, bx + bw - 1, b - 3, 0xFF8A7A60);
        float f = to > from ? Math.max(0.0F, (float) (town.total() - from) / (to - from)) : 1.0F;
        g.fill(bx + 1, b - 8, bx + 1 + (int) ((bw - 2) * Math.min(1.0F, f)), b - 3, 0xFF4EA03E);
        if (!this.ledger && this.pages() > 1) {
            this.page = Math.min(this.page, this.pages() - 1);
            int cx = l + W / 2;
            this.button(g, cx - 70, b - 19, 40, "◀", this.page > 0, mouseX, mouseY, () -> this.page--);
            this.center(g, (this.page + 1) + " / " + this.pages(), cx, b - 15, 0xFFF3E6C8);
            this.button(g, cx + 30, b - 19, 40, "▶", this.page < this.pages() - 1, mouseX, mouseY, () -> this.page++);
        }
    }

    // centered text, flat (no drop shadow)
    private void center(GuiGraphicsExtractor g, String s, int cx, int y, int color) {
        g.text(this.font, s, cx - this.font.width(s) / 2, y, color, false);
    }

    private void tab(GuiGraphicsExtractor g, int x, int y, String label, boolean on, int mouseX, int mouseY, Runnable action) {
        boolean hover = mouseX >= x && mouseX < x + 50 && mouseY >= y && mouseY < y + 16;
        g.fill(x, y, x + 50, y + 16, FRAME_DARK);
        g.fill(x + 1, y + 1, x + 49, y + 15, on ? 0xFFE6CFA0 : hover ? 0xFF8A6A40 : 0xFF6E4E2C);
        this.center(g, label, x + 25, y + 4, on ? INK : 0xFFF3E6C8);
        this.spots.add(new Spot(x, y, x + 50, y + 16, action));
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, String label, boolean on, int mouseX, int mouseY, Runnable action) {
        boolean hover = on && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 15;
        g.fill(x, y, x + w, y + 15, on ? 0xFF1E3A1A : 0x40000000);
        g.fill(x + 1, y + 1, x + w - 1, y + 14, on ? (hover ? 0xFF4E9A3E : 0xFF3A7A2E) : 0x50FFFFFF);
        this.center(g, label, x + w / 2, y + 4, on ? 0xFFFFFFFF : 0xFF8A7A6A);
        if (on) this.spots.add(new Spot(x, y, x + w, y + 15, action));
    }

    private void drawOrders(GuiGraphicsExtractor g, int l, int top, int r, int mouseX, int mouseY) {
        List<Integer> shown = this.shown();
        if (shown.isEmpty()) {
            this.center(g, "No orders pinned up yet. Check back soon!", l + W / 2, top + 90, INK);
            return;
        }
        this.page = Math.min(this.page, this.pages() - 1);
        int gap = (W - COLS * NOTE_W) / (COLS + 1);
        int first = this.page * PER_PAGE;
        for (int k = first; k < Math.min(first + PER_PAGE, shown.size()); k++) {
            int slot = k - first;
            int x = l + gap + (slot % COLS) * (NOTE_W + gap);
            int y = top + 5 + (slot / COLS) * (NOTE_H + 6);
            int index = shown.get(k);
            this.drawNote(g, x, y, this.data.notes().get(index), index, mouseX, mouseY);
        }
    }

    // one note pinned up
    private void drawNote(GuiGraphicsExtractor g, int x, int y, OrderBoardPacket.Note note, int index, int mouseX, int mouseY) {
        boolean big = !note.shop().isEmpty();
        boolean filled = !note.filledBy().isEmpty();
        int x1 = x + NOTE_W;
        int y1 = y + NOTE_H;
        // its shadow, the paper (gold-edged for a Big Order), the pin
        g.fill(x + 2, y + 2, x1 + 2, y1 + 2, 0x60000000);
        if (big) g.fill(x - 1, y - 1, x1 + 1, y1 + 1, 0xFFD4A020);
        g.fill(x, y, x1, y1, big ? PAPER_BIG : PAPER);
        g.fill(x + NOTE_W / 2 - 2, y - 2, x + NOTE_W / 2 + 2, y + 2, big ? 0xFF2050C0 : 0xFFC02020);
        g.fill(x + NOTE_W / 2 - 1, y - 1, x + NOTE_W / 2, y, 0xFFFFFFFF);
        // who and why
        int ty = y + 5;
        if (big) {
            this.center(g, "★ BIG ORDER ★", x + NOTE_W / 2, ty, GOLD);
            ty += 10;
            for (FormattedCharSequence line : this.font.split(Component.literal(note.shop()), NOTE_W - 6)) {
                if (ty > y + 24) break;
                g.text(this.font, line, x + 3, ty, INK, false);
                ty += 9;
            }
        } else {
            g.text(this.font, note.requester(), x + 4, ty, INK, false);
            ty += 10;
            for (FormattedCharSequence line : this.font.split(Component.literal("\"" + note.reason() + "\""), NOTE_W - 8)) {
                if (ty > y + 24) break;
                g.text(this.font, line, x + 4, ty, INK_DIM, false);
                ty += 9;
            }
        }
        // what they want: each thing's picture with how many under it; how much you have when you're short
        boolean all = true;
        int wy = y + 34;
        int n = note.wants().size();
        int step = n == 1 ? 0 : Math.min(32, (NOTE_W - 8 - 16) / Math.max(1, n - 1));
        int wx = n == 1 ? x + 6 : x + (NOTE_W - (16 + step * (n - 1))) / 2;
        for (OrderBoardPacket.Want want : note.wants()) {
            if (want.have() < want.count()) all = false;
            g.item(want.icon(), wx, wy);
            if (mouseX >= wx && mouseX < wx + 16 && mouseY >= wy && mouseY < wy + 16 && !want.icon().isEmpty()) {
                g.setTooltipForNextFrame(this.font, want.icon(), mouseX, mouseY);
            }
            if (n == 1) {
                // the name over up to two lines, then how much you have
                int ly = wy;
                List<FormattedCharSequence> lines = this.font.split(Component.literal(want.count() + " " + want.name()), NOTE_W - 28);
                for (int i = 0; i < Math.min(2, lines.size()); i++) {
                    g.text(this.font, lines.get(i), wx + 19, ly, INK, false);
                    ly += 9;
                }
                if (!filled) g.text(this.font, "have " + want.have() + "/" + want.count(), wx + 19, ly + 1,
                    want.have() >= want.count() ? GREEN : RED, false);
            } else {
                String c = "x" + want.count();
                g.text(this.font, c, wx + 8 - this.font.width(c) / 2, wy + 17, filled || want.have() >= want.count() ? INK : RED, false);
            }
            wx += step;
        }
        // the pay
        int py = y + NOTE_H - 29;
        g.item(new ItemStack(Items.GOLD_INGOT), x + 4, py - 4);
        g.text(this.font, GoldMoney.format(note.pay()), x + 22, py, GOLD, false);
        // FILLED, or Fill
        int by = y1 - 17;
        if (filled) {
            g.fill(x + 6, by - 1, x1 - 6, by + 14, RED);
            g.fill(x + 7, by, x1 - 7, by + 13, big ? PAPER_BIG : PAPER);
            this.center(g, this.font.plainSubstrByWidth("FILLED · " + note.filledBy(), NOTE_W - 16), x + NOTE_W / 2, by + 3, RED);
        } else {
            OrderBoardPacket.Ledger me = this.data.ledger();
            boolean can = all && me.mine() < me.max();
            this.button(g, x + 20, by, NOTE_W - 40, me.mine() >= me.max() ? "Limit" : "Fill", can, mouseX, mouseY,
                () -> ClientPacketDistributor.sendToServer(new OrderBoardActionPacket(index)));
        }
    }

    private void drawLedger(GuiGraphicsExtractor g, int l, int top, int r, int bottom, int mouseX, int mouseY) {
        int mid = l + W / 2;
        // your page of the ledger
        g.fill(l + 10, top + 8, mid - 6, bottom - 8, PAPER);
        OrderBoardPacket.Ledger me = this.data.ledger();
        int x = l + 18;
        int y = top + 16;
        g.text(this.font, "Your Ledger", x, y, INK, false);
        y += 16;
        g.text(this.font, "Orders filled: " + me.filled(), x, y, INK, false);
        y += 12;
        g.text(this.font, "Gold earned: " + GoldMoney.format(me.gold()), x, y, GOLD, false);
        y += 12;
        g.text(this.font, "This batch: " + me.mine() + " / " + me.max(), x, y, INK, false);
        y += 12;
        g.text(this.font, "Favorite customer: " + (me.favorite().isEmpty() ? "nobody yet" : me.favorite()), x, y, INK_DIM, false);
        y += 12;
        g.text(this.font, me.rank() > 0 ? "Town ranking: #" + me.rank() : "Town ranking: fill an order!", x, y, INK_DIM, false);
        y += 20;
        g.text(this.font, "Top fillers", x, y, INK, false);
        y += 12;
        int rank = 1;
        for (OrderBoardPacket.Row row : this.data.top()) {
            int c = row.me() ? GREEN : INK;
            g.text(this.font, rank + ". " + row.name(), x, y, c, false);
            String s = row.score() + " · " + row.gold() + "g";
            g.text(this.font, s, mid - 14 - this.font.width(s), y, c, false);
            y += 10;
            rank++;
        }
        if (this.data.top().isEmpty()) g.text(this.font, "Nobody yet!", x, y, INK_DIM, false);

        // the town's friendship with Friendsville
        g.fill(mid + 6, top + 8, r - 10, bottom - 8, PAPER);
        OrderBoardPacket.Town town = this.data.town();
        x = mid + 14;
        y = top + 16;
        g.text(this.font, "Friendship with Friendsville", x, y, INK, false);
        y += 16;
        int level = Math.min(OrderBoard.LEVEL_NAMES.length - 1, town.level());
        g.text(this.font, OrderBoard.LEVEL_NAMES[level], x, y, GREEN, false);
        y += 12;
        // the bar to the next level
        int from = OrderBoard.LEVELS[level];
        int to = level + 1 < OrderBoard.LEVELS.length ? OrderBoard.LEVELS[level + 1] : from;
        int bw = r - 18 - x;
        g.fill(x, y, x + bw, y + 8, 0xFF8A7A60);
        float f = to > from ? (float) (town.total() - from) / (to - from) : 1.0F;
        g.fill(x + 1, y + 1, x + 1 + (int) ((bw - 2) * Math.min(1.0F, f)), y + 7, 0xFF4EA03E);
        y += 12;
        g.text(this.font, to > from ? town.total() + " / " + to + " orders to " + OrderBoard.LEVEL_NAMES[level + 1] : town.total() + " orders: as close as towns get!", x, y, INK_DIM, false);
        y += 18;
        g.text(this.font, "Orders filled by everyone: " + town.total(), x, y, INK, false);
        y += 12;
        g.text(this.font, "Next Big Order in " + town.toBig() + " more orders", x, y, INK, false);
        y += 12;
        if (town.bigDue() > 0) {
            g.text(this.font, "★ " + town.bigDue() + " Big Order" + (town.bigDue() == 1 ? "" : "s") + " coming next batch!", x, y, GOLD, false);
            y += 12;
        }
        y += 8;
        String blurb = town.ferry() == 2 ? "Welcome to Friendsville! The ferry home leaves from this dock."
            : town.ferry() == 1 ? "We're Best Friends with Friendsville! Their ferry is moored at the harbor: climb aboard."
            : "Friendsville is our sister town. Fill their orders and they'll remember it.";
        for (FormattedCharSequence line : this.font.split(Component.literal(blurb), r - 18 - x)) {
            g.text(this.font, line, x, y, INK_DIM, false);
            y += 10;
        }
        // the ferry home from Friendsville's dock (to Friendsville, it's the ship moored on the mainland: FerryBoat)
        if (town.ferry() == 2) {
            this.button(g, x, bottom - 28, r - 18 - x, town.ferry() == 2 ? "⛵ Ferry home" : "⛵ Ferry to Friendsville", true, mouseX, mouseY,
                () -> ClientPacketDistributor.sendToServer(new OrderBoardActionPacket(com.alexh.capitalism.orders.OrderBoardBlock.FERRY)));
        }
    }
}
