package com.alexh.capitalism.client;

import com.alexh.capitalism.network.OlMayorActionPacket;
import com.alexh.capitalism.network.OlMayorPacket;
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
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;

// The Ol' Mayor's screen (OlMayor.md, town/OlMayorQuest): an old letter on parchment. "Chapter 3 of 6", the
// chapter's title, dots for every chapter (done / now / to come) and what he says (left); "What he needs" (right): the
// task, each thing with what you have of it, the reward, and the hand-in button (lit when it's all there). After the
// last chapter: his last words, and where his Old Trunk is (it's a real chest now: town/OlMayorTrunk, opened with his key).
// Everything comes from the server (network/OlMayorPacket); the button asks the server (OlMayorActionPacket), which
// answers with a fresh packet.
public class OlMayorScreen extends Screen {

    private static final int W = 320;
    private static final int H = 206;

    private static final int PAPER = 0xFFEADCBC;
    private static final int PAPER_DARK = 0xFFDCC9A2;
    private static final int EDGE = 0xFF5B3A1E;
    private static final int EDGE_LIGHT = 0xFF8A5E34;
    private static final int INK = 0xFF3B2A1A;
    private static final int DIM = 0xFF7A6248;
    private static final int GOLD = 0xFFB0801E;
    private static final int GREEN = 0xFF3E7D3A;

    private OlMayorPacket data;

    private record Spot(int x0, int y0, int x1, int y1, Runnable action) {
    }

    private final List<Spot> spots = new ArrayList<>();

    private OlMayorScreen(OlMayorPacket data) {
        super(Component.literal("The Ol' Mayor"));
        this.data = data;
    }

    // a fresh packet: update the open screen, or open it
    public static void receive(OlMayorPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() instanceof OlMayorScreen open) open.data = packet;
        else mc.gui.setScreen(new OlMayorScreen(packet));
    }

    private boolean done() {
        return this.data.chapter() >= this.data.total();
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
        ClientPacketDistributor.sendToServer(new OlMayorActionPacket(action, index));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        this.spots.clear();
        int l = (this.width - W) / 2;
        int t = (this.height - H) / 2;
        // the letter: a dark wooden frame, parchment, a darker band at the top
        g.fill(l - 3, t - 3, l + W + 3, t + H + 3, EDGE);
        g.fill(l - 2, t - 2, l + W + 2, t + H + 2, EDGE_LIGHT);
        g.fill(l, t, l + W, t + H, PAPER);
        g.fill(l, t, l + W, t + 22, PAPER_DARK);
        g.fill(l, t + 22, l + W, t + 23, EDGE_LIGHT);
        g.text(this.font, "The Ol' Mayor", l + 8, t + 8, INK, false);

        String sub = "His Story";
        g.text(this.font, sub, l + W - 8 - this.font.width(sub), t + 8, DIM, false);
        this.drawStory(g, l, t + 23);
    }

    private void drawStory(GuiGraphicsExtractor g, int l, int t) {
        OlMayorPacket d = this.data;
        int left = l + 10;
        int split = l + 186;
        int y = t + 8;
        // the chapter, and a dot for each one
        // "Chapter 3 of 8", then its title under it (too long for one line beside the box)
        g.text(this.font, this.done() ? "The End" : "Chapter " + (d.chapter() + 1) + " of " + d.total(), left, y, DIM, false);
        y += 10;
        if (!this.done()) {
            g.text(this.font, this.font.plainSubstrByWidth(d.title(), split - left - 8), left, y, GOLD, false);
            y += 11;
        }
        for (int i = 0; i < d.total(); i++) {
            int dx = left + i * 10;
            int color = i < d.chapter() ? GOLD : i == d.chapter() ? INK : 0x50000000;
            g.fill(dx, y, dx + 7, y + 7, color);
            g.fill(dx + 1, y + 1, dx + 6, y + 6, i < d.chapter() ? 0xFFE6C46A : i == d.chapter() ? 0xFF6E5A44 : PAPER_DARK);
        }
        y += 14;
        // what he says
        for (String said : d.story()) {
            for (FormattedCharSequence line : this.font.split(Component.literal("\"" + said + "\""), split - left - 8)) {
                g.text(this.font, line, left, y, INK, false);
                y += 10;
            }
            y += 4;
        }

        // what he needs (right)
        int x0 = split;
        int x1 = l + W - 10;
        int by = t + 8;
        g.fill(x0, by, x1, t + H - 23 - 10, 0x18000000);
        g.fill(x0, by, x1, by + 1, EDGE_LIGHT);
        int ry = by + 6;
        if (this.done()) {
            g.text(this.font, "Story complete!", x0 + 6, ry, GREEN, false);
            ry += 14;
            for (FormattedCharSequence line : this.font.split(Component.literal("Every chapter done. Keep his key on you and right-click "
                + "his Old Trunk to see what he sells. He only takes Raw Cod."), x1 - x0 - 12)) {
                g.text(this.font, line, x0 + 6, ry, INK, false);
                ry += 10;
            }
            return;
        }
        g.text(this.font, "WHAT HE NEEDS", x0 + 6, ry, DIM, false);
        ry += 12;
        for (FormattedCharSequence line : this.font.split(Component.literal(d.task()), x1 - x0 - 12)) {
            g.text(this.font, line, x0 + 6, ry, INK, false);
            ry += 10;
        }
        ry += 4;
        for (OlMayorPacket.Need need : d.needs()) {
            boolean ok = need.have() >= need.need();
            String count = Math.min(need.have(), need.need()) + " / " + need.need();
            g.text(this.font, (ok ? "✔ " : "• ") + this.font.plainSubstrByWidth(need.what(), x1 - x0 - 24 - this.font.width(count)), x0 + 6, ry, ok ? GREEN : INK, false);
            g.text(this.font, count, x1 - 6 - this.font.width(count), ry, ok ? GREEN : DIM, false);
            ry += 11;
        }
        ry += 4;
        g.text(this.font, d.reward() > 0 ? "Reward: " + d.reward() + " gold" : "Reward: ...trust him", x0 + 6, ry, GOLD, false);
        String label = d.kind() >= OlMayorPacket.PAY ? "Give " + (d.kind() - OlMayorPacket.PAY) + " gold"
            : d.kind() == OlMayorPacket.HUNT ? "Tell him" : "Hand it over";
        this.button(g, x0 + 6, t + H - 23 - 34, x1 - 6, label, d.ready(), () -> send(OlMayorQuest.TURN_IN, 0));
    }

    private void button(GuiGraphicsExtractor g, int x0, int y, int x1, String label, boolean on, Runnable action) {
        g.fill(x0, y, x1, y + 18, on ? EDGE : 0x40000000);
        g.fill(x0 + 1, y + 1, x1 - 1, y + 17, on ? 0xFF7A4E26 : PAPER_DARK);
        g.centeredText(this.font, label, (x0 + x1) / 2, y + 5, on ? 0xFFF6E7C4 : DIM);
        if (on) this.spots.add(new Spot(x0, y, x1, y + 18, action));
    }

}
