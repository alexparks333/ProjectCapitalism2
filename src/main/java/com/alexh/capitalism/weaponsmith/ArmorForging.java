package com.alexh.capitalism.weaponsmith;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.CapitalismConfig;
import com.alexh.capitalism.core.ModComponents;
import com.alexh.capitalism.occupation.Job;
import com.alexh.capitalism.occupation.JobEvents;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.List;

// Armor gets a Protection stat (its armor and toughness, as a % of normal), rolled once like a sword's stats
// (SwordForging) and a tool's Efficiency (ToolForging): when crafted (mixin/ItemMixin; Armorsmith ranges if an
// Armorsmith made it), when found in loot (SwordLootModifier), or as soon as it's in a player's inventory (below).
// Helmets, chestplates, leggings and boots. It scales the piece's own armor only: the Protection enchantment still adds
// on top in full. A dented piece (Wear) loses its share on top of that.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class ArmorForging {

    // The ranges are server settings (CapitalismConfig, weaponsmith.*). Defaults: everyone else (and every piece that
    // wasn't crafted) 75-105; Armorsmith 85-110, or 125 on a 1 in 150 grail roll.
    private ArmorForging() {
    }

    public static int othersMax() {
        return CapitalismConfig.get(CapitalismConfig.ARMOR_PROTECTION_MAX);
    }

    public static int smithMax() {
        return CapitalismConfig.get(CapitalismConfig.SMITH_ARMOR_PROTECTION_MAX);
    }

    public static int grail() {
        return CapitalismConfig.get(CapitalismConfig.ARMOR_GRAIL_PROTECTION);
    }

    public static boolean isForged(ItemStack stack) {
        return stack.has(ModComponents.ARMOR_PROTECTION.get());
    }

    // crafter = null for a Crafter block, loot, trades... (counts as "everyone else")
    public static void roll(ItemStack stack, @Nullable Player crafter, RandomSource random) {
        if (!Wear.isArmor(stack) || isForged(stack)) return;
        // The real job only: Creative mode doesn't make you an Armorsmith here
        boolean smith = crafter != null && JobEvents.has(crafter, Job.ARMORSMITH);
        int protection;
        if (smith) {
            protection = random.nextInt(CapitalismConfig.get(CapitalismConfig.ARMOR_GRAIL_ODDS)) == 0 ? grail()
                : SwordForging.between(random, CapitalismConfig.get(CapitalismConfig.SMITH_ARMOR_PROTECTION_MIN), smithMax());
        } else {
            protection = SwordForging.between(random, CapitalismConfig.get(CapitalismConfig.ARMOR_PROTECTION_MIN), othersMax());
        }
        stack.set(ModComponents.ARMOR_PROTECTION.get(), protection);
    }

    public static int protection(ItemStack stack) {
        return stack.getOrDefault(ModComponents.ARMOR_PROTECTION.get(), 100);
    }

    public static boolean isGrail(ItemStack stack) {
        return protection(stack) >= grail();
    }

    // The piece's own armor and toughness, scaled by its Protection (before Wear halves a dented one: it runs after this)
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onItemAttributes(ItemAttributeModifierEvent event) {
        ItemStack piece = event.getItemStack();
        if (!Wear.isArmor(piece) || !isForged(piece)) return;
        float factor = protection(piece) / 100.0F;
        if (factor == 1.0F) return;
        for (ItemAttributeModifiers.Entry entry : List.copyOf(event.getModifiers())) {
            Holder<Attribute> attribute = entry.attribute();
            if (!attribute.is(Attributes.ARMOR) && !attribute.is(Attributes.ARMOR_TOUGHNESS)) continue;
            AttributeModifier modifier = entry.modifier();
            if (modifier.operation() != AttributeModifier.Operation.ADD_VALUE) continue;
            event.replaceModifier(attribute, new AttributeModifier(modifier.id(), modifier.amount() * factor, modifier.operation()), entry.slot());
        }
    }

    // Catch-all, once a second: any armor in a player's inventory (or worn) that still has no Protection gets the
    // everyone-else roll.
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || player.tickCount % 20 != 0) return;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            roll(inventory.getItem(i), null, player.getRandom());
        }
    }
}
