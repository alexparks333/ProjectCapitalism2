package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.network.BossChartPacket;
import com.alexh.capitalism.town.BossChart;
import com.alexh.capitalism.town.BossChartBlock;
import com.alexh.capitalism.town.BossChartBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.monster.dragon.EnderDragonModel;
import net.minecraft.client.model.monster.guardian.GuardianModel;
import net.minecraft.client.model.monster.warden.WardenModel;
import net.minecraft.client.model.monster.wither.WitherBossModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.state.EnderDragonRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.GuardianRenderState;
import net.minecraft.client.renderer.entity.state.WardenRenderState;
import net.minecraft.client.renderer.entity.state.WitherRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

// Draws the Boss Chart (town/BossChart, Town.md > The Boss Chart) on the face of its billboard: the painted poster
// (textures/block/boss_chart.png, tools/make_boss_chart.ps1: a parchment sheet on the dark board, a title rule, a frame
// for each boss with a pale backdrop and a brass name plate with a tick box at its end), "BOSS CHART" and the count
// across the top, and in each frame that boss's own model (the same one it fights with, gently idling): pure black
// against the pale backdrop until the server has beaten it, so nobody can tell which is which ("???" on its plate),
// then in full colour with its glowing parts, its name, who felled it first, and a green tick. Two rows: the mod's five
// bosses on top, Minecraft's four (the Ender Dragon, the Wither, the Warden, the Elder Guardian) under them. Lit like a
// sign, so it reads at night. The board is 7 blocks wide and 4 tall; this block is its middle bottom one.
public class BossChartRenderer implements BlockEntityRenderer<BossChartBlockEntity, BossChartRenderer.State> {

    private static final Identifier POSTER = Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/block/boss_chart.png");
    private static final Identifier TICK = Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/block/boss_chart_tick.png");
    private static final int LIGHT = 0xF000F0;

    // the chart as the server last sent it: boss id -> who felled it first ("" if nobody in particular)
    static final Map<String, String> FELLED = new HashMap<>();

    public static void receive(BossChartPacket packet) {
        FELLED.clear();
        for (int i = 0; i < packet.ids().size(); i++) FELLED.put(packet.ids().get(i), i < packet.by().size() ? packet.by().get(i) : "");
    }

    public static class State extends BlockEntityRenderState {
        public float turn;
        public float time;
    }

    // ── the layout (tools/make_boss_chart.ps1 paints the same) ──
    // the board, in blocks: 7 wide (x from -3.5 on the left to 3.5), 4 tall (y from 0), its face at z = 0.5
    static final float FACE = 0.5F, LEFT = -3.5F, WIDTH = 7.0F, HEIGHT = 4.0F;
    // the frames: 1.2 wide, two rows (5 on top, 4 under, both centred); each a picture 1.2 tall over a name plate
    static final float FRAME_W = 1.2F, FRAME_GAP = 1.0F / 6.0F, PIC_H = 1.2F, PIC_INSET = 0.07F;
    static final float[] ROW_PIC_BOTTOM = {1.98F, 0.38F};
    static final float PLATE_DROP = 0.04F, PLATE_H = 0.24F, BOX = 0.2F;

    // frame i's left edge and its picture's bottom
    static float frameLeft(int i) {
        int row = i < 5 ? 0 : 1, col = row == 0 ? i : i - 5, n = row == 0 ? 5 : 4;
        float span = n * FRAME_W + (n - 1) * FRAME_GAP;
        return -span / 2 + col * (FRAME_W + FRAME_GAP);
    }

    static float picBottom(int i) {
        return ROW_PIC_BOTTOM[i < 5 ? 0 : 1];
    }

