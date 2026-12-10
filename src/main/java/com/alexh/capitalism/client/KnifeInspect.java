package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.cases.Knives;
import com.alexh.capitalism.core.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import org.jspecify.annotations.Nullable;

// The knives in first person (cases/Knives), on the client: held IN YOUR HAND. The game draws no arm when you hold an
// item; for a knife, mixin/FirstPersonHandsMixin hands the drawing over to render() here: your arm, posed exactly as
// the game poses an empty hand, and the knife in your fist (where third person puts a held item), so every move is
// the hand's: the arm moves (a lift, a slash, a stab), the wrist turns, the knife spins round a finger.
//  - LEFT click: a slash, the arm swept right to left with a roll of the wrist
//  - RIGHT click: the heavy stab (STAB_MS): wound back, driven forward, pulled back
//  - F: INSPECT (the server refuses the hand swap). Two for each knife, the RARE one 1 time in RARE_ODDS:
//      Karambit, regular: lifted and turned to you; flicked round the finger by its ring (it whips round, a touch
//        past); the wrist rolls to show the other face and holds it there; rolled back as it spins back; a flurry of
//        reverse spins; caught in the grip.
//      Karambit, RARE (different from the first moment): a dip, and it's flicked up out of the hand tumbling end over
//        end; caught by the ring into a corkscrew (spun as the wrist rolls right round); the palm turns up and it spins
//        flat on it; flicked back into the grip with a slash.
//      Butterfly Knife, regular: a flick of the wrist with each handle as it shuts; tossed, twirling round its pins;
//        caught; flicked open handle by handle; the blade turned to the light.
//      Butterfly Knife, RARE (different from the first moment): a dip, thrown up snapping shut, tumbling high; caught
//        as it flicks open; three lightning flips; the hand rolls right round with it.
//    Each is keyframes (KARAMBIT_REGULAR...), flowing between them on a smooth curve (sample).
//    The butterfly's handles follow FRAMES (its item model picks one of 68 frames by "capitalism:knife_inspect":
//    Progress below; the frames themselves: tools/make_weapon_skins.ps1 Flip, the same timeline as REGULAR here).
//    Attacking, switching items or a screen opening stops an inspect; F again starts a new one.
@EventBusSubscriber(modid = Capitalism.MODID, value = Dist.CLIENT)
public final class KnifeInspect {

    public static final long KARAMBIT_MS = 3000;
    public static final long KARAMBIT_RARE_MS = 3400;
    public static final long BUTTERFLY_MS = 1870;   // (1.5 times quicker than it was)
    public static final long BUTTERFLY_RARE_MS = 3400;
    public static final int RARE_ODDS = 10;
    public static final long STAB_MS = 480;

    private static @Nullable Item inspecting;
    private static boolean rare;
    private static long start;
    // (photos) a fixed point in an inspect, 0..1
    public static @Nullable Float debugProgress;
    public static @Nullable Item debugItem;
    public static boolean debugRare;

    private KnifeInspect() {
    }

