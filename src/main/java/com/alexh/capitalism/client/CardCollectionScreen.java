package com.alexh.capitalism.client;

import com.alexh.capitalism.cards.TradingCard;
import com.alexh.capitalism.network.CardCollectionPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Your card collection (cards/CardCollection; Shellby's shop's Collection button): a tab per set, every card of it in
// order, blacked out with a "?" until you've pulled one, and how many of the set you have. Scroll to see more; hover a
// card you have for its name. Esc or Back goes back to the shop.
public class CardCollectionScreen extends Screen {

    private static final float SCALE = 0.36F;
    private static final int GAP = 6, TOP = 58;

    private final @Nullable Screen parent;
    private final Set<String> have;
    private TradingCard.CardSet set = TradingCard.CardSet.BASE;
    private final List<Button> tabs = new ArrayList<>();
    private int scroll;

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
        this.addRenderableWidget(Button.builder(Component.literal("Back"), b -> this.onClose()).bounds(6, 6, 50, 18).build());
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.parent);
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
        this.scroll = Math.max(0, Math.min(this.maxScroll(), this.scroll - (int) (scrollY * 24)));
        return true;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        g.fill(0, 0, this.width, this.height, 0xD0080614);
        TradingCard.CardSet[] sets = TradingCard.CardSet.values();
        for (int i = 0; i < this.tabs.size(); i++) this.tabs.get(i).active = sets[i] != this.set;
        String head = "Your Collection: " + this.set.title + "  " + this.count(this.set) + " / " + this.total(this.set);
        g.text(this.font, head, (this.width - this.font.width(head)) / 2, 8, 0xFFF4D58A, true);
        List<TradingCard> cards = this.shown();
        int across = this.across();
        float cw = CardArt.W * SCALE, ch = CardArt.H * SCALE;
        float left = (this.width - (across * (cw + GAP) - GAP)) / 2F;
        g.enableScissor(0, TOP - 4, this.width, this.height);
        TradingCard hover = null;
        for (int i = 0; i < cards.size(); i++) {
            TradingCard c = cards.get(i);
            float x = left + (i % across) * (cw + GAP), y = TOP + (i / across) * (ch + GAP) - this.scroll;
            if (y + ch < TOP - 4 || y > this.height) continue;
            boolean got = this.have.contains(c.id);
            if (got) {
                CardArt.draw(g, this.font, c, x + cw / 2, y + ch / 2, SCALE, 1, 1, false);
            } else {
                // blacked out: its shape in shadow, a "?" on it
                g.pose().pushMatrix();
                g.pose().translate(x, y);
                g.pose().scale(SCALE, SCALE);
                g.blit(RenderPipelines.GUI_TEXTURED, CardArt.face(c), 0, 0, 0.0F, 0.0F, CardArt.W, CardArt.H, CardArt.W, CardArt.H, CardArt.W, CardArt.H, 0xFF14121C);
                g.pose().popMatrix();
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
        if (hover != null) {
            boolean got = this.have.contains(hover.id);
            List<Component> lines = got
                ? List.of(Component.literal(hover.title), Component.literal(hover.rarity().title).withColor(hover.rarity().argb))
                : List.of(Component.literal("???"), Component.literal("Not pulled yet").withColor(0xFF8A8A9A));
            g.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
        }
        if (this.maxScroll() > 0) {
            String tip = "Scroll for more";
            g.text(this.font, tip, this.width - this.font.width(tip) - 8, this.height - 12, 0xFF9090A0, false);
        }
    }
}
