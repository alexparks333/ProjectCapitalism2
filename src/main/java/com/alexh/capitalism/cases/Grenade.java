package com.alexh.capitalism.cases;

import com.alexh.capitalism.core.ModEntities;
import com.alexh.capitalism.core.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

// A thrown Grenade (Cases.md; only those who learned its recipe from Grandpa Phoenix's crates can make it). It flies like
// a snowball, smoking, BOUNCES off blocks and things (losing most of its speed), and goes off FUSE_TICKS after it's
// thrown: a bang that does a little damage and a small shove to what's near (never the town's NPCs), breaks no block. Drawn as
// the Grenade item (ThrownItemRenderer).
public class Grenade extends ThrowableItemProjectile {

    // its fuse: 3 seconds
    public static final int FUSE_TICKS = 60;
    // the blast: up to 10 hearts right on top of it, less further out, nothing past 5 blocks; a real shove
    public static final float DAMAGE = 20.0F;
    public static final double RADIUS = 5.0;
    private static final double SHOVE = 2.2;
    // how much speed a bounce keeps
    private static final double BOUNCE = 0.35;

    private int fuse = FUSE_TICKS;

    // (thrown after cooking: CrateRecipes.GrenadeItem) less fuse left
    public void setFuse(int ticks) {
        this.fuse = ticks;
    }

    public Grenade(EntityType<? extends Grenade> type, Level level) {
        super(type, level);
    }

    public Grenade(Level level, LivingEntity owner) {
        super(ModEntities.GRENADE.get(), owner, level, new ItemStack(ModItems.GRENADE.get()));
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.GRENADE.get();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.isRemoved()) return;
        if (this.level().isClientSide()) {
            if (this.tickCount % 2 == 0) this.level().addParticle(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.1, this.getZ(), 0.0, 0.02, 0.0);
            return;
        }
        if (--this.fuse <= 0) this.explode();
    }

    // The bang (its own, not a vanilla explosion): a burst of fire and smoke, a little damage to what's near (DAMAGE right
    // on top of it, less further out, nothing past RADIUS) and a small shove away. Breaks no blocks. The town's NPCs
    // (npc()) are never hurt or moved.
    public void explode() {
        if (!(this.level() instanceof ServerLevel level)) return;
        this.discard();
        blast(level, this.position().add(0.0, 0.1, 0.0), this.damageSources().explosion(this, this.getOwner()), null);
    }

    // Cooked too long: it goes off IN THEIR HAND. They take half what a grenade does right on top of you (IN_HAND x
    // DAMAGE); everything else near takes the blast as usual.
    public static final float IN_HAND = 0.5F;

    public static void explodeInHand(ServerLevel level, LivingEntity holder) {
        Vec3 at = holder.position().add(0.0, holder.getBbHeight() * 0.6, 0.0);
        blast(level, at, level.damageSources().explosion(holder, holder), holder);
    }

    private static void blast(ServerLevel level, Vec3 at, net.minecraft.world.damagesource.DamageSource source, @org.jspecify.annotations.Nullable LivingEntity holder) {
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 2, 0.4, 0.3, 0.4, 0.0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 16, 0.6, 0.4, 0.6, 0.03);
        level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 10, 0.4, 0.2, 0.4, 0.06);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2F, 1.3F);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(RADIUS))) {
            if (npc(e) || !e.isAlive()) continue;
            // the safe town shelters players, pets and animals (not the one holding it when it goes off in their hand)
            if (e != holder && com.alexh.capitalism.event.Purge.sheltered(e)) continue;
            Vec3 away = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0).subtract(at);
            double d = away.length();
            if (e == holder) {
                e.hurtServer(level, source, DAMAGE * IN_HAND);
                continue;
            }
            if (d > RADIUS) continue;
            double near = 1.0 - d / RADIUS;
            e.hurtServer(level, source, (float) (DAMAGE * near));
            if (d > 1.0E-3) {
                Vec3 push = away.normalize().scale(SHOVE * near);
                e.push(push.x, 0.25 + 0.4 * near, push.z);
                e.needsSync = true;
            }
        }
    }

    // the town's people: shopkeepers and his kind are never hurt or moved by a Grenade
    public static boolean npc(net.minecraft.world.entity.Entity e) {
        return e instanceof com.alexh.capitalism.npc.JobNpc || e instanceof GrandpaPhoenix || e instanceof com.alexh.capitalism.town.OlMayor
            || e instanceof com.alexh.capitalism.town.BloodMerchant || e instanceof com.alexh.capitalism.town.BountyClerk
            || e instanceof com.alexh.capitalism.town.Fisherman || e instanceof com.alexh.capitalism.town.TravelingMerchant
            || e instanceof com.alexh.capitalism.town.Whisperer || e instanceof net.minecraft.world.entity.npc.villager.AbstractVillager
            || e.isInvulnerable();
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        Vec3 v = this.getDeltaMovement();
        Vec3 bounced = switch (hit.getDirection().getAxis()) {
            case X -> new Vec3(-v.x, v.y, v.z);
            case Y -> new Vec3(v.x, -v.y, v.z);
            case Z -> new Vec3(v.x, v.y, -v.z);
        };
        bounced = bounced.scale(BOUNCE);
        if (bounced.lengthSqr() < 0.004) bounced = Vec3.ZERO;
        this.setDeltaMovement(bounced);
        // sit just off the face it hit, so it doesn't sink in
        Vec3 at = hit.getLocation().add(new Vec3(hit.getDirection().getStepX(), hit.getDirection().getStepY(), hit.getDirection().getStepZ()).scale(0.05));
        this.setPos(at.x, at.y, at.z);
        if (v.lengthSqr() > 0.01) this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 0.5F, 1.6F);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        // a clonk off whatever it hit, and it drops
        this.setDeltaMovement(this.getDeltaMovement().scale(-0.2));
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 0.5F, 1.2F);
    }

    // never "used up" by a hit: it waits for its fuse
    @Override
    protected boolean canHitEntity(net.minecraft.world.entity.Entity target) {
        return super.canHitEntity(target) && this.tickCount > 2;
    }
}
