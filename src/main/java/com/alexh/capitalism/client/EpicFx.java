package com.alexh.capitalism.client;

import com.alexh.capitalism.cards.CardRarity;
import com.alexh.capitalism.cards.TradingCard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static com.alexh.capitalism.network.CardGamePacket.FX_BOOM;
import static com.alexh.capitalism.network.CardGamePacket.FX_BREATH;
import static com.alexh.capitalism.network.CardGamePacket.FX_FIRE;

// The Epics' looks in the card game (CardGameScreen, Cards in Friendsville.md): each Epic has its own
//  - aura while it's on the table (the Charged Creeper crackles with blue lightning under its swirl, the Ender Dragon
//    sheds End particles, the Weeping Shrine weeps, bees buzz round the Busy Bee...),
//  - entrance when it's played (lightning strikes the Creeper down, the Dragon swoops in, the Enderman teleports...),
//  - way of using its power or attacking in its colours; the Charged Creeper's Death Knell swells, flashes and goes
//    off in a blue-white blast with lightning to everything it hits, the Wither's skulls fly, the Dragon breathes.
// No banner, no big card in the middle: the card goes to the table like any other and the show happens there.
final class EpicFx {

    // how long an Epic's entrance lasts, after it lands
    static final long ENTRY_MS = 1300;

    interface Host {
        void shake(float amp);

        void flash(int color);

        int width();

        int height();
    }

    private enum Kind { DOT, STAR, DROP, SMOKE, GLYPH, FLAKE, STREAK, CHUNK }

    private static final class P {
        float x, y, vx, vy, life, max, size, gravity, drag;
        int color;
        Kind kind;
        String glyph;
        boolean high;
    }

    private final Host host;
    private final List<P> parts = new ArrayList<>();
    // what has gone off this step already (a sound, a burst): cleared as each step starts
    private final Set<String> fired = new HashSet<>();

    EpicFx(Host host) {
        this.host = host;
    }

    static boolean epic(TradingCard c) {
        return c.rarity().ordinal() >= CardRarity.EPIC.ordinal();
    }

    void newStep() {
        this.fired.clear();
    }

    private boolean once(String key) {
        return this.fired.add(key);
    }

    // ── each Epic's colours ──

    static int[] colors(TradingCard c) {
        return switch (c) {
            case CHARGED_CREEPER -> new int[]{0xFF9FE6FF, 0xFF4FA8FF, 0xFFFFFFFF};
            case ENDER_DRAGON -> new int[]{0xFFE040FF, 0xFFB040FF, 0xFF6A1FA0};
            case THE_WITHER -> new int[]{0xFF505058, 0xFF1A1A1E, 0xFF9A9AB0};
            case STEVE -> new int[]{0xFFB8FF40, 0xFFFFFF60, 0xFF5FD8FF};
            case WEEPING_SHRINE -> new int[]{0xFF60B8FF, 0xFFB0E0FF, 0xFFFFFFFF};
            case BRAWLER -> new int[]{0xFFFF4030, 0xFFFFA040, 0xFFFFFFFF};
            case SCULK_HORROR -> new int[]{0xFF29DFEB, 0xFF0F6E73, 0xFF9AFFFF};
            case PIGBAT -> new int[]{0xFFFFD84A, 0xFFFFF0A0, 0xFFE08A20};
            case OLD_CREEPER -> new int[]{0xFF60E060, 0xFF2E8A2E, 0xFFB8FF90};
            case MOUNTAIN_GOAT -> new int[]{0xFFFFFFFF, 0xFFD8F0FF, 0xFFA8C8E8};
            case BRING_THE_NIGHT -> new int[]{0xFF8090FF, 0xFFE8E8FF, 0xFF2A3A8A};
            case GENTLE_ENDERMAN -> new int[]{0xFFCC66FF, 0xFFE8A8FF, 0xFF7A2AA8};
            case SWORD_IN_THE_STONE -> new int[]{0xFFFFE070, 0xFFFFFFFF, 0xFFC0C8D0};
            case HOME_SWEET_HOME -> new int[]{0xFFFF9A30, 0xFFFFD060, 0xFFFF5A20};
            case UNDYING_CAPTAIN -> new int[]{0xFF60E060, 0xFFFFE040, 0xFFFFFFFF};
            case LLAMA_CARAVAN -> new int[]{0xFFE8D0A0, 0xFFC09060, 0xFFFFFFFF};
            case SKELETON_TRAP -> new int[]{0xFFD0E8FF, 0xFF8090A8, 0xFFFFFFFF};
            case BUSY_BEE -> new int[]{0xFFFFD020, 0xFFFFF4A0, 0xFF2A2A2A};
            case NIGHT_RUNNER -> new int[]{0xFFFF3030, 0xFFFFFFFF, 0xFF8080A0};
            case ENDER_SNATCH -> new int[]{0xFFB040FF, 0xFFE8A8FF, 0xFF30104A};
            case CURSED_TOME -> new int[]{0xFFB070F0, 0xFFE0B0FF, 0xFF3A1060};
            case HEROBRINE -> new int[]{0xFFFFFFFF, 0xFF80E0FF, 0xFF202020};
            default -> new int[]{0xFFFFD860, 0xFF9A4FD6, 0xFFFFFFFF};
        };
    }

    // what flies off it when it hits
    private static Kind bit(TradingCard c) {
        return switch (c) {
            case THE_WITHER, LLAMA_CARAVAN -> Kind.SMOKE;
            case WEEPING_SHRINE -> Kind.DROP;
            case MOUNTAIN_GOAT -> Kind.FLAKE;
            case CURSED_TOME -> Kind.GLYPH;
            case STEVE, BRAWLER -> Kind.CHUNK;
            case ENDER_DRAGON, GENTLE_ENDERMAN, ENDER_SNATCH, SCULK_HORROR -> Kind.DOT;
            default -> Kind.STAR;
        };
    }

    private static final String[] RUNES = {"ᚠ", "ᚢ", "ᚦ", "ᚨ", "ᚱ", "ᚲ", "ᚷ", "ᚹ", "ᚺ", "ᚾ", "ᛁ", "ᛃ", "ᛇ", "ᛈ", "ᛉ", "ᛊ", "ᛏ", "ᛒ", "ᛖ", "ᛗ"};

    // ── the particles ──

    private static float rnd() {
        return (float) Math.random();
    }

    private P add(Kind kind, float x, float y, float vx, float vy, float life, float size, int color, float gravity, boolean high) {
        if (this.parts.size() >= 900) return null;
        P p = new P();
        p.kind = kind;
        p.x = x;
        p.y = y;
        p.vx = vx;
        p.vy = vy;
        p.life = life;
        p.max = life;
        p.size = size;
        p.color = color;
        p.gravity = gravity;
        p.drag = 0.9F;
        p.high = high;
        if (kind == Kind.GLYPH) p.glyph = RUNES[(int) (rnd() * RUNES.length)];
        this.parts.add(p);
        return p;
    }

    private void burst(float x, float y, int n, float speed, float gravity, float size, int[] cols, Kind kind, boolean high) {
        for (int k = 0; k < n; k++) {
            double a = rnd() * Math.PI * 2;
            float v = speed * (0.3F + 0.7F * rnd());
            this.add(kind, x, y, (float) Math.cos(a) * v, (float) Math.sin(a) * v - (gravity > 0 ? speed * 0.35F : 0), 0.5F + rnd() * 0.8F,
                size * (0.6F + rnd() * 0.8F), cols[k % cols.length], gravity, high);
        }
    }

    private static boolean chance(float perSecond, float dt) {
        return rnd() < perSecond * dt;
    }

    void draw(GuiGraphicsExtractor g, float dt, boolean high) {
        var font = Minecraft.getInstance().font;
        for (int i = this.parts.size() - 1; i >= 0; i--) {
            P p = this.parts.get(i);
            if (p.high != high) continue;
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.vy += p.gravity * dt;
            p.vx *= 1 - p.drag * dt;
            p.life -= dt;
            if (p.life <= 0) {
                this.parts.remove(i);
                continue;
            }
            float f = p.life / p.max;
            int baseA = (p.color >>> 24) == 0 ? 255 : p.color >>> 24;
            int a = (int) (baseA * Math.min(1, f * 1.6F));
            int c = (a << 24) | (p.color & 0xFFFFFF);
            int x = (int) p.x, y = (int) p.y, s = Math.max(1, (int) p.size);
            switch (p.kind) {
                case DOT -> g.fill(x, y, x + s, y + s, c);
                case CHUNK -> {
                    g.fill(x, y, x + s, y + s, c);
                    g.fill(x, y, x + s, y + 1, (a << 24) | 0xFFFFFF & brighter(p.color));
                }
                case STAR -> {
                    if (s >= 3) {
                        g.fill(x - s, y, x + s + 1, y + 1, c);
                        g.fill(x, y - s, x + 1, y + s + 1, c);
                        g.fill(x - s / 2, y - s / 2, x + s / 2 + 1, y + s / 2 + 1, c);
                    } else {
                        g.fill(x - 1, y, x + 2, y + 1, c);
                        g.fill(x, y - 1, x + 1, y + 2, c);
                    }
                }
                case DROP -> {
                    g.fill(x, y - s * 2, x + 1, y, (a / 2 << 24) | (p.color & 0xFFFFFF));
                    g.fill(x - 1, y, x + 2, y + 2, c);
                }
                case SMOKE -> {
                    int r = (int) (p.size * (1 + (1 - f) * 1.6F));
                    int sa = (int) (baseA * Math.min(1, f * 1.2F) * 0.7F);
                    g.fill(x - r, y - r, x + r, y + r, (sa << 24) | (p.color & 0xFFFFFF));
                }
                case FLAKE -> {
                    g.fill(x, y, x + 1, y + 1, c);
                    g.fill(x - 1, y - 1, x, y, c);
                    g.fill(x + 1, y - 1, x + 2, y, c);
                    g.fill(x - 1, y + 1, x, y + 2, c);
                    g.fill(x + 1, y + 1, x + 2, y + 2, c);
                }
                case STREAK -> g.fill(x, y, x + s * 5, y + 1, c);
                case GLYPH -> {
                    g.pose().pushMatrix();
                    g.pose().translate(p.x, p.y);
                    g.pose().scale(p.size / 8F, p.size / 8F);
                    g.text(font, p.glyph, 0, 0, c, false);
                    g.pose().popMatrix();
                }
            }
        }
    }

