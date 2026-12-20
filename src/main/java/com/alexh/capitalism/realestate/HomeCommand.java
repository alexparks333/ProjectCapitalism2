package com.alexh.capitalism.realestate;

import com.alexh.capitalism.Capitalism;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// /home <lot> (RealEstate.md > Going home): a player who owns or leases a lot in town can teleport to it, like a server's
// /home, but never as an escape:
//  - only from the Overworld (where the town is);
//  - not within COMBAT_TICKS (10 seconds) of fighting: hitting or being hit by a monster or another player;
//  - they stand still for WARMUP_TICKS (6 seconds) first: moving, being hurt or starting a fight calls it off.
// It lands on the lot's home spot (/home set, standing on the lot: its owner or tenant), or the middle of the lot on top.
// Plain /home goes to their only lot (or lists them if they have several).
@EventBusSubscriber(modid = Capitalism.MODID)
public final class HomeCommand {

    public static final int COMBAT_TICKS = 10 * 20;
    public static final int WARMUP_TICKS = 6 * 20;

    // the game tick each player last fought (hit or was hit by a monster or a player)
    private static final Map<UUID, Long> LAST_FIGHT = new HashMap<>();

    // a teleport counting down: where to, and from where they must not move
    private record Pending(String lot, Vec3 from, long startedAt) {
    }

    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    private HomeCommand() {
    }