    public static void start(Item knife) {
        inspecting = knife;
        rare = Minecraft.getInstance().player != null && Minecraft.getInstance().player.getRandom().nextInt(RARE_ODDS) == 0;
        start = System.currentTimeMillis();
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ARMOR_EQUIP_CHAIN.value(), 1.6F, 0.4F));
    }

    public static void stop() {
        inspecting = null;
    }

    static boolean butterfly(Item knife) {
        return knife == ModItems.BUTTERFLY_KNIFE.get();
    }

    private static long duration(Item knife, boolean isRare) {
        if (butterfly(knife)) return isRare ? BUTTERFLY_RARE_MS : BUTTERFLY_MS;
        return isRare ? KARAMBIT_RARE_MS : KARAMBIT_MS;
    }

    static boolean rareNow() {
        return debugProgress != null ? debugRare : rare;
    }

    // how far into the inspect of this knife (0..1), or -1 if it isn't being inspected
    public static float progress(Item knife) {
        if (debugProgress != null) return knife == debugItem ? debugProgress : -1.0F;
        if (inspecting != knife) return -1.0F;
        float p = (System.currentTimeMillis() - start) / (float) duration(knife, rare);
        if (p >= 1.0F) {
            inspecting = null;
            return -1.0F;
        }
        return p;
    }

    // the butterfly's handles: where in its flip timeline (the frames': shut 0.02-0.22, open again 0.55-0.73) it is now
    static float frames(Item knife) {
        float p = progress(knife);
        if (p < 0.0F) return 0.0F;
        if (!rareNow()) return p;
        // rare: snapped shut as it's thrown, shut in the air, flicked open as it's caught, then three lightning flips
        if (p < 0.10F) return p / 0.10F * 0.22F;
        if (p < 0.38F) return 0.3F;
        if (p < 0.46F) return 0.55F + (p - 0.38F) / 0.08F * 0.18F;
        if (p < 0.76F) return ((p - 0.46F) % 0.10F) / 0.10F * 0.73F;
        return 0.8F;
    }

    // ── the inspects, as keyframes: {t, arm x y z, arm turn x y z, wrist x y z, spin (round the finger ring / the
    // butterfly's pins), tumble (end over end), flat (round the grip, lying flat), toss (up out of the hand)} ──
    // Between keyframes the motion flows on a smooth curve (Catmull-Rom), so it never stops dead at a key. Arm moves
    // are in blocks, turns in degrees; every turn ends on a whole number of turns so it lands back in the hand.
    static final float[][] KARAMBIT_REGULAR = {
        {0.00F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
        {0.10F, -0.20F, 0.10F, 0.02F, 0, 12, 0, -25, 0, 10, 0, 0, 0, 0},           // lifted, turned to you
        {0.18F, -0.20F, 0.11F, 0.02F, 0, 12, 0, -30, -10, 15, 120, 0, 0, 0},       // a flick of the finger...
        {0.26F, -0.21F, 0.12F, 0.02F, 0, 12, 0, -30, -20, 10, 400, 0, 0, 0},       // ...it whips round, a touch past
        {0.34F, -0.20F, 0.11F, 0.02F, 0, 14, 0, -25, 160, -5, 360, 0, 0, 0},       // the wrist rolls: the other face
        {0.44F, -0.20F, 0.10F, 0.02F, 0, 14, 0, -25, 170, 0, 360, 0, 0, 0},        // held there, admired
        {0.52F, -0.18F, 0.12F, 0F, 0, 10, 0, -40, 40, 5, 120, 0, 0, 0},           // rolled back, spinning back
        {0.60F, -0.18F, 0.12F, 0F, 0, 10, 0, -45, 20, 0, -360, 0, 0, 0},
        {0.68F, -0.20F, 0.14F, 0.02F, 0, 12, 5, -20, 0, 25, -720, 0, 0, 0},        // a flurry of reverse spins
        {0.76F, -0.20F, 0.12F, 0.02F, 0, 12, 0, -15, -30, 10, -1080, 0, 0, 0},
        {0.86F, -0.12F, 0.06F, 0F, 0, 8, 0, -10, -10, 0, -1080, 0, 0, 0},          // caught in the grip
        {1.00F, 0, 0, 0, 0, 0, 0, 0, 0, 0, -1080, 0, 0, 0}};

    static final float[][] KARAMBIT_RARE = {
        {0.00F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
        {0.06F, 0.02F, -0.06F, 0.02F, 12, 0, 0, 25, 0, 0, 0, 0, 0, 0},             // a dip...
        {0.13F, -0.10F, 0.18F, -0.02F, -10, 6, 0, -20, 0, 0, 0, 0, 0, 0.05F},      // ...and it's flicked up
        {0.22F, -0.12F, 0.24F, 0F, -12, 6, 0, -25, 0, 0, 0, 270, 0, 0.45F},        // tumbling end over end
        {0.31F, -0.12F, 0.20F, 0F, -8, 6, 0, -20, 0, 0, 0, 630, 0, 0.30F},
        {0.38F, -0.14F, 0.14F, 0F, 0, 8, 0, -25, 0, 0, 0, 720, 0, 0},              // caught by the ring
        {0.48F, -0.16F, 0.14F, 0F, 0, 8, 0, -25, 120, 0, 540, 720, 0, 0},          // a corkscrew: spun as the wrist rolls
        {0.58F, -0.16F, 0.14F, 0F, 0, 8, 0, -25, 360, 0, 1080, 720, 0, 0},
        {0.66F, -0.18F, 0.10F, 0F, 0, 10, -10, -10, 360, 150, 1080, 720, 0, 0},    // the palm turns up
        {0.76F, -0.18F, 0.10F, 0F, 0, 10, -10, -10, 360, 150, 1080, 720, 360, 0},  // it spins flat on the palm
        {0.84F, -0.10F, 0.08F, -0.06F, 0, -18, 0, -30, 360, 0, 1080, 720, 360, 0}, // flicked back with a slash
        {0.92F, -0.04F, 0.02F, 0F, 0, -6, 0, -5, 360, 0, 1080, 720, 360, 0},
        {1.00F, 0, 0, 0, 0, 0, 0, 0, 360, 0, 1080, 720, 360, 0}};

    // the butterfly's regular: every handle swing whipped by the wrist (the handles: tools/make_weapon_skins.ps1 Flip,
    // B shuts 0.02-0.12, A 0.12-0.22, B opens 0.55-0.64, A 0.64-0.73); shut, it ROLLS one smooth whole turn round its
    // own length (the wrist's turn, evenly spaced keys so it never hitches), then flicks open the same way and the
    // blade's turned to the light
    static final float[][] BUTTERFLY_REGULAR = {
        {0.00F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
        {0.04F, -0.14F, 0.07F, 0F, 0, 8, 0, -18, 0, 10, 0, 0, 0, 0},               // up and turned to you
        {0.09F, -0.18F, 0.09F, 0F, 0, 10, 0, -22, 0, 34, 0, 0, 0, 0},              // B swings shut: the wrist whips one way...
        {0.13F, -0.19F, 0.10F, 0F, 0, 12, 0, -24, 0, -8, 0, 0, 0, 0},
        {0.18F, -0.20F, 0.10F, 0F, 0, 12, 0, -25, 0, -36, 0, 0, 0, 0},             // ...A swings shut: and back
        {0.24F, -0.20F, 0.11F, 0F, 0, 12, 0, -25, 0, 0, 0, 0, 0, 0},               // shut
        {0.30F, -0.20F, 0.12F, 0F, 0, 12, 0, -25, 50, 0, 0, 0, 0, 0},              // the roll: easing in...
        {0.36F, -0.20F, 0.12F, 0F, 0, 12, 0, -25, 140, 0, 0, 0, 0, 0},
        {0.42F, -0.20F, 0.12F, 0F, 0, 12, 0, -25, 230, 0, 0, 0, 0, 0},
        {0.48F, -0.20F, 0.11F, 0F, 0, 12, 0, -25, 315, 0, 0, 0, 0, 0},
        {0.53F, -0.20F, 0.10F, 0F, 0, 12, 0, -25, 360, 0, 0, 0, 0, 0},             // ...and easing out, a whole turn
        {0.59F, -0.20F, 0.10F, 0F, 0, 12, 0, -25, 360, 34, 0, 0, 0, 0},            // B flicks open: whip...
        {0.64F, -0.20F, 0.10F, 0F, 0, 12, 0, -25, 360, -6, 0, 0, 0, 0},
        {0.68F, -0.20F, 0.10F, 0F, 0, 12, 0, -25, 360, -36, 0, 0, 0, 0},           // ...A flicks open: and back
        {0.74F, -0.20F, 0.10F, 0F, 0, 12, 0, -25, 360, 6, 0, 0, 0, 0},
        {0.82F, -0.18F, 0.10F, 0F, 0, 10, 0, -20, 300, 0, 0, 0, 0, 0},             // the blade to the light
        {0.88F, -0.16F, 0.09F, 0F, 0, 8, 0, -18, 285, 0, 0, 0, 0, 0},
        {0.95F, -0.05F, 0.02F, 0F, 0, 2, 0, -4, 345, 0, 0, 0, 0, 0},
        {1.00F, 0, 0, 0, 0, 0, 0, 0, 360, 0, 0, 0, 0, 0}};

    static final float[][] BUTTERFLY_RARE = {
        {0.00F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
        {0.04F, 0.02F, -0.05F, 0F, 10, 0, 0, 20, 0, 0, 0, 0, 0, 0},                // a dip...
        {0.10F, -0.12F, 0.20F, 0F, -10, 8, 0, -25, 0, 0, 0, 0, 0, 0.08F},          // ...thrown up, snapping shut
        {0.20F, -0.14F, 0.24F, 0F, -12, 8, 0, -25, 0, 0, 0, 300, 0, 0.50F},        // tumbling high
        {0.30F, -0.14F, 0.22F, 0F, -10, 8, 0, -25, 0, 0, 0, 600, 0, 0.42F},
        {0.38F, -0.16F, 0.16F, 0F, 0, 10, 0, -25, 0, 0, 0, 720, 0, 0.05F},         // caught as it flicks open
        {0.46F, -0.18F, 0.12F, 0F, 0, 12, 0, -25, 0, 0, 0, 720, 0, 0},
        {0.51F, -0.18F, 0.12F, 0F, 0, 12, 0, -25, 0, 30, 0, 720, 0, 0},            // three lightning flips
        {0.56F, -0.18F, 0.12F, 0F, 0, 12, 0, -25, 0, -30, 0, 720, 0, 0},
        {0.61F, -0.18F, 0.12F, 0F, 0, 12, 0, -25, 0, 30, 0, 720, 0, 0},
        {0.66F, -0.18F, 0.12F, 0F, 0, 12, 0, -25, 0, -30, 0, 720, 0, 0},
        {0.71F, -0.18F, 0.12F, 0F, 0, 12, 0, -25, 0, 30, 0, 720, 0, 0},
        {0.76F, -0.18F, 0.12F, 0F, 0, 12, 0, -25, 0, 0, 0, 720, 0, 0},
        {0.84F, -0.18F, 0.12F, 0F, 0, 12, 0, -20, 180, 0, 0, 720, 0, 0},           // the hand rolls right round
        {0.92F, -0.08F, 0.05F, 0F, 0, 6, 0, -10, 330, 0, 0, 720, 0, 0},
        {1.00F, 0, 0, 0, 0, 0, 0, 0, 360, 0, 0, 720, 0, 0}};

    // the keyframes for this knife's inspect now
    static float[][] keys(Item knife) {
        if (butterfly(knife)) return rareNow() ? BUTTERFLY_RARE : BUTTERFLY_REGULAR;
        return rareNow() ? KARAMBIT_RARE : KARAMBIT_REGULAR;
    }

    // where every channel is at p (0..1), on a Catmull-Rom curve through the keyframes
    static float[] sample(float[][] k, float p) {
        int n = k.length;
        float[] out = new float[k[0].length];
        if (p <= k[0][0]) {
            System.arraycopy(k[0], 0, out, 0, out.length);
            return out;
        }
        if (p >= k[n - 1][0]) {
            System.arraycopy(k[n - 1], 0, out, 0, out.length);
            return out;
        }
        int i = 0;
        while (i < n - 2 && p >= k[i + 1][0]) i++;
        float[] p0 = k[Math.max(0, i - 1)], p1 = k[i], p2 = k[i + 1], p3 = k[Math.min(n - 1, i + 2)];
        float u = (p - p1[0]) / (p2[0] - p1[0]);
        float u2 = u * u, u3 = u2 * u;
        for (int c = 1; c < out.length; c++) {
            out[c] = 0.5F * (2 * p1[c] + (-p0[c] + p2[c]) * u + (2 * p0[c] - 5 * p1[c] + 4 * p2[c] - p3[c]) * u2
                + (-p0[c] + 3 * p1[c] - 3 * p2[c] + p3[c]) * u3);
        }
        return out;
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        ItemStack held = mc.player.getMainHandItem();
        boolean knife = Knives.isKnife(held) && mc.gui.screen() == null;
        if (!knife || (inspecting != null && held.getItem() != inspecting) || mc.player.isSwinging()) stop();
        if (!knife) return;
        // F: inspect (before the game sees the key, so it never asks to swap)
        while (mc.options.keySwapOffhand.consumeClick()) start(held.getItem());
    }

    // ── easing ──

    static float clamp01(float v) {
        return Mth.clamp(v, 0.0F, 1.0F);
    }

    static float ease(float v) {
        v = clamp01(v);
        return v * v * (3.0F - 2.0F * v);
    }

    // over [a, b]: 0 before, eased to 1 after
    static float span(float p, float a, float b) {
        return ease((p - a) / (b - a));
    }

    // a smooth bump 0 -> 1 -> 0 over [a, b]
    static float bump(float p, float a, float b) {
        if (p <= a || p >= b) return 0.0F;
        return Mth.sin((float) Math.PI * ease((p - a) / (b - a)));
    }

    // a whip-quick start that glides to a stop, a touch past and back
    static float flick(float p, float a, float b) {
        float v = clamp01((p - a) / (b - a));
        float c = 1.70158F * 1.15F;
        float t = v - 1.0F;
        return 1.0F + (c + 1.0F) * t * t * t + c * t * t;
    }

    // ── the heavy stab ──

    static float stab() {
        float h = (System.currentTimeMillis() - Knives.lastHeavyMs) / (float) STAB_MS;
        return h >= 0.0F && h < 1.0F ? h : -1.0F;
    }

    // ── where things are (in the knife model's own space, its middle at 0: the model's 32x32 picture spans -0.5..0.5) ──
    // the point the fist closes round, and the karambit's finger ring
    static final float[] KARAMBIT_GRIP = {-0.19F, -0.19F, 0.0F};
    static final float[] KARAMBIT_RING = {-0.34F, -0.34F, 0.0F};
    static final float[] BUTTERFLY_GRIP = {-0.225F, -0.225F, 0.0F};
    // how the knife sits in the fist (degrees round x, y, z)
    static final float[] GRIP = {-90.0F, 40.0F, 45.0F};
    public static float @Nullable [] DEBUG_GRIP;
    // how big the knife is in the hand
    static final float SIZE = 0.8F;

    // ── the arm: posed as the game poses an empty hand, after our arm move (lift / slash / stab / toss) ──

    static void armMove(PoseStack pose, int side, ItemStack stack, float swing) {
        float p = progress(stack.getItem());
        if (p >= 0.0F) {
            float[] k = sample(keys(stack.getItem()), p);
            pose.translate(side * k[1], k[2], k[3]);
            pose.rotateDegrees(Axis.XP, k[4]);
            pose.rotateDegrees(Axis.YP, side * k[5]);
            pose.rotateDegrees(Axis.ZP, side * k[6]);
            return;
        }
        float h = stab();
        if (h >= 0.0F) {
            float back = span(h, 0.0F, 0.25F) * (1.0F - span(h, 0.25F, 0.42F));
            float out = span(h, 0.25F, 0.42F) * (1.0F - span(h, 0.5F, 1.0F));
            pose.translate(-side * 0.12F * out, -0.04F * back + 0.05F * out, 0.12F * back - 0.4F * out);
            return;
        }
        if (swing > 0.0F) {
            float k = Mth.sin((float) Math.PI * swing);
            pose.translate(-side * 0.32F * ease(swing) * k, 0.05F * k, -0.12F * k);
            pose.rotateDegrees(Axis.ZP, side * -14.0F * k);
        }
    }

    // the game's own empty-hand pose (FirstPersonHandsAndItemsRenderer.renderPlayerArm, at rest)
    static void armPose(PoseStack pose, int side, float equip) {
        pose.translate(side * 0.64F, -0.6F + equip * -0.6F, -0.72F);
        pose.rotateDegrees(Axis.YP, side * 45.0F);
        pose.translate(side * -1.0F, 3.6F, 3.5F);
        pose.rotateDegrees(Axis.ZP, side * 120.0F);
        pose.rotateDegrees(Axis.XP, 200.0F);
        pose.rotateDegrees(Axis.YP, side * -135.0F);
        pose.translate(side * 5.6F, 0.0F, 0.0F);
    }

    // from the arm to the middle of the fist (the arm model part: its pivot, its slight tilt, then down to the hand)
    static void toFist(PoseStack pose, int side) {
        pose.translate(-side * 5.0F / 16.0F, 2.0F / 16.0F, 0.0F);
        pose.rotate(Axis.ZP, side * 0.1F);
        pose.translate(-side * 1.0F / 16.0F, 10.0F / 16.0F, 0.0F);
    }

    // Draws your arm and the knife in it (instead of the game's held item). `hand` draws the arm as posed.
    public static void render(PoseStack pose, SubmitNodeCollector collector, int light, HumanoidArm arm, ItemStack stack, float equip, float swing, Runnable hand) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        Item knife = stack.getItem();
        float p = progress(knife);
        // the arm
        pose.pushPose();
        armMove(pose, side, stack, swing);
        armPose(pose, side, equip);
        hand.run();
        pose.popPose();
        // the knife, in the fist
        pose.pushPose();
        if (p >= 0.0F) toss(pose, knife, p);
        armMove(pose, side, stack, swing);
        armPose(pose, side, equip);
        toFist(pose, side);
        wrist(pose, side, stack, p, swing);
        // held: the blade out of the fist, pointing ahead, its flat facing sideways (DEBUG_GRIP: photos trying angles)
        float[] g = DEBUG_GRIP != null ? DEBUG_GRIP : GRIP;
        pose.rotateDegrees(Axis.XP, g[0]);
        pose.rotateDegrees(Axis.YP, side * g[1]);
        pose.rotateDegrees(Axis.ZP, g[2]);
        pose.scale(SIZE, SIZE, SIZE);
        float[] grip = butterfly(knife) ? BUTTERFLY_GRIP : KARAMBIT_GRIP;
        pose.translate(-grip[0], -grip[1], -grip[2]);
        if (p >= 0.0F) spin(pose, knife, p, side);
        Minecraft mc = Minecraft.getInstance();
        ItemStackRenderState state = new ItemStackRenderState();
        mc.getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.NONE, mc.level, mc.player, 0);
        state.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    // the wrist (round the fist): the slash's roll, the stab's tilt, and the inspects' turns
    static void wrist(PoseStack pose, int side, ItemStack stack, float p, float swing) {
        Item knife = stack.getItem();
        if (p >= 0.0F) {
            float[] k = sample(keys(knife), p);
            pose.rotateDegrees(Axis.XP, k[7]);
            pose.rotateDegrees(Axis.YP, side * k[8]);
            pose.rotateDegrees(Axis.ZP, side * k[9]);
            return;
        }
        float h = stab();
        if (h >= 0.0F) {
            float back = span(h, 0.0F, 0.25F) * (1.0F - span(h, 0.25F, 0.42F));
            pose.rotateDegrees(Axis.XP, 30.0F * back);
            return;
        }
        if (swing > 0.0F) {
            float k = Mth.sin((float) Math.PI * swing);
            pose.rotateDegrees(Axis.YP, side * -55.0F * k);                  // the slash's roll
            pose.rotateDegrees(Axis.XP, -20.0F * k);
        }
    }

    // the knife leaving the hand (rare inspects): up into the air and back, in front of you
    static void toss(PoseStack pose, Item knife, float p) {
        float up = sample(keys(knife), p)[13];
        pose.translate(0.0F, up, -0.15F * up);
    }

    // the butterfly's pins (it twirls round them)
    static final float[] BUTTERFLY_PIN = {-0.08F, -0.08F, 0.0F};

    // the knife turning in the hand: spun round the karambit's ring (or the butterfly's pins), tumbling end over end
    // and spinning flat, both round the grip
    static void spin(PoseStack pose, Item knife, float p, int side) {
        float[] k = sample(keys(knife), p);
        float[] r = butterfly(knife) ? BUTTERFLY_PIN : KARAMBIT_RING;
        float[] g = butterfly(knife) ? BUTTERFLY_GRIP : KARAMBIT_GRIP;
        pose.translate(g[0], g[1], g[2]);
        pose.rotateDegrees(Axis.XP, k[11]);
        pose.rotateDegrees(Axis.YP, k[12]);
        pose.translate(-g[0], -g[1], -g[2]);
        pose.translate(r[0], r[1], r[2]);
        pose.rotateDegrees(Axis.ZP, -side * k[10]);
        pose.translate(-r[0], -r[1], -r[2]);
    }

    // knives no longer use the game's held-item transform (render() draws them), kept for anything else that asks
    public static final IClientItemExtensions HAND = new IClientItemExtensions() {
    };

    // "capitalism:knife_inspect" (an item model range property): where the butterfly's handles are (0 when not
    // inspecting): the frames follow it
    public record Progress() implements RangeSelectItemModelProperty {
        public static final MapCodec<Progress> MAP_CODEC = MapCodec.unit(new Progress());

        @Override
        public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
            Minecraft mc = Minecraft.getInstance();
            if (owner == null || owner.asLivingEntity() != mc.player) return 0.0F;
            return frames(stack.getItem());
        }

        @Override
        public MapCodec<Progress> type() {
            return MAP_CODEC;
        }
    }
}
