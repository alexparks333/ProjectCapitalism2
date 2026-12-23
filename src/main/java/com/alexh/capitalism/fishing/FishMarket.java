package com.alexh.capitalism.fishing;

import com.alexh.capitalism.core.ModComponents;
import com.alexh.capitalism.core.ModItems;
import com.alexh.capitalism.economy.NpcPricing;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

// What the Fisherman (town/Fisherman, Fishing.md > The Fisherman) pays and charges. He buys only the rare catches and
// Soggy Notes, nothing else (the Cook buys ordinary fish).
//  - A catch: its RareCatch.gold for one of middling weight, from 60% for the lightest to 140% for the heaviest.
//  - A Soggy Note: the gold written on it.
//  - Mounting a catch on a wall plaque: 3 gold a block of its width plus a tenth of what the catch would sell for (the
//    fair price), and he's an NPC, so it goes through NpcPricing (his markup, Emerald armour, festival sales).
//  - Mounting five Meg Teeth into the Megalodon Jaws: 12 gold fair, through NpcPricing too.
// All in gold nuggets (9 to a gold).
public final class FishMarket {

    public static final int PLAQUE_GOLD_PER_BLOCK = 3;

    private FishMarket() {
    }

    public static RareCatch catchOf(ItemStack stack) {
        return stack.getItem() instanceof RareCatchItem item ? item.kind() : null;
    }

    // how heavy it is for its kind, 0 (lightest) to 1 (heaviest); 0.5 if it has no weight on it
    public static double heft(RareCatch kind, ItemStack stack) {
        CatchInfo info = stack.get(ModComponents.CATCH_INFO.get());
        if (info == null || !kind.weighed() || kind.maxLb <= kind.minLb) return 0.5;
        return Math.max(0.0, Math.min(1.0, (info.weight() - kind.minLb) / (kind.maxLb - kind.minLb)));
    }

    // what he pays for one of these (nuggets), or 0 if he doesn't buy it
    public static long valueOf(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        if (stack.is(ModItems.SOGGY_NOTE.get())) {
            Integer gold = stack.get(ModComponents.NOTE_GOLD.get());
            return gold == null ? 0 : gold;
        }
        RareCatch kind = catchOf(stack);
        if (kind == null || kind.gold <= 0) return 0;
        // fishPayMultiplier (the admin panel's Fishing section)
        double times = com.alexh.capitalism.core.CapitalismConfig.get(com.alexh.capitalism.core.CapitalismConfig.FISH_PAY_MULTIPLIER);
        return Math.round(kind.gold * 9.0 * (0.6 + 0.8 * heft(kind, stack)) * times);
    }

    // (the town Fisherman: not Friendsville's fish, which only Salty buys: friendsville/IslandFish)
    public static boolean buys(ItemStack stack) {
        RareCatch kind = catchOf(stack);
        if (kind != null && kind.island()) return false;
        return valueOf(stack) > 0;
    }

    public static boolean mountable(ItemStack stack) {
        RareCatch kind = catchOf(stack);
        return kind != null && kind.plaque > 0 || isTooth(stack);
    }

    // ── the Megalodon Jaws: he mounts JAW_TEETH Meg Teeth (friendsville/Megalodon) into the whole jaw, a 3 x 3
    // walk-through decoration (decor/BloodDecorKind.MEGALODON_JAWS), for JAWS_FAIR through NpcPricing ──
    public static final int JAW_TEETH = 5;
    public static final long JAWS_FAIR = 12L * 9;

    public static boolean isTooth(ItemStack stack) {
        return stack.is(ModItems.MEG_TOOTH.get());
    }

    // the plaque's fair price (nuggets), before NpcPricing
    public static long plaqueFair(ItemStack stack) {
        if (isTooth(stack)) return JAWS_FAIR;
        RareCatch kind = catchOf(stack);
        if (kind == null || kind.plaque <= 0) return 0;
        long catchValue = Math.round(kind.gold * 9.0 * (0.6 + 0.8 * heft(kind, stack)));
        // a seventieth: a tenth of what it sold for before the catches paid 7x (so mounting costs what it did)
        return PLAQUE_GOLD_PER_BLOCK * 9L * kind.plaque + catchValue / 70;
    }

    // what `buyer` pays him to mount it
    public static long plaquePrice(ItemStack stack, Player buyer) {
        long fair = plaqueFair(stack);
        return fair <= 0 ? 0 : NpcPricing.npcPrice(fair, buyer);
    }

    // the plaque made from a catch: it keeps what the catch was, its weight, catcher and day
    public static ItemStack plaqueFor(ItemStack stack) {
        if (isTooth(stack)) return stack.getCount() >= JAW_TEETH ? new ItemStack(ModItems.MEGALODON_JAWS.get()) : ItemStack.EMPTY;
        RareCatch kind = catchOf(stack);
        if (kind == null || kind.plaque <= 0) return ItemStack.EMPTY;
        ItemStack plaque = new ItemStack(ModItems.FISH_PLAQUE.get());
        plaque.set(ModComponents.PLAQUE_CATCH.get(), kind.id);
        CatchInfo info = stack.get(ModComponents.CATCH_INFO.get());
        if (info != null) plaque.set(ModComponents.CATCH_INFO.get(), info);
        return plaque;
    }
}
