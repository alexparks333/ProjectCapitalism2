package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.core.ModBlocks;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.network.SlotPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// The Lucky Shell's slot machines (Friendsville.md > The Lucky Shell): three reels, a bet of 1, 5 or 10 gold. The
// server decides everything (the screen only spins to it). Each reel stops on a symbol by its weight (WEIGHTS, out of
// 40). Three alike pay PAYS times the bet; exactly two Shells pay 1.5x. Three Jackpots pay 50x AND the jackpot: all of
// it on a 10-gold bet, a tenth a gold of bet below that. 4% of every bet goes into the jackpot, shared by every machine;
// when it's won it starts again at SEED. About 90% of what's bet comes back over time (the house keeps the rest).
// Gambling isn't an NPC shop: nothing here goes through NpcPricing.
public final class SlotMachine {

    // the symbols, by index: what the screen draws (client/SlotScreen.ICONS) and their names
    public static final List<String> SYMBOLS = List.of("Shell", "Pineapple", "Coconut", "Fish", "Tiki", "Jackpot");
    public static final int[] WEIGHTS = {14, 10, 7, 4, 3, 2};
    public static final int[] PAYS = {5, 8, 15, 40, 100, 50};
    public static final int SHELL = 0, JACKPOT = 5;
    public static final List<Integer> BETS = List.of(1, 5, 10);
    static final double TO_JACKPOT = 0.04;
    // where the jackpot starts: at /admin world start (core/WorldStart), and again each time it's won
    static final long SEED = GoldMoney.fromGold(25);
    // no spinning faster than this: 2 seconds, a bit under the screen's shortest spin (about 2.6 s), so a player who
    // spins again as soon as the reels stop is never refused
    static final int COOLDOWN_TICKS = 40;
    static final int REACH = 6;

    private static final Map<UUID, Long> lastSpin = new HashMap<>();

    private SlotMachine() {
    }

    static int roll(RandomSource random) {
        int r = random.nextInt(40);
        for (int i = 0; i < WEIGHTS.length; i++) {
            r -= WEIGHTS[i];
            if (r < 0) return i;
        }
        return 0;
    }

    // what three reels pay on a bet (nuggets), the jackpot aside
    public static long pays(List<Integer> reels, long betNuggets) {
        int a = reels.get(0), b = reels.get(1), c = reels.get(2);
        if (a == b && b == c) return betNuggets * PAYS[a];
        int shells = (a == SHELL ? 1 : 0) + (b == SHELL ? 1 : 0) + (c == SHELL ? 1 : 0);
        return shells == 2 ? betNuggets * 3 / 2 : 0;
    }

    static boolean atMachine(ServerPlayer player) {
        BlockPos at = player.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-REACH, -2, -REACH), at.offset(REACH, 3, REACH))) {
            if (player.level().getBlockState(p).is(ModBlocks.SLOT_MACHINE.get())) return true;
        }
        return false;
    }

    static long jackpot(IslandData data) {
        if (data.jackpot() < SEED) data.jackpot(SEED);
        return data.jackpot();
    }

    // the game's starting (core/WorldStart.start): the jackpot back to its seed, whatever playtesting left in it
    public static void resetJackpot(net.minecraft.server.MinecraftServer server) {
        IslandData.get(server).jackpot(SEED);
    }

    public static void open(ServerPlayer player) {
        IslandData data = IslandData.get(player.level().getServer());
        PacketDistributor.sendToPlayer(player, new SlotPacket(jackpot(data), GoldMoney.carried(player), false, List.of(0, 0, 0), 0, false));
    }

    public static void spin(ServerPlayer player, int bet) {
        // a refused spin still answers (an unspun packet), so the screen's reels stop instead of waiting forever
        if (!BETS.contains(bet) || !atMachine(player)) {
            open(player);
            return;
        }
        long now = player.level().getGameTime();
        Long last = lastSpin.get(player.getUUID());
        if (last != null && now - last < COOLDOWN_TICKS) {
            open(player);
            return;
        }
        long stake = GoldMoney.fromGold(bet);
        if (!GoldMoney.take(player, stake)) {
            player.sendSystemMessage(Component.literal("🎰 You need " + bet + " gold on you to spin.").withStyle(ChatFormatting.RED));
            open(player);
            return;
        }
        lastSpin.put(player.getUUID(), now);
        IslandData data = IslandData.get(player.level().getServer());
        long pot = jackpot(data) + Math.round(stake * TO_JACKPOT);
        RandomSource random = player.getRandom();
        List<Integer> reels = List.of(roll(random), roll(random), roll(random));
        long won = pays(reels, stake);
        boolean hit = reels.get(0) == JACKPOT && reels.get(1) == JACKPOT && reels.get(2) == JACKPOT;
        if (hit) {
            long share = pot * bet / 10;
            won += share;
            pot -= share;
            com.alexh.capitalism.core.Notices.broadcast(player.level().getServer(), com.alexh.capitalism.core.Notices.Kind.CASINO, Component.literal("🎰 JACKPOT! " + player.getGameProfile().name()
                + " hit the Lucky Shell jackpot in Friendsville for " + GoldMoney.format(won) + "!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
            player.level().playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        data.jackpot(Math.max(SEED, pot));
        if (won > 0) GoldMoney.give(player, won);
        player.level().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.6F, 1.4F);
        PacketDistributor.sendToPlayer(player, new SlotPacket(data.jackpot(), GoldMoney.carried(player), true, reels, won, hit));
    }

    public static void forget(UUID player) {
        lastSpin.remove(player);
    }
}