    private static int brighter(int argb) {
        int r = Math.min(255, ((argb >> 16) & 255) + 70), gr = Math.min(255, ((argb >> 8) & 255) + 70), b = Math.min(255, (argb & 255) + 70);
        return r << 16 | gr << 8 | b;
    }

    // ── drawing bits ──

    // a straight line of little squares
    static void line(GuiGraphicsExtractor g, float ax, float ay, float bx, float by, int size, int color) {
        float dx = bx - ax, dy = by - ay;
        int steps = (int) Math.max(1, Math.max(Math.abs(dx), Math.abs(dy)) / Math.max(1, size * 0.7F));
        for (int i = 0; i <= steps; i++) {
            int x = (int) (ax + dx * i / steps), y = (int) (ay + dy * i / steps);
            g.fill(x - size / 2, y - size / 2, x - size / 2 + size, y - size / 2 + size, color);
        }
    }

    // a jagged lightning bolt from (ax, ay) to (bx, by): a glow, a white core, a couple of branches (seed: its shape)
    static void bolt(GuiGraphicsExtractor g, float ax, float ay, float bx, float by, long seed, int glow, int core, float thick) {
        Random r = new Random(seed);
        int n = 9;
        float len = (float) Math.hypot(bx - ax, by - ay), nx = -(by - ay) / Math.max(1, len), ny = (bx - ax) / Math.max(1, len);
        float[] xs = new float[n + 1], ys = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float t = i / (float) n, off = (i == 0 || i == n) ? 0 : (r.nextFloat() - 0.5F) * len * 0.18F;
            xs[i] = ax + (bx - ax) * t + nx * off;
            ys[i] = ay + (by - ay) * t + ny * off;
        }
        for (int i = 0; i < n; i++) line(g, xs[i], ys[i], xs[i + 1], ys[i + 1], Math.max(2, (int) (thick * 2.2F)), glow);
        for (int i = 0; i < n; i++) line(g, xs[i], ys[i], xs[i + 1], ys[i + 1], Math.max(1, (int) thick), core);
        for (int b = 0; b < 2; b++) {
            int at = 2 + r.nextInt(n - 3);
            float ex = xs[at] + (r.nextFloat() - 0.5F) * len * 0.35F, ey = ys[at] + r.nextFloat() * len * 0.2F;
            line(g, xs[at], ys[at], ex, ey, Math.max(1, (int) (thick * 0.6F)), glow);
        }
    }

    private static void frame(GuiGraphicsExtractor g, float cx, float cy, float w, float h, int t, int color) {
        int x0 = (int) (cx - w / 2) - t, y0 = (int) (cy - h / 2) - t, x1 = (int) (cx + w / 2) + t, y1 = (int) (cy + h / 2) + t;
        g.fill(x0, y0, x1, y0 + t, color);
        g.fill(x0, y1 - t, x1, y1, color);
        g.fill(x0, y0, x0 + t, y1, color);
        g.fill(x1 - t, y0, x1, y1, color);
    }

    private static void ring(GuiGraphicsExtractor g, float cx, float cy, float r, int color, int dots, int size) {
        for (int i = 0; i < dots; i++) {
            double a = Math.PI * 2 * i / dots;
            int x = (int) (cx + Math.cos(a) * r), y = (int) (cy + Math.sin(a) * r);
            g.fill(x - size / 2, y - size / 2, x - size / 2 + size, y - size / 2 + size, color);
        }
    }

    private static int alpha(int argb, float a) {
        return ((int) (Math.max(0, Math.min(1, a)) * 255) << 24) | (argb & 0xFFFFFF);
    }

    private static void sound(SoundEvent s, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, volume));
    }

    // a card's art, w x h, its middle at (cx, cy)
    private static void art(GuiGraphicsExtractor g, TradingCard c, float cx, float cy, float w, float h, int color) {
        g.pose().pushMatrix();
        g.pose().translate(cx - w / 2, cy - h / 2);
        g.pose().scale(w / 110F, h / 75F);
        g.blit(RenderPipelines.GUI_TEXTURED, CardArt.face(c), 0, 0, 9, 24, 110, 75, 110, 75, 128, 176, color);
        g.pose().popMatrix();
    }

    // a little skull (the Wither's), s pixels a side
    private static void skull(GuiGraphicsExtractor g, float cx, float cy, int s, int face) {
        int x = (int) cx - s / 2, y = (int) cy - s / 2;
        g.fill(x, y, x + s, y + s, face);
        int e = Math.max(1, s / 4);
        g.fill(x + e / 2 + 1, y + s / 3, x + e / 2 + 1 + e, y + s / 3 + e, 0xFF000000);
        g.fill(x + s - e / 2 - 1 - e, y + s / 3, x + s - e / 2 - 1, y + s / 3 + e, 0xFF000000);
        g.fill(x + s / 3, y + s - e - 1, x + s - s / 3, y + s - 1, 0xFF000000);
    }

    // a bee, about 5x3
    private static void bee(GuiGraphicsExtractor g, float cx, float cy, long now, boolean faceLeft) {
        int x = (int) cx, y = (int) cy;
        g.fill(x - 2, y - 1, x + 3, y + 2, 0xFFFFC820);
        g.fill(x, y - 1, x + 1, y + 2, 0xFF2A2A2A);
        g.fill(faceLeft ? x - 2 : x + 2, y - 1, faceLeft ? x - 1 : x + 3, y + 2, 0xFF2A2A2A);
        if ((now / 40) % 2 == 0) g.fill(x - 1, y - 3, x + 2, y - 1, 0xC0FFFFFF);
    }

    // ── on the table ──

    // An Epic sitting on the table: its own aura, drawn over it (w x h, middle at x, y)
    void aura(GuiGraphicsExtractor g, TradingCard c, float x, float y, float w, float h, long now, float dt) {
        int[] col = colors(c);
        float x0 = x - w / 2, y0 = y - h / 2, x1 = x + w / 2, y1 = y + h / 2;
        switch (c) {
            case CHARGED_CREEPER -> {
                // the charged swirl: blue bands sliding across it, like the real thing
                int period = Math.max(8, (int) (w / 5)), band = Math.max(2, period / 3);
                int off = (int) ((now / 35) % period);
                for (int yy = (int) y0; yy < (int) y1; yy += 2) {
                    for (int s0 = (int) x0 - period * 2 + ((yy + off) % period); s0 < x1; s0 += period) {
                        int a = Math.max((int) x0, s0), b = Math.min((int) x1, s0 + band);
                        if (b > a) g.fill(a, yy, b, yy + 2, 0x2E70C8FF);
                    }
                }
                // a ring of crackling electricity round it
                long tick = now / 70;
                Random r = new Random(tick * 7919L + (long) (x * 31));
                float rx = w * 0.64F, ry = h * 0.6F;
                int pts = 30;
                float px = 0, py = 0, fx = 0, fy = 0;
                for (int i = 0; i <= pts; i++) {
                    double a = Math.PI * 2 * i / pts + now / 900.0;
                    float j = i == pts ? 0 : (r.nextFloat() - 0.5F) * 6;
                    float qx = x + (float) Math.cos(a) * (rx + j), qy = y + (float) Math.sin(a) * (ry + j);
                    if (i == pts) {
                        qx = fx;
                        qy = fy;
                    }
                    if (i == 0) {
                        fx = qx;
                        fy = qy;
                    } else {
                        line(g, px, py, qx, qy, 1, (r.nextFloat() < 0.15F ? 0xFFFFFFFF : 0xC090D8FF));
                    }
                    px = qx;
                    py = qy;
                }
                // little arcs jumping off it
                for (int k = 0; k < 2; k++) {
                    if (r.nextFloat() < 0.55F) {
                        double a = r.nextFloat() * Math.PI * 2;
                        float sx = x + (float) Math.cos(a) * rx, sy = y + (float) Math.sin(a) * ry;
                        float ex = x + (float) Math.cos(a) * (rx + 8 + r.nextFloat() * 10), ey = y + (float) Math.sin(a) * (ry + 8 + r.nextFloat() * 10);
                        bolt(g, sx, sy, ex, ey, tick * 13 + k, 0x9060B0FF, 0xFFE8F8FF, 1);
                    }
                }
                if (chance(5, dt)) this.add(Kind.STAR, x + (rnd() - 0.5F) * w * 1.2F, y + (rnd() - 0.5F) * h * 1.1F, 0, 0, 0.25F, 2, 0xFFE8F8FF, 0, false);
            }
            case ENDER_DRAGON -> {
                float pulse = 0.5F + 0.5F * (float) Math.sin(now / 260.0);
                frame(g, x, y, w + 6, h + 6, 1, alpha(col[1], 0.3F + 0.4F * pulse));
                if (chance(16, dt)) this.add(Kind.DOT, x0 + rnd() * w, y1 - rnd() * h * 0.4F, (rnd() - 0.5F) * 10, -18 - rnd() * 22, 1.2F + rnd(), 1 + rnd() * 1.5F,
                    col[(int) (rnd() * 3)], -4, false);
            }
            case THE_WITHER -> {
                float pulse = 0.5F + 0.5F * (float) Math.sin(now / 300.0);
                frame(g, x, y, w + 4, h + 4, 1, alpha(0x000000, 0.45F + 0.3F * pulse));
                if (chance(9, dt)) this.add(Kind.SMOKE, x0 + rnd() * w, y0 + rnd() * h * 0.3F, (rnd() - 0.5F) * 6, -10 - rnd() * 10, 1.4F, 2 + rnd() * 2,
                    rnd() < 0.5F ? 0x90303036 : 0x80141418, -3, false);
            }
            case STEVE -> {
                // experience orbs bobbing up round him
                if (chance(7, dt)) {
                    P p = this.add(Kind.DOT, x0 + rnd() * w, y1, (rnd() - 0.5F) * 8, -20 - rnd() * 14, 1.6F, 2, rnd() < 0.6F ? col[0] : col[1], 0, false);
                    if (p != null) p.drag = 0;
                }
            }
            case WEEPING_SHRINE -> {
                if (chance(12, dt)) this.add(Kind.DROP, x0 + 2 + rnd() * (w - 4), y0 + h * 0.3F, 0, 15, 0.9F, 2, rnd() < 0.7F ? col[0] : col[1], 90, false);
                frame(g, x, y, w + 4, h + 4, 1, alpha(col[0], 0.25F + 0.2F * (float) Math.sin(now / 400.0)));
            }
            case BRAWLER -> {
                float beat = (float) Math.pow(Math.max(0, Math.sin(now / 160.0)), 6);
                frame(g, x, y, w + 4 + beat * 4, h + 4 + beat * 4, 1, alpha(col[0], 0.35F + 0.6F * beat));
                if (chance(3, dt)) this.add(Kind.STAR, x0 + rnd() * w, y0 + rnd() * h * 0.5F, 0, -8, 0.35F, 3, col[(int) (rnd() * 2)], 0, false);
            }
            case SCULK_HORROR -> {
                // vibrations rippling out of it
                for (int k = 0; k < 2; k++) {
                    float f = ((now + k * 800) % 1600) / 1600F;
                    ring(g, x, y, w * 0.3F + f * w * 0.75F, alpha(col[0], 0.7F * (1 - f)), 36, 2);
                }
                if (chance(6, dt)) this.add(Kind.DOT, x0 + rnd() * w, y0 + rnd() * h, 0, -6, 1.1F, 2, rnd() < 0.5F ? col[0] : col[2], 0, false);
            }
            case PIGBAT -> {
                if (chance(8, dt)) this.add(Kind.STAR, x0 - 3 + rnd() * (w + 6), y0 - 3 + rnd() * (h + 6), 0, 0, 0.45F, 2 + rnd() * 2, rnd() < 0.6F ? col[0] : col[1], 0, false);
            }
            case OLD_CREEPER -> {
                g.fill((int) x0 + 1, (int) y0 + 1, (int) x1 - 1, (int) y1 - 1, 0x1840FF40);
                if (chance(7, dt)) this.add(Kind.SMOKE, x0 + rnd() * w, y1 - rnd() * h * 0.3F, (rnd() - 0.5F) * 6, -12 - rnd() * 8, 1.3F, 1.5F + rnd() * 1.5F,
                    rnd() < 0.5F ? 0x8060E060 : 0x7030A030, -2, false);
            }
            case MOUNTAIN_GOAT -> {
                if (chance(10, dt)) {
                    P p = this.add(Kind.FLAKE, x0 - 6 + rnd() * (w + 12), y0 - 8, (rnd() - 0.5F) * 8, 14 + rnd() * 10, 2.4F, 1, rnd() < 0.7F ? col[0] : col[1], 0, false);
                    if (p != null) p.drag = 0;
                }
            }
            case GENTLE_ENDERMAN -> {
                // End particles drawn in to it
                if (chance(16, dt)) {
                    double a = rnd() * Math.PI * 2;
                    float r = Math.max(w, h) * 0.75F, life = 0.8F;
                    float sx = x + (float) Math.cos(a) * r, sy = y + (float) Math.sin(a) * r;
                    P p = this.add(Kind.DOT, sx, sy, (x - sx) / life, (y - sy) / life, life, 1 + rnd() * 1.5F, col[(int) (rnd() * 3)], 0, false);
                    if (p != null) p.drag = 0;
                }
            }
            case SWORD_IN_THE_STONE -> {
                // a beam of light down onto it
                float pulse = 0.6F + 0.4F * (float) Math.sin(now / 350.0);
                int bw = (int) (w * 0.42F);
                g.fillGradient((int) x - bw / 2, 0, (int) x + bw / 2, (int) y0, 0x00FFF0A0, alpha(0xFFF0A0, 0.22F * pulse));
                g.fillGradient((int) x - bw / 6, 0, (int) x + bw / 6, (int) y0, 0x00FFFFFF, alpha(0xFFFFFF, 0.28F * pulse));
                if (chance(6, dt)) this.add(Kind.DOT, x - bw / 2F + rnd() * bw, y0 + rnd() * h * 0.2F, 0, -16 - rnd() * 10, 1.4F, 1.5F, col[(int) (rnd() * 2)], 0, false);
            }
            case HOME_SWEET_HOME -> {
                PackScreen.glow(g, x, y, w, h, alpha(col[0], 0.18F + 0.08F * (float) Math.sin(now / 180.0)));
                if (chance(10, dt)) {
                    P p = this.add(Kind.DOT, x0 + rnd() * w, y1 - 2, (rnd() - 0.5F) * 14, -22 - rnd() * 16, 1.2F, 1 + rnd() * 1.5F, col[(int) (rnd() * 3)], -6, false);
                    if (p != null) p.drag = 0.4F;
                }
            }
            case UNDYING_CAPTAIN -> {
                // a slow ring of totem sparkles
                float r = Math.max(w, h) * 0.6F;
                for (int k = 0; k < 10; k++) {
                    double a = now / 1100.0 + k * Math.PI * 2 / 10;
                    float px = x + (float) Math.cos(a) * r * 0.85F, py = y + (float) Math.sin(a) * r;
                    int c2 = k % 2 == 0 ? col[0] : col[1];
                    g.fill((int) px - 1, (int) py - 1, (int) px + 1, (int) py + 1, alpha(c2, 0.85F));
                }
            }
            case LLAMA_CARAVAN -> {
                if (chance(5, dt)) this.add(Kind.SMOKE, x0 + rnd() * w, y1, (rnd() - 0.5F) * 12, -4, 1.0F, 1.5F + rnd(), rnd() < 0.5F ? 0x70E8D0A0 : 0x60C09060, 0, false);
            }
            case BUSY_BEE -> {
                for (int k = 0; k < 3; k++) {
                    double t = now / 700.0 + k * 2.1;
                    float px = x + (float) Math.sin(t) * w * 0.62F, py = y - h * 0.15F + (float) Math.sin(t * 2) * h * 0.25F;
                    bee(g, px, py, now, Math.cos(t) < 0);
                }
                if (chance(4, dt)) this.add(Kind.DOT, x0 + rnd() * w, y0 + rnd() * h, 0, 8, 0.8F, 1, col[1], 0, false);
            }
            case NIGHT_RUNNER -> {
                if (chance(12, dt)) {
                    P p = this.add(Kind.STREAK, x1, y0 + rnd() * h, -90 - rnd() * 60, 0, 0.35F, 2 + rnd() * 2, 0x90FFFFFF, 0, false);
                    if (p != null) p.drag = 0;
                }
                // red eyes in the dark, now and then
                if ((now / 2400) % 2 == 0 && (now % 2400) < 600) {
                    int ex = (int) x, ey = (int) (y - h * 0.18F);
                    g.fill(ex - 5, ey, ex - 2, ey + 2, 0xFFFF3030);
                    g.fill(ex + 2, ey, ex + 5, ey + 2, 0xFFFF3030);
                }
            }
            case CURSED_TOME -> {
                g.fill((int) x0 + 1, (int) y0 + 1, (int) x1 - 1, (int) y1 - 1, 0x182A0840);
                var font = Minecraft.getInstance().font;
                float r = Math.max(w, h) * 0.62F;
                for (int k = 0; k < 6; k++) {
                    double a = now / 1300.0 + k * Math.PI * 2 / 6;
                    float px = x + (float) Math.cos(a) * r * 0.9F, py = y + (float) Math.sin(a) * r * 0.8F;
                    float pulse = 0.5F + 0.5F * (float) Math.sin(now / 300.0 + k);
                    g.text(font, RUNES[(k * 7 + (int) (now / 1500)) % RUNES.length], (int) px - 3, (int) py - 4, alpha(col[(k % 2)], 0.45F + 0.5F * pulse), false);
                }
            }
            default -> {
            }
        }
    }

    // ── played ──

    // An Epic unit coming onto the table: how it moves in (e: ms since it landed; under 0 it isn't there yet).
    // {dx, dy, scale, shown (0/1)}
    float[] entryPose(TradingCard c, long e, int width, int height) {
        if (e < 0) return new float[]{0, 0, 1, 0};
        float t;
        switch (c) {
            case CHARGED_CREEPER -> {
                if (e < 140) return new float[]{0, 0, 1, 0};
                t = Math.min(1, (e - 140) / 200F);
                return new float[]{0, 0, 1.3F - 0.3F * t, 1};
            }
            case ENDER_DRAGON -> {
                t = Math.min(1, e / 420F);
                float ease = 1 - (1 - t) * (1 - t) * (1 - t);
                return new float[]{(1 - ease) * width * 0.3F, -(1 - ease) * height * 0.6F, 1.5F - 0.5F * ease, 1};
            }
            case GENTLE_ENDERMAN -> {
                if (e < 820) return new float[]{0, 0, 1, 0};
                boolean flick = e < 980 && ((e / 40) % 2 == 0);
                return new float[]{flick ? (rnd() - 0.5F) * 8 : 0, 0, 1, flick ? 0 : 1};
            }
            case ENDER_SNATCH -> {
                if (e < 340) return new float[]{0, 0, 1, 0};
                boolean flick = e < 520 && ((e / 45) % 2 == 0);
                return new float[]{flick ? (rnd() - 0.5F) * 6 : 0, 0, 1, flick ? 0 : 1};
            }
            case NIGHT_RUNNER -> {
                t = Math.min(1, e / 260F);
                float ease = 1 - (1 - t) * (1 - t);
                return new float[]{-(1 - ease) * width * 0.7F, 0, 1, 1};
            }
            case SWORD_IN_THE_STONE -> {
                // the stone's there first; it jolts when the sword hits
                float jolt = e >= 330 && e < 450 ? (float) Math.sin((e - 330) / 12.0) * 3 * (1 - (e - 330) / 120F) : 0;
                return new float[]{jolt, e >= 330 && e < 400 ? 2 : 0, e >= 330 && e < 420 ? 0.96F : 1, 1};
            }
            case WEEPING_SHRINE, SCULK_HORROR -> {
                if (e < 260) return new float[]{0, 0, 1, 0};
                t = Math.min(1, (e - 260) / 220F);
                return new float[]{0, (1 - t) * 10 * (c == SCULK_HORROR_REF ? 1 : -1), 0.85F + 0.15F * t, 1};
            }
            case BRAWLER -> {
                t = Math.min(1, e / 300F);
                return new float[]{0, -(1 - t * t) * 90, 1.4F - 0.4F * t * t, 1};
            }
            default -> {
                t = Math.min(1, e / 230F);
                float ease = t * t;
                return new float[]{0, -(1 - ease) * 30, 1.6F - 0.6F * ease, 1};
            }
        }
    }

    private static final TradingCard SCULK_HORROR_REF = TradingCard.SCULK_HORROR;

    // when its entrance hits home: the moment it lands (ms after the entrance starts)
    private static long impact(TradingCard c) {
        return switch (c) {
            case CHARGED_CREEPER -> 140;
            case ENDER_DRAGON -> 420;
            case GENTLE_ENDERMAN -> 820;
            case ENDER_SNATCH -> 340;
            case NIGHT_RUNNER -> 260;
            case SWORD_IN_THE_STONE -> 330;
            case WEEPING_SHRINE, SCULK_HORROR -> 260;
            case BRAWLER -> 300;
            case HEROBRINE, BRING_THE_NIGHT, SKELETON_TRAP -> 300;
            default -> 230;
        };
    }

    // An Epic's entrance: e ms since it started, at (x, y) (its spot, or a spell where it's cast). w x h: a unit's size.
    void entry(GuiGraphicsExtractor g, TradingCard c, float x, float y, float w, float h, long e, long now, float dt) {
        if (e < 0 || e > ENTRY_MS) return;
        int[] col = colors(c);
        int W = this.host.width(), H = this.host.height();
        long hit = impact(c);
        boolean landed = e >= hit;
        float after = landed ? (e - hit) / (float) (ENTRY_MS - hit) : 0;
        if (this.once("entry")) this.entrySound(c);
        switch (c) {
            case CHARGED_CREEPER -> {
                // the sky darkens, lightning strikes it down
                g.fill(0, 0, W, H, alpha(0x000818, 0.45F * (e < hit ? e / (float) hit : Math.max(0, 1 - after * 1.6F))));
                if (e < hit + 380 && ((e / 50) % 3 != 2 || e < hit)) {
                    bolt(g, x + (rnd() - 0.5F) * 4, -10, x, y, e / 60, 0xA060B0FF, 0xFFFFFFFF, 3);
                    if (e > hit) bolt(g, x - 40, -10, x - 6, y - h / 3, e / 60 + 99, 0x7060B0FF, 0xE0E8F8FF, 1.5F);
                }
                if (landed && this.once("land")) {
                    this.host.flash(0xD8ECFF);
                    this.host.shake(10);
                    this.burst(x, y, 70, 320, 0, 3, col, Kind.STAR, true);
                    this.burst(x, y + h / 2, 30, 140, 200, 2, new int[]{0xFF6A6A6A, 0xFF9A9A9A}, Kind.CHUNK, true);
                }
                if (landed && after < 0.6F) {
                    float f = after / 0.6F;
                    ring(g, x, y, 12 + f * W * 0.3F, alpha(col[0], 1 - f), 60, 3);
                    ring(g, x, y, 8 + f * W * 0.18F, alpha(col[2], 1 - f), 40, 2);
                }
            }
            case ENDER_DRAGON -> {
                g.fill(0, 0, W, H, alpha(0x1A0028, 0.4F * (e < hit ? e / (float) hit : Math.max(0, 1 - after * 1.4F))));
                if (!landed && chance(140, dt)) this.add(Kind.DOT, x + (rnd() - 0.5F) * w, y + (rnd() - 0.5F) * h - (1 - e / (float) hit) * H * 0.5F, (rnd() - 0.5F) * 40, 30, 0.8F, 2, col[(int) (rnd() * 3)], 0, true);
                if (landed && this.once("land")) {
                    this.host.shake(12);
                    this.host.flash(0xE070FF);
                    this.burst(x, y, 110, 360, 0, 3, col, Kind.DOT, true);
                    this.burst(x, y, 30, 120, 0, 4, new int[]{0xB0601080, 0xA0300050}, Kind.SMOKE, true);
                }
                if (landed && after < 0.7F) {
                    float f = after / 0.7F;
                    ring(g, x, y, 20 + f * W * 0.55F, alpha(col[0], 1 - f), 80, 4);
                    ring(g, x, y, 10 + f * W * 0.35F, alpha(col[1], 1 - f), 60, 3);
                }
            }
            case THE_WITHER -> {
                g.fill(0, 0, W, H, alpha(0x000000, 0.45F * Math.max(0, 1 - after * 1.3F) * Math.min(1, e / 200F)));
                if (landed && this.once("land")) {
                    this.host.shake(11);
                    this.burst(x, y, 50, 160, -20, 5, new int[]{0xB0202024, 0xA0404048, 0x90101012}, Kind.SMOKE, true);
                    this.burst(x, y, 40, 300, 0, 2, new int[]{0xFF9A9AB0, 0xFF404048}, Kind.STAR, true);
                }
                if (landed && after < 0.55F) {
                    // three skulls circling out of it
                    float f = after / 0.55F;
                    for (int k = 0; k < 3; k++) {
                        double a = f * Math.PI * 2 + k * Math.PI * 2 / 3;
                        skull(g, x + (float) Math.cos(a) * (10 + f * w), y + (float) Math.sin(a) * (10 + f * h * 0.8F), (int) Math.max(6, w * 0.16F), 0xFF2A2A30);
                    }
                    ring(g, x, y, 10 + f * W * 0.3F, alpha(0x000000, 1 - f), 60, 4);
                }
            }
            case STEVE -> {
                if (landed && this.once("land")) {
                    this.host.shake(7);
                    this.burst(x, y + h / 3, 40, 200, 380, 3, new int[]{0xFF6B4A2B, 0xFF5D9E3A, 0xFF8A6A40, 0xFF7F7F7F}, Kind.CHUNK, true);
                    this.burst(x, y, 30, 140, -30, 2, col, Kind.DOT, true);
                }
                if (landed && after < 0.5F) ring(g, x, y + h / 2, 10 + after * 2 * w, alpha(0xD0C0A0, 1 - after * 2), 40, 3);
            }
            case WEEPING_SHRINE -> {
                // rain pours down over it, then it rises out of a splash
                float rain = e < hit ? e / (float) hit : Math.max(0, 1 - after * 1.2F);
                g.fill(0, 0, W, H, alpha(0x081830, 0.35F * rain));
                if (rain > 0 && chance(260 * rain, dt)) this.add(Kind.DROP, x + (rnd() - 0.5F) * W * 0.4F, -4, -10, 260 + rnd() * 80, 0.9F, 3, rnd() < 0.7F ? col[0] : col[1], 100, true);
                if (landed && this.once("land")) {
                    this.burst(x, y + h / 2, 50, 160, 300, 2, col, Kind.DROP, true);
                    this.host.shake(4);
                }
                if (landed && after < 0.6F) {
                    float f = after / 0.6F;
                    ring(g, x, y + h / 2, 10 + f * w * 1.4F, alpha(col[1], 1 - f), 40, 2);
                }
            }
            case BRAWLER -> {
                if (landed && this.once("land")) {
                    this.host.shake(15);
                    this.host.flash(0xFFC0A0);
                    this.burst(x, y + h / 2, 50, 220, 300, 3, new int[]{0xFFB09070, 0xFF8A7058, 0xFF6A5A4A}, Kind.CHUNK, true);
                    this.burst(x, y, 30, 260, 0, 3, col, Kind.STAR, true);
                }
                if (landed && after < 0.6F) {
                    float f = after / 0.6F;
                    ring(g, x, y + h / 2, 10 + f * W * 0.35F, alpha(0xE0C8A0, 1 - f), 70, 4);
                }
            }
            case SCULK_HORROR -> {
                // the shriek: rings across the whole table, everything dims
                g.fill(0, 0, W, H, alpha(0x001014, 0.5F * (e < hit ? e / (float) hit : Math.max(0, 1 - after * 1.2F))));
                if (!landed && chance(60, dt)) this.add(Kind.DOT, x + (rnd() - 0.5F) * w * 1.6F, y + h / 2, (rnd() - 0.5F) * 20, -40, 0.6F, 2, col[(int) (rnd() * 3)], 0, true);
                if (landed) {
                    for (int k = 0; k < 4; k++) {
                        float f = after * 1.4F - k * 0.15F;
                        if (f < 0 || f > 1) continue;
                        ring(g, x, y, 10 + f * W * 0.6F, alpha(k % 2 == 0 ? col[0] : col[2], 1 - f), 90, 3);
                    }
                    if (this.once("land")) this.host.shake(6);
                }
            }
            case PIGBAT -> {
                if (e < ENTRY_MS - 400 && chance(90, dt)) this.add(Kind.STAR, x + (rnd() - 0.5F) * w * 2.4F, y - h - rnd() * 30, (rnd() - 0.5F) * 20, 60, 1.1F, 2 + rnd() * 2, col[(int) (rnd() * 3)], 160, true);
                if (landed && this.once("land")) this.burst(x, y, 40, 200, 120, 3, col, Kind.STAR, true);
            }
            case OLD_CREEPER -> {
                if (landed && this.once("land")) {
                    this.burst(x, y, 60, 90, -10, 5, new int[]{0x9060E060, 0x8030A030, 0x70B8FF90}, Kind.SMOKE, true);
                    this.host.shake(4);
                }
                if (landed && after < 0.7F) ring(g, x, y, 10 + after / 0.7F * w * 1.5F, alpha(col[0], 1 - after / 0.7F), 40, 3);
            }
            case MOUNTAIN_GOAT -> {
                if (landed && this.once("land")) {
                    this.host.shake(9);
                    this.burst(x, y, 70, 260, 60, 1, col, Kind.FLAKE, true);
                }
                if (landed && after < 0.5F) ring(g, x, y + h / 2, 10 + after * 2 * w * 1.2F, alpha(0xFFFFFF, 1 - after * 2), 50, 3);
            }
            case GENTLE_ENDERMAN -> this.voidEnderman(g, x, y, w, h, e, now, dt);
            case ENDER_SNATCH -> {
                // purple particles pulled in, then a pop: it's there
                if (!landed && chance(220, dt)) {
                    double a = rnd() * Math.PI * 2;
                    float r = Math.max(w, h) * (0.9F + rnd() * 0.6F), life = Math.max(0.05F, (hit - e) / 1000F);
                    float sx = x + (float) Math.cos(a) * r, sy = y + (float) Math.sin(a) * r;
                    P p = this.add(Kind.DOT, sx, sy, (x - sx) / life, (y - sy) / life, life, 2, col[(int) (rnd() * 3)], 0, true);
                    if (p != null) p.drag = 0;
                }
                if (landed && this.once("land")) {
                    this.host.flash(0xC060FF);
                    this.burst(x, y, 60, 220, 0, 2, col, Kind.DOT, true);
                }
                if (c == TradingCard.ENDER_SNATCH) g.fill(0, 0, W, H, alpha(0x10001A, 0.4F * Math.max(0, 1 - after * 1.3F)));
            }
            case SWORD_IN_THE_STONE -> this.swordImpact(g, x, y, w, h, e, dt);
            case HOME_SWEET_HOME -> {
                PackScreen.glow(g, x, y, w * 2.4F, h * 2F, alpha(col[0], 0.35F * Math.max(0, 1 - after)));
                if (landed && this.once("land")) {
                    this.burst(x, y + h / 3, 60, 120, -60, 2, col, Kind.DOT, true);
                    this.host.shake(3);
                }
            }
            case UNDYING_CAPTAIN -> {
                if (landed && this.once("land")) {
                    this.host.flash(0xE8FFB0);
                    this.host.shake(7);
                    this.burst(x, y, 110, 300, 140, 3, col, Kind.STAR, true);
                }
                if (landed && after < 0.6F) ring(g, x, y, 10 + after / 0.6F * W * 0.25F, alpha(col[1], 1 - after / 0.6F), 50, 3);
            }
            case LLAMA_CARAVAN -> {
                if (!landed || after < 0.5F) {
                    if (chance(60, dt)) this.add(Kind.SMOKE, x - w + rnd() * w * 2, y + h / 2, -30 - rnd() * 30, -6, 0.9F, 3 + rnd() * 2, rnd() < 0.5F ? 0x80E8D0A0 : 0x70C09060, 0, true);
                }
                if (landed && this.once("land")) this.host.shake(6);
            }
            case BUSY_BEE -> {
                // a swarm spirals in and settles
                float f = Math.min(1, e / (float) (hit + 500));
                for (int k = 0; k < 9; k++) {
                    double a = e / 160.0 + k * Math.PI * 2 / 9;
                    float r = (1 - f) * Math.max(w, h) * 1.8F + w * 0.5F;
                    bee(g, x + (float) Math.cos(a) * r, y + (float) Math.sin(a) * r * 0.7F, now, Math.sin(a) > 0);
                }
                if (landed && this.once("land")) this.burst(x, y, 30, 120, 0, 1, new int[]{0xFFFFF4A0, 0xFFFFD020}, Kind.DOT, true);
            }
            case NIGHT_RUNNER -> {
                if (!landed && chance(200, dt)) {
                    P p = this.add(Kind.STREAK, x - (1 - e / (float) hit) * W * 0.7F + w / 2, y + (rnd() - 0.5F) * h, -260, 0, 0.3F, 3 + rnd() * 3, 0xC0FFFFFF, 0, true);
                    if (p != null) p.drag = 0;
                }
                if (landed && this.once("land")) {
                    this.host.shake(5);
                    this.burst(x + w / 2, y + h / 2, 30, 140, 160, 2, new int[]{0xFF8A7058, 0xFF6A5A4A}, Kind.CHUNK, true);
                }
                if (landed && after < 0.4F) {
                    int ex = (int) x, ey = (int) (y - h * 0.18F);
                    g.fill(ex - 6, ey, ex - 2, ey + 2, 0xFFFF3030);
                    g.fill(ex + 2, ey, ex + 6, ey + 2, 0xFFFF3030);
                }
            }
            case CURSED_TOME -> {
                // a circle of runes closing in
                g.fill(0, 0, W, H, alpha(0x0A0014, 0.35F * Math.max(0, 1 - after * 1.2F)));
                var font = Minecraft.getInstance().font;
                float f = Math.min(1, e / (float) (hit + 300));
                float r = (1 - f) * Math.max(w, h) * 1.6F + Math.max(w, h) * 0.6F;
                for (int k = 0; k < 12; k++) {
                    double a = -e / 500.0 + k * Math.PI * 2 / 12;
                    g.text(font, RUNES[(k * 3) % RUNES.length], (int) (x + Math.cos(a) * r) - 3, (int) (y + Math.sin(a) * r * 0.8F) - 4, alpha(col[k % 2], 1 - after), false);
                }
                if (landed && this.once("land")) this.burst(x, y, 24, 120, -20, 9, col, Kind.GLYPH, true);
            }
            case HEROBRINE -> {
                // the lights go out; two white eyes
                float dark = Math.min(1, e / 250F) * Math.max(0, 1 - Math.max(0, e - 900) / 400F);
                g.fill(0, 0, W, H, alpha(0x000000, 0.75F * dark));
                if (e > 250) {
                    int ex = W / 2, ey = H / 2 - 10, s = Math.max(4, H / 60);
                    boolean blink = (e / 90) % 9 == 0;
                    if (!blink) {
                        g.fill(ex - s * 4, ey, ex - s, ey + s, alpha(0xFFFFFF, dark));
                        g.fill(ex + s, ey, ex + s * 4, ey + s, alpha(0xFFFFFF, dark));
                        PackScreen.glow(g, ex, ey, s * 12, s * 6, alpha(0xC0E8FF, 0.4F * dark));
                    }
                    // static
                    Random r = new Random(e / 50);
                    for (int k = 0; k < 14; k++) {
                        int sx = r.nextInt(W), sy = r.nextInt(H);
                        g.fill(sx, sy, sx + 4 + r.nextInt(30), sy + 1, alpha(0xFFFFFF, 0.25F * dark));
                    }
                }
            }
            case BRING_THE_NIGHT -> {
                // the sky turns to night, stars come out, the moon rises
                float dark = Math.min(1, e / 400F) * Math.max(0, 1 - Math.max(0, e - 950) / 350F);
                g.fill(0, 0, W, H, alpha(0x060A28, 0.7F * dark));
                Random r = new Random(77);
                for (int k = 0; k < 50; k++) {
                    int sx = r.nextInt(W), sy = r.nextInt(H * 2 / 3);
                    float tw = 0.5F + 0.5F * (float) Math.sin(now / 200.0 + k);
                    g.fill(sx, sy, sx + 1 + (k % 5 == 0 ? 1 : 0), sy + 1 + (k % 5 == 0 ? 1 : 0), alpha(0xFFFFFF, dark * tw));
                }
                float mr = Math.max(8, H / 22F), mx = W * 0.78F, my = H * 0.28F + (1 - Math.min(1, e / 600F)) * H * 0.3F;
                PackScreen.glow(g, mx, my, mr * 5, mr * 5, alpha(0xC8D0FF, 0.35F * dark));
                g.fill((int) (mx - mr), (int) (my - mr), (int) (mx + mr), (int) (my + mr), alpha(0xF0F0FF, dark));
                g.fill((int) (mx - mr * 0.3F), (int) (my - mr * 0.5F), (int) (mx), (int) (my - mr * 0.1F), alpha(0xC8C8E0, dark));
            }
            case SKELETON_TRAP -> {
                float dark = Math.min(1, e / 250F) * Math.max(0, 1 - Math.max(0, e - 950) / 350F);
                g.fill(0, 0, W, H, alpha(0x080A14, 0.55F * dark));
                if (e > 250 && (e / 70) % 5 < 2 && e < 1000) {
                    long seed = e / 140;
                    Random r = new Random(seed);
                    float bx = W * (0.2F + r.nextFloat() * 0.6F);
                    bolt(g, bx, -10, bx + (r.nextFloat() - 0.5F) * 80, H * (0.25F + r.nextFloat() * 0.3F), seed, 0x9080A0FF, 0xFFFFFFFF, 2);
                    if (this.once("bolt" + seed)) this.host.flash(0xD0D8FF);
                }
            }
            default -> {
                if (landed && this.once("land")) {
                    this.host.shake(6);
                    this.burst(x, y, 60, 260, 0, 3, col, bit(c), true);
                }
            }
        }
    }

    private void entrySound(TradingCard c) {
        switch (c) {
            case CHARGED_CREEPER -> {
                sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 1.2F, 0.6F);
                sound(SoundEvents.LIGHTNING_BOLT_IMPACT, 1.0F, 0.8F);
            }
            case ENDER_DRAGON -> {
                sound(SoundEvents.ENDER_DRAGON_FLAP, 0.8F, 0.8F);
                sound(SoundEvents.ENDER_DRAGON_GROWL, 1.0F, 0.6F);
            }
            case THE_WITHER -> sound(SoundEvents.WITHER_SPAWN, 1.1F, 0.45F);
            case STEVE -> {
                sound(SoundEvents.STONE_BREAK, 0.9F, 0.8F);
                sound(SoundEvents.PLAYER_LEVELUP, 1.2F, 0.5F);
            }
            case WEEPING_SHRINE -> {
                sound(SoundEvents.WEATHER_RAIN, 1.0F, 0.8F);
                sound(SoundEvents.BUCKET_EMPTY, 0.8F, 0.7F);
            }
            case BRAWLER -> {
                sound(SoundEvents.ANVIL_LAND, 0.6F, 0.6F);
                sound(SoundEvents.PLAYER_ATTACK_STRONG, 0.7F, 0.8F);
            }
            case SCULK_HORROR -> sound(SoundEvents.SCULK_SHRIEKER_SHRIEK, 1.0F, 0.6F);
            case PIGBAT -> {
                sound(SoundEvents.PIGLIN_CELEBRATE, 1.3F, 0.6F);
                sound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.9F, 0.6F);
            }
            case OLD_CREEPER -> sound(SoundEvents.CREEPER_PRIMED, 0.6F, 0.7F);
            case MOUNTAIN_GOAT -> {
                sound(SoundEvents.GOAT_RAM_IMPACT, 1.0F, 0.8F);
                sound(SoundEvents.SNOW_BREAK, 0.8F, 0.8F);
            }
            case GENTLE_ENDERMAN -> {
                sound(SoundEvents.PORTAL_AMBIENT, 1.4F, 0.5F);
                sound(SoundEvents.ENDERMAN_AMBIENT, 0.7F, 0.7F);
            }
            case ENDER_SNATCH -> {
                sound(SoundEvents.ENDERMAN_STARE, 1.0F, 0.6F);
                sound(SoundEvents.ENDERMAN_TELEPORT, 0.7F, 0.8F);
            }
            case SWORD_IN_THE_STONE -> sound(SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.8F, 0.6F);
            case HOME_SWEET_HOME -> {
                sound(SoundEvents.CAMPFIRE_CRACKLE, 1.0F, 1.0F);
                sound(SoundEvents.WOODEN_DOOR_CLOSE, 1.0F, 0.7F);
            }
            case UNDYING_CAPTAIN -> sound(SoundEvents.TOTEM_USE, 1.1F, 0.5F);
            case LLAMA_CARAVAN -> {
                sound(SoundEvents.LLAMA_AMBIENT, 1.0F, 0.8F);
                sound(SoundEvents.LLAMA_STEP, 1.0F, 0.8F);
            }
            case BUSY_BEE -> sound(SoundEvents.BEE_POLLINATE, 1.0F, 0.9F);
            case NIGHT_RUNNER -> sound(SoundEvents.PHANTOM_SWOOP, 1.2F, 0.7F);
            case CURSED_TOME -> sound(SoundEvents.ENCHANTMENT_TABLE_USE, 0.7F, 0.9F);
            case HEROBRINE -> sound(SoundEvents.AMBIENT_CAVE.value(), 1.0F, 0.9F);
            case BRING_THE_NIGHT -> {
                sound(SoundEvents.PHANTOM_AMBIENT, 0.8F, 0.6F);
                sound(SoundEvents.AMBIENT_CAVE.value(), 0.8F, 0.6F);
            }
            case SKELETON_TRAP -> sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 1.0F, 0.6F);
            default -> sound(SoundEvents.BEACON_ACTIVATE, 1.2F, 0.6F);
        }
    }

    // a filled circle
    private static void disk(GuiGraphicsExtractor g, float cx, float cy, float rx, float ry, int color) {
        if (rx < 1 || ry < 1) return;
        for (int dy = (int) -ry; dy <= (int) ry; dy++) {
            float hw = rx * (float) Math.sqrt(Math.max(0, 1 - (dy * dy) / (ry * ry)));
            g.fill((int) (cx - hw), (int) cy + dy, (int) (cx + hw), (int) cy + dy + 1, color);
        }
    }

    // a big pixel sword pointing down, its tip at (tx, ty), u: one pixel's size
    private static void bigSword(GuiGraphicsExtractor g, float tx, float ty, float u, int alphaMul) {
        int a = alphaMul << 24;
        int x = (int) tx;
        int blade = (int) (u * 22), bw = Math.max(2, (int) (u * 3));
        int top = (int) ty - blade;
        // the blade (a steel edge, a light ridge), its point
        g.fill(x - bw / 2, top, x + bw - bw / 2, (int) ty - (int) (u * 2), a | 0xC8D0DA);
        g.fill(x, top, x + Math.max(1, bw / 3), (int) ty - (int) (u * 2), a | 0xFFFFFF);
        g.fill(x - bw / 4, (int) ty - (int) (u * 2), x + bw - bw / 2 - bw / 4, (int) ty, a | 0xC8D0DA);
        // the crossguard, the grip, the pommel
        int gw = (int) (u * 11), gh = Math.max(2, (int) (u * 2));
        g.fill(x - gw / 2, top - gh, x + gw / 2, top, a | 0xE3B44C);
        g.fill(x - gw / 2, top - gh, x + gw / 2, top - gh + 1, a | 0xFFE89A);
        int grip = (int) (u * 6);
        g.fill(x - bw / 2, top - gh - grip, x + bw - bw / 2, top - gh, a | 0x6A3C1C);
        int pw = Math.max(3, (int) (u * 4));
        g.fill(x - pw / 2, top - gh - grip - pw, x + pw - pw / 2, top - gh - grip, a | 0xE3B44C);
    }

    // Sword in the Stone: a giant sword falls out of the sky and slams into the stone. A white flash, cracks running
    // out through the table, a gold shockwave, stone flying; the sword stays standing in it, glowing, then fades.
    private void swordImpact(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, float dt) {
        int W = this.host.width(), H = this.host.height();
        long hit = 330;
        float u = Math.max(2, h / 16F);
        if (e < hit) {
            // falling, faster and faster; a dark shadow growing where it'll land; wind streaks
            float t = e / (float) hit, f = t * t;
            float tipY = -u * 30 + (y + h * 0.05F + u * 30) * f;
            disk(g, x, y + h * 0.42F, w * 0.5F * f, h * 0.1F * f, alpha(0x000000, 0.45F * f));
            g.fill(0, 0, W, H, alpha(0x000000, 0.25F * t));
            bigSword(g, x, tipY, u, 255);
            if (chance(90, dt)) {
                P p = this.add(Kind.STREAK, x + (rnd() - 0.5F) * u * 10, tipY - u * 30 - rnd() * 20, 0, -200, 0.15F, 1, 0xB0FFFFFF, 0, true);
                if (p != null) {
                    p.drag = 0;
                    p.kind = Kind.DROP;
                    p.size = 6;
                }
            }
            return;
        }
        float a = (e - hit) / (float) (ENTRY_MS - hit);
        if (this.once("land")) {
            this.host.flash(0xFFFFFF);
            this.host.shake(14);
            sound(SoundEvents.ANVIL_LAND, 0.5F, 0.8F);
            sound(SoundEvents.BELL_BLOCK, 0.7F, 0.8F);
            sound(SoundEvents.STONE_BREAK, 0.6F, 1.0F);
            this.burst(x, y, 50, 300, 420, 3, new int[]{0xFF8A8A8A, 0xFF6E6E6E, 0xFFA8A8A8, 0xFF5A5A5A}, Kind.CHUNK, true);
            this.burst(x, y - h * 0.1F, 60, 340, 0, 3, new int[]{0xFFFFE070, 0xFFFFFFFF, 0xFFFFC040}, Kind.STAR, true);
            this.burst(x, y + h * 0.4F, 16, 70, -15, 5, new int[]{0x90B0A898, 0x80908878}, Kind.SMOKE, true);
        }
        // cracks running out through the table from where it hit
        float grow = Math.min(1, a * 5), fade = Math.max(0, 1 - Math.max(0, a - 0.4F) / 0.6F);
        Random r = new Random(4242);
        for (int k = 0; k < 9; k++) {
            double ang = k * Math.PI * 2 / 9 + r.nextFloat() * 0.5F;
            float len = (w * 0.9F + r.nextFloat() * w * 1.2F) * grow, px = x, py = y + h * 0.3F;
            for (int seg = 0; seg < 4; seg++) {
                ang += (r.nextFloat() - 0.5F) * 0.8F;
                float nx = px + (float) Math.cos(ang) * len / 4, ny = py + (float) Math.sin(ang) * len / 4 * 0.6F;
                line(g, px, py, nx, ny, 2, alpha(0x101010, 0.8F * fade));
                line(g, px, py - 1, nx, ny - 1, 1, alpha(0xFFE070, 0.6F * fade * (1 - a)));
                px = nx;
                py = ny;
            }
        }
        // the gold shockwave, and a white ring flat along the table
        if (a < 0.45F) {
            float f = a / 0.45F;
            ring(g, x, y, 14 + f * W * 0.4F, alpha(0xFFE070, 1 - f), 90, 4);
            ring(g, x, y, 8 + f * W * 0.25F, alpha(0xFFFFFF, 1 - f), 70, 3);
            for (int k = 0; k < 2; k++) {
                float rr = (10 + f * W * (0.3F + k * 0.12F));
                for (int i = 0; i < 60; i++) {
                    double an = Math.PI * 2 * i / 60;
                    int px = (int) (x + Math.cos(an) * rr), py = (int) (y + h * 0.35F + Math.sin(an) * rr * 0.25F);
                    g.fill(px - 1, py, px + 2, py + 1, alpha(0xFFF4C0, (1 - f) * 0.8F));
                }
            }
        }
        // the sword, standing in the stone, glowing, then gone
        float stand = Math.max(0, 1 - Math.max(0, a - 0.55F) / 0.45F);
        if (stand > 0) {
            PackScreen.glow(g, x, y - u * 14, u * 14, u * 34, alpha(0xFFE070, 0.45F * stand));
            bigSword(g, x, y + h * 0.05F, u, (int) (255 * stand));
        }
    }

    // a tall black Enderman, standing with its feet at (cx, feet), u: one pixel's size; eyes glowing purple
    private static void shadowEnderman(GuiGraphicsExtractor g, float cx, float feet, float u, float show, long now) {
        int a = (int) (255 * Math.max(0, Math.min(1, show))) << 24;
        int x = (int) cx, f = (int) feet;
        int leg = (int) (u * 14), body = (int) (u * 12), head = (int) (u * 8), lw = Math.max(1, (int) (u * 2));
        int bodyTop = f - leg - body, headTop = bodyTop - head;
        float sway = (float) Math.sin(now / 250.0) * u;
        g.fill(x - (int) (u * 3), f - leg, x - (int) (u * 1), f, a | 0x050008);
        g.fill(x + (int) (u * 1), f - leg, x + (int) (u * 3), f, a | 0x050008);
        g.fill(x - (int) (u * 4), bodyTop, x + (int) (u * 4), f - leg, a | 0x0A0612);
        g.fill(x - (int) (u * 6) + (int) sway, bodyTop + (int) u, x - (int) (u * 6) + lw + (int) sway, bodyTop + (int) (u * 22), a | 0x050008);
        g.fill(x + (int) (u * 6) - lw - (int) sway, bodyTop + (int) u, x + (int) (u * 6) - (int) sway, bodyTop + (int) (u * 22), a | 0x050008);
        g.fill(x - head / 2, headTop, x + head / 2, bodyTop, a | 0x0A0612);
        // the eyes: bright purple, a glow round them
        int ey = headTop + head / 2;
        PackScreen.glow(g, x, ey, head * 1.6F, head * 0.8F, ((int) (0x70 * Math.min(1, show)) << 24) | 0xE070FF);
        g.fill(x - head / 2 + (int) u, ey, x - (int) u, ey + Math.max(1, (int) u), a | 0xF0A0FF);
        g.fill(x + (int) u, ey, x + head / 2 - (int) u, ey + Math.max(1, (int) u), a | 0xF0A0FF);
        g.fill(x - head / 2 + (int) u, ey, x - (int) (u * 2), ey + Math.max(1, (int) u), a | 0xCC33FF);
        g.fill(x + (int) (u * 2), ey, x + head / 2 - (int) u, ey + Math.max(1, (int) u), a | 0xCC33FF);
    }

    // Gentle Enderman: the table goes dark, a black void tears open, black wisps are sucked into it, and a towering
    // shadow Enderman rises out of it with glowing purple eyes, stares, then blinks into its card in a burst of
    // black and purple.
    private void voidEnderman(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, long now, float dt) {
        int W = this.host.width(), H = this.host.height();
        long hit = 820;
        float u = Math.max(1.5F, h / 22F);
        float dark = Math.min(1, e / 250F) * (e < hit ? 1 : Math.max(0, 1 - (e - hit) / 400F));
        g.fill(0, 0, W, H, alpha(0x050008, 0.62F * dark));
        // the void: a black hole with a purple rim, wobbling
        float open = e < hit ? Math.min(1, e / 300F) : Math.max(0, 1 - (e - hit) / 250F);
        float vr = w * 0.75F * open, vy = y + h * 0.35F;
        if (open > 0) {
            float wob = (float) Math.sin(now / 90.0) * 2;
            disk(g, x, vy, vr + 4 + wob, (vr + 4 + wob) * 0.35F, alpha(0x9A30E0, 0.7F * open));
            disk(g, x, vy, vr + 1, (vr + 1) * 0.35F, alpha(0x30004A, 0.9F));
            disk(g, x, vy, vr * 0.8F, vr * 0.8F * 0.35F, 0xFF000000);
        }
        // black wisps and purple motes sucked in
        if (e < hit && chance(120, dt)) {
            double an = rnd() * Math.PI * 2;
            float rr = Math.max(w, h) * (1.2F + rnd()), life = 0.45F;
            float sx = x + (float) Math.cos(an) * rr, sy = vy + (float) Math.sin(an) * rr * 0.5F;
            P p = this.add(rnd() < 0.6F ? Kind.SMOKE : Kind.DOT, sx, sy, (x - sx) / life, (vy - sy) / life, life, rnd() < 0.6F ? 2 + rnd() * 2 : 2,
                rnd() < 0.6F ? 0xD0000000 : 0xFFCC66FF, 0, true);
            if (p != null) p.drag = 0;
        }
        // the shadow Enderman rising out of the void, staring
        if (e > 200 && e < hit) {
            float rise = Math.min(1, (e - 200) / 380F), ease = 1 - (1 - rise) * (1 - rise);
            float tall = u * 34;
            float feet = vy + tall * (1 - ease) * 0.9F;
            boolean flick = e > hit - 160 && ((e / 35) % 2 == 0);
            if (!flick) shadowEnderman(g, x + (e > hit - 160 ? (rnd() - 0.5F) * 6 : 0), feet, u, ease, now);
            // (clip the part still under the void: cover it with the void's front lip)
            if (open > 0) disk(g, x, vy + vr * 0.2F, vr * 0.8F, vr * 0.12F, 0xFF000000);
        }
        if (e >= hit && this.once("land")) {
            sound(SoundEvents.ENDERMAN_TELEPORT, 0.8F, 1.0F);
            sound(SoundEvents.ENDERMAN_SCREAM, 1.4F, 0.35F);
            this.host.flash(0x400060);
            this.host.shake(6);
            this.burst(x, y, 40, 160, 0, 4, new int[]{0xD0000000, 0xC0100018}, Kind.SMOKE, true);
            this.burst(x, y, 60, 260, 0, 2, new int[]{0xFFCC66FF, 0xFFE8A8FF, 0xFF7A2AA8}, Kind.DOT, true);
        }
        if (e >= hit && e < hit + 350) {
            float f = (e - hit) / 350F;
            ring(g, x, y, 8 + f * w * 1.6F, alpha(0xCC66FF, 1 - f), 50, 3);
            ring(g, x, y, 4 + f * w * 1.1F, alpha(0x000000, 1 - f), 40, 3);
        }
    }

    // ── using its power, attacking ──

    // its own show instead of the plain effect (the plain shot/blast isn't drawn)
    static boolean replaces(TradingCard c, int fx) {
        return (c == TradingCard.CHARGED_CREEPER && fx == FX_BOOM) || (c == TradingCard.THE_WITHER && fx == FX_BOOM)
            || (c == TradingCard.ENDER_DRAGON && fx == FX_BREATH) || (c == TradingCard.SKELETON_TRAP && fx == FX_FIRE);
    }

    // its lead-in (before what it does shows), when it has its own show
    static long lead(TradingCard c, int fx, long plain) {
        if (!replaces(c, fx)) return plain;
        return switch (c) {
            case CHARGED_CREEPER -> 1050;
            case THE_WITHER -> 720;
            case ENDER_DRAGON -> 800;
            default -> 450;
        };
    }

    // the sound as its step starts (null: the plain one)
    boolean startSound(TradingCard c, int fx) {
        if (!replaces(c, fx)) return false;
        switch (c) {
            case CHARGED_CREEPER -> sound(SoundEvents.CREEPER_PRIMED, 0.9F, 1.0F);
            case THE_WITHER -> sound(SoundEvents.WITHER_SHOOT, 0.9F, 0.7F);
            case ENDER_DRAGON -> sound(SoundEvents.ENDER_DRAGON_GROWL, 1.1F, 0.7F);
            default -> sound(SoundEvents.SKELETON_HORSE_AMBIENT, 1.0F, 0.6F);
        }
        return true;
    }

    // An Epic using its power or attacking: from src to its targets. ms: into the step; lead: when it lands.
    void use(GuiGraphicsExtractor g, TradingCard c, int fx, float[] src, List<float[]> targets, long ms, long lead, long dur, long now, float dt, float tw, float th) {
        int[] col = colors(c);
        int W = this.host.width(), H = this.host.height();
        float t = lead <= 0 ? 1 : Math.min(1, ms / (float) lead);
        if (c == TradingCard.CHARGED_CREEPER && fx == FX_BOOM) {
            // it swells, flashing white faster and faster...
            if (ms < lead) {
                float sw = 1 + 0.4F * t * t;
                g.fill(0, 0, W, H, alpha(0x000818, 0.35F * t));
                art(g, c, src[0], src[1], tw * sw, tw * sw * 75 / 110, 0xFFFFFFFF);
                boolean white = Math.sin(t * t * 60) > 0;
                if (white) g.fill((int) (src[0] - tw * sw / 2), (int) (src[1] - tw * sw * 75 / 220), (int) (src[0] + tw * sw / 2), (int) (src[1] + tw * sw * 75 / 220), 0xC0FFFFFF);
                this.aura(g, c, src[0], src[1], tw * sw, th * sw, now, dt);
                if (chance(40 * t, dt)) bolt(g, src[0], src[1], src[0] + (rnd() - 0.5F) * 80, src[1] + (rnd() - 0.5F) * 80, now / 40, 0x9060B0FF, 0xFFFFFFFF, 1);
            }
            // ...and goes off: a blue-white blast, lightning to everything it hits, smoke and rubble
            if (ms >= lead && this.once("boom")) {
                this.host.flash(0xE8F4FF);
                this.host.shake(16);
                sound(SoundEvents.GENERIC_EXPLODE.value(), 0.6F, 1.0F);
                sound(SoundEvents.LIGHTNING_BOLT_IMPACT, 0.8F, 1.0F);
                sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 1.3F, 0.7F);
                this.burst(src[0], src[1], 150, 520, 0, 3, col, Kind.STAR, true);
                this.burst(src[0], src[1], 50, 130, -20, 6, new int[]{0xB0505058, 0xA0707078, 0x90303036}, Kind.SMOKE, true);
                this.burst(src[0], src[1], 50, 300, 420, 3, new int[]{0xFF5DA03A, 0xFF3E7A28, 0xFF7F7F7F, 0xFF4A4A4A}, Kind.CHUNK, true);
                for (float[] at : targets) this.burst(at[0], at[1], 24, 200, 0, 2, col, Kind.STAR, true);
            }
            if (ms >= lead && ms < lead + 750) {
                float f = (ms - lead) / 750F;
                PackScreen.glow(g, src[0], src[1], 60 + f * W * 0.6F, 60 + f * W * 0.6F, alpha(0xB0E0FF, 0.6F * (1 - f)));
                ring(g, src[0], src[1], 20 + f * W * 0.7F, alpha(0xFFFFFF, 1 - f), 110, 5);
                ring(g, src[0], src[1], 14 + f * W * 0.5F, alpha(col[0], 1 - f), 90, 4);
                ring(g, src[0], src[1], 8 + f * W * 0.32F, alpha(col[1], 1 - f), 70, 3);
                if (f < 0.55F && ((ms / 45) % 3 != 2)) {
                    int k = 0;
                    for (float[] at : targets) bolt(g, src[0], src[1], at[0], at[1], ms / 60 + (k++) * 17L, 0xA060B0FF, 0xFFFFFFFF, 2);
                }
            }
            return;
        }
        if (c == TradingCard.THE_WITHER && fx == FX_BOOM) {
            g.fill(0, 0, W, H, alpha(0x000000, 0.3F * (ms < lead ? t : Math.max(0, 1 - (ms - lead) / 400F))));
            if (ms < lead) {
                int k = 0;
                for (float[] at : targets) {
                    float tt = Math.max(0, Math.min(1, (ms - k * 90) / (float) (lead - 180)));
                    float arc = (float) Math.sin(Math.PI * tt) * 40 * (k % 2 == 0 ? 1 : -1);
                    float x = src[0] + (at[0] - src[0]) * tt + arc * 0.3F, y = src[1] + (at[1] - src[1]) * tt - Math.abs(arc);
                    skull(g, x, y, (int) Math.max(7, tw * 0.18F), 0xFF2A2A30);
                    if (chance(80, dt)) this.add(Kind.SMOKE, x, y, 0, 0, 0.5F, 2, 0x90202024, -5, true);
                    k++;
                }
            }
            if (ms >= lead && this.once("hit")) {
                sound(SoundEvents.GENERIC_EXPLODE.value(), 0.9F, 0.8F);
                this.host.shake(9);
                for (float[] at : targets) {
                    this.burst(at[0], at[1], 18, 90, -20, 5, new int[]{0xB0202024, 0xA0404048}, Kind.SMOKE, true);
                    this.burst(at[0], at[1], 20, 200, 0, 2, new int[]{0xFF9A9AB0, 0xFFFFFFFF}, Kind.STAR, true);
                }
            }
            if (ms >= lead && ms < lead + 500) {
                float f = (ms - lead) / 500F;
                for (float[] at : targets) ring(g, at[0], at[1], 6 + f * 50, alpha(0x000000, 1 - f), 30, 3);
            }
            return;
        }
        if (c == TradingCard.ENDER_DRAGON && fx == FX_BREATH) {
            // a sweep of purple fire from it over every target
            g.fill(0, 0, W, H, alpha(0x14001E, 0.35F * (ms < lead ? t : Math.max(0, 1 - (ms - lead) / 500F))));
            if (ms < lead) {
                for (float[] at : targets) {
                    if (chance(70, dt)) {
                        float life = Math.max(0.12F, (lead - ms) / 1000F);
                        P p = this.add(rnd() < 0.3F ? Kind.SMOKE : Kind.DOT, src[0], src[1], (at[0] - src[0]) / life + (rnd() - 0.5F) * 40,
                            (at[1] - src[1]) / life + (rnd() - 0.5F) * 40, life, 2 + rnd() * 2, rnd() < 0.3F ? 0xA0B040FF : col[(int) (rnd() * 3)], 0, true);
                        if (p != null) p.drag = 0;
                    }
                }
                PackScreen.glow(g, src[0], src[1], tw * 1.6F, th * 1.4F, alpha(col[0], 0.4F * t));
            }
            if (ms >= lead && this.once("hit")) {
                this.host.shake(10);
                this.host.flash(0xD050FF);
                for (float[] at : targets) this.burst(at[0], at[1], 30, 180, -40, 2, col, Kind.DOT, true);
            }
            if (ms >= lead && ms < lead + 600) {
                float f = (ms - lead) / 600F;
                for (float[] at : targets) {
                    ring(g, at[0], at[1], 8 + f * 50, alpha(col[0], 1 - f), 36, 3);
                    ring(g, at[0], at[1], 4 + f * 34, alpha(col[2], 1 - f), 28, 2);
                }
            }
            return;
        }
        if (c == TradingCard.SKELETON_TRAP && fx == FX_FIRE) {
            g.fill(0, 0, W, H, alpha(0x080A14, 0.45F * (ms < lead ? t : Math.max(0, 1 - (ms - lead) / 500F))));
            if (ms >= lead && ms < lead + 380 && ((ms / 50) % 3 != 2)) {
                int k = 0;
                for (float[] at : targets) bolt(g, at[0] + (rnd() - 0.5F) * 4, -10, at[0], at[1], ms / 60 + (k++) * 5L, 0xA080A0FF, 0xFFFFFFFF, 3);
            }
            if (ms >= lead && this.once("hit")) {
                this.host.flash(0xE0E8FF);
                this.host.shake(10);
                sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 1.1F, 0.7F);
                sound(SoundEvents.LIGHTNING_BOLT_IMPACT, 1.0F, 0.9F);
                for (float[] at : targets) this.burst(at[0], at[1], 40, 240, 0, 3, col, Kind.STAR, true);
            }
            return;
        }

        // the rest: its colours turning round it, its kind of bits trailing the shot and bursting where it lands
        if (ms < dur) {
            float r = Math.max(tw, th) * 0.62F, a0 = now / 300F;
            for (int k = 0; k < 12; k++) {
                double a = a0 + k * Math.PI * 2 / 12, b = -a0 * 1.4F + k * Math.PI * 2 / 12;
                int x1 = (int) (src[0] + Math.cos(a) * r), y1 = (int) (src[1] + Math.sin(a) * r);
                int x2 = (int) (src[0] + Math.cos(b) * r * 0.82F), y2 = (int) (src[1] + Math.sin(b) * r * 0.82F);
                g.fill(x1 - 2, y1 - 2, x1 + 2, y1 + 2, alpha(col[0], 0.9F));
                g.fill(x2 - 1, y2 - 1, x2 + 2, y2 + 2, alpha(col[1], 0.85F));
            }
            if (c == TradingCard.CHARGED_CREEPER && chance(8, dt)) bolt(g, src[0], src[1], src[0] + (rnd() - 0.5F) * 60, src[1] + (rnd() - 0.5F) * 60, now / 40, 0x9060B0FF, 0xFFFFFFFF, 1);
        }
        if (lead > 0 && ms < lead) {
            for (float[] at : targets) if (chance(70, dt)) {
                float x = src[0] + (at[0] - src[0]) * t, y = src[1] + (at[1] - src[1]) * t;
                this.add(bit(c), x, y, (rnd() - 0.5F) * 50, (rnd() - 0.5F) * 50, 0.5F, bit(c) == Kind.GLYPH ? 8 : 2, col[(int) (rnd() * 3)], 0, true);
            }
        }
        if (ms >= lead && this.once("hit")) {
            for (float[] at : targets) this.burst(at[0], at[1], 34, 230, bit(c) == Kind.DROP || bit(c) == Kind.CHUNK ? 260 : 0, bit(c) == Kind.GLYPH ? 8 : 3, col, bit(c), true);
            if (!targets.isEmpty()) {
                this.host.shake(5);
                sound(SoundEvents.AMETHYST_BLOCK_RESONATE, 0.7F, 0.8F);
            }
        }
        if (ms >= lead && ms < lead + 650) {
            float f = (ms - lead) / 650F;
            for (float[] at : targets) {
                ring(g, at[0], at[1], 10 + 70 * f, alpha(col[0], 1 - f), 40, 3);
                ring(g, at[0], at[1], 6 + 45 * f, alpha(col[1], 1 - f), 30, 2);
            }
        }
    }
}
