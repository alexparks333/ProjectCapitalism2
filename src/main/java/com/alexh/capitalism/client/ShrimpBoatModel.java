package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.BoatRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import static com.alexh.capitalism.client.BoatKit.*;

// The Shrimp Boat (boats/ShrimpBoat, Boats.md): a Gulf shrimp trawler about 3 blocks long, the Fisherman's prize.
// A white wooden hull with a teal stripe, a pink shrimp on each bow and a red bottom; a high flared bow with a raised
// foredeck, a samson post and an anchor; the white wheelhouse forward (lit windows all round, a teal-trimmed roof with
// running lights, a searchlight, horns and an aerial; inside a wooden ship's wheel that turns as you steer and the
// captain's stool); a tall white mast behind it with a deck light, stays and a crosstree; TWO OUTRIGGER BOOMS swung out
// like wings, a cable from each tip down to a net bag dragging in the water (they sway and stream back as it goes; the
// net is see-through mesh, BoatKit.BEAM painted as netting); the winch drum on deck, the hold hatch, two ice chests to
// sit on, crates heaped with pink shrimp, a steel gantry over the stern, a lifebuoy on the wheelhouse; and two gulls
// circling the masthead, flapping.
public class ShrimpBoatModel extends PremiumBoatModel {

    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(Capitalism.MODID, "shrimp_boat"), "main");

    static final int STERN = -24;
    static final int BOW = 26;
    static final int FORECASTLE = 17;   // the raised foredeck from here
    static final float FLOOR = -3.0F;
    // the net mesh (this boat paints BoatKit's lamp-beam zone as netting, see tools/BoatTex.cs)
    static final Zone NET = BEAM;
    // the booms: from the mast out to their tips (port +z; starboard is the mirror)
    static final float BOOM_X = -1.0F, BOOM_Y = -32.0F, BOOM_Z = 26.0F;
    static final float CABLE = 30.0F;   // from a boom's tip down to its net (about the water)

    static int halfWidth(int x) {
        double xc = x + 0.5;
        if (xc < -20) return 9;
        if (xc <= 6) return 10;
        double t = Math.min(1.0, (xc - 6) / 20.5);
        return Math.max(1, (int) Math.round(10 * Math.pow(1 - t * t, 0.55)));
    }

    // the top of the side: a sheer that climbs to the high bow, a little up at the stern
    static int top(int x) {
        if (x <= -21) return -7;
        if (x <= 8) return -6;
        return -6 - Math.round((x - 8) / 4.5F);
    }

    private final ModelPart wheel;
    private final ModelPart[] nets = new ModelPart[2];
    private final ModelPart gulls;
    private final ModelPart[][] wings = new ModelPart[2][2];

    public ShrimpBoatModel(ModelPart root) {
        super(root);
        this.wheel = this.boat.getChild("wheel_mount").getChild("wheel");
        this.nets[0] = this.boat.getChild("net0");
        this.nets[1] = this.boat.getChild("net1");
        this.gulls = this.boat.getChild("gulls");
        for (int g = 0; g < 2; g++) {
            ModelPart gull = this.gulls.getChild("gull" + g);
            this.wings[g][0] = gull.getChild("wing_l");
            this.wings[g][1] = gull.getChild("wing_r");
        }
    }

    @Override
    public void setupAnim(BoatRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float speed = speed(state);
        this.rock(state, 0.03F, 0.02F, -0.015F * speed);
        this.wheel.xRot = Mth.clamp(turn(state), -6.0F, 6.0F) * 0.3F;
        // the nets sway, and stream back as it goes
        for (int i = 0; i < 2; i++) {
            float phase = i * 1.7F;
            this.nets[i].zRot = 0.06F * Mth.sin(t * 0.05F + phase) + 0.45F * speed;
            this.nets[i].xRot = (i == 0 ? 1 : -1) * 0.03F * Mth.sin(t * 0.07F + phase);
        }
        // the gulls circle the masthead, bob and flap
        this.gulls.yRot = t * 0.035F;
        for (int g = 0; g < 2; g++) {
            float flap = 0.55F * Mth.sin(t * 0.45F + g * 2.1F);
            this.wings[g][0].xRot = flap;
            this.wings[g][1].xRot = -flap;
        }
        this.gulls.y = -50.0F + 1.2F * Mth.sin(t * 0.06F);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition boat = mesh.getRoot().addOrReplaceChild("boat", CubeListBuilder.create(), PartPose.ZERO);
        BoatKit k = new BoatKit(boat);
        int[] thick = k.hull(STERN, BOW, ShrimpBoatModel::halfWidth, ShrimpBoatModel::top,
            new float[][]{{1, 2.5F, 0.85F}, {2.5F, 4.0F, 0.55F}, {4.0F, 5.0F, 0.25F}}, 1);
        k.box(BOTTOM, 0, 26, STERN + 1, 4.8F, -0.5F, BOW - STERN - 4, 0.8F, 1.0F);   // keel
        for (int x = STERN; x <= BOW; x++) {
            int w = halfWidth(x);
            int t = thick[x - STERN];
            int tp = top(x);
            int inner = w - t;
            // a wooden cap along the top of each side
            k.box(WOOD, (x - STERN) % 30, 0, x, tp - 0.5F, w - t - 0.1F, 1, 0.5F, t + 0.3F);
            k.box(WOOD, (x - STERN) % 30, 0, x, tp - 0.5F, -w - 0.2F, 1, 0.5F, t + 0.3F);
            if (inner < 1) continue;
            if (x == STERN) {
                k.box(FIBER, 0, 0, x, tp, -inner, 1, 1 - tp, 2 * inner);              // the transom
            } else if (x >= FORECASTLE) {
                float fd = tp + 1.0F;                                                    // the raised foredeck
                k.box(FIBER, (x * 2) % 30, 0, x, fd, -inner, 1, FLOOR - fd + 1.5F, 2 * inner);
                k.deck(x, fd, inner);
            } else {
                k.deck(x, FLOOR, inner);
                k.box(DARKWOOD, (x * 3) % 40, 0, x, FLOOR, -inner, 1, 1.5F, 2 * inner);
                k.box(LINING, (x - STERN) % 20, 0, x, tp + 0.5F, inner - 0.15F, 1, FLOOR - tp - 0.5F, 0.15F);
                k.box(LINING, (x - STERN) % 20, 0, x, tp + 0.5F, -inner, 1, FLOOR - tp - 0.5F, 0.15F);
            }
        }
        // the foredeck's step down to the main deck
        k.box(FIBER, 4, 4, FORECASTLE - 0.3F, top(FORECASTLE) + 1.0F, -halfWidth(FORECASTLE) + 1, 0.3F,
            FLOOR - top(FORECASTLE) - 1.0F, 2 * halfWidth(FORECASTLE) - 2);
        bow(k);
        wheelhouse(k, boat);
        mastAndBooms(k, boat);
        deck(k);
        gulls(boat);
        boat.addOrReplaceChild("hull", k.statics, PartPose.ZERO);
        return LayerDefinition.create(mesh, 256, 256);
    }

    // the samson post, an anchor on its chock, bow cleats
    private static void bow(BoatKit k) {
        float fd = top(22) + 1.0F;
        k.box(DARKWOOD, 0, 0, 21.4F, fd - 3.0F, -0.7F, 1.4F, 3.0F, 1.4F);
        k.box(DARKWOOD, 4, 4, 21.0F, fd - 2.2F, -1.6F, 2.2F, 0.5F, 3.2F);
        float ad = top(19) + 1.0F;
        k.box(GREY, 0, 0, 18.0F, ad - 0.6F, 2.2F, 3.0F, 0.6F, 0.6F);                 // the anchor's shank
        k.box(GREY, 4, 0, 17.6F, ad - 0.5F, 1.2F, 0.6F, 0.5F, 2.6F);                 // its flukes
        k.box(GREY, 8, 0, 20.8F, ad - 0.5F, 1.8F, 0.4F, 0.5F, 1.4F);                 // its stock
        k.box(BLACK, 0, 0, 21.4F, ad - 0.3F, 2.3F, 2.0F, 0.3F, 0.4F);                // chain to the post
    }

    // the wheelhouse forward: white walls, lit windows, a teal-trimmed roof, the wheel and stool inside
    private static void wheelhouse(BoatKit k, PartDefinition boat) {
        float x0 = 3.0F, x1 = 13.0F, z = 6.0F;
        for (int side = -1; side <= 1; side += 2) {
            float zs = side > 0 ? z - 0.6F : -z;
            k.box(WHITE, 0, 0, x0, -10.0F, zs, x1 - x0, 7.0F, 0.6F);           // below the windows
            k.box(TINT, 0, 0, x0 + 0.3F, -13.0F, side > 0 ? z - 0.5F : -z + 0.1F, x1 - x0 - 0.6F, 3.0F, 0.4F);
            k.box(WHITE, 0, 10, x0, -15.0F, zs, x1 - x0, 2.0F, 0.6F);          // above them
            for (float px : new float[]{x0, 7.7F, x1 - 0.6F}) k.box(WHITE, 30, 0, px, -13.0F, zs - 0.05F, 0.6F, 3.0F, 0.7F);
        }
        // the front: windows across it, mullions between
        k.box(WHITE, 0, 0, x1 - 0.6F, -10.0F, -z, 0.6F, 7.0F, 2 * z);
        k.box(TINT, 0, 0, x1 - 0.5F, -13.0F, -z + 0.3F, 0.4F, 3.0F, 2 * z - 0.6F);
        k.box(WHITE, 0, 10, x1 - 0.6F, -15.0F, -z, 0.6F, 2.0F, 2 * z);
        for (float mz : new float[]{-2.3F, 1.7F}) k.box(WHITE, 30, 0, x1 - 0.65F, -13.0F, mz, 0.7F, 3.0F, 0.6F);
        // the back: a doorway in the middle
        k.box(WHITE, 0, 0, x0, -15.0F, -z, 0.6F, 12.0F, 4.5F);
        k.box(WHITE, 0, 0, x0, -15.0F, 1.5F, 0.6F, 12.0F, 4.5F);
        k.box(WHITE, 0, 0, x0, -15.0F, -1.5F, 0.6F, 5.0F, 3.0F);
        k.box(TINT, 10, 0, x0 - 0.1F, -13.5F, -5.0F, 0.4F, 2.5F, 2.4F);               // a little back window
        // the lifebuoy hanging by the door: red and white
        k.box(RED, 0, 0, x0 - 0.4F, -10.6F, 2.0F, 0.4F, 0.7F, 3.4F);
        k.box(RED, 0, 0, x0 - 0.4F, -7.9F, 2.0F, 0.4F, 0.7F, 3.4F);
        k.box(WHITE, 40, 0, x0 - 0.45F, -9.9F, 2.0F, 0.4F, 2.0F, 0.7F);
        k.box(WHITE, 40, 0, x0 - 0.45F, -9.9F, 4.7F, 0.4F, 2.0F, 0.7F);
        // the roof, its teal trim, and what's on it
        k.box(WHITE, 0, 0, x0 - 0.6F, -15.8F, -z - 0.8F, x1 - x0 + 1.2F, 0.8F, 2 * z + 1.6F);
        k.box(ACCENT, 0, 0, x0 - 0.7F, -15.4F, z + 0.75F, x1 - x0 + 1.4F, 0.5F, 0.3F);
        k.box(ACCENT, 0, 0, x0 - 0.7F, -15.4F, -z - 1.05F, x1 - x0 + 1.4F, 0.5F, 0.3F);
        k.box(ACCENT, 0, 4, x1 + 0.55F, -15.4F, -z - 0.8F, 0.3F, 0.5F, 2 * z + 1.6F);
        k.box(NAV_RED, 9.0F, -16.6F, z + 0.1F, 1.2F, 0.8F, 0.4F);                      // running lights
        k.box(NAV_GREEN, 9.0F, -16.6F, -z - 0.5F, 1.2F, 0.8F, 0.4F);
        k.box(GREY, 0, 0, 10.5F, -17.0F, -0.8F, 1.6F, 1.2F, 1.6F);                    // the searchlight
        k.box(NAV_WHITE, 12.1F, -16.9F, -0.6F, 0.1F, 1.0F, 1.2F);
        k.box(BRASS, 0, 0, 6.0F, -16.6F, 2.0F, 2.4F, 0.6F, 0.6F);                     // twin horns
        k.box(BRASS, 0, 4, 6.0F, -16.6F, 3.0F, 2.0F, 0.6F, 0.6F);
        k.box(GREY, 0, 8, 4.5F, -27.0F, -4.5F, 0.3F, 11.2F, 0.3F);                    // the aerial
        // inside: the helm console, the wheel (it turns: setupAnim), the captain's stool
        k.box(DARKWOOD, 0, 0, x1 - 2.4F, -7.0F, -3.0F, 1.8F, 4.0F, 6.0F);
        k.box(GAUGE, 0, 0, x1 - 2.45F, -6.6F, 1.0F, 0.06F, 0.9F, 1.6F);
        PartDefinition mount = boat.addOrReplaceChild("wheel_mount", CubeListBuilder.create(), PartPose.offset(x1 - 2.7F, -7.6F, 0.0F));
        CubeListBuilder hub = CubeListBuilder.create();
        box(hub, BRASS, 0, 0, -0.4F, -0.5F, -0.5F, 0.8F, 1.0F, 1.0F);
        PartDefinition wheel = mount.addOrReplaceChild("wheel", hub, PartPose.ZERO);
        rim(wheel, "rim", WOOD, 2.2F, 0.4F, 0.4F, 10);
        spokes(wheel, "spoke", DARKWOOD, 3.0F, 0.3F, 4, 0.2F);
        k.box(WOOD, 0, 0, 7.0F, -4.6F, -1.0F, 2.0F, 0.4F, 2.0F);                      // the stool
        k.box(DARKWOOD, 0, 0, 7.8F, -4.2F, -0.2F, 0.4F, 1.2F, 0.4F);
        k.box(DARKWOOD, 4, 0, 7.0F, -3.3F, -1.0F, 2.0F, 0.3F, 2.0F);
    }

    // the mast, its stays and lights; the two outrigger booms; a cable and a net bag hanging from each tip
    private static void mastAndBooms(BoatKit k, PartDefinition boat) {
        k.box(WHITE, 0, 0, -0.8F, -23.0F, -0.8F, 1.6F, 20.0F, 1.6F);
        k.box(WHITE, 8, 0, -0.7F, -44.0F, -0.7F, 1.4F, 21.0F, 1.4F);
        k.box(WHITE, 0, 0, -0.6F, -38.0F, -5.0F, 1.2F, 0.6F, 10.0F);                 // the crosstree
        k.box(NAV_WHITE, -0.6F, -45.0F, -0.6F, 1.2F, 1.0F, 1.2F);                     // masthead light
        k.box(NAV_WHITE, -1.6F, -26.6F, -0.5F, 0.8F, 0.8F, 1.0F);                     // the deck light, facing aft
        k.box(GREY, 0, 0, -1.0F, -26.8F, -0.7F, 0.6F, 1.2F, 1.4F);
        // stays from the crosstree down to the sides
        rope(k, 0.0F, -38.0F, 5.0F, -6.0F, top(-6), halfWidth(-6) - 0.5F);
        rope(k, 0.0F, -38.0F, -5.0F, -6.0F, top(-6), -halfWidth(-6) + 0.5F);
        rope(k, 0.0F, -43.0F, 0.0F, 20.0F, top(20) + 1.0F, 0.0F);                  // the forestay
        for (int side = -1; side <= 1; side += 2) {
            float bz = side * BOOM_Z;
            // the boom: a wooden pole from a fitting on the mast out over the side, its tip block
            k.box(GREY, 0, 0, -1.0F, -21.0F, side * 0.8F - 0.5F, 2.0F, 2.0F, 1.0F);
            k.line(WOOD, 0.0F, -20.0F, side * 0.9F, BOOM_X, BOOM_Y, bz, 0.9F);
            k.box(GREY, 4, 4, BOOM_X - 0.6F, BOOM_Y - 0.6F, bz - 0.6F, 1.2F, 1.2F, 1.2F);
            // stays holding it up from the masthead, and a guy forward to the bow
            rope(k, 0.0F, -43.0F, side * 0.5F, BOOM_X, BOOM_Y, bz);
            rope(k, BOOM_X, BOOM_Y, bz, 14.0F, top(14), side * (halfWidth(14) - 0.5F));
            // the net: a cable down from the tip to a trawl door and a mesh bag trailing back in the water
            PartDefinition net = boat.addOrReplaceChild(side > 0 ? "net0" : "net1", CubeListBuilder.create(),
                PartPose.offset(BOOM_X, BOOM_Y + 0.6F, bz));
            for (int s = 0; s < 3; s++) {
                CubeListBuilder cable = CubeListBuilder.create();
                box(cable, ROPE, 0, 0, -0.15F, s * CABLE / 3, -0.15F, 0.3F, CABLE / 3, 0.3F);
                net.addOrReplaceChild("cable" + s, cable, PartPose.ZERO);
            }
            CubeListBuilder door = CubeListBuilder.create();
            box(door, DARKWOOD, 0, 0, -1.6F, CABLE - 1.5F, -0.3F, 3.2F, 2.2F, 0.6F);
            box(door, GREY, 0, 0, -1.7F, CABLE - 1.6F, -0.35F, 3.4F, 0.4F, 0.7F);
            net.addOrReplaceChild("door", door, PartPose.ZERO);
            // the bag: frames of mesh narrowing back from the mouth, tied off at the end
            float[][] bag = {{1.0F, 3.0F, 6.0F}, {-2.0F, 3.0F, 5.0F}, {-5.0F, 3.0F, 4.0F}, {-8.0F, 3.0F, 3.0F}};
            for (int b = 0; b < bag.length; b++) {
                CubeListBuilder piece = CubeListBuilder.create();
                float len = bag[b][1], size = bag[b][2];
                box(piece, NET, b * 6, 0, bag[b][0] - len, CABLE + 0.2F - size / 2, -size / 2, len, size, size);
                net.addOrReplaceChild("bag" + b, piece, PartPose.ZERO);
            }
            CubeListBuilder tail = CubeListBuilder.create();
            box(tail, ROPE, 0, 0, -11.8F, CABLE - 0.6F, -0.7F, 1.0F, 1.4F, 1.4F);
            box(tail, LEATHER, 0, 0, -10.6F, CABLE - 0.5F, -1.1F, 2.4F, 1.8F, 2.2F);   // the catch inside
            net.addOrReplaceChild("tail", tail, PartPose.ZERO);
        }
    }

    // a rope from a to b, in short lengths (so its texture stays in the rope zone)
    private static void rope(BoatKit k, float ax, float ay, float az, float bx, float by, float bz) {
        float len = Mth.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az));
        int n = Math.max(1, (int) Math.ceil(len / 12.0F));
        for (int i = 0; i < n; i++) {
            float f0 = i / (float) n, f1 = (i + 1) / (float) n;
            k.line(ROPE, ax + (bx - ax) * f0, ay + (by - ay) * f0, az + (bz - az) * f0,
                ax + (bx - ax) * f1, ay + (by - ay) * f1, az + (bz - az) * f1, 0.25F);
        }
    }

    // the working deck: the winch, the hold hatch, the ice chests (seats), crates of shrimp, the stern gantry
    private static void deck(BoatKit k) {
        // the winch drum behind the mast, red flanges, cable wound on it, its motor
        k.box(ENGINE, 0, 0, -4.4F, -5.6F, -3.5F, 2.6F, 2.6F, 7.0F);
        k.box(ROPE, 0, 0, -4.6F, -5.3F, -2.8F, 3.0F, 2.0F, 5.6F);
        k.box(RED, 0, 0, -4.8F, -6.2F, -4.1F, 3.4F, 3.4F, 0.6F);
        k.box(RED, 0, 0, -4.8F, -6.2F, 3.5F, 3.4F, 3.4F, 0.6F);
        k.box(GREY, 0, 0, -4.2F, -5.0F, 4.1F, 2.2F, 2.0F, 1.8F);
        // the hold hatch
        k.box(DARKWOOD, 0, 0, -10.0F, -3.6F, -3.0F, 4.0F, 0.6F, 6.0F);
        k.box(WOOD, 0, 0, -10.2F, -3.9F, -3.2F, 4.4F, 0.3F, 0.4F);
        k.box(WOOD, 0, 0, -10.2F, -3.9F, 2.8F, 4.4F, 0.3F, 0.4F);
        // two ice chests to sit on (the seats), white with teal lids
        for (int side = -1; side <= 1; side += 2) {
            float z0 = side > 0 ? 1.2F : -6.8F;
            k.box(WHITE, 0, 0, -17.0F, -5.3F, z0, 6.0F, 2.3F, 5.6F);
            k.box(ACCENT, 0, 0, -17.1F, -5.6F, z0 - 0.1F, 6.2F, 0.3F, 5.8F);
            k.box(GREY, 0, 0, -11.1F, -4.6F, z0 + 2.2F, 0.3F, 0.4F, 1.2F);
        }
        // crates heaped with pink shrimp, under the gantry
        k.box(OLDWOOD, 0, 0, -21.6F, -5.4F, -3.3F, 3.2F, 2.4F, 3.0F);
        k.box(OLDWOOD, 8, 0, -21.4F, -5.0F, 0.2F, 3.0F, 2.0F, 3.0F);
        k.box(LEATHER, 0, 0, -21.4F, -6.0F, -3.1F, 2.8F, 0.6F, 2.6F);
        k.box(LEATHER, 6, 4, -21.0F, -6.4F, -2.6F, 2.0F, 0.4F, 1.6F);
        k.box(LEATHER, 10, 8, -21.2F, -5.6F, 0.4F, 2.6F, 0.6F, 2.6F);
        k.box(LEATHER, 2, 12, -20.8F, -6.0F, 0.9F, 1.8F, 0.4F, 1.6F);
        // the steel gantry over the stern, its block
        for (int side = -1; side <= 1; side += 2) {
            float z0 = side > 0 ? 6.4F : -7.2F;
            k.box(GREY, 0, 0, -22.6F, -16.0F, z0, 0.8F, 16.0F + top(-22), 0.8F);
        }
        k.box(GREY, 6, 0, -22.7F, -16.7F, -7.4F, 1.0F, 0.8F, 14.8F);
        k.box(DARKWOOD, 0, 0, -22.9F, -15.9F, -0.6F, 1.4F, 1.6F, 1.2F);
        // a deck hose, coiled
        k.box(BLACK, 0, 0, 0.8F, -3.5F, 5.0F, 1.8F, 0.5F, 1.8F);
    }

    // two gulls circling the masthead (the group turns: setupAnim)
    private static void gulls(PartDefinition boat) {
        PartDefinition gulls = boat.addOrReplaceChild("gulls", CubeListBuilder.create(), PartPose.offset(-1.0F, -50.0F, 0.0F));
        for (int g = 0; g < 2; g++) {
            CubeListBuilder body = CubeListBuilder.create();
            box(body, WHITE, 0, 0, -1.2F, -0.5F, -0.5F, 2.6F, 1.0F, 1.0F);
            box(body, WHITE, 4, 0, 1.4F, -0.8F, -0.4F, 0.8F, 0.8F, 0.8F);   // head
            box(body, GOLD, 0, 0, 2.2F, -0.5F, -0.15F, 0.6F, 0.3F, 0.3F);   // beak
            box(body, GREY, 0, 0, -1.8F, -0.4F, -0.4F, 0.6F, 0.3F, 0.8F);   // tail
            PartDefinition gull = gulls.addOrReplaceChild("gull" + g, body,
                PartPose.offsetAndRotation(0.0F, g * 3.0F, g == 0 ? 11.0F : -11.0F, 0.0F, g == 0 ? 0.0F : (float) Math.PI, 0.0F));
            CubeListBuilder left = CubeListBuilder.create();
            box(left, WHITE, 0, 0, -0.8F, -0.1F, 0.0F, 1.6F, 0.2F, 3.6F);
            box(left, GREY, 0, 0, -0.6F, -0.12F, 3.6F, 1.2F, 0.22F, 0.8F);   // grey wingtip
            gull.addOrReplaceChild("wing_l", left, PartPose.offset(0.0F, -0.2F, 0.5F));
            CubeListBuilder right = CubeListBuilder.create();
            box(right, WHITE, 0, 0, -0.8F, -0.1F, -3.6F, 1.6F, 0.2F, 3.6F);
            box(right, GREY, 0, 0, -0.6F, -0.12F, -4.4F, 1.2F, 0.22F, 0.8F);
            gull.addOrReplaceChild("wing_r", right, PartPose.offset(0.0F, -0.2F, -0.5F));
        }
    }
}
