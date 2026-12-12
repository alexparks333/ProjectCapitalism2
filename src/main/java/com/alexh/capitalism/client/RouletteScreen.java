package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.friendsville.Roulette;
import com.alexh.capitalism.network.RouletteActionPacket;
import com.alexh.capitalism.network.RoulettePacket;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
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

// A Lucky Shell roulette table's screen (Friendsville.md > The roulette table; friendsville/Roulette). The table is
// shared: everyone at it bets on the same spin, and nobody presses Spin. The server runs the round (the first chip
// down opens 20 seconds of betting, then the wheel goes); this screen shows it like a real wheel:
//  - The wheel head (gui/roulette_wheel.png, tools/make_roulette.ps1) turns slowly clockwise in its still bowl
//    (gui/roulette_bowl.png). When bets close the ball is thrown the other way round the track from the pocket the
//    server says (ballStart); it cruises, then its speed against the wheel drops at a steady rate so that it comes to
//    rest EXACTLY in the server's pocket: rolling round the track, then for the last stretch dropping off it and
//    hopping over the frets (a click per pocket) before it settles and rides round with the wheel. The ball's clock
//    is the server's (`ms` since the spin started), so someone who opens the table mid-spin sees the same ball.
//  - Then the number shows, the winning bets on the layout glow and what this player won counts up.
//  - The layout: click a square to lay the chip picked below (1, 5, 10 or 25 gold; at most 100 gold each a spin),
//    right-click to take that much back off (only while bets are open). Your chips sit in a square's corner; everyone
//    else's together in the other corner. Hovering an outside bet lights the numbers it covers.
public class RouletteScreen extends Screen {

    private static final Identifier WHEEL = Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/gui/roulette_wheel.png");
    private static final Identifier BOWL = Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/gui/roulette_bowl.png");
    private static final int W = 400, H = 206;
    private static final int FELT = 0xFF1E6A34, WOOD = 0xFF6A3A18, WOOD_DARK = 0xFF3A1E0A, GOLD = 0xFFF0C850,
        GOLD_DARK = 0xFF9A6A10, GOLD_LIGHT = 0xFFFFE890, CREAM = 0xFFFFF4D8, RED = 0xFFC81E28, BLACK = 0xFF1A1A1E, GREEN = 0xFF1E8A3A, LINE = 0xFFE8D8A0;

    // the wheel: drawn WD pixels across; the ball's track and the pockets, as radii in those pixels (the texture is 256)
    private static final int WD = 132;
    private static final double TRACK_R = 109 * WD / 256.0, POCKET_R = 80 * WD / 256.0, STEP = 2 * Math.PI / 37;
    // the wheel turns this fast (radians per ms, clockwise); the ball's speed against it, cruising (anticlockwise)
    // (the wheel goes round once every WHEEL_TURN_MS of the server's clock, so every screen's wheel is at the same angle)
    private static final long WHEEL_TURN_MS = 8000;
    private static final double BALL_SPEED = 0.0125;
    // the server's clock and ours drift apart by network jitter: only set ours again past this
    private static final long CLOCK_SLACK_MS = 150;
    // the ball cruises CRUISE_MS, then slows over DECEL_MS (plus up to one more turn, to reach its pocket): at most
    // about 6.5 s, inside the server's spin (Roulette.SPIN_TICKS: 7 s)
    private static final long ACCEL_MS = 180, CRUISE_MS = 1000, DECEL_MS = 5000;
    // the last part of the slowdown is the drop: off the track, hopping over the frets, into the pocket
    private static final double DROP = 0.33;
    // the layout: number squares CW x CH, the zero on the left, the 2:1 columns on the right
    private static final int CW = 17, CH = 16, ROW_H = 15;
    private static final long BET_MS = 20_000;

    private static int chip = 5;

