package com.alexh.capitalism.client;

import com.alexh.capitalism.cases.Crates;
import com.alexh.capitalism.cases.PhoenixQuest;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.network.OlMayorPacket;
import com.alexh.capitalism.network.PhoenixActionPacket;
import com.alexh.capitalism.network.PhoenixPacket;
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
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;

// Grandpa Phoenix's screen (Cases.md, cases/PhoenixQuest): an army field folder, olive and khaki.
//  - During Boot Camp: "Mission 3 of 8", the title, a dot per chapter and what he says (left); the mission (right): the
//    task, the kills so far, the reward and "Report in" (lit when it's done).
//  - Once Boot Camp's done it's his KEY SHOP, a cart: a row per crate key. An unlocked key: how many you have, its
//    price for you (NpcPricing) and a - [n] + to pick how many (shift: 5 at a time). A locked one: LOCKED, its crate's
//    mission and a bar of how far along you are (hover: the details), and "Report in" once it's done (that unlocks
//    the key). At the bottom: your gold, the total, and Purchase (buys the lot at once).
// Everything comes from the server (network/PhoenixPacket); the buttons ask it (PhoenixActionPacket), which answers
// with a fresh packet.
public class PhoenixScreen extends Screen {

    private static final int W = 320;
    private static final int H = 252;

    private static final int KHAKI = 0xFFD9CDA4;
    private static final int KHAKI_DARK = 0xFFC4B68A;
    private static final int OLIVE = 0xFF4A5530;
    private static final int OLIVE_LIGHT = 0xFF6B7A45;
    private static final int INK = 0xFF2B2A1E;
    private static final int DIM = 0xFF6E6A50;
    private static final int ORANGE = 0xFFC2541F;
    private static final int GREEN = 0xFF3E7D3A;
    private static final int RED = 0xFF9A2A20;

    private PhoenixPacket data;
    // the Key Shop's cart: how many of each key (by Crates.Kind ordinal)
    final int[] cart = new int[Crates.Kind.values().length];
    // this frame's mouse
    private int mouseX;
    private int mouseY;

    private record Spot(int x0, int y0, int x1, int y1, Runnable action) {
    }

    private final List<Spot> spots = new ArrayList<>();

    private PhoenixScreen(PhoenixPacket data) {
        super(Component.literal("Grandpa Phoenix"));
        this.data = data;
    }

    public static void receive(PhoenixPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() instanceof PhoenixScreen open) open.data = packet;
        else mc.gui.setScreen(new PhoenixScreen(packet));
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

    private static void send(int action, int index) {
        ClientPacketDistributor.sendToServer(new PhoenixActionPacket(action, index));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        this.spots.clear();
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        int l = (this.width - W) / 2;
        int t = (this.height - H) / 2;
        // the folder: an olive cover, khaki paper, a band at the top with his name
        g.fill(l - 3, t - 3, l + W + 3, t + H + 3, OLIVE);
        g.fill(l - 2, t - 2, l + W + 2, t + H + 2, OLIVE_LIGHT);
        g.fill(l, t, l + W, t + H, KHAKI);
        g.fill(l, t, l + W, t + 22, OLIVE);
        g.text(this.font, "Grandpa Phoenix", l + 8, t + 8, 0xFFE8DDB8, false);
        String sub = this.data.shopOpen() ? "Key Shop" : "Boot Camp";
        g.text(this.font, sub, l + W - 8 - this.font.width(sub), t + 8, 0xFFE0662A, false);
        if (this.data.shopOpen()) {
            this.drawShop(g, l, t + 23);
        } else {
            this.drawLeft(g, l, t + 23);
            this.drawMission(g, l, t + 23);
        }
    }

    private int split(int l) {
        return l + 186;
    }

