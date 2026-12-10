package com.alexh.capitalism.client;

import com.alexh.capitalism.town.OlMayor;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;

// The Ol' Mayor (town/OlMayor) in his rocking chair, one model: everything hangs off `rock`, whose pivot is the middle
// of the floor under the rockers, so the man and his chair tip back and forth together (one rock per
// OlMayor.ROCK_TICKS, the creak at the back of it).
//  The chair: curved oak rockers (a flat middle and two tipped-up ends), four legs, a seat with a red leather cushion, a
//  tall backrest leaning back (two uprights, three slats, a top rail) and armrests on spindles.
//  Him: sitting back on the cushion, leaning back a little; a bald head with a white fringe, bushy white brows, round
//  gold spectacles and a big white beard down onto his chest; a red plaid flannel shirt under denim overalls (bib,
//  straps, brass buttons); his hands resting forward on his lap; thighs forward, shins down, brown work boots.
// His head follows you. Texture: textures/entity/ol_mayor.png (128 x 64, tools/make_ol_mayor.ps1, which knows these
// boxes). Units are pixels; in `rock`, y = 0 is the floor and up is negative.
public class OlMayorModel extends EntityModel<LivingEntityRenderState> {

    private final ModelPart rock;
    private final ModelPart head;
    private final ModelPart leftArm;
    private final ModelPart rightArm;

    public OlMayorModel(ModelPart root) {
        super(root);
        this.rock = root.getChild("rock");
        ModelPart body = this.rock.getChild("body");
        this.head = body.getChild("head");
        this.leftArm = body.getChild("left_arm");
        this.rightArm = body.getChild("right_arm");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition rock = root.addOrReplaceChild("rock", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));

