package com.alexh.capitalism.designer;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.calendar.Calendar;
import com.alexh.capitalism.core.ModAttachments;
import com.alexh.capitalism.core.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.TradeWithVillagerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jspecify.annotations.Nullable;

// The Rich Wife (Designer.md > The Gender Hat), the rarest Gender Hat look: she wants a Gold Ingot a day. Among her trades
// there's always 1 Gold Ingot -> Loyalty (once a day). The day she got the hat is free; after that, every calendar day
// she must be paid: if a whole day goes by without it, she packs her bags the next morning and leaves for good (gone in
// a puff, the players near her told). On an unpaid evening she nags whoever's near. Her paid day is saved on her
// (ModAttachments.RICH_WIFE_PAID); she checks every 5 seconds while her chunk is loaded (so away from her, she leaves
// when you come back).
@EventBusSubscriber(modid = Capitalism.MODID)
public final class RichWife {

    public static final int CHECK_TICKS = 100;
    public static final double TELL_RANGE = 32.0;

    private RichWife() {
    }

    public static boolean is(Villager villager) {
        return VillagerLook.of(villager) == VillagerLook.RICH_WIFE;
    }

    // the calendar day (the overworld's clock)
    public static long today(net.minecraft.world.level.Level level) {
        return Math.floorDiv(Calendar.clock(level), Calendar.DAY_TICKS);
    }

    public static long paidDay(Villager villager) {
        return villager.getData(ModAttachments.RICH_WIFE_PAID);
    }

    // She just got the hat: today's on the house, and her Loyalty trade is up
    public static void married(Villager villager) {
        villager.setData(ModAttachments.RICH_WIFE_PAID, today(villager.level()));
        loyaltyOffer(villager);
    }

    // her 1 Gold Ingot -> Loyalty trade (added if a job change wiped her trades), or null
    public static @Nullable MerchantOffer loyaltyOffer(Villager villager) {
        MerchantOffers offers = villager.getOffers();
        for (MerchantOffer offer : offers) {
            if (offer.getResult().is(ModItems.LOYALTY.get())) return offer;
        }
        MerchantOffer offer = new MerchantOffer(new ItemCost(Items.GOLD_INGOT, 1), new ItemStack(ModItems.LOYALTY.get()), 1, 0, 0.0F);
        offers.add(offer);
        return offer;
    }

    @SubscribeEvent
    public static void onTrade(TradeWithVillagerEvent event) {
        if (!(event.getAbstractVillager() instanceof Villager villager) || !is(villager)) return;
        if (!event.getMerchantOffer().getResult().is(ModItems.LOYALTY.get())) return;
        paid(villager);
        if (event.getEntity() instanceof ServerPlayer player) {
            player.sendSystemMessage(Component.literal("💋 " + villager.getName().getString() + ": Thanks, sugar. I'll stay... for now.").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    public static void paid(Villager villager) {
        villager.setData(ModAttachments.RICH_WIFE_PAID, today(villager.level()));
        if (villager.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.HEART, villager.getX(), villager.getY() + 2.2, villager.getZ(), 5, 0.4, 0.3, 0.4, 0.0);
            level.playSound(null, villager.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0F, 1.3F);
        }
    }

    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Villager villager) || villager.tickCount % CHECK_TICKS != 0) return;
        if (!(villager.level() instanceof ServerLevel level) || !is(villager)) return;
        check(villager, level);
    }

    // Every 5 seconds: leave if a whole day went unpaid; nag on an unpaid evening; her Loyalty trade ready again each new day
    public static void check(Villager villager, ServerLevel level) {
        long today = today(level);
        long paid = paidDay(villager);
        if (today > paid + 1) {
            leave(villager, level);
            return;
        }
        MerchantOffer offer = loyaltyOffer(villager);
        if (offer != null && paid < today && offer.getUses() > 0) offer.resetUses();
        long timeOfDay = Math.floorMod(Calendar.clock(level), Calendar.DAY_TICKS);
        if (paid < today && timeOfDay >= 11000 && timeOfDay < 13000 && villager.tickCount % (CHECK_TICKS * 12) == 0) {
            tell(villager, level, Component.literal("💅 " + villager.getName().getString() + ": Where's my gold, honey? No gold by morning and I'm gone.")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    static void leave(Villager villager, ServerLevel level) {
        tell(villager, level, Component.literal("👠 " + villager.getName().getString() + " packed her bags and left. Should've paid up.").withStyle(ChatFormatting.RED));
        level.sendParticles(ParticleTypes.POOF, villager.getX(), villager.getY() + 1.0, villager.getZ(), 30, 0.4, 0.8, 0.4, 0.02);
        level.playSound(null, villager.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1.0F, 1.0F);
        villager.discard();
    }

    private static void tell(Villager villager, ServerLevel level, Component text) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(villager) <= TELL_RANGE * TELL_RANGE) player.sendSystemMessage(text);
        }
    }
}