    private RoulettePacket data;
    // the table's clock (the server's, RoulettePacket.clock): at our time anchorLocal it read anchorClock
    private long anchorClock = Long.MIN_VALUE, anchorLocal;
    private long received = Util.getMillis();
    private final Map<Integer, Integer> mine = new HashMap<>(), all = new HashMap<>();
    // the ball: the round it's rolling for, where it started (against the wheel), when it was thrown, its stop
    private int ballRound = -1;
    private double ballFrom;
    private long thrown = -1;
    private long decelStart, decelMs;
    private double decelPhi, endPhi;
    private boolean rolling;
    private long landedAt = -1;
    // the pocket the ball sits in when it isn't rolling (-1: no ball on the wheel)
    private int restPocket = -1;
    private int lastFret = Integer.MIN_VALUE;
    private int lastCountStep = -1;
    private long lastRumble;
    private int lastSecond = -1;
    private int hoveredBet = -1;
    private @Nullable String tip;
    private final List<Spot> spots = new ArrayList<>();

    private record Spot(int x0, int y0, int x1, int y1, Runnable left, @Nullable Runnable right) {
    }

    private RouletteScreen(RoulettePacket data) {
        super(Component.literal("Roulette"));
        this.data = data;
        if (!data.recent().isEmpty()) this.restPocket = Roulette.WHEEL.indexOf(data.recent().get(0));
        this.take(data);
    }

