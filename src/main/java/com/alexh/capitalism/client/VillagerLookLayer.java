package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.designer.VillagerLook;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.Villager;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

// A villager's Gender Hat look (designer/VillagerLook), drawn over her after her job outfit:
//  - her overlay on the villager's own model (make-up, a hat or habit, a robe detail): villager_look/<id>.png
//  - her hair, a real shape on her head that turns with it (VillagerLook.Hair: long to the shoulders, a bob to the jaw,
//    a bun, a ponytail; locks framing her face in each), in her hair colour: villager_look/hair_<id>.png
//  - her dress: hips widening out of the robe and a flared skirt, her figure, in her colour: villager_look/dress_<id>.png
// Grown villagers only. Both textures by tools/make_villager_looks.ps1.
public class VillagerLookLayer extends RenderLayer<VillagerRenderState, VillagerModel> {

    public static final ContextKey<VillagerLook> LOOK = new ContextKey<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "villager_look"));

    public static final Map<VillagerLook.Hair, ModelLayerLocation> HAIR_LAYERS = new EnumMap<>(VillagerLook.Hair.class);

    private static final Map<VillagerLook, Identifier> TEXTURES = new EnumMap<>(VillagerLook.class);
    private static final Map<VillagerLook, Identifier> HAIR_TEXTURES = new EnumMap<>(VillagerLook.class);
    private static final Map<VillagerLook, Identifier> DRESS_TEXTURES = new EnumMap<>(VillagerLook.class);

    static {
        for (VillagerLook.Hair hair : VillagerLook.Hair.values()) {
            HAIR_LAYERS.put(hair, new ModelLayerLocation(Identifier.fromNamespaceAndPath(Capitalism.MODID, "villager_hair_" + hair.name().toLowerCase(Locale.ROOT)), "main"));
        }
        for (VillagerLook look : VillagerLook.values()) {
            TEXTURES.put(look, Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/entity/villager_look/" + look.id + ".png"));
            HAIR_TEXTURES.put(look, Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/entity/villager_look/hair_" + look.id + ".png"));
            DRESS_TEXTURES.put(look, Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/entity/villager_look/dress_" + look.id + ".png"));
        }
    }

    private final Map<VillagerLook.Hair, Model<Unit>> hairs = new EnumMap<>(VillagerLook.Hair.class);
    private final Model<Unit> dress;

    public VillagerLookLayer(RenderLayerParent<VillagerRenderState, VillagerModel> renderer, Map<VillagerLook.Hair, ModelPart> hairRoots, ModelPart dressRoot) {
        super(renderer);
        hairRoots.forEach((hair, root) -> this.hairs.put(hair, new Model.Simple(root, RenderTypes::entityCutout)));
        this.dress = new Model.Simple(dressRoot, RenderTypes::entityCutout);
    }

    // ── the hair, in the head's own space (the villager's head: x -4..4, y -10..0, z -4..4; up is -y, the front -z) ──

    public static LayerDefinition createHair(VillagerLook.Hair hair) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        switch (hair) {
            case LONG -> {
                // a curtain down her back to below the shoulders, and a lock each side of her face to her shoulders
                root.addOrReplaceChild("back", CubeListBuilder.create().texOffs(0, 0).addBox(-4.6F, -9.6F, 4.0F, 9.2F, 14.6F, 1.2F), PartPose.ZERO);
                root.addOrReplaceChild("right", CubeListBuilder.create().texOffs(0, 20).addBox(-5.3F, -9.2F, -3.2F, 1.1F, 12.2F, 8.0F), PartPose.ZERO);
                root.addOrReplaceChild("left", CubeListBuilder.create().texOffs(20, 20).addBox(4.2F, -9.2F, -3.2F, 1.1F, 12.2F, 8.0F), PartPose.ZERO);
            }
            case BOB -> {
                // the same, cut at the jaw
                root.addOrReplaceChild("back", CubeListBuilder.create().texOffs(0, 0).addBox(-4.6F, -9.6F, 4.0F, 9.2F, 9.8F, 1.2F), PartPose.ZERO);
                root.addOrReplaceChild("right", CubeListBuilder.create().texOffs(0, 20).addBox(-5.3F, -9.2F, -3.2F, 1.1F, 8.6F, 8.0F), PartPose.ZERO);
                root.addOrReplaceChild("left", CubeListBuilder.create().texOffs(20, 20).addBox(4.2F, -9.2F, -3.2F, 1.1F, 8.6F, 8.0F), PartPose.ZERO);
            }
            case BUN -> {
                // a round bun up on the back of her head, and short locks framing her face (seen from the front)
                root.addOrReplaceChild("right", CubeListBuilder.create().texOffs(0, 40).addBox(-5.3F, -9.2F, -3.2F, 1.1F, 5.5F, 7.4F), PartPose.ZERO);
                root.addOrReplaceChild("left", CubeListBuilder.create().texOffs(20, 40).addBox(4.2F, -9.2F, -3.2F, 1.1F, 5.5F, 7.4F), PartPose.ZERO);
                root.addOrReplaceChild("bun", CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F, -10.0F, 3.8F, 5.0F, 5.0F, 3.0F), PartPose.ZERO);
                root.addOrReplaceChild("knot", CubeListBuilder.create().texOffs(0, 20).addBox(-1.5F, -9.0F, 6.6F, 3.0F, 3.0F, 1.0F), PartPose.ZERO);
            }
            case PONYTAIL -> {
                // tied high at the back, hanging down past her neck, and short locks framing her face
                root.addOrReplaceChild("right", CubeListBuilder.create().texOffs(0, 40).addBox(-5.3F, -9.2F, -3.2F, 1.1F, 6.5F, 6.0F), PartPose.ZERO);
                root.addOrReplaceChild("left", CubeListBuilder.create().texOffs(20, 40).addBox(4.2F, -9.2F, -3.2F, 1.1F, 6.5F, 6.0F), PartPose.ZERO);
                root.addOrReplaceChild("knot", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -9.5F, 4.0F, 3.0F, 3.0F, 2.0F), PartPose.ZERO);
                root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0, 20).addBox(-1.2F, -7.5F, 5.2F, 2.4F, 11.0F, 1.6F), PartPose.ZERO);
            }
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    // ── her dress, in the body's space (the robe: x -4.5..4.5, y 0..20.5, z -3.5..3.5): hips that widen out of the
    // robe at the waist, and a skirt flaring out below them to just past the robe's hem. Her figure, from any side. ──

    public static final ModelLayerLocation DRESS_LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(Capitalism.MODID, "villager_dress"), "main");

    public static LayerDefinition createDress() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(0, 0).addBox(-5.6F, 13.0F, -4.6F, 11.2F, 8.2F, 9.2F), PartPose.ZERO);
        root.addOrReplaceChild("hips", CubeListBuilder.create().texOffs(0, 24).addBox(-5.0F, 9.0F, -4.0F, 10.0F, 4.0F, 8.0F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    // With the villager's render state: her look (ClientModEvents' render state modifier)
    public static void extract(Entity entity, LivingEntityRenderState state) {
        if (!(entity instanceof Villager villager)) return;
        VillagerLook look = VillagerLook.of(villager);
        if (look != null) state.setRenderData(LOOK, look);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, VillagerRenderState state, float yRot, float xRot) {
        VillagerLook look = state.getRenderData(LOOK);
        if (look == null || state.isInvisible || state.isBaby) return;
        // her overlay (order 3: after the villager and her biome and job outfits)
        renderColoredCutoutModel(this.getParentModel(), TEXTURES.get(look), poseStack, collector, lightCoords, state, -1, 3);
        ModelPart root = this.getParentModel().root();
        // her dress, on her body
        if (root.hasChild("body")) {
            poseStack.pushPose();
            root.translateAndRotate(poseStack);
            root.getChild("body").translateAndRotate(poseStack);
            collector.submitModel(this.dress, Unit.INSTANCE, poseStack, DRESS_TEXTURES.get(look), lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }
        // her hair, on her head
        Model<Unit> hair = this.hairs.get(look.hair);
        if (hair == null || !root.hasChild("head")) return;
        poseStack.pushPose();
        root.translateAndRotate(poseStack);
        root.getChild("head").translateAndRotate(poseStack);
        collector.submitModel(hair, Unit.INSTANCE, poseStack, HAIR_TEXTURES.get(look), lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
    }
}
