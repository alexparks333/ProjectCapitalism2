package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.cards.CardRarity;
import com.alexh.capitalism.cards.Serial;
import com.alexh.capitalism.cards.TradingCard;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;

import java.util.List;

// Drawing a trading card (cards/TradingCard) on screen: its face (tools/make_cards.ps1 draws the frame and the art,
// 128 x 176) with its words written on in the game's font (its name and HP, its kind and number, its move, its
// flavour line), or its back. Everything's in the card's own pixels, then scaled. Flat text, no shadows.
public final class CardArt {

    public static final int W = 128, H = 176;
    public static final Identifier BACK = Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/gui/cards/back.png");

    private CardArt() {
    }

    public static Identifier face(TradingCard card) {
        return Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/gui/cards/" + card.id + ".png");
    }

    // a numbered Epic's face (tools/make_cards.ps1: its tier's frame and colours, its serial plate blank)
    public static Identifier face(TradingCard card, Serial serial) {
        if (serial == null) return face(card);
        return Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/gui/cards/tiers/" + card.id + "_" + serial.tier() + ".png");
    }

    public static Identifier pack(TradingCard.CardSet set) {
        return pack(set.id);
    }

    // by its id: a set's, or "legendary" (cards/CardItems.LegendaryPack)
    public static Identifier pack(String id) {
        return Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/gui/cards/pack_" + id + ".png");
    }

    // A card with its middle at (cx, cy), `scale` times its size; `turn` 0 shows its back, 1 its face, between it's
    // flipping over (narrowing to an edge, then widening on the other side). `alpha` fades it.
    public static void draw(GuiGraphicsExtractor g, Font font, TradingCard card, float cx, float cy, float scale, float turn, float alpha) {
        draw(g, font, card, cx, cy, scale, turn, alpha, true);
    }

    // (words false: just its picture, for small cards, like on the card table)
    public static void draw(GuiGraphicsExtractor g, Font font, TradingCard card, float cx, float cy, float scale, float turn, float alpha, boolean words) {
        draw(g, font, card, null, cx, cy, scale, turn, alpha, words);
    }

    // (serial: a numbered one, cards/Serial; null a plain one)
    public static void draw(GuiGraphicsExtractor g, Font font, TradingCard card, Serial serial, float cx, float cy, float scale, float turn, float alpha, boolean words) {
        float sx = (float) Math.abs(Math.cos(Math.PI * Math.min(1, Math.max(0, turn))));
        if (sx < 0.02F) return;
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(sx * scale, scale);
        g.pose().translate(-W / 2F, -H / 2F);
        int a = Math.max(0, Math.min(255, (int) (alpha * 255))) << 24;
        if (turn < 0.5F) {
            g.blit(RenderPipelines.GUI_TEXTURED, BACK, 0, 0, 0.0F, 0.0F, W, H, W, H, W, H, a | 0xFFFFFF);
        } else {
            if (serial != null && alpha > 0.5F) aura(g, serial);
            g.blit(RenderPipelines.GUI_TEXTURED, face(card, serial), 0, 0, 0.0F, 0.0F, W, H, W, H, W, H, a | 0xFFFFFF);
            if (alpha > 0.5F) {
                if (serial != null) tierShine(g, serial);
                else shine(g, card);
            }
            if (serial != null && alpha > 0.5F) sparkles(g, serial);
            if (words && alpha > 0.5F) words(g, font, card, serial);
        }
        g.pose().popMatrix();
    }

    // A Rare or Epic card's shine: a band of light sweeping across it every few seconds (an Epic's gold, and faster)
    private static void shine(GuiGraphicsExtractor g, TradingCard card) {
        CardRarity r = card.rarity();
        if (r.ordinal() < CardRarity.RARE.ordinal()) return;
        boolean epic = r.ordinal() >= CardRarity.EPIC.ordinal();
        long period = epic ? 2200 : 3400;
        float t = (Util.getMillis() % period) / (float) period;
        float pos = -H * 0.6F - 30 + t * (W + H * 0.6F + 60) * 1.4F;
        int color = epic ? 0x50FFE6A0 : 0x40FFFFFF, soft = epic ? 0x28FFD060 : 0x20C0E0FF;
        for (int y = 0; y < H; y += 4) {
            float x = pos - y * 0.6F;
            fillRow(g, x - 10, x - 4, y, soft);
            fillRow(g, x - 4, x + 4, y, color);
            fillRow(g, x + 4, x + 10, y, soft);
        }
    }

