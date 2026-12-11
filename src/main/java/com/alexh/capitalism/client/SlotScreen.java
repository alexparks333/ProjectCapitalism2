package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.friendsville.SlotMachine;
import com.alexh.capitalism.network.SlotActionPacket;
import com.alexh.capitalism.network.SlotPacket;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

// A Lucky Shell slot machine (Friendsville.md > The Lucky Shell; friendsville/SlotMachine). The server decides every
// spin; this screen only shows it, like a real three-reel machine:
//  - Each reel is an endless strip of symbols (SYMBOLS: tools/make_slot_symbols.ps1), scrolling down past a payline,
//    the symbols above and below the line showing too. Pull the lever (or Spin, or Space) and all three spin up
//    together at once (before the server has even answered). When the answer comes, each reel is given a stop: it
//    keeps its speed, then slows down smoothly and lands EXACTLY on its symbol (the strip's square at that spot is set
//    to the server's symbol, far enough ahead that it was never on screen), left to right, with a little bounce and a
//    thunk. A tick plays as each symbol passes the line.
//  - If the first two reels match, the third teases: it spins on a while longer, its frame flashing.
//  - Then the result: winning symbols pulse in gold, the win counts up with coin sounds; a big win (10x the bet or
//    more) rains coins, and the jackpot lights the whole marquee.
//  - A refused spin (not enough gold, too soon) lands the reels where they are; no answer in 4 seconds does too.
// Bets 1, 5 or 10 gold (the last one is remembered). The reels' motion is plain kinematics: speed up, cruise at SPEED,
// then slow at a steady rate so the reel stops right on its square.
public class SlotScreen extends Screen {

    private static final Identifier SYMBOLS = Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/gui/slot_symbols.png");
    private static final int W = 320, H = 244;
    private static final int RED = 0xFFB0202A, RED_DARK = 0xFF6A0E14, RED_DEEP = 0xFF4A080C, GOLD = 0xFFF0C040, GOLD_DARK = 0xFF9A6A10,
        GOLD_LIGHT = 0xFFFFE890, CREAM = 0xFFFFF6E0, CHROME = 0xFFD8DCE4, CHROME_DARK = 0xFF7A808C;

    // reel geometry: a symbol every CELL pixels down the strip, three reels REEL_W wide, REEL_H tall
    private static final int CELL = 36, SYM = 32, REEL_W = 58, REEL_H = 96, REEL_GAP = 12;
    // motion (symbols per millisecond, milliseconds)
    private static final double SPEED = 0.016;
    private static final long ACCEL_MS = 240, FIRST_STOP_MS = 950, STAGGER_MS = 480, DECEL_MS = 640, TEASE_MS = 1150,
        BOUNCE_MS = 220, MIN_AFTER_ANSWER_MS = 300, NO_ANSWER_MS = 4000, LEVER_MS = 520;

    private static int bet = SlotMachine.BETS.get(0);

    // the last settled state (jackpot, what they carry), and the spin being shown (null when none)
    private SlotPacket data;
    private @Nullable SlotPacket result;
    private final Reel[] reels = {new Reel(0), new Reel(1), new Reel(2)};
    private boolean waiting;
    private long spinStart = -1;
    private long finishedAt = -1;
    private boolean tease;
    private String status = "Pick your bet and pull the lever!";
    private long leverAt = -1;
    private int lastCountTick = -1;
    private final List<Coin> coins = new ArrayList<>();
    private final Random rnd = new Random();

    private record Spot(int x0, int y0, int x1, int y1, Runnable action) {
    }

    private record Coin(float x, float y, float vx, float vy, long born, int size) {
    }

    private final List<Spot> spots = new ArrayList<>();

    private SlotScreen(SlotPacket data) {
        super(Component.literal("Slot Machine"));
        this.data = data;
    }

    // ── a reel ──────────────────────────────────────────────────────────────

