package com.alexh.capitalism.cards;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.network.CardGameActionPacket;
import com.alexh.capitalism.network.CardGamePacket;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// The trading card game (Friendsville.md > The Card Game), played at a Card Table (CardTableBlock) against Shellby.
// The rules run here on the server; what each card does is CardAbilities; the screen (client/CardGameScreen) only
// shows it and sends what you do.
//   - Your deck: every trading card in your inventory (MIN_DECK to MAX_DECK; playing never costs you a card).
//     Shellby's: eight of his own packs (32 cards). An arrow spins to pick who goes first: they start with 3 cards, the other 4.
//   - Both start on START_HP hearts. Every turn you draw a card (none left: Fatigue, 1 damage, then 2...) and your
//     Nether refills: going first 2, 4, 6, 8, 10; going second 3, 4, 6, 8, 10.
//   - Each side has BASE_SLOTS unit spots (items can add more: CardAbilities.extraSlots) and ITEM_SLOTS item spots.
//     Units go in unit spots; items in item spots, where they last their turns (counting down at the start of your
//     turn) and then break; spells are cast on their target and gone.
//   - A unit is ASLEEP the turn it's played (unless Quick), then attacks once each turn: the other player, or one of
//     their units (a Guard unit first). Two units hit each other (a Ranged one takes no damage back).
//   - First to 0 hearts loses. A game that runs to TURN_LIMIT turns ends: more hearts wins.
// Walking away from the table (or logging out) leaves the game.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class CardGame {

    public static final int BASE_SLOTS = 5, ITEM_SLOTS = 2, START_HP = 25, HAND_MAX = 10, MIN_DECK = 25, MAX_DECK = 40, MAX_NETHER = 10, TURN_LIMIT = 80;
    private static final double REACH = 8;
    private static final Map<UUID, CardGame> GAMES = new HashMap<>();

    // ── what's on the table ──

    static final class Unit {
        final TradingCard card;
        int atk, hp, maxHp;
        // ready: awake and hasn't attacked this turn; asleep: played this turn (wakes on its owner's next turn);
        // extraAttacks: more this turn (Swiftness)
        boolean ready, asleep, frozen, small;
        int extraAttacks;
        // Withered (1 damage each of its turns, for good), Poisoned (that many more of its turns), can attack past
        // Guards (Netherite Sword), has a Beacon's +1 attack, has used its Respawn (Steve)
        boolean withered, pierce, beacon, respawned;
        // a Passive unit made a fighter by Home Sweet Home (+2 attack while it stands)
        boolean homed;
        // erased (Herobrine): nothing saves it, and its "when it dies" doesn't happen
        boolean erased;
        int poison;

        Unit(TradingCard card) {
            this.card = card;
            this.atk = card.power;
            this.hp = card.hp;
            this.maxHp = card.hp;
        }

        boolean canAttack() {
            return (this.ready || this.extraAttacks > 0) && !this.frozen && (!this.card.isPassive() || this.homed) && this.atk > 0;
        }

        String name() {
            return this.small ? "Small " + this.card.title : this.card.title;
        }
    }

    static final class Item {
        final TradingCard card;
        int turns;

        Item(TradingCard card) {
            this.card = card;
            this.turns = card.turns();
        }
    }

    static final class Side {
        final List<TradingCard> deck = new ArrayList<>();
        final List<TradingCard> hand = new ArrayList<>();
        final List<Unit> units = new ArrayList<>();
        final Item[] items = new Item[ITEM_SLOTS];
        int life = START_HP, nether, maxNether, turns, fatigue;
        boolean first;

        int slots() {
            int n = BASE_SLOTS;
            for (Item i : this.items) if (i != null) n += CardAbilities.extraSlots(i.card);
            return n;
        }

        boolean hasGuard() {
            for (Unit u : this.units) if (CardAbilities.guard(u.card)) return true;
            return false;
        }

        int freeItemSlot() {
            for (int i = 0; i < ITEM_SLOTS; i++) if (this.items[i] == null) return i;
            return -1;
        }
    }

    private record Death(int side, int index, TradingCard card, boolean small) {
    }

    private final BlockPos table;
    private final ResourceKey<Level> dimension;
    private final RandomSource random = RandomSource.create();
    private final Side[] sides = {new Side(), new Side()};
    private final List<CardGamePacket.Step> steps = new ArrayList<>();
    private final List<Integer> marks = new ArrayList<>();
    private final List<Death> deaths = new ArrayList<>();
    private int current, first, over, totalTurns;
    private int atkSide = -1, atkIndex = -1;
    // more for the next event's caption (Payback)
    String note = "";
    // what the next step comes from and how it looks (from, at), for the screen
    private int srcSide = -1, srcIndex = -1, srcCard = -1, fx, tgtSide = -1, tgtIndex = -1;
    private TradingCard played;
    private int playedSide;
    private boolean coin;

    private CardGame(ServerPlayer sp, BlockPos table, List<TradingCard> deck) {
        this.table = table.immutable();
        this.dimension = sp.level().dimension();
        this.sides[0].deck.addAll(deck);
        for (int i = 0; i < 8; i++) for (TradingCard c : TradingCard.CardSet.BASE.roll(this.random)) if (!c.isArt()) this.sides[1].deck.add(c);
        shuffle(this.sides[0].deck, this.random);
        shuffle(this.sides[1].deck, this.random);
    }

    private static void shuffle(List<TradingCard> list, RandomSource random) {
        for (int i = list.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            TradingCard t = list.get(i);
            list.set(i, list.get(j));
            list.set(j, t);
        }
    }

    // ── the tools abilities use (CardAbilities) ──

    Side side(int p) {
        return this.sides[p];
    }

    RandomSource random() {
        return this.random;
    }

    boolean isOver() {
        return this.over != 0;
    }

    void mark(int side, int index, int amount) {
        this.marks.add(side);
        this.marks.add(index);
        this.marks.add(amount);
    }

    // The next step comes from `card` at (side, index) (a unit's index, -1 the player, -10 - spot an item,
    // CardGamePacket.CAST a spell being cast) and looks like `fx` (CardGamePacket.FX_...) flying to what it hits.
    void from(int side, int index, TradingCard card, int fx) {
        this.srcSide = side;
        this.srcIndex = index;
        this.srcCard = card == null ? -1 : card.ordinal();
        this.fx = fx;
    }

    // what the next step aims at, when that shows no number (Swiftness)
    void at(int side, int index) {
        this.tgtSide = side;
        this.tgtIndex = index;
    }

    // damage to a unit (index), or the player (-1)
    void hurt(int side, int index, int amount) {
        if (amount <= 0) return;
        Side s = this.sides[side];
        if (index < 0) s.life -= amount;
        else if (index < s.units.size()) {
            Unit u = s.units.get(index);
            u.hp -= amount;
            if (u.hp > 0 && CardAbilities.rage(u.card)) u.atk++;
            this.mark(side, index, -amount);
            // Payback (Chad-Steve): the enemy hero takes it too
            if (u.card == TradingCard.BRAWLER) {
                this.hurt(1 - side, -1, amount);
                this.note += " Payback: " + amount + " to " + (side == 0 ? "Shellby!" : "you!");
            }
            return;
        } else return;
        this.mark(side, index, -amount);
    }

    // healing, up to full: a unit (index) or the player (-1)
    void heal(int side, int index, int amount) {
        Side s = this.sides[side];
        int healed;
        if (index < 0) {
            healed = Math.min(START_HP, s.life + amount) - s.life;
            s.life += healed;
        } else {
            if (index >= s.units.size()) return;
            Unit u = s.units.get(index);
            healed = Math.max(0, Math.min(u.maxHp, u.hp + amount) - u.hp);
            u.hp += healed;
        }
        if (healed > 0) this.mark(side, index, healed);
    }

    // a unit gets +atk attack and +hearts hearts (and that much more at most)
    void buff(int side, int index, int atk, int hearts) {
        Side s = this.sides[side];
        if (index < 0 || index >= s.units.size()) return;
        Unit u = s.units.get(index);
        u.atk += atk;
        u.hp += hearts;
        u.maxHp += hearts;
        this.mark(side, index, Math.max(atk, hearts));
    }

    // a unit loses attack (shown as "-1 atk": a mark of -1000 - n)
    void weaken(int side, int index, int n) {
        Side s = this.sides[side];
        if (index < 0 || index >= s.units.size()) return;
        Unit u = s.units.get(index);
        int lost = Math.min(n, u.atk);
        if (lost <= 0) return;
        u.atk -= lost;
        this.mark(side, index, -1000 - lost);
    }

    // a unit appears on side's board at `at` (if there's room): its index, or -1
    int summon(int side, TradingCard card, int at) {
        Side s = this.sides[side];
        if (s.units.size() >= s.slots()) return -1;
        Unit u = new Unit(card);
        u.ready = CardAbilities.quick(card) && !this.has(1 - side, TradingCard.BED);
        u.asleep = !u.ready;
        if (this.has(side, TradingCard.BEACON)) {
            u.atk++;
            u.beacon = true;
        }
        if (card.isPassive() && this.has(side, TradingCard.HOME_SWEET_HOME)) {
            u.atk += 2;
            u.homed = true;
        }
        int i = Math.max(0, Math.min(at, s.units.size()));
        s.units.add(i, u);
        return i;
    }

    // the item spot of side's holding `card`, -1 if none does
    int itemSpot(int side, TradingCard card) {
        for (int i = 0; i < ITEM_SLOTS; i++) if (this.sides[side].items[i] != null && this.sides[side].items[i].card == card) return i;
        return -1;
    }

    boolean has(int side, TradingCard card) {
        return this.itemSpot(side, card) >= 0;
    }

    // a unit of that card on side's table (not a Small one)
    boolean hasUnit(int side, TradingCard card) {
        for (Unit u : this.sides[side].units) if (u.card == card && !u.small) return true;
        return false;
    }

    // an item goes, with no "when it breaks" (used up)
    void useUp(int side, int spot) {
        this.sides[side].items[spot] = null;
        this.mark(side, -10 - spot, 0);
    }

    // a random enemy of p's: one of their units, or them (-1)
    int randomEnemy(int p) {
        return this.random.nextInt(this.sides[1 - p].units.size() + 1) - 1;
    }

    // a random item spot of side's with an item in it, -1 if none
    int randomItem(int side) {
        List<Integer> spots = new ArrayList<>();
        for (int i = 0; i < ITEM_SLOTS; i++) if (this.sides[side].items[i] != null) spots.add(i);
        return spots.isEmpty() ? -1 : spots.get(this.random.nextInt(spots.size()));
    }

    // breaks an item at once (a raid), without its "when it breaks"
    void destroyItem(int side, int spot) {
        Item item = this.sides[side].items[spot];
        if (item == null) return;
        this.sides[side].items[spot] = null;
        this.mark(side, -10 - spot, 0);
        CardAbilities.itemBroke(this, side, spot, item.card, true);
    }

    void draw(int p, int n) {
        Side s = this.sides[p];
        for (int k = 0; k < n && this.over == 0; k++) {
            if (s.deck.isEmpty()) {
                s.fatigue++;
                this.hurt(p, -1, s.fatigue);
                this.event((p == 0 ? "You're" : "Shellby's") + " out of cards! Fatigue: " + s.fatigue + " damage.", -1, -1);
            } else if (s.hand.size() >= HAND_MAX) {
                TradingCard burnt = s.deck.removeLast();
                this.say((p == 0 ? "Your" : "Shellby's") + " hand is full: " + burnt.title + " is lost.");
            } else {
                s.hand.add(s.deck.removeLast());
            }
        }
    }

    // a line on the screen, the table as it is
    void say(String caption) {
        this.step(caption);
    }

    // Something happened (with its marks; atkSide/atkIndex: the unit that attacked): show it, then take away the
    // knocked out and do their "when it dies", then see if the game's over.
    void event(String caption, int atkSide, int atkIndex) {
        caption += this.note;
        this.note = "";
        this.atkSide = atkSide;
        this.atkIndex = atkIndex;
        for (int side = 0; side < 2; side++) {
            List<Unit> units = this.sides[side].units;
            for (int i = units.size() - 1; i >= 0; i--) {
                Unit u = units.get(i);
                if (u.hp <= 0 && u.card == TradingCard.STEVE && !u.respawned && !u.erased) {
                    u.respawned = true;
                    u.hp = Math.min(3, u.maxHp);
                    this.mark(side, i, u.hp);
                    caption += " Steve respawns with " + u.hp + " hearts!";
                    continue;
                }
                int totem = this.itemSpot(side, TradingCard.TOTEM_OF_UNDYING);
                if (u.hp <= 0 && totem >= 0 && !u.erased) {
                    u.hp = 1;
                    this.useUp(side, totem);
                    caption += " The Totem of Undying saves " + u.name() + "!";
                    continue;
                }
                if (u.hp <= 0) {
                    units.remove(i);
                    this.deaths.add(new Death(side, i, u.card, u.small || u.erased));
                    caption += " " + u.name() + " is knocked out!";
                }
            }
        }
        this.step(caption);
        this.atkSide = -1;
        this.atkIndex = -1;
        if (this.checkOver()) return;
        while (!this.deaths.isEmpty() && this.over == 0) {
            Death d = this.deaths.removeFirst();
            if (!d.small) CardAbilities.died(this, d.side, d.index, d.card);
            // the Sculk Horror: its side's Death Knells happen twice
            if (!d.small && this.over == 0 && d.card.moveText.contains("Death Knell") && this.hasUnit(d.side, TradingCard.SCULK_HORROR)) {
                this.say("The Sculk Horror shrieks: " + d.card.title + "'s Death Knell happens again!");
                CardAbilities.died(this, d.side, Math.min(d.index, this.sides[d.side].units.size()), d.card);
            }
            int anchor = this.itemSpot(d.side, TradingCard.RESPAWN_ANCHOR);
            if (!d.small && anchor >= 0 && this.over == 0) {
                int at = this.summon(d.side, d.card, d.index);
                if (at >= 0) {
                    Unit back = this.sides[d.side].units.get(at);
                    back.hp = 1;
                    this.useUp(d.side, anchor);
                    this.from(d.side, -10 - anchor, TradingCard.RESPAWN_ANCHOR, CardGamePacket.FX_HEAL);
                    this.at(d.side, at);
                    this.say(back.name() + " comes back at the Respawn Anchor!");
                }
            }
        }
    }

    // ── starting, and what the screen sends ──

    // Right-clicking a Card Table: start a game (or see the one you're in again)
    public static void start(ServerPlayer sp, BlockPos table) {
        CardGame game = GAMES.get(sp.getUUID());
        if (game != null) {
            game.step("Your game against Shellby, still going.");
            game.send(sp);
            return;
        }
        List<TradingCard> deck = new ArrayList<>();
        for (int i = 0; i < sp.getInventory().getContainerSize(); i++) {
            ItemStack stack = sp.getInventory().getItem(i);
            // (a Secret Rare's art card is never played)
            if (stack.getItem() instanceof CardItems.Card card && !card.card.isArt()) {
                for (int k = 0; k < stack.getCount(); k++) deck.add(card.card);
            }
        }
        if (deck.size() < MIN_DECK) {
            sp.sendSystemMessage(Component.literal("You need at least " + MIN_DECK + " trading cards in your inventory to play (you have " + deck.size()
                + "). Shellby sells booster packs at the Card Shop.").withStyle(ChatFormatting.YELLOW));
            return;
        }
        if (deck.size() > MAX_DECK) {
            sp.sendSystemMessage(Component.literal("You can play with at most " + MAX_DECK + " trading cards in your inventory (you have " + deck.size()
                + "). Put some away in a chest first.").withStyle(ChatFormatting.YELLOW));
            return;
        }
        game = new CardGame(sp, table, deck);
        GAMES.put(sp.getUUID(), game);
        game.begin();
        game.send(sp);
    }

    private void begin() {
        this.first = this.random.nextInt(2);
        this.sides[this.first].first = true;
        Side f = this.sides[this.first], second = this.sides[1 - this.first];
        for (int i = 0; i < 3 && !f.deck.isEmpty(); i++) f.hand.add(f.deck.removeLast());
        for (int i = 0; i < 4 && !second.deck.isEmpty(); i++) second.hand.add(second.deck.removeLast());
        this.coin = true;
        this.step(this.first == 0 ? "You go first!" : "Shellby goes first! You get 3 Nether on your first turn.");
        this.coin = false;
        this.startTurn(this.first);
        if (this.first == 1) this.shellby();
    }

    public static void act(ServerPlayer sp, CardGameActionPacket packet) {
        CardGame game = GAMES.get(sp.getUUID());
        if (game == null) return;
        if (packet.action() == CardGameActionPacket.LEAVE) {
            GAMES.remove(sp.getUUID());
            if (game.over == 0) sp.sendSystemMessage(Component.literal("You left the card table. Shellby takes this one.").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (game.over != 0 || game.current != 0) return;
        switch (packet.action()) {
            case CardGameActionPacket.PLAY -> game.play(0, packet.a(), packet.b(), packet.c());
            case CardGameActionPacket.ATTACK -> game.attack(0, packet.a(), packet.b());
            case CardGameActionPacket.END_TURN -> {
                game.endTurn(0);
                if (game.over == 0) game.shellby();
            }
            default -> {
            }
        }
        // (nothing happened: the screen still wants to hear back)
        if (game.steps.isEmpty()) game.step("");
        game.send(sp);
        if (game.over != 0) GAMES.remove(sp.getUUID());
    }

    // ── turns ──

    private void startTurn(int p) {
        if (this.over != 0) return;
        this.current = p;
        Side s = this.sides[p];
        s.turns++;
        this.totalTurns++;
        s.maxNether = Math.min(MAX_NETHER, s.first || s.turns > 1 ? 2 * s.turns : 3);
        s.nether = s.maxNether;
        // they wake up (unless Frozen)
        for (Unit u : s.units) {
            u.ready = !u.frozen;
            u.asleep = false;
            u.extraAttacks = 0;
        }
        this.step(p == 0 ? "Your turn! " + s.nether + " Nether." : "Shellby's turn.");
        // the turn's card, shown flying from the deck (else it'd only turn up with the next thing that happens)
        int before = s.hand.size();
        this.draw(p, 1);
        if (this.over == 0 && s.hand.size() > before) {
            this.from(p, CardGamePacket.DECK, null, CardGamePacket.FX_DRAW);
            this.say(p == 0 ? "You draw " + s.hand.getLast().title + "." : "Shellby draws a card.");
        }
        // the items: their turn's doing, then a turn off; at none left they break
        for (int spot = 0; spot < ITEM_SLOTS && this.over == 0; spot++) {
            Item item = s.items[spot];
            if (item == null) continue;
            CardAbilities.itemTurnStart(this, p, spot, item.card);
            if (s.items[spot] != item) continue;
            item.turns--;
            if (item.turns <= 0) {
                s.items[spot] = null;
                this.mark(p, -10 - spot, 0);
                this.from(p, -10 - spot, item.card, CardGamePacket.FX_NONE);
                this.event((p == 0 ? "Your " : "Shellby's ") + item.card.title + " breaks.", -1, -1);
                CardAbilities.itemBroke(this, p, spot, item.card, false);
            }
        }
        // Wither and Poison
        boolean sick = false;
        for (int i = 0; i < s.units.size(); i++) {
            Unit u = s.units.get(i);
            if (u.withered || u.poison > 0) {
                this.hurt(p, i, 1);
                if (u.poison > 0) u.poison--;
                sick = true;
            }
        }
        if (sick && this.over == 0) this.event((p == 0 ? "Your" : "Shellby's") + " Withered and Poisoned units take 1 damage.", -1, -1);
        // the units' start of turn
        for (int i = 0; i < s.units.size() && this.over == 0; i++) CardAbilities.unitTurnStart(this, p, i, s.units.get(i).card);
    }

    private void endTurn(int p) {
        // the items' end of turn
        for (int spot = 0; spot < ITEM_SLOTS && this.over == 0; spot++) {
            Item item = this.sides[p].items[spot];
            if (item != null) CardAbilities.itemTurnEnd(this, p, spot, item.card);
        }
        // the units' end of turn (a copy: one may die or be added while they go)
        for (Unit u : new ArrayList<>(this.sides[p].units)) {
            if (this.over != 0) break;
            int i = this.sides[p].units.indexOf(u);
            if (i >= 0 && !u.small) CardAbilities.unitTurnEnd(this, p, i, u.card);
        }
        if (this.over != 0) return;
        for (Unit u : this.sides[p].units) {
            u.frozen = false;
            u.ready = false;
            u.extraAttacks = 0;
        }
        if (this.totalTurns >= TURN_LIMIT) {
            int you = this.sides[0].life, him = this.sides[1].life;
            this.finish(you > him ? 1 : you < him ? 2 : 3, "Out of turns! " + (you > him ? "You have more hearts: you win!" : you < him ? "Shellby has more hearts: he wins." : "Level on hearts: a draw."));
            return;
        }
        this.startTurn(1 - p);
    }

    // ── playing a card ──

    // a: a unit's board position, an item's spot, a spell's target side; b: a spell's target index (-1 a player)
    private boolean canPlay(int p, TradingCard card, int a, int b) {
        Side s = this.sides[p];
        if (card.cost > s.nether) return false;
        if (card == TradingCard.ENDER_SNATCH && s.units.size() >= s.slots()) return false;
        if (card.isUnit()) return s.units.size() < s.slots();
        if (card.isItem()) return a >= 0 && a < ITEM_SLOTS && s.items[a] == null;
        if (a < 0 || a > 1) return CardAbilities.target(card) == CardAbilities.Target.NONE;
        int n = this.sides[a].units.size();
        return switch (CardAbilities.target(card)) {
            case NONE -> true;
            case FRIENDLY_UNIT -> a == p && b >= 0 && b < n;
            case ENEMY_UNIT -> a != p && b >= 0 && b < n;
            case ANY_UNIT -> b >= 0 && b < n;
            case ANY -> b >= -1 && b < n;
        };
    }

    private void play(int p, int handIndex, int a, int b) {
        Side s = this.sides[p];
        if (handIndex < 0 || handIndex >= s.hand.size()) return;
        TradingCard card = s.hand.get(handIndex);
        if (!this.canPlay(p, card, a, b)) return;
        s.hand.remove(handIndex);
        s.nether -= card.cost;
        this.played = card;
        this.playedSide = p;
        String who = p == 0 ? "You " : "Shellby ";
        if (card.isUnit()) {
            Unit u = new Unit(card);
            u.ready = CardAbilities.quick(card) && !this.has(1 - p, TradingCard.BED);
            u.asleep = !u.ready;
            int at = Math.max(0, Math.min(a, s.units.size()));
            s.units.add(at, u);
            this.from(p, at, card, CardGamePacket.FX_NONE);
            this.step(who + (p == 0 ? "play " : "plays ") + card.title + (u.ready ? ". It's Quick!" : ". It's asleep this turn."));
            this.played = null;
            CardAbilities.unitPlayed(this, p, at);
            if (this.over == 0) CardAbilities.played(this, p, card, s.units.indexOf(u), -1, -1);
            // Sword in the Stone: a unit's "When played" happens twice while it stands
            if (this.over == 0 && card.moveText.contains("When played") && this.has(p, TradingCard.SWORD_IN_THE_STONE) && s.units.indexOf(u) >= 0) {
                this.say("Sword in the Stone: " + card.title + "'s When played happens again!");
                CardAbilities.played(this, p, card, s.units.indexOf(u), -1, -1);
            }
        } else if (card.isItem()) {
            s.items[a] = new Item(card);
            this.from(p, -10 - a, card, CardGamePacket.FX_NONE);
            this.step(who + (p == 0 ? "place " : "places ") + card.title + ". It lasts " + card.turns() + (card.turns() == 1 ? " turn." : " turns."));
            this.played = null;
            CardAbilities.played(this, p, card, a, -1, -1);
        } else {
            this.from(p, CardGamePacket.CAST, card, CardGamePacket.FX_NONE);
            if (a >= 0) this.at(a, b);
            this.step(who + (p == 0 ? "cast " : "casts ") + card.title + ".");
            this.played = null;
            CardAbilities.played(this, p, card, -1, a, b);
        }
    }

    // ── attacking ──

    private void attack(int p, int attacker, int target) {
        Side s = this.sides[p];
        int e = 1 - p;
        Side enemy = this.sides[e];
        if (attacker < 0 || attacker >= s.units.size() || target < -1 || target >= enemy.units.size()) return;
        Unit a = s.units.get(attacker);
        if (!a.canAttack()) return;
        if (!a.pierce && enemy.hasGuard() && (target < 0 || !CardAbilities.guard(enemy.units.get(target).card))) return;
        if (a.ready) a.ready = false;
        else a.extraAttacks--;
        String mine = p == 0 ? "Your " : "Shellby's ";
        int look = a.card == TradingCard.BLAZE ? CardGamePacket.FX_FIRE : a.card == TradingCard.STRAY ? CardGamePacket.FX_FROST
            : a.card == TradingCard.SNOW_GOLEM ? CardGamePacket.FX_SNOW
            : CardAbilities.ranged(a.card) ? CardGamePacket.FX_ARROW : CardGamePacket.FX_HIT;
        this.from(p, attacker, a.card, look);
        this.at(e, target);
        if (a.card == TradingCard.VAMPIRE_BAT && a.atk > 0) {
            this.heal(p, -1, a.atk);
            this.note += " Lifesteal: +" + a.atk + " hearts.";
        }
        if (target < 0) {
            this.hurt(e, -1, a.atk);
            this.event(mine + a.name() + " hits " + (e == 0 ? "you" : "Shellby") + " for " + a.atk + "!", p, attacker);
            return;
        }
        Unit t = enemy.units.get(target);
        int back = CardAbilities.ranged(a.card) ? 0 : t.atk;
        this.hurt(e, target, a.atk);
        if (back > 0) this.hurt(p, attacker, back);
        String extra = "";
        if (a.card == TradingCard.HUSK && t.hp > 0 && t.atk > 0) {
            t.atk--;
            extra = " It loses 1 attack.";
        }
        if ((a.card == TradingCard.STRAY || a.card == TradingCard.SNOW_GOLEM) && t.hp > 0) {
            if (t.card == TradingCard.PIGLIN_BRUTE) extra = " The Brute shrugs off the cold.";
            else {
                t.frozen = true;
                extra = " It's Frozen!";
            }
        }
        if (a.card == TradingCard.WITHER_SKELETON && t.hp > 0 && !t.withered) {
            t.withered = true;
            extra = " It's Withered!";
        }
        // Deadly (the Old Creeper): whatever it hits dies, and so does whatever hits it up close
        if (a.card == TradingCard.OLD_CREEPER && t.hp > 0) {
            t.hp = 0;
            extra += " Deadly Touch: " + t.name() + " dies!";
        }
        if (t.card == TradingCard.OLD_CREEPER && !CardAbilities.ranged(a.card) && a.hp > 0) {
            a.hp = 0;
            extra += " Deadly Touch: " + a.name() + " dies!";
        }
        if (a.card == TradingCard.RAVAGER && t.hp < 0) {
            int through = -t.hp;
            this.hurt(e, -1, through);
            extra = " Trample: " + through + " damage goes through to " + (e == 0 ? "you!" : "Shellby!");
        }
        this.event(mine + a.name() + " attacks " + t.name() + "." + extra, p, attacker);
    }

    private boolean checkOver() {
        if (this.over != 0) return true;
        boolean youDead = this.sides[0].life <= 0, himDead = this.sides[1].life <= 0;
        if (youDead && himDead) this.finish(3, "Both out of hearts: a draw!");
        else if (himDead) this.finish(1, "Shellby's out of hearts. You win!");
        else if (youDead) this.finish(2, "You're out of hearts. Shellby wins.");
        return this.over != 0;
    }

    private void finish(int result, String caption) {
        this.over = result;
        this.deaths.clear();
        this.step(caption);
    }

    // ── Shellby ──

    // a move he likes: the hand card, its a and b (see canPlay), how much he likes it
    private record Move(int hand, int a, int b, double score) {
    }

    private void shellby() {
        int guard = 0;
        while (this.over == 0 && this.current == 1 && guard++ < 20) {
            Move best = null;
            Side me = this.sides[1];
            for (int i = 0; i < me.hand.size(); i++) {
                Move m = this.consider(i, me.hand.get(i), false);
                if (m != null && m.score > 0 && (best == null || m.score > best.score)) best = m;
            }
            if (best == null) break;
            this.play(1, best.hand, best.a, best.b);
        }
        this.shellbyAttacks();
        // then a Swiftness on a unit that's hit already, and again
        Side me = this.sides[1];
        for (int i = 0; i < me.hand.size() && this.over == 0 && this.current == 1; i++) {
            Move m = this.consider(i, me.hand.get(i), true);
            if (m != null && m.score > 0) {
                this.play(1, m.hand, m.a, m.b);
                this.shellbyAttacks();
                break;
            }
        }
        if (this.over == 0 && this.current == 1) this.endTurn(1);
    }

    private void shellbyAttacks() {
        int guard = 0;
        while (this.over == 0 && this.current == 1 && guard++ < 20) {
            Side me = this.sides[1];
            int attacker = -1;
            for (int i = 0; i < me.units.size(); i++) {
                if (me.units.get(i).canAttack() && (attacker < 0 || me.units.get(i).atk > me.units.get(attacker).atk)) attacker = i;
            }
            if (attacker < 0) break;
            this.attack(1, attacker, this.target(me.units.get(attacker)));
        }
    }

    // how Shellby would play a card now (null: he wouldn't); late: after his attacks (only Swiftness then)
    private Move consider(int hand, TradingCard c, boolean late) {
        Side me = this.sides[1], you = this.sides[0];
        if (c.cost > me.nether) return null;
        if (late != (c == TradingCard.POTION_OF_SWIFTNESS)) return null;
        if (c.isUnit()) return me.units.size() < me.slots() ? new Move(hand, me.units.size(), 0, c.cost * 2 + c.power + c.hp * 0.5) : null;
        if (c.isItem()) {
            int spot = me.freeItemSlot();
            if (spot < 0) return null;
            double score = switch (c) {
                case CHEST -> me.units.size() >= me.slots() - 1 || me.hand.size() <= 3 ? 5 : 2;
                case ENDER_CHEST -> 5;
                case SHULKER_BOX -> me.units.isEmpty() ? 1 : 4;
                case CRAFTING_TABLE -> me.hand.stream().filter(TradingCard::isUnit).count() >= 2 ? 4 : 0;
                case BEACON -> me.units.size() >= 2 ? 3 + me.units.size() : 0;
                case TOTEM_OF_UNDYING, RESPAWN_ANCHOR -> me.units.size() >= 2 ? 4 : 0;
                case WEEPING_SHRINE -> 6;
                case TNT -> {
                    int gain = 0;
                    for (Unit u : you.units) gain += u.hp <= 3 ? 3 + u.atk : 1;
                    for (Unit u : me.units) gain -= u.hp <= 3 ? 3 + u.atk : 1;
                    yield gain >= 6 ? gain : 0;
                }
                default -> 2;
            };
            return new Move(hand, spot, 0, score);
        }
        // spells
        switch (c) {
            case POTION_OF_HEALING -> {
                int missing = 0;
                for (Unit u : me.units) missing += Math.min(2, u.maxHp - u.hp);
                return missing >= 3 ? new Move(hand, -1, -1, missing * 1.5) : null;
            }
            case SPLASH_POTION_OF_HARMING -> {
                int best = -1;
                double bestScore = 0;
                for (int i = 0; i < you.units.size(); i++) {
                    Unit u = you.units.get(i);
                    double score = (u.hp <= 3 ? 6 : 1) + u.atk * 2 + u.card.cost;
                    if (score > bestScore) {
                        bestScore = score;
                        best = i;
                    }
                }
                return best < 0 ? null : new Move(hand, 0, best, bestScore);
            }
            case POTION_OF_STRENGTH -> {
                int best = -1;
                for (int i = 0; i < me.units.size(); i++) {
                    Unit u = me.units.get(i);
                    if (!u.card.isPassive() && (best < 0 || u.atk > me.units.get(best).atk)) best = i;
                }
                return best < 0 ? null : new Move(hand, 1, best, 4);
            }
            case ENCHANTED_GOLDEN_APPLE, NETHERITE_SWORD -> {
                int best = -1;
                for (int i = 0; i < me.units.size(); i++) {
                    Unit u = me.units.get(i);
                    if (!u.card.isPassive() && (best < 0 || u.atk + u.hp > me.units.get(best).atk + me.units.get(best).hp)) best = i;
                }
                return best < 0 ? null : new Move(hand, 1, best, c == TradingCard.NETHERITE_SWORD && you.hasGuard() ? 8 : 6);
            }
            case HEROBRINE -> {
                int best = -1;
                double bestScore = 0;
                for (int i = 0; i < you.units.size(); i++) {
                    Unit u = you.units.get(i);
                    double score = u.atk * 2 + u.hp + u.card.cost;
                    if (score > bestScore) {
                        bestScore = score;
                        best = i;
                    }
                }
                return best < 0 || bestScore < 8 ? null : new Move(hand, 0, best, bestScore);
            }
            case LINGERING_POISON -> {
                return you.units.size() >= 2 ? new Move(hand, -1, -1, you.units.size() * 2.5) : null;
            }
            case ENDER_PEARL, EYE_OF_ENDER -> {
                return me.hand.size() <= 3 && me.life > 8 ? new Move(hand, -1, -1, 3) : null;
            }
            case GOLDEN_CARROT_FEAST -> {
                return me.life <= 13 ? new Move(hand, -1, -1, 25 - me.life) : null;
            }
            case SPLASH_REGENERATION -> {
                int missing = 0;
                for (Unit u : me.units) missing += Math.min(3, u.maxHp - u.hp);
                return missing >= 4 ? new Move(hand, -1, -1, missing * 1.2) : null;
            }
            case TSUNAMI, VOID -> {
                int gain = 0;
                for (Unit u : you.units) if (c == TradingCard.VOID ? u.atk <= 3 : u.hp <= 3) gain += 3 + u.atk;
                for (Unit u : me.units) if (c == TradingCard.VOID ? u.atk <= 3 : u.hp <= 3) gain -= 3 + u.atk;
                return gain >= 8 ? new Move(hand, -1, -1, gain) : null;
            }
            case DRAGONS_BREATH -> {
                int best = -1;
                double bestScore = 0;
                for (int i = 0; i < you.units.size(); i++) {
                    Unit u = you.units.get(i);
                    double score = (u.hp <= 4 ? 6 : 1) + u.atk * 2 + u.card.cost;
                    if (score > bestScore) {
                        bestScore = score;
                        best = i;
                    }
                }
                return best < 0 ? null : new Move(hand, 0, best, bestScore);
            }
            case POTION_OF_SWIFTNESS -> {
                for (int i = 0; i < me.units.size(); i++) {
                    Unit u = me.units.get(i);
                    if (!u.ready && !u.frozen && !u.card.isPassive() && u.atk >= 3) return new Move(hand, 1, i, 5);
                }
                return null;
            }
            default -> {
                return null;
            }
        }
    }

    // where a unit of Shellby's attacks: -1 for you
    private int target(Unit a) {
        Side you = this.sides[0];
        boolean guard = you.hasGuard();
        if (!guard) {
            int total = 0;
            for (Unit u : this.sides[1].units) if (u.canAttack()) total += u.atk;
            if (total >= you.life) return -1;
        }
        int best = -1;
        double bestScore = -1e9;
        for (int i = 0; i < you.units.size(); i++) {
            Unit t = you.units.get(i);
            if (guard && !CardAbilities.guard(t.card)) continue;
            boolean kills = a.atk >= t.hp;
            boolean survives = CardAbilities.ranged(a.card) || t.atk < a.hp;
            double score = (kills ? 6 + t.atk * 2 + t.card.cost : 0) + (survives ? 4 : -a.card.cost * 1.5) + this.random.nextDouble();
            if (score > bestScore) {
                bestScore = score;
                best = i;
            }
        }
        if (guard) return best;
        return bestScore >= 10 ? best : -1;
    }

    // ── what the screen sees ──

    private void step(String caption) {
        int[] head = new int[CardGamePacket.HEAD];
        Side you = this.sides[0], him = this.sides[1];
        head[CardGamePacket.YOU_LIFE] = you.life;
        head[CardGamePacket.YOU_NETHER] = you.nether;
        head[CardGamePacket.YOU_MAX] = you.maxNether;
        head[CardGamePacket.FOE_LIFE] = him.life;
        head[CardGamePacket.FOE_NETHER] = him.nether;
        head[CardGamePacket.FOE_MAX] = him.maxNether;
        head[CardGamePacket.YOU_DECK] = you.deck.size();
        head[CardGamePacket.FOE_DECK] = him.deck.size();
        head[CardGamePacket.FOE_HAND] = him.hand.size();
        head[CardGamePacket.TURN] = this.current;
        head[CardGamePacket.OVER] = this.over;
        head[CardGamePacket.FIRST] = this.first;
        head[CardGamePacket.ATK_SIDE] = this.atkSide;
        head[CardGamePacket.ATK_INDEX] = this.atkIndex;
        head[CardGamePacket.PLAYED] = this.played == null ? -1 : this.played.ordinal();
        head[CardGamePacket.PLAYED_SIDE] = this.playedSide;
        head[CardGamePacket.COIN] = this.coin ? 1 : 0;
        head[CardGamePacket.YOU_SLOTS] = you.slots();
        head[CardGamePacket.FOE_SLOTS] = him.slots();
        head[CardGamePacket.SRC_SIDE] = this.srcSide;
        head[CardGamePacket.SRC_INDEX] = this.srcIndex;
        head[CardGamePacket.SRC_CARD] = this.srcCard;
        head[CardGamePacket.FX] = this.fx;
        head[CardGamePacket.TGT_SIDE] = this.tgtSide;
        head[CardGamePacket.TGT_INDEX] = this.tgtIndex;
        this.srcSide = this.srcIndex = this.srcCard = this.tgtSide = this.tgtIndex = -1;
        this.fx = 0;
        int[] items = new int[ITEM_SLOTS * 4];
        for (int side = 0; side < 2; side++) for (int i = 0; i < ITEM_SLOTS; i++) {
            Item it = this.sides[side].items[i];
            items[(side * ITEM_SLOTS + i) * 2] = it == null ? -1 : it.card.ordinal();
            items[(side * ITEM_SLOTS + i) * 2 + 1] = it == null ? 0 : it.turns;
        }
        int[] marks = this.marks.stream().mapToInt(Integer::intValue).toArray();
        this.marks.clear();
        this.steps.add(new CardGamePacket.Step(caption, head, units(you), units(him),
            you.hand.stream().mapToInt(Enum::ordinal).toArray(), items, marks));
    }

    private static int[] units(Side s) {
        int[] out = new int[s.units.size() * CardGamePacket.UNIT];
        for (int i = 0; i < s.units.size(); i++) {
            Unit u = s.units.get(i);
            int flags = (u.canAttack() ? CardGamePacket.READY : 0) | (u.frozen ? CardGamePacket.FROZEN : 0) | (u.small ? CardGamePacket.SMALL : 0)
                | (CardAbilities.guard(u.card) ? CardGamePacket.GUARD : 0) | (CardAbilities.ranged(u.card) ? CardGamePacket.RANGED : 0)
                | (CardAbilities.quick(u.card) ? CardGamePacket.QUICK : 0)
                | (u.asleep && u.extraAttacks == 0 && (!u.card.isPassive() || u.homed) ? CardGamePacket.ASLEEP : 0)
                | (u.card.isPassive() && !u.homed ? CardGamePacket.PASSIVE : 0)
                | (u.poison > 0 ? CardGamePacket.POISON : 0) | (u.withered ? CardGamePacket.WITHER : 0) | (u.pierce ? CardGamePacket.PIERCE : 0);
            int o = i * CardGamePacket.UNIT;
            out[o] = u.card.ordinal();
            out[o + 1] = u.atk;
            out[o + 2] = Math.max(0, u.hp);
            out[o + 3] = u.maxHp;
            out[o + 4] = flags;
        }
        return out;
    }

    private void send(ServerPlayer sp) {
        if (this.steps.isEmpty()) return;
        PacketDistributor.sendToPlayer(sp, new CardGamePacket(List.copyOf(this.steps)));
        this.steps.clear();
    }

    // walked away from the table: the game's over
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (GAMES.isEmpty() || event.getServer().getTickCount() % 20 != 3) return;
        for (Iterator<Map.Entry<UUID, CardGame>> it = GAMES.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, CardGame> e = it.next();
            ServerPlayer sp = event.getServer().getPlayerList().getPlayer(e.getKey());
            CardGame game = e.getValue();
            if (sp == null || !sp.isAlive() || sp.level().dimension() != game.dimension
                || sp.distanceToSqr(Vec3.atCenterOf(game.table)) > REACH * REACH) {
                it.remove();
                if (sp != null) sp.sendSystemMessage(Component.literal("You walked away from the card table. Shellby takes this one.").withStyle(ChatFormatting.GRAY));
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        GAMES.remove(event.getEntity().getUUID());
    }
}
