package com.alexh.capitalism.cards;

import com.alexh.capitalism.core.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

// The challengers' ladder (Friendsville.md > The Challengers): who of the four (Challenger) a player has beaten, kept
// for good (ModAttachments.CARD_LADDER, a bit each). They're beaten in order. The Base Set's packs sell from the start;
// beating the first two unlocks Miner Glory's at Shellby's, the last two End Stone's.
public final class CardLadder {

    private CardLadder() {
    }

    public static boolean beat(ServerPlayer sp, Challenger c) {
        return (sp.getData(ModAttachments.CARD_LADDER) & (1 << c.tier())) != 0;
    }

    // how far up the ladder they are: the challengers beaten in a row from the first (0 to 4)
    public static int level(ServerPlayer sp) {
        int n = 0;
        for (Challenger c : Challenger.values()) if (c != Challenger.SHELLBY && beat(sp, c)) n = c.tier();
        return n;
    }

    // which set's packs Shellby sells them: the Base Set's always, Miner Glory's after the first two, End Stone's after all four
    public static boolean unlocked(ServerPlayer sp, TradingCard.CardSet set) {
        return switch (set) {
            case BASE -> true;
            case MINER_GLORY -> beat(sp, Challenger.BOBBY) && beat(sp, Challenger.HOLLY);
            case END_STONE -> beat(sp, Challenger.NIGEL) && beat(sp, Challenger.SLEEVES);
        };
    }

    // the same from the bits alone (ModAttachments.CARD_LADDER: the shop screen gets them, NpcShopMenu)
    public static boolean unlocked(int bits, TradingCard.CardSet set) {
        return switch (set) {
            case BASE -> true;
            case MINER_GLORY -> (bits & (1 << Challenger.BOBBY.tier())) != 0 && (bits & (1 << Challenger.HOLLY.tier())) != 0;
            case END_STONE -> (bits & (1 << Challenger.NIGEL.tier())) != 0 && (bits & (1 << Challenger.SLEEVES.tier())) != 0;
        };
    }

    // what a locked set's packs say in the shop
    public static String unlockHint(TradingCard.CardSet set) {
        return switch (set) {
            case BASE -> "";
            case MINER_GLORY -> "Beat Booster Bobby and Holo Holly to unlock";
            case END_STONE -> "Beat Netdeck Nigel and Grandmaster Sleeves to unlock";
        };
    }

    // which set an item in his shop belongs to (a pack or a box), or null
    public static TradingCard.@org.jspecify.annotations.Nullable CardSet setOf(net.minecraft.world.item.Item item) {
        if (item instanceof CardItems.Pack p) return p.set;
        if (item instanceof CardItems.Box b) return b.set;
        return null;
    }

    // Right-clicking a challenger in the Card Shop: play them (if they've beaten the one before), or hear about them
    public static void challenge(ServerPlayer sp, Challenger c, BlockPos at) {
        Challenger before = Challenger.values()[c.tier() - 1];
        if (before != Challenger.SHELLBY && !beat(sp, before)) {
            // one at a time, in order: the first they haven't beaten
            Challenger next = Challenger.BOBBY;
            for (Challenger o : Challenger.values()) if (o != Challenger.SHELLBY && !beat(sp, o)) { next = o; break; }
            say(sp, c, "Not so fast! Beat " + before.title + " first. Then we'll talk.");
            sp.sendSystemMessage(Component.literal("Challengers go in order: Booster Bobby, Holo Holly, Netdeck Nigel, Grandmaster Sleeves. You're up against " + next.title + ".").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (CardGame.inGame(sp)) {
            CardGame.start(sp, at, c);
            return;
        }
        if (beat(sp, c)) say(sp, c, "A rematch? Sure. " + c.blurb);
        else say(sp, c, "You want to play me? " + c.blurb);
        CardGame.start(sp, at, c);
    }

    // after a game: a win against a challenger moves them up
    static void won(ServerPlayer sp, Challenger c) {
        if (c == Challenger.SHELLBY || beat(sp, c)) return;
        boolean mg = unlocked(sp, TradingCard.CardSet.MINER_GLORY), es = unlocked(sp, TradingCard.CardSet.END_STONE);
        sp.setData(ModAttachments.CARD_LADDER, sp.getData(ModAttachments.CARD_LADDER) | (1 << c.tier()));
        sp.sendSystemMessage(Component.literal("You beat " + c.title + "! (" + c.tier() + " of 4)").withStyle(ChatFormatting.GOLD));
        if (!mg && unlocked(sp, TradingCard.CardSet.MINER_GLORY)) unlock(sp, TradingCard.CardSet.MINER_GLORY);
        if (!es && unlocked(sp, TradingCard.CardSet.END_STONE)) unlock(sp, TradingCard.CardSet.END_STONE);
        if (c.tier() < 4) {
            Challenger next = Challenger.values()[c.tier() + 1];
            sp.sendSystemMessage(Component.literal("Next up: " + next.title + ", at the Card Shop.").withStyle(ChatFormatting.GRAY));
        }
    }

    private static void unlock(ServerPlayer sp, TradingCard.CardSet set) {
        sp.sendSystemMessage(Component.literal("Unlocked: " + set.title + "! Shellby sells its booster packs now.").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        sp.level().playSound(null, sp.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8F, 1.0F);
    }

    // admins (/admin cards ladder): set how many they've beaten, in order
    public static void set(ServerPlayer sp, int beaten) {
        int bits = 0;
        for (int t = 1; t <= beaten; t++) bits |= 1 << t;
        sp.setData(ModAttachments.CARD_LADDER, bits);
    }

    private static void say(ServerPlayer sp, Challenger c, String line) {
        sp.sendSystemMessage(Component.literal(c.title + ": ").withStyle(ChatFormatting.AQUA).append(Component.literal(line).withStyle(ChatFormatting.WHITE)));
    }
}
