package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.friendsville.Megalodon;
import com.alexh.capitalism.friendsville.MegalodonPup;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

// Draws the Megalodon Pup (friendsville/MegalodonPup): the Megalodon's own model and texture (MegalodonModel), small,
// about two blocks long. Its jaw snaps when it bites; it swims hard while it's moving; mid-breach it gapes.
public class MegalodonPupRenderer extends MobRenderer<MegalodonPup, MegalodonModel.State, MegalodonModel> {

    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/entity/megalodon.png");
    static final float SIZE = 0.7F;

    public MegalodonPupRenderer(EntityRendererProvider.Context context) {
        super(context, new MegalodonModel(context.bakeLayer(MegalodonModel.LAYER)), 0.0F);
    }

    @Override
    public MegalodonModel.State createRenderState() {
        return new MegalodonModel.State();
    }

    @Override
    public void extractRenderState(MegalodonPup pup, MegalodonModel.State state, float partialTicks) {
        super.extractRenderState(pup, state, partialTicks);
        state.action = pup.biteTicks() > 0 ? Megalodon.BITE
            : !pup.isInWater() ? Megalodon.LEAP
            : pup.getDeltaMovement().horizontalDistanceSqr() > 0.02 ? Megalodon.DIVE
            : Megalodon.PATROL;
        state.frenzy = false;
    }

    @Override
    protected void scale(MegalodonModel.State state, PoseStack poseStack) {
        poseStack.scale(SIZE, SIZE, SIZE);
    }

    @Override
    public Identifier getTextureLocation(MegalodonModel.State state) {
        return TEXTURE;
    }
}
