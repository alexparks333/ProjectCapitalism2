package com.alexh.capitalism.cases;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModItems;
import com.alexh.capitalism.network.CasePacket;
import com.alexh.capitalism.network.CaseSpinPacket;
import net.minecraft.ChatFormatting;
import com.alexh.capitalism.librarian.Skill;
import com.alexh.capitalism.librarian.SkillBookItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

// Grandpa Phoenix's crates (Cases.md). The crates are BLOCKS (cases/CrateBlock) an admin puts in his locked Terrorist
// Room (behind the Terrorist Room Door). Every crate has its own key (each its own price in his Key Shop,
// cases/PhoenixQuest); opening one uses up one of its keys, never the crate. Right-click a crate (with the Terrorist Room
// Key on you): its prizes by tier (client/CaseScreen); Open: the
// server picks the prize and sends a reel of items to spin (the prize at WIN_INDEX). The prize is handed over when the
// player claims it, or by itself when the spin's long over (PENDING, also on logout). Covert or better is announced.
// To change what's in a crate, its key's price or the odds: Kind's lists and Tier's weights (one place).
@EventBusSubscriber(modid = Capitalism.MODID)
public final class Crates {

    // the tiers, rarest last; weight = chance out of 10000 (the odds of the real thing)
    public enum Tier {
        MIL_SPEC("Mil-Spec", 0x4B69FF, 7992),
        RESTRICTED("Restricted", 0x8847FF, 1598),
        CLASSIFIED("Classified", 0xD32CE6, 320),
        COVERT("Covert", 0xEB4B4B, 64),
        RARE_SPECIAL("Rare Special", 0xE4AE39, 26);

        public final String label;
        public final int color;
        public final int weight;

        Tier(String label, int color, int weight) {
            this.label = label;
            this.color = color;
            this.weight = weight;
        }
    }

    // his one locked room: the Terrorist Room, behind the Terrorist Room Door (cases/RoomDoorBlock); Boot Camp gives its key
    public static final String ROOM_KEY_NAME = "Terrorist Room Key";

    // has the Terrorist Room Key anywhere in their inventory
    public static boolean hasRoomKey(ServerPlayer player) {
        return count(player, ModItems.TERRORIST_ROOM_KEY.get()) > 0;
    }

    public record Prize(Supplier<ItemStack> stack, Tier tier) {
    }

    private static Prize p(Tier tier, Supplier<Item> item, int count) {
        return new Prize(() -> new ItemStack(item.get(), count), tier);
    }

    private static Prize p(Tier tier, Supplier<Item> item) {
        return p(tier, item, 1);
    }

    // `gold` gold (shown as that many gold ingots, named "500 Gold"; paid as gold blocks and ingots: give)
    private static Prize gold(Tier tier, int gold) {
        return new Prize(() -> {
            ItemStack stack = new ItemStack(Items.GOLD_INGOT, gold);
            stack.set(net.minecraft.core.component.DataComponents.ITEM_NAME, Component.literal(String.format("%,d", gold) + " Gold"));
            return stack;
        }, tier);
    }

    // a Skin Kit of this skin (always Classified)
    private static Prize kit(WeaponSkins.Skin skin) {
        return new Prize(() -> WeaponSkins.kit(skin), Tier.CLASSIFIED);
    }

