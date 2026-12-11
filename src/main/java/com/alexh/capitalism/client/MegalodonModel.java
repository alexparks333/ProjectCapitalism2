package com.alexh.capitalism.client;

import com.alexh.capitalism.friendsville.Megalodon;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;

import static com.alexh.capitalism.client.BoatKit.*;

// ═════════════ The Megalodon (friendsville/Megalodon) ═════════════
// A colossal shark (drawn 2.5x by its SCALE attribute: some seven blocks long): a slate-blue back, a pale belly, old
// scars, a tall dorsal fin (the one you see cutting the water), long pectoral fins, a great crescent tail; a blunt
// snout and a jaw that drops open on rows of teeth. It swims with its whole body, the tail sweeping; the jaw gapes when
// it rams, leaps, lunges and bites (Megalodon.RAM, LEAP, LUNGE, BITE); stunned (DAZED) it rolls half over, belly up;
// dragging someone under (DRAG) it thrashes in a death roll.
// Model pixels: y down, the belly about 24, facing -z.
public class MegalodonModel extends EntityModel<MegalodonModel.State> {

    public static final ModelLayerLocation LAYER = DecorModels.layer("megalodon");

    public static class State extends LivingEntityRenderState {
        public int action;
        public boolean frenzy;
    }

    private final ModelPart body;
    private final ModelPart jaw;
    private final ModelPart tail;
    private final ModelPart tailEnd;

