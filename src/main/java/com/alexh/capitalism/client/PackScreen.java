package com.alexh.capitalism.client;

import com.alexh.capitalism.cards.Serial;
import com.alexh.capitalism.cards.TradingCard;
import com.alexh.capitalism.network.CardPackPacket;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;

// Opening a booster pack (Friendsville.md > The Card Shop; cards/CardItems.Pack). The cards are already in your
// inventory (the server rolled them); this is the fun part:
//   1. the sealed pack, bobbing: DRAG across its crimped top (or press Space) to tear it open, the tear following you
//   2. the top strip flies off, the pack drops away and the cards rise out of it, face down
//   3. one at a time, big in the middle, the others either side: each flips over the first time you come to it.
//      Slide through them with the arrow keys / A and D / the scroll wheel, or click the ones either side.
//      A Rare or Epic builds up before it flips (it shakes, glows, pulls in sparks; an Epic darkens the screen, its
//      heartbeat speeding up, lightning flickering), then bursts: a flash, shockwaves, sparks, its banner ("RARE!",
//      "EPIC PULL"); while you look at it, light rays turn behind it (an Epic's rainbow-gold, with confetti falling).
// Esc closes any time. Flat text, no shadows.
public class PackScreen extends Screen {

    private enum Stage { SEALED, RIPPING, VIEWING }

    private static final long RIP_MS = 950, FLIP_MS = 380;

    private final TradingCard.CardSet set;
    // a Legendary Pack (cards/CardItems.LegendaryPack): its own look, name and odds
    private final boolean legendary;
    private final List<TradingCard> cards = new ArrayList<>();
    // each card's serial if it came out numbered (cards/Serial), else null
    private final List<Serial> serials = new ArrayList<>();
    private long[] revealed;
    // opened from a right-click: the pack isn't used up and its cards aren't known until it's torn (rip asks the
    // server: network/CardPackRipPacket; the answer fills them in). Which hand it's in; when we asked.
    private final boolean waiting;
    private final boolean offhand;
    private long askedAt = -1;
    private Stage stage = Stage.SEALED;
    private long stageAt = Util.getMillis();
    private long lastFrame = Util.getMillis();
    // how far the top's torn (0..1), and where the drag was
    private float tear;
    private boolean dragging;
    private double lastX;
    private int tearSounds;
    // the card in the middle, and where the row is (sliding toward it)
    private int current;
    private float pos;

    // the reveal's show: each card's burst (done yet), the sparks flying, a flash, a shake, a banner
    private boolean[] burst;
    private final List<Spark> sparks = new ArrayList<>();
    private long flashAt = -1, shakeAt = -1, bannerAt = -1;
    private int flashColor, banner = -1, beats;
    private long flashMs = 320;

    private static final class Spark {
        float x, y, vx, vy, life, max, size, gravity;
        int color;

