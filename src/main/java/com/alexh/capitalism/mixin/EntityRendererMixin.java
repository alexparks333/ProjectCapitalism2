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

    // how close you have to be to read a town NPC's name (vanilla shows names from 64 blocks: a town full of them)
    private static final double NPC_NAME_RANGE = 12.0;

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;F)V", at = @At("TAIL"))
    private void capitalism$heardColor(Entity entity, EntityRenderState state, float partialTicks, CallbackInfo ci) {
        if (state.outlineColor != 0 && !entity.isCurrentlyGlowing() && EarTrumpetClient.heard(entity)) {
            state.outlineColor = ARGB.opaque(EarTrumpetClient.color(entity));
        }
        // NPCs' names only show up close (Town.md)
        if (state.nameTag != null && capitalism$npc(entity) && state.distanceToCameraSq > NPC_NAME_RANGE * NPC_NAME_RANGE) state.nameTag = null;
    }

    // the mod's NPCs: job NPCs and shopkeepers (Butcher, Boat Master), Friendsville's islanders, the Enchanter's
    // Apprentice and the town's characters
    private static boolean capitalism$npc(Entity e) {
        return e instanceof com.alexh.capitalism.npc.JobNpc || e instanceof com.alexh.capitalism.enchanter.Apprentice
                || e instanceof com.alexh.capitalism.town.Fisherman || e instanceof com.alexh.capitalism.town.BountyClerk
                || e instanceof com.alexh.capitalism.town.OlMayor || e instanceof com.alexh.capitalism.cases.GrandpaPhoenix
                || e instanceof com.alexh.capitalism.town.TravelingMerchant || e instanceof com.alexh.capitalism.town.BloodMerchant
                || e instanceof com.alexh.capitalism.town.Whisperer;
    }
}
