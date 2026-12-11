package com.alexh.capitalism.client;

import com.alexh.capitalism.friendsville.SandCrab;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

import static com.alexh.capitalism.client.BoatKit.*;

// ═════════════ The Sand Crab (friendsville/SandCrab) ═════════════
// A giant crab (drawn 2.2x by its SCALE attribute, near five blocks across): a wide, domed carapace of sun-baked sand
// and orange, spiked along its front rim, crusted with barnacles, seaweed trailing off the back; eyes glowing amber on
// stalks; two huge armoured crusher claws with toothed pincers that open and snap; four legs a side. Enraged, cracks of
// molten light open across its shell. Poses (SandCrabRenderer.State): scuttling, SNAP (claws wide, then slammed shut),
// SLAM (reared up, claws high, pounding the sand), BURROW (sinking into the sand / bursting out), WHIRL (claws flung
// wide), BUBBLES (frothing, claws clacking), RAGE (reared up, claws spread, shaking).
// Model pixels: y down, feet at 24, facing -z.
public class SandCrabModel extends EntityModel<SandCrabRenderer.State> {

    public static final ModelLayerLocation LAYER = DecorModels.layer("sand_crab");
    private static final float BODY_Y = 13.0F, CLAW_Y = 13.0F, LEG_Y = 14.0F;
    private static final float[] LEG_Z = {-5.0F, -1.5F, 2.0F, 5.5F};

    private final ModelPart body;
    private final ModelPart eyes;
    private final ModelPart cracks;
    private final ModelPart[] claws = new ModelPart[2];
    private final ModelPart[] fingers = new ModelPart[2];
    private final ModelPart[][] legs = new ModelPart[2][4];

    public SandCrabModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.eyes = this.body.getChild("eyes");
        this.cracks = this.body.getChild("cracks");
        for (int s = 0; s < 2; s++) {
            this.claws[s] = root.getChild("claw" + s);
            this.fingers[s] = this.claws[s].getChild("hand").getChild("finger");
            for (int i = 0; i < 4; i++) this.legs[s][i] = root.getChild("leg" + s + i);
        }
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        BoatKit.resetNudges();