    public static void receive(RoulettePacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() instanceof RouletteScreen open) open.take(packet);
        else mc.gui.setScreen(new RouletteScreen(packet));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        ClientPacketDistributor.sendToServer(new RouletteActionPacket(RouletteActionPacket.LEAVE, 0, 0));
        super.removed();
    }

    private void take(RoulettePacket packet) {
        long now = Util.getMillis();
        int before = this.data.phase();
        this.data = packet;
        this.received = now;
        // keep in step with the server's clock (only jumping when it's drifted, so the wheel doesn't twitch)
        if (this.anchorClock == Long.MIN_VALUE || Math.abs(this.clockAt(now) - packet.clock()) > CLOCK_SLACK_MS) {
            this.anchorClock = packet.clock();
            this.anchorLocal = now;
        }
        this.mine.clear();
        this.all.clear();
        for (int i = 0; i + 1 < packet.mine().size(); i += 2) this.mine.put(packet.mine().get(i), packet.mine().get(i + 1));
        for (int i = 0; i + 1 < packet.all().size(); i += 2) this.all.put(packet.all().get(i), packet.all().get(i + 1));
        boolean spun = packet.phase() == Roulette.SPINNING || packet.phase() == Roulette.RESULT;
        if (spun && packet.number() >= 0 && packet.round() != this.ballRound) {
            // a new spin: throw the ball on the server's clock
            this.ballRound = packet.round();
            // when it was thrown, on the table's clock, turned into ours: the same moment on every screen
            this.thrown = this.localAt(packet.clock() - packet.ms());
            this.ballFrom = packet.ballStart() * STEP;
            this.rolling = true;
            this.landedAt = -1;
            this.lastFret = Integer.MIN_VALUE;
            this.lastCountStep = -1;
            this.stopBall(this.thrown + CRUISE_MS, Roulette.WHEEL.indexOf(packet.number()));
            if (packet.ms() < 500) play(SoundEvents.ARMOR_EQUIP_CHAIN.value(), 1.6F, 0.6F);
        }
        if (packet.phase() == Roulette.BETTING && before == Roulette.WAITING) play(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.4F, 0.5F);
    }

    private int phase() {
        return this.data.phase();
    }

    private boolean open() {
        return this.phase() == Roulette.WAITING || this.phase() == Roulette.BETTING;
    }

    // ── the ball ────────────────────────────────────────────────────────────

    private double wheelAngle(long now) {
        return 2 * Math.PI * Math.floorMod(this.clockAt(now), WHEEL_TURN_MS) / WHEEL_TURN_MS;
    }

    // the table's clock now, and our time for a moment on it
    private long clockAt(long now) {
        return this.anchorClock + (now - this.anchorLocal);
    }

    private long localAt(long clock) {
        return this.anchorLocal + (clock - this.anchorClock);
    }

    private double cruise(long now) {
        long u = now - this.thrown;
        if (u <= 0) return 0;
        if (u < ACCEL_MS) return 0.5 * BALL_SPEED * u * u / ACCEL_MS;
        return BALL_SPEED * (u - ACCEL_MS / 2.0);
    }

    // how far the ball has gone round (radians, against the wheel) since it was thrown
    private double phi(long now) {
        if (now < this.decelStart) return this.cruise(now);
        long v = Math.min(now - this.decelStart, this.decelMs);
        return this.decelPhi + BALL_SPEED * v - 0.5 * (BALL_SPEED / this.decelMs) * v * v;
    }

    // 1 at full speed, 0 at rest
    private double speedFraction(long now) {
        if (!this.rolling) return 0;
        if (now < this.decelStart) return Math.min(1, Math.max(0, now - this.thrown) / (double) ACCEL_MS);
        return Math.max(0, 1 - (now - this.decelStart) / (double) this.decelMs);
    }

    // Plans the stop: slows from `from` and lands exactly in the pocket at wheel index `index`
    private void stopBall(long from, int index) {
        this.decelStart = from;
        this.decelPhi = this.cruise(from);
        double least = this.decelPhi + BALL_SPEED * DECEL_MS / 2.0;
        // the ball goes anticlockwise: it's at ballFrom - phi against the wheel; it must end on index * STEP, at
        // least a full slowdown away (whole turns more until it is)
        double end = this.ballFrom - index * STEP;
        end += Math.ceil((least - end) / (2 * Math.PI)) * 2 * Math.PI;
        this.endPhi = end;
        this.decelMs = Math.max(1, Math.round(2 * (end - this.decelPhi) / BALL_SPEED));
    }

    private double ballAngle(long now) {
        if (!this.rolling) return this.restPocket * STEP;
        return this.ballFrom - this.phi(now);
    }

    private double ballRadius(long now) {
        if (!this.rolling) return POCKET_R;
        double f = this.speedFraction(now);
        if (f > DROP) return TRACK_R - 1.5 * (1 - f);
        // the drop: in toward the pockets, hopping (smaller each time) over the number ring
        double p = 1 - f / DROP;
        double in = TRACK_R + (POCKET_R - TRACK_R) * Math.min(1, p * 1.35);
        double hop = 9 * (1 - p) * (1 - p) * Math.abs(Math.sin(p * Math.PI * 3.5));
        return Math.min(TRACK_R, in + hop);
    }

    // ── betting ─────────────────────────────────────────────────────────────

    private int myTotal() {
        int sum = 0;
        for (int g : this.mine.values()) sum += g;
        return sum;
    }

    private void lay(int id, boolean add) {
        if (!this.open()) return;
        if (add) {
            if (this.myTotal() + chip > Roulette.MAX_TOTAL) {
                play(SoundEvents.NOTE_BLOCK_BASS.value(), 0.8F, 0.4F);
                return;
            }
            ClientPacketDistributor.sendToServer(new RouletteActionPacket(RouletteActionPacket.LAY, id, chip));
            play(SoundEvents.CHAIN_PLACE, 1.8F, 0.5F);
        } else if (this.mine.containsKey(id)) {
            ClientPacketDistributor.sendToServer(new RouletteActionPacket(RouletteActionPacket.TAKE, id, chip));
            play(SoundEvents.CHAIN_PLACE, 1.4F, 0.4F);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        boolean left = event.button() == InputConstants.MOUSE_BUTTON_LEFT, right = event.button() == InputConstants.MOUSE_BUTTON_RIGHT;
        if (left || right) {
            for (Spot s : List.copyOf(this.spots)) {
                if (event.x() >= s.x0 && event.x() < s.x1 && event.y() >= s.y0 && event.y() < s.y1) {
                    Runnable r = left ? s.left : s.right;
                    if (r != null) {
                        r.run();
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    // ── each frame ──────────────────────────────────────────────────────────

    private void update(long now) {
        // the last seconds of betting tick
        if (this.phase() == Roulette.BETTING) {
            int left = (int) Math.ceil(this.betLeft(now) / 1000.0);
            if (left != this.lastSecond && left <= 5 && left > 0) play(SoundEvents.NOTE_BLOCK_HAT.value(), 1.0F + (5 - left) * 0.1F, 0.4F);
            this.lastSecond = left;
        }
        if (!this.rolling) {
            this.countUp(now);
            return;
        }
        double f = this.speedFraction(now);
        // clicks as it hops over the frets in the drop, a rumble now and then on the track
        int fret = (int) Math.floor(this.ballAngle(now) / STEP);
        if (fret != this.lastFret) {
            this.lastFret = fret;
            if (f <= DROP && f > 0) play(SoundEvents.NOTE_BLOCK_HAT.value(), 1.5F + (float) f, 0.25F + 0.3F * (float) (1 - f / DROP));
        }
        if (f > DROP && now - this.lastRumble > 240) {
            this.lastRumble = now;
            play(SoundEvents.NOTE_BLOCK_SNARE.value(), 2.0F, 0.05F + 0.05F * (float) f);
        }
        if (now >= this.decelStart + this.decelMs) {
            this.rolling = false;
            this.landedAt = now;
            this.restPocket = Math.floorMod(Math.round((this.ballFrom - this.endPhi) / STEP), 37);
            play(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 1.2F, 0.6F);
        }
    }

    // the result is shown once the server's settled it AND the ball's in its pocket
    private boolean showingResult() {
        return this.phase() == Roulette.RESULT && !this.rolling;
    }

    private void countUp(long now) {
        if (!this.showingResult() || !this.data.played()) return;
        long since = now - Math.max(this.landedAt, this.received);
        if (this.lastCountStep < 0) {
            this.lastCountStep = 0;
            if (this.data.won() > 0) play(SoundEvents.PLAYER_LEVELUP, 1.2F, 0.5F);
            else play(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6F, 0.5F);
        }
        if (this.data.won() <= 0) return;
        int step = (int) Math.min(10, since / 90);
        if (step > this.lastCountStep) {
            this.lastCountStep = step;
            if (step < 10) play(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.9F + step * 0.07F, 0.25F);
        }
    }

    private long betLeft(long now) {
        // bets close at the same moment on every screen: the table's clock when it was sent, plus what was left
        return Math.max(0, this.data.clock() + this.data.ms() - this.clockAt(now));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        long now = Util.getMillis();
        this.update(now);
        this.spots.clear();
        int l = (this.width - W) / 2, t = (this.height - H) / 2, r = l + W, b = t + H;

        // the table: a wooden rail round green felt
        g.fill(l - 4, t - 4, r + 4, b + 4, WOOD_DARK);
        g.fill(l - 3, t - 3, r + 3, b + 3, WOOD);
        g.fill(l - 1, t - 1, r + 1, b + 1, GOLD_DARK);
        g.fill(l, t, r, b, FELT);
        for (int y = t + 1; y < b; y += 3) for (int x = l + ((y / 3) % 2) * 2; x < r; x += 5) g.fill(x, y, x + 1, y + 1, 0x0CFFFFFF);
        this.center(g, "LUCKY SHELL ROULETTE", l + 76, t + 6, GOLD_LIGHT);

        // the wheel
        int wx = l + 10, wy = t + 18, cx = wx + WD / 2, cy = wy + WD / 2;
        g.fill(wx + 6, wy + WD - 2, wx + WD - 6, wy + WD + 2, 0x40000000);
        g.blit(RenderPipelines.GUI_TEXTURED, BOWL, wx, wy, 0.0F, 0.0F, WD, WD, 256, 256, 256, 256);
        double wheel = this.wheelAngle(now);
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().rotate((float) (wheel % (2 * Math.PI)));
        g.blit(RenderPipelines.GUI_TEXTURED, WHEEL, -WD / 2, -WD / 2, 0.0F, 0.0F, WD, WD, 256, 256, 256, 256);
        g.pose().popMatrix();
        if (this.rolling || this.restPocket >= 0) {
            double ang = wheel + this.ballAngle(now);
            double rad = this.ballRadius(now);
            int bx = (int) Math.round(cx + rad * Math.sin(ang)), by = (int) Math.round(cy - rad * Math.cos(ang));
            if (this.showingResult() && (now / 220) % 2 == 0) g.fill(bx - 4, by - 4, bx + 4, by + 4, 0x70FFE070);
            g.fill(bx - 2, by - 1, bx + 2, by + 2, 0xFF8A8A90);
            g.fill(bx - 1, by - 2, bx + 1, by + 3, 0xFF8A8A90);
            g.fill(bx - 2, by - 1, bx + 1, by + 1, 0xFFFFFFFF);
            g.fill(bx - 1, by - 2, bx, by + 2, 0xFFFFFFFF);
        }

        // the last results, newest first (the server adds the new one once the spin's over)
        int hy = wy + WD + 6;
        g.text(this.font, "Last:", wx, hy + 2, 0xFFCFE8D0, false);
        List<Integer> recent = this.data.recent();
        int from = this.phase() == Roulette.RESULT && this.rolling && !recent.isEmpty() ? 1 : 0;
        for (int i = from; i < Math.min(from + 8, recent.size()); i++) {
            int n = recent.get(i), x = wx + 28 + (i - from) * 13;
            g.fill(x, hy, x + 12, hy + 11, colorOf(n));
            this.center(g, String.valueOf(n), x + 6, hy + 2, i == from ? GOLD_LIGHT : CREAM);
        }

        // the result: the number big, and what you won counting up
        int ry = hy + 16;
        if (this.showingResult()) {
            int n = this.data.number();
            g.fill(wx, ry, wx + 22, ry + 20, GOLD_DARK);
            g.fill(wx + 1, ry + 1, wx + 21, ry + 19, colorOf(n));
            this.scaled(g, String.valueOf(n), wx + 11, ry + 5, 1.5F, CREAM);
            if (this.data.played() && this.data.won() > 0) {
                long since = now - Math.max(this.landedAt, this.received);
                long shown = Math.min(this.data.won(), this.data.won() * since / 900);
                g.text(this.font, "YOU WIN", wx + 28, ry + 1, (now / 250) % 2 == 0 ? GOLD_LIGHT : GOLD, false);
                g.text(this.font, GoldMoney.format(shown), wx + 28, ry + 11, GOLD_LIGHT, false);
            } else if (this.data.played()) {
                g.text(this.font, "No win this time", wx + 28, ry + 6, 0xFFE8B0B0, false);
            } else {
                g.text(this.font, n == 0 ? "Green zero!" : Roulette.red(n) ? "Red" : "Black", wx + 28, ry + 6, CREAM, false);
            }
        }

        // the layout
        int bx0 = l + 152, by0 = t + 20;
        this.drawLayout(g, bx0, by0, now, mouseX, mouseY);

        // chips to pick, Clear, Same again, what's bet, what they carry
        int cy0 = by0 + 3 * CH + 2 * ROW_H + 10;
        g.text(this.font, "Chip:", bx0, cy0 + 5, 0xFFCFE8D0, false);
        int px = bx0 + 30;
        for (int c : Roulette.CHIPS) {
            boolean picked = c == chip;
            boolean hover = mouseX >= px && mouseX < px + 20 && mouseY >= cy0 && mouseY < cy0 + 18;
            this.chip(g, px + 10, cy0 + 9, c, picked ? 9 : 8, picked || hover);
            if (picked) g.fill(px + 3, cy0 + 19, px + 17, cy0 + 20, GOLD_LIGHT);
            this.spots.add(new Spot(px, cy0, px + 20, cy0 + 18, () -> {
                chip = c;
                play(SoundEvents.CHAIN_PLACE, 2.0F, 0.4F);
            }, null));
            px += 24;
        }
        this.button(g, bx0 + 128, cy0 + 1, 36, 16, "Clear", this.open() && !this.mine.isEmpty(), mouseX, mouseY, () -> {
            ClientPacketDistributor.sendToServer(new RouletteActionPacket(RouletteActionPacket.CLEAR, 0, 0));
            play(SoundEvents.CHAIN_BREAK, 1.6F, 0.4F);
        });
        this.button(g, bx0 + 168, cy0 + 1, 64, 16, "Same again", this.open() && this.mine.isEmpty(), mouseX, mouseY, () -> {
            ClientPacketDistributor.sendToServer(new RouletteActionPacket(RouletteActionPacket.REBET, 0, 0));
            play(SoundEvents.CHAIN_PLACE, 1.8F, 0.5F);
        });

        // the round: a draining bar while bets are open, then what's happening
        int sy = cy0 + 24, sw = CW * 12 + 34;
        g.fill(bx0 - 1, sy - 1, bx0 + sw + 1, sy + 17, GOLD_DARK);
        g.fill(bx0, sy, bx0 + sw, sy + 16, 0xFF0E3A1C);
        String round;
        int roundColor = CREAM;
        switch (this.phase()) {
            case Roulette.BETTING -> {
                long left = this.betLeft(now);
                int fill = (int) (sw * Math.min(1, left / (double) BET_MS));
                boolean hurry = left <= 5000;
                g.fill(bx0, sy, bx0 + fill, sy + 16, hurry ? 0xFFA82020 : 0xFF2A8A4A);
                round = "PLACE YOUR BETS  " + (int) Math.ceil(left / 1000.0) + "s";
                roundColor = hurry && (now / 250) % 2 == 0 ? GOLD_LIGHT : CREAM;
            }
            case Roulette.SPINNING -> {
                round = "NO MORE BETS!";
                roundColor = GOLD_LIGHT;
            }
            case Roulette.RESULT -> {
                if (this.rolling) {
                    round = "NO MORE BETS!";
                } else {
                    int n = this.data.number();
                    round = n + (n == 0 ? " GREEN!" : Roulette.red(n) ? " RED!" : " BLACK!");
                    roundColor = GOLD_LIGHT;
                }
            }
            default -> round = "Lay a chip to start the next spin";
        }
        this.center(g, round, bx0 + sw / 2, sy + 4, roundColor);

        // you, and who's playing
        int iy = sy + 22;
        g.text(this.font, "Your bets: " + this.myTotal() + "g   You carry: " + GoldMoney.format(this.data.carried()), bx0, iy, 0xFFCFE8D0, false);
        String players = this.data.players().isEmpty() ? "Nobody's betting yet." : "Playing: " + String.join(", ", this.data.players());
        if (this.font.width(players) > sw) players = this.font.plainSubstrByWidth(players, sw - 8) + "...";
        g.text(this.font, players, bx0, iy + 11, CREAM, false);

        this.drawTip(g, mouseX, mouseY);
    }

    // ── the layout ──────────────────────────────────────────────────────────

    private void drawLayout(GuiGraphicsExtractor g, int x0, int y0, long now, int mouseX, int mouseY) {
        int nx = x0 + 16;
        this.hoveredBet = -1;
        for (int id = 0; id < Roulette.BET_KINDS; id++) {
            int[] rc = this.rect(id, x0, y0);
            if (mouseX >= rc[0] && mouseX < rc[2] && mouseY >= rc[1] && mouseY < rc[3]) this.hoveredBet = id;
        }
        boolean shown = this.showingResult();
        int hit = shown ? this.data.number() : -1;
        g.fill(x0 - 2, y0 - 2, nx + 12 * CW + 20, y0 + 3 * CH + 2 * ROW_H + 2, LINE);
        for (int id = 0; id < Roulette.BET_KINDS; id++) {
            int[] rc = this.rect(id, x0, y0);
            String label = id <= 36 ? String.valueOf(id) : switch (id) {
                case Roulette.ODD -> "ODD";
                case Roulette.EVEN -> "EVEN";
                case Roulette.LOW -> "1-18";
                case Roulette.HIGH -> "19-36";
                case Roulette.DOZEN_1 -> "1st 12";
                case Roulette.DOZEN_1 + 1 -> "2nd 12";
                case Roulette.DOZEN_1 + 2 -> "3rd 12";
                case Roulette.RED, Roulette.BLACK -> "";
                default -> "2:1";
            };
            g.fill(rc[0], rc[1], rc[2] - 1, rc[3] - 1, id <= 36 ? colorOf(id) : FELT);
            if (id == this.hoveredBet && this.open()) g.fill(rc[0], rc[1], rc[2] - 1, rc[3] - 1, 0x40FFFFFF);
            boolean lit = this.hoveredBet > 36 && id > 0 && id <= 36 && Roulette.wins(this.hoveredBet, id);
            if (lit) g.fill(rc[0], rc[1], rc[2] - 1, rc[3] - 1, 0x50FFF0A0);
            if (shown && Roulette.wins(id, hit) && (now / 220) % 2 == 0) g.fill(rc[0], rc[1], rc[2] - 1, rc[3] - 1, 0x70FFE070);
            int mx = (rc[0] + rc[2] - 1) / 2, my = (rc[1] + rc[3] - 1) / 2;
            if (id == Roulette.RED || id == Roulette.BLACK) {
                int c = id == Roulette.RED ? RED : BLACK;
                for (int k = 0; k < 5; k++) g.fill(mx - 2 * k - 1, my - 5 + k, mx + 2 * k + 1, my - 4 + k, c);
                for (int k = 0; k < 5; k++) g.fill(mx - 9 + 2 * k, my + k, mx + 9 - 2 * k, my + 1 + k, c);
            } else {
                this.center(g, label, mx + 1, my - 3, id <= 36 ? CREAM : 0xFFFFF0C0);
            }
            // everyone else's chips (top left, grey), yours (bottom right)
            int others = this.all.getOrDefault(id, 0) - this.mine.getOrDefault(id, 0);
            if (others > 0) this.chip(g, rc[0] + 6, rc[1] + 6, others, 5, false, 0xFF6A6A74);
            Integer gold = this.mine.get(id);
            if (gold != null) {
                this.chip(g, rc[2] - 7, rc[3] - 7, gold, 6, false);
                if (shown && !Roulette.wins(id, hit)) g.fill(rc[2] - 14, rc[3] - 14, rc[2] - 1, rc[3] - 1, 0x80102018);
            }
            final int bet = id;
            this.spots.add(new Spot(rc[0], rc[1], rc[2], rc[3], () -> this.lay(bet, true), () -> this.lay(bet, false)));
        }
        if (this.hoveredBet >= 0) {
            int id = this.hoveredBet;
            String pays = Roulette.returns(id) == 36 ? "pays 35 to 1" : Roulette.returns(id) == 3 ? "pays 2 to 1" : "pays 1 to 1";
            int at = this.all.getOrDefault(id, 0);
            this.tip = at > 0 ? pays + "  (" + at + "g on it)" : pays;
        } else {
            this.tip = null;
        }
    }

    private void drawTip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        if (this.tip == null) return;
        int tw = this.font.width(this.tip) + 6;
        int tx = Math.min(mouseX + 8, this.width - tw - 2), ty = mouseY - 14;
        g.fill(tx, ty, tx + tw, ty + 12, 0xE0101810);
        g.text(this.font, this.tip, tx + 3, ty + 2, GOLD_LIGHT, false);
    }

    // where bet `id` sits on the layout: {x0, y0, x1, y1}
    private int[] rect(int id, int x0, int y0) {
        int nx = x0 + 16;
        if (id == 0) return new int[]{x0, y0, nx, y0 + 3 * CH};
        if (id <= 36) {
            int col = (id - 1) / 3, row = 2 - (id - 1) % 3;
            return new int[]{nx + col * CW, y0 + row * CH, nx + (col + 1) * CW, y0 + (row + 1) * CH};
        }
        if (id >= Roulette.COLUMN_1) {
            // columns: the 2:1 at the end of each row (top row = the third column: 3, 6, 9...)
            int row = 2 - (id - Roulette.COLUMN_1);
            return new int[]{nx + 12 * CW, y0 + row * CH, nx + 12 * CW + 18, y0 + (row + 1) * CH};
        }
        if (id >= Roulette.DOZEN_1) {
            int d = id - Roulette.DOZEN_1;
            return new int[]{nx + d * 4 * CW, y0 + 3 * CH, nx + (d + 1) * 4 * CW, y0 + 3 * CH + ROW_H};
        }
        // the outside row: 1-18, EVEN, RED, BLACK, ODD, 19-36
        int slot = switch (id) {
            case Roulette.LOW -> 0;
            case Roulette.EVEN -> 1;
            case Roulette.RED -> 2;
            case Roulette.BLACK -> 3;
            case Roulette.ODD -> 4;
            default -> 5;
        };
        int w = 2 * CW, y = y0 + 3 * CH + ROW_H;
        return new int[]{nx + slot * w, y, nx + (slot + 1) * w, y + ROW_H};
    }

    // ── helpers ─────────────────────────────────────────────────────────────

    private static int colorOf(int n) {
        return n == 0 ? GREEN : Roulette.red(n) ? RED : BLACK;
    }

    private void chip(GuiGraphicsExtractor g, int cx, int cy, int value, int rad, boolean bright) {
        int c = value >= 50 ? 0xFF1A1A1E : value >= 25 ? 0xFF2A7A2A : value >= 10 ? 0xFF2A4AB8 : value >= 5 ? 0xFFC81E28 : 0xFFE8E8E8;
        this.chip(g, cx, cy, value, rad, bright, c);
    }

    // a casino chip: a coloured disc, a white-dashed rim, the value
    private void chip(GuiGraphicsExtractor g, int cx, int cy, int value, int rad, boolean bright, int c) {
        int edge = bright ? GOLD_LIGHT : 0xFF101010;
        for (int dy = -rad; dy <= rad; dy++) {
            int dx = (int) Math.floor(Math.sqrt(rad * rad - dy * dy));
            g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, edge);
            int inner = (int) Math.floor(Math.sqrt(Math.max(0, (rad - 1) * (rad - 1) - dy * dy)));
            if (Math.abs(dy) < rad) g.fill(cx - inner, cy + dy, cx + inner + 1, cy + dy + 1, c);
        }
        g.fill(cx - 1, cy - rad + 1, cx + 1, cy - rad + 2, 0xFFFFFFFF);
        g.fill(cx - 1, cy + rad - 1, cx + 1, cy + rad, 0xFFFFFFFF);
        g.fill(cx - rad + 1, cy - 1, cx - rad + 2, cy + 1, 0xFFFFFFFF);
        g.fill(cx + rad - 1, cy - 1, cx + rad, cy + 1, 0xFFFFFFFF);
        String s = String.valueOf(value);
        int txt = c == 0xFFE8E8E8 ? 0xFF1A1A1E : 0xFFFFFFFF;
        if (rad >= 8 || (s.length() == 1 && rad >= 6)) {
            this.center(g, s, cx + 1, cy - 3, txt);
        } else {
            g.pose().pushMatrix();
            g.pose().translate(cx + 0.5F, cy - 2);
            g.pose().scale(0.7F, 0.7F);
            g.text(this.font, s, -this.font.width(s) / 2, 0, txt, false);
            g.pose().popMatrix();
        }
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, boolean on, int mouseX, int mouseY, Runnable action) {
        boolean hover = on && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, on ? WOOD_DARK : 0x40000000);
        g.fill(x, y, x + w, y + h, on ? (hover ? 0xFF9A5A2C : WOOD) : 0x30FFFFFF);
        this.center(g, label, x + w / 2, y + (h - 8) / 2, on ? CREAM : 0xFF8AB090);
        if (on) this.spots.add(new Spot(x, y, x + w, y + h, action, null));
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

    private static void play(SoundEvent sound, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }
}
