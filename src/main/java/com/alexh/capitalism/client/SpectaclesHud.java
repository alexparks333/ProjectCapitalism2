package com.alexh.capitalism.client;

import com.alexh.capitalism.core.ModItems;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

// The Ol' Mayor's Founder's Spectacles (OlMayor.md), worn in the head slot: under the crosshair, the name and health
// (hearts, and armour if it has any) of whatever living thing you're looking at, up to RANGE blocks away, as long as
// nothing solid is in between.
public final class SpectaclesHud {

    public static final double RANGE = 32.0;
    // what was under the crosshair at the last trace, and when (the player's tick)
    private static @Nullable LivingEntity looked;
    private static int lookedTick = -1;
    private static @Nullable Object lookedLevel;

    private SpectaclesHud() {
    }

    // what you're looking at (living, not hidden behind a block), or null
    public static @Nullable LivingEntity lookingAt(Minecraft mc, float partialTicks) {
        Entity viewer = mc.getCameraEntity();
        if (viewer == null || mc.level == null) return null;
        Vec3 eye = viewer.getEyePosition(partialTicks);
        Vec3 look = viewer.getViewVector(partialTicks);
        Vec3 far = eye.add(look.scale(RANGE));
        HitResult block = mc.level.clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer));
        double reach = block.getType() == HitResult.Type.MISS ? RANGE : block.getLocation().distanceTo(eye);
        Vec3 end = eye.add(look.scale(reach));
        AABB box = viewer.getBoundingBox().expandTowards(look.scale(reach)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(viewer, eye, end, box,
            e -> e instanceof LivingEntity living && living.isAlive() && !e.isSpectator() && !e.isInvisible() && !(e instanceof ArmorStand),
            reach * reach);
        return hit != null && hit.getEntity() instanceof LivingEntity living ? living : null;
    }

    // (logging out) let go of the last thing looked at and its world
    public static void forget() {
        looked = null;
        lookedLevel = null;
        lookedTick = -1;
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gui.hud.isHidden() || mc.gui.screen() != null) return;
        if (!mc.player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.FOUNDERS_SPECTACLES.get())) return;
        // (the 32-block look is traced once a tick, not every frame: what you look at only changes that often)
        if (mc.player.tickCount != lookedTick || mc.level != lookedLevel) {
            looked = lookingAt(mc, delta.getGameTimeDeltaPartialTick(true));
            lookedTick = mc.player.tickCount;
            lookedLevel = mc.level;
        }
        LivingEntity target = looked;
        if (target == null || !target.isAlive()) return;
        String name = target.getDisplayName().getString();
        String hearts = "❤ " + half(target.getHealth()) + " / " + half(target.getMaxHealth());
        int armor = target.getArmorValue();
        String line = armor > 0 ? hearts + "   🛡 " + armor : hearts;
        int w = Math.max(mc.font.width(name), mc.font.width(line)) + 10;
        int x = g.guiWidth() / 2 - w / 2;
        int y = g.guiHeight() / 2 + 12;
        g.fill(x, y, x + w, y + 23, 0x90000000);
        g.fill(x, y, x + w, y + 1, 0xC0C8A040);
        g.centeredText(mc.font, name, g.guiWidth() / 2, y + 3, 0xFFF0E0B0);
        // the hearts coloured by how much is left
        float share = Math.max(0.0F, Math.min(1.0F, target.getHealth() / target.getMaxHealth()));
        int color = share > 0.6F ? 0xFF7FD06A : share > 0.3F ? 0xFFE8C44A : 0xFFE05A4A;
        g.centeredText(mc.font, line, g.guiWidth() / 2, y + 13, color);
    }

    // health points as hearts: "7", "7.5"
    static String half(float health) {
        float hearts = Math.round(health) / 2.0F;
        return hearts == Math.floor(hearts) ? String.valueOf((int) hearts) : String.format(Locale.ROOT, "%.1f", hearts);
    }
}
