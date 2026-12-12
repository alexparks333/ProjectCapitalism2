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

import java.util.ArrayList;
import java.util.List;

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


    // ── animation ──
    // Each move is keyframed: rows of {tick, values...}, eased between (smoothstep), held past the ends. A claw's row:
    // {tick, pitch (minus raises it), out (spread away from the body), back (pulled back, minus thrust forward), open}.
    private static final float[] REST = {-0.15F, 0.1F, 0.0F, 0.3F};
    private static final float[] GUARD = {-0.4F, 0.25F, 0.8F, 0.45F};

    private static float smooth(float k) {
        k = Mth.clamp(k, 0.0F, 1.0F);
        return k * k * (3 - 2 * k);
    }

    private static float[] track(float a, List<float[]> keys) {
        int n = keys.get(0).length - 1;
        float[] out = new float[n];
        if (a <= keys.get(0)[0]) {
            System.arraycopy(keys.get(0), 1, out, 0, n);
            return out;
        }
        for (int i = 0; i < keys.size() - 1; i++) {
            float[] k0 = keys.get(i), k1 = keys.get(i + 1);
            if (a < k1[0]) {
                float k = smooth((a - k0[0]) / Math.max(0.001F, k1[0] - k0[0]));
                for (int j = 0; j < n; j++) out[j] = Mth.lerp(k, k0[j + 1], k1[j + 1]);
                return out;
            }
        }
        System.arraycopy(keys.get(keys.size() - 1), 1, out, 0, n);
        return out;
    }

    private static float[] key(float t, float... v) {
        float[] k = new float[v.length + 1];
        k[0] = t;
        System.arraycopy(v, 0, k, 1, v.length);
        return k;
    }

    @Override
    public void setupAnim(SandCrabRenderer.State state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float a = state.actionTicks;
        boolean rage = state.enraged;
        float walk = state.walkAnimationPos * 1.4F;
        float amount = Math.min(1.0F, state.walkAnimationSpeed * 1.5F);
        this.cracks.visible = rage;

        // resting pose
        float sink = 0.0F, legLift = 0.0F, legDig = 0.0F, eyesUp = 0.0F;
        float bx = 0.0F, by = 0.4F * Mth.sin(t * 0.1F), byaw = 0.0F, bz = rage ? 0.04F * Mth.sin(t * 2.3F) : 0.0F;
        this.eyes.xRot = 0.1F * Mth.sin(t * 0.07F);
        this.eyes.yRot = 0.15F * Mth.sin(t * 0.05F);
        this.eyes.zRot = 0.0F;
        float[][] claw = new float[2][];
        for (int s = 0; s < 2; s++) {
            claw[s] = REST.clone();
            claw[s][0] += 0.06F * Mth.sin(t * 0.09F + s);
            // idle clacking (faster and wider when enraged)
            claw[s][3] = 0.25F + (rage ? 0.35F : 0.2F) * Mth.sin(t * (rage ? 0.3F : 0.12F) + s * 1.7F);
        }

        switch (state.action) {
            case SandCrab.SNAP -> {
                int[] hits0 = rage ? new int[]{SandCrab.SNAP_A, SandCrab.SNAP_BOTH} : new int[]{SandCrab.SNAP_A};
                int[] hits1 = rage ? new int[]{SandCrab.SNAP_B, SandCrab.SNAP_BOTH} : new int[]{SandCrab.SNAP_B};
                claw[0] = track(a, snapKeys(hits0, SandCrab.snapLength(rage)));
                claw[1] = track(a, snapKeys(hits1, SandCrab.snapLength(rage)));
                // the body dips into each strike and twists toward the claw that's striking
                int[] all = rage ? new int[]{SandCrab.SNAP_A, SandCrab.SNAP_B, SandCrab.SNAP_BOTH} : new int[]{SandCrab.SNAP_A, SandCrab.SNAP_B};
                List<float[]> body = new ArrayList<>();
                body.add(key(0, 0, 0, 0));
                for (int k = 0; k < all.length; k++) {
                    float twist = k == 2 ? 0.0F : k == 0 ? 0.16F : -0.16F;
                    int h = all[k];
                    body.add(key(h - 4, -0.14F, -1.0F, -twist * 0.5F));
                    body.add(key(h, 0.16F, 1.0F, twist));
                    body.add(key(h + 5, 0.02F, 0.2F, twist * 0.3F));
                }
                body.add(key(SandCrab.snapLength(rage), 0, 0, 0));
                float[] b = track(a, body);
                bx = b[0];
                by += b[1];
                byaw = b[2];
                legLift = -0.1F;
            }
            case SandCrab.SLAM -> {
                int n = SandCrab.slams(rage), end = SandCrab.slamLength(rage);
                List<float[]> c = new ArrayList<>(), body = new ArrayList<>();
                c.add(key(0, REST));
                body.add(key(0, 0, 0, 0));
                c.add(key(SandCrab.SLAM_REAR, -2.0F, 0.35F, 1.5F, 0.7F));
                body.add(key(SandCrab.SLAM_REAR, -0.5F, -5.0F, -0.25F));
                for (int k = 0; k < n; k++) {
                    int p = SandCrab.SLAM_FIRST + k * SandCrab.SLAM_GAP;
                    c.add(key(p - 4, -2.15F, 0.4F, 1.6F, 0.85F));
                    c.add(key(p, 0.5F, 0.15F, -3.5F, 0.2F));
                    c.add(key(p + 2, 0.45F, 0.15F, -3.3F, 0.25F));
                    body.add(key(p - 4, -0.58F, -5.8F, -0.3F));
                    body.add(key(p, 0.14F, 1.4F, 0.15F));
                    body.add(key(p + 2, 0.1F, 1.0F, 0.1F));
                }
                c.add(key(end, REST));
                body.add(key(end, 0, 0, 0));
                float[] cp = track(a, c);
                claw[0] = cp;
                claw[1] = cp.clone();
                float[] b = track(a, body);
                bx = b[0];
                by += b[1];
                // reared: legs splay to brace; pounding: they buckle
                legLift = b[2];
            }
            case SandCrab.BURROW -> {
                if (a < SandCrab.BURROW_DOWN) {
                    float k = a / SandCrab.BURROW_DOWN;
                    sink = 22.0F * k * k;
                    bx = 0.25F * smooth(k * 3);
                    bz = 0.12F * Mth.sin(t * 1.8F);
                    legDig = 1.0F;
                    for (int s = 0; s < 2; s++) {
                        // scooping the sand away
                        claw[s] = new float[]{0.3F + 0.6F * Mth.sin(a * 0.9F + s * Mth.PI), 0.45F, -1.0F, 0.7F};
                    }
                } else if (a < SandCrab.BURROW_UP) {
                    // only the eyes up out of the sand, swivelling about; locked on, they tremble
                    sink = 22.0F + 0.6F * Mth.sin(t * 0.5F);
                    eyesUp = 4.0F;
                    this.eyes.yRot = 0.5F * Mth.sin(t * 0.3F);
                    if (a >= SandCrab.BURROW_LOCK) {
                        this.eyes.yRot = 0.0F;
                        this.eyes.xRot = 0.12F * Mth.sin(t * 3.1F);
                        sink -= 2.0F * (a - SandCrab.BURROW_LOCK) / (SandCrab.BURROW_UP - SandCrab.BURROW_LOCK);
                    }
                    legDig = 0.6F;
                } else {
                    // bursting out: up past the floor and back down, claws flung high
                    List<float[]> up = new ArrayList<>();
                    float u = SandCrab.BURROW_UP;
                    up.add(key(u, 22, 0.3F));
                    up.add(key(u + 3, -7, -0.45F));
                    up.add(key(u + 7, 1.5F, 0.1F));
                    up.add(key(u + 10, 0, 0));
                    float[] r = track(a, up);
                    sink = r[0];
                    bx = r[1];
                    List<float[]> c = new ArrayList<>();
                    c.add(key(u, -0.2F, 0.3F, 0.0F, 0.5F));
                    c.add(key(u + 3, -1.9F, 0.7F, 1.0F, 1.25F));
                    c.add(key(u + 10, -1.2F, 0.5F, 0.5F, 1.0F));
                    c.add(key(SandCrab.BURROW_T, REST));
                    claw[0] = track(a, c);
                    claw[1] = claw[0].clone();
                    legLift = a < u + 6 ? -0.4F : 0.0F;
                }
            }
            case SandCrab.WHIRL -> {
                float k = smooth(a / SandCrab.WHIRL_SPIN);
                by += 2.5F * k;
                bx = 0.1F * k;
                if (a >= SandCrab.WHIRL_SPIN) {
                    by += 0.5F * Mth.sin(t * 1.2F) - 1.0F;
                    bz = 0.12F * Mth.sin(t * 0.7F);
                }
                for (int s = 0; s < 2; s++) {
                    float flutter = a >= SandCrab.WHIRL_SPIN ? 0.12F * Mth.sin(t * 1.5F + s * Mth.PI) : 0.0F;
                    claw[s] = new float[]{Mth.lerp(k, REST[0], -0.25F) + flutter, Mth.lerp(k, REST[1], 1.35F), 0.0F, Mth.lerp(k, REST[3], 0.95F)};
                }
                legLift = -0.6F * k;
            }
            case SandCrab.BUBBLES -> {
                // which volley (enraged, a second one once the first's burst has landed)
                int v = rage && a >= SandCrab.BUBBLE_BURST + 6 ? 1 : 0;
                float mark = SandCrab.BUBBLE_MARK + v * SandCrab.BUBBLE_AGAIN, burst = SandCrab.BUBBLE_BURST + v * SandCrab.BUBBLE_AGAIN;
                if (v == 0 && a < mark) {
                    // frothing at the mouth, claws clacking
                    bx = -0.12F + 0.04F * Mth.sin(t * 1.5F);
                    for (int s = 0; s < 2; s++) claw[s] = new float[]{-0.5F, 0.3F, 0.5F, 0.5F + 0.5F * Mth.sin(t * 1.8F + s * Mth.PI)};
                } else if (a < burst) {
                    // claws up, pumping, as the foam rises
                    float k = smooth((a - mark) / 4.0F);
                    by -= 1.5F * k;
                    bz = 0.06F * Mth.sin(t * 2.2F);
                    bx = -0.15F * k;
                    for (int s = 0; s < 2; s++) claw[s] = new float[]{Mth.lerp(k, -0.5F, -1.45F) + 0.2F * Mth.sin(t * 0.8F + s), Mth.lerp(k, 0.3F, 0.55F), 1.0F, 0.9F};
                } else {
                    // the burst: claws slam down
                    List<float[]> c = new ArrayList<>();
                    c.add(key(burst, -1.45F, 0.55F, 1.0F, 0.9F));
                    c.add(key(burst + 2, 0.3F, 0.2F, -2.0F, 0.3F));
                    c.add(key(burst + 10, REST));
                    claw[0] = track(a, c);
                    claw[1] = claw[0].clone();
                    bx = a < burst + 4 ? 0.12F : 0.0F;
                }
            }
            case SandCrab.GRAB -> {
                float l = SandCrab.GRAB_LUNGE, m = SandCrab.GRAB_MISS;
                List<float[]> c = new ArrayList<>();
                c.add(key(0, REST));
                c.add(key(l - 2, -1.6F, 0.6F, 3.5F, 1.3F));
                c.add(key(l, -1.7F, 0.65F, 3.9F, 1.35F));
                c.add(key(l + 3, 0.15F, -0.15F, -6.0F, 1.3F));
                c.add(key(m, 0.2F, -0.15F, -6.0F, 1.2F));
                c.add(key(m + 1, 0.25F, -0.15F, -6.0F, 0.0F));
                c.add(key(SandCrab.GRAB_T, REST));
                claw[1] = track(a, c);
                claw[0] = a < SandCrab.GRAB_T - 4 ? GUARD.clone() : track(a, List.of(key(SandCrab.GRAB_T - 4, GUARD), key(SandCrab.GRAB_T, REST)));
                float[] b = track(a, List.of(key(0, 0, 0), key(l, -0.25F, -0.22F), key(l + 3, 0.18F, 0.15F), key(SandCrab.GRAB_T, 0, 0)));
                bx = b[0];
                byaw = b[1];
                legLift = a < l ? 0.1F : -0.2F;
            }
            case SandCrab.HOLD -> {
                float th = SandCrab.HOLD_THROW;
                List<float[]> c = new ArrayList<>();
                c.add(key(0, 0.0F, -0.1F, -4.0F, 0.0F));
                c.add(key(6, -1.35F, 0.15F, 0.0F, 0.0F));
                c.add(key(th - 6, -1.35F, 0.15F, 0.0F, 0.0F));
                c.add(key(th - 1, -1.55F, 1.1F, 2.5F, 0.0F));
                c.add(key(th + 1, -0.5F, -0.8F, -3.0F, 1.15F));
                c.add(key(th + 4, -0.3F, -0.8F, -3.0F, 1.1F));
                c.add(key(SandCrab.HOLD_T, REST));
                claw[1] = track(a, c);
                if (a > 6 && a < th - 6) {
                    // shaking them about
                    claw[1][1] += 0.22F * Mth.sin(a * 1.3F);
                    claw[1][0] += 0.1F * Mth.sin(a * 2.6F);
                }
                // the other claw up, snapping at them
                claw[0] = new float[]{-0.7F, 0.4F, 1.0F, 0.6F + 0.4F * Mth.sin(t * 1.2F)};
                bz = 0.06F * Mth.sin(a * 1.3F);
                float[] b = track(a, List.of(key(0, 0, 0), key(th - 1, -0.2F, -0.25F), key(th + 1, 0.12F, 0.25F), key(SandCrab.HOLD_T, 0, 0)));
                bx = b[0];
                byaw = b[1];
            }
            case SandCrab.RAGE -> {
                float r = SandCrab.RAGE_ROAR;
                float[] b = track(a, List.of(key(0, 0, 0), key(10, -0.5F, -5.0F), key(r, -0.62F, -6.0F), key(r + 2, -0.35F, -4.0F),
                    key(SandCrab.RAGE_T - 6, -0.3F, -3.0F), key(SandCrab.RAGE_T, 0, 0)));
                bx = b[0];
                by += b[1];
                if (a >= r) bz = 0.1F * Mth.sin(t * 2.6F);
                // spread and roaring, then the claws clash overhead twice
                List<float[]> c = new ArrayList<>();
                c.add(key(0, REST));
                c.add(key(10, -1.9F, 0.9F, 1.0F, 1.1F));
                c.add(key(r, -2.0F, 1.1F, 1.0F, 1.35F));
                c.add(key(23, -2.1F, 0.7F, 0.0F, 1.0F));
                c.add(key(26, -2.2F, -0.55F, 0.0F, 0.0F));
                c.add(key(30, -2.0F, 0.6F, 0.0F, 1.0F));
                c.add(key(34, -2.2F, -0.55F, 0.0F, 0.0F));
                c.add(key(38, -1.8F, 0.6F, 0.0F, 1.0F));
                c.add(key(SandCrab.RAGE_T, REST));
                claw[0] = track(a, c);
                claw[1] = claw[0].clone();
            }
            case SandCrab.DIZZY -> {
                // reeling: rolling side to side, slumped, claws drooping, eyes wobbling round
                bz = 0.22F * Mth.sin(a * 0.25F);
                bx = 0.1F + 0.08F * Mth.sin(a * 0.19F);
                by += 2.0F;
                this.eyes.yRot = 0.8F * Mth.sin(a * 0.5F);
                this.eyes.zRot = 0.3F * Mth.sin(a * 0.5F + 1.0F);
                for (int s = 0; s < 2; s++) claw[s] = new float[]{0.5F + 0.1F * Mth.sin(a * 0.2F + s), 0.4F, 0.5F, 0.8F + 0.2F * Mth.sin(a * 0.3F + s)};
                legLift = 0.25F + 0.08F * Mth.sin(a * 0.4F);
            }
            default -> {
            }
        }
        // flinching when hit
        bx -= 0.15F * state.flinch;

        this.body.xRot = bx;
        this.body.yRot = byaw;
        this.body.zRot = bz;
        this.body.y = BODY_Y + by + sink;
        this.eyes.y = -5.0F - eyesUp;
        float rise = by;
        for (int s = 0; s < 2; s++) {
            float side = s == 0 ? -1.0F : 1.0F;
            float[] c = claw[s];
            this.claws[s].xRot = c[0];
            // (a positive yaw swings a part's front toward -x: out is away from its own side)
            this.claws[s].yRot = -side * c[1] + byaw;
            this.claws[s].y = CLAW_Y + sink + rise;
            this.claws[s].z = -8.0F + c[2];
            this.fingers[s].xRot = -c[3];
            // the legs: scuttling, digging, braced or tucked
            for (int i = 0; i < 4; i++) {
                ModelPart leg = this.legs[s][i];
                float phase = walk + i * 1.3F + s * Mth.PI;
                float dig = legDig * Mth.sin(t * 1.6F + i * 1.1F + s * Mth.PI);
                leg.yRot = 0.35F * Mth.sin(phase) * amount + 0.5F * dig;
                leg.zRot = side * (0.25F * Math.max(0.0F, Mth.cos(phase)) * amount + 0.03F * Mth.sin(t * 0.1F + i) + legLift + 0.25F * Math.max(0.0F, dig));
                leg.xRot = 0.0F;
                leg.y = LEG_Y + sink + Math.max(0.0F, rise) * 0.5F;
            }
        }
        // rage: stamping before the roar, legs lifting in turn
        if (state.action == SandCrab.RAGE && a < SandCrab.RAGE_ROAR) {
            int beat = (int) (a / 4) % 2;
            for (int s = 0; s < 2; s++) for (int i = 0; i < 4; i++) {
                if ((i + s) % 2 == beat) this.legs[s][i].zRot -= (s == 0 ? -1.0F : 1.0F) * 0.35F;
            }
        }
    }

    // a claw snapping at these ticks: cocked back wide, crashing shut forward, back on guard between, resting at the end
    private static List<float[]> snapKeys(int[] hits, int end) {
        List<float[]> keys = new ArrayList<>();
        keys.add(key(0, GUARD));
        for (int h : hits) {
            keys.add(key(Math.max(keys.get(keys.size() - 1)[0] + 0.5F, h - 11), GUARD));
            keys.add(key(h - 3, -0.85F, 0.75F, 3.0F, 1.2F));
            keys.add(key(h - 1, -0.95F, 0.82F, 3.4F, 1.25F));
            keys.add(key(h, 0.35F, -0.35F, -5.0F, 0.0F));
            keys.add(key(h + 2, 0.4F, -0.38F, -5.5F, 0.0F));
            keys.add(key(h + 9, GUARD));
        }
        keys.add(key(end, REST));
        return keys;
    }
}
