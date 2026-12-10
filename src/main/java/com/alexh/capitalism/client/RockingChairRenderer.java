package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.town.RockingChair;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

// Draws a Rocking Chair (town/RockingChair): the Ol' Mayor's own chair (OlMayorModel.chair, the same texture), tipped
// by how far it's rocking (it pivots on the floor under the rockers).
public class RockingChairRenderer extends EntityRenderer<RockingChair, RockingChairRenderer.State> {

    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(Capitalism.MODID, "rocking_chair"), "main");
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/entity/ol_mayor.png");

    public static class State extends EntityRenderState {
        public float yRot;
        public float rock;
        // you're sitting in it, in first person: no backrest (rocked forward, it would swing through your head and
        // fill the view; it's behind you, so you never see it otherwise)
        public boolean noBack;
    }

    public static class Model extends EntityModel<State> {
        private final ModelPart rock;
        private final ModelPart backrest;

        public Model(ModelPart root) {
            super(root);
            this.rock = root.getChild("rock");
            this.backrest = this.rock.getChild("backrest");
        }

        public static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition();
            OlMayorModel.chair(mesh.getRoot().addOrReplaceChild("rock", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F)));
            return LayerDefinition.create(mesh, 128, 64);
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            // (+ rock is back: the top tips toward +z, behind it)
            this.rock.xRot = -state.rock;
            this.backrest.visible = !state.noBack;
        }
    }

    private final Model model;

    public RockingChairRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new Model(context.bakeLayer(LAYER));
        this.shadowRadius = 0.45F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(RockingChair entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.yRot = entity.getYRot(partialTicks);
        state.rock = entity.rock(partialTicks);
        Minecraft mc = Minecraft.getInstance();
        state.noBack = mc.getCameraEntity() != null && entity.hasPassenger(mc.getCameraEntity()) && mc.options.getCameraType().isFirstPerson();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.rotateDegrees(Axis.YP, 180.0F - state.yRot);
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        collector.submitModel(this.model, state, poseStack, TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
