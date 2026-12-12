package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.cards.CardLadder;
import com.alexh.capitalism.cards.TradingCard;
import com.alexh.capitalism.core.ModItems;
import com.alexh.capitalism.network.MartPacket;
import com.alexh.capitalism.orders.OrderBoard;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Supplier;

// Daisy's Island Mart, the Friendly Mart (Friendsville.md > The Friendly Mart): fun things, only for Friendship Tokens
// (earned filling orders once the town is Best Friends with Friendsville, and granting the neighbours' wishes). Not
// gold, so not NpcPricing (like the Ol' Mayor's trunk and its Raw Cod). Nothing with effects.
// Nothing is always there: each calendar day she puts out ITEMS_A_DAY (8) things, picked fresh (the same for everyone:
// a seed from the day) from WARES and SPECIALS together.
//  - WARES: the everyday things (whetstones too): as many as you like on a day they're out.
//  - SPECIALS: better things, ONE EACH a player that day (gold-edged on the screen).
//  - Some days (PACK_CHANCE, 15%) a booster pack is one of the 8: 2 tokens, ONE for the whole server, first come,
//    first served. Usually the Base Set; now and then Miner Glory or End Stone, which only someone who's unlocked that
//    set at the Card Shop can buy (cards/CardLadder).
//  - One day in 200 (LEGENDARY_CHANCE, 0.5%) a Legendary Pack is one of the 8: 15 tokens, ONE for the whole server. What's sold is kept in MartStock, saved, so a restart doesn't
//    refill it.
public final class IslandMart {

    // one of Daisy's things: a pack, `stock` for the whole server on a day it's in; anything else, `stock` for each
    // player a day (0: as many as you like)
    public record Special(String id, Supplier<ItemStack> stack, int tokens, int stock, String note, TradingCard.@Nullable CardSet pack) {
        // its stock is for the whole server (a pack, the Legendary Pack), not each player
        boolean shared() {
            return this.pack != null || this == LEGENDARY;
        }
    }

    public static final List<Special> WARES = List.of(
        new Special("w1", () -> new ItemStack(Items.FIREWORK_ROCKET, 16), 1, 0, "For the beach party", null),
        new Special("w2", () -> new ItemStack(Items.NAME_TAG), 1, 0, "Name a friend", null),
        new Special("w3", () -> new ItemStack(ModItems.PINEAPPLE.get(), 8), 1, 0, "Fresh off the palms", null),
        new Special("w4", () -> new ItemStack(ModItems.COCONUT.get(), 4), 1, 0, "Crack one open", null),
        new Special("w5", () -> new ItemStack(Items.JUNGLE_SAPLING, 8), 1, 0, "Grow your own palms", null),
        new Special("w6", () -> new ItemStack(Items.SEA_PICKLE, 16), 1, 0, "Little lights for your pond", null),
        new Special("w7", () -> new ItemStack(Items.TUBE_CORAL_BLOCK, 16), 1, 0, "Reef in a box", null),
        new Special("w8", () -> new ItemStack(Items.CAKE), 1, 0, "Daisy's own recipe", null),
        new Special("w9", () -> new ItemStack(ModItems.WHETSTONE.get()), 1, 0, "Keep your blade sharp", null),
        new Special("w10", () -> new ItemStack(ModItems.PICKAXE_WHETSTONE.get()), 1, 0, "Keep your pickaxe sharp", null),
        new Special("w11", () -> new ItemStack(ModItems.ARMOR_WHETSTONE.get()), 1, 0, "Buff out the dents", null),
        new Special("w12", () -> new ItemStack(Items.SPYGLASS), 2, 0, "Spot the mainland", null),
        new Special("w13", () -> new ItemStack(Items.TROPICAL_FISH_BUCKET), 2, 0, "A friend for your fish tank", null),
        new Special("w14", () -> new ItemStack(Items.JUKEBOX), 2, 0, "Island tunes", null),
        new Special("w15", () -> new ItemStack(Items.MUSIC_DISC_CAT), 3, 0, "Daisy's favourite", null),
        new Special("w16", () -> new ItemStack(Items.AXOLOTL_BUCKET), 4, 0, "A pink little pal", null),
        new Special("w17", () -> new ItemStack(Items.TURTLE_SPAWN_EGG), 5, 0, "Hatched on our beach", null),
        new Special("w18", () -> new ItemStack(Items.PARROT_SPAWN_EGG), 6, 0, "A talking companion", null));

