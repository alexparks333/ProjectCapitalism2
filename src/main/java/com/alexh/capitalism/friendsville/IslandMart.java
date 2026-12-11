package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.core.ModItems;
import com.alexh.capitalism.network.MartPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

// The Friendly Mart (Friendsville.md > The Friendly Mart): Daisy sells fun things, only for Friendship Tokens (earned
// filling orders once the town is Best Friends with Friendsville, and granting the neighbours' wishes). Not gold, so not
// NpcPricing (like the Ol' Mayor's trunk and its Raw Cod). Nothing with effects, nothing that makes money.
public final class IslandMart {

    public record Ware(Supplier<ItemStack> stack, int tokens, String note) {
    }

    public static final List<Ware> WARES = List.of(
        new Ware(() -> new ItemStack(Items.FIREWORK_ROCKET, 16), 1, "For the beach party"),
        new Ware(() -> new ItemStack(Items.NAME_TAG), 1, "Name a friend"),
        new Ware(() -> new ItemStack(ModItems.PINEAPPLE.get(), 8), 1, "Fresh off the palms"),
        new Ware(() -> new ItemStack(ModItems.COCONUT.get(), 4), 1, "Crack one open"),
        new Ware(() -> new ItemStack(Items.JUNGLE_SAPLING, 8), 1, "Grow your own palms"),
        new Ware(() -> new ItemStack(Items.SEA_PICKLE, 16), 1, "Little lights for your pond"),
        new Ware(() -> new ItemStack(Items.TUBE_CORAL_BLOCK, 16), 1, "Reef in a box"),
        new Ware(() -> new ItemStack(Items.CAKE), 1, "Daisy's own recipe"),
        new Ware(() -> new ItemStack(Items.SPYGLASS), 2, "Spot the mainland"),
        new Ware(() -> new ItemStack(Items.TROPICAL_FISH_BUCKET), 2, "A friend for your fish tank"),
        new Ware(() -> new ItemStack(Items.JUKEBOX), 2, "Island tunes"),
        new Ware(() -> new ItemStack(Items.MUSIC_DISC_CAT), 3, "Daisy's favourite"),
        new Ware(() -> new ItemStack(Items.AXOLOTL_BUCKET), 4, "A pink little pal"),
        new Ware(() -> new ItemStack(Items.TURTLE_SPAWN_EGG), 5, "Hatched on our beach"),
        new Ware(() -> new ItemStack(Items.PARROT_SPAWN_EGG), 6, "A talking companion"));

    private IslandMart() {
    }

    static boolean token(ItemStack s) {
        return s.is(ModItems.FRIENDSHIP_TOKEN.get());
    }

    static void open(ServerPlayer player) {
        List<MartPacket.Ware> wares = new ArrayList<>();
        for (Ware w : WARES) wares.add(new MartPacket.Ware(w.stack.get(), w.tokens, w.note));
        PacketDistributor.sendToPlayer(player, new MartPacket(wares, IslandNpcs.count(player, IslandMart::token)));
    }

    static boolean near(ServerPlayer player) {
        return !player.level().getEntitiesOfClass(IslandNpc.class, player.getBoundingBox().inflate(8),
            n -> n.role() == IslandNpc.Role.CLERK).isEmpty();
    }

    public static void handle(ServerPlayer player, int index) {
        if (!near(player) || index < 0 || index >= WARES.size()) return;
        Ware w = WARES.get(index);
        if (IslandNpcs.count(player, IslandMart::token) < w.tokens) {
            player.sendOverlayMessage(net.minecraft.network.chat.Component.literal("You need " + w.tokens + " Friendship Token" + (w.tokens == 1 ? "" : "s") + "."));
            open(player);
            return;
        }
        IslandNpcs.take(player, IslandMart::token, w.tokens);
        IslandNpcs.give(player, w.stack.get());
        player.level().playSound(null, player.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.8F, 1.2F);
        open(player);
    }
}
