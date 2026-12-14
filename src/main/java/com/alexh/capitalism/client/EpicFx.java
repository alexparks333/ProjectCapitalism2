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

import static com.alexh.capitalism.network.CardGamePacket.*;

// The Epics' looks in the card game (CardGameScreen; Cards in Friendsville.md). Each Epic has its own, made from what's
// on its card:
//  - an ENTRANCE when it's played (a flock of pigbats and a jackpot of gold; a pickaxe breaking Steve out of a grass
//    block; a giant sword slamming into the stone; a shadow Enderman rising out of a black void...),
//  - an AURA while it's on the table (the Shrine's tears running, bats looping round Pigbat, chimney smoke off Home...),
//  - its POWERS and attacks (the Charged Creeper swelling and blowing up in blue lightning, the Shrine's tidal wave,
//    the Llamas' spit, Herobrine glitching a unit out of existence...).
// No banner, no big card in the middle: the card goes to the table like any other and the show happens there.
// Everything is drawn here from little pixel sprites (bats, coins, totems, llamas, a cottage...) and particles.
final class EpicFx {

    // how long an Epic's entrance lasts
    static final long ENTRY_MS = 1600;

    interface Host {
        void shake(float amp);

        void flash(int color);

        int width();

        int height();

        // the middle of a player's plate (0: you, 1: them)
        float[] plate(int side);
    }

    private enum Kind { DOT, STAR, DROP, SMOKE, GLYPH, FLAKE, STREAK, CHUNK, NUGGET, COIN, LEAF, PETAL, HEART, SOUL, BAT }

    private static final class P {
        float x, y, vx, vy, life, max, size, gravity, drag, spin;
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

    // ── each Epic's colours (its table glint; the rest draws its own) ──

    static int[] colors(TradingCard c) {
        return switch (c) {
            case CHARGED_CREEPER -> new int[]{0xFF9FE6FF, 0xFF4FA8FF, 0xFFFFFFFF};
            case ENDER_DRAGON -> new int[]{0xFFE040FF, 0xFFB040FF, 0xFF6A1FA0};
            case THE_WITHER -> new int[]{0xFF8AA8FF, 0xFF2A2A30, 0xFFE8C070};
            case STEVE -> new int[]{0xFFB8FF40, 0xFF5FD8FF, 0xFFFFFF60};
            case WEEPING_SHRINE -> new int[]{0xFF60B8FF, 0xFFB0E0FF, 0xFFFFFFFF};
            case BRAWLER -> new int[]{0xFFFFFFFF, 0xFFFF4030, 0xFFFFC040};
            case SCULK_HORROR -> new int[]{0xFF29DFEB, 0xFF0F6E73, 0xFF9AFFFF};
            case PIGBAT -> new int[]{0xFFFFD84A, 0xFFFF8A30, 0xFFE0B090};
            case OLD_CREEPER -> new int[]{0xFF60E060, 0xFFFFD040, 0xFFB8FF90};
            case MOUNTAIN_GOAT -> new int[]{0xFFFFFFFF, 0xFFB8D8FF, 0xFFA8C8E8};
            case BRING_THE_NIGHT -> new int[]{0xFF8090FF, 0xFF60E060, 0xFF2A3A8A};
            case GENTLE_ENDERMAN -> new int[]{0xFFCC66FF, 0xFFFF5040, 0xFF7A2AA8};
            case SWORD_IN_THE_STONE -> new int[]{0xFFFFE070, 0xFF7AE8E0, 0xFFFFFFFF};
            case HOME_SWEET_HOME -> new int[]{0xFFFF9A30, 0xFFFFD060, 0xFFE05A20};
            case UNDYING_CAPTAIN -> new int[]{0xFF60E060, 0xFFFFE040, 0xFFFFFFFF};
            case LLAMA_CARAVAN -> new int[]{0xFFE8D0A0, 0xFFC03A2A, 0xFFFFFFFF};
            case SKELETON_TRAP -> new int[]{0xFFD0E8FF, 0xFF8090A8, 0xFFFFFFFF};
            case BUSY_BEE -> new int[]{0xFFFFB020, 0xFFFFF4A0, 0xFF2A2A2A};
            case NIGHT_RUNNER -> new int[]{0xFFFF3030, 0xFF60E060, 0xFF8080A0};
            case ENDER_SNATCH -> new int[]{0xFFFF80B0, 0xFF1A1020, 0xFFE02040};
            case CURSED_TOME -> new int[]{0xFF60FFB0, 0xFF3A1060, 0xFFB070F0};
            case HEROBRINE -> new int[]{0xFFFFFFFF, 0xFF80E0FF, 0xFF202020};
            case GUARDIANS_TROVE -> new int[]{0xFFFFD84A, 0xFF60D8C8, 0xFFFFFFFF};
            case UNBROKEN_OAK -> new int[]{0xFF60E060, 0xFF8A5C34, 0xFFB8FF90};
            case TRAPPED_CHEST -> new int[]{0xFF70FF60, 0xFFB07840, 0xFFFFD860};
            case FIREBALL -> new int[]{0xFFFF8A20, 0xFFFFE060, 0xFFB02010};
            case VOLCANO -> new int[]{0xFFFF6A10, 0xFFFFC040, 0xFF3A2018};
            case HEROBRINES_SHADOW -> new int[]{0xFFFFFFFF, 0xFF505060, 0xFF101014};
            case RAGING_CHARLES -> new int[]{0xFFFF5030, 0xFF8AE8FF, 0xFFFFC040};
            case LOST_MINER -> new int[]{0xFFFFC860, 0xFF60D8FF, 0xFF8A6A40};
            case ENDLESS_MINECART -> new int[]{0xFFFF6040, 0xFFC0C0C8, 0xFFFFB040};
            case GHAST_MOTHER -> new int[]{0xFFFFFFFF, 0xFFFF8A20, 0xFFE03018};
            case WARDENS_HEARTBEAT -> new int[]{0xFF29DFEB, 0xFF0F6E73, 0xFFB0FFFF};
            case RAID_CAPTAIN -> new int[]{0xFFFF5030, 0xFFFFA030, 0xFF3A3A3A};
            case HAWKEYE_WITHER -> new int[]{0xFFB050FF, 0xFFE0B0FF, 0xFF2A2030};
            default -> new int[]{0xFFFFD860, 0xFF9A4FD6, 0xFFFFFFFF};
        };
    }

    private static final String[] RUNES = {"ᚠ", "ᚢ", "ᚦ", "ᚨ", "ᚱ", "ᚲ", "ᚷ", "ᚹ", "ᚺ", "ᚾ", "ᛁ", "ᛃ", "ᛇ", "ᛈ", "ᛉ", "ᛊ", "ᛏ", "ᛒ", "ᛖ", "ᛗ"};

    // ── particles ──

    private static float rnd() {
        return (float) Math.random();
    }

    private static boolean chance(float perSecond, float dt) {
        return rnd() < perSecond * dt;
    }

    private P add(Kind kind, float x, float y, float vx, float vy, float life, float size, int color, float gravity, boolean high) {
        if (this.parts.size() >= 1000) return null;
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
        p.spin = rnd() * 6.28F;
        if (kind == Kind.GLYPH) p.glyph = RUNES[(int) (rnd() * RUNES.length)];
        this.parts.add(p);
        return p;
    }

    private void burst(float x, float y, int n, float speed, float gravity, float size, int[] cols, Kind kind, boolean high) {
        for (int k = 0; k < n; k++) {
            double a = rnd() * Math.PI * 2;
            float v = speed * (0.3F + 0.7F * rnd());
            this.add(kind, x, y, (float) Math.cos(a) * v, (float) Math.sin(a) * v - (gravity > 0 ? speed * 0.4F : 0), 0.6F + rnd() * 0.8F,
                size * (0.7F + rnd() * 0.6F), cols[k % cols.length], gravity, high);
        }
    }

    // a fountain: upwards, falling back (coins, chunks)
    private void fountain(float x, float y, int n, float speed, float gravity, float size, int[] cols, Kind kind) {
        for (int k = 0; k < n; k++) {
            double a = -Math.PI / 2 + (rnd() - 0.5F) * 1.8F;
            float v = speed * (0.5F + 0.5F * rnd());
            this.add(kind, x, y, (float) Math.cos(a) * v, (float) Math.sin(a) * v, 1.0F + rnd() * 0.8F, size * (0.8F + rnd() * 0.5F), cols[k % cols.length], gravity, true);
        }
    }

    // something flying from (ax, ay) straight to (bx, by) in `life` seconds
    private void toward(Kind kind, float ax, float ay, float bx, float by, float life, float size, int color) {
        P p = this.add(kind, ax, ay, (bx - ax) / life, (by - ay) / life, life, size, color, 0, true);
        if (p != null) p.drag = 0;
    }

    void draw(GuiGraphicsExtractor g, float dt, boolean high) {
        var font = Minecraft.getInstance().font;
        for (int i = this.parts.size() - 1; i >= 0; i--) {
            P p = this.parts.get(i);
            if (p.high != high) continue;
            if (p.kind == Kind.LEAF || p.kind == Kind.PETAL) p.vx = (float) Math.sin(p.life * 5 + p.spin) * 22;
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
            int baseA = p.color >>> 24;
            int a = (int) (baseA * Math.min(1, f * 1.6F));
            int c = (a << 24) | (p.color & 0xFFFFFF);
            int x = (int) p.x, y = (int) p.y, s = Math.max(1, (int) p.size);
            switch (p.kind) {
                case DOT -> g.fill(x, y, x + s, y + s, c);
                case CHUNK -> {
                    g.fill(x, y, x + s, y + s, c);
                    g.fill(x, y, x + s, y + 1, (a << 24) | brighter(p.color));
                    g.fill(x + s - 1, y + 1, x + s, y + s, (a << 24) | darker(p.color));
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
                    g.fill(x, y - s * 2, x + 1, y, ((a / 2) << 24) | (p.color & 0xFFFFFF));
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
                case NUGGET -> nugget(g, x, y, s, a);
                case COIN -> coin(g, x, y, s, p.life * 9 + p.spin, a);
                case LEAF, PETAL -> {
                    g.fill(x, y, x + 2, y + 1, c);
                    g.fill(x + 1, y + 1, x + 3, y + 2, c);
                    g.fill(x + 1, y, x + 2, y + 1, (a << 24) | brighter(p.color));
                }
                case HEART -> heart(g, x, y, s, c);
                case SOUL -> {
                    boolean flick = ((int) (p.life * 20)) % 2 == 0;
                    g.fill(x, y, x + 1, y + 3, c);
                    g.fill(x - 1, y + 1, x + 2, y + 3, ((a * 2 / 3) << 24) | (p.color & 0xFFFFFF));
                    if (flick) g.fill(x, y - 1, x + 1, y, (a << 24) | 0xFFFFFF);
                }
                case BAT -> bat(g, x, y, s, (p.life * 14 + p.spin) % 2 < 1, p.vx < 0, a);
            }
        }
    }

    private static int brighter(int argb) {
        int r = Math.min(255, ((argb >> 16) & 255) + 70), gr = Math.min(255, ((argb >> 8) & 255) + 70), b = Math.min(255, (argb & 255) + 70);
        return r << 16 | gr << 8 | b;
    }

    private static int darker(int argb) {
        int r = ((argb >> 16) & 255) * 3 / 5, gr = ((argb >> 8) & 255) * 3 / 5, b = (argb & 255) * 3 / 5;
        return r << 16 | gr << 8 | b;
    }

    private static int alpha(int argb, float a) {
        return ((int) (Math.max(0, Math.min(1, a)) * 255) << 24) | (argb & 0xFFFFFF);
    }

    private static void sound(SoundEvent s, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, volume));
    }

    // ── shapes ──

    static void line(GuiGraphicsExtractor g, float ax, float ay, float bx, float by, int size, int color) {
        float dx = bx - ax, dy = by - ay;
        int steps = (int) Math.max(1, Math.max(Math.abs(dx), Math.abs(dy)) / Math.max(1, size * 0.7F));
        for (int i = 0; i <= steps; i++) {
            int x = (int) (ax + dx * i / steps), y = (int) (ay + dy * i / steps);
            g.fill(x - size / 2, y - size / 2, x - size / 2 + size, y - size / 2 + size, color);
        }
    }

    // a jagged lightning bolt (seed: its shape)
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

    // a ring flattened onto the table (a shockwave running along it)
    private static void floorRing(GuiGraphicsExtractor g, float cx, float cy, float r, int color, int dots, int size) {
        for (int i = 0; i < dots; i++) {
            double a = Math.PI * 2 * i / dots;
            int x = (int) (cx + Math.cos(a) * r), y = (int) (cy + Math.sin(a) * r * 0.28F);
            g.fill(x - size, y, x + size, y + Math.max(1, size / 2), color);
        }
    }

    private static void disk(GuiGraphicsExtractor g, float cx, float cy, float rx, float ry, int color) {
        if (rx < 1 || ry < 1) return;
        for (int dy = (int) -ry; dy <= (int) ry; dy++) {
            float hw = rx * (float) Math.sqrt(Math.max(0, 1 - (dy * dy) / (ry * ry)));
            g.fill((int) (cx - hw), (int) cy + dy, (int) (cx + hw), (int) cy + dy + 1, color);
        }
    }

    // comic-book impact lines: spikes out from a middle
    private static void starburst(GuiGraphicsExtractor g, float cx, float cy, float r, int n, int color, long seed) {
        Random rr = new Random(seed);
        for (int k = 0; k < n; k++) {
            double a = Math.PI * 2 * k / n + rr.nextFloat() * 0.2F;
            float in = r * (0.35F + rr.nextFloat() * 0.2F), out = r * (0.8F + rr.nextFloat() * 0.45F);
            line(g, cx + (float) Math.cos(a) * in, cy + (float) Math.sin(a) * in, cx + (float) Math.cos(a) * out, cy + (float) Math.sin(a) * out, k % 2 == 0 ? 3 : 2, color);
        }
    }

    // cracks running out from a point (seed: their shape; grow 0..1)
    private static void cracks(GuiGraphicsExtractor g, float x, float y, float reach, float grow, int dark, int glow, float glowA, long seed) {
        Random r = new Random(seed);
        for (int k = 0; k < 9; k++) {
            double ang = k * Math.PI * 2 / 9 + r.nextFloat() * 0.5F;
            float len = (reach * 0.6F + r.nextFloat() * reach * 0.8F) * grow, px = x, py = y;
            for (int seg = 0; seg < 4; seg++) {
                ang += (r.nextFloat() - 0.5F) * 0.8F;
                float nx = px + (float) Math.cos(ang) * len / 4, ny = py + (float) Math.sin(ang) * len / 4 * 0.55F;
                line(g, px, py, nx, ny, 2, dark);
                if (glowA > 0) line(g, px, py - 1, nx, ny - 1, 1, alpha(glow, glowA));
                px = nx;
                py = ny;
            }
        }
    }

    // a point on a piece's art (u, v: 0..1 across its picture), for a piece w x h with its middle at (x, y)
    private static float[] onArt(float x, float y, float w, float h, float u, float v) {
        float artW = w - 4, artH = artW * 75 / 110;
        return new float[]{x - w / 2 + 2 + artW * u, y - h / 2 + 2 + artH * v};
    }

    private static float artBottom(float y, float w, float h) {
        return y - h / 2 + 2 + (w - 4) * 75 / 110;
    }

    // ── sprites ──

    private static void nugget(GuiGraphicsExtractor g, int x, int y, int s, int a) {
        g.fill(x, y, x + s + 1, y + s, (a << 24) | 0xFFD84A);
        g.fill(x, y, x + s, y + 1, (a << 24) | 0xFFF6B8);
        g.fill(x + s, y + 1, x + s + 1, y + s, (a << 24) | 0xC0861A);
        g.fill(x + 1, y + s - 1, x + s + 1, y + s, (a << 24) | 0xC0861A);
    }

    // a spinning gold coin (spin: its turn, radians)
    private static void coin(GuiGraphicsExtractor g, int x, int y, int r, float spin, int a) {
        float c = (float) Math.abs(Math.cos(spin));
        int hw = Math.max(1, (int) (r * c));
        g.fill(x - hw, y - r, x + hw + 1, y + r + 1, (a << 24) | 0xC0861A);
        if (hw > 1) g.fill(x - hw + 1, y - r + 1, x + hw, y + r, (a << 24) | 0xFFD84A);
        if (hw > 2) g.fill(x - hw + 1, y - r + 1, x - hw + 2, y, (a << 24) | 0xFFF6B8);
        if (hw > 2 && r > 2) g.fill(x - 1, y - r / 2, x + 1, y + r / 2 + 1, (a << 24) | 0xE0A030);
    }

    private static final String[] HEART = {".XX.XX.", "XXXXXXX", "XXXXXXX", ".XXXXX.", "..XXX..", "...X..."};

    private static void heart(GuiGraphicsExtractor g, int x, int y, int p, int color) {
        for (int r = 0; r < HEART.length; r++) {
            for (int c = 0; c < 7; c++) {
                if (HEART[r].charAt(c) == 'X') g.fill(x + (c - 3) * p, y + (r - 3) * p, x + (c - 2) * p, y + (r - 2) * p, color);
            }
        }
        g.fill(x - 2 * p, y - 2 * p, x - p, y - p, (color & 0xFF000000) | 0xFFC8C8);
    }

    // a pigbat: a piglin-pink bat with big ears and brown wings (p: its pixel size; up: wings up)
    private static void bat(GuiGraphicsExtractor g, int x, int y, int p, boolean up, boolean faceLeft, int a) {
        int body = (a << 24) | 0xE8A890, wing = (a << 24) | 0x4A2E22, ear = (a << 24) | 0xF0C0A8, eye = (a << 24) | 0x201010;
        g.fill(x - p, y - p, x + p, y + p, body);
        g.fill(x - p, y - 2 * p, x - p / 2, y - p, ear);
        g.fill(x + p / 2, y - 2 * p, x + p, y - p, ear);
        g.fill(faceLeft ? x - p : x + p / 2, y - p / 2, faceLeft ? x - p / 2 : x + p, y, eye);
        // wings: a staircase each side
        for (int k = 1; k <= 3; k++) {
            int dy = up ? -k * p / 2 : k * p / 3;
            g.fill(x - p - k * p, y - p / 2 + dy, x - p - (k - 1) * p, y + p / 2 + dy, wing);
            g.fill(x + p + (k - 1) * p, y - p / 2 + dy, x + p + k * p, y + p / 2 + dy, wing);
        }
    }

    private static void bee(GuiGraphicsExtractor g, float cx, float cy, long now, boolean faceLeft, int p) {
        int x = (int) cx, y = (int) cy;
        g.fill(x - 2 * p, y - p, x + 3 * p, y + 2 * p, 0xFFFFC020);
        g.fill(x, y - p, x + p, y + 2 * p, 0xFF2A2A2A);
        g.fill(faceLeft ? x - 2 * p : x + 2 * p, y - p, faceLeft ? x - p : x + 3 * p, y + 2 * p, 0xFF2A2A2A);
        if ((now / 40) % 2 == 0) g.fill(x - p, y - 3 * p, x + 2 * p, y - p, 0xC0FFFFFF);
        else g.fill(x - p, y - 2 * p, x + 2 * p, y - p, 0x90FFFFFF);
    }

    // a block, s pixels: top colour over side colour, a few specks; cracking as `crack` goes 0..1
    private static void block(GuiGraphicsExtractor g, float cx, float cy, float s, int top, int side, int speck, float crack) {
        int x0 = (int) (cx - s / 2), y0 = (int) (cy - s / 2), x1 = (int) (cx + s / 2), y1 = (int) (cy + s / 2);
        g.fill(x0, y0, x1, y1, side);
        g.fill(x0, y0, x1, y0 + (int) (s * 0.28F), top);
        Random r = new Random(5);
        for (int k = 0; k < 10; k++) {
            int px = x0 + r.nextInt(Math.max(1, x1 - x0 - 2)), py = y0 + (int) (s * 0.3F) + r.nextInt(Math.max(1, (int) (s * 0.65F)));
            g.fill(px, py, px + 2, py + 2, speck);
        }
        for (int k = 0; k < 5; k++) {
            int px = x0 + r.nextInt(Math.max(1, x1 - x0 - 2));
            g.fill(px, y0 + (int) (s * 0.28F), px + 2, y0 + (int) (s * 0.28F) + 2 + r.nextInt(3), top);
        }
        frame(g, cx, cy, s, s, 1, 0x60000000);
        if (crack > 0) {
            Random c = new Random(11);
            int n = (int) (crack * 7);
            for (int k = 0; k < n; k++) {
                float ax = x0 + c.nextFloat() * s, ay = y0 + c.nextFloat() * s;
                line(g, ax, ay, ax + (c.nextFloat() - 0.5F) * s * 0.6F, ay + (c.nextFloat() - 0.5F) * s * 0.6F, 1, 0xD0181008);
            }
        }
    }

    // a diamond pickaxe, its handle's end at (cx, cy), turned `angle`, `size` long
    private static void pickaxe(GuiGraphicsExtractor g, float cx, float cy, float size, float angle) {
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().rotate(angle);
        int u = Math.max(1, (int) (size / 14));
        g.fill(-u, (int) -size, u, 0, 0xFF6A4424);
        g.fill(-u, (int) -size, 0, 0, 0xFF8A5C34);
        int hw = (int) (size * 0.48F);
        int hy = (int) -size;
        g.fill(-hw + u * 2, hy - u, hw - u * 2, hy + u, 0xFF3ED8D0);
        g.fill(-hw + u * 2, hy - u, hw - u * 2, hy, 0xFFA8FFF4);
        g.fill(-hw, hy, -hw + u * 2, hy + u * 3, 0xFF2AB0A8);
        g.fill(hw - u * 2, hy, hw, hy + u * 3, 0xFF2AB0A8);
        g.pose().popMatrix();
    }

    // a big pixel sword pointing down, its tip at (tx, ty)
    private static void bigSword(GuiGraphicsExtractor g, float tx, float ty, float u, int alphaMul) {
        int a = alphaMul << 24;
        int x = (int) tx;
        int blade = (int) (u * 22), bw = Math.max(2, (int) (u * 3));
        int top = (int) ty - blade;
        g.fill(x - bw / 2, top, x + bw - bw / 2, (int) ty - (int) (u * 2), a | 0x9EE8E0);
        g.fill(x, top, x + Math.max(1, bw / 3), (int) ty - (int) (u * 2), a | 0xFFFFFF);
        g.fill(x - bw / 4, (int) ty - (int) (u * 2), x + bw - bw / 2 - bw / 4, (int) ty, a | 0x9EE8E0);
        int gw = (int) (u * 11), gh = Math.max(2, (int) (u * 2));
        g.fill(x - gw / 2, top - gh, x + gw / 2, top, a | 0xE3B44C);
        g.fill(x - gw / 2, top - gh, x + gw / 2, top - gh + 1, a | 0xFFE89A);
        int grip = (int) (u * 6);
        g.fill(x - bw / 2, top - gh - grip, x + bw - bw / 2, top - gh, a | 0x6A3C1C);
        int pw = Math.max(3, (int) (u * 4));
        g.fill(x - pw / 2, top - gh - grip - pw, x + pw - pw / 2, top - gh - grip, a | 0x7AE8E0);
    }

    // a wither skull (blue: a charged one), s pixels
    private static void skull(GuiGraphicsExtractor g, float cx, float cy, int s, boolean blue, int a) {
        int x = (int) cx - s / 2, y = (int) cy - s / 2;
        int face = (a << 24) | (blue ? 0x5A7AC8 : 0x2A2A30), lite = (a << 24) | (blue ? 0x9AB8FF : 0x4A4A54);
        g.fill(x, y, x + s, y + s, face);
        g.fill(x, y, x + s, y + Math.max(1, s / 6), lite);
        int e = Math.max(1, s / 4);
        g.fill(x + s / 6, y + s / 3, x + s / 6 + e, y + s / 3 + e, (a << 24));
        g.fill(x + s - s / 6 - e, y + s / 3, x + s - s / 6, y + s / 3 + e, (a << 24));
        g.fill(x + s / 4, y + s - e - 1, x + s - s / 4, y + s - 1, (a << 24));
        for (int t = x + s / 4 + 1; t < x + s - s / 4; t += 2) g.fill(t, y + s - e - 1, t + 1, y + s - 1, face);
    }

    // the Creeper's face, 8 x 8 cells of `p` pixels, its middle at (cx, cy)
    private static final String[] CREEPER = {"........", ".XX..XX.", ".XX..XX.", "...XX...", "..XXXX..", "..XXXX..", "..X..X..", "........"};