    // one boss's picture: its model, posed and measured once, and how it hangs in its frame
    private static final class Portrait<S extends EntityRenderState> {
        final EntityModel<S> model;
        final S state;
        final Identifier texture;
        final @Nullable RenderType glow;
        // turned this far (degrees: 0 faces out of the board), then tipped (its nose up, for the shark)
        final float yaw, roll;
        // anything else its idle needs each frame (the dragon's wing beat)
        final @Nullable BiConsumer<S, Float> idle;
        // fitted to its frame: how big, and where its middle is (in its turned model's own units)
        float scale, cx, cy, minZ;

        Portrait(EntityModel<S> model, S state, Identifier texture, @Nullable Identifier glow, float yaw, float roll, @Nullable BiConsumer<S, Float> idle) {
            this.model = model;
            this.state = state;
            this.texture = texture;
            this.glow = glow == null ? null : RenderTypes.eyes(glow);
            this.yaw = yaw;
            this.roll = roll;
            this.idle = idle;
            this.fit();
        }

        // the pose that turns the model to face out of the board (as a mob's renderer does), then this one's turn
        void orient(PoseStack pose) {
            pose.rotateDegrees(Axis.ZP, this.roll);
            pose.rotateDegrees(Axis.YP, 180.0F + this.yaw);
            pose.scale(-1.0F, -1.0F, 1.0F);
        }

        // measures the model in its resting pose, turned as it hangs, and sizes it to fill its frame
        void fit() {
            this.state.ageInTicks = 0.0F;
            if (this.idle != null) this.idle.accept(this.state, 0.0F);
            this.model.setupAnim(this.state);
            float[] box = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
            PoseStack pose = new PoseStack();
            this.orient(pose);
            Vector3f v = new Vector3f();
            this.model.root().visit(pose, (p, path, index, cube) -> {
                Matrix4f m = p.pose();
                for (int c = 0; c < 8; c++) {
                    v.set(((c & 1) == 0 ? cube.minX : cube.maxX) / 16.0F, ((c & 2) == 0 ? cube.minY : cube.maxY) / 16.0F, ((c & 4) == 0 ? cube.minZ : cube.maxZ) / 16.0F);
                    m.transformPosition(v);
                    box[0] = Math.min(box[0], v.x);
                    box[1] = Math.min(box[1], v.y);
                    box[2] = Math.min(box[2], v.z);
                    box[3] = Math.max(box[3], v.x);
                    box[4] = Math.max(box[4], v.y);
                    box[5] = Math.max(box[5], v.z);
                }
            });
            float w = Math.max(0.01F, box[3] - box[0]), h = Math.max(0.01F, box[4] - box[1]);
            float roomW = FRAME_W - 2 * PIC_INSET - 0.08F, roomH = PIC_H - 2 * PIC_INSET - 0.1F;
            this.scale = Math.min(roomW / w, roomH / h);
            this.cx = (box[0] + box[3]) / 2;
            this.cy = (box[1] + box[4]) / 2;
            this.minZ = box[2];
        }

        void draw(PoseStack pose, SubmitNodeCollector collector, float x, float y, float time, boolean beaten) {
            this.state.ageInTicks = time;
            if (this.idle != null) this.idle.accept(this.state, time);
            pose.pushPose();
            pose.translate(x, y, FACE + 0.02F);
            // a third as deep as it is: it stands out of the board like a carving, not a whole statue
            pose.scale(this.scale, this.scale, this.scale * 0.35F);
            pose.translate(-this.cx, -this.cy, -this.minZ);
            this.orient(pose);
            RenderType type = this.model.renderType(this.texture);
            if (beaten) {
                collector.submitModel(this.model, this.state, pose, type, LIGHT, OverlayTexture.NO_OVERLAY, -1, null, 0);
                if (this.glow != null) collector.submitModel(this.model, this.state, pose, this.glow, LIGHT, OverlayTexture.NO_OVERLAY, -1, null, 0);
            } else {
                // a silhouette: every pixel of it black
                collector.submitModel(this.model, this.state, pose, type, LIGHT, OverlayTexture.NO_OVERLAY, 0xFF000000, null, 0);
            }
            pose.popPose();
        }
    }

