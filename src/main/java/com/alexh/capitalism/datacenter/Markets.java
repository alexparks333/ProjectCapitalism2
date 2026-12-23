package com.alexh.capitalism.datacenter;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.calendar.Calendar;
import com.alexh.capitalism.core.Notices;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.network.MarketSyncPacket;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;

// The markets (DataCenters.md > Markets), in the phone's E-Wallet: two ways to gamble your E-Wallet gold. Buying takes
// E-Wallet gold (market cash first, then the cores); what comes back is MARKET CASH, part of the E-Wallet (taken out
// anywhere like the rest; it isn't in any core, so a destroyed core never takes it).
//
//  - The trading day: Bitcoin trades from 6:00 am to 7:00 pm (game time); at NIGHTFALL (7:00 pm) the CLOSING BELL
//    rings: Bitcoin's close, every AI startup's night, tomorrow's pitches, and everyone holding anything gets their
//    report (in chat; told when they log in if they were away).
//
//  - BITCOIN: one price for the whole server, about 47,000 gold a coin to start, buy any amount of gold's worth (a bit
//    of a coin). It moves a step every 500 clock ticks while open (26 a day, the phone's chart), and it's RANDOM, from
//    the market's SEED (a new one each /admin markets bitcoin reset). It swings hard day to day but doesn't ride one way
//    for weeks. Each step (btcStep):
//      * a TREND, up or down, runs half a day to a day and a half (13 to 39 steps), then another: 3 times in 4 the
//        other way (a run up is followed by a sell-off, a dip by a bounce);
//      * a PULL back toward where it's been lately (its ANCHOR: the average of the last couple of days, which follows
//        it slowly), so a run that goes too far snaps back; the anchor moves, so the price can still wander far;
//      * the noise CLUSTERS (GARCH): a wild move makes the next ones wilder, calm makes calm;
//      * FAT TAILS: now and then a step is 2.5x as big;
//      * JUMPS: rare crashes (-10% to -30%), rare spikes (+8% to +28%), and very rarely a COLLAPSE (-78% to -98%).
//    All told (simulated, 3000 runs of 100 days): it moves about 20% a day on average, but a whole week only about
//    34% (it was 90% before the pull), and 1 week in 15 doubles or halves; the same way 5 days running is about the
//    longest streak; after 100 days the middle half is between 17,000 and 64,000. It can still die (a collapse).
//    At the closing bell, sometimes a news shock (an ETF, a hack, a ban...). If it ever falls under 1 gold, BITCOIN IS
//    DEAD: worth nothing, no trading, until an admin runs /admin markets bitcoin reset (back to 47,000 gold, a new
//    seed; the dead coins are gone). 1% fee each way.
//  - AI: each day there are 3 PITCHES, AI startups with silly names, each with a % OF SUCCESS. Fund one for some
//    nights (1, 3, 5, 7 or 9) at that length's one price (25, 75, 150, 250 or 500 gold), paid out at what that pitch offered for
//    that length (each pitch rolls its own pays: some good deals, some bad: newPitches). Every closing bell its % of success moves (a little, or a lot when news hits). When its nights
//    are up, it's ALL OR NOTHING: a roll against its % of success: it made it (paid out into market cash) or it went
//    bust (the gold's gone). Up to 10 at once.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class Markets {

    public static final long OPEN_FROM = 0, CLOSE_AT = 13000;   // 6:00 am to 7:00 pm
    public static final int STEP_TICKS = 500;
    public static final double START_PRICE = 47000.0;             // gold a Bitcoin
    public static final double DEAD_BELOW = 1.0;                  // gold: under this Bitcoin is dead
    public static final double FEE = 0.01;
    public static final long MAX_BTC_GOLD = 5000;                 // the most gold's worth of Bitcoin anyone can hold
    public static final int MAX_RUNS = 10;
    public static final int[] RUN_NIGHTS = {1, 3, 5, 7, 9};
    public static final int PITCHES = 3;

    // the noise: about 3% a step when calm (GARCH(1,1): variance = OMEGA + ALPHA * last move^2 + BETA * variance)
    private static final double BASE_VAR = 0.03 * 0.03, ALPHA = 0.10, BETA = 0.86, OMEGA = BASE_VAR * (1 - ALPHA - BETA);
    private static final double MAX_VAR = 0.12 * 0.12;
    // the trends' push a step, and how often the next one turns the other way
    private static final double TREND_MIN = 0.005, TREND_MAX = 0.010, TREND_FLIP = 0.75;
    // the pull back toward the anchor a step, and how fast the anchor follows the price (about 2 days to catch up)
    private static final double PULL = 0.05, ANCHOR_FOLLOW = 1 / 52.0;
    private static final long GOLDEN = 0x9E3779B97F4A7C15L;

    private static final RandomSource RANDOM = RandomSource.create();

    private Markets() {
    }

    // ── what's saved ──

    // an AI startup someone funded: its name, what they put in (nuggets), its % of success now (0 to 1), the multiplier
    // it pays if it makes it, how long and how many nights left, its last night's news and how its odds moved
    public record Run(UUID owner, String name, long stake, double chance, double mult, int nights, int left, String news, double moved) {
        static final Codec<Run> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            UUIDUtil.CODEC.fieldOf("owner").forGetter(Run::owner),
            Codec.STRING.fieldOf("name").forGetter(Run::name),
            Codec.LONG.fieldOf("stake").forGetter(Run::stake),
            Codec.DOUBLE.fieldOf("chance").forGetter(Run::chance),
            Codec.DOUBLE.fieldOf("mult").forGetter(Run::mult),
            Codec.INT.fieldOf("nights").forGetter(Run::nights),
            Codec.INT.fieldOf("left").forGetter(Run::left),
            Codec.STRING.fieldOf("news").forGetter(Run::news),
            Codec.DOUBLE.fieldOf("moved").forGetter(Run::moved)
        ).apply(inst, Run::new));
    }

    // a startup looking for money today
    public record Pitch(String name, String tagline, double chance, List<Double> mults) {
        static final Codec<Pitch> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Codec.STRING.fieldOf("name").forGetter(Pitch::name),
            Codec.STRING.fieldOf("tagline").forGetter(Pitch::tagline),
            Codec.DOUBLE.fieldOf("chance").forGetter(Pitch::chance),
            Codec.DOUBLE.listOf().optionalFieldOf("mults", List.of()).forGetter(Pitch::mults)
        ).apply(inst, Pitch::new));

        // what it pays if it makes it, funded for this many nights
        public double mult(int nights) {
            int i = index(nights);
            return i < 0 || i >= this.mults.size() ? 1.1 : this.mults.get(i);
        }
    }

    private record Btc(double price, double open, List<Double> today, int step, long day, long closedDay,
                       long seed, long n, double variance, double trend, int trendLeft, String news, double anchor) {
        static final Codec<Btc> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Codec.DOUBLE.fieldOf("price").forGetter(Btc::price),
            Codec.DOUBLE.fieldOf("open").forGetter(Btc::open),
            Codec.DOUBLE.listOf().fieldOf("today").forGetter(Btc::today),
            Codec.INT.fieldOf("step").forGetter(Btc::step),
            Codec.LONG.fieldOf("day").forGetter(Btc::day),
            Codec.LONG.fieldOf("closed_day").forGetter(Btc::closedDay),
            Codec.LONG.fieldOf("seed").forGetter(Btc::seed),
            Codec.LONG.fieldOf("n").forGetter(Btc::n),
            Codec.DOUBLE.fieldOf("variance").forGetter(Btc::variance),
            Codec.DOUBLE.fieldOf("trend").forGetter(Btc::trend),
            Codec.INT.fieldOf("trend_left").forGetter(Btc::trendLeft),
            Codec.STRING.fieldOf("news").forGetter(Btc::news),
            // (older worlds: none, so it starts at today's price)
            Codec.DOUBLE.optionalFieldOf("anchor", Double.NaN).forGetter(Btc::anchor)
        ).apply(inst, Btc::new));
    }

    public static final class Data extends SavedData {
        private static final Codec<Data> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Btc.CODEC.fieldOf("bitcoin").forGetter(Data::btc),
            Pitch.CODEC.listOf().fieldOf("pitches").forGetter(d -> new ArrayList<>(d.pitches)),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.DOUBLE).fieldOf("coins").forGetter(d -> new HashMap<>(d.coins)),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG).fieldOf("cost").forGetter(d -> new HashMap<>(d.cost)),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG).fieldOf("cash").forGetter(d -> new HashMap<>(d.cash)),
            Run.CODEC.listOf().fieldOf("runs").forGetter(d -> new ArrayList<>(d.runs)),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.STRING).fieldOf("reports").forGetter(d -> new HashMap<>(d.reports))
        ).apply(inst, Data::new));

        public static final SavedDataType<Data> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Capitalism.MODID, "markets"), Data::new, CODEC);

        public double price = START_PRICE;
        public double open = START_PRICE;
        public final List<Double> today = new ArrayList<>(List.of(START_PRICE));
        int step;
        long day = Long.MIN_VALUE;
        long closedDay = Long.MIN_VALUE;
        // the market's seed, and how many random draws it's made (each draw: its own generator from these two)
        public long seed = RANDOM.nextLong();
        long n;
        double variance = BASE_VAR;
        double trend;
        // where it's been lately (the log of the price, averaged slowly): btcStep pulls toward it
        double anchor = Math.log(START_PRICE);
        int trendLeft;
        public String btcNews = "Bitcoin is trading. Buy any time the market's open.";
        public final List<Pitch> pitches = new ArrayList<>();
        // Bitcoin held, and what was paid for it (nuggets, for the gain or loss)
        final Map<UUID, Double> coins = new HashMap<>();
        final Map<UUID, Long> cost = new HashMap<>();
        // market cash: what sales and startups that made it paid (nuggets), part of the E-Wallet
        final Map<UUID, Long> cash = new HashMap<>();
        final List<Run> runs = new ArrayList<>();
        // the closing bell's report for each player who was away when it rang
        final Map<UUID, String> reports = new HashMap<>();

        public Data() {
        }

        private Data(Btc b, List<Pitch> pitches, Map<UUID, Double> coins, Map<UUID, Long> cost, Map<UUID, Long> cash, List<Run> runs, Map<UUID, String> reports) {
            this.price = b.price();
            this.open = b.open();
            this.today.clear();
            this.today.addAll(b.today());
            if (this.today.isEmpty()) this.today.add(this.price);
            this.step = b.step();
            this.day = b.day();
            this.closedDay = b.closedDay();
            this.seed = b.seed();
            this.n = b.n();
            this.variance = b.variance();
            this.trend = b.trend();
            this.trendLeft = b.trendLeft();
            this.anchor = Double.isNaN(b.anchor()) ? Math.log(Math.max(1, this.price)) : b.anchor();
            this.btcNews = b.news();
            this.pitches.addAll(pitches);
            this.coins.putAll(coins);
            this.cost.putAll(cost);
            this.cash.putAll(cash);
            this.runs.addAll(runs);
            this.reports.putAll(reports);
        }

        private Btc btc() {
            return new Btc(this.price, this.open, List.copyOf(this.today), this.step, this.day, this.closedDay,
                this.seed, this.n, this.variance, this.trend, this.trendLeft, this.btcNews, this.anchor);
        }

        // the next random draw from the market's seed
        SplittableRandom rng() {
            return new SplittableRandom(this.seed + (this.n++) * GOLDEN);
        }

        public boolean dead() {
            return this.price <= 0;
        }

        public double coins(UUID id) {
            return this.coins.getOrDefault(id, 0.0);
        }

        public long cost(UUID id) {
            return this.cost.getOrDefault(id, 0L);
        }

        public long cash(UUID id) {
            return this.cash.getOrDefault(id, 0L);
        }

        public List<Run> runs(UUID id) {
            return this.runs.stream().filter(r -> r.owner().equals(id)).toList();
        }

        void addCash(UUID id, long nuggets) {
            if (nuggets <= 0) return;
            this.cash.merge(id, nuggets, Long::sum);
            this.setDirty();
        }

        // who has market cash waiting for room in their data centers (DataCenters.settle)
        public java.util.Set<UUID> waiting() {
            return java.util.Set.copyOf(this.cash.keySet());
        }

        // takes up to `nuggets` of their market cash; how much it took
        long takeCash(UUID id, long nuggets) {
            long have = this.cash(id);
            long took = Math.min(have, Math.max(0, nuggets));
            if (took <= 0) return 0;
            if (have - took > 0) this.cash.put(id, have - took);
            else this.cash.remove(id);
            this.setDirty();
            return took;
        }

        // everything they have in the markets, in nuggets: cash, Bitcoin at today's price, startups at what was put in
        public long worth(UUID id) {
            double total = this.cash(id) + this.coins(id) * Math.max(0, this.price) * GoldMoney.INGOT;
            for (Run r : this.runs) if (r.owner().equals(id)) total += r.stake();
            return (long) Math.floor(total);
        }

        public Set<UUID> owners() {
            Set<UUID> ids = new HashSet<>(this.coins.keySet());
            ids.addAll(this.cash.keySet());
            for (Run r : this.runs) ids.add(r.owner());
            return ids;
        }
    }

    public static Data data(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(Data.TYPE);
    }

    // ── the trading day ──

    static long timeOfDay(ServerLevel level) {
        return Math.floorMod(Calendar.clock(level), Calendar.DAY_TICKS);
    }

    public static boolean isOpen(ServerLevel overworld) {
        long t = timeOfDay(overworld);
        return t >= OPEN_FROM && t < CLOSE_AT;
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 11) return;
        update(server);
    }

    // Once a second: Bitcoin's steps through the day, and the closing bell at nightfall (or, if the night was slept
    // through or skipped, as soon as it's noticed)
    public static void update(MinecraftServer server) {
        ServerLevel level = server.overworld();
        Data d = data(server);
        if (d.pitches.isEmpty() || d.pitches.stream().anyMatch(p -> p.mults().size() != RUN_NIGHTS.length)) {
            newPitches(d);
            d.setDirty();
        }
        long today = Calendar.date(level).index();
        long t = timeOfDay(level);
        long closeDue = t >= CLOSE_AT ? today : today - 1;
        if (d.closedDay == Long.MIN_VALUE) {
            // a new world: nothing to close yet
            d.closedDay = closeDue;
            d.day = today;
            d.setDirty();
        }
        if (d.closedDay < closeDue) closingBell(server, d);
        d.closedDay = Math.max(d.closedDay, closeDue);
        if (t >= CLOSE_AT) return;
        // a new trading day
        if (d.day != today) {
            d.day = today;
            d.open = d.price;
            d.today.clear();
            d.today.add(d.price);
            d.step = 0;
            d.setDirty();
        }
        int step = (int) (t / STEP_TICKS);
        // (time skipped ahead: catch up, but not a whole day's worth of steps at once)
        int moves = Math.min(step - d.step, 6);
        if (step > d.step) {
            for (int i = 0; i < moves; i++) {
                btcStep(d);
                d.today.add(d.price);
            }
            d.step = step;
            while (d.today.size() > 40) d.today.remove(0);
            d.setDirty();
        }
    }

    // One of Bitcoin's steps, from the seed: the trend it's in, the pull back toward its anchor, clustered noise with
    // fat tails, now and then a jump. Short swings both ways, no riding one way for weeks (simulated: see the top).
    static void btcStep(Data d) {
        if (d.dead()) return;
        SplittableRandom r = d.rng();
        // a new trend when the last one runs out: half a day to a day and a half, 3 times in 4 the other way
        if (d.trendLeft <= 0) {
            double size = TREND_MIN + (TREND_MAX - TREND_MIN) * r.nextDouble();
            boolean up = d.trend == 0 ? r.nextBoolean() : r.nextDouble() < TREND_FLIP ? d.trend < 0 : d.trend > 0;
            d.trend = up ? size : -size * 1.05;
            d.trendLeft = 13 + r.nextInt(27);
        }
        d.trendLeft--;
        double shock = r.nextGaussian();
        if (r.nextDouble() < 0.06) shock *= 2.5;   // fat tails
        double move = d.trend + Math.sqrt(d.variance) * shock - PULL * (Math.log(d.price) - d.anchor);
        double jump = r.nextDouble();
        if (jump < 0.00003) move -= 1.5 + 2.4 * r.nextDouble();          // a collapse: -78% to -98%
        else if (jump < 0.00153) move -= 0.10 + 0.25 * r.nextDouble();   // a crash: -10% to -30%
        else if (jump < 0.00333) move += 0.08 + 0.17 * r.nextDouble();   // a spike: +8% to +28%
        d.variance = Math.min(MAX_VAR, OMEGA + ALPHA * Math.min(move * move, 0.05) + BETA * d.variance);
        setPrice(d, d.price * Math.exp(move));
        if (!d.dead()) d.anchor += (Math.log(d.price) - d.anchor) * ANCHOR_FOLLOW;
    }

    // (the price can't go past a billion; under DEAD_BELOW it's dead: 0)
    static void setPrice(Data d, double price) {
        d.price = price < DEAD_BELOW ? 0 : Math.min(1e9, price);
        if (d.dead()) d.btcNews = "BITCOIN IS DEAD. It's worth nothing now.";
    }

    // (PhotoShoot, tests) one of Bitcoin's steps, now
    public static void stepForPhoto(Data d) {
        btcStep(d);
        d.today.add(d.price);
        d.setDirty();
    }

    // Bitcoin back to START_PRICE with a new seed (or the one given); coins held while it was dead are gone
    public static void resetBitcoin(Data d, long seed) {
        if (d.dead()) {
            d.coins.clear();
            d.cost.clear();
        }
        d.seed = seed;
        d.n = 0;
        d.variance = BASE_VAR;
        d.trend = 0;
        d.trendLeft = 0;
        d.anchor = Math.log(START_PRICE);
        d.price = START_PRICE;
        d.open = START_PRICE;
        d.today.clear();
        d.today.add(START_PRICE);
        d.btcNews = "Bitcoin is back! A brand new start at " + priceText(START_PRICE) + ".";
        d.setDirty();
    }

    // ── AI pitches ──

    private record Startup(String name, String tagline) {
    }

    private static final List<Startup> STARTUPS = List.of(
        new Startup("ChatGPA", "Does your homework (badly)"),
        new Startup("Deep Fried Mind", "Neural nets, extra crispy"),
        new Startup("HallucinAItion", "Confidently wrong, at scale"),
        new Startup("Prompt & Circumstance", "Royal-grade prompts"),
        new Startup("Neural Nuggets", "Counts your gold nuggets"),
        new Startup("Overfit Labs", "Perfect on yesterday's data"),
        new Startup("Gradient Dissent", "An AI that argues back"),
        new Startup("Skynet Junior", "Totally friendly. Probably."),
        new Startup("Llama Drama", "A chatbot with feelings"),
        new Startup("TensorFlower", "Waters your crops for you"),
        new Startup("Al Gorithm & Sons", "Family business since Tuesday"),
        new Startup("CopyPilot", "Writes your code. Or someone's."),
        new Startup("BlockChainsaw", "AI + blockchain + chainsaws"),
        new Startup("Brainy McBrainface", "Named by the internet"),
        new Startup("Synergy.ai", "Nobody knows what it does"),
        new Startup("Clippy Reborn", "Looks like you're investing!"),
        new Startup("GPTea", "A kettle you can talk to"),
        new Startup("Cloud Nein", "Servers in the sky, mostly"),
        new Startup("Artificial Unintelligence", "Low bar, cleared"),
        new Startup("DeepFake Bakery", "Cakes that aren't there"),
        new Startup("Moo-chine Learning", "AI for cows"),
        new Startup("RoboAdvisor 3000", "Money tips from a toaster"),
        new Startup("Six Finger Studio", "AI art, extra fingers free"),
        new Startup("MineMind", "Only thinks in blocks"),
        new Startup("Creeper Detector", "Hisses before they do"),
        new Startup("Smart Fridge Pro", "Judges your snacks"),
        new Startup("Vibe Coder", "Ships it. Never tests it."),
        new Startup("Quantum Toaster", "Burns toast in 2 places"),
        new Startup("Big Data Small Brain", "All the data, no idea"),
        new Startup("Nuggetron", "Nuggets in, more out (maybe)"),
        new Startup("Bot-tom Line", "Accountants that round up"),
        new Startup("Hype Machine", "It's literally just hype"),
        new Startup("Ctrl+Alt+Elite", "Hackers, but legal-ish"),
        new Startup("Autocorrupt", "Turns typos into new typos"),
        new Startup("Sentient Spreadsheet", "It knows what's in B4"),
        new Startup("Ender Analytics", "Stares back at your data"),
        new Startup("Villager GPT", "Hmm. Hrmm. Hmmm."),
        new Startup("Pickaxe Pilot", "Mines while you sleep"));

    // Tomorrow's (or today's, for a new world) three pitches: three different startups, 25% to 80% to make it, and for
    // each length its own pay, rolled at random (Pitch.mults): fair for its odds give or take a lot (x0.65 to x1.35
    // of the length's usual), so some pitches are good deals and some aren't: you have to judge
    static void newPitches(Data d) {
        SplittableRandom r = d.rng();
        d.pitches.clear();
        List<Integer> left = new ArrayList<>();
        for (int i = 0; i < STARTUPS.size(); i++) left.add(i);
        for (int i = 0; i < PITCHES; i++) {
            Startup s = STARTUPS.get(left.remove(r.nextInt(left.size())));
            double chance = 0.25 + 0.55 * r.nextDouble();
            double deal = 0.8 + 0.42 * r.nextDouble();   // this startup's deals: bad to great (x0.8 to x1.22 of fair)
            List<Double> mults = new ArrayList<>();
            for (int n : RUN_NIGHTS) {
                double m = EDGE[index(n)] * deal * (0.92 + 0.16 * r.nextDouble()) / chance;
                mults.add(Math.max(1.1, Math.min(30.0, Math.round(m * 10) / 10.0)));
            }
            d.pitches.add(new Pitch(s.name(), s.tagline(), chance, mults));
        }
    }

    // each length's usual pay, times 1 / the % of success: about fair, a bit under for 1 night, a bit over for 9 (at 50%:
    // 1 night about x1.4 to x2.5, 9 nights about x1.6 to x2.9): a broad spread, some bad, some okay, some great: judge them
    private static final double[] EDGE = {0.95, 1.0, 1.04, 1.07, 1.1};
    // what a startup costs: one price for each length, no more, no less
    private static final long[] STAKE_GOLD = {25, 75, 150, 250, 500};

    // the place of a length (1, 3, 5, 7, 9 nights) in RUN_NIGHTS; -1 if it isn't one
    public static int index(int nights) {
        for (int i = 0; i < RUN_NIGHTS.length; i++) if (RUN_NIGHTS[i] == nights) return i;
        return -1;
    }

    public static long stakeGold(int nights) {
        int i = index(nights);
        return i < 0 ? 0 : STAKE_GOLD[i];
    }


    private static final String[] GOOD = {
        "Raised money from a guy named Chad.", "The demo didn't crash this time!", "A billionaire called it the future.",
        "Its chatbot passed a cooking exam.", "Signed a deal with a village.", "Pivoted to blockchain. Investors cheer.",
        "The model learned to count to ten.", "Went viral for the wrong reasons. Still counts."};
    private static final String[] BAD = {
        "Its chatbot told a customer to eat glue.", "The CEO is now a hologram.", "The model hallucinated a whole country.",
        "The servers caught fire. Again.", "Turns out 'the AI' was 400 interns.", "The AI unionized.",
        "A creeper got into the server room.", "The founder sold it all for a yacht."};
    private static final String[] MEH = {
        "Still training...", "Burning cash on graphics cards.", "Hired a Chief Vibes Officer.", "Rebranded. Same thing.",
        "Had a meeting about meetings."};

    // ── the closing bell (nightfall) ──

    private record Shock(String news, double change) {
    }

    private static final List<Shock> BTC_SHOCKS = List.of(
        new Shock("Bitcoin ETF approved! Everyone wants in.", 0.25),
        new Shock("A big company puts its savings in Bitcoin.", 0.15),
        new Shock("The halving hits: fewer new coins, more demand.", 0.20),
        new Shock("A billionaire tweets a rocket emoji.", 0.10),
        new Shock("A huge exchange gets hacked. Panic selling.", -0.25),
        new Shock("A country bans Bitcoin mining.", -0.20),
        new Shock("A whale dumps everything at once.", -0.15),
        new Shock("A big exchange goes bankrupt overnight.", -0.40),
        new Shock("A billionaire tweets a dog picture. Nobody knows why it matters.", -0.10));

    public static void closingBell(MinecraftServer server, Data d) {
        // Bitcoin: the day's close, sometimes with a shock
        if (!d.dead()) {
            SplittableRandom r = d.rng();
            if (r.nextDouble() < 0.08) {
                Shock s = BTC_SHOCKS.get(r.nextInt(BTC_SHOCKS.size()));
                d.btcNews = s.news();
                setPrice(d, d.price * (1 + s.change()));
                d.today.add(d.price);
            } else {
                double change = d.price / d.open - 1;
                d.btcNews = change >= 0.15 ? "Bitcoin to the moon! A huge green day."
                    : change >= 0.04 ? "A good day for Bitcoin."
                    : change > -0.04 ? "Bitcoin drifts sideways. Traders yawn."
                    : change > -0.15 ? "A rough day for Bitcoin."
                    : "Bitcoin bleeds: a brutal red day.";
            }
        }
        double btcChange = d.open > 0 ? d.price / d.open - 1 : -1;

        // AI: every startup's night: its odds move; the ones whose nights are up make it or go bust
        List<Run> next = new ArrayList<>();
        List<Run> made = new ArrayList<>(), bust = new ArrayList<>();
        for (Run run : d.runs) {
            double moved = 0.07 * RANDOM.nextGaussian();
            String news;
            double event = RANDOM.nextDouble();
            if (event < 0.08) {
                moved += 0.10 + 0.15 * RANDOM.nextDouble();
                news = GOOD[RANDOM.nextInt(GOOD.length)];
            } else if (event < 0.16) {
                moved -= 0.10 + 0.15 * RANDOM.nextDouble();
                news = BAD[RANDOM.nextInt(BAD.length)];
            } else {
                news = moved > 0.06 ? GOOD[RANDOM.nextInt(GOOD.length)] : moved < -0.06 ? BAD[RANDOM.nextInt(BAD.length)] : MEH[RANDOM.nextInt(MEH.length)];
            }
            double chance = Math.max(0.02, Math.min(0.98, run.chance() + moved));
            Run after = new Run(run.owner(), run.name(), run.stake(), chance, run.mult(), run.nights(), run.left() - 1, news, chance - run.chance());
            if (after.left() > 0) next.add(after);
            else if (RANDOM.nextDouble() < chance) made.add(after);
            else bust.add(after);
        }
        d.runs.clear();
        d.runs.addAll(next);
        for (Run r : made) d.addCash(r.owner(), payout(r));
        for (Run r : made) DataCenters.settle(server, r.owner());
        newPitches(d);
        d.setDirty();

        // tell everyone: the headline to all, the numbers to whoever holds something
        MutableComponent bell = Component.literal("[Markets] ").withStyle(ChatFormatting.AQUA)
            .append(Component.literal("Closing bell! ").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
        if (d.dead()) bell.append(Component.literal("Bitcoin is DEAD.").withStyle(ChatFormatting.RED));
        else bell.append(Component.literal("Bitcoin " + priceText(d.price) + " ").withStyle(ChatFormatting.GOLD))
            .append(Component.literal(percentText(btcChange)).withStyle(btcChange >= 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
        Notices.broadcast(server, Notices.Kind.MARKETS, bell, false);
        Notices.broadcast(server, Notices.Kind.MARKETS, Component.literal("  " + d.btcNews).withStyle(ChatFormatting.GRAY), false);

        Set<UUID> holders = d.owners();
        for (Run r : bust) holders.add(r.owner());
        for (UUID id : holders) {
            List<String> lines = new ArrayList<>();
            double coins = d.coins(id);
            if (coins > 0) {
                long worth = (long) (coins * d.price * GoldMoney.INGOT);
                long dayGain = (long) (coins * (d.price - d.open) * GoldMoney.INGOT);
                lines.add("Your Bitcoin: " + nuggetsText(worth) + " (" + signed(dayGain) + " today)");
            }
            for (Run r : made) if (r.owner().equals(id)) lines.add(r.name() + " MADE IT! Paid " + nuggetsText(payout(r)) + " (x" + multText(r.mult()) + ")");
            for (Run r : bust) if (r.owner().equals(id)) lines.add(r.name() + " went bust. Your " + nuggetsText(r.stake()) + " is gone");
            int running = 0;
            for (Run r : next) if (r.owner().equals(id)) running++;
            if (running > 0) lines.add(running + (running == 1 ? " startup" : " startups") + " still running");
            if (lines.isEmpty()) continue;
            String report = String.join(". ", lines) + ".";
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                player.sendSystemMessage(DataCenters.tag().append(Component.literal(report).withStyle(ChatFormatting.WHITE)));
                sync(player);
            } else {
                d.reports.merge(id, report, (a, b) -> a + " " + b);
            }
        }
        d.setDirty();
    }

    static long payout(Run r) {
        return (long) Math.floor(r.stake() * r.mult());
    }

    // ── text ──

    // gold with a decimal: "47,213.9 g"
    public static String priceText(double gold) {
        return String.format(Locale.ROOT, "%,.1f g", gold);
    }

    public static String nuggetsText(long nuggets) {
        return priceText(nuggets / (double) GoldMoney.INGOT);
    }

    static String signed(long nuggets) {
        return (nuggets >= 0 ? "+" : "-") + nuggetsText(Math.abs(nuggets));
    }

    public static String percentText(double change) {
        return String.format(Locale.ROOT, "%+.1f%%", change * 100);
    }

    public static String multText(double mult) {
        return String.format(Locale.ROOT, "%.1f", mult);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Data d = data(player.level().getServer());
        String report = d.reports.remove(player.getUUID());
        if (report == null) return;
        d.setDirty();
        player.sendSystemMessage(DataCenters.tag().append(Component.literal("While you were away, the closing bell rang. " + report).withStyle(ChatFormatting.WHITE)));
    }

    // ── trading (the phone: Phone.BTC_BUY / BTC_SELL / AI_FUND) ──

    // E-Wallet gold they can spend in the markets (not what's frozen)
    public static long spendable(ServerPlayer player) {
        return DataCenters.available(player);
    }

    private static void say(ServerPlayer player, String text, ChatFormatting color) {
        player.sendSystemMessage(DataCenters.tag().append(Component.literal(text).withStyle(color)));
    }

    private static boolean canTrade(ServerPlayer player, Data d) {
        if (d.dead()) {
            say(player, "Bitcoin is dead. Nothing to trade until an admin brings it back.", ChatFormatting.RED);
            return false;
        }
        if (!isOpen(player.level().getServer().overworld())) {
            say(player, "The market's closed for the night. It opens at 6:00 am.", ChatFormatting.RED);
            return false;
        }
        return true;
    }

    // Buys Bitcoin with `nuggets` of E-Wallet gold (open market only); the nuggets it spent
    public static long buyBitcoin(ServerPlayer player, long nuggets) {
        Data d = data(player.level().getServer());
        if (!canTrade(player, d)) return 0;
        long room = MAX_BTC_GOLD * GoldMoney.INGOT - (long) (d.coins(player.getUUID()) * d.price * GoldMoney.INGOT);
        long amount = Math.min(nuggets, Math.min(room, spendable(player)));
        if (amount <= 0) {
            say(player, room <= 0 ? "That's as much Bitcoin as anyone can hold (" + MAX_BTC_GOLD + " gold's worth)."
                : "Not enough in your E-Wallet. Put gold in at a Data Center Core.", ChatFormatting.RED);
            return 0;
        }
        DataCenters.spend(player, amount);
        double coins = amount * (1 - FEE) / GoldMoney.INGOT / d.price;
        d.coins.merge(player.getUUID(), coins, Double::sum);
        d.cost.merge(player.getUUID(), amount, Long::sum);
        d.setDirty();
        say(player, String.format(Locale.ROOT, "Bought %.6f Bitcoin for %s at %s.", coins, nuggetsText(amount), priceText(d.price)), ChatFormatting.GREEN);
        player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.6F);
        return amount;
    }

    // Sells `fraction` (0 to 1) of their Bitcoin into market cash; the nuggets it paid
    public static long sellBitcoin(ServerPlayer player, double fraction) {
        Data d = data(player.level().getServer());
        if (!canTrade(player, d)) return 0;
        UUID id = player.getUUID();
        double have = d.coins(id);
        fraction = Math.max(0, Math.min(1, fraction));
        if (have <= 0 || fraction <= 0) {
            say(player, "You don't have any Bitcoin to sell.", ChatFormatting.RED);
            return 0;
        }
        double sold = fraction >= 0.999 ? have : have * fraction;
        long paid = (long) Math.floor(sold * d.price * GoldMoney.INGOT * (1 - FEE));
        long costSold = Math.round(d.cost(id) * (sold / have));
        if (have - sold < 1e-9) {
            d.coins.remove(id);
            d.cost.remove(id);
        } else {
            d.coins.put(id, have - sold);
            d.cost.put(id, Math.max(0, d.cost(id) - costSold));
        }
        d.addCash(id, paid);
        d.setDirty();
        DataCenters.settle(player.level().getServer(), id);
        long gain = paid - costSold;
        long waits = d.cash(id);
        say(player, String.format(Locale.ROOT, "Sold %.6f Bitcoin for %s (%s). It's in your E-Wallet.", sold, nuggetsText(paid), signed(gain))
                + (waits > 0 ? " " + nuggetsText(waits) + " of it is waiting for room in your data centers." : ""),
            gain >= 0 ? ChatFormatting.GREEN : ChatFormatting.GOLD);
        player.level().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.2F);
        return paid;
    }

    // Funds today's pitch `name` for `nights` nights (1, 3, 5, 7 or 9), at that length's price (stakeGold); whether it did
    public static boolean fundStartup(ServerPlayer player, String name, int nights) {
        Data d = data(player.level().getServer());
        UUID id = player.getUUID();
        if (index(nights) < 0) return false;
        Pitch pitch = d.pitches.stream().filter(p -> p.name().equals(name)).findFirst().orElse(null);
        if (pitch == null) {
            say(player, "That startup isn't pitching any more. Look at today's pitches.", ChatFormatting.RED);
            return false;
        }
        if (d.runs(id).size() >= MAX_RUNS) {
            say(player, "You already have " + MAX_RUNS + " startups. Wait for one to finish.", ChatFormatting.RED);
            return false;
        }
        long nuggets = GoldMoney.fromGold(stakeGold(nights));
        if (spendable(player) < nuggets) {
            say(player, "Not enough in your E-Wallet. Put gold in at a Data Center Core.", ChatFormatting.RED);
            return false;
        }
        DataCenters.spend(player, nuggets);
        double mult = pitch.mult(nights);
        d.runs.add(new Run(id, pitch.name(), nuggets, pitch.chance(), mult, nights, nights, "Just funded!", 0));
        d.setDirty();
        say(player, "Funded " + pitch.name() + " with " + nuggetsText(nuggets) + " for " + nights + (nights == 1 ? " night" : " nights")
            + ". " + Math.round(pitch.chance() * 100) + "% to make it: pays x" + multText(mult) + ", or you lose it all.", ChatFormatting.LIGHT_PURPLE);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6F, 1.8F);
        return true;
    }

    // ── the phone ──

    public static void sync(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        Data d = data(server);
        UUID id = player.getUUID();
        List<Float> points = new ArrayList<>();
        for (double p : d.today) points.add((float) p);
        List<MarketSyncPacket.PitchEntry> pitches = new ArrayList<>();
        for (Pitch p : d.pitches) pitches.add(new MarketSyncPacket.PitchEntry(p.name(), p.tagline(), (float) p.chance(),
            p.mults().stream().map(Double::floatValue).toList()));
        List<MarketSyncPacket.RunEntry> runs = new ArrayList<>();
        for (Run r : d.runs(id)) runs.add(new MarketSyncPacket.RunEntry(r.name(), r.stake(), (float) r.chance(), (float) r.mult(),
            r.nights(), r.left(), r.news(), (float) r.moved()));
        PacketDistributor.sendToPlayer(player, new MarketSyncPacket(d.price, d.open, points, isOpen(server.overworld()), d.btcNews,
            d.coins(id), d.cost(id), pitches, runs, spendable(player)));
    }

    // from the phone: "all", "pct:25", or "gold:<nuggets>" (that much gold's worth, at today's price)
    public static void phoneSell(ServerPlayer player, String text) {
        if (text.equals("all")) sellBitcoin(player, 1.0);
        else if (text.startsWith("gold:")) {
            try {
                Data d = data(player.level().getServer());
                double worth = d.coins(player.getUUID()) * d.price * GoldMoney.INGOT;
                long want = Long.parseLong(text.substring(5));
                if (want > 0) sellBitcoin(player, worth <= 0 ? 1.0 : Math.min(1.0, want / worth));
            } catch (NumberFormatException ignored) {
            }
        } else if (text.startsWith("pct:")) {
            try {
                sellBitcoin(player, Integer.parseInt(text.substring(4)) / 100.0);
            } catch (NumberFormatException ignored) {
            }
        }
        sync(player);
        DataCenters.sync(player);
    }

    public static void phoneBuy(ServerPlayer player, String text) {
        try {
            long n = Long.parseLong(text.trim());
            if (n > 0) buyBitcoin(player, n);
        } catch (NumberFormatException ignored) {
        }
        sync(player);
        DataCenters.sync(player);
    }

    // "name|nights"
    public static void phoneFund(ServerPlayer player, String text) {
        String[] parts = text.split("\\|");
        if (parts.length == 2) {
            try {
                fundStartup(player, parts[0], Integer.parseInt(parts[1].trim()));
            } catch (NumberFormatException ignored) {
            }
        }
        sync(player);
        DataCenters.sync(player);
    }

    // ── /admin markets ──

    private static int reset(CommandSourceStack source, long seed) {
        Data d = data(source.getServer());
        boolean wasDead = d.dead();
        resetBitcoin(d, seed);
        source.sendSuccess(() -> Component.literal("Bitcoin is back at " + priceText(START_PRICE) + " (seed " + seed + ")"
            + (wasDead ? ". The dead coins people held are gone." : ".")), true);
        Notices.broadcast(source.getServer(), Notices.Kind.MARKETS, Component.literal("[Markets] ").withStyle(ChatFormatting.AQUA)
            .append(Component.literal(d.btcNews).withStyle(ChatFormatting.GOLD)), false);
        return 1;
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("admin").requires(Commands.hasPermission(
                new net.minecraft.server.permissions.PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
            .then(Commands.literal("markets")
                // rings the closing bell now (Bitcoin's close, every startup's night, new pitches)
                .then(Commands.literal("close").executes(c -> {
                    MinecraftServer server = c.getSource().getServer();
                    closingBell(server, data(server));
                    c.getSource().sendSuccess(() -> Component.literal("Rang the closing bell."), true);
                    return 1;
                }))
                .then(Commands.literal("bitcoin")
                    // back to 47,000 gold with a new seed (or the one given): after it died, or to start over
                    .then(Commands.literal("reset")
                        .executes(c -> reset(c.getSource(), RANDOM.nextLong()))
                        .then(Commands.argument("seed", LongArgumentType.longArg()).executes(c -> reset(c.getSource(), LongArgumentType.getLong(c, "seed")))))
                    // sets Bitcoin's price (gold a coin)
                    .then(Commands.argument("gold", DoubleArgumentType.doubleArg(DEAD_BELOW, 1e9)).executes(c -> {
                        Data d = data(c.getSource().getServer());
                        if (d.dead()) d.btcNews = "Bitcoin is back from the dead!";
                        setPrice(d, DoubleArgumentType.getDouble(c, "gold"));
                        d.anchor = Math.log(Math.max(1, d.price));   // (it settles there, no snapping back)
                        d.today.add(d.price);
                        d.setDirty();
                        c.getSource().sendSuccess(() -> Component.literal("Bitcoin is now " + priceText(d.price) + "."), true);
                        return 1;
                    })))));
    }
}
