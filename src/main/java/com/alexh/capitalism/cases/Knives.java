package com.alexh.capitalism.cases;

import com.alexh.capitalism.Capitalism;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent;

import java.util.function.Consumer;

// Grandpa Phoenix's knives (Cases.md), crate-only Rare Specials: the Karambit (a hooked claw blade with a finger ring)
// and the Butterfly Knife (a blade between two handles that flip open and shut). Real weapons, swords by tag
// (minecraft:swords): enchantable like a sword, repaired like one (diamonds, at the Weaponsmith's table), sharpened,
// socketed, salvaged...
//  - LEFT click: a fast, light slash (high attack speed, little damage)
//  - RIGHT click: a slow, HEAVY stab (HEAVY times the damage, enchantments and all), then HEAVY_COOLDOWN ticks before
//    the next one; it swings even if it misses
//  - very SHORT reach (REACH blocks instead of 3): you have to be almost on top of them
//  - from BEHIND (a backstab): the light slash does BACKSTAB_LIGHT times, the heavy stab BACKSTAB_HEAVY times
//  - F (the swap-hands key) doesn't swap a knife into your off hand: it INSPECTS it (client/KnifeInspect, an animation
//    only you see)
@EventBusSubscriber(modid = Capitalism.MODID)
public final class Knives {

    // a knife's reach (blocks); a player's normal reach is 3
    public static final double REACH = 1.75;
    public static final float HEAVY = 2.0F;
    public static final float BACKSTAB_LIGHT = 2.0F;
    public static final float BACKSTAB_HEAVY = 4.0F;
    public static final int HEAVY_COOLDOWN = 20;
    // its damage (on top of the player's 1) and attack speed (attacks a second = 4 + this)
    public static final float DAMAGE = 3.0F;
    public static final float SPEED = -1.0F;

    private static final Identifier REACH_ID = Identifier.fromNamespaceAndPath(Capitalism.MODID, "knife_reach");
    // the heavy stab adds its own backstab: the light one mustn't too
    private static final ThreadLocal<Boolean> HEAVY_NOW = ThreadLocal.withInitial(() -> false);

    private Knives() {
    }