        // ── the carapace ──
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, BODY_Y, 0.0F));
        BoatKit b = new BoatKit(body);
        b.box(CANVAS, 0, 0, -13.0F, -4.0F, -9.0F, 26.0F, 6.0F, 18.0F);
        b.box(CANVAS, 0, 4, -11.0F, -6.5F, -7.5F, 22.0F, 2.5F, 15.0F);
        b.box(CANVAS, 10, 10, -7.0F, -8.0F, -5.0F, 14.0F, 1.5F, 10.0F);
        b.box(SCALE, 0, 0, -12.5F, -1.5F, -10.0F, 25.0F, 3.5F, 1.5F);
        b.box(WHITE, 0, 0, -11.0F, 2.0F, -8.0F, 22.0F, 2.0F, 16.0F);
        // spikes along the front rim and down the sides
        for (int i = 0; i < 7; i++) {
            float x = -10.5F + i * 3.5F;
            b.line(ACCENT, x, -3.5F, -9.0F, x * 1.08F, -5.2F, -11.8F, 1.3F);
        }
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 4; i++) {
                float z = -6.0F + i * 4.0F;
                b.line(ACCENT, side * 12.5F, -3.0F, z, side * 15.0F, -4.6F, z + 1.0F, 1.2F);
            }
        }
        // barnacles crusting the dome
        float[][] barn = {{-7, -6.6F, -2}, {-4, -8.1F, 2}, {5, -6.6F, -4}, {8, -5.2F, 3}, {1, -8.1F, -2}, {-9, -4.8F, 5}};
        for (float[] p : barn) {
            b.box(GREY, 0, 0, p[0] - 1.2F, p[1] - 1.4F, p[2] - 1.2F, 2.4F, 1.4F, 2.4F);
            b.box(BLACK, 0, 0, p[0] - 0.5F, p[1] - 1.5F, p[2] - 0.5F, 1.0F, 0.2F, 1.0F);
        }
        // seaweed hanging off the back of the shell
        for (int i = 0; i < 5; i++) {
            float x = -8.0F + i * 4.0F;
            b.line(MOSS, x, -4.0F, 8.8F, x + (i % 2 == 0 ? 1.0F : -1.0F), 3.5F, 10.2F, 1.0F);
        }
        // the mouth: dark, with mandibles working at it
        b.box(BLACK, 0, 0, -3.5F, -1.0F, -10.3F, 7.0F, 3.0F, 0.5F);
        b.line(BONE, -2.0F, 0.0F, -10.4F, -1.0F, 2.8F, -11.2F, 0.8F);
        b.line(BONE, 2.0F, 0.0F, -10.4F, 1.0F, 2.8F, -11.2F, 0.8F);
        body.addOrReplaceChild("statics", b.statics, PartPose.ZERO);

        // the eyes, up on stalks
        PartDefinition eyes = body.addOrReplaceChild("eyes", CubeListBuilder.create(), PartPose.offset(0.0F, -5.0F, -8.0F));
        BoatKit e = new BoatKit(eyes);
        for (int side = -1; side <= 1; side += 2) {
            e.line(ENGINE, side * 3.0F, 0.0F, 0.0F, side * 4.0F, -7.0F, -1.0F, 1.3F);
            e.box(NAV_RED, 0, 0, side * 4.0F - 1.2F, -9.2F, -2.2F, 2.4F, 2.4F, 2.4F);
            e.box(BLACK, 0, 0, side * 4.0F - 0.5F, -8.4F, -2.45F, 1.0F, 1.0F, 0.3F);
        }
        eyes.addOrReplaceChild("statics", e.statics, PartPose.ZERO);

        // cracks of molten light across the shell (only when enraged)
        PartDefinition cracks = body.addOrReplaceChild("cracks", CubeListBuilder.create(), PartPose.ZERO);
        BoatKit c = new BoatKit(cracks);
        c.line(FIRE, -9.0F, -6.7F, -5.0F, -3.0F, -8.2F, 1.0F, 0.5F);
        c.line(FIRE, -3.0F, -8.2F, 1.0F, 2.0F, -8.2F, -3.0F, 0.5F);
        c.line(FIRE, 4.0F, -6.7F, 2.0F, 10.0F, -4.2F, 6.0F, 0.5F);
        c.line(FIRE, -12.0F, -2.0F, 0.0F, -13.2F, 0.5F, 4.0F, 0.5F);
        c.line(FIRE, 12.0F, -2.0F, -3.0F, 13.2F, 0.5F, 1.0F, 0.5F);
        cracks.addOrReplaceChild("statics", c.statics, PartPose.ZERO);

        // ── the claws: an arm out front, a crusher of a hand, a moving finger on top ──
        for (int s = 0; s < 2; s++) {
            float side = s == 0 ? -1.0F : 1.0F;
            PartDefinition claw = root.addOrReplaceChild("claw" + s, CubeListBuilder.create(), PartPose.offset(side * 10.0F, CLAW_Y, -8.0F));
            BoatKit a = new BoatKit(claw);
            a.line(WHITE, 0.0F, 0.0F, 0.0F, side * 3.0F, -1.0F, -6.0F, 3.0F);
            a.box(SCALE, 0, 0, side * 3.0F - 2.0F, -3.0F, -7.5F, 4.0F, 4.0F, 3.0F);
            claw.addOrReplaceChild("statics", a.statics, PartPose.ZERO);
            PartDefinition hand = claw.addOrReplaceChild("hand", CubeListBuilder.create(), PartPose.offset(side * 3.5F, -1.0F, -8.0F));
            BoatKit h = new BoatKit(hand);
            h.box(SCALE, 0, 0, -4.5F, -4.0F, -8.0F, 9.0F, 7.0F, 8.0F);
            h.box(SCALE, 0, 12, -3.5F, 0.5F, -16.0F, 7.0F, 2.8F, 8.5F);
            for (int i = 0; i < 4; i++) h.line(BONE, -1.5F + (i % 2) * 3.0F, 0.6F, -9.0F - i * 1.8F, -1.5F + (i % 2) * 3.0F, -0.8F, -9.4F - i * 1.8F, 0.8F);
            h.line(ACCENT, -4.0F, -4.0F, -3.0F, -5.5F, -6.0F, -1.0F, 1.0F);
            h.line(ACCENT, 4.0F, -4.0F, -3.0F, 5.5F, -6.0F, -1.0F, 1.0F);
            hand.addOrReplaceChild("statics", h.statics, PartPose.ZERO);
            PartDefinition finger = hand.addOrReplaceChild("finger", CubeListBuilder.create(), PartPose.offset(0.0F, -1.5F, -8.0F));
            BoatKit f = new BoatKit(finger);
            f.box(SCALE, 0, 0, -3.0F, -2.6F, -8.0F, 6.0F, 2.6F, 8.0F);
            f.line(SCALE, 0.0F, -1.3F, -8.0F, 0.0F, 0.6F, -10.0F, 2.0F);
            for (int i = 0; i < 3; i++) f.line(BONE, -1.2F + (i % 2) * 2.4F, -0.2F, -1.5F - i * 2.2F, -1.2F + (i % 2) * 2.4F, 1.2F, -1.9F - i * 2.2F, 0.8F);
            finger.addOrReplaceChild("statics", f.statics, PartPose.ZERO);
        }

        // ── the legs: up and out from the shell, then down to a pointed foot ──
        for (int s = 0; s < 2; s++) {
            float side = s == 0 ? -1.0F : 1.0F;
            for (int i = 0; i < 4; i++) {
                PartDefinition leg = root.addOrReplaceChild("leg" + s + i, CubeListBuilder.create(), PartPose.offset(side * 11.0F, LEG_Y, LEG_Z[i]));
                BoatKit l = new BoatKit(leg);
                float spread = (i - 1.5F) * 2.2F;
                l.line(WHITE, 0.0F, 0.0F, 0.0F, side * 7.0F, -4.0F, spread, 2.2F);
                l.line(CANVAS, side * 7.0F, -4.0F, spread, side * 10.5F, 7.0F, spread * 1.3F, 1.8F);
                l.line(BONE, side * 10.5F, 7.0F, spread * 1.3F, side * 11.0F, 10.0F, spread * 1.35F, 1.0F);
                leg.addOrReplaceChild("statics", l.statics, PartPose.ZERO);
            }
        }
        return LayerDefinition.create(mesh, 256, 256);
    }

    @Override
    public void setupAnim(SandCrabRenderer.State state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float a = state.actionTicks;
        float walk = state.walkAnimationPos * 1.4F;
        float amount = Math.min(1.0F, state.walkAnimationSpeed * 1.5F);
        this.cracks.visible = state.enraged;
        float shake = state.enraged ? 0.04F * Mth.sin(t * 2.3F) : 0.0F;

        // resting pose
        float sink = 0.0F;
        this.body.xRot = 0.0F;
        this.body.zRot = shake;
        this.body.y = BODY_Y + 0.4F * Mth.sin(t * 0.1F);
        this.eyes.xRot = 0.1F * Mth.sin(t * 0.07F);
        this.eyes.yRot = 0.15F * Mth.sin(t * 0.05F);
        float[] clawX = new float[2], clawY = new float[2], open = new float[2];
        for (int s = 0; s < 2; s++) {
            float side = s == 0 ? -1.0F : 1.0F;
            clawX[s] = -0.15F + 0.06F * Mth.sin(t * 0.09F + s);
            clawY[s] = side * 0.15F;
            open[s] = 0.25F + 0.2F * Mth.sin(t * 0.12F + s * 1.7F);
        }
        // scuttling: the legs ripple
        for (int s = 0; s < 2; s++) {
            float side = s == 0 ? -1.0F : 1.0F;
            for (int i = 0; i < 4; i++) {
                float phase = walk + i * 1.3F + s * Mth.PI;
                ModelPart leg = this.legs[s][i];
                leg.yRot = 0.35F * Mth.sin(phase) * amount;
                leg.zRot = side * (0.25F * Math.max(0.0F, Mth.cos(phase)) * amount + 0.03F * Mth.sin(t * 0.1F + i));
                leg.xRot = 0.0F;
            }
        }

        switch (state.action) {
            case SandCrab.SNAP -> {
                if (a < 12) {
                    float k = a / 12.0F;
                    for (int s = 0; s < 2; s++) {
                        float side = s == 0 ? -1.0F : 1.0F;
                        clawX[s] = -0.6F * k;
                        clawY[s] = side * 0.7F * k;
                        open[s] = 1.0F * k;
                    }
                    this.body.xRot = -0.15F * k;
                } else {
                    float k = Math.max(0.0F, 1.0F - (a - 12.0F) / 12.0F);
                    for (int s = 0; s < 2; s++) {
                        float side = s == 0 ? -1.0F : 1.0F;
                        clawX[s] = 0.25F * k;
                        clawY[s] = -side * 0.25F * k;
                        open[s] = 0.0F;
                    }
                    this.body.xRot = 0.12F * k;
                }
            }
            case SandCrab.SLAM -> {
                float rear = a < 20 ? a / 20.0F : 1.0F;
                float pound = 0.0F;
                for (int k = 0; k < 3; k++) {
                    float d = a - (20 + k * 7);
                    if (d >= 0 && d < 7) pound = Math.max(pound, 1.0F - d / 7.0F);
                }
                this.body.xRot = -0.45F * rear + 0.4F * pound;
                this.body.y -= 4.0F * rear - 3.0F * pound;
                for (int s = 0; s < 2; s++) {
                    clawX[s] = -1.7F * rear + 1.9F * pound;
                    open[s] = 0.6F;
                }
            }
            case SandCrab.BURROW -> {
                if (a < SandCrab.BURROW_DOWN) sink = 22.0F * a / SandCrab.BURROW_DOWN;
                else if (a < SandCrab.BURROW_UP) sink = 22.0F;
                else sink = Math.max(0.0F, 22.0F * (1.0F - (a - SandCrab.BURROW_UP) / 6.0F));
                this.body.zRot = 0.12F * Mth.sin(t * 1.8F);
                if (a >= SandCrab.BURROW_UP) for (int s = 0; s < 2; s++) {
                    clawX[s] = -1.4F;
                    open[s] = 0.9F;
                }
            }
            case SandCrab.WHIRL -> {
                for (int s = 0; s < 2; s++) {
                    float side = s == 0 ? -1.0F : 1.0F;
                    clawY[s] = side * 1.35F;
                    clawX[s] = -0.2F;
                    open[s] = 0.8F;
                }
                this.body.zRot = 0.1F * Mth.sin(t * 0.9F);
            }
            case SandCrab.BUBBLES -> {
                this.body.xRot = -0.1F;
                this.body.zRot = 0.05F * Mth.sin(t * 1.6F);
                for (int s = 0; s < 2; s++) {
                    clawX[s] = -0.5F;
                    open[s] = 0.5F + 0.5F * Mth.sin(t * 1.4F + s * Mth.PI);
                }
            }
            case SandCrab.RAGE -> {
                float k = Math.min(1.0F, a / 10.0F);
                this.body.xRot = -0.5F * k;
                this.body.y -= 5.0F * k;
                this.body.zRot = 0.08F * Mth.sin(t * 2.6F);
                for (int s = 0; s < 2; s++) {
                    float side = s == 0 ? -1.0F : 1.0F;
                    clawX[s] = -1.9F * k;
                    clawY[s] = side * 0.9F * k;
                    open[s] = 1.1F * k;
                }
            }
            default -> {
            }
        }
        // flinching when hit
        this.body.xRot -= 0.15F * state.flinch;

        this.body.y += sink;
        for (int s = 0; s < 2; s++) {
            this.claws[s].xRot = clawX[s];
            this.claws[s].yRot = clawY[s];
            this.claws[s].y = CLAW_Y + sink + (this.body.y - BODY_Y - sink);
            this.fingers[s].xRot = -open[s];
            for (int i = 0; i < 4; i++) this.legs[s][i].y = LEG_Y + sink;
        }
    }
}
