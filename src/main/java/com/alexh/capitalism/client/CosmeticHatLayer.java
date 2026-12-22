package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

import static com.alexh.capitalism.client.BloodDecorModels.K;
import static com.alexh.capitalism.client.BoatKit.*;

// The Traveling Merchant's cosmetic hats on a player's head (Town.md > The Traveling Merchant): for roleplaying your job.
// Worn in the head slot (no armour, no effect); each a little model of its own, all on one palette texture
// (textures/entity/cosmetic_hats.png, tools/make_cosmetic_hats.ps1, painted in BoatKit's zones):
//  - Chef's Hat: a tall puffed white toque on a pleated band
//  - Welder's Mask: a grey steel face plate with a dark green visor slot, strapped round the head
//  - Wizard's Hat: a tall navy cone bending back, a wide brim, a gold band and gold stars
//  - Farmer's Hat: a wide straw sun hat with a red band and an ear of wheat tucked in
//  - Founder's Hat (the Ol' Mayor's, from his Old Trunk): a flat-topped straw boater, a navy band with a red
//    stripe, a gold town pin on the front
//  - Founder's Spectacles (his, from his Old Trunk): little round gold rims over the eyes, a bridge, arms back to the
//    ears. Worn, they also show the health of what you look at (client/SpectaclesHud)
//  - Phoenix's Headwrap (Grandpa Phoenix's, a Covert prize from his Bomb Site Crate): dusty khaki cloth wound round
//    the head like a turban, a slanting fold, a brass key-pin, the loose end hanging down the back
//  - Traveler's Pipe: just a clay-and-wood pipe hanging from the corner of your mouth, an ember glowing in its bowl
//  - Ghost Sheet (the Blood Merchant's, Halloween): a white bedsheet over you down to the knees, two black eye holes,
//    a ragged hem
public class CosmeticHatLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

    // (made once, not for every player every frame)
    private static final Kind[] KINDS = Kind.values();
    private static final BloodDecorModels.Anim STILL = new BloodDecorModels.Anim(0, 0, false, 0, 0, 0);

    public enum Kind {
        CHEFS_HAT(ModItems.CHEFS_HAT), WELDERS_MASK(ModItems.WELDERS_MASK), WIZARDS_HAT(ModItems.WIZARDS_HAT),
        FARMERS_HAT(ModItems.FARMERS_HAT), TRAVELERS_PIPE(ModItems.TRAVELERS_PIPE),
        // the Ol' Mayor's Founder's Hat (from his Old Trunk, OlMayor.md)
        FOUNDERS_HAT(ModItems.FOUNDERS_HAT), FOUNDERS_SPECTACLES(ModItems.FOUNDERS_SPECTACLES),
        // Grandpa Phoenix's Headwrap (a Covert prize from his Bomb Site Crate, Cases.md)
        PHOENIX_HEADWRAP(ModItems.PHOENIX_HEADWRAP),
        // the Blood Merchant's Halloween Ghost Sheet (player/SpookyGear): the sheet hangs from the shoulders and turns with
        // the body; its hood (GHOST_HOOD, drawn along with it) sits on the head and turns and nods with it
        GHOST_SHEET(ModItems.GHOST_SHEET), GHOST_HOOD(ModItems.GHOST_SHEET),
        // the Sand Crab's Crab Eyes (Friendsville.md): drawn at full brightness, so they glow in the dark
        CRAB_EYES(ModItems.CRAB_EYES),
        // the Designer's Noise-Cancelling Headphones (designer/Headphones)
        HEADPHONES(ModItems.NOISE_CANCELLING_HEADPHONES);

        final Supplier<? extends Item> item;
        public final ModelLayerLocation layer;

        Kind(Supplier<? extends Item> item) {
            this.item = item;
            this.layer = new ModelLayerLocation(Identifier.fromNamespaceAndPath(Capitalism.MODID, "cosmetic_" + this.name().toLowerCase(Locale.ROOT)), "main");
        }
    }

    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/entity/cosmetic_hats.png");
    private final Map<Kind, BloodDecorModels.Base> models = new EnumMap<>(Kind.class);

    public CosmeticHatLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer, Map<Kind, ModelPart> roots) {
        super(renderer);
        roots.forEach((kind, root) -> this.models.put(kind, new BloodDecorModels.Base(root) {
        }));
    }

    // In the head's space (pixels, y down: the head from y -8 to 0, its face at z -4)
    public static LayerDefinition createLayer(Kind kind) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = DecorModels.start(mesh);
        K k = new K(root);
        switch (kind) {
            case CHEFS_HAT -> {
                k.box(WHITE, -4.3, -9.6, -4.3, 8.6, 1.9, 8.6);            // the pleated band
                for (int i = 0; i < 8; i++) k.box(CANVAS, -4.35 + i * 1.2, -9.5, -4.4, 0.25, 1.7, 0.1);   // pleats
                k.box(WHITE, 20, 0, -4.9, -13.4, -4.9, 9.8, 3.8, 9.8);     // the puff
                k.box(WHITE, 40, 10, -4.2, -14.3, -4.2, 8.4, 0.9, 8.4);    // its rounded top
            }
            case WELDERS_MASK -> {
                k.box(STEEL, -4.4, -7.8, -4.95, 8.8, 7.9, 0.6);            // the face plate
                k.box(STEEL, 20, 8, -4.4, -7.8, -4.95, 0.6, 7.9, 1.6);     // its edges wrapping the cheeks
                k.box(STEEL, 30, 8, 3.8, -7.8, -4.95, 0.6, 7.9, 1.6);
                k.box(TINT, -3.0, -5.8, -5.1, 6.0, 1.6, 0.2);              // the dark visor slot
                k.box(BLACK, -3.2, -6.0, -5.06, 6.4, 2.0, 0.1);
                k.box(LEATHER, -4.6, -6.4, -3.4, 0.4, 1.2, 8.0);           // straps round the head
                k.box(LEATHER, 10, 0, 4.2, -6.4, -3.4, 0.4, 1.2, 8.0);
                k.box(LEATHER, 20, 0, -4.6, -6.4, 4.2, 9.2, 1.2, 0.4);
                k.box(LEATHER, 0, 10, -0.6, -8.6, -4.0, 1.2, 0.4, 8.6);    // and over the top
                k.box(BRASS, -4.9, -5.5, -4.0, 0.5, 1.0, 1.0).box(BRASS, 4.4, -5.5, -4.0, 0.5, 1.0, 1.0);   // the hinges
            }
            case WIZARDS_HAT -> {
                k.box(NAVY, -6.2, -8.5, -6.2, 12.4, 0.5, 12.4);            // the wide brim
                k.box(NAVY, 0, 6, -4.2, -11.5, -4.2, 8.4, 3.0, 8.4);       // the cone, bending back as it rises
                k.box(NAVY, 0, 10, -3.2, -14.2, -2.8, 6.4, 2.8, 6.4);
                k.box(NAVY, 20, 0, -2.2, -16.6, -1.4, 4.4, 2.5, 4.4);
                k.box(NAVY, 20, 8, -1.3, -18.6, 0.0, 2.6, 2.1, 2.6);
                k.box(NAVY, 24, 12, -0.6, -20.0, 1.4, 1.2, 1.5, 1.2);
                k.box(GOLD, -4.3, -9.3, -4.3, 8.6, 0.8, 8.6);              // the gold band
                k.box(GOLD, -2.2, -12.4, -4.35, 1.0, 1.0, 0.2).box(GOLD, 1.4, -10.9, -4.35, 0.7, 0.7, 0.2);   // stars
                k.box(GOLD, 0.2, -15.2, -2.95, 0.8, 0.8, 0.2).box(GOLD, -2.5, -12.0, 1.0, 0.8, 0.8, 0.2);
            }
            case FARMERS_HAT -> {
                k.box(CANVAS, -7.0, -8.5, -7.0, 14.0, 0.5, 14.0);          // the wide straw brim
                k.box(CANVAS, 0, 16, -4.0, -11.2, -4.0, 8.0, 2.8, 8.0);    // the crown
                k.box(RED, -4.05, -9.0, -4.05, 8.1, 0.6, 8.1);             // the red band
                k.line(GOLD, 3.9, -9.2, -1.5, 5.6, -13.4, 0.5, 0.35);      // an ear of wheat tucked in the band
                k.box(GOLD, 5.2, -14.6, 0.1, 0.8, 1.6, 0.8);
            }
            case FOUNDERS_HAT -> {
                k.box(CANVAS, -6.2, -8.6, -6.2, 12.4, 0.5, 12.4);          // the flat, stiff straw brim
                k.box(CANVAS, 0, 16, -4.3, -11.6, -4.3, 8.6, 3.0, 8.6);    // the crown, flat on top
                k.box(NAVY, -4.4, -10.0, -4.4, 8.8, 1.4, 8.8);             // the navy band
                k.box(RED, -4.45, -9.55, -4.45, 8.9, 0.4, 8.9);            // its red stripe
                k.box(GOLD, -2.6, -10.2, -4.65, 1.4, 1.4, 0.3);            // the gold town pin on the front
            }
            case FOUNDERS_SPECTACLES -> {
                for (int side = -1; side <= 1; side += 2) {
                    double cx = side * 2.0;
                    k.box(GOLD, cx - 1.5, -4.9, -4.45, 3.0, 0.4, 0.25);           // each rim: top, bottom, sides
                    k.box(GOLD, cx - 1.5, -2.5, -4.45, 3.0, 0.4, 0.25);
                    k.box(GOLD, cx - 1.5, -4.9, -4.45, 0.4, 2.8, 0.25);
                    k.box(GOLD, cx + 1.1, -4.9, -4.45, 0.4, 2.8, 0.25);
                    k.box(GOLD, side < 0 ? -4.35 : 4.05, -4.6, -4.4, 0.3, 0.3, 5.0);   // an arm back to the ear
                }
                k.box(GOLD, -0.5, -4.3, -4.45, 1.0, 0.3, 0.25);                  // the bridge
            }
            case PHOENIX_HEADWRAP -> {
                // dusty khaki cloth wound round and round the head, a fold slanting across the front, a brass key-pin
                // holding it, and the loose end hanging down the back
                k.box(MOSS, -4.6, -9.2, -4.6, 9.2, 2.6, 9.2);                // the first turns, over the brow
                k.box(MOSS, 0, 12, -4.4, -10.6, -4.5, 8.8, 1.6, 9.0);       // the next, a little higher
                k.box(MOSS, 36, 12, -3.4, -11.9, -3.6, 6.8, 1.4, 7.0);      // the top, wound tight
                k.line(OLDWOOD, -4.4, -7.0, -4.75, 3.6, -11.0, -4.65, 1.1);   // a fold slanting across the front
                k.line(OLDWOOD, 4.75, -7.2, -3.8, 4.75, -10.6, 3.6, 0.9);     // and round the side
                k.box(OLDWOOD, 0, 20, -4.65, -7.2, -4.65, 9.3, 0.5, 9.3);    // the bottom edge
                k.box(BRASS, -0.9, -10.0, -4.95, 1.8, 1.8, 0.4);             // the brass key-pin
                k.box(MOSS, 0, 24, 0.6, -8.8, 4.5, 2.6, 7.4, 0.6);          // the loose end down the back
                k.box(OLDWOOD, 8, 24, 0.6, -1.6, 4.5, 2.6, 0.6, 0.6);
            }
            case TRAVELERS_PIPE -> {
                // from the corner of the mouth, the stem dipping forward, the bowl rising at the end
                k.line(WOOD, 1.4, -1.5, -4.1, 2.9, -0.9, -8.4, 0.85);
                k.box(DARKWOOD, 2.0, -3.6, -9.6, 2.2, 2.9, 2.2);
                k.box(FIRE, 2.3, -3.75, -9.3, 1.6, 0.3, 1.6);
            }
            case GHOST_SHEET -> {
                k.box(WHITE, 0, 10, -8.4, 0.4, -3.6, 16.8, 10.0, 7.2);       // hanging off the shoulders, over the arms
                k.box(WHITE, 0, 0, -7.6, 0.0, -3.0, 15.2, 0.6, 6.0);
                double[] hem = {2.0, 1.2, 2.6, 1.4, 2.2, 1.0, 2.4};          // the ragged hem
                for (int i = 0; i < hem.length; i++) {
                    k.box(WHITE, i * 4, 20, -8.4 + i * 2.4, 10.4, -3.6, 2.4, hem[i], 0.8);
                    k.box(WHITE, i * 4, 24, -8.4 + i * 2.4, 10.4, 2.8, 2.4, hem[hem.length - 1 - i], 0.8);
                }
            }
            case GHOST_HOOD -> {
                // in the head's space: snug over the head (and the hat layer), so it turns and nods with it
                k.box(WHITE, -4.7, -9.0, -4.7, 9.4, 1.0, 9.4);              // over the top of the head
                k.box(WHITE, 20, 0, -5.0, -8.0, -5.0, 10.0, 8.8, 10.0);       // round the head, down over the neck
                k.box(BLACK, -2.9, -5.6, -5.15, 1.8, 2.2, 0.2).box(BLACK, 1.1, -5.6, -5.15, 1.8, 2.2, 0.2);   // the eye holes
                k.box(BLACK, -1.0, -2.6, -5.1, 2.0, 1.2, 0.15);                                             // a little "oh" mouth
            }
            case CRAB_EYES -> {
                // a sandy shell band round the head, two stalks rising off the top, leaning out, and a glowing ember
                // eye on each with a black slit of a pupil facing front
                k.box(BRASS, -4.4, -8.7, -4.4, 8.8, 1.2, 8.8);
                k.box(BRASS, 0, 20, -2.6, -9.3, -3.0, 5.2, 0.7, 4.0);
                for (int side = -1; side <= 1; side += 2) {
                    k.line(BRASS, side * 1.8, -9.0, -1.6, side * 3.0, -15.2, -2.4, 1.1);
                    k.box(FIRE, side * 3.0 - 1.4, -17.6, -3.8, 2.8, 2.8, 2.8);
                    k.box(BLACK, side * 3.0 - 0.3, -17.2, -3.9, 0.6, 2.0, 0.15);
                }
            }
            case HEADPHONES -> {
                // a glossy black band over the top of the head, down each side to a big padded ear cup; a gold ring
                // round each cup (they're luxury), soft leather cushions against the ears
                k.box(BLACK, -4.6, -9.1, -1.0, 9.2, 0.8, 2.0);            // the band over the top
                k.box(LEATHER, -3.4, -8.4, -0.8, 6.8, 0.25, 1.6);          // its padding underneath
                for (int side = -1; side <= 1; side += 2) {
                    double out = side < 0 ? -5.4 : 4.6;
                    k.box(BLACK, side < 0 ? -5.4 : 4.6, -8.9, -0.7, 0.8, 3.6, 1.4);   // the arm down to the cup
                    k.box(BLACK, side < 0 ? -6.0 : 4.6, -5.8, -2.2, 1.4, 4.6, 4.4);   // the ear cup
                    k.box(GOLD, side < 0 ? -6.1 : 5.9, -5.0, -1.4, 0.2, 3.0, 2.8);     // its gold ring
                    k.box(LEATHER, side < 0 ? -4.6 : 4.2, -5.5, -1.9, 0.4, 4.0, 3.8);  // the cushion on the ear
                    k.box(STEEL, out + (side < 0 ? 0.1 : 0.2), -9.3, -0.4, 0.5, 0.5, 0.8); // the slider joint
                }
            }
        }
        k.done();
        return LayerDefinition.create(mesh, 256, 256);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible) return;
        for (Kind kind : KINDS) {
            if (!state.headEquipment.is(kind.item.get())) continue;
            BloodDecorModels.Base model = this.models.get(kind);
            if (model == null) return;
            poseStack.pushPose();
            (kind == Kind.GHOST_SHEET ? this.getParentModel().body : this.getParentModel().head).translateAndRotate(poseStack);
            collector.submitModel(model, STILL, poseStack, TEXTURE, kind == Kind.CRAB_EYES ? 0xF000F0 : lightCoords,
                OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
            BloodDecorModels.Base hood = kind == Kind.GHOST_SHEET ? this.models.get(Kind.GHOST_HOOD) : null;
            if (hood != null) {
                poseStack.pushPose();
                this.getParentModel().head.translateAndRotate(poseStack);
                collector.submitModel(hood, STILL, poseStack, TEXTURE, lightCoords,
                    OverlayTexture.NO_OVERLAY, state.outlineColor);
                poseStack.popPose();
            }
            return;
        }
    }
}
