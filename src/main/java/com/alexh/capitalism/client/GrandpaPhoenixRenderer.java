package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.cases.GrandpaPhoenix;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

// Draws Grandpa Phoenix on his ammo crate (cases/GrandpaPhoenix) with GrandpaPhoenixModel and textures/entity/grandpa_phoenix.png.
public class GrandpaPhoenixRenderer extends MobRenderer<GrandpaPhoenix, LivingEntityRenderState, GrandpaPhoenixModel> {

    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(Capitalism.MODID, "grandpa_phoenix"), "main");
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/entity/grandpa_phoenix.png");

    public GrandpaPhoenixRenderer(EntityRendererProvider.Context context) {
        super(context, new GrandpaPhoenixModel(context.bakeLayer(LAYER)), 0.6F);
    }

    @Override
    public LivingEntityRenderState createRenderState() {
        return new LivingEntityRenderState();
    }

    @Override
    public Identifier getTextureLocation(LivingEntityRenderState state) {
        return TEXTURE;
    }
}
