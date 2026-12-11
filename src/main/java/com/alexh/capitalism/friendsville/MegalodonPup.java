package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.core.ModEntities;
import com.alexh.capitalism.event.BossFx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

// The Megalodon Pup (Friendsville.md > The Shark Whistle): a young Megalodon a Shark Whistle calls up out of the water
// under you (friendsville/SharkWhistleItem), to ride. It's only ever there while someone rides it: off it (or out of the
// water) and it sinks away. Like a horse, the rider's own game moves it (travel, below), so it's smooth to steer:
//   - it swims where you look (look down to dive, up to come back up), fast; it keeps its back at the surface unless
//     you dive, and you get Conduit Power while you ride (breathe, see under water)
//   - LEFT-CLICK bites: it lunges ahead and bites what's in front (client/MegalodonPupClient sends it,
//     network/SharkBitePacket; bite here on the server)
//   - JUMP (hold to charge, like a horse's jump bar) breaches: it leaps out of the water with you, and where it comes
//     down the splash knocks back and hurts what's near (land)
//   - with you on it, what's in the water round you glows (on your screen only: mixin/MinecraftMixin)
//   - ride it up onto the shore and it drops you off and slides back into the sea
public class MegalodonPup extends PathfinderMob implements PlayerRideableJumping {

    // how fast it pulls through the water (added each tick, with drag: about 10 blocks a second flat out)
    static final float SWIM = 0.06F;
    static final float BITE_DAMAGE = 8.0F, SPLASH_DAMAGE = 5.0F;
    static final double SPLASH_RANGE = 4.5;
    static final int BITE_COOLDOWN = 14;

    private static final EntityDataAccessor<Integer> BITE = SynchedEntityData.defineId(MegalodonPup.class, EntityDataSerializers.INT);

    // (client, the rider's) a breach waiting to go, how hard (0.4 to 1)
    private float pendingLeap;
    // (server) mid-breach: how long it's been out of the water
    private boolean leaping;
    private int airTicks;
    private int idle;
    private int dry;
    private int nextBite;