    // the better things: a little better, not too good (no effects: the meals are ones the Cook NPC sells too; a
    // token's worth about 1.5 gold, so the Banker never pays much more than their tokens are worth)
    public static final List<Special> SPECIALS = List.of(
        new Special("diamond", () -> new ItemStack(Items.DIAMOND), 1, 1, "Found on the beach!", null),
        new Special("iron", () -> new ItemStack(Items.IRON_INGOT, 8), 2, 1, "Off an old shipwreck", null),
        new Special("beef_rib", () -> new ItemStack(ModItems.MEAT_SLABS.get(com.alexh.capitalism.farmer.MeatCut.BEEF_RIB).get()), 3, 1, "A whole slab, uncut", null),
        new Special("pork_loin", () -> new ItemStack(ModItems.MEAT_SLABS.get(com.alexh.capitalism.farmer.MeatCut.PORK_LOIN).get()), 3, 1, "A whole slab, uncut", null),
        new Special("mutton_rack", () -> new ItemStack(ModItems.MEAT_SLABS.get(com.alexh.capitalism.farmer.MeatCut.MUTTON_RACK).get()), 3, 1, "A whole slab, uncut", null),
        new Special("chicken_breast", () -> new ItemStack(ModItems.MEAT_SLABS.get(com.alexh.capitalism.farmer.MeatCut.CHICKEN_BREAST).get()), 2, 1, "A whole slab, uncut", null),
        new Special("lamb_chops", () -> new ItemStack(ModItems.LAMB_CHOPS.get(), 3), 3, 1, "Daisy cooked too much", null),
        new Special("pot_pie", () -> new ItemStack(ModItems.CHICKEN_POT_PIE.get(), 3), 3, 1, "Still warm", null),
        new Special("chowder", () -> new ItemStack(ModItems.SEAFOOD_CHOWDER.get(), 3), 2, 1, "Fresh from the bay", null),
        new Special("cyan_terracotta", () -> named("cyan_glazed_terracotta", 64), 2, 1, "Island tiles", null),
        new Special("light_blue_terracotta", () -> named("light_blue_glazed_terracotta", 64), 2, 1, "Island tiles", null),
        new Special("lime_terracotta", () -> named("lime_glazed_terracotta", 64), 2, 1, "Island tiles", null),
        new Special("yellow_terracotta", () -> named("yellow_glazed_terracotta", 64), 2, 1, "Island tiles", null),
        new Special("glow_frames", () -> new ItemStack(Items.GLOW_ITEM_FRAME, 8), 2, 1, "For your trophy wall", null),
        new Special("nautilus", () -> new ItemStack(Items.NAUTILUS_SHELL, 2), 3, 1, "From the reef", null));

