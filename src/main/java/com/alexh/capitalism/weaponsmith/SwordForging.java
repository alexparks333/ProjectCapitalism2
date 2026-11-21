package com.alexh.capitalism.weaponsmith;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.CapitalismConfig;
import com.alexh.capitalism.core.ModComponents;
import com.alexh.capitalism.occupation.Job;
import com.alexh.capitalism.occupation.JobEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

// Every sword in the world gets its own stats, rolled once:
//  - crafted: the moment it leaves the result slot (mixin/ItemMixin), Weaponsmith ranges if a Weaponsmith made it;
//  - found in loot (chests, barrels, mob drops, fishing): when the loot is generated (SwordLootModifier);
//  - anything else (villager trades, the creative menu...): as soon as it's in a player's inventory (below).
// The stats:
//  - Sharpness: its damage as a % of normal.
//  - Edge: how many hits it lands before it goes dull (see Sharpness).
// A Weaponsmith forges better swords, with a very rare "grail" roll on each stat. Everyone else (and a Crafter block)
// gets the lower ranges, and so does every sword that wasn't crafted. A sword that already has stats (e.g. a Diamond
// Sword upgraded to Netherite) keeps them.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class SwordForging {

    // The ranges are server settings (CapitalismConfig, weaponsmith.*; the admin panel's Wear & tear tab). Defaults:
    //  - everyone else (and every sword that wasn't crafted): sharpness 60-110, edge 113-169;
    //  - Weaponsmith: sharpness 78-120 (or 135 on a grail roll), edge 150-225 (or 263 on a grail roll);
    //  - a grail: 1 in 150 crafts, rolled separately for each stat.
    private SwordForging() {
    }

    public static int othersSharpnessMax() {
        return CapitalismConfig.get(CapitalismConfig.SWORD_SHARPNESS_MAX);
    }

    public static int smithSharpnessMax() {
        return CapitalismConfig.get(CapitalismConfig.SMITH_SWORD_SHARPNESS_MAX);
    }

    public static int othersEdgeMax() {
        return CapitalismConfig.get(CapitalismConfig.SWORD_EDGE_MAX);
    }

    public static int smithEdgeMax() {
        return CapitalismConfig.get(CapitalismConfig.SMITH_SWORD_EDGE_MAX);
    }

    public static int grailSharpness() {
        return CapitalismConfig.get(CapitalismConfig.SWORD_GRAIL_SHARPNESS);
    }

    public static int grailEdge() {
        return CapitalismConfig.get(CapitalismConfig.SWORD_GRAIL_EDGE);
    }

    public static boolean isForged(ItemStack stack) {
        return stack.has(ModComponents.SWORD_SHARPNESS.get()) || stack.has(ModComponents.SWORD_EDGE.get());
    }

    // crafter = null for a Crafter block (counts as "everyone else")
    public static void roll(ItemStack stack, @Nullable Player crafter, RandomSource random) {
        if (!Sharpness.isSword(stack) || isForged(stack)) return;
        // The real job only: Creative mode doesn't make you a Weaponsmith here
        boolean smith = crafter != null && JobEvents.has(crafter, Job.WEAPONSMITH);
        int sharpness;
        int edge;
        if (smith) {
            int odds = CapitalismConfig.get(CapitalismConfig.SWORD_GRAIL_ODDS);
            sharpness = random.nextInt(odds) == 0 ? grailSharpness()
                : between(random, CapitalismConfig.get(CapitalismConfig.SMITH_SWORD_SHARPNESS_MIN), smithSharpnessMax());
            edge = random.nextInt(odds) == 0 ? grailEdge() : between(random, CapitalismConfig.get(CapitalismConfig.SMITH_SWORD_EDGE_MIN), smithEdgeMax());
        } else {
            sharpness = between(random, CapitalismConfig.get(CapitalismConfig.SWORD_SHARPNESS_MIN), othersSharpnessMax());
            edge = between(random, CapitalismConfig.get(CapitalismConfig.SWORD_EDGE_MIN), othersEdgeMax());
        }
        stack.set(ModComponents.SWORD_SHARPNESS.get(), sharpness);
        stack.set(ModComponents.SWORD_EDGE.get(), edge);
    }

    // Catch-all, once a second: any sword in a player's inventory that still has no stats gets the everyone-else roll.
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || player.tickCount % 20 != 0) return;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            roll(inventory.getItem(i), null, player.getRandom());
        }
    }

    // (either order: an admin may set the min above the max)
    static int between(RandomSource random, int a, int b) {
        int min = Math.min(a, b), max = Math.max(a, b);
        return min + random.nextInt(max - min + 1);
    }

    // Damage as a % of normal
    public static int sharpness(ItemStack stack) {
        return stack.getOrDefault(ModComponents.SWORD_SHARPNESS.get(), 100);
    }

    public static boolean isGrailSharpness(ItemStack stack) {
        return sharpness(stack) >= grailSharpness();
    }

    public static boolean isGrailEdge(ItemStack stack) {
        return stack.getOrDefault(ModComponents.SWORD_EDGE.get(), 0) >= grailEdge();
    }
}
