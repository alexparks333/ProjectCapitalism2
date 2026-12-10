package com.alexh.capitalism.client;

import com.alexh.capitalism.cases.Crates;
import com.alexh.capitalism.network.CaseActionPacket;
import com.alexh.capitalism.network.CasePacket;
import com.alexh.capitalism.network.CaseSpinPacket;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;

// A crate (Cases.md, cases/Crates), three steps on one dark screen:
//  1. PREVIEW: what could be inside, each prize on a tile with its tier's colour along the bottom (rarest last), how many
//     of its keys you have, and "Open" (lit with a key: it uses one up; the crate is a block, cases/CrateBlock, and stays).
//  2. SPIN: a long strip of items slides under an orange marker, fast then slower and slower, ticking at every item,
//     and stops on the prize (the server picked it already: network/CaseSpinPacket). Esc skips to the end.
//  3. RESULT: the prize, big, on its tier's colour, and "Claim" (closing the screen claims it too).
// The prize reaches your inventory when you claim it (CaseActionPacket CLAIM), or by itself a few seconds after.
public class CaseScreen extends Screen {

    private static final int W = 330;
    private static final int H = 200;
    private static final int CELL = 46;
    private static final long SPIN_MS = 6200;

    private static final int BG = 0xF0161A20;
    private static final int PANEL = 0xFF1F252D;
    private static final int EDGE = 0xFF3A434F;
    private static final int TEXT = 0xFFE6E9EE;
    private static final int DIM = 0xFF8D96A3;
    private static final int ORANGE = 0xFFE0662A;

    private enum Mode { PREVIEW, SPIN, RESULT }

    private Mode mode = Mode.PREVIEW;
    private CasePacket preview;
    private CaseSpinPacket reel;
    private long spinStart;
    private int lastCell = -1;
    private boolean claimed = true;

    private record Spot(int x0, int y0, int x1, int y1, Runnable action) {
    }

    private final List<Spot> spots = new ArrayList<>();

    private CaseScreen(CasePacket preview) {
        super(Component.literal(preview == null ? "Crate" : preview.name()));
        this.preview = preview;
    }