    // a vanilla item by its id
    static ItemStack named(String id, int count) {
        return new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(id)), count);
    }

    // the packs that can turn up (2 tokens, 1 in stock), by how often
    static final List<Special> PACKS = List.of(
        new Special("pack_base", () -> new ItemStack(ModItems.CARD_PACK_BASE.get()), 2, 1, "Only one! Don't tell Shellby", TradingCard.CardSet.BASE),
        new Special("pack_miner_glory", () -> new ItemStack(ModItems.CARD_PACK_MINER_GLORY.get()), 2, 1, "Only one! Don't tell Shellby", TradingCard.CardSet.MINER_GLORY),
        new Special("pack_end_stone", () -> new ItemStack(ModItems.CARD_PACK_END_STONE.get()), 2, 1, "Only one! Don't tell Shellby", TradingCard.CardSet.END_STONE));
    static final int[] PACK_WEIGHTS = {14, 4, 2};
    // one day in 200 (0.5%) a Legendary Pack (cards/CardItems.LegendaryPack) is one of the 8: 15 tokens, ONE for the
    // whole server
    static final Special LEGENDARY = new Special("pack_legendary", () -> new ItemStack(ModItems.CARD_PACK_LEGENDARY.get()), 15, 1, "Washed up in the night!", null);
    static final double LEGENDARY_CHANCE = 0.005;
    static final int ITEMS_A_DAY = 8;
    static final double PACK_CHANCE = 0.15;

    private IslandMart() {
    }

    // ── today's shelves ──────────────────────────────────────────────────

    // what's on the shelves on calendar day `day` (the same all day, for everyone): ITEMS_A_DAY things, a pack first
    // if there is one, then the specials (gold-edged) before the everyday things
    public static List<Special> specials(long day) {
        Random r = new Random(day * 0x5DEECE66DL + 0x1F2E3D);
        List<Special> out = new ArrayList<>();
        // (its own roll, from its own seed for the day)
        boolean legendary = new Random(day * 0x2545F4914F6CDD1DL + 0x7A11).nextDouble() < LEGENDARY_CHANCE;
        if (legendary) out.add(LEGENDARY);
        if (r.nextDouble() < PACK_CHANCE) {
            int total = 0;
            for (int w : PACK_WEIGHTS) total += w;
            int roll = r.nextInt(total);
            for (int i = 0; i < PACKS.size(); i++) {
                roll -= PACK_WEIGHTS[i];
                if (roll < 0) {
                    out.add(PACKS.get(i));
                    break;
                }
            }
        }
        List<Special> pool = new ArrayList<>(SPECIALS);
        pool.addAll(WARES);
        List<Special> picked = new ArrayList<>();
        while (out.size() + picked.size() < ITEMS_A_DAY && !pool.isEmpty()) picked.add(pool.remove(r.nextInt(pool.size())));
        picked.sort(java.util.Comparator.comparingInt(sp -> sp.stock > 0 ? 0 : 1));
        out.addAll(picked);
        return out;
    }

    // how many of each special have gone today, for the whole island (saved; starts over each day)
    public static final class MartStock extends SavedData {
        static final Codec<MartStock> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.optionalFieldOf("day", -1L).forGetter(s -> s.day),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("sold", Map.of()).forGetter(s -> s.sold)
        ).apply(i, (day, sold) -> {
            MartStock s = new MartStock();
            s.day = day;
            s.sold.putAll(sold);
            return s;
        }));
        static final SavedDataType<MartStock> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "island_mart_stock"), MartStock::new, CODEC);

        long day = -1;
        final Map<String, Integer> sold = new HashMap<>();

        static MartStock get(MinecraftServer server) {
            MartStock s = server.getDataStorage().computeIfAbsent(TYPE);
            long today = OrderBoard.today(server);
            if (s.day != today) {
                s.day = today;
                s.sold.clear();
                s.setDirty();
            }
            return s;
        }

        // a pack or the Legendary Pack: `stock` for the whole server; anything else: `stock` (1) for each player
        private static String key(Special sp, java.util.UUID buyer) {
            return sp.shared() ? sp.id : sp.id + "|" + buyer;
        }

        // -1: as many as you like
        int left(Special sp, java.util.UUID buyer) {
            if (sp.stock <= 0) return -1;
            return Math.max(0, sp.stock - this.sold.getOrDefault(key(sp, buyer), 0));
        }

        void sell(Special sp, java.util.UUID buyer) {
            if (sp.stock <= 0) return;
            this.sold.merge(key(sp, buyer), 1, Integer::sum);
            this.setDirty();
        }
    }

    // ── the shop ────────────────────────────────────────────────────────────

    static boolean token(ItemStack s) {
        return s.is(ModItems.FRIENDSHIP_TOKEN.get());
    }

    // The screen's list: today's 8 things (MartActionPacket's index counts through the same list, for the same day);
    // `special` (gold edge, how many left) for the ones with a limit
    static void open(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        MartStock stock = MartStock.get(server);
        List<MartPacket.Ware> wares = new ArrayList<>();
        for (Special sp : specials(stock.day)) {
            boolean locked = sp.pack != null && !CardLadder.unlocked(player, sp.pack);
            wares.add(new MartPacket.Ware(sp.stack.get(), sp.tokens, locked ? "Beat the Card Shop challengers first" : sp.note, stock.left(sp, player.getUUID()), sp.stock > 0, locked));
        }
        PacketDistributor.sendToPlayer(player, new MartPacket(wares, IslandNpcs.count(player, IslandMart::token), stock.day));
    }

    static boolean near(ServerPlayer player) {
        return !player.level().getEntitiesOfClass(IslandNpc.class, player.getBoundingBox().inflate(8),
            n -> n.role() == IslandNpc.Role.CLERK).isEmpty();
    }

    public static void handle(ServerPlayer player, int index, long day) {
        if (!near(player) || index < 0) return;
        MartStock stock = MartStock.get(player.level().getServer());
        if (day != stock.day) {
            // the day turned over while the screen was open: today's shelves, then they can choose again
            player.sendOverlayMessage(Component.literal("Daisy's put out today's things!"));
            open(player);
            return;
        }
        List<Special> specials = specials(stock.day);
        if (index >= specials.size()) return;
        Special sp = specials.get(index);
        int tokens = sp.tokens;
        if (sp.pack != null && !CardLadder.unlocked(player, sp.pack)) {
            player.sendOverlayMessage(Component.literal("Beat the Card Shop's challengers to unlock those packs first."));
            open(player);
            return;
        }
        if (stock.left(sp, player.getUUID()) == 0) {
            player.sendOverlayMessage(Component.literal(sp.shared() ? "Sold out! Daisy puts out new things every morning." : "One each a day! Daisy puts out new things every morning."));
            open(player);
            return;
        }
        if (IslandNpcs.count(player, IslandMart::token) < tokens) {
            player.sendOverlayMessage(Component.literal("You need " + tokens + " Friendship Token" + (tokens == 1 ? "" : "s") + "."));
            open(player);
            return;
        }
        IslandNpcs.take(player, IslandMart::token, tokens);
        stock.sell(sp, player.getUUID());
        IslandNpcs.give(player, sp.stack.get());
        player.level().playSound(null, player.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.8F, 1.2F);
        open(player);
    }
}