        chair(rock);
        // ── him ──
        // the body sits on the cushion, leaning back a little against the backrest
        PartDefinition body = rock.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 16).addBox(-4.0F, -12.0F, -2.0F, 8, 12, 4),
            PartPose.offsetAndRotation(0.0F, -11.0F, 1.5F, 0.12F, 0.0F, 0.0F));
        // the head and his big white beard, down over his chest
        body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8, 8, 8)
                .texOffs(32, 0).addBox(-4.0F, -3.0F, -4.6F, 8, 7, 2),
            PartPose.offset(0.0F, -12.0F, 0.0F));
        // arms reaching forward, hands resting on his lap
        body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(24, 16).addBox(-3.0F, -2.0F, -2.0F, 4, 12, 4),
            PartPose.offsetAndRotation(-5.0F, -10.0F, 0.0F, -1.0F, 0.1F, 0.08F));
        body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(40, 16).addBox(-1.0F, -2.0F, -2.0F, 4, 12, 4),
            PartPose.offsetAndRotation(5.0F, -10.0F, 0.0F, -1.0F, -0.1F, -0.08F));
        // legs: thighs out along the cushion, shins down to the floor (boots at the bottom)
        for (int side = -1; side <= 1; side += 2) {
            String s = side < 0 ? "right" : "left";
            PartDefinition thigh = rock.addOrReplaceChild(s + "_thigh", CubeListBuilder.create().texOffs(side < 0 ? 0 : 16, 32)
                    .addBox(-2.0F, 0.0F, -2.0F, 4, 6, 4),
                PartPose.offsetAndRotation(side * 2.0F, -13.0F, -1.0F, -1.45F, side * -0.06F, 0.0F));
            thigh.addOrReplaceChild(s + "_shin", CubeListBuilder.create().texOffs(side < 0 ? 32 : 48, 32)
                    .addBox(-2.0F, 0.0F, -2.0F, 4, 9, 4),
                PartPose.offsetAndRotation(0.0F, 6.0F, 0.0F, 1.6F, 0.0F, 0.0F));
        }
        return LayerDefinition.create(mesh, 128, 64);
    }

    // The rocking chair, on `rock` (its pivot: the floor under the rockers). Also client/RockingChairModel's.
    public static void chair(PartDefinition rock) {
        for (int side = -1; side <= 1; side += 2) {
            String s = side < 0 ? "right" : "left";
            float x = side * 5.5F;
            // a rocker: flat in the middle, tipped up at both ends
            rock.addOrReplaceChild(s + "_rocker", CubeListBuilder.create().texOffs(64, 0).addBox(-0.5F, -1.0F, -6.0F, 1, 1, 12),
                PartPose.offset(x, 0.0F, 0.0F));
            rock.addOrReplaceChild(s + "_rocker_front", CubeListBuilder.create().texOffs(64, 14).addBox(-0.5F, -1.0F, -4.0F, 1, 1, 4),
                PartPose.offsetAndRotation(x, 0.0F, -6.0F, -0.45F, 0.0F, 0.0F));
            rock.addOrReplaceChild(s + "_rocker_back", CubeListBuilder.create().texOffs(64, 14).addBox(-0.5F, -1.0F, 0.0F, 1, 1, 4),
                PartPose.offsetAndRotation(x, 0.0F, 6.0F, 0.45F, 0.0F, 0.0F));
            // legs, front and back, from the rocker up to the seat
            rock.addOrReplaceChild(s + "_front_leg", CubeListBuilder.create().texOffs(76, 14).addBox(-0.5F, -7.0F, -0.5F, 1, 7, 1),
                PartPose.offset(x, -1.0F, -4.5F));
            rock.addOrReplaceChild(s + "_back_leg", CubeListBuilder.create().texOffs(76, 14).addBox(-0.5F, -7.0F, -0.5F, 1, 7, 1),
                PartPose.offset(x, -1.0F, 4.5F));
            // an armrest on a spindle, front to back
            rock.addOrReplaceChild(s + "_spindle", CubeListBuilder.create().texOffs(116, 0).addBox(-0.5F, -5.0F, -0.5F, 1, 5, 1),
                PartPose.offset(side * 6.0F, -10.0F, -4.0F));
            rock.addOrReplaceChild(s + "_armrest", CubeListBuilder.create().texOffs(96, 36).addBox(-1.0F, -1.0F, -5.0F, 2, 1, 10),
                PartPose.offset(side * 6.0F, -15.0F, 0.5F));
        }
        // the seat and its cushion
        rock.addOrReplaceChild("seat", CubeListBuilder.create().texOffs(64, 22).addBox(-6.0F, -2.0F, -6.0F, 12, 2, 12),
            PartPose.offset(0.0F, -8.0F, 0.0F));
        rock.addOrReplaceChild("cushion", CubeListBuilder.create().texOffs(0, 48).addBox(-5.0F, -1.0F, -5.0F, 10, 1, 10),
            PartPose.offset(0.0F, -10.0F, 0.0F));
        // the backrest, leaning back from the back of the seat
        rock.addOrReplaceChild("backrest", CubeListBuilder.create()
                .texOffs(112, 0).addBox(-5.75F, -18.0F, -0.5F, 1, 18, 1)
                .texOffs(112, 0).addBox(4.75F, -18.0F, -0.5F, 1, 18, 1)
                .texOffs(64, 48).addBox(-5.0F, -6.0F, -0.5F, 10, 2, 1)
                .texOffs(64, 48).addBox(-5.0F, -11.0F, -0.5F, 10, 2, 1)
                .texOffs(64, 48).addBox(-5.0F, -16.0F, -0.5F, 10, 2, 1)
                .texOffs(64, 52).addBox(-6.0F, -20.0F, -1.0F, 12, 2, 2),
            PartPose.offsetAndRotation(0.0F, -10.0F, 5.5F, 0.2F, 0.0F, 0.0F));
    }

    @Override
    public void setupAnim(LivingEntityRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        // the rock: back and forth on the rockers, a little further back than forward
        float swing = Mth.sin(t * Mth.TWO_PI / OlMayor.ROCK_TICKS);
        this.rock.xRot = swing * 0.09F + 0.02F;
        // his hands rise and fall a touch with each breath
        this.rightArm.xRot = -1.0F + Mth.sin(t * 0.05F) * 0.03F;
        this.leftArm.xRot = -1.0F - Mth.sin(t * 0.05F) * 0.03F;
        // he looks at you (the body leans back, so the head tips forward to make up for it)
        this.head.yRot = Mth.clamp(state.yRot, -70.0F, 70.0F) * Mth.DEG_TO_RAD;
        this.head.xRot = state.xRot * Mth.DEG_TO_RAD - 0.1F;
    }
}
