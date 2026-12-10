package com.alexh.capitalism.client;

import com.alexh.capitalism.casino.Wheel;
import com.alexh.capitalism.casino.WheelMenu;
import com.alexh.capitalism.economy.GoldMoney;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.ArrayList;
import java.util.List;

// The Big Wheel's betting screen (casino/WheelMenu; Casino.md): an old pub's gambling table, worn green baize in a
// dark oak frame with tarnished brass.
//  - Along the top: the round (a draining bar: "BETS CLOSE IN 23s"; "SPINNING..."; "LANDED ON 5!") and the last results.
//  - A card per number (its colour, what it pays, how often it's on the wheel) with its BET SLOT: drop gold in. While
//    the wheel spins and shows where it landed the slots are LOCKED (a padlock over them); the winning card lights up.
//  - YOUR WINNINGS: a tray of slots your winnings land in. Take them whenever you like.
//  - Your inventory below.
// No blur behind it, so you can still watch the wheel.
public class WheelScreen extends AbstractContainerScreen<WheelMenu> {

    static final int W = 216, H = 250;
    // an old pub's gambling table: dark oak, worn green baize, tarnished brass
    private static final int GOLD = 0xFFB89860, GOLD_DARK = 0xFF5E4626, GOLD_LIGHT = 0xFFD8C08C, WOOD = 0xFF2E1E14,
        WOOD_DARK = 0xFF17100A, FELT = 0xFF263C2C, FELT_DARK = 0xFF1A2C20, TEXT = 0xFFE6DCC4, DIM = 0xFF9AA894;
    private static final int CARD_W = 36, CARD_Y = 40, CARD_H = 70;

    private int ticks;

