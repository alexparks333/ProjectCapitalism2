package com.alexh.capitalism.mixin;

import com.alexh.capitalism.deathtax.GoldCollector;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.Hopper;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

// A player's dropped gold is theirs alone (deathtax/GoldCollector): hoppers and hopper minecarts (both suck items up
// through getItemsAtAndAbove) don't see it.
@Mixin(HopperBlockEntity.class)
public abstract class HopperItemsMixin {

    // A LOCKED container (economy/ContainerLocks) only lets its own owner's hoppers pull from it: a hopper minecart (no
    // owner) rolled under someone's chest, or a hopper someone else owns, gets nothing out. (The owner's own hopper
    // minecart can't either: unlock the chest, shift + right-click, to use one.)
    @Inject(method = "suckInItems", at = @At("HEAD"), cancellable = true)
    private static void capitalism$lockedAbove(Level level, Hopper hopper, CallbackInfoReturnable<Boolean> cir) {
        net.minecraft.core.BlockPos above = net.minecraft.core.BlockPos.containing(hopper.getLevelX(), hopper.getLevelY() + 1.0, hopper.getLevelZ());
        com.alexh.capitalism.economy.ContainerOwner source = com.alexh.capitalism.economy.ContainerLocks.ownerAt(level, above);
        // no locked block above: a locked chest minecart or chest boat there (economy/VehicleLocks) is kept shut the same way
        if (source == null) {
            for (net.minecraft.world.entity.Entity e : level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new net.minecraft.world.phys.AABB(above),
                    e -> e instanceof net.minecraft.world.entity.vehicle.ContainerEntity)) {
                com.alexh.capitalism.economy.ContainerOwner o = com.alexh.capitalism.economy.VehicleLocks.ownerOf(e);
                if (o != null && o.locked()) source = o;
            }
        }
        if (source == null || !source.locked()) return;
        com.alexh.capitalism.economy.ContainerOwner mine = hopper instanceof HopperBlockEntity block ? com.alexh.capitalism.economy.ContainerLocks.ownerOf(block) : null;
        if (mine == null || !mine.owner().equals(source.owner())) cir.setReturnValue(false);
    }

    @Inject(method = "getItemsAtAndAbove", at = @At("RETURN"), cancellable = true)
    private static void capitalism$notOwnedGold(Level level, Hopper hopper, CallbackInfoReturnable<List<ItemEntity>> cir) {
        List<ItemEntity> items = cir.getReturnValue();
        // (a plain loop: every idle hopper asks this every tick, nearly always with nothing there)
        boolean any = false;
        for (int i = 0; i < items.size() && !any; i++) any = GoldCollector.isLocked(items.get(i));
        if (any) cir.setReturnValue(items.stream().filter(e -> !GoldCollector.isLocked(e)).toList());
    }
}