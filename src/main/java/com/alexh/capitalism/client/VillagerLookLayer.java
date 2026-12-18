package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.designer.VillagerLook;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.Villager;

import java.util.EnumMap;
import java.util.Map;

// A villager's Gender Hat look (designer/VillagerLook): its overlay (hair, make-up, her hat or habit...) drawn over her,
// on the villager's own model, after her job outfit so it shows on top. Grown villagers only.
public class VillagerLookLayer extends RenderLayer<VillagerRenderState, VillagerModel> {

    public static final ContextKey<VillagerLook> LOOK = new ContextKey<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "villager_look"));

    private static final Map<VillagerLook, Identifier> TEXTURES = new EnumMap<>(VillagerLook.class);

    static {
        for (VillagerLook look : VillagerLook.values()) {
            TEXTURES.put(look, Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/entity/villager_look/" + look.id + ".png"));
        }
    }

    public VillagerLookLayer(RenderLayerParent<VillagerRenderState, VillagerModel> renderer) {
        super(renderer);
    }

    // With the villager's render state: her look (ClientModEvents' render state modifier)
    public static void extract(Entity entity, LivingEntityRenderState state) {
        if (!(entity instanceof Villager villager)) return;
        VillagerLook look = VillagerLook.of(villager);
        if (look != null) state.setRenderData(LOOK, look);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, VillagerRenderState state, float yRot, float xRot) {
        VillagerLook look = state.getRenderData(LOOK);
        if (look == null || state.isInvisible || state.isBaby) return;
        // order 3: after the villager (0) and her biome and job outfits (1, 2)
        renderColoredCutoutModel(this.getParentModel(), TEXTURES.get(look), poseStack, collector, lightCoords, state, -1, 3);
    }
}
