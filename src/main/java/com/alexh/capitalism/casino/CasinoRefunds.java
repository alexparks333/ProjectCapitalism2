package com.alexh.capitalism.casino;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.economy.GoldMoney;
import com.mojang.serialization.Codec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// Gold a Big Wheel owed players who were offline when it was taken down (WheelBlockEntity.refundAll: their bets, their
// winnings, what it was keeping for them). Saved with the world; paid the moment they log in.
@EventBusSubscriber(modid = Capitalism.MODID)
public class CasinoRefunds extends SavedData {

    static final Codec<CasinoRefunds> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG)
        .xmap(m -> {
            CasinoRefunds r = new CasinoRefunds();
            r.owed.putAll(m);
            return r;
        }, r -> Map.copyOf(r.owed));
    static final SavedDataType<CasinoRefunds> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "casino_refunds"), CasinoRefunds::new, CODEC);

    final Map<UUID, Long> owed = new HashMap<>();

    public static CasinoRefunds get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    // gold (nuggets) to give this player: now if they're on, else when they next log in
    public static void pay(MinecraftServer server, UUID player, long nuggets) {
        if (nuggets <= 0) return;
        ServerPlayer p = server.getPlayerList().getPlayer(player);
        if (p != null) {
            GoldMoney.give(p, nuggets);
            p.sendSystemMessage(Component.literal("A Big Wheel was taken down: " + GoldMoney.format(nuggets) + " of yours is back.").withStyle(ChatFormatting.YELLOW));
            return;
        }
        CasinoRefunds r = get(server);
        r.owed.merge(player, nuggets, Long::sum);
        r.setDirty();
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        CasinoRefunds r = get(player.level().getServer());
        Long due = r.owed.remove(player.getUUID());
        if (due == null || due <= 0) return;
        r.setDirty();
        GoldMoney.give(player, due);
        player.sendSystemMessage(Component.literal("A Big Wheel was taken down while you were away: " + GoldMoney.format(due) + " of yours is back.")
            .withStyle(ChatFormatting.YELLOW));
    }
}
