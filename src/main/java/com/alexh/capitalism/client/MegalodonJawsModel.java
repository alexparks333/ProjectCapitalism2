package com.alexh.capitalism.client;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

import static com.alexh.capitalism.client.BoatKit.*;

// The Megalodon Jaws (decor/BloodDecorKind.MEGALODON_JAWS, Fishing.md > The Megalodon Jaws): the Fisherman mounts five
// Meg Teeth into the great shark's whole jaw, on a wall, three blocks wide and three tall. A rough board of old
// weathered planks (gaps between them, rusty nails, hung from a rope), and on it the jaw as a shark's really is: much
// wider than tall, the upper jaw a low, flattened arch, the lower a deeper U, the two meeting at knotted hinges at the
// corners; old yellowed cartilage (CANVAS, painted for it by tools/BoatTex.cs), thicker along the lower jaw, wet dark
// gums (RED) inside it, and the teeth: broad flat triangles like the Meg Tooth itself, raking in toward the middle, the
// front row biggest at the front and smaller toward the corners, the rows behind smaller and folded back flat like a
// shark's spares; old blood on the lower ones. Its back (-x) is against the wall. Drawn by client/BloodDecorRenderer
// (model pixels, y DOWN, y = 0 the bottom of its footprint, centred on its 3 x 3).
public class MegalodonJawsModel extends BloodDecorModels.Base {

    public static final ModelLayerLocation LAYER = DecorModels.layer("megalodon_jaws");

    // the jaw: its middle (where upper and lower meet), half its width, how high the upper jaw rises and how deep
    // the lower one drops
    static final double CY = -24.0, RZ = 20.0, UP = 10.5, DOWN = 13.0;
    static final int STEPS = 24;

    public MegalodonJawsModel(ModelPart root) {
        super(root);
    }