    // an item with an enchantment on it (even one it can't normally take: a crossbow with Knockback flings what its
    // bolts hit). Prizes are only made on the server.
    static ItemStack enchanted(Item item, ResourceKey<Enchantment> enchantment, int level) {
        ItemStack stack = new ItemStack(item);
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) stack.enchant(server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment), level);
        return stack;
    }

    // an Enchanted Book with one random enchantment (any that turns up in loot), at a random level. Prizes are only made
    // on the server.
    static ItemStack randomBook() {
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return book;
        RandomSource random = RandomSource.create();
        var all = server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
            .getTagOrEmpty(net.minecraft.tags.EnchantmentTags.ON_RANDOM_LOOT);
        List<net.minecraft.core.Holder<Enchantment>> pool = new ArrayList<>();
        for (var h : all) pool.add(h);
        if (pool.isEmpty()) return book;
        net.minecraft.core.Holder<Enchantment> pick = pool.get(random.nextInt(pool.size()));
        int level = 1 + random.nextInt(pick.value().getMaxLevel());
        var stored = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
        stored.set(pick, level);
        book.set(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
        return book;
    }

    // a Great lesson book: one of the Librarian's rare lessons, at level II (Delicate; LibrarianBooks.md)
    static ItemStack greatLesson() {
        List<Skill> great = new ArrayList<>();
        for (Skill s : Skill.values()) if (s.rare && !s.trait && !s.instant && !s.bloodMoon()) great.add(s);
        Skill pick = great.get(RandomSource.create().nextInt(great.size()));
        return SkillBookItem.write(new ItemStack(ModItems.SKILL_BOOK.get()), pick, true);
    }

    // the kinds of crate (CaseActionPacket and his shop send the ordinal: add new ones at the END). keyFairNuggets: its key's
    // fair price in NUGGETS (his price: x1.5, no discounts, NpcPricing.keyPrice: 61 = 10.2 gold). Each key costs 2 gold more than its crate pays
    // at the Banker on average (10,000 simulated rolls and the exact odds agree): keys never print money (Economy.md
    // version 11; re-check when the Banker's prices or a crate's prizes change).
    public enum Kind {
        // Grandpa Phoenix's own things are spread through his crates, each in ONE crate only: every crate has its own weapon skin (a Skin Kit,
        // Classified); the Grenade Recipe (Supply), the Great lesson book (Blood Moon), Phoenix's Headwrap (Purge), the Firebird
        // Sword and Bow and the Karambit (Bomb Site), Phoenix Wings and the Butterfly Knife (the Stash)
        SUPPLY("Supply Crate", "Supply Key", 61, () -> ModItems.SUPPLY_CRATE.get(), () -> ModItems.SUPPLY_KEY.get(), List.of(
            p(Tier.MIL_SPEC, () -> Items.ARROW, 16),
            p(Tier.MIL_SPEC, () -> Items.GUNPOWDER, 12),
            p(Tier.MIL_SPEC, () -> Items.COOKED_BEEF, 12),
            p(Tier.MIL_SPEC, () -> Items.IRON_INGOT, 6),
            p(Tier.MIL_SPEC, () -> Items.TNT, 3),
            p(Tier.RESTRICTED, () -> Items.CROSSBOW),
            p(Tier.RESTRICTED, () -> Items.SHIELD),
            p(Tier.RESTRICTED, () -> Items.DIAMOND, 2),
            p(Tier.CLASSIFIED, () -> Items.ENDER_PEARL, 8),
            p(Tier.CLASSIFIED, () -> Items.DIAMOND, 6),
            p(Tier.CLASSIFIED, () -> ModItems.GRENADE_RECIPE.get()),
            kit(WeaponSkins.Skin.DESERT_CAMO),
            p(Tier.COVERT, () -> Items.TOTEM_OF_UNDYING),
            p(Tier.COVERT, () -> Items.NETHERITE_INGOT),
            p(Tier.RARE_SPECIAL, () -> ModItems.FUN_WISHING_STAR.get()),
            p(Tier.RARE_SPECIAL, () -> ModItems.MOLTEN_SOCKET.get()))),
        BLOOD("Blood Moon Crate", "Blood Moon Key", 50, () -> ModItems.BLOOD_CRATE.get(), () -> ModItems.BLOOD_KEY.get(), List.of(
            p(Tier.MIL_SPEC, () -> ModItems.BLOOD_SHARD.get(), 4),
            p(Tier.MIL_SPEC, () -> Items.BONE, 16),
            p(Tier.MIL_SPEC, () -> Items.REDSTONE, 24),
            p(Tier.MIL_SPEC, () -> Items.ARROW, 24),
            p(Tier.RESTRICTED, () -> ModItems.BLOOD_SHARD.get(), 12),
            p(Tier.RESTRICTED, () -> Items.DIAMOND, 3),
            p(Tier.CLASSIFIED, () -> Items.DIAMOND, 5),
            p(Tier.CLASSIFIED, () -> ModItems.BLOOD_SHARD.get(), 32),
            kit(WeaponSkins.Skin.CRIMSON),
            new Prize(Crates::greatLesson, Tier.CLASSIFIED),
            p(Tier.CLASSIFIED, () -> ModItems.RETURN_TO_FEAR.get()),
            p(Tier.COVERT, () -> Items.NETHERITE_INGOT),
            p(Tier.COVERT, () -> Items.TOTEM_OF_UNDYING),
            p(Tier.RARE_SPECIAL, () -> ModItems.CHANGING_STAR.get()))),
        PURGE("Purge Crate", "Purge Key", 55, () -> ModItems.PURGE_CRATE.get(), () -> ModItems.PURGE_KEY.get(), List.of(
            p(Tier.MIL_SPEC, () -> Items.ARROW, 32),
            p(Tier.MIL_SPEC, () -> Items.TNT, 4),
            p(Tier.MIL_SPEC, () -> Items.IRON_INGOT, 8),
            p(Tier.MIL_SPEC, () -> Items.COOKED_PORKCHOP, 12),
            p(Tier.RESTRICTED, () -> Items.IRON_SWORD),
            p(Tier.RESTRICTED, () -> Items.CROSSBOW),
            p(Tier.RESTRICTED, () -> Items.SHIELD),
            p(Tier.CLASSIFIED, () -> Items.DIAMOND_SWORD),
            p(Tier.CLASSIFIED, () -> Items.DIAMOND_HELMET),
            kit(WeaponSkins.Skin.PURGE_NIGHT),
            p(Tier.COVERT, () -> Items.TOTEM_OF_UNDYING),
            p(Tier.COVERT, () -> Items.NETHERITE_INGOT),
            p(Tier.COVERT, () -> ModItems.PHOENIX_HEADWRAP.get()),
            p(Tier.RARE_SPECIAL, () -> ModItems.ESSENTIAL_WISHING_STAR.get()))),
        WATERLOGGED("Waterlogged Crate", "Waterlogged Key", 33, () -> ModItems.WATERLOGGED_CRATE.get(), () -> ModItems.WATERLOGGED_KEY.get(), List.of(
            p(Tier.MIL_SPEC, () -> Items.COD, 8),
            p(Tier.MIL_SPEC, () -> Items.INK_SAC, 8),
            p(Tier.MIL_SPEC, () -> Items.PRISMARINE_SHARD, 12),
            p(Tier.MIL_SPEC, () -> Items.KELP, 24),
            p(Tier.RESTRICTED, () -> Items.NAUTILUS_SHELL, 2),
            p(Tier.RESTRICTED, () -> Items.NAME_TAG),
            p(Tier.CLASSIFIED, () -> Items.HEART_OF_THE_SEA),
            p(Tier.CLASSIFIED, () -> Items.DIAMOND, 5),
            kit(WeaponSkins.Skin.ABYSSAL),
            new Prize(() -> net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION, net.minecraft.world.item.alchemy.Potions.LONG_WATER_BREATHING), Tier.CLASSIFIED),
            new Prize(() -> new ItemStack(Items.GOLD_INGOT, 100), Tier.COVERT),     // 100 gold (paid as gold: Crates.give)
            p(Tier.RARE_SPECIAL, () -> Items.TRIDENT),
            p(Tier.RARE_SPECIAL, () -> ModItems.MOLTEN_SOCKET.get()))),
        // the rarest two
        BOMB_SITE("Bomb Site Crate", "Bomb Site Key", 42, () -> ModItems.BOMB_SITE_CRATE.get(), () -> ModItems.BOMB_SITE_KEY.get(), List.of(
            p(Tier.MIL_SPEC, () -> Items.TNT, 4),
            p(Tier.MIL_SPEC, () -> Items.GUNPOWDER, 2),
            p(Tier.MIL_SPEC, () -> Items.ROTTEN_FLESH, 8),
            p(Tier.MIL_SPEC, () -> Items.ENDER_PEARL),
            p(Tier.RESTRICTED, () -> Items.IRON_CHESTPLATE),
            p(Tier.RESTRICTED, () -> Items.IRON_SWORD),
            p(Tier.CLASSIFIED, () -> Items.DIAMOND, 6),
            new Prize(() -> enchanted(Items.CROSSBOW, Enchantments.KNOCKBACK, 2), Tier.CLASSIFIED),
            kit(WeaponSkins.Skin.DEMOLITION),
            p(Tier.COVERT, () -> Items.NETHERITE_INGOT),
            new Prize(WeaponSkins::firebirdSword, Tier.RARE_SPECIAL),
            new Prize(WeaponSkins::firebirdBow, Tier.RARE_SPECIAL),
            p(Tier.RARE_SPECIAL, () -> ModItems.KARAMBIT.get()))),
        STASH("Phoenix's Stash", "Stash Key", 90, () -> ModItems.STASH_CRATE.get(), () -> ModItems.STASH_KEY.get(), List.of(
            p(Tier.MIL_SPEC, () -> Items.IRON_INGOT, 10),
            p(Tier.MIL_SPEC, () -> Items.DIAMOND),
            p(Tier.MIL_SPEC, () -> Items.ENDER_PEARL, 4),
            new Prize(Crates::randomBook, Tier.RESTRICTED),
            p(Tier.RESTRICTED, () -> Items.DIAMOND_SWORD),
            p(Tier.RESTRICTED, () -> Items.DIAMOND_LEGGINGS),
            p(Tier.CLASSIFIED, () -> Items.NETHERITE_INGOT),
            kit(WeaponSkins.Skin.GOLD_LEAF),
            p(Tier.COVERT, () -> Items.NETHERITE_INGOT, 3),
            p(Tier.COVERT, () -> ModItems.MOLTEN_SOCKET.get()),
            p(Tier.RARE_SPECIAL, () -> ModItems.PHOENIX_WINGS.get()),
            p(Tier.RARE_SPECIAL, () -> ModItems.BUTTERFLY_KNIFE.get()))),
        // the Gamble Case: all gold. A key is 84 nuggets fair (14 gold, no discounts: NpcPricing.keyPrice); on
        // average a case pays about 8.8, 5 gold under the key, so the house always keeps its edge (it can't print gold),
        // but 1 in 400 pays 400 or 800. Its mission (High Roller): mine 25 gold ore.
        GAMBLE("Gamble Case", "Gamble Key", 84, () -> ModItems.GAMBLE_CRATE.get(), () -> ModItems.GAMBLE_KEY.get(), List.of(
            gold(Tier.MIL_SPEC, 1), gold(Tier.MIL_SPEC, 2), gold(Tier.MIL_SPEC, 4), gold(Tier.MIL_SPEC, 6),
            gold(Tier.RESTRICTED, 12), gold(Tier.RESTRICTED, 16),
            gold(Tier.CLASSIFIED, 35), gold(Tier.CLASSIFIED, 50),
            gold(Tier.COVERT, 120), gold(Tier.COVERT, 200),
            gold(Tier.RARE_SPECIAL, 400), gold(Tier.RARE_SPECIAL, 800)));

        public final String label;
        public final String keyLabel;
        public final int keyFairNuggets;
        // the crate's block item (cases/CrateBlock), and its key
        public final Supplier<Item> crate;
        public final Supplier<Item> key;
        public final List<Prize> prizes;

        Kind(String label, String keyLabel, int keyFairNuggets, Supplier<Item> crate, Supplier<Item> key, List<Prize> prizes) {
            this.label = label;
            this.keyLabel = keyLabel;
            this.keyFairNuggets = keyFairNuggets;
            this.crate = crate;
            this.key = key;
            this.prizes = prizes;
        }

        public static Kind byIndex(int index) {
            Kind[] all = values();
            return index < 0 || index >= all.length ? null : all[index];
        }
    }

    // the reel: this many items, the prize at WIN_INDEX (the rest are only for show, rolled with the same odds)
    public static final int REEL = 48;
    public static final int WIN_INDEX = 40;
    // how long the client spins (CaseScreen); the prize is handed over by itself a few seconds after
    public static final int SPIN_TICKS = 140;
    private static final int GRACE_TICKS = 100;
    // how close to the crate they must stay to open it
    private static final double REACH = 6.0;

    // a prize picked but not handed over yet
    private record Pending(ItemStack stack, Tier tier, Kind kind, int due) {
    }

    private static final Map<UUID, Pending> PENDING = new HashMap<>();
    // the crate each player last looked into (its screen's Open opens that one)
    private static final Map<UUID, BlockPos> LOOKING = new HashMap<>();

    private Crates() {
    }

    // ── rolling ──

    // a tier by the weights (only tiers this crate has), then one of its prizes
    public static Prize roll(Kind kind, RandomSource random) {
        int total = 0;
        for (Tier t : Tier.values()) if (has(kind, t)) total += t.weight;
        int r = random.nextInt(total);
        Tier pick = Tier.MIL_SPEC;
        for (Tier t : Tier.values()) {
            if (!has(kind, t)) continue;
            if (r < t.weight) {
                pick = t;
                break;
            }
            r -= t.weight;
        }
        List<Prize> in = new ArrayList<>();
        for (Prize p : kind.prizes) if (p.tier() == pick) in.add(p);
        return in.get(random.nextInt(in.size()));
    }

    private static boolean has(Kind kind, Tier tier) {
        for (Prize p : kind.prizes) if (p.tier() == tier) return true;
        return false;
    }

    // ── inventory ──

    static int count(ServerPlayer player, Item item) {
        int n = 0;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(item)) n += stack.getCount();
        }
        return n;
    }

    private static void takeOne(ServerPlayer player, Item item) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(item)) {
                stack.shrink(1);
                inventory.setChanged();
                return;
            }
        }
    }

    static void give(ServerPlayer player, ItemStack stack) {
        // a gold prize (e.g. 100 gold) is paid as gold: blocks, then ingots (GoldMoney), never one oversized stack
        if (stack.is(Items.GOLD_INGOT)) {
            com.alexh.capitalism.economy.GoldMoney.give(player, com.alexh.capitalism.economy.GoldMoney.fromGold(stack.getCount()));
            stack.setCount(0);
            return;
        }
        if (!player.getInventory().add(stack) || !stack.isEmpty()) player.drop(stack, false, Prediction.SERVER_ONLY);
    }

    public static int keys(ServerPlayer player, Kind kind) {
        return count(player, kind.key.get());
    }

    // an op in Creative goes anywhere
    static boolean admin(ServerPlayer player) {
        return player.isCreative() && player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    // may use his crates: has the Terrorist Room Key (or is an op in Creative)
    public static boolean mayUse(ServerPlayer player) {
        return hasRoomKey(player) || admin(player);
    }

    // ── the screen ──

    // (a crate right-clicked: cases/CrateBlock) what's in it and how many of its keys they've got; Open opens THIS crate
    public static void preview(ServerPlayer player, Kind kind, BlockPos at) {
        LOOKING.put(player.getUUID(), at.immutable());
        send(player, kind);
    }

    private static void send(ServerPlayer player, Kind kind) {
        List<CasePacket.PrizeView> prizes = new ArrayList<>();
        for (Prize p : kind.prizes) prizes.add(new CasePacket.PrizeView(p.stack().get(), p.tier().ordinal()));
        PacketDistributor.sendToPlayer(player, new CasePacket(kind.ordinal(), kind.label, kind.keyLabel, prizes, keys(player, kind)));
    }

    // ── actions (CaseActionPacket) ──
    public static final int OPEN = 0;
    public static final int CLAIM = 1;

    public static void handle(ServerPlayer player, int action, int kindIndex) {
        switch (action) {
            case OPEN -> {
                Kind kind = Kind.byIndex(kindIndex);
                BlockPos at = LOOKING.get(player.getUUID());
                // only the crate they looked into, still there, still in reach
                if (kind == null || at == null || !(player.level().getBlockState(at).getBlock() instanceof CrateBlock crate)
                    || crate.kind != kind || player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(at)) > REACH * REACH) return;
                open(player, kind);
            }
            case CLAIM -> claim(player);
            default -> {
            }
        }
    }

    // Opens a crate of this kind: takes one of its keys, picks the prize, sends the reel. Null if they can't (no key, no
    // room key, or a prize still waiting to be claimed).
    public static Prize open(ServerPlayer player, Kind kind) {
        if (PENDING.containsKey(player.getUUID())) claim(player);
        if (!mayUse(player)) {
            player.sendOverlayMessage(Component.literal("You need the " + ROOM_KEY_NAME + ".").withStyle(ChatFormatting.RED));
            return null;
        }
        if (keys(player, kind) < 1) {
            player.sendOverlayMessage(Component.literal("You need a " + kind.keyLabel + ". Grandpa Phoenix cuts them...").withStyle(ChatFormatting.RED));
            return null;
        }
        takeOne(player, kind.key.get());
        RandomSource random = player.getRandom();
        Prize won = roll(kind, random);
        ItemStack stack = won.stack().get();
        List<ItemStack> reel = new ArrayList<>();
        List<Integer> tiers = new ArrayList<>();
        for (int i = 0; i < REEL; i++) {
            Prize shown = i == WIN_INDEX ? won : roll(kind, random);
            reel.add(i == WIN_INDEX ? stack.copy() : shown.stack().get());
            tiers.add(shown.tier().ordinal());
        }
        int due = player.level().getServer().getTickCount() + SPIN_TICKS + GRACE_TICKS;
        PENDING.put(player.getUUID(), new Pending(stack, won.tier(), kind, due));
        BlockPos at = LOOKING.getOrDefault(player.getUUID(), player.blockPosition());
        player.level().playSound(null, at, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.8F, 0.7F);
        player.level().playSound(null, at, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.6F, 0.8F);
        PacketDistributor.sendToPlayer(player, new CaseSpinPacket(reel, tiers, WIN_INDEX, random.nextFloat()));
        return won;
    }

    // hands over their waiting prize (if any); a Covert or Rare Special is announced to everyone
    public static boolean claim(ServerPlayer player) {
        Pending pending = PENDING.remove(player.getUUID());
        if (pending == null) return false;
        ItemStack shown = pending.stack().copy();
        give(player, pending.stack());
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5F,
            pending.tier().ordinal() >= Tier.COVERT.ordinal() ? 1.3F : 1.0F);
        if (pending.tier().ordinal() >= Tier.COVERT.ordinal()) {
            Component item = shown.getHoverName().copy().withStyle(s -> s.withColor(TextColor.fromRgb(pending.tier().color)).withBold(true));
            com.alexh.capitalism.core.Notices.broadcast(player.level().getServer(), com.alexh.capitalism.core.Notices.Kind.CRATES, Component.literal("📦 " + player.getGameProfile().name()
                    + " opened a " + pending.kind().label + " and got ").withStyle(ChatFormatting.GOLD)
                .append(shown.getCount() > 1 ? Component.literal(shown.getCount() + "x ").withStyle(ChatFormatting.GOLD) : Component.empty())
                .append(item)
                .append(Component.literal(" (" + pending.tier().label + ")!").withStyle(ChatFormatting.GOLD)), false);
        }
        return true;
    }

    // (tests) whether they've a prize waiting
    public static boolean pending(ServerPlayer player) {
        return PENDING.containsKey(player.getUUID());
    }

    // nobody waits forever: the prize goes to them once the spin's long over
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) return;
        MinecraftServer server = event.getServer();
        int now = server.getTickCount();
        for (UUID id : List.copyOf(PENDING.keySet())) {
            Pending p = PENDING.get(id);
            if (p == null || now < p.due()) continue;
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            // (dead: it waits till they're back, or the prize would go into the inventory they just lost)
            if (player != null && !player.isDeadOrDying()) claim(player);
            else if (player == null) PENDING.remove(id);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            claim(player);
            LOOKING.remove(player.getUUID());
        }
    }
}
