package com.alexh.capitalism.mixin;

import com.alexh.capitalism.weaponsmith.Socketing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Client only: an Echo Shard in your helmet's socket (weaponsmith/Socketing) makes hostile mobs near you glow (the
// outline you see through walls), on your screen only.
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {

    @Shadow
    public @Nullable LocalPlayer player;

    @org.spongepowered.asm.mixin.Unique
    private int capitalism$echoTick = -1;
    @org.spongepowered.asm.mixin.Unique
    private int capitalism$echoFor = Integer.MIN_VALUE;
    @org.spongepowered.asm.mixin.Unique
    private boolean capitalism$echo;

    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void capitalism$echoSight(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        // the Ol' Mayor's Ear Trumpet: what it heard shows through walls for a while (client/EarTrumpetClient)
        if (com.alexh.capitalism.client.EarTrumpetClient.heard(entity)) {
            cir.setReturnValue(true);
            return;
        }
        // riding a Megalodon Pup: what's in the water round you (client/MegalodonPupClient)
        if (com.alexh.capitalism.client.MegalodonPupClient.glows(entity)) {
            cir.setReturnValue(true);
            return;
        }
        LocalPlayer self = this.player;
        if (self == null || !(entity instanceof Enemy) || !(entity instanceof LivingEntity living) || !living.isAlive()) return;
        // (the helmet's gem looked at once a tick, not again for every monster every frame)
        if (self.tickCount != this.capitalism$echoTick || self.getId() != this.capitalism$echoFor) {
            this.capitalism$echoTick = self.tickCount;
            this.capitalism$echoFor = self.getId();
            this.capitalism$echo = Socketing.gem(self.getItemBySlot(EquipmentSlot.HEAD)) == Socketing.Gem.ECHO;
        }
        if (!this.capitalism$echo) return;
        if (entity.distanceToSqr(self) <= Socketing.ECHO_RANGE * Socketing.ECHO_RANGE) cir.setReturnValue(true);
    }
}
