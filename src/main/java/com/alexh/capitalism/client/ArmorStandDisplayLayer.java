package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.back.StandDisplay;
import com.alexh.capitalism.core.ModItems;
import com.alexh.capitalism.designer.Bag;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.object.armorstand.ArmorStandArmorModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;

import java.util.EnumMap;
import java.util.Map;

// What an Armor Stand shows off (back/StandDisplay, Back.md > On an Armor Stand): a Designer's bag or Phoenix Wings
// (folded) on its back, the same models the players wear (BagLayer, WingsLayer), and the cosmetic hats and the Pirate
// Hat in its head slot (CosmeticHatLayer, PirateHatLayer: worn by a player they're drawn by those layers; a stand needs
// its own).
public class ArmorStandDisplayLayer extends RenderLayer<ArmorStandRenderState, ArmorStandArmorModel> {

    // on the stand's render state: what's on its back
    public static final ContextKey<ItemStack> BACK = new ContextKey<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "stand_back"));
    private static final BloodDecorModels.Anim STILL = new BloodDecorModels.Anim(0, 0, false, 0, 0, 0);
    private static final WingsLayer.Pose FOLDED = new WingsLayer.Pose(0, 0, 0);

    private final Model<Unit> bag;
    private final WingsLayer.WingsModel wings;
    private final BloodDecorModels.Base pirateHat;
    private final Map<CosmeticHatLayer.Kind, BloodDecorModels.Base> hats = new EnumMap<>(CosmeticHatLayer.Kind.class);

    public ArmorStandDisplayLayer(RenderLayerParent<ArmorStandRenderState, ArmorStandArmorModel> renderer, ModelPart bag, ModelPart wings,
                                  ModelPart pirateHat, Map<CosmeticHatLayer.Kind, ModelPart> hats) {
        super(renderer);
        this.bag = new Model.Simple(bag, RenderTypes::entityCutout);
        this.wings = new WingsLayer.WingsModel(wings);
        this.pirateHat = new BloodDecorModels.Base(pirateHat) {
        };
        hats.forEach((kind, root) -> this.hats.put(kind, new BloodDecorModels.Base(root) {
        }));
    }

    public static void extract(ArmorStand stand, ArmorStandRenderState state) {
        ItemStack onBack = StandDisplay.get(stand);
        if (!onBack.isEmpty()) state.setRenderData(BACK, onBack);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, ArmorStandRenderState state, float yRot, float xRot) {
        if (state.isInvisible) return;
        ItemStack onBack = state.getRenderData(BACK);
        if (onBack != null) {
            Bag kind = Bag.of(onBack);
            poseStack.pushPose();
            this.getParentModel().body.translateAndRotate(poseStack);
            if (kind != null) {
                collector.submitModel(this.bag, Unit.INSTANCE, poseStack, BagLayer.texture(kind), lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            } else if (onBack.is(ModItems.PHOENIX_WINGS.get())) {
                int light = Math.max(lightCoords & 0xFFFF, 10 << 4) | (lightCoords & 0xFFFF0000);
                collector.submitModel(this.wings, FOLDED, poseStack, WingsLayer.TEXTURE, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            }
            poseStack.popPose();
        }
        ItemStack head = state.headEquipment;
        if (head.isEmpty()) return;
        if (head.is(ModItems.PIRATE_HAT.get())) {
            poseStack.pushPose();
            this.getParentModel().head.translateAndRotate(poseStack);
            collector.submitModel(this.pirateHat, STILL, poseStack, PirateHatLayer.TEXTURE, lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
            return;
        }
        for (CosmeticHatLayer.Kind kind : CosmeticHatLayer.Kind.values()) {
            if (kind == CosmeticHatLayer.Kind.GHOST_HOOD || !head.is(kind.item.get())) continue;
            BloodDecorModels.Base model = this.hats.get(kind);
            if (model == null) return;
            poseStack.pushPose();
            (kind == CosmeticHatLayer.Kind.GHOST_SHEET ? this.getParentModel().body : this.getParentModel().head).translateAndRotate(poseStack);
            collector.submitModel(model, STILL, poseStack, CosmeticHatLayer.TEXTURE, kind == CosmeticHatLayer.Kind.CRAB_EYES ? 0xF000F0 : lightCoords,
                OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
            BloodDecorModels.Base hood = kind == CosmeticHatLayer.Kind.GHOST_SHEET ? this.hats.get(CosmeticHatLayer.Kind.GHOST_HOOD) : null;
            if (hood != null) {
                poseStack.pushPose();
                this.getParentModel().head.translateAndRotate(poseStack);
                collector.submitModel(hood, STILL, poseStack, CosmeticHatLayer.TEXTURE, lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
                poseStack.popPose();
            }
            return;
        }
    }
}