    // One reel: an endless strip (square k holds symbolAt(k)); `rest` is the square on the line when it's still.
    private final class Reel {
        final int index;
        // the squares the server set (where the reel stops) and kept from before
        final Map<Long, Integer> set = new HashMap<>();
        long rest = 0;
        boolean spinning;
        long start;
        // the stop: when it starts slowing, from where, to which square, how long it takes; -1 = not planned yet
        long decelStart = -1, decelMs;
        double decelFrom;
        long target;
        boolean landedSounded;
        int lastTick = Integer.MIN_VALUE;

        Reel(int index) {
            this.index = index;
        }

        // the strip: a weighted mix like the real odds, the same every time for the same square
        int symbolAt(long k) {
            Integer fixed = this.set.get(k);
            if (fixed != null) return fixed;
            long h = k * 0x9E3779B97F4A7C15L + (this.index + 1) * 0xBF58476D1CE4E5B9L;
            h ^= (h >>> 31);
            h *= 0x94D049BB133111EBL;
            h ^= (h >>> 29);
            int r = (int) Math.floorMod(h, 40L);
            for (int s = 0; s < SlotMachine.WEIGHTS.length; s++) {
                r -= SlotMachine.WEIGHTS[s];
                if (r < 0) return s;
            }
            return 0;
        }

        // where it'd be cruising at time `t` (accelerating for ACCEL_MS first)
        double cruise(long t) {
            long u = t - this.start;
            if (u <= 0) return this.rest;
            if (u < ACCEL_MS) return this.rest + 0.5 * SPEED * u * u / ACCEL_MS;
            return this.rest + SPEED * (u - ACCEL_MS / 2.0);
        }

        void spin(long now) {
            this.spinning = true;
            this.start = now;
            this.decelStart = -1;
            this.landedSounded = false;
            // keep only the square it's resting on (so what's showing doesn't change as it starts)
            int showing = this.symbolAt(this.rest);
            this.set.clear();
            this.set.put(this.rest, showing);
            this.lastTick = (int) this.rest;
        }

        // Plans the stop: slows from `from` (a time it's cruising) and lands exactly on a square holding `symbol`
        // (-1: whatever's there). The square is at least half a slowdown ahead, so it was never on screen.
        void stop(long from, int symbol) {
            from = Math.max(from, this.start + ACCEL_MS);
            this.decelStart = from;
            this.decelFrom = this.cruise(from);
            this.target = (long) Math.ceil(this.decelFrom + SPEED * DECEL_MS / 2.0);
            // a steady slowdown from SPEED to 0 covers SPEED * time / 2: so the time that ends right on the square
            this.decelMs = Math.round(2 * (this.target - this.decelFrom) / SPEED);
            if (symbol >= 0) this.set.put(this.target, symbol);
        }

        boolean planned() {
            return this.decelStart >= 0;
        }

        long landsAt() {
            return this.decelStart + this.decelMs;
        }

        boolean landed(long now) {
            return !this.spinning || (this.planned() && now >= this.landsAt());
        }

        // the strip's position on the line now (a fraction = between squares)
        double pos(long now) {
            if (!this.spinning) return this.rest;
            if (!this.planned() || now < this.decelStart) return this.cruise(now);
            long u = now - this.decelStart;
            if (u < this.decelMs) return this.decelFrom + SPEED * u - 0.5 * (SPEED / this.decelMs) * u * u;
            long b = u - this.decelMs;
            // the bounce: on past the line a touch, and back
            if (b < BOUNCE_MS) return this.target + 0.14 * Math.sin(Math.PI * b / BOUNCE_MS) * (1 - (double) b / BOUNCE_MS);
            return this.target;
        }

        double speed(long now) {
            if (!this.spinning) return 0;
            if (!this.planned() || now < this.decelStart) {
                long u = now - this.start;
                return u < ACCEL_MS ? SPEED * Math.max(0, u) / ACCEL_MS : SPEED;
            }
            long u = now - this.decelStart;
            return u < this.decelMs ? SPEED * (1 - (double) u / this.decelMs) : 0;
        }

