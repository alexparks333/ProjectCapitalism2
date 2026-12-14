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
//     Nether refills: 2 on your first turn, then 1 more each turn, up to 10.
//   - A deck may hold at most MAX_COPIES of a card (its numbered /25 /10 /5 1/1 ones count as that card too).
//   - Your turn lasts turnSeconds: 35 s your first, 45 your second, 50 your third, then a minute each (the screen
//     counts it down once the other's turn has played out, then ends it).
//   - Each side has BASE_SLOTS unit spots (items can add more: CardAbilities.extraSlots) and ITEM_SLOTS item spots.
//     Units go in unit spots; items in item spots, where they last their turns (counting down at the start of your
//     turn) and then break; spells are cast on their target and gone.
//   - A unit is ASLEEP the turn it's played (unless Quick), then attacks once each turn: the other player, or one of
//     their units (a Guard unit first). Two units hit each other (a Ranged one takes no damage back).
//   - First to 0 hearts loses. A game that runs to TURN_LIMIT turns ends: more hearts wins.
// Walking away from the table (or logging out) leaves the game.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class CardGame {

    public static final int MAX_COPIES = 3;

    // how long a player's turn lasts, by how many turns they've had (this one too): 35, 45, 50, then a minute
    public static int turnSeconds(int turns) {
        return turns <= 1 ? 35 : turns == 2 ? 45 : turns == 3 ? 50 : 60;
    }
    public static final int BASE_SLOTS = 5, ITEM_SLOTS = 2, START_HP = 30, HAND_MAX = 10, MIN_DECK = 25, MAX_DECK = 40, MAX_NETHER = 10, TURN_LIMIT = 80, START_HAND = 4;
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
        // Trample from a card (Efficiency Pickaxe), on top of the Ravager's, Hoglin's and Zoglin's own
        boolean trample;
        // a Passive unit made a fighter by Home Sweet Home (+4 attack while it stands, CardAbilities.HOME_ATK)
        boolean homed;
        // +1 attack from a Torch (Ranged units) / a Heavy Core while it stands
        boolean torched, cored;
        // Frozen during its own turn (a Death Knell): stays Frozen through its next turn too
        boolean stayFrozen;
        // erased (Herobrine): nothing saves it, and its "when it dies" doesn't happen
        boolean erased;
        int poison;
        // the unit a Trapped Chest ate (its owner gets it back when the chest dies) and how many of the chest's turns
        // it's been in there (at 3 it's swallowed for good: null again)
        TradingCard swallowed;
        int swallowTurns;
        // Silenced (Nether Silence, the Sculk Shrieker): its own keywords, effects and Death Knell are gone, for good
        boolean silenced;
        // what leaders gave it as it joined (Raid Captain, Fletcher, Shepherd: CardAbilities.auras), for good; kept
        // when a summon sets its stats right after (a Small Slime, the Llamas...)
        int ledAtk, ledHp;

        Unit(TradingCard card) {
            this.card = card;
            this.atk = card.power;
            this.hp = card.hp;
            this.maxHp = card.hp;
        }

        boolean canAttack() {
            return (this.ready || this.extraAttacks > 0) && !this.frozen && (!this.card.isPassive() || this.homed) && this.atk > 0;
        }

        // its card for what it can do: null once it's Silenced (so no "is it a ..." check matches)
        TradingCard ability() {
            return this.silenced ? null : this.card;
        }

        String name() {
            return this.small ? "Small " + this.card.title : this.card.title;
        }

        // can attack past Guards: a Netherite Sword on it, or a Fox's own Sneak
        boolean pierces() {
            return this.pierce || this.ability() == TradingCard.FOX;
        }

        // the attack its side's items give it (Beacon, Home Sweet Home, Torch, Heavy Core)
        int bonus() {
            return (this.beacon ? 1 : 0) + (this.homed ? CardAbilities.HOME_ATK : 0) + (this.torched ? 1 : 0) + (this.cored ? 1 : 0) + this.ledAtk;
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
            for (Unit u : this.units) if (CardAbilities.guard(u.ability())) return true;
            return false;
        }

        int freeItemSlot() {
            for (int i = 0; i < ITEM_SLOTS; i++) if (this.items[i] == null) return i;
            return -1;
        }
    }

    private record Death(int side, int index, TradingCard card, boolean small, boolean respawned, TradingCard swallowed, boolean erased) {
    }

    private final BlockPos table;
    // who you're playing (Shellby, or a challenger: CardLadder), and its name for the captions; you (null in the self-test)
    final Challenger challenger;
    final String foe;
    private ServerPlayer player;
    // A game between two players (a Player vs Player table: see table) has no AI: side 0 is who sat down first, side 1
    // who joined them. Each sees the table from their own side (every step is made twice: view), and the captions
    // name them both ("Alex plays Zombie"). In an NPC game side 0 is "you" and side 1 the NPC.
    final boolean pvp;
    private final ServerPlayer[] players = new ServerPlayer[2];
    private final String[] names = {"You", ""};
    // the steps for side 1's player (a PvP game); a player who's left gets nothing more
    private final List<CardGamePacket.Step> steps1 = new ArrayList<>();
    private final boolean[] gone = new boolean[2];
    // PvP: each player's turns in a row that ran out of time (MAX_TIMEOUTS: they've gone, the other wins)
    private final int[] timeouts = new int[2];
    static final int MAX_TIMEOUTS = 2, MAX_SEND = 350;
    // when the turn started: a PvP turn whose screen has stopped answering ends on the server (onServerTick)
    private long turnAt = System.currentTimeMillis();
    private final ResourceKey<Level> dimension;
    // the mat it's played on (the table's: CardTableBlock.MATS)
    private final int mat;
    private final RandomSource random = RandomSource.create();
    private final Side[] sides = {new Side(), new Side()};
    // the second player's first-turn Nether bonus (firstPlayerOdds tries other rules; always 1 in a real game)
    private int secondNether = 1;
    // ...and draws this many more on their first turn (2 cards, not 1)
    private int secondDraw = 1;
    private final List<CardGamePacket.Step> steps = new ArrayList<>();
    private final List<Integer> marks = new ArrayList<>();
    private final List<Death> deaths = new ArrayList<>();
    private int current, first, over, totalTurns;
    private int atkSide = -1, atkIndex = -1;
    // more for the next event's caption (Payback)
    String note = "";
    // a spell is being cast (not what its deaths set off): the Creaking can't be hurt
    private boolean casting;
    // what the next step comes from and how it looks (from, at), for the screen
    private int srcSide = -1, srcIndex = -1, srcCard = -1, fx, tgtSide = -1, tgtIndex = -1;
    private TradingCard played;
    private int playedSide;
    private boolean coin;
    // the last spell each side cast (Herobrine's Shadow copies the other side's; a Shadow counts as what it copied)
    private final TradingCard[] lastSpell = new TradingCard[2];
    // how many cards each side has played in its turn (this one, or its last: Warden's Heartbeat looks at the other's)
    private final int[] playedTurn = new int[2];
    // which sides pick for themselves on the screen (a player); the others (Shellby, the self-test) pick at once
    private final boolean[] human = new boolean[2];

    // ── picking (the Lost Miner's dig, the Endless Minecart's units, a free card's target) ──
    // A pick waits for its player's screen; nothing else can be done until it's picked (their turn ends: picked at
    // random, so a clock running out picks at random). Picks come in order (one can make another).
    static final int PICK_MINER = 1, PICK_CART = 2, PICK_TARGET = 3;

    record Pick(int side, int kind, List<TradingCard> cards) {
    }

    private final java.util.ArrayDeque<Pick> picks = new java.util.ArrayDeque<>();

    private CardGame(ServerPlayer sp, BlockPos table, List<TradingCard> deck, Challenger foe) {
        this.human[0] = true;
        this.table = table.immutable();
        this.dimension = sp.level().dimension();
        this.mat = CardTableBlock.matAt(sp.level(), table);
        this.player = sp;
        this.pvp = false;
        this.players[0] = sp;
        this.challenger = foe;
        this.foe = foe.title;
        this.names[1] = foe.title;
        this.sides[0].deck.addAll(deck);
        // theirs (Challenger.deck: 32 cards, no more than MAX_COPIES of a card, the same rule as yours)
        this.sides[1].deck.addAll(foe.deck(this.random));
        shuffle(this.sides[0].deck, this.random);
        shuffle(this.sides[1].deck, this.random);
    }

    // a Player vs Player game: a (who sat down first, side 0) against b (who joined, side 1)
    private CardGame(ServerPlayer a, ServerPlayer b, BlockPos table, List<TradingCard> deckA, List<TradingCard> deckB) {
        this.human[0] = true;
        this.human[1] = true;
        this.table = table.immutable();
        this.dimension = a.level().dimension();
        this.mat = CardTableBlock.matAt(a.level(), table);
        this.player = a;
        this.pvp = true;
        this.players[0] = a;
        this.players[1] = b;
        this.names[0] = a.getName().getString();
        this.names[1] = b.getName().getString();
        this.challenger = Challenger.SHELLBY;
        this.foe = this.names[1];
        this.sides[0].deck.addAll(deckA);
        this.sides[1].deck.addAll(deckB);
        shuffle(this.sides[0].deck, this.random);
        shuffle(this.sides[1].deck, this.random);
    }

    // ── the captions' words for a side: an NPC game's player is "you"; everyone else (the NPC, both players in a PvP
    // game) by name ──

    boolean mine(int side) {
        return !this.pvp && side == 0;
    }

    String name(int side) {
        return this.pvp ? this.names[side] : side == 0 ? "You" : this.foe;
    }

    String your(int side) {
        return this.mine(side) ? "your" : this.name(side) + "'s";
    }

    String obj(int side) {
        return this.mine(side) ? "you" : this.name(side);
    }

    String both() {
        return this.pvp ? this.names[0] + " and " + this.names[1] : "you and " + this.foe;
    }

    // â”€â”€ the self-test (cards/CardTests): random games with every card, both sides â”€â”€

    private CardGame(List<TradingCard> you, List<TradingCard> him) {
        this.player = null;
        this.pvp = false;
        this.challenger = Challenger.SHELLBY;
        this.foe = Challenger.SHELLBY.title;
        this.names[1] = this.foe;
        this.table = BlockPos.ZERO;
        this.mat = 0;
        this.dimension = Level.OVERWORLD;
        this.sides[0].deck.addAll(you);
        this.sides[1].deck.addAll(him);
        shuffle(this.sides[0].deck, this.random);
        shuffle(this.sides[1].deck, this.random);
    }

    // Plays `games` games, decks from every set: half of them you at random (every card, every target, attacks,
    // ending turns) against Shellby as he plays; the other half BOTH sides at random (as in Player vs Player: side 1
    // casts everything too). Returns what went wrong: a crash, or a broken table after something happened.
    static List<String> selfTest(int games, Map<TradingCard, Integer> playedCount) {
        List<String> problems = new ArrayList<>();
        List<TradingCard> pool = new ArrayList<>();
        for (TradingCard c : TradingCard.values()) if (!c.isArt() && !c.isToken()) pool.add(c);
        RandomSource r = RandomSource.create();
        for (int n = 0; n < games && problems.size() < 30; n++) {
            List<TradingCard> a = new ArrayList<>(), b = new ArrayList<>();
            for (int k = 0; k < 30; k++) {
                a.add(pool.get(r.nextInt(pool.size())));
                b.add(pool.get(r.nextInt(pool.size())));
            }
            CardGame game = new CardGame(a, b);
            String doing = "starting";
            boolean both = n % 2 == 1;
            // every third game, picks wait as on a player's screen (side 0; both sides in a both-random game)
            boolean screens = n % 3 == 0;
            game.human[0] = screens;
            game.human[1] = screens && both;
            try {
                if (both) {
                    // (begin() lets Shellby play if he goes first: not in a both-random game)
                    game.first = r.nextInt(2);
                    game.sides[game.first].first = true;
                    for (int i = 0; i < START_HAND && !game.sides[game.first].deck.isEmpty(); i++) game.sides[game.first].hand.add(game.sides[game.first].deck.removeLast());
                    for (int i = 0; i < START_HAND && !game.sides[1 - game.first].deck.isEmpty(); i++) game.sides[1 - game.first].hand.add(game.sides[1 - game.first].deck.removeLast());
                    game.startTurn(game.first);
                } else {
                    game.begin();
                }
                for (int guard = 0; guard < 600 && game.over == 0; guard++) {
                    int me = both ? game.current : 0;
                    Side s = game.sides[me];
                    int roll = r.nextInt(10);
                    if (game.picking()) {
                        // a pick waiting: picked (right or wrong), or the clock runs out
                        Pick pick = game.picks.peek();
                        if (pick.side() != game.current) {
                            problems.add("game " + n + ", after " + doing + ": a pick waits for side " + pick.side() + " on side " + game.current + "'s turn");
                            break;
                        }
                        me = pick.side();
                        if (roll < 8) {
                            doing = "side " + me + " picks (" + pick.kind() + ", " + pick.cards() + ")";
                            game.choose(me, r.nextInt(5) - 1, r.nextInt(5) - 1, 0);
                        } else {
                            doing = "side " + me + " runs out of time picking";
                            game.endTurn(me);
                            if (game.over == 0 && !both) game.shellby();
                        }
                    } else if (roll < 6 && !s.hand.isEmpty()) {
                        int h = r.nextInt(s.hand.size());
                        TradingCard c = s.hand.get(h);
                        int x, y;
                        if (c.isUnit()) { x = r.nextInt(s.units.size() + 1); y = 0; }
                        else if (c.isItem()) { x = r.nextInt(ITEM_SLOTS); y = 0; }
                        else { x = r.nextInt(3) - 1; y = x < 0 ? -1 : r.nextInt(game.sides[x].units.size() + 1) - 1; if (y < 0 && x >= 0 && !game.sides[x].units.isEmpty()) y = 0; }
                        doing = "side " + me + " plays " + c + " (" + x + ", " + y + ")";
                        int before = s.nether;
                        game.play(me, h, x, y);
                        if (s.nether != before) playedCount.merge(c, 1, Integer::sum);
                    } else if (roll < 9 && !s.units.isEmpty()) {
                        int at = r.nextInt(s.units.size());
                        doing = "side " + me + "'s " + s.units.get(at).name() + " attacks";
                        game.attack(me, at, r.nextInt(game.sides[1 - me].units.size() + 1) - 1);
                    } else {
                        doing = "side " + me + " ends the turn";
                        game.endTurn(me);
                        if (game.over == 0 && !both) {
                            doing = "Shellby's turn (hand " + game.sides[1].hand + ")";
                            game.shellby();
                        }
                    }
                    String bad = game.broken(both);
                    if (bad != null) {
                        problems.add("game " + n + ", after " + doing + ": " + bad);
                        break;
                    }
                    game.steps.clear();
                    game.marks.clear();
                }
            } catch (RuntimeException ex) {
                StackTraceElement[] st = ex.getStackTrace();
                problems.add("game " + n + ", " + doing + ": threw " + ex + (st.length > 0 ? " at " + st[0] + (st.length > 1 ? " < " + st[1] : "") : ""));
            }
        }
        return problems;
    }

    // ── for CardTests' rule checks: an empty table, set up by hand ──

    // no decks, no hands; side 0's turn with 10 Nether; side 0 picks on its "screen" (human), side 1 at once
    static CardGame testGame() {
        CardGame g = new CardGame(new ArrayList<>(), new ArrayList<>());
        g.human[0] = true;
        g.current = 0;
        g.sides[0].nether = g.sides[0].maxNether = MAX_NETHER;
        g.sides[1].nether = g.sides[1].maxNether = MAX_NETHER;
        return g;
    }

    void testPlay(int p, int hand, int a, int b) {
        this.play(p, hand, a, b);
        this.steps.clear();
    }

    void testAttack(int p, int attacker, int target) {
        this.attack(p, attacker, target);
        this.steps.clear();
    }

    void testEndTurn(int p) {
        this.endTurn(p);
        this.sides[this.current].nether = MAX_NETHER;
        this.steps.clear();
    }

    void testChoose(int p, int a, int b) {
        this.choose(p, a, b, 0);
        this.steps.clear();
    }

    Pick testPick() {
        return this.picks.peek();
    }

    int testCurrent() {
        return this.current;
    }

    void testPlayedLastTurn(int p, int n) {
        this.playedTurn[p] = n;
    }

    String testBroken() {
        return this.broken(true);
    }

    // ── who wins more: going first or second (CardTests: card_first_player_odds) ──

    // Plays `games` games, Shellby's way on BOTH sides (each side a random challenger's deck), dealing firstHand and
    // secondHand cards and giving the second player secondNether more Nether and secondDraw more cards on their first turn: {first wins, second wins, draws}
    static int[] firstPlayerOdds(int games, int firstHand, int secondHand, int secondNether, int secondDraw) {
        RandomSource r = RandomSource.create();
        Challenger[] decks = Challenger.values();
        int[] result = new int[3];
        for (int n = 0; n < games; n++) {
            CardGame game = new CardGame(decks[r.nextInt(decks.length)].deck(r), decks[r.nextInt(decks.length)].deck(r));
            game.secondNether = secondNether;
            game.secondDraw = secondDraw;
            game.first = r.nextInt(2);
            game.sides[game.first].first = true;
            Side f = game.sides[game.first], second = game.sides[1 - game.first];
            for (int i = 0; i < firstHand && !f.deck.isEmpty(); i++) f.hand.add(f.deck.removeLast());
            for (int i = 0; i < secondHand && !second.deck.isEmpty(); i++) second.hand.add(second.deck.removeLast());
            int realFirst = game.first;
            try {
                game.startTurn(game.first);
                for (int guard = 0; guard < 400 && game.over == 0; guard++) {
                    // Shellby only plays side 1: for side 0's turn, the sides swap round while he plays it
                    if (game.current == 1) game.shellby();
                    else {
                        game.swapSides();
                        game.shellby();
                        game.swapSides();
                    }
                    game.steps.clear();
                    game.marks.clear();
                }
            } catch (RuntimeException ex) {
                continue;
            }
            if (game.over == 3 || game.over == 0) result[2]++;
            else result[(game.over == 1 ? 0 : 1) == realFirst ? 0 : 1]++;
        }
        return result;
    }

    // side 0 and side 1 change places (and so does everything said about them: who's first, whose turn, who won)
    private void swapSides() {
        Side t = this.sides[0];
        this.sides[0] = this.sides[1];
        this.sides[1] = t;
        this.first = 1 - this.first;
        this.current = 1 - this.current;
        if (this.over == 1 || this.over == 2) this.over = 3 - this.over;
    }

    // what's wrong with the table now (nothing should be half done between moves), or null
    private String broken(boolean both) {
        if (this.casting) return "still casting";
        if (!this.deaths.isEmpty() && this.over == 0) return "deaths waiting";
        for (int p = 0; p < 2; p++) {
            Side s = this.sides[p];
            if (s.hand.size() > HAND_MAX) return "side " + p + " holds " + s.hand.size() + " cards";
            for (TradingCard c : s.hand) if (c.isArt() || c.isToken()) return "side " + p + " holds " + c;
            for (Unit u : s.units) {
                if (this.over == 0 && u.hp <= 0) return u.name() + " on side " + p + " has " + u.hp + " hearts but is still on the table";
                if (u.atk < 0) return u.name() + " has " + u.atk + " attack";
                if (u.hp > u.maxHp) return u.name() + " has " + u.hp + "/" + u.maxHp + " hearts";
                if (u.small && u.card != TradingCard.SLIME && u.card != TradingCard.MAGMA_CUBE && u.card != TradingCard.LLAMA_CARAVAN && u.card != TradingCard.ILLUSIONER) return "Small " + u.card;
            }
            for (Item i : s.items) if (i != null && i.turns <= 0) return i.card + " has " + i.turns + " turns left";
            // (each item spot can hold a +1 spot item: when they break, the units stay; so never more than 7)
            if (s.units.size() > BASE_SLOTS + ITEM_SLOTS) return "side " + p + " has " + s.units.size() + " units in " + s.slots() + " spots";
        }
        if (this.over == 0 && this.current != 0 && !both) return "it's Shellby's turn after a move";
        for (Pick pick : this.picks) {
            if (this.over != 0) return "a pick still waiting after the game";
            if (pick.side() != this.current) return "a pick waiting for side " + pick.side() + " on side " + this.current + "'s turn";
            if (!this.human[pick.side()]) return "a pick waiting for side " + pick.side() + ", who picks at once";
            if (pick.cards().isEmpty() || pick.cards().size() > 3) return "a pick of " + pick.cards().size() + " cards";
        }
        return null;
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

    // whose turn it is
    boolean turnOf(int p) {
        return this.current == p;
    }

    // the Warden's Heartbeat's prey: p's enemy's strongest unit (most attack, then most hearts) a spell can reach; -1
    int heartbeatTarget(int p) {
        List<Unit> us = this.sides[1 - p].units;
        int best = -1;
        for (int i = 0; i < us.size(); i++) {
            Unit u = us.get(i);
            if (CardAbilities.spellProof(u.ability())) continue;
            if (best < 0 || u.atk > us.get(best).atk || (u.atk == us.get(best).atk && u.hp > us.get(best).hp)) best = i;
        }
        return best;
    }

    // the card whose rules a card follows when played: Herobrine's Shadow is the other side's last spell (null: none)
    TradingCard rules(int p, TradingCard card) {
        return card == TradingCard.HEROBRINES_SHADOW ? this.lastSpell[1 - p] : card;
    }

    // a pick is waiting (for anyone)
    boolean picking() {
        return !this.picks.isEmpty();
    }

    // The Lost Miner: the top 3 cards of p's deck (fewer if that's all there is): one to play for free, one to draw,
    // the rest discarded. One card: it's played. None: nothing.
    void minerDig(int p, int index) {
        Side s = this.sides[p];
        List<TradingCard> dug = new ArrayList<>();
        while (dug.size() < 3 && !s.deck.isEmpty()) dug.add(s.deck.removeLast());
        this.from(p, index, TradingCard.LOST_MINER, CardGamePacket.FX_DRAW);
        if (dug.isEmpty()) {
            this.say("The Lost Miner digs... and finds nothing. " + (this.mine(p) ? "Your" : this.name(p) + "'s") + " deck is empty.");
            return;
        }
        if (dug.size() == 1) {
            this.say("The Lost Miner digs up " + dug.getFirst().title + ": the only card left. It's played for free!");
            this.freePlay(p, dug.getFirst());
            return;
        }
        this.ask(new Pick(p, PICK_MINER, dug), (this.mine(p) ? "The Lost Miner digs up " + dug.size() + " cards: pick one to play for free" + (dug.size() == 3 ? ", then one to draw." : " (the other's drawn).")
            : "The Lost Miner digs up " + dug.size() + " cards for " + this.name(p) + "..."));
    }

    // The Endless Minecart: 3 different random units (not from a deck: every set's; now and then an Epic), keep one
    void cartPick(int p, int spot) {
        List<TradingCard> common = new ArrayList<>(), epic = new ArrayList<>();
        for (TradingCard c : TradingCard.values()) {
            if (!c.isUnit() || c.isToken() || c.set() == null) continue;
            if (c.rarity() == CardRarity.EPIC) epic.add(c);
            else if (!c.rarity().pastSet()) common.add(c);
        }
        List<TradingCard> cart = new ArrayList<>();
        for (int guard = 0; cart.size() < 3 && guard < 100; guard++) {
            List<TradingCard> from = this.random.nextInt(20) == 0 ? epic : common;
            TradingCard c = from.get(this.random.nextInt(from.size()));
            if (!cart.contains(c)) cart.add(c);
        }
        this.from(p, -10 - spot, TradingCard.ENDLESS_MINECART, CardGamePacket.FX_DRAW);
        this.ask(new Pick(p, PICK_CART, cart), this.mine(p) ? "The Endless Minecart rolls in with 3 units: pick one to keep." : "The Endless Minecart rolls in for " + this.name(p) + "...");
    }

    // A pick: a player's waits for their screen (shown with this caption); anyone else's is picked now
    private void ask(Pick pick, String caption) {
        if (this.human[pick.side()]) {
            // (a free card's target comes first: the board can't change under it; only the first waiting one is shown)
            if (pick.kind() == PICK_TARGET) this.picks.addFirst(pick);
            else this.picks.add(pick);
            this.say(caption);
        } else {
            this.say(caption);
            this.autoPick(pick, pick.side() == 1 && !this.pvp && this.player != null);
        }
    }

    // picked for them: Shellby picks well (smart), else at random (a clock that ran out; the self-test)
    private void autoPick(Pick pick, boolean smart) {
        int n = pick.cards().size();
        switch (pick.kind()) {
            case PICK_MINER -> {
                int play = 0, draw = n > 1 ? 1 : -1;
                if (smart) {
                    // play the best card that can be played now; draw the best of the rest
                    play = -1;
                    for (int i = 0; i < n; i++) {
                        TradingCard c = pick.cards().get(i);
                        if (!this.options(pick.side(), c).isEmpty() && (play < 0 || c.cost > pick.cards().get(play).cost)) play = i;
                    }
                    if (play < 0) play = 0;
                    draw = -1;
                    for (int i = 0; i < n; i++) if (i != play && (draw < 0 || pick.cards().get(i).cost > pick.cards().get(draw).cost)) draw = i;
                } else {
                    play = this.random.nextInt(n);
                    draw = n == 3 ? (play + 1 + this.random.nextInt(2)) % 3 : 1 - play;
                }
                this.resolveMiner(pick, play, draw);
            }
            case PICK_CART -> {
                int keep = this.random.nextInt(n);
                if (smart) for (int i = 0; i < n; i++) if (pick.cards().get(i).cost * 2 + pick.cards().get(i).power > pick.cards().get(keep).cost * 2 + pick.cards().get(keep).power) keep = i;
                this.resolveCart(pick, keep);
            }
            default -> {
                TradingCard card = pick.cards().getFirst();
                List<int[]> opts = this.options(pick.side(), card);
                if (opts.isEmpty()) {
                    this.toHand(pick.side(), card);
                    return;
                }
                int[] o = opts.get(this.random.nextInt(opts.size()));
                if (smart) {
                    Move m = this.consider(-1, this.rules(pick.side(), card), false, true);
                    if (m != null) for (int[] x : opts) if (x[0] == m.a() && x[1] == m.b()) o = x;
                }
                this.put(pick.side(), card, o[0], o[1], true);
            }
        }
    }

    private void resolveMiner(Pick pick, int play, int draw) {
        int p = pick.side();
        List<TradingCard> cards = pick.cards();
        TradingCard toPlay = cards.get(play), toDraw = draw >= 0 && draw < cards.size() ? cards.get(draw) : null;
        List<String> gone = new ArrayList<>();
        for (int i = 0; i < cards.size(); i++) if (i != play && i != draw) gone.add(cards.get(i).title);
        String discard = gone.isEmpty() ? "" : ", and " + (this.mine(p) ? "discard " : "discards ") + String.join(", ", gone);
        if (toDraw != null) {
            if (this.sides[p].hand.size() < HAND_MAX) {
                this.sides[p].hand.add(toDraw);
                this.from(p, CardGamePacket.DECK, null, CardGamePacket.FX_DRAW);
                this.say((this.mine(p) ? "You draw " + toDraw.title : this.name(p) + " draws a card") + discard + ".");
            } else {
                this.say((this.mine(p) ? "Your" : this.name(p) + "'s") + " hand is full: " + toDraw.title + " is lost" + discard + ".");
            }
        } else if (!discard.isEmpty()) {
            this.say((this.mine(p) ? "You" : this.name(p)) + discard.substring(5) + ".");
        }
        this.freePlay(p, toPlay);
    }

    private void resolveCart(Pick pick, int keep) {
        int p = pick.side();
        TradingCard c = pick.cards().get(keep);
        if (this.sides[p].hand.size() < HAND_MAX) {
            this.sides[p].hand.add(c);
            this.from(p, CardGamePacket.DECK, null, CardGamePacket.FX_DRAW);
            this.say(this.mine(p) ? "You keep " + c.title + " off the Endless Minecart." : this.name(p) + " keeps " + c.title + " off the Endless Minecart.");
        } else {
            this.say((this.mine(p) ? "Your" : this.name(p) + "'s") + " hand is full: " + c.title + " rolls away on the Endless Minecart.");
        }
    }

    // every way p could play this card now for free: {a, b} as canPlay takes them (a unit: its spot at the end of the
    // row; an item: the first free spot; a spell: each target it can take)
    List<int[]> options(int p, TradingCard card) {
        List<int[]> out = new ArrayList<>();
        Side s = this.sides[p];
        if (card.isUnit()) {
            if (card == TradingCard.TRAPPED_CHEST && !this.sides[1 - p].units.isEmpty()) {
                for (int b = 0; b < this.sides[1 - p].units.size(); b++) if (this.canPlay(p, card, s.units.size(), b, true)) out.add(new int[]{s.units.size(), b});
            } else if (this.canPlay(p, card, s.units.size(), -1, true)) out.add(new int[]{s.units.size(), -1});
        } else if (card.isItem()) {
            int spot = s.freeItemSlot();
            if (spot >= 0 && this.canPlay(p, card, spot, 0, true)) out.add(new int[]{spot, 0});
        } else {
            TradingCard r = this.rules(p, card);
            if (r == null) return out;
            if (CardAbilities.target(r) == CardAbilities.Target.NONE) {
                if (this.canPlay(p, card, -1, -1, true)) out.add(new int[]{-1, -1});
            } else {
                for (int a = 0; a < 2; a++) for (int b = -1; b < this.sides[a].units.size(); b++) if (this.canPlay(p, card, a, b, true)) out.add(new int[]{a, b});
            }
        }
        return out;
    }

    // a card p gets to play for free: played if it can be (a card with a target: they pick it), else to their hand
    void freePlay(int p, TradingCard card) {
        List<int[]> opts = this.options(p, card);
        if (opts.isEmpty()) {
            this.say(card.title + " can't be played now: it goes to " + (this.mine(p) ? "your" : this.name(p) + "'s") + " hand.");
            this.toHand(p, card);
            return;
        }
        TradingCard r = this.rules(p, card);
        boolean aimed = card == TradingCard.TRAPPED_CHEST ? opts.getFirst()[1] >= 0 : !card.isUnit() && !card.isItem() && CardAbilities.target(r) != CardAbilities.Target.NONE;
        if (aimed && opts.size() > 1) {
            this.ask(new Pick(p, PICK_TARGET, List.of(card)), this.mine(p) ? "Pick a target for " + card.title + " (free)." : this.name(p) + " aims " + card.title + "...");
            return;
        }
        this.put(p, card, opts.getFirst()[0], opts.getFirst()[1], true);
    }

    private void toHand(int p, TradingCard card) {
        if (this.sides[p].hand.size() < HAND_MAX) this.sides[p].hand.add(card);
        else this.say((this.mine(p) ? "Your" : this.name(p) + "'s") + " hand is full: " + card.title + " is lost.");
    }

    // A player's pick from their screen (a, b, c: see CardGameActionPacket.CHOOSE); a wrong one does nothing
    void choose(int p, int a, int b, int c) {
        Pick pick = this.picks.peek();
        if (pick == null || pick.side() != p || this.over != 0) return;
        int n = pick.cards().size();
        switch (pick.kind()) {
            case PICK_MINER -> {
                if (a < 0 || a >= n) return;
                if (n == 3 && (b < 0 || b >= 3 || b == a)) return;
                if (n == 2) b = 1 - a;
                this.picks.poll();
                this.resolveMiner(pick, a, b);
            }
            case PICK_CART -> {
                if (a < 0 || a >= n) return;
                this.picks.poll();
                this.resolveCart(pick, a);
            }
            default -> {
                TradingCard card = pick.cards().getFirst();
                // (the Trapped Chest: b is the enemy unit; it goes on the end of the row)
                int x = card == TradingCard.TRAPPED_CHEST ? this.sides[p].units.size() : a;
                if (!this.canPlay(p, card, x, b, true)) return;
                this.picks.poll();
                this.put(p, card, x, b, true);
            }
        }
    }

    // every pick p still has waiting, picked at random (their turn's over); nothing waits past a turn
    private void pickRest(int p) {
        boolean any = false;
        for (int guard = 0; guard < 40 && !this.picks.isEmpty() && this.over == 0; guard++) {
            Pick pick = this.picks.poll();
            if (!any) this.say("Out of time: picked at random.");
            any = true;
            this.autoPick(pick, false);
        }
        this.picks.clear();
    }

    // Raging Charles killed a unit: a random spell (not an Epic) into side's hand
    private String rampage(int side) {
        List<TradingCard> spells = new ArrayList<>();
        for (TradingCard c : TradingCard.values()) if (c.isSpell() && !c.isToken() && c.set() != null && c.rarity() != CardRarity.EPIC) spells.add(c);
        TradingCard got = spells.get(this.random.nextInt(spells.size()));
        if (this.sides[side].hand.size() >= HAND_MAX) return " Rampage! But " + (this.mine(side) ? "your" : this.name(side) + "'s") + " hand is full.";
        this.sides[side].hand.add(got);
        return " Rampage! " + (this.mine(side) ? "You get " + got.title : this.name(side) + " gets a spell") + ".";
    }

    // Silences a unit: its own keywords, effects, Death Knell and the effects on it (Netherite, Trample, Withered,
    // Poisoned) are gone for good; a Trapped Chest's meal is lost
    void silence(int side, int index) {
        if (index < 0 || index >= this.sides[side].units.size()) return;
        Unit u = this.sides[side].units.get(index);
        u.silenced = true;
        u.pierce = false;
        u.trample = false;
        u.withered = false;
        u.poison = 0;
        u.swallowed = null;
        this.mark(side, index, 0);
    }

    // Freezes a unit (a Piglin Brute can't be); during its own turn it stays Frozen through its next one too
    boolean freeze(int side, int index) {
        if (index < 0 || index >= this.sides[side].units.size()) return false;
        Unit u = this.sides[side].units.get(index);
        if (u.ability() == TradingCard.PIGLIN_BRUTE) return false;
        u.frozen = true;
        if (this.current == side) u.stayFrozen = true;
        this.mark(side, index, 0);
        return true;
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
            if (this.casting && u.ability() == TradingCard.CREAKING) {
                this.note += " The Creaking shrugs off the spell.";
                return;
            }
            u.hp -= amount;
            if (u.hp > 0 && CardAbilities.rage(u.ability())) u.atk++;
            this.mark(side, index, -amount);
            // Payback (Chad-Steve): the enemy hero takes it too
            if (u.ability() == TradingCard.BRAWLER) {
                this.hurt(1 - side, -1, amount);
                this.note += " Payback: " + amount + " to " + this.obj(1 - side) + "!";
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
            u.atk += CardAbilities.HOME_ATK;
            u.homed = true;
        }
        CardAbilities.auras(this, side, u);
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
        for (Unit u : this.sides[side].units) if (u.card == card && !u.small && !u.silenced) return true;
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
                this.event((this.mine(p) ? "You're" : this.name(p) + "'s") + " out of cards! Fatigue: " + s.fatigue + " damage.", -1, -1);
            } else if (s.hand.size() >= HAND_MAX) {
                TradingCard burnt = s.deck.removeLast();
                this.say((this.mine(p) ? "Your" : this.name(p) + "'s") + " hand is full: " + burnt.title + " is lost.");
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
                if (u.hp <= 0 && u.ability() == TradingCard.STEVE && !u.respawned && !u.erased) {
                    u.respawned = true;
                    u.hp = 1;
                    this.mark(side, i, u.hp);
                    caption += " Steve respawns with 1 heart!";
                    continue;
                }
                if (u.hp <= 0 && u.ability() == TradingCard.AXOLOTL && !u.respawned && !u.erased) {
                    u.respawned = true;
                    u.hp = 1;
                    this.mark(side, i, 1);
                    caption += " The Axolotl plays dead... and lives on 1 heart!";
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
                    this.deaths.add(new Death(side, i, u.card, u.small || u.erased || u.silenced, u.respawned, u.silenced ? null : u.swallowed, u.erased));
                    caption += " " + u.name() + " is knocked out!";
                }
            }
        }
        this.step(caption);
        this.atkSide = -1;
        this.atkIndex = -1;
        if (this.checkOver()) return;
        boolean wasCasting = this.casting;
        this.casting = false;
        while (!this.deaths.isEmpty() && this.over == 0) {
            Death d = this.deaths.removeFirst();
            if (!d.small) CardAbilities.died(this, d.side, d.index, d.card);
            // the Farmer: a Passive unit of his side's dying (not erased) draws a card, one for each Farmer
            if (!d.erased && d.card.isPassive() && this.over == 0) {
                for (Unit f : new ArrayList<>(this.sides[d.side].units)) {
                    if (f.ability() != TradingCard.FARMER || this.over != 0) continue;
                    this.draw(d.side, 1);
                    this.from(d.side, this.sides[d.side].units.indexOf(f), TradingCard.FARMER, CardGamePacket.FX_DRAW);
                    this.say("Harvest: the Farmer gathers what's left. " + (this.mine(d.side) ? "You draw" : this.name(d.side) + " draws") + " a card.");
                }
            }
            // a Trapped Chest breaks open: what it ate goes back to its owner (fresh, asleep; lost if their row is full)
            if (d.swallowed != null && this.over == 0) {
                int back = this.summon(1 - d.side, d.swallowed, this.sides[1 - d.side].units.size());
                if (back >= 0) {
                    this.from(1 - d.side, back, d.swallowed, CardGamePacket.FX_NONE);
                    this.event("The Trapped Chest breaks open: " + d.swallowed.title + " climbs back out!", -1, -1);
                } else {
                    this.say("The Trapped Chest breaks open, but there's no room: " + d.swallowed.title + " is lost.");
                }
            }
            // the Sculk Horror: its side's Death Knells happen twice
            if (!d.small && this.over == 0 && d.card.moveText.contains("Death Knell") && d.card != TradingCard.UNDYING_CAPTAIN && this.hasUnit(d.side, TradingCard.SCULK_HORROR)) {
                this.say("The Sculk Horror shrieks: " + d.card.title + "'s Death Knell happens again!");
                CardAbilities.died(this, d.side, Math.min(d.index, this.sides[d.side].units.size()), d.card);
            }
            int anchor = this.itemSpot(d.side, TradingCard.RESPAWN_ANCHOR);
            if (!d.small && anchor >= 0 && this.over == 0) {
                int at = this.summon(d.side, d.card, d.index);
                if (at >= 0) {
                    Unit back = this.sides[d.side].units.get(at);
                    back.hp = 1;
                    // (Steve's Respawn and the Axolotl's Play Dead stay used up)
                    back.respawned = d.respawned();
                    this.useUp(d.side, anchor);
                    this.from(d.side, -10 - anchor, TradingCard.RESPAWN_ANCHOR, CardGamePacket.FX_HEAL);
                    this.at(d.side, at);
                    this.say(back.name() + " comes back at the Respawn Anchor!");
                }
            }
        }
        this.casting = wasCasting;
    }

    // ── starting, and what the screen sends ──

    // How near Shellby or a challenger a table has to be to be theirs (an admin's table in the Card Shop)
    private static final double NPC_TABLE = 4;

    // Right-clicking a Card Table (CardTableBlock): back to the game you're in; else a table an admin put by Shellby or
    // a challenger in the Card Shop (one of them within NPC_TABLE blocks) plays them (a challenger only in ladder
    // order: CardLadder.challenge); every other table, any a player put down, is Player vs Player (sit)
    public static void table(ServerPlayer sp, BlockPos pos) {
        CardGame game = GAMES.get(sp.getUUID());
        if (game != null) {
            game.reopen(sp);
            return;
        }
        com.alexh.capitalism.friendsville.IslandNpc npc = dealerNear(sp.level(), pos);
        if (npc == null) {
            sit(sp, pos);
            return;
        }
        Challenger c = npc.role() == com.alexh.capitalism.friendsville.IslandNpc.Role.DEALER ? Challenger.SHELLBY : Challenger.valueOf(npc.role().name());
        if (c == Challenger.SHELLBY) start(sp, pos, c);
        else CardLadder.challenge(sp, c, pos);
    }

    // the nearest of Shellby and the challengers to a table (null: it's a PvP table)
    private static com.alexh.capitalism.friendsville.@org.jspecify.annotations.Nullable IslandNpc dealerNear(Level level, BlockPos pos) {
        com.alexh.capitalism.friendsville.IslandNpc best = null;
        double bestD = Double.MAX_VALUE;
        for (com.alexh.capitalism.friendsville.IslandNpc n : level.getEntitiesOfClass(com.alexh.capitalism.friendsville.IslandNpc.class,
            new net.minecraft.world.phys.AABB(pos).inflate(NPC_TABLE))) {
            var role = n.role();
            if (role == null || (role != com.alexh.capitalism.friendsville.IslandNpc.Role.DEALER && !"challenger".equals(role.mark))) continue;
            double d = n.distanceToSqr(Vec3.atCenterOf(pos));
            if (d < bestD) {
                bestD = d;
                best = n;
            }
        }
        return best;
    }

    // a game against Shellby or a challenger (CardLadder.challenge: right-clicking one, or their table)
    public static void start(ServerPlayer sp, BlockPos table, Challenger foe) {
        CardGame game = GAMES.get(sp.getUUID());
        if (game != null) {
            game.reopen(sp);
            return;
        }
        List<TradingCard> deck = deckOf(sp);
        if (deck == null) return;
        SEATS.values().removeIf(u -> u.equals(sp.getUUID()));
        game = new CardGame(sp, table, deck, foe);
        GAMES.put(sp.getUUID(), game);
        game.begin();
        game.send();
    }

    // see the game you're in again (your turn's clock starts over: the screen counts from when it opens)
    private void reopen(ServerPlayer sp) {
        if (this.current == this.sideOf(sp)) this.turnAt = System.currentTimeMillis();
        this.step(this.pvp ? "" : "Your game against " + this.foe + ", still going.");
        this.send();
    }

    // (CardLadder: right-clicking a challenger while you're in a game takes you back to it, no chat)
    public static boolean inGame(ServerPlayer sp) {
        return GAMES.containsKey(sp.getUUID());
    }

    // A table broken (CardTableBlock): whoever sat at it gets up; a game at it ends, a draw
    public static void tableGone(Level level, BlockPos pos) {
        UUID sat = SEATS.remove(new Seat(level.dimension(), pos.immutable()));
        ServerPlayer up = sat == null || level.getServer() == null ? null : level.getServer().getPlayerList().getPlayer(sat);
        if (up != null) {
            tell(up, "The card table was broken. You got up.", ChatFormatting.GRAY);
            waitScreen(up, false);
        }
        for (CardGame game : new ArrayList<>(new java.util.LinkedHashSet<>(GAMES.values()))) {
            if (game.dimension != level.dimension() || !game.table.equals(pos)) continue;
            if (game.over == 0) {
                game.finish(3, "The card table was broken. Nobody wins.");
                game.send();
            }
            game.end();
        }
    }

    // their deck: every trading card in their inventory and in the bag on their back (the Deck Box Bag), if it's a
    // legal deck (else they're told why, and null)
    private static java.util.@org.jspecify.annotations.Nullable List<TradingCard> deckOf(ServerPlayer sp) {
        List<TradingCard> deck = new ArrayList<>();
        List<ItemStack> stacks = new ArrayList<>();
        for (int i = 0; i < sp.getInventory().getContainerSize(); i++) stacks.add(sp.getInventory().getItem(i));
        if (com.alexh.capitalism.designer.Bags.worn(sp) != null) {
            net.minecraft.world.item.component.ItemContainerContents bag = com.alexh.capitalism.back.Back.peek(sp).get(net.minecraft.core.component.DataComponents.CONTAINER);
            if (bag != null) bag.nonEmptyItemCopyStream().forEach(stacks::add);
        }
        for (ItemStack stack : stacks) {
            // (a Secret Rare's art card is never played)
            if (stack.getItem() instanceof CardItems.Card card && !card.card.isArt()) {
                for (int k = 0; k < stack.getCount(); k++) deck.add(card.card);
            }
        }
        if (deck.size() < MIN_DECK) {
            sp.sendSystemMessage(Component.literal("You need at least " + MIN_DECK + " trading cards in your inventory or Deck Box Bag to play (you have " + deck.size()
                + "). Shellby sells booster packs at the Card Shop.").withStyle(ChatFormatting.YELLOW));
            return null;
        }
        Map<TradingCard, Integer> copies = new java.util.EnumMap<>(TradingCard.class);
        for (TradingCard c : deck) copies.merge(c, 1, Integer::sum);
        List<String> over = new ArrayList<>();
        for (Map.Entry<TradingCard, Integer> c : copies.entrySet()) if (c.getValue() > MAX_COPIES) over.add(c.getValue() + " " + c.getKey().title);
        if (!over.isEmpty()) {
            sp.sendSystemMessage(Component.literal("A deck can only have " + MAX_COPIES + " of the same card (numbered ones count too). You have "
                + String.join(", ", over) + ". Put the extras away in a chest first.").withStyle(ChatFormatting.YELLOW));
            return null;
        }
        if (deck.size() > MAX_DECK) {
            sp.sendSystemMessage(Component.literal("You can play with at most " + MAX_DECK + " trading cards in your inventory and Deck Box Bag (you have " + deck.size()
                + "). Put some away in a chest first.").withStyle(ChatFormatting.YELLOW));
            return null;
        }
        return deck;
    }

    // ── Player vs Player: sitting down at a table, someone joining ──

    // a PvP table someone's sat down at, waiting for an opponent: the table -> who
    private record Seat(ResourceKey<Level> dimension, BlockPos pos) {
    }

    private static final Map<Seat, UUID> SEATS = new HashMap<>();

    // Who's waiting at a table, as everyone last heard it (network/CardWaitersPacket: the card over their heads)
    private static java.util.Set<UUID> toldWaiting = java.util.Set.of();

    private static void syncWaiters(net.minecraft.server.MinecraftServer server) {
        java.util.Set<UUID> now = java.util.Set.copyOf(SEATS.values());
        if (now.equals(toldWaiting)) return;
        toldWaiting = now;
        PacketDistributor.sendToAllPlayers(new com.alexh.capitalism.network.CardWaitersPacket(List.copyOf(now)));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && !toldWaiting.isEmpty())
            PacketDistributor.sendToPlayer(sp, new com.alexh.capitalism.network.CardWaitersPacket(List.copyOf(toldWaiting)));
    }

    // the waiting screen (client/CardTableWaitScreen): open while sat at a PvP table, closed when they get up
    private static void waitScreen(ServerPlayer sp, boolean open) {
        PacketDistributor.sendToPlayer(sp, new com.alexh.capitalism.network.CardTableWaitPacket(open));
        syncWaiters(sp.level().getServer());
    }

    private static void tell(ServerPlayer sp, String line, ChatFormatting color) {
        sp.sendSystemMessage(Component.literal(line).withStyle(color));
    }

    // still at the table (alive, in its world, within reach)
    private static boolean near(ServerPlayer sp, ResourceKey<Level> dimension, BlockPos table) {
        return sp.isAlive() && sp.level().dimension() == dimension && sp.distanceToSqr(Vec3.atCenterOf(table)) <= REACH * REACH;
    }

    // The first to right-click a free PvP table sits down and waits; the next player to right-click it plays them
    private static void sit(ServerPlayer sp, BlockPos pos) {
        Seat seat = new Seat(sp.level().dimension(), pos.immutable());
        for (CardGame g : GAMES.values()) {
            if (g.pvp && g.over == 0 && g.dimension == seat.dimension() && g.table.equals(seat.pos())) {
                tell(sp, "This table's taken: " + g.names[0] + " and " + g.names[1] + " are playing. Find another table, or wait.", ChatFormatting.YELLOW);
                return;
            }
        }
        UUID waiting = SEATS.get(seat);
        if (sp.getUUID().equals(waiting)) {
            waitScreen(sp, true);
            return;
        }
        List<TradingCard> deck = deckOf(sp);
        if (deck == null) return;
        ServerPlayer other = waiting == null ? null : sp.level().getServer().getPlayerList().getPlayer(waiting);
        if (other == null || GAMES.containsKey(waiting) || !near(other, seat.dimension(), seat.pos())) {
            SEATS.values().removeIf(u -> u.equals(sp.getUUID()));
            SEATS.put(seat, sp.getUUID());
            waitScreen(sp, true);
            return;
        }
        SEATS.remove(seat);
        List<TradingCard> theirs = deckOf(other);
        if (theirs == null) {
            tell(other, sp.getName().getString() + " sat down to play you, but your deck isn't ready (see above). You got up from the table.", ChatFormatting.YELLOW);
            waitScreen(other, false);
            SEATS.values().removeIf(u -> u.equals(sp.getUUID()));
            SEATS.put(seat, sp.getUUID());
            tell(sp, other.getName().getString() + "'s deck isn't ready, so they got up. You sit down and wait for an opponent instead.", ChatFormatting.AQUA);
            waitScreen(sp, true);
            return;
        }
        SEATS.values().removeIf(u -> u.equals(sp.getUUID()));
        CardGame game = new CardGame(other, sp, pos, theirs, deck);
        GAMES.put(other.getUUID(), game);
        GAMES.put(sp.getUUID(), game);
        game.begin();
        game.send();
    }

    // A player leaves the game (Esc, walking away, logging out, dying). An NPC game just ends (the NPC takes it); a PvP
    // game goes to the other player, who's told.
    // `closed`: they closed their screen (Esc) themselves, so it isn't sent to them; anything else (walking away,
    // dying, running out of time) shows them the end on the screen they've still got open.
    private void leave(int me, String why, boolean closed) {
        ServerPlayer sp = this.players[me];
        if (this.over == 0) {
            if (sp != null && !this.gone[me]) tell(sp, "You " + why + ". " + (this.pvp ? this.names[1 - me] : this.foe) + " takes this one.", ChatFormatting.GRAY);
            boolean quiet = this.gone[me] || closed;
            this.gone[me] = quiet;
            if (this.pvp) {
                this.finish(me == 0 ? 2 : 1, this.names[me] + " " + why + ". " + this.names[1 - me] + " wins!");
                this.send();
            } else if (!quiet) {
                // (an NPC game: no ladder either way; just the end on their screen)
                this.over = 2;
                this.step("You " + why + ". " + this.foe + " takes this one.");
                this.send();
            }
        }
        this.end();
    }

    // the game's done: nobody's in it any more
    private void end() {
        for (ServerPlayer sp : this.players) if (sp != null && GAMES.get(sp.getUUID()) == this) GAMES.remove(sp.getUUID());
    }

    // which side this player's on
    private int sideOf(ServerPlayer sp) {
        return this.pvp && this.players[1] != null && this.players[1].getUUID().equals(sp.getUUID()) ? 1 : 0;
    }

    private void begin() {
        this.first = this.random.nextInt(2);
        this.sides[this.first].first = true;
        Side f = this.sides[this.first], second = this.sides[1 - this.first];
        // both start with START_HAND (and draw one at the start of every turn, the first one too); going second
        // gets +1 Nether and draws an extra card on its first turn instead (startTurn)
        for (int i = 0; i < START_HAND && !f.deck.isEmpty(); i++) f.hand.add(f.deck.removeLast());
        for (int i = 0; i < START_HAND && !second.deck.isEmpty(); i++) second.hand.add(second.deck.removeLast());
        this.coin = true;
        this.step(this.pvp ? this.names[this.first] + " goes first! " + this.names[1 - this.first] + " gets +1 Nether and an extra card on their first turn."
            : this.first == 0 ? "You go first! " + this.foe + " gets +1 Nether and an extra card on his first turn." : this.foe + " goes first! You get +1 Nether and an extra card on your first turn.");
        this.coin = false;
        this.startTurn(this.first);
        if (this.first == 1 && !this.pvp) this.shellby();
    }

    public static void act(ServerPlayer sp, CardGameActionPacket packet) {
        // (Esc on the waiting screen: up from the table; a game that's just started isn't left by it)
        if (packet.action() == CardGameActionPacket.GET_UP) {
            SEATS.values().removeIf(u -> u.equals(sp.getUUID()));
            syncWaiters(sp.level().getServer());
            return;
        }
        CardGame game = GAMES.get(sp.getUUID());
        if (game == null) return;
        int me = game.sideOf(sp);
        if (packet.action() == CardGameActionPacket.LEAVE) {
            game.leave(me, "left the card table", true);
            return;
        }
        if (game.over != 0 || game.current != me) return;
        switch (packet.action()) {
            case CardGameActionPacket.PLAY -> {
                game.timeouts[me] = 0;
                // side 1 sees the table mirrored (view): a spell's target side comes in as theirs, so flip it back
                int targetSide = packet.b();
                Side s = game.sides[me];
                boolean spell = packet.a() >= 0 && packet.a() < s.hand.size() && !s.hand.get(packet.a()).isUnit() && !s.hand.get(packet.a()).isItem();
                if (me == 1 && spell && (targetSide == 0 || targetSide == 1)) targetSide = 1 - targetSide;
                game.play(me, packet.a(), targetSide, packet.c());
            }
            case CardGameActionPacket.ATTACK -> game.attack(me, packet.a(), packet.b());
            case CardGameActionPacket.CHOOSE -> {
                game.timeouts[me] = 0;
                // (a target pick from side 1's screen: its side comes in mirrored)
                Pick pick = game.picks.peek();
                int a = packet.a();
                if (me == 1 && pick != null && pick.kind() == PICK_TARGET && (a == 0 || a == 1)) a = 1 - a;
                game.choose(me, a, packet.b(), packet.c());
            }
            case CardGameActionPacket.END_TURN -> {
                // (c = 1: the screen's clock ran out, not a click) two in a row in PvP: they've gone
                if (game.pvp && packet.c() == 1 && ++game.timeouts[me] >= MAX_TIMEOUTS) {
                    game.leave(me, "ran out of time " + MAX_TIMEOUTS + " turns in a row", false);
                    return;
                }
                if (packet.c() != 1) game.timeouts[me] = 0;
                game.endTurn(me);
                if (game.over == 0 && !game.pvp) game.shellby();
            }
            default -> {
            }
        }
        // (nothing happened: the screen still wants to hear back)
        if (game.steps.isEmpty()) game.step("");
        game.send();
        if (game.over != 0) game.end();
    }

    // ── turns ──

    private void startTurn(int p) {
        if (this.over != 0) return;
        this.current = p;
        this.turnAt = System.currentTimeMillis();
        Side s = this.sides[p];
        s.turns++;
        this.totalTurns++;
        this.playedTurn[p] = 0;
        // 2 on the first turn, then +1 a turn; going second, 3 on the first turn (then 3 again, and up with the other)
        s.maxNether = Math.min(MAX_NETHER, 1 + s.turns + (!s.first && s.turns == 1 ? this.secondNether : 0));
        s.nether = s.maxNether;
        // they wake up (unless Frozen)
        for (Unit u : s.units) {
            u.ready = !u.frozen;
            u.asleep = false;
            u.extraAttacks = 0;
        }
        // a Trapped Chest's meal: 3 of its turns in there and it's swallowed for good
        for (Unit u : s.units) {
            if (u.swallowed != null && !u.silenced && ++u.swallowTurns >= 3) {
                this.say("The Trapped Chest swallows " + u.swallowed.title + " for good!");
                u.swallowed = null;
            }
        }
        this.step(this.mine(p) ? "Your turn! " + s.nether + " Nether." : this.name(p) + "'s turn." + (this.pvp ? " " + s.nether + " Nether." : ""));
        // the turn's card, shown flying from the deck (else it'd only turn up with the next thing that happens);
        // going second, an extra one on the first turn
        int cards = 1 + (!s.first && s.turns == 1 ? this.secondDraw : 0);
        for (int c = 0; c < cards && this.over == 0; c++) {
            int before = s.hand.size();
            this.draw(p, 1);
            if (this.over == 0 && s.hand.size() > before) {
                this.from(p, CardGamePacket.DECK, null, CardGamePacket.FX_DRAW);
                this.say(this.mine(p) ? "You draw " + s.hand.getLast().title + "." : this.name(p) + " draws a card.");
            }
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
                this.event((this.mine(p) ? "Your " : this.name(p) + "'s ") + item.card.title + " breaks.", -1, -1);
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
        if (sick && this.over == 0) this.event((this.mine(p) ? "Your" : this.name(p) + "'s") + " Withered and Poisoned units take 1 damage.", -1, -1);
        // the units' start of turn
        // (a copy: one may die or be added while they go; each looked up where it is now)
        for (Unit u : new ArrayList<>(s.units)) {
            if (this.over != 0) break;
            int i = s.units.indexOf(u);
            if (i >= 0 && !u.silenced) CardAbilities.unitTurnStart(this, p, i, u.card);
        }
    }

    private void endTurn(int p) {
        // (a pick still waiting: picked at random)
        this.pickRest(p);
        if (this.over != 0) return;
        // the items' end of turn
        for (int spot = 0; spot < ITEM_SLOTS && this.over == 0; spot++) {
            Item item = this.sides[p].items[spot];
            if (item != null) CardAbilities.itemTurnEnd(this, p, spot, item.card);
        }
        // the units' end of turn (a copy: one may die or be added while they go)
        for (Unit u : new ArrayList<>(this.sides[p].units)) {
            if (this.over != 0) break;
            int i = this.sides[p].units.indexOf(u);
            if (i >= 0 && !u.silenced && (!u.small || u.card == TradingCard.LLAMA_CARAVAN)) CardAbilities.unitTurnEnd(this, p, i, u.card);
        }
        if (this.over != 0) return;
        for (Unit u : this.sides[p].units) {
            u.frozen = u.stayFrozen;
            u.stayFrozen = false;
            u.ready = false;
            u.extraAttacks = 0;
        }
        if (this.totalTurns >= TURN_LIMIT) {
            int you = this.sides[0].life, him = this.sides[1].life;
            this.finish(you > him ? 1 : you < him ? 2 : 3, "Out of turns! " + (you > him ? (this.pvp ? this.names[0] + " has more hearts and wins!" : "You have more hearts: you win!")
                : you < him ? this.name(1) + " has more hearts and wins." : "Level on hearts: a draw."));
            return;
        }
        this.startTurn(1 - p);
    }

    // ── playing a card ──

    // a: a unit's board position, an item's spot, a spell's target side; b: a spell's target index (-1 a player)
    private boolean canPlay(int p, TradingCard card, int a, int b, boolean free) {
        Side s = this.sides[p];
        if (!free && card.cost > s.nether) return false;
        // Herobrine's Shadow: played as the other side's last spell (none yet: it can't be)
        TradingCard rules = this.rules(p, card);
        if (rules == null) return false;
        if (rules == TradingCard.WARDENS_HEARTBEAT && (this.playedTurn[1 - p] < 2 || this.heartbeatTarget(p) < 0)) return false;
        if (rules == TradingCard.ENDER_SNATCH && s.units.size() >= s.slots()) return false;
        if (rules == TradingCard.BREEDING && (s.units.size() >= s.slots() || (a == p && b >= 0 && b < s.units.size() && !s.units.get(b).card.isPassive()))) return false;
        // the Trapped Chest: b is the enemy unit it eats (any one, if they have any)
        if (card == TradingCard.TRAPPED_CHEST && !this.sides[1 - p].units.isEmpty() && (b < 0 || b >= this.sides[1 - p].units.size())) return false;
        if (card.isUnit()) return s.units.size() < s.slots();
        if (card.isItem()) return a >= 0 && a < ITEM_SLOTS && s.items[a] == null;
        if (a < 0 || a > 1) return CardAbilities.target(rules) == CardAbilities.Target.NONE;
        int n = this.sides[a].units.size();
        if (b >= 0 && b < n && CardAbilities.spellProof(this.sides[a].units.get(b).ability())) return false;
        if (b >= 0 && b < n && this.sides[a].units.get(b).atk > CardAbilities.maxAttack(rules)) return false;
        return switch (CardAbilities.target(rules)) {
            case NONE -> true;
            case FRIENDLY_UNIT -> a == p && b >= 0 && b < n;
            case ENEMY_UNIT -> a != p && b >= 0 && b < n;
            case ANY_UNIT -> b >= 0 && b < n;
            case ANY -> b >= -1 && b < n;
            case ENEMY -> a != p && b >= -1 && b < n;
        };
    }

    private void play(int p, int handIndex, int a, int b) {
        Side s = this.sides[p];
        // (a pick waiting: nothing else till it's picked)
        if (this.picking() || this.over != 0) return;
        if (handIndex < 0 || handIndex >= s.hand.size()) return;
        TradingCard card = s.hand.get(handIndex);
        if (!this.canPlay(p, card, a, b, false)) return;
        s.hand.remove(handIndex);
        s.nether -= card.cost;
        this.put(p, card, a, b, false);
    }

    // a card goes into play (from the hand, paid for; or free: the Lost Miner)
    private void put(int p, TradingCard card, int a, int b, boolean free) {
        Side s = this.sides[p];
        this.playedTurn[p]++;
        this.played = card;
        this.playedSide = p;
        String who = (this.mine(p) ? "You " : this.name(p) + " ");
        String forFree = free ? " for free" : "";
        if (card.isUnit()) {
            Unit u = new Unit(card);
            u.ready = (CardAbilities.quick(card) || this.has(p, TradingCard.RAIL)) && !this.has(1 - p, TradingCard.BED);
            u.asleep = !u.ready;
            int at = Math.max(0, Math.min(a, s.units.size()));
            s.units.add(at, u);
            this.from(p, at, card, CardGamePacket.FX_NONE);
            this.step(who + (this.mine(p) ? "play " : "plays ") + card.title + forFree + (u.ready ? ". It's Quick!" : ". It's asleep this turn."));
            this.played = null;
            CardAbilities.unitPlayed(this, p, at);
            if (this.over == 0) CardAbilities.played(this, p, card, s.units.indexOf(u), card == TradingCard.TRAPPED_CHEST ? 1 - p : -1, card == TradingCard.TRAPPED_CHEST ? b : -1);
            // Sword in the Stone: a unit's "When played" happens twice while it stands
            if (this.over == 0 && card.moveText.contains("When played") && this.has(p, TradingCard.SWORD_IN_THE_STONE) && s.units.indexOf(u) >= 0) {
                this.say("Sword in the Stone: " + card.title + "'s When played happens again!");
                CardAbilities.played(this, p, card, s.units.indexOf(u), -1, -1);
            }
        } else if (card.isItem()) {
            s.items[a] = new Item(card);
            this.from(p, -10 - a, card, CardGamePacket.FX_NONE);
            this.step(who + (this.mine(p) ? "place " : "places ") + card.title + forFree + ". It lasts " + card.turns() + (card.turns() == 1 ? " turn." : " turns."));
            this.played = null;
            CardAbilities.played(this, p, card, a, -1, -1);
        } else {
            this.from(p, CardGamePacket.CAST, card, CardGamePacket.FX_NONE);
            if (a >= 0) this.at(a, b);
            // Herobrine's Shadow: it becomes the other side's last spell
            TradingCard rules = this.rules(p, card);
            this.step(who + (this.mine(p) ? "cast " : "casts ") + card.title + forFree + (rules != card ? ": it becomes " + rules.title + "!" : "."));
            this.played = null;
            this.lastSpell[p] = rules;
            this.casting = true;
            CardAbilities.played(this, p, rules, -1, a, b);
            this.casting = false;
        }
    }

    // ── attacking ──

    private void attack(int p, int attacker, int target) {
        Side s = this.sides[p];
        int e = 1 - p;
        Side enemy = this.sides[e];
        if (attacker < 0 || attacker >= s.units.size() || target < -1 || target >= enemy.units.size()) return;
        Unit a = s.units.get(attacker);
        if (this.picking() || this.over != 0) return;
        if (!a.canAttack()) return;
        // the Ghast Mother flies: only Ranged units reach her
        if (target >= 0 && CardAbilities.flying(enemy.units.get(target).ability()) && !CardAbilities.ranged(a.ability())) return;
        if (!a.pierces() && enemy.hasGuard() && (target < 0 || !CardAbilities.guard(enemy.units.get(target).ability()))) return;
        if (a.ready) a.ready = false;
        else a.extraAttacks--;
        String mine = this.mine(p) ? "Your " : this.name(p) + "'s ";
        int look = a.ability() == TradingCard.BLAZE ? CardGamePacket.FX_FIRE : a.ability() == TradingCard.STRAY ? CardGamePacket.FX_FROST
            : a.ability() == TradingCard.SNOW_GOLEM ? CardGamePacket.FX_SNOW
            : CardAbilities.ranged(a.ability()) ? CardGamePacket.FX_ARROW : CardGamePacket.FX_HIT;
        this.from(p, attacker, a.card, look);
        this.at(e, target);
        if (a.ability() == TradingCard.VAMPIRE_BAT && a.atk > 0) {
            this.heal(p, -1, a.atk);
            this.note += " Lifesteal: +" + a.atk + " hearts.";
        }
        if (target < 0) {
            this.hurt(e, -1, a.atk);
            this.event(mine + a.name() + " hits " + (this.mine(e) ? "you" : this.name(e) + "") + " for " + a.atk + "!", p, attacker);
            return;
        }
        Unit t = enemy.units.get(target);
        // the Zombified Piglin: whatever attacks it takes 2 damage first (and may not live to swing)
        if (t.ability() == TradingCard.ZOMBIFIED_PIGLIN) {
            this.hurt(p, attacker, 2);
            if (a.hp <= 0) {
                this.event(mine + a.name() + " charges the Zombified Piglin, but the horde gets it first: 2 damage!", p, attacker);
                return;
            }
            this.note += " The horde hits back first: 2 damage.";
        }
        // the Guardian's Trove: whatever attacks it loses 1 attack for good, before it hits
        String guarded = "";
        if (t.ability() == TradingCard.GUARDIANS_TROVE && a.atk > 0) {
            a.atk--;
            guarded = " The Guardian's eye glares: it loses 1 attack.";
        }
        int back = CardAbilities.ranged(a.ability()) ? 0 : t.atk;
        // (Ranged units deal the Ghast Mother double)
        this.hurt(e, target, CardAbilities.flying(t.ability()) ? a.atk * 2 : a.atk);
        if (back > 0) this.hurt(p, attacker, back);
        String extra = guarded;
        if (a.ability() == TradingCard.HUSK && t.hp > 0 && t.atk > 0) {
            t.atk--;
            extra = " It loses 1 attack.";
        }
        if ((a.ability() == TradingCard.STRAY || a.ability() == TradingCard.SNOW_GOLEM) && t.hp > 0) {
            if (t.ability() == TradingCard.PIGLIN_BRUTE) extra = " The Brute shrugs off the cold.";
            else {
                t.frozen = true;
                extra = " It's Frozen!";
            }
        }
        if ((a.ability() == TradingCard.CAVE_SPIDER || a.ability() == TradingCard.BOGGED) && t.hp > 0) {
            t.poison = Math.max(t.poison, 3);
            extra += " It's Poisoned!";
        }
        if ((a.ability() == TradingCard.WITHER_SKELETON || a.ability() == TradingCard.HAWKEYE_WITHER) && t.hp > 0 && !t.withered) {
            t.withered = true;
            extra += " It's Withered!";
        }
        // Deadly (the Old Creeper): whatever it hits dies, and so does whatever hits it up close
        if (a.ability() == TradingCard.OLD_CREEPER && t.hp > 0) {
            t.hp = 0;
            extra += " Deadly Touch: " + t.name() + " dies!";
        }
        if (t.ability() == TradingCard.OLD_CREEPER && !CardAbilities.ranged(a.ability()) && a.hp > 0) {
            a.hp = 0;
            extra += " Deadly Touch: " + a.name() + " dies!";
        }
        if ((CardAbilities.trample(a.ability()) || a.trample) && t.hp < 0) {
            int through = -t.hp;
            this.hurt(e, -1, through);
            extra += " Trample: " + through + " damage goes through to " + (this.mine(e) ? "you!" : this.name(e) + "!");
        }
        // Raging Charles: every unit he kills, a random spell
        if (a.ability() == TradingCard.RAGING_CHARLES && t.hp <= 0) extra += this.rampage(p);
        if (t.ability() == TradingCard.RAGING_CHARLES && a.hp <= 0 && t.hp > 0) extra += this.rampage(e);
        this.event(mine + a.name() + " attacks " + t.name() + "." + extra, p, attacker);
    }

    private boolean checkOver() {
        if (this.over != 0) return true;
        boolean youDead = this.sides[0].life <= 0, himDead = this.sides[1].life <= 0;
        if (youDead && himDead) this.finish(3, "Both out of hearts: a draw!");
        else if (himDead) this.finish(1, this.name(1) + "'s out of hearts. " + (this.pvp ? this.names[0] + " wins!" : "You win!"));
        else if (youDead) this.finish(2, this.pvp ? this.names[0] + "'s out of hearts. " + this.names[1] + " wins!" : "You're out of hearts. " + this.foe + " wins.");
        return this.over != 0;
    }

    private void finish(int result, String caption) {
        this.over = result;
        this.picks.clear();
        this.deaths.clear();
        this.step(caption);
        if (result == 1 && this.player != null && !this.pvp) CardLadder.won(this.player, this.challenger);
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
        return this.consider(hand, c, late, false);
    }

    // (free: the Lost Miner's card, not paid for)
    private Move consider(int hand, TradingCard c, boolean late, boolean free) {
        Side me = this.sides[1], you = this.sides[0];
        if (!free && c.cost > me.nether) return null;
        // Herobrine's Shadow: as good as your last spell is to him (paid for as the Shadow)
        if (c == TradingCard.HEROBRINES_SHADOW) {
            TradingCard r = this.rules(1, c);
            if (r == null || r == TradingCard.HEROBRINES_SHADOW) return null;
            Move m = this.consider(hand, r, late, true);
            return m == null ? null : new Move(hand, m.a(), m.b(), m.score());
        }
        if (late != (c == TradingCard.POTION_OF_SWIFTNESS)) return null;
        if (c == TradingCard.WARDENS_HEARTBEAT) {
            int i = this.heartbeatTarget(1);
            if (this.playedTurn[0] < 2 || i < 0) return null;
            Unit u = you.units.get(i);
            return new Move(hand, -1, -1, 6 + u.atk * 2 + u.card.cost);
        }
        if (c == TradingCard.PARCHED_COLOSSUS) {
            // worth it with few cards left in his hand (it shrinks by the rest)
            int left = me.hand.size() - 1, size = 13 - left;
            return me.units.size() < me.slots() && size >= 6 ? new Move(hand, me.units.size(), 0, size * 2.5) : null;
        }
        if (c == TradingCard.PLAGUE_VILLAGER) {
            if (me.units.size() >= me.slots()) return null;
            double score = 14;
            for (Unit u : you.units) if (u.atk <= 2) score += 3 + u.card.cost;
            for (Unit u : me.units) if (u.atk <= 2) score -= 3 + u.card.cost;
            return new Move(hand, me.units.size(), 0, score);
        }
        if (c == TradingCard.TRAPPED_CHEST) {
            // he eats your best unit (none to eat: hardly worth it)
            if (me.units.size() >= me.slots()) return null;
            int best = -1;
            double bestScore = -1;
            for (int i = 0; i < you.units.size(); i++) {
                Unit u = you.units.get(i);
                double score = u.atk * 2 + u.hp + u.card.cost;
                if (score > bestScore) {
                    bestScore = score;
                    best = i;
                }
            }
            return best < 0 ? new Move(hand, me.units.size(), -1, 1) : new Move(hand, me.units.size(), best, 10 + bestScore);
        }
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
                case ENDLESS_MINECART -> 5;
                case BELL -> {
                    int fighters = 0;
                    for (Unit u : me.units) if (!u.card.isPassive() || u.homed) fighters++;
                    yield fighters >= 2 ? me.units.size() * 2 : 0;
                }
                case VOLCANO -> {
                    // 6 damage to everything in all (1, 1, then 4): good when your units are small and his aren't
                    int gain = 0;
                    for (Unit u : you.units) gain += u.hp <= 6 ? 3 + u.atk : 1;
                    for (Unit u : me.units) gain -= u.hp <= 6 ? 3 + u.atk : 1;
                    yield gain >= 6 ? gain : 0;
                }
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
            case FLINT_AND_STEEL -> {
                return new Move(hand, -1, -1, you.life <= 2 ? 100 : 2.5);
            }
            case LIGHTNING_STRIKE -> {
                // the finishing blow, else the best unit it kills, else your face
                if (you.life <= 3) return new Move(hand, 0, -1, 100);
                int best = -1;
                double bestScore = 0;
                for (int i = 0; i < you.units.size(); i++) {
                    Unit u = you.units.get(i);
                    if (CardAbilities.spellProof(u.ability())) continue;
                    double score = u.hp <= 3 ? 6 + u.atk * 2 + u.card.cost : 0;
                    if (score > bestScore) {
                        bestScore = score;
                        best = i;
                    }
                }
                return best < 0 ? new Move(hand, 0, -1, 3) : new Move(hand, 0, best, bestScore);
            }
            case BREEDING -> {
                if (me.units.size() >= me.slots()) return null;
                int best = -1;
                for (int i = 0; i < me.units.size(); i++) if (me.units.get(i).card.isPassive() && (best < 0 || me.units.get(i).card.cost > me.units.get(best).card.cost)) best = i;
                return best < 0 ? null : new Move(hand, 1, best, 3 + me.units.get(best).card.cost * 1.5);
            }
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
            // on his strongest unit that can still attack this turn (and hasn't Trample already)
            case EFFICIENCY_PICKAXE -> {
                int best = -1;
                for (int i = 0; i < me.units.size(); i++) {
                    Unit u = me.units.get(i);
                    if (!u.card.isPassive() && !u.trample && u.canAttack() && (best < 0 || u.atk > me.units.get(best).atk)) best = i;
                }
                return best < 0 ? null : new Move(hand, 1, best, you.units.isEmpty() ? 3 : 5);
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
            case FALLING_DRIPSTONE, MACE_SLAM, NETHER_SILENCE -> {
                // the biggest unit of yours it can take (the Silence: the one whose abilities matter most)
                int best = -1;
                double bestScore = 0;
                for (int i = 0; i < you.units.size(); i++) {
                    Unit u = you.units.get(i);
                    if (CardAbilities.spellProof(u.ability()) || u.atk > CardAbilities.maxAttack(c)) continue;
                    if (c == TradingCard.NETHER_SILENCE && (u.silenced || u.card.moveText.isEmpty())) continue;
                    double score = c == TradingCard.NETHER_SILENCE ? u.card.cost + (CardAbilities.guard(u.card) ? 3 : 0) : u.atk * 2 + u.hp + u.card.cost;
                    if (score > bestScore) {
                        bestScore = score;
                        best = i;
                    }
                }
                return best < 0 || bestScore < 5 ? null : new Move(hand, 0, best, bestScore);
            }
            case FIREBALL -> {
                // where the 8 burning through does the most: units it kills count big
                int best = -1;
                double bestScore = 0;
                for (int t = 0; t < you.units.size(); t++) {
                    if (CardAbilities.spellProof(you.units.get(t).card)) continue;
                    List<Integer> order = new ArrayList<>();
                    for (int i = t; i < you.units.size(); i++) order.add(i);
                    for (int i = t - 1; i >= 0; i--) order.add(i);
                    int left = 8;
                    double score = 0;
                    for (int i : order) {
                        if (left <= 0) break;
                        Unit u = you.units.get(i);
                        if (u.hp <= 0) continue;
                        int dealt = Math.min(left, u.hp);
                        left -= dealt;
                        score += dealt >= u.hp ? 4 + u.atk * 2 + u.card.cost : dealt * 0.5;
                        if (u.card == TradingCard.CREAKING) break;
                    }
                    if (score > bestScore) {
                        bestScore = score;
                        best = t;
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
        boolean guard = you.hasGuard() && !a.pierces();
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
            if (CardAbilities.flying(t.ability()) && !CardAbilities.ranged(a.ability())) continue;
            boolean kills = (CardAbilities.flying(t.ability()) ? a.atk * 2 : a.atk) >= t.hp;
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
        this.steps.add(this.view(caption, 0));
        if (this.pvp) this.steps1.add(this.view(caption, 1));
        this.srcSide = this.srcIndex = this.srcCard = this.tgtSide = this.tgtIndex = -1;
        this.fx = 0;
        this.marks.clear();
    }

    // a side number as side v's player sees it (they're always the packet's side 0)
    private static int flip(int side, int v) {
        return v == 0 || side < 0 ? side : 1 - side;
    }

    // the table as side v's player sees it: their side is "you" (side 0), their hand, the other side's hidden
    private CardGamePacket.Step view(String caption, int v) {
        int[] head = new int[CardGamePacket.HEAD];
        Side you = this.sides[v], him = this.sides[1 - v];
        head[CardGamePacket.YOU_LIFE] = you.life;
        head[CardGamePacket.YOU_NETHER] = you.nether;
        head[CardGamePacket.YOU_MAX] = you.maxNether;
        head[CardGamePacket.FOE_LIFE] = him.life;
        head[CardGamePacket.FOE_NETHER] = him.nether;
        head[CardGamePacket.FOE_MAX] = him.maxNether;
        head[CardGamePacket.YOU_DECK] = you.deck.size();
        head[CardGamePacket.FOE_DECK] = him.deck.size();
        head[CardGamePacket.FOE_HAND] = him.hand.size();
        head[CardGamePacket.TURN] = flip(this.current, v);
        head[CardGamePacket.FOE] = this.challenger.ordinal();
        head[CardGamePacket.MAT] = this.mat;
        head[CardGamePacket.OVER] = v == 0 || this.over == 0 || this.over == 3 ? this.over : 3 - this.over;
        head[CardGamePacket.FIRST] = flip(this.first, v);
        head[CardGamePacket.ATK_SIDE] = flip(this.atkSide, v);
        head[CardGamePacket.ATK_INDEX] = this.atkIndex;
        head[CardGamePacket.PLAYED] = this.played == null ? -1 : this.played.ordinal();
        head[CardGamePacket.PLAYED_SIDE] = flip(this.playedSide, v);
        head[CardGamePacket.COIN] = this.coin ? 1 : 0;
        head[CardGamePacket.YOU_SLOTS] = you.slots();
        head[CardGamePacket.FOE_SLOTS] = him.slots();
        head[CardGamePacket.SRC_SIDE] = flip(this.srcSide, v);
        head[CardGamePacket.SRC_INDEX] = this.srcIndex;
        head[CardGamePacket.SRC_CARD] = this.srcCard;
        head[CardGamePacket.FX] = this.fx;
        head[CardGamePacket.TGT_SIDE] = flip(this.tgtSide, v);
        head[CardGamePacket.TGT_INDEX] = this.tgtIndex;
        head[CardGamePacket.YOU_TURNS] = you.turns;
        // the waiting pick: its cards to the one picking; the other only sees that they're picking
        Pick pick = this.picks.peek();
        head[CardGamePacket.PICK] = pick == null ? 0 : pick.side() == v ? pick.kind() : -pick.kind();
        for (int i = 0; i < 3; i++) head[CardGamePacket.PICK_A + i] = pick != null && pick.side() == v && i < pick.cards().size() ? pick.cards().get(i).ordinal() : -1;
        head[CardGamePacket.FOE_SPELL] = this.lastSpell[1 - v] == null ? -1 : this.lastSpell[1 - v].ordinal();
        head[CardGamePacket.FOE_PLAYED] = this.playedTurn[1 - v];
        int[] items = new int[ITEM_SLOTS * 4];
        for (int k = 0; k < 2; k++) {
            Side side = k == 0 ? you : him;
            for (int i = 0; i < ITEM_SLOTS; i++) {
                Item it = side.items[i];
                items[(k * ITEM_SLOTS + i) * 2] = it == null ? -1 : it.card.ordinal();
                items[(k * ITEM_SLOTS + i) * 2 + 1] = it == null ? 0 : it.turns;
            }
        }
        // marks: (side, unit, amount) triples
        int[] marks = this.marks.stream().mapToInt(Integer::intValue).toArray();
        for (int i = 0; i + 2 < marks.length; i += 3) marks[i] = flip(marks[i], v);
        return new CardGamePacket.Step(caption, head, units(you), units(him), you.hand.stream().mapToInt(Enum::ordinal).toArray(), items, marks);
    }

    private static int[] units(Side s) {
        int[] out = new int[s.units.size() * CardGamePacket.UNIT];
        for (int i = 0; i < s.units.size(); i++) {
            Unit u = s.units.get(i);
            int flags = (u.canAttack() ? CardGamePacket.READY : 0) | (u.frozen ? CardGamePacket.FROZEN : 0) | (u.small ? CardGamePacket.SMALL : 0)
                | (CardAbilities.guard(u.ability()) ? CardGamePacket.GUARD : 0) | (CardAbilities.ranged(u.ability()) ? CardGamePacket.RANGED : 0)
                | (!u.silenced && CardAbilities.quick(u.card) ? CardGamePacket.QUICK : 0) | (u.silenced ? CardGamePacket.SILENCED : 0)
                | (u.asleep && u.extraAttacks == 0 && (!u.card.isPassive() || u.homed) ? CardGamePacket.ASLEEP : 0)
                | (u.card.isPassive() && !u.homed ? CardGamePacket.PASSIVE : 0)
                | (u.poison > 0 ? CardGamePacket.POISON : 0) | (u.withered ? CardGamePacket.WITHER : 0) | (u.pierces() ? CardGamePacket.PIERCE : 0)
                | (u.swallowed != null && !u.silenced ? Math.max(1, Math.min(3, 3 - u.swallowTurns)) << CardGamePacket.SWALLOW_SHIFT : 0)
                | (CardAbilities.flying(u.ability()) ? CardGamePacket.FLYING : 0);
            int o = i * CardGamePacket.UNIT;
            out[o] = u.card.ordinal();
            out[o + 1] = u.atk;
            out[o + 2] = Math.max(0, u.hp);
            out[o + 3] = u.maxHp;
            out[o + 4] = flags;
        }
        return out;
    }

    // the steps so far to the players (each their own view; not to one who's left)
    private void send() {
        // (a very long chain: only its last MAX_SEND steps play out, so the packet stays a sensible size)
        if (this.steps.size() > MAX_SEND) this.steps.subList(0, this.steps.size() - MAX_SEND).clear();
        if (this.steps1.size() > MAX_SEND) this.steps1.subList(0, this.steps1.size() - MAX_SEND).clear();
        if (!this.steps.isEmpty() && this.players[0] != null && !this.gone[0]) {
            PacketDistributor.sendToPlayer(this.players[0], new CardGamePacket(List.copyOf(this.steps), this.pvp ? this.names[1] : ""));
        }
        if (this.pvp && !this.steps1.isEmpty() && this.players[1] != null && !this.gone[1]) {
            PacketDistributor.sendToPlayer(this.players[1], new CardGamePacket(List.copyOf(this.steps1), this.names[0]));
        }
        this.steps.clear();
        this.steps1.clear();
    }

    // Walked away from the table (or died, or left its world): out of the game. A PvP turn whose player's screen has
    // stopped answering ends on the server (the screen ends its own turn at turnSeconds; this gives it time to
    // play out the other's turn first). Someone sat at a PvP table who's walked away gets up.
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 20 != 3) return;
        // (whoever's sat waiting, sat down or got up or started a game: everyone's told, at most a second late)
        syncWaiters(event.getServer());
        if (GAMES.isEmpty() && SEATS.isEmpty()) return;
        for (CardGame game : new ArrayList<>(new java.util.LinkedHashSet<>(GAMES.values()))) {
            for (int v = 0; v < (game.pvp ? 2 : 1); v++) {
                ServerPlayer sp = event.getServer().getPlayerList().getPlayer(game.players[v].getUUID());
                if (sp == null || !near(sp, game.dimension, game.table)) {
                    String why = sp == null ? "left" : !sp.isAlive() ? "died" : sp.level().dimension() != game.dimension ? "left for another world" : "walked away from the card table";
                    game.leave(v, why, sp == null);
                    break;
                }
                // (a respawn makes a new player object: keep the live one)
                if (game.players[v] != sp) {
                    if (game.player == game.players[v]) game.player = sp;
                    game.players[v] = sp;
                }
            }
            if (game.pvp && game.over == 0 && GAMES.containsValue(game) && System.currentTimeMillis() - game.turnAt > (turnSeconds(game.sides[game.current].turns) + 25) * 1000L) {
                int late = game.current;
                if (++game.timeouts[late] >= MAX_TIMEOUTS) {
                    game.leave(late, "ran out of time " + MAX_TIMEOUTS + " turns in a row", false);
                    continue;
                }
                game.say(game.names[late] + " ran out of time.");
                game.endTurn(late);
                game.send();
                if (game.over != 0) game.end();
            }
        }
        for (Iterator<Map.Entry<Seat, UUID>> it = SEATS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Seat, UUID> e = it.next();
            ServerPlayer sp = event.getServer().getPlayerList().getPlayer(e.getValue());
            if (sp == null || !near(sp, e.getKey().dimension(), e.getKey().pos())) {
                it.remove();
                if (sp != null) {
                    tell(sp, "You got up from the card table.", ChatFormatting.GRAY);
                    waitScreen(sp, false);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        SEATS.values().removeIf(u -> u.equals(id));
        CardGame game = GAMES.get(id);
        if (game == null) return;
        game.gone[game.sideOf((ServerPlayer) event.getEntity())] = true;
        game.leave(game.sideOf((ServerPlayer) event.getEntity()), "logged out", true);
    }
}