    // Boot Camp, the left side: which mission, a dot per chapter, what he says
    private void drawLeft(GuiGraphicsExtractor g, int l, int t) {
        PhoenixPacket.Mission d = this.data.mission();
        int left = l + 10;
        int split = this.split(l);
        int y = t + 8;
        g.text(this.font, "Mission " + (d.chapter() + 1) + " of " + d.total(), left, y, DIM, false);
        y += 10;
        g.text(this.font, this.font.plainSubstrByWidth(d.title(), split - left - 8), left, y, ORANGE, false);
        y += 11;
        for (int i = 0; i < d.total(); i++) {
            int dx = left + i * 10;
            int color = i < d.chapter() ? ORANGE : i == d.chapter() ? INK : 0x50000000;
            g.fill(dx, y, dx + 7, y + 7, color);
            g.fill(dx + 1, y + 1, dx + 6, y + 6, i < d.chapter() ? 0xFFE89A5A : i == d.chapter() ? 0xFF5E5A44 : KHAKI_DARK);
        }
        y += 14;
        for (String said : d.story()) {
            for (FormattedCharSequence s : this.font.split(Component.literal("\"" + said + "\""), split - left - 8)) {
                g.text(this.font, s, left, y, INK, false);
                y += 10;
            }
            y += 4;
        }
    }

    // Boot Camp, the right side: the mission
    private void drawMission(GuiGraphicsExtractor g, int l, int t) {
        PhoenixPacket.Mission d = this.data.mission();
        int x0 = this.split(l);
        int x1 = l + W - 10;
        int by = t + 8;
        g.fill(x0, by, x1, t + H - 23 - 10, 0x18000000);
        g.fill(x0, by, x1, by + 1, OLIVE_LIGHT);
        int ry = by + 6;
        g.text(this.font, "MISSION", x0 + 6, ry, DIM, false);
        ry += 12;
        for (FormattedCharSequence s : this.font.split(Component.literal(d.task()), x1 - x0 - 12)) {
            g.text(this.font, s, x0 + 6, ry, INK, false);
            ry += 10;
        }
        ry += 4;
        for (OlMayorPacket.Need need : d.needs()) {
            boolean ok = need.have() >= need.need();
            String count = Math.min(need.have(), need.need()) + " / " + need.need();
            g.text(this.font, (ok ? "✔ " : "• ") + this.font.plainSubstrByWidth(need.what(), x1 - x0 - 24 - this.font.width(count)), x0 + 6, ry, ok ? GREEN : INK, false);
            g.text(this.font, count, x1 - 6 - this.font.width(count), ry, ok ? GREEN : DIM, false);
            ry += 11;
            int bw = x1 - x0 - 12;
            g.fill(x0 + 6, ry, x0 + 6 + bw, ry + 3, 0x30000000);
            g.fill(x0 + 6, ry, x0 + 6 + (int) (bw * Math.min(1.0, need.have() / (double) Math.max(1, need.need()))), ry + 3, ok ? GREEN : ORANGE);
            ry += 8;
        }
        ry += 4;
        for (FormattedCharSequence s : this.font.split(Component.literal("Reward: " + d.reward()), x1 - x0 - 12)) {
            g.text(this.font, s, x0 + 6, ry, ORANGE, false);
            ry += 10;
        }
        this.button(g, x0 + 6, t + H - 23 - 34, x1 - 6, "Report in", d.ready(), () -> send(PhoenixQuest.TURN_IN, 0));
    }

    // ── the Key Shop: a cart ──

    private static final int ROW_H = 23;
    private static final int ROW_GAP = 2;

    private boolean hover(int x0, int y0, int x1, int y1) {
        return this.mouseX >= x0 && this.mouseX < x1 && this.mouseY >= y0 && this.mouseY < y1;
    }

    // the cart's total (nuggets), only keys still for sale
    private long total() {
        long total = 0;
        for (PhoenixPacket.Offer offer : this.data.shop().offers()) {
            if (offer.unlocked() && offer.kind() >= 0 && offer.kind() < this.cart.length) total += offer.price() * this.cart[offer.kind()];
        }
        return total;
    }

    private void addToCart(int kind, int by) {
        boolean shift = Minecraft.getInstance().hasShiftDown();
        this.cart[kind] = Math.max(0, Math.min(PhoenixQuest.MAX_BUY, this.cart[kind] + by * (shift ? 5 : 1)));
    }

    private void purchase() {
        List<Integer> counts = new ArrayList<>();
        for (int n : this.cart) counts.add(n);
        ClientPacketDistributor.sendToServer(new PhoenixActionPacket(PhoenixQuest.PURCHASE, 0, counts));
        java.util.Arrays.fill(this.cart, 0);
    }