    public WheelScreen(WheelMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, W, H);
        this.inventoryLabelX = WheelMenu.INV_X;
        this.inventoryLabelY = WheelMenu.INV_Y - 11;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.ticks++;
        if (this.minecraft != null && this.minecraft.player != null && this.minecraft.player.getVehicle() == null) this.onClose();
    }

    // no blur: you watch the wheel through it
    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        int l = this.leftPos, t = this.topPos;
        float time = this.ticks + a;
        Wheel.Phase phase = this.menu.phase();
        List<Integer> history = this.menu.history();
        int landed = phase == Wheel.Phase.RESULT && !history.isEmpty() ? history.get(0) : -1;

        // the frame: mahogany, a gold inlay, then the felt with a fine weave
        g.fill(l - 5, t - 5, l + W + 5, t + H + 5, 0xFF0A0402);
        g.fill(l - 4, t - 4, l + W + 4, t + H + 4, WOOD_DARK);
        g.fill(l - 3, t - 3, l + W + 3, t + H + 3, WOOD);
        for (int x = l - 3; x < l + W + 3; x += 5) g.fill(x, t - 3, x + 1, t + H + 3, 0x18000000);
        g.fill(l - 1, t - 1, l + W + 1, t + H + 1, GOLD_DARK);
        g.fill(l, t, l + W, t + H, GOLD);
        g.fill(l + 1, t + 1, l + W - 1, t + H - 1, FELT);
        for (int y = 1; y < H - 1; y += 2) g.fill(l + 1, t + y, l + W - 1, t + y + 1, 0x14000000);
        for (int x = 1; x < W - 1; x += 3) g.fill(l + x, t + 1, l + x + 1, t + H - 1, 0x0C000000);
        // a soft light in the middle of the felt
        for (int r = 0; r < 6; r++) g.fill(l + 20 + r * 6, t + 36 + r * 2, l + W - 20 - r * 6, t + 116 - r * 2, 0x06FFFFFF);
        // gold corner pieces
        corner(g, l + 1, t + 1, 1, 1);
        corner(g, l + W - 2, t + 1, -1, 1);
        corner(g, l + 1, t + H - 2, 1, -1);
        corner(g, l + W - 2, t + H - 2, -1, -1);

        // the round: a bar that drains while bets are open
        int bx = l + 10, by = t + 17, bw = W - 20, bh = 11;
        g.fill(bx - 1, by - 1, bx + bw + 1, by + bh + 1, GOLD_DARK);
        g.fill(bx, by, bx + bw, by + bh, 0xFF07190D);
        switch (phase) {
            case BETTING -> {
                float left = Math.min(1.0F, this.menu.secondsLeft() / (Wheel.BETTING_TICKS / 20.0F));
                int fw = (int) (bw * left);
                int col = this.menu.secondsLeft() <= 5 ? ((this.ticks / 4) % 2 == 0 ? 0xFF9A4A30 : 0xFF7A3A24) : 0xFF4E7A44;
                g.fill(bx, by, bx + fw, by + bh, col);
                g.fill(bx, by, bx + fw, by + 2, 0x40FFFFFF);
            }
            case SPINNING -> {
                // gold stripes racing along
                for (int x = 0; x < bw; x++) {
                    if (((x + (int) (time * 2)) / 6) % 2 == 0) g.fill(bx + x, by, bx + x + 1, by + bh, 0xFF7A6438);
                    else g.fill(bx + x, by, bx + x + 1, by + bh, 0xFF5E4A28);
                }
            }
            case RESULT -> g.fill(bx, by, bx + bw, by + bh, 0xFF000000 | Wheel.color(landed));
        }
        Component status = switch (phase) {
            case BETTING -> Component.literal("BETS CLOSE IN " + this.menu.secondsLeft() + "s");
            case SPINNING -> Component.literal("NO MORE BETS  •  SPINNING...");
            case RESULT -> Component.literal("LANDED ON " + landed + "!");
        };
        int ink = phase == Wheel.Phase.RESULT && (landed == 1 || landed == 20) ? 0xFF2A1A08 : 0xFFFFFFFF;
        this.ctext(g, status.copy().withStyle(ChatFormatting.BOLD), l + W / 2, by + 2, ink);

        // the last results: little chips
        int hx = l + 10;
        g.text(this.font, Component.literal("Last:"), hx, t + 31, DIM, false);
        hx += this.font.width("Last:") + 3;
        for (int i = 0; i < history.size(); i++) {
            int n = history.get(i);
            String s = String.valueOf(n);
            int cw = Math.max(11, this.font.width(s) + 5);
            if (hx + cw > l + W - 10) break;
            g.fill(hx, t + 30, hx + cw, t + 39, GOLD_DARK);
            g.fill(hx + 1, t + 30, hx + cw - 1, t + 38, 0xFF000000 | Wheel.color(n));
            this.ctext(g, Component.literal(s), hx + cw / 2, t + 30, n == 1 || n == 20 ? 0xFF2A1A08 : 0xFFFFFFFF);
            hx += cw + 2;
        }

        // a card per number
        for (int i = 0; i < WheelMenu.BETS; i++) {
            int n = Wheel.NUMBERS[i];
            int color = 0xFF000000 | Wheel.COLORS[i];
            int sx = l + WheelMenu.BET_X + i * WheelMenu.BET_STEP;
            int cx = sx + 8 - CARD_W / 2, cy = t + CARD_Y + 2;
            boolean won = n == landed;
            if (won && (this.ticks / 3) % 2 == 0) g.fill(cx - 3, cy - 3, cx + CARD_W + 3, cy + CARD_H + 3, GOLD_LIGHT);
            g.fill(cx - 1, cy - 1, cx + CARD_W + 1, cy + CARD_H + 1, won ? GOLD_LIGHT : GOLD_DARK);
            g.fill(cx, cy, cx + CARD_W, cy + CARD_H, FELT_DARK);
            // the number on a badge of its colour
            g.fill(cx + 2, cy + 2, cx + CARD_W - 2, cy + 20, darker(color));
            g.fill(cx + 3, cy + 3, cx + CARD_W - 3, cy + 19, color);
            g.fill(cx + 3, cy + 3, cx + CARD_W - 3, cy + 6, 0x30FFFFFF);
            boolean darkInk = n == 1 || n == 20;
            g.pose().pushMatrix();
            g.pose().translate(cx + CARD_W / 2.0F, cy + 6.5F);
            g.pose().scale(1.5F, 1.5F);
            this.ctext(g, Component.literal(String.valueOf(n)).withStyle(ChatFormatting.BOLD), 0, 0, darkInk ? 0xFF2A1A08 : 0xFFFFFFFF);
            g.pose().popMatrix();
            this.small(g, Component.literal("pays " + (n + 1) + "x"), cx + CARD_W / 2, cy + 23, TEXT);
            this.small(g, Component.literal(Wheel.count(n) + " of 25"), cx + CARD_W / 2, cy + 32, DIM);
            // the slot
            int slotY = t + WheelMenu.BET_Y;
            g.fill(sx - 2, slotY - 2, sx + 18, slotY + 18, GOLD);
            g.fill(sx - 1, slotY - 1, sx + 17, slotY + 17, 0xFF06120A);
            g.fill(sx, slotY, sx + 16, slotY + 16, 0xFF1C3A24);
            // what's on it
            long bet = this.menu.betOn(i);
            String amount = bet > 0 ? GoldMoney.format(bet) : "-";
            if (this.font.width(amount) * 0.75F > CARD_W - 2) amount = (bet / 9) + "g";
            this.small(g, Component.literal(amount), cx + CARD_W / 2, slotY + 20, bet > 0 ? GOLD_LIGHT : DIM);
        }

        // your winnings: a tray
        int wx = l + WheelMenu.WIN_X, wy = t + WheelMenu.WIN_Y;
        g.fill(wx - 5, wy - 5, wx + WheelMenu.WINNINGS * 18 + 3, wy + 21, GOLD_DARK);
        g.fill(wx - 4, wy - 4, wx + WheelMenu.WINNINGS * 18 + 2, wy + 20, WOOD);
        g.fill(wx - 3, wy - 3, wx + WheelMenu.WINNINGS * 18 + 1, wy + 19, WOOD_DARK);
        for (int i = 0; i < WheelMenu.WINNINGS; i++) {
            int sx = wx + i * 18;
            g.fill(sx - 1, wy - 1, sx + 17, wy + 17, GOLD_DARK);
            g.fill(sx, wy, sx + 16, wy + 16, 0xFF2A1408);
        }
        // the inventory's slots
        for (int i = WheelMenu.SIZE; i < this.menu.slots.size(); i++) {
            Slot slot = this.menu.slots.get(i);
            g.fill(l + slot.x - 1, t + slot.y - 1, l + slot.x + 17, t + slot.y + 17, 0xFF06120A);
            g.fill(l + slot.x, t + slot.y, l + slot.x + 16, t + slot.y + 16, 0xFF24452E);
        }
    }

    // drawn over the items: a padlock on each bet slot while they're locked
    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        int l = this.leftPos, t = this.topPos;
        if (!this.menu.open()) {
            for (int i = 0; i < WheelMenu.BETS; i++) {
                int sx = l + WheelMenu.BET_X + i * WheelMenu.BET_STEP, sy = t + WheelMenu.BET_Y;
                g.fill(sx, sy, sx + 16, sy + 16, 0x90000000);
                padlock(g, sx + 4, sy + 3);
            }
        }
        List<FormattedCharSequence> tip = new ArrayList<>();
        for (int i = 0; i < WheelMenu.BETS; i++) {
            int sx = l + WheelMenu.BET_X + i * WheelMenu.BET_STEP;
            int cx = sx + 8 - CARD_W / 2;
            if (mouseX >= cx && mouseX < cx + CARD_W && mouseY >= t + CARD_Y && mouseY < t + CARD_Y + CARD_H + 2) {
                int n = Wheel.NUMBERS[i];
                line(tip, "Bet on " + n, GOLD);
                line(tip, "Drop gold in the slot (nuggets, ingots, blocks).", TEXT);
                line(tip, "If it lands on " + n + " you get your bet back", TEXT);
                line(tip, "plus " + n + "x your bet.", TEXT);
                if (!this.menu.open()) line(tip, "Locked while the wheel spins.", 0xFFE07060);
            }
        }
        int wx = l + WheelMenu.WIN_X, wy = t + WheelMenu.WIN_Y;
        if (mouseX >= wx - 4 && mouseX < wx + WheelMenu.WINNINGS * 18 + 2 && mouseY >= wy - 4 && mouseY < wy + 20
            && this.hoveredSlot != null && !this.hoveredSlot.hasItem()) {
            line(tip, "Your winnings", GOLD);
            line(tip, "What you win lands here. Yours alone:", TEXT);
            line(tip, "it waits for you if you get up.", TEXT);
        }
        if (!tip.isEmpty() && (this.hoveredSlot == null || !this.hoveredSlot.hasItem())) g.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int xm, int ym) {
        this.ctext(g, Component.literal("THE BIG WHEEL").withStyle(ChatFormatting.BOLD), W / 2, 6, GOLD);
        long total = 0;
        for (int i = 0; i < WheelMenu.BETS; i++) total += this.menu.betOn(i);
        String bets = total > 0 ? "On the table: " + GoldMoney.format(total) : "Drop gold on a number";
        g.text(this.font, Component.literal(bets), W - 10 - this.font.width(bets), this.inventoryLabelY, total > 0 ? GOLD_LIGHT : DIM, false);
        this.ctext(g, Component.literal("YOUR WINNINGS").withStyle(ChatFormatting.BOLD), W / 2, WheelMenu.WIN_Y - 13, GOLD);
        g.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, DIM, false);
    }

    // text centred on x, plain (no shadow: easier to read)
    private void ctext(GuiGraphicsExtractor g, Component text, int x, int y, int color) {
        g.text(this.font, text, x - this.font.width(text) / 2, y, color, false);
    }

    // smaller text (three quarters), centred, plain: fits a card
    private void small(GuiGraphicsExtractor g, Component text, int x, int y, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.75F, 0.75F);
        g.text(this.font, text, -this.font.width(text) / 2, 0, color, false);
        g.pose().popMatrix();
    }

    private static void corner(GuiGraphicsExtractor g, int x, int y, int dx, int dy) {
        for (int k = 0; k < 7; k++) {
            g.fill(Math.min(x, x + dx * k), y, Math.max(x, x + dx * k) + 1, y + 1, GOLD_LIGHT);
            g.fill(x, Math.min(y, y + dy * k), x + 1, Math.max(y, y + dy * k) + 1, GOLD_LIGHT);
        }
        g.fill(Math.min(x + dx * 2, x + dx * 3), Math.min(y + dy * 2, y + dy * 3), Math.max(x + dx * 2, x + dx * 3) + 1, Math.max(y + dy * 2, y + dy * 3) + 1, GOLD);
    }

    // a little gold padlock (8 x 10)
    private static void padlock(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x + 2, y, x + 6, y + 1, GOLD);
        g.fill(x + 1, y + 1, x + 2, y + 4, GOLD);
        g.fill(x + 6, y + 1, x + 7, y + 4, GOLD);
        g.fill(x, y + 4, x + 8, y + 10, GOLD_DARK);
        g.fill(x + 1, y + 4, x + 7, y + 9, GOLD);
        g.fill(x + 3, y + 6, x + 5, y + 8, 0xFF3A2A0C);
    }

    private static int darker(int argb) {
        int r = (argb >> 16 & 0xFF) * 6 / 10, gg = (argb >> 8 & 0xFF) * 6 / 10, b = (argb & 0xFF) * 6 / 10;
        return 0xFF000000 | r << 16 | gg << 8 | b;
    }

    private static void line(List<FormattedCharSequence> tip, String s, int color) {
        tip.add(Component.literal(s).withColor(color & 0xFFFFFF).getVisualOrderText());
    }
}
