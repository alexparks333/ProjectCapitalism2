package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.friendsville.SandCrab;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

// Draws the Sand Crab (friendsville/SandCrab): its model, and over it what glows (its eyes, and the cracks in its
// shell when it's enraged) at full brightness. Textures: textures/entity/sand_crab.png and sand_crab_glow.png
// (tools/BoatTex.cs, run by tools/make_island_bosses.ps1).
public class SandCrabRenderer extends MobRenderer<SandCrab, SandCrabRenderer.State, SandCrabModel> {

    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/entity/sand_crab.png");
    private static final RenderType GLOW = RenderTypes.eyes(Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/entity/sand_crab_glow.png"));

    public static class State extends LivingEntityRenderState {
        public int action;
        public float actionTicks;
        public float flinch;
        public boolean enraged;
    }

    public SandCrabRenderer(EntityRendererProvider.Context context) {
        super(context, new SandCrabModel(context.bakeLayer(SandCrabModel.LAYER)), 2.2F);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SandCrab crab, State state, float partialTicks) {
        super.extractRenderState(crab, state, partialTicks);
        state.action = crab.action();
        state.actionTicks = crab.actionTicks() + partialTicks;
        state.flinch = crab.hurtTime > 0 ? Math.max(0.0F, (crab.hurtTime - partialTicks) / 10.0F) : 0.0F;
        state.enraged = crab.enraged();
    }

    @Override
    public Identifier getTextureLocation(State state) {
        return TEXTURE;
    }
}
