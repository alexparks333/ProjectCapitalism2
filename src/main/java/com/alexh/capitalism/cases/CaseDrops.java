package com.alexh.capitalism.cases;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.event.BloodMoon;
import com.alexh.capitalism.event.BloodMoonBoss;
import com.alexh.capitalism.event.Purge;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;

// Crate keys found around the world (Cases.md): OFF (FOUND_KEYS). Keys are only BOUGHT, in Grandpa Phoenix's Key Shop
// (and given for his Boot Camp and missions). When on, now and then one turned up:
//  - a monster a player kills: now and then a Supply Key (on a Blood Moon night: a Blood Moon Key, more often)
//  - a Blood Moon boss: always a Blood Moon Key for whoever finishes it
//  - a player killed by a player during The Purge: sometimes a Purge Key
//  - fishing: now and then a Waterlogged Key
//  - a bounty turned in (bounty/Bounties.turnIn): now and then a Supply Key
// The chances: the constants below (one place).
@EventBusSubscriber(modid = Capitalism.MODID)
public final class CaseDrops {

    // keys turning up in the world at all (off: keys are only bought)
    public static final boolean FOUND_KEYS = false;
    public static final double MONSTER_CHANCE = 0.003;
    public static final double BLOOD_MOON_CHANCE = 0.015;
    public static final double PURGE_CHANCE = 0.10;
    public static final double FISHING_CHANCE = 0.005;
    public static final double BOUNTY_CHANCE = 0.10;

    private CaseDrops() {
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!FOUND_KEYS) return;
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel level) || !(event.getSource().getEntity() instanceof ServerPlayer killer)) return;
        Crates.Kind kind = null;
        if (dead instanceof BloodMoonBoss) kind = Crates.Kind.BLOOD;
        else if (dead instanceof ServerPlayer && dead != killer && Purge.isActive()) {
            if (level.getRandom().nextDouble() < PURGE_CHANCE) kind = Crates.Kind.PURGE;
        } else if (dead instanceof Enemy) {
            boolean bloodMoon = BloodMoon.isActive(level);
            if (level.getRandom().nextDouble() < (bloodMoon ? BLOOD_MOON_CHANCE : MONSTER_CHANCE)) {
                kind = bloodMoon ? Crates.Kind.BLOOD : Crates.Kind.SUPPLY;
            }
        }
        if (kind == null) return;
        dead.spawnAtLocation(level, new ItemStack(kind.key.get()));
        dropped(killer, kind, "dropped");
    }

    @SubscribeEvent
    public static void onFished(ItemFishedEvent event) {
        if (!FOUND_KEYS) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.getRandom().nextDouble() >= FISHING_CHANCE) return;
        Crates.give(player, new ItemStack(Crates.Kind.WATERLOGGED.key.get()));
        dropped(player, Crates.Kind.WATERLOGGED, "came up on your line");
    }

    // (bounty/Bounties.turnIn) a bounty paid
    public static void bountyPaid(ServerPlayer player) {
        if (!FOUND_KEYS) return;
        if (player.getRandom().nextDouble() >= BOUNTY_CHANCE) return;
        Crates.give(player, new ItemStack(Crates.Kind.SUPPLY.key.get()));
        dropped(player, Crates.Kind.SUPPLY, "was thrown in with your pay");
    }

    private static void dropped(ServerPlayer player, Crates.Kind kind, String how) {
        player.sendOverlayMessage(Component.literal("📦 A " + kind.keyLabel + " " + how + "!").withStyle(ChatFormatting.GOLD));
        player.level().playSound(null, player.blockPosition(), SoundEvents.CHEST_LOCKED, SoundSource.PLAYERS, 0.7F, 1.2F);
    }
}
