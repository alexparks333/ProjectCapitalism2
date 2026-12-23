package com.alexh.capitalism.back;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModAttachments;
import com.alexh.capitalism.core.ModItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

// Showing off bags on an Armor Stand (Back.md > On an Armor Stand): right-click a stand holding a Designer's bag or
// Phoenix Wings and it wears it on its back (one at a time); sneak + right-click it with an empty hand to take it back.
// Breaking the stand drops it. Kept on the stand (ModAttachments.STAND_BACK, synced so everyone sees it: drawn by
// client/ArmorStandDisplayLayer, with the cosmetic hats a stand wears in its head slot like any helmet).
@EventBusSubscriber(modid = Capitalism.MODID)
public final class StandDisplay {

    private StandDisplay() {
    }

    // what a stand can wear on its back: the Designer's bags and Phoenix Wings (not the Animal Bjorn: it holds an animal)
    public static boolean displayable(ItemStack stack) {
        return com.alexh.capitalism.designer.Bag.of(stack) != null || stack.is(ModItems.PHOENIX_WINGS.get());
    }

    public static ItemStack get(ArmorStand stand) {
        Back.Worn worn = stand.getExistingDataOrNull(ModAttachments.STAND_BACK.get());
        return worn == null ? ItemStack.EMPTY : worn.stack();
    }

    public static void set(ArmorStand stand, ItemStack stack) {
        stand.setData(ModAttachments.STAND_BACK.get(), new Back.Worn(stack));
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof ArmorStand stand) || stand.isMarker() || event.getHand() != InteractionHand.MAIN_HAND) return;
        Player player = event.getEntity();
        ItemStack held = player.getMainHandItem();
        ItemStack onBack = get(stand);
        boolean putOn = displayable(held) && onBack.isEmpty();
        boolean takeOff = held.isEmpty() && player.isShiftKeyDown() && !onBack.isEmpty();
        if (!putOn && !takeOff) return;
        if (!player.level().isClientSide()) {
            if (putOn) {
                set(stand, held.copyWithCount(1));
                if (!player.getAbilities().instabuild) held.shrink(1);
            } else {
                set(stand, ItemStack.EMPTY);
                if (!player.getInventory().add(onBack.copy())) player.drop(onBack.copy(), false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
            player.level().playSound(null, stand.getX(), stand.getY(), stand.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    // a stand broken (or killed any other way) drops what's on its back, with its armor
    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (!(event.getEntity() instanceof ArmorStand stand) || !(event.getLevel() instanceof ServerLevel level)) return;
        if (stand.getRemovalReason() != Entity.RemovalReason.KILLED) return;
        ItemStack onBack = get(stand);
        if (onBack.isEmpty()) return;
        set(stand, ItemStack.EMPTY);
        net.minecraft.world.level.block.Block.popResource(level, stand.blockPosition().above(), onBack.copy());
    }
}