    private static Identifier mod(String id) {
        return Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/entity/" + id + ".png");
    }

    private static Identifier mc(String path) {
        return Identifier.withDefaultNamespace("textures/entity/" + path + ".png");
    }

    private final Font font;
    private final Map<BossChart.Boss, Portrait<?>> portraits = new HashMap<>();

    public BossChartRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.font();
        this.portraits.put(BossChart.Boss.CRIMSON_REVENANT, new Portrait<>(new CrimsonRevenantModel(context.bakeLayer(CrimsonRevenantModel.LAYER)),
            new CrimsonRevenantRenderer.State(), mod("crimson_revenant"), mod("crimson_revenant_glow"), 18.0F, 0.0F, null));
        this.portraits.put(BossChart.Boss.GOREFANG, new Portrait<>(new GorefangModel(context.bakeLayer(GorefangModel.LAYER)),
            new BloodBossRenderer.State(), mod("gorefang"), mod("gorefang_glow"), 38.0F, 0.0F, null));
        this.portraits.put(BossChart.Boss.SANGUINE_WITCH, new Portrait<>(new SanguineWitchModel(context.bakeLayer(SanguineWitchModel.LAYER)),
            new BloodBossRenderer.State(), mod("sanguine_witch"), mod("sanguine_witch_glow"), -16.0F, 0.0F, null));
        // the shark side on, breaching: its nose up
        this.portraits.put(BossChart.Boss.MEGALODON, new Portrait<>(new MegalodonModel(context.bakeLayer(MegalodonModel.LAYER)),
            new MegalodonModel.State(), mod("megalodon"), null, 90.0F, 40.0F, null));
        this.portraits.put(BossChart.Boss.SAND_CRAB, new Portrait<>(new SandCrabModel(context.bakeLayer(SandCrabModel.LAYER)),
            new SandCrabRenderer.State(), mod("sand_crab"), mod("sand_crab_glow"), 22.0F, 0.0F, null));
        // Minecraft's own: the dragon's model faces the other way round from a mob's (its renderer doesn't turn it), and
        // beats its wings slowly
        this.portraits.put(BossChart.Boss.ENDER_DRAGON, new Portrait<>(new EnderDragonModel(context.bakeLayer(ModelLayers.ENDER_DRAGON)),
            new EnderDragonRenderState(), mc("enderdragon/dragon"), mc("enderdragon/dragon_eyes"), 180.0F + 30.0F, 0.0F,
            (s, t) -> s.flapTime = t * 0.012F));
        this.portraits.put(BossChart.Boss.WITHER, new Portrait<>(new WitherBossModel(context.bakeLayer(ModelLayers.WITHER)),
            new WitherRenderState(), mc("wither/wither"), null, 12.0F, 0.0F, null));
        this.portraits.put(BossChart.Boss.WARDEN, new Portrait<>(new WardenModel(context.bakeLayer(ModelLayers.WARDEN)),
            new WardenRenderState(), mc("warden/warden"), null, 20.0F, 0.0F, null));
        this.portraits.put(BossChart.Boss.ELDER_GUARDIAN, new Portrait<>(new GuardianModel(context.bakeLayer(ModelLayers.ELDER_GUARDIAN)),
            new GuardianRenderState(), mc("guardian/guardian_elder"), null, 35.0F, 0.0F, null));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BossChartBlockEntity chart, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(chart, state, partialTicks, cameraPosition, breakProgress);
        var block = chart.getBlockState();
        Direction facing = block.hasProperty(BossChartBlock.FACING) ? block.getValue(BossChartBlock.FACING) : Direction.SOUTH;
        // +z out of the face, +x to the right of someone looking at it
        state.turn = -facing.toYRot();
        state.time = chart.getLevel() == null ? 0 : chart.getLevel().getGameTime() + partialTicks;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F, 0.0F, 0.5F);
        pose.rotateDegrees(Axis.YP, state.turn);
        // the poster
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(POSTER), (p, buf) ->
            quad(buf, p, LEFT, 0.0F, LEFT + WIDTH, HEIGHT, FACE + 0.004F));
        BossChart.Boss[] bosses = BossChart.Boss.values();
        int beaten = 0;
        for (BossChart.Boss b : bosses) if (FELLED.containsKey(b.id)) beaten++;
        this.text(pose, collector, "BOSS CHART", 0.0F, 3.7F, 0.032F, 0xFF4A0E0E);
        this.text(pose, collector, beaten == bosses.length ? "Every boss beaten! " + beaten + " / " + bosses.length
            : "Beaten on this server: " + beaten + " / " + bosses.length, 0.0F, 3.38F, 0.0105F, 0xFF3A2A18);
        for (int i = 0; i < bosses.length && i < 9; i++) {
            BossChart.Boss b = bosses[i];
            String by = FELLED.get(b.id);
            boolean down = by != null;
            float left = frameLeft(i), bottom = picBottom(i);
            Portrait<?> portrait = this.portraits.get(b);
            if (portrait != null) portrait.draw(pose, collector, left + FRAME_W / 2, bottom + PIC_H / 2, state.time + i * 37, down);
            // the plate under the picture: the name (or ???) in the middle of what the tick box leaves
            float plateTop = bottom - PLATE_DROP, plateMid = plateTop - PLATE_H / 2;
            float nameMid = left + (FRAME_W - BOX - 0.06F) / 2;
            this.text(pose, collector, down ? b.title : "???", nameMid, plateMid, down ? 0.0072F : 0.011F, down ? 0xFF2A1A0A : 0xFF5A5048);
            if (down && !by.isEmpty()) this.text(pose, collector, "by " + by, left + FRAME_W / 2, bottom + PIC_INSET + 0.07F, 0.0055F, 0xFF5A4630);
            if (down) {
                float bx = left + FRAME_W - BOX - 0.04F, by0 = plateMid - BOX / 2;
                collector.submitCustomGeometry(pose, RenderTypes.entityCutout(TICK), (p, buf) ->
                    quad(buf, p, bx - 0.03F, by0 - 0.02F, bx + BOX + 0.06F, by0 + BOX + 0.08F, FACE + 0.012F));
            }
        }
        pose.popPose();
    }

    // a line of text centred on (x, y), `scale` blocks a font pixel, lying on the board
    private void text(PoseStack pose, SubmitNodeCollector collector, String s, float x, float y, float scale, int color) {
        FormattedCharSequence seq = Component.literal(s).getVisualOrderText();
        pose.pushPose();
        pose.translate(x, y, FACE + 0.016F);
        pose.scale(scale, -scale, scale);
        collector.submitText(pose, -this.font.width(seq) / 2.0F, -4.0F, seq, false, Font.DisplayMode.POLYGON_OFFSET, LIGHT, color, 0, 0);
        pose.popPose();
    }

    // a picture facing +z, from (x0, y0) bottom left to (x1, y1) top right
    private static void quad(VertexConsumer buf, PoseStack.Pose p, float x0, float y0, float x1, float y1, float z) {
        vertex(buf, p, x0, y0, z, 0.0F, 1.0F);
        vertex(buf, p, x1, y0, z, 1.0F, 1.0F);
        vertex(buf, p, x1, y1, z, 1.0F, 0.0F);
        vertex(buf, p, x0, y1, z, 0.0F, 0.0F);
    }

    private static void vertex(VertexConsumer buf, PoseStack.Pose p, float x, float y, float z, float u, float v) {
        buf.addVertex(p, x, y, z).setColor(0xFFFFFFFF).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT).setNormal(p, 0.0F, 0.0F, 1.0F);
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return false;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public AABB getRenderBoundingBox(BossChartBlockEntity chart) {
        return new AABB(chart.getBlockPos()).inflate(4.0, 0.0, 4.0).expandTowards(0.0, 4.0, 0.0);
    }
}
