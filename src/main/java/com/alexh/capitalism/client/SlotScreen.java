package com.alexh.capitalism.client;

import com.alexh.capitalism.core.ModItems;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.friendsville.SlotMachine;
import com.alexh.capitalism.network.SlotActionPacket;
import com.alexh.capitalism.network.SlotPacket;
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
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

// A Lucky Shell slot machine (Friendsville.md > The Lucky Shell; friendsville/SlotMachine): a red-and-gold cabinet,
// the jackpot in lights on top, three reels behind glass, the pay table, and Spin buttons for 1, 5 and 10 gold. The
// server already knows how a spin ends (SlotPacket); the reels just roll there, stopping left to right, then the win
// shows. Flat text, no shadows.
public class SlotScreen extends Screen {

    private static final int W = 300, H = 214;
    private static final int RED = 0xFFB0202A, RED_DARK = 0xFF6A0E14, GOLD = 0xFFF0C040, GOLD_DARK = 0xFF9A6A10, CREAM = 0xFFFFF6E0;
    private static final long SPIN_MS = 2200;
    // what each symbol looks like, by SlotMachine.SYMBOLS' index
    private static final List<Supplier<ItemStack>> ICONS = List.of(
        () -> new ItemStack(Items.NAUTILUS_SHELL),
        () -> new ItemStack(ModItems.PINEAPPLE.get()),
        () -> new ItemStack(Items.COCOA_BEANS),
        () -> new ItemStack(Items.TROPICAL_FISH),
        () -> new ItemStack(Items.TOTEM_OF_UNDYING),
        () -> new ItemStack(Items.GOLD_BLOCK));

    private SlotPacket data;
    private long spinStart = -1;
    private List<Integer> shown = List.of(0, 1, 2);
    private boolean waiting;
    private boolean announced;

    private record Spot(int x0, int y0, int x1, int y1, Runnable action) {
    }

    private final List<Spot> spots = new ArrayList<>();

    private SlotScreen(SlotPacket data) {
        super(Component.literal("Slot Machine"));
        this.data = data;
    }

