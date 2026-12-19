package com.alexh.capitalism.occupation;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

// Potions (Bartending.md > Potions): anyone can brew the plain ones (level I, normal length), but only a Bartender can
// make them LAST LONGER (Redstone) or go to LEVEL II (Glowstone). A Brewing Stand remembers whether the last player to
// open it was a Bartender (ModAttachments.BARTENDER_BREWER, set here); with Redstone or Glowstone in the ingredient slot
// it only brews if so (mixin/BrewingStandBlockEntityMixin makes it "not brewable" otherwise: no fuel used, no
// bubbles). So a hopper can still feed a Bartender's stand, and nobody else's.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class BartenderBrewing {

    private BartenderBrewing() {
    }

    // Redstone (longer) and Glowstone (level II)
    public static boolean upgrades(ItemStack ingredient) {
        return ingredient.is(Items.REDSTONE) || ingredient.is(Items.GLOWSTONE_DUST);
    }

    // may this stand brew what's in it now?
    public static boolean allowed(BrewingStandBlockEntity stand) {
        return !upgrades(stand.getItem(3)) || stand.getData(ModAttachments.BARTENDER_BREWER.get());
    }

    @SubscribeEvent
    public static void onOpen(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        // a Fermenter remembers the same, for its hoppers (block/FermenterBlockEntity.canPlaceItemThroughFace)
        if (event.getLevel().getBlockEntity(event.getPos()) instanceof com.alexh.capitalism.block.FermenterBlockEntity fermenter) {
            fermenter.setData(ModAttachments.BARTENDER_BREWER.get(), player.isCreative() || JobEvents.has(player, com.alexh.capitalism.occupation.Job.BARTENDER));
            fermenter.setChanged();
            return;
        }
        if (!(event.getLevel().getBlockEntity(event.getPos()) instanceof BrewingStandBlockEntity stand)) return;
        boolean bartender = player.isCreative() || JobEvents.has(player, com.alexh.capitalism.occupation.Job.BARTENDER);
        stand.setData(ModAttachments.BARTENDER_BREWER.get(), bartender);
        stand.setChanged();
        if (!bartender && upgrades(stand.getItem(3))) {
            player.sendOverlayMessage(Component.literal("Only a Bartender can brew longer or level II potions (Redstone, Glowstone)."));
        }
    }
}
