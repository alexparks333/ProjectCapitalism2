package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.core.ModItems;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.orders.OrderBoard;
import com.alexh.capitalism.orders.OrderCatalogue;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import java.util.List;

// Friendsville's neighbours (Friendsville.md > The people): Coral, Sandy and Old Marlin each want one thing a day
// (from the Order Board's catalogue, OrderCatalogue: anything any job makes), paying a quarter more than the Order
// Board would and a Friendship Token. Right-click one to hear what they want today (and how much of it you have);
// sneak + right-click to hand it over. First come, first served: once someone's granted it, they're happy till tomorrow.
public final class IslandWishes {

    // pay over the Order Board's
    static final double BONUS = 1.25;

    private IslandWishes() {
    }

    public record Wish(OrderCatalogue.Entry entry, int count, long pay, String why) {
        public OrderBoard.Line line() {
            return new OrderBoard.Line(this.entry.key(), this.count);
        }
    }

    private static final List<String> WHY = List.of("for a picnic on the beach", "to surprise my sister on the mainland",
        "for the harbour festival", "because the last storm took mine", "for my grandkids' visit", "to trade with the next boat in",
        "for my little garden by the sea", "to fix up the old lighthouse", "for the Friendsville bake-off", "just because it'd make me happy");

    // what this neighbour wants today (the same all day, for everyone)
    public static Wish today(MinecraftServer server, IslandNpc.Role role) {
        long day = OrderBoard.today(server);
        RandomSource random = RandomSource.create(day * 7919L + role.ordinal() * 104729L + 17);
        List<OrderCatalogue.Entry> pool = OrderCatalogue.all().stream().filter(e -> e.real() && OrderCatalogue.pay(e, e.min()) > 0).toList();
        OrderCatalogue.Entry entry = pool.get(random.nextInt(pool.size()));
        int count = entry.min() + random.nextInt(entry.max() - entry.min() + 1);
        long pay = OrderCatalogue.wholeGold(OrderCatalogue.pay(entry, count) * BONUS, 0);
        return new Wish(entry, count, pay, WHY.get(random.nextInt(WHY.size())));
    }

    public static boolean granted(MinecraftServer server, IslandNpc.Role role) {
        Long done = IslandData.get(server).wishDone.get(role.id);
        return done != null && done == OrderBoard.today(server);
    }

    static void talk(ServerPlayer player, IslandNpc npc, IslandNpc.Role role, boolean give) {
        MinecraftServer server = player.level().getServer();
        if (granted(server, role)) {
            npc.say(player, "You folks already made my day! Come see me tomorrow, I'm sure I'll need something.");
            return;
        }
        Wish wish = today(server, role);
        String what = wish.count + " " + OrderCatalogue.name(wish.entry.key());
        int have = Math.min(wish.count, OrderBoard.has(player, wish.line()));
        if (!give || have < wish.count) {
            npc.say(player, "I'd love " + what + " " + wish.why + ". I'll pay " + GoldMoney.format(wish.pay) + " and a Friendship Token!");
            player.sendSystemMessage(Component.literal("  You have " + have + "/" + wish.count + "." + (have >= wish.count
                ? " Sneak + right-click to hand it over." : "")).withStyle(have >= wish.count ? ChatFormatting.GREEN : ChatFormatting.GRAY));
            return;
        }
        OrderBoard.take(player, wish.line());
        GoldMoney.give(player, wish.pay);
        IslandNpcs.give(player, new ItemStack(ModItems.FRIENDSHIP_TOKEN.get()));
        IslandData data = IslandData.get(server);
        data.wishDone.put(role.id, OrderBoard.today(server));
        data.setDirty();
        player.level().playSound(null, npc.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1.0F, 1.0F);
        npc.say(player, "Oh, you angel! Here: " + GoldMoney.format(wish.pay) + " and a Friendship Token. Don't spend it all at Daisy's!");
    }
}
