package com.alexh.capitalism.designer;

import com.alexh.capitalism.core.ModItems;
import net.minecraft.world.item.Item;

import java.util.List;

// Noise-Cancelling Headphones (Designer.md > Noise-Cancelling Headphones): a Designer Table design in the Hats tab, worn
// by a player in the head slot (drawn by client/CosmeticHatLayer). The data centers' racket (Decorations.md > Cooling
// Vent: they bang out their noise on note blocks and jukeboxes) can't reach you: while you wear them you hear no note
// blocks, no jukeboxes and no Cooling Vents (client/HeadphonesSound). As hard to make as the Prada Bag: 6 patches, 3 of
// them Luxury, Diamond needles.
public enum Headphones implements Design {
    HEADPHONES;

    public static final String DOES = "Mutes note blocks, jukeboxes and Cooling Vents; muffles everything else";

    @Override
    public String title() {
        return "Noise-Cancelling Headphones";
    }

    @Override
    public Line line() {
        return Line.HATS;
    }

    @Override
    public Item item() {
        return ModItems.NOISE_CANCELLING_HEADPHONES.get();
    }

    @Override
    public List<Item> patches() {
        return List.of(ModItems.PRADA_PATCH.get(), ModItems.PRADA_PATCH.get(), ModItems.GUCCI_PATCH.get(),
            ModItems.VELVET_PATCH.get(), ModItems.VELVET_PATCH.get(), ModItems.STRAP_PATCH.get());
    }
}
