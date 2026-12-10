package com.alexh.capitalism.client;

import com.alexh.capitalism.cases.GrandpaPhoenix;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;

// Grandpa Phoenix (cases/GrandpaPhoenix) on his ammo crate, one model. An original design (Cases.md): an old soldier
// hunched forward on an olive ammo crate; a black balaclava rolled up into a beanie, aviators pushed up on it, white
// stubble; a tan scarf; an olive tactical vest with a bandolier of brass keys over a stained white tank top; desert camo
// cargo pants and cracked boots. His right forearm rests on his knee; his left hand is up in front of him, spinning a
// brass key on one finger (one turn per GrandpaPhoenix.SPIN_TICKS). His head follows you.
// Texture: textures/entity/grandpa_phoenix.png (128 x 64, tools/make_grandpa_phoenix.ps1, which knows these boxes).
// Units are pixels; y = 0 is the floor and up is negative.
public class GrandpaPhoenixModel extends EntityModel<LivingEntityRenderState> {

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart leftArm;
    private final ModelPart key;

    public GrandpaPhoenixModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.leftArm = this.body.getChild("left_arm");
        this.key = this.leftArm.getChild("key");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // the ammo crate he sits on (its top at y 8)
        root.addOrReplaceChild("crate", CubeListBuilder.create().texOffs(64, 0).addBox(-7.0F, -8.0F, -4.0F, 14, 8, 10),
            PartPose.offset(0.0F, 24.0F, 0.0F));
        // the body, on the crate, hunched forward a little; his vest over it; the scarf round his neck
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-4.0F, -12.0F, -2.0F, 8, 12, 4)
                .texOffs(24, 16).addBox(-4.0F, -11.0F, -2.0F, 8, 9, 4, new CubeDeformation(0.45F))
                .texOffs(64, 20).addBox(-4.5F, -12.5F, -2.5F, 9, 2, 5),
            PartPose.offsetAndRotation(0.0F, 16.0F, 0.5F, 0.15F, 0.0F, 0.0F));
        // the head, with the balaclava rolled up like a beanie on top
        body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8, 8, 8)
                .texOffs(32, 0).addBox(-4.0F, -8.3F, -4.0F, 8, 3, 8, new CubeDeformation(0.3F)),
            PartPose.offset(0.0F, -12.0F, 0.0F));
        // right arm: forearm down onto his knee
        body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(48, 16).addBox(-3.0F, -2.0F, -2.0F, 4, 12, 4),
            PartPose.offsetAndRotation(-5.0F, -10.0F, 0.0F, -0.75F, 0.15F, 0.1F));
        // left arm: up in front of him, the key spinning on his finger
        PartDefinition left = body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(0, 32).addBox(-1.0F, -2.0F, -2.0F, 4, 12, 4),
            PartPose.offsetAndRotation(5.0F, -10.0F, 0.0F, -1.35F, -0.35F, 0.0F));
        left.addOrReplaceChild("key", CubeListBuilder.create().texOffs(112, 0).addBox(-0.5F, -0.5F, -3.0F, 1, 1, 3),
            PartPose.offset(1.0F, 11.0F, 0.0F));
        // legs: thighs forward along the crate, shins straight down to the floor
        for (int side = -1; side <= 1; side += 2) {
            String s = side < 0 ? "right" : "left";
            PartDefinition thigh = root.addOrReplaceChild(s + "_thigh", CubeListBuilder.create().texOffs(side < 0 ? 16 : 32, 32)
                    .addBox(-2.0F, 0.0F, -2.0F, 4, 6, 4),
                PartPose.offsetAndRotation(side * 2.1F, 14.0F, 0.5F, -Mth.HALF_PI, side * -0.12F, 0.0F));
            thigh.addOrReplaceChild(s + "_shin", CubeListBuilder.create().texOffs(side < 0 ? 16 : 32, 44)
                    .addBox(-2.0F, 0.0F, -2.0F, 4, 10, 4),
                PartPose.offsetAndRotation(0.0F, 6.0F, 0.0F, Mth.HALF_PI, 0.0F, 0.0F));
        }
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(LivingEntityRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        // he breathes: a slow rise and fall of the shoulders
        this.body.xRot = 0.15F + Mth.sin(t * 0.06F) * 0.015F;
        // the key goes round and round on his finger; his hand bobs with it
        this.key.yRot = t * Mth.TWO_PI / GrandpaPhoenix.SPIN_TICKS;
        this.leftArm.xRot = -1.35F + Mth.sin(t * Mth.TWO_PI / GrandpaPhoenix.SPIN_TICKS) * 0.03F;
        // he looks at you (the body hunches forward, so the head tips back to make up for it)
        this.head.yRot = Mth.clamp(state.yRot, -70.0F, 70.0F) * Mth.DEG_TO_RAD;
        this.head.xRot = state.xRot * Mth.DEG_TO_RAD - 0.15F;
    }
}