    // the jaw's edge at z (-RZ..RZ): the upper jaw's (upper = true) or the lower's, `r` of the way out from the middle
    static double edgeY(double z, boolean upper, double r) {
        double t = Math.min(1.0, Math.abs(z) / RZ);
        // the upper: flat across the front, falling fast to the corners; the lower: a rounder U
        double h = upper ? UP * Math.pow(1 - Math.pow(t, 3.2), 0.55) : DOWN * Math.pow(1 - Math.pow(t, 1.9), 0.6);
        return CY + (upper ? -h : h) * r;
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = DecorModels.start(mesh);
        BloodDecorModels.K k = new BloodDecorModels.K(root);

        // ── the board: five rough old planks, uneven at their ends, gaps between them, on two dark battens ──
        k.box(DARKWOOD, -8.0, -44.0, -16.0, 1.0, 41.0, 3.0);
        k.box(DARKWOOD, -8.0, -44.0, 13.0, 1.0, 41.0, 3.0);
        double[][] planks = {{-46.0, 8.5, -22.5, 22.0}, {-37.0, 8.5, -23.5, 23.0}, {-28.0, 9.0, -22.0, 23.5}, {-18.5, 8.5, -23.0, 22.5}, {-9.5, 8.0, -21.5, 21.0}};
        for (int i = 0; i < planks.length; i++) {
            double[] p = planks[i];
            double thick = 1.6 + (i % 2) * 0.3;
            k.box(OLDWOOD, i * 4, 0, -7.0, p[0], p[2], thick, p[1] - 0.6, p[3] - p[2]);
            // rusty nails where each crosses a batten
            for (double z : new double[]{-14.5, 14.5}) k.cube(GREY, -7.0 + thick, p[0] + p[1] / 2, z, 0.9);
        }
        // a rope over a nail at the top, holding it up
        k.cube(GREY, -5.0, -45.5, 0.0, 1.0);
        k.line(ROPE, -5.2, -45.5, 0.0, -5.2, -41.0, -12.0, 0.8);
        k.line(ROPE, -5.2, -45.5, 0.0, -5.2, -41.0, 12.0, 0.8);

        // ── the jaw's cartilage: a band round the upper and lower jaws, thicker below ──
        for (int pass = 0; pass < 2; pass++) {
            boolean upper = pass == 0;
            double band = upper ? 2.6 : 3.6;
            for (int i = 0; i < STEPS; i++) {
                double z0 = -RZ + 2 * RZ * i / STEPS, z1 = -RZ + 2 * RZ * (i + 1) / STEPS;
                double y0 = edgeY(z0, upper, 1.0), y1 = edgeY(z1, upper, 1.0);
                double out = upper ? -band / 2 : band / 2;
                k.line(CANVAS, -4.2, y0 + out, z0, -4.2, y1 + out, z1, band);
                k.line(CANVAS, -1.6, y0 + out * 0.8, z0, -1.6, y1 + out * 0.8, z1, band * 0.85);
                // the gums along its inside
                k.line(RED, -2.2, y0 - out * 0.35, z0, -2.2, y1 - out * 0.35, z1, 1.6);
            }
        }
        // the hinges: knotted lumps where the jaws meet, flaring out at the corners
        for (int s = -1; s <= 1; s += 2) {
            k.cube(CANVAS, -3.2, CY - 1.5, s * (RZ + 0.8), 5.0);
            k.cube(CANVAS, -3.2, CY + 2.5, s * (RZ - 0.4), 4.4);
            k.cube(CANVAS, -4.0, CY - 4.5, s * (RZ - 2.5), 3.4);
        }

        // ── the teeth ──
        // row 0, the front: big broad triangles; row 1 behind it, smaller, between them; row 2, the spares, folded flat
        for (int pass = 0; pass < 2; pass++) {
            boolean upper = pass == 0;
            for (int row = 0; row < 3; row++) {
                int n = row == 0 ? 11 : row == 1 ? 10 : 9;
                for (int i = 0; i < n; i++) {
                    double f = (i + 0.5) / n * 2 - 1;
                    double z = f * RZ * 0.88;
                    double front = 1 - Math.abs(f);
                    double scale = row == 0 ? 0.55 + 0.55 * front : row == 1 ? 0.45 + 0.3 * front : 0.4;
                    double len = (upper ? 7.0 : 6.0) * scale, wide = (upper ? 5.2 : 4.6) * scale;
                    double rootY = edgeY(z, upper, 0.97);
                    // pointing in toward the middle (a little toward the centre line too), the spares laid back along the gum
                    double dy = CY - rootY, dz = -z * 0.35;
                    if (Math.abs(dy) + Math.abs(dz) < 1.0E-3) continue;
                    double angle = Math.atan2(dz, dy);
                    if (row == 2) angle += (upper ? 1 : -1) * (z >= 0 ? 1 : -1) * 0.9;
                    // each a little crooked
                    angle += ((i * 7 + row * 3 + pass) % 5 - 2) * 0.05;
                    double x = row == 0 ? 0.2 : row == 1 ? -1.4 : -2.8;
                    tooth(k, x, rootY, z, angle, len, wide, upper && row == 0 ? 1.1 : 0.9, !upper && row == 0 && i % 3 != 1);
                }
            }
        }

        // ── old blood run down the board from the lower jaw ──
        double[][] drips = {{-8.0, 5.0}, {-2.5, 8.0}, {3.5, 4.0}, {9.0, 6.5}};
        for (double[] dr : drips) {
            double y = edgeY(dr[0], false, 1.0) + 3.0;
            k.box(RED, -5.4, y, dr[0] - 0.4, 0.3, dr[1], 0.8);
            k.cube(RED, -5.3, y + dr[1], dr[0], 1.1);
        }
        // (the plain boxes are only added here: without it, nothing but the lines and teeth would show)
        k.done();
        return LayerDefinition.create(mesh, 256, 256);
    }

    // a tooth: a broad flat triangle in the wall's plane (stepped down to its point), its root at (x, y, z), pointing
    // along `angle` (0 straight down the model's +y, turning toward +z), `len` long, `wide` across its root, `thick`
    // deep; `bloody`: old blood dried on its root
    static void tooth(BloodDecorModels.K k, double x, double y, double z, double angle, double len, double wide, double thick, boolean bloody) {
        CubeListBuilder c = CubeListBuilder.create();
        int steps = 5;
        for (int s = 0; s < steps; s++) {
            double w = wide * (1 - (double) s / steps) * 0.98 + 0.3;
            double d = thick * (1 - 0.12 * s);
            box(c, BONE, s * 2, 0, (float) (-d / 2), (float) (len * s / steps), (float) (-w / 2), (float) d, (float) (len / steps + 0.05), (float) w);
        }
        if (bloody) box(c, RED, 0, 0, (float) (thick / 2), 0.0F, (float) (-wide * 0.3), 0.15F, (float) (len * 0.35), (float) (wide * 0.6));
        // turned about the x axis (out of the wall): its +y (rotated by xRot) goes to (cos, sin) in (y, z)
        k.part(c, x, y, z, angle, 0.0, 0.0);
    }
}
