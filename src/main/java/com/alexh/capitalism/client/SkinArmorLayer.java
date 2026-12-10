package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.cases.WeaponSkins;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;

// Skinned armour, worn (cases/WeaponSkins; Cases.md): on top of the armour's own (skinned) texture, real 3D pieces in
// the skin's pattern, plated, trimmed and riveted (textures/entity/skin_armor/<skin>.png, tools/make_weapon_skins.ps1):
//  - helmet: a crest along the top, a brow visor, cheek guards
//  - chestplate: a raised breastplate, layered pauldrons on both shoulders
//  - leggings: a belt with a buckle plate, knee guards
//  - boots: cuffs and toe caps
// Each piece follows its body part (head, body, arms, legs).
public class SkinArmorLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

    // each skin's texture, made once (it was made again for every piece, every player, every frame)
    private static final java.util.Map<String, Identifier> TEXTURES = new java.util.concurrent.ConcurrentHashMap<>();

    public enum Piece {
        HELMET, BREASTPLATE, RIGHT_PAULDRON, LEFT_PAULDRON, BELT, RIGHT_KNEE, LEFT_KNEE, RIGHT_BOOT, LEFT_BOOT;

        public final ModelLayerLocation layer = new ModelLayerLocation(Identifier.fromNamespaceAndPath(Capitalism.MODID, "skin_armor_" + this.name().toLowerCase(java.util.Locale.ROOT)), "main");
    }

    private final java.util.Map<Piece, Model<Unit>> models = new java.util.EnumMap<>(Piece.class);

    public SkinArmorLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer, java.util.Map<Piece, ModelPart> roots) {
        super(renderer);
        roots.forEach((piece, root) -> this.models.put(piece, new Model.Simple(root, RenderTypes::entityCutout)));
    }

    // each piece in its body part's space (pixels, y down; the head -8..0 with its face at z -4; the body 0..12 and z
    // -2..2; an arm from its shoulder pivot; a leg 0..12 from the hip)
    public static LayerDefinition createLayer(Piece piece) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        CubeListBuilder b = CubeListBuilder.create().texOffs(0, 0);
        CubeDeformation d = CubeDeformation.NONE;
        switch (piece) {
            case HELMET -> {
                b.addBox(-1.0F, -10.6F, -5.2F, 2, 2, 10, d);              // the crest, front to back
                b.texOffs(0, 16).addBox(-0.6F, -11.6F, -3.8F, 1.2F, 1.2F, 7.0F, d);
                b.texOffs(0, 32).addBox(-4.8F, -7.6F, -5.3F, 9.6F, 1.4F, 1.0F, d);   // the brow visor
                b.texOffs(24, 32).addBox(-5.4F, -6.0F, -4.0F, 1.0F, 4.0F, 4.0F, d);  // cheek guards
                b.texOffs(24, 40).addBox(4.4F, -6.0F, -4.0F, 1.0F, 4.0F, 4.0F, d);
            }
            case BREASTPLATE -> {
                b.addBox(-3.6F, 1.4F, -3.4F, 7.2F, 6.4F, 1.0F, d);        // the raised breastplate
                b.texOffs(0, 16).addBox(-2.4F, 7.6F, -3.2F, 4.8F, 2.2F, 0.8F, d);
                b.texOffs(0, 24).addBox(-3.8F, 1.2F, 2.4F, 7.6F, 7.0F, 0.9F, d);    // the backplate
            }
            case RIGHT_PAULDRON, LEFT_PAULDRON -> {
                float x = piece == Piece.RIGHT_PAULDRON ? -4.4F : -0.6F;
                b.addBox(x, -3.4F, -3.0F, 5.0F, 2.2F, 6.0F, d);           // the shoulder plate
                b.texOffs(0, 16).addBox(x + (piece == Piece.RIGHT_PAULDRON ? -0.4F : 0.4F), -1.6F, -3.1F, 5.0F, 1.6F, 6.2F, d);   // and one lapped under it
                b.texOffs(0, 32).addBox(x + (piece == Piece.RIGHT_PAULDRON ? -0.6F : 0.6F), 0.0F, -3.2F, 5.0F, 1.2F, 6.4F, d);
            }
            case BELT -> {
                b.addBox(-4.4F, 10.2F, -2.5F, 8.8F, 1.6F, 5.0F, d);       // the belt
                b.texOffs(0, 16).addBox(-1.2F, 9.9F, -2.9F, 2.4F, 2.2F, 0.6F, d);   // its buckle plate
            }
            case RIGHT_KNEE, LEFT_KNEE -> {
                b.addBox(-2.3F, 4.2F, -3.0F, 4.6F, 3.2F, 1.0F, d);        // the knee guard
                b.texOffs(0, 16).addBox(-1.6F, 3.4F, -3.2F, 3.2F, 1.0F, 1.0F, d);
            }
            case RIGHT_BOOT, LEFT_BOOT -> {
                b.addBox(-2.5F, 8.6F, -2.6F, 5.0F, 1.2F, 5.2F, d);        // the cuff
                b.texOffs(0, 16).addBox(-2.3F, 10.6F, -3.4F, 4.6F, 1.5F, 1.0F, d);  // the toe cap
            }
        }
        root.addOrReplaceChild("piece", b, PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible) return;
        PlayerModel m = this.getParentModel();
        this.wear(pose, collector, light, state, state.headEquipment, m.head, Piece.HELMET);
        this.wear(pose, collector, light, state, state.chestEquipment, m.body, Piece.BREASTPLATE);
        this.wear(pose, collector, light, state, state.chestEquipment, m.rightArm, Piece.RIGHT_PAULDRON);
        this.wear(pose, collector, light, state, state.chestEquipment, m.leftArm, Piece.LEFT_PAULDRON);
        this.wear(pose, collector, light, state, state.legsEquipment, m.body, Piece.BELT);
        this.wear(pose, collector, light, state, state.legsEquipment, m.rightLeg, Piece.RIGHT_KNEE);
        this.wear(pose, collector, light, state, state.legsEquipment, m.leftLeg, Piece.LEFT_KNEE);
        this.wear(pose, collector, light, state, state.feetEquipment, m.rightLeg, Piece.RIGHT_BOOT);
        this.wear(pose, collector, light, state, state.feetEquipment, m.leftLeg, Piece.LEFT_BOOT);
    }

    private void wear(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, ItemStack worn, ModelPart part, Piece piece) {
        if (worn == null || worn.isEmpty() || !WeaponSkins.armor(worn)) return;
        WeaponSkins.Skin skin = WeaponSkins.skin(worn);
        if (skin == null) return;
        Model<Unit> model = this.models.get(piece);
        if (model == null) return;
        pose.pushPose();
        part.translateAndRotate(pose);
        Identifier texture = TEXTURES.computeIfAbsent(skin.id(), id -> Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/entity/skin_armor/" + id + ".png"));
        collector.submitModel(model, Unit.INSTANCE, pose, texture, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();
    }
}
