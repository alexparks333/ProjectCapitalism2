package com.alexh.capitalism.mixin;

import com.alexh.capitalism.client.EarTrumpetClient;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Client only: what the Ol' Mayor's Ear Trumpet heard is outlined in its own pale colour (client/EarTrumpetClient),
// not its team colour.
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;F)V", at = @At("TAIL"))
    private void capitalism$heardColor(Entity entity, EntityRenderState state, float partialTicks, CallbackInfo ci) {
        if (state.outlineColor != 0 && !entity.isCurrentlyGlowing() && EarTrumpetClient.heard(entity)) {
            state.outlineColor = ARGB.opaque(EarTrumpetClient.color(entity));
        }
    }
}