    private void drawShop(GuiGraphicsExtractor g, int l, int t) {
        PhoenixPacket.Shop shop = this.data.shop();
        int x0 = l + 8;
        int x1 = l + W - 8;
        int tx = x0 + 26;
        // the right-hand column: - [n] + for a key on sale, a bar (or Report in) for a locked one
        int colR = x1 - 4;
        int colL = colR - 62;
        int priceR = colL - 10;
        // column heads
        int hy = t + 6;
        g.text(this.font, "KEY", tx, hy, DIM, false);
        g.text(this.font, "PRICE", priceR - this.font.width("PRICE"), hy, DIM, false);
        this.flat(g, "AMOUNT", (colL + colR) / 2, hy, DIM);
        g.fill(x0, hy + 11, x1, hy + 12, OLIVE_LIGHT);
        List<Component> tip = null;
        int y = hy + 15;
        for (PhoenixPacket.Offer offer : shop.offers()) {
            Crates.Kind kind = Crates.Kind.byIndex(offer.kind());
            if (kind == null) continue;
            int n = this.cart[kind.ordinal()];
            boolean rowHover = this.hover(x0, y, x1, y + ROW_H);
            g.fill(x0, y, x1, y + ROW_H, !offer.unlocked() ? 0x10000000 : rowHover ? 0x26000000 : 0x16000000);
            if (offer.unlocked() && n > 0) g.fill(x0, y, x0 + 2, y + ROW_H, ORANGE);
            if (offer.ready()) g.fill(x0, y, x0 + 2, y + ROW_H, GREEN);
            g.item(new ItemStack(kind.key.get()), x0 + 5, y + 4);
            if (offer.unlocked()) {
                g.text(this.font, kind.keyLabel, tx, y + 4, INK, false);
                g.text(this.font, "You have " + offer.have(), tx, y + 14, DIM, false);
                String price = GoldMoney.format(offer.price());
                g.text(this.font, price, priceR - this.font.width(price), y + 4, ORANGE, false);
                if (n > 0) {
                    String sub = "= " + GoldMoney.format(offer.price() * n);
                    g.text(this.font, sub, priceR - this.font.width(sub), y + 14, INK, false);
                }
                // - [n] +
                int by = y + 4;
                int kindIndex = kind.ordinal();
                this.stepButton(g, colL, by, colL + 16, "-", n > 0, () -> this.addToCart(kindIndex, -1));
                this.stepButton(g, colR - 16, by, colR, "+", n < PhoenixQuest.MAX_BUY, () -> this.addToCart(kindIndex, 1));
                g.fill(colL + 18, by, colR - 18, by + 16, 0xFF5E5A44);
                g.fill(colL + 19, by + 1, colR - 19, by + 15, 0xFFEFE6C6);
                this.flat(g, String.valueOf(n), (colL + colR) / 2, by + 4, n > 0 ? INK : DIM);
                if (this.hover(colL, by, colL + 16, by + 16) || this.hover(colR - 16, by, colR, by + 16)) {
                    tip = List.of(Component.literal("Shift-click: 5 at a time"));
                }
            } else {
                // the name, a LOCKED (or READY) tag, the mission under it
                g.text(this.font, kind.keyLabel, tx, y + 4, DIM, false);
                String tag = offer.ready() ? "READY" : "LOCKED";
                int tagX = tx + this.font.width(kind.keyLabel) + 6;
                g.fill(tagX - 2, y + 3, tagX + this.font.width(tag) + 2, y + 13, offer.ready() ? GREEN : RED);
                g.text(this.font, tag, tagX, y + 4, 0xFFF2EAC8, false);
                g.text(this.font, this.font.plainSubstrByWidth(offer.task(), colL - 8 - tx), tx, y + 14, INK, false);
                if (offer.ready()) {
                    this.smallButton(g, colL, y + 4, colR, "Report in", true, () -> send(PhoenixQuest.TURN_IN_CONTRACT, offer.kind()));
                } else {
                    String count = offer.done() + " / " + offer.goal();
                    this.flat(g, count, (colL + colR) / 2, y + 4, DIM);
                    int bw = colR - colL;
                    g.fill(colL, y + 15, colR, y + 19, 0x30000000);
                    g.fill(colL, y + 15, colL + (int) (bw * Math.min(1.0, offer.done() / (double) Math.max(1, offer.goal()))), y + 19, ORANGE);
                }
                if (rowHover && !offer.status().isEmpty()) {
                    tip = List.of(Component.literal(offer.status()), Component.literal("Report in to Grandpa Phoenix when it's done.").withStyle(s -> s.withColor(0xA0A0A0)));
                }
            }
            y += ROW_H + ROW_GAP;
        }
        // the bill: your gold, the total, Purchase
        int fy = t + H - 23 - 27;
        g.fill(x0, fy, x1, fy + 1, OLIVE_LIGHT);
        long total = this.total();
        boolean afford = shop.carried() >= total;
        g.text(this.font, "Your gold", x0 + 4, fy + 5, DIM, false);
        g.text(this.font, GoldMoney.format(shop.carried()), x0 + 4, fy + 15, INK, false);
        int mid = x0 + 110;
        g.text(this.font, "Total", mid, fy + 5, DIM, false);
        g.text(this.font, total == 0 ? "-" : GoldMoney.format(total), mid, fy + 15, total == 0 ? DIM : afford ? ORANGE : RED, false);
        if (total > 0 && !afford) g.text(this.font, "Not enough gold", mid + 60, fy + 15, RED, false);
        int pw = 84;
        this.button(g, x1 - pw, fy + 5, x1, "Purchase", total > 0 && afford, this::purchase);
        if (tip != null) g.setComponentTooltipForNextFrame(this.font, tip, this.mouseX, this.mouseY, ItemStack.EMPTY);
    }

