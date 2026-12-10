package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.casino.Wheel;
import com.alexh.capitalism.casino.WheelBlock;
import com.alexh.capitalism.casino.WheelBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Unit;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

// The Big Wheel (casino/WheelBlockEntity; Casino.md), drawn: a 3-block wheel of 25 coloured segments with their numbers
// round a hub (textures/entity/big_wheel.png, tools/make_casino.ps1): an old pub wheel, faded chipped paint on dark oak,
// iron-banded, a raised rim with a peg between
// every two segments and a ring of iron studs, in a dark weathered oak frame with iron fittings.
// A flapper hangs at the top: each peg that passes
// flicks it aside with a clack. It turns to where the server says (Wheel.angle): a random spin each time, easing out
// slower and slower, so nobody can tell where it'll stop until it does.
public class WheelRenderer implements BlockEntityRenderer<WheelBlockEntity, WheelRenderer.State> {

    public static final ModelLayerLocation DISC = new ModelLayerLocation(Identifier.fromNamespaceAndPath(Capitalism.MODID, "big_wheel_disc"), "main");
    public static final ModelLayerLocation FRAME = new ModelLayerLocation(Identifier.fromNamespaceAndPath(Capitalism.MODID, "big_wheel_frame"), "main");
    public static final ModelLayerLocation POINTER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(Capitalism.MODID, "big_wheel_pointer"), "main");
    public static final ModelLayerLocation BULBS_A = new ModelLayerLocation(Identifier.fromNamespaceAndPath(Capitalism.MODID, "big_wheel_bulbs_a"), "main");
    public static final ModelLayerLocation BULBS_B = new ModelLayerLocation(Identifier.fromNamespaceAndPath(Capitalism.MODID, "big_wheel_bulbs_b"), "main");
    private static final Identifier DISC_TEXTURE = Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/entity/big_wheel.png");
    private static final Identifier FRAME_TEXTURE = Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/entity/big_wheel_frame.png");
    // the wheel's middle, above the floor (blocks): the frame's feet stand on the floor
    public static final float CENTER = 1.76F;
    private static final int SEGS = Wheel.SEGMENTS.length;
    private static final float SEG = 360.0F / SEGS;

    public static class State extends BlockEntityRenderState {
        public Direction facing = Direction.NORTH;
        // placed by command: where (offset from the block's middle) and how it's turned (degrees)
        public float offX, offZ, turn;
        public float angle;
        public float kick;
        public Wheel.Phase phase = Wheel.Phase.BETTING;
        public float time;
    }

    private final Model<Unit> disc;
    private final Model<Unit> frame;
    private final Model<Unit> pointer;
    private final Model<Unit> bulbsA;
    private final Model<Unit> bulbsB;

    public WheelRenderer(BlockEntityRendererProvider.Context context) {
        this.disc = new Model.Simple(context.bakeLayer(DISC), RenderTypes::entityCutout);
        this.frame = new Model.Simple(context.bakeLayer(FRAME), RenderTypes::entityCutout);
        this.pointer = new Model.Simple(context.bakeLayer(POINTER), RenderTypes::entityCutout);
        this.bulbsA = new Model.Simple(context.bakeLayer(BULBS_A), RenderTypes::entityCutout);
        this.bulbsB = new Model.Simple(context.bakeLayer(BULBS_B), RenderTypes::entityCutout);
    }

    // the wheel (its middle at 0, y down, the front -z): the face (48 across: 3 blocks), a raised brass rim of 50 short
    // pieces, a gold peg on the face between every two segments, a stepped gold hub. Texture 128 x 64 (drawn 8x)
    public static LayerDefinition createDisc() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("face", CubeListBuilder.create().texOffs(0, 0).addBox(-24.0F, -24.0F, -0.5F, 48, 48, 1), PartPose.ZERO);
        for (int i = 0; i < 50; i++) {
            root.addOrReplaceChild("rim" + i, CubeListBuilder.create().texOffs(0, 52).addBox(-1.55F, -24.2F, -1.7F, 3.1F, 2.6F, 2.4F),
                PartPose.rotation(0.0F, 0.0F, (float) Math.toRadians(i * 7.2)));
        }
        for (int i = 0; i < SEGS; i++) {
            root.addOrReplaceChild("peg" + i, CubeListBuilder.create().texOffs(100, 52).addBox(-0.45F, -21.2F, -1.9F, 0.9F, 0.9F, 1.4F),
                PartPose.rotation(0.0F, 0.0F, (float) Math.toRadians(i * SEG - SEG / 2.0F)));
        }
        root.addOrReplaceChild("hub", CubeListBuilder.create().texOffs(100, 52)
            .addBox(-4.0F, -2.0F, -1.4F, 8, 4, 1.0F)
            .addBox(-2.0F, -4.0F, -1.4F, 4, 8, 1.0F)
            .addBox(-3.0F, -3.0F, -1.4F, 6, 6, 1.0F)
            .addBox(-2.0F, -2.0F, -2.4F, 4, 4, 1.0F)
            .addBox(-1.0F, -1.0F, -3.0F, 2, 2, 0.6F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 64);
    }

    // the marquee bulbs on the rim: set A at each segment's middle, set B at each peg
    public static LayerDefinition createBulbs(boolean onPegs) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        for (int i = 0; i < SEGS; i++) {
            float a = i * SEG - (onPegs ? SEG / 2.0F : 0.0F);
            root.addOrReplaceChild("bulb" + i, CubeListBuilder.create().texOffs(24, 52).addBox(-0.6F, -23.5F, -2.3F, 1.2F, 1.2F, 0.7F),
                PartPose.rotation(0.0F, 0.0F, (float) Math.toRadians(a)));
        }
        return LayerDefinition.create(mesh, 128, 64);
    }

    // the frame round it (the wheel's middle at 0, y down): two posts on plinths with gold capitals and ball finials, a
    // top beam with a gold crest in the middle, the axle behind, splayed feet. Texture 128 x 128 (drawn 4x): wood above
    // v=100, gold below
    public static LayerDefinition createFrame() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        CubeListBuilder wood = CubeListBuilder.create();
        wood.texOffs(0, 0).addBox(-29.0F, -30.0F, -1.75F, 3.5F, 55, 3.5F);       // the posts
        wood.texOffs(14, 0).addBox(25.5F, -30.0F, -1.75F, 3.5F, 55, 3.5F);
        wood.texOffs(0, 64).addBox(-30.0F, -33.0F, -2.0F, 60, 3, 4);             // the top beam
        wood.texOffs(0, 72).addBox(-28.0F, -1.2F, 0.6F, 56, 2.4F, 2.4F);          // the axle behind the wheel
        wood.texOffs(0, 78).addBox(-31.5F, 25.0F, -3.5F, 7.5F, 3, 7);             // plinths
        wood.texOffs(0, 78).addBox(24.0F, 25.0F, -3.5F, 7.5F, 3, 7);
        wood.texOffs(30, 78).addBox(-29.5F, 26.0F, -9.0F, 3.5F, 2, 18);            // splayed feet
        wood.texOffs(30, 78).addBox(26.0F, 26.0F, -9.0F, 3.5F, 2, 18);
        wood.texOffs(80, 78).addBox(-29.0F, 4.0F, 1.75F, 3.5F, 2.5F, 6.0F);        // back braces
        wood.texOffs(80, 78).addBox(25.5F, 4.0F, 1.75F, 3.5F, 2.5F, 6.0F);
        root.addOrReplaceChild("wood", wood, PartPose.ZERO);
        CubeListBuilder gold = CubeListBuilder.create();
        gold.texOffs(0, 100).addBox(-29.5F, -30.0F, -2.25F, 4.5F, 1.5F, 4.5F);    // capitals under the beam
        gold.texOffs(0, 100).addBox(25.0F, -30.0F, -2.25F, 4.5F, 1.5F, 4.5F);
        gold.texOffs(0, 100).addBox(-29.5F, 23.5F, -2.25F, 4.5F, 1.5F, 4.5F);     // bases
        gold.texOffs(0, 100).addBox(25.0F, 23.5F, -2.25F, 4.5F, 1.5F, 4.5F);
        gold.texOffs(0, 100).addBox(-30.0F, -36.0F, -1.5F, 3.0F, 3.0F, 3.0F);     // ball finials on the beam's ends
        gold.texOffs(0, 100).addBox(27.0F, -36.0F, -1.5F, 3.0F, 3.0F, 3.0F);
        gold.texOffs(0, 100).addBox(-30.5F, -33.4F, -2.9F, 61.0F, 0.6F, 0.6F);    // a gold trim along the beam
        gold.texOffs(0, 100).addBox(-30.5F, -30.2F, -2.9F, 61.0F, 0.6F, 0.6F);
        gold.texOffs(0, 100).addBox(-4.0F, -37.0F, -2.0F, 8, 4, 2.0F);            // the crest over the middle
        gold.texOffs(0, 100).addBox(-2.0F, -39.0F, -1.5F, 4, 2, 1.5F);
        gold.texOffs(0, 100).addBox(-0.75F, -40.5F, -1.25F, 1.5F, 1.5F, 1.0F);
        root.addOrReplaceChild("gold", gold, PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 128);
    }

    // the flapper: hangs from the beam (its pivot at 0,0 here: the renderer puts it there), its tip down between the pegs
    public static LayerDefinition createPointer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("pointer", CubeListBuilder.create().texOffs(0, 100)
            .addBox(-1.5F, -0.5F, -0.5F, 3.0F, 1.0F, 1.0F)            // the hinge
            .addBox(-1.5F, 0.0F, -0.4F, 3.0F, 2.5F, 0.8F)             // the blade, narrowing
            .addBox(-1.0F, 2.5F, -0.4F, 2.0F, 1.5F, 0.8F)
            .addBox(-0.5F, 4.0F, -0.4F, 1.0F, 1.5F, 0.8F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(WheelBlockEntity wheel, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(wheel, state, partialTicks, cameraPosition, breakProgress);
        var block = wheel.getBlockState();
        state.facing = block.hasProperty(WheelBlock.FACING) ? block.getValue(WheelBlock.FACING) : Direction.NORTH;
        // (this model's front is -z): turned so it faces its block's way, or exactly the way the admin looked
        state.turn = wheel.placed ? 180.0F - wheel.yaw : MayoralChestRenderer.turn(state.facing) + 90.0F;
        state.offX = wheel.placed ? wheel.offX : 0.0F;
        state.offZ = wheel.placed ? wheel.offZ : 0.0F;
        // where the server last said the phase was (WheelBlockEntity.phaseTicks, sent on every phase change), run on by
        // real time since; and the spin's own smooth clock (smoothInto) pulled gently toward that, snapping on a new
        // phase or if it's far off
        long now = System.nanoTime();
        float world = wheel.syncInto + (now - wheel.syncNanos) / 50_000_000.0F;
        if (wheel.smoothPhase != wheel.syncNanos || Math.abs(wheel.smoothInto - world) > 10.0F) {
            wheel.smoothInto = world;
        } else {
            float dt = Math.min(5.0F, (now - wheel.smoothNanos) / 50_000_000.0F);
            wheel.smoothInto += dt;
            wheel.smoothInto += (world - wheel.smoothInto) * 0.03F;
        }
        wheel.smoothPhase = wheel.syncNanos;
        wheel.smoothNanos = now;
        float into = Math.max(0.0F, wheel.smoothInto);
        state.angle = Wheel.angle(wheel.phase, wheel.rest, wheel.distance, wheel.spinTicks, into);
        state.kick = wheel.phase == Wheel.Phase.SPINNING ? Wheel.pegKick(state.angle) : 0.0F;
        state.phase = wheel.phase;
        state.time = wheel.getLevel() == null ? 0 : wheel.getLevel().getGameTime() + partialTicks;
        // the clack of each peg past the flapper (higher while it's fast)
        if (wheel.phase == Wheel.Phase.SPINNING && wheel.getLevel() != null) {
            int seg = Wheel.segmentAt(state.angle - SEG / 2.0F);
            if (seg != wheel.lastClack) {
                wheel.lastClack = seg;
                var p = wheel.getBlockPos();
                float left = 1.0F - Math.min(1.0F, into / Math.max(1, wheel.spinTicks));
                wheel.getLevel().playLocalSound(p.getX() + 0.5 + state.offX, p.getY() + CENTER, p.getZ() + 0.5 + state.offZ,
                    SoundEvents.WOODEN_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.8F, 1.3F + 0.6F * left, false);
            }
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F + state.offX, CENTER, 0.5F + state.offZ);
        pose.rotateDegrees(Axis.YP, state.turn);
        pose.scale(-1.0F, -1.0F, 1.0F);
        collector.submitModel(this.frame, Unit.INSTANCE, pose, FRAME_TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        // the flapper, flicked aside by each peg going past
        pose.pushPose();
        pose.translate(0.0F, -30.0F / 16.0F, -2.6F / 16.0F);
        pose.rotateDegrees(Axis.ZP, -state.kick * 22.0F);
        collector.submitModel(this.pointer, Unit.INSTANCE, pose, FRAME_TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
        pose.pushPose();
        pose.rotateDegrees(Axis.ZP, state.angle);
        collector.submitModel(this.disc, Unit.INSTANCE, pose, DISC_TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        // the iron studs round the rim (an old pub wheel: no lights)
        collector.submitModel(this.bulbsA, Unit.INSTANCE, pose, DISC_TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        collector.submitModel(this.bulbsB, Unit.INSTANCE, pose, DISC_TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(WheelBlockEntity wheel) {
        return new AABB(wheel.getBlockPos()).inflate(2.5, 0.0, 2.5).expandTowards(0.0, 4.5, 0.0);
    }
}
