package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.cards.CardAbilities;
import com.alexh.capitalism.cards.CardGame;
import com.alexh.capitalism.cards.TradingCard;
import com.alexh.capitalism.network.CardGameActionPacket;
import com.alexh.capitalism.network.CardGamePacket;
import com.alexh.capitalism.network.CardGamePacket.Step;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import static com.alexh.capitalism.network.CardGamePacket.*;

// The card table (cards/CardGame; Friendsville.md > The Card Game), on its play mat (tools/make_cards.ps1: board.png):
//   - Shellby's plate at the top (his face, his hearts, his Nether flames, his hand), yours at the bottom (your face).
//   - Each side's row of unit spots (5, more while a Chest or Shulker Box stands) and, on the left, its 2 item spots.
//   - Units on the table are pieces: their art, name, attack (sword) and hearts (heart), their keywords (Guard's steel
//     border and shield, Ranged's bow, Quick's feather), asleep (Zzz) or Frozen (ice). Items show their turns left.
//   - Your hand along the bottom (hover to raise one), the decks and End Turn on the right.
// Play a card by dragging it (or clicking it, then where it goes): a unit into your row, an item into an item spot. A
// spell that needs a target is CAST first (click or drag it: it goes up beside the table, big, and what it can go on
// lights up), then you click its target (right-click or Esc puts it back). Attack: drag from (or click) a unit of yours that glows
// green onto Shellby or one of his units (lit red; a Guard first). Right-click cancels, Space ends the turn, Esc
// leaves. Hover anything to see its card big, with what it means. The server's steps (CardGamePacket) play out one by
// one. Flat text, no shadows.
public class CardGameScreen extends Screen {

    // who you're playing (cards/Challenger, by the packet's FOE), and their face
    private com.alexh.capitalism.cards.Challenger foe() {
        com.alexh.capitalism.cards.Challenger[] all = com.alexh.capitalism.cards.Challenger.values();
        int i = this.step == null ? 0 : this.step.get(FOE);
        return all[i >= 0 && i < all.length ? i : 0];
    }

    // a Player vs Player game's other player (CardGamePacket.rival); empty: an NPC
    private String rival = "";

    private String foeName() {
        return this.rival.isEmpty() ? this.foe().title : this.rival;
    }

    private Identifier foeFace() {
        com.alexh.capitalism.cards.Challenger c = this.foe();
        return c == com.alexh.capitalism.cards.Challenger.SHELLBY ? SHELLBY : gui("foe_" + c.id);
    }

    private static Identifier gui(String name) {
        return Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/gui/cards/" + name + ".png");
    }

    private static final Identifier BOARD = gui("board"), PLATE_FOE = gui("plate_foe"), PLATE_YOU = gui("plate_you"), SHELLBY = gui("shellby"), GUARD_ICON = gui("guard");
    private static final Identifier SOUL_FIRE = Identifier.withDefaultNamespace("textures/block/soul_fire_0.png");
    private static final Identifier SWORD = Identifier.withDefaultNamespace("textures/item/iron_sword.png");
    private static final Identifier HEART = Identifier.withDefaultNamespace("textures/gui/sprites/hud/heart/full.png");
    private static final Identifier CLOCK = Identifier.withDefaultNamespace("textures/item/clock_00.png");
    private static final Identifier BOW = Identifier.withDefaultNamespace("textures/item/bow.png");
    private static final Identifier FEATHER = Identifier.withDefaultNamespace("textures/item/feather.png");
    private static final Identifier PHANTOM_MEMBRANE = Identifier.withDefaultNamespace("textures/item/phantom_membrane.png");
    private static final Identifier ICE = Identifier.withDefaultNamespace("textures/block/ice.png");
    private static Identifier item(String name) {
        return Identifier.withDefaultNamespace("textures/item/" + name + ".png");
    }
    private static final Identifier ARROW = item("arrow"), FIRE_CHARGE = item("fire_charge"), SPLASH = item("splash_potion"), EGG = item("egg"),
        TRIDENT = item("trident"), GLOWSTONE = item("glowstone_dust"), SNOWBALL = item("snowball"), SPIDER_EYE = item("spider_eye"),
        NETHERITE = item("netherite_sword"), LINGERING = item("lingering_potion"), ENDER_PEARL = item("ender_pearl");
    private static final Identifier WITHER_ROSE = Identifier.withDefaultNamespace("textures/block/wither_rose.png");

    // the game so far: captions, and whose turn they were in (the H panel)
    private record Line(String text, int side) {
    }

    private final List<Line> history = new ArrayList<>();
    private boolean showHistory;
    // a turn starting: its banner
    private long turnBannerAt = -1;
    private int turnBannerSide;

    // a unit piece and an item piece, in piece pixels; a plate
    private static final int TW = 60, TH = 76, IW = 50, IH = 62, PW = 150, PH = 44, GAP = 5;
    private static final long LEAD = 380;

    private final Deque<Step> queue = new ArrayDeque<>();
    private Step step, prev;
    private long stepAt;
    private int selected = -1, aiming = -1;
    // a spell being cast, waiting for its target: its hand index, and which card it is (dropped if the hand changes)
    private int casting = -1, castingCard = -1;

    // The Epic show (an Epic played, or an Epic using its power or attacking): sparks flying, the screen shaking, a
    // flash; each step's burst goes off once
    private static final class Spark {
        float x, y, vx, vy, life, max, size, gravity;
        int color;
    }

    private final List<Spark> sparks = new ArrayList<>();
    private long lastFrame = Util.getMillis(), shakeAt = -1, flashAt = -1;
    private float shakeAmp;
    private int flashColor;
    private boolean epicBurst, epicHit;
    private static final int[] EPIC_COLORS = {0xFFFFD860, 0xFF9A4FD6, 0xFFFFFFFF, 0xFFFF70C0, 0xFFE3B44C, 0xFF60E0FF};
    // each Epic's own entrance, aura and power (EpicFx)
    private final EpicFx epicFx = new EpicFx(new EpicFx.Host() {
        public void shake(float amp) {
            CardGameScreen.this.shake(amp);
        }

        public void flash(int color) {
            CardGameScreen.this.flash(color);
        }

        public int width() {
            return CardGameScreen.this.width;
        }

        public int height() {
            return CardGameScreen.this.height;
        }

        public float[] plate(int side) {
            return new float[]{CardGameScreen.this.rowCx, CardGameScreen.this.plateY(side)};
        }
    });
    private boolean dragging, left;
    // the turn timer (CardGame.turnSeconds: longer as the game goes on): counting from when your turn could start (Shellby's played out)
    private long turnFrom;
    private boolean timedOut;
    private double pressX, pressY;

    // the layout, worked out each frame
    private float k, ps, hs, tw, th, iw, ih, plateH, rowCx, foeRowY, youRowY, midY, foePlateY, youPlateY;

    private CardGameScreen() {
        super(Component.literal("Card Table"));
    }

