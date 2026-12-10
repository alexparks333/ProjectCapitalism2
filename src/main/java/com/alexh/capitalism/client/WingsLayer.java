package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.back.Back;
import com.alexh.capitalism.core.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

// Phoenix Wings worn in the Back slot (Cases.md, a crate-only Rare Special; back/Back), for everyone to see: fiery
// orange-and-gold feathered wings from the shoulder blades. Standing, they fold back along the body and breathe a
// little; sprinting, they half open and beat; in the air (jumping, falling), they spread wide and flap, and drip
// embers (ClientTickEvent below). Texture textures/entity/phoenix_wings.png (tools/make_weapon_skins.ps1).
@EventBusSubscriber(modid = Capitalism.MODID, value = Dist.CLIENT)
public class WingsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(Capitalism.MODID, "phoenix_wings"), "main");
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/entity/phoenix_wings.png");
    // on the player's render state: how they're wearing them
    public static final ContextKey<Pose> WORN = new ContextKey<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "phoenix_wings"));

    // the time (ticks), how open (0 folded .. 1 spread) and how hard they beat (0 .. 1)
    public record Pose(float time, float open, float beat) {
    }

    static final class WingsModel extends Model<Pose> {
        private final ModelPart left;
        private final ModelPart right;

        WingsModel(ModelPart root) {
            super(root, RenderTypes::entityCutout);
            this.left = root.getChild("left");
            this.right = root.getChild("right");
        }

        @Override
        public void setupAnim(Pose p) {
            super.setupAnim(p);
            float flap = Mth.sin(p.time() * (0.35F + 0.45F * p.beat())) * (0.12F + 0.55F * p.beat());
            float breathe = Mth.sin(p.time() * 0.06F) * 0.04F;
            // folded: swept far back along the body; spread: straight out to the sides
            float sweep = Mth.lerp(p.open(), 1.0F, 0.2F);
            float lift = Mth.lerp(p.open(), -0.45F, 0.15F) + flap + breathe;   // folded: tips droop; spread: tips a little up
            this.left.yRot = -sweep;     // negative sweeps the left wing (+x) back to +z, behind the body
            this.left.zRot = -lift;
            this.right.yRot = sweep;
            this.right.zRot = lift;
        }
    }

    private final WingsModel model;

    public WingsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer, ModelPart root) {
        super(renderer);
        this.model = new WingsModel(root);
    }

    // In the body's space (pixels, y down, the back at z = 2). Each wing: a leading edge, the coverts under it, and
    // four long flight feathers, longest at the tip; the left wing reaches +x, the right one -x.
    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        for (int side = -1; side <= 1; side += 2) {
            CubeListBuilder b = CubeListBuilder.create();
            boolean left = side > 0;
            float x0 = left ? 0.0F : -16.0F;
            b.texOffs(0, 0).addBox(x0, -1.5F, 0.0F, 16, 2, 1);                // the leading edge
            b.texOffs(0, 4).addBox(left ? 0.0F : -15.0F, 0.5F, 0.2F, 15, 5, 0.6F);   // the coverts
            int[] len = {7, 9, 11, 13, 15};
            for (int i = 0; i < len.length; i++) {
                float fx = left ? 1.0F + i * 3.0F : -1.0F - i * 3.0F - 2.6F;
                b.texOffs(i * 8, 12).addBox(fx, 4.0F, 0.3F + i * 0.05F, 2.6F, len[i], 0.4F);   // flight feathers, longest at the tip
            }
            root.addOrReplaceChild(left ? "left" : "right", b, PartPose.offset(side * 1.5F, 2.0F, 2.6F));
        }
        return LayerDefinition.create(mesh, 64, 32);
    }

    // With the player's render state: wearing them, and how
    public static void extract(Player player, AvatarRenderState state) {
        if (!Back.get(player).is(ModItems.PHOENIX_WINGS.get())) return;
        boolean air = !player.onGround() && !player.isPassenger() && !player.isInWater();
        float open = air ? 1.0F : player.isSprinting() ? 0.45F : 0.0F;
        float beat = air ? 1.0F : player.isSprinting() ? 0.6F : 0.0F;
        state.setRenderData(WORN, new Pose(player.tickCount + state.partialTick, open, beat));
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, AvatarRenderState state, float yRot, float xRot) {
        Pose pose = state.getRenderData(WORN);
        if (pose == null || state.isInvisible) return;
        poseStack.pushPose();
        this.getParentModel().body.translateAndRotate(poseStack);
        // they glow a little, like embers
        int light = Math.max(lightCoords & 0xFFFF, 10 << 4) | (lightCoords & 0xFFFF0000);
        collector.submitModel(this.model, pose, poseStack, TEXTURE, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
    }

    // embers dripping from the wings of anyone in the air (and the odd one while sprinting)
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        for (Player player : mc.level.players()) {
            if (player.isInvisible() || !Back.get(player).is(ModItems.PHOENIX_WINGS.get())) continue;
            boolean air = !player.onGround() && !player.isPassenger() && !player.isInWater();
            if (!air && !(player.isSprinting() && player.getRandom().nextInt(6) == 0)) continue;
            float yaw = player.yBodyRot * Mth.DEG_TO_RAD;
            Vec3 back = new Vec3(Mth.sin(yaw) * 0.35, 1.2, -Mth.cos(yaw) * 0.35);
            Vec3 side = new Vec3(Mth.cos(yaw), 0.0, Mth.sin(yaw));
            for (int i = 0; i < 1; i++) {
                double s = (player.getRandom().nextDouble() * 2.0 - 1.0) * (air ? 0.9 : 0.4);
                double x = player.getX() + back.x + side.x * s;
                double y = player.getY() + back.y - player.getRandom().nextDouble() * 0.4;
                double z = player.getZ() + back.z + side.z * s;
                if (air && player.getRandom().nextBoolean()) continue;
                mc.level.addParticle(ParticleTypes.SMALL_FLAME, x, y, z, 0.0, -0.01, 0.0);
            }
        }
    }
}
