package com.alexh.capitalism.cases;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModItems;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.economy.NpcPricing;
import com.alexh.capitalism.event.BloodMoonBoss;
import com.alexh.capitalism.event.Purge;
import com.alexh.capitalism.network.OlMayorPacket;
import com.alexh.capitalism.network.PhoenixPacket;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Predicate;

// Grandpa Phoenix's missions (Cases.md), each player's own, every one a fight. Kills count from when it started (by you
// or your arrows).
//  1. Boot Camp (CHAPTERS, 8 chapters): finishing it gives the Terrorist Room Key and a free Supply Key; his screen
//     turns into his Key Shop, where the Supply Key's for sale.
//  2. One mission per other crate (CONTRACTS), shown on that key's row in his shop, all on at once after Boot Camp
//     (finishing one puts its key on sale and gives one). Kills count only while a mission's open; The Purge's only
//     during the Purge. A boss (Red Night's Blood Moon boss, The Big One's Wither) counts for everyone who hurt it.
// Everything a player can do without a job. To change the story, the fights or the rewards: the lists (one place).
@EventBusSubscriber(modid = Capitalism.MODID)
public final class PhoenixQuest {

    // defeat `count` of these (only at night if `atNight`, only with arrows if `arrowsOnly`: `wrongWay` says so)
    public record Chapter(String title, List<String> story, String taskText, Predicate<LivingEntity> kind,
                          boolean atNight, boolean arrowsOnly, int count, String what, String wrongWay, String thanks, int rewardGold) {
    }

    static boolean byArrow(DamageSource source) {
        return source.getDirectEntity() instanceof AbstractArrow;
    }

    private static Predicate<LivingEntity> is(EntityType<?>... types) {
        return e -> {
            for (EntityType<?> t : types) if (e.getType() == t) return true;
            return false;
        };
    }

    // ── 1. Boot Camp ──
    public static final List<Chapter> CHAPTERS = List.of(
        new Chapter("Fresh Meat", List.of(
            "Whoa there. Nobody comes down this ladder. Nobody.",
            "...You're not a tax man, are ya? Good. Name's Phoenix. Grandpa Phoenix, the kids used to say.",
            "You want what's in my crates? First show me you can hold a sword. Fifteen zombies. Go."),
            "Defeat 15 zombies.",
            e -> e instanceof Zombie && !(e instanceof ZombifiedPiglin), false, false, 15, "Zombies", "",
            "Not bad, rookie. Not bad at all.", 2),
        new Chapter("Eyes Up", List.of(
            "Skeletons. Bony little snipers. They shoot, you shoot better.",
            "No running up and swinging, that's cheating. Bow or crossbow only.",
            "Ten of 'em. Keep your head down."),
            "Defeat 10 skeletons with a bow or crossbow.",
            e -> e instanceof AbstractSkeleton && !(e instanceof WitherSkeleton), false, true, 10, "Skeletons (arrows)",
            "Grandpa Phoenix said bow or crossbow only.", "Ha! Eyes like a hawk. I had eyes like that once.", 3),
        new Chapter("Defuse", List.of(
            "Things that go boom are MY job. Not some green walking bush's.",
            "Creepers. Put 'em down before they light up.",
            "Eight of 'em, and I want you back with all your fingers."),
            "Defeat 8 creepers.",
            e -> e instanceof Creeper, false, false, 8, "Creepers", "",
            "All fingers? Count 'em. ...Good. Bomb's defused.", 3),
        new Chapter("Night Op", List.of(
            "Real soldiers work in the dark.",
            "Spiders climb walls at night and look in windows. Creepy little things.",
            "Twelve of them, after sundown. Not before."),
            "Defeat 12 spiders at night.",
            e -> e instanceof Spider, true, false, 12, "Night spiders", "Grandpa Phoenix wants them at night.",
            "Night op complete. You move quiet for a big kid.", 4),
        new Chapter("The Other Team", List.of(
            "See those grey-faced fellas with the crossbows? Pillagers. Old rivals of mine.",
            "Back in the war they were always on the other side of the map. Always.",
            "Ten of 'em. Make it a clean round."),
            "Defeat 10 pillagers.",
            e -> e instanceof Pillager, false, false, 10, "Pillagers", "",
            "Round won! Terrorists... I mean, WE win. Ha!", 5),
        new Chapter("Tall Problems", List.of(
            "Endermen. Tall, quiet, and they steal stuff. Like tax men.",
            "Don't look 'em in the eye unless you mean it.",
            "Five of them. Bring me back a story."),
            "Defeat 5 endermen.",
            e -> e instanceof Enderman, false, false, 5, "Endermen", "",
            "You looked one in the eye, didn't ya? Crazy kid. I like you.", 6),
        new Chapter("Hot Zone", List.of(
            "Now the hot one. The Nether.",
            "Blazes. Floating fireballs with a bad attitude. Bring snowballs or bring courage.",
            "Ten of them, and don't come back on fire."),
            "Defeat 10 blazes (in the Nether).",
            e -> e instanceof Blaze, false, false, 10, "Blazes", "",
            "Smells like smoke. You did it. One more, kid. The last round.", 8),
        new Chapter("Last Round", List.of(
            "The fortress. Black bones, stone swords, and they hit like a truck.",
            "Wither skeletons. Five of 'em. That's the last round.",
            "You win this one, you're family. Family gets the key to the back room."),
            "Defeat 5 wither skeletons.",
            e -> e instanceof WitherSkeleton, false, false, 5, "Wither skeletons", "",
            "GG, kid. GG. You're one of us now. Here: the key to my Terrorist Room. Don't lose it.", 10)
    );