    public MegalodonModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.jaw = this.body.getChild("head").getChild("jaw");
        this.tail = this.body.getChild("tail");
        this.tailEnd = this.tail.getChild("end");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        BoatKit.resetNudges();

        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 15.0F, 0.0F));
        BoatKit b = new BoatKit(body);
        b.box(CANVAS, 0, 0, -6.0F, -6.0F, -10.0F, 12.0F, 10.0F, 20.0F);
        b.box(WHITE, 0, 0, -5.0F, 3.0F, -9.0F, 10.0F, 3.0F, 18.0F);
        b.box(CANVAS, 0, 8, -5.0F, -7.0F, -8.0F, 10.0F, 1.5F, 14.0F);
        // the dorsal fin: a tall sweep of fin
        for (int i = 0; i < 5; i++) {
            float z0 = -5.0F + i * 1.6F;
            b.line(CANVAS, 0.0F, -6.5F, z0, 0.0F, -16.0F + i * 1.2F, 2.5F + i * 0.6F, 1.6F - i * 0.15F);
        }
        // the pectoral fins, swept back
        for (int side = -1; side <= 1; side += 2) {
            b.line(CANVAS, side * 5.5F, 2.0F, -6.0F, side * 15.0F, 6.5F, 1.0F, 1.4F);
            b.line(CANVAS, side * 5.5F, 2.5F, -3.5F, side * 13.0F, 6.5F, 2.0F, 1.2F);
            // gill slits
            for (int g = 0; g < 4; g++) b.line(BLACK, side * 6.05F, -3.0F, -9.0F + g * 1.3F, side * 6.05F, 1.5F, -8.6F + g * 1.3F, 0.3F);
            // old scars
            b.line(GREY, side * 6.05F, -4.5F, 0.0F, side * 6.05F, -1.0F, 5.0F, 0.35F);
            b.line(GREY, side * 6.05F, -2.0F, 3.0F, side * 6.05F, 0.5F, 6.0F, 0.3F);
            // the little fins underneath, back by the tail
            b.line(CANVAS, side * 3.0F, 5.5F, 6.0F, side * 5.0F, 8.5F, 9.0F, 0.9F);
        }
        body.addOrReplaceChild("statics", b.statics, PartPose.ZERO);

        // the head: a blunt, heavy snout, black eyes, a row of teeth along the top of the mouth
        PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, -10.0F));
        BoatKit h = new BoatKit(head);
        h.box(CANVAS, 0, 0, -5.5F, -5.5F, -8.0F, 11.0F, 8.5F, 8.0F);
        h.box(CANVAS, 30, 0, -4.0F, -4.5F, -13.0F, 8.0F, 6.5F, 5.0F);
        h.box(WHITE, 0, 0, -4.5F, 2.0F, -11.0F, 9.0F, 1.0F, 11.0F);
        for (int side = -1; side <= 1; side += 2) h.box(BLACK, 0, 0, side < 0 ? -5.65F : 4.95F, -3.0F, -9.0F, 0.7F, 1.4F, 1.6F);
        // the mouth's dark inside and its upper teeth
        h.box(BLACK, 0, 0, -3.8F, 2.6F, -12.0F, 7.6F, 0.6F, 9.0F);
        for (int i = 0; i < 7; i++) {
            float z = -11.5F + i * 1.3F;
            for (int side = -1; side <= 1; side += 2) h.line(BONE, side * 3.4F, 2.6F, z, side * 3.2F, 4.4F, z - 0.3F, 0.55F);
        }
        h.line(BONE, -1.5F, 2.6F, -12.3F, -1.4F, 4.4F, -12.6F, 0.55F);
        h.line(BONE, 1.5F, 2.6F, -12.3F, 1.4F, 4.4F, -12.6F, 0.55F);
        head.addOrReplaceChild("statics", h.statics, PartPose.ZERO);
        // the jaw, hinged at the back of the mouth
        PartDefinition jaw = head.addOrReplaceChild("jaw", CubeListBuilder.create(), PartPose.offset(0.0F, 3.2F, -2.0F));
        BoatKit j = new BoatKit(jaw);
        j.box(WHITE, 0, 0, -4.2F, 0.0F, -10.0F, 8.4F, 2.4F, 10.0F);
        j.box(BLACK, 0, 0, -3.4F, -0.3F, -9.5F, 6.8F, 0.4F, 8.5F);
        for (int i = 0; i < 6; i++) {
            float z = -9.2F + i * 1.4F;
            for (int side = -1; side <= 1; side += 2) j.line(BONE, side * 3.2F, 0.0F, z, side * 3.0F, -1.6F, z - 0.3F, 0.5F);
        }
        jaw.addOrReplaceChild("statics", j.statics, PartPose.ZERO);

        // the tail: a tapering trunk, then the great crescent fin
        PartDefinition tail = body.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offset(0.0F, -0.5F, 10.0F));
        BoatKit t = new BoatKit(tail);
        t.box(CANVAS, 0, 0, -4.5F, -4.5F, 0.0F, 9.0F, 8.0F, 10.0F);
        t.box(WHITE, 0, 0, -3.5F, 2.5F, 0.5F, 7.0F, 1.5F, 9.0F);
        tail.addOrReplaceChild("statics", t.statics, PartPose.ZERO);
        PartDefinition end = tail.addOrReplaceChild("end", CubeListBuilder.create(), PartPose.offset(0.0F, -0.5F, 10.0F));
        BoatKit e = new BoatKit(end);
        e.box(CANVAS, 0, 0, -2.5F, -2.8F, 0.0F, 5.0F, 5.0F, 8.0F);
        for (int i = 0; i < 4; i++) {
            e.line(CANVAS, 0.0F, -1.0F, 5.0F + i * 0.8F, 0.0F, -14.0F + i * 1.6F, 12.0F + i * 0.6F, 1.6F - i * 0.2F);
            e.line(CANVAS, 0.0F, 1.0F, 5.0F + i * 0.8F, 0.0F, 9.0F - i * 1.2F, 10.5F + i * 0.5F, 1.4F - i * 0.2F);
        }
        end.addOrReplaceChild("statics", e.statics, PartPose.ZERO);
        return LayerDefinition.create(mesh, 256, 256);
    }

    @Override
    public void setupAnim(State state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        int a = state.action;
        boolean fast = a == Megalodon.RAM || a == Megalodon.DIVE || a == Megalodon.BITE || a == Megalodon.SINK
            || a == Megalodon.LEAP || a == Megalodon.DRAG || a == Megalodon.LUNGE;
        float rate = (fast ? 0.55F : a == Megalodon.DAZED ? 0.08F : 0.22F) * (state.frenzy ? 1.3F : 1.0F);
        float sweep = fast ? 0.35F : a == Megalodon.DAZED ? 0.1F : 0.22F;
        this.body.xRot = -state.xRot * Mth.DEG_TO_RAD;
        this.body.yRot = -0.06F * Mth.sin(t * rate);
        // stunned: rolled half over, belly showing; the death roll: thrashing side to side
        this.body.zRot = a == Megalodon.DAZED ? 1.1F + 0.12F * Mth.sin(t * 0.15F)
            : a == Megalodon.DRAG ? 0.9F * Mth.sin(t * 0.7F) : 0.0F;
        this.tail.yRot = sweep * Mth.sin(t * rate - 0.6F);
        this.tailEnd.yRot = sweep * 1.3F * Mth.sin(t * rate - 1.4F);
        float gape = a == Megalodon.RAM || a == Megalodon.LUNGE ? 0.8F
            : a == Megalodon.LEAP ? 0.65F
            : a == Megalodon.BITE ? 0.35F + 0.35F * Math.max(0.0F, Mth.sin(t * 0.35F))
            : a == Megalodon.DRAG ? 0.12F
            : a == Megalodon.DAZED ? 0.4F
            : 0.05F + 0.04F * Mth.sin(t * 0.08F);
        this.jaw.xRot = gape;
    }
}
