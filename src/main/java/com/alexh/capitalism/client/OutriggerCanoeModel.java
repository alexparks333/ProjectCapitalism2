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

// The Outrigger Canoe (boats/OutriggerCanoe, Boats.md): Salty's prize for filling his Logbook in Friendsville. A
// Polynesian outrigger canoe about 3 blocks long: a slim hull of dark carved koa wood (a band of carved triangles
// along each side, painted by tools/OutriggerTex.cs), its ends sweeping up into carved posts, a little tiki head
// on the bow post wearing a flower lei; two lashed crossbeams (iako) out to the port side, bending down to a slender
// pale float (ama) with pointed ends, sennit lashings at every joint; a short mast and a woven pandanus crab-claw sail
// between two curved spars (it sways, and leans back as it goes); two woven seats, two paddles lying in the hull, and
// a fishing rod in a holder at the stern, its line trailing in the water. Seats two.
public class OutriggerCanoeModel extends PremiumBoatModel {

    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(Capitalism.MODID, "outrigger_canoe"), "main");

    static final int STERN = -24;
    static final int BOW = 24;
    static final float FLOOR = -1.2F;
    // the seats (their tops) and the mast (boats/OutriggerCanoe.SEATS sit on these)
    static final float SEAT_Y = -2.6F;
    static final float[] SEAT_X = {-11.0F, 8.0F};
    static final float MAST_X = -1.0F;
    // the float, out to port (+z)
    static final float AMA_Z = 20.0F;
    static final float[] IAKO_X = {-8.0F, 12.0F};

    static int halfWidth(int x) {
        double t = Math.min(1.0, Math.abs(x + 0.5) / 24.5);
        return Math.max(1, (int) Math.round(4.5 * Math.pow(1 - t * t, 0.6)));
    }

    // the gunwale: low through the middle, sweeping up toward both ends
    static int top(int x) {
        int a = Math.abs(x);
        return -4 - (a > 13 ? Math.round((a - 13) / 2.5F) : 0);
    }

    private final ModelPart sail;
    private final ModelPart line;

    public OutriggerCanoeModel(ModelPart root) {
        super(root);
        this.sail = this.boat.getChild("sail");
        this.line = this.boat.getChild("line");
    }

    @Override
    public void setupAnim(BoatRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float speed = speed(state);
        // a light canoe: it bobs more than the big boats
        this.rock(state, 0.045F, 0.025F, -0.02F * speed);
        // the sail sways on its mast, and leans back as it goes
        this.sail.yRot = 0.08F * Mth.sin(t * 0.04F) + 0.12F * turn(state) * 0.05F;
        this.sail.zRot = 0.03F * Mth.sin(t * 0.06F + 0.7F) + 0.12F * speed;
        // the fishing line trails back
        this.line.zRot = 0.05F * Mth.sin(t * 0.08F) - 0.5F * speed;
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition boat = mesh.getRoot().addOrReplaceChild("boat", CubeListBuilder.create(), PartPose.ZERO);
        BoatKit k = new BoatKit(boat);
        int[] thick = k.hull(STERN, BOW, OutriggerCanoeModel::halfWidth, OutriggerCanoeModel::top,
            new float[][]{{1, 2.2F, 0.7F}, {2.2F, 3.2F, 0.35F}}, 1);
        k.box(BOTTOM, 0, 26, STERN + 3, 3.0F, -0.4F, BOW - STERN - 6, 0.7F, 0.8F);   // keel
        for (int x = STERN; x <= BOW; x++) {
            int w = halfWidth(x);
            int t = thick[x - STERN];
            int tp = top(x);
            int inner = w - t;
            // a pale rubbing strake along the top of each side
            k.box(WOOD, (x - STERN) % 30, 0, x, tp - 0.4F, w - t - 0.1F, 1, 0.4F, t + 0.25F);
            k.box(WOOD, (x - STERN) % 30, 0, x, tp - 0.4F, -w - 0.15F, 1, 0.4F, t + 0.25F);
            if (inner < 1) continue;
            if (Math.abs(x) >= 15) {
                // decked over toward the ends: covered fore and aft
                float d = tp + 0.6F;
                k.box(DARKWOOD, (x * 3) % 40, 0, x, d, -inner, 1, FLOOR - d + 0.8F, 2 * inner);
                k.deck(x, d, inner);
            } else {
                k.deck(x, FLOOR, inner);
                k.box(DARKWOOD, (x * 3) % 40, 4, x, FLOOR, -inner, 1, 1.2F, 2 * inner);
            }
        }
        ends(k);
        outrigger(k);
        seats(k);
        sail(k, boat);
        rod(k, boat);
        boat.addOrReplaceChild("hull", k.statics, PartPose.ZERO);
        return LayerDefinition.create(mesh, 256, 256);
    }

    // the carved posts the ends sweep up into; a tiki head on the bow post with a flower lei, a carved knob astern
    private static void ends(BoatKit k) {
        float by = top(BOW);
        k.line(DARKWOOD, BOW - 2.0F, by + 1.0F, 0.0F, BOW + 1.5F, by - 3.5F, 0.0F, 1.6F);
        k.line(DARKWOOD, BOW + 1.5F, by - 3.5F, 0.0F, BOW + 2.0F, by - 5.5F, 0.0F, 1.4F);
        // the tiki head: a block face looking forward, brow, eyes, a wide mouth, a crown of carved points
        float hx = BOW + 0.6F, hy = by - 8.6F;
        k.box(DARKWOOD, 0, 8, hx, hy, -1.3F, 2.8F, 3.4F, 2.6F);
        k.box(DARKWOOD, 8, 8, hx + 2.6F, hy + 0.4F, -1.4F, 0.4F, 0.6F, 2.8F);                     // brow
        k.box(BONE, 0, 0, hx + 2.75F, hy + 1.1F, -1.0F, 0.15F, 0.7F, 0.7F);                        // eyes
        k.box(BONE, 0, 0, hx + 2.75F, hy + 1.1F, 0.3F, 0.15F, 0.7F, 0.7F);
        k.box(BLACK, 0, 0, hx + 2.85F, hy + 1.3F, -0.8F, 0.1F, 0.35F, 0.35F);
        k.box(BLACK, 0, 0, hx + 2.85F, hy + 1.3F, 0.45F, 0.1F, 0.35F, 0.35F);
        k.box(DARKWOOD, 12, 8, hx + 2.7F, hy + 2.1F, -0.4F, 0.3F, 0.5F, 0.8F);                     // nose
        k.box(BLACK, 4, 0, hx + 2.75F, hy + 2.75F, -1.0F, 0.2F, 0.45F, 2.0F);                      // mouth
        k.box(BONE, 8, 0, hx + 2.8F, hy + 2.8F, -0.8F, 0.15F, 0.2F, 1.6F);                         // teeth
        for (int i = 0; i < 3; i++) k.box(DARKWOOD, 16 + i * 2, 8, hx + 0.6F, hy - 0.9F, -1.1F + i * 0.9F, 1.4F, 1.0F, 0.6F);
        // the lei round the post under the head: a ring of red, yellow and white blossoms with green leaves
        Zone[] petals = {RED, GOLD, WHITE, RED, GOLD, ACCENT, RED, WHITE, GOLD, ACCENT};
        float lx = BOW + 0.9F, ly = hy + 4.6F;
        for (int i = 0; i < petals.length; i++) {
            double a = i * 2 * Math.PI / petals.length;
            float px = lx + (float) Math.cos(a) * 1.5F, pz = (float) Math.sin(a) * 1.5F;
            float py = ly + 0.6F * (float) Math.max(0, Math.cos(a)) + (i % 2) * 0.2F;
            k.box(petals[i], i * 2, 0, px - 0.45F, py - 0.45F, pz - 0.45F, 0.9F, 0.9F, 0.9F);
        }
        k.box(ACCENT, 6, 4, BOW + 2.2F, ly + 0.6F, -0.3F, 0.6F, 1.4F, 0.6F);                       // a trailing blossom
        k.box(RED, 10, 0, BOW + 2.3F, ly + 1.9F, -0.4F, 0.7F, 0.7F, 0.7F);
        // the stern post: a lower sweep, a carved knob and a band of sennit
        float sy = top(STERN);
        k.line(DARKWOOD, STERN + 2.0F, sy + 1.0F, 0.0F, STERN - 1.5F, sy - 3.0F, 0.0F, 1.5F);
        k.box(DARKWOOD, 20, 8, STERN - 2.6F, sy - 5.0F, -0.9F, 1.8F, 2.0F, 1.8F);
        k.box(ROPE, 0, 0, STERN - 1.8F, sy - 3.2F, -0.95F, 1.2F, 0.6F, 1.9F);
        k.box(ROPE, 0, 0, BOW + 0.6F, by - 3.0F, -0.95F, 1.4F, 0.6F, 1.9F);
    }

    // the iako: two crossbeams across the hull and out to port, bending down to the ama; the ama itself; lashings
    private static void outrigger(BoatKit k) {
        for (float ix : IAKO_X) {
            int x = Math.round(ix);
            float gy = top(x) - 0.6F;
            float w = halfWidth(x);
            // across the hull, then out level, then down to the float
            k.line(WOOD, ix, gy, -w - 1.5F, ix, gy, AMA_Z - 4.0F, 1.0F);
            k.line(WOOD, ix, gy, AMA_Z - 4.0F, ix, -2.0F, AMA_Z, 0.95F);
            // lashings: over each gunwale, and where it meets the float
            k.box(ROPE, 0, 0, ix - 0.7F, gy - 0.3F, w - 1.0F, 1.4F, 1.5F, 1.2F);
            k.box(ROPE, 2, 2, ix - 0.7F, gy - 0.3F, -w - 0.2F, 1.4F, 1.5F, 1.2F);
            k.box(ROPE, 4, 4, ix - 0.75F, -2.6F, AMA_Z - 0.9F, 1.5F, 1.4F, 1.8F);
            // a stanchion peg under the bend, lashed
            k.box(WOOD, 8, 0, ix - 0.4F, gy, AMA_Z - 4.4F, 0.8F, -gy - 1.0F, 0.8F);
        }
        // a stringer along the beams near the float, for strength
        k.line(BAMBOO, IAKO_X[0] - 2.0F, top(0) - 1.0F, AMA_Z - 6.0F, IAKO_X[1] + 2.0F, top(0) - 1.0F, AMA_Z - 6.0F, 0.6F);
        // the ama: a slender pale log with pointed, slightly raised ends
        for (int x = -16; x < 18; x++) {
            double t = Math.abs(x + 0.5 - 1.0) / 17.0;
            float r = (float) Math.max(0.35, 1.3 * Math.pow(1 - t * t, 0.5));
            float lift = (float) (t > 0.75 ? (t - 0.75) * 6.0 : 0.0);
            k.box(WOOD, ((x + 16) * 3) % 30, 6, x, -1.0F - r - lift, AMA_Z - r, 1, 2 * r, 2 * r);
        }
        k.line(WOOD, 18.0F, -1.6F, AMA_Z, 20.5F, -3.0F, AMA_Z, 0.5F);
        k.line(WOOD, -16.0F, -1.6F, AMA_Z, -18.5F, -2.8F, AMA_Z, 0.5F);
    }

    // two woven pandanus seats across the hull; two paddles lying in it; a coconut-shell bailer
    private static void seats(BoatKit k) {
        for (float sx : SEAT_X) {
            int w = halfWidth(Math.round(sx));
            k.box(LEATHER, 0, 0, sx - 2.0F, SEAT_Y, -w + 0.6F, 4.0F, 0.6F, 2 * w - 1.2F);
            k.box(DARKWOOD, 20, 0, sx - 2.2F, SEAT_Y + 0.6F, -w + 0.6F, 0.4F, FLOOR - SEAT_Y - 0.6F, 2 * w - 1.2F);
            k.box(DARKWOOD, 20, 4, sx + 1.8F, SEAT_Y + 0.6F, -w + 0.6F, 0.4F, FLOOR - SEAT_Y - 0.6F, 2 * w - 1.2F);
        }
        // paddles: a long shaft with a T-grip, a leaf-shaped blade, lying along the floor
        for (int p = 0; p < 2; p++) {
            float side = p == 0 ? 1.4F : -1.6F, ax = p == 0 ? -7.0F : -3.0F, len = 13.0F;
            k.line(WOOD, ax, FLOOR - 0.5F, side, ax + len, FLOOR - 0.6F, side * 0.6F, 0.45F);
            k.box(WOOD, 12, 0, ax - 0.4F, FLOOR - 0.9F, side - 0.9F, 0.6F, 0.6F, 1.8F);                  // the grip
            k.box(DARKWOOD, 24, 0, ax + len - 0.5F, FLOOR - 0.75F, side * 0.6F - 0.9F, 4.0F, 0.3F, 1.8F);   // the blade
            k.box(DARKWOOD, 28, 0, ax + len + 3.5F, FLOOR - 0.72F, side * 0.6F - 0.5F, 1.0F, 0.26F, 1.0F);
        }
        k.box(OLDWOOD, 0, 0, 1.5F, FLOOR - 1.0F, -2.0F, 1.6F, 1.0F, 1.6F);                              // the bailer
        k.box(OLDWOOD, 4, 0, 1.3F, FLOOR - 1.2F, -2.2F, 2.0F, 0.2F, 2.0F);
    }

    // a short mast and a crab-claw sail between two curved spars (the sail is its own part: it sways)
    private static void sail(BoatKit k, PartDefinition boat) {
        k.line(WOOD, MAST_X, FLOOR, 0.0F, MAST_X, -18.0F, 0.0F, 0.8F);
        k.box(ROPE, 0, 0, MAST_X - 0.6F, -17.5F, -0.6F, 1.2F, 1.0F, 1.2F);
        // stays to each gunwale
        for (int side = -1; side <= 1; side += 2) {
            k.line(ROPE, MAST_X, -17.0F, 0.0F, MAST_X - 3.0F, top(-4) - 0.3F, side * 3.6F, 0.2F);
        }
        float fx = (MAST_X + BOW - 3.0F) / 2, fy = (-17.0F + top(BOW - 3) - 0.5F) / 2;
        k.line(ROPE, MAST_X, -17.0F, 0.0F, fx, fy, 0.0F, 0.2F);
        k.line(ROPE, fx, fy, 0.0F, BOW - 3.0F, top(BOW - 3) - 0.5F, 0.0F, 0.2F);
        PartDefinition sail = boat.addOrReplaceChild("sail", CubeListBuilder.create(), PartPose.offset(MAST_X + 1.0F, -4.0F, 0.0F));
        // the crab claw: a V from its foot by the mast, the forward spar up and out over the bow, the aft one back over
        // the stern, the top edge hollowed between their tips; woven pandanus in columns
        float footY = 0.0F, reach = 13.0F, rise = 26.0F;
        CubeListBuilder cloth = CubeListBuilder.create();
        for (int c = -12; c <= 12; c++) {
            float cx = c + 0.5F;
            float bottom = footY - Math.abs(cx) * rise / reach;   // the spars (y up is negative)
            float top = -rise - 1.0F + 6.0F * (1 - (cx / reach) * (cx / reach));
            float h = bottom - top;
            if (h <= 0.4F) continue;
            box(cloth, CANVAS, (c + 12) * 2 % 40, 0, c, top, 0.0F, 1.0F, h, 0.0F);
        }
        sail.addOrReplaceChild("cloth", cloth, PartPose.ZERO);
        // the two spars, a little curved: each in two pieces
        for (int s = -1; s <= 1; s += 2) {
            float tipX = s * reach, tipY = -rise + 0.5F;
            float midX = s * reach * 0.5F + s * 0.8F, midY = -rise * 0.5F;
            line(sail, s > 0 ? "spar_f0" : "spar_a0", WOOD, 0.0F, footY, 0.0F, midX, midY, 0.15F, 0.55F);
            line(sail, s > 0 ? "spar_f1" : "spar_a1", WOOD, midX, midY, 0.15F, tipX, tipY, 0.0F, 0.5F);
        }
        // the sheet down to the stern
        float ax = -reach * 0.6F, ay = -rise * 0.6F, bx = STERN + 6.0F - MAST_X - 1.0F, by = top(STERN + 6) + 4.0F;
        line(sail, "sheet0", ROPE, ax, ay, 0.0F, (ax + bx) / 2, (ay + by) / 2, 0.0F, 0.15F);
        line(sail, "sheet1", ROPE, (ax + bx) / 2, (ay + by) / 2, 0.0F, bx, by, 0.0F, 0.15F);
    }

    // a fishing rod in a holder at the stern, its line down into the water (the line sways: setupAnim)
    private static void rod(BoatKit k, PartDefinition boat) {
        float hx = STERN + 7.0F, hz = -2.4F;
        k.box(DARKWOOD, 0, 12, hx - 0.6F, top(Math.round(hx)) - 1.4F, hz - 0.6F, 1.2F, 1.6F, 1.2F);   // the holder
        float tipX = STERN - 6.0F, tipY = -17.0F, tipZ = -6.0F;
        k.line(DARKWOOD, hx, FLOOR - 0.5F, hz, tipX, tipY, tipZ, 0.35F);
        k.box(GREY, 0, 0, hx - 2.4F, top(Math.round(hx)) - 2.8F, hz - 1.4F, 0.9F, 0.9F, 0.7F);         // the reel
        PartDefinition line = boat.addOrReplaceChild("line", CubeListBuilder.create(), PartPose.offset(tipX, tipY, tipZ));
        line(line, "string", WHITE, 0.0F, 0.0F, 0.0F, -1.5F, -tipY - 0.5F, 0.0F, 0.12F);
        CubeListBuilder bob = CubeListBuilder.create();
        box(bob, RED, 0, 0, -2.0F, -tipY - 1.8F, -0.4F, 0.8F, 0.8F, 0.8F);
        box(bob, WHITE, 8, 0, -2.0F, -tipY - 1.0F, -0.4F, 0.8F, 0.6F, 0.8F);
        line.addOrReplaceChild("bob", bob, PartPose.ZERO);
    }
}
