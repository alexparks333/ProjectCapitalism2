package com.alexh.capitalism.town;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModAttachments;
import com.alexh.capitalism.player.ThirstData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

// The Mayoral Blessing (OlMayor.md: read the book from the Ol' Mayor's Old Trunk): for good, even through death
// (ModAttachments.MAYORAL_BLESSING is kept on death). While a blessed player is in the town area (the protected town
// center, any height: Town.protectedArea, Overworld), every EVERY_TICKS they get back half a heart, half a drumstick and
// half a water drop, each up to its full bar (a bar a Poor diet or Low purity lowered stays lowered).
@EventBusSubscriber(modid = Capitalism.MODID)
public final class MayoralBlessing {

    // every 5 seconds
    public static final int EVERY_TICKS = 100;

    private MayoralBlessing() {
    }

    public static boolean has(Player player) {
        return player.getData(ModAttachments.MAYORAL_BLESSING.get());
    }

    // false if they had it already
    public static boolean give(ServerPlayer player) {
        if (has(player)) return false;
        player.setData(ModAttachments.MAYORAL_BLESSING.get(), true);
        return true;
    }

    public static boolean inTown(Player player) {
        return player.level().dimension() == Level.OVERWORLD && Town.protectedArea().contains(player.blockPosition());
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % EVERY_TICKS != 0) return;
        if (!player.isAlive() || !has(player) || !inTown(player)) return;
        restore(player);
    }

    // one helping: half a heart, half a drumstick, half a water drop (each only up to its full bar)
    static void restore(ServerPlayer player) {
        if (player.getHealth() < player.getMaxHealth()) player.heal(1.0F);
        ThirstData thirst = player.getData(ModAttachments.THIRST.get());
        FoodData food = player.getFoodData();
        if (food.getFoodLevel() < thirst.foodCap) food.setFoodLevel(food.getFoodLevel() + 1);
        if (thirst.getThirstF() < thirst.thirstCap) thirst.restore(Math.min(1.0F, thirst.thirstCap - thirst.getThirstF()));
    }
}