    // a knife's properties: a diamond-grade sword (durability, repairs, enchanting), fast, short
    public static Item.Properties properties(Item.Properties props) {
        return props.sword(ToolMaterial.DIAMOND, 0.0F, 0.0F).attributes(ItemAttributeModifiers.builder()
            .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, DAMAGE, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
            .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, SPEED, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
            .add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(REACH_ID, REACH - 3.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
            .build()).rarity(net.minecraft.world.item.Rarity.EPIC);
    }

    public static boolean isKnife(ItemStack stack) {
        return stack.getItem() instanceof Knife;
    }

    public static class Knife extends Item {
        public Knife(Properties properties) {
            super(properties);
        }

        // right click: the heavy stab
        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            ItemStack knife = player.getItemInHand(hand);
            if (level instanceof ServerLevel server) heavyStab(server, player, knife);
            else if (!player.getCooldowns().isOnCooldown(knife)) lastHeavyMs = System.currentTimeMillis();
            player.getCooldowns().addCooldown(knife, HEAVY_COOLDOWN);
            return InteractionResult.SUCCESS;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
            builder.accept(Component.literal("Left click: a fast slash. Right click: a heavy stab.").withStyle(ChatFormatting.GRAY));
            builder.accept(Component.literal("Get close: short reach. From behind: a backstab.").withStyle(ChatFormatting.GRAY));
            builder.accept(Component.literal("F: inspect it.").withStyle(ChatFormatting.GRAY));
            builder.accept(Component.literal("Only from Grandpa Phoenix's crates.").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        }
    }

    // how forgiving the heavy stab's aim is: hitboxes count this much bigger (blocks), its reach this much longer (the
    // server sees things a moment late), and failing a straight hit, anything this close to the crosshair (degrees)
    private static final double AIM_SLACK = 0.35, REACH_SLACK = 0.5, AIM_CONE = 14.0;

    // What the stab hits: under the crosshair within reach (a little forgiving: AIM_SLACK, REACH_SLACK), else the nearest
    // thing within AIM_CONE of it; never through blocks. Null if nothing
    static LivingEntity target(Player player) {
        double reach = player.entityInteractionRange() + REACH_SLACK;
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(reach));
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        LivingEntity near = null;
        double nearAngle = AIM_CONE;
        AABB around = player.getBoundingBox().expandTowards(look.scale(reach)).inflate(1.5);
        for (LivingEntity e : player.level().getEntitiesOfClass(LivingEntity.class, around,
            e -> e != player && e.isAlive() && e.isPickable() && !e.isSpectator() && !player.isPassengerOfSameVehicle(e))) {
            AABB box = e.getBoundingBox().inflate(e.getPickRadius() + AIM_SLACK);
            var hit = box.clip(eye, end);
            Vec3 at = box.contains(eye) ? eye : hit.orElse(null);
            if (at != null) {
                double d = eye.distanceToSqr(at);
                if (d < bestD && clear(player, eye, at)) {
                    bestD = d;
                    best = e;
                }
                continue;
            }
            // not on the line: is it close to the crosshair, and within reach
            Vec3 mid = e.getBoundingBox().getCenter();
            Vec3 to = mid.subtract(eye);
            double dist = to.length();
            if (dist > reach + e.getBbWidth() / 2.0) continue;
            double angle = Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, to.normalize().dot(look)))));
            if (angle < nearAngle && clear(player, eye, mid)) {
                nearAngle = angle;
                near = e;
            }
        }
        return best != null ? best : near;
    }

    // nothing solid between
    private static boolean clear(Player player, Vec3 from, Vec3 to) {
        return player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    // is `attacker` behind `target` (in the back half of where it's facing)
    public static boolean behind(Entity attacker, LivingEntity target) {
        Vec3 facing = Vec3.directionFromRotation(0.0F, target.getYHeadRot());
        Vec3 toAttacker = attacker.position().subtract(target.position());
        Vec3 flat = new Vec3(toAttacker.x, 0.0, toAttacker.z);
        if (flat.lengthSqr() < 1.0E-6) return false;
        return facing.dot(flat.normalize()) < -0.3;
    }

    // The heavy stab: true if it hit something
    public static boolean heavyStab(ServerLevel level, Player player, ItemStack knife) {
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.6F, 1.5F);
        LivingEntity target = target(player);
        if (target == null) return false;
        DamageSource source = player.damageSources().playerAttack(player);
        float damage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE) * HEAVY;
        boolean back = behind(player, target);
        if (back) damage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE) * BACKSTAB_HEAVY;
        damage = EnchantmentHelper.modifyDamage(level, knife, target, source, damage);
        HEAVY_NOW.set(true);
        boolean hurt;
        try {
            hurt = target.hurtServer(level, source, damage);
        } finally {
            HEAVY_NOW.set(false);
        }
        if (hurt) {
            EnchantmentHelper.doPostAttackEffectsWithItemSource(level, target, source, knife);
            knife.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
            level.playSound(null, target.getX(), target.getY(), target.getZ(), back ? SoundEvents.PLAYER_ATTACK_CRIT : SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.0F, 1.1F);
            if (back) level.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), 14, 0.3, 0.3, 0.3, 0.2);
        }
        player.resetAttackStrengthTicker();
        return hurt;
    }

    // the light slash from behind: a backstab
    @SubscribeEvent
    public static void onHurt(LivingIncomingDamageEvent event) {
        if (HEAVY_NOW.get()) return;
        DamageSource source = event.getSource();
        if (!(source.getDirectEntity() instanceof Player player) || source.getEntity() != player) return;
        ItemStack weapon = source.getWeaponItem();
        if (weapon == null || !isKnife(weapon)) return;
        if (behind(player, event.getEntity())) event.setAmount(event.getAmount() * BACKSTAB_LIGHT);
    }

    // ── no knockback, ever: a knife hit (slash or stab) never shoves what it hits, and never sweeps like a sword ──
    private static final java.util.Map<LivingEntity, Long> KNIFED = new java.util.WeakHashMap<>();

    @SubscribeEvent
    public static void onKnifed(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        if (source.getEntity() instanceof Player && source.getWeaponItem() != null && isKnife(source.getWeaponItem())) {
            KNIFED.put(event.getEntity(), event.getEntity().level().getGameTime());
        }
    }

    @SubscribeEvent
    public static void onKnockBack(net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent event) {
        Long when = KNIFED.get(event.getEntity());
        if (when != null && when == event.getEntity().level().getGameTime()) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onSweep(net.neoforged.neoforge.event.entity.player.SweepAttackEvent event) {
        if (isKnife(event.getEntity().getMainHandItem())) event.setSweeping(false);
    }

    // (client) when you last started a heavy stab (client/KnifeInspect plays it)
    public static long lastHeavyMs;

    // F with a knife in hand inspects it (client/KnifeInspect) instead of swapping it into the off hand
    @SubscribeEvent
    public static void onSwap(LivingSwapItemsEvent.Hands event) {
        if (isKnife(event.getItemSwappedToOffHand())) event.setCanceled(true);
    }
}