        // once it's landed and bounced: settle on the square
        void settle(long now) {
            if (this.spinning && this.planned() && now >= this.landsAt() + BOUNCE_MS) {
                this.spinning = false;
                this.rest = this.target;
            }
        }

        int onLine() {
            return this.symbolAt(this.spinning ? this.target : this.rest);
        }
    }

    // ── packets in, spins out ────────────────────────────────────────────────

    public static void receive(SlotPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() instanceof SlotScreen open) {
            open.answer(packet);
        } else {
            SlotScreen screen = new SlotScreen(packet);
            mc.gui.setScreen(screen);
        }
    }

    // The server's answer: a spin to show, or (unspun) the machine's state, which also stops a refused spin.
    private void answer(SlotPacket packet) {
        long now = Util.getMillis();
        if (!this.waiting) {
            if (!packet.spun()) this.data = packet;
            return;
        }
        this.waiting = false;
        if (!packet.spun()) {
            // refused (not enough gold, too soon): the reels just run down where they are
            this.data = packet;
            this.result = null;
            for (int i = 0; i < 3; i++) this.reels[i].stop(Math.max(now, this.spinStart + ACCEL_MS) + i * 140L, -1);
            this.status = packet.carried() < GoldMoney.fromGold(bet) ? "Not enough gold for that bet." : "Easy there! One spin at a time.";
            return;
        }
        this.result = packet;
        List<Integer> r = packet.reels();
        // a pair on the first two (not Shells: two of those already pay) makes the third reel tease
        this.tease = r.get(0).equals(r.get(1)) && r.get(0) != SlotMachine.SHELL;
        for (int i = 0; i < 3; i++) {
            long planned = this.spinStart + FIRST_STOP_MS + i * STAGGER_MS + (i == 2 && this.tease ? TEASE_MS : 0);
            long earliest = now + MIN_AFTER_ANSWER_MS + i * STAGGER_MS + (i == 2 && this.tease ? TEASE_MS : 0);
            this.reels[i].stop(Math.max(planned, earliest), r.get(i));
        }
    }

    private boolean busy() {
        if (this.waiting) return true;
        long now = Util.getMillis();
        for (Reel reel : this.reels) if (reel.spinning) return true;
        return this.result != null && this.finishedAt >= 0 && now - this.finishedAt < 350;
    }

    private boolean canSpin() {
        return !this.busy() && this.data.carried() >= GoldMoney.fromGold(bet);
    }

    private void spin() {
        if (!this.canSpin()) return;
        long now = Util.getMillis();
        this.waiting = true;
        this.spinStart = now;
        this.leverAt = now;
        this.finishedAt = -1;
        this.result = null;
        this.tease = false;
        this.lastCountTick = -1;
        this.coins.clear();
        this.status = "Spinning...";
        for (Reel reel : this.reels) reel.spin(now);
        play(SoundEvents.PISTON_CONTRACT, 1.6F, 0.35F);
        play(SoundEvents.UI_BUTTON_CLICK.value(), 0.8F, 0.6F);
        ClientPacketDistributor.sendToServer(new SlotActionPacket(bet));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_SPACE || event.key() == InputConstants.KEY_RETURN) {
            this.spin();
            return true;
        }
        return super.keyPressed(event);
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

    // ── each frame: move things on, then draw ────────────────────────────────

    private void update(long now) {
        // no answer at all: stop where they are
        if (this.waiting && now - this.spinStart > NO_ANSWER_MS) {
            this.waiting = false;
            for (int i = 0; i < 3; i++) this.reels[i].stop(now + i * 140L, -1);
            this.status = "The machine jammed. Try again!";
        }
        // ticks as symbols cross the line, a thunk as each reel lands
        boolean ticked = false;
        for (Reel reel : this.reels) {
            if (!reel.spinning) continue;
            int square = (int) Math.floor(reel.pos(now) + 0.5);
            if (square != reel.lastTick) {
                reel.lastTick = square;
                if (!ticked && !reel.landed(now)) {
                    boolean teasing = this.tease && reel.index == 2 && this.reels[1].landed(now);
                    play(SoundEvents.NOTE_BLOCK_HAT.value(), teasing ? 1.4F + 0.4F * (float) Math.min(1, (now - this.reels[1].landsAt()) / (double) TEASE_MS) : 1.1F + reel.index * 0.12F,
                        teasing ? 0.35F : 0.16F);
                    ticked = true;
                }
            }
            if (reel.planned() && reel.landed(now) && !reel.landedSounded) {
                reel.landedSounded = true;
                play(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 0.75F + reel.index * 0.08F, 0.7F);
                play(SoundEvents.WOODEN_BUTTON_CLICK_ON, 0.7F, 0.5F);
            }
            reel.settle(now);
        }
        // all stopped: the result
        boolean allDone = !this.waiting && this.result != null;
        for (Reel reel : this.reels) allDone &= !reel.spinning;
        if (allDone && this.finishedAt < 0) this.finish(now);
        else if (!this.waiting && this.result == null && this.spinStart >= 0 && this.finishedAt < 0) {
            boolean stopped = true;
            for (Reel reel : this.reels) stopped &= !reel.spinning;
            if (stopped) this.finishedAt = now;
        }
        // the win counting up, a coin sound per step
        if (this.result != null && this.finishedAt >= 0 && this.result.won() > 0) {
            long countMs = this.countMs();
            int step = (int) Math.min(12, (now - this.finishedAt) * 12 / countMs);
            if (step > this.lastCountTick) {
                this.lastCountTick = step;
                if (step < 12) play(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.9F + step * 0.06F, 0.3F);
                else play(SoundEvents.PLAYER_LEVELUP, this.result.jackpotHit() ? 0.8F : 1.2F, 0.6F);
            }
        }
    }

    private void finish(long now) {
        SlotPacket r = this.result;
        this.finishedAt = now;
        this.data = r;
        if (r.won() <= 0) {
            this.status = "No luck this time.";
            play(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6F, 0.6F);
            return;
        }
        long stake = GoldMoney.fromGold(bet);
        this.status = r.jackpotHit() ? "JACKPOT!" : r.won() >= stake * 10 ? "BIG WIN!" : "Winner!";
        if (r.jackpotHit()) play(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 0.8F);
    }

    private long countMs() {
        SlotPacket r = this.result;
        if (r == null) return 1;
        long stake = GoldMoney.fromGold(bet);
        return r.jackpotHit() ? 3000 : r.won() >= stake * 10 ? 1800 : 900;
    }

    // which reels are part of the win (all three alike, or the two Shells)
    private boolean winning(int i) {
        SlotPacket r = this.result;
        if (r == null || r.won() <= 0 || this.finishedAt < 0) return false;
        List<Integer> s = r.reels();
        if (s.get(0).equals(s.get(1)) && s.get(1).equals(s.get(2))) return true;
        return s.get(i) == SlotMachine.SHELL;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        long now = Util.getMillis();
        this.update(now);
        this.spots.clear();
        int l = (this.width - W) / 2, t = (this.height - H) / 2, r = l + W, b = t + H;
        boolean jackpotShow = this.result != null && this.result.jackpotHit() && this.finishedAt >= 0;

        // the cabinet: a gold edge, red body, darker inset panels
        g.fill(l - 3, t - 3, r + 3, b + 3, GOLD_DARK);
        g.fill(l - 2, t - 2, r + 2, b + 2, GOLD);
        g.fill(l, t, r, b, RED);
        for (int y = t; y < b; y += 4) g.fill(l, y, r, y + 1, 0x10000000);

        // the marquee: chasing bulbs round a dark sign, the name and the jackpot
        int my0 = t + 4, my1 = t + 38;
        g.fill(l + 4, my0, r - 4, my1, RED_DEEP);
        g.fill(l + 6, my0 + 2, r - 6, my1 - 2, jackpotShow ? ((rainbow(now, 0) >> 2) & 0x3F3F3F) | 0xFF000000 : RED_DARK);
        int bulbs = 26;
        for (int i = 0; i < bulbs; i++) {
            int bx = l + 9 + i * ((W - 22) / (bulbs - 1));
            boolean lit = jackpotShow ? (now / 90 + i) % 2 == 0 : ((now / 160) + i) % 3 == 0;
            int on = jackpotShow ? rainbow(now, i * 40) : 0xFFFFF8C0;
            g.fill(bx, my0 + 3, bx + 3, my0 + 6, lit ? on : 0xFF8A5A10);
            g.fill(bx, my1 - 6, bx + 3, my1 - 3, lit ? 0xFF8A5A10 : on);
        }
        this.scaled(g, "LUCKY SHELL", l + W / 2, my0 + 9, 1.5F, GOLD_LIGHT);
        String pot = "JACKPOT  " + GoldMoney.format(this.data.jackpot());
        this.center(g, pot, l + W / 2, my0 + 23, jackpotShow && (now / 200) % 2 == 0 ? 0xFFFFFFFF : GOLD);

        // the reels, in a chrome frame
        int rx = l + (W - 3 * REEL_W - 2 * REEL_GAP) / 2 - 10, ry = t + 46;
        int fx0 = rx - 6, fx1 = rx + 3 * REEL_W + 2 * REEL_GAP + 6;
        g.fill(fx0 - 1, ry - 7, fx1 + 1, ry + REEL_H + 7, 0xFF20242C);
        g.fill(fx0, ry - 6, fx1, ry + REEL_H + 6, CHROME_DARK);
        g.fill(fx0 + 1, ry - 5, fx1 - 1, ry - 4, CHROME);
        g.fill(fx0 + 1, ry + REEL_H + 4, fx1 - 1, ry + REEL_H + 5, 0xFF50565E);
        int lineY = ry + REEL_H / 2;
        for (int i = 0; i < 3; i++) this.drawReel(g, this.reels[i], rx + i * (REEL_W + REEL_GAP), ry, now);
        // the payline: a red line across, gold arrows at both ends
        boolean lineLit = this.result != null && this.result.won() > 0 && this.finishedAt >= 0 && (now / 180) % 2 == 0;
        g.fill(fx0 + 2, lineY, fx1 - 2, lineY + 1, lineLit ? 0xFFFFE070 : 0x90D01020);
        for (int k = 0; k < 4; k++) {
            g.fill(fx0 - 6 + k, lineY - 3 + k, fx0 - 5 + k, lineY + 4 - k, GOLD);
            g.fill(fx1 + 5 - k, lineY - 3 + k, fx1 + 6 - k, lineY + 4 - k, GOLD);
        }

        // the lever, on the cabinet's right
        this.drawLever(g, fx1 + 14, ry - 2, lineY + 8, now, mouseX, mouseY);

        // the result line
        int sy = ry + REEL_H + 12;
        if (this.result != null && this.finishedAt >= 0 && this.result.won() > 0) {
            long shown = Math.min(this.result.won(), this.result.won() * (now - this.finishedAt) / Math.max(1, this.countMs()));
            String head = this.status;
            int col = jackpotShow ? rainbow(now, 0) : (now / 250) % 2 == 0 ? GOLD_LIGHT : GOLD;
            this.scaled(g, head + "  " + GoldMoney.format(shown), l + W / 2, sy - 1, 1.25F, col);
        } else {
            this.center(g, this.status, l + W / 2, sy, this.status.startsWith("No luck") ? 0xFFE8B0B0 : 0xFFFFE0E0);
        }

        // the pay table
        int py = sy + 15;
        g.fill(l + 8, py - 3, r - 8, py + 44, RED_DARK);
        g.fill(l + 8, py - 3, r - 8, py - 2, GOLD_DARK);
        for (int i = 0; i < 6; i++) {
            int cx = l + 16 + (i % 3) * ((W - 32) / 3), cy = py + (i / 3) * 17;
            for (int k = 0; k < 3; k++) this.symbol(g, i, cx + k * 13, cy, 14, 0xFFFFFFFF);
            String txt = i == SlotMachine.JACKPOT ? SlotMachine.PAYS[i] + "x + POT" : SlotMachine.PAYS[i] + "x";
            g.text(this.font, txt, cx + 44, cy + 3, GOLD, false);
        }
        this.center(g, "Any two Shells pay 1.5x", l + W / 2, py + 34, 0xFFE8C8C8);

        // the bottom: what they carry, the bet chips, the Spin button
        int by = b - 24;
        g.fill(l + 4, by - 4, r - 4, b - 4, RED_DARK);
        g.text(this.font, "You carry", l + 10, by, 0xFFE8C8C8, false);
        // while a spin's going, the bet's already in the machine
        long carried = this.data.carried();
        if (this.waiting || (this.result != null && this.finishedAt < 0)) carried -= GoldMoney.fromGold(bet);
        g.text(this.font, GoldMoney.format(Math.max(0, carried)), l + 10, by + 10, CREAM, false);
        g.text(this.font, "Bet:", l + 116, by + 6, 0xFFE8C8C8, false);
        int cx = l + 140;
        for (int option : SlotMachine.BETS) {
            boolean picked = option == bet;
            boolean can = !this.busy();
            this.chip(g, cx, by + 1, option, picked, can, mouseX, mouseY);
            cx += 28;
        }
        boolean on = this.canSpin();
        int bw = 72, bx = r - 10 - bw;
        boolean hover = on && mouseX >= bx && mouseX < bx + bw && mouseY >= by && mouseY < by + 18;
        g.fill(bx - 1, by - 1, bx + bw + 1, by + 19, on ? GOLD_DARK : 0x40000000);
        g.fill(bx, by, bx + bw, by + 18, on ? (hover ? 0xFFFFE070 : GOLD) : 0x30FFFFFF);
        g.fill(bx, by + 15, bx + bw, by + 18, on ? GOLD_DARK : 0x20000000);
        this.center(g, "SPIN", bx + bw / 2, by + 5, on ? RED_DARK : 0xFFB08080);
        if (on) this.spots.add(new Spot(bx, by, bx + bw, by + 18, this::spin));

        // coins raining down on a big win or the jackpot
        this.drawCoins(g, now, l, t, r, b);
    }

    private void drawReel(GuiGraphicsExtractor g, Reel reel, int x0, int y0, long now) {
        int x1 = x0 + REEL_W, y1 = y0 + REEL_H;
        boolean teasing = this.tease && reel.index == 2 && reel.spinning && this.reels[1].landed(now) && !reel.landed(now);
        // the reel's own frame: flashing gold while it teases
        int frame = teasing ? ((now / 90) % 2 == 0 ? GOLD_LIGHT : 0xFFFF7A20) : 0xFF30343C;
        g.fill(x0 - 2, y0 - 2, x1 + 2, y1 + 2, frame);
        g.fill(x0, y0, x1, y1, CREAM);
        g.enableScissor(x0, y0, x1, y1);
        double pos = reel.pos(now);
        double speed = reel.speed(now);
        int cy = y0 + REEL_H / 2;
        long base = (long) Math.floor(pos);
        boolean win = this.winning(reel.index);
        float pulse = win ? 1.0F + 0.12F * (float) Math.abs(Math.sin((now - this.finishedAt) / 160.0)) : 1.0F;
        for (long k = base - 2; k <= base + 3; k++) {
            int sym = reel.symbolAt(k);
            // square k sits (pos - k) squares below the line: the strip moves down as pos grows
            double y = cy + (pos - k) * CELL;
            int sx = x0 + (REEL_W - SYM) / 2;
            if (speed > 0.006) {
                // motion blur: faint copies trailing above
                int alpha = (int) Math.min(110, (speed / SPEED) * 110);
                this.symbol(g, sym, sx, (int) Math.round(y - SYM / 2.0 - 7), SYM, (alpha << 24) | 0xFFFFFF);
                this.symbol(g, sym, sx, (int) Math.round(y - SYM / 2.0 - 14), SYM, ((alpha / 2) << 24) | 0xFFFFFF);
            }
            boolean onLine = !reel.spinning && k == reel.rest;
            if (onLine && win) {
                int size = Math.round(SYM * pulse);
                g.fill(x0 + 2, cy - CELL / 2 + 1, x1 - 2, cy + CELL / 2 - 1, (now / 180) % 2 == 0 ? 0x60FFD040 : 0x30FFD040);
                this.symbol(g, sym, x0 + (REEL_W - size) / 2, cy - size / 2, size, 0xFFFFFFFF);
            } else {
                this.symbol(g, sym, sx, (int) Math.round(y - SYM / 2.0), SYM, speed > 0.009 ? 0xC0FFFFFF : 0xFFFFFFFF);
            }
        }
        // the drum's curve: darker toward the top and bottom
        for (int j = 0; j < 10; j++) {
            int alpha = 0x70 - j * 0x0B;
            g.fill(x0, y0 + j * 2, x1, y0 + j * 2 + 2, alpha << 24);
            g.fill(x0, y1 - j * 2 - 2, x1, y1 - j * 2, alpha << 24);
        }
        // a glint down the glass
        g.fill(x0 + 4, y0, x0 + 6, y1, 0x18FFFFFF);
        g.disableScissor();
    }

    // The lever: a chrome rod with a red ball, in a slot; pulled down for a moment when you spin. Clickable.
    private void drawLever(GuiGraphicsExtractor g, int x, int top, int pivot, long now, int mouseX, int mouseY) {
        double pull = 0;
        if (this.leverAt >= 0) {
            long u = now - this.leverAt;
            if (u < 160) pull = u / 160.0;
            else if (u < LEVER_MS) pull = 1 - (u - 160) / (double) (LEVER_MS - 160);
        }
        // the slot and its base
        g.fill(x - 4, top + 6, x + 4, pivot + 26, 0xFF20242C);
        g.fill(x - 3, top + 7, x + 3, pivot + 25, 0xFF3A3E48);
        g.fill(x - 7, pivot - 5, x + 7, pivot + 5, GOLD_DARK);
        g.fill(x - 6, pivot - 4, x + 6, pivot + 4, GOLD);
        // the rod: up from the pivot when resting, down past it when pulled
        int knobY = (int) Math.round(top + pull * (pivot + 22 - top) * 1.0);
        int y0 = Math.min(knobY, pivot), y1 = Math.max(knobY, pivot);
        g.fill(x - 1, y0, x + 2, y1, CHROME);
        g.fill(x + 1, y0, x + 2, y1, CHROME_DARK);
        // the ball
        boolean on = this.canSpin();
        boolean hover = on && Math.abs(mouseX - x) <= 7 && Math.abs(mouseY - knobY) <= 7;
        int ball = hover ? 0xFFFF4A4A : 0xFFD81828;
        g.fill(x - 4, knobY - 6, x + 5, knobY + 6, 0xFF5A0810);
        g.fill(x - 5, knobY - 4, x + 6, knobY + 4, 0xFF5A0810);
        g.fill(x - 3, knobY - 5, x + 4, knobY + 5, ball);
        g.fill(x - 4, knobY - 3, x + 5, knobY + 3, ball);
        g.fill(x - 2, knobY - 4, x, knobY - 2, 0xFFFFB0B0);
        if (on) this.spots.add(new Spot(x - 8, knobY - 8, x + 9, knobY + 9, this::spin));
    }

    private void chip(GuiGraphicsExtractor g, int x, int y, int amount, boolean picked, boolean can, int mouseX, int mouseY) {
        int w = 24, h = 16;
        boolean hover = can && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        int rim = picked ? GOLD_LIGHT : hover ? GOLD : 0xFF8A5A10;
        g.fill(x, y + 1, x + w, y + h - 1, rim);
        g.fill(x + 1, y, x + w - 1, y + h, rim);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, picked ? 0xFF1A6A3A : 0xFF3A2A1A);
        this.center(g, amount + "g", x + w / 2, y + 4, picked ? GOLD_LIGHT : 0xFFD8C8A8);
        if (can) this.spots.add(new Spot(x, y, x + w, y + h, () -> {
            if (bet != amount) {
                bet = amount;
                play(SoundEvents.NOTE_BLOCK_HAT.value(), 1.8F, 0.4F);
            }
        }));
    }

    // gold coins: a burst when the win starts counting, then a steady rain while it lasts
    private void drawCoins(GuiGraphicsExtractor g, long now, int l, int t, int r, int b) {
        SlotPacket res = this.result;
        boolean big = res != null && this.finishedAt >= 0 && (res.jackpotHit() || res.won() >= GoldMoney.fromGold(bet) * 10);
        if (big && now - this.finishedAt < this.countMs() + 1200 && this.coins.size() < 160) {
            int n = res.jackpotHit() ? 4 : 2;
            for (int i = 0; i < n; i++) {
                this.coins.add(new Coin(l + this.rnd.nextFloat() * W, t - 6, (this.rnd.nextFloat() - 0.5F) * 0.04F,
                    0.05F + this.rnd.nextFloat() * 0.08F, now, 3 + this.rnd.nextInt(3)));
            }
        }
        this.coins.removeIf(c -> c.y + (now - c.born) * c.vy > b + 10);
        for (Coin c : this.coins) {
            long u = now - c.born;
            int x = (int) (c.x + u * c.vx), y = (int) (c.y + u * c.vy + 0.00004 * u * u);
            boolean edge = ((u / 120) + c.size) % 3 == 0;
            int w = edge ? 1 : c.size;
            g.fill(x - w / 2, y, x - w / 2 + w, y + c.size, 0xFFB8860B);
            g.fill(x - w / 2, y, x - w / 2 + Math.max(1, w - 1), y + c.size - 1, 0xFFFFD84A);
        }
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    // a reel symbol from the sheet, `size` pixels square, tinted (alpha = see-through)
    private void symbol(GuiGraphicsExtractor g, int symbol, int x, int y, int size, int color) {
        g.blit(RenderPipelines.GUI_TEXTURED, SYMBOLS, x, y, symbol * 32.0F, 0.0F, size, size, 32, 32, 192, 32, color);
    }

    private void center(GuiGraphicsExtractor g, String s, int cx, int y, int color) {
        g.text(this.font, s, cx - this.font.width(s) / 2, y, color, false);
    }

    private void scaled(GuiGraphicsExtractor g, String s, int cx, int y, float scale, int color) {
        g.pose().pushMatrix();
        g.pose().translate(cx, y);
        g.pose().scale(scale, scale);
        g.text(this.font, s, -this.font.width(s) / 2, 0, color, false);
        g.pose().popMatrix();
    }

    private static int rainbow(long now, int shift) {
        float hue = ((now + shift) % 1200) / 1200F;
        return 0xFF000000 | java.awt.Color.HSBtoRGB(hue, 0.55F, 1.0F) & 0xFFFFFF;
    }

    private static void play(SoundEvent sound, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    @SuppressWarnings("unused")
    private static void play(Holder<SoundEvent> sound, float pitch, float volume) {
        play(sound.value(), pitch, volume);
    }
}