    // a crate's prizes: open its screen (or refresh it, while looking at it)
    public static void receive(CasePacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() instanceof CaseScreen open && open.mode == Mode.PREVIEW) open.preview = packet;
        else mc.gui.setScreen(new CaseScreen(packet));
    }

    // a crate opened: spin
    public static void spin(CaseSpinPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        CaseScreen screen = mc.gui.screen() instanceof CaseScreen open ? open : new CaseScreen(null);
        screen.reel = packet;
        screen.mode = Mode.SPIN;
        screen.spinStart = Util.getMillis();
        screen.lastCell = -1;
        screen.claimed = false;
        if (mc.gui.screen() != screen) mc.gui.setScreen(screen);
    }

    private static int tierColor(int tier) {
        Crates.Tier[] tiers = Crates.Tier.values();
        return 0xFF000000 | tiers[Mth.clamp(tier, 0, tiers.length - 1)].color;
    }

    private static String tierName(int tier) {
        Crates.Tier[] tiers = Crates.Tier.values();
        return tiers[Mth.clamp(tier, 0, tiers.length - 1)].label;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void claim() {
        if (!this.claimed) {
            this.claimed = true;
            ClientPacketDistributor.sendToServer(new CaseActionPacket(Crates.CLAIM, 0));
        }
    }

    @Override
    public void removed() {
        // closing the screen with a prize waiting takes it
        if (this.mode != Mode.PREVIEW) this.claim();
        super.removed();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        // Esc while it spins: straight to the prize
        if (event.isEscape() && this.mode == Mode.SPIN) {
            this.finishSpin();
            return true;
        }
        return super.keyPressed(event);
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

    private void finishSpin() {
        this.mode = Mode.RESULT;
        int tier = this.reel.tiers().get(this.reel.win());
        Minecraft mc = Minecraft.getInstance();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(tier >= Crates.Tier.COVERT.ordinal()
            ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.PLAYER_LEVELUP, tier >= Crates.Tier.CLASSIFIED.ordinal() ? 1.0F : 1.4F));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        this.spots.clear();
        int l = (this.width - W) / 2;
        int t = (this.height - H) / 2;
        g.fill(l - 2, t - 2, l + W + 2, t + H + 2, EDGE);
        g.fill(l, t, l + W, t + H, BG);
        g.fill(l, t, l + W, t + 22, PANEL);
        g.fill(l, t + 22, l + W, t + 23, ORANGE);
        String title = this.preview != null ? this.preview.name() : "Crate";
        g.text(this.font, title, l + 8, t + 8, TEXT, false);
        switch (this.mode) {
            case PREVIEW -> this.drawPreview(g, l, t, mouseX, mouseY);
            case SPIN -> this.drawSpin(g, l, t);
            case RESULT -> this.drawResult(g, l, t);
        }
    }

    // ── 1. what could be inside ──
    private void drawPreview(GuiGraphicsExtractor g, int l, int t, int mouseX, int mouseY) {
        CasePacket d = this.preview;
        String have = d.keyName() + "s: " + d.keys();
        g.text(this.font, have, l + W - 8 - this.font.width(have), t + 8, DIM, false);
        g.text(this.font, "Could be inside:", l + 10, t + 30, DIM, false);
        // the biggest tiles (up to 40) that fit every prize between the heading and the odds
        int gap = 4;
        int gy = t + 42;
        int roomH = (t + H - 56) - gy;
        int roomW = W - 20;
        int n = Math.max(1, d.prizes().size());
        int cols = 7;
        int tile = 0;
        for (int c = 7; c <= 12; c++) {
            int rows = (n + c - 1) / c;
            int fit = Math.min(40, Math.min((roomW - (c - 1) * gap) / c, (roomH - (rows - 1) * gap) / rows));
            if (fit > tile) {
                tile = fit;
                cols = c;
            }
        }
        int gx = l + (W - (cols * tile + (cols - 1) * gap)) / 2;
        ItemStack hovered = ItemStack.EMPTY;
        for (int i = 0; i < d.prizes().size(); i++) {
            CasePacket.PrizeView p = d.prizes().get(i);
            int x = gx + (i % cols) * (tile + gap);
            int y = gy + (i / cols) * (tile + gap);
            this.tile(g, x, y, tile, p.item(), p.tier());
            if (mouseX >= x && mouseX < x + tile && mouseY >= y && mouseY < y + tile) hovered = p.item();
        }
        // the odds, by tier
        int ly = t + H - 52;
        int lx = l + 10;
        for (Crates.Tier tier : Crates.Tier.values()) {
            String s = tier.label + " " + String.format("%.2f%%", tier.weight / 100.0);
            g.fill(lx, ly + 2, lx + 5, ly + 7, 0xFF000000 | tier.color);
            g.text(this.font, s, lx + 8, ly, DIM, false);
            lx += 12 + this.font.width(s);
            if (lx > l + W - 70) {
                lx = l + 10;
                ly += 10;
            }
        }
        boolean can = d.keys() > 0;
        String label = can ? "Open (uses 1 " + d.keyName() + ")" : "Need a " + d.keyName();
        this.button(g, l + W / 2 - 80, t + H - 28, l + W / 2 + 80, label, can,
            () -> ClientPacketDistributor.sendToServer(new CaseActionPacket(Crates.OPEN, d.kind())));
        if (!hovered.isEmpty()) g.setTooltipForNextFrame(this.font, hovered, mouseX, mouseY);
    }

    // a prize on a tile: dark, its tier's colour along the bottom, the item big in the middle
    private void tile(GuiGraphicsExtractor g, int x, int y, int size, ItemStack item, int tier) {
        int color = tierColor(tier);
        g.fill(x, y, x + size, y + size, PANEL);
        g.fillGradient(x, y + size / 2, x + size, y + size, 0x00000000, (color & 0x00FFFFFF) | 0x50000000);
        g.fill(x, y + size - 3, x + size, y + size, color);
        // the item 2x on a big tile, smaller on a small one
        float scale = Math.max(1.0F, Math.min(2.0F, (size - 6) / 16.0F));
        g.pose().pushMatrix();
        g.pose().translate(x + size / 2.0F - 8 * scale, y + size / 2.0F - 8 * scale - 2);
        g.pose().scale(scale, scale);
        g.item(item, 0, 0);
        g.pose().popMatrix();
        if (item.getCount() > 1) {
            String n = "x" + item.getCount();
            g.text(this.font, n, x + size - 2 - this.font.width(n), y + 2, TEXT, true);
        }
    }

    // ── 2. the reel ──
    private void drawSpin(GuiGraphicsExtractor g, int l, int t) {
        CaseSpinPacket r = this.reel;
        float p = Math.min(1.0F, (Util.getMillis() - this.spinStart) / (float) SPIN_MS);
        // ease out: fast at first, then slower and slower
        float eased = 1.0F - (float) Math.pow(1.0F - p, 4);
        int wx0 = l + 8;
        int wx1 = l + W - 8;
        int center = (wx0 + wx1) / 2;
        // where the strip stops: the prize's cell under the marker, a little off its middle
        float target = r.win() * CELL + CELL * (0.15F + r.stop() * 0.7F);
        float offset = target * eased;
        int y0 = t + 60;
        int y1 = y0 + CELL + 8;
        g.fill(wx0 - 1, y0 - 1, wx1 + 1, y1 + 1, EDGE);
        g.fill(wx0, y0, wx1, y1, 0xFF0E1116);
        g.enableScissor(wx0, y0, wx1, y1);
        for (int i = 0; i < r.reel().size(); i++) {
            float x = center - offset + i * CELL;
            if (x + CELL < wx0 || x > wx1) continue;
            this.tile(g, (int) x + 2, y0 + 4, CELL - 4, r.reel().get(i), r.tiers().get(i));
        }
        g.disableScissor();
        // the marker
        g.fill(center - 1, y0 - 6, center + 1, y1 + 6, ORANGE);
        g.fill(center - 4, y0 - 6, center + 4, y0 - 4, ORANGE);
        g.fill(center - 4, y1 + 4, center + 4, y1 + 6, ORANGE);
        // a tick each time an item passes the marker
        int cell = (int) (offset / CELL);
        if (cell != this.lastCell) {
            this.lastCell = cell;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT.value(), 1.6F, 0.35F));
        }
        g.centeredText(this.font, "Opening...", l + W / 2, y1 + 20, DIM);
        g.centeredText(this.font, "(Esc to skip)", l + W / 2, y1 + 32, 0xFF5A626D);
        if (p >= 1.0F) this.finishSpin();
    }

    // ── 3. the prize ──
    private void drawResult(GuiGraphicsExtractor g, int l, int t) {
        int win = this.reel.win();
        ItemStack prize = this.reel.reel().get(win);
        int tier = this.reel.tiers().get(win);
        int color = tierColor(tier);
        // a glow behind it
        g.fillGradient(l + 1, t + 24, l + W - 1, t + 120, 0x00000000, (color & 0x00FFFFFF) | 0x60000000);
        g.centeredText(this.font, "You got:", l + W / 2, t + 32, DIM);
        g.pose().pushMatrix();
        g.pose().translate(l + W / 2.0F - 32, t + 46);
        g.pose().scale(4.0F, 4.0F);
        g.item(prize, 0, 0);
        g.pose().popMatrix();
        String name = (prize.getCount() > 1 ? prize.getCount() + "x " : "") + prize.getHoverName().getString();
        g.centeredText(this.font, name, l + W / 2, t + 122, TEXT);
        g.centeredText(this.font, tierName(tier), l + W / 2, t + 134, color);
        this.button(g, l + W / 2 - 60, t + H - 30, l + W / 2 + 60, "Claim", true, () -> {
            this.claim();
            this.onClose();
        });
    }

    private void button(GuiGraphicsExtractor g, int x0, int y, int x1, String label, boolean on, Runnable action) {
        g.fill(x0, y, x1, y + 20, on ? ORANGE : EDGE);
        g.fill(x0 + 1, y + 1, x1 - 1, y + 19, on ? 0xFFB44E1C : PANEL);
        g.centeredText(this.font, label, (x0 + x1) / 2, y + 6, on ? TEXT : DIM);
        if (on) this.spots.add(new Spot(x0, y, x1, y + 20, action));
    }
}
