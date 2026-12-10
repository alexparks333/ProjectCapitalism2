package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.town.OlMayorTrunk;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

// Draws the Ol' Mayor's Old Trunk (town/OlMayorTrunk): a big old-school chest, 28 pixels wide, 16 deep and 19 tall
// (about twice a chest): dark oak boards, iron bands over the body and the lid, brass corners, a brass lock on the
// front, iron handles on the sides, little brass feet. The lid swings up on its back edge when it's opened.
// Texture: textures/entity/ol_mayor_trunk.png (128 x 64, tools/make_ol_mayor_things.ps1, which knows these boxes).
public class OlMayorTrunkRenderer extends EntityRenderer<OlMayorTrunk, OlMayorTrunkRenderer.State> {

    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(Capitalism.MODID, "ol_mayor_trunk"), "main");
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/entity/ol_mayor_trunk.png");

    public static class State extends EntityRenderState {
        public float yRot;
        public float lid;
    }

    public static class Model extends EntityModel<State> {
        private final ModelPart lid;

        public Model(ModelPart root) {
            super(root);
            this.lid = root.getChild("lid");
        }

        // units are pixels; y = 24 is the floor (up is negative)
        public static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            // the body, on little feet
            root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-14.0F, -12.0F, -8.0F, 28, 12, 16),
                PartPose.offset(0.0F, 23.0F, 0.0F));
            for (int x = -1; x <= 1; x += 2) {
                for (int z = -1; z <= 1; z += 2) {
                    root.addOrReplaceChild("foot_" + x + "_" + z, CubeListBuilder.create().texOffs(88, 16).addBox(-1.0F, -1.0F, -1.0F, 2, 1, 2),
                        PartPose.offset(x * 12.5F, 24.0F, z * 6.5F));
                }
                // an iron handle on each end
                root.addOrReplaceChild("handle_" + x, CubeListBuilder.create().texOffs(88, 8).addBox(-0.5F, -0.5F, -3.0F, 1, 1, 6),
                    PartPose.offset(x * 14.5F, 15.0F, 0.0F));
            }
            // the lid: hinged along the back top edge, the lock hanging off its front
            PartDefinition lid = root.addOrReplaceChild("lid", CubeListBuilder.create().texOffs(0, 28).addBox(-14.0F, -6.0F, -16.0F, 28, 6, 16),
                PartPose.offset(0.0F, 11.0F, 8.0F));
            lid.addOrReplaceChild("lock", CubeListBuilder.create().texOffs(88, 0).addBox(-2.0F, -3.0F, -1.0F, 4, 5, 1),
                PartPose.offset(0.0F, 0.0F, -16.0F));
            return LayerDefinition.create(mesh, 128, 64);
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            // eased open, a little past straight up
            float open = 1.0F - state.lid;
            open = 1.0F - open * open * open;
            this.lid.xRot = -open * 1.75F;
        }
    }

    private final Model model;

    public OlMayorTrunkRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new Model(context.bakeLayer(LAYER));
        this.shadowRadius = 0.9F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(OlMayorTrunk entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.yRot = entity.getYRot(partialTicks);
        state.lid = Mth.clamp(entity.lid(partialTicks), 0.0F, 1.0F);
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
