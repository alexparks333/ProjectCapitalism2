package com.alexh.capitalism.fishing;

import com.alexh.capitalism.core.ModAttachments;
import com.alexh.capitalism.core.ModItems;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

// A player's Fisherman's Collection (Fishing.md > The Collection; the Fisherman's Collection tab): every rare catch
// they have fished up themselves, how many and the heaviest. Recorded only when they land one (RareCatchModifier.land:
// the player holding the rod); buying, being given, picking up or spawning one doesn't count, and selling or mounting
// one never takes it off. All 15 caught: the Fisherman gives the Shrimp Boat and an Essential Wishing Star, once ever (`claimed`; separate
// from the Blood Merchant's star). Kept through death; synced to its player (ModAttachments.CATCH_COLLECTION).
public class CatchCollection {

    public record Entry(int count, float heaviest) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("count").forGetter(Entry::count),
            Codec.FLOAT.optionalFieldOf("heaviest", 0.0F).forGetter(Entry::heaviest)
        ).apply(i, Entry::new));
    }

    public static final MapCodec<CatchCollection> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        Codec.unboundedMap(Codec.STRING, Entry.CODEC).optionalFieldOf("caught", Map.of()).forGetter(CatchCollection::byId),
        Codec.BOOL.optionalFieldOf("claimed", false).forGetter(c -> c.claimed),
        Codec.BOOL.optionalFieldOf("island_claimed", false).forGetter(c -> c.islandClaimed)
    ).apply(i, CatchCollection::new));

    public static final StreamCodec<ByteBuf, CatchCollection> STREAM_CODEC = StreamCodec.of(
        (buf, c) -> {
            ByteBufCodecs.VAR_INT.encode(buf, c.caught.size());
            for (var e : c.caught.entrySet()) {
                ByteBufCodecs.STRING_UTF8.encode(buf, e.getKey().id);
                ByteBufCodecs.VAR_INT.encode(buf, e.getValue().count());
                ByteBufCodecs.FLOAT.encode(buf, e.getValue().heaviest());
            }
            ByteBufCodecs.BOOL.encode(buf, c.claimed);
            ByteBufCodecs.BOOL.encode(buf, c.islandClaimed);
        },
        buf -> {
            CatchCollection c = new CatchCollection();
            int n = ByteBufCodecs.VAR_INT.decode(buf);
            for (int i = 0; i < n; i++) {
                RareCatch kind = RareCatch.byId(ByteBufCodecs.STRING_UTF8.decode(buf));
                int count = ByteBufCodecs.VAR_INT.decode(buf);
                float heaviest = ByteBufCodecs.FLOAT.decode(buf);
                if (kind != null) c.caught.put(kind, new Entry(count, heaviest));
            }
            c.claimed = ByteBufCodecs.BOOL.decode(buf);
            c.islandClaimed = ByteBufCodecs.BOOL.decode(buf);
            return c;
        });

    private final Map<RareCatch, Entry> caught = new EnumMap<>(RareCatch.class);
    private boolean claimed;
    // Salty's Logbook (Friendsville's catches, RareCatch.ISLAND): its prize claimed
    private boolean islandClaimed;

    public CatchCollection() {
    }

    private CatchCollection(Map<String, Entry> byId, boolean claimed, boolean islandClaimed) {
        byId.forEach((id, e) -> {
            RareCatch kind = RareCatch.byId(id);
            if (kind != null) this.caught.put(kind, e);
        });
        this.claimed = claimed;
        this.islandClaimed = islandClaimed;
    }

    private Map<String, Entry> byId() {
        Map<String, Entry> out = new HashMap<>();
        this.caught.forEach((k, e) -> out.put(k.id, e));
        return out;
    }

    public static int total() {
        return RareCatch.MAINLAND.size();
    }

    public Entry get(RareCatch kind) {
        return this.caught.get(kind);
    }

    public boolean has(RareCatch kind) {
        return this.caught.containsKey(kind);
    }

    public int count() {
        return (int) this.caught.keySet().stream().filter(k -> !k.island()).count();
    }

    public boolean complete() {
        return this.count() >= total();
    }

    public boolean claimed() {
        return this.claimed;
    }

    // ── Salty's Logbook: the same record, Friendsville's catches (RareCatch.ISLAND, the postcard and the chest too) ──

    public static int islandTotal() {
        return RareCatch.ISLAND.size();
    }

    public int islandCount() {
        return (int) this.caught.keySet().stream().filter(RareCatch::island).count();
    }

    public boolean islandComplete() {
        return this.islandCount() >= islandTotal();
    }

    public boolean islandClaimed() {
        return this.islandClaimed;
    }

    // ── on the server ──

    public static CatchCollection of(ServerPlayer player) {
        return player.getData(ModAttachments.CATCH_COLLECTION.get());
    }

    // `player` fished one up (weight 0 for the bottle and the chest)
    public static void record(ServerPlayer player, RareCatch kind, float weight) {
        CatchCollection c = of(player);
        Entry old = c.caught.get(kind);
        c.caught.put(kind, new Entry(old == null ? 1 : old.count() + 1, Math.max(weight, old == null ? 0 : old.heaviest())));
        player.setData(ModAttachments.CATCH_COLLECTION.get(), c);   // saves and sends it to them
        if (old == null && kind.island()) {
            player.sendSystemMessage(Component.literal("📖 New for Salty's Logbook: " + kind.title + " (" + c.islandCount() + " / " + islandTotal() + ")")
                .withStyle(ChatFormatting.AQUA));
        } else if (old == null) {
            player.sendSystemMessage(Component.literal("🎣 New for your collection: " + kind.title + " (" + c.count() + " / " + total() + ")")
                .withStyle(ChatFormatting.DARK_AQUA));
        }
    }

    // the prize: all caught, not claimed yet -> the Shrimp Boat and an Essential Wishing Star, a fanfare, everyone told. False if not.
    public static boolean claim(ServerPlayer player) {
        CatchCollection c = of(player);
        if (!c.complete() || c.claimed) return false;
        c.claimed = true;
        player.setData(ModAttachments.CATCH_COLLECTION.get(), c);
        // the Shrimp Boat (boats/ShrimpBoat: fish caught aboard come up x2) and an Essential Wishing Star
        for (ItemStack prize : new ItemStack[]{new ItemStack(ModItems.SHRIMP_BOAT.get()), new ItemStack(ModItems.ESSENTIAL_WISHING_STAR.get())}) {
            if (!player.getInventory().add(prize)) player.drop(prize, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        player.sendSystemMessage(Component.literal("🦐 The Fisherman hands you the keys to his old Shrimp Boat: fish caught aboard her come up two at a time!")
            .withStyle(ChatFormatting.AQUA));
        var level = player.level();
        level.playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1.0, player.getZ(), 60, 0.6, 0.8, 0.6, 0.3);
        level.sendParticles(ParticleTypes.FIREWORK, player.getX(), player.getY() + 1.5, player.getZ(), 30, 0.5, 0.6, 0.5, 0.15);
        com.alexh.capitalism.core.Notices.broadcast(player.level().getServer(), com.alexh.capitalism.core.Notices.Kind.FISHING, Component.literal("🎣 " + player.getGameProfile().name()
            + " completed the Fisherman's Collection!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
        return true;
    }

    // Salty's Logbook prize: all of Friendsville's catches, not claimed yet -> the Outrigger Canoe, ISLAND_GOLD and ISLAND_TOKENS
    // Friendship Tokens, ISLAND_LEGENDARY Legendary Packs (cards/CardItems.LegendaryPack), a fanfare, everyone told. False if not.
    public static final int ISLAND_TOKENS = 25, ISLAND_LEGENDARY = 3;
    public static final long ISLAND_GOLD = 100L * com.alexh.capitalism.economy.GoldMoney.INGOT;

    public static boolean claimIsland(ServerPlayer player) {
        CatchCollection c = of(player);
        if (!c.islandComplete() || c.islandClaimed) return false;
        c.islandClaimed = true;
        player.setData(ModAttachments.CATCH_COLLECTION.get(), c);
        for (ItemStack prize : new ItemStack[]{new ItemStack(ModItems.OUTRIGGER_CANOE.get()), new ItemStack(ModItems.FRIENDSHIP_TOKEN.get(), ISLAND_TOKENS),
            new ItemStack(ModItems.CARD_PACK_LEGENDARY.get(), ISLAND_LEGENDARY)}) {
            if (!player.getInventory().add(prize)) player.drop(prize, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        com.alexh.capitalism.economy.GoldMoney.give(player, ISLAND_GOLD);
        player.sendSystemMessage(Component.literal("🛶 Salty hands you his own Outrigger Canoe (fish caught from her come up two at a time!) and " + ISLAND_LEGENDARY + " Legendary Packs, and " + (ISLAND_GOLD / com.alexh.capitalism.economy.GoldMoney.INGOT) + " gold!")
            .withStyle(ChatFormatting.AQUA));
        var level = player.level();
        level.playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0F, 1.1F);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1.0, player.getZ(), 60, 0.6, 0.8, 0.6, 0.3);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1.5, player.getZ(), 30, 0.6, 0.6, 0.6, 0.1);
        com.alexh.capitalism.core.Notices.broadcast(player.level().getServer(), com.alexh.capitalism.core.Notices.Kind.FISHING, Component.literal("📖 " + player.getGameProfile().name()
            + " filled Salty's Logbook in Friendsville!").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), false);
        return true;
    }

    // (admin) forget the Fisherman's Collection, its prize included (only by /admin npc fisherman collection <player>
    // reset); Salty's Logbook (the island catches, its prize) is kept
    public static void reset(ServerPlayer player) {
        CatchCollection c = of(player);
        CatchCollection fresh = new CatchCollection();
        c.caught.forEach((k, e) -> {
            if (k.island()) fresh.caught.put(k, e);
        });
        fresh.islandClaimed = c.islandClaimed;
        player.setData(ModAttachments.CATCH_COLLECTION.get(), fresh);
    }

    // (admin) forget Salty's Logbook only: the island catches and its prize (/admin npc salty logbook <player> reset)
    public static void resetIsland(ServerPlayer player) {
        CatchCollection c = of(player);
        CatchCollection fresh = new CatchCollection();
        c.caught.forEach((k, e) -> {
            if (!k.island()) fresh.caught.put(k, e);
        });
        fresh.claimed = c.claimed;
        player.setData(ModAttachments.CATCH_COLLECTION.get(), fresh);
    }
}