    public static void receive(SlotPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        SlotScreen screen;
        if (mc.gui.screen() instanceof SlotScreen open) {
            screen = open;
            screen.data = packet;
        } else {
            screen = new SlotScreen(packet);
            mc.gui.setScreen(screen);
        }
        screen.waiting = false;
        if (packet.spun()) {
            screen.spinStart = Util.getMillis();
            screen.announced = false;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private boolean spinning() {
        return this.spinStart >= 0 && Util.getMillis() - this.spinStart < SPIN_MS;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            for (Spot s : List.copyOf(this.spots)) {
                if (event.x() >= s.x0 && event.x() < s.x1 && event.y() >= s.y0 && event.y() < s.y1) {
                    s.action.run();
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void center(GuiGraphicsExtractor g, String s, int cx, int y, int color) {
        g.text(this.font, s, cx - this.font.width(s) / 2, y, color, false);
    }

    private void icon(GuiGraphicsExtractor g, int symbol, int x, int y, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.item(ICONS.get(Math.floorMod(symbol, ICONS.size())).get(), 0, 0);
        g.pose().popMatrix();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        this.spots.clear();
        int l = (this.width - W) / 2, t = (this.height - H) / 2, r = l + W, b = t + H;
        long now = Util.getMillis();
        // the cabinet
        g.fill(l - 3, t - 3, r + 3, b + 3, GOLD_DARK);
        g.fill(l - 2, t - 2, r + 2, b + 2, GOLD);
        g.fill(l, t, r, b, RED);
        g.fill(l + 4, t + 4, r - 4, t + 30, RED_DARK);
        // the marquee: chasing bulbs and the jackpot
        for (int i = 0; i < 24; i++) {
            int bx = l + 8 + i * ((W - 20) / 23);
            boolean lit = ((now / 150) + i) % 3 == 0;
            g.fill(bx, t + 6, bx + 3, t + 9, lit ? 0xFFFFF8C0 : 0xFF8A5A10);
            g.fill(bx, t + 25, bx + 3, t + 28, lit ? 0xFF8A5A10 : 0xFFFFF8C0);
        }
        this.center(g, "LUCKY SHELL  ·  JACKPOT  " + GoldMoney.format(this.data.jackpot()), l + W / 2, t + 13, GOLD);
        // the reels
        int rw = 56, rh = 60, gap = 10;
        int rx = l + (W - 3 * rw - 2 * gap) / 2, ry = t + 38;
        g.fill(rx - 5, ry - 5, rx + 3 * rw + 2 * gap + 5, ry + rh + 5, GOLD_DARK);
        long elapsed = this.spinStart < 0 ? Long.MAX_VALUE : now - this.spinStart;
        for (int i = 0; i < 3; i++) {
            int x0 = rx + i * (rw + gap);
            g.fill(x0, ry, x0 + rw, ry + rh, CREAM);
            g.fill(x0, ry, x0 + rw, ry + 6, 0x30000000);
            g.fill(x0, ry + rh - 6, x0 + rw, ry + rh, 0x30000000);
            long stopAt = SPIN_MS * (i + 2) / 4;
            boolean rolling = this.data.spun() && elapsed < stopAt;
            g.enableScissor(x0, ry, x0 + rw, ry + rh);
            if (rolling) {
                // symbols streaming down, faster then slowing as the reel nears its stop
                float speed = 0.9F - 0.6F * (float) elapsed / stopAt;
                float pos = elapsed * speed / 32F;
                int base = (int) Math.floor(pos);
                float off = pos - base;
                for (int k = -1; k <= 1; k++) {
                    int sym = Math.floorMod(base * 7 + i * 3 - k * 5, ICONS.size());
                    this.icon(g, sym, x0 + rw / 2 - 16, (int) (ry + rh / 2 - 16 + (k + off) * 34), 2.0F);
                }
            } else {
                int sym = this.data.spun() ? this.data.reels().get(i) : this.shown.get(i);
                this.icon(g, sym, x0 + rw / 2 - 16, ry + rh / 2 - 16, 2.0F);
            }
            g.disableScissor();
        }
        g.fill(rx - 5, ry + rh / 2 - 1, rx - 1, ry + rh / 2 + 1, GOLD);
        g.fill(rx + 3 * rw + 2 * gap + 1, ry + rh / 2 - 1, rx + 3 * rw + 2 * gap + 5, ry + rh / 2 + 1, GOLD);
        // the result
        boolean done = this.data.spun() && !this.spinning();
        if (done && !this.announced) {
            this.announced = true;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(
                this.data.won() > 0 ? SoundEvents.PLAYER_LEVELUP : SoundEvents.NOTE_BLOCK_BASS.value(), this.data.won() > 0 ? 1.2F : 0.6F));
        }
        int ly = ry + rh + 10;
        if (done) {
            String line = this.data.jackpotHit() ? "★ JACKPOT! ★  You won " + GoldMoney.format(this.data.won()) + "!"
                : this.data.won() > 0 ? "You won " + GoldMoney.format(this.data.won()) + "!" : "No luck this time.";
            boolean flash = this.data.jackpotHit() && (now / 250) % 2 == 0;
            this.center(g, line, l + W / 2, ly, this.data.won() > 0 ? (flash ? 0xFFFFFFFF : GOLD) : 0xFFE8B0B0);
        } else if (this.data.spun()) {
            this.center(g, "Spinning...", l + W / 2, ly, 0xFFFFE0E0);
        } else {
            this.center(g, "Pick your bet and spin!", l + W / 2, ly, 0xFFFFE0E0);
        }
        // the pay table
        int py = ly + 14;
        g.fill(l + 8, py - 2, r - 8, py + 34, RED_DARK);
        int[] pays = {5, 8, 15, 40, 100, 50};
        for (int i = 0; i < 6; i++) {
            int cx = l + 14 + (i % 3) * ((W - 28) / 3), cy = py + (i / 3) * 16;
            for (int k = 0; k < 3; k++) this.icon(g, i, cx + k * 9, cy, 0.55F);
            String txt = i == SlotMachine.JACKPOT ? "50x + POT" : pays[i] + "x";
            g.text(this.font, txt, cx + 30, cy + 1, GOLD, false);
        }
        // carried, and the buttons
        int by = b - 22;
        g.text(this.font, "You carry " + GoldMoney.format(this.data.carried()), l + 10, by + 4, CREAM, false);
        boolean can = !this.spinning() && !this.waiting;
        int bx = r - 10 - 3 * 62 + 4;
        for (int bet : SlotMachine.BETS) {
            boolean on = can && this.data.carried() >= GoldMoney.fromGold(bet);
            this.button(g, bx, by, 58, "Spin " + bet + "g", on, mouseX, mouseY, () -> {
                this.waiting = true;
                if (this.data.spun()) this.shown = this.data.reels();
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                ClientPacketDistributor.sendToServer(new SlotActionPacket(bet));
            });
            bx += 62;
        }
        g.text(this.font, "Two Shells: 1.5x", l + 10, by - 10, 0xFFE8C8C8, false);
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, String label, boolean on, int mouseX, int mouseY, Runnable action) {
        boolean hover = on && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 16;
        g.fill(x, y, x + w, y + 16, on ? GOLD_DARK : 0x40000000);
        g.fill(x + 1, y + 1, x + w - 1, y + 15, on ? (hover ? 0xFFFFE070 : GOLD) : 0x30FFFFFF);
        this.center(g, label, x + w / 2, y + 4, on ? RED_DARK : 0xFFB08080);
        if (on) this.spots.add(new Spot(x, y, x + w, y + 16, action));
    }
}
