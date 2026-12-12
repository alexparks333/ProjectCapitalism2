package com.alexh.capitalism.client;

import com.alexh.capitalism.cards.TradingCard;
import com.alexh.capitalism.network.CardCollectionPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Your card collection (cards/CardCollection; Shellby's shop's Collection button): a tab per set, every card of it in
// order with its Nether, attack and hearts; a plain grey card with a "?" (none of its art) until you've pulled one; and
// how many of the set you have. Scroll to see more. Click a card you have: it big, with all it says and does (like
// the card gallery page); click or Esc to put it back. Esc or Back goes back to the shop.
public class CardCollectionScreen extends Screen {

    private static final float SCALE = 0.36F;
    private static final int GAP = 6, TOP = 58;

    private final @Nullable Screen parent;
    private final Set<String> have;
    private TradingCard.CardSet set = TradingCard.CardSet.BASE;
    private final List<Button> tabs = new ArrayList<>();
    private int scroll;
    // the card shown big (clicked), or null
    private @Nullable TradingCard viewing;
    private @Nullable Button back;
    // where each card was drawn last frame (for clicks): x, y, w, h by index in shown()
    private final List<float[]> spots = new ArrayList<>();

    private CardCollectionScreen(@Nullable Screen parent, Set<String> have) {
        super(Component.literal("Your Collection"));
        this.parent = parent;
        this.have = have;
    }

