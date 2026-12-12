package com.alexh.capitalism.town;

import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

// The Town Compass (Town.md > the Traveling Merchant): a compass that always points to the middle of the town (the
// protected town center from the config, Town.protectedArea), in the Overworld; elsewhere it spins like any compass.
// A vanilla compass locked onto the town like a lodestone compass with no lodestone needed (tracked = false: it never
// checks for one), so it never breaks.
public final class TownCompass {

    private TownCompass() {
    }

    public static ItemStack make() {
        ItemStack stack = new ItemStack(Items.COMPASS);
        GlobalPos town = GlobalPos.of(Level.OVERWORLD, Town.protectedArea().center(64));
        stack.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(town), false));
        stack.set(DataComponents.ITEM_NAME, Component.literal("Town Compass"));
        stack.set(DataComponents.RARITY, Rarity.RARE);
        stack.set(DataComponents.LORE, new ItemLore(List.of(
            Component.literal("Always points to the town.").withStyle(ChatFormatting.GRAY))));
        return stack;
    }
}
