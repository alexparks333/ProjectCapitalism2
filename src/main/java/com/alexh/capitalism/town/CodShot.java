package com.alexh.capitalism.town;

import com.alexh.capitalism.core.ModEntities;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

// A Raw Cod fired from the Ol' Mayor's Cod Cannon (OlMayor.md, OlMayorItems.CodCannon). Drawn as a flying cod
// (ThrownItemRenderer). Hits something: a wet slap, a heart of damage and a big shove back; the cod's gone. Hits a
// block: it flops down as a Raw Cod you can pick back up.
public class CodShot extends ThrowableItemProjectile {

    public static final float DAMAGE = 2.0F;
    // how hard it shoves (blocks per tick, sideways) and lifts
    public static final double SHOVE = 1.1;
    public static final double LIFT = 0.35;

    public CodShot(EntityType<? extends CodShot> type, Level level) {
        super(type, level);
    }

    public CodShot(Level level, LivingEntity owner) {
        super(ModEntities.COD_SHOT.get(), owner, level, new ItemStack(Items.COD));
    }

    @Override
    protected Item getDefaultItem() {
        return Items.COD;
    }

    @Override
    public void handleEntityEvent(@EntityEvent.Value byte id) {
        if (id == 3) {
            var cod = new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.COD)));
            for (int i = 0; i < 8; i++) this.level().addParticle(cod, this.getX(), this.getY(), this.getZ(), 0.0, 0.0, 0.0);
            for (int i = 0; i < 10; i++) {
                this.level().addParticle(ParticleTypes.SPLASH, this.getX() + this.random.nextGaussian() * 0.2, this.getY(), this.getZ() + this.random.nextGaussian() * 0.2, 0.0, 0.0, 0.0);
            }
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hitResult) {
        super.onHitEntity(hitResult);
        Entity target = hitResult.getEntity();
        // the safe town: a cod just bounces off (no damage, no shove)
        if (com.alexh.capitalism.event.Purge.sheltered(target)) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.COD_FLOP, SoundSource.PLAYERS, 1.0F, 1.2F);
            return;
        }
        if (this.level() instanceof ServerLevel server) target.hurtServer(server, this.damageSources().thrown(this, this.getOwner()), DAMAGE);
        shove(target, this.getDeltaMovement());
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.0F, 0.8F);
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.COD_FLOP, SoundSource.PLAYERS, 1.0F, 1.2F);
    }

    // the shove: along the way the cod was flying, and up a little
    public static void shove(Entity target, Vec3 flying) {
        Vec3 flat = new Vec3(flying.x, 0.0, flying.z);
        if (flat.lengthSqr() < 1.0E-6) return;
        Vec3 push = flat.normalize().scale(SHOVE);
        target.push(push.x, LIFT, push.z);
    }

    @Override
    protected void onHitBlock(BlockHitResult hitResult) {
        super.onHitBlock(hitResult);
        if (this.level() instanceof ServerLevel server) {
            this.spawnAtLocation(server, new ItemStack(Items.COD));
            server.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.COD_FLOP, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
    }

    @Override
    protected void onHit(HitResult hitResult) {
        super.onHit(hitResult);
        if (!this.level().isClientSide()) {
            this.level().broadcastEntityEvent(this, (byte) 3);
            this.discard();
        }
    }
}