    // ── 2. One mission per crate (after Boot Camp): finishing a crate's mission puts its key in his shop ──

    // defeat `count` of these
    // `mine`: blocks to break instead (then `kind` never matches a kill)
    public record Target(Predicate<LivingEntity> kind, int count, String what, Predicate<net.minecraft.world.level.block.state.BlockState> mine) {
        public Target(Predicate<LivingEntity> kind, int count, String what) {
            this(kind, count, what, s -> false);
        }

        static Target mining(Predicate<net.minecraft.world.level.block.state.BlockState> blocks, int count, String what) {
            return new Target(e -> false, count, what, blocks);
        }
    }

    // when a mission's kills count: always, or only during The Purge
    public enum When { ANY, PURGE }

    // the crate this unlocks, its name, what he says, the task, what to defeat, when (`wrongWay` says so otherwise), what
    // he says when it's done. A boss (a Blood Moon boss, the Wither) counts for everyone who hurt it, not only the last hit.
    public record Contract(Crates.Kind kind, String title, List<String> story, String task, List<Target> targets, When when,
                           String wrongWay, String thanks) {
    }

    public static final List<Contract> CONTRACTS = List.of(
        new Contract(Crates.Kind.WATERLOGGED, "Man Overboard", List.of(
            "Those soggy dead things in the rivers? Drowned. They steal tridents off the bottom.",
            "Twenty of 'em and I'll cut you keys for the sea crates."),
            "Defeat 20 drowned.",
            List.of(new Target(is(EntityTypes.DROWNED), 20, "Drowned")), When.ANY, "",
            "You smell like a fish market. Waterlogged Keys are yours to buy."),
        new Contract(Crates.Kind.PURGE, "No Rules", List.of(
            "One night a year, anything goes. The Purge.",
            "Take down two players while it's on."),
            "Defeat 2 players during The Purge.",
            List.of(new Target(e -> e instanceof ServerPlayer, 2, "Players")), When.PURGE,
            "Only during The Purge, kid.", "Ruthless. I like it. Purge Keys are yours to buy."),
        new Contract(Crates.Kind.BLOOD, "Red Night", List.of(
            "When the moon goes red, something big comes out to hunt. Something with a name.",
            "Find it. Put it down. Bring friends if you like, it still counts."),
            "Defeat a Blood Moon boss.",
            List.of(new Target(e -> e instanceof BloodMoonBoss, 1, "Blood Moon boss")), When.ANY, "",
            "You took one down? Ha! Blood Moon Keys are yours to buy."),
        new Contract(Crates.Kind.BOMB_SITE, "Breach", List.of(
            "The raiders' worst: their big grey beasts and their robed bosses.",
            "Three of each. Then the Bomb Site crate's yours to crack."),
            "Defeat 3 ravagers and 3 evokers.",
            List.of(new Target(is(EntityTypes.RAVAGER), 3, "Ravagers"), new Target(is(EntityTypes.EVOKER), 3, "Evokers")), When.ANY, "",
            "Site breached! Bomb Site Keys are yours to buy. Don't cut the red wire."),
        new Contract(Crates.Kind.STASH, "The Big One", List.of(
            "My own stash. Nobody touches it. Unless...",
            "Three heads, black bones, blows up everything it looks at. The Wither. Beat it."),
            "Defeat the Wither.",
            List.of(new Target(is(EntityTypes.WITHER), 1, "The Wither")), When.ANY, "",
            "Bomb has been defused. ...Ha! Always wanted to say that. Stash Keys are yours to buy."),
        new Contract(Crates.Kind.GAMBLE, "High Roller", List.of(
            "Want to gamble on my wheel of gold? Ha! Earn the right first.",
            "Dig me up twenty-five gold ore. Any kind: stone, deepslate, the Nether's."),
            "Mine 25 gold ore (no Silk Touch).",
            List.of(Target.mining(s -> s.is(net.minecraft.tags.BlockTags.GOLD_ORES), 25, "Gold ore")), When.ANY, "",
            "That's my kind of digging. Gamble Keys are yours to buy.")
    );

