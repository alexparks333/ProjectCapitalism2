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
        // (set first: the shadow, worked out in super, reads them)
        state.action = crab.action();
        state.actionTicks = crab.actionTicks() + partialTicks;
        // digging down to heal looks like a burrow: the same dig, out of sight a while, the same burst back up
        if (state.action == SandCrab.MEND) {
            state.action = SandCrab.BURROW;
            if (state.actionTicks >= SandCrab.MEND_UP) state.actionTicks += SandCrab.BURROW_UP - SandCrab.MEND_UP;
            else if (state.actionTicks >= SandCrab.MEND_DOWN) state.actionTicks = SandCrab.BURROW_DOWN + 1;
        }
        state.flinch = crab.hurtTime > 0 ? Math.max(0.0F, (crab.hurtTime - partialTicks) / 10.0F) : 0.0F;
        state.enraged = crab.enraged();
        super.extractRenderState(crab, state, partialTicks);
    }

    // dug into the sand: no shadow (just its eyes are up)
    @Override
    protected float getShadowRadius(State state) {
        if (state.action == SandCrab.BURROW && state.actionTicks >= SandCrab.BURROW_DOWN - 4 && state.actionTicks < SandCrab.BURROW_UP) return 0.0F;
        return super.getShadowRadius(state);
    }

    @Override
    public Identifier getTextureLocation(State state) {
        return TEXTURE;
    }
}
