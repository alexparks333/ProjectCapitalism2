package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.friendsville.Megalodon;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

// Draws the Megalodon (friendsville/Megalodon). Texture: textures/entity/megalodon.png (tools/BoatTex.cs, run by
// tools/make_island_bosses.ps1).
public class MegalodonRenderer extends MobRenderer<Megalodon, MegalodonModel.State, MegalodonModel> {

    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/entity/megalodon.png");

    public MegalodonRenderer(EntityRendererProvider.Context context) {
        super(context, new MegalodonModel(context.bakeLayer(MegalodonModel.LAYER)), 0.0F);
    }

    @Override
    public MegalodonModel.State createRenderState() {
        return new MegalodonModel.State();
    }

    @Override
    public void extractRenderState(Megalodon shark, MegalodonModel.State state, float partialTicks) {
        super.extractRenderState(shark, state, partialTicks);
        state.action = shark.action();
        state.frenzy = shark.frenzied();
    }

    @Override
    public Identifier getTextureLocation(MegalodonModel.State state) {
        return TEXTURE;
    }
}