    private static void creeperFace(GuiGraphicsExtractor g, float cx, float cy, float p, int green, int dark) {
        int x0 = (int) (cx - p * 4), y0 = (int) (cy - p * 4);
        g.fill(x0, y0, (int) (x0 + p * 8), (int) (y0 + p * 8), green);
        Random r = new Random(3);
        for (int k = 0; k < 14; k++) {
            int c = r.nextInt(8), rr = r.nextInt(8);
            g.fill((int) (x0 + c * p), (int) (y0 + rr * p), (int) (x0 + (c + 1) * p), (int) (y0 + (rr + 1) * p), (green & 0xFF000000) | (r.nextBoolean() ? 0x4ABE4A : 0x7AE87A));
        }
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                if (CREEPER[row].charAt(col) == 'X') g.fill((int) (x0 + col * p), (int) (y0 + row * p), (int) (x0 + (col + 1) * p), (int) (y0 + (row + 1) * p), dark);
            }
        }
    }

    // the Totem of Undying, about 10 x 12 pixels of `p` (widthMul: turning, -1..1)
    private static void totem(GuiGraphicsExtractor g, float cx, float cy, float p, float widthMul, int a) {
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(Math.max(0.08F, Math.abs(widthMul)), 1);
        int gold = (a << 24) | 0xE8C860, dark = (a << 24) | 0xB08A30, green = (a << 24) | 0x3AAA5A, lite = (a << 24) | 0xFFF0A0;
        int P = Math.max(1, (int) p);
        g.fill(-2 * P, -6 * P, 2 * P, -2 * P, gold);
        g.fill(-2 * P, -6 * P, 2 * P, -5 * P, lite);
        g.fill(-P - P / 2, -4 * P, -P / 2, -3 * P, green);
        g.fill(P / 2, -4 * P, P + P / 2, -3 * P, green);
        g.fill(-3 * P, -2 * P, 3 * P, 3 * P, gold);
        g.fill(-P, -P, P, 2 * P, green);
        g.fill(-5 * P, -2 * P, -3 * P, P, dark);
        g.fill(3 * P, -2 * P, 5 * P, P, dark);
        g.fill(-2 * P, 3 * P, 2 * P, 6 * P, dark);
        g.pose().popMatrix();
    }

    // a llama with its red carpet, walking (step: its stride), `p` pixel size, its feet at (x, feet)
    private static void llama(GuiGraphicsExtractor g, float x, float feet, int p, float step, boolean small) {
        int cream = 0xFFE8DCC0, shade = 0xFFC8B898, carpet = 0xFFC03A2A, trim = 0xFFF0C040;
        if (small) p = Math.max(1, p * 2 / 3);
        int fx = (int) x, fy = (int) feet;
        int leg = 3 * p, bob = (int) (Math.abs(Math.sin(step)) * p);
        int bodyY = fy - leg - 4 * p - bob;
        g.fill(fx - 5 * p, bodyY, fx + 3 * p, bodyY + 4 * p, cream);
        g.fill(fx - 4 * p, bodyY - p, fx + 2 * p, bodyY + 2 * p, carpet);
        g.fill(fx - 4 * p, bodyY + 2 * p, fx + 2 * p, bodyY + 2 * p + Math.max(1, p / 2), trim);
        g.fill(fx + 2 * p, bodyY - 5 * p, fx + 4 * p, bodyY + p, cream);
        g.fill(fx + 2 * p, bodyY - 6 * p, fx + 6 * p, bodyY - 4 * p, cream);
        g.fill(fx + 5 * p, bodyY - 5 * p, fx + 6 * p, bodyY - 4 * p, shade);
        g.fill(fx + 2 * p, bodyY - 7 * p, fx + 3 * p, bodyY - 6 * p, cream);
        g.fill(fx + 3 * p + p / 2, bodyY - 6 * p + p / 2, fx + 4 * p, bodyY - 5 * p, 0xFF201810);
        float s = (float) Math.sin(step);
        int[] lx = {fx - 4 * p, fx - 2 * p, fx, fx + 2 * p};
        for (int k = 0; k < 4; k++) {
            int off = (int) ((k % 2 == 0 ? s : -s) * p);
            g.fill(lx[k] + off, bodyY + 4 * p, lx[k] + off + p, fy, shade);
        }
    }

    // a small flower, its stem's foot at (x, foot), grown 0..1
    private static void flower(GuiGraphicsExtractor g, float x, float foot, int p, int color, float grow) {
        if (grow <= 0) return;
        int fx = (int) x, fy = (int) foot, stem = (int) (4 * p * Math.min(1, grow * 1.5F));
        g.fill(fx, fy - stem, fx + Math.max(1, p / 2 + 1), fy, 0xFF3A8A2A);
        g.fill(fx + 1, fy - stem / 2, fx + 1 + p, fy - stem / 2 + Math.max(1, p / 2), 0xFF4AAA3A);
        if (grow > 0.6F) {
            int r = Math.max(1, (int) (p * Math.min(1, (grow - 0.6F) / 0.4F)));
            g.fill(fx - r, fy - stem - r, fx + r + 1, fy - stem + r, color);
            g.fill(fx, fy - stem - 1, fx + 1, fy - stem, 0xFFFFF060);
        }
    }

    // a wavy tendril from a to b (phase: its wriggle), getting thinner
    private static void tendril(GuiGraphicsExtractor g, float ax, float ay, float bx, float by, float thick, float phase, int color) {
        float len = (float) Math.hypot(bx - ax, by - ay);
        float nx = -(by - ay) / Math.max(1, len), ny = (bx - ax) / Math.max(1, len);
        int n = Math.max(6, (int) (len / 6));
        float px = ax, py = ay;
        for (int i = 1; i <= n; i++) {
            float t = i / (float) n;
            float off = (float) Math.sin(t * 9 + phase) * len * 0.05F * (float) Math.sin(t * Math.PI);
            float qx = ax + (bx - ax) * t + nx * off, qy = ay + (by - ay) * t + ny * off;
            line(g, px, py, qx, qy, Math.max(1, (int) (thick * (1 - t * 0.7F))), color);
            px = qx;
            py = qy;
        }
    }

    // an almond eye (open: 0 shut .. 1 open), its iris glowing
    private static void eye(GuiGraphicsExtractor g, float cx, float cy, float r, float open, int iris) {
        if (open <= 0.02F) {
            g.fill((int) (cx - r), (int) cy, (int) (cx + r), (int) cy + 1, 0xFF000000);
            return;
        }
        float hh = r * 0.55F * open;
        for (int dx = (int) -r; dx <= (int) r; dx++) {
            float t = dx / r;
            int h = (int) (hh * (1 - t * t));
            g.fill((int) cx + dx, (int) (cy - h) - 1, (int) cx + dx + 1, (int) (cy + h) + 1, 0xFF100810);
            if (h > 0) g.fill((int) cx + dx, (int) (cy - h), (int) cx + dx + 1, (int) (cy + h), 0xFFE8E0C8);
        }
        float ir = Math.min(hh, r * 0.42F);
        disk(g, cx, cy, ir, ir, iris);
        disk(g, cx, cy, ir * 0.45F, ir * 0.9F, 0xFF000000);
        g.fill((int) (cx - ir * 0.4F), (int) (cy - ir * 0.6F), (int) (cx - ir * 0.4F) + 2, (int) (cy - ir * 0.6F) + 2, 0xFFFFFFFF);
    }

    // a cottage: stone walls, a red roof, a chimney, warm windows (built 0..1, from the ground up), its door's foot at (cx, foot)
    private static void cottage(GuiGraphicsExtractor g, float cx, float foot, float p, float built, boolean lit) {
        int x = (int) cx, f = (int) foot;
        int P = Math.max(1, (int) p);
        int rows = 18, show = (int) (rows * built);
        for (int r = 0; r < show; r++) {
            int y0 = f - (r + 1) * P, y1 = f - r * P;
            if (r < 9) {
                g.fill(x - 8 * P, y0, x + 8 * P, y1, (r % 2 == 0) ? 0xFFB8A888 : 0xFFA89878);
                if (r < 5) g.fill(x - P, y0, x + P + 1, y1, 0xFF6A3C1C);
                if (r >= 3 && r < 7) {
                    int win = lit ? 0xFFFFD070 : 0xFF3A3A48;
                    g.fill(x - 6 * P, y0, x - 3 * P, y1, win);
                    g.fill(x + 3 * P, y0, x + 6 * P, y1, win);
                }
            } else {
                int k = r - 9, hw = 10 - k;
                if (hw > 0) {
                    g.fill(x - hw * P, y0, x + hw * P, y1, (k % 2 == 0) ? 0xFF8A3A2A : 0xFF7A2E22);
                    g.fill(x - hw * P, y0, x - hw * P + P, y1, 0xFF5A2018);
                }
                if (k >= 1 && k <= 7) g.fill(x + 4 * P, y0 - 2 * P, x + 6 * P, y1, 0xFF7A6A5A);
            }
        }
        if (lit && built >= 1) {
            PackScreen.glow(g, x - 4.5F * P, f - 5 * P, 8 * P, 6 * P, 0x50FFC060);
            PackScreen.glow(g, x + 4.5F * P, f - 5 * P, 8 * P, 6 * P, 0x50FFC060);
        }
    }

    // a tall black Enderman, its feet at (cx, feet), eyes glowing purple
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
        int ey = headTop + head / 2;
        PackScreen.glow(g, x, ey, head * 1.6F, head * 0.8F, ((int) (0x70 * Math.min(1, show)) << 24) | 0xE070FF);
        g.fill(x - head / 2 + (int) u, ey, x - (int) u, ey + Math.max(1, (int) u), a | 0xF0A0FF);
        g.fill(x + (int) u, ey, x + head / 2 - (int) u, ey + Math.max(1, (int) u), a | 0xF0A0FF);
        g.fill(x - head / 2 + (int) u, ey, x - (int) (u * 2), ey + Math.max(1, (int) u), a | 0xCC33FF);
        g.fill(x + (int) (u * 2), ey, x + head / 2 - (int) u, ey + Math.max(1, (int) u), a | 0xCC33FF);
    }

    // the Ender Dragon flying, wings beating (beat: its flap, radians), its middle at (cx, cy), `s` its wingspan
    private static void dragon(GuiGraphicsExtractor g, float cx, float cy, float s, float beat, int a) {
        int body = (a << 24) | 0x140A1C, wing = (a << 24) | 0x1E0E2A, eye = (a << 24) | 0xE070FF;
        float wy = (float) Math.sin(beat) * s * 0.18F;
        for (int k = 0; k < 10; k++) {
            float t = k / 10F;
            int wx0 = (int) (cx - s * 0.06F - t * s * 0.44F), wx1 = (int) (cx - s * 0.06F - (t + 0.1F) * s * 0.44F);
            int y = (int) (cy - wy * t * 1.4F + t * s * 0.02F);
            int h = (int) (s * 0.09F * (1 - t * 0.75F));
            g.fill(wx1, y - h / 3, wx0, y + h, wing);
            int mx0 = (int) (cx + s * 0.06F + t * s * 0.44F), mx1 = (int) (cx + s * 0.06F + (t + 0.1F) * s * 0.44F);
            g.fill(mx0, y - h / 3, mx1, y + h, wing);
        }
        g.fill((int) (cx - s * 0.12F), (int) (cy - s * 0.03F), (int) (cx + s * 0.1F), (int) (cy + s * 0.05F), body);
        g.fill((int) (cx + s * 0.1F), (int) (cy - s * 0.02F), (int) (cx + s * 0.24F), (int) (cy + s * 0.02F), body);
        g.fill((int) (cx + s * 0.22F), (int) (cy - s * 0.04F), (int) (cx + s * 0.32F), (int) (cy + s * 0.03F), body);
        g.fill((int) (cx + s * 0.27F), (int) (cy - s * 0.025F), (int) (cx + s * 0.3F), (int) (cy - s * 0.01F), eye);
        g.fill((int) (cx - s * 0.34F), (int) (cy - s * 0.005F), (int) (cx - s * 0.12F), (int) (cy + s * 0.02F), body);
        PackScreen.glow(g, cx + s * 0.285F, cy - s * 0.018F, s * 0.08F, s * 0.04F, ((a / 3) << 24) | 0xE070FF);
    }

    // a book (open 0: shut .. 1: wide open), its middle at (cx, cy)
    private static void book(GuiGraphicsExtractor g, float cx, float cy, float p, float open) {
        int P = Math.max(1, (int) p);
        int x = (int) cx, y = (int) cy;
        int pageW = 7 * P, pageH = 9 * P;
        int cover = 0xFF5A4A3A, lines = 0xFF8A7A6A;
        if (open <= 0.05F) {
            g.fill(x - pageW / 2, y - pageH / 2, x + pageW / 2, y + pageH / 2, cover);
            g.fill(x - pageW / 2 + P, y - pageH / 2 + P, x + pageW / 2 - P, y + pageH / 2 - P, 0xFF6A5A48);
            g.fill(x - P / 2, y - P, x + P / 2 + 1, y + P, 0xFF60FFB0);
            return;
        }
        int lw = (int) (pageW * open);
        g.fill(x - lw - P, y - pageH / 2 - P, x + lw + P, y + pageH / 2 + P, cover);
        g.fill(x - lw, y - pageH / 2, x, y + pageH / 2, 0xFFE8DCC0);
        g.fill(x, y - pageH / 2, x + lw, y + pageH / 2, 0xFFDCD0B0);
        for (int r = 1; r < 8; r++) {
            g.fill(x - lw + P, y - pageH / 2 + r * P, x - P, y - pageH / 2 + r * P + 1, lines);
            g.fill(x + P, y - pageH / 2 + r * P, x + lw - P, y - pageH / 2 + r * P + 1, lines);
        }
        g.fill(x, y - pageH / 2, x + 1, y + pageH / 2, 0xFF3A2A1A);
    }

    // a card's art, w x h, its middle at (cx, cy)
    private static void art(GuiGraphicsExtractor g, TradingCard c, float cx, float cy, float w, float h, int color) {
        g.pose().pushMatrix();
        g.pose().translate(cx - w / 2, cy - h / 2);
        g.pose().scale(w / 110F, h / 75F);
        g.blit(RenderPipelines.GUI_TEXTURED, CardArt.face(c), 0, 0, 9, 24, 110, 75, 110, 75, 128, 176, color);
        g.pose().popMatrix();
    }

    // a lens-flare streak, for glowing eyes
    private static void flare(GuiGraphicsExtractor g, float x, float y, float len, float a, int color) {
        if (a <= 0) return;
        g.fill((int) (x - len), (int) y, (int) (x + len), (int) y + 1, alpha(color, a * 0.8F));
        g.fill((int) x, (int) (y - len * 0.35F), (int) x + 1, (int) (y + len * 0.35F), alpha(color, a * 0.6F));
        g.fill((int) x - 1, (int) y - 1, (int) x + 2, (int) y + 2, alpha(0xFFFFFF, a));
        PackScreen.glow(g, x, y, len * 0.9F, len * 0.5F, alpha(color, a * 0.35F));
    }

    // ── on the table ──

    // An Epic on the table (a unit, or a block in an item spot): its aura, over it (w x h, its middle at x, y)
    void aura(GuiGraphicsExtractor g, TradingCard c, float x, float y, float w, float h, long now, float dt) {
        float x0 = x - w / 2, y0 = y - h / 2, x1 = x + w / 2, y1 = y + h / 2;
        int p = Math.max(1, (int) (w / 30));
        switch (c) {
            case CHARGED_CREEPER -> {
                // the charged swirl sliding over it, a ring of crackling electricity, arcs jumping off
                int period = Math.max(8, (int) (w / 5)), band = Math.max(2, period / 3);
                int off = (int) ((now / 35) % period);
                for (int yy = (int) y0; yy < (int) y1; yy += 2) {
                    for (int s0 = (int) x0 - period * 2 + ((yy + off) % period); s0 < x1; s0 += period) {
                        int a = Math.max((int) x0, s0), b = Math.min((int) x1, s0 + band);
                        if (b > a) g.fill(a, yy, b, yy + 2, 0x2E70C8FF);
                    }
                }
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
                for (int k = 0; k < 2; k++) {
                    if (r.nextFloat() < 0.55F) {
                        double a = r.nextFloat() * Math.PI * 2;
                        float sx = x + (float) Math.cos(a) * rx, sy = y + (float) Math.sin(a) * ry;
                        float ex = x + (float) Math.cos(a) * (rx + 8 + r.nextFloat() * 10), ey = y + (float) Math.sin(a) * (ry + 8 + r.nextFloat() * 10);
                        bolt(g, sx, sy, ex, ey, tick * 13 + k, 0x9060B0FF, 0xFFE8F8FF, 1);
                    }
                }
            }
            case PIGBAT -> {
                // a lava glow from below (its card's lavafall), two pigbats looping round it, a nugget dropped now and then
                float lava = 0.5F + 0.5F * (float) Math.sin(now / 300.0);
                g.fillGradient((int) x0, (int) (y1 - h * 0.35F), (int) x1, (int) y1, 0x00FF6A10, alpha(0xFF6A10, 0.25F + 0.15F * lava));
                for (int k = 0; k < 2; k++) {
                    double t = now / 650.0 + k * Math.PI;
                    float bx = x + (float) Math.sin(t) * w * 0.7F, by = y - h * 0.25F + (float) Math.sin(t * 2) * h * 0.22F;
                    bat(g, (int) bx, (int) by, Math.max(1, p), (now / 90 + k) % 2 == 0, Math.cos(t) < 0, 255);
                    if (chance(0.8F, dt)) this.add(Kind.NUGGET, bx, by + 3, 0, 10, 1.0F, Math.max(1, p), 0xFFFFD84A, 120, false);
                }
                if (chance(4, dt)) this.add(Kind.STAR, x0 + rnd() * w, y0 + rnd() * h, 0, 0, 0.35F, 2, 0xFFFFF0A0, 0, false);
            }
            case STEVE -> {
                // experience orbs bobbing round him, a diamond glint now and then
                for (int k = 0; k < 5; k++) {
                    double t = now / 900.0 + k * 1.26;
                    float ox = x + (float) Math.cos(t) * w * 0.6F, oy = y + (float) Math.sin(t * 1.3) * h * 0.45F;
                    float pulse = 0.6F + 0.4F * (float) Math.sin(now / 150.0 + k);
                    int s = Math.max(2, (int) (2 + pulse * 1.5F));
                    g.fill((int) ox - s / 2, (int) oy - s / 2, (int) ox + s / 2 + 1, (int) oy + s / 2 + 1, alpha(k % 2 == 0 ? 0xB8FF40 : 0xFFFF60, 0.85F));
                    g.fill((int) ox, (int) oy - s / 2, (int) ox + 1, (int) oy - s / 2 + 1, 0xFFFFFFFF);
                }
                if (chance(1.2F, dt)) this.add(Kind.STAR, x0 + rnd() * w, y0 + rnd() * h * 0.6F, 0, 0, 0.4F, 3, 0xFF5FD8FF, 0, false);
            }
            case BRAWLER -> {
                // his glowing white eyes flare now and then; a red beat of rage round him
                float beat = (float) Math.pow(Math.max(0, Math.sin(now / 160.0)), 6);
                frame(g, x, y, w + 4 + beat * 3, h + 4 + beat * 3, 1, alpha(0xFF4030, 0.25F + 0.5F * beat));
                long ph = now % 2600;
                float fl = ph < 500 ? (float) Math.sin(ph / 500.0 * Math.PI) : 0.25F;
                float[] e1 = onArt(x, y, w, h, 0.43F, 0.07F), e2 = onArt(x, y, w, h, 0.56F, 0.07F);
                flare(g, e1[0], e1[1], w * 0.25F * fl + 2, fl, 0xFFFFFF);
                flare(g, e2[0], e2[1], w * 0.25F * fl + 2, fl, 0xFFFFFF);
            }
            case WEEPING_SHRINE -> {
                // tears running down from its stone eyes, dripping into a pool that ripples
                float bottom = artBottom(y, w, h);
                for (int k = 0; k < 2; k++) {
                    float[] e = onArt(x, y, w, h, k == 0 ? 0.24F : 0.56F, 0.3F);
                    for (float yy = e[1]; yy < bottom; yy += 1) {
                        float wob = (float) Math.sin(yy * 0.4F + k) * 0.6F;
                        g.fill((int) (e[0] + wob), (int) yy, (int) (e[0] + wob) + 1, (int) yy + 1, 0xB070C8FF);
                    }
                    float run = ((now / 600F + k * 0.5F) % 1);
                    float ry = e[1] + (bottom - e[1]) * run;
                    g.fill((int) e[0] - 1, (int) ry, (int) e[0] + 2, (int) ry + 2, 0xF0D8F4FF);
                    PackScreen.glow(g, e[0], e[1], 6, 4, 0x6080D0FF);
                    if (chance(2.5F, dt)) this.add(Kind.DROP, e[0], bottom, 0, 20, 0.5F, 2, 0xFF80C8FF, 120, false);
                }
                float rf = (now % 1400) / 1400F;
                floorRing(g, x, y1 + 2, 3 + rf * w * 0.6F, alpha(0x80C8FF, 0.7F * (1 - rf)), 26, 1);
            }
            case ENDER_DRAGON -> {
                // its eyes burn purple; dragon's breath drifting off it; End particles
                float pulse = 0.5F + 0.5F * (float) Math.sin(now / 260.0);
                float[] e1 = onArt(x, y, w, h, 0.46F, 0.12F), e2 = onArt(x, y, w, h, 0.56F, 0.12F);
                flare(g, e1[0], e1[1], 4 + 3 * pulse, 0.6F + 0.4F * pulse, 0xE070FF);
                flare(g, e2[0], e2[1], 4 + 3 * pulse, 0.6F + 0.4F * pulse, 0xE070FF);
                if (chance(7, dt)) this.add(Kind.SMOKE, x0 + rnd() * w, y0 + h * 0.2F + rnd() * h * 0.3F, -8 - rnd() * 8, -6, 1.6F, 2 + rnd() * 2, rnd() < 0.5F ? 0x70B040FF : 0x60701AA0, -2, false);
                if (chance(10, dt)) this.add(Kind.DOT, x0 + rnd() * w, y1 - rnd() * h * 0.3F, (rnd() - 0.5F) * 8, -16 - rnd() * 16, 1.4F, 1 + rnd(), rnd() < 0.5F ? 0xFFE040FF : 0xFF8A3AD0, -3, false);
            }
            case SCULK_HORROR -> {
                // sculk veins out over the table round it, soul lights running along them; souls rising
                this.veins(g, x, y1 - 2, w * 1.25F, 1, now, (long) (x * 7));
                if (chance(6, dt)) this.add(Kind.SOUL, x0 + rnd() * w, y1 - rnd() * h * 0.4F, (rnd() - 0.5F) * 5, -14 - rnd() * 8, 1.4F, 1, 0xFF29DFEB, 0, false);
                float f = (now % 2200) / 2200F;
                if (f < 0.5F) ring(g, x, y, w * 0.4F + f * 2 * w * 0.5F, alpha(0x29DFEB, 0.6F * (1 - f * 2)), 34, 2);
            }
            case THE_WITHER -> {
                // three wither skulls circling over it, trailing black smoke
                for (int k = 0; k < 3; k++) {
                    double t = now / 700.0 + k * Math.PI * 2 / 3;
                    float sx = x + (float) Math.cos(t) * w * 0.62F, sy = y0 + h * 0.08F + (float) Math.sin(t) * h * 0.14F;
                    skull(g, sx, sy, Math.max(5, (int) (w * 0.14F)), false, 230);
                    if (chance(4, dt)) this.add(Kind.SMOKE, sx, sy, 0, -4, 0.8F, 1.5F, 0x80141418, -2, false);
                }
                frame(g, x, y, w + 4, h + 4, 1, alpha(0x000000, 0.5F));
            }
            case OLD_CREEPER -> {
                // green ooze dripping off its bottom; a poison haze; now and then it hisses (a green ripple)
                if (chance(3, dt)) this.add(Kind.DROP, x0 + 3 + rnd() * (w - 6), y1, 0, 10, 0.6F, 2, 0xFF60E060, 90, false);
                if (chance(4, dt)) this.add(Kind.SMOKE, rnd() < 0.5F ? x0 : x1, y0 + rnd() * h, (rnd() - 0.5F) * 8, -6, 1.3F, 2, 0x4060E060, -2, false);
                float f = (now % 3200) / 3200F;
                if (f < 0.3F) ring(g, x, y, w * 0.5F + f / 0.3F * w * 0.4F, alpha(0x60E060, 0.6F * (1 - f / 0.3F)), 34, 2);
            }
            case MOUNTAIN_GOAT -> {
                // snow falling on it; its frosty breath puffing out
                if (chance(9, dt)) {
                    P q = this.add(Kind.FLAKE, x0 - 6 + rnd() * (w + 12), y0 - 8, (rnd() - 0.5F) * 8, 14 + rnd() * 10, 2.2F, 1, rnd() < 0.7F ? 0xFFFFFFFF : 0xFFD8F0FF, 0, false);
                    if (q != null) q.drag = 0;
                }
                if (chance(0.7F, dt)) {
                    float[] n = onArt(x, y, w, h, 0.1F, 0.72F);
                    for (int k = 0; k < 5; k++) this.add(Kind.SMOKE, n[0], n[1], -14 - rnd() * 10, -2 - rnd() * 4, 1.1F, 1.5F + rnd(), 0x90FFFFFF, 0, false);
                }
            }
            case GENTLE_ENDERMAN -> {
                // its eyes glow; poppy petals drifting down; End particles drawn in
                float pulse = 0.5F + 0.5F * (float) Math.sin(now / 300.0);
                float[] e1 = onArt(x, y, w, h, 0.66F, 0.15F), e2 = onArt(x, y, w, h, 0.8F, 0.15F);
                flare(g, e1[0], e1[1], 3 + 2 * pulse, 0.5F + 0.4F * pulse, 0xE070FF);
                flare(g, e2[0], e2[1], 3 + 2 * pulse, 0.5F + 0.4F * pulse, 0xE070FF);
                if (chance(2.5F, dt)) {
                    P q = this.add(Kind.PETAL, x0 + rnd() * w, y0 - 4, 0, 12 + rnd() * 6, 2.4F, 1, rnd() < 0.7F ? 0xFFE83A2A : 0xFFFF7050, 0, false);
                    if (q != null) q.drag = 0;
                }
                if (chance(10, dt)) {
                    double a = rnd() * Math.PI * 2;
                    float r = Math.max(w, h) * 0.75F;
                    float sx = x + (float) Math.cos(a) * r, sy = y + (float) Math.sin(a) * r;
                    P q = this.add(Kind.DOT, sx, sy, (x - sx) / 0.9F, (y - sy) / 0.9F, 0.9F, 1 + rnd(), rnd() < 0.5F ? 0xFFCC66FF : 0xFF7A2AA8, 0, false);
                    if (q != null) q.drag = 0;
                }
            }
            case SWORD_IN_THE_STONE -> {
                // a beam of light down onto it; a shine running down the sword now and then
                float pulse = 0.6F + 0.4F * (float) Math.sin(now / 350.0);
                int bw = (int) (w * 0.42F);
                g.fillGradient((int) x - bw / 2, 0, (int) x + bw / 2, (int) y0, 0x00FFF0A0, alpha(0xFFF0A0, 0.18F * pulse));
                g.fillGradient((int) x - bw / 6, 0, (int) x + bw / 6, (int) y0, 0x00FFFFFF, alpha(0xFFFFFF, 0.22F * pulse));
                long ph = now % 3000;
                if (ph < 450) {
                    float t = ph / 450F;
                    float[] a = onArt(x, y, w, h, 0.5F, 0.05F + t * 0.8F);
                    flare(g, a[0], a[1], w * 0.22F, (float) Math.sin(t * Math.PI), 0xC8FFF8);
                }
                if (chance(5, dt)) this.add(Kind.DOT, x - bw / 2F + rnd() * bw, y0 + rnd() * h * 0.2F, 0, -16 - rnd() * 10, 1.4F, 1.5F, rnd() < 0.5F ? 0xFFFFE070 : 0xFFFFFFFF, 0, false);
            }
            case HOME_SWEET_HOME -> {
                // smoke from its chimney, autumn leaves drifting past, a warm glow
                PackScreen.glow(g, x, y, w * 1.1F, h * 1.1F, alpha(0xFFA040, 0.12F + 0.05F * (float) Math.sin(now / 180.0)));
                float[] ch = onArt(x, y, w, h, 0.66F, 0.08F);
                if (chance(5, dt)) this.add(Kind.SMOKE, ch[0], ch[1], 3 + rnd() * 4, -10 - rnd() * 6, 1.8F, 1.5F + rnd(), 0x70C8C8C8, -2, false);
                if (chance(2, dt)) {
                    int[] leaves = {0xFFE07A20, 0xFFC84A1A, 0xFFE8B030, 0xFFA83A1A};
                    P q = this.add(Kind.LEAF, x0 - 10 + rnd() * (w + 20), y0 - 6, 0, 10 + rnd() * 8, 2.6F, 1, leaves[(int) (rnd() * 4)], 0, false);
                    if (q != null) q.drag = 0;
                }
            }
            case UNDYING_CAPTAIN -> {
                // a little Totem floating by him, turning; green-gold sparkles; his eyes glowing amber
                float bob = (float) Math.sin(now / 400.0) * 2;
                totem(g, x1 + 2, y0 + h * 0.15F + bob, Math.max(1, p * 0.8F), (float) Math.cos(now / 500.0), 255);
                if (chance(5, dt)) this.add(Kind.STAR, x1 + 2 + (rnd() - 0.5F) * 10, y0 + h * 0.15F + (rnd() - 0.5F) * 12, 0, -6, 0.6F, 2, rnd() < 0.5F ? 0xFF60E060 : 0xFFFFE040, 0, false);
                float[] e1 = onArt(x, y, w, h, 0.37F, 0.52F), e2 = onArt(x, y, w, h, 0.6F, 0.42F);
                float pulse = 0.5F + 0.5F * (float) Math.sin(now / 350.0);
                flare(g, e1[0], e1[1], 3 + 2 * pulse, 0.4F + 0.3F * pulse, 0xFFC860);
                flare(g, e2[0], e2[1], 3 + 2 * pulse, 0.4F + 0.3F * pulse, 0xFFC860);
            }
            case LLAMA_CARAVAN -> {
                // dust kicked up; a tiny llama trotting along under its piece
                if (chance(4, dt)) this.add(Kind.SMOKE, x0 + rnd() * w, y1, (rnd() - 0.5F) * 12, -4, 1.0F, 1.5F + rnd(), 0x60E8D0A0, 0, false);
                float t = (now % 5000) / 5000F;
                llama(g, x0 - 6 + t * (w + 12), y1 + 1, Math.max(1, p / 2 + 1), now / 90F, true);
            }
            case BUSY_BEE -> {
                // bees round it, flowers at its feet swaying, pollen drifting
                for (int k = 0; k < 3; k++) {
                    double t = now / 700.0 + k * 2.1;
                    float bx = x + (float) Math.sin(t) * w * 0.62F, by = y - h * 0.15F + (float) Math.sin(t * 2) * h * 0.25F;
                    bee(g, bx, by, now, Math.cos(t) < 0, 1);
                }
                int[] petals = {0xFFFFE040, 0xFFFF6080, 0xFFFFFFFF, 0xFFB080FF};
                for (int k = 0; k < 4; k++) flower(g, x0 + w * (0.15F + k * 0.23F) + (float) Math.sin(now / 500.0 + k), y1 + 1, Math.max(1, p), petals[k], 1);
                if (chance(4, dt)) this.add(Kind.DOT, x0 + rnd() * w, y0 + rnd() * h, (rnd() - 0.5F) * 6, -4, 1.2F, 1, 0xFFFFF4A0, 0, false);
            }
            case NIGHT_RUNNER -> {
                // night rain slanting over it; speed lines; red eyes now and then
                if (chance(18, dt)) {
                    P q = this.add(Kind.DROP, x0 + rnd() * (w + 10), y0 - 4, -20, 120, 0.5F, 3, 0x7090A8D0, 0, false);
                    if (q != null) q.drag = 0;
                }
                if (chance(10, dt)) {
                    P q = this.add(Kind.STREAK, x1, y0 + rnd() * h, -90 - rnd() * 60, 0, 0.35F, 2 + rnd() * 2, 0x80FFFFFF, 0, false);
                    if (q != null) q.drag = 0;
                }
                if ((now / 2400) % 2 == 0 && (now % 2400) < 600) {
                    float[] e = onArt(x, y, w, h, 0.62F, 0.62F);
                    g.fill((int) e[0] - 4, (int) e[1], (int) e[0] - 1, (int) e[1] + 2, 0xFFFF3030);
                    g.fill((int) e[0] + 1, (int) e[1], (int) e[0] + 4, (int) e[1] + 2, 0xFFFF3030);
                }
            }
            case CURSED_TOME -> {
                // runes circling it; its green eye-gem opening and shutting; dark tendrils at its corners
                var font = Minecraft.getInstance().font;
                float r = Math.max(w, h) * 0.62F;
                for (int k = 0; k < 6; k++) {
                    double a = now / 1300.0 + k * Math.PI * 2 / 6;
                    float px = x + (float) Math.cos(a) * r * 0.9F, py = y + (float) Math.sin(a) * r * 0.8F;
                    float pulse = 0.5F + 0.5F * (float) Math.sin(now / 300.0 + k);
                    g.text(font, RUNES[(k * 7 + (int) (now / 1500)) % RUNES.length], (int) px - 3, (int) py - 4, alpha(k % 2 == 0 ? 0x60FFB0 : 0xB070F0, 0.4F + 0.5F * pulse), false);
                }
                float[] gem = onArt(x, y, w, h, 0.58F, 0.45F);
                long ph = now % 4000;
                float open = ph < 300 ? ph / 300F : ph < 2600 ? 1 : ph < 2900 ? 1 - (ph - 2600) / 300F : 0;
                PackScreen.glow(g, gem[0], gem[1], 14, 10, alpha(0x60FFB0, 0.35F * open + 0.1F));
                eye(g, gem[0], gem[1], Math.max(4, w * 0.12F), open, 0xFF30D080);
                for (int k = 0; k < 4; k++) {
                    float cx = k % 2 == 0 ? x0 : x1, cy = k < 2 ? y0 : y1;
                    tendril(g, cx, cy, cx + (k % 2 == 0 ? -8 : 8), cy + (k < 2 ? -8 : 8), 2, now / 300F + k, 0xC0200830);
                }
            }
            case GUARDIANS_TROVE -> {
                // bubbles rising off it, gold glinting, the Guardian's eye now and then lighting up
                if (chance(5, dt)) this.add(Kind.DOT, x0 + rnd() * w, y1, (rnd() - 0.5F) * 4, -14 - rnd() * 10, 1.6F, 1 + rnd(), 0xC0C8F0FF, 0, false);
                if (chance(3, dt)) this.add(Kind.STAR, x0 + w * (0.55F + rnd() * 0.45F), y0 + h * (0.4F + rnd() * 0.3F), 0, 0, 0.4F, 2, 0xFFFFE070, 0, false);
                long ph = now % 3200;
                float lit = ph < 600 ? (float) Math.sin(ph / 600.0 * Math.PI) : 0.2F;
                float[] ey = onArt(x, y, w, h, 0.40F, 0.39F);
                flare(g, ey[0], ey[1], 3 + w * 0.2F * lit, 0.4F + 0.6F * lit, 0x60FFE0);
                if (ph < 600) line(g, ey[0], ey[1], ey[0] + w * 0.5F, ey[1] + h * 0.15F, 1, alpha(0x80FFF0, 0.7F * lit));
            }
            case TRAPPED_CHEST -> {
                // its green eyes burning, the vortex in its mouth turning, a splinter now and then
                float pulse = 0.5F + 0.5F * (float) Math.sin(now / 300.0);
                float[] e1 = onArt(x, y, w, h, 0.34F, 0.27F), e2 = onArt(x, y, w, h, 0.58F, 0.27F), m = onArt(x, y, w, h, 0.50F, 0.53F);
                flare(g, e1[0], e1[1], 3 + 2 * pulse, 0.5F + 0.4F * pulse, 0x70FF60);
                flare(g, e2[0], e2[1], 3 + 2 * pulse, 0.5F + 0.4F * pulse, 0x70FF60);
                for (int k = 0; k < 3; k++) {
                    double a0 = now / 260.0 + k * Math.PI * 2 / 3;
                    float r = w * 0.12F;
                    line(g, m[0], m[1], m[0] + (float) Math.cos(a0) * r, m[1] + (float) Math.sin(a0) * r, 1, alpha(k == 1 ? 0xFFD860 : 0x70FF60, 0.6F));
                }
                if (chance(1.5F, dt)) this.add(Kind.CHUNK, x0 + rnd() * w, y0 + rnd() * h, (rnd() - 0.5F) * 30, -20 - rnd() * 20, 0.8F, 2, 0xFFB07840, 300, false);
            }
            case GHAST_MOTHER -> {
                // burning tears running from her eyes and dripping off, embers rising, a little ghast drifting round
                float[] e1 = onArt(x, y, w, h, 0.36F, 0.30F), e2 = onArt(x, y, w, h, 0.62F, 0.30F);
                float pulse = 0.5F + 0.5F * (float) Math.sin(now / 350.0);
                flare(g, e1[0], e1[1], 3 + 2 * pulse, 0.6F + 0.4F * pulse, 0xFF8A20);
                flare(g, e2[0], e2[1], 3 + 2 * pulse, 0.6F + 0.4F * pulse, 0xFF8A20);
                if (chance(4, dt)) this.add(Kind.DROP, (rnd() < 0.5F ? e1 : e2)[0], e1[1] + 4, 0, 10, 1.0F, 1.5F, 0xFFFF7A18, 160, false);
                if (chance(3, dt)) this.add(Kind.DOT, x0 + rnd() * w, y1, 0, -20, 1.0F, 1, 0xC0FF8A20, 0, false);
                double a = now / 900.0;
                float gx = x + (float) Math.cos(a) * w * 0.7F, gy = y0 + (float) Math.sin(a) * h * 0.2F;
                g.fill((int) gx - 3, (int) gy - 3, (int) gx + 3, (int) gy + 3, 0xE0F0F0F0);
                g.fill((int) gx - 2, (int) gy - 1, (int) gx - 1, (int) gy, 0xFF404040);
                g.fill((int) gx + 1, (int) gy - 1, (int) gx + 2, (int) gy, 0xFF404040);
                for (int k = -1; k <= 1; k++) g.fill((int) gx + k * 2, (int) gy + 3, (int) gx + k * 2 + 1, (int) gy + 6, 0xC0E0E0E0);
            }
            case RAGING_CHARLES -> {
                // seething: a red heat-shimmer round him, embers, his axe glinting
                float pulse = 0.5F + 0.5F * (float) Math.sin(now / 200.0);
                PackScreen.glow(g, x, y, w * 0.7F, h * 0.55F, alpha(0xFF3020, 0.12F + 0.12F * pulse));
                if (chance(4, dt)) this.add(Kind.DOT, x0 + rnd() * w, y1, (rnd() - 0.5F) * 6, -24, 1.0F, 1, 0xE0FF6020, 0, false);
                if ((now / 1300) % 2 == 0 && now % 1300 < 160) {
                    float[] ax = onArt(x, y, w, h, 0.22F, 0.12F);
                    flare(g, ax[0], ax[1], w * 0.3F, 1 - (now % 1300) / 160F, 0x8AE8FF);
                }
            }
            case LOST_MINER -> {
                // his torchlight flickering, dust trickling down, an ore sparkling now and then
                float fl = 0.7F + 0.3F * (float) Math.sin(now / 90.0) * (float) Math.sin(now / 37.0);
                float[] tc = onArt(x, y, w, h, 0.12F, 0.18F);
                PackScreen.glow(g, tc[0], tc[1], w * 0.35F * fl, w * 0.3F * fl, alpha(0xFFB040, 0.3F * fl));
                if (chance(3, dt)) this.add(Kind.DOT, x0 + rnd() * w, y0, 0, 14, 1.4F, 1, 0xA0B09070, 30, false);
                if (chance(1.5F, dt)) this.add(Kind.STAR, x0 + rnd() * w, y0 + rnd() * h, 0, 0, 0.4F, 2, rnd() < 0.5F ? 0xFF60D8FF : 0xFF40E060, 0, false);
            }
            case VOLCANO -> {
                // smoke rolling up off it, its lava glowing and bubbling, embers spat out
                float pulse = 0.5F + 0.5F * (float) Math.sin(now / 260.0);
                PackScreen.glow(g, x, y0 + h * 0.3F, w * 0.6F, h * 0.4F, alpha(0xFF6010, 0.18F + 0.14F * pulse));
                if (chance(5, dt)) this.add(Kind.SMOKE, x + (rnd() - 0.5F) * w * 0.3F, y0, (rnd() - 0.5F) * 8, -18, 1.6F, 3, 0x90403028, -6, false);
                if (chance(4, dt)) this.add(Kind.DOT, x, y0 + h * 0.2F, (rnd() - 0.5F) * 50, -50 - rnd() * 30, 0.9F, 1.5F, rnd() < 0.5F ? 0xFFFF8A20 : 0xFFFFD040, 160, false);
            }
            case ENDLESS_MINECART -> {
                // sparks off its wheels, round and round it
                double a = now / 260.0;
                float sx = x + (float) Math.cos(a) * w * 0.55F, sy = y + (float) Math.sin(a) * h * 0.45F;
                g.fill((int) sx - 2, (int) sy - 2, (int) sx + 2, (int) sy + 2, 0xFFFFC040);
                if (chance(14, dt)) this.add(Kind.DOT, sx, sy, (rnd() - 0.5F) * 30, -10 - rnd() * 20, 0.4F, 1, rnd() < 0.5F ? 0xFFFFB040 : 0xFFFF6040, 120, false);
            }
            case RAID_CAPTAIN -> {
                // the village burning behind him: a red flicker, embers rising, his banner waving, a bolt now and then
                float fl = 0.6F + 0.4F * (float) Math.sin(now / 110.0) * (float) Math.sin(now / 47.0);
                PackScreen.glow(g, x, y1, w * 0.7F, h * 0.4F, alpha(0xFF5010, 0.16F + 0.12F * fl));
                if (chance(5, dt)) this.add(Kind.DOT, x0 + rnd() * w, y1, (rnd() - 0.5F) * 8, -26, 1.0F, 1, rnd() < 0.5F ? 0xE0FF6020 : 0xE0FFC040, 0, false);
                banner(g, x0 - 2, y1, Math.max(1, w / 60), now / 220F, 230);
                long ph = now % 2600;
                if (ph < 300) arrow(g, x0 - 10 + (w + 20) * ph / 300F, y0 + h * 0.2F, 0.15, 9, 0xFF8A5C34, 0xFFB0B0B8, 0xFFE0E0E0);
            }
            case HAWKEYE_WITHER -> {
                // his violet eye burning, soul fire rising off him, the arrowhead glowing, purple lightning crackling
                float pulse = 0.5F + 0.5F * (float) Math.sin(now / 300.0);
                float[] ey = onArt(x, y, w, h, 0.48F, 0.32F), tip = onArt(x, y, w, h, 0.86F, 0.5F);
                flare(g, ey[0], ey[1], 3 + w * 0.15F * pulse, 0.6F + 0.4F * pulse, 0xC070FF);
                flare(g, tip[0], tip[1], 3 + 3 * pulse, 0.5F + 0.4F * pulse, 0xB050FF);
                if (chance(4, dt)) this.add(Kind.SOUL, x0 + rnd() * w, y1, (rnd() - 0.5F) * 4, -16, 1.4F, 1.2F, 0xE0B050FF, -3, false);
                if ((now / 1700) % 2 == 0 && now % 1700 < 140) bolt(g, ey[0] - w * 0.3F, ey[1] - h * 0.3F, ey[0] + w * 0.3F, ey[1] + h * 0.4F, now / 60, 0x80A040FF, 0xFFF0D8FF, 1);
            }
            case UNBROKEN_OAK -> {
                // leaves drifting down off it, its green eyes glowing, its roots gripping the table
                if (chance(3, dt)) {
                    int[] leaves = {0xFF5DA03A, 0xFF7AC048, 0xFF3E7A28, 0xFFC8B040};
                    P q = this.add(Kind.LEAF, x0 - 8 + rnd() * (w + 16), y0 - 6, 0, 10 + rnd() * 8, 2.6F, 1, leaves[(int) (rnd() * 4)], 0, false);
                    if (q != null) q.drag = 0;
                }
                float pulse = 0.5F + 0.5F * (float) Math.sin(now / 400.0);
                float[] e1 = onArt(x, y, w, h, 0.39F, 0.32F), e2 = onArt(x, y, w, h, 0.48F, 0.31F);
                flare(g, e1[0], e1[1], 3 + 2 * pulse, 0.5F + 0.4F * pulse, 0x40FF60);
                flare(g, e2[0], e2[1], 3 + 2 * pulse, 0.5F + 0.4F * pulse, 0x40FF60);
                Random r = new Random((long) x);
                for (int k = 0; k < 4; k++) {
                    float rx = x0 + w * (0.1F + k * 0.27F), len = h * (0.15F + r.nextFloat() * 0.12F);
                    tendril(g, rx, y1 - 1, rx + (r.nextFloat() - 0.5F) * w * 0.4F, y1 + len * 0.5F, 2, k, 0xE05A3A22);
                }
            }
            default -> {
            }
        }
    }

    // sculk veins spreading from (x, y) over the table (grow 0..1), soul lights running out along them
    private void veins(GuiGraphicsExtractor g, float x, float y, float reach, float grow, long now, long seed) {
        Random r = new Random(seed);
        for (int k = 0; k < 7; k++) {
            double ang = Math.PI * (0.05F + 0.9F * k / 6F) + (r.nextFloat() - 0.5F) * 0.3F;
            float len = reach * (0.5F + r.nextFloat() * 0.5F) * grow;
            float px = x, py = y;
            for (int seg = 0; seg < 5; seg++) {
                ang += (r.nextFloat() - 0.5F) * 0.7F;
                float nx = px + (float) Math.cos(ang) * len / 5, ny = py + (float) Math.sin(ang) * len / 5 * 0.4F;
                line(g, px, py, nx, ny, 2, 0xE0082A30);
                line(g, px, py, nx, ny, 1, 0xC0105A60);
                float run = ((now / 900F + k * 0.37F) % 1) * 5;
                if ((int) run == seg) {
                    float f = run - seg;
                    float lx = px + (nx - px) * f, ly = py + (ny - py) * f;
                    g.fill((int) lx - 1, (int) ly - 1, (int) lx + 2, (int) ly + 2, 0xF029DFEB);
                }
                if (seg == 2 && k % 2 == 0) g.fill((int) nx, (int) ny - 3, (int) nx + 1, (int) ny, 0xD029DFEB);
                px = nx;
                py = ny;
            }
        }
    }

    // ── played: how it comes onto the table ──

    // {dx, dy, scale, shown (0/1)}; e: ms since its entrance started (under 0: not there yet)
    float[] entryPose(TradingCard c, long e, int width, int height) {
        if (e < 0) return new float[]{0, 0, 1, 0};
        long hit = impact(c);
        float t;
        switch (c) {
            case CHARGED_CREEPER -> {
                if (e < hit) return new float[]{0, 0, 1, 0};
                t = Math.min(1, (e - hit) / 200F);
                return new float[]{0, 0, 1.3F - 0.3F * t, 1};
            }
            case PIGBAT, STEVE, GENTLE_ENDERMAN, GUARDIANS_TROVE, UNDYING_CAPTAIN, LLAMA_CARAVAN, BUSY_BEE, HOME_SWEET_HOME, CURSED_TOME, OLD_CREEPER, BRAWLER, HAWKEYE_WITHER -> {
                // hidden until its show brings it in, then a little pop
                if (e < hit) return new float[]{0, 0, 1, 0};
                t = Math.min(1, (e - hit) / 180F);
                boolean flick = c == TradingCard.GENTLE_ENDERMAN && t < 1 && ((e / 40) % 2 == 0);
                return new float[]{flick ? (rnd() - 0.5F) * 8 : 0, 0, 1.25F - 0.25F * t, flick ? 0 : 1};
            }
            case GHAST_MOTHER -> {
                // drifting down from high above, slowly
                t = Math.min(1, e / (float) hit);
                float ease = 1 - (1 - t) * (1 - t);
                return new float[]{(float) Math.sin(e / 300.0) * 6 * (1 - t), -(1 - ease) * height * 0.6F, 1.3F - 0.3F * ease, 1};
            }
            case ENDER_DRAGON -> {
                if (e < hit - 300) return new float[]{0, 0, 1, 0};
                t = Math.min(1, (e - (hit - 300)) / 300F);
                float ease = t * t;
                return new float[]{(1 - ease) * width * 0.25F, -(1 - ease) * height * 0.5F, 1.6F - 0.6F * ease, 1};
            }
            case NIGHT_RUNNER, RAGING_CHARLES, ENDLESS_MINECART, RAID_CAPTAIN -> {
                t = Math.min(1, e / (float) hit);
                float ease = 1 - (1 - t) * (1 - t);
                return new float[]{-(1 - ease) * width * 0.7F, 0, 1, 1};
            }
            case SWORD_IN_THE_STONE -> {
                float jolt = e >= hit && e < hit + 120 ? (float) Math.sin((e - hit) / 12.0) * 3 * (1 - (e - hit) / 120F) : 0;
                return new float[]{jolt, e >= hit && e < hit + 70 ? 2 : 0, e >= hit && e < hit + 90 ? 0.96F : 1, 1};
            }
            case WEEPING_SHRINE, SCULK_HORROR, UNBROKEN_OAK, TRAPPED_CHEST, VOLCANO, LOST_MINER -> {
                // rising up out of the table, rumbling
                t = Math.min(1, e / (float) hit);
                float rumble = t < 1 ? (rnd() - 0.5F) * 2 : 0;
                return new float[]{rumble, (1 - t) * 26, 1, t > 0.05F ? 1 : 0};
            }
            case THE_WITHER -> {
                // there, small and charging, growing as it charges
                t = Math.min(1, e / (float) hit);
                float shiver = t < 1 ? (rnd() - 0.5F) * 3 * t : 0;
                return new float[]{shiver, 0, e < hit ? 0.7F + 0.25F * t : 1, 1};
            }
            case MOUNTAIN_GOAT -> {
                // a leap in from the left, in an arc
                t = Math.min(1, e / (float) hit);
                float arc = (float) Math.sin(t * Math.PI) * height * 0.25F;
                return new float[]{-(1 - t) * width * 0.4F, -arc, 1, 1};
            }
            default -> {
                t = Math.min(1, e / 230F);
                float ease = t * t;
                return new float[]{0, -(1 - ease) * 30, 1.6F - 0.6F * ease, 1};
            }
        }
    }

    // when its entrance hits home (ms after it starts)
    private static long impact(TradingCard c) {
        return switch (c) {
            case CHARGED_CREEPER -> 160;
            case PIGBAT -> 700;
            case STEVE -> 620;
            case BRAWLER -> 480;
            case WEEPING_SHRINE -> 520;
            case ENDER_DRAGON -> 780;
            case SCULK_HORROR -> 700;
            case THE_WITHER -> 820;
            case OLD_CREEPER -> 760;
            case MOUNTAIN_GOAT -> 520;
            case GENTLE_ENDERMAN -> 820;
            case ENDER_SNATCH -> 560;
            case SWORD_IN_THE_STONE -> 330;
            case HOME_SWEET_HOME -> 820;
            case UNDYING_CAPTAIN -> 700;
            case LLAMA_CARAVAN -> 820;
            case BUSY_BEE -> 760;
            case NIGHT_RUNNER -> 300;
            case CURSED_TOME -> 860;
            case GUARDIANS_TROVE -> 760;
            case UNBROKEN_OAK -> 720;
            case TRAPPED_CHEST -> 700;
            case FIREBALL -> 680;
            case VOLCANO -> 780;
            case HEROBRINES_SHADOW -> 760;
            case RAGING_CHARLES -> 380;
            case LOST_MINER -> 820;
            case ENDLESS_MINECART -> 640;
            case GHAST_MOTHER -> 820;
            case WARDENS_HEARTBEAT -> 980;
            case RAID_CAPTAIN -> 760;
            case HAWKEYE_WITHER -> 900;
            default -> 300;
        };
    }

    // An Epic's entrance: e ms since it started, at (x, y) (its spot, or where a spell is cast); w x h: its piece's size
    void entry(GuiGraphicsExtractor g, TradingCard c, float x, float y, float w, float h, long e, long now, float dt) {
        if (e < 0 || e > ENTRY_MS) return;
        int W = this.host.width(), H = this.host.height();
        long hit = impact(c);
        boolean landed = e >= hit;
        float before = Math.min(1, e / (float) hit);
        float after = landed ? (e - hit) / (float) (ENTRY_MS - hit) : 0;
        float p = Math.max(1, w / 30);
        switch (c) {
            case CHARGED_CREEPER -> this.entryChargedCreeper(g, x, y, w, h, e, hit, landed, after, W, H);
            case PIGBAT -> this.entryPigbat(g, x, y, w, h, e, landed, after, before, W, H, dt, p);
            case STEVE -> this.entrySteve(g, x, y, w, h, e, hit, landed, after, H);
            case BRAWLER -> this.entryBrawler(g, x, y, w, h, landed, after, before, W, H);
            case WEEPING_SHRINE -> this.entryShrine(g, x, y, w, h, landed, after, before, W, H, dt);
            case ENDER_DRAGON -> this.entryDragon(g, x, y, w, h, e, hit, landed, after, before, W, H, dt);
            case SCULK_HORROR -> this.entrySculk(g, x, y, w, h, landed, after, before, W, H, now, dt);
            case THE_WITHER -> this.entryWither(g, x, y, w, h, e, landed, after, before, W, H, dt);
            case OLD_CREEPER -> this.entryOldCreeper(g, x, y, w, h, e, hit, landed, after, before, W, H);
            case MOUNTAIN_GOAT -> this.entryGoat(g, x, y, w, h, landed, after, before, W, H, dt);
            case GENTLE_ENDERMAN -> this.entryEnderman(g, x, y, w, h, e, now, dt);
            case SWORD_IN_THE_STONE -> this.entrySword(g, x, y, w, h, e, dt);
            case HOME_SWEET_HOME -> this.entryHome(g, x, y, w, h, e, hit, landed, after);
            case UNDYING_CAPTAIN -> this.entryCaptain(g, x, y, w, e, landed, after, before, W, H);
            case LLAMA_CARAVAN -> this.entryLlamas(g, x, y, h, e, landed, before, dt);
            case BUSY_BEE -> this.entryBee(g, x, y, w, h, e, landed, after, before, H, p, now);
            case NIGHT_RUNNER -> this.entryRunner(g, x, y, w, h, e, hit, landed, after, before, W, H, dt);
            case CURSED_TOME -> this.entryTome(g, x, y, w, h, e, landed, after, before, W, H, now);
            case HEROBRINE -> this.entryHerobrine(g, e, W, H);
            case BRING_THE_NIGHT -> this.entryNight(g, e, W, H, now);
            case SKELETON_TRAP -> this.entryStorm(g, e, W, H, dt);
            case GUARDIANS_TROVE -> this.entryTrove(g, x, y, w, h, e, hit, landed, after, before, W, H, dt, p);
            case TRAPPED_CHEST -> this.entryMimic(g, x, y, w, h, e, landed, after, before, W, H, dt);
            case UNBROKEN_OAK -> this.entryOak(g, x, y, w, h, e, landed, after, before, W, H, dt);
            case ENDER_SNATCH -> this.entrySnatch(g, x, y, e, hit, landed, after, before, W, H, now, dt);
            case FIREBALL -> this.entryFireball(g, x, y, w, e, hit, landed, after, before, W, H, now, dt);
            case VOLCANO -> this.entryVolcano(g, x, y, w, h, e, landed, after, before, W, H, now, dt);
            case HEROBRINES_SHADOW -> this.entryShadow(g, x, y, w, e, hit, landed, after, before, W, H, now, dt);
            case RAGING_CHARLES -> this.entryCharles(g, x, y, w, h, e, hit, landed, after, before, W, H, now, dt);
            case LOST_MINER -> this.entryMiner(g, x, y, w, h, e, hit, landed, after, before, W, H, now, dt);
            case ENDLESS_MINECART -> this.entryCart(g, x, y, w, h, e, hit, landed, after, before, W, H, now, dt);
            case GHAST_MOTHER -> this.entryGhast(g, x, y, w, h, e, landed, after, before, W, H, now, dt);
            case WARDENS_HEARTBEAT -> this.entryHeartbeat(g, x, y, w, e, hit, landed, after, before, W, H, now, dt);
            case RAID_CAPTAIN -> this.entryRaid(g, x, y, w, h, e, hit, landed, after, before, W, H, now, dt);
            case HAWKEYE_WITHER -> this.entryHawkeye(g, x, y, w, h, e, hit, landed, after, before, W, H, now, dt);
            default -> {
                if (landed && this.once("land")) {
                    this.host.shake(6);
                    this.burst(x, y, 60, 260, 0, 3, colors(c), Kind.STAR, true);
                }
            }
        }
    }

    // lightning strikes it down out of a darkened sky
    private void entryChargedCreeper(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, long hit, boolean landed, float after, int W, int H) {
        if (this.once("sound")) {
            sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 1.2F, 0.6F);
            sound(SoundEvents.LIGHTNING_BOLT_IMPACT, 1.0F, 0.8F);
        }
        g.fill(0, 0, W, H, alpha(0x000818, 0.5F * (e < hit ? e / (float) hit : Math.max(0, 1 - after * 1.6F))));
        if (e < hit + 420 && ((e / 50) % 3 != 2 || e < hit)) {
            bolt(g, x + (rnd() - 0.5F) * 4, -10, x, y, e / 60, 0xA060B0FF, 0xFFFFFFFF, 3);
            if (e > hit) bolt(g, x - 40, -10, x - 6, y - h / 3, e / 60 + 99, 0x7060B0FF, 0xE0E8F8FF, 1.5F);
        }
        if (landed && this.once("land")) {
            this.host.flash(0xD8ECFF);
            this.host.shake(11);
            this.burst(x, y, 70, 320, 0, 3, new int[]{0xFF9FE6FF, 0xFF4FA8FF, 0xFFFFFFFF}, Kind.STAR, true);
            this.burst(x, y + h / 2, 30, 140, 260, 2, new int[]{0xFF6A6A6A, 0xFF9A9A9A, 0xFF5D9E3A}, Kind.CHUNK, true);
        }
        if (landed) {
            cracks(g, x, y + h / 2, w * 1.4F, Math.min(1, after * 6), alpha(0x101018, 0.7F * Math.max(0, 1 - after)), 0x9FE6FF, 0.8F * Math.max(0, 1 - after * 2), 77);
            if (after < 0.6F) {
                float f = after / 0.6F;
                ring(g, x, y, 12 + f * W * 0.3F, alpha(0x9FE6FF, 1 - f), 60, 3);
                floorRing(g, x, y + h / 2, 10 + f * W * 0.25F, alpha(0xFFFFFF, 1 - f), 60, 2);
            }
        }
    }

    // a flock of pigbats flaps in from both sides, swirls round the spot and dives in: a jackpot of spinning gold
    private void entryPigbat(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, boolean landed, float after, float before, int W, int H, float dt, float p) {
        if (this.once("sound")) {
            sound(SoundEvents.BAT_TAKEOFF, 1.0F, 0.8F);
            sound(SoundEvents.BAT_AMBIENT, 1.3F, 0.6F);
        }
        float glow = landed ? Math.max(0, 1 - after * 1.5F) : before;
        g.fillGradient(0, (int) (y - h), W, H, 0x00FF5A10, alpha(0xFF5A10, 0.28F * glow));
        if (!landed) {
            Random r = new Random(31);
            for (int k = 0; k < 14; k++) {
                boolean fromLeft = k % 2 == 0;
                float sx = fromLeft ? -20 - r.nextFloat() * 60 : W + 20 + r.nextFloat() * 60, sy = r.nextFloat() * H * 0.7F;
                float delay = r.nextFloat() * 0.25F, t = Math.max(0, Math.min(1, (before - delay) / (1 - delay)));
                float ease = 1 - (1 - t) * (1 - t);
                double swirl = t * Math.PI * 3 + k;
                float rad = w * 0.6F * (1 - ease * ease) + 4;
                float bx = sx + (x - sx) * ease + (float) Math.cos(swirl) * rad * ease, by = sy + (y - sy) * ease + (float) Math.sin(swirl) * rad * 0.6F * ease;
                bat(g, (int) bx, (int) by, Math.max(1, (int) (p * 1.2F)), ((e / 70) + k) % 2 == 0, bx > x, 255);
                if (chance(4, dt)) this.add(Kind.NUGGET, bx, by, 0, 0, 0.6F, Math.max(1, p), 0xFFFFD84A, 120, true);
            }
        }
        if (landed && this.once("land")) {
            this.host.flash(0xFFE070);
            this.host.shake(9);
            sound(SoundEvents.PIGLIN_CELEBRATE, 1.2F, 0.8F);
            sound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8F, 0.8F);
            sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.6F, 1.0F);
            this.fountain(x, y, 36, 340, 520, Math.max(3, p * 2.2F), new int[]{0xFFFFD84A}, Kind.COIN);
            this.fountain(x, y, 40, 300, 480, Math.max(2, p * 1.4F), new int[]{0xFFFFD84A}, Kind.NUGGET);
            this.burst(x, y, 30, 260, 0, 3, new int[]{0xFFFFF0A0, 0xFFFFD84A, 0xFFFFFFFF}, Kind.STAR, true);
            for (int k = 0; k < 6; k++) {
                double a = rnd() * Math.PI * 2;
                P q = this.add(Kind.BAT, x, y, (float) Math.cos(a) * 160, (float) Math.sin(a) * 100 - 60, 1.1F, Math.max(1, p * 1.2F), 0xFFFFFFFF, 0, true);
                if (q != null) q.drag = 0.2F;
            }
        }
        if (landed && after < 0.5F) {
            float f = after / 0.5F;
            ring(g, x, y, 10 + f * W * 0.3F, alpha(0xFFD84A, 1 - f), 70, 3);
            ring(g, x, y, 6 + f * W * 0.18F, alpha(0xFFFFFF, 1 - f), 50, 2);
        }
    }

    // a grass block drops on the spot; a diamond pickaxe swings and breaks it: Steve's inside, experience flying in
    private void entrySteve(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, long hit, boolean landed, float after, int H) {
        float bs = Math.min(w, h) * 0.85F;
        if (!landed) {
            float drop = Math.min(1, e / 220F);
            float by = y - (1 - drop * drop) * H * 0.5F;
            if (drop >= 1 && this.once("thud")) {
                sound(SoundEvents.GRASS_PLACE, 0.8F, 1.0F);
                this.host.shake(4);
            }
            float crack = e < 220 ? 0 : (e - 220) / (float) (hit - 220);
            block(g, x, by, bs, 0xFF5D9E3A, 0xFF7A5232, 0xFF5A3A22, crack);
            if (e >= 220) {
                long sw = (e - 220) % 133;
                int swing = (int) ((e - 220) / 133);
                float a = sw < 80 ? -1.2F + 1.6F * (sw / 80F) : 0.4F - 1.6F * ((sw - 80) / 53F);
                pickaxe(g, x + bs * 0.75F, y + bs * 0.55F, bs * 0.95F, a - 0.4F);
                if (sw >= 75 && this.once("swing" + swing)) {
                    sound(SoundEvents.GRASS_HIT, 0.8F + swing * 0.1F, 1.0F);
                    this.burst(x + bs * 0.2F, y - bs * 0.1F, 6, 90, 300, Math.max(2, bs / 14), new int[]{0xFF7A5232, 0xFF5D9E3A}, Kind.CHUNK, true);
                }
            }
            return;
        }
        if (this.once("land")) {
            this.host.shake(8);
            this.host.flash(0xF0FFE0);
            sound(SoundEvents.GRASS_BREAK, 0.9F, 1.0F);
            sound(SoundEvents.PLAYER_LEVELUP, 1.1F, 0.6F);
            this.burst(x, y, 50, 260, 420, Math.max(2, bs / 10), new int[]{0xFF7A5232, 0xFF5D9E3A, 0xFF5A3A22, 0xFF8A6A40}, Kind.CHUNK, true);
            for (int k = 0; k < 18; k++) {
                double a = rnd() * Math.PI * 2;
                float r = Math.max(w, h) * (1.4F + rnd());
                this.toward(Kind.DOT, x + (float) Math.cos(a) * r, y + (float) Math.sin(a) * r, x, y, 0.35F + rnd() * 0.3F, 3, k % 2 == 0 ? 0xFFB8FF40 : 0xFFFFFF60);
            }
        }
        if (after < 0.4F) {
            float f = after / 0.4F;
            floorRing(g, x, y + h / 2, 10 + f * w * 1.8F, alpha(0xC8B890, 1 - f), 50, 2);
            pickaxe(g, x + bs * 0.75F + f * 30, y + bs * 0.55F - f * 20, bs * 0.95F, -1.6F - f * 3);
        }
    }

    // a ground-pound out of the sky: a crater, a comic POW, his white eyes flaring
    private void entryBrawler(GuiGraphicsExtractor g, float x, float y, float w, float h, boolean landed, float after, float before, int W, int H) {
        if (this.once("sound")) sound(SoundEvents.PHANTOM_FLAP, 0.6F, 0.6F);
        if (!landed) {
            disk(g, x, y + h * 0.45F, w * 0.6F * before, h * 0.12F * before, alpha(0x000000, 0.5F * before));
            float t = before * before;
            float yy = -h + (y + h) * t;
            g.pose().pushMatrix();
            g.pose().translate(x, yy);
            g.pose().scale(1.4F - 0.4F * t, 1.4F - 0.4F * t);
            art(g, TradingCard.BRAWLER, 0, 0, w - 4, (w - 4) * 75 / 110, 0xFFFFFFFF);
            g.pose().popMatrix();
            return;
        }
        if (this.once("land")) {
            this.host.flash(0xFFFFFF);
            this.host.shake(17);
            sound(SoundEvents.ANVIL_LAND, 0.5F, 0.7F);
            sound(SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 0.6F);
            sound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.6F, 1.0F);
            this.burst(x, y + h / 2, 60, 260, 400, 3, new int[]{0xFFB09070, 0xFF8A7058, 0xFF6A5A4A, 0xFF5A4A3A}, Kind.CHUNK, true);
            this.burst(x, y + h / 2, 20, 90, -15, 6, new int[]{0x90C8B898, 0x80A89878}, Kind.SMOKE, true);
        }
        if (after < 0.35F) {
            float f = after / 0.35F;
            starburst(g, x, y, w * (1.2F + f * 0.8F), 16, alpha(0xFFE040, 1 - f), 9);
            starburst(g, x, y, w * (0.9F + f * 0.6F), 12, alpha(0xFFFFFF, 1 - f), 4);
        }
        cracks(g, x, y + h / 2, w * 1.8F, Math.min(1, after * 6), alpha(0x1A1008, 0.8F * Math.max(0, 1 - Math.max(0, after - 0.4F) / 0.6F)), 0xFF8040, 0.5F * Math.max(0, 1 - after * 3), 21);
        if (after < 0.5F) floorRing(g, x, y + h / 2, 10 + after * 2 * W * 0.35F, alpha(0xE0C8A0, 1 - after * 2), 80, 3);
        float fl = after < 0.5F ? 1 - after * 2 : 0;
        float[] e1 = onArt(x, y, w, h, 0.43F, 0.07F), e2 = onArt(x, y, w, h, 0.56F, 0.07F);
        flare(g, e1[0], e1[1], w * 0.9F * fl + 2, fl, 0xFFFFFF);
        flare(g, e2[0], e2[1], w * 0.9F * fl + 2, fl, 0xFFFFFF);
    }

    // rain pours down; the stone face rises out of the table; its eyes light up and the tears burst out
    private void entryShrine(GuiGraphicsExtractor g, float x, float y, float w, float h, boolean landed, float after, float before, int W, int H, float dt) {
        if (this.once("sound")) {
            sound(SoundEvents.WEATHER_RAIN, 0.9F, 0.9F);
            sound(SoundEvents.STONE_PLACE, 0.5F, 1.0F);
        }
        float rain = landed ? Math.max(0, 1 - after * 1.1F) : before;
        g.fill(0, 0, W, H, alpha(0x081830, 0.38F * rain));
        if (rain > 0 && chance(300 * rain, dt)) this.add(Kind.DROP, x + (rnd() - 0.5F) * W * 0.5F, -4, -12, 280 + rnd() * 80, 0.9F, 3, rnd() < 0.7F ? 0xC060B8FF : 0xA0B0E0FF, 100, true);
        if (!landed && chance(30, dt)) this.add(Kind.SMOKE, x + (rnd() - 0.5F) * w, y + h / 2, (rnd() - 0.5F) * 20, -10, 0.7F, 2, 0x80A8A098, 0, true);
        if (landed && this.once("land")) {
            sound(SoundEvents.BUCKET_EMPTY, 0.7F, 1.0F);
            sound(SoundEvents.CONDUIT_ACTIVATE, 1.0F, 0.6F);
            this.host.shake(5);
            for (int k = 0; k < 2; k++) {
                float[] ey = onArt(x, y, w, h, k == 0 ? 0.24F : 0.56F, 0.3F);
                this.burst(ey[0], ey[1], 24, 140, 300, 2, new int[]{0xFF60B8FF, 0xFFB0E0FF}, Kind.DROP, true);
            }
        }
        if (landed && after < 0.5F) {
            float f = after / 0.5F;
            for (int k = 0; k < 2; k++) {
                float[] ey = onArt(x, y, w, h, k == 0 ? 0.24F : 0.56F, 0.3F);
                flare(g, ey[0], ey[1], w * 0.5F * (1 - f) + 2, 1 - f, 0x80D0FF);
            }
            floorRing(g, x, y + h / 2, 8 + f * w * 1.6F, alpha(0xB0E0FF, 1 - f), 50, 2);
            floorRing(g, x, y + h / 2, 4 + f * w * 1.0F, alpha(0x60B8FF, 1 - f), 40, 2);
        }
    }

    // the dragon's shadow sweeps over the whole table, wings beating, then it dives onto the spot in purple fire
    private void entryDragon(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, long hit, boolean landed, float after, float before, int W, int H, float dt) {
        if (this.once("sound")) {
            sound(SoundEvents.ENDER_DRAGON_FLAP, 0.7F, 1.0F);
            sound(SoundEvents.ENDER_DRAGON_AMBIENT, 1.0F, 0.6F);
        }
        g.fill(0, 0, W, H, alpha(0x14001E, 0.45F * (landed ? Math.max(0, 1 - after * 1.4F) : before)));
        if (e < hit - 250) {
            float t = e / (float) (hit - 250);
            float dx = -W * 0.3F + t * W * 1.6F, dy = H * 0.22F + (float) Math.sin(t * Math.PI) * H * 0.08F;
            dragon(g, dx, dy, W * 0.42F, e / 110F, 235);
            if (chance(80, dt)) this.add(Kind.DOT, dx + (rnd() - 0.5F) * W * 0.3F, dy + rnd() * 10, (rnd() - 0.5F) * 20, 40 + rnd() * 30, 1.0F, 2, rnd() < 0.5F ? 0xFFE040FF : 0xFF8A3AD0, 30, true);
            if (t > 0.5F && this.once("flap2")) sound(SoundEvents.ENDER_DRAGON_FLAP, 0.9F, 1.0F);
        }
        if (landed && this.once("land")) {
            this.host.shake(14);
            this.host.flash(0xE070FF);
            sound(SoundEvents.ENDER_DRAGON_GROWL, 1.0F, 0.7F);
            this.burst(x, y, 90, 360, 0, 3, new int[]{0xFFE040FF, 0xFFB040FF, 0xFF6A1FA0, 0xFFFFFFFF}, Kind.DOT, true);
            this.burst(x, y, 40, 130, -10, 5, new int[]{0xB0B040FF, 0xA0701AA0, 0x90401060}, Kind.SMOKE, true);
        }
        if (landed && after < 0.7F) {
            float f = after / 0.7F;
            ring(g, x, y, 20 + f * W * 0.55F, alpha(0xE040FF, 1 - f), 90, 4);
            ring(g, x, y, 10 + f * W * 0.35F, alpha(0xB040FF, 1 - f), 70, 3);
            floorRing(g, x, y + h / 2, 10 + f * W * 0.4F, alpha(0x6A1FA0, 1 - f), 80, 3);
        }
    }

    // sculk spreads out over the table from the spot, sensors popping up; it rises out of it and SHRIEKS
    private void entrySculk(GuiGraphicsExtractor g, float x, float y, float w, float h, boolean landed, float after, float before, int W, int H, long now, float dt) {
        if (this.once("sound")) sound(SoundEvents.SCULK_BLOCK_SPREAD, 0.7F, 1.0F);
        g.fill(0, 0, W, H, alpha(0x001014, 0.55F * (landed ? Math.max(0, 1 - after * 1.2F) : before)));
        this.veins(g, x, y + h / 2, W * 0.45F, landed ? 1 : before, now, 991);
        if (!landed && chance(50, dt)) this.add(Kind.SOUL, x + (rnd() - 0.5F) * W * 0.5F * before, y + h / 2 + (rnd() - 0.5F) * 20, 0, -30, 0.8F, 1, 0xFF29DFEB, 0, true);
        if (landed) {
            if (this.once("land")) {
                sound(SoundEvents.SCULK_SHRIEKER_SHRIEK, 0.9F, 0.8F);
                sound(SoundEvents.WARDEN_SONIC_BOOM, 1.4F, 0.35F);
                this.host.shake(9);
                this.burst(x, y, 40, 200, 0, 1, new int[]{0xFF29DFEB, 0xFF9AFFFF}, Kind.SOUL, true);
            }
            for (int k = 0; k < 5; k++) {
                float f = after * 1.6F - k * 0.14F;
                if (f < 0 || f > 1) continue;
                float r = 10 + f * W * 0.65F;
                ring(g, x, y, r, alpha(k % 2 == 0 ? 0x29DFEB : 0x9AFFFF, 1 - f), 100, 4);
                ring(g, x, y, r - 4, alpha(0x0F6E73, (1 - f) * 0.8F), 90, 3);
            }
        }
    }

    // the Wither forms: small, glowing blue and shaking as it charges up, soul sand sucked in; then it EXPLODES
    private void entryWither(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, boolean landed, float after, float before, int W, int H, float dt) {
        if (this.once("sound")) sound(SoundEvents.WITHER_AMBIENT, 0.7F, 0.7F);
        g.fill(0, 0, W, H, alpha(0x000000, 0.5F * (landed ? Math.max(0, 1 - after * 1.2F) : before)));
        if (!landed) {
            float pulse = 0.5F + 0.5F * (float) Math.sin(e / (90F - 60F * before));
            float sc = 0.7F + 0.25F * before;
            g.fill((int) (x - w * sc / 2), (int) (y - h * sc / 2), (int) (x + w * sc / 2), (int) (y + h * sc / 2), alpha(0x8AA8FF, (0.25F + 0.35F * pulse) * before));
            PackScreen.glow(g, x, y, w * 2 * before, h * 1.6F * before, alpha(0x8AA8FF, 0.4F * before * pulse));
            if (chance(90, dt)) {
                double a = rnd() * Math.PI * 2;
                float r = Math.max(w, h) * (1.2F + rnd());
                this.toward(rnd() < 0.5F ? Kind.CHUNK : Kind.SMOKE, x + (float) Math.cos(a) * r, y + (float) Math.sin(a) * r, x, y, 0.35F, 2, rnd() < 0.5F ? 0xFF5A4030 : 0x903A2A20);
            }
            return;
        }
        if (this.once("land")) {
            this.host.flash(0xFFFFFF);
            this.host.shake(19);
            sound(SoundEvents.WITHER_SPAWN, 1.0F, 0.6F);
            sound(SoundEvents.GENERIC_EXPLODE.value(), 0.7F, 0.8F);
            this.burst(x, y, 70, 200, -20, 6, new int[]{0xC0202024, 0xB0404048, 0xA0101012, 0xB05A3A20}, Kind.SMOKE, true);
            this.burst(x, y, 90, 420, 0, 3, new int[]{0xFFFFC060, 0xFFFF7020, 0xFFFFFFFF}, Kind.STAR, true);
        }
        if (after < 0.55F) {
            float f = after / 0.55F;
            PackScreen.glow(g, x, y, 40 + f * W * 0.7F, 40 + f * W * 0.7F, alpha(0xFF9040, 0.55F * (1 - f)));
            ring(g, x, y, 14 + f * W * 0.55F, alpha(0xFFFFFF, 1 - f), 100, 5);
            ring(g, x, y, 10 + f * W * 0.4F, alpha(0xFF8030, 1 - f), 80, 4);
            ring(g, x, y, 6 + f * W * 0.25F, alpha(0x000000, 1 - f), 60, 4);
            for (int k = 0; k < 3; k++) {
                double a = f * Math.PI * 2.5 + k * Math.PI * 2 / 3;
                float rr = (float) Math.sin(f * Math.PI) * w * 1.3F;
                skull(g, x + (float) Math.cos(a) * rr, y + (float) Math.sin(a) * rr * 0.7F, (int) Math.max(7, w * 0.2F), k == 0, 255);
            }
        }
    }

    // the dark creeps in; a giant Creeper face looms over the table and shrinks down into the spot, hissing
    private void entryOldCreeper(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, long hit, boolean landed, float after, float before, int W, int H) {
        if (this.once("sound")) sound(SoundEvents.CREEPER_PRIMED, 0.55F, 0.9F);
        g.fill(0, 0, W, H, alpha(0x000800, 0.55F * (landed ? Math.max(0, 1 - after * 1.4F) : before)));
        if (!landed) {
            float fade = Math.min(1, e / 250F);
            float t = Math.max(0, (e - 250) / (float) (hit - 250));
            float ease = t * t;
            float big = H * 0.08F, small = w / 8F;
            float cx = W / 2F + (x - W / 2F) * ease, cy = H / 2F + (y - H / 2F) * ease;
            int a = (int) (210 * fade);
            creeperFace(g, cx, cy, big + (small - big) * ease, (a << 24) | 0x3E9E3E, (a << 24) | 0x0A1A0A);
            return;
        }
        if (this.once("land")) {
            sound(SoundEvents.SPLASH_POTION_BREAK, 0.6F, 0.8F);
            this.host.shake(6);
            this.burst(x, y, 60, 100, -10, 5, new int[]{0x9060E060, 0x8030A030, 0x70B8FF90}, Kind.SMOKE, true);
            this.burst(x, y, 20, 160, 200, 2, new int[]{0xFF60E060}, Kind.DROP, true);
        }
        if (after < 0.6F) ring(g, x, y, 10 + after / 0.6F * W * 0.3F, alpha(0x60E060, 1 - after / 0.6F), 60, 3);
    }

    // a leap in out of a snow squall; it lands in a great puff of snow, its horns ringing out
    private void entryGoat(GuiGraphicsExtractor g, float x, float y, float w, float h, boolean landed, float after, float before, int W, int H, float dt) {
        if (this.once("sound")) sound(SoundEvents.GOAT_LONG_JUMP, 1.0F, 0.9F);
        float squall = landed ? Math.max(0, 1 - after * 1.2F) : before;
        g.fill(0, 0, W, H, alpha(0xD8E8FF, 0.15F * squall));
        if (chance(220 * squall, dt)) {
            P q = this.add(Kind.FLAKE, -10, rnd() * H, 260 + rnd() * 160, 30 + rnd() * 40, 1.6F, 1, rnd() < 0.7F ? 0xFFFFFFFF : 0xFFD8F0FF, 0, true);
            if (q != null) q.drag = 0;
        }
        if (landed && this.once("land")) {
            sound(SoundEvents.GOAT_RAM_IMPACT, 0.9F, 1.0F);
            sound(SoundEvents.SNOW_BREAK, 0.7F, 1.0F);
            this.host.shake(10);
            this.burst(x, y + h / 2, 80, 260, 120, 1, new int[]{0xFFFFFFFF, 0xFFD8F0FF}, Kind.FLAKE, true);
            this.burst(x, y + h / 2, 20, 120, -10, 5, new int[]{0xC0FFFFFF, 0xA0E8F4FF}, Kind.SMOKE, true);
        }
        if (landed && after < 0.5F) {
            float f = after / 0.5F;
            ring(g, x, y, 12 + f * W * 0.3F, alpha(0xFFFFFF, 1 - f), 70, 3);
            floorRing(g, x, y + h / 2, 10 + f * W * 0.3F, alpha(0xB8D8FF, 1 - f), 60, 2);
        }
    }

    // the table goes dark, a black void tears open and a towering shadow Enderman rises out of it, stares, then
    // blinks into its card; a scatter of poppy petals (its gift)
    private void entryEnderman(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, long now, float dt) {
        int W = this.host.width(), H = this.host.height();
        long hit = 820;
        float u = Math.max(1.5F, h / 22F);
        if (this.once("sound")) {
            sound(SoundEvents.PORTAL_AMBIENT, 1.4F, 0.5F);
            sound(SoundEvents.ENDERMAN_AMBIENT, 0.7F, 0.7F);
        }
        float dark = Math.min(1, e / 250F) * (e < hit ? 1 : Math.max(0, 1 - (e - hit) / 400F));
        g.fill(0, 0, W, H, alpha(0x050008, 0.62F * dark));
        float open = e < hit ? Math.min(1, e / 300F) : Math.max(0, 1 - (e - hit) / 250F);
        float vr = w * 0.75F * open, vy = y + h * 0.35F;
        if (open > 0) {
            float wob = (float) Math.sin(now / 90.0) * 2;
            disk(g, x, vy, vr + 4 + wob, (vr + 4 + wob) * 0.35F, alpha(0x9A30E0, 0.7F * open));
            disk(g, x, vy, vr + 1, (vr + 1) * 0.35F, alpha(0x30004A, 0.9F));
            disk(g, x, vy, vr * 0.8F, vr * 0.8F * 0.35F, 0xFF000000);
        }
        if (e < hit && chance(120, dt)) {
            double an = rnd() * Math.PI * 2;
            float rr = Math.max(w, h) * (1.2F + rnd());
            float sx = x + (float) Math.cos(an) * rr, sy = vy + (float) Math.sin(an) * rr * 0.5F;
            this.toward(rnd() < 0.6F ? Kind.SMOKE : Kind.DOT, sx, sy, x, vy, 0.45F, 2 + rnd() * 2, rnd() < 0.6F ? 0xD0000000 : 0xFFCC66FF);
        }
        if (e > 200 && e < hit) {
            float rise = Math.min(1, (e - 200) / 380F), ease = 1 - (1 - rise) * (1 - rise);
            float feet = vy + u * 34 * (1 - ease) * 0.9F;
            boolean flick = e > hit - 160 && ((e / 35) % 2 == 0);
            if (!flick) shadowEnderman(g, x + (e > hit - 160 ? (rnd() - 0.5F) * 6 : 0), feet, u, ease, now);
            if (open > 0) disk(g, x, vy + vr * 0.2F, vr * 0.8F, vr * 0.12F, 0xFF000000);
        }
        if (e >= hit && this.once("land")) {
            sound(SoundEvents.ENDERMAN_TELEPORT, 0.8F, 1.0F);
            sound(SoundEvents.ENDERMAN_SCREAM, 1.4F, 0.3F);
            this.host.flash(0x400060);
            this.host.shake(6);
            this.burst(x, y, 40, 160, 0, 4, new int[]{0xD0000000, 0xC0100018}, Kind.SMOKE, true);
            this.burst(x, y, 60, 260, 0, 2, new int[]{0xFFCC66FF, 0xFFE8A8FF, 0xFF7A2AA8}, Kind.DOT, true);
            this.fountain(x, y, 14, 150, 160, 1, new int[]{0xFFE83A2A, 0xFFFF7050}, Kind.PETAL);
        }
        if (e >= hit && e < hit + 350) {
            float f = (e - hit) / 350F;
            ring(g, x, y, 8 + f * w * 1.6F, alpha(0xCC66FF, 1 - f), 50, 3);
            ring(g, x, y, 4 + f * w * 1.1F, alpha(0x000000, 1 - f), 40, 3);
        }
    }

    // a giant sword falls out of the sky and slams into the stone: cracks, a gold shockwave, flying stone; it stays a moment
    private void entrySword(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, float dt) {
        int W = this.host.width(), H = this.host.height();
        long hit = 330;
        float u = Math.max(2, h / 16F);
        if (this.once("sound")) sound(SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.8F, 0.6F);
        if (e < hit) {
            float t = e / (float) hit, f = t * t;
            float tipY = -u * 30 + (y + h * 0.05F + u * 30) * f;
            disk(g, x, y + h * 0.42F, w * 0.5F * f, h * 0.1F * f, alpha(0x000000, 0.45F * f));
            g.fill(0, 0, W, H, alpha(0x000000, 0.25F * t));
            bigSword(g, x, tipY, u, 255);
            if (chance(90, dt)) {
                P q = this.add(Kind.DROP, x + (rnd() - 0.5F) * u * 10, tipY - u * 30 - rnd() * 20, 0, -200, 0.15F, 6, 0xB0FFFFFF, 0, true);
                if (q != null) q.drag = 0;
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
        float grow = Math.min(1, a * 5), fade = Math.max(0, 1 - Math.max(0, a - 0.4F) / 0.6F);
        cracks(g, x, y + h * 0.3F, w * 1.6F, grow, alpha(0x101010, 0.8F * fade), 0xFFE070, 0.6F * fade * (1 - a), 4242);
        if (a < 0.45F) {
            float f = a / 0.45F;
            ring(g, x, y, 14 + f * W * 0.4F, alpha(0xFFE070, 1 - f), 90, 4);
            ring(g, x, y, 8 + f * W * 0.25F, alpha(0xFFFFFF, 1 - f), 70, 3);
            floorRing(g, x, y + h * 0.35F, 10 + f * W * 0.3F, alpha(0xFFF4C0, (1 - f) * 0.8F), 60, 2);
            floorRing(g, x, y + h * 0.35F, 10 + f * W * 0.42F, alpha(0xFFF4C0, (1 - f) * 0.6F), 60, 2);
        }
        float stand = Math.max(0, 1 - Math.max(0, a - 0.55F) / 0.45F);
        if (stand > 0) {
            PackScreen.glow(g, x, y - u * 14, u * 14, u * 34, alpha(0xFFE070, 0.45F * stand));
            bigSword(g, x, y + h * 0.05F, u, (int) (255 * stand));
        }
    }

    // a cottage builds itself over the spot, block by block; its windows light up, chimney smoke, leaves swirl
    private void entryHome(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, long hit, boolean landed, float after) {
        float u = Math.max(1.5F, h / 14F);
        float foot = y + h / 2;
        if (!landed) {
            float built = Math.min(1, e / (float) (hit - 200));
            cottage(g, x, foot, u, built, e > hit - 200);
            int row = (int) (built * 18);
            if (row > 0 && row % 3 == 0 && this.once("row" + row)) sound(SoundEvents.WOOD_PLACE, 0.8F + row * 0.03F, 0.8F);
            if (e > hit - 200 && this.once("lights")) {
                sound(SoundEvents.CAMPFIRE_CRACKLE, 1.0F, 1.0F);
                for (int k = 0; k < 3; k++) this.add(Kind.SMOKE, x + 5 * u, foot - 19 * u, 4, -18, 1.4F, 2, 0x80C8C8C8, -2, true);
            }
            return;
        }
        if (this.once("land")) {
            sound(SoundEvents.WOODEN_DOOR_CLOSE, 1.0F, 0.8F);
            sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 0.8F);
            this.host.shake(3);
            this.fountain(x, y, 30, 200, 60, 1, new int[]{0xFFE07A20, 0xFFC84A1A, 0xFFE8B030, 0xFFA83A1A}, Kind.LEAF);
            for (int k = 0; k < 6; k++) this.add(Kind.HEART, x + (rnd() - 0.5F) * w, y, (rnd() - 0.5F) * 20, -30 - rnd() * 20, 1.2F, 1, 0xFFFF6A6A, 0, true);
        }
        float f = Math.min(1, after / 0.35F);
        if (f < 1) {
            g.pose().pushMatrix();
            g.pose().translate(x, foot);
            g.pose().scale(1 - f, 1 - f);
            cottage(g, 0, 0, u, 1, true);
            g.pose().popMatrix();
        }
        PackScreen.glow(g, x, y, w * 2.2F, h * 1.8F, alpha(0xFFA040, 0.4F * Math.max(0, 1 - after)));
    }

    // the Totem of Undying, the way it pops in the game: spinning up big over the table in green and gold, then gone
    private void entryCaptain(GuiGraphicsExtractor g, float x, float y, float w, long e, boolean landed, float after, float before, int W, int H) {
        if (this.once("sound")) sound(SoundEvents.PILLAGER_CELEBRATE, 0.8F, 0.7F);
        if (!landed) {
            g.fill(0, 0, W, H, alpha(0x101808, 0.4F * before));
            float cx = x + (W / 2F - x) * before, cy = y + (H / 2F - y) * before;
            totem(g, cx, cy, Math.max(2, w / 14) * (1 + before * 3), (float) Math.cos(e / 60.0), 255);
            return;
        }
        if (this.once("land")) {
            this.host.flash(0xE8FFB0);
            this.host.shake(9);
            sound(SoundEvents.TOTEM_USE, 1.0F, 0.7F);
            this.burst(W / 2F, H / 2F, 160, 420, 160, 3, new int[]{0xFF60E060, 0xFFFFE040, 0xFFB8FF60, 0xFFFFF0A0}, Kind.STAR, true);
            this.burst(x, y, 40, 200, 100, 2, new int[]{0xFF60E060, 0xFFFFE040}, Kind.STAR, true);
        }
        float f = Math.min(1, after / 0.45F);
        if (f < 1) totem(g, W / 2F, H / 2F, Math.max(2, w / 14) * (4 + f * 6), (float) Math.cos(e / 60.0), (int) (255 * (1 - f)));
        if (after < 0.5F) ring(g, x, y, 10 + after / 0.5F * W * 0.2F, alpha(0xFFE040, 1 - after / 0.5F), 50, 3);
    }

    // the caravan marches in from the side: three llamas in their red carpets, dust behind them
    private void entryLlamas(GuiGraphicsExtractor g, float x, float y, float h, long e, boolean landed, float before, float dt) {
        int lp = Math.max(1, (int) (h / 16));
        float feet = y + h / 2;
        if (!landed) {
            for (int k = 0; k < 3; k++) {
                float t = Math.max(0, before - k * 0.08F);
                float lx = -40 - k * lp * 12 + (x + 20 - k * lp * 10 + 40) * Math.min(1, t * 1.05F);
                llama(g, lx, feet, lp, e / 70F + k, k > 0);
                if (chance(30, dt)) this.add(Kind.SMOKE, lx - lp * 4, feet, -20 - rnd() * 20, -6, 0.8F, 2 + rnd() * 2, 0x80E8D0A0, 0, true);
            }
            long step = e / 180;
            if (this.once("step" + step)) sound(SoundEvents.LLAMA_STEP, 0.9F + rnd() * 0.2F, 0.8F);
            return;
        }
        if (this.once("land")) {
            sound(SoundEvents.LLAMA_AMBIENT, 1.0F, 0.9F);
            sound(SoundEvents.CHAIN_PLACE, 1.4F, 0.6F);
            this.host.shake(5);
            this.burst(x, feet, 30, 120, -10, 4, new int[]{0x90E8D0A0, 0x80C09060}, Kind.SMOKE, true);
            this.burst(x, y, 24, 200, 200, 2, new int[]{0xFFC03A2A, 0xFFF0C040}, Kind.CHUNK, true);
        }
    }

    // flowers bloom along the table; the bee loops in on a dotted flight path and lands in a puff of pollen
    private void entryBee(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, boolean landed, float after, float before, int H, float p, long now) {
        if (this.once("sound")) sound(SoundEvents.BEE_LOOP, 1.1F, 0.7F);
        int[] petals = {0xFFFFE040, 0xFFFF6080, 0xFFFFFFFF, 0xFFB080FF, 0xFFFF9030};
        Random r = new Random(17);
        float foot = y + h / 2 + 2;
        for (int k = 0; k < 11; k++) {
            float fx = x + (k - 5) * w * 0.32F + (r.nextFloat() - 0.5F) * 6;
            float grow = Math.max(0, Math.min(1, (e - Math.abs(k - 5) * 40) / 300F)) * (landed ? Math.max(0, 1 - Math.max(0, after - 0.6F) / 0.4F) : 1);
            flower(g, fx, foot, Math.max(1, (int) (p * 1.2F)), petals[k % petals.length], grow);
        }
        float t = Math.min(1, before);
        float lastX = 0, lastY = 0;
        for (int i = 0; i <= 40; i++) {
            float s = i / 40F * t;
            float bx = -20 + (x + 20) * s + (float) Math.sin(s * Math.PI * 3) * w * 0.8F * (1 - s);
            float by = H * 0.25F + (y - H * 0.25F) * s - (float) Math.cos(s * Math.PI * 3) * h * 0.6F * (1 - s);
            if (i > 0 && (i % 3) != 0 && !landed) line(g, lastX, lastY, bx, by, 1, 0xB0FFFFFF);
            lastX = bx;
            lastY = by;
        }
        if (!landed) {
            bee(g, lastX, lastY, now, false, Math.max(1, (int) (p * 1.6F)));
            return;
        }
        if (this.once("land")) {
            sound(SoundEvents.BEE_POLLINATE, 1.0F, 1.0F);
            this.host.shake(3);
            this.burst(x, y, 50, 160, 30, 1, new int[]{0xFFFFF4A0, 0xFFFFD020}, Kind.DOT, true);
            for (int k = 0; k < 5; k++) this.add(Kind.HEART, x + (rnd() - 0.5F) * w, y, 0, -40, 1.1F, 1, 0xFFFF7090, 0, true);
        }
    }

    // he bursts in at a sprint on speed lines, two Creepers hot on his heels
    private void entryRunner(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, long hit, boolean landed, float after, float before, int W, int H, float dt) {
        if (this.once("sound")) {
            sound(SoundEvents.PHANTOM_SWOOP, 1.3F, 0.7F);
            sound(SoundEvents.CREEPER_PRIMED, 1.2F, 0.4F);
        }
        g.fill(0, 0, W, H, alpha(0x050818, 0.35F * (landed ? Math.max(0, 1 - after * 1.6F) : before)));
        float lead = -(1 - Math.min(1, e / (float) hit)) * W * 0.7F;
        if (chance(220, dt)) {
            P q = this.add(Kind.STREAK, x + lead + w / 2, y + (rnd() - 0.5F) * h, -320, 0, 0.3F, 3 + rnd() * 4, 0xC0FFFFFF, 0, true);
            if (q != null) q.drag = 0;
        }
        float cs = Math.max(1.5F, h / 20F);
        for (int k = 0; k < 2; k++) {
            float chase = Math.min(1, e / (float) (hit + 300));
            float hop = (float) Math.abs(Math.sin(e / 80.0 + k)) * h * 0.1F;
            float cx = -30 - k * cs * 12 + (x - w * 1.4F - k * cs * 12 + 30) * chase;
            if (e < hit + 600) creeperFace(g, cx, y - hop, cs, 0xFF4ABE4A, 0xFF0A1A0A);
        }
        long step = e / 90;
        if (e < hit && this.once("step" + step)) sound(SoundEvents.GRASS_STEP, 1.2F, 0.7F);
        if (landed && this.once("land")) {
            sound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.8F, 0.8F);
            this.host.shake(5);
            this.burst(x, y + h / 2, 30, 160, 180, 2, new int[]{0xFF8A7058, 0xFF6A5A4A}, Kind.CHUNK, true);
        }
        if (landed && after < 0.4F) {
            float[] ey = onArt(x, y, w, h, 0.62F, 0.62F);
            g.fill((int) ey[0] - 5, (int) ey[1], (int) ey[0] - 1, (int) ey[1] + 2, 0xFFFF3030);
            g.fill((int) ey[0] + 1, (int) ey[1], (int) ey[0] + 5, (int) ey[1] + 2, 0xFFFF3030);
        }
    }

    // an old book appears over the spot and falls open; runes pour out; a green eye opens in its pages and glares;
    // it snaps shut into the card
    private void entryTome(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, boolean landed, float after, float before, int W, int H, long now) {
        if (this.once("sound")) sound(SoundEvents.BOOK_PAGE_TURN, 0.6F, 1.0F);
        g.fill(0, 0, W, H, alpha(0x0A0014, 0.5F * (landed ? Math.max(0, 1 - after * 1.3F) : before)));
        float bp = Math.max(2, h / 12F);
        float by = y - h * 0.6F;
        var font = Minecraft.getInstance().font;
        if (!landed) {
            float open = Math.max(0, Math.min(1, (e - 150) / 250F));
            book(g, x, by, bp, open);
            if (open >= 1 && this.once("open")) sound(SoundEvents.ENCHANTMENT_TABLE_USE, 0.6F, 1.0F);
            for (int k = 0; k < 14; k++) {
                float rt = ((e / 900F) + k / 14F) % 1;
                double a = rt * Math.PI * 4 + k;
                float rr = rt * Math.max(w, h) * 1.6F;
                g.text(font, RUNES[k % RUNES.length], (int) (x + Math.cos(a) * rr) - 3, (int) (by + Math.sin(a) * rr * 0.7F) - 4, alpha(k % 2 == 0 ? 0x60FFB0 : 0xB070F0, (1 - rt) * open), false);
            }
            if (e > 450) {
                float eo = Math.min(1, (e - 450) / 200F);
                PackScreen.glow(g, x, by, bp * 16, bp * 9, alpha(0x30D080, 0.45F * eo));
                eye(g, x, by, bp * 3.2F, eo, 0xFF30D080);
                if (this.once("eye")) sound(SoundEvents.ELDER_GUARDIAN_CURSE, 1.3F, 0.35F);
            }
            return;
        }
        if (this.once("land")) {
            sound(SoundEvents.BOOK_PUT, 0.6F, 1.0F);
            this.host.shake(5);
            this.host.flash(0x30D080);
            this.burst(x, y, 24, 140, -20, 9, new int[]{0xFF60FFB0, 0xFFB070F0}, Kind.GLYPH, true);
        }
        if (after < 0.3F) book(g, x, by + (y - by) * (after / 0.3F), bp * (1 - after / 0.3F * 0.5F), 0);
    }

    // the table sinks underwater (a blue-green tint, bubbles, light rays); the Guardian's eye opens over the spot and its
    // laser charges, then the treasure bursts out: gold coins, nuggets and blocks of gold
    private void entryTrove(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, long hit, boolean landed, float after, float before, int W, int H, float dt, float p) {
        if (this.once("sound")) {
            sound(SoundEvents.AMBIENT_UNDERWATER_ENTER, 1.0F, 0.9F);
            sound(SoundEvents.GUARDIAN_AMBIENT, 0.8F, 0.8F);
        }
        float sea = landed ? Math.max(0, 1 - after * 1.2F) : before;
        g.fill(0, 0, W, H, alpha(0x0A3A48, 0.45F * sea));
        for (int k = 0; k < 4; k++) {
            float rx = W * (0.15F + k * 0.24F) + (float) Math.sin(e / 600.0 + k) * 20;
            g.fillGradient((int) rx - 10, 0, (int) rx + 10, H, alpha(0xB0F0FF, 0.10F * sea), 0x00B0F0FF);
        }
        if (chance(80 * sea, dt)) this.add(Kind.DOT, rnd() * W, H + 4, (rnd() - 0.5F) * 10, -60 - rnd() * 60, 2.5F, 1 + rnd() * 2, 0xC0D8F8FF, 0, true);
        if (!landed) {
            // the eye, opening over the spot, its laser charging (thin, then thick and bright)
            float ex = x, ey = y - h * 1.1F;
            float open = Math.min(1, e / 300F);
            PackScreen.glow(g, ex, ey, w * 1.6F, w, alpha(0x60FFE0, 0.4F * open));
            eye(g, ex, ey, Math.max(6, w * 0.35F), open, 0xFFE8A040);
            if (e > 300) {
                float charge = (e - 300) / (float) (hit - 300);
                if (this.once("laser")) sound(SoundEvents.GUARDIAN_ATTACK, 1.0F, 0.7F);
                line(g, ex, ey, x, y, Math.max(1, (int) (charge * 4)), alpha(charge > 0.85F ? 0xFFFFFF : 0x80FFF0, 0.4F + 0.6F * charge));
                if (chance(40, dt)) this.add(Kind.STAR, x + (rnd() - 0.5F) * w, y + (rnd() - 0.5F) * h, 0, 0, 0.3F, 2, 0xFF80FFF0, 0, true);
            }
            return;
        }
        if (this.once("land")) {
            this.host.flash(0xFFE8A0);
            this.host.shake(9);
            sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.4F, 1.0F);
            sound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.7F, 0.8F);
            sound(SoundEvents.CHEST_OPEN, 0.8F, 0.8F);
            this.fountain(x, y, 34, 330, 520, Math.max(3, p * 2.2F), new int[]{0xFFFFD84A}, Kind.COIN);
            this.fountain(x, y, 30, 300, 480, Math.max(2, p * 1.4F), new int[]{0xFFFFD84A}, Kind.NUGGET);
            this.fountain(x, y, 10, 260, 560, Math.max(4, p * 3), new int[]{0xFFFFD84A, 0xFFE8B030}, Kind.CHUNK);
            this.burst(x, y, 40, 200, -30, 2, new int[]{0xC0D8F8FF}, Kind.DOT, true);
        }
        if (after < 0.5F) {
            float f = after / 0.5F;
            ring(g, x, y, 10 + f * W * 0.3F, alpha(0xFFD84A, 1 - f), 70, 3);
            ring(g, x, y, 6 + f * W * 0.2F, alpha(0x60FFE0, 1 - f), 50, 2);
        }
    }

    // a plain chest's creak in the dark; green eyes open over the spot; then it lunges down, jaws first, splinters and
    // planks flying, and a green-gold vortex swirls where it bit
    private void entryMimic(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, boolean landed, float after, float before, int W, int H, float dt) {
        if (this.once("sound")) {
            sound(SoundEvents.CHEST_OPEN, 1.0F, 0.6F);
            sound(SoundEvents.CHEST_CLOSE, 0.8F, 0.5F);
        }
        float shade = landed ? Math.max(0, 1 - after * 1.3F) : before;
        g.fill(0, 0, W, H, alpha(0x061006, 0.5F * shade));
        if (!landed) {
            float open = Math.min(1, e / 260F);
            float ey = y - h * 0.9F;
            flare(g, x - w * 0.22F, ey, 4 + w * 0.25F * open, open, 0x70FF60);
            flare(g, x + w * 0.22F, ey, 4 + w * 0.25F * open, open, 0x70FF60);
            if (e > 350 && this.once("growl")) sound(SoundEvents.RAVAGER_ROAR, 0.5F, 1.4F);
            return;
        }
        if (this.once("land")) {
            this.host.shake(12);
            this.host.flash(0x70FF60);
            sound(SoundEvents.CHEST_CLOSE, 1.0F, 0.5F);
            sound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 0.9F, 0.8F);
            sound(SoundEvents.PLAYER_BURP, 0.8F, 0.6F);
            this.burst(x, y, 44, 260, 420, 3, new int[]{0xFFB07840, 0xFF8A5C34, 0xFFD0A060}, Kind.CHUNK, true);
            this.burst(x, y, 20, 160, -20, 2, new int[]{0xFF70FF60, 0xFFFFD860}, Kind.STAR, true);
        }
        if (after < 0.6F) {
            float f = after / 0.6F;
            for (int k = 0; k < 4; k++) {
                double a0 = f * 6 + k * Math.PI / 2;
                float r = w * (0.2F + f * 0.8F);
                line(g, x, y, x + (float) Math.cos(a0) * r, y + (float) Math.sin(a0) * r, 2, alpha(k % 2 == 0 ? 0x70FF60 : 0xFFD860, 1 - f));
            }
            ring(g, x, y, 8 + f * W * 0.25F, alpha(0x70FF60, 1 - f), 60, 3);
        }
    }

    // the ground shakes; roots burst up through the table round the spot; the Oak heaves itself up out of it in a storm
    // of leaves and splinters, its green eyes lighting
    private void entryOak(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, boolean landed, float after, float before, int W, int H, float dt) {
        if (this.once("sound")) {
            sound(SoundEvents.ROOTED_DIRT_BREAK, 0.6F, 1.0F);
            sound(SoundEvents.WOOD_BREAK, 0.5F, 1.0F);
        }
        float shade = landed ? Math.max(0, 1 - after * 1.3F) : before;
        g.fill(0, 0, W, H, alpha(0x0C1808, 0.4F * shade));
        // the roots: thick, twisting out over the table from under the spot
        float grow = landed ? Math.max(0, 1 - Math.max(0, after - 0.5F) * 2) : before;
        Random r = new Random(4711);
        for (int k = 0; k < 9; k++) {
            double ang = Math.PI * (k / 8.0) + (r.nextFloat() - 0.5F) * 0.3F;
            float len = W * (0.12F + r.nextFloat() * 0.14F) * grow;
            float ex = x + (float) Math.cos(ang) * len * 1.6F, ey = y + h / 2 + (float) Math.sin(ang) * len * 0.35F;
            tendril(g, x + (r.nextFloat() - 0.5F) * w * 0.5F, y + h / 2, ex, ey, 6, k, 0xF04A3018);
            tendril(g, x + (r.nextFloat() - 0.5F) * w * 0.5F, y + h / 2, ex, ey, 2, k, 0xF07A5232);
        }
        if (!landed) {
            if (chance(30, dt)) this.add(Kind.CHUNK, x + (rnd() - 0.5F) * w * 2, y + h / 2, (rnd() - 0.5F) * 60, -80 - rnd() * 60, 0.8F, 2, rnd() < 0.5F ? 0xFF7A5232 : 0xFF5D9E3A, 300, true);
            if ((e / 120) % 2 == 0 && this.once("rumble" + e / 240)) this.host.shake(3);
            return;
        }
        if (this.once("land")) {
            this.host.shake(15);
            sound(SoundEvents.WOOD_BREAK, 0.4F, 1.0F);
            sound(SoundEvents.RAVAGER_ROAR, 0.6F, 0.6F);
            sound(SoundEvents.AZALEA_LEAVES_BREAK, 0.8F, 1.0F);
            int[] leaves = {0xFF5DA03A, 0xFF7AC048, 0xFF3E7A28, 0xFFC8B040};
            this.fountain(x, y - h * 0.3F, 50, 260, 80, 1, leaves, Kind.LEAF);
            this.burst(x, y + h / 2, 40, 240, 420, 3, new int[]{0xFF8A5C34, 0xFF6A4424, 0xFFB08050}, Kind.CHUNK, true);
            this.burst(x, y + h / 2, 16, 90, -15, 6, new int[]{0x90706048, 0x80908060}, Kind.SMOKE, true);
        }
        cracks(g, x, y + h / 2, w * 1.8F, Math.min(1, after * 6), alpha(0x1A1008, 0.8F * Math.max(0, 1 - after)), 0x40FF60, 0.5F * Math.max(0, 1 - after * 2), 808);
        float fl = after < 0.5F ? 1 - after * 2 : 0;
        float[] e1 = onArt(x, y, w, h, 0.39F, 0.32F), e2 = onArt(x, y, w, h, 0.48F, 0.31F);
        flare(g, e1[0], e1[1], w * 0.7F * fl + 2, fl, 0x40FF60);
        flare(g, e2[0], e2[1], w * 0.7F * fl + 2, fl, 0x40FF60);
        if (after < 0.5F) floorRing(g, x, y + h / 2, 10 + after * 2 * W * 0.35F, alpha(0x8A5C34, 1 - after * 2), 80, 3);
    }

    // the lights go out; two white eyes in the dark; the screen glitches
    private void entryHerobrine(GuiGraphicsExtractor g, long e, int W, int H) {
        if (this.once("sound")) {
            sound(SoundEvents.AMBIENT_CAVE.value(), 1.0F, 0.9F);
            sound(SoundEvents.BEACON_DEACTIVATE, 0.5F, 0.6F);
        }
        float dark = Math.min(1, e / 250F) * Math.max(0, 1 - Math.max(0, e - 1150) / 400F);
        g.fill(0, 0, W, H, alpha(0x000000, 0.8F * dark));
        if (e <= 250) return;
        int ex = W / 2, ey = H / 2 - 10, s = Math.max(4, H / 55);
        boolean blink = (e / 90) % 11 == 0;
        Random r = new Random(e / 60);
        int jit = r.nextInt(10) == 0 ? (r.nextInt(9) - 4) : 0;
        if (!blink) {
            for (int k = -1; k <= 1; k += 2) {
                int off = k * 2 + jit;
                g.fill(ex - s * 5 + off, ey, ex - s + off, ey + s, alpha(k < 0 ? 0xFF2040 : 0x20E0FF, 0.5F * dark));
                g.fill(ex + s + off, ey, ex + s * 5 + off, ey + s, alpha(k < 0 ? 0xFF2040 : 0x20E0FF, 0.5F * dark));
            }
            g.fill(ex - s * 5 + jit, ey, ex - s + jit, ey + s, alpha(0xFFFFFF, dark));
            g.fill(ex + s + jit, ey, ex + s * 5 + jit, ey + s, alpha(0xFFFFFF, dark));
            PackScreen.glow(g, ex, ey, s * 16, s * 7, alpha(0xC0E8FF, 0.45F * dark));
        }
        for (int k = 0; k < 6; k++) {
            int by = r.nextInt(H), bh = 1 + r.nextInt(4);
            g.fill(0, by, W, by + bh, alpha(r.nextBoolean() ? 0xFFFFFF : 0x000000, 0.15F * dark));
        }
        for (int k = 0; k < 18; k++) {
            int sx = r.nextInt(W), sy = r.nextInt(H);
            g.fill(sx, sy, sx + 4 + r.nextInt(30), sy + 1, alpha(0xFFFFFF, 0.22F * dark));
        }
    }

    // night falls: stars, the moon rising; then all along the dark, eyes open: creepers', spiders', skeletons'
    private void entryNight(GuiGraphicsExtractor g, long e, int W, int H, long now) {
        if (this.once("sound")) {
            sound(SoundEvents.AMBIENT_CAVE.value(), 0.8F, 0.7F);
            sound(SoundEvents.PHANTOM_AMBIENT, 0.8F, 0.6F);
        }
        float dark = Math.min(1, e / 400F) * Math.max(0, 1 - Math.max(0, e - 1250) / 350F);
        g.fill(0, 0, W, H, alpha(0x060A28, 0.78F * dark));
        Random r = new Random(77);
        for (int k = 0; k < 60; k++) {
            int sx = r.nextInt(W), sy = r.nextInt(H * 2 / 3);
            float tw = 0.5F + 0.5F * (float) Math.sin(now / 200.0 + k);
            int sz = k % 6 == 0 ? 2 : 1;
            g.fill(sx, sy, sx + sz, sy + sz, alpha(0xFFFFFF, dark * tw));
        }
        float mr = Math.max(8, H / 22F), mx = W * 0.8F, my = H * 0.2F + (1 - Math.min(1, e / 600F)) * H * 0.3F;
        PackScreen.glow(g, mx, my, mr * 6, mr * 6, alpha(0xC8D0FF, 0.35F * dark));
        g.fill((int) (mx - mr), (int) (my - mr), (int) (mx + mr), (int) (my + mr), alpha(0xF0F0FF, dark));
        g.fill((int) (mx - mr * 0.5F), (int) (my - mr * 0.4F), (int) (mx - mr * 0.1F), (int) my, alpha(0xC8C8E0, dark));
        g.fill((int) (mx + mr * 0.2F), (int) (my + mr * 0.2F), (int) (mx + mr * 0.5F), (int) (my + mr * 0.5F), alpha(0xC8C8E0, dark));
        Random er = new Random(5150);
        int s = Math.max(2, H / 140);
        for (int k = 0; k < 16; k++) {
            float ex = W * (0.06F + er.nextFloat() * 0.88F), ey = H * (0.35F + er.nextFloat() * 0.5F);
            int kind = er.nextInt(3);
            long at = 400 + k * 45L;
            if (e < at) continue;
            if (k > 3 && this.once("groan" + kind)) {
                sound(kind == 0 ? SoundEvents.CREEPER_PRIMED : kind == 1 ? SoundEvents.SPIDER_AMBIENT : SoundEvents.SKELETON_AMBIENT, 0.8F, 0.5F);
            }
            float a = Math.min(1, (e - at) / 150F) * dark;
            if (((now / 100) + k * 7) % 31 == 0) continue;
            switch (kind) {
                case 0 -> {
                    g.fill((int) ex - s * 3, (int) ey, (int) ex - s, (int) ey + s * 2, alpha(0x40FF40, a));
                    g.fill((int) ex + s, (int) ey, (int) ex + s * 3, (int) ey + s * 2, alpha(0x40FF40, a));
                }
                case 1 -> {
                    for (int q = 0; q < 4; q++) g.fill((int) ex - s * 4 + q * s * 2, (int) ey + (q % 2) * s, (int) ex - s * 3 + q * s * 2, (int) ey + (q % 2) * s + s, alpha(0xFF2020, a));
                }
                default -> {
                    g.fill((int) ex - s * 3, (int) ey, (int) ex - s, (int) ey + s, alpha(0xF0F0F0, a));
                    g.fill((int) ex + s, (int) ey, (int) ex + s * 3, (int) ey + s, alpha(0xF0F0F0, a));
                }
            }
        }
    }

    // a thunderstorm: driving rain, lightning flickering across the sky
    private void entryStorm(GuiGraphicsExtractor g, long e, int W, int H, float dt) {
        if (this.once("sound")) {
            sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 1.0F, 0.6F);
            sound(SoundEvents.WEATHER_RAIN, 0.8F, 0.9F);
        }
        float dark = Math.min(1, e / 250F) * Math.max(0, 1 - Math.max(0, e - 1250) / 350F);
        g.fill(0, 0, W, H, alpha(0x080A14, 0.6F * dark));
        if (chance(300 * dark, dt)) {
            P q = this.add(Kind.DROP, rnd() * W * 1.2F, -4, -60, 420, 0.8F, 4, 0x8090A8D0, 0, true);
            if (q != null) q.drag = 0;
        }
        if (e > 250 && (e / 70) % 5 < 2 && e < 1300) {
            long seed = e / 140;
            Random r = new Random(seed);
            float bx = W * (0.15F + r.nextFloat() * 0.7F);
            bolt(g, bx, -10, bx + (r.nextFloat() - 0.5F) * 80, H * (0.25F + r.nextFloat() * 0.35F), seed, 0x9080A0FF, 0xFFFFFFFF, 2);
            if (this.once("bolt" + seed)) {
                this.host.flash(0xD0D8FF);
                if (seed % 2 == 0) sound(SoundEvents.SKELETON_HORSE_AMBIENT, 0.8F, 0.6F);
            }
        }
    }

    // the edges of the screen tear: black tendrils reach in from every side, pink petals whirling, a red maw flashing
    private void entrySnatch(GuiGraphicsExtractor g, float x, float y, long e, long hit, boolean landed, float after, float before, int W, int H, long now, float dt) {
        if (this.once("sound")) {
            sound(SoundEvents.ENDERMAN_STARE, 1.0F, 0.6F);
            sound(SoundEvents.ENDERMAN_SCREAM, 0.6F, 0.4F);
        }
        float dark = landed ? Math.max(0, 1 - after * 1.3F) : before;
        g.fill(0, 0, W, H, alpha(0x10001A, 0.45F * dark));
        float reach = Math.min(1, e / (float) hit) * (landed ? Math.max(0, 1 - after * 1.6F) : 1);
        Random r = new Random(8);
        for (int k = 0; k < 10; k++) {
            float sx, sy;
            switch (k % 4) {
                case 0 -> {
                    sx = r.nextFloat() * W;
                    sy = -4;
                }
                case 1 -> {
                    sx = W + 4;
                    sy = r.nextFloat() * H;
                }
                case 2 -> {
                    sx = r.nextFloat() * W;
                    sy = H + 4;
                }
                default -> {
                    sx = -4;
                    sy = r.nextFloat() * H;
                }
            }
            if (reach > 0.02F) tendril(g, sx, sy, sx + (x - sx) * 0.55F * reach, sy + (y - sy) * 0.55F * reach, 6, now / 200F + k, 0xF0080410);
        }
        if (chance(60 * dark, dt)) {
            P q = this.add(Kind.PETAL, rnd() * W, -4, 0, 40 + rnd() * 30, 2.0F, 1, rnd() < 0.6F ? 0xFFFF80B0 : 0xFFFFC0D8, 0, true);
            if (q != null) q.drag = 0;
        }
        if (landed && after < 0.25F) {
            float f = after / 0.25F;
            float mw = W * 0.2F, mh = H * 0.08F * (float) Math.sin(f * Math.PI);
            disk(g, W / 2F, H / 2F, mw, mh, alpha(0x000000, 0.9F));
            disk(g, W / 2F, H / 2F, mw * 0.85F, mh * 0.7F, alpha(0xE02040, 0.9F));
            if (this.once("maw")) this.host.shake(7);
        }
    }

    // ── its powers and attacks ──

    // its own lead-in (ms before what it does shows), or -1 to keep the plain one. Its own show replaces the plain shot.
    static long ownLead(TradingCard c, int fx, boolean attack) {
        if (attack) return -1;
        return switch (c) {
            case CHARGED_CREEPER -> fx == FX_BOOM ? 1050 : -1;
            case THE_WITHER -> fx == FX_BOOM ? 760 : -1;
            case ENDER_DRAGON -> fx == FX_BREATH ? 850 : -1;
            case SKELETON_TRAP -> fx == FX_FIRE ? 480 : -1;
            case WEEPING_SHRINE -> fx == FX_FLOOD ? 900 : fx == FX_HEAL ? 650 : -1;
            case STEVE -> fx == FX_RAID ? 650 : -1;
            case HEROBRINE -> fx == FX_VOID ? 850 : -1;
            case ENDER_SNATCH -> fx == FX_VOID ? 750 : -1;
            case LLAMA_CARAVAN -> fx == FX_ARROW ? 600 : -1;
            case BUSY_BEE -> fx == FX_ARROW ? 500 : fx == FX_HEAL ? 650 : -1;
            case UNDYING_CAPTAIN -> fx == FX_RAID ? 650 : -1;
            case CURSED_TOME -> fx == FX_CURSE ? 700 : -1;
            case GENTLE_ENDERMAN -> fx == FX_DRAW ? 600 : -1;
            case MOUNTAIN_GOAT, HOME_SWEET_HOME -> fx == FX_HEAL ? 650 : -1;
            case PIGBAT -> fx == FX_BUFF ? 500 : -1;
            case FIREBALL -> fx == FX_FIRE ? 720 : -1;
            case GHAST_MOTHER -> fx == FX_FIRE ? 620 : -1;
            case VOLCANO -> fx == FX_BOOM ? 680 : -1;
            case WARDENS_HEARTBEAT -> fx == FX_CURSE ? 950 : -1;
            case RAID_CAPTAIN -> fx == FX_BUFF ? 650 : -1;
            case HAWKEYE_WITHER -> fx == FX_CURSE ? 760 : -1;
            case LOST_MINER, ENDLESS_MINECART -> fx == FX_DRAW ? 650 : -1;
            case TRAPPED_CHEST -> fx == FX_BUFF ? 720 : -1;
            case GUARDIANS_TROVE -> fx == FX_BUFF ? 760 : -1;
            default -> -1;
        };
    }

    static boolean replaces(TradingCard c, int fx, boolean attack) {
        return ownLead(c, fx, attack) >= 0;
    }

    // its sound as its step starts (false: the plain one plays)
    boolean startSound(TradingCard c, int fx, boolean attack) {
        if (!replaces(c, fx, attack)) return false;
        switch (c) {
            case CHARGED_CREEPER -> sound(SoundEvents.CREEPER_PRIMED, 0.9F, 1.0F);
            case THE_WITHER -> sound(SoundEvents.WITHER_SHOOT, 0.9F, 0.7F);
            case ENDER_DRAGON -> sound(SoundEvents.ENDER_DRAGON_GROWL, 1.1F, 0.7F);
            case SKELETON_TRAP -> sound(SoundEvents.SKELETON_HORSE_AMBIENT, 1.0F, 0.6F);
            case WEEPING_SHRINE -> sound(fx == FX_FLOOD ? SoundEvents.GENERIC_SPLASH : SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, 0.9F);
            case STEVE -> sound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F, 0.8F);
            case HEROBRINE -> sound(SoundEvents.AMBIENT_CAVE.value(), 1.2F, 0.8F);
            case ENDER_SNATCH -> sound(SoundEvents.ENDERMAN_STARE, 1.2F, 0.6F);
            case LLAMA_CARAVAN -> sound(SoundEvents.LLAMA_SPIT, 1.0F, 1.0F);
            case BUSY_BEE -> sound(fx == FX_ARROW ? SoundEvents.BEE_STING : SoundEvents.BEE_POLLINATE, 1.0F, 0.9F);
            case UNDYING_CAPTAIN -> sound(SoundEvents.TOTEM_USE, 1.3F, 0.5F);
            case CURSED_TOME -> sound(SoundEvents.ENCHANTMENT_TABLE_USE, 0.6F, 0.9F);
            case GENTLE_ENDERMAN -> sound(SoundEvents.ENDERMAN_TELEPORT, 1.3F, 0.5F);
            case MOUNTAIN_GOAT -> sound(SoundEvents.GOAT_AMBIENT, 1.0F, 0.8F);
            case HOME_SWEET_HOME -> sound(SoundEvents.CAMPFIRE_CRACKLE, 1.0F, 1.0F);
            case PIGBAT -> sound(SoundEvents.BAT_TAKEOFF, 1.2F, 0.8F);
            case FIREBALL -> sound(SoundEvents.GHAST_SHOOT, 0.8F, 1.0F);
            case GHAST_MOTHER -> sound(SoundEvents.GHAST_WARN, 0.6F, 1.0F);
            case VOLCANO -> sound(SoundEvents.LAVA_POP, 0.6F, 1.0F);
            case WARDENS_HEARTBEAT -> sound(SoundEvents.WARDEN_HEARTBEAT, 0.8F, 1.2F);
            case RAID_CAPTAIN -> sound(SoundEvents.PILLAGER_AMBIENT, 0.8F, 1.0F);
            case HAWKEYE_WITHER -> sound(SoundEvents.WITHER_SKELETON_AMBIENT, 0.7F, 1.0F);
            case LOST_MINER -> sound(SoundEvents.STONE_BREAK, 0.8F, 1.0F);
            case ENDLESS_MINECART -> sound(SoundEvents.MINECART_RIDING, 1.2F, 0.8F);
            case TRAPPED_CHEST -> sound(SoundEvents.CHEST_OPEN, 0.5F, 1.0F);
            case GUARDIANS_TROVE -> sound(SoundEvents.GUARDIAN_AMBIENT, 0.7F, 1.0F);
            default -> {
                return false;
            }
        }
        return true;
    }

    // An Epic using its power or attacking (side: whose; src: where from; targets: where it lands). ms: into the step;
    // lead: when it lands.
    void use(GuiGraphicsExtractor g, TradingCard c, int fx, int side, boolean attack, float[] src, List<float[]> targets, long ms, long lead, long dur, long now,
             float dt, float tw, float th) {
        int W = this.host.width(), H = this.host.height();
        float t = lead <= 0 ? 1 : Math.min(1, ms / (float) lead);
        boolean hit = ms >= lead;
        float after = hit ? (ms - lead) / (float) Math.max(1, dur - lead) : 0;
        if (attack) {
            this.attack(g, c, src, targets, hit, after, now, dt, tw, th);
            return;
        }
        switch (c) {
            case CHARGED_CREEPER -> {
                if (fx == FX_BOOM) this.useCreeperBoom(g, src, targets, ms, lead, t, hit, now, dt, tw, th, W, H);
                else this.plain(g, c, src, targets, ms, lead, dur, t, hit, now, dt, tw, th);
            }
            case THE_WITHER -> {
                if (fx == FX_BOOM) this.useWitherSkulls(g, src, targets, ms, lead, t, hit, dt, tw, W, H);
                else this.plain(g, c, src, targets, ms, lead, dur, t, hit, now, dt, tw, th);
            }
            case ENDER_DRAGON -> {
                if (fx == FX_BREATH) this.useBreath(g, src, targets, ms, lead, t, hit, dt, tw, th, W, H);
                else this.plain(g, c, src, targets, ms, lead, dur, t, hit, now, dt, tw, th);
            }
            case SKELETON_TRAP -> {
                g.fill(0, 0, W, H, alpha(0x080A14, 0.45F * (!hit ? t : Math.max(0, 1 - (ms - lead) / 500F))));
                if (hit && ms < lead + 380 && ((ms / 50) % 3 != 2)) {
                    int k = 0;
                    for (float[] at : targets) bolt(g, at[0] + (rnd() - 0.5F) * 4, -10, at[0], at[1], ms / 60 + (k++) * 5L, 0xA080A0FF, 0xFFFFFFFF, 3);
                }
                if (hit && this.once("hit")) {
                    this.host.flash(0xE0E8FF);
                    this.host.shake(10);
                    sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 1.1F, 0.7F);
                    sound(SoundEvents.LIGHTNING_BOLT_IMPACT, 1.0F, 0.9F);
                    for (float[] at : targets) this.burst(at[0], at[1], 40, 240, 0, 3, colors(c), Kind.STAR, true);
                }
            }
            case WEEPING_SHRINE -> {
                if (fx == FX_FLOOD) this.useFlood(g, src, targets, ms, lead, hit, dt, tw, th, W);
                else if (fx == FX_HEAL) this.useTears(g, src, targets, t, hit, dt);
                else this.plain(g, c, src, targets, ms, lead, dur, t, hit, now, dt, tw, th);
            }
            case STEVE -> {
                if (fx == FX_RAID) this.usePickaxe(g, src, targets, ms, lead, t, hit, tw);
                else this.plain(g, c, src, targets, ms, lead, dur, t, hit, now, dt, tw, th);
            }
            case HEROBRINE -> this.useErase(g, targets, ms, lead, t, hit, tw, th, W, H);
            case ENDER_SNATCH -> this.useSnatch(g, src, targets, ms, lead, t, hit, now);
            case LLAMA_CARAVAN -> {
                if (fx == FX_ARROW) this.useSpit(g, src, targets, ms, lead, t, hit, dt);
                else this.plain(g, c, src, targets, ms, lead, dur, t, hit, now, dt, tw, th);
            }
            case BUSY_BEE -> {
                if (fx == FX_ARROW) this.useSting(g, src, targets, ms, lead, t, hit, dt, tw);
                else if (fx == FX_HEAL) this.useHoney(g, src, targets, t, hit, now, dt);
                else this.plain(g, c, src, targets, ms, lead, dur, t, hit, now, dt, tw, th);
            }
            case UNDYING_CAPTAIN -> {
                if (fx == FX_RAID) this.useTotemBack(g, side, src, ms, lead, t, hit, tw, W, H);
                else this.plain(g, c, src, targets, ms, lead, dur, t, hit, now, dt, tw, th);
            }
            case CURSED_TOME -> this.useCurse(g, src, targets, ms, lead, t, hit, now, tw, th);
            case GENTLE_ENDERMAN -> {
                if (fx == FX_DRAW) this.useGift(side, src, t, hit, tw, g);
                else this.plain(g, c, src, targets, ms, lead, dur, t, hit, now, dt, tw, th);
            }
            case MOUNTAIN_GOAT, HOME_SWEET_HOME -> {
                if (fx == FX_HEAL) this.useHearts(c, src, targets, ms, lead, t, hit, dt);
                else this.plain(g, c, src, targets, ms, lead, dur, t, hit, now, dt, tw, th);
            }
            case PIGBAT -> {
                if (fx == FX_BUFF) this.useGoldRush(side, src, ms, dt, tw);
                else this.plain(g, c, src, targets, ms, lead, dur, t, hit, now, dt, tw, th);
            }
            case GHAST_MOTHER -> {
                if (fx == FX_FIRE) this.useGhastTear(g, src, targets, ms, lead, t, hit, now, dt, tw, th);
                else this.plain(g, c, src, targets, ms, lead, dur, t, hit, now, dt, tw, th);
            }
            case VOLCANO -> {
                if (fx == FX_BOOM) this.useEruption(g, src, targets, ms, lead, t, hit, now, dt, tw, th, W, H);
                else this.plain(g, c, src, targets, ms, lead, dur, t, hit, now, dt, tw, th);
            }
            case WARDENS_HEARTBEAT -> {
                if (fx == FX_CURSE) this.useHeartbeat(g, src, targets, ms, lead, t, hit, now, dt, tw, th, W, H);
                else this.plain(g, c, src, targets, ms, lead, dur, t, hit, now, dt, tw, th);
            }
            case RAID_CAPTAIN -> {
                if (fx == FX_BUFF) this.useWarHorn(g, src, targets, ms, lead, t, hit, now, dt, tw, th);
                else this.plain(g, c, src, targets, ms, lead, dur, t, hit, now, dt, tw, th);
            }
            case HAWKEYE_WITHER -> {
                if (fx == FX_CURSE) this.useWitherArrow(g, src, targets, ms, lead, t, hit, now, dt, tw, th);
                else this.plain(g, c, src, targets, ms, lead, dur, t, hit, now, dt, tw, th);
            }
            case LOST_MINER -> {
                if (fx == FX_DRAW) this.useDig(g, src, ms, lead, t, hit, now, dt, tw, th);
                else this.plain(g, c, src, targets, ms, lead, dur, t, hit, now, dt, tw, th);
            }
            case ENDLESS_MINECART -> {
                if (fx == FX_DRAW) this.useCartRun(g, src, ms, lead, t, hit, dt, th, W);
                else this.plain(g, c, src, targets, ms, lead, dur, t, hit, now, dt, tw, th);
            }
            case FIREBALL -> {
                if (fx == FX_FIRE) this.useFireball(g, src, targets, ms, lead, t, hit, now, dt, tw, th, W, H);
                else this.plain(g, c, src, targets, ms, lead, dur, t, hit, now, dt, tw, th);
            }
            case TRAPPED_CHEST -> {
                if (fx == FX_BUFF) this.useGulp(g, src, ms, lead, t, hit, now, dt, tw, th, W, H);
                else this.plain(g, c, src, targets, ms, lead, dur, t, hit, now, dt, tw, th);
            }
            case GUARDIANS_TROVE -> {
                if (fx == FX_BUFF) this.useHoard(g, side, src, ms, lead, t, hit, now, dt, tw, th, W, H);
                else this.plain(g, c, src, targets, ms, lead, dur, t, hit, now, dt, tw, th);
            }
            default -> this.plain(g, c, src, targets, ms, lead, dur, t, hit, now, dt, tw, th);
        }
    }

    // attacking: the plain lunge, and at the hit its own blow
    private void attack(GuiGraphicsExtractor g, TradingCard c, float[] src, List<float[]> targets, boolean hit, float after, long now, float dt, float tw, float th) {
        float[] at = targets.isEmpty() ? src : targets.getFirst();
        if (!hit) {
            switch (c) {
                case BRAWLER -> {
                    float[] e1 = onArt(src[0], src[1], tw, th, 0.43F, 0.07F), e2 = onArt(src[0], src[1], tw, th, 0.56F, 0.07F);
                    flare(g, e1[0], e1[1], tw * 0.4F, 0.9F, 0xFFFFFF);
                    flare(g, e2[0], e2[1], tw * 0.4F, 0.9F, 0xFFFFFF);
                }
                case RAGING_CHARLES -> {
                    // seeing red: a red glow off him, his axe crackling
                    PackScreen.glow(g, src[0], src[1], tw, th * 0.8F, 0x50FF3020);
                    float[] ax = onArt(src[0], src[1], tw, th, 0.22F, 0.12F);
                    if (chance(25, dt)) bolt(g, ax[0], ax[1], ax[0] + (rnd() - 0.5F) * 30, ax[1] + (rnd() - 0.5F) * 30, now / 40, 0x9060D0FF, 0xFFE0FFFF, 1);
                    if (chance(20, dt)) this.add(Kind.DOT, src[0] + (rnd() - 0.5F) * tw, src[1] + th * 0.4F, 0, -40, 0.6F, 1.5F, 0xFFFF6020, 0, true);
                }
                case RAID_CAPTAIN -> {
                    // the war cry: a red glow, embers, his banner up behind him
                    PackScreen.glow(g, src[0], src[1], tw, th * 0.8F, 0x50FF4020);
                    banner(g, src[0] - tw * 0.5F, src[1] + th * 0.5F, Math.max(1, tw / 30), now / 120F, 220);
                    if (chance(20, dt)) this.add(Kind.DOT, src[0] + (rnd() - 0.5F) * tw, src[1] + th * 0.4F, 0, -40, 0.6F, 1.5F, 0xFFFF6020, 0, true);
                }
                case HAWKEYE_WITHER -> {
                    // drawing a bead on it: the bow pulled back, a thin violet line to the target
                    double a = Math.atan2(at[1] - src[1], at[0] - src[0]);
                    bow(g, src[0], src[1], a, th * 0.45F, 1, 255);
                    line(g, src[0], src[1], at[0], at[1], 1, 0x60C070FF);
                    flare(g, src[0], src[1], tw * 0.5F, 1, 0xB050FF);
                }
                case TRAPPED_CHEST -> {
                    float[] e1 = onArt(src[0], src[1], tw, th, 0.34F, 0.27F), e2 = onArt(src[0], src[1], tw, th, 0.58F, 0.27F);
                    flare(g, e1[0], e1[1], tw * 0.45F, 0.9F, 0x70FF60);
                    flare(g, e2[0], e2[1], tw * 0.45F, 0.9F, 0x70FF60);
                }
                case GUARDIANS_TROVE -> {
                    // the Guardian's laser locking on, thin and then searing
                    float[] ey = onArt(src[0], src[1], tw, th, 0.40F, 0.39F);
                    float ch = (now % 1000) / 1000F;
                    line(g, ey[0], ey[1], at[0], at[1], 1 + (int) (ch * 3), alpha(0x80FFF0, 0.5F + 0.4F * ch));
                    flare(g, ey[0], ey[1], tw * 0.5F, 1, 0x60FFE0);
                }
                case UNBROKEN_OAK -> {
                    if (chance(25, dt)) {
                        P q = this.add(Kind.LEAF, src[0] + (rnd() - 0.5F) * tw, src[1] - th * 0.4F, (rnd() - 0.5F) * 20, 10, 1.2F, 1, rnd() < 0.5F ? 0xFF5DA03A : 0xFF7AC048, 0, true);
                        if (q != null) q.drag = 0;
                    }
                }
                case CHARGED_CREEPER -> {
                    if (chance(20, dt)) bolt(g, src[0], src[1], src[0] + (rnd() - 0.5F) * 60, src[1] + (rnd() - 0.5F) * 60, now / 40, 0x9060B0FF, 0xFFFFFFFF, 1);
                }
                default -> {
                }
            }
            return;
        }
        if (after < 0.4F) {
            float f = after / 0.4F;
            switch (c) {
                case BRAWLER -> {
                    starburst(g, at[0], at[1], tw * (0.8F + f * 0.6F), 14, alpha(0xFFE040, 1 - f), 3);
                    starburst(g, at[0], at[1], tw * (0.6F + f * 0.4F), 10, alpha(0xFFFFFF, 1 - f), 8);
                }
                case OLD_CREEPER -> {
                    skull(g, at[0], at[1] - th * 0.6F - f * 10, (int) Math.max(6, tw * 0.3F), false, (int) (255 * (1 - f)));
                    ring(g, at[0], at[1], 8 + f * tw, alpha(0x60E060, 1 - f), 30, 2);
                }
                case RAGING_CHARLES -> {
                    // a huge diamond-axe cleave, top left to bottom right, blue-white and burning at the edge
                    float len = tw * (1.0F + f * 0.4F);
                    for (int k = -2; k <= 2; k++) {
                        float o = k * 2.5F;
                        line(g, at[0] - len * 0.6F + o, at[1] - len * 0.6F - o, at[0] + len * 0.6F + o, at[1] + len * 0.6F - o, k == 0 ? 3 : 1, alpha(k == 0 ? 0xFFFFFF : Math.abs(k) == 1 ? 0x8AE8FF : 0xFF6030, 1 - f));
                    }
                    starburst(g, at[0], at[1], tw * (0.7F + f * 0.6F), 12, alpha(0xFF5030, 1 - f), 6);
                }
                case RAID_CAPTAIN -> {
                    // an axe chop, and a crossbow bolt thudding in a beat behind it
                    float len = tw * (0.9F + f * 0.3F);
                    for (int k = -1; k <= 1; k++) line(g, at[0] + len * 0.5F + k * 2, at[1] - len * 0.6F, at[0] - len * 0.5F + k * 2, at[1] + len * 0.6F, k == 0 ? 3 : 1, alpha(k == 0 ? 0xFFFFFF : 0xB0B0B8, 1 - f));
                    if (f > 0.2F) arrow(g, at[0] + 3, at[1] - 2, -0.5, 12, alpha(0x8A5C34, 1 - f), alpha(0xB0B0B8, 1 - f), alpha(0xE0E0E0, 1 - f));
                    starburst(g, at[0], at[1], tw * (0.6F + f * 0.5F), 12, alpha(0xFF5030, 1 - f), 5);
                }
                case HAWKEYE_WITHER -> {
                    skull(g, at[0], at[1] - th * 0.5F - f * 10, (int) Math.max(6, tw * 0.3F), false, (int) (255 * (1 - f)));
                    ring(g, at[0], at[1], 6 + f * tw, alpha(0xB050FF, 1 - f), 40, 3);
                }
                case TRAPPED_CHEST -> jaws(g, at[0], at[1], tw * 1.2F, f < 0.35F ? 1 - f / 0.35F : 0, (int) (255 * Math.min(1, 2.2F - f * 2.2F)));
                case UNBROKEN_OAK -> {
                    // roots smashing up out of the table round it
                    Random r = new Random(77);
                    float up = f < 0.3F ? f / 0.3F : 1;
                    for (int k = 0; k < 6; k++) {
                        float rx = at[0] + (r.nextFloat() - 0.5F) * tw * 1.4F;
                        tendril(g, rx, at[1] + th * 0.5F, rx + (r.nextFloat() - 0.5F) * tw * 0.4F, at[1] + th * 0.5F - th * (0.5F + r.nextFloat() * 0.6F) * up, 5, k, alpha(0x4A3018, 1 - f * 0.8F));
                        tendril(g, rx, at[1] + th * 0.5F, rx + (r.nextFloat() - 0.5F) * tw * 0.4F, at[1] + th * 0.5F - th * (0.4F + r.nextFloat() * 0.5F) * up, 2, k, alpha(0x7A5232, 1 - f * 0.8F));
                    }
                    floorRing(g, at[0], at[1] + th * 0.5F, 6 + f * tw, alpha(0x8A5C34, 1 - f), 40, 2);
                }
                case GUARDIANS_TROVE -> {
                    float[] ey = onArt(src[0], src[1], tw, th, 0.40F, 0.39F);
                    line(g, ey[0], ey[1], at[0], at[1], Math.max(1, (int) (5 * (1 - f))), alpha(0xFFFFFF, 1 - f));
                    ring(g, at[0], at[1], 8 + f * tw, alpha(0x60FFE0, 1 - f), 36, 3);
                }
                default -> ring(g, at[0], at[1], 8 + f * tw, alpha(colors(c)[0], 1 - f), 36, 3);
            }
        }
        if (!this.once("hit")) return;
        switch (c) {
            case RAID_CAPTAIN -> {
                this.host.shake(11);
                sound(SoundEvents.VINDICATOR_CELEBRATE, 0.9F, 0.9F);
                sound(SoundEvents.CROSSBOW_HIT, 0.8F, 1.0F);
                this.burst(at[0], at[1], 20, 220, 380, 3, new int[]{0xFF8A5C34, 0xFF6A4424, 0xFF7F7F7F}, Kind.CHUNK, true);
                this.burst(at[0], at[1], 16, 180, -40, 2, new int[]{0xFFFF6020, 0xFFFFC040}, Kind.DOT, true);
            }
            case HAWKEYE_WITHER -> {
                this.host.shake(7);
                this.host.flash(0xC090FF);
                sound(SoundEvents.ARROW_HIT, 0.8F, 1.0F);
                sound(SoundEvents.WITHER_SHOOT, 1.4F, 0.5F);
                this.burst(at[0], at[1], 20, 180, 0, 2, new int[]{0xFFB050FF, 0xFFE0B0FF, 0xFF1A1020}, Kind.STAR, true);
                this.burst(at[0], at[1], 6, 60, -30, 4, new int[]{0xA0201028}, Kind.SMOKE, true);
            }
            case RAGING_CHARLES -> {
                this.host.shake(13);
                this.host.flash(0xFFB0A0);
                sound(SoundEvents.PLAYER_ATTACK_CRIT, 0.7F, 1.0F);
                sound(SoundEvents.ANVIL_LAND, 1.6F, 0.4F);
                sound(SoundEvents.VINDICATOR_CELEBRATE, 0.8F, 0.8F);
                this.burst(at[0], at[1], 24, 260, 420, 3, new int[]{0xFF7F7F7F, 0xFF5D9E3A, 0xFF8A5C34, 0xFF6A6A70}, Kind.CHUNK, true);
                this.burst(at[0], at[1], 20, 200, -40, 2, new int[]{0xFFFF6020, 0xFFFFC040}, Kind.DOT, true);
                this.burst(at[0], at[1], 10, 160, 0, 2, new int[]{0xFF8AE8FF, 0xFFFFFFFF}, Kind.STAR, true);
            }
            case TRAPPED_CHEST -> {
                this.host.shake(10);
                sound(SoundEvents.CHEST_CLOSE, 0.6F, 1.0F);
                sound(SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 0.9F, 0.7F);
                this.burst(at[0], at[1], 26, 240, 380, 3, new int[]{0xFFB07840, 0xFF8A5C34, 0xFFD0A060}, Kind.CHUNK, true);
                this.burst(at[0], at[1], 12, 140, 0, 2, new int[]{0xFF70FF60, 0xFFFFD860}, Kind.STAR, true);
            }
            case UNBROKEN_OAK -> {
                this.host.shake(11);
                sound(SoundEvents.ROOTED_DIRT_BREAK, 0.6F, 1.0F);
                sound(SoundEvents.WOOD_BREAK, 0.5F, 1.0F);
                this.fountain(at[0], at[1], 24, 200, 80, 1, new int[]{0xFF5DA03A, 0xFF7AC048, 0xFF3E7A28, 0xFFC8B040}, Kind.LEAF);
                this.burst(at[0], at[1] + th * 0.4F, 20, 200, 420, 3, new int[]{0xFF8A5C34, 0xFF6A4424}, Kind.CHUNK, true);
            }
            case GUARDIANS_TROVE -> {
                this.host.shake(7);
                this.host.flash(0xB0FFF0);
                sound(SoundEvents.GUARDIAN_ATTACK, 1.2F, 1.0F);
                this.burst(at[0], at[1], 24, 200, 0, 2, new int[]{0xFF80FFF0, 0xFFFFFFFF}, Kind.STAR, true);
                this.burst(at[0], at[1], 16, 120, -40, 2, new int[]{0xC0C8F0FF}, Kind.DOT, true);
            }
            case BRAWLER -> {
                this.host.shake(12);
                sound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.6F, 1.0F);
                sound(SoundEvents.ANVIL_LAND, 1.4F, 0.4F);
                this.burst(at[0], at[1], 30, 260, 200, 2, new int[]{0xFFFFFFFF, 0xFFFFE040, 0xFFFF4030}, Kind.STAR, true);
            }
            case OLD_CREEPER -> {
                sound(SoundEvents.CREEPER_HURT, 0.6F, 0.8F);
                this.burst(at[0], at[1], 24, 90, -10, 4, new int[]{0x9060E060, 0x8030A030}, Kind.SMOKE, true);
            }
            case CHARGED_CREEPER -> {
                this.host.shake(6);
                sound(SoundEvents.LIGHTNING_BOLT_IMPACT, 1.5F, 0.5F);
                this.burst(at[0], at[1], 30, 240, 0, 2, colors(c), Kind.STAR, true);
            }
            case ENDER_DRAGON -> {
                this.host.shake(8);
                this.burst(at[0], at[1], 40, 200, 0, 2, colors(c), Kind.DOT, true);
                this.burst(at[0], at[1], 10, 80, -10, 4, new int[]{0xB0B040FF, 0xA0701AA0}, Kind.SMOKE, true);
            }
            case PIGBAT -> {
                this.burst(at[0], at[1], 14, 160, 300, 2, new int[]{0xFFFFD84A}, Kind.NUGGET, true);
                sound(SoundEvents.BAT_HURT, 1.2F, 0.6F);
            }
            case STEVE -> {
                this.burst(at[0], at[1], 16, 180, 380, 3, new int[]{0xFF7A5232, 0xFF5D9E3A, 0xFF7F7F7F}, Kind.CHUNK, true);
                sound(SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 0.8F);
            }
            case MOUNTAIN_GOAT -> {
                this.burst(at[0], at[1], 40, 200, 80, 1, new int[]{0xFFFFFFFF}, Kind.FLAKE, true);
                sound(SoundEvents.GOAT_RAM_IMPACT, 1.0F, 0.8F);
            }
            case NIGHT_RUNNER -> {
                this.burst(at[0], at[1], 20, 200, 0, 3, new int[]{0xFFFFFFFF}, Kind.STREAK, true);
                sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 0.8F);
            }
            case UNDYING_CAPTAIN -> {
                this.burst(at[0], at[1], 30, 220, 100, 2, new int[]{0xFF60E060, 0xFFFFE040}, Kind.STAR, true);
                sound(SoundEvents.PILLAGER_AMBIENT, 0.8F, 0.7F);
            }
            case LLAMA_CARAVAN -> this.burst(at[0], at[1], 16, 120, -10, 4, new int[]{0x90E8D0A0}, Kind.SMOKE, true);
            case SCULK_HORROR -> {
                this.burst(at[0], at[1], 20, 160, 0, 1, new int[]{0xFF29DFEB}, Kind.SOUL, true);
                sound(SoundEvents.SCULK_CLICKING, 0.8F, 1.0F);
            }
            case THE_WITHER -> this.burst(at[0], at[1], 20, 100, -10, 4, new int[]{0xB0202024, 0xA0404048}, Kind.SMOKE, true);
            case GENTLE_ENDERMAN -> this.burst(at[0], at[1], 20, 160, 0, 2, new int[]{0xFFCC66FF, 0xFF7A2AA8}, Kind.DOT, true);
            default -> this.burst(at[0], at[1], 24, 200, 0, 2, colors(c), Kind.STAR, true);
        }
    }

    // the rest: its colours turning round it, sparks trailing the shot, a burst where it lands
    private void plain(GuiGraphicsExtractor g, TradingCard c, float[] src, List<float[]> targets, long ms, long lead, long dur, float t, boolean hit, long now, float dt, float tw, float th) {
        int[] col = colors(c);
        if (ms < dur) {
            float r = Math.max(tw, th) * 0.62F, a0 = now / 300F;
            for (int k = 0; k < 12; k++) {
                double a = a0 + k * Math.PI * 2 / 12;
                int x1 = (int) (src[0] + Math.cos(a) * r), y1 = (int) (src[1] + Math.sin(a) * r);
                g.fill(x1 - 1, y1 - 1, x1 + 2, y1 + 2, alpha(col[k % 2], 0.85F));
            }
        }
        if (lead > 0 && !hit) {
            for (float[] at : targets) if (chance(60, dt)) {
                this.add(Kind.STAR, src[0] + (at[0] - src[0]) * t, src[1] + (at[1] - src[1]) * t, (rnd() - 0.5F) * 50, (rnd() - 0.5F) * 50, 0.5F, 2, col[(int) (rnd() * 3)], 0, true);
            }
        }
        if (hit && this.once("hit")) {
            for (float[] at : targets) this.burst(at[0], at[1], 30, 220, 0, 3, col, Kind.STAR, true);
        }
    }

    // Charged Creeper's Death Knell: it swells, flashing white faster and faster, then a blue-white blast
    private void useCreeperBoom(GuiGraphicsExtractor g, float[] src, List<float[]> targets, long ms, long lead, float t, boolean hit, long now, float dt, float tw, float th, int W, int H) {
        if (!hit) {
            float sw = 1 + 0.45F * t * t;
            g.fill(0, 0, W, H, alpha(0x000818, 0.4F * t));
            art(g, TradingCard.CHARGED_CREEPER, src[0], src[1], tw * sw, tw * sw * 75 / 110, 0xFFFFFFFF);
            if (Math.sin(t * t * 60) > 0) g.fill((int) (src[0] - tw * sw / 2), (int) (src[1] - tw * sw * 75 / 220), (int) (src[0] + tw * sw / 2), (int) (src[1] + tw * sw * 75 / 220), 0xC0FFFFFF);
            this.aura(g, TradingCard.CHARGED_CREEPER, src[0], src[1], tw * sw, th * sw, now, dt);
            if (chance(40 * t, dt)) bolt(g, src[0], src[1], src[0] + (rnd() - 0.5F) * 80, src[1] + (rnd() - 0.5F) * 80, now / 40, 0x9060B0FF, 0xFFFFFFFF, 1);
            return;
        }
        if (this.once("boom")) {
            this.host.flash(0xE8F4FF);
            this.host.shake(17);
            sound(SoundEvents.GENERIC_EXPLODE.value(), 0.6F, 1.0F);
            sound(SoundEvents.LIGHTNING_BOLT_IMPACT, 0.8F, 1.0F);
            sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 1.3F, 0.7F);
            this.burst(src[0], src[1], 150, 520, 0, 3, new int[]{0xFF9FE6FF, 0xFF4FA8FF, 0xFFFFFFFF}, Kind.STAR, true);
            this.burst(src[0], src[1], 50, 130, -20, 6, new int[]{0xB0505058, 0xA0707078, 0x90303036}, Kind.SMOKE, true);
            this.burst(src[0], src[1], 50, 300, 420, 3, new int[]{0xFF5DA03A, 0xFF3E7A28, 0xFF7F7F7F, 0xFF4A4A4A}, Kind.CHUNK, true);
            for (float[] at : targets) this.burst(at[0], at[1], 24, 200, 0, 2, new int[]{0xFF9FE6FF, 0xFFFFFFFF}, Kind.STAR, true);
        }
        if (ms < lead + 750) {
            float f = (ms - lead) / 750F;
            PackScreen.glow(g, src[0], src[1], 60 + f * W * 0.6F, 60 + f * W * 0.6F, alpha(0xB0E0FF, 0.6F * (1 - f)));
            ring(g, src[0], src[1], 20 + f * W * 0.7F, alpha(0xFFFFFF, 1 - f), 110, 5);
            ring(g, src[0], src[1], 14 + f * W * 0.5F, alpha(0x9FE6FF, 1 - f), 90, 4);
            ring(g, src[0], src[1], 8 + f * W * 0.32F, alpha(0x4FA8FF, 1 - f), 70, 3);
            cracks(g, src[0], src[1] + th / 2, tw * 2.2F, Math.min(1, f * 5), alpha(0x101018, 0.7F * (1 - f)), 0x9FE6FF, 0.9F * (1 - f), 1234);
            if (f < 0.55F && ((ms / 45) % 3 != 2)) {
                int k = 0;
                for (float[] at : targets) bolt(g, src[0], src[1], at[0], at[1], ms / 60 + (k++) * 17L, 0xA060B0FF, 0xFFFFFFFF, 2);
            }
        }
    }

    // the Wither's Triple Skull: three skulls fly on curving paths, trailing smoke, and blow up where they land
    private void useWitherSkulls(GuiGraphicsExtractor g, float[] src, List<float[]> targets, long ms, long lead, float t, boolean hit, float dt, float tw, int W, int H) {
        g.fill(0, 0, W, H, alpha(0x000000, 0.3F * (!hit ? t : Math.max(0, 1 - (ms - lead) / 400F))));
        if (!hit) {
            int k = 0;
            for (float[] at : targets) {
                float tt = Math.max(0, Math.min(1, (ms - k * 90) / (float) (lead - 180)));
                float arc = (float) Math.sin(Math.PI * tt) * 40 * (k % 2 == 0 ? 1 : -1);
                float x = src[0] + (at[0] - src[0]) * tt + arc * 0.3F, y = src[1] + (at[1] - src[1]) * tt - Math.abs(arc);
                skull(g, x, y, (int) Math.max(8, tw * 0.2F), k == 1, 255);
                if (chance(90, dt)) this.add(Kind.SMOKE, x, y, 0, 0, 0.5F, 2, 0x90202024, -5, true);
                k++;
            }
            return;
        }
        if (this.once("hit")) {
            sound(SoundEvents.GENERIC_EXPLODE.value(), 0.9F, 0.8F);
            this.host.shake(10);
            for (float[] at : targets) {
                this.burst(at[0], at[1], 20, 100, -20, 5, new int[]{0xB0202024, 0xA0404048}, Kind.SMOKE, true);
                this.burst(at[0], at[1], 24, 220, 0, 2, new int[]{0xFFFFC060, 0xFFFFFFFF, 0xFFFF7020}, Kind.STAR, true);
            }
        }
        if (ms < lead + 500) {
            float f = (ms - lead) / 500F;
            for (float[] at : targets) {
                PackScreen.glow(g, at[0], at[1], 20 + f * 50, 20 + f * 50, alpha(0xFF9040, 0.5F * (1 - f)));
                ring(g, at[0], at[1], 6 + f * 50, alpha(0x000000, 1 - f), 30, 3);
            }
        }
    }

    // the Ender Dragon's breath: its eyes blaze, then a sweep of purple fire over every target
    private void useBreath(GuiGraphicsExtractor g, float[] src, List<float[]> targets, long ms, long lead, float t, boolean hit, float dt, float tw, float th, int W, int H) {
        g.fill(0, 0, W, H, alpha(0x14001E, 0.4F * (!hit ? t : Math.max(0, 1 - (ms - lead) / 500F))));
        if (!hit) {
            for (float[] at : targets) {
                if (chance(90, dt)) {
                    float life = Math.max(0.12F, (lead - ms) / 1000F);
                    P q = this.add(rnd() < 0.4F ? Kind.SMOKE : Kind.DOT, src[0], src[1], (at[0] - src[0]) / life + (rnd() - 0.5F) * 40,
                        (at[1] - src[1]) / life + (rnd() - 0.5F) * 40, life, 2 + rnd() * 2, rnd() < 0.4F ? 0xB0B040FF : (rnd() < 0.5F ? 0xFFE040FF : 0xFF6A1FA0), 0, true);
                    if (q != null) q.drag = 0;
                }
            }
            PackScreen.glow(g, src[0], src[1], tw * 1.8F, th * 1.5F, alpha(0xE040FF, 0.45F * t));
            float[] e1 = onArt(src[0], src[1], tw, th, 0.46F, 0.12F), e2 = onArt(src[0], src[1], tw, th, 0.56F, 0.12F);
            flare(g, e1[0], e1[1], tw * 0.5F * t, t, 0xE070FF);
            flare(g, e2[0], e2[1], tw * 0.5F * t, t, 0xE070FF);
            return;
        }
        if (this.once("hit")) {
            this.host.shake(11);
            this.host.flash(0xD050FF);
            for (float[] at : targets) {
                this.burst(at[0], at[1], 30, 180, -40, 2, new int[]{0xFFE040FF, 0xFFB040FF, 0xFFFFFFFF}, Kind.DOT, true);
                this.burst(at[0], at[1], 8, 60, -20, 5, new int[]{0xB0B040FF}, Kind.SMOKE, true);
            }
        }
        if (ms < lead + 600) {
            float f = (ms - lead) / 600F;
            for (float[] at : targets) {
                ring(g, at[0], at[1], 8 + f * 50, alpha(0xE040FF, 1 - f), 36, 3);
                ring(g, at[0], at[1], 4 + f * 34, alpha(0x6A1FA0, 1 - f), 28, 2);
            }
        }
    }

    // the Weeping Shrine's flood: a wave rolls across the table, foam on its crest, crashing over the other side
    private void useFlood(GuiGraphicsExtractor g, float[] src, List<float[]> targets, long ms, long lead, boolean hit, float dt, float tw, float th, int W) {
        float rowY = src[1];
        for (float[] at : targets) rowY = at[1];
        float wave = Math.min(1, ms / (float) (lead + 300));
        float front = -tw + wave * (W + tw * 2);
        float hgt = th * 1.3F * (float) Math.sin(Math.min(1, wave * 1.3F) * Math.PI * 0.9F + 0.1F);
        if (wave < 1) {
            int base = (int) (rowY + th * 0.6F);
            for (int xx = 0; xx < (int) front; xx += 2) {
                float local = Math.max(0, 1 - (front - xx) / (W * 0.6F));
                int top = (int) (base - hgt * local - Math.sin(xx * 0.08 + ms / 80.0) * 3);
                g.fill(xx, top, xx + 2, base, alpha(0x2A70C8, 0.55F * local + 0.1F));
                g.fill(xx, top, xx + 2, top + 2, alpha(0xC8F0FF, 0.9F * local));
            }
            if (chance(140, dt)) this.add(Kind.DROP, front + (rnd() - 0.5F) * 6, base - hgt + rnd() * 6, 60 + rnd() * 60, -80 - rnd() * 60, 0.6F, 2, rnd() < 0.5F ? 0xFFC8F0FF : 0xFF60B8FF, 300, true);
        }
        if (hit && this.once("hit")) {
            sound(SoundEvents.GENERIC_SPLASH, 0.6F, 1.0F);
            this.host.shake(8);
            for (float[] at : targets) this.burst(at[0], at[1], 24, 160, 300, 2, new int[]{0xFF60B8FF, 0xFFC8F0FF}, Kind.DROP, true);
        }
    }

    // the Shrine's healing: tears arc up from it and fall on its friends, glittering
    private void useTears(GuiGraphicsExtractor g, float[] src, List<float[]> targets, float t, boolean hit, float dt) {
        if (!hit) {
            for (float[] at : targets) {
                float x = src[0] + (at[0] - src[0]) * t, y = src[1] + (at[1] - src[1]) * t - (float) Math.sin(t * Math.PI) * 50;
                g.fill((int) x - 1, (int) y - 2, (int) x + 2, (int) y + 2, 0xFF80C8FF);
                g.fill((int) x, (int) y - 4, (int) x + 1, (int) y - 2, 0xC0B0E0FF);
                if (chance(40, dt)) this.add(Kind.DOT, x, y, 0, 10, 0.4F, 1, 0xFFB0E0FF, 0, true);
            }
            return;
        }
        if (this.once("hit")) {
            sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.4F, 0.9F);
            for (float[] at : targets) {
                this.burst(at[0], at[1], 14, 120, 200, 2, new int[]{0xFF60B8FF, 0xFFB0E0FF}, Kind.DROP, true);
                this.add(Kind.HEART, at[0], at[1], 0, -30, 0.9F, 1, 0xFF60D8FF, 0, true);
            }
        }
    }

    // Steve's Strip Mine: a diamond pickaxe flies to each item and smashes it
    private void usePickaxe(GuiGraphicsExtractor g, float[] src, List<float[]> targets, long ms, long lead, float t, boolean hit, float tw) {
        float size = tw * 0.7F;
        for (float[] at : targets) {
            if (!hit) {
                float fly = Math.min(1, t * 1.6F);
                float x = src[0] + (at[0] - src[0]) * fly, y = src[1] + (at[1] - src[1]) * fly - (float) Math.sin(fly * Math.PI) * 30;
                float swing = fly < 1 ? ms / 40F : -1.4F + (t - 0.625F) / 0.375F * 2.2F;
                pickaxe(g, x + size * 0.4F, y + size * 0.4F, size, swing);
            } else if (ms < lead + 200) {
                pickaxe(g, at[0] + size * 0.4F, at[1] + size * 0.4F, size, 0.8F);
            }
        }
        if (hit && this.once("hit")) {
            sound(SoundEvents.STONE_BREAK, 0.8F, 1.0F);
            sound(SoundEvents.ITEM_BREAK.value(), 1.0F, 0.8F);
            this.host.shake(6);
            for (float[] at : targets) this.burst(at[0], at[1], 22, 200, 400, 3, new int[]{0xFF8A6A40, 0xFF7F7F7F, 0xFFC8A060}, Kind.CHUNK, true);
        }
    }

    // Herobrine erases a unit: it glitches, his eyes appear over it, and it breaks up into white pixels and is gone
    private void useErase(GuiGraphicsExtractor g, List<float[]> targets, long ms, long lead, float t, boolean hit, float tw, float th, int W, int H) {
        g.fill(0, 0, W, H, alpha(0x000000, 0.5F * (!hit ? t : Math.max(0, 1 - (ms - lead) / 500F))));
        for (float[] at : targets) {
            if (!hit) {
                Random r = new Random(ms / 50);
                for (int k = 0; k < 7; k++) {
                    int sy = (int) (at[1] - th / 2 + r.nextFloat() * th), sh = 1 + r.nextInt(4), off = (int) ((r.nextFloat() - 0.5F) * tw * 0.5F * t);
                    g.fill((int) (at[0] - tw / 2) + off, sy, (int) (at[0] + tw / 2) + off, sy + sh, alpha(r.nextBoolean() ? 0xFFFFFF : (r.nextBoolean() ? 0x20E0FF : 0x000000), 0.7F));
                }
                int s = Math.max(2, (int) (tw / 14)), ey = (int) (at[1] - th * 0.75F);
                g.fill((int) at[0] - s * 4, ey, (int) at[0] - s, ey + s, alpha(0xFFFFFF, t));
                g.fill((int) at[0] + s, ey, (int) at[0] + s * 4, ey + s, alpha(0xFFFFFF, t));
                PackScreen.glow(g, at[0], ey, s * 12, s * 5, alpha(0xC0E8FF, 0.4F * t));
            } else if (this.once("gone" + (int) at[0])) {
                for (int k = 0; k < 60; k++) {
                    float px = at[0] - tw / 2 + rnd() * tw, py = at[1] - th / 2 + rnd() * th;
                    P q = this.add(Kind.DOT, px, py, (rnd() - 0.5F) * 30, -40 - rnd() * 80, 0.8F + rnd() * 0.5F, 2, rnd() < 0.7F ? 0xFFFFFFFF : 0xFF80E0FF, -20, true);
                    if (q != null) q.drag = 0.3F;
                }
            }
        }
        if (hit && this.once("hit")) {
            this.host.flash(0xFFFFFF);
            sound(SoundEvents.ENDERMAN_TELEPORT, 0.5F, 1.0F);
            sound(SoundEvents.BEACON_DEACTIVATE, 0.7F, 0.8F);
        }
        if (hit && ms < lead + 300) {
            float f = (ms - lead) / 300F;
            for (float[] at : targets) g.fill((int) (at[0] - tw / 2 * (1 - f)), 0, (int) (at[0] + tw / 2 * (1 - f)), H, alpha(0xFFFFFF, 0.6F * (1 - f)));
        }
    }

    // Ender Snatch: a black tendril with a claw reaches from the spell to the unit and drags it over
    // a fireball: its glow, a red rim, orange, yellow, a white-hot heart, and a corona of flames licking round it
    private static void fireball(GuiGraphicsExtractor g, float x, float y, float r, long now) {
        PackScreen.glow(g, x, y, r * 3.2F, r * 2.6F, alpha(0xFF6A10, 0.45F));
        Random q = new Random(now / 50);
        for (int k = 0; k < 10; k++) {
            double a = k * Math.PI * 2 / 10 + now / 220.0;
            float len = r * (1.15F + q.nextFloat() * 0.55F);
            line(g, x, y, x + (float) Math.cos(a) * len, y + (float) Math.sin(a) * len, Math.max(1, (int) (r * 0.35F)), 0xD0E04010);
        }
        disk(g, x, y, r, r, 0xFFC02810);
        disk(g, x, y, r * 0.8F, r * 0.8F, 0xFFFF7A18);
        disk(g, x, y, r * 0.55F, r * 0.55F, 0xFFFFD040);
        disk(g, x, y, r * 0.28F, r * 0.28F, 0xFFFFFFE0);
    }

    // tongues of flame rising off a spot (base at y), flickering
    private static void flames(GuiGraphicsExtractor g, float x, float y, float w, float h, long now, float a, long seed) {
        if (a <= 0 || h < 1) return;
        Random r = new Random(seed);
        int n = Math.max(4, (int) (w / 4));
        for (int k = 0; k < n; k++) {
            float fx = x - w / 2 + (k + 0.5F) * w / n;
            float fh = h * (0.45F + 0.55F * (float) Math.abs(Math.sin(now / (90.0 + r.nextInt(60)) + r.nextFloat() * 6)));
            float fw = w / n * 0.9F;
            g.fillGradient((int) (fx - fw / 2), (int) (y - fh), (int) (fx + fw / 2), (int) y, alpha(0xFF3010, 0), alpha(0xFF8A20, 0.85F * a));
            g.fillGradient((int) (fx - fw / 4), (int) (y - fh * 0.55F), (int) (fx + fw / 4), (int) y, alpha(0xFFE060, 0), alpha(0xFFF0A0, 0.9F * a));
        }
    }

    // a Mimic's jaws: a row of fangs above and below (open 1: wide, 0: shut), dark gums behind
    private static void jaws(GuiGraphicsExtractor g, float cx, float cy, float w, float open, int a) {
        if (a <= 0) return;
        float gap = w * 0.38F * open, tooth = Math.max(3, w / 7);
        int gum = (a << 24) | 0x3A1408, fang = (a << 24) | 0xF0E8D0, shade = (a << 24) | 0xB0A890;
        g.fill((int) (cx - w / 2), (int) (cy - gap - tooth * 0.8F), (int) (cx + w / 2), (int) (cy - gap), gum);
        g.fill((int) (cx - w / 2), (int) (cy + gap), (int) (cx + w / 2), (int) (cy + gap + tooth * 0.8F), gum);
        if (open > 0.05F) g.fill((int) (cx - w / 2), (int) (cy - gap), (int) (cx + w / 2), (int) (cy + gap), (Math.min(a, 200) << 24) | 0x120404);
        int n = (int) (w / tooth);
        for (int k = 0; k < n; k++) {
            float tx = cx - w / 2 + k * tooth;
            for (int j = 0; j < (int) tooth; j++) {
                float in = j * 0.5F;
                g.fill((int) (tx + in), (int) (cy - gap + j), (int) (tx + tooth - in), (int) (cy - gap + j + 1), j == 0 ? shade : fang);
                float bx = tx + tooth / 2;
                g.fill((int) (bx + in), (int) (cy + gap - j - 1), (int) (bx + tooth - in), (int) (cy + gap - j), j == 0 ? shade : fang);
            }
        }
    }

    // Fireball cast: the sky reddens, a ghast wails, a ring of fire opens where it's cast and the fireball swells up out of
    // it, embers whirling in, then it bursts into being
    private void entryFireball(GuiGraphicsExtractor g, float x, float y, float w, long e, long hit, boolean landed, float after, float before, int W, int H, long now, float dt) {
        if (this.once("sound")) {
            sound(SoundEvents.GHAST_WARN, 0.9F, 0.8F);
            sound(SoundEvents.FIRECHARGE_USE, 0.6F, 0.9F);
        }
        float heat = landed ? Math.max(0, 1 - after * 1.2F) : before;
        g.fillGradient(0, 0, W, H, alpha(0x400800, 0.55F * heat), alpha(0xC04010, 0.35F * heat));
        flames(g, W / 2F, H + 2, W, H * 0.16F * heat, now, heat, 31);
        float grow = Math.min(1, e / (float) hit);
        if (!landed) {
            ring(g, x, y, w * (0.9F - 0.3F * grow), alpha(0xFF8A20, 0.9F), 40, 2);
            ring(g, x, y, w * (0.6F + 0.2F * (float) Math.sin(now / 80.0)), alpha(0xFFE060, 0.6F), 30, 2);
            if (chance(70, dt)) {
                double a = rnd() * Math.PI * 2;
                float d = w * 1.6F;
                this.toward(Kind.DOT, x + (float) Math.cos(a) * d, y + (float) Math.sin(a) * d, x, y, 0.35F, 1 + rnd() * 2, rnd() < 0.5F ? 0xFFFFB040 : 0xFFFF6010);
            }
            fireball(g, x, y, 3 + w * 0.32F * grow * grow, now);
            if ((e / 140) % 2 == 0 && this.once("rumble" + e / 280)) this.host.shake(2);
            return;
        }
        if (this.once("land")) {
            this.host.flash(0xFFB050);
            this.host.shake(10);
            sound(SoundEvents.BLAZE_SHOOT, 0.7F, 1.0F);
            this.burst(x, y, 50, 260, -40, 2, new int[]{0xFFFFB040, 0xFFFF6010, 0xFFFFE060}, Kind.DOT, true);
            this.burst(x, y, 14, 90, -30, 5, new int[]{0xA0402010, 0x90302020}, Kind.SMOKE, true);
        }
        if (after < 0.5F) {
            float f = after / 0.5F;
            fireball(g, x, y, w * 0.32F * (1 - f), now);
            ring(g, x, y, 10 + f * W * 0.3F, alpha(0xFF8A20, 1 - f), 70, 3);
            starburst(g, x, y, w * (0.7F + f), 16, alpha(0xFFE060, 1 - f), 5);
        }
    }

    // Fireball's 8: the fireball roars over in an arc to the first unit and bursts; the fire leaps on down the row to
    // each one it burns through, every one left burning
    private void useFireball(GuiGraphicsExtractor g, float[] src, List<float[]> targets, long ms, long lead, float t, boolean hit, long now, float dt, float tw, float th, int W, int H) {
        if (targets.isEmpty()) return;
        float[] first = targets.getFirst();
        float heat = !hit ? t : Math.max(0, 1 - (ms - lead) / 900F);
        g.fill(0, 0, W, H, alpha(0x300800, 0.35F * heat));
        if (!hit) {
            float e = t * t;
            float x = src[0] + (first[0] - src[0]) * e, y = src[1] + (first[1] - src[1]) * e - (float) Math.sin(t * Math.PI) * H * 0.18F;
            for (int k = 1; k <= 5; k++) {
                float pt = Math.max(0, t - k * 0.04F), pe = pt * pt;
                float px = src[0] + (first[0] - src[0]) * pe, py = src[1] + (first[1] - src[1]) * pe - (float) Math.sin(pt * Math.PI) * H * 0.18F;
                disk(g, px, py, tw * 0.22F * (1 - k * 0.15F), tw * 0.22F * (1 - k * 0.15F), alpha(k < 3 ? 0xFF8A20 : 0xC03010, 0.6F - k * 0.1F));
            }
            if (chance(90, dt)) this.add(Kind.DOT, x, y, (rnd() - 0.5F) * 40, (rnd() - 0.5F) * 40, 0.5F, 1 + rnd() * 2, rnd() < 0.5F ? 0xFFFFB040 : 0xFFFF6010, -40, true);
            if (chance(30, dt)) this.add(Kind.SMOKE, x, y, 0, -10, 0.8F, 3, 0x80402018, -10, true);
            fireball(g, x, y, tw * 0.26F, now);
            return;
        }
        long since = ms - lead;
        int n = targets.size();
        for (int k = 0; k < n; k++) {
            float[] at = targets.get(k);
            long start = k * 170L;
            if (since < start) {
                // the fire on its way from the last one
                if (since > start - 170) {
                    float[] from = targets.get(k - 1);
                    float f = (since - (start - 170)) / 170F;
                    float x = from[0] + (at[0] - from[0]) * f, y = from[1] + (at[1] - from[1]) * f - (float) Math.sin(f * Math.PI) * th * 0.5F;
                    fireball(g, x, y, tw * 0.16F, now);
                    if (chance(80, dt)) this.add(Kind.DOT, x, y, (rnd() - 0.5F) * 30, (rnd() - 0.5F) * 30, 0.4F, 1.5F, 0xFFFFB040, -40, true);
                }
                continue;
            }
            if (this.once("burn" + k)) {
                this.host.shake(k == 0 ? 14 : 7);
                if (k == 0) {
                    this.host.flash(0xFFA040);
                    sound(SoundEvents.GENERIC_EXPLODE.value(), 0.9F, 0.7F);
                }
                sound(SoundEvents.FIRECHARGE_USE, 0.8F + k * 0.1F, 0.8F);
                this.burst(at[0], at[1], k == 0 ? 60 : 30, k == 0 ? 280 : 200, -60, 2, new int[]{0xFFFFB040, 0xFFFF6010, 0xFFFFE060}, Kind.DOT, true);
                this.burst(at[0], at[1], k == 0 ? 16 : 8, 100, -40, 5, new int[]{0xA0402010, 0x90302020}, Kind.SMOKE, true);
            }
            float f = Math.min(1, (since - start) / 450F);
            if (f < 1) {
                ring(g, at[0], at[1], 6 + f * tw * (k == 0 ? 1.6F : 1.0F), alpha(0xFF8A20, 1 - f), 40, 3);
                if (k == 0) starburst(g, at[0], at[1], tw * (0.6F + f), 14, alpha(0xFFE060, 1 - f), 9);
            }
            flames(g, at[0], at[1] + th * 0.5F, tw * 0.9F, th * 0.7F, now, Math.max(0, 1 - (since - start) / 1000F), 50 + k);
        }
    }

    // the Trapped Chest's gulp: a maw yawns open over it, a green vortex swirling inside; its meal is sucked across the
    // table into it in a stream of sparks; CHOMP; a burp of gold and green
    private void useGulp(GuiGraphicsExtractor g, float[] src, long ms, long lead, float t, boolean hit, long now, float dt, float tw, float th, int W, int H) {
        float mx = src[0], my = src[1] - th * 0.1F;
        float fx = src[0], fy = H - src[1];
        if (!hit) {
            g.fill(0, 0, W, H, alpha(0x061006, 0.45F * t));
            float open = Math.min(1, t * 1.8F);
            disk(g, mx, my, tw * 0.55F * open, th * 0.35F * open, 0xF0080404);
            for (int k = 0; k < 5; k++) {
                double a0 = now / 120.0 + k * Math.PI * 2 / 5;
                for (int j = 0; j < 6; j++) {
                    double a = a0 + j * 0.5;
                    float r = tw * 0.5F * open * (1 - j / 6F);
                    float px = mx + (float) Math.cos(a) * r, py = my + (float) Math.sin(a) * r * 0.62F;
                    g.fill((int) px - 1, (int) py - 1, (int) px + 1, (int) py + 1, alpha(k % 2 == 0 ? 0x70FF60 : 0xFFD860, 0.9F * open));
                }
            }
            jaws(g, mx, my, tw * 1.25F, open, 255);
            // the tongue lashing out over the table and dragging its meal back
            float reach = (float) Math.sin(Math.min(1, t * 1.2F) * Math.PI);
            if (reach > 0.02F) {
                float tx = mx + (fx - mx) * reach, ty = my + (fy - my) * reach;
                tendril(g, mx, my, tx, ty, 6, now / 90F, 0xF0B03050);
                tendril(g, mx, my, tx, ty, 2, now / 90F, 0xFFE070A0);
            }
            if (chance(90, dt)) this.toward(rnd() < 0.5F ? Kind.STAR : Kind.DOT, fx + (rnd() - 0.5F) * tw * 2, fy + (rnd() - 0.5F) * th, mx, my, 0.35F, 2, rnd() < 0.5F ? 0xFF70FF60 : 0xFFFFD860);
            if (t > 0.55F && this.once("slurp")) sound(SoundEvents.HONEY_DRINK.value(), 0.6F, 1.0F);
            return;
        }
        long since = ms - lead;
        if (this.once("chomp")) {
            this.host.shake(14);
            this.host.flash(0x70FF60);
            sound(SoundEvents.CHEST_CLOSE, 0.5F, 1.2F);
            sound(SoundEvents.PLAYER_BURP, 0.7F, 1.0F);
            sound(SoundEvents.RAVAGER_ROAR, 1.2F, 0.4F);
            this.burst(mx, my, 40, 260, 300, 2, new int[]{0xFF70FF60, 0xFFFFD860, 0xFFFFFFFF}, Kind.STAR, true);
            this.fountain(mx, my, 16, 220, 480, 2.5F, new int[]{0xFFFFD84A}, Kind.COIN);
            this.burst(mx, my, 20, 240, 420, 3, new int[]{0xFFB07840, 0xFF8A5C34}, Kind.CHUNK, true);
        }
        if (since < 520) {
            // two hungry chomps, then shut
            float c = since < 140 ? 0 : since < 260 ? (since - 140) / 120F : since < 380 ? 1 - (since - 260) / 120F : 0;
            jaws(g, mx, my, tw * 1.25F, c * 0.5F, (int) (255 * Math.min(1, (520 - since) / 160F)));
            if (since > 260 && this.once("chomp2")) sound(SoundEvents.CHEST_CLOSE, 0.7F, 0.9F);
            float f = since / 520F;
            ring(g, mx, my, 8 + f * W * 0.22F, alpha(0x70FF60, 1 - f), 60, 3);
            ring(g, mx, my, 4 + f * W * 0.15F, alpha(0xFFD860, 1 - f), 40, 2);
        }
    }

    // the Guardian's Trove hoarding: the Guardian's great eye opens over it; every Nether left streams in off the
    // player's crystals as glittering shards, spiralling down into it; it gulps the lot in a flash of gold and sea-light
    private void useHoard(GuiGraphicsExtractor g, int side, float[] src, long ms, long lead, float t, boolean hit, long now, float dt, float tw, float th, int W, int H) {
        float ex = src[0], ey = src[1] - th * 1.0F;
        float sx = W - 40, sy = side == 0 ? H - 40 : 40;
        if (!hit) {
            g.fill(0, 0, W, H, alpha(0x0A3A48, 0.4F * t));
            for (int k = 0; k < 3; k++) {
                float rx = src[0] + (k - 1) * tw * 0.6F + (float) Math.sin(now / 500.0 + k) * 6;
                g.fillGradient((int) rx - 6, 0, (int) rx + 6, (int) src[1], 0x00B0F0FF, alpha(0xB0F0FF, 0.16F * t));
            }
            float open = Math.min(1, t * 2);
            PackScreen.glow(g, ex, ey, tw * 1.4F, tw, alpha(0x60FFE0, 0.4F * open));
            eye(g, ex, ey, Math.max(6, tw * 0.3F), open, 0xFFE8A040);
            line(g, ex, ey, src[0], src[1], 1 + (int) (t * 2), alpha(0x80FFF0, 0.3F + 0.5F * t));
            // the shards: in a spiral from the crystals down into it
            for (int k = 0; k < 9; k++) {
                float p = (t * 1.4F + k / 9F) % 1;
                double a = p * Math.PI * 3 + k;
                float r = (1 - p) * tw * 0.8F;
                float px = sx + (src[0] - sx) * p + (float) Math.cos(a) * r, py = sy + (src[1] - sy) * p + (float) Math.sin(a) * r;
                int col = k % 3 == 0 ? 0xFFFFD84A : 0xFF4FE0FF;
                g.fill((int) px - 1, (int) py - 2, (int) px + 2, (int) py + 3, col);
                g.fill((int) px - 2, (int) py, (int) px + 3, (int) py + 1, col);
                if (chance(10, dt)) this.add(Kind.STAR, px, py, 0, 0, 0.3F, 1.5F, col, 0, true);
            }
            if (chance(30, dt)) this.add(Kind.DOT, src[0] + (rnd() - 0.5F) * tw, src[1] + th * 0.5F, 0, -40 - rnd() * 30, 1.2F, 1 + rnd(), 0xC0D8F8FF, 0, true);
            if (t > 0.3F && this.once("hum")) sound(SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8F, 1.0F);
            return;
        }
        long since = ms - lead;
        if (this.once("hoard")) {
            this.host.flash(0xFFE8A0);
            this.host.shake(9);
            sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.3F, 1.0F);
            sound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.6F, 0.8F);
            sound(SoundEvents.GUARDIAN_ATTACK, 1.5F, 0.6F);
            this.fountain(src[0], src[1], 22, 280, 520, 2.5F, new int[]{0xFFFFD84A}, Kind.COIN);
            this.burst(src[0], src[1], 30, 200, 0, 2, new int[]{0xFF4FE0FF, 0xFFFFD84A, 0xFFFFFFFF}, Kind.STAR, true);
            this.burst(src[0], src[1], 24, 160, -40, 2, new int[]{0xC0D8F8FF}, Kind.DOT, true);
        }
        if (since < 600) {
            float f = since / 600F;
            ring(g, src[0], src[1], 8 + f * W * 0.25F, alpha(0xFFD84A, 1 - f), 70, 3);
            ring(g, src[0], src[1], 5 + f * W * 0.18F, alpha(0x60FFE0, 1 - f), 50, 2);
            eye(g, ex, ey, Math.max(6, tw * 0.3F), 1 - f, 0xFFE8A040);
            starburst(g, src[0], src[1], tw * (0.6F + f * 0.8F), 12, alpha(0xFFE070, 1 - f), 4);
        }
    }

    // ── the Epics of 2026-12-13 ──

    // the Volcano: the table cracks, lava glowing in the cracks; a black mountain heaves up at its spot; it ERUPTS:
    // lava bombs arcing everywhere, the screen orange
    private void entryVolcano(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, boolean landed, float after, float before, int W, int H, long now, float dt) {
        if (this.once("sound")) {
            sound(SoundEvents.LAVA_AMBIENT, 0.6F, 1.0F);
            sound(SoundEvents.DEEPSLATE_BREAK, 0.5F, 1.0F);
        }
        float heat = landed ? Math.max(0, 1 - after * 1.1F) : before;
        g.fillGradient(0, 0, W, H, alpha(0x200400, 0.5F * heat), alpha(0xA03008, 0.45F * heat));
        cracks(g, x, y + h / 2, W * 0.35F, landed ? 1 : before, alpha(0x1A0804, 0.8F * heat), 0xFF6010, 0.8F * heat, 4242);
        if (!landed) {
            // the mountain rising: dark stepped blocks, lava running down its face
            float base = y + h / 2, peak = base - h * 1.1F * before;
            for (int k = 0; k < 6; k++) {
                float lv = k / 6F, half = w * 0.9F * (1 - lv);
                float yy = base - (base - peak) * lv;
                g.fill((int) (x - half), (int) (yy - (base - peak) / 6 - 1), (int) (x + half), (int) yy, k % 2 == 0 ? 0xFF2A1C18 : 0xFF3A2620);
            }
            g.fill((int) x - 2, (int) peak, (int) x + 2, (int) base, 0xC0FF6010);
            if (chance(40 * before, dt)) this.add(Kind.SMOKE, x + (rnd() - 0.5F) * 8, peak, (rnd() - 0.5F) * 10, -30, 1.2F, 4, 0xA0302018, -8, true);
            if ((e / 130) % 2 == 0 && this.once("rumble" + e / 260)) this.host.shake(3);
            return;
        }
        if (this.once("land")) {
            this.host.flash(0xFF8030);
            this.host.shake(16);
            sound(SoundEvents.GENERIC_EXPLODE.value(), 0.6F, 1.0F);
            sound(SoundEvents.LAVA_POP, 0.5F, 1.0F);
            this.fountain(x, y - h * 0.5F, 40, 380, 520, 2.5F, new int[]{0xFFFF8A20, 0xFFFFD040, 0xFFFF4010}, Kind.DOT);
            this.fountain(x, y - h * 0.5F, 18, 320, 600, 3, new int[]{0xFF2A1C18, 0xFF5A3A28}, Kind.CHUNK);
            this.burst(x, y - h * 0.4F, 20, 120, -40, 6, new int[]{0xA0302018, 0x90503828}, Kind.SMOKE, true);
        }
        if (after < 0.6F) {
            float f = after / 0.6F;
            ring(g, x, y, 10 + f * W * 0.35F, alpha(0xFF6010, 1 - f), 80, 3);
            starburst(g, x, y - h * 0.5F, w * (0.8F + f * 1.2F), 16, alpha(0xFFD040, 1 - f), 13);
            flames(g, x, y + h / 2, w * 1.6F, h * 0.9F * (1 - f), now, 1 - f, 77);
        }
    }

    // Herobrine's Shadow: the lights go out; black cubes swirl in to where it's cast and a shape of shadow rises with
    // two white eyes; the air CRACKS like a mirror and the cubes blow out
    private void entryShadow(GuiGraphicsExtractor g, float x, float y, float w, long e, long hit, boolean landed, float after, float before, int W, int H, long now, float dt) {
        if (this.once("sound")) {
            sound(SoundEvents.AMBIENT_CAVE.value(), 0.7F, 1.0F);
            sound(SoundEvents.ENDERMAN_STARE, 0.5F, 0.8F);
        }
        float dark = landed ? Math.max(0, 1 - after * 1.2F) : before;
        g.fill(0, 0, W, H, alpha(0x000000, 0.75F * dark));
        if (!landed) {
            float t = Math.min(1, e / (float) hit);
            Random r = new Random(66);
            for (int k = 0; k < 26; k++) {
                double a = r.nextFloat() * Math.PI * 2 + t * 3;
                float d = W * (0.55F - 0.45F * t) * (0.5F + r.nextFloat() * 0.5F);
                float cx = x + (float) Math.cos(a) * d, cy = y + (float) Math.sin(a) * d * 0.7F;
                int sz = 2 + r.nextInt(4);
                g.fill((int) cx - sz, (int) cy - sz, (int) cx + sz, (int) cy + sz, 0xF0141418);
                g.fill((int) cx - sz, (int) cy - sz, (int) cx + sz, (int) cy - sz + 1, 0xF0303038);
            }
            // the shape: a tall smoke-dark figure, two white eyes
            float rise = t * t, fh = w * 1.6F * rise;
            disk(g, x, y - fh * 0.3F, w * 0.4F * rise + 1, fh * 0.6F + 1, alpha(0x060608, 0.9F));
            disk(g, x, y - fh * 0.8F, w * 0.25F * rise + 1, w * 0.25F * rise + 1, alpha(0x060608, 0.95F));
            flare(g, x - w * 0.09F, y - fh * 0.82F, 3 + w * 0.3F * rise, rise, 0xFFFFFF);
            flare(g, x + w * 0.09F, y - fh * 0.82F, 3 + w * 0.3F * rise, rise, 0xFFFFFF);
            if (t > 0.6F && this.once("glitch")) this.host.shake(4);
            return;
        }
        if (this.once("land")) {
            this.host.flash(0xFFFFFF);
            this.host.shake(10);
            sound(SoundEvents.GLASS_BREAK, 0.6F, 1.0F);
            sound(SoundEvents.ENDERMAN_TELEPORT, 0.5F, 1.0F);
            this.burst(x, y, 40, 300, 200, 3, new int[]{0xFF141418, 0xFF303038, 0xFF505060}, Kind.CHUNK, true);
            this.burst(x, y, 20, 120, -10, 5, new int[]{0xC0000000}, Kind.SMOKE, true);
        }
        if (after < 0.6F) {
            float f = after / 0.6F;
            // the mirror crack: jagged white lines from the middle
            Random r = new Random(919);
            for (int k = 0; k < 9; k++) {
                double a = r.nextFloat() * Math.PI * 2;
                float len = W * (0.15F + r.nextFloat() * 0.25F) * Math.min(1, f * 4);
                float mx = x + (float) Math.cos(a + 0.2) * len * 0.5F, my = y + (float) Math.sin(a + 0.2) * len * 0.5F;
                line(g, x, y, mx, my, 1, alpha(0xFFFFFF, 1 - f));
                line(g, mx, my, x + (float) Math.cos(a) * len, y + (float) Math.sin(a) * len, 1, alpha(0xD0D0E0, 1 - f));
            }
            ring(g, x, y, 8 + f * W * 0.3F, alpha(0xFFFFFF, 1 - f), 60, 2);
        }
    }

    // Raging Charles: the sky burns; he CHARGES in from the left on speed lines, roaring, smashing through a wall of
    // blocks that bursts apart; a crackling diamond-axe swing as he lands
    private void entryCharles(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, long hit, boolean landed, float after, float before, int W, int H, long now, float dt) {
        if (this.once("sound")) {
            sound(SoundEvents.RAVAGER_ROAR, 1.3F, 0.7F);
            sound(SoundEvents.VINDICATOR_CELEBRATE, 0.8F, 1.0F);
        }
        float heat = landed ? Math.max(0, 1 - after * 1.3F) : before;
        g.fillGradient(0, 0, W, H, alpha(0x401008, 0.5F * heat), alpha(0xC05010, 0.3F * heat));
        if (!landed) {
            float t = Math.min(1, e / (float) hit);
            for (int k = 0; k < 9; k++) {
                float ly = y - h * 0.6F + k * h * 0.15F;
                float lx = x - W * 0.5F * (1 - t) - (k % 3) * 20;
                line(g, lx - W * 0.25F, ly, lx, ly, 1, alpha(k % 2 == 0 ? 0xFFFFFF : 0xFF8040, 0.6F));
            }
            // the wall he's about to smash through
            for (int k = 0; k < 4; k++) block(g, x + w * 0.7F, y - h * 0.45F + k * h * 0.3F, h * 0.28F, 0xFF7F7F7F, 0xFF5A5A5A, 0xFF6A6A6A, 0);
            return;
        }
        if (this.once("land")) {
            this.host.shake(15);
            this.host.flash(0xFFC0A0);
            sound(SoundEvents.GENERIC_EXPLODE.value(), 1.3F, 0.6F);
            sound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.7F, 1.0F);
            this.burst(x + w * 0.7F, y, 36, 320, 460, 3.5F, new int[]{0xFF7F7F7F, 0xFF5A5A5A, 0xFF5D9E3A, 0xFF8A5C34}, Kind.CHUNK, true);
            this.burst(x, y, 24, 220, -40, 2, new int[]{0xFFFF6020, 0xFFFFC040}, Kind.DOT, true);
        }
        if (after < 0.45F) {
            float f = after / 0.45F;
            // the axe's arc: a sweep of blue-white over him
            for (int k = 0; k < 12; k++) {
                double a = Math.PI * (1.15 + f * 0.9 + k * 0.03);
                float r = w * 1.1F;
                float px = x + (float) Math.cos(a) * r, py = y + (float) Math.sin(a) * r;
                g.fill((int) px - 2, (int) py - 2, (int) px + 2, (int) py + 2, alpha(k < 4 ? 0xFFFFFF : 0x8AE8FF, (1 - f) * (1 - k / 12F)));
            }
            starburst(g, x, y, w * (0.8F + f), 14, alpha(0xFF5030, 1 - f), 3);
        }
    }

    // The Lost Miner: a dark cave; torches flicker on at both sides; a pickaxe digs down into the table, stone and ore
    // flying; he climbs up out of the hole, a "?" over his head
    private void entryMiner(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, long hit, boolean landed, float after, float before, int W, int H, long now, float dt) {
        if (this.once("sound")) sound(SoundEvents.AMBIENT_CAVE.value(), 1.0F, 0.8F);
        float dark = landed ? Math.max(0, 1 - after * 1.2F) : before;
        g.fill(0, 0, W, H, alpha(0x0A0806, 0.6F * dark));
        float fl = 0.75F + 0.25F * (float) Math.sin(now / 80.0) * (float) Math.sin(now / 31.0);
        for (int side = -1; side <= 1; side += 2) {
            float tx = x + side * W * 0.22F, ty = y - h * 0.3F;
            PackScreen.glow(g, tx, ty, 50 * fl, 40 * fl, alpha(0xFFB040, 0.45F * dark));
            g.fill((int) tx - 1, (int) ty, (int) tx + 1, (int) ty + 10, alpha(0x8A5C34, dark));
            g.fill((int) tx - 2, (int) ty - 3, (int) tx + 2, (int) ty + 1, alpha(0xFFD060, dark));
        }
        if (!landed) {
            float t = Math.min(1, e / (float) hit);
            // the pickaxe, swinging down again and again
            double ang = -0.9 + Math.abs(Math.sin(e / 120.0)) * 1.4;
            pickaxe(g, x + w * 0.3F, y - h * 0.2F, w * 0.6F, (float) ang);
            if (this.once("chip" + e / 240)) {
                sound(SoundEvents.STONE_HIT, 0.8F + t * 0.4F, 0.8F);
                this.host.shake(3);
                this.burst(x, y + h / 2, 10, 160, 380, 2.5F, new int[]{0xFF7F7F7F, 0xFF5A5A5A, 0xFF60D8FF, 0xFF40E060}, Kind.CHUNK, true);
            }
            disk(g, x, y + h / 2, w * 0.6F * t + 1, h * 0.12F * t + 1, 0xF0080604);
            return;
        }
        if (this.once("land")) {
            this.host.shake(9);
            sound(SoundEvents.STONE_BREAK, 0.7F, 1.0F);
            sound(SoundEvents.VILLAGER_AMBIENT, 0.7F, 0.8F);
            this.fountain(x, y + h / 2, 24, 260, 480, 3, new int[]{0xFF7F7F7F, 0xFF5A5A5A, 0xFF60D8FF, 0xFF40E060, 0xFFFFD060}, Kind.CHUNK);
            this.burst(x, y + h / 2, 12, 80, -10, 5, new int[]{0x90706050}, Kind.SMOKE, true);
        }
        if (after < 0.6F) {
            float f = after / 0.6F;
            CardArt.outlined(g, net.minecraft.client.Minecraft.getInstance().font, "?", x, y - h * 0.62F - f * 8, 1.6F, alpha(0xFFE070, 1 - f));
        }
    }

    // The Endless Minecart: rails lay themselves across the table to its spot, tie by tie; the cart ROARS in along
    // them, sparks streaming off its wheels; it slams into place
    private void entryCart(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, long hit, boolean landed, float after, float before, int W, int H, long now, float dt) {
        if (this.once("sound")) sound(SoundEvents.MINECART_RIDING, 1.0F, 1.0F);
        float lay = Math.min(1, e / (hit * 0.6F));
        float railY = y + h * 0.42F, endX = x + w * 0.6F;
        float to = endX * lay;
        float rails = landed ? Math.max(0, 1 - after * 1.4F) : 1;
        for (float tx = 0; tx < to; tx += 7) g.fill((int) tx, (int) railY - 3, (int) tx + 3, (int) railY + 4, alpha(0x8A5C34, rails));
        g.fill(0, (int) railY - 2, (int) to, (int) railY - 1, alpha(0xB0B0B8, rails));
        g.fill(0, (int) railY + 2, (int) to, (int) railY + 3, alpha(0xB0B0B8, rails));
        if (!landed) {
            float t = Math.min(1, e / (float) hit);
            if (t > 0.35F) {
                float cx = x * ((t - 0.35F) / 0.65F);
                if (chance(70, dt)) this.add(Kind.DOT, cx - 8, railY, -80 - rnd() * 60, -20 - rnd() * 40, 0.4F, 1.5F, rnd() < 0.5F ? 0xFFFFC040 : 0xFFFF6040, 200, true);
            }
            return;
        }
        if (this.once("land")) {
            this.host.shake(11);
            sound(SoundEvents.ANVIL_LAND, 1.4F, 0.5F);
            sound(SoundEvents.MINECART_INSIDE, 1.2F, 0.6F);
            this.burst(x, railY, 30, 240, 300, 2, new int[]{0xFFFFC040, 0xFFFF6040, 0xFFFFFFFF}, Kind.DOT, true);
            this.burst(x, railY, 10, 160, 400, 3, new int[]{0xFF8A5C34, 0xFFB0B0B8}, Kind.CHUNK, true);
        }
        if (after < 0.4F) {
            float f = after / 0.4F;
            starburst(g, x, y, w * (0.7F + f), 12, alpha(0xFFC040, 1 - f), 8);
            floorRing(g, x, railY, 6 + f * w * 1.5F, alpha(0xFF6040, 1 - f), 40, 2);
        }
    }

    // The Ghast Mother: the sky turns Nether-red; a mournful wail; she drifts down from high above, sobbing; her
    // tears fall as fireballs all round; little ghasts circle her
    private void entryGhast(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, boolean landed, float after, float before, int W, int H, long now, float dt) {
        if (this.once("sound")) {
            sound(SoundEvents.GHAST_SCREAM, 0.6F, 1.0F);
            sound(SoundEvents.GHAST_AMBIENT, 0.5F, 0.8F);
        }
        float red = landed ? Math.max(0, 1 - after) : before;
        g.fillGradient(0, 0, W, H, alpha(0x300404, 0.55F * red), alpha(0x902010, 0.4F * red));
        flames(g, W / 2F, H + 2, W, H * 0.12F * red, now, red, 91);
        // the babies, circling
        int a8 = (int) (230 * red);
        for (int k = 0; k < 4 && a8 > 0; k++) {
            double a = now / 600.0 + k * Math.PI / 2;
            float bx = x + (float) Math.cos(a) * w * 1.2F, by = y - h * 0.3F + (float) Math.sin(a) * h * 0.3F;
            g.fill((int) bx - 4, (int) by - 4, (int) bx + 4, (int) by + 4, (a8 << 24) | 0xF0F0F0);
            g.fill((int) bx - 2, (int) by - 1, (int) bx - 1, (int) by, (a8 << 24) | 0x303030);
            g.fill((int) bx + 1, (int) by - 1, (int) bx + 2, (int) by, (a8 << 24) | 0x303030);
            for (int j = -1; j <= 1; j++) g.fill((int) bx + j * 3, (int) by + 4, (int) bx + j * 3 + 1, (int) by + 8, (a8 << 24) | 0xD0D0D0);
        }
        if (chance(20 * red, dt)) {
            P q = this.add(Kind.DROP, rnd() * W, -6, 0, 120 + rnd() * 60, 1.5F, 2.5F, rnd() < 0.5F ? 0xFFFF7A18 : 0xFFFFC040, 200, true);
            if (q != null) q.drag = 0;
        }
        if (!landed) return;
        if (this.once("land")) {
            this.host.shake(10);
            this.host.flash(0xFFA060);
            sound(SoundEvents.GHAST_SHOOT, 0.6F, 1.0F);
            sound(SoundEvents.FIRECHARGE_USE, 0.7F, 0.8F);
            this.burst(x, y, 40, 240, 120, 2, new int[]{0xFFFF8A20, 0xFFFFD040, 0xFFFFFFFF}, Kind.DOT, true);
            this.burst(x, y, 12, 90, -30, 5, new int[]{0xA0402010}, Kind.SMOKE, true);
        }
        if (after < 0.5F) {
            float f = after / 0.5F;
            ring(g, x, y, 10 + f * W * 0.3F, alpha(0xFF8A20, 1 - f), 70, 3);
        }
    }

    // Warden's Heartbeat: everything goes black; a heartbeat thumps, louder and faster, cyan pulses beating out with
    // it; sculk veins creep in from the edges; then the SONIC BOOM
    private void entryHeartbeat(GuiGraphicsExtractor g, float x, float y, float w, long e, long hit, boolean landed, float after, float before, int W, int H, long now, float dt) {
        float dark = landed ? Math.max(0, 1 - after * 1.1F) : before;
        g.fill(0, 0, W, H, alpha(0x000408, 0.82F * dark));
        if (!landed) {
            float t = Math.min(1, e / (float) hit);
            // beats coming faster: at 0, 40%, 65%, 82%, 94%
            float[] beats = {0F, 0.4F, 0.65F, 0.82F, 0.94F};
            for (int k = 0; k < beats.length; k++) {
                if (t >= beats[k] && this.once("beat" + k)) {
                    sound(SoundEvents.WARDEN_HEARTBEAT, 1.0F + k * 0.08F, 0.8F + k * 0.15F);
                    this.host.shake(2 + k * 2);
                }
                float since = (t - beats[k]) * hit;
                if (since >= 0 && since < 380) {
                    float f = since / 380F;
                    ring(g, x, y, 6 + f * W * (0.15F + k * 0.04F), alpha(0x29DFEB, (1 - f) * 0.9F), 60, 2 + k / 2);
                    PackScreen.glow(g, x, y, w * (1 + k * 0.2F), w * (0.8F + k * 0.15F), alpha(0x29DFEB, 0.25F * (1 - f)));
                }
            }
            // the veins from the four sides
            for (int k = 0; k < 8; k++) {
                float sx = k % 2 == 0 ? (k < 4 ? 0 : W) : W * (k / 8F + 0.06F);
                float sy = k % 2 == 0 ? H * (k / 8F + 0.06F) : (k < 4 ? 0 : H);
                float ex = sx + (x - sx) * 0.4F * t, ey = sy + (y - sy) * 0.4F * t;
                if (t > 0.02F) tendril(g, sx, sy, ex, ey, 3, now / 300F + k, alpha(0x0F6E73, 0.9F));
                if (chance(6, dt)) this.add(Kind.SOUL, ex, ey, 0, -10, 0.6F, 1, 0xFF29DFEB, 0, true);
            }
            return;
        }
        if (this.once("land")) {
            this.host.flash(0xB0FFFF);
            this.host.shake(16);
            sound(SoundEvents.WARDEN_SONIC_BOOM, 1.0F, 1.0F);
            this.burst(x, y, 40, 300, 0, 2, new int[]{0xFF29DFEB, 0xFFB0FFFF}, Kind.SOUL, true);
        }
        if (after < 0.6F) {
            float f = after / 0.6F;
            for (int k = 0; k < 3; k++) ring(g, x, y, 8 + (f + k * 0.12F) * W * 0.45F, alpha(k == 0 ? 0xFFFFFF : 0x29DFEB, Math.max(0, 1 - f - k * 0.15F)), 90, 3);
        }
    }

    // the Ghast Mother's end-of-turn tear: a fireball drops from her eye in a long arc, a trail of burning tears, and
    // bursts on its target
    private void useGhastTear(GuiGraphicsExtractor g, float[] src, List<float[]> targets, long ms, long lead, float t, boolean hit, long now, float dt, float tw, float th) {
        if (targets.isEmpty()) return;
        float[] at = targets.getFirst();
        float[] eye = onArt(src[0], src[1], tw, th, 0.36F, 0.30F);
        if (!hit) {
            float x = eye[0] + (at[0] - eye[0]) * t, y = eye[1] + (at[1] - eye[1]) * t - (float) Math.sin(t * Math.PI) * th * 0.8F;
            if (chance(60, dt)) this.add(Kind.DROP, x, y, (rnd() - 0.5F) * 10, 20, 0.5F, 1.5F, 0xFFFF7A18, 300, true);
            fireball(g, x, y, tw * 0.18F, now);
            return;
        }
        if (this.once("hit")) {
            this.host.shake(7);
            sound(SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 0.5F);
            this.burst(at[0], at[1], 30, 220, -40, 2, new int[]{0xFFFFB040, 0xFFFF6010, 0xFFFFE060}, Kind.DOT, true);
            this.burst(at[0], at[1], 8, 80, -30, 5, new int[]{0xA0402010}, Kind.SMOKE, true);
        }
        float f = Math.min(1, (ms - lead) / 400F);
        if (f < 1) ring(g, at[0], at[1], 6 + f * tw, alpha(0xFF8A20, 1 - f), 40, 3);
        flames(g, at[0], at[1] + th * 0.5F, tw * 0.8F, th * 0.5F, now, Math.max(0, 1 - (ms - lead) / 800F), 13);
    }

    // the Volcano erupting (and blowing its top): lava bombs arc out of it to every unit it hits, the screen glowing
    private void useEruption(GuiGraphicsExtractor g, float[] src, List<float[]> targets, long ms, long lead, float t, boolean hit, long now, float dt, float tw, float th, int W, int H) {
        float heat = !hit ? t : Math.max(0, 1 - (ms - lead) / 700F);
        g.fillGradient(0, 0, W, H, alpha(0x300800, 0.3F * heat), alpha(0xA03008, 0.3F * heat));
        if (!hit) {
            if (chance(30, dt)) this.add(Kind.SMOKE, src[0], src[1] - th * 0.3F, (rnd() - 0.5F) * 20, -40, 1.0F, 4, 0xA0302018, -8, true);
            int k = 0;
            for (float[] at : targets) {
                float tt = Math.max(0, Math.min(1, t * 1.3F - (k++ % 5) * 0.06F));
                float x = src[0] + (at[0] - src[0]) * tt, y = src[1] + (at[1] - src[1]) * tt - (float) Math.sin(tt * Math.PI) * H * 0.3F;
                fireball(g, x, y, tw * 0.1F, now);
            }
            if (this.once("blow")) this.host.shake(5);
            return;
        }
        if (this.once("hit")) {
            this.host.shake(12);
            this.host.flash(0xFF8030);
            sound(SoundEvents.GENERIC_EXPLODE.value(), 0.7F, 0.8F);
            sound(SoundEvents.LAVA_POP, 0.6F, 1.0F);
            this.fountain(src[0], src[1] - th * 0.3F, 20, 300, 500, 2, new int[]{0xFFFF8A20, 0xFFFFD040}, Kind.DOT);
            for (float[] at : targets) this.burst(at[0], at[1], 14, 160, 200, 2, new int[]{0xFFFF8A20, 0xFFFFD040, 0xFFFF4010}, Kind.DOT, true);
        }
        for (float[] at : targets) flames(g, at[0], at[1] + th * 0.5F, tw * 0.7F, th * 0.45F, now, heat, (long) at[0]);
    }

    // Warden's Heartbeat on its prey: the dark, its heart pounding (cyan rings off it), then the SONIC BOOM: a beam of
    // rings tearing down onto it
    private void useHeartbeat(GuiGraphicsExtractor g, float[] src, List<float[]> targets, long ms, long lead, float t, boolean hit, long now, float dt, float tw, float th, int W, int H) {
        if (targets.isEmpty()) return;
        float[] at = targets.getFirst();
        float dark = !hit ? t : Math.max(0, 1 - (ms - lead) / 700F);
        g.fill(0, 0, W, H, alpha(0x000408, 0.7F * dark));
        if (!hit) {
            int beat = (int) (t * 4);
            if (this.once("b" + beat)) sound(SoundEvents.WARDEN_HEARTBEAT, 1.0F + beat * 0.1F, 1.0F);
            float f = (t * 4) % 1;
            ring(g, at[0], at[1], tw * 0.4F + f * tw, alpha(0x29DFEB, 1 - f), 50, 2);
            PackScreen.glow(g, at[0], at[1], tw * (0.8F + 0.3F * (1 - f)), th * 0.6F, alpha(0x29DFEB, 0.3F * (1 - f)));
            return;
        }
        if (this.once("boom")) {
            this.host.shake(15);
            this.host.flash(0xB0FFFF);
            sound(SoundEvents.WARDEN_SONIC_BOOM, 1.0F, 1.0F);
            this.burst(at[0], at[1], 40, 260, 0, 2, new int[]{0xFF29DFEB, 0xFFB0FFFF, 0xFFFFFFFF}, Kind.SOUL, true);
        }
        float f = Math.min(1, (ms - lead) / 500F);
        if (f < 1) {
            // the beam of rings from the top of the screen down onto it
            for (int k = 0; k < 7; k++) ring(g, at[0], at[1] * (k / 7F), tw * 0.25F + k * 2, alpha(0x29DFEB, (1 - f) * (0.4F + k * 0.08F)), 30, 2);
            line(g, at[0], 0, at[0], at[1], Math.max(1, (int) (6 * (1 - f))), alpha(0xB0FFFF, 1 - f));
            ring(g, at[0], at[1], 8 + f * tw * 1.6F, alpha(0xFFFFFF, 1 - f), 60, 3);
        }
    }

    // the Lost Miner's dig: his pickaxe hacks at the table, stone and ore flying, and three cards come up out of it
    private void useDig(GuiGraphicsExtractor g, float[] src, long ms, long lead, float t, boolean hit, long now, float dt, float tw, float th) {
        float bx = src[0], by = src[1] + th * 0.55F;
        if (!hit) {
            double ang = -0.9 + Math.abs(Math.sin(ms / 110.0)) * 1.4;
            pickaxe(g, bx + tw * 0.3F, by - th * 0.4F, tw * 0.6F, (float) ang);
            if (this.once("chip" + ms / 220)) {
                sound(SoundEvents.STONE_HIT, 0.9F, 0.8F);
                this.burst(bx, by, 8, 140, 380, 2, new int[]{0xFF7F7F7F, 0xFF5A5A5A, 0xFF60D8FF, 0xFFFFD060}, Kind.CHUNK, true);
            }
            return;
        }
        if (this.once("dug")) {
            sound(SoundEvents.STONE_BREAK, 0.8F, 1.0F);
            sound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.2F, 0.6F);
            this.burst(bx, by, 20, 200, 300, 2, new int[]{0xFFFFD060, 0xFF60D8FF, 0xFF40E060}, Kind.STAR, true);
        }
        float f = Math.min(1, (ms - lead) / 500F);
        int a8 = (int) (255 * Math.max(0, Math.min(1, 2 - f * 2)));
        for (int k = -1; k <= 1 && a8 > 0; k++) {
            float cx = bx + k * tw * 0.45F, cy = by - f * th * (0.8F + (k == 0 ? 0.2F : 0));
            g.fill((int) (cx - tw * 0.16F), (int) (cy - th * 0.22F), (int) (cx + tw * 0.16F), (int) (cy + th * 0.22F), (a8 << 24) | 0x3A2A5A);
            g.fill((int) (cx - tw * 0.13F), (int) (cy - th * 0.19F), (int) (cx + tw * 0.13F), (int) (cy + th * 0.19F), (a8 << 24) | 0x7A5AB0);
        }
    }

    // the Endless Minecart's run: it rockets across the table along its rails, sparks streaming, and a card flies off it
    private void useCartRun(GuiGraphicsExtractor g, float[] src, long ms, long lead, float t, boolean hit, float dt, float th, int W) {
        float railY = src[1] + th * 0.45F;
        g.fill(0, (int) railY - 2, W, (int) railY - 1, 0xC0B0B0B8);
        g.fill(0, (int) railY + 2, W, (int) railY + 3, 0xC0B0B0B8);
        if (!hit) {
            float x = -20 + (W + 40) * t;
            // the cart: an iron box on wheels
            g.fill((int) x - 12, (int) railY - 16, (int) x + 12, (int) railY - 2, 0xFF6A6A72);
            g.fill((int) x - 10, (int) railY - 14, (int) x + 10, (int) railY - 8, 0xFF2A2A30);
            g.fill((int) x - 9, (int) railY - 2, (int) x - 5, (int) railY + 2, 0xFF202020);
            g.fill((int) x + 5, (int) railY - 2, (int) x + 9, (int) railY + 2, 0xFF202020);
            if (chance(90, dt)) this.add(Kind.DOT, x - 10, railY, -60 - rnd() * 60, -20 - rnd() * 30, 0.35F, 1.5F, rnd() < 0.5F ? 0xFFFFC040 : 0xFFFF6040, 200, true);
            return;
        }
        if (this.once("off")) {
            sound(SoundEvents.ITEM_PICKUP, 0.8F, 1.0F);
            this.burst(src[0], src[1], 16, 160, 100, 2, new int[]{0xFFFFC040, 0xFFFFFFFF}, Kind.STAR, true);
        }
    }

    private void useSnatch(GuiGraphicsExtractor g, float[] src, List<float[]> targets, long ms, long lead, float t, boolean hit, long now) {
        for (float[] at : targets) {
            float reach = hit ? Math.max(0, 1 - (ms - lead) / 400F) : t;
            float tx = src[0] + (at[0] - src[0]) * reach, ty = src[1] + (at[1] - src[1]) * reach;
            if (reach > 0.02F) {
                tendril(g, src[0], src[1], tx, ty, 8, now / 120F, 0xF0080410);
                tendril(g, src[0], src[1], tx, ty, 3, now / 120F, 0xFF2A1030);
                for (int k = -1; k <= 1; k++) {
                    double a = Math.atan2(ty - src[1], tx - src[0]) + k * 0.6F;
                    line(g, tx, ty, tx + (float) Math.cos(a) * 9, ty + (float) Math.sin(a) * 9, 2, 0xFF080410);
                }
            }
        }
        if (hit && this.once("hit")) {
            sound(SoundEvents.ENDERMAN_TELEPORT, 0.7F, 1.0F);
            this.host.shake(7);
            for (float[] at : targets) {
                this.burst(at[0], at[1], 30, 180, 40, 1, new int[]{0xFFFF80B0, 0xFFFFC0D8}, Kind.PETAL, true);
                this.burst(at[0], at[1], 20, 140, 0, 4, new int[]{0xD0000000}, Kind.SMOKE, true);
            }
        }
    }

    // a Llama's spit: a glob lobbed in an arc, splat
    private void useSpit(GuiGraphicsExtractor g, float[] src, List<float[]> targets, long ms, long lead, float t, boolean hit, float dt) {
        if (!hit) {
            for (float[] at : targets) {
                float x = src[0] + (at[0] - src[0]) * t, y = src[1] + (at[1] - src[1]) * t - (float) Math.sin(t * Math.PI) * 60;
                disk(g, x, y, 3, 2.5F, 0xF0E8F0D8);
                g.fill((int) x - 1, (int) y - 2, (int) x + 1, (int) y, 0xFFFFFFFF);
                if (chance(60, dt)) this.add(Kind.DOT, x, y, (rnd() - 0.5F) * 20, 0, 0.4F, 1, 0xE0D8E8C0, 200, true);
            }
            return;
        }
        if (this.once("hit")) {
            sound(SoundEvents.SLIME_SQUISH, 1.3F, 0.8F);
            for (float[] at : targets) this.burst(at[0], at[1], 20, 140, 260, 2, new int[]{0xF0E8F0D8, 0xF0C8D8B0}, Kind.DROP, true);
        }
        if (ms < lead + 400) {
            float f = (ms - lead) / 400F;
            for (float[] at : targets) disk(g, at[0], at[1], 6 + f * 6, 3 + f * 2, alpha(0xD8E8C0, 0.8F * (1 - f)));
        }
    }

    // the Busy Bee's sting: a stinger darts out, comic impact
    private void useSting(GuiGraphicsExtractor g, float[] src, List<float[]> targets, long ms, long lead, float t, boolean hit, float dt, float tw) {
        if (!hit) {
            for (float[] at : targets) {
                float x = src[0] + (at[0] - src[0]) * t, y = src[1] + (at[1] - src[1]) * t;
                double a = Math.atan2(at[1] - src[1], at[0] - src[0]);
                line(g, x, y, x - (float) Math.cos(a) * 8, y - (float) Math.sin(a) * 8, 2, 0xFF2A2A2A);
                if (chance(80, dt)) this.add(Kind.DOT, x, y, 0, 0, 0.3F, 1, 0xFFFFC020, 0, true);
            }
            return;
        }
        if (this.once("hit")) {
            this.host.shake(5);
            for (float[] at : targets) this.burst(at[0], at[1], 16, 160, 0, 2, new int[]{0xFFFFC020, 0xFFFFFFFF}, Kind.STAR, true);
        }
        if (ms < lead + 350) {
            float f = (ms - lead) / 350F;
            for (float[] at : targets) starburst(g, at[0], at[1], tw * (0.5F + f * 0.4F), 10, alpha(0xFFC020, 1 - f), 6);
        }
    }

    // the Busy Bee's healing: a bee carries honey over, drops of it falling on its friends
    private void useHoney(GuiGraphicsExtractor g, float[] src, List<float[]> targets, float t, boolean hit, long now, float dt) {
        for (float[] at : targets) {
            if (!hit && chance(30, dt)) this.add(Kind.DROP, at[0] + (rnd() - 0.5F) * 16, at[1] - 30 - rnd() * 20, 0, 40, 0.6F, 3, 0xFFFFB020, 200, true);
            if (!hit) bee(g, src[0] + (at[0] - src[0]) * t, src[1] + (at[1] - src[1]) * t - (float) Math.sin(t * Math.PI) * 30, now, at[0] < src[0], 1);
        }
        if (hit && this.once("hit")) {
            sound(SoundEvents.HONEY_DRINK.value(), 1.2F, 0.7F);
            for (float[] at : targets) {
                this.burst(at[0], at[1], 10, 80, 200, 3, new int[]{0xFFFFB020, 0xFFFFD060}, Kind.DROP, true);
                this.add(Kind.HEART, at[0], at[1], 0, -30, 1.0F, 1, 0xFFFF7090, 0, true);
            }
        }
    }

    // the Undying Captain's Death Knell: a totem pops over its spot, and it flies back to its owner's hand
    private void useTotemBack(GuiGraphicsExtractor g, int side, float[] src, long ms, long lead, float t, boolean hit, float tw, int W, int H) {
        if (!hit) {
            totem(g, src[0], src[1] - t * 20, Math.max(2, tw / 12) * (1 + t * 1.5F), (float) Math.cos(ms / 50.0), 255);
            return;
        }
        if (this.once("hit")) {
            this.host.flash(0xE8FFB0);
            this.burst(src[0], src[1] - 20, 70, 300, 160, 3, new int[]{0xFF60E060, 0xFFFFE040, 0xFFB8FF60}, Kind.STAR, true);
        }
        float f = Math.min(1, (ms - lead) / 450F);
        if (f < 1) {
            float hx = W / 2F, hy = side == 0 ? H + 20 : -20;
            float x = src[0] + (hx - src[0]) * f, y = src[1] + (hy - src[1]) * f;
            float s = tw * (1 - f * 0.5F);
            art(g, TradingCard.UNDYING_CAPTAIN, x, y, s, s * 75 / 110, alpha(0xFFFFFF, 1 - f * 0.5F));
            frame(g, x, y, s, s * 75 / 110, 1, alpha(0xFFE040, 1 - f));
        }
    }

    // the Cursed Tome's curse: its eye opens, a green-black beam of runes reaches the unit, which withers
    private void useCurse(GuiGraphicsExtractor g, float[] src, List<float[]> targets, long ms, long lead, float t, boolean hit, long now, float tw, float th) {
        var font = Minecraft.getInstance().font;
        float open = Math.min(1, t * 2.5F) * (hit ? Math.max(0, 1 - (ms - lead) / 400F) : 1);
        PackScreen.glow(g, src[0], src[1], tw * 1.4F, th, alpha(0x30D080, 0.4F * open));
        eye(g, src[0], src[1], Math.max(5, tw * 0.22F), open, 0xFF30D080);
        float reach = Math.max(0, (t - 0.35F) / 0.65F);
        if (!hit && reach > 0) {
            for (float[] at : targets) {
                float tx = src[0] + (at[0] - src[0]) * reach, ty = src[1] + (at[1] - src[1]) * reach;
                line(g, src[0], src[1], tx, ty, 4, 0xB0100818);
                line(g, src[0], src[1], tx, ty, 2, 0xE030D080);
                for (int k = 0; k < 4; k++) {
                    float rr = ((now / 400F) + k / 4F) % 1 * reach;
                    g.text(font, RUNES[k * 5 % RUNES.length], (int) (src[0] + (at[0] - src[0]) * rr) - 3, (int) (src[1] + (at[1] - src[1]) * rr) - 10, 0xFF60FFB0, false);
                }
            }
        }
        if (hit && this.once("hit")) {
            sound(SoundEvents.WITHER_SHOOT, 1.4F, 0.4F);
            for (float[] at : targets) {
                this.burst(at[0], at[1], 20, 90, -20, 4, new int[]{0xC0101014, 0xB0202024}, Kind.SMOKE, true);
                this.burst(at[0], at[1], 10, 100, -20, 8, new int[]{0xFF60FFB0, 0xFFB070F0}, Kind.GLYPH, true);
            }
        }
    }

    // the Gentle Enderman's gift: a poppy floats from it to its owner's hand, petals trailing
    private void useGift(int side, float[] src, float t, boolean hit, float tw, GuiGraphicsExtractor g) {
        int W = this.host.width(), H = this.host.height();
        float hx = W / 2F, hy = side == 0 ? H - 20 : 20;
        if (!hit) {
            float x = src[0] + (hx - src[0]) * t, y = src[1] + (hy - src[1]) * t - (float) Math.sin(t * Math.PI) * 40;
            int pp = Math.max(1, (int) (tw / 20));
            flower(g, x, y + 4 * pp, pp, 0xFFE83A2A, 1);
            if (rnd() < 0.3F) this.add(Kind.PETAL, x, y, 0, 10, 1.0F, 1, 0xFFE83A2A, 0, true);
            if (rnd() < 0.3F) this.add(Kind.DOT, x, y, (rnd() - 0.5F) * 20, (rnd() - 0.5F) * 20, 0.5F, 1, 0xFFCC66FF, 0, true);
            return;
        }
        if (this.once("hit")) {
            sound(SoundEvents.ITEM_PICKUP, 1.0F, 0.8F);
            this.burst(hx, hy, 14, 100, 60, 1, new int[]{0xFFE83A2A, 0xFFFF7050}, Kind.PETAL, true);
        }
    }

    // the Goat's and Home's healing: hearts drifting over to who they heal (snowflakes, or embers, with them)
    private void useHearts(TradingCard c, float[] src, List<float[]> targets, long ms, long lead, float t, boolean hit, float dt) {
        boolean goat = c == TradingCard.MOUNTAIN_GOAT;
        for (float[] at : targets) {
            if (!hit && chance(14, dt)) {
                float life = Math.max(0.15F, (lead - ms) / 1000F);
                this.toward(Kind.HEART, src[0] + (rnd() - 0.5F) * 10, src[1] + (rnd() - 0.5F) * 10, at[0], at[1], life, 1, goat ? 0xFFFF8090 : 0xFFFF6A50);
            }
            if (!hit && chance(30, dt)) {
                float x = src[0] + (at[0] - src[0]) * t, y = src[1] + (at[1] - src[1]) * t;
                this.add(goat ? Kind.FLAKE : Kind.DOT, x, y, (rnd() - 0.5F) * 20, -10, 0.6F, 1, goat ? 0xFFFFFFFF : 0xFFFFB040, 0, true);
            }
        }
        if (hit && this.once("hit")) {
            sound(SoundEvents.PLAYER_LEVELUP, 1.6F, 0.4F);
            for (float[] at : targets) this.burst(at[0], at[1], 12, 90, -20, 1, new int[]{0xFFFF8090, 0xFFFFFFFF}, Kind.HEART, true);
        }
    }

    // Pigbat's Gold Rush (its Death Knell): its bats scatter; gold coins stream to its owner's Nether
    private void useGoldRush(int side, float[] src, long ms, float dt, float tw) {
        if (this.once("hit")) {
            sound(SoundEvents.BAT_DEATH, 1.2F, 0.6F);
            sound(SoundEvents.PIGLIN_CELEBRATE, 1.3F, 0.7F);
            for (int k = 0; k < 8; k++) {
                double a = rnd() * Math.PI * 2;
                P q = this.add(Kind.BAT, src[0], src[1], (float) Math.cos(a) * 140, (float) Math.sin(a) * 90 - 50, 1.0F, Math.max(1, tw / 25), 0xFFFFFFFF, 0, true);
                if (q != null) q.drag = 0.2F;
            }
            this.fountain(src[0], src[1], 18, 260, 520, Math.max(3, tw / 14), new int[]{0xFFFFD84A}, Kind.COIN);
        }
        float[] to = this.host.plate(side);
        if (ms < 650 && chance(30, dt)) this.toward(Kind.COIN, src[0] + (rnd() - 0.5F) * 10, src[1], to[0] + (rnd() - 0.5F) * 20, to[1], 0.45F, Math.max(2, tw / 18), 0xFFFFD84A);
        if (ms > 400 && this.once("ding")) sound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F, 0.8F);
    }

    // ── the Raid Captain and the Hawkeye Wither ──

    // a crossbow bolt / arrow: its tip at (x, y), pointing at angle a
    private static void arrow(GuiGraphicsExtractor g, float x, float y, double a, float len, int shaft, int head, int fletch) {
        float cx = (float) Math.cos(a), cy = (float) Math.sin(a);
        line(g, x - cx * len, y - cy * len, x, y, 1, shaft);
        line(g, x - cx * 3, y - cy * 3, x, y, 2, head);
        float bx = x - cx * len, by = y - cy * len;
        line(g, bx, by, bx - cx * 3 - cy * 2, by - cy * 3 + cx * 2, 1, fletch);
        line(g, bx, by, bx - cx * 3 + cy * 2, by - cy * 3 - cx * 2, 1, fletch);
    }

    // the Raid Captain's banner (the Ominous Banner): a pole, black cloth with the grey illager face, waving
    private static void banner(GuiGraphicsExtractor g, float x, float foot, float p, float wave, int a) {
        if (a <= 0) return;
        int A = a << 24;
        int P = Math.max(1, (int) p);
        int pole = (int) (34 * p);
        g.fill((int) x - P, (int) foot - pole, (int) x + P, (int) foot, A | 0x6A4424);
        g.fill((int) x - 6 * P, (int) foot - pole, (int) x + 9 * P, (int) foot - pole + P, A | 0x6A4424);
        for (int col = 0; col < 14; col++) {
            float sway = (float) Math.sin(wave + col * 0.5F) * col * 0.25F * p;
            int cx = (int) (x - 5 * p + col * p), top = (int) (foot - pole + 2 * p + sway);
            int len = (int) ((18 + (col % 3 == 0 ? 2 : 0)) * p);
            g.fill(cx, top, cx + P, top + len, A | 0x1A1A1E);
            // the face: grey, two dark eyes, a long nose
            if (col >= 3 && col <= 10) g.fill(cx, top + (int) (4 * p), cx + P, top + (int) (11 * p), A | 0x9A9A9A);
            if (col == 4 || col == 5 || col == 8 || col == 9) g.fill(cx, top + (int) (6 * p), cx + P, top + (int) (7 * p), A | 0xF0F0F0);
            if (col == 6 || col == 7) g.fill(cx, top + (int) (7 * p), cx + P, top + (int) (10 * p), A | 0x6A6A6A);
            if (col >= 4 && col <= 9) g.fill(cx, top + (int) (13 * p), cx + P, top + (int) (14 * p), A | 0x9A9A9A);
        }
    }

    // a bow drawn back, its string pulled to (sx, sy), facing angle a
    private static void bow(GuiGraphicsExtractor g, float x, float y, double a, float size, float pull, int a8) {
        int A = a8 << 24;
        float nx = (float) -Math.sin(a), ny = (float) Math.cos(a), fx = (float) Math.cos(a), fy = (float) Math.sin(a);
        float tx1 = x + nx * size, ty1 = y + ny * size, tx2 = x - nx * size, ty2 = y - ny * size;
        float mx = x + fx * size * 0.35F, my = y + fy * size * 0.35F;
        line(g, tx1, ty1, mx, my, 2, A | 0x6A4424);
        line(g, mx, my, tx2, ty2, 2, A | 0x6A4424);
        float sx = x - fx * size * 0.6F * pull, sy = y - fy * size * 0.6F * pull;
        line(g, tx1, ty1, sx, sy, 1, A | 0xE0D8F0);
        line(g, sx, sy, tx2, ty2, 1, A | 0xE0D8F0);
    }

    // The Raid Captain: the sky goes red with fire; burning houses at both sides; the raid horn; a volley of crossbow
    // bolts rains in; his banner plants itself and he storms in under it
    private void entryRaid(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, long hit, boolean landed, float after, float before, int W, int H, long now, float dt) {
        if (this.once("sound")) {
            sound(SoundEvents.RAID_HORN.value(), 1.0F, 0.9F);
            sound(SoundEvents.PILLAGER_CELEBRATE, 0.8F, 0.9F);
        }
        float fire = landed ? Math.max(0, 1 - after * 1.1F) : before;
        g.fillGradient(0, 0, W, H, alpha(0x200808, 0.55F * fire), alpha(0xD04010, 0.35F * fire));
        // the burning village
        for (int s = -1; s <= 1; s += 2) {
            float hx = W / 2F + s * W * 0.36F, foot = H * 0.78F;
            cottage(g, hx, foot, Math.max(1, W / 220F), Math.min(1, fire * 1.4F), true);
            flames(g, hx, foot - 18 * Math.max(1, W / 220F), 44, 30 * fire, now, fire, 31 + s);
            if (chance(10 * fire, dt)) this.add(Kind.DOT, hx + (rnd() - 0.5F) * 40, foot - 30, (rnd() - 0.5F) * 10, -40 - rnd() * 30, 1.2F, 1.5F, rnd() < 0.5F ? 0xFFFF8A20 : 0xFFFFD040, -10, true);
            if (chance(4 * fire, dt)) this.add(Kind.SMOKE, hx, foot - 50, (rnd() - 0.5F) * 8, -16, 2.0F, 4, 0x80302020, -6, true);
        }
        flames(g, W / 2F, H + 2, W, H * 0.08F * fire, now, fire, 77);
        if (!landed) {
            float t = Math.min(1, e / (float) hit);
            // the volley: bolts streaking down from the top left, one wave after another
            Random r = new Random(e / 160);
            for (int k = 0; k < 7; k++) {
                float sx = r.nextFloat() * W * 0.8F, prog = (e % 160) / 160F + k * 0.13F;
                prog -= (float) Math.floor(prog);
                float bx = sx + prog * W * 0.35F, by = -20 + prog * H * 0.9F;
                arrow(g, bx, by, Math.atan2(H * 0.9F, W * 0.35F), 12, 0xFF8A5C34, 0xFFB0B0B8, 0xFFE0E0E0);
            }
            if (this.once("twang" + e / 220)) sound(SoundEvents.CROSSBOW_SHOOT, 1.0F + rnd() * 0.3F, 0.5F);
            // the banner, swinging down into the ground behind his spot
            float drop = 1 - t;
            banner(g, x - w * 0.55F, y + h * 0.45F - drop * H * 0.5F, Math.max(1, w / 30), now / 180F, 255);
            return;
        }
        if (this.once("land")) {
            this.host.shake(13);
            this.host.flash(0xFFB080);
            sound(SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 0.5F);
            sound(SoundEvents.VINDICATOR_CELEBRATE, 0.9F, 1.0F);
            this.burst(x, y + h * 0.4F, 30, 280, 440, 3, new int[]{0xFF8A5C34, 0xFF6A4424, 0xFF5D9E3A, 0xFF7F7F7F}, Kind.CHUNK, true);
            this.burst(x, y, 30, 240, -40, 2, new int[]{0xFFFF6020, 0xFFFFC040, 0xFFFF3020}, Kind.DOT, true);
        }
        banner(g, x - w * 0.55F, y + h * 0.45F, Math.max(1, w / 30), now / 180F, (int) (255 * Math.max(0, 1 - after * 1.3F)));
        if (after < 0.45F) {
            float f = after / 0.45F;
            starburst(g, x, y, w * (0.8F + f), 14, alpha(0xFF5030, 1 - f), 4);
            floorRing(g, x, y + h * 0.45F, 6 + f * w * 1.6F, alpha(0xFF8A20, 1 - f), 40, 2);
        }
    }

    // The Hawkeye Wither: the lights die; Nether lava glows below, purple soul fire flickering; a violet eye opens in the
    // dark; a crack of purple lightning splits it, the bowstring creaks back... and he looses, appearing with the shot
    private void entryHawkeye(GuiGraphicsExtractor g, float x, float y, float w, float h, long e, long hit, boolean landed, float after, float before, int W, int H, long now, float dt) {
        if (this.once("sound")) {
            sound(SoundEvents.WITHER_SKELETON_AMBIENT, 0.6F, 1.0F);
            sound(SoundEvents.AMBIENT_CAVE.value(), 0.8F, 0.6F);
        }
        float dark = landed ? Math.max(0, 1 - after * 1.1F) : before;
        g.fill(0, 0, W, H, alpha(0x08040C, 0.7F * dark));
        g.fillGradient(0, (int) (H * 0.7F), W, H, alpha(0x000000, 0), alpha(0xE05010, 0.45F * dark));
        if (chance(10 * dark, dt)) this.add(Kind.SOUL, rnd() * W, H * (0.75F + rnd() * 0.2F), (rnd() - 0.5F) * 6, -22, 1.6F, 1.5F, 0xFFB050FF, -4, true);
        if (chance(6 * dark, dt)) this.add(Kind.CHUNK, rnd() * W, -6, 0, 30 + rnd() * 20, 2.0F, 2, 0xFF3A2A30, 40, true);
        float[] eye = {x, y - h * 0.2F};
        if (!landed) {
            float t = Math.min(1, e / (float) hit);
            float open = Math.min(1, t * 2.2F);
            PackScreen.glow(g, eye[0], eye[1], 30 * open, 20 * open, alpha(0xB050FF, 0.5F * open));
            flare(g, eye[0], eye[1], w * 0.6F * open, open, 0xC070FF);
            if (t > 0.35F) {
                // the purple lightning across his eye, as in the picture
                float c = Math.min(1, (t - 0.35F) / 0.2F);
                bolt(g, eye[0] - w * 0.9F * c, eye[1] - h * 0.9F * c, eye[0] + w * 0.9F * c, eye[1] + h * 0.9F * c, e / 70, 0x90A040FF, 0xFFF0D8FF, 1.5F);
                if (this.once("crack")) sound(SoundEvents.LIGHTNING_BOLT_IMPACT, 1.6F, 0.4F);
            }
            if (t > 0.55F) {
                // the bow drawing back, the arrow's head burning violet
                float pull = Math.min(1, (t - 0.55F) / 0.4F);
                if (this.once("draw")) sound(SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), 0.7F, 0.9F);
                bow(g, x + w * 0.2F, y, 0, h * 0.55F, pull, 255);
                float tipX = x + w * 0.2F + h * 0.3F;
                arrow(g, tipX, y, 0, h * 0.3F + h * 0.33F * pull, 0xFF8A5C34, 0xFFE0B0FF, 0xFFD0D0D0);
                flare(g, tipX, y, 6 + 10 * pull, pull, 0xB050FF);
            }
            return;
        }
        if (this.once("land")) {
            this.host.shake(9);
            this.host.flash(0xD8A0FF);
            sound(SoundEvents.ARROW_SHOOT, 0.6F, 1.0F);
            sound(SoundEvents.WITHER_SHOOT, 1.2F, 0.6F);
            this.burst(x, y, 36, 240, 0, 2, new int[]{0xFFB050FF, 0xFFE0B0FF, 0xFF2A2030}, Kind.STAR, true);
            this.burst(x, y, 10, 90, -30, 5, new int[]{0xA0301838}, Kind.SMOKE, true);
        }
        if (after < 0.5F) {
            float f = after / 0.5F;
            // the shot leaving: a violet streak across the screen
            float sx = x + w * 0.4F + f * W;
            line(g, x + w * 0.4F + f * W * 0.6F, y, sx, y, 3, alpha(0xE0B0FF, 1 - f));
            line(g, x + w * 0.4F + f * W * 0.3F, y, sx, y, 1, alpha(0xFFFFFF, 1 - f));
            ring(g, x, y, 10 + f * w * 1.5F, alpha(0xB050FF, 1 - f), 50, 2);
            skull(g, x, y - h * 0.7F - f * 10, (int) Math.max(6, w * 0.3F), false, (int) (255 * (1 - f)));
        }
    }

    // the Raid Captain's Bad Omen: the raid horn, his banner flashes up over him, red war-light runs out to his units,
    // each gets a flash of +1/+1
    private void useWarHorn(GuiGraphicsExtractor g, float[] src, List<float[]> targets, long ms, long lead, float t, boolean hit, long now, float dt, float tw, float th) {
        float p = Math.max(1, tw / 30);
        if (!hit) {
            banner(g, src[0], src[1] - th * 0.3F + (1 - t) * 20, p, now / 150F, (int) (255 * Math.min(1, t * 2)));
            PackScreen.glow(g, src[0], src[1], tw * (0.6F + t), th * (0.5F + t), alpha(0xFF3020, 0.3F * t));
            if (chance(30, dt)) this.add(Kind.DOT, src[0] + (rnd() - 0.5F) * tw, src[1] + th * 0.4F, (rnd() - 0.5F) * 10, -40, 0.7F, 1.5F, 0xFFFF6020, 0, true);
            return;
        }
        if (this.once("hit")) {
            this.host.shake(6);
            sound(SoundEvents.RAID_HORN.value(), 1.2F, 0.6F);
            sound(SoundEvents.PILLAGER_CELEBRATE, 1.0F, 0.8F);
            for (float[] at : targets) {
                this.burst(at[0], at[1], 14, 140, -30, 2, new int[]{0xFFFF5030, 0xFFFFA030}, Kind.DOT, true);
                this.burst(at[0], at[1], 6, 90, 0, 2, new int[]{0xFFFFFFFF}, Kind.STAR, true);
            }
        }
        float f = Math.min(1, (ms - lead) / 600F);
        if (f >= 1) return;
        banner(g, src[0], src[1] - th * 0.3F, p, now / 150F, (int) (255 * (1 - f)));
        var font = Minecraft.getInstance().font;
        for (float[] at : targets) {
            line(g, src[0], src[1], src[0] + (at[0] - src[0]) * Math.min(1, f * 3), src[1] + (at[1] - src[1]) * Math.min(1, f * 3), 2, alpha(0xFF4020, 0.8F * (1 - f)));
            CardArt.outlined(g, font, "+1/+1", at[0], at[1] - th * 0.5F - f * 14, 1.0F, alpha(0xFF7050, 1 - f));
        }
    }

    // the Hawkeye Wither's Wither Arrow: he draws, a violet arrow streaks to its target trailing soul fire; it hits with
    // a wither skull and the unit goes black at the edges
    private void useWitherArrow(GuiGraphicsExtractor g, float[] src, List<float[]> targets, long ms, long lead, float t, boolean hit, long now, float dt, float tw, float th) {
        if (targets.isEmpty()) return;
        float[] at = targets.getFirst();
        double a = Math.atan2(at[1] - src[1], at[0] - src[0]);
        if (!hit) {
            float draw = Math.min(1, t * 2.5F);
            if (t < 0.4F) {
                bow(g, src[0], src[1], a, th * 0.45F, draw, 255);
                flare(g, src[0], src[1], tw * 0.5F * draw, draw, 0xB050FF);
                return;
            }
            float f = (t - 0.4F) / 0.6F;
            float x = src[0] + (at[0] - src[0]) * f, y = src[1] + (at[1] - src[1]) * f;
            arrow(g, x, y, a, 16, 0xFF8A5C34, 0xFFE0B0FF, 0xFFD0D0D0);
            flare(g, x, y, 10, 1, 0xB050FF);
            if (chance(90, dt)) this.add(Kind.SOUL, x, y, (rnd() - 0.5F) * 10, -10, 0.5F, 1.2F, 0xFFB050FF, 0, true);
            if (this.once("loose")) sound(SoundEvents.ARROW_SHOOT, 0.7F, 1.0F);
            return;
        }
        if (this.once("hit")) {
            this.host.shake(8);
            this.host.flash(0xC090FF);
            sound(SoundEvents.ARROW_HIT, 0.8F, 1.0F);
            sound(SoundEvents.WITHER_SHOOT, 1.4F, 0.6F);
            this.burst(at[0], at[1], 24, 200, 0, 2, new int[]{0xFFB050FF, 0xFFE0B0FF, 0xFF1A1020}, Kind.STAR, true);
            this.burst(at[0], at[1], 8, 70, -30, 4, new int[]{0xA0201028}, Kind.SMOKE, true);
        }
        float f = Math.min(1, (ms - lead) / 500F);
        if (f >= 1) return;
        skull(g, at[0], at[1] - th * 0.5F - f * 12, (int) Math.max(6, tw * 0.3F), false, (int) (255 * (1 - f)));
        ring(g, at[0], at[1], 6 + f * tw, alpha(0x8040C0, 1 - f), 40, 3);
        frame(g, at[0], at[1], tw * (1 + f * 0.1F), th * (1 + f * 0.1F), 2, alpha(0x1A1020, 0.8F * (1 - f)));
    }
}