    // centred text without a shadow (on the khaki paper)
    private void flat(GuiGraphicsExtractor g, String s, int cx, int y, int color) {
        g.text(this.font, s, cx - this.font.width(s) / 2, y, color, false);
    }

    private void stepButton(GuiGraphicsExtractor g, int x0, int y, int x1, String label, boolean on, Runnable action) {
        boolean hot = on && this.hover(x0, y, x1, y + 16);
        g.fill(x0, y, x1, y + 16, on ? OLIVE : 0x30000000);
        g.fill(x0 + 1, y + 1, x1 - 1, y + 15, hot ? OLIVE_LIGHT : on ? 0xFF5F6B3B : KHAKI_DARK);
        if (on) g.centeredText(this.font, label, (x0 + x1) / 2, y + 4, 0xFFF2EAC8);
        else this.flat(g, label, (x0 + x1) / 2, y + 4, DIM);
        if (on) this.spots.add(new Spot(x0, y, x1, y + 16, action));
    }

    private void smallButton(GuiGraphicsExtractor g, int x0, int y, int x1, String label, boolean on, Runnable action) {
        boolean hot = on && this.hover(x0, y, x1, y + 16);
        g.fill(x0, y, x1, y + 16, on ? OLIVE : 0x40000000);
        g.fill(x0 + 1, y + 1, x1 - 1, y + 15, hot ? OLIVE_LIGHT : on ? 0xFF5F6B3B : KHAKI_DARK);
        if (on) g.centeredText(this.font, label, (x0 + x1) / 2, y + 4, 0xFFF2EAC8);
        else this.flat(g, label, (x0 + x1) / 2, y + 4, DIM);
        if (on) this.spots.add(new Spot(x0, y, x1, y + 16, action));
    }

    private void button(GuiGraphicsExtractor g, int x0, int y, int x1, String label, boolean on, Runnable action) {
        boolean hot = on && this.hover(x0, y, x1, y + 18);
        g.fill(x0, y, x1, y + 18, on ? OLIVE : 0x40000000);
        g.fill(x0 + 1, y + 1, x1 - 1, y + 17, hot ? OLIVE_LIGHT : on ? 0xFF5F6B3B : KHAKI_DARK);
        if (on) g.centeredText(this.font, label, (x0 + x1) / 2, y + 5, 0xFFF2EAC8);
        else this.flat(g, label, (x0 + x1) / 2, y + 5, DIM);
        if (on) this.spots.add(new Spot(x0, y, x1, y + 18, action));
    }
}