    // â”€â”€ a numbered card (Friendsville.md > Numbered cards) â”€â”€

    // a glow round it in its tier's colour; the /5's and the 1/1's pulse
    private static void aura(GuiGraphicsExtractor g, Serial serial) {
        float pulse = serial.tier() <= 5 ? 0.55F + 0.45F * (float) Math.sin(Util.getMillis() / (serial.tier() == 1 ? 380.0 : 290.0)) : 0.7F;
        int rgb = serial.color() & 0xFFFFFF;
        int top = (int) ((serial.tier() <= 5 ? 0x70 : 0x48) * pulse);
        int reach = serial.tier() == 1 ? 9 : serial.tier() == 5 ? 7 : 5;
        for (int i = reach; i >= 1; i--) {
            int al = top * (reach + 1 - i) / (reach + 1) / 2;
            g.fill(-i, -i, W + i, H + i, (al << 24) | rgb);
        }
    }

    // its shine: the /25 a soft white band, the /10 a sharp quick glint, the /5 a hot orange one, the 1/1 a broad bright gold one
    private static void tierShine(GuiGraphicsExtractor g, Serial serial) {
        long period;
        int core, soft;
        float half;
        switch (serial.tier()) {
            case 25 -> { period = 2600; core = 0x48FFFFFF; soft = 0x20FFFFFF; half = 5; }
            case 10 -> { period = 1700; core = 0x90FFFFFF; soft = 0x20E0FFFF; half = 2; }
            case 5 -> { period = 3000; core = 0x60FFC860; soft = 0x30FF7820; half = 5; }
            default -> { period = 2800; core = 0x80FFFDE8; soft = 0x40FFD860; half = 9; }
        }
        float t = (Util.getMillis() % period) / (float) period;
        float pos = -H * 0.6F - 30 + t * (W + H * 0.6F + 60) * 1.4F;
        for (int y = 0; y < H; y += 4) {
            float x = pos - y * 0.6F;
            fillRow(g, x - half * 2.5F, x - half, y, soft);
            fillRow(g, x - half, x + half, y, core);
            fillRow(g, x + half, x + half * 2.5F, y, soft);
        }
    }

    // the /10's twinkles, the /5's embers rising off its art, the 1/1's gold twinkles
    private static void sparkles(GuiGraphicsExtractor g, Serial serial) {
        long now = Util.getMillis();
        if (serial.tier() == 25) return;
        if (serial.tier() == 5) {
            for (int k = 0; k < 14; k++) {
                float life = ((now / 2600F) + k * 0.37F) % 1F;
                int x = 8 + (k * 53) % 112 + (int) (Math.sin(life * 6 + k) * 3);
                int y = (int) (100 - life * 74);
                int al = (int) (255 * Math.min(1, Math.min(life * 6, (1 - life) * 2)));
                g.fill(x, y, x + 1, y + 1, (al << 24) | (k % 3 == 0 ? 0xFFE080 : 0xFF8A20));
                g.fill(x - 1, y - 1, x + 2, y + 2, ((al / 4) << 24) | 0xFF5010);
            }
            return;
        }
        boolean gold = serial.tier() == 1;
        int n = gold ? 10 : 6;
        for (int k = 0; k < n; k++) {
            float phase = ((now / (gold ? 1900F : 1600F)) + k * 0.29F) % 1F;
            float s = (float) Math.sin(phase * Math.PI);
            if (s < 0.15F) continue;
            int x = 8 + (k * 47 + 13) % 110, y = 26 + (k * 31 + 7) % (gold ? 124 : 70);
            int r = (int) (1 + s * (gold ? 3 : 2));
            int c = ((int) (255 * s) << 24) | (gold ? 0xFFFBE0 : 0xFFFFFF);
            g.fill(x - r, y, x + r + 1, y + 1, c);
            g.fill(x, y - r, x + 1, y + r + 1, c);
        }
    }

