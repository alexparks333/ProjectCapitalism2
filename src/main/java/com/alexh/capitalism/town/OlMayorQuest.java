package com.alexh.capitalism.town;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModItems;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.network.OlMayorPacket;
import com.alexh.capitalism.network.OlMayorTrunkPacket;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;

// The Ol' Mayor's story (OlMayor.md): six chapters each player follows on their own. Each chapter: what he says, a
// task, what he says when it's done and a little gold. The last one gives a signed book and HIS KEY: the key opens his
// Old Trunk (town/OlMayorTrunk, a big chest an admin places), where he sells his things for Raw Cod.
// Tasks: bring him things (DELIVER: taken from your inventory when you hand them over), defeat something some number of
// times (HUNT: counted from when the chapter started, maybe only at night) or give him gold (PAY).
// Everything a player can do without a job. To change the story, the tasks, the rewards or the shop: CHAPTERS and TRUNK.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class OlMayorQuest {

    // ── tasks ──
    public sealed interface Task permits Deliver, Hunt, Pay {
    }

    // bring him these
    public record Deliver(List<Need> items) implements Task {
    }

    // `count` of any of these items (`name`, e.g. "Raw Cod or Salmon"; empty: the item's own name)
    public record Need(String name, List<Supplier<Item>> items, int count) {
        Need(Supplier<Item> item, int count) {
            this("", List.of(item), count);
        }

        boolean is(ItemStack stack) {
            for (Supplier<Item> item : this.items) if (stack.is(item.get())) return true;
            return false;
        }

        String label() {
            if (!this.name.isEmpty()) return this.name;
            Item item = this.items.getFirst().get();
            return item.getName(new ItemStack(item)).getString();
        }
    }

    // defeat `count` of these (only at night if `atNight`), counted from when the chapter started; `what` names it
    public record Hunt(Predicate<LivingEntity> kind, boolean atNight, int count, String what) implements Task {
    }

    // hand him this much gold
    public record Pay(int gold) implements Task {
    }

    // what he says when you get here, the task, what he says when it's done, the gold he gives
    public record Chapter(String title, List<String> story, String taskText, Task task, String thanks, int rewardGold) {
    }

    // zombies of every kind (husks, drowned, zombie villagers), not zombified piglins
    static boolean zombie(LivingEntity entity) {
        return entity instanceof Zombie && !(entity instanceof ZombifiedPiglin);
    }

    public static final List<Chapter> CHAPTERS = List.of(
        new Chapter("A Hungry Old Man", List.of(
            "Well now. Nobody's found this old cellar in a long, long time.",
            "Don't be scared, I don't bite. Folks used to call me the Mayor. The Ol' Mayor, now.",
            "Truth is, I'm starving. I ain't had a good fish down here in ages. Bring me five, would ya? Cod or salmon, I ain't picky."),
            "Bring him 5 raw Cod or Salmon.",
            new Deliver(List.of(new Need("Cod or Salmon", List.of(() -> Items.COD, () -> Items.SALMON), 5))),
            "Mmm! Now THAT'S a fish. You've got a kind heart, I can tell.", 1),
        new Chapter("The Creaky Chair", List.of(
            "Hear that creak? This old chair's been rocking longer than the town's been standing.",
            "I built this whole place, you know. Laid the first stone myself, sixty years back.",
            "The leather on the seat's worn clean through. Bring me eight good pieces and I'll patch her up."),
            "Bring him 8 Leather to fix his rocking chair.",
            new Deliver(List.of(new Need(() -> Items.LEATHER, 8))),
            "There we go. Smooth as river water and soft as a cloud. Sit a while.", 1),
        new Chapter("Time Slips Away", List.of(
            "What day is it? What YEAR is it? I can't tell morning from midnight down here.",
            "I ain't seen daylight in... well, I couldn't tell ya. That's the trouble.",
            "Bring me a clock, friend. Something to tell an old man when the sun's up."),
            "Bring him a Clock.",
            new Deliver(List.of(new Need(() -> Items.CLOCK, 1))),
            "Tick, tock. Oh, it's daytime up there! Well, I'll be. Thank you, friend.", 2),
        new Chapter("Noises Above", List.of(
            "Now that I can tell the time, I know when they come. Every night. Moaning and scratching on the floor above me.",
            "Back when I was Mayor, I walked the walls every night with a lantern and a stick. The dead stayed in the ground.",
            "My legs ain't what they were. Go up there after dark and put ten of 'em down, so an old man can sleep."),
            "Defeat 10 zombies at night.",
            new Hunt(OlMayorQuest::zombie, true, 10, "Night zombies"),
            "Quiet at last. Slept like a baby. You'd have made a fine night watchman.", 3),
        new Chapter("The First Tax", List.of(
            "Now here's a strange thing to ask.",
            "The very first tax this town ever paid was ten gold. I collected it myself.",
            "Hand me ten gold. No questions. What an old mayor does with it is his own business."),
            "Give him 10 gold.",
            new Pay(10),
            "*pockets it* Ha! Most folks today would've walked right out. Hold that thought.", 0),
        new Chapter("The Founder's Seal", List.of(
            "I'll tell you why I hide down here. When the gold came, folks changed.",
            "Neighbours became customers. Friends became competition. I couldn't stand to watch.",
            "But you came back, again and again. Bring me a diamond, the old seal of this town, and I'll show you something."),
            "Bring him a Diamond.",
            new Deliver(List.of(new Need(() -> Items.DIAMOND, 1))),
            "Here's your tax back, with interest. A town's worth is its people, not its gold. Don't forget it. "
                + "And take this: how it all began, in my own hand.", 15),
        new Chapter("The Lock From Below", List.of(
            "See that trunk over yonder? Its lock ain't iron. I had it forged from the deepest, darkest metal there is.",
            "I dropped the only key down a lava crack the year the gold came. Never had the nerve to go after it.",
            "Bring me a Netherite Ingot and I'll forge you a new one. Then what's in that trunk is yours to bargain for."),
            "Bring him a Netherite Ingot.",
            new Deliver(List.of(new Need(() -> Items.NETHERITE_INGOT, 1))),
            "Hot from the forge... there. My key, made new. My trunk opens for you now. "
                + "Bring cod. Gold's no good to a man who never leaves his cellar.", 0)
    );

    // the chapter whose end gives the signed book, The Founding of the Town (the last chapter gives his key)
    public static final int BOOK_CHAPTER = 5;

    // what he says once the story is done
    public static final List<String> EPILOGUE = List.of(
        "Pull up a crate and sit with me a while.",
        "This town was built by folks who helped each other. Remember that when the gold gets loud.",
        "My old trunk's over yonder. Bring your key, and bring cod."
    );

    // ── his Old Trunk (town/OlMayorTrunk): his things, opened with his key, paid for in Raw Cod ──
    // (not an NPC gold price, like the Whisperer's emeralds: CLAUDE.md)
    // once: one per player, ever (remembered in ModAttachments.OL_MAYOR_BOUGHT)
    public record Ware(Supplier<ItemStack> stack, int cod, String note, boolean once) {
        Ware(Supplier<ItemStack> stack, int cod, String note) {
            this(stack, cod, note, false);
        }
    }

    public static final List<Ware> TRUNK = List.of(
        new Ware(() -> new ItemStack(ModItems.MAYORAL_BLESSING.get()), 96,
            "In town, your food, water and hearts come back on their own. For good."),
        new Ware(() -> new ItemStack(ModItems.ROCKING_CHAIR.get()), 32,
            "The twin of mine. Sit in it and rock: forward and back."),
        new Ware(() -> new ItemStack(ModItems.OLD_FAITHFUL.get()), 10,
            "My old rod. Quick bites, only cod and salmon. No magic on her."),
        new Ware(() -> new ItemStack(ModItems.FOUNDERS_HAT.get()), 45,
            "Wore it the day I founded this town. Looks better on you."),
        new Ware(() -> new ItemStack(ModItems.EAR_TRUMPET.get()), 150,
            "How I heard them zombies. Listen: you'll hear what's near, even through stone."),
        new Ware(() -> new ItemStack(ModItems.DAYLIGHT_LANTERN.get()), 120,
            "Down here you forget the way up. This remembers it for you."),
        new Ware(() -> new ItemStack(ModItems.COD_CANNON.get()), 99,
            "Loads with Raw Cod. Don't ask why I built it."),
        new Ware(() -> new ItemStack(ModItems.FOUNDERS_SPECTACLES.get()), 75,
            "My reading glasses. Shows how much fight a thing's got left."),
        new Ware(() -> new ItemStack(ModItems.MOLTEN_SOCKET.get()), 80,
            "Found it in the old forge, the year we built the town. Still warm. One to a customer.", true)
    );

    // ── OlMayorActionPacket actions ──
    public static final int OPEN = 0;
    public static final int TURN_IN = 1;
    public static final int BUY = 2;

    private OlMayorQuest() {
    }

    // ── each player's progress, saved with the world ──
    // chapter: which one they're on; count: a HUNT chapter's tally so far
    record Progress(int chapter, int count) {
        static final Codec<Progress> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("chapter").forGetter(Progress::chapter),
            Codec.INT.optionalFieldOf("count", 0).forGetter(Progress::count)
        ).apply(i, Progress::new));
    }

    public static final class Data extends SavedData {
        static final Codec<Data> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Progress.CODEC).xmap(Data::new, d -> d.players);
        static final SavedDataType<Data> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "ol_mayor"), Data::new, CODEC);

        private final Map<UUID, Progress> players = new HashMap<>();

        public Data() {
        }

        private Data(Map<UUID, Progress> saved) {
            this.players.putAll(saved);
        }

        static Data get(MinecraftServer server) {
            return server.getDataStorage().computeIfAbsent(TYPE);
        }

        // null: never met him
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

    // which chapter they're on (0 = the first; CHAPTERS.size() = the story's done); -1: never met him
    public static int chapter(ServerPlayer player) {
        Progress p = Data.get(player.level().getServer()).get(player.getUUID());
        return p == null ? -1 : p.chapter();
    }

    public static boolean finished(ServerPlayer player) {
        return chapter(player) >= CHAPTERS.size();
    }

    // (commands, tests) move someone to a chapter (its tally starts at 0); -1 forgets they ever met him
    public static void setChapter(ServerPlayer player, int chapter) {
        Data data = Data.get(player.level().getServer());
        if (chapter < 0) data.reset(player.getUUID());
        else data.set(player.getUUID(), new Progress(Math.min(chapter, CHAPTERS.size()), 0));
    }

    // ── HUNT: a kill counts for whoever's on that chapter (at night, if it says so) ──
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide() || !(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        counted(player, event.getEntity());
    }

    // A kill by this player: counts if they're on a HUNT chapter for it (and it's night, if it has to be). False if not.
    static boolean counted(ServerPlayer player, LivingEntity victim) {
        Data data = Data.get(player.level().getServer());
        Progress progress = data.get(player.getUUID());
        if (progress == null || progress.chapter() >= CHAPTERS.size()) return false;
        if (!(CHAPTERS.get(progress.chapter()).task() instanceof Hunt hunt) || !hunt.kind().test(victim)) return false;
        if (progress.count() >= hunt.count()) return false;
        if (hunt.atNight() && !victim.level().isDarkOutside()) {
            player.sendOverlayMessage(Component.literal("The Ol' Mayor only hears them at night.").withStyle(ChatFormatting.GRAY));
            return false;
        }
        int count = progress.count() + 1;
        data.set(player.getUUID(), new Progress(progress.chapter(), count));
        player.sendOverlayMessage(Component.literal(hunt.what() + ": " + count + " / " + hunt.count()
            + (count >= hunt.count() ? ". Go tell the Ol' Mayor!" : "")).withStyle(ChatFormatting.GOLD));
        return true;
    }

    // ── what's needed, and whether it's there ──

    // one line per thing needed: what, how many they have, how many it takes
    public record Line(String what, long have, long need) {
        boolean done() {
            return this.have >= this.need;
        }
    }

    public static List<Line> lines(ServerPlayer player, Chapter chapter, int tally) {
        List<Line> out = new ArrayList<>();
        switch (chapter.task()) {
            case Deliver d -> {
                for (Need n : d.items()) out.add(new Line(n.label(), count(player, n::is), n.count()));
            }
            case Hunt h -> out.add(new Line(h.what(), tally, h.count()));
            case Pay p -> out.add(new Line("Gold", GoldMoney.toGold(GoldMoney.carried(player)), p.gold()));
        }
        return out;
    }

    private static long count(ServerPlayer player, Predicate<ItemStack> what) {
        long n = 0;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (what.test(stack)) n += stack.getCount();
        }
        return n;
    }

    private static void take(ServerPlayer player, Predicate<ItemStack> what, int count) {
        var inventory = player.getInventory();
        int left = count;
        for (int i = 0; i < inventory.getContainerSize() && left > 0; i++) {
            ItemStack stack = inventory.getItem(i);
            if (!what.test(stack)) continue;
            int n = Math.min(left, stack.getCount());
            stack.shrink(n);
            left -= n;
        }
        inventory.setChanged();
    }

    // ── actions ──

    // (OlMayorActionPacket) handing in needs him close by; buying needs his trunk close by (and his key: buy)
    public static void handle(ServerPlayer player, int action, int index) {
        switch (action) {
            case TURN_IN -> {
                if (!OlMayor.near(player)) return;
                turnIn(player);
                open(player);
            }
            case BUY -> {
                if (!OlMayorTrunk.near(player)) return;
                buy(player, index);
                openTrunk(player);
            }
            default -> {
            }
        }
    }

    // The chapter's task done: takes what it needs, pays the reward, starts the next chapter. False if not ready.
    public static boolean turnIn(ServerPlayer player) {
        Data data = Data.get(player.level().getServer());
        Progress progress = data.get(player.getUUID());
        if (progress == null || progress.chapter() >= CHAPTERS.size()) return false;
        Chapter chapter = CHAPTERS.get(progress.chapter());
        for (Line line : lines(player, chapter, progress.count())) if (!line.done()) return false;
        switch (chapter.task()) {
            case Deliver d -> {
                for (Need n : d.items()) take(player, n::is, n.count());
            }
            case Pay p -> {
                if (!GoldMoney.take(player, GoldMoney.fromGold(p.gold()))) return false;
            }
            case Hunt _ -> {
                // (nothing to take: they did it)
            }
        }
        if (chapter.rewardGold() > 0) GoldMoney.give(player, GoldMoney.fromGold(chapter.rewardGold()));
        int next = progress.chapter() + 1;
        data.set(player.getUUID(), new Progress(next, 0));
        say(player, chapter.thanks());
        if (chapter.rewardGold() > 0) {
            player.sendSystemMessage(Component.literal("+" + chapter.rewardGold() + " gold").withStyle(ChatFormatting.GOLD));
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5F, 0.8F);
        if (progress.chapter() == BOOK_CHAPTER) giveBook(player);
        if (next >= CHAPTERS.size()) finish(player);
        return true;
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack) || !stack.isEmpty()) player.drop(stack, false, Prediction.SERVER_ONLY);
    }

    // the Founder's Seal: a signed copy of how the town began
    private static void giveBook(ServerPlayer player) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        List<Filterable<Component>> pages = List.of(
            Filterable.passThrough(Component.literal("The Founding of the Town\n\nSixty years ago a handful of families "
                + "came to the river with nothing but each other.")),
            Filterable.passThrough(Component.literal("They built the walls together, fished together and kept the night "
                + "watch together. Every name went in the town ledger.")),
            Filterable.passThrough(Component.literal("Even the boom man, back from a war nobody remembers, who blew the "
                + "quarry open for us. When the town got proud, he went under the boards by the boats. Bring him my regards.")),
            Filterable.passThrough(Component.literal("Then came the gold. The ledger was forgotten and neighbours became "
                + "customers. The first Mayor stepped down and was never seen again.")),
            Filterable.passThrough(Component.literal("Some say he's still here, rocking in the dark beneath the Town "
                + "Hall, waiting for someone who remembers.\n\nYou did.\n\n- The Ol' Mayor")));
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
            Filterable.passThrough("The Founding of the Town"), "The Ol' Mayor", 0, pages, true));
        give(player, book);
    }

    // the story's done (The Lock From Below): his key
    private static void finish(ServerPlayer player) {
        give(player, new ItemStack(ModItems.OL_MAYOR_KEY.get()));
        player.sendSystemMessage(Component.literal("You got the Ol' Mayor's Key: it opens his Old Trunk.").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
    }

    public static boolean hasKey(ServerPlayer player) {
        return count(player, s -> s.is(ModItems.OL_MAYOR_KEY.get())) > 0;
    }

    // (admin: /admin npc olmayor key <player>) a new key, for one that was lost
    public static void giveKey(ServerPlayer player) {
        give(player, new ItemStack(ModItems.OL_MAYOR_KEY.get()));
    }

    public static long cod(ServerPlayer player) {
        return count(player, s -> s.is(Items.COD));
    }

    // a one-each thing this player already bought
    public static boolean soldOut(ServerPlayer player, Ware ware) {
        return ware.once() && player.getData(com.alexh.capitalism.core.ModAttachments.OL_MAYOR_BOUGHT.get()).contains(id(ware));
    }

    private static String id(Ware ware) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(ware.stack().get().getItem()).toString();
    }

    // Buys one thing from his trunk (with his key on you): pays its Raw Cod from the inventory.
    public static boolean buy(ServerPlayer player, int index) {
        if (!hasKey(player) || index < 0 || index >= TRUNK.size()) return false;
        Ware ware = TRUNK.get(index);
        if (soldOut(player, ware)) {
            player.sendSystemMessage(Component.literal("\"Only had the one for you, friend.\"").withStyle(ChatFormatting.RED));
            return false;
        }
        if (cod(player) < ware.cod()) {
            player.sendSystemMessage(Component.literal("You need " + ware.cod() + " Raw Cod on you.").withStyle(ChatFormatting.RED));
            return false;
        }
        take(player, s -> s.is(Items.COD), ware.cod());
        give(player, ware.stack().get());
        if (ware.once()) {
            List<String> bought = new ArrayList<>(player.getData(com.alexh.capitalism.core.ModAttachments.OL_MAYOR_BOUGHT.get()));
            bought.add(id(ware));
            player.setData(com.alexh.capitalism.core.ModAttachments.OL_MAYOR_BOUGHT.get(), List.copyOf(bought));
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.VILLAGER_TRADE, SoundSource.NEUTRAL, 0.6F, 0.7F);
        return true;
    }

    private static void say(ServerPlayer player, String line) {
        player.sendSystemMessage(Component.literal("[The Ol' Mayor] ").withStyle(ChatFormatting.GOLD)
            .append(Component.literal(line).withStyle(ChatFormatting.YELLOW)));
    }

    // Right-clicked him (or acted on his screen): their first meeting starts the story; sends what his screen shows.
    public static void open(ServerPlayer player) {
        Data data = Data.get(player.level().getServer());
        Progress progress = data.get(player.getUUID());
        if (progress == null) {
            setChapter(player, 0);
            progress = data.get(player.getUUID());
        }
        int at = progress.chapter();
        List<OlMayorPacket.Need> needs = new ArrayList<>();
        String title = "";
        List<String> story = EPILOGUE;
        String task = "";
        int reward = 0;
        boolean ready = false;
        int kind = OlMayorPacket.DELIVER;
        if (at < CHAPTERS.size()) {
            Chapter chapter = CHAPTERS.get(at);
            title = chapter.title();
            story = chapter.story();
            task = chapter.taskText();
            reward = chapter.rewardGold();
            kind = switch (chapter.task()) {
                case Deliver _ -> OlMayorPacket.DELIVER;
                case Hunt _ -> OlMayorPacket.HUNT;
                case Pay p -> OlMayorPacket.PAY + p.gold();
            };
            ready = true;
            for (Line line : lines(player, chapter, progress.count())) {
                needs.add(new OlMayorPacket.Need(line.what(), line.have(), line.need()));
                ready &= line.done();
            }
        }
        PacketDistributor.sendToPlayer(player, new OlMayorPacket(at, CHAPTERS.size(), title, story, task, needs, reward, ready, kind));
    }

    // Opened his trunk (with his key): his wares, and how much cod they've got on them.
    public static void openTrunk(ServerPlayer player) {
        List<OlMayorTrunkPacket.Ware> wares = new ArrayList<>();
        for (Ware w : TRUNK) wares.add(new OlMayorTrunkPacket.Ware(w.stack().get(), w.cod(), w.note(), soldOut(player, w)));
        PacketDistributor.sendToPlayer(player, new OlMayorTrunkPacket(wares, (int) cod(player)));
    }
}
