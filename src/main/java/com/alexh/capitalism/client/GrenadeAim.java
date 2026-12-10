package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.cases.CrateRecipes;
import com.alexh.capitalism.cases.Grenade;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

// While you hold a Grenade ready to throw (right-click held: CrateRecipes.GrenadeItem): a dotted arc of where it'll fly,
// worked out the way the thrown Grenade moves (its speed and the lift of the throw, its drag and gravity), ending in a
// ring where it first hits. The dots go from white to red as the fuse cooks down. Only you see it.
@EventBusSubscriber(modid = Capitalism.MODID, value = Dist.CLIENT)
public final class GrenadeAim {

    // a thrown thing's drag and gravity each tick (ThrowableItemProjectile)
    private static final double DRAG = 0.99, GRAVITY = 0.03;
    private static final int STEPS = 120;

    private GrenadeAim() {
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null || !player.isUsingItem() || !(player.getUseItem().getItem() instanceof CrateRecipes.GrenadeItem)) return;
        int left = CrateRecipes.GrenadeItem.fuseAfter(CrateRecipes.GrenadeItem.cooked(player.getUseItemRemainingTicks()));
        float hot = 1.0F - (left - CrateRecipes.GrenadeItem.MIN_FUSE) / (float) (Grenade.FUSE_TICKS - CrateRecipes.GrenadeItem.MIN_FUSE);
        int color = lerp(0xFFFFFF, 0xFF3020, hot);
        DustParticleOptions dot = new DustParticleOptions(color, 0.55F);
        DustParticleOptions ring = new DustParticleOptions(lerp(0xFFD040, 0xFF3020, hot), 0.9F);

        // where it starts and how it's thrown (Projectile.shootFromRotation, no spread, plus how you're moving)
        float xRot = player.getXRot(), yRot = player.getYRot();
        double rx = Math.toRadians(xRot), ry = Math.toRadians(yRot), rl = Math.toRadians(xRot + CrateRecipes.GrenadeItem.PITCH_UP);
        Vec3 dir = new Vec3(-Math.sin(ry) * Math.cos(rx), -Math.sin(rl), Math.cos(ry) * Math.cos(rx)).normalize();
        Vec3 move = player.getKnownMovement();
        Vec3 v = dir.scale(CrateRecipes.GrenadeItem.SPEED).add(move.x, player.onGround() ? 0.0 : move.y, move.z);
        Vec3 p = new Vec3(player.getX(), player.getEyeY() - 0.1, player.getZ());
        int phase = (int) (mc.level.getGameTime() % 3);
        for (int i = 0; i < STEPS; i++) {
            Vec3 next = p.add(v);
            var hit = mc.level.clip(new ClipContext(p, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (hit.getType() != HitResult.Type.MISS) {
                Vec3 at = hit.getLocation();
                for (int k = 0; k < 16; k++) {
                    double a = k * Math.PI * 2 / 16;
                    mc.level.addParticle(ring, at.x + Math.cos(a) * 0.6, at.y + 0.05, at.z + Math.sin(a) * 0.6, 0, 0, 0);
                }
                mc.level.addParticle(ring, at.x, at.y + 0.05, at.z, 0, 0, 0);
                return;
            }
            // a dot every few steps (skipping the first, right in your face), drifting along so the arc looks alive
            if (i > 1 && i % 3 == phase) mc.level.addParticle(dot, next.x, next.y, next.z, 0, 0, 0);
            p = next;
            v = v.scale(DRAG).add(0.0, -GRAVITY, 0.0);
        }
    }

    private static int lerp(int a, int b, float t) {
        t = Math.max(0.0F, Math.min(1.0F, t));
        int r = (int) ((a >> 16 & 0xFF) + ((b >> 16 & 0xFF) - (a >> 16 & 0xFF)) * t);
        int g = (int) ((a >> 8 & 0xFF) + ((b >> 8 & 0xFF) - (a >> 8 & 0xFF)) * t);
        int bl = (int) ((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return r << 16 | g << 8 | bl;
    }
}
