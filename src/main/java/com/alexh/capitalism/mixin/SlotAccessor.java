package com.alexh.capitalism.mixin;

import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

// Moves a slot on screen (final in vanilla): the bag slots lay out in 2 columns, or 5 for a big bag like the Deck Box
// Bag (designer/BagSlot.place).
@Mixin(Slot.class)
public interface SlotAccessor {
    @Mutable
    @Accessor("x")
    void capitalism$setX(int x);

    @Mutable
    @Accessor("y")
    void capitalism$setY(int y);
}