    private static void fillRow(GuiGraphicsExtractor g, float x0, float x1, int y, int color) {
        int a = (int) Math.max(1, x0), b = (int) Math.min(W - 1, x1);
        if (b > a) g.fill(a, y, b, Math.min(H - 1, y + 4), color);
    }

    // its words, in card pixels. Its numbers go over the icons tools/make_cards.ps1 drew: the Nether cost on the soul
    // fire (top right), a unit's attack on the sword (bottom left) and hearts on the heart (bottom right), an item's
    // turns on the clock.
    private static void words(GuiGraphicsExtractor g, Font font, TradingCard card, Serial serial) {
        // (an Epic's words are light, on its full art's dark panels)
        boolean epic = card.rarity().ordinal() >= CardRarity.EPIC.ordinal();
        int ink = epic ? 0xFFFFF0C8 : 0xFF1E1A14;
        if (card.isArt()) {
            // a Secret Rare's art card: its name, its ribbon, its flavour, its number past the set (tools/make_cards.ps1 DrawSecret)
            float ns = Math.min(0.95F, 108F / Math.max(1, font.width(card.title)));
            text(g, font, Component.literal(card.title), 10, 13.5F - 4 * ns, ns, ink);
            centered(g, font, Component.literal(card.rarity() == CardRarity.ULTRA ? "ULTRA RARE  ·  ART CARD" : "SECRET RARE  ·  ART CARD"), 64, 140.5F, 0.5F, 0xFFFFFFFF);
            if (serial != null) {
                wrapped(g, font, Component.literal(card.flavor).withStyle(ChatFormatting.ITALIC), 49, 150, 0.5F, 76, 2, 0xFFF0E0F0, true);
                outlined(g, font, serial.label(), 107.5F, 155.5F, 0.62F, serial.color());
            } else {
                wrapped(g, font, Component.literal(card.flavor).withStyle(ChatFormatting.ITALIC), 64, 150, 0.5F, 108, 2, 0xFFF0E0F0, true);
            }
            String no = card.number();
            text(g, font, Component.literal(no), 119 - font.width(no) * 0.5F, 165.5F, 0.5F, 0xFFFFD0F0);
            text(g, font, Component.literal(card.set().title), 21, 165.5F, 0.5F, 0xFFFFD0F0);
            return;
        }
        float nameScale = Math.min(0.95F, 90F / Math.max(1, font.width(card.title)));
        text(g, font, Component.literal(card.title), 10, 13.5F - 4 * nameScale, nameScale, ink);
        outlined(g, font, String.valueOf(card.cost), 112.5F, 13.5F, 1.1F, 0xFFFFFFFF);
        if (card.isUnit()) {
            if (!card.isPassive()) outlined(g, font, String.valueOf(card.power), 17, 96.5F, 1.0F, 0xFFFFFFFF);
            outlined(g, font, String.valueOf(card.hp), 110, 96, 1.0F, 0xFFFFFFFF);
        } else if (card.isItem()) {
            outlined(g, font, String.valueOf(card.turns()), 110, 96.5F, 1.0F, 0xFFFFFFFF);
        }
        centered(g, font, Component.literal(card.kind.label.toUpperCase() + "  ·  No. " + card.number().substring(0, 3)), 64, 103.5F, 0.5F, 0xFFFFFFFF);
        text(g, font, Component.literal(card.move), 12, 117, 0.72F, epic ? 0xFFF4D58A : ink);
        wrapped(g, font, Component.literal(card.moveText), 12, epic ? 129.5F : 128, 0.52F, 102, 3, epic ? 0xFFF0E8FA : 0xFF4A4232, false);
        // (a numbered card's flavour stays left of its serial plate, the plate's number in its tier's colour)
        if (serial != null) {
            wrapped(g, font, Component.literal(card.flavor).withStyle(ChatFormatting.ITALIC), 49, 149, 0.5F, 76, 2, 0xFFE0D8E8, true);
            outlined(g, font, serial.label(), 107.5F, 155.5F, 0.62F, serial.color());
        } else {
            wrapped(g, font, Component.literal(card.flavor).withStyle(ChatFormatting.ITALIC), 64, 149, 0.5F, 108, 2, epic ? 0xFFCDB8EC : 0xFF6E6450, true);
        }
        String no = card.number();
        int small = epic ? 0xFFE3C88A : 0xFF5A5040;
        text(g, font, Component.literal(no), 119 - font.width(no) * 0.5F, 165.5F, 0.5F, small);
        if (card.set() != null) text(g, font, Component.literal(card.set().title), 21, 165.5F, 0.5F, small);
    }

