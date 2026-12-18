package com.alexh.capitalism.event;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.CapitalismConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

// Bosses get tougher the more players fight them together (Events.md > Fighting together). The boss's health never
// changes; the damage it takes is divided by a multiplier: 1 fighter x1, 2 x1.75, 3 x2.5... (+bossExtraFighterHealth for
// each fighter past the first, at most bossMaxFighters counted). A fighter: a player (Survival / Adventure, alive) who
// hit it in the last minute and is still within 64 blocks of it. Leave, die or stop hitting for a minute and it's
// easier for the rest straight away, its health bar untouched. Pets, mobs and fire never count as fighters (their
// damage is divided like everyone's).
// The bosses: the Blood Moon's three (BloodMoonBoss), the Sand Crab, the Megalodon.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class BossFighters {

    public static final int WINDOW_TICKS = 60 * 20;     // hit it in the last minute
    public static final double RANGE = 64.0;           // and still this near it

    // each boss: who hit it, when (game time)
    private static final Map<LivingEntity, Map<UUID, Long>> HITS = new WeakHashMap<>();
    // each boss: how many fighters it was last told to have (to say so when it changes)
    private static final Map<LivingEntity, Integer> TOLD = new WeakHashMap<>();

    private BossFighters() {
    }

    public static boolean isBoss(LivingEntity e) {
        return e instanceof BloodMoonBoss || e instanceof com.alexh.capitalism.friendsville.SandCrab
            || e instanceof com.alexh.capitalism.friendsville.Megalodon;
    }

    // how much tougher it is with this many fighters (1 = normal)
    public static double multiplier(int fighters) {
        int n = Math.max(1, Math.min(fighters, CapitalismConfig.BOSS_MAX_FIGHTERS.get()));
        return 1.0 + CapitalismConfig.BOSS_EXTRA_FIGHTER_HEALTH.get() * (n - 1);
    }

    // a player hit it
    public static void record(LivingEntity boss, ServerPlayer player) {
        HITS.computeIfAbsent(boss, b -> new HashMap<>()).put(player.getUUID(), boss.level().getGameTime());
    }

    // (tests) a hit at this game time
    public static void recordAt(LivingEntity boss, ServerPlayer player, long gameTime) {
        HITS.computeIfAbsent(boss, b -> new HashMap<>()).put(player.getUUID(), gameTime);
    }

    // the players fighting it right now (stale ones dropped)
    public static List<ServerPlayer> fighters(LivingEntity boss) {
        List<ServerPlayer> out = new ArrayList<>();
        Map<UUID, Long> hits = HITS.get(boss);
        if (hits == null || boss.level().getServer() == null) return out;
        long now = boss.level().getGameTime();
        hits.entrySet().removeIf(e -> now - e.getValue() > WINDOW_TICKS);
        for (UUID id : hits.keySet()) {
            ServerPlayer p = boss.level().getServer().getPlayerList().getPlayer(id);
            if (p == null || !p.isAlive() || p.isCreative() || p.isSpectator() || p.level() != boss.level()) continue;
            if (p.distanceToSqr(boss) > RANGE * RANGE) continue;
            out.add(p);
        }
        return out;
    }

    // (tests) forget who hit it
    public static void forget(LivingEntity boss) {
        HITS.remove(boss);
        TOLD.remove(boss);
    }

    // (after armor: the hit it really takes is divided, so 2.5x is 2.5x whatever its armor; LOW: after the other
    // damage changes, crits and gems)
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onBossHurt(LivingDamageEvent.Pre event) {
        LivingEntity boss = event.getEntity();
        if (boss.level().isClientSide() || !isBoss(boss)) return;
        if (event.getSource().getEntity() instanceof ServerPlayer p && !p.isCreative() && !p.isSpectator()) record(boss, p);
        List<ServerPlayer> fighters = fighters(boss);
        int n = fighters.size();
        double mult = multiplier(n);
        if (mult > 1.0) event.setNewDamage((float) (event.getNewDamage() / mult));
        // tell the fighters when the count changes
        int counted = Math.max(1, Math.min(n, CapitalismConfig.BOSS_MAX_FIGHTERS.get()));
        Integer told = TOLD.put(boss, counted);
        if (told != null && told == counted || told == null && counted == 1) return;
        Component msg = counted > 1
            ? Component.literal("⚔ " + counted + " fighters: the " + boss.getName().getString() + " is " + Math.round(mult * 100) + "% as tough")
                .withStyle(ChatFormatting.GOLD)
            : Component.literal("⚔ Fighting alone: the " + boss.getName().getString() + " is back to normal").withStyle(ChatFormatting.GRAY);
        for (ServerPlayer p : fighters) p.sendOverlayMessage(msg);
    }
}