    public MegalodonPup(EntityType<? extends MegalodonPup> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 40.0)
            .add(Attributes.MOVEMENT_SPEED, 0.3)
            .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
        super.defineSynchedData(entityData);
        entityData.define(BITE, 0);
    }

    // ticks left of its bite (its jaw snapping shut), for client/MegalodonPupRenderer
    public int biteTicks() {
        return this.entityData.get(BITE);
    }

    // ── called up ──

    // a pup comes up under `player` and they're on it: false if they're not in the water
    public static boolean callUp(ServerPlayer player) {
        ServerLevel level = player.level();
        if (!inWater(player)) return false;
        MegalodonPup pup = ModEntities.MEGALODON_PUP.get().create(level, EntitySpawnReason.MOB_SUMMONED);
        if (pup == null) return false;
        if (player.getVehicle() != null) player.stopRiding();
        pup.snapTo(player.getX(), player.getY() - 0.6, player.getZ(), player.getYRot(), 0.0F);
        level.addFreshEntity(pup);
        player.startRiding(pup);
        level.sendParticles(ParticleTypes.SPLASH, player.getX(), player.getY() + 0.5, player.getZ(), 60, 1.2, 0.3, 1.2, 0.3);
        level.sendParticles(ParticleTypes.BUBBLE, player.getX(), player.getY(), player.getZ(), 30, 1.0, 0.5, 1.0, 0.1);
        level.playSound(null, player.blockPosition(), SoundEvents.DOLPHIN_PLAY, SoundSource.NEUTRAL, 1.0F, 0.5F);
        level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_SPLASH, SoundSource.NEUTRAL, 1.0F, 0.7F);
        return true;
    }

    // in the water (swimming, wading, or in a boat on it)
    public static boolean inWater(Player player) {
        if (player.isInWater()) return true;
        Entity ride = player.getVehicle();
        return ride != null && (ride.isInWater() || ride.level().getFluidState(ride.blockPosition()).is(FluidTags.WATER)
            || ride.level().getFluidState(ride.blockPosition().below()).is(FluidTags.WATER));
    }

    // ── riding ──

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return this.getFirstPassenger() instanceof Player rider ? rider : null;
    }

    @Override
    protected void tickRidden(Player rider, Vec3 riddenInput) {
        super.tickRidden(rider, riddenInput);
        this.setRot(rider.getYRot(), rider.getXRot() * 0.6F);
        this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
    }

    @Override
    protected Vec3 getRiddenInput(Player rider, Vec3 selfInput) {
        float forward = rider.zza;
        if (forward < 0) forward *= 0.3F;
        return new Vec3(rider.xxa * 0.4F, 0.0, forward);
    }

    @Override
    protected float getRiddenSpeed(Player rider) {
        return SWIM;
    }

    // ridden in the water: it swims where its rider looks; out of it (a breach) it flies and falls like anything else
    @Override
    public void travel(Vec3 input) {
        if (!(this.getControllingPassenger() instanceof Player rider) || !this.isInWater()) {
            super.travel(input);
            return;
        }
        if (this.pendingLeap > 0) {
            Vec3 ahead = Entity.calculateViewVector(0.0F, this.getYRot());
            Vec3 v = new Vec3(ahead.x * 0.9, 0.75 + 0.55 * this.pendingLeap, ahead.z * 0.9);
            this.pendingLeap = 0;
            this.setDeltaMovement(v);
            this.move(MoverType.SELF, v);
            return;
        }
        Vec3 look = Entity.calculateViewVector(rider.getXRot(), this.getYRot());
        Vec3 side = Entity.calculateViewVector(0.0F, this.getYRot() - 90.0F);
        float speed = this.getSpeed();
        Vec3 v = this.getDeltaMovement().add(look.scale(input.z * speed)).add(side.scale(input.x * speed));
        // its back at the surface: no higher (but a breach); drifting up to it when you're not swimming down
        boolean under = this.level().getFluidState(BlockPos.containing(this.getX(), this.getY() + this.getBbHeight() + 0.15, this.getZ())).is(FluidTags.WATER);
        if (!under && v.y > 0) v = new Vec3(v.x, 0.0, v.z);
        else if (under && (input.z == 0 || look.y > -0.2)) v = v.add(0, 0.012, 0);
        this.move(MoverType.SELF, v);
        this.setDeltaMovement(v.scale(0.9));
    }

    // ── the breach (a horse's jump bar: PlayerRideableJumping) ──

    @Override
    public void onPlayerJump(int jumpAmount) {
        if (jumpAmount > 0 && this.isInWater()) this.pendingLeap = this.getPlayerJumpPendingScale(jumpAmount);
    }

    @Override
    public boolean canJump() {
        return this.isInWater();
    }

    // (server) it's going up: the splash as it leaves, then land() when it comes down
    @Override
    public void handleStartJump(int jumpScale) {
        if (!(this.level() instanceof ServerLevel level) || !this.isInWater()) return;
        this.leaping = true;
        this.airTicks = 0;
        level.sendParticles(ParticleTypes.SPLASH, this.getX(), this.getY() + 0.8, this.getZ(), 60, 1.0, 0.3, 1.0, 0.4);
        this.sound(SoundEvents.DOLPHIN_JUMP, 1.4F, 0.5F);
        this.sound(SoundEvents.GENERIC_SPLASH, 1.0F, 0.9F);
    }

    @Override
    public void handleStopJump() {
    }

    // back down into the sea: the splash knocks back and hurts what's near (not its rider; players only where PvP is on)
    private void land(ServerLevel level, Player rider) {
        Vec3 c = this.position();
        level.sendParticles(ParticleTypes.SPLASH, c.x, c.y + 0.8, c.z, 160, 2.0, 0.4, 2.0, 0.6);
        BossFx.spikes(level, this.random, new Vec3(c.x, c.y + 0.6, c.z), 2.5, 30, 4.0, 0xE8FFFF, 0xFFFFFF);
        BossFx.ring(level, new Vec3(c.x, c.y + 0.7, c.z), SPLASH_RANGE, 0, 0xE8FFFF, 8, 0.3);
        this.sound(SoundEvents.GENERIC_SPLASH, 2.0F, 0.5F);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(SPLASH_RANGE), e -> this.canHit(level, rider, e))) {
            e.hurtServer(level, this.damageSources().playerAttack(rider), SPLASH_DAMAGE);
            Vec3 out = e.position().subtract(c).multiply(1, 0, 1);
            out = out.lengthSqr() < 1.0E-3 ? new Vec3(1, 0, 0) : out.normalize();
            push(e, out.scale(1.1).add(0, 0.45, 0));
        }
    }

    // ── the bite ──

    // (server: network/SharkBitePacket) its rider left-clicked: it snaps at what's in front of it
    public void bite(ServerPlayer rider) {
        if (this.getControllingPassenger() != rider || this.tickCount < this.nextBite) return;
        ServerLevel level = rider.level();
        this.nextBite = this.tickCount + BITE_COOLDOWN;
        this.entityData.set(BITE, 8);
        this.sound(SoundEvents.EVOKER_FANGS_ATTACK, 1.0F, 0.8F);
        Vec3 ahead = Entity.calculateViewVector(this.getXRot(), this.getYRot());
        Vec3 mouth = this.position().add(0, this.getBbHeight() * 0.5, 0).add(ahead.scale(this.getBbWidth() * 0.5 + 1.0));
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(mouth, mouth).inflate(1.7), e -> this.canHit(level, rider, e))) {
            double d = e.distanceToSqr(mouth);
            if (d < bestD) {
                best = e;
                bestD = d;
            }
        }
        if (best == null) return;
        best.hurtServer(level, this.damageSources().playerAttack(rider), BITE_DAMAGE);
        push(best, ahead.multiply(1, 0, 1).scale(0.6).add(0, 0.2, 0));
        level.sendParticles(ParticleTypes.BUBBLE_POP, best.getX(), best.getY() + best.getBbHeight() * 0.5, best.getZ(), 20, 0.4, 0.3, 0.4, 0.1);
        level.sendParticles(ParticleTypes.CRIT, best.getX(), best.getY() + best.getBbHeight() * 0.5, best.getZ(), 10, 0.4, 0.3, 0.4, 0.2);
    }

    private boolean canHit(ServerLevel level, Player rider, LivingEntity e) {
        if (e == this || e == rider || !e.isAlive() || e.isPassengerOfSameVehicle(rider) || e instanceof MegalodonPup) return false;
        if (e instanceof Player p) return rider.canHarmPlayer(p) && !p.isCreative() && !p.isSpectator();
        return e.attackable();
    }

    private static void push(LivingEntity e, Vec3 v) {
        e.setDeltaMovement(e.getDeltaMovement().add(v));
        e.needsSync = true;
        if (e instanceof ServerPlayer sp) sp.connection.send(new ClientboundSetEntityMotionPacket(e));
    }

    // ── each tick ──

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) return;
        if (this.biteTicks() > 0) this.entityData.set(BITE, this.biteTicks() - 1);
        Player rider = this.getControllingPassenger() instanceof Player p ? p : null;
        // nobody on it: it sinks away
        if (rider == null) {
            if (++this.idle > 20) this.sinkAway(level);
            return;
        }
        this.idle = 0;
        if (this.tickCount % 40 == 1) rider.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER, 100, 0, true, false, true));
        boolean wet = this.isInWater();
        if (this.leaping) {
            if (!wet) this.airTicks++;
            else if (this.airTicks > 3) {
                this.leaping = false;
                this.land(level, rider);
            }
            if (this.airTicks > 120) this.leaping = false;
        }
        // up on dry land (not mid-breach): it drops you off and goes back
        if (!wet && !this.leaping) {
            if (++this.dry > 12) {
                rider.stopRiding();
                if (rider instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.literal("Your pup can't leave the water.").withStyle(ChatFormatting.AQUA));
                this.sinkAway(level);
            }
        } else this.dry = 0;
        if (wet && this.tickCount % 4 == 0 && this.getDeltaMovement().horizontalDistanceSqr() > 0.04)
            level.sendParticles(ParticleTypes.BUBBLE, this.getX(), this.getY() + 0.3, this.getZ(), 3, 0.6, 0.2, 0.6, 0.02);
    }

    private void sinkAway(ServerLevel level) {
        level.sendParticles(ParticleTypes.BUBBLE, this.getX(), this.getY() + 0.5, this.getZ(), 30, 0.8, 0.4, 0.8, 0.1);
        level.sendParticles(ParticleTypes.SPLASH, this.getX(), this.getY() + 1.0, this.getZ(), 30, 0.8, 0.2, 0.8, 0.2);
        this.sound(SoundEvents.DOLPHIN_SWIM, 1.0F, 0.6F);
        this.ejectPassengers();
        this.discard();
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(), sound, SoundSource.NEUTRAL, volume, pitch);
    }

    // ── what it ignores: it's a summon, nothing can hurt it but /kill ──

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurtServer(level, source, damage);
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource damageSource) {
        return false;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.DOLPHIN_HURT;
    }
}