    // the lots this player can /home to: ones they own or lease
    public static List<Property> lotsOf(MinecraftServer server, Player player) {
        return Properties.get(server).all().stream().filter(p -> p.ownedBy(player) || p.leasedTo(player)).toList();
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("home")
            .executes(c -> home(c.getSource().getPlayerOrException(), null))
            .then(Commands.literal("set").executes(c -> set(c.getSource().getPlayerOrException())))
            .then(Commands.argument("lot", StringArgumentType.word())
                .suggests((c, b) -> {
                    ServerPlayer p = c.getSource().getPlayer();
                    return SharedSuggestionProvider.suggest(p == null ? List.of() : lotsOf(c.getSource().getServer(), p).stream().map(l -> l.name).toList(), b);
                })
                .executes(c -> home(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "lot")))));
    }

    // ── fighting ──

    @SubscribeEvent
    public static void onHurt(LivingDamageEvent.Post event) {
        Entity attacker = event.getSource().getEntity();
        Entity victim = event.getEntity();
        long now = victim.level().getGameTime();
        // hit by a monster or a player
        if (victim instanceof ServerPlayer p && (attacker instanceof Enemy || (attacker instanceof Player && attacker != p))) LAST_FIGHT.put(p.getUUID(), now);
        // hitting a monster or a player
        if (attacker instanceof ServerPlayer p && attacker != victim && (victim instanceof Enemy || victim instanceof Player)) LAST_FIGHT.put(p.getUUID(), now);
        // any hurt calls off a countdown
        if (victim instanceof ServerPlayer p && PENDING.remove(p.getUUID()) != null) {
            p.sendOverlayMessage(Component.literal("Teleport cancelled: you were hurt.").withStyle(ChatFormatting.RED));
        }
    }

    // seconds left before they can /home (0: they can)
    public static int fightSeconds(ServerPlayer player) {
        Long at = LAST_FIGHT.get(player.getUUID());
        if (at == null) return 0;
        long left = at + COMBAT_TICKS - player.level().getGameTime();
        return left <= 0 ? 0 : (int) ((left + 19) / 20);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        PENDING.remove(event.getEntity().getUUID());
        LAST_FIGHT.remove(event.getEntity().getUUID());
    }

    // (tests) a /home counting down for this player
    static boolean pending(ServerPlayer player) {
        return PENDING.containsKey(player.getUUID());
    }

    // ── the command ──

    static int home(ServerPlayer player, @Nullable String name) {
        MinecraftServer server = player.level().getServer();
        List<Property> lots = lotsOf(server, player);
        if (lots.isEmpty()) return fail(player, "You don't own or lease a lot in town. A Real Estate Agent can sell or lease you one.");
        Property lot;
        if (name == null) {
            if (lots.size() > 1) {
                return fail(player, "You have " + lots.size() + " lots: /home " + String.join(" | /home ", lots.stream().map(l -> l.name).toList()));
            }
            lot = lots.getFirst();
        } else {
            lot = lots.stream().filter(l -> l.name.equalsIgnoreCase(name)).findFirst().orElse(null);
            if (lot == null) return fail(player, "You don't own or lease a lot called " + name + ".");
        }
        if (player.level().dimension() != Level.OVERWORLD) return fail(player, "You can only go home from the Overworld.");
        int fight = fightSeconds(player);
        if (fight > 0) return fail(player, "You've been fighting: wait " + fight + (fight == 1 ? " second" : " seconds") + " before going home.");
        PENDING.put(player.getUUID(), new Pending(lot.name, player.position(), player.level().getGameTime()));
        player.sendSystemMessage(Component.literal("Going home to " + lot.name + " in " + WARMUP_TICKS / 20 + " seconds. Don't move.").withStyle(ChatFormatting.GOLD));
        return 1;
    }

    // /home set: this spot is where /home lands on the lot they're standing in
    static int set(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        Property lot = Properties.at(player.level(), player.blockPosition());
        if (lot == null || !(lot.ownedBy(player) || lot.leasedTo(player))) return fail(player, "Stand on a lot you own or lease to set its home spot.");
        Properties.get(server).setHome(lot, player.blockPosition());
        player.sendSystemMessage(Component.literal("/home " + lot.name + " now brings you here.").withStyle(ChatFormatting.GREEN));
        return 1;
    }

    private static int fail(ServerPlayer player, String text) {
        player.sendSystemMessage(Component.literal(text).withStyle(ChatFormatting.RED));
        return 0;
    }

    // ── the countdown ──

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) return;
        MinecraftServer server = event.getServer();
        long now = server.overworld().getGameTime();
        for (var it = PENDING.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            Pending p = e.getValue();
            if (player == null || !player.isAlive()) {
                it.remove();
                continue;
            }
            String why = player.level().dimension() != Level.OVERWORLD ? "you left the Overworld"
                : player.position().distanceToSqr(p.from()) > 0.25 ? "you moved"
                : fightSeconds(player) > 0 ? "you're fighting" : null;
            if (why != null) {
                it.remove();
                player.sendOverlayMessage(Component.literal("Teleport cancelled: " + why + ".").withStyle(ChatFormatting.RED));
                continue;
            }
            long waited = now - p.startedAt();
            if (waited < WARMUP_TICKS) {
                if (waited % 20 == 0) player.sendOverlayMessage(Component.literal("Going home in " + (WARMUP_TICKS - waited) / 20 + "...").withStyle(ChatFormatting.GOLD));
                continue;
            }
            it.remove();
            Properties lots = Properties.get(server);
            Property lot = lots.byName(p.lot());
            if (lot == null || !(lot.ownedBy(player) || lot.leasedTo(player))) {
                player.sendOverlayMessage(Component.literal("Teleport cancelled: that lot isn't yours any more.").withStyle(ChatFormatting.RED));
                continue;
            }
            go(player, lots, lot);
        }
    }

    // to the lot's home spot, or the middle of it on top
    static void go(ServerPlayer player, Properties lots, Property lot) {
        player.stopRiding();
        BlockPos home = lots.home(lot);
        if (home != null) {
            player.level().getChunk(home.getX() >> 4, home.getZ() >> 4);
            player.teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
            player.fallDistance = 0;
        } else {
            com.alexh.capitalism.town.Town.teleportOnTop(player, (lot.minX + lot.maxX) / 2, (lot.minZ + lot.maxZ) / 2);
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 1.2F);
        player.sendOverlayMessage(Component.literal("Home: " + lot.name).withStyle(ChatFormatting.GREEN));
    }
}
