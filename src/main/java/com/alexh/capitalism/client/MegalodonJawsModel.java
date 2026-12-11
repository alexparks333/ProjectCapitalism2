package com.alexh.capitalism.client;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

import static com.alexh.capitalism.client.BoatKit.*;

// The Megalodon Jaws (decor/BloodDecorKind.MEGALODON_JAWS, Fishing.md > The Megalodon Jaws): the Fisherman mounts five
// Meg Teeth into the great shark's whole jaw, three blocks wide and three tall, stood up on two dark-wood feet like the
// jaw over a beach shack's door: you walk through it. A rounded band of pale cartilage (CANVAS, painted for it by
// tools/BoatTex.cs), two rows of white teeth all round its inside (BONE), the hinges knobbed at the sides, a brass
// plate on the lower jaw. Drawn by client/BloodDecorRenderer (model pixels, y DOWN, y = 0 the ground, the front +x,
// centred on its 3 x 1 footprint).
public class MegalodonJawsModel extends BloodDecorModels.Base {

    public static final ModelLayerLocation LAYER = DecorModels.layer("megalodon_jaws");

    // the jaw's outline: a rounded square (a superellipse), the middle of its band
    static final double CY = -23.0, RY = 21.0, RZ = 20.5, ROUND = 2.6;
    static final int SEGMENTS = 32, TEETH = 34;

    public MegalodonJawsModel(ModelPart root) {
        super(root);
    }

    // a point on the jaw at angle a (0 = the right side), `r` of the way out (1 = the band's middle)
    static double[] at(double a, double r) {
        double c = Math.cos(a), s = Math.sin(a);
        double z = RZ * r * Math.signum(c) * Math.pow(Math.abs(c), 2.0 / ROUND);
        double y = CY + RY * r * Math.signum(s) * Math.pow(Math.abs(s), 2.0 / ROUND);
        return new double[]{z, y};
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = DecorModels.start(mesh);
        BloodDecorModels.K k = new BloodDecorModels.K(root);
        // the feet it stands on: dark wood, a brass cap on each
        for (int s = -1; s <= 1; s += 2) {
            k.box(DARKWOOD, -6.0, -2.5, s > 0 ? 14.5 : -24.0, 12.0, 2.5, 9.5);
            k.box(BRASS, -6.2, -2.9, s > 0 ? 17.5 : -21.0, 12.4, 0.4, 3.5);
        }
        // the band of cartilage all round: a thick outer edge, a thinner inner one (where the teeth root)
        for (int i = 0; i < SEGMENTS; i++) {
            double a0 = 2 * Math.PI * i / SEGMENTS, a1 = 2 * Math.PI * (i + 1) / SEGMENTS;
            double[] p = at(a0, 1.0), q = at(a1, 1.0);
            k.line(CANVAS, 0, p[1], p[0], 0, q[1], q[0], 3.6);
            double[] pi = at(a0, 0.9), qi = at(a1, 0.9);
            k.line(CANVAS, 0, pi[1], pi[0], 0, qi[1], qi[0], 2.8);
        }
        // the hinges where the upper and lower jaws meet
        for (int s = -1; s <= 1; s += 2) {
            k.cube(CANVAS, 0, CY - 2.5, s * (RZ + 1.0), 4.4);
            k.cube(CANVAS, 0, CY + 2.5, s * (RZ + 1.0), 4.0);
        }
        // the teeth: two rows pointing in at the middle, the front ones big, the back ones between them and smaller;
        // biggest at the front of the snout (top and bottom), smallest back by the hinges
        for (int row = 0; row < 2; row++) {
            double x = row == 0 ? 1.0 : -1.1;
            for (int i = 0; i < TEETH; i++) {
                double a = 2 * Math.PI * (i + (row == 0 ? 0.0 : 0.5)) / TEETH;
                double front = Math.abs(Math.sin(a));
                double len = (row == 0 ? 3.0 : 2.0) + (row == 0 ? 2.6 : 1.4) * front;
                double[] root0 = at(a, 0.86);
                double dz = -root0[0], dy = CY - root0[1], d = Math.sqrt(dz * dz + dy * dy);
                if (d < 1.0E-3) continue;
                dz /= d;
                dy /= d;
                double mz = root0[0] + dz * len * 0.55, my = root0[1] + dy * len * 0.55;
                double tz = root0[0] + dz * len, ty = root0[1] + dy * len;
                k.line(BONE, x, root0[1], root0[0], x, my, mz, row == 0 ? 1.7 : 1.3);
                k.line(BONE, x, my, mz, x, ty, tz, row == 0 ? 0.9 : 0.7);
            }
        }
        // a brass plate on the front of the lower jaw
        k.box(BRASS, 1.9, -4.6, -4.5, 0.5, 2.6, 9.0);
        k.box(BLACK, 2.35, -3.9, -3.2, 0.1, 0.3, 6.4);
        k.box(BLACK, 2.35, -3.1, -2.4, 0.1, 0.3, 4.8);
        return LayerDefinition.create(mesh, 256, 256);
    }
}
