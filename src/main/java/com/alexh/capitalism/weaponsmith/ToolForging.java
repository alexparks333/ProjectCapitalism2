package com.alexh.capitalism.weaponsmith;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.CapitalismConfig;
import com.alexh.capitalism.core.ModComponents;
import com.alexh.capitalism.occupation.Job;
import com.alexh.capitalism.occupation.JobEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

// Tools get an Efficiency stat (mining speed, as a % of normal), rolled once like a sword's stats (SwordForging):
// when crafted (mixin/ItemMixin; Toolsmith ranges if a Toolsmith made it), when found in loot (SwordLootModifier),
// or as soon as it's in a player's inventory (below). Pickaxes, shovels and axes; hoes don't get one.
// It scales the tool's own speed only: the Efficiency enchantment and Haste still add on top in full.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class ToolForging {

    // The ranges are server settings (CapitalismConfig, weaponsmith.*). Defaults: everyone else (and every tool that
    // wasn't crafted) 75-105; Toolsmith 85-110, or 125 on a 1 in 150 grail roll.
    private ToolForging() {
    }

    public static int othersMax() {
        return CapitalismConfig.get(CapitalismConfig.TOOL_EFFICIENCY_MAX);
    }

    public static int smithMax() {
        return CapitalismConfig.get(CapitalismConfig.SMITH_TOOL_EFFICIENCY_MAX);
    }

    public static int grail() {
        return CapitalismConfig.get(CapitalismConfig.TOOL_GRAIL_EFFICIENCY);
    }

    public static boolean isTool(ItemStack stack) {
        return stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.AXES);
    }

    public static boolean isForged(ItemStack stack) {
        return stack.has(ModComponents.TOOL_EFFICIENCY.get());
    }

    // crafter = null for a Crafter block, loot, trades... (counts as "everyone else")
    public static void roll(ItemStack stack, @Nullable Player crafter, RandomSource random) {
        if (!isTool(stack) || isForged(stack)) return;
        // The real job only: Creative mode doesn't make you a Toolsmith here
        boolean smith = crafter != null && JobEvents.has(crafter, Job.TOOLSMITH);
        int efficiency;
        if (smith) {
            efficiency = random.nextInt(CapitalismConfig.get(CapitalismConfig.TOOL_GRAIL_ODDS)) == 0 ? grail()
                : SwordForging.between(random, CapitalismConfig.get(CapitalismConfig.SMITH_TOOL_EFFICIENCY_MIN), smithMax());
        } else {
            efficiency = SwordForging.between(random, CapitalismConfig.get(CapitalismConfig.TOOL_EFFICIENCY_MIN), othersMax());
        }
        stack.set(ModComponents.TOOL_EFFICIENCY.get(), efficiency);
    }

    public static int efficiency(ItemStack stack) {
        return stack.getOrDefault(ModComponents.TOOL_EFFICIENCY.get(), 100);
    }

    public static boolean isGrail(ItemStack stack) {
        return efficiency(stack) >= grail();
    }

    // Vanilla mining speed = (tool speed + Efficiency enchantment) x Haste, fatigue, water, jumping...
    // Scale the tool speed part by its forged Efficiency, then the WHOLE speed (the Efficiency enchantment too) by
    // dullToolSpeed (half) if it's dull (Wear: pickaxes, shovels, axes), so a dull Efficiency III pick is really half:
    // new = original x (tool x efficiency + enchant) / (tool + enchant) x dull.
    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        ItemStack tool = player.getMainHandItem();
        if (!isTool(tool)) return;
        float factor = efficiency(tool) / 100.0F;
        float dull = Wear.isDullTool(tool) ? (float) CapitalismConfig.get(CapitalismConfig.DULL_TOOL_SPEED) : 1.0F;
        if (factor == 1.0F && dull == 1.0F) return;
        float toolSpeed = tool.getDestroySpeed(event.getState());
        if (toolSpeed <= 1.0F) return; // wrong tool for this block: no bonus either way
        float enchant = (float) player.getAttributeValue(Attributes.MINING_EFFICIENCY);
        float scaled = event.getNewSpeed() * (toolSpeed * factor + enchant) / (toolSpeed + enchant) * dull;
        event.setNewSpeed(scaled);
    }

    // Catch-all, once a second: any tool in a player's inventory that still has no Efficiency gets the everyone-else roll.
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