    public static Contract contract(Crates.Kind kind) {
        for (Contract c : CONTRACTS) if (c.kind() == kind) return c;
        return null;
    }

    // what he says once Boot Camp's done (the Key Shop)
    public static final List<String> EPILOGUE = List.of(
        "Back again? Pull up an ammo box.",
        "Every crate's got a winner in it, kid. Usually not you.",
        "Keys are cut fresh. Gold on the table."
    );

    // his name's colour
    public static final int COLOR = 0xE0662A;

    // ── PhoenixActionPacket actions (TURN_IN_CONTRACT's index: a Crates.Kind ordinal; PURCHASE's counts: by ordinal) ──
    public static final int TURN_IN = 1;
    public static final int PURCHASE = 2;
    public static final int TURN_IN_CONTRACT = 4;
    // the most of one key bought at once
    public static final int MAX_BUY = 64;

    private PhoenixQuest() {
    }

    // ── each player's progress, saved with the world: Boot Camp's chapter and its kills; each crate mission's kills
    // (by Crates.Kind name, one count per target) and the missions done ──
    record Progress(int chapter, int count, Map<String, List<Integer>> contracts, List<String> done) {
        static final Codec<Progress> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("chapter").forGetter(Progress::chapter),
            Codec.INT.optionalFieldOf("count", 0).forGetter(Progress::count),
            Codec.unboundedMap(Codec.STRING, Codec.INT.listOf()).optionalFieldOf("contracts", Map.of()).forGetter(Progress::contracts),
            Codec.STRING.listOf().optionalFieldOf("done", List.of()).forGetter(Progress::done)
        ).apply(i, Progress::new));

        Progress(int chapter, int count) {
            this(chapter, count, Map.of(), List.of());
        }

        Progress withBootCamp(int chapter, int count) {
            return new Progress(chapter, count, this.contracts, this.done);
        }

        int kills(Crates.Kind kind, int target) {
            List<Integer> counts = this.contracts.get(kind.name());
            return counts == null || target >= counts.size() ? 0 : counts.get(target);
        }

        Progress withKill(Crates.Kind kind, int target, int targets) {
            Map<String, List<Integer>> map = new HashMap<>(this.contracts);
            List<Integer> counts = new ArrayList<>(map.getOrDefault(kind.name(), List.of()));
            while (counts.size() < targets) counts.add(0);
            counts.set(target, counts.get(target) + 1);
            map.put(kind.name(), List.copyOf(counts));
            return new Progress(this.chapter, this.count, Map.copyOf(map), this.done);
        }

        boolean isDone(Crates.Kind kind) {
            return this.done.contains(kind.name());
        }

        Progress withDone(Crates.Kind kind, boolean on) {
            Map<String, List<Integer>> map = new HashMap<>(this.contracts);
            map.remove(kind.name());
            List<String> d = new ArrayList<>(this.done);
            d.remove(kind.name());
            if (on) d.add(kind.name());
            return new Progress(this.chapter, this.count, Map.copyOf(map), List.copyOf(d));
        }
    }

    public static final class Data extends SavedData {
        static final Codec<Data> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Progress.CODEC).xmap(Data::new, d -> d.players);
        static final SavedDataType<Data> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "grandpa_phoenix"), Data::new, CODEC);

        private final Map<UUID, Progress> players = new HashMap<>();

        public Data() {
        }

        private Data(Map<UUID, Progress> saved) {
            this.players.putAll(saved);
        }

        static Data get(MinecraftServer server) {
            return server.getDataStorage().computeIfAbsent(TYPE);
        }

        Progress get(UUID id) {
            return this.players.get(id);
        }

        void set(UUID id, Progress progress) {
            this.players.put(id, progress);
            this.setDirty();
        }

        void reset(UUID id) {
            if (this.players.remove(id) != null) this.setDirty();
        }
    }

    private static Progress progress(ServerPlayer player) {
        return Data.get(player.level().getServer()).get(player.getUUID());
    }

    private static void save(ServerPlayer player, Progress progress) {
        Data.get(player.level().getServer()).set(player.getUUID(), progress);
    }

    // which chapter of Boot Camp they're on (0 = the first; CHAPTERS.size() = done); -1: never met him
    public static int chapter(ServerPlayer player) {
        Progress p = progress(player);
        return p == null ? -1 : p.chapter();
    }

    // Boot Camp's done (his Key Shop's open, the Supply Key for sale, the crate missions on)
    public static boolean finished(ServerPlayer player) {
        return chapter(player) >= CHAPTERS.size();
    }

    // this crate's mission is done (its key's for sale)
    public static boolean contractDone(ServerPlayer player, Crates.Kind kind) {
        Progress p = progress(player);
        return p != null && p.isDone(kind);
    }

    // this crate's mission can be worked on now: Boot Camp done and it isn't done yet
    public static boolean contractOpen(ServerPlayer player, Crates.Kind kind) {
        return contract(kind) != null && finished(player) && !contractDone(player, kind);
    }

    // this crate's mission: kills so far of one of its targets
    public static int contractKills(ServerPlayer player, Crates.Kind kind, int target) {
        Progress p = progress(player);
        return p == null ? 0 : p.kills(kind, target);
    }

    public static boolean contractReady(ServerPlayer player, Crates.Kind kind) {
        Contract c = contract(kind);
        if (c == null || !contractOpen(player, kind)) return false;
        for (int i = 0; i < c.targets().size(); i++) if (contractKills(player, kind, i) < c.targets().get(i).count()) return false;
        return true;
    }

    // Boot Camp's kills so far
    public static int tally(ServerPlayer player) {
        Progress p = progress(player);
        return p == null ? 0 : p.count();
    }

    // (commands, tests) move someone to a chapter of Boot Camp (its tally starts at 0; their crate missions stay); -1
    // forgets they ever met him (everything)
    public static void setChapter(ServerPlayer player, int chapter) {
        Data data = Data.get(player.level().getServer());
        if (chapter < 0) {
            data.reset(player.getUUID());
            return;
        }
        Progress p = data.get(player.getUUID());
        int at = Math.min(chapter, CHAPTERS.size());
        data.set(player.getUUID(), p == null ? new Progress(at, 0) : p.withBootCamp(at, 0));
    }

    // (commands, tests) a crate mission done or not (no rewards)
    public static void setContract(ServerPlayer player, Crates.Kind kind, boolean done) {
        Progress p = progress(player);
        save(player, (p == null ? new Progress(0, 0) : p).withDone(kind, done));
    }

    // every step there is: Boot Camp's chapters, then the crate missions
    public static final int STEPS = CHAPTERS.size() + CONTRACTS.size();

    // how many steps they've done (Boot Camp chapters + crate missions); -1: never met him
    public static int steps(ServerPlayer player) {
        Progress p = progress(player);
        if (p == null) return -1;
        int n = Math.min(p.chapter(), CHAPTERS.size());
        for (Contract c : CONTRACTS) if (p.isDone(c.kind())) n++;
        return n;
    }

    // (/admin npc phoenix progress) one step on: never met him -> Boot Camp's first; in Boot Camp, this chapter's fight
    // counts as done and is reported in (its gold, and at the end the Terrorist Room Key); after that, the next crate
    // mission is done and reported in (its key). The steps done now, or -1 if all were done.
    public static int advance(ServerPlayer player) {
        Progress p = progress(player);
        if (p == null) {
            setChapter(player, 0);
            return 0;
        }
        if (p.chapter() < CHAPTERS.size()) {
            save(player, p.withBootCamp(p.chapter(), CHAPTERS.get(p.chapter()).count()));
            turnIn(player);
            return steps(player);
        }
        for (Contract c : CONTRACTS) {
            if (p.isDone(c.kind())) continue;
            Progress q = progress(player);
            for (int t = 0; t < c.targets().size(); t++) {
                while (q.kills(c.kind(), t) < c.targets().get(t).count()) q = q.withKill(c.kind(), t, c.targets().size());
            }
            save(player, q);
            turnInContract(player, c.kind());
            return steps(player);
        }
        return -1;
    }

    // where they are, in words ("Boot Camp 3 of 8: Defuse", "Boot Camp passed; crate missions 2 of 5 done (...)")
    public static String describe(ServerPlayer player) {
        Progress p = progress(player);
        if (p == null) return "hasn't met him";
        if (p.chapter() < CHAPTERS.size()) return "Boot Camp " + (p.chapter() + 1) + " of " + CHAPTERS.size() + ": " + CHAPTERS.get(p.chapter()).title();
        List<String> done = new ArrayList<>();
        for (Contract c : CONTRACTS) if (p.isDone(c.kind())) done.add(c.title());
        return "Boot Camp passed; crate missions " + done.size() + " of " + CONTRACTS.size() + " done" + (done.isEmpty() ? "" : " (" + String.join(", ", done) + ")");
    }

    // ── kills ──

    // a boss's mission counts for everyone who hurt it (a Blood Moon boss, the Wither: people fight those together)
    static boolean sharedKill(LivingEntity e) {
        return e instanceof BloodMoonBoss || e instanceof WitherBoss;
    }

    // who has hurt each boss
    private static final Map<LivingEntity, Set<UUID>> HURT_BY = new WeakHashMap<>();

    @SubscribeEvent
    public static void onHurt(LivingDamageEvent.Post event) {
        if (sharedKill(event.getEntity()) && event.getSource().getEntity() instanceof ServerPlayer player) {
            HURT_BY.computeIfAbsent(event.getEntity(), e -> new HashSet<>()).add(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide()) return;
        Set<UUID> hurt = HURT_BY.remove(victim);
        ServerPlayer killer = event.getSource().getEntity() instanceof ServerPlayer p && p != victim ? p : null;
        if (killer != null) {
            counted(killer, victim, event.getSource());
            countedContracts(killer, victim, Purge.isActive());
        }
        if (hurt != null && victim.level().getServer() != null) {
            for (UUID id : hurt) {
                ServerPlayer helper = victim.level().getServer().getPlayerList().getPlayer(id);
                if (helper != null && helper != killer) countedContracts(helper, victim, Purge.isActive());
            }
        }
    }

    // A kill by this player for Boot Camp: counts if it's what their chapter wants (at night, by arrow, if it has to be).
    static boolean counted(ServerPlayer player, LivingEntity victim, DamageSource source) {
        Progress progress = progress(player);
        if (progress == null || progress.chapter() >= CHAPTERS.size()) return false;
        Chapter chapter = CHAPTERS.get(progress.chapter());
        if (!chapter.kind().test(victim) || progress.count() >= chapter.count()) return false;
        if (chapter.arrowsOnly() && !byArrow(source)) {
            player.sendOverlayMessage(Component.literal(chapter.wrongWay()).withStyle(ChatFormatting.GRAY));
            return false;
        }
        if (chapter.atNight() && !victim.level().isDarkOutside()) {
            player.sendOverlayMessage(Component.literal(chapter.wrongWay()).withStyle(ChatFormatting.GRAY));
            return false;
        }
        int count = progress.count() + 1;
        save(player, progress.withBootCamp(progress.chapter(), count));
        player.sendOverlayMessage(Component.literal(chapter.what() + ": " + count + " / " + chapter.count()
            + (count >= chapter.count() ? ". Go tell Grandpa Phoenix!" : "")).withStyle(ChatFormatting.GOLD));
        return true;
    }

    // ── mining (the Gamble Case's mission) ──
    @SubscribeEvent
    public static void onBreak(net.neoforged.neoforge.event.level.block.BreakBlockEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || player.isCreative()) return;
        // Silk Touch would let them put the same ore back and dig it again
        var silk = player.level().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
            .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH);
        if (net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(silk, player.getMainHandItem()) > 0) return;
        countedMining(player, event.getState());
    }

    // A block this player broke, for their open crate missions that want blocks mined. True if one counted.
    static boolean countedMining(ServerPlayer player, net.minecraft.world.level.block.state.BlockState state) {
        if (!finished(player)) return false;
        boolean any = false;
        for (Contract c : CONTRACTS) {
            if (!contractOpen(player, c.kind())) continue;
            for (int t = 0; t < c.targets().size(); t++) {
                Target target = c.targets().get(t);
                if (!target.mine().test(state)) continue;
                int have = contractKills(player, c.kind(), t);
                if (have >= target.count()) continue;
                save(player, progress(player).withKill(c.kind(), t, c.targets().size()));
                any = true;
                boolean ready = contractReady(player, c.kind());
                player.sendOverlayMessage(Component.literal(c.title() + ": " + target.what() + " " + (have + 1) + " / " + target.count()
                    + (ready ? ". Go tell Grandpa Phoenix!" : "")).withStyle(ChatFormatting.GOLD));
            }
        }
        return any;
    }

    // A kill by this player (or a boss they helped with) for their open crate missions (whether The Purge is on). True
    // if one counted.
    static boolean countedContracts(ServerPlayer player, LivingEntity victim, boolean purge) {
        if (!finished(player)) return false;
        boolean any = false;
        for (Contract c : CONTRACTS) {
            if (!contractOpen(player, c.kind())) continue;
            for (int t = 0; t < c.targets().size(); t++) {
                Target target = c.targets().get(t);
                if (!target.kind().test(victim)) continue;
                int have = contractKills(player, c.kind(), t);
                if (have >= target.count()) continue;
                boolean now = switch (c.when()) {
                    case ANY -> true;
                    case PURGE -> purge;
                };
                if (!now) {
                    player.sendOverlayMessage(Component.literal(c.wrongWay()).withStyle(ChatFormatting.GRAY));
                    continue;
                }
                save(player, progress(player).withKill(c.kind(), t, c.targets().size()));
                any = true;
                boolean ready = contractReady(player, c.kind());
                player.sendOverlayMessage(Component.literal(c.title() + ": " + target.what() + " " + (have + 1) + " / " + target.count()
                    + (ready ? ". Go tell Grandpa Phoenix!" : "")).withStyle(ChatFormatting.GOLD));
            }
        }
        return any;
    }

    // ── actions ──

    public static void handle(ServerPlayer player, int action, int index, List<Integer> counts) {
        if (!GrandpaPhoenix.near(player)) return;
        Crates.Kind kind = Crates.Kind.byIndex(index);
        switch (action) {
            case TURN_IN -> turnIn(player);
            case TURN_IN_CONTRACT -> {
                if (kind != null) turnInContract(player, kind);
            }
            case PURCHASE -> purchase(player, counts);
            default -> {
            }
        }
        open(player);
    }

    // Boot Camp's chapter fight done: pays the reward, starts the next one. False if not ready.
    public static boolean turnIn(ServerPlayer player) {
        Progress progress = progress(player);
        if (progress == null || progress.chapter() >= CHAPTERS.size()) return false;
        Chapter chapter = CHAPTERS.get(progress.chapter());
        if (progress.count() < chapter.count()) return false;
        if (chapter.rewardGold() > 0) GoldMoney.give(player, GoldMoney.fromGold(chapter.rewardGold()));
        int next = progress.chapter() + 1;
        save(player, progress.withBootCamp(next, 0));
        say(player, chapter.thanks());
        if (chapter.rewardGold() > 0) player.sendSystemMessage(Component.literal("+" + chapter.rewardGold() + " gold").withStyle(ChatFormatting.GOLD));
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5F, 0.8F);
        if (next == CHAPTERS.size()) {
            Crates.give(player, new ItemStack(ModItems.TERRORIST_ROOM_KEY.get()));
            Crates.give(player, new ItemStack(ModItems.SUPPLY_KEY.get()));
            player.sendSystemMessage(Component.literal("Boot Camp done! You got the Terrorist Room Key (and a Supply Key on the house). "
                + "His Key Shop's open: every other crate has a mission to unlock its key.").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        }
        return true;
    }

    // A crate's mission done: its key goes on sale for them, one on the house. False if not ready.
    public static boolean turnInContract(ServerPlayer player, Crates.Kind kind) {
        if (!contractReady(player, kind)) return false;
        Contract c = contract(kind);
        save(player, progress(player).withDone(kind, true));
        say(player, c.thanks());
        Crates.give(player, new ItemStack(kind.key.get()));
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5F, 0.8F);
        player.sendSystemMessage(Component.literal(c.title() + " done! " + kind.keyLabel + "s are for sale (here's one).").withStyle(ChatFormatting.GOLD));
        return true;
    }

    // a key's price for this player (nuggets): his NPC price without npcPriceMultiplier (NpcPricing.keyPrice, CLAUDE.md)
    public static long keyPrice(ServerPlayer player, Crates.Kind kind) {
        return NpcPricing.keyPrice(kind.keyFairNuggets, player);
    }

    // may buy this key: the Supply Key after Boot Camp; every other after its crate's mission
    public static boolean unlocked(ServerPlayer player, Crates.Kind kind) {
        return finished(player) && (kind == Crates.Kind.SUPPLY || contractDone(player, kind));
    }

    // Buys `count` keys of this kind (once unlocked), paid from the gold they carry.
    public static boolean buyKeys(ServerPlayer player, Crates.Kind kind, int count) {
        List<Integer> counts = new ArrayList<>();
        for (Crates.Kind k : Crates.Kind.values()) counts.add(k == kind ? count : 0);
        return purchase(player, counts);
    }

    // His Key Shop's Purchase: `counts` keys of each kind (by Crates.Kind ordinal), all paid at once from the gold they
    // carry. All or nothing: a locked key, a wrong count or not enough gold buys nothing.
    public static boolean purchase(ServerPlayer player, List<Integer> counts) {
        Crates.Kind[] kinds = Crates.Kind.values();
        if (counts.size() > kinds.length) return false;
        long total = 0;
        int keys = 0;
        for (int i = 0; i < counts.size(); i++) {
            int n = counts.get(i);
            if (n == 0) continue;
            if (n < 0 || n > MAX_BUY || !unlocked(player, kinds[i])) return false;
            total += keyPrice(player, kinds[i]) * n;
            keys += n;
        }
        if (keys == 0) return false;
        if (!GoldMoney.take(player, total)) {
            player.sendSystemMessage(Component.literal("You need " + GoldMoney.format(total) + " on you.").withStyle(ChatFormatting.RED));
            return false;
        }
        List<String> bought = new ArrayList<>();
        for (int i = 0; i < counts.size(); i++) {
            int n = counts.get(i);
            if (n <= 0) continue;
            Crates.give(player, new ItemStack(kinds[i].key.get(), n));
            bought.add(n + "x " + kinds[i].keyLabel);
        }
        player.sendSystemMessage(Component.literal("Bought " + String.join(", ", bought) + " for " + GoldMoney.format(total) + ".").withStyle(ChatFormatting.GOLD));
        player.level().playSound(null, player.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.35F, 1.6F);
        return true;
    }

    private static void say(ServerPlayer player, String line) {
        player.sendSystemMessage(Component.literal("[Grandpa Phoenix] ").withStyle(s -> s.withColor(TextColor.fromRgb(COLOR)))
            .append(Component.literal(line).withStyle(ChatFormatting.YELLOW)));
    }

    // Right-clicked him (or acted on his screen): their first meeting starts Boot Camp; sends what his screen shows.
    public static void open(ServerPlayer player) {
        if (progress(player) == null) setChapter(player, 0);
        Progress progress = progress(player);
        int at = progress.chapter();
        PhoenixPacket.Mission mission;
        if (at < CHAPTERS.size()) {
            Chapter chapter = CHAPTERS.get(at);
            String reward = chapter.rewardGold() + " gold" + (at == CHAPTERS.size() - 1 ? " + the Terrorist Room Key" : "");
            mission = new PhoenixPacket.Mission(at, CHAPTERS.size(), chapter.title(), chapter.story(), chapter.taskText(),
                List.of(new OlMayorPacket.Need(chapter.what(), progress.count(), chapter.count())), reward, progress.count() >= chapter.count());
        } else {
            mission = new PhoenixPacket.Mission(CHAPTERS.size(), CHAPTERS.size(), "", EPILOGUE, "", List.of(), "", false);
        }
        List<PhoenixPacket.Offer> offers = new ArrayList<>();
        for (Crates.Kind kind : Crates.Kind.values()) {
            Contract c = contract(kind);
            String task = "";
            String status = "";
            int done = 0;
            int goal = 0;
            if (c != null && !unlocked(player, kind)) {
                task = c.task();
                List<String> parts = new ArrayList<>();
                for (int t = 0; t < c.targets().size(); t++) {
                    Target target = c.targets().get(t);
                    int have = contractOpen(player, kind) ? Math.min(contractKills(player, kind, t), target.count()) : 0;
                    done += have;
                    goal += target.count();
                    parts.add(target.what() + " " + have + "/" + target.count());
                }
                status = c.title() + ": " + String.join(", ", parts);
            }
            offers.add(new PhoenixPacket.Offer(kind.ordinal(), keyPrice(player, kind), Crates.keys(player, kind), unlocked(player, kind),
                task, status, done, goal, contractReady(player, kind)));
        }
        PacketDistributor.sendToPlayer(player, new PhoenixPacket(mission, at >= CHAPTERS.size(),
            new PhoenixPacket.Shop(GoldMoney.carried(player), offers)));
    }
}