    // A card too small for its words (in your hand at the card table): its name, and its numbers over its icons, big
    // enough to read. cost < 0: not shown. (cx, cy) its middle, `scale` its size.
    public static void numbers(GuiGraphicsExtractor g, Font font, TradingCard card, float cx, float cy, float scale, int cost) {
        float left = cx - W / 2F * scale, top = cy - H / 2F * scale;
        float nameScale = Math.min(0.8F, (93 * scale) / Math.max(1, font.width(card.title)));
        text(g, font, Component.literal(card.title), left + 9 * scale, top + 13.5F * scale - 4 * nameScale, nameScale, card.rarity().ordinal() >= CardRarity.EPIC.ordinal() ? 0xFFFFF0C8 : 0xFF1E1A14);
        float ts = Math.max(0.75F, 1.1F * scale);
        if (cost >= 0) outlined(g, font, String.valueOf(cost), left + 112.5F * scale, top + 13.5F * scale, ts, 0xFFFFFFFF);
        if (card.isUnit()) {
            if (!card.isPassive()) outlined(g, font, String.valueOf(card.power), left + 17 * scale, top + 96 * scale, ts, 0xFFFFFFFF);
            outlined(g, font, String.valueOf(card.hp), left + 110 * scale, top + 96 * scale, ts, 0xFFFFFFFF);
        } else if (card.isItem()) {
            outlined(g, font, String.valueOf(card.turns()), left + 110 * scale, top + 96 * scale, ts, 0xFFFFFFFF);
        }
    }

    // a number centred on (cx, cy), with a dark outline round it so it reads over any picture
    public static void outlined(GuiGraphicsExtractor g, Font font, String s, float cx, float cy, float scale, int color) {
        float x = cx - font.width(s) * scale / 2 + 0.5F * scale, y = cy - 4 * scale + 0.5F * scale;
        Component c = Component.literal(s);
        for (int[] o : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}, {-1, -1}, {1, 1}, {-1, 1}, {1, -1}}) {
            text(g, font, c, x + o[0] * scale * 0.75F, y + o[1] * scale * 0.75F, scale, 0xFF120A06);
        }
        text(g, font, c, x, y, scale, color);
    }

    private static void text(GuiGraphicsExtractor g, Font font, Component s, float x, float y, float scale, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(font, s, 0, 0, color, false);
        g.pose().popMatrix();
    }

    private static void centered(GuiGraphicsExtractor g, Font font, Component s, float cx, float y, float scale, int color) {
        text(g, font, s, cx - font.width(s) * scale / 2, y, scale, color);
    }

    private static void wrapped(GuiGraphicsExtractor g, Font font, Component s, float x, float y, float scale, int width, int maxLines, int color, boolean center) {
        List<FormattedCharSequence> lines = font.split(s, (int) (width / scale));
        for (int i = 0; i < Math.min(maxLines, lines.size()); i++) {
            FormattedCharSequence line = lines.get(i);
            float lx = center ? x - font.width(line) * scale / 2 : x;
            g.pose().pushMatrix();
            g.pose().translate(lx, y + i * 9 * scale);
            g.pose().scale(scale, scale);
            g.text(font, line, 0, 0, color, false);
            g.pose().popMatrix();
        }
    }
}