    public static void receive(CardCollectionPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        mc.gui.setScreen(new CardCollectionScreen(mc.gui.screen(), new HashSet<>(packet.cards())));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private List<TradingCard> shown() {
        List<TradingCard> out = new ArrayList<>();
        for (TradingCard c : this.set.cards()) if (!c.isToken()) out.add(c);
        return out;
    }

    private int count(TradingCard.CardSet s) {
        int n = 0;
        for (TradingCard c : s.cards()) if (!c.isToken() && this.have.contains(c.id)) n++;
        return n;
    }

    private int total(TradingCard.CardSet s) {
        int n = 0;
        for (TradingCard c : s.cards()) if (!c.isToken()) n++;
        return n;
    }

    @Override
    protected void init() {
        this.tabs.clear();
        TradingCard.CardSet[] sets = TradingCard.CardSet.values();
        int w = 110, x0 = this.width / 2 - (sets.length * (w + 4) - 4) / 2;
        for (int i = 0; i < sets.length; i++) {
            TradingCard.CardSet s = sets[i];
            this.tabs.add(this.addRenderableWidget(Button.builder(Component.literal(s.title + "  " + this.count(s) + "/" + this.total(s)), b -> {
                this.set = s;
                this.scroll = 0;
            }).bounds(x0 + i * (w + 4), 24, w, 18).build()));
        }
        this.back = this.addRenderableWidget(Button.builder(Component.literal("Back"), b -> this.onClose()).bounds(6, 6, 50, 18).build());
    }

    @Override
    public void onClose() {
        if (this.viewing != null) {
            this.viewing = null;
            return;
        }
        this.minecraft.gui.setScreen(this.parent);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.viewing != null) {
            this.viewing = null;
            return true;
        }
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
            List<TradingCard> cards = this.shown();
            for (int i = 0; i < Math.min(cards.size(), this.spots.size()); i++) {
                float[] r = this.spots.get(i);
                if (r != null && event.x() >= r[0] && event.x() < r[0] + r[2] && event.y() >= r[1] && event.y() < r[1] + r[3]
                    && event.y() >= TOP - 4 && this.have.contains(cards.get(i).id)) {
                    this.viewing = cards.get(i);
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    // the grid: how many across, each card's size on screen
    private int across() {
        return Math.max(1, (this.width - 20 + GAP) / (int) (com.alexh.capitalism.client.CardArt.W * SCALE + GAP));
    }

    private int rows() {
        int n = this.shown().size();
        return (n + this.across() - 1) / this.across();
    }

    private int maxScroll() {
        int cardH = (int) (CardArt.H * SCALE) + GAP;
        return Math.max(0, this.rows() * cardH - (this.height - TOP - 8));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.viewing == null) this.scroll = Math.max(0, Math.min(this.maxScroll(), this.scroll - (int) (scrollY * 24)));
        return true;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        g.fill(0, 0, this.width, this.height, 0xD0080614);
        TradingCard.CardSet[] sets = TradingCard.CardSet.values();
        for (int i = 0; i < this.tabs.size(); i++) {
            this.tabs.get(i).active = sets[i] != this.set;
            this.tabs.get(i).visible = this.viewing == null;
        }
        if (this.back != null) this.back.visible = this.viewing == null;
        String head = "Your Collection: " + this.set.title + "  " + this.count(this.set) + " / " + this.total(this.set);
        g.text(this.font, head, (this.width - this.font.width(head)) / 2, 8, 0xFFF4D58A, true);
        List<TradingCard> cards = this.shown();
        int across = this.across();
        float cw = CardArt.W * SCALE, ch = CardArt.H * SCALE;
        float left = (this.width - (across * (cw + GAP) - GAP)) / 2F;
        g.enableScissor(0, TOP - 4, this.width, this.height);
        TradingCard hover = null;
        this.spots.clear();
        for (int i = 0; i < cards.size(); i++) {
            TradingCard c = cards.get(i);
            float x = left + (i % across) * (cw + GAP), y = TOP + (i / across) * (ch + GAP) - this.scroll;
            this.spots.add(new float[]{x, y, cw, ch});
            if (y + ch < TOP - 4 || y > this.height) continue;
            boolean got = this.have.contains(c.id);
            if (got) {
                CardArt.draw(g, this.font, c, x + cw / 2, y + ch / 2, SCALE, 1, 1, false);
                // its name, Nether, attack and hearts (or turns), readable at this size
                CardArt.numbers(g, this.font, c, x + cw / 2, y + ch / 2, SCALE, c.isArt() ? -1 : c.cost);
            } else {
                // not pulled yet: a dark card in shadow, none of its art
                int x0 = (int) x, y0 = (int) y, x1 = (int) (x + cw), y1 = (int) (y + ch);
                g.fill(x0 + 1, y0, x1 - 1, y1, 0xFF0C0B12);
                g.fill(x0, y0 + 1, x1, y1 - 1, 0xFF0C0B12);
                g.fill(x0 + 2, y0 + 2, x1 - 2, y1 - 2, 0xFF1E1B28);
                g.fill(x0 + 4, y0 + 4, x1 - 4, y1 - 4, 0xFF14121C);
                String q = "?";
                g.pose().pushMatrix();
                g.pose().translate(x + cw / 2, y + ch / 2 - 6);
                g.pose().scale(2.0F, 2.0F);
                g.text(this.font, q, -this.font.width(q) / 2, -4, 0xFF4A4458, false);
                g.pose().popMatrix();
            }
            if (mouseX >= x && mouseX < x + cw && mouseY >= y && mouseY < y + ch && mouseY >= TOP - 4) hover = c;
        }
        g.disableScissor();
        if (hover != null && this.viewing == null) {
            boolean got = this.have.contains(hover.id);
            List<Component> lines = got
                ? List.of(Component.literal(hover.title), Component.literal(hover.rarity().title).withColor(hover.rarity().argb), Component.literal("Click to look at it").withColor(0xFF8A8A9A))
                : List.of(Component.literal("???"), Component.literal("Not pulled yet").withColor(0xFF8A8A9A));
            g.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
        }
        if (this.viewing != null) this.extractView(g, this.viewing);
        if (this.maxScroll() > 0) {
            String tip = "Scroll for more";
            g.text(this.font, tip, this.width - this.font.width(tip) - 8, this.height - 12, 0xFF9090A0, false);
        }
    }

    // a card you have, big, with all it says and does beside it
    private void extractView(GuiGraphicsExtractor g, TradingCard c) {
        g.fill(0, 0, this.width, this.height, 0xE6060410);
        float scale = Math.min(2.0F, (this.height - 40) / (float) CardArt.H);
        float cw = CardArt.W * scale;
        float panelW = Math.min(260, this.width - cw - 60);
        float cx = (this.width - (cw + 20 + panelW)) / 2F + cw / 2, cy = this.height / 2F;
        PackScreen.glow(g, cx, cy, cw, CardArt.H * scale, (c.rarity().argb & 0xFFFFFF) | 0x50000000);
        CardArt.draw(g, this.font, c, cx, cy, scale, 1, 1, true);
        int x = (int) (cx + cw / 2 + 20), w = (int) panelW;
        int y = Math.max(16, (int) (cy - CardArt.H * scale / 2) + 6);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(1.6F, 1.6F);
        g.text(this.font, c.title, 0, 0, 0xFFFFF4DE, true);
        g.pose().popMatrix();
        y += 20;
        String sub = c.rarity().title + (c.set() != null ? "  ·  " + c.set().title : "") + "  ·  #" + c.number();
        g.text(this.font, sub, x, y, c.rarity().argb, true);
        y += 16;
        if (!c.isArt()) {
            String kind = c.isSpell() ? "Spell" : c.isItem() ? "Item" : c.isPassive() ? "Passive Unit" : "Unit";
            g.text(this.font, kind, x, y, 0xFFB8C8D8, true);
            y += 12;
            String stats = "Nether " + c.cost + (c.isUnit() ? (c.isPassive() ? "   Hearts " + c.hp : "   Attack " + c.power + "   Hearts " + c.hp)
                : c.isItem() ? "   Lasts " + c.turns() + " turns" : "");
            g.text(this.font, stats, x, y, 0xFFF4D58A, true);
            y += 18;
            g.text(this.font, c.move, x, y, 0xFFFFD34A, true);
            y += 11;
            for (FormattedCharSequence line : this.font.split(Component.literal(c.moveText), w)) {
                g.text(this.font, line, x, y, 0xFFE8E8F0, false);
                y += 10;
            }
            y += 6;
            for (String k : com.alexh.capitalism.cards.CardAbilities.keywords(c)) {
                for (FormattedCharSequence line : this.font.split(Component.literal(k), w)) {
                    g.text(this.font, line, x, y, 0xFF9AD0F0, false);
                    y += 10;
                }
                y += 2;
            }
        } else {
            g.text(this.font, "Secret Rare art card: one pack in 100. Not played.", x, y, 0xFFB8C8D8, true);
            y += 14;
        }
        if (c.flavor != null && !c.flavor.isEmpty()) {
            y += 6;
            for (FormattedCharSequence line : this.font.split(Component.literal(c.flavor).withStyle(net.minecraft.ChatFormatting.ITALIC), w)) {
                g.text(this.font, line, x, y, 0xFF9A9AAA, false);
                y += 10;
            }
        }
        String hint = "Click or Esc to put it back";
        g.text(this.font, hint, (this.width - this.font.width(hint)) / 2, this.height - 14, 0xFF8A8A9A, false);
    }
}