        Spark(float x, float y, float vx, float vy, float life, float size, int color, float gravity) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.life = life;
            this.max = life;
            this.size = size;
            this.color = color;
            this.gravity = gravity;
        }
    }

    private PackScreen(String setId, boolean waiting, boolean offhand) {
        super(Component.literal("Booster Pack"));
        TradingCard.CardSet s = TradingCard.CardSet.BASE;
        for (TradingCard.CardSet c : TradingCard.CardSet.values()) if (c.id.equals(setId)) s = c;
        this.set = s;
        this.legendary = com.alexh.capitalism.cards.CardItems.LEGENDARY.equals(setId);
        this.waiting = waiting;
        this.offhand = offhand;
        this.revealed = new long[0];
        this.burst = new boolean[0];
    }

    private PackScreen(CardPackPacket packet) {
        this(packet.set(), false, false);
        this.load(packet);
    }

    private void load(CardPackPacket packet) {
        this.cards.clear();
        this.serials.clear();
        for (int i = 0; i < packet.cards().size(); i++) {
            TradingCard c = TradingCard.byId(packet.cards().get(i));
            if (c == null) continue;
            this.cards.add(c);
            this.serials.add(i < packet.serials().size() ? Serial.unpack(packet.serials().get(i)) : null);
        }
        this.revealed = new long[this.cards.size()];
        this.burst = new boolean[this.cards.size()];
    }

    // the server's cards: for the pack torn open on screen, or (an admin's /cards pack) a pack opened straight away.
    // No cards: the pack wasn't there any more (moved, dropped): the screen just closes.
    public static void receive(CardPackPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() instanceof PackScreen open && open.waiting && open.cards.isEmpty() && open.askedAt >= 0) {
            if (packet.cards().isEmpty()) open.onClose();
            else open.load(packet);
            return;
        }
        if (!packet.cards().isEmpty()) mc.gui.setScreen(new PackScreen(packet));
    }

    // right-clicked a pack: it on screen, sealed; nothing used up yet
    public static void sealed(String setId, boolean offhand) {
        Minecraft.getInstance().gui.setScreen(new PackScreen(setId, true, offhand));
    }

    // how many cards the pack holds (before they're known)
    private int cardCount() {
        if (!this.cards.isEmpty()) return this.cards.size();
        return this.legendary ? com.alexh.capitalism.cards.CardItems.LEGENDARY_CARDS : this.set.perPack;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static void sound(SoundEvent sound, float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch));
    }

    private static void sound(SoundEvent sound, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    // how long a card builds up before it flips: a Rare a moment, an Epic a long one
    private long charge(int i) {
        return switch (this.cards.get(i).rarity()) {
            case RARE -> 700;
            // a numbered one builds up longer still, the 1/1 longest
            case EPIC -> this.serials.get(i) == null ? 1800 : this.serials.get(i).tier() == 1 ? 3200 : this.serials.get(i).tier() <= 5 ? 2600 : 2200;
            case SECRET -> this.serials.get(i) == null ? 2600 : this.serials.get(i).tier() == 1 ? 3600 : 3000;
            // the rarest card there is builds up longest
            case ULTRA -> this.serials.get(i) == null ? 3400 : this.serials.get(i).tier() == 1 ? 4400 : 3800;
            default -> 0;
        };
    }

    // when card i starts flipping (0: not yet revealed)
    private long flipAt(int i) {
        return this.revealed[i] == 0 ? 0 : this.revealed[i] + this.charge(i);
    }

    // ── the pack's place on screen ──

    private float packScale() {
        return Math.min(1.6F, (this.height - 70) / (float) CardArt.H);
    }

    private float packCx() {
        return this.width / 2F;
    }

    private float packCy() {
        return this.height / 2F - 10;
    }

    // The card you're looking at fits between the banner above it (ROW_TOP) and the name line, dots and Done button
    // below it (ROW_BOTTOM from the bottom), never over them
    private static final int ROW_TOP = 30, ROW_BOTTOM = 64;

    private float bigScale() {
        return Math.max(0.5F, Math.min(1.9F, (this.height - ROW_TOP - ROW_BOTTOM) / (float) CardArt.H));
    }

    private float rowCy() {
        return (ROW_TOP + this.height - ROW_BOTTOM) / 2F;
    }

    // ── tearing it ──

    private boolean onStrip(double mx, double my) {
        float s = this.packScale();
        float left = this.packCx() - CardArt.W * s / 2, top = this.packCy() - CardArt.H * s / 2;
        return mx >= left - 24 && mx <= left + CardArt.W * s + 24 && my >= top - 16 && my <= top + 26 * s;
    }

    private void tearBy(double dx) {
        if (this.stage != Stage.SEALED) return;
        this.tear = Math.min(1F, this.tear + (float) (Math.abs(dx) / (CardArt.W * this.packScale() * 0.9)));
        int step = (int) (this.tear * 6);
        if (step > this.tearSounds) {
            this.tearSounds = step;
            sound(SoundEvents.BOOK_PAGE_TURN, 0.6F + this.tear * 0.5F);
        }
        if (this.tear >= 0.95F) this.rip();
    }

    private void rip() {
        // now the pack's used up and its cards rolled, on the server (they come back in receive)
        if (this.waiting && this.askedAt < 0) {
            this.askedAt = Util.getMillis();
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new com.alexh.capitalism.network.CardPackRipPacket(this.offhand));
        }
        this.tear = 1;
        this.stage = Stage.RIPPING;
        this.stageAt = Util.getMillis();
        sound(SoundEvents.BOOK_PUT, 0.6F);
        sound(SoundEvents.ITEM_PICKUP, 0.5F);
    }

    // ── looking through them ──

    private void reveal(int i) {
        if (i < 0 || i >= this.cards.size() || this.revealed[i] != 0) return;
        this.revealed[i] = Util.getMillis();
        sound(SoundEvents.BOOK_PAGE_TURN, 1.3F);
        // the rarer, the bigger the fanfare (a Rare's and an Epic's come when they burst: this is their build-up)
        this.beats = 0;
        switch (this.cards.get(i).rarity()) {
            case COMMON -> sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.9F + i * 0.08F);
            case UNCOMMON -> sound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F);
            case RARE -> sound(SoundEvents.BEACON_ACTIVATE, 1.6F);
            case EPIC, SECRET, ULTRA -> {
                sound(SoundEvents.BEACON_ACTIVATE, 0.7F);
                sound(SoundEvents.PORTAL_TRIGGER, 1.4F, 0.35F);
            }
        }
    }

    private void go(int to) {
        if (this.stage != Stage.VIEWING || to < 0 || to >= this.cards.size()) return;
        this.current = to;
        this.reveal(to);
    }

    private boolean allSeen() {
        for (long r : this.revealed) if (r == 0) return false;
        return true;
    }

    // ── input ──

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            if (this.stage == Stage.SEALED) {
                if (this.onStrip(event.x(), event.y())) {
                    this.dragging = true;
                    this.lastX = event.x();
                }
                return true;
            }
            if (this.stage == Stage.VIEWING) {
                float half = CardArt.W * this.bigScale() / 2;
                if (this.allSeen() && this.onDone(event.x(), event.y())) {
                    this.onClose();
                } else if (event.x() > this.width / 2F + half) {
                    this.go(this.current + 1);
                } else if (event.x() < this.width / 2F - half) {
                    this.go(this.current - 1);
                } else {
                    this.reveal(this.current);
                }
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.dragging && this.stage == Stage.SEALED) {
            this.tearBy(event.x() - this.lastX);
            this.lastX = event.x();
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.dragging = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.stage == Stage.VIEWING) this.go(this.current + (scrollY < 0 ? 1 : -1));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (this.stage == Stage.SEALED && (key == InputConstants.KEY_SPACE || event.isConfirmation())) {
            this.rip();
            return true;
        }
        if (this.stage == Stage.VIEWING) {
            if (key == InputConstants.KEY_RIGHT || key == InputConstants.KEY_D || key == InputConstants.KEY_SPACE) {
                this.go(this.current + 1);
                return true;
            }
            if (key == InputConstants.KEY_LEFT || key == InputConstants.KEY_A) {
                this.go(this.current - 1);
                return true;
            }
            if (event.isConfirmation()) {
                if (this.allSeen()) this.onClose();
                else this.go(this.current + 1);
                return true;
            }
        }
        return super.keyPressed(event);
    }

    private int doneX() {
        return this.width / 2 - 30;
    }

    private int doneY() {
        return this.height - 26;
    }

    private boolean onDone(double mx, double my) {
        return mx >= this.doneX() && mx < this.doneX() + 60 && my >= this.doneY() && my < this.doneY() + 16;
    }

    // ── drawing ──

    // a soft glow round a w x h shape with its middle at (cx, cy)
    static void glow(GuiGraphicsExtractor g, float cx, float cy, float w, float h, int argb) {
        int a = argb >>> 24, rgb = argb & 0xFFFFFF;
        for (int i = 6; i >= 1; i--) {
            int grow = i * 6;
            int alpha = a * (7 - i) / 7;
            g.fill((int) (cx - w / 2 - grow), (int) (cy - h / 2 - grow), (int) (cx + w / 2 + grow), (int) (cy + h / 2 + grow), (alpha / 3 << 24) | rgb);
        }
    }

    private static float ease(float t) {
        t = Math.min(1, Math.max(0, t));
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    private void packText(GuiGraphicsExtractor g, String s, float cx, float y, float scale, int color) {
        g.pose().pushMatrix();
        g.pose().translate(cx - this.font.width(s) * scale / 2, y);
        g.pose().scale(scale, scale);
        g.text(this.font, s, 0, 0, color, false);
        g.pose().popMatrix();
    }

    // the pack (or what's left of it): its body below the tear, and its top strip, torn `tear` of the way across
    private void drawPack(GuiGraphicsExtractor g, float cx, float cy, float s, float wobble, float stripDx, float stripDy, float stripTurn, float stripAlpha, float bodyDy) {
        Identifier tex = this.legendary ? CardArt.pack(com.alexh.capitalism.cards.CardItems.LEGENDARY) : CardArt.pack(this.set);
        int W = CardArt.W, H = CardArt.H, strip = 17;
        // the body
        g.pose().pushMatrix();
        g.pose().translate(cx, cy + bodyDy);
        g.pose().rotate(wobble);
        g.pose().scale(s, s);
        g.pose().translate(-W / 2F, -H / 2F);
        g.blit(RenderPipelines.GUI_TEXTURED, tex, 0, strip, 0.0F, strip, W, H - strip, W, H - strip, W, H);
        this.packText(g, "FRIENDSVILLE", W / 2F, 26, 1.0F, 0xFFF4D58A);
        this.packText(g, "TRADING CARDS", W / 2F, 37, 0.6F, 0xFFFFFFFF);
        this.packText(g, this.legendary ? "LEGENDARY" : this.set.title.toUpperCase(), W / 2F, 139.5F, 0.8F, this.legendary ? 0xFFFFD860 : 0xFFFFFFFF);
        this.packText(g, this.cardCount() + " CARDS" + (this.legendary ? " · RARE OR BETTER" : ""), W / 2F, 148, 0.5F, 0xFFF4D58A);
        // the untorn part of the top strip stays on the body
        int torn = (int) (this.tear * W);
        if (this.stage == Stage.SEALED && torn < W) g.blit(RenderPipelines.GUI_TEXTURED, tex, torn, 0, torn, 0.0F, W - torn, strip, W - torn, strip, W, H);
        // the tear's jagged edge
        if (this.stage == Stage.SEALED) for (int x = 0; x < torn; x++) g.fill(x, strip - ((x / 2) % 2), x + 1, strip + 1, 0xFF140C24);
        g.pose().popMatrix();
        // the torn-off part of the strip, lifting (or flying off)
        if (torn > 0 && stripAlpha > 0) {
            int width = this.stage == Stage.SEALED ? torn : W;
            g.pose().pushMatrix();
            g.pose().translate(cx + stripDx, cy + stripDy + (this.stage == Stage.SEALED ? -2.5F * s * this.tear : 0));
            g.pose().rotate(wobble + stripTurn - (this.stage == Stage.SEALED ? 0.05F * this.tear : 0));
            g.pose().scale(s, s);
            g.pose().translate(-W / 2F, -H / 2F);
            int a = Math.max(0, Math.min(255, (int) (stripAlpha * 255))) << 24;
            g.blit(RenderPipelines.GUI_TEXTURED, tex, 0, 0, 0.0F, 0.0F, width, strip, width, strip, W, H, a | 0xFFFFFF);
            g.pose().popMatrix();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        long now = Util.getMillis();
        float dt = Math.min(0.1F, (now - this.lastFrame) / 1000F);
        this.lastFrame = now;
        g.fill(0, 0, this.width, this.height, 0xC8080614);
        float s = this.packScale(), cx = this.packCx(), cy = this.packCy();
        switch (this.stage) {
            case SEALED -> {
                float bob = (float) Math.sin(now / 420.0) * 3;
                boolean hot = this.onStrip(mouseX, mouseY) || this.dragging;
                float wobble = (float) Math.sin(now / 90.0) * (hot ? 0.012F : 0.004F) + this.tear * 0.02F;
                glow(g, cx, cy + bob, CardArt.W * s, CardArt.H * s, 0x50A080FF);
                this.drawPack(g, cx, cy + bob, s, wobble, 0, 0, 0, 1, 0);
                String hint = this.tear > 0 ? "Keep going..." : "Drag across the top to tear it open  (or press Space)";
                int arrow = (int) ((now / 120) % 6);
                g.text(this.font, hint, (this.width - this.font.width(hint)) / 2, this.height - 22, 0xFFE0D8F0, false);
                if (this.tear == 0) g.text(this.font, "→", (int) (cx - CardArt.W * s / 2) + arrow * 6, (int) (cy + bob - CardArt.H * s / 2) - 12, 0xFFF4D58A, false);
            }
            case RIPPING -> {
                float t = Math.min(1F, (now - this.stageAt) / (float) RIP_MS);
                // the cards rise out of the pack (behind its body), the strip flies off, the pack drops away
                float ct = ease((t - 0.18F) / 0.82F);
                float big = this.bigScale();
                for (int i = this.cards.size() - 1; i >= 0; i--) {
                    float spread = i * 2.5F * (1 - ct);
                    CardArt.draw(g, this.font, this.cards.get(i), cx + spread, cy + (1 - ct) * CardArt.H * s * 0.35F - i * 1.5F * (1 - ct),
                        s * 0.9F + (big - s * 0.9F) * ct, 0, 1);
                }
                float fall = t * t;
                this.drawPack(g, cx, cy, s, 0, t * 140 * s, -t * 170 * s, t * 1.1F, 1 - t, fall * (this.height * 0.9F));
                // (the server's cards not here yet: the pack's gone, wait for them; nothing in 5 s: give up)
                if (t >= 1 && this.cards.isEmpty()) {
                    if (this.askedAt >= 0 && now - this.askedAt > 5000) this.onClose();
                } else if (t >= 1) {
                    this.stage = Stage.VIEWING;
                    this.stageAt = now;
                    this.pos = 0;
                    this.go(0);
                }
            }
            case VIEWING -> this.drawRow(g, now, dt, mouseX, mouseY);
        }
        // (only while the pack's still sealed: gone the moment it tears open)
        if (this.stage == Stage.SEALED) this.drawOdds(g);
    }

    // ── the pull rates, top left ──

    private static String percent(double p) {
        double v = p * 100;
        String s = v >= 10 ? String.format("%.0f", v) : v >= 1 ? String.format("%.1f", v) : String.format("%.2f", v);
        return s + "%";
    }

    // each rarity's chance of at least one in a pack (TradingCard.CardSet.packOdds), then how often an Epic or Secret
    // Rare comes numbered (Serial.ODDS, while that card's pool has any left)
    private static final float ODDS_SCALE = 1.75F / 3F;

    private void drawOdds(GuiGraphicsExtractor g) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal("PULL RATES").withColor(0xFFF4D58A));
        if (this.legendary) {
            // a Legendary Pack: each card on its own
            lines.add(Component.literal("each card, any set").withColor(0xFF8A8098));
            com.alexh.capitalism.cards.CardRarity[] rs = {com.alexh.capitalism.cards.CardRarity.RARE, com.alexh.capitalism.cards.CardRarity.EPIC, com.alexh.capitalism.cards.CardRarity.SECRET};
            for (int i = 0; i < rs.length; i++)
                lines.add(Component.literal(rs[i].title + "  ").withColor(rs[i].argb).append(Component.literal(percent(com.alexh.capitalism.cards.CardItems.LEGENDARY_ODDS[i])).withColor(0xFFE0D8F0)));
        } else {
            double[] odds = this.set.packOdds();
            lines.add(Component.literal("at least one a pack").withColor(0xFF8A8098));
            for (com.alexh.capitalism.cards.CardRarity r : com.alexh.capitalism.cards.CardRarity.values()) {
                if (odds[r.ordinal()] <= 0) continue;
                lines.add(Component.literal(r.title + "  ").withColor(r.argb).append(Component.literal(percent(odds[r.ordinal()])).withColor(0xFFE0D8F0)));
            }
            lines.add(Component.literal("Epic: 3rd & 4th card  Secret: 4th").withColor(0xFF8A8098));
        }
        lines.add(Component.empty());
        lines.add(Component.literal("NUMBERED").withColor(0xFFF4D58A));
        lines.add(Component.literal("of Epic & Secret pulls").withColor(0xFF8A8098));
        for (int i = 0; i < Serial.TIERS.length; i++) {
            int t = Serial.TIERS[i];
            String label = t == 1 ? "1/1" : "/" + t;
            lines.add(Component.literal(label + " " + Serial.name(t) + "  ").withColor(Serial.color(t))
                .append(Component.literal(percent(Serial.ODDS[i])).withColor(0xFFE0D8F0)));
        }
        int w = 0;
        for (Component c : lines) w = Math.max(w, this.font.width(c));
        // small, in the corner (ODDS_SCALE: 1.75 thirds of normal text size)
        int x = 0, y = 0, h = lines.size() * 10 + 6;
        g.pose().pushMatrix();
        g.pose().translate(3, 3);
        g.pose().scale(ODDS_SCALE, ODDS_SCALE);
        g.fill(x, y, x + w + 12, y + h, 0x90140C24);
        g.fill(x, y, x + w + 12, y + 1, 0x60F4D58A);
        for (int i = 0; i < lines.size(); i++) g.text(this.font, lines.get(i), x + 6, y + 5 + i * 10, 0xFFFFFFFF, false);
        g.pose().popMatrix();
    }

    // ── a Rare's and an Epic's show ──

    private static float rnd() {
        return (float) Math.random();
    }

    private void spark(float x, float y, float vx, float vy, float life, float size, int color, float gravity) {
        if (this.sparks.size() < 600) this.sparks.add(new Spark(x, y, vx, vy, life, size, color, gravity));
    }

    // sparks flying out from (x, y) in all directions
    private void spray(float x, float y, int n, float speed, int[] colors, float gravity, float size) {
        for (int k = 0; k < n; k++) {
            double a = rnd() * Math.PI * 2;
            float v = speed * (0.35F + 0.65F * rnd());
            this.spark(x, y, (float) Math.cos(a) * v, (float) Math.sin(a) * v - (gravity > 0 ? speed * 0.25F : 0), 0.7F + rnd() * 0.9F,
                size * (0.6F + rnd() * 0.8F), colors[k % colors.length], gravity);
        }
    }

    // card i turns face up: its burst
    private void burst(int i, float x, float y) {
        this.burst[i] = true;
        long now = Util.getMillis();
        switch (this.cards.get(i).rarity()) {
            case UNCOMMON -> this.spray(x, y, 16, 110, new int[]{0xFF4FB35A, 0xFFA8F0B0, 0xFFFFFFFF}, 0, 2);
            case RARE -> {
                this.flashAt = now;
                this.flashColor = 0xB0D8FF;
                this.flashMs = 320;
                this.banner = i;
                this.bannerAt = now;
                this.spray(x, y, 46, 230, new int[]{0xFF3E7FD9, 0xFF8FC8FF, 0xFFFFFFFF, 0xFF60E0FF}, 0, 3);
                sound(SoundEvents.FIREWORK_ROCKET_BLAST, 1.0F);
                sound(SoundEvents.PLAYER_LEVELUP, 1.3F);
                sound(SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8F);
            }
            case EPIC, SECRET, ULTRA -> {
                this.flashAt = now;
                this.flashColor = 0xFFE8A0;
                this.flashMs = 650;
                this.shakeAt = now;
                this.banner = i;
                this.bannerAt = now;
                this.spray(x, y, 70, 340, new int[]{0xFFFFD860, 0xFF9A4FD6, 0xFFFFFFFF, 0xFFFF70C0, 0xFFE3B44C}, 0, 4);
                this.spray(x, y, 60, 260, new int[]{0xFFFFD860, 0xFFC080FF, 0xFFFF9040, 0xFF60E0FF, 0xFFFFFFFF}, 260, 3);
                sound(SoundEvents.TOTEM_USE, 1.0F);
                sound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F);
                sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 1.4F, 0.5F);
                sound(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.9F);
                sound(SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.0F);
                if (this.cards.get(i).rarity() == com.alexh.capitalism.cards.CardRarity.ULTRA) {
                    // an Ultra Rare: a longer, amber flash, a wave of sand-gold and sea-glass, the end's own sound
                    this.flashColor = 0xFFC060;
                    this.flashMs = 1500;
                    this.spray(x, y, 150, 480, new int[]{0xFFFFB040, 0xFFFFE8A0, 0xFF60E0D0, 0xFFFFFFFF}, 0, 4);
                    this.spray(x, y, 100, 320, new int[]{0xFFFFD860, 0xFFB07030, 0xFF8FF0E8}, 300, 3);
                    sound(SoundEvents.END_PORTAL_SPAWN, 1.0F, 0.8F);
                    sound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.7F);
                }
                // numbered: its tier's colour everywhere, and bigger the rarer
                Serial s = this.serials.get(i);
                if (s != null) {
                    int c = s.color();
                    this.flashColor = c & 0xFFFFFF;
                    this.flashMs = s.tier() == 1 ? 1300 : s.tier() <= 5 ? 900 : 700;
                    this.spray(x, y, s.tier() == 1 ? 140 : 70, s.tier() == 1 ? 460 : 360, new int[]{c, 0xFFFFFFFF, c}, 0, 4);
                    if (s.tier() == 1) this.spray(x, y, 90, 300, new int[]{0xFFFFD860, 0xFFFFF4C0, 0xFFFFFFFF}, 200, 4);
                    if (s.tier() == 5) this.spray(x, y, 80, 280, new int[]{0xFFFF5010, 0xFFFFA030, 0xFFFFE080}, -60, 3);
                    if (s.tier() <= 5) sound(SoundEvents.BELL_BLOCK, s.tier() == 1 ? 0.7F : 1.0F);
                    if (s.tier() == 1) {
                        sound(SoundEvents.END_PORTAL_SPAWN, 1.2F, 0.6F);
                        sound(SoundEvents.PLAYER_LEVELUP, 0.6F);
                    }
                }
            }
            default -> {
            }
        }
    }

    // light rays turning behind a card (an Epic's in rainbow and gold)
    private void rays(GuiGraphicsExtractor g, float x, float y, float len, int count, float angle, int[] colors, int alpha) {
        for (int k = 0; k < count; k++) {
            int c = (alpha << 24) | (colors[k % colors.length] & 0xFFFFFF);
            int soft = ((alpha / 2) << 24) | (colors[k % colors.length] & 0xFFFFFF);
            g.pose().pushMatrix();
            g.pose().translate(x, y);
            g.pose().rotate(angle + (float) (Math.PI * 2 * k / count));
            g.fill(-7, (int) -len, 7, 0, soft);
            g.fill(-3, (int) (-len * 1.15F), 3, 0, c);
            g.pose().popMatrix();
        }
    }

    // a ring of dots, radius r
    private static void ring(GuiGraphicsExtractor g, float cx, float cy, float r, int color, int dots, int size) {
        for (int i = 0; i < dots; i++) {
            double a = Math.PI * 2 * i / dots;
            int x = (int) (cx + Math.cos(a) * r), y = (int) (cy + Math.sin(a) * r);
            g.fill(x - size / 2, y - size / 2, x - size / 2 + size, y - size / 2 + size, color);
        }
    }

    private void drawSparks(GuiGraphicsExtractor g, float dt) {
        for (int k = this.sparks.size() - 1; k >= 0; k--) {
            Spark p = this.sparks.get(k);
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.vy += p.gravity * dt;
            p.vx *= 1 - 0.8F * dt;
            p.life -= dt;
            if (p.life <= 0) {
                this.sparks.remove(k);
                continue;
            }
            int a = (int) (255 * Math.min(1, p.life / p.max * 1.5F));
            int c = (a << 24) | (p.color & 0xFFFFFF);
            int s = Math.max(1, (int) p.size), x = (int) p.x, y = (int) p.y;
            if (s >= 3) {
                // a little star
                g.fill(x - s, y, x + s + 1, y + 1, c);
                g.fill(x, y - s, x + 1, y + s + 1, c);
                g.fill(x - s / 2, y - s / 2, x + s / 2 + 1, y + s / 2 + 1, c);
            } else {
                g.fill(x, y, x + s, y + s, c);
            }
        }
    }

    private void drawRow(GuiGraphicsExtractor g, long now, float dt, int mouseX, int mouseY) {
        this.pos += (this.current - this.pos) * Math.min(1F, dt * 9F);
        if (Math.abs(this.current - this.pos) < 0.002F) this.pos = this.current;
        float big = this.bigScale(), cx = this.width / 2F, cy = this.rowCy();
        float spacing = CardArt.W * big * 0.83F + 10;
        int cur = this.current;
        TradingCard curCard = this.cards.get(cur);
        boolean charging = this.revealed[cur] != 0 && now < this.flipAt(cur);
        float charge = charging ? (now - this.revealed[cur]) / (float) this.charge(cur) : 0;
        boolean epic = curCard.rarity().ordinal() >= com.alexh.capitalism.cards.CardRarity.EPIC.ordinal(), rare = curCard.rarity() == com.alexh.capitalism.cards.CardRarity.RARE;
        // an Epic's build-up: the screen darkens, lightning flickers, its heartbeat quickens
        if (charging) {
            long[] times = epic ? new long[]{0, 480, 860, 1150, 1370, 1530, 1650, 1740} : new long[]{200, 450};
            long since = now - this.revealed[cur];
            if (this.beats < times.length && since >= times[this.beats]) {
                if (epic) sound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 0.55F + this.beats * 0.1F, 1.0F);
                else sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F + this.beats * 0.4F);
                this.beats++;
            }
            if (epic) {
                g.fill(0, 0, this.width, this.height, ((int) (0x90 * Math.min(1, charge * 1.6F)) << 24));
                if ((now / 60) % 9 == 0 && charge > 0.3F) {
                    g.fill(0, 0, this.width, this.height, 0x309A4FD6);
                    // a bolt from the top down to the card
                    float bx = cx + (float) Math.sin(now) * this.width * 0.3F, by = 0;
                    while (by < cy - CardArt.H * big / 2) {
                        float nx = bx + (rnd() - 0.5F) * 22, ny = by + 10 + rnd() * 12;
                        int steps = (int) Math.max(1, Math.hypot(nx - bx, ny - by) / 2);
                        for (int k = 0; k < steps; k++) {
                            int px = (int) (bx + (nx - bx) * k / steps), py = (int) (by + (ny - by) * k / steps);
                            g.fill(px - 1, py, px + 2, py + 2, 0xE0E0C0FF);
                        }
                        bx = nx;
                        by = ny;
                    }
                }
            }
            // sparks pulled in toward it
            int n = epic ? 3 : 1;
            for (int k = 0; k < n; k++) {
                double a = rnd() * Math.PI * 2;
                float r = (epic ? 170 : 120) + rnd() * 40, speed = epic ? 260 + charge * 260 : 200;
                int[] cols = epic ? new int[]{0xFFFFD860, 0xFF9A4FD6, 0xFFFF70C0} : new int[]{0xFF3E7FD9, 0xFF8FC8FF};
                this.spark(cx + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r, -(float) Math.cos(a) * speed, -(float) Math.sin(a) * speed,
                    r / speed, 2, cols[k % cols.length], 0);
            }
        }
        // a big burst shakes the screen
        g.pose().pushMatrix();
        if (this.shakeAt >= 0 && now - this.shakeAt < 650) {
            float f = 1 - (now - this.shakeAt) / 650F;
            g.pose().translate((float) Math.sin(now / 14.0) * 7 * f, (float) Math.cos(now / 19.0) * 5 * f);
        }
        // the farthest first
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < this.cards.size(); i++) order.add(i);
        order.sort((x, y) -> Float.compare(Math.abs(y - this.pos), Math.abs(x - this.pos)));
        for (int i : order) {
            float off = i - this.pos, ad = Math.abs(off);
            if (ad > 2.6F) continue;
            float scale = big * (1 - 0.38F * Math.min(1, ad));
            float x = cx + off * spacing, y = cy;
            long flip = this.flipAt(i);
            float turn = this.revealed[i] == 0 || now < flip ? 0 : Math.min(1F, (now - flip) / (float) FLIP_MS);
            float since = (now - flip - FLIP_MS) / 260F;
            float pop = this.revealed[i] != 0 && since > 0 && since < 1 ? 1 + (this.charge(i) > 0 ? 0.14F : 0.06F) * (float) Math.sin(Math.PI * since) : 1;
            TradingCard card = this.cards.get(i);
            int r = card.rarity().ordinal();
            // building up: shaking harder and harder, glowing brighter
            if (this.revealed[i] != 0 && now < flip) {
                float c = (now - this.revealed[i]) / (float) this.charge(i);
                float amp = r >= 3 ? 8 * c * c : 2.5F * c;
                x += (float) Math.sin(now / 21.0) * amp;
                y += (float) Math.cos(now / 29.0) * amp * 0.6F - (r >= 3 ? 10 * c : 0);
                Serial sr = this.serials.get(i);
                int glowColor = r >= 3 ? ((now / 150) % 2 == 0 ? (sr != null ? sr.color() & 0xFFFFFF : 0xFFD860) : 0x9A4FD6) : 0x3E7FD9;
                glow(g, x, y, CardArt.W * scale, CardArt.H * scale, ((int) (0x30 + 0xA0 * c) << 24) | glowColor);
                if (r >= 3) this.rays(g, x, y, CardArt.H * scale * (0.6F + c), 12, now / 900F, new int[]{0xFFD860, 0x9A4FD6}, (int) (60 * c));
            }
            // face up: the burst, then rays behind a Rare or Epic while it's the one you're looking at
            if (this.revealed[i] != 0 && !this.burst[i] && now >= flip + FLIP_MS / 2) this.burst(i, x, y);
            if (ad < 0.5F && turn >= 1) {
                Serial sr = this.serials.get(i);
                if (sr != null) this.rays(g, x, y, CardArt.H * scale * (sr.tier() == 1 ? 1.25F : 1.1F), sr.tier() == 1 ? 24 : 16, now / 1400F,
                    new int[]{sr.color() & 0xFFFFFF, 0xFFFFFF}, sr.tier() == 1 ? 90 : 70);
                else if (r >= 3) this.rays(g, x, y, CardArt.H * scale * 1.05F, 16, now / 1400F,
                    new int[]{0xFFD860, 0xC080FF, 0xFF70C0, 0x60E0FF, 0xFFFFFF, 0x9A4FD6}, 70);
                else if (r == 2) this.rays(g, x, y, CardArt.H * scale * 0.85F, 12, now / 2000F, new int[]{0x6FB0FF, 0xFFFFFF}, 45);
                // a glow in its rarity's colour, brighter the rarer, pulsing for Rare and Epic
                float pulse = r >= 2 ? 0.75F + 0.25F * (float) Math.sin(now / 180.0) : 1;
                int alpha = (int) ((0x40 + r * 0x28) * pulse);
                glow(g, x, y, CardArt.W * scale, CardArt.H * scale, (alpha << 24) | (card.rarity().argb & 0xFFFFFF));
            }
            CardArt.draw(g, this.font, card, this.serials.get(i), x, y, scale * pop, turn, 1 - 0.4F * Math.min(1, ad), true);
        }
        // its shockwaves, just after it bursts
        if (this.bannerAt >= 0 && now - this.bannerAt < 700 && this.banner == cur) {
            float f = (now - this.bannerAt) / 700F;
            int a = (int) (255 * (1 - f));
            int c1 = epic ? 0xFFD860 : 0x6FB0FF, c2 = epic ? 0x9A4FD6 : 0xFFFFFF;
            ring(g, cx, cy, 30 + f * this.width * 0.45F, (a << 24) | c1, 64, 4);
            ring(g, cx, cy, 20 + f * this.width * 0.3F, (a << 24) | c2, 48, 3);
            if (epic) ring(g, cx, cy, 10 + f * this.width * 0.18F, (a << 24) | 0xFF70C0, 36, 3);
        }
        // while you look at a Rare or Epic: sparkles rising (a Rare), confetti falling (an Epic)
        if (this.revealed[cur] != 0 && this.burst[cur] && Math.abs(this.pos - cur) < 0.5F) {
            float w = CardArt.W * big, h = CardArt.H * big;
            if (rare && rnd() < dt * 14) this.spark(cx + (rnd() - 0.5F) * w * 1.3F, cy + h / 2, (rnd() - 0.5F) * 10, -40 - rnd() * 40, 1.6F, 3, rnd() < 0.5F ? 0xFF8FC8FF : 0xFFFFFFFF, 0);
            if (epic) {
                int[] conf = {0xFFFFD860, 0xFF9A4FD6, 0xFFFF70C0, 0xFF60E0FF, 0xFFFFFFFF, 0xFFE3B44C};
                for (int k = 0; k < 2; k++) if (rnd() < dt * 30) this.spark(rnd() * this.width, -4, (rnd() - 0.5F) * 30, 30 + rnd() * 40, 6, 2 + rnd() * 2, conf[(int) (rnd() * conf.length)], 25);
                if (rnd() < dt * 12) this.spark(cx + (rnd() - 0.5F) * w * 1.2F, cy + h / 2, (rnd() - 0.5F) * 14, -50 - rnd() * 50, 1.4F, 3, rnd() < 0.5F ? 0xFFFFD860 : 0xFFC080FF, 0);
            }
        }
        this.drawSparks(g, dt);
        g.pose().popMatrix();
        // the flash
        if (this.flashAt >= 0) {
            float f = (now - this.flashAt) / (float) this.flashMs;
            if (f < 1) g.fill(0, 0, this.width, this.height, ((int) (0xD0 * (1 - f) * (1 - f)) << 24) | this.flashColor);
        }
        // the banner
        if (this.bannerAt >= 0 && this.banner == cur && now - this.bannerAt < 2600) {
            float t = (now - this.bannerAt) / 2600F;
            float in = Math.min(1, t / 0.12F);
            float bounce = in < 1 ? in * 1.25F : 1 + 0.08F * (float) Math.sin(t * 30) * (1 - t);
            int a = (int) (255 * Math.min(1, (1 - t) * 4));
            float by = cy - CardArt.H * big / 2 - 16;
            Serial cs = this.serials.get(cur);
            if (cs != null) {
                // numbered: its serial, in its tier's colour; the 1/1 its own words
                String top = cs.tier() == 1 ? "★ ONE OF ONE ★" : "★ " + cs.label() + " " + cs.name().toUpperCase() + " ★";
                int col = (now / 120) % 2 == 0 ? cs.color() & 0xFFFFFF : 0xFFFFFF;
                CardArt.outlined(g, this.font, top, cx, by, (cs.tier() == 1 ? 2.8F : 2.4F) * bounce, (a << 24) | col);
                // (above the banner: below the card is the name line)
                if (cs.tier() == 1) CardArt.outlined(g, this.font, "THE ONLY ONE THERE IS", cx, Math.max(2, by - 12), 1.2F, (a << 24) | 0xFFD860);
            } else if (curCard.rarity() == com.alexh.capitalism.cards.CardRarity.ULTRA) {
                int[] amber = {0xFFB040, 0xFFE8A0, 0x60E0D0, 0xFFFFFF};
                CardArt.outlined(g, this.font, "★ ULTRA RARE ★", cx, by, 2.9F * bounce, (a << 24) | amber[(int) ((now / 100) % amber.length)]);
                CardArt.outlined(g, this.font, "ONE PACK IN A THOUSAND", cx, Math.max(2, by - 13), 1.2F, (a << 24) | 0xFFE8A0);
            } else if (curCard.rarity() == com.alexh.capitalism.cards.CardRarity.SECRET) {
                int[] rainbow = {0xFF70C8, 0xFFD860, 0x70FFB0, 0x70C8FF, 0xC080FF};
                CardArt.outlined(g, this.font, "★ SECRET RARE ★", cx, by, 2.6F * bounce, (a << 24) | rainbow[(int) ((now / 110) % rainbow.length)]);
            } else if (epic) {
                CardArt.outlined(g, this.font, "★ EPIC PULL ★", cx, by, 2.4F * bounce, (a << 24) | ((now / 120) % 2 == 0 ? 0xFFD860 : 0xFFF0B0));
            } else {
                CardArt.outlined(g, this.font, "RARE!", cx, by, 2.0F * bounce, (a << 24) | 0x8FC8FF);
            }
        }
        // where you are
        int n = this.cards.size(), dotsW = n * 10;
        for (int i = 0; i < n; i++) {
            int dx = this.width / 2 - dotsW / 2 + i * 10;
            int color = i == this.current ? 0xFFF4D58A : this.revealed[i] != 0 ? 0xFF8A8098 : 0xFF4A4058;
            g.fill(dx + 2, this.height - 46, dx + 8, this.height - 40, color);
        }
        TradingCard c = this.cards.get(this.current);
        if (this.revealed[this.current] != 0) {
            Component line = Component.literal(c.title + "  ·  ").append(Component.literal(c.rarity().title.toUpperCase()).withColor(c.rarity().argb))
                .append(Component.literal("  ·  " + c.number()));
            Serial cs = this.serials.get(this.current);
            if (cs != null) line = line.copy().append(Component.literal("  ·  " + cs.name().toUpperCase() + " " + cs.label()).withColor(cs.color()));
            g.text(this.font, line, (this.width - this.font.width(line)) / 2, this.height - 58, 0xFFFFFFFF, false);
        }
        if (this.allSeen()) {
            boolean hover = this.onDone(mouseX, mouseY);
            g.fill(this.doneX(), this.doneY(), this.doneX() + 60, this.doneY() + 16, hover ? 0xFFF4D58A : 0xFFD8B050);
            g.fill(this.doneX() + 1, this.doneY() + 1, this.doneX() + 59, this.doneY() + 15, hover ? 0xFF6A4A10 : 0xFF4A3410);
            String done = "Done";
            g.text(this.font, done, this.doneX() + 30 - this.font.width(done) / 2, this.doneY() + 4, 0xFFFFF0C0, false);
            String note = "All " + n + " are in your inventory";
            g.text(this.font, note, (this.width - this.font.width(note)) / 2, this.height - 36, 0xFFB0A8C0, false);
        } else {
            String hint = "← →  to look through them";
            g.text(this.font, hint, (this.width - this.font.width(hint)) / 2, this.height - 28, 0xFFB0A8C0, false);
        }
    }
}