    public static void receive(CardGamePacket packet) {
        if (packet.steps().isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() instanceof CardGameScreen open) {
            open.rival = packet.rival();
            open.queue.addAll(packet.steps());
        } else {
            // (a chest or other menu open: closed properly first, so the server knows)
            if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> && mc.player != null) mc.player.closeContainer();
            CardGameScreen screen = new CardGameScreen();
            screen.rival = packet.rival();
            screen.queue.addAll(packet.steps());
            screen.advance();
            mc.gui.setScreen(screen);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static void sound(SoundEvent sound, float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch));
    }

    // ── the steps playing out ──

    private void advance() {
        this.prev = this.step;
        Step s = this.queue.poll();
        if (s.caption().isEmpty() && this.prev != null) s = new Step(this.prev.caption(), s.head(), s.you(), s.foe(), s.hand(), s.items(), s.marks());
        this.step = s;
        this.stepAt = Util.getMillis();
        this.epicBurst = false;
        this.epicHit = false;
        this.epicFx.newStep();
        // an Epic with its own show plays its own sound (the Charged Creeper hisses: the bang comes when it goes off)
        boolean ownSound = this.epicUser(s) >= 0 && this.epicFx.startSound(TradingCard.values()[this.epicUser(s)], s.get(FX), s.get(ATK_SIDE) >= 0);
        if (!ownSound && this.epicUser(s) >= 0) sound(SoundEvents.BEACON_POWER_SELECT, 1.4F);
        if (s.get(PLAYED) >= 0) {
            TradingCard c = TradingCard.values()[s.get(PLAYED)];
            sound(c.isSpell() ? SoundEvents.SPLASH_POTION_BREAK : c.isItem() ? SoundEvents.CHEST_CLOSE : SoundEvents.WOOD_PLACE, 1.1F);
        }
        if (s.get(ATK_SIDE) >= 0) sound(SoundEvents.PLAYER_ATTACK_STRONG, 1.0F);
        boolean hurt = false, healed = false, broke = false;
        for (int i = 0; i + 2 < s.marks().length; i += 3) {
            if (s.marks()[i + 1] <= -10) broke = true;
            else if (s.marks()[i + 2] < 0) hurt = true;
            else healed = true;
        }
        if (hurt && s.get(ATK_SIDE) < 0 && s.get(FX) == FX_NONE) sound(SoundEvents.GENERIC_EXPLODE.value(), 1.6F);
        if (healed) sound(SoundEvents.PLAYER_LEVELUP, 1.6F);
        if (broke) sound(SoundEvents.WOOD_BREAK, 0.8F);
        if (this.prev != null && this.prev.get(TURN) != 0 && s.get(TURN) == 0 && s.get(OVER) == 0) sound(SoundEvents.NOTE_BLOCK_BELL.value(), 1.2F);
        if (this.prev != null && this.prev.get(TURN) != s.get(TURN) && s.get(OVER) == 0) {
            this.turnBannerAt = this.stepAt;
            this.turnBannerSide = s.get(TURN);
        }
        if (!s.caption().isEmpty() && (this.history.isEmpty() || !this.history.getLast().text().equals(s.caption()) || s.get(FX) != FX_NONE)) {
            this.history.add(new Line(s.caption(), s.get(TURN)));
            if (this.history.size() > 60) this.history.removeFirst();
        }
        if (!ownSound) switch (s.get(FX)) {
            case FX_FIRE -> sound(SoundEvents.BLAZE_SHOOT, 1.0F);
            case FX_ARROW, FX_FROST, FX_RAID -> sound(SoundEvents.ARROW_SHOOT, 1.0F);
            case FX_POTION -> sound(SoundEvents.SPLASH_POTION_THROW, 1.0F);
            case FX_EGG -> sound(SoundEvents.EGG_THROW, 1.0F);
            case FX_TRIDENT -> sound(SoundEvents.TRIDENT_THROW.value(), 1.0F);
            case FX_BOOM -> sound(SoundEvents.GENERIC_EXPLODE.value(), 0.9F);
            case FX_HEAL, FX_BUFF -> sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.3F);
            case FX_SWIFT -> sound(SoundEvents.ENDER_DRAGON_FLAP, 1.8F);
            case FX_DRAW -> sound(SoundEvents.BOOK_PAGE_TURN, 1.0F);
            case FX_SNOW -> sound(SoundEvents.SNOWBALL_THROW, 1.0F);
            case FX_FANGS -> sound(SoundEvents.EVOKER_FANGS_ATTACK, 1.0F);
            case FX_CURSE -> sound(SoundEvents.EVOKER_CAST_SPELL, 1.0F);
            case FX_POISON -> sound(SoundEvents.LINGERING_POTION_THROW, 1.0F);
            case FX_VOID -> sound(SoundEvents.ENDERMAN_SCREAM, 0.7F);
            case FX_FLOOD -> sound(SoundEvents.GENERIC_SPLASH, 0.8F);
            case FX_BREATH -> sound(SoundEvents.ENDER_DRAGON_GROWL, 1.0F);
            default -> {
            }
        }
        if (s.get(OVER) == 1) sound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F);
        if (s.get(OVER) == 2) sound(SoundEvents.VILLAGER_NO, 0.9F);
        // (the coin's click waits for the versus intro: drawn at the arrow)
        if (s.get(COIN) == 1) {
            this.coinSound = false;
            sound(SoundEvents.ANVIL_LAND, 0.5F);
        }
    }

    // Shellby's doings play slower than yours: you didn't see them coming
    private static boolean his(Step s) {
        return s.get(SRC_SIDE) == 1 || (s.get(SRC_SIDE) < 0 && s.get(TURN) == 1);
    }

    // how long a step's lead-in lasts (a wind-up and lunge, or a shot flying), before what it does shows
    private long lead(Step s) {
        int epic = this.epicUser(s);
        long own = epic >= 0 ? EpicFx.ownLead(TradingCard.values()[epic], s.get(FX), s.get(ATK_SIDE) >= 0) : -1;
        if (own >= 0) return own;
        return this.plainLead(s);
    }

    private long plainLead(Step s) {
        boolean his = his(s);
        if (s.get(ATK_SIDE) >= 0) return his ? 700 : 380;
        if (s.get(FX) == FX_DRAW) return 380;
        if (s.get(FX) != FX_NONE) return s.get(FX) == FX_BOOM ? (his ? 650 : 450) : his ? 750 : 520;
        return s.marks().length > 0 ? LEAD : 0;
    }

    private long duration(Step s) {
        if (s.get(COIN) == 1) return VERSUS_MS + 2400;
        if (this.epicPlay(s)) return Math.max(this.playDur(s), this.entryStart(s) + EpicFx.ENTRY_MS);
        boolean his = his(s);
        if (s.get(PLAYED) >= 0) return this.playDur(s);
        if (s.get(FX) == FX_DRAW) return 380 + 450;
        if (s.get(ATK_SIDE) >= 0 || s.get(FX) != FX_NONE || s.marks().length > 0) return this.lead(s) + (his ? 1000 : 750) + (this.epicUser(s) >= 0 ? 450 : 0);
        if (this.prev != null && this.prev.get(TURN) != s.get(TURN)) return 1100;
        return his ? 1100 : 700;
    }

    // how long a played card shows (Shellby's big on the left, then flying to its spot)
    private long playDur(Step s) {
        return his(s) ? 1700 : 600;
    }

    // when an Epic's entrance starts: a unit of his once his card has flown to its spot; yours, and spells, at once
    private long entryStart(Step s) {
        TradingCard c = TradingCard.values()[s.get(PLAYED)];
        return s.get(PLAYED_SIDE) == 1 && !c.isSpell() ? this.playDur(s) : 0;
    }

    private boolean busy() {
        return !this.queue.isEmpty() || (this.step.get(COIN) == 1 && Util.getMillis() - this.stepAt < this.duration(this.step));
    }

    private boolean myTurn() {
        return !this.busy() && this.step.get(TURN) == 0 && this.step.get(OVER) == 0;
    }

    // the table to draw: while a hit's on its way, as it was before it
    private Step board() {
        Step s = this.step;
        boolean lead = this.prev != null && Util.getMillis() - this.stepAt < this.lead(s);
        return lead ? this.prev : s;
    }

    private TradingCard handCard(int i) {
        return TradingCard.values()[this.step.hand()[i]];
    }

    private int slots(Step s, int side) {
        return Math.max(CardGame.BASE_SLOTS, Math.max(s.get(side == 0 ? YOU_SLOTS : FOE_SLOTS), s.units(side)));
    }

    // the card whose rules it follows: Herobrine's Shadow is the other side's last spell (null: none yet)
    private TradingCard rules(TradingCard c) {
        if (c != TradingCard.HEROBRINES_SHADOW) return c;
        int last = this.step.get(FOE_SPELL);
        return last >= 0 && last < TradingCard.values().length ? TradingCard.values()[last] : null;
    }

    private boolean canAfford(int handIndex) {
        Step s = this.step;
        TradingCard c = this.handCard(handIndex);
        if (c.cost > s.get(YOU_NETHER)) return false;
        if (c.isUnit()) return s.units(0) < s.get(YOU_SLOTS);
        if (c.isItem()) return s.item(0, 0) < 0 || s.item(0, 1) < 0;
        TradingCard r = this.rules(c);
        if (r == null) return false;
        if (r == TradingCard.BREEDING) {
            if (s.units(0) >= s.get(YOU_SLOTS)) return false;
            for (int i = 0; i < s.units(0); i++) if ((s.unit(0, i, 4) & PASSIVE) != 0) return true;
            return false;
        }
        if (r == TradingCard.WARDENS_HEARTBEAT) {
            if (s.get(FOE_PLAYED) < 2) return false;
            boolean prey = false;
            for (int i = 0; i < s.units(1); i++) if ((s.unit(1, i, 4) & SILENCED) != 0 || !CardAbilities.spellProof(TradingCard.values()[s.unit(1, i, 0)])) prey = true;
            return prey;
        }
        return switch (CardAbilities.target(r)) {
            case FRIENDLY_UNIT -> s.units(0) > 0;
            case ENEMY_UNIT -> s.units(1) > 0;
            case ANY_UNIT -> s.units(0) + s.units(1) > 0;
            default -> true;
        };
    }

    private boolean foeHasGuard() {
        for (int i = 0; i < this.step.units(1); i++) if ((this.step.unit(1, i, 4) & GUARD) != 0) return true;
        return false;
    }

    // a target your aiming unit may hit (-1: Shellby)
    private boolean validTarget(int index) {
        // the Ghast Mother flies: only a Ranged unit reaches her
        boolean ranged = this.aiming >= 0 && this.aiming < this.step.units(0) && (this.step.unit(0, this.aiming, 4) & RANGED) != 0;
        if (index >= 0 && index < this.step.units(1) && (this.step.unit(1, index, 4) & FLYING) != 0 && !ranged) return false;
        if (!this.foeHasGuard()) return true;
        if (this.aiming >= 0 && this.aiming < this.step.units(0) && (this.step.unit(0, this.aiming, 4) & PIERCE) != 0) return true;
        return index >= 0 && (this.step.unit(1, index, 4) & GUARD) != 0;
    }

    // a unit the selected spell may go on
    private boolean spellTarget(TradingCard spell, int side, int index) {
        TradingCard r = this.rules(spell);
        if (r == null) return false;
        if (index < 0) return CardAbilities.target(r) == CardAbilities.Target.ANY || (CardAbilities.target(r) == CardAbilities.Target.ENEMY && side == 1);
        if (r == TradingCard.BREEDING && (side != 0 || index >= this.step.units(0) || (this.step.unit(0, index, 4) & PASSIVE) == 0)) return false;
        if (spell.isSpell() && index < this.step.units(side) && (this.step.unit(side, index, 4) & SILENCED) == 0 && CardAbilities.spellProof(TradingCard.values()[this.step.unit(side, index, 0)])) return false;
        if (index < this.step.units(side) && this.step.unit(side, index, 1) > CardAbilities.maxAttack(r)) return false;
        return switch (CardAbilities.target(r)) {
            case FRIENDLY_UNIT -> side == 0;
            case ENEMY_UNIT, ENEMY -> side == 1;
            case ANY_UNIT, ANY -> true;
            case NONE -> false;
        };
    }

    // the spell waiting for its target, if it's still that card in that spot and your turn
    private TradingCard castingSpell() {
        if (this.casting < 0) return null;
        if (!this.myTurn() || this.casting >= this.step.hand().length || this.step.hand()[this.casting] != this.castingCard) {
            this.casting = -1;
            return null;
        }
        return this.handCard(this.casting);
    }

    // a hand card that's a spell needing a target
    private boolean targeted(TradingCard c) {
        // (the Trapped Chest too: it picks the enemy unit it eats, if there's one)
        if (c == TradingCard.TRAPPED_CHEST) return this.step.units(1) > 0;
        TradingCard r = this.rules(c);
        return c.isSpell() && r != null && CardAbilities.target(r) != CardAbilities.Target.NONE;
    }

    // ── a pick (the Lost Miner's dig, the Endless Minecart, a free card's target): it waits on your screen ──

    // the Lost Miner: the card picked to play (then one to draw); what pick it's for (a new one starts over)
    private int pickPlay = -1;
    private String pickKey = "";

    // the pick waiting for you now (0: none): PICK_MINER 1, PICK_CART 2, PICK_TARGET 3
    private int myPick() {
        if (this.step == null || !this.myTurn()) return 0;
        int k = this.step.get(PICK);
        String key = k + ":" + this.step.get(PICK_A) + ":" + this.step.get(PICK_B) + ":" + this.step.get(PICK_C);
        if (!key.equals(this.pickKey)) {
            this.pickKey = key;
            this.pickPlay = -1;
        }
        return Math.max(0, k);
    }

    private List<TradingCard> pickCards() {
        List<TradingCard> out = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            int c = this.step.get(PICK_A + i);
            if (c >= 0 && c < TradingCard.values().length) out.add(TradingCard.values()[c]);
        }
        return out;
    }

    private float pickScale() {
        return Math.min(this.height * 0.42F / CardArt.H, this.width * 0.2F / CardArt.W);
    }

    private float pickX(int i, int n) {
        return this.width / 2F + (i - (n - 1) / 2F) * (CardArt.W * this.pickScale() + 16);
    }

    private float pickY() {
        return this.height * 0.48F;
    }

    // the pick's card under the mouse, -1 none
    private int pickAt(double mx, double my, int n) {
        float sc = this.pickScale();
        for (int i = 0; i < n; i++) if (this.in(mx, my, this.pickX(i, n), this.pickY(), CardArt.W * sc, CardArt.H * sc)) return i;
        return -1;
    }

    // a click while a pick waits (true: it's used)
    private boolean pickClick(double mx, double my) {
        int kind = this.myPick();
        if (kind == 0) return false;
        if (kind == 3) {
            TradingCard card = this.pickCards().isEmpty() ? null : this.pickCards().getFirst();
            int[] t = card == null ? null : this.castTargetAt(card, mx, my);
            if (t != null) {
                this.send(CardGameActionPacket.CHOOSE, t[0], t[1], 0);
                sound(SoundEvents.EVOKER_CAST_SPELL, 1.4F);
            } else sound(SoundEvents.VILLAGER_NO, 1.4F);
            return true;
        }
        List<TradingCard> cards = this.pickCards();
        int i = this.pickAt(mx, my, cards.size());
        if (i < 0) return true;
        if (kind == 2) {
            this.send(CardGameActionPacket.CHOOSE, i, 0, 0);
            sound(SoundEvents.MINECART_RIDING, 1.4F);
            return true;
        }
        if (cards.size() == 2) {
            this.send(CardGameActionPacket.CHOOSE, i, 1 - i, 0);
            sound(SoundEvents.BOOK_PAGE_TURN, 1.2F);
        } else if (this.pickPlay < 0) {
            this.pickPlay = i;
            sound(SoundEvents.BOOK_PAGE_TURN, 1.4F);
        } else if (this.pickPlay == i) {
            this.pickPlay = -1;
            sound(SoundEvents.BOOK_PUT, 1.2F);
        } else {
            this.send(CardGameActionPacket.CHOOSE, this.pickPlay, i, 0);
            this.pickPlay = -1;
            sound(SoundEvents.BOOK_PAGE_TURN, 1.0F);
        }
        return true;
    }

    private void drawPick(GuiGraphicsExtractor g, int mouseX, int mouseY, long now) {
        int k = this.step.get(PICK);
        if (k < 0 && this.queue.isEmpty() && this.step.get(OVER) == 0) {
            // the other player's picking
            String who = this.rival.isEmpty() ? this.foeName() : this.rival;
            g.fill(0, (int) this.midY - 9, this.width, (int) this.midY + 9, 0xA0000000);
            this.centered(g, who + " is picking" + ".".repeat((int) (now / 400 % 4)), this.width / 2F, this.midY - 4, 0.9F, 0xFFF4D58A);
            return;
        }
        int kind = this.myPick();
        if (kind == 0) return;
        List<TradingCard> cards = this.pickCards();
        if (kind == 3) {
            // aiming a free card: the card on the left, each target it can take bracketed
            TradingCard card = cards.isEmpty() ? null : cards.getFirst();
            if (card == null) return;
            g.fill(0, 0, this.width, 18, 0xB0000000);
            this.centered(g, "Pick a target for " + card.title + " (free)", this.width / 2F, 5, 1.0F, 0xFFF4D58A);
            CardArt.draw(g, this.font, card, 60, this.height / 2F, 0.55F, 0, 1);
            int pulse = (int) (155 + 100 * Math.abs(Math.sin(now / 250.0)));
            for (int side = 0; side < 2; side++) {
                for (int i = 0; i < this.step.units(side); i++) {
                    if (!this.spellTarget(card, side, i)) continue;
                    float[] at = this.markPos(this.step, side, i);
                    this.brackets(g, at[0], at[1], this.tw * 0.62F, (pulse << 24) | 0xFFD860);
                }
                if (this.spellTarget(card, side, -1)) this.brackets(g, this.rowCx, this.plateY(side), this.plateH * 0.7F, (pulse << 24) | 0xFFD860);
            }
            return;
        }
        g.fill(0, 0, this.width, this.height, 0xB0000000);
        float sc = this.pickScale(), top = this.pickY() - CardArt.H * sc / 2;
        String title = kind == 2 ? "The Endless Minecart: pick a unit to keep"
            : this.pickPlay < 0 ? "The Lost Miner: pick a card to PLAY for free" : "Now pick one to DRAW" + (cards.size() == 3 ? " (the last is discarded)" : "");
        this.centered(g, title, this.width / 2F, top - 26, 1.4F, 0xFFF4D58A);
        if (kind == 1 && this.pickPlay >= 0) this.centered(g, "(click the PLAY card again to change it)", this.width / 2F, top - 12, 0.7F, 0xFFB0B0B0);
        int hover = this.pickAt(mouseX, mouseY, cards.size());
        for (int i = 0; i < cards.size(); i++) {
            float x = this.pickX(i, cards.size()), y = this.pickY() - (i == hover ? 6 : 0);
            if (i == hover || i == this.pickPlay) PackScreen.glow(g, x, y, CardArt.W * sc * 0.75F, CardArt.H * sc * 0.6F, i == this.pickPlay ? 0x7060FF60 : 0x60FFE070);
            CardArt.draw(g, this.font, cards.get(i), x, y, sc, 0, 1);
            // what happens to it
            String tag = null;
            int color = 0;
            if (kind == 1) {
                if (i == this.pickPlay) { tag = "PLAY"; color = 0xFF40A040; }
                else if (this.pickPlay >= 0 && i == hover) { tag = "DRAW"; color = 0xFF3A70C0; }
                else if (this.pickPlay >= 0 && hover >= 0 && hover != this.pickPlay && cards.size() == 3) { tag = "DISCARD"; color = 0xFFB03030; }
                else if (this.pickPlay < 0 && i == hover) { tag = "PLAY"; color = 0xFF40A040; }
            } else if (i == hover) { tag = "KEEP"; color = 0xFFC08A20; }
            if (tag != null) {
                float ty = y + CardArt.H * sc / 2 + 10;
                int w = this.font.width(tag) + 12;
                g.fill((int) (x - w / 2F), (int) ty - 7, (int) (x + w / 2F), (int) ty + 7, color);
                this.centered(g, tag, x, ty - 4, 1.0F, 0xFFFFFFFF);
            }
        }
        if (this.turnFrom > 0) {
            int secs = (int) Math.max(0, Math.ceil((this.turnMs() - (now - this.turnFrom)) / 1000.0));
            this.centered(g, "Out of time: it's picked at random  ·  " + secs + "s", this.width / 2F, this.pickY() + CardArt.H * sc / 2 + 24, 0.75F, secs <= 10 ? 0xFFFF8060 : 0xFFB0B0B0);
        }
    }

    private void startCasting(int hand) {
        this.casting = hand;
        this.castingCard = this.step.hand()[hand];
        this.selected = -1;
        this.dragging = false;
        sound(SoundEvents.EVOKER_PREPARE_ATTACK, 1.4F);
    }

    // the casting spell's target under the mouse: {side, index} (index -1: a player), or null
    private int[] castTargetAt(TradingCard spell, double mx, double my) {
        for (int side = 0; side < 2; side++) {
            int u = this.unitAt(this.step, side, mx, my);
            if (u >= 0 && this.spellTarget(spell, side, u)) return new int[]{side, u};
            if (u < 0 && this.onPlate(side, mx, my) && this.spellTarget(spell, side, -1)) return new int[]{side, -1};
        }
        return null;
    }

    // ── layout ──

    private void layout() {
        Step s = this.step;
        this.hs = Math.max(0.22F, Math.min(0.55F, this.height * 0.36F / 176));
        float handVisible = 176 * this.hs * 0.40F;
        this.ps = Math.max(0.6F, Math.min(1.0F, this.height / 400F));
        this.plateH = PH * this.ps;
        float avail = this.height - handVisible - 2 * this.plateH - 8 - 22 - 12;
        float kH = avail / (2 * TH);
        int cap = Math.max(this.slots(s, 0), this.slots(s, 1));
        float kW = (this.width - 8 - 8 - 12 - 86 - cap * GAP - 8) / (float) (2 * IW + cap * TW);
        this.k = Math.max(0.4F, Math.min(1.6F, Math.min(kH, kW)));
        this.tw = TW * this.k;
        this.th = TH * this.k;
        this.iw = IW * this.k;
        this.ih = IH * this.k;
        float rowLeft = 8 + 2 * (this.iw + 4) + 12, rowRight = this.width - 86;
        this.rowCx = (rowLeft + rowRight) / 2;
        this.foePlateY = 4 + this.plateH / 2;
        this.foeRowY = 4 + this.plateH + 6 + this.th / 2;
        this.midY = this.foeRowY + this.th / 2 + 11;
        this.youRowY = this.midY + 11 + this.th / 2;
        this.youPlateY = this.youRowY + this.th / 2 + 6 + this.plateH / 2;
    }

    private float rowY(int side) {
        return side == 0 ? this.youRowY : this.foeRowY;
    }

    private float slotX(int j, int slots) {
        return this.rowCx + (j - (slots - 1) / 2F) * (this.tw + GAP);
    }

    private float itemX(int spot) {
        return 8 + this.iw / 2 + spot * (this.iw + 4);
    }

    private float plateY(int side) {
        return side == 0 ? this.youPlateY : this.foePlateY;
    }

    // where a player's heart sits on their plate
    private float heartX() {
        return this.rowCx + (128 - PW / 2F) * this.ps;
    }

    private float handRestY() {
        return this.height - 176 * this.hs * 0.40F + 176 * this.hs / 2;
    }

    private float handX(int i, int n) {
        float cw = 128 * this.hs;
        float spacing = Math.min(cw + 4, (this.width - 200F) / Math.max(1, n));
        return this.rowCx - spacing * (n - 1) / 2 + i * spacing;
    }

    private boolean in(double mx, double my, float cx, float cy, float w, float h) {
        return Math.abs(mx - cx) <= w / 2 && Math.abs(my - cy) <= h / 2;
    }

    private int hoveredHand(double mx, double my) {
        if (this.step == null) return -1;
        int n = this.step.hand().length;
        float cw = 128 * this.hs, ch = 176 * this.hs;
        for (int i = n - 1; i >= 0; i--) {
            if (this.in(mx, my, this.handX(i, n), this.handRestY(), cw, ch)) return i;
            if (i == this.selected && this.in(mx, my, this.handX(i, n), this.height - ch / 2 - 2, cw, ch)) return i;
        }
        return -1;
    }

    private int unitAt(Step s, int side, double mx, double my) {
        int n = s.units(side), slots = this.slots(s, side);
        for (int i = 0; i < n; i++) if (this.in(mx, my, this.slotX(i, slots), this.rowY(side), this.tw, this.th)) return i;
        return -1;
    }

    private int itemSpotAt(int side, double mx, double my) {
        for (int j = 0; j < CardGame.ITEM_SLOTS; j++) if (this.in(mx, my, this.itemX(j), this.rowY(side), this.iw, this.ih)) return j;
        return -1;
    }

    private boolean onPlate(int side, double mx, double my) {
        return this.in(mx, my, this.rowCx, this.plateY(side), PW * this.ps, this.plateH);
    }

    private boolean onYourRow(double mx, double my) {
        int slots = this.slots(this.step, 0);
        float x0 = this.slotX(0, slots) - this.tw, x1 = this.slotX(slots - 1, slots) + this.tw;
        return mx > x0 && mx < x1 && Math.abs(my - this.youRowY) < this.th / 2 + 10;
    }

    private boolean onTable(double mx, double my) {
        return my > this.foeRowY - this.th / 2 - 4 && my < this.youRowY + this.th / 2 + 8 && mx > 4 && mx < this.width - 86;
    }

    // where a unit dropped at mx goes in your row
    private int dropPosition(double mx) {
        int n = this.step.units(0), slots = this.slots(this.step, 0);
        int pos = 0;
        for (int j = 0; j < n; j++) if (mx > this.slotX(j, slots)) pos = j + 1;
        return pos;
    }

    private int endX() {
        return this.width - 80;
    }

    private int endY() {
        return (int) this.midY - 11;
    }

    private boolean onEnd(double mx, double my) {
        return mx >= this.endX() && mx < this.endX() + 72 && my >= this.endY() && my < this.endY() + 22;
    }

    // ── input ──

    // how long this turn of yours lasts (CardGame.turnSeconds, by how many turns you've had)
    private long turnMs() {
        return CardGame.turnSeconds(this.step == null ? 1 : this.step.get(YOU_TURNS)) * 1000L;
    }

    private void send(int action, int a, int b, int c) {
        ClientPacketDistributor.sendToServer(new CardGameActionPacket(action, a, b, c));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.step == null) return super.mouseClicked(event, doubleClick);
        double mx = event.x(), my = event.y();
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            if (this.pickPlay >= 0) {
                this.pickPlay = -1;
                sound(SoundEvents.BOOK_PUT, 1.2F);
                return true;
            }
            if (this.casting >= 0) sound(SoundEvents.BOOK_PUT, 1.2F);
            this.selected = -1;
            this.aiming = -1;
            this.casting = -1;
            return true;
        }
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || !this.myTurn()) return true;
        this.pressX = mx;
        this.pressY = my;
        if (this.onEnd(mx, my)) {
            this.selected = -1;
            this.aiming = -1;
            this.casting = -1;
            this.send(CardGameActionPacket.END_TURN, 0, 0, 0);
            sound(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F);
            return true;
        }
        // a pick waiting: the click is for it
        if (this.pickClick(mx, my)) return true;
        // a spell waiting for its target: this click picks it (or, on your hand, puts it back)
        TradingCard spell = this.castingSpell();
        if (spell != null) {
            int[] t = this.castTargetAt(spell, mx, my);
            if (t != null) {
                // (the Trapped Chest goes on the end of your row, eating the one picked)
                if (spell == TradingCard.TRAPPED_CHEST) this.send(CardGameActionPacket.PLAY, this.casting, this.step.units(0), t[1]);
                else this.send(CardGameActionPacket.PLAY, this.casting, t[0], t[1]);
                this.casting = -1;
                return true;
            }
            if (this.hoveredHand(mx, my) < 0) {
                sound(SoundEvents.VILLAGER_NO, 1.4F);
                return true;
            }
            this.casting = -1;
        }
        if (this.aiming >= 0) {
            this.tryAttack(mx, my);
            this.aiming = -1;
            return true;
        }
        if (this.selected >= 0 && this.hoveredHand(mx, my) < 0) {
            this.drop(mx, my);
            return true;
        }
        int hand = this.hoveredHand(mx, my);
        if (hand >= 0) {
            if (this.canAfford(hand) && this.targeted(this.handCard(hand))) {
                this.startCasting(hand);
            } else if (this.canAfford(hand)) {
                this.selected = hand;
                this.dragging = true;
                sound(SoundEvents.BOOK_PAGE_TURN, 1.4F);
            } else {
                sound(SoundEvents.VILLAGER_NO, 1.4F);
            }
            return true;
        }
        int unit = this.unitAt(this.step, 0, mx, my);
        if (unit >= 0 && (this.step.unit(0, unit, 4) & READY) != 0) {
            this.aiming = unit;
            return true;
        }
        this.selected = -1;
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        double mx = event.x(), my = event.y();
        if (this.myPick() != 0) {
            this.dragging = false;
            return super.mouseReleased(event);
        }
        boolean moved = Math.abs(mx - this.pressX) + Math.abs(my - this.pressY) > 6;
        if (this.dragging) {
            this.dragging = false;
            if (moved) this.drop(mx, my);
        } else if (this.aiming >= 0 && moved && this.myTurn()) {
            if (this.tryAttack(mx, my)) this.aiming = -1;
        }
        return super.mouseReleased(event);
    }

    private boolean tryAttack(double mx, double my) {
        int target = this.unitAt(this.step, 1, mx, my);
        boolean hero = target < 0 && this.onPlate(1, mx, my);
        if ((target >= 0 || hero) && this.validTarget(target)) {
            this.send(CardGameActionPacket.ATTACK, this.aiming, target, 0);
            return true;
        }
        return false;
    }

    // the picked-up hand card goes where it was dropped (if it can)
    private void drop(double mx, double my) {
        int h = this.selected;
        this.selected = -1;
        if (h < 0 || h >= this.step.hand().length || !this.canAfford(h)) return;
        TradingCard c = this.handCard(h);
        if (c.isUnit()) {
            if (this.targeted(c)) this.startCasting(h);
            else if (this.onYourRow(mx, my)) this.send(CardGameActionPacket.PLAY, h, this.dropPosition(mx), -1);
        } else if (c.isItem()) {
            int spot = this.itemSpotAt(0, mx, my);
            if (spot >= 0 && this.step.item(0, spot) < 0) this.send(CardGameActionPacket.PLAY, h, spot, 0);
        } else if (this.rules(c) != null && CardAbilities.target(this.rules(c)) == CardAbilities.Target.NONE) {
            if (this.onTable(mx, my)) this.send(CardGameActionPacket.PLAY, h, -1, -1);
        } else {
            this.startCasting(h);
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_ESCAPE && (this.casting >= 0 || this.aiming >= 0 || this.selected >= 0)) {
            this.casting = -1;
            this.aiming = -1;
            this.selected = -1;
            this.dragging = false;
            return true;
        }
        if (event.key() == InputConstants.KEY_H) {
            this.showHistory = !this.showHistory;
            return true;
        }
        if (this.step != null && this.myTurn() && event.key() == InputConstants.KEY_SPACE) {
            this.selected = -1;
            this.aiming = -1;
            this.casting = -1;
            this.send(CardGameActionPacket.END_TURN, 0, 0, 0);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        if (!this.left && this.step != null) {
            this.left = true;
            this.send(CardGameActionPacket.LEAVE, 0, 0, 0);
        }
        super.onClose();
    }

    // ── drawing helpers ──

    private void text(GuiGraphicsExtractor g, String s, float x, float y, float scale, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(this.font, s, 0, 0, color, false);
        g.pose().popMatrix();
    }

    private void centered(GuiGraphicsExtractor g, String s, float cx, float y, float scale, int color) {
        this.text(g, s, cx - this.font.width(s) * scale / 2, y, scale, color);
    }

    // a texture (or a piece of one), `w` x `h` on screen, its middle at (cx, cy)
    private static void tex(GuiGraphicsExtractor g, Identifier t, float cx, float cy, float w, float h, int u, int v, int sw, int sh, int texW, int texH, int color) {
        g.pose().pushMatrix();
        g.pose().translate(cx - w / 2, cy - h / 2);
        g.pose().scale(w / sw, h / sh);
        g.blit(RenderPipelines.GUI_TEXTURED, t, 0, 0, u, v, sw, sh, sw, sh, texW, texH, color);
        g.pose().popMatrix();
    }

    private static void icon(GuiGraphicsExtractor g, Identifier t, float cx, float cy, float size, int texW, int texH, int color) {
        tex(g, t, cx, cy, size, size, 0, 0, Math.min(16, texW), Math.min(16, texW), texW, texH, color);
    }

    private static void frame(GuiGraphicsExtractor g, float cx, float cy, float w, float h, int t, int color) {
        int x0 = (int) (cx - w / 2) - t, y0 = (int) (cy - h / 2) - t, x1 = (int) (cx + w / 2) + t, y1 = (int) (cy + h / 2) + t;
        g.fill(x0, y0, x1, y0 + t, color);
        g.fill(x0, y1 - t, x1, y1, color);
        g.fill(x0, y0, x0 + t, y1, color);
        g.fill(x1 - t, y0, x1, y1, color);
    }

    // an empty spot: dark glass with gold corners
    private static void emptySpot(GuiGraphicsExtractor g, float cx, float cy, float w, float h, int fill) {
        int x0 = (int) (cx - w / 2), y0 = (int) (cy - h / 2), x1 = (int) (cx + w / 2), y1 = (int) (cy + h / 2);
        g.fill(x0, y0, x1, y1, fill);
        int c = 0x90E3B44C, l = Math.max(3, (int) (w / 6));
        g.fill(x0, y0, x0 + l, y0 + 1, c);
        g.fill(x0, y0, x0 + 1, y0 + l, c);
        g.fill(x1 - l, y0, x1, y0 + 1, c);
        g.fill(x1 - 1, y0, x1, y0 + l, c);
        g.fill(x0, y1 - 1, x0 + l, y1, c);
        g.fill(x0, y1 - l, x0 + 1, y1, c);
        g.fill(x1 - l, y1 - 1, x1, y1, c);
        g.fill(x1 - 1, y1 - l, x1, y1, c);
    }

    private static int darker(int argb, float f) {
        int r = (int) (((argb >> 16) & 255) * f), gr = (int) (((argb >> 8) & 255) * f), b = (int) ((argb & 255) * f);
        return 0xFF000000 | r << 16 | gr << 8 | b;
    }

    // ── the pieces ──

    // a unit on the table
    private void drawUnit(GuiGraphicsExtractor g, Step s, int side, int i, float x, float y, int mouseX, int mouseY, long now) {
        TradingCard card = TradingCard.values()[s.unit(side, i, 0)];
        int atk = s.unit(side, i, 1), hp = s.unit(side, i, 2), max = s.unit(side, i, 3), flags = s.unit(side, i, 4);
        float w = this.tw * ((flags & SMALL) != 0 ? 0.85F : 1), h = this.th * ((flags & SMALL) != 0 ? 0.85F : 1), k = w / TW;
        boolean live = s == this.step;
        // what it glows: ready (yours, your turn), aimed with, a target, where a spell can go
        int glow = 0;
        if (live && side == 0 && this.myTurn() && (flags & READY) != 0) {
            float pulse = 0.6F + 0.4F * (float) Math.sin(now / 200.0);
            glow = this.aiming == i ? 0xFFFFF060 : ((int) (pulse * 255) << 24) | 0x50F050;
        }
        if (live && side == 1 && this.myTurn() && this.aiming >= 0 && this.validTarget(i)) glow = this.unitAt(s, 1, mouseX, mouseY) == i ? 0xFFFF6060 : 0xFFC03030;
        TradingCard spell = live ? this.castingSpell() : null;
        if (spell != null && this.spellTarget(spell, side, i)) {
            float pulse = 0.6F + 0.4F * (float) Math.sin(now / 140.0);
            glow = this.unitAt(s, side, mouseX, mouseY) == i ? 0xFFE0A0FF : ((int) (pulse * 255) << 24) | 0x9050E0;
        }
        if (glow != 0) frame(g, x, y, w, h, 2, glow);
        // an Epic on the table: a gold and violet shimmer round it, a glint running round its edge
        if (card.rarity().ordinal() >= com.alexh.capitalism.cards.CardRarity.EPIC.ordinal()) {
            int[] ecol = EpicFx.colors(card);
            int col = ((now / 450) % 2 == 0 ? ecol[0] : ecol[1]) & 0xFFFFFF;
            float pulse = 0.55F + 0.45F * (float) Math.sin(now / 220.0);
            frame(g, x, y, w + 4, h + 4, 1, ((int) (pulse * 200) << 24) | col);
            float per = 2 * (w + h), d = (now % 2000) / 2000F * per;
            float gx0 = x - w / 2, gy0 = y - h / 2;
            for (int t = 0; t < 6; t++) {
                float dd = ((d - t * 3) % per + per) % per;
                float px = dd < w ? gx0 + dd : dd < w + h ? gx0 + w : dd < 2 * w + h ? gx0 + w - (dd - w - h) : gx0;
                float py = dd < w ? gy0 : dd < w + h ? gy0 + (dd - w) : dd < 2 * w + h ? gy0 + h : gy0 + h - (dd - 2 * w - h);
                int sz = t == 0 ? 2 : 1, a = 255 - t * 40;
                g.fill((int) px - sz, (int) py - sz, (int) px + sz + 1, (int) py + sz + 1, (a << 24) | (t == 0 ? 0xFFFFFF : col));
            }
        }
        // Guard: a steel border
        if ((flags & GUARD) != 0) frame(g, x, y, w, h, (int) Math.max(2, 2 * k), 0xFFB8C4D0);
        int x0 = (int) (x - w / 2), y0 = (int) (y - h / 2), x1 = (int) (x + w / 2), y1 = (int) (y + h / 2);
        g.fill(x0, y0, x1, y1, 0xFF120C08);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, darker(card.kind.color, 0.55F));
        // its art
        float artW = w - 4, artH = artW * 75 / 110;
        tex(g, CardArt.face(card), x0 + 2 + artW / 2, y0 + 2 + artH / 2, artW, artH, 9, 24, 110, 75, 128, 176, 0xFFFFFFFF);
        float artBottom = y0 + 2 + artH;
        // asleep: dimmed, Zzz; Frozen: iced over
        if ((flags & ASLEEP) != 0) {
            g.fill(x0 + 2, y0 + 2, x1 - 2, (int) artBottom, 0x70000020);
            float bob = (float) Math.sin(now / 300.0) * 1.5F;
            this.text(g, "z", x1 - 14 * k, y0 + 10 * k + bob, 0.7F * Math.max(0.8F, k), 0xFFD0D8FF);
            this.text(g, "Z", x1 - 9 * k, y0 + 4 * k - bob, 0.9F * Math.max(0.8F, k), 0xFFE8ECFF);
        }
        if ((flags & FROZEN) != 0) {
            tex(g, ICE, x, y0 + 2 + artH / 2, artW, artH, 0, 0, 16, 16, 16, 16, 0xA0FFFFFF);
            this.centered(g, "FROZEN", x, y0 + 2 + artH / 2 - 3, 0.6F * Math.max(0.8F, k), 0xFFFFFFFF);
        }
        // keyword marks on the art's corner
        float ik = 9 * Math.max(0.8F, k);
        float ix = x0 + 2 + ik / 2 + 1;
        if ((flags & RANGED) != 0) {
            icon(g, BOW, ix, y0 + 2 + ik / 2 + 1, ik, 16, 16, 0xFFFFFFFF);
            ix += ik;
        }
        if ((flags & QUICK) != 0) {
            icon(g, FEATHER, ix, y0 + 2 + ik / 2 + 1, ik, 16, 16, 0xFFFFFFFF);
            ix += ik;
        }
        if ((flags & FLYING) != 0) {
            icon(g, PHANTOM_MEMBRANE, ix, y0 + 2 + ik / 2 + 1, ik, 16, 16, 0xFFFFFFFF);
            ix += ik;
        }
        if ((flags & PIERCE) != 0) icon(g, NETHERITE, ix, y0 + 2 + ik / 2 + 1, ik, 16, 16, 0xFFFFFFFF);
        // Poisoned (green) and Withered (black): a tint, and an icon on the art's lower right
        float sx = x1 - 2 - ik / 2 - 1;
        if ((flags & WITHER) != 0) {
            g.fill(x0 + 2, y0 + 2, x1 - 2, (int) artBottom, 0x40200020);
            icon(g, WITHER_ROSE, sx, artBottom - ik / 2 - 1, ik, 16, 16, 0xFFFFFFFF);
            sx -= ik;
        }
        if ((flags & POISON) != 0) {
            g.fill(x0 + 2, y0 + 2, x1 - 2, (int) artBottom, 0x3040A020);
            icon(g, SPIDER_EYE, sx, artBottom - ik / 2 - 1, ik, 16, 16, 0xFFFFFFFF);
        }
        // Silenced: a grey-violet hush over the art and a struck-through mark
        if ((flags & SILENCED) != 0) {
            g.fill(x0 + 2, y0 + 2, x1 - 2, (int) artBottom, 0x50302040);
            float mx = x1 - 2 - ik / 2 - 1, my = y0 + 2 + ik / 2 + 1;
            g.fill((int) (mx - ik / 2), (int) (my - ik / 2), (int) (mx + ik / 2), (int) (my + ik / 2), 0xC0201028);
            text(g, "S", mx - 2 * Math.max(0.8F, k) * 0.7F, my - 3.5F * Math.max(0.8F, k) * 0.7F, Math.max(0.8F, k) * 0.7F, 0xFFC8A8FF);
            g.fill((int) (mx - ik / 2), (int) my, (int) (mx + ik / 2), (int) my + 1, 0xFFFF6080);
        }
        // a Trapped Chest with a meal inside: a clock and its turns left (red and ticking on the last)
        int gulp = (flags >> SWALLOW_SHIFT) & 7;
        if (gulp > 0) {
            float ck = Math.max(10, 12 * k), cx = x1 - 2 - ck / 2 - 1, cy = y0 + 2 + ck / 2 + 1;
            boolean last = gulp == 1;
            float tick = last ? 1 + 0.15F * (float) Math.abs(Math.sin(now / 160.0)) : 1;
            g.fill((int) (cx - ck * 0.62F), (int) (cy - ck * 0.62F), (int) (cx + ck * 1.15F), (int) (cy + ck * 0.62F), last ? 0xD0601010 : 0xC0201408);
            icon(g, CLOCK, cx - ck * 0.15F, cy, ck * tick, 16, 16, 0xFFFFFFFF);
            CardArt.outlined(g, this.font, String.valueOf(gulp), cx + ck * 0.62F, cy, Math.max(0.7F, 0.85F * k), last ? 0xFFFF6040 : 0xFFFFE070);
        }
        if ((flags & GUARD) != 0) tex(g, GUARD_ICON, x, y0 + 1, 11 * Math.max(0.8F, k), 11 * Math.max(0.8F, k), 0, 0, 16, 16, 16, 16, 0xFFFFFFFF);
        // its name
        float nameH = 9 * k;
        g.fill(x0 + 2, (int) artBottom, x1 - 2, (int) (artBottom + nameH), darker(card.kind.color, 0.8F));
        String name = (flags & SMALL) != 0 ? "Small " + card.title : card.title;
        float ns = Math.min(0.62F * k, (w - 6) / Math.max(1, this.font.width(name)));
        this.centered(g, name, x, artBottom + nameH / 2 - 4 * ns, ns, 0xFFFFFFFF);
        // its numbers: attack (sword) and hearts
        float statY = (artBottom + nameH + y1) / 2;
        float is = Math.max(10, 13 * k), ts = Math.max(0.75F, 0.95F * k);
        if ((flags & PASSIVE) == 0) {
            icon(g, SWORD, x0 + 2 + is / 2, statY, is, 16, 16, 0xFFFFFFFF);
            int c = atk > card.power ? 0xFF90FF90 : atk < card.power ? 0xFFFF9090 : 0xFFFFFFFF;
            CardArt.outlined(g, this.font, String.valueOf(atk), x0 + 2 + is + 4 * ts, statY, ts, c);
        } else {
            this.text(g, "passive", x0 + 3, statY - 2.5F, 0.5F * Math.max(0.8F, k), 0xFFB0C8D8);
        }
        tex(g, HEART, x1 - 2 - is / 2, statY, is, is, 0, 0, 9, 9, 9, 9, 0xFFFFFFFF);
        int hc = hp < max ? 0xFFFF8080 : max > card.hp ? 0xFF90FF90 : 0xFFFFFFFF;
        CardArt.outlined(g, this.font, String.valueOf(hp), x1 - 2 - is / 2, statY, ts, hc);
    }

    // an item in its spot
    private void drawItem(GuiGraphicsExtractor g, TradingCard card, int turns, float x, float y) {
        float w = this.iw, h = this.ih, k = this.k;
        int x0 = (int) (x - w / 2), y0 = (int) (y - h / 2), x1 = (int) (x + w / 2), y1 = (int) (y + h / 2);
        g.fill(x0, y0, x1, y1, 0xFF1A1004);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, 0xFF5A3A14);
        float artW = w - 4, artH = artW * 75 / 110;
        tex(g, CardArt.face(card), x, y0 + 2 + artH / 2, artW, artH, 9, 24, 110, 75, 128, 176, 0xFFFFFFFF);
        float artBottom = y0 + 2 + artH;
        float ns = Math.min(0.55F * k, (w - 6) / Math.max(1, this.font.width(card.title)));
        this.centered(g, card.title, x, artBottom + 1.5F, ns, 0xFFFFF0D0);
        float statY = (artBottom + 7 * k + y1) / 2 + 1;
        float is = Math.max(9, 11 * k);
        icon(g, CLOCK, x - 6 * k, statY, is, 16, 16, 0xFFFFFFFF);
        CardArt.outlined(g, this.font, String.valueOf(turns), x + 5 * k, statY, Math.max(0.75F, 0.9F * k), turns <= 1 ? 0xFFFF9060 : 0xFFFFFFFF);
    }

    private void cardBack(GuiGraphicsExtractor g, float x, float y, float scale) {
        CardArt.draw(g, this.font, TradingCard.ZOMBIE, x, y, scale, 0, 1, false);
    }

    // a player's plate: their face, name, hearts (a big heart), and their Nether flames beside it
    private void drawPlate(GuiGraphicsExtractor g, int side, Step s, long ms, int mouseX, int mouseY) {
        float cx = this.rowCx, cy = this.plateY(side), sc = this.ps;
        // shaking when they're hit
        boolean hit = false;
        for (int i = 0; i + 2 < s.marks().length; i += 3) if (s.marks()[i] == side && s.marks()[i + 1] == -1 && s.marks()[i + 2] < 0) hit = true;
        if (hit && ms > this.lead(s) - 40 && ms < this.lead(s) + 300) cx += (float) Math.sin(ms / 20.0) * 3;
        boolean target = side == 1 && this.myTurn() && this.aiming >= 0 && this.validTarget(-1);
        if (target) frame(g, cx, cy, PW * sc - 4, this.plateH - 4, 2, this.onPlate(1, mouseX, mouseY) ? 0xFFFF6060 : 0xFFC03030);
        TradingCard spell = this.castingSpell();
        if (spell != null && this.spellTarget(spell, side, -1)) frame(g, cx, cy, PW * sc - 4, this.plateH - 4, 2, this.onPlate(side, mouseX, mouseY) ? 0xFFE0A0FF : 0xFF9050E0);
        tex(g, side == 0 ? PLATE_YOU : PLATE_FOE, cx, cy, PW * sc, PH * sc, 0, 0, PW, PH, PW, PH, 0xFFFFFFFF);
        float left = cx - PW * sc / 2, top = cy - PH * sc / 2;
        // the face
        int face = (int) (26 * sc);
        int fx = (int) (left + 22 * sc - face / 2F), fy = (int) (top + 22 * sc - face / 2F);
        if (side == 0 && Minecraft.getInstance().player != null) {
            PlayerFaceExtractor.extractRenderState(g, Minecraft.getInstance().player.getSkin(), fx, fy, face);
        } else if (!this.rival.isEmpty() && Minecraft.getInstance().getConnection() != null && Minecraft.getInstance().getConnection().getPlayerInfo(this.rival) != null) {
            // the other player: their own face
            PlayerFaceExtractor.extractRenderState(g, Minecraft.getInstance().getConnection().getPlayerInfo(this.rival).getSkin(), fx, fy, face);
        } else {
            tex(g, this.foeFace(), fx + face / 2F, fy + face / 2F, face, face, 0, 0, 32, 32, 32, 32, 0xFFFFFFFF);
        }
        // the name
        String name = side == 0 ? "You" : this.foeName();
        this.text(g, name, left + 48 * sc, top + 12 * sc, 1.0F * sc + 0.1F, 0xFFF4D58A);
        String sub = side == 0 ? "Deck " + s.get(YOU_DECK) : "Hand " + s.get(FOE_HAND) + "  ·  Deck " + s.get(FOE_DECK);
        this.text(g, sub, left + 48 * sc, top + 31.5F * sc, 0.55F * sc + 0.1F, 0xFFB8C8D8);
        // the heart, and their hearts on it
        int life = Math.max(0, s.get(side == 0 ? YOU_LIFE : FOE_LIFE));
        float hx = left + 128 * sc, hy = top + 22 * sc, hsz = 30 * sc;
        float beat = life <= 8 ? 1 + 0.06F * (float) Math.max(0, Math.sin(Util.getMillis() / 150.0)) : 1;
        tex(g, HEART, hx, hy, hsz * beat, hsz * beat, 0, 0, 9, 9, 9, 9, 0xFFFFFFFF);
        CardArt.outlined(g, this.font, String.valueOf(life), hx, hy - 1, 1.25F * sc + 0.15F, hit && ms < this.lead(s) + 400 ? 0xFFFFC0C0 : 0xFFFFFFFF);
        this.drawNether(g, side, s, cx + PW * sc / 2 + 8, cy, sc);
    }

    // The Nether gauge beside a plate: a big soul fire (flickering, its frames playing) with what's left on it, then a
    // row of obsidian sockets, all ten: lit ones hold a soul fire (each a little out of step with the next), spent
    // ones are dark with an ember, ones not yet unlocked are faint.
    private void drawNether(GuiGraphicsExtractor g, int side, Step s, float x, float cy, float sc) {
        int nether = s.get(side == 0 ? YOU_NETHER : FOE_NETHER), max = s.get(side == 0 ? YOU_MAX : FOE_MAX);
        long now = Util.getMillis();
        // the big flame: a dark disc, a blue glow, the fire, the number
        float big = Math.max(18, 26 * sc), bx = x + big / 2;
        int r = (int) (big / 2 + 2);
        g.fill((int) bx - r, (int) cy - r, (int) bx + r, (int) cy + r, 0xC0060818);
        frame(g, bx, cy, 2 * r, 2 * r, 1, 0xFF3A6AC8);
        float glow = nether > 0 ? 0.6F + 0.4F * (float) Math.sin(now / 260.0) : 0;
        g.fill((int) bx - r + 2, (int) cy - r + 2, (int) bx + r - 2, (int) cy + r - 2, ((int) (glow * 70) << 24) | 0x2A8CFF);
        int frameV = (int) ((now / 60) % 32) * 16;
        tex(g, SOUL_FIRE, bx, cy - 1, big, big, 0, frameV, 16, 16, 16, 512, nether > 0 ? 0xFFFFFFFF : 0x80505060);
        CardArt.outlined(g, this.font, String.valueOf(nether), bx, cy + 2, 1.2F * sc + 0.2F, 0xFFFFFFFF);
        this.text(g, "NETHER", bx - this.font.width("NETHER") * 0.45F / 2, cy + r + 1, 0.45F, 0xFF80C8FF);
        // the sockets
        float sock = Math.max(9, 12 * sc), sx = bx + r + 4;
        for (int i = 0; i < CardGame.MAX_NETHER; i++) {
            float px = sx + sock / 2 + i * (sock + 1.5F);
            int x0 = (int) (px - sock / 2), y0 = (int) (cy - sock / 2), x1 = (int) (px + sock / 2), y1 = (int) (cy + sock / 2);
            if (i >= max) {
                // not unlocked yet
                frame(g, px, cy, sock - 2, sock - 2, 1, 0x30A0B0FF);
                continue;
            }
            g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, 0xFF1A1030);
            tex(g, Identifier.withDefaultNamespace("textures/block/obsidian.png"), px, cy, sock, sock, 0, 0, 16, 16, 16, 16, i < nether ? 0xFFB0A0D0 : 0xFF605870);
            if (i < nether) {
                int v = (int) ((now / 70 + i * 5) % 32) * 16;
                g.fill(x0, y0, x1, y1, 0x302A8CFF);
                tex(g, SOUL_FIRE, px, cy - 1, sock, sock, 0, v, 16, 16, 16, 512, 0xFFFFFFFF);
            } else {
                g.fill((int) px - 1, (int) cy + 1, (int) px + 1, (int) cy + 2, 0xFF3A5A90);
            }
        }
        // what's left of what you have
        this.text(g, nether + " / " + max, sx, cy - sock / 2 - 8, 0.6F, 0xFF9AD8FF);
    }

    // ── drawing ──

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        if (this.step == null) return;
        long now = Util.getMillis();
        float dt = Math.min(0.1F, (now - this.lastFrame) / 1000F);
        this.lastFrame = now;
        if (!this.queue.isEmpty() && now - this.stepAt >= this.duration(this.step)) this.advance();
        this.layout();
        Step s = this.step, b = this.board();
        long ms = now - this.stepAt;
        if (s.get(TURN) != 0 || s.get(OVER) != 0) {
            this.turnFrom = 0;
            this.timedOut = false;
        } else if (this.turnFrom == 0 && this.myTurn()) {
            this.turnFrom = now;
        }
        if (this.turnFrom > 0 && !this.timedOut && now - this.turnFrom >= this.turnMs() && this.myTurn()) {
            this.timedOut = true;
            this.selected = -1;
            this.aiming = -1;
            this.casting = -1;
            this.dragging = false;
            // (c = 1: the clock ran out, not a click: two in a row in PvP and you've gone)
            this.send(CardGameActionPacket.END_TURN, 0, 0, 1);
        }

        // the play mat
        int mat = s.get(CardGamePacket.MAT);
        if (mat > 0 && mat < com.alexh.capitalism.cards.CardTableBlock.MATS.length)
            g.blit(RenderPipelines.GUI_TEXTURED, gui("mat_" + com.alexh.capitalism.cards.CardTableBlock.MATS[mat]), 0, 0, 0.0F, 0.0F, this.width, this.height, 960, 540, 960, 540);
        else g.blit(RenderPipelines.GUI_TEXTURED, BOARD, 0, 0, 0.0F, 0.0F, this.width, this.height, 480, 270, 480, 270);
        g.fill(0, 0, this.width, this.height, 0x30000000);
        // an Epic's burst shakes the table
        g.pose().pushMatrix();
        if (this.shakeAt >= 0 && now - this.shakeAt < 600) {
            float f = 1 - (now - this.shakeAt) / 600F;
            g.pose().translate((float) Math.sin(now / 14.0) * this.shakeAmp * f, (float) Math.cos(now / 19.0) * this.shakeAmp * 0.7F * f);
        }

        // the plates
        this.drawPlate(g, 1, s, ms, mouseX, mouseY);
        this.drawPlate(g, 0, s, ms, mouseX, mouseY);
        // his hand: card backs fanned beside his plate
        int foeHand = s.get(FOE_HAND);
        for (int i = 0; i < foeHand; i++) this.cardBack(g, this.rowCx - PW * this.ps / 2 - 16 - i * 7, this.foePlateY, 0.16F * this.ps + 0.04F);

        boolean dragUnit = this.selected >= 0 && this.selected < s.hand().length && this.handCard(this.selected).isUnit() && this.myTurn();
        boolean dragItem = this.selected >= 0 && this.selected < s.hand().length && this.handCard(this.selected).isItem() && this.myTurn();
        boolean dragField = this.selected >= 0 && this.selected < s.hand().length && this.handCard(this.selected).isSpell()
            && this.rules(this.handCard(this.selected)) != null && CardAbilities.target(this.rules(this.handCard(this.selected))) == CardAbilities.Target.NONE && this.myTurn();
        if (dragField) g.fill(4, (int) (this.foeRowY - this.th / 2 - 4), this.width - 86, (int) (this.youRowY + this.th / 2 + 6), this.onTable(mouseX, mouseY) ? 0x308050C0 : 0x188050C0);

        for (int side = 1; side >= 0; side--) {
            float rowY = this.rowY(side);
            // the item spots
            for (int j = 0; j < CardGame.ITEM_SLOTS; j++) {
                float x = this.itemX(j);
                int item = b.item(side, j);
                boolean can = side == 0 && dragItem && item < 0;
                if (item < 0) {
                    emptySpot(g, x, rowY, this.iw, this.ih, can ? (this.itemSpotAt(0, mouseX, mouseY) == j ? 0x7060C060 : 0x4060C060) : 0x40000000);
                    this.centered(g, "item", x, rowY - 3, 0.6F, 0x50E3B44C);
                } else {
                    TradingCard ic = TradingCard.values()[item];
                    boolean entering = b == s && this.epicPlay(s) && s.get(PLAYED_SIDE) == side && s.get(SRC_INDEX) == -10 - j;
                    if (entering) {
                        // an Epic block coming into its spot: its own way in (EpicFx)
                        float[] pose = this.epicFx.entryPose(ic, ms - this.entryStart(s), this.width, this.height);
                        if (pose[3] != 0) {
                            g.pose().pushMatrix();
                            g.pose().translate(x + pose[0], rowY + pose[1]);
                            g.pose().scale(pose[2], pose[2]);
                            g.pose().translate(-x, -rowY);
                            this.drawItem(g, ic, b.itemTurns(side, j), x, rowY);
                            g.pose().popMatrix();
                        }
                    } else {
                        this.drawItem(g, ic, b.itemTurns(side, j), x, rowY);
                    }
                    if (EpicFx.epic(ic) && (!entering || ms - this.entryStart(s) > 500)) this.epicFx.aura(g, ic, x, rowY, this.iw, this.ih, now, dt);
                }
            }
            // the unit spots
            int slots = this.slots(b, side), n = b.units(side);
            for (int j = n; j < slots; j++) {
                boolean open = side == 0 && dragUnit && n < b.get(YOU_SLOTS);
                emptySpot(g, this.slotX(j, slots), rowY, this.tw, this.th, open ? 0x4060C060 : 0x38000000);
            }
            // the units (the one attacking lunges at what it hits)
            for (int i = 0; i < n; i++) {
                float x = this.slotX(i, slots), y = rowY;
                if (b == this.prev && s.get(ATK_SIDE) == side && s.get(ATK_INDEX) == i) {
                    // the wind-up (pulling back, longer for Shellby's), then the lunge; a Ranged unit only recoils
                    float t = Math.min(1, ms / (float) this.lead(s)), wind = his(s) ? 0.45F : 0.2F;
                    float[] to = this.attackTarget(s);
                    float dx = to[0] - x, dy = to[1] - y, len = (float) Math.max(1, Math.sqrt(dx * dx + dy * dy));
                    boolean melee = s.get(FX) == FX_HIT;
                    float f = t < wind ? -(t / wind) * 8 / len : melee ? (float) Math.sin(Math.PI * (t - wind) / (1 - wind)) * 0.75F : -(1 - (t - wind) / (1 - wind)) * 8 / len;
                    x += dx * f;
                    y += dy * f;
                    frame(g, x, y, this.tw, this.th, 3, 0xC0FFD040);
                }
                TradingCard uc = TradingCard.values()[b.unit(side, i, 0)];
                boolean entering = b == s && this.epicPlay(s) && s.get(PLAYED_SIDE) == side && s.get(SRC_INDEX) == i && !uc.isSpell();
                if (entering) {
                    // an Epic coming onto the table: its own way in (EpicFx)
                    float[] pose = this.epicFx.entryPose(uc, ms - this.entryStart(s), this.width, this.height);
                    if (pose[3] == 0) continue;
                    g.pose().pushMatrix();
                    g.pose().translate(x + pose[0], y + pose[1]);
                    g.pose().scale(pose[2], pose[2]);
                    g.pose().translate(-x, -y);
                    this.drawUnit(g, b, side, i, x, y, mouseX, mouseY, now);
                    g.pose().popMatrix();
                } else {
                    this.drawUnit(g, b, side, i, x, y, mouseX, mouseY, now);
                }
                if (EpicFx.epic(uc) && (!entering || ms - this.entryStart(s) > 500)) this.epicFx.aura(g, uc, x, y, this.tw, this.th, now, dt);
            }
        }
        this.epicFx.draw(g, dt, false);
        // what's doing it, lit gold; what it's aimed at, bracketed; shots flying; blasts
        this.drawFx(g, s, b, ms, now);
        this.drawEpicUse(g, s, ms, now, dt);
        if (this.epicPlay(s)) {
            TradingCard ec = TradingCard.values()[s.get(PLAYED)];
            int es = s.get(PLAYED_SIDE);
            boolean item = s.get(SRC_INDEX) <= -10;
            float[] at = ec.isSpell() ? this.castPos(es) : item ? new float[]{this.itemX(-10 - s.get(SRC_INDEX)), this.rowY(es)}
                : new float[]{this.slotX(s.get(SRC_INDEX), this.slots(s, es)), this.rowY(es)};
            this.epicFx.entry(g, ec, at[0], at[1], item ? this.iw : this.tw, item ? this.ih : this.th, ms - this.entryStart(s), now, dt);
        }
        // where a dragged unit would go
        if (dragUnit && this.onYourRow(mouseX, mouseY) && s.units(0) < s.get(YOU_SLOTS)) {
            int pos = this.dropPosition(mouseX), slots = this.slots(s, 0);
            float x = this.slotX(pos, slots) - (this.tw + GAP) / 2;
            g.fill((int) x - 1, (int) (this.youRowY - this.th / 2), (int) x + 1, (int) (this.youRowY + this.th / 2), 0xFF80FF80);
        }

        // the aim line
        if (this.aiming >= 0 && this.myTurn() && this.aiming < s.units(0)) {
            float x0 = this.slotX(this.aiming, this.slots(s, 0)), y0 = this.youRowY;
            float dx = mouseX - x0, dy = mouseY - y0;
            int dots = (int) (Math.sqrt(dx * dx + dy * dy) / 5);
            for (int i = 1; i <= dots; i++) {
                int px = (int) (x0 + dx * i / dots), py = (int) (y0 + dy * i / dots);
                int sz = i == dots ? 3 : 1;
                g.fill(px - sz, py - sz, px + sz + 1, py + sz + 1, 0xFFFF4040);
            }
        }

        // what happened: damage (red), healing and buffs (green), broken items, rising where they landed
        long lead = this.lead(s);
        if (ms > lead - 60 && ms < lead + 1000 && this.prev != null) {
            float f = (ms - lead + 60) / 1060F;
            int alpha = (int) (255 * Math.min(1, 2.2F * (1 - f)));
            for (int i = 0; i + 2 < s.marks().length; i += 3) {
                int side = s.marks()[i], index = s.marks()[i + 1], amount = s.marks()[i + 2];
                float[] at = this.markPos(this.prev, side, index);
                String t = index <= -10 ? "BROKEN" : amount <= -1000 ? "-" + (-1000 - amount) + " atk" : (amount < 0 ? "-" : "+") + Math.abs(amount);
                int c = index <= -10 ? 0xFFC090 : amount <= -1000 ? 0xFFA040 : amount < 0 ? 0xFF3030 : 0x50FF50;
                this.centered(g, t, at[0], at[1] - 8 - 18 * f, index <= -10 ? 1 : 2, (alpha << 24) | c);
            }
        }

        // the middle: what's happening, with the card doing it (Shellby's in violet, bigger; yours in teal)
        // (not under the coin: its caption says who goes first, shown when the arrow stops)
        if (s.get(COIN) != 1) this.drawCaption(g, s, ms);

        // the decks and End Turn, on the right
        float deckX = this.width - 44;
        for (int i = 0; i < Math.min(5, s.get(FOE_DECK)); i++) this.cardBack(g, deckX + i * 0.7F, this.foeRowY - i * 0.7F, 0.27F);
        this.centered(g, s.get(FOE_DECK) + " in deck", deckX, this.foeRowY + 26, 0.6F, 0xFFB8C8D8);
        for (int i = 0; i < Math.min(5, s.get(YOU_DECK)); i++) this.cardBack(g, deckX + i * 0.7F, this.youRowY - i * 0.7F, 0.27F);
        this.centered(g, "Your deck: " + s.get(YOU_DECK), deckX, this.youRowY + 26, 0.6F, 0xFFB8C8D8);
        if (s.get(OVER) == 0) {
            boolean ready = this.myTurn(), hover = ready && this.onEnd(mouseX, mouseY);
            int ex = this.endX(), ey = this.endY();
            float pulse = ready ? 0.5F + 0.5F * (float) Math.sin(now / 250.0) : 0;
            g.fill(ex - 1, ey - 1, ex + 73, ey + 23, ready ? ((int) (120 + 100 * pulse) << 24) | 0xF4D58A : 0x60000000);
            g.fill(ex, ey, ex + 72, ey + 22, ready ? (hover ? 0xFFFFE08A : 0xFFD8A040) : 0xFF404048);
            g.fill(ex + 2, ey + 2, ex + 70, ey + 20, ready ? (hover ? 0xFF9A4A14 : 0xFF6A300C) : 0xFF22222A);
            this.centered(g, ready ? "END TURN" : this.foeName().toUpperCase() + "'S TURN", ex + 36, ey + 7, ready ? 0.85F : 0.6F, ready ? 0xFFFFF0C0 : 0xFF9090A0);
            if (this.turnFrom > 0) {
                int secs = (int) Math.max(0, Math.ceil((this.turnMs() - (now - this.turnFrom)) / 1000.0));
                boolean hurry = secs <= 10;
                float sc = hurry ? 0.9F + 0.08F * (float) Math.max(0, Math.sin(now / 120.0)) : 0.8F;
                // to the left of End Turn, on a small dark plate
                g.fill(ex - 40, ey + 3, ex - 4, ey + 19, 0xA0000000);
                this.centered(g, "0:" + (secs < 10 ? "0" : "") + secs, ex - 22, ey + 7, sc, hurry ? 0xFFFF6060 : 0xFFE8E0C8);
            }
        }

        // your hand
        int n = s.hand().length;
        int hov = this.dragging ? -1 : this.hoveredHand(mouseX, mouseY);
        for (int i = 0; i < n; i++) {
            if ((this.dragging && i == this.selected) || i == this.casting) continue;
            TradingCard c = this.handCard(i);
            float x = this.handX(i, n);
            float y = i == hov || i == this.selected ? this.height - 176 * this.hs / 2 - 2 : this.handRestY();
            if (this.myTurn() && this.canAfford(i)) frame(g, x, y, 128 * this.hs, 176 * this.hs, 2, i == this.selected ? 0xFFFFF060 : 0xFF50E050);
            CardArt.draw(g, this.font, c, x, y, this.hs, 1, 1, false);
            CardArt.numbers(g, this.font, c, x, y, this.hs, c.cost);
        }

        // a card as it's played: big, then off to its spot (a spell stays while it's cast)
        this.drawPlayed(g, s, ms);
        this.drawSparks(g, dt);
        this.epicFx.draw(g, dt, true);
        // a spell waiting for its target: up beside the table, glowing, a line from it to the mouse
        TradingCard casting = this.castingSpell();
        if (casting != null) {
            float sc = this.castScale(0), cx = this.castPos(0)[0], cy = this.castPos(0)[1];
            PackScreen.glow(g, cx, cy, 128 * sc, 176 * sc, ((int) (0x50 + 0x30 * Math.sin(now / 160.0)) << 24) | 0x9050E0);
            CardArt.draw(g, this.font, casting, cx, cy, sc, 1, 1, false);
            float ly = cy - 176 * sc / 2 - 11;
            String label = "CHOOSE A TARGET";
            int lw = (int) (this.font.width(label) * 0.8F) + 10;
            g.fill((int) (cx - lw / 2F), (int) ly - 2, (int) (cx + lw / 2F), (int) ly + 9, 0xE0401860);
            this.centered(g, label, cx, ly, 0.8F, 0xFFFFFFFF);
            int[] over = this.castTargetAt(casting, mouseX, mouseY);
            float x0 = cx + 128 * sc / 2, y0 = cy, dx = mouseX - x0, dy = mouseY - y0;
            int dots = (int) (Math.sqrt(dx * dx + dy * dy) / 5);
            for (int i = 1; i <= dots; i++) {
                int px = (int) (x0 + dx * i / dots), py = (int) (y0 + dy * i / dots);
                int sz = i == dots ? 3 : 1;
                g.fill(px - sz, py - sz, px + sz + 1, py + sz + 1, over != null ? 0xFFE0A0FF : 0xFF9050E0);
            }
        }
        // a turn starting
        this.drawTurnBanner(g, now);

        // the card being dragged
        if (this.dragging && this.selected >= 0 && this.selected < n) {
            TradingCard c = this.handCard(this.selected);
            CardArt.draw(g, this.font, c, mouseX, mouseY, this.hs * 1.05F, 1, 0.9F, false);
            CardArt.numbers(g, this.font, c, mouseX, mouseY, this.hs * 1.05F, c.cost);
        }

        // hover: the card big, and what it all means
        if (!this.dragging && this.aiming < 0 && this.casting < 0 && !this.showHistory) this.hoverInfo(g, s, mouseX, mouseY);
        if (this.showHistory) this.drawHistory(g);

        g.pose().popMatrix();
        // an Epic's flash
        if (this.flashAt >= 0 && now - this.flashAt < 450) {
            float f = (now - this.flashAt) / 450F;
            g.fill(0, 0, this.width, this.height, ((int) (0xB0 * (1 - f) * (1 - f)) << 24) | (this.flashColor & 0xFFFFFF));
        }

        // a pick waiting (yours: the cards; theirs: "picking...")
        this.drawPick(g, mouseX, mouseY, now);

        // who goes first: the arrow spins, then points at them (up: Shellby, down: you)
        if (s.get(COIN) == 1 && ms < VERSUS_MS) {
            this.drawVersus(g, ms);
        } else if (s.get(COIN) == 1) {
            if (!this.coinSound) {
                this.coinSound = true;
                sound(SoundEvents.UI_BUTTON_CLICK.value(), 0.6F);
            }
            ms -= VERSUS_MS;
            g.fill(0, 0, this.width, this.height, 0xA0000000);
            float f = Math.min(1, ms / 1700F), ease = 1 - (1 - f) * (1 - f) * (1 - f);
            double angle = (s.get(FIRST) == 1 ? 0 : Math.PI) + (1 - ease) * Math.PI * 10;
            float len = Math.min(this.width, this.height) * 0.18F;
            this.arrow(g, this.width / 2F, this.height / 2F, (float) angle, len, f >= 1 ? 0xFFF4D58A : 0xFFFFFFFF);
            this.centered(g, "Who goes first?", this.width / 2F, this.height / 2F - len * 1.45F - 6, 1.3F, 0xFFFFFFFF);
            if (f >= 1) this.centered(g, s.caption(), this.width / 2F, this.height / 2F + len * 1.35F, 1.2F, 0xFFF4D58A);
        }

        // the end
        if (s.get(OVER) != 0) {
            g.fill(0, (int) this.midY - 28, this.width, (int) this.midY + 32, 0xD0000000);
            g.fill(0, (int) this.midY - 28, this.width, (int) this.midY - 27, 0xFFE3B44C);
            g.fill(0, (int) this.midY + 31, this.width, (int) this.midY + 32, 0xFFE3B44C);
            String big = s.get(OVER) == 1 ? "VICTORY!" : s.get(OVER) == 2 ? "DEFEAT" : "A DRAW";
            int color = s.get(OVER) == 1 ? 0xFFF4D58A : s.get(OVER) == 2 ? 0xFFFF7070 : 0xFFFFFFFF;
            this.centered(g, big, this.width / 2F, this.midY - 22, 2.5F, color);
            this.centered(g, s.caption(), this.width / 2F, this.midY + 6, 1, 0xFFFFFFFF);
            this.centered(g, "Esc to close", this.width / 2F, this.midY + 19, 0.75F, 0xFFB0B0B0);
        } else {
            this.text(g, "Drag cards to play  ·  Spells: cast, then click the target  ·  Drag a green unit to attack  ·  Right-click / Esc: cancel  ·  Space: End Turn  ·  H: what happened  ·  Esc: leave", 6, this.height - 8, 0.5F, 0xC0A8C8B8);
        }
    }

    // ── before the coin: you VS them, both faces and names, sliding in from the sides ──

    private static final long VERSUS_MS = 2200;
    private boolean coinSound;

    private void drawVersus(GuiGraphicsExtractor g, long ms) {
        g.fill(0, 0, this.width, this.height, 0xC0000000);
        float in = Math.min(1, ms / 380F), ease = 1 - (1 - in) * (1 - in) * (1 - in);
        float out = ms > VERSUS_MS - 300 ? (ms - (VERSUS_MS - 300)) / 300F : 0;
        float cy = this.height / 2F, face = Math.min(64, this.height * 0.16F);
        float lx = this.width * 0.27F - (1 - ease) * this.width * 0.5F - out * this.width * 0.2F;
        float rx = this.width * 0.73F + (1 - ease) * this.width * 0.5F + out * this.width * 0.2F;
        // a gold band behind
        g.fill(0, (int) (cy - face * 0.9F), this.width, (int) (cy + face * 0.9F + 18), 0x60140C24);
        g.fill(0, (int) (cy - face * 0.9F), this.width, (int) (cy - face * 0.9F) + 1, 0xFFE3B44C);
        g.fill(0, (int) (cy + face * 0.9F + 18), this.width, (int) (cy + face * 0.9F + 19), 0xFFE3B44C);
        this.versusFace(g, 0, lx, cy - 6, face);
        this.versusFace(g, 1, rx, cy - 6, face);
        Minecraft mc = Minecraft.getInstance();
        String me = mc.player == null ? "You" : mc.player.getName().getString();
        this.centered(g, me, lx, cy + face / 2F + 2, 1.2F, 0xFFF4D58A);
        this.centered(g, this.foeName(), rx, cy + face / 2F + 2, 1.2F, 0xFFFF9070);
        // VS punches in after them
        if (ms > 300) {
            float p = Math.min(1, (ms - 300) / 220F);
            float sc = 3.6F - 1.2F * p + 0.15F * (float) Math.sin(ms / 90.0) * (1 - out);
            this.centered(g, "VS", this.width / 2F, cy - 4 * sc - 4, sc, ((int) (255 * p * (1 - out)) << 24) | ((ms / 140) % 2 == 0 ? 0xFFD860 : 0xFFFFFF));
        }
    }

    // a side's face, size x size with its middle at (cx, cy): yours, the other player's, or the NPC's
    private void versusFace(GuiGraphicsExtractor g, int side, float cx, float cy, float size) {
        int sz = (int) size, fx = (int) (cx - size / 2), fy = (int) (cy - size / 2);
        g.fill(fx - 2, fy - 2, fx + sz + 2, fy + sz + 2, side == 0 ? 0xFFE3B44C : 0xFFC04030);
        Minecraft mc = Minecraft.getInstance();
        if (side == 0 && mc.player != null) {
            PlayerFaceExtractor.extractRenderState(g, mc.player.getSkin(), fx, fy, sz);
        } else if (side == 1 && !this.rival.isEmpty() && mc.getConnection() != null && mc.getConnection().getPlayerInfo(this.rival) != null) {
            PlayerFaceExtractor.extractRenderState(g, mc.getConnection().getPlayerInfo(this.rival).getSkin(), fx, fy, sz);
        } else {
            tex(g, this.foeFace(), cx, cy, size, size, 0, 0, 32, 32, 32, 32, 0xFFFFFFFF);
        }
    }

    // where a mark lands, on the table `s` (a unit, a player's heart, an item spot)
    private float[] markPos(Step s, int side, int index) {
        if (index <= -10) return new float[]{this.itemX(-10 - index), this.rowY(side)};
        if (index < 0) return new float[]{this.heartX(), this.plateY(side)};
        return new float[]{this.slotX(index, this.slots(s, side)), this.rowY(side)};
    }

    // what an attack hits
    private float[] attackTarget(Step s) {
        int side = s.get(TGT_SIDE) >= 0 ? s.get(TGT_SIDE) : 1 - s.get(ATK_SIDE);
        return this.pos(side, s.get(TGT_SIDE) >= 0 ? s.get(TGT_INDEX) : -1);
    }

    // a place on the table as it was before this step (a unit, a player's heart, an item spot, a spell being cast)
    private float[] pos(int side, int index) {
        if (index == CAST) return this.castPos(side);
        if (index == DECK) return new float[]{this.width - 44, this.rowY(side)};
        return this.markPos(this.prev != null ? this.prev : this.step, side, index);
    }

    // where a card being played or cast shows, big: on the left, on its player's half
    private float castScale(int side) {
        float big = Math.min(1.1F, (this.height - 40) / 176F * 0.6F);
        return side == 1 ? big : big * 0.7F;
    }

    private float[] castPos(int side) {
        float sc = this.castScale(side);
        return new float[]{128 * sc / 2 + 8, side == 1 ? Math.max(176 * sc / 2 + 4, this.midY - 30) : Math.min(this.height - 176 * sc / 2 - 4, this.midY + 30)};
    }

    // everything a step's effect lands on
    private List<float[]> targets(Step s) {
        List<float[]> out = new ArrayList<>();
        if (s.get(ATK_SIDE) >= 0) {
            out.add(this.attackTarget(s));
            return out;
        }
        if (s.get(FX) == FX_DRAW) {
            int side = s.get(SRC_SIDE);
            out.add(side == 0 ? new float[]{this.rowCx, this.height - 20} : new float[]{this.rowCx - PW * this.ps / 2 - 20, this.foePlateY});
            return out;
        }
        for (int i = 0; i + 2 < s.marks().length; i += 3) out.add(this.pos(s.marks()[i], s.marks()[i + 1]));
        if (out.isEmpty() && s.get(TGT_SIDE) >= 0) out.add(this.pos(s.get(TGT_SIDE), s.get(TGT_INDEX)));
        return out;
    }

    private static int fxColor(int fx) {
        return switch (fx) {
            case FX_HEAL -> 0xFF60FF70;
            case FX_BUFF -> 0xFFFFD040;
            case FX_FIRE, FX_BOOM -> 0xFFFF8020;
            case FX_FROST -> 0xFF90E8FF;
            case FX_POTION -> 0xFFC050FF;
            case FX_SWIFT -> 0xFFB0F0FF;
            case FX_DRAW -> 0xFFF4D58A;
            case FX_SNOW -> 0xFFFFFFFF;
            case FX_CURSE -> 0xFF60E0C8;
            case FX_POISON -> 0xFF80C040;
            case FX_VOID -> 0xFFB040FF;
            case FX_FLOOD -> 0xFF40A8FF;
            case FX_BREATH -> 0xFFE040FF;
            case FX_FANGS -> 0xFFB0B0A0;
            default -> 0xFFFF4040;
        };
    }

    // a ring of dots, radius r
    private static void ring(GuiGraphicsExtractor g, float cx, float cy, float r, int color, int dots, int size) {
        for (int i = 0; i < dots; i++) {
            double a = Math.PI * 2 * i / dots;
            int x = (int) (cx + Math.cos(a) * r), y = (int) (cy + Math.sin(a) * r);
            g.fill(x - size / 2, y - size / 2, x - size / 2 + size, y - size / 2 + size, color);
        }
    }

    // corner brackets round a target, closing in
    private void brackets(GuiGraphicsExtractor g, float cx, float cy, float half, int color) {
        int l = (int) Math.max(4, half / 3);
        int x0 = (int) (cx - half), y0 = (int) (cy - half), x1 = (int) (cx + half), y1 = (int) (cy + half);
        g.fill(x0, y0, x0 + l, y0 + 2, color);
        g.fill(x0, y0, x0 + 2, y0 + l, color);
        g.fill(x1 - l, y0, x1, y0 + 2, color);
        g.fill(x1 - 2, y0, x1, y0 + l, color);
        g.fill(x0, y1 - 2, x0 + l, y1, color);
        g.fill(x0, y1 - l, x0 + 2, y1, color);
        g.fill(x1 - l, y1 - 2, x1, y1, color);
        g.fill(x1 - 2, y1 - l, x1, y1, color);
    }

    // a texture turned `angle` (radians) about its middle
    private static void spun(GuiGraphicsExtractor g, Identifier t, float cx, float cy, float size, float angle, int color) {
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().rotate(angle);
        tex(g, t, 0, 0, size, size, 0, 0, 16, 16, 16, 16, color);
        g.pose().popMatrix();
    }

    // The step's effect: its source lit, its targets bracketed, then (during its lead-in) a shot flying from one to
    // the other (or a blast spreading out), and a burst where it lands.
    private void drawFx(GuiGraphicsExtractor g, Step s, Step b, long ms, long now) {
        int fx = s.get(FX);
        int srcSide = s.get(SRC_SIDE), srcIndex = s.get(SRC_INDEX);
        if (srcSide < 0 || this.prev == null) return;
        long lead = this.lead(s);
        float[] src = this.pos(srcSide, srcIndex);
        int color = fxColor(fx);
        // the source: a gold glow (not a card being cast: that's shown big)
        if (srcIndex != CAST && srcIndex != DECK && srcIndex != -1 && s.get(ATK_SIDE) < 0 && ms < this.duration(s)) {
            float pulse = 0.55F + 0.45F * (float) Math.sin(now / 120.0);
            boolean isItem = srcIndex <= -10;
            frame(g, src[0], src[1], isItem ? this.iw : this.tw, isItem ? this.ih : this.th, 2, ((int) (pulse * 255) << 24) | 0xFFD040);
        }
        if (fx == FX_NONE) return;
        int epic = this.epicUser(s);
        if (epic >= 0 && EpicFx.replaces(TradingCard.values()[epic], fx, s.get(ATK_SIDE) >= 0)) return;
        List<float[]> targets = this.targets(s);
        float t = lead <= 0 ? 1 : Math.min(1, ms / (float) lead);
        // the targets, bracketed while it's on its way
        if (t < 1) {
            float close = 1 - t;
            int bc = (color & 0x00FFFFFF) | ((int) (160 + 95 * Math.sin(now / 90.0)) << 24);
            for (float[] at : targets) this.brackets(g, at[0], at[1], this.tw * 0.55F + 10 * close, bc);
        }
        float size = Math.max(12, 18 * this.k);
        if (t < 1) {
            if (fx == FX_CURSE || fx == FX_FLOOD || fx == FX_BREATH) {
                int c1 = fx == FX_FLOOD ? 0xD040A8FF : fx == FX_BREATH ? 0xE0E040FF : 0xD060E0C8, c2 = fx == FX_FLOOD ? 0x80A0E0FF : fx == FX_BREATH ? 0xA0FF90FF : 0x8090FFF0;
                float reach = 0;
                for (float[] at : targets) reach = Math.max(reach, (float) Math.hypot(at[0] - src[0], at[1] - src[1]));
                reach = Math.max(reach + 20, 80);
                ring(g, src[0], src[1], reach * t, c1, 40, 3);
                ring(g, src[0], src[1], reach * t * 0.7F, c2, 30, 2);
            } else if (fx == FX_FANGS) {
                for (float[] at : targets) {
                    float open = (float) Math.abs(Math.sin(Math.PI * t * 1.5)) * 10;
                    int w = (int) (this.tw * 0.5F), x0 = (int) (at[0] - w / 2F);
                    for (int j = 0; j < 4; j++) {
                        int fx0 = x0 + j * w / 4;
                        g.fill(fx0, (int) (at[1] - 4 - open), fx0 + w / 5, (int) (at[1] - open), 0xFFC8C8B8);
                        g.fill(fx0 + w / 10, (int) (at[1] + open), fx0 + w / 10 + w / 5, (int) (at[1] + 4 + open), 0xFFC8C8B8);
                    }
                }
            } else if (fx == FX_BOOM) {
                // a blast spreading out from it, with a white flash at the start
                float reach = 0;
                for (float[] at : targets) reach = Math.max(reach, (float) Math.hypot(at[0] - src[0], at[1] - src[1]));
                reach = Math.max(reach + 20, 80);
                ring(g, src[0], src[1], reach * t, 0xE0FFA030, 40, 4);
                ring(g, src[0], src[1], reach * t * 0.8F, 0xA0FFE080, 32, 3);
                ring(g, src[0], src[1], reach * t * 0.55F, 0x80FFFFFF, 24, 2);
                if (t < 0.25F) g.fill(0, 0, this.width, this.height, ((int) (120 * (1 - t / 0.25F)) << 24) | 0xFFF0D0);
            } else if (fx != FX_HIT) {
                for (float[] at : targets) {
                    boolean arc = fx == FX_POTION || fx == FX_POISON || fx == FX_SNOW || fx == FX_EGG || fx == FX_HEAL || fx == FX_BUFF || fx == FX_DRAW;
                    // a trail, then the shot
                    for (int k = 5; k >= 0; k--) {
                        float tt = t - k * 0.035F;
                        if (tt < 0) continue;
                        float x = src[0] + (at[0] - src[0]) * tt, y = src[1] + (at[1] - src[1]) * tt - (arc ? (float) Math.sin(Math.PI * tt) * 40 : 0);
                        if (k > 0) {
                            int a = (int) (200 * (1 - k / 6F));
                            int sz = (int) Math.max(2, size * 0.35F * (1 - k / 7F));
                            g.fill((int) x - sz / 2, (int) y - sz / 2, (int) x - sz / 2 + sz, (int) y - sz / 2 + sz, (a << 24) | (color & 0x00FFFFFF));
                            continue;
                        }
                        float nx = at[0] - src[0], ny = at[1] - src[1] - (arc ? (float) Math.cos(Math.PI * tt) * 40 * (float) Math.PI : 0);
                        float dir = (float) Math.atan2(ny, nx);
                        switch (fx) {
                            case FX_ARROW, FX_RAID -> spun(g, ARROW, x, y, size, dir + (float) Math.PI / 4, fx == FX_RAID ? 0xFFFFC080 : 0xFFFFFFFF);
                            case FX_FROST -> spun(g, ARROW, x, y, size, dir + (float) Math.PI / 4, 0xFF90E8FF);
                            case FX_TRIDENT -> spun(g, TRIDENT, x, y, size * 1.3F, dir + (float) Math.PI / 4, 0xFFFFFFFF);
                            case FX_FIRE -> spun(g, FIRE_CHARGE, x, y, size, now / 80F, 0xFFFFFFFF);
                            case FX_POTION -> spun(g, SPLASH, x, y, size, now / 70F, 0xFFFFFFFF);
                            case FX_EGG -> spun(g, EGG, x, y, size * 0.8F, now / 60F, 0xFFFFFFFF);
                            case FX_SNOW -> spun(g, SNOWBALL, x, y, size * 0.8F, now / 60F, 0xFFFFFFFF);
                            case FX_POISON -> spun(g, LINGERING, x, y, size, now / 70F, 0xFFB0FF90);
                            case FX_VOID -> spun(g, ENDER_PEARL, x, y, size, now / 50F, 0xFFFFFFFF);
                            case FX_HEAL -> tex(g, HEART, x, y, size * 0.8F, size * 0.8F, 0, 0, 9, 9, 9, 9, 0xFFFFFFFF);
                            case FX_BUFF -> spun(g, GLOWSTONE, x, y, size, now / 100F, 0xFFFFFFFF);
                            case FX_SWIFT -> spun(g, FEATHER, x, y, size, dir + (float) Math.PI / 4, 0xFFFFFFFF);
                            case FX_DRAW -> this.cardBack(g, x, y, 0.12F);
                            default -> {
                            }
                        }
                    }
                }
            }
        }
        // where it lands: a burst (a melee hit: slashes)
        if (ms >= lead && ms < lead + 380) {
            float f = (ms - lead) / 380F;
            int a = (int) (255 * (1 - f));
            for (float[] at : targets) {
                if (fx == FX_HIT) {
                    for (int k = -1; k <= 1; k++) {
                        float len = this.tw * 0.5F * Math.min(1, f * 3);
                        for (int p = 0; p < len; p++) {
                            int x = (int) (at[0] - len / 2 + p + k * 6), y = (int) (at[1] - len / 2 + p);
                            g.fill(x, y, x + 2, y + 2, (a << 24) | 0xFFFFFF);
                        }
                    }
                } else {
                    ring(g, at[0], at[1], 6 + 26 * f, (a << 24) | (color & 0x00FFFFFF), 18, 3);
                    ring(g, at[0], at[1], 3 + 14 * f, ((a / 2) << 24) | 0xFFFFFF, 12, 2);
                }
            }
        }
    }

    // the caption bar in the middle, with a picture of the card doing it; Shellby's bigger, in violet
    private void drawCaption(GuiGraphicsExtractor g, Step s, long ms) {
        if (s.caption().isEmpty()) return;
        boolean his = his(s) && s.get(OVER) == 0;
        int card = s.get(SRC_CARD) >= 0 ? s.get(SRC_CARD) : s.get(PLAYED);
        float scale = his ? 1.0F : 0.85F;
        float pic = card >= 0 ? 24 : 0;
        float w = this.font.width(s.caption()) * scale + 24 + pic, h = his ? 18 : 15;
        float pop = Math.min(1, ms / 120F);
        float cx = this.rowCx, cy = this.midY;
        int x0 = (int) (cx - w / 2), x1 = (int) (cx + w / 2), y0 = (int) (cy - h / 2), y1 = (int) (cy + h / 2);
        int edge = his ? 0xFFB070FF : 0xFFE3B44C;
        g.fill(x0, y0, x1, y1, his ? 0xD0180A28 : 0xA0000000);
        g.fill(x0, y0, x1, y0 + 1, edge);
        g.fill(x0, y1 - 1, x1, y1, edge);
        if (pop < 1) g.fill(x0, y0, x1, y1, ((int) (120 * (1 - pop)) << 24) | 0xFFFFFF);
        float tx = x0 + 12;
        if (card >= 0) {
            float ph = h - 4, pw = ph * 110 / 75;
            tex(g, CardArt.face(TradingCard.values()[card]), tx + pw / 2, cy, pw, ph, 9, 24, 110, 75, 128, 176, 0xFFFFFFFF);
            frame(g, tx + pw / 2, cy, pw, ph, 1, edge);
            tx += pic;
        }
        this.text(g, s.caption(), tx, cy - 4 * scale + 0.5F, scale, 0xFFFFFFFF);
    }

    // a card as it's played. Shellby's: big on the left (popping in), then shrinking off to its spot; a spell stays
    // there while it's cast (its shots fly from it). Yours: only a spell, smaller, while it's cast.
    private void drawPlayed(GuiGraphicsExtractor g, Step s, long ms) {
        int card = -1, side = -1;
        boolean flies = false;
        if (s.get(PLAYED) >= 0) {
            card = s.get(PLAYED);
            side = s.get(PLAYED_SIDE);
            TradingCard c = TradingCard.values()[card];
            if (side == 0 && !c.isSpell()) return;
            flies = !c.isSpell();
        } else if (s.get(SRC_INDEX) == CAST && s.get(SRC_CARD) >= 0) {
            card = s.get(SRC_CARD);
            side = s.get(SRC_SIDE);
        }
        if (card < 0) return;
        long dur = flies ? this.playDur(s) : this.duration(s);
        // (gone once it's landed: it used to stay, small, on top of the unit)
        if (flies && ms >= dur) return;
        float sc = this.castScale(side);
        float[] at = this.castPos(side);
        float x = at[0], y = at[1], alpha = 1;
        if (s.get(PLAYED) >= 0) sc *= 0.85F + 0.15F * Math.min(1, ms / 180F);
        // the label above it
        String label = side == 1 ? this.foeName().toUpperCase() + (flies ? " PLAYS" : " CASTS") : "YOU CAST";
        if (flies && ms > dur - 450) {
            float f = Math.min(1, (ms - (dur - 450)) / 450F);
            float[] to = this.pos(side, s.get(SRC_INDEX));
            x += (to[0] - x) * f;
            y += (to[1] - y) * f;
            sc *= 1 - 0.75F * f;
            alpha = 1 - f * 0.6F;
            label = null;
        }
        boolean nextCast = !this.queue.isEmpty() && this.queue.peek().get(SRC_INDEX) == CAST;
        if (!flies && !nextCast && ms > dur - 250) alpha = Math.max(0, (dur - ms) / 250F);
        if (label != null) {
            float ly = y - 176 * sc / 2 - 11;
            int lw = (int) (this.font.width(label) * 0.8F) + 10;
            g.fill((int) (x - lw / 2F), (int) ly - 2, (int) (x + lw / 2F), (int) ly + 9, side == 1 ? 0xE0401860 : 0xE0104038);
            this.centered(g, label, x, ly, 0.8F, ((int) (alpha * 255) << 24) | 0xFFFFFF);
        }
        CardArt.draw(g, this.font, TradingCard.values()[card], x, y, sc, 1, alpha);
    }

    // ── the Epic show ──

    private static boolean epic(int card) {
        return card >= 0 && card < TradingCard.values().length
            && TradingCard.values()[card].rarity().ordinal() >= com.alexh.capitalism.cards.CardRarity.EPIC.ordinal();
    }

    // this step plays an Epic onto the table
    private boolean epicPlay(Step s) {
        return s.get(PLAYED) >= 0 && epic(s.get(PLAYED));
    }

    // the Epic using its power (or attacking) in this step, or -1
    private int epicUser(Step s) {
        if (s.get(PLAYED) >= 0) return -1;
        if (s.get(ATK_SIDE) >= 0) {
            int side = s.get(ATK_SIDE), i = s.get(ATK_INDEX);
            if (this.prev == null || side > 1 || i < 0 || i >= this.prev.units(side)) return -1;
            int c = this.prev.unit(side, i, 0);
            return epic(c) ? c : -1;
        }
        int c = s.get(SRC_CARD);
        return s.get(SRC_SIDE) >= 0 && epic(c) ? c : -1;
    }

    private static float rnd() {
        return (float) Math.random();
    }

    private void spark(float x, float y, float vx, float vy, float life, float size, int color, float gravity) {
        if (this.sparks.size() >= 500) return;
        Spark p = new Spark();
        p.x = x;
        p.y = y;
        p.vx = vx;
        p.vy = vy;
        p.life = life;
        p.max = life;
        p.size = size;
        p.color = color;
        p.gravity = gravity;
        this.sparks.add(p);
    }

    private void spray(float x, float y, int n, float speed, float gravity, float size) {
        for (int k = 0; k < n; k++) {
            double a = rnd() * Math.PI * 2;
            float v = speed * (0.35F + 0.65F * rnd());
            this.spark(x, y, (float) Math.cos(a) * v, (float) Math.sin(a) * v - (gravity > 0 ? speed * 0.3F : 0), 0.6F + rnd() * 0.8F,
                size * (0.6F + rnd() * 0.8F), EPIC_COLORS[k % EPIC_COLORS.length], gravity);
        }
    }

    private void shake(float amp) {
        this.shakeAt = Util.getMillis();
        this.shakeAmp = amp;
    }

    private void flash(int color) {
        this.flashAt = Util.getMillis();
        this.flashColor = color;
    }

    private void drawSparks(GuiGraphicsExtractor g, float dt) {
        for (int k = this.sparks.size() - 1; k >= 0; k--) {
            Spark p = this.sparks.get(k);
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.vy += p.gravity * dt;
            p.vx *= 1 - 0.9F * dt;
            p.life -= dt;
            if (p.life <= 0) {
                this.sparks.remove(k);
                continue;
            }
            int a = (int) (255 * Math.min(1, p.life / p.max * 1.5F));
            int c = (a << 24) | (p.color & 0xFFFFFF);
            int sz = Math.max(1, (int) p.size), x = (int) p.x, y = (int) p.y;
            if (sz >= 3) {
                g.fill(x - sz, y, x + sz + 1, y + 1, c);
                g.fill(x, y - sz, x + 1, y + sz + 1, c);
                g.fill(x - sz / 2, y - sz / 2, x + sz / 2 + 1, y + sz / 2 + 1, c);
            } else {
                g.fill(x, y, x + sz, y + sz, c);
            }
        }
    }

    // light rays turning about (x, y)
    private static void rays(GuiGraphicsExtractor g, float x, float y, float len, int count, float angle, int[] colors, int alpha) {
        for (int k = 0; k < count; k++) {
            int rgb = colors[k % colors.length] & 0xFFFFFF;
            g.pose().pushMatrix();
            g.pose().translate(x, y);
            g.pose().rotate(angle + (float) (Math.PI * 2 * k / count));
            g.fill(-7, (int) -len, 7, 0, ((alpha / 2) << 24) | rgb);
            g.fill(-3, (int) (-len * 1.15F), 3, 0, (alpha << 24) | rgb);
            g.pose().popMatrix();
        }
    }

    // An Epic using its power or attacking: its own show (EpicFx.use)
    private void drawEpicUse(GuiGraphicsExtractor g, Step s, long ms, long now, float dt) {
        if (this.epicUser(s) < 0 || this.prev == null) return;
        boolean atk = s.get(ATK_SIDE) >= 0;
        float[] src = atk ? this.pos(s.get(ATK_SIDE), s.get(ATK_INDEX)) : this.pos(s.get(SRC_SIDE), s.get(SRC_INDEX));
        boolean item = !atk && s.get(SRC_INDEX) <= -10;
        int side = atk ? s.get(ATK_SIDE) : s.get(SRC_SIDE);
        this.epicFx.use(g, TradingCard.values()[this.epicUser(s)], s.get(FX), side, atk, src, this.targets(s), ms, this.lead(s), this.duration(s), now, dt,
            item ? this.iw : this.tw, item ? this.ih : this.th);
    }

    // "YOUR TURN" / "SHELLBY'S TURN" sweeping across the middle as a turn starts
    private void drawTurnBanner(GuiGraphicsExtractor g, long now) {
        if (this.turnBannerAt < 0) return;
        long ms = now - this.turnBannerAt;
        if (ms > 1100) return;
        float in = Math.min(1, ms / 220F), out = ms > 850 ? (ms - 850) / 250F : 0;
        float ease = 1 - (1 - in) * (1 - in);
        float off = (1 - ease) * -this.width + out * this.width;
        boolean his = this.turnBannerSide == 1;
        int y = (int) this.midY;
        g.pose().pushMatrix();
        g.pose().translate(off, 0);
        g.fill(0, y - 16, this.width, y + 16, his ? 0xE0281040 : 0xE0103830);
        g.fill(0, y - 16, this.width, y - 15, his ? 0xFFB070FF : 0xFF60E0C0);
        g.fill(0, y + 15, this.width, y + 16, his ? 0xFFB070FF : 0xFF60E0C0);
        this.centered(g, his ? this.foeName().toUpperCase() + "'S TURN" : "YOUR TURN", this.width / 2F, y - 9, 2.2F, his ? 0xFFE0C0FF : 0xFFF4D58A);
        g.pose().popMatrix();
    }

    // H: the game so far
    private void drawHistory(GuiGraphicsExtractor g) {
        int w = Math.min(260, this.width / 2), lineH = 9;
        int max = Math.max(4, (this.height - 40) / lineH);
        List<FormattedCharSequence> lines = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        for (Line l : this.history) {
            for (FormattedCharSequence seq : this.font.split(Component.literal(l.text()), (int) ((w - 12) / 0.75F))) {
                lines.add(seq);
                colors.add(l.side() == 1 ? 0xFFD8B8FF : 0xFFB8F0E0);
            }
        }
        int from = Math.max(0, lines.size() - max);
        int h = (lines.size() - from) * lineH + 22;
        g.fill(6, 6, 6 + w, 6 + h, 0xE8100C18);
        frame(g, 6 + w / 2F, 6 + h / 2F, w, h, 1, 0xFFE3B44C);
        this.text(g, "WHAT'S HAPPENED  (H to close)", 12, 10, 0.7F, 0xFFF4D58A);
        for (int i = from; i < lines.size(); i++) {
            g.pose().pushMatrix();
            g.pose().translate(12, 22 + (i - from) * lineH);
            g.pose().scale(0.75F, 0.75F);
            g.text(this.font, lines.get(i), 0, 0, colors.get(i), false);
            g.pose().popMatrix();
        }
    }

    // the hovered card, big, with a panel of what it means and how it stands
    private void hoverInfo(GuiGraphicsExtractor g, Step s, int mouseX, int mouseY) {
        TradingCard card = null;
        List<String> lines = new ArrayList<>();
        int hi = this.hoveredHand(mouseX, mouseY);
        if (hi >= 0) {
            card = this.handCard(hi);
            if (this.myTurn() && !this.canAfford(hi)) lines.add(card.cost > s.get(YOU_NETHER) ? "Not enough Nether." : "Nowhere to put it.");
        }
        for (int side = 0; side < 2 && card == null; side++) {
            int u = this.unitAt(s, side, mouseX, mouseY);
            if (u >= 0) {
                card = TradingCard.values()[s.unit(side, u, 0)];
                int atk = s.unit(side, u, 1), hp = s.unit(side, u, 2), max = s.unit(side, u, 3), flags = s.unit(side, u, 4);
                if (!card.isPassive()) lines.add("Attack " + atk + (atk != card.power ? " (printed " + card.power + ")" : ""));
                lines.add("Hearts " + hp + " / " + max);
                if ((flags & ASLEEP) != 0) lines.add("Asleep: it wakes up next turn.");
                if ((flags & FROZEN) != 0) lines.add("Frozen: it can't attack this turn.");
                if ((flags & POISON) != 0) lines.add("Poisoned: 1 damage at the start of its turns, for a while.");
                if ((flags & WITHER) != 0) lines.add("Withered: 1 damage at the start of each of its turns.");
                if ((flags & PIERCE) != 0) lines.add("Netherite: it can attack past Guards.");
                if ((flags & SILENCED) != 0) lines.add("Silenced: its abilities and Death Knell don't work.");
                if ((flags & FLYING) != 0) lines.add("Flying: only Ranged units can attack it, and they deal it double damage.");
                int gulp = (flags >> SWALLOW_SHIFT) & 7;
                if (gulp > 0) lines.add("Something's inside: swallowed for good in " + gulp + (gulp == 1 ? " turn" : " turns") + " (kill it first to get it back).");
                if (side == 0 && (flags & READY) != 0 && this.myTurn()) lines.add("Ready! Drag it onto a target.");
            }
            int spot = this.itemSpotAt(side, mouseX, mouseY);
            if (card == null && spot >= 0 && s.item(side, spot) >= 0) {
                card = TradingCard.values()[s.item(side, spot)];
                int t = s.itemTurns(side, spot);
                lines.add("Breaks in " + t + (t == 1 ? " turn." : " turns."));
            }
        }
        if (card == null) return;
        lines.addAll(CardAbilities.keywords(card));
        float sc = Math.min(1.2F, (this.height - 60) / 176F * 0.62F);
        float pw = 128 * sc, ph = 176 * sc;
        boolean right = mouseX < this.width / 2;
        float px = right ? this.width - pw / 2 - 8 : pw / 2 + 8, py = Math.min(this.height / 2F - 14, this.height - ph / 2 - 50);
        CardArt.draw(g, this.font, card, px, py, sc, 1, 1);
        // the panel under it
        int boxW = (int) Math.max(pw, 120);
        List<FormattedCharSequence> wrapped = new ArrayList<>();
        for (String l : lines) wrapped.addAll(this.font.split(Component.literal(l), (int) ((boxW - 8) / 0.7F)));
        int bx = (int) (px - boxW / 2F), by = (int) (py + ph / 2 + 4), bh = (int) (wrapped.size() * 9 * 0.7F + 8);
        g.fill(bx, by, bx + boxW, by + bh, 0xE0100C18);
        frame(g, bx + boxW / 2F, by + bh / 2F, boxW, bh, 1, 0xFFE3B44C);
        for (int i = 0; i < wrapped.size(); i++) {
            g.pose().pushMatrix();
            g.pose().translate(bx + 4, by + 4 + i * 9 * 0.7F);
            g.pose().scale(0.7F, 0.7F);
            g.text(this.font, wrapped.get(i), 0, 0, 0xFFE8E0D0, false);
            g.pose().popMatrix();
        }
    }

    // an arrow from (cx, cy), `len` long, pointing `angle` (0 up, clockwise)
    private void arrow(GuiGraphicsExtractor g, float cx, float cy, float angle, float len, int color) {
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().rotate(angle);
        int w = Math.max(3, (int) (len * 0.12F));
        g.fill(-w / 2, (int) (-len * 0.55F), w / 2 + 1, (int) (len * 0.6F), color);
        int head = (int) (len * 0.4F);
        for (int r = 0; r < head; r++) {
            int half = (int) ((head - r) * 0.75F);
            g.fill(-half, (int) (-len * 0.55F) - r, half + 1, (int) (-len * 0.55F) - r + 1, color);
        }
        g.fill(-w * 2, (int) (len * 0.6F), w * 2 + 1, (int) (len * 0.6F) + w, color);
        g.pose().popMatrix();
    }
}
