package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModEntities;
import com.alexh.capitalism.core.ModItems;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.event.BossFx;
import com.alexh.capitalism.orders.Friendsville;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.UUID;

// The Megalodon (Friendsville.md > The Megalodon): a colossal prehistoric shark (SCALE 5x: some fourteen blocks long)
// patrolling Friendsville's sea in a wandering loop just off the reef. Out on the open water (in a boat, or swimming,
// over water at least 5 deep, off the island) within 56 blocks of it, you're its prey:
//   STALK   - its fin cuts the surface as it circles you, closer and closer, the "dun-dun" quickening; then one of:
//   DIVE    - the fin vanishes: it's gone deep under you, and then
//   RAM     - it shoots straight up and smashes into you: a boat is SMASHED (it floats there as its item), you're flung
//   SINK    - or it sinks away out to the side, and then
//   LEAP    - bursts out of the sea in a great arc and crashes down where you were (a red ring marks it): everyone near
//             is hurt and flung, boats close by smashed, further out capsized
//   BITE    - you're in the water: it lunges and bites, again and again; a bite can become
//   DRAG    - it clamps on and death-rolls you down to the sea floor in the dark (drowning, hurting) until it's hit hard
//             enough (by anyone) to let go, or it's done
//   SHORE   - someone wading in the shallows or standing on the beach at the water's edge: its fin comes straight at
//   LUNGE   - the beach, then it hurls itself up out of the water, bites them and drags them into the sea
//   DAZED   - after a ram, a leap or a lunge it lies stunned at the surface a moment: it takes half again the damage
// Hurt to half it goes into a FRENZY (once): the water round it turns red, it's faster, hits harder, rests less.
// It only heals once nobody's hurt it for 10 seconds. Only one ever: onServerTick keeps it (a new one half an hour
// after it's killed). It drops a Meg Tooth, 50 gold, 4 Friendship Tokens, prismarine and, sometimes, a Heart of the Sea (35%)
// or a Legendary Pack (10%).
@EventBusSubscriber(modid = Capitalism.MODID)
public class Megalodon extends Monster {

    public static final int PATROL = 0, STALK = 1, DIVE = 2, RAM = 3, BITE = 4, RETREAT = 5, SINK = 6, LEAP = 7,
        DRAG = 8, SHORE = 9, LUNGE = 10, DAZED = 11;
    // the island's size (orders/Friendsville RX, RZ): the loop wanders 1.25 to 1.65 times that out, just off the reef
    static final double RX = 70, RZ = 62;
    static final double HUNT_RANGE = 56, SHORE_RANGE = 72;
    static final long RESPAWN = 30 * 60 * 20;
    // it heals only after this long unhurt
    static final int HEAL_AFTER = 10 * 20;
    static final int LEAP_TICKS = 30;
    static final double LEAP_HEIGHT = 15.0;
    // hit this hard while it has someone in its jaws and it lets go
    static final float DRAG_BREAK = 30.0F;

    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(Megalodon.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION_TICKS = SynchedEntityData.defineId(Megalodon.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FRENZY = SynchedEntityData.defineId(Megalodon.class, EntityDataSerializers.BOOLEAN);

    // the one that's real (any other, loaded again from an old save, sinks away)
    private static UUID current;

    private final ServerBossEvent bossBar = new ServerBossEvent(UUID.randomUUID(),
        Component.literal("The Megalodon").withStyle(s -> s.withColor(TextColor.fromRgb(0x8AB4D0)).withBold(true)),
        BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10);
    private double loop;
    private UUID prey;
    private int hunt;
    private int rest;
    private int lungeRest = 400;
    private int nextBite;
    private int nextDrag;
    private int stalkFor = 130;
    private float stalkAngle;
    private int lastHit = -100000;
    // the Outrigger Canoe (boats/OutriggerCanoe, Salty's Logbook prize) is safe from it: someone riding one is left
    // alone, unless THEY hurt it: then it's fair game for ANGER_TICKS after their last hit (by player)
    static final int ANGER_TICKS = 20 * 60 * 3;
    private final java.util.Map<java.util.UUID, Integer> angeredBy = new java.util.HashMap<>();

    // riding the Outrigger Canoe, and hasn't hurt it lately: not prey
    private boolean canoeSafe(Player p) {
        if (!(p.getVehicle() instanceof com.alexh.capitalism.boats.OutriggerCanoe)) return false;
        Integer hit = this.angeredBy.get(p.getUUID());
        return hit == null || this.tickCount - hit > ANGER_TICKS;
    }
    // shot from dry land: it charges that beach whoever's on it (hurtServer), and beaches itself if it misses
    private boolean provoked;
    // ticks left hauling a snatched shooter out to sea (DRAG), before the death roll
    private int haul;
    static final int HAUL_TICKS = 50, SNATCH_REACH = 14;
    private float dragTaken;
    private Vec3 leapFrom = Vec3.ZERO, leapTo = Vec3.ZERO;
    private Vec3 stage;
    private Vec3 lungeDir = new Vec3(1, 0, 0);

    public Megalodon(EntityType<? extends Megalodon> type, Level level) {
        super(type, level);
        this.xpReward = 120;
        this.setPersistenceRequired();
        this.setNoGravity(true);
        this.refreshDimensions();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 400.0)
            .add(Attributes.ATTACK_DAMAGE, 10.0)
            .add(Attributes.ARMOR, 10.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
            .add(Attributes.FOLLOW_RANGE, 48.0)
            .add(Attributes.SCALE, 5.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
        super.defineSynchedData(entityData);
        entityData.define(ACTION, PATROL);
        entityData.define(ACTION_TICKS, 0);
        entityData.define(FRENZY, false);
    }

    public int action() {
        return this.entityData.get(ACTION);
    }

    public int actionTicks() {
        return this.entityData.get(ACTION_TICKS);
    }

    public boolean frenzied() {
        return this.entityData.get(FRENZY);
    }

    void setAction(int action) {
        this.entityData.set(ACTION, action);
        this.entityData.set(ACTION_TICKS, 0);
    }

    // in a frenzy everything's quicker and harder
    private float mult() {
        return this.frenzied() ? 1.3F : 1.0F;
    }

    private boolean hunting() {
        return this.action() != PATROL && this.action() != RETREAT;
    }

    // ── each tick ──

    @Override
    public void tick() {
        // it glides through anything (it's far too big to get stuck on the sea floor or a pier); swimTo keeps it in the water
        this.noPhysics = true;
        super.tick();
        if (this.level().isClientSide()) return;
        ServerLevel level = (ServerLevel) this.level();
        if (current != null && !current.equals(this.getUUID()) || level.dimension() != Friendsville.KEY) {
            this.discard();
            return;
        }
        this.entityData.set(ACTION_TICKS, this.actionTicks() + 1);
        if (this.tickCount % 10 == 0) {
            this.bossBar.setProgress(this.getHealth() / this.getMaxHealth());
            this.bossBar.setColor(this.frenzied() ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.BLUE);
            boolean show = this.hunting() || this.tickCount - this.lastHit < HEAL_AFTER;
            for (ServerPlayer p : level.players()) {
                if (show && p.distanceToSqr(this) < 64 * 64) this.bossBar.addPlayer(p);
                else this.bossBar.removePlayer(p);
            }
        }
        if (this.isInWater() && this.tickCount % 3 == 0) level.sendParticles(ParticleTypes.BUBBLE, this.getX(), this.getY() + 1, this.getZ(), 2, 1.0, 0.5, 1.0, 0.02);
        // the frenzy: blood in the water all round it
        if (this.frenzied() && this.tickCount % 4 == 0 && this.getY() < Friendsville.SEA + 1)
            level.sendParticles(new DustParticleOptions(0x9A0A0A, 3.0F), this.getX(), Friendsville.SEA + 0.6, this.getZ(), 6, 4.0, 0.2, 4.0, 0.0);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        int t = this.actionTicks();
        Player victim = this.victim(level);
        if (this.lungeRest > 0) this.lungeRest--;
        // it only heals when nobody's hurt it for 10 seconds (and a full heal calms the frenzy)
        if (this.tickCount - this.lastHit > HEAL_AFTER && this.getHealth() < this.getMaxHealth() && this.tickCount % 20 == 0) {
            this.heal(1.0F);
            if (this.getHealth() >= this.getMaxHealth()) this.entityData.set(FRENZY, false);
        }
        // (never while it's still being hit: it only gives up once nobody's hurt it for 10 seconds)
        if (this.hunting() && ++this.hunt > 1400 && this.tickCount - this.lastHit > HEAL_AFTER && this.action() != DRAG && this.action() != LEAP) {
            // it's had enough of this one for now
            this.breakOff(600);
            return;
        }
        switch (this.action()) {
            case PATROL -> {
                this.patrol(0.26);
                if (this.rest > 0) this.rest--;
                else if (this.tickCount % 10 == 0) {
                    Player found = this.findPrey(level);
                    if (found != null) {
                        this.startHunt(found);
                        this.stalkAngle = (float) Math.atan2(this.getZ() - found.getZ(), this.getX() - found.getX());
                        this.stalkFor = this.frenzied() ? 70 : 130;
                        this.setAction(STALK);
                    } else if (this.lungeRest <= 0 && this.tickCount % 40 == 0 && this.random.nextInt(2) == 0) {
                        Player edge = this.findShorePrey(level);
                        if (edge != null) this.goForShore(edge);
                    }
                }
            }
            case STALK -> {
                if (!this.stillPrey(victim)) {
                    this.breakOff(200);
                    return;
                }
                // circle in, the fin up
                double r = Math.max(11.0, 26.0 - t * 0.12 * (130.0 / this.stalkFor));
                this.stalkAngle += 0.045F * this.mult();
                Vec3 to = new Vec3(victim.getX() + Math.cos(this.stalkAngle) * r, this.finY(), victim.getZ() + Math.sin(this.stalkAngle) * r);
                this.swimTo(to, 0.32 * this.mult());
                int left = this.stalkFor - t;
                int every = left > 80 ? 24 : left > 40 ? 14 : 8;
                if (t % every == 0) this.dunDun(level, victim);
                if (t % 4 == 0) level.sendParticles(ParticleTypes.SPLASH, this.getX(), Friendsville.SEA + 0.1, this.getZ(), 6, 0.4, 0.1, 0.4, 0.1);
                if (t == 1 && victim instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.literal("Something big is circling you...").withStyle(ChatFormatting.DARK_AQUA));
                if (t > this.stalkFor) {
                    // from under you, or out of the sky
                    if (this.random.nextFloat() < (victim.getVehicle() instanceof AbstractBoat ? 0.5F : 0.35F)) this.setAction(SINK);
                    else this.setAction(DIVE);
                }
            }
            case DIVE -> {
                if (!this.stillPrey(victim)) {
                    this.breakOff(200);
                    return;
                }
                if (t == 1 && victim instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.literal("The fin's gone. It's under you.").withStyle(ChatFormatting.DARK_AQUA));
                Vec3 under = new Vec3(victim.getX(), this.floorY() + 0.3, victim.getZ());
                this.swimTo(under, 0.45 * this.mult());
                if (t > 24 || this.position().distanceToSqr(under) < 4) {
                    this.setAction(RAM);
                    this.sound(SoundEvents.ELDER_GUARDIAN_CURSE, 1.5F, 0.6F);
                }
            }
            case RAM -> {
                Vec3 at = victim != null ? victim.position() : this.position().add(0, 4, 0);
                Vec3 to = at.subtract(this.position().add(0, this.getBbHeight() * 0.5, 0));
                Vec3 v = to.lengthSqr() > 0.01 ? to.normalize().scale(0.95) : new Vec3(0, 0.95, 0);
                this.setDeltaMovement(v);
                this.faceAlong(v);
                if (victim != null && this.touching(victim, 1.0)) this.smash(level, victim);
                else if (t > 30 || victim == null) this.surface(level);
            }
            case SINK -> {
                if (!this.stillPrey(victim)) {
                    this.breakOff(200);
                    return;
                }
                // off to the side and deep, out of sight
                Vec3 away = this.position().subtract(victim.position()).multiply(1, 0, 1);
                away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
                Vec3 spot = new Vec3(victim.getX() + away.x * 14, this.floorY() + 0.5, victim.getZ() + away.z * 14);
                this.swimTo(spot, 0.5 * this.mult());
                if (t == 1 && victim instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.literal("The water goes very still...").withStyle(ChatFormatting.DARK_AQUA));
                if (t >= (this.frenzied() ? 22 : 34)) this.leap(level, victim);
            }
            case LEAP -> {
                double s = Math.min(1.0, (t + 1) / (double) LEAP_TICKS);
                Vec3 next = this.leapFrom.lerp(this.leapTo, s).add(0, Math.sin(Math.PI * s) * LEAP_HEIGHT, 0);
                Vec3 v = next.subtract(this.position());
                this.setDeltaMovement(v);
                this.faceAlong(v);
                // where it'll come down
                if (t % 3 == 0) {
                    Vec3 mark = new Vec3(this.leapTo.x, Friendsville.SEA + 1.05, this.leapTo.z);
                    BossFx.ring(level, mark, 6.0, 0, 0xFF3030, 4, 0.0);
                    BossFx.ring(level, mark, 3.5, 0, 0xFFE0E0, 4, 0.0);
                }
                if (t >= LEAP_TICKS - 1) this.land(level);
            }
            case BITE -> {
                if (!this.stillPrey(victim) || !(victim.isInWater() || victim.getVehicle() instanceof AbstractBoat)) {
                    this.breakOff(600);
                    return;
                }
                // back on a boat: ram it again
                if (victim.getVehicle() instanceof AbstractBoat) {
                    this.setAction(DIVE);
                    return;
                }
                this.swimTo(victim.position().add(0, -this.getBbHeight() * 0.5, 0), 0.4 * this.mult());
                if (this.tickCount >= this.nextBite && this.touching(victim, 1.5)) {
                    this.nextBite = this.tickCount + (this.frenzied() ? 20 : 30);
                    victim.hurtServer(level, this.damageSources().mobAttack(this), 9.0F * this.mult());
                    this.sound(SoundEvents.EVOKER_FANGS_ATTACK, 2.0F, 0.5F);
                    level.sendParticles(ParticleTypes.BUBBLE_POP, victim.getX(), victim.getY() + 0.5, victim.getZ(), 30, 0.8, 0.5, 0.8, 0.1);
                    if (victim.isAlive() && this.tickCount >= this.nextDrag && this.random.nextFloat() < (this.frenzied() ? 0.45F : 0.3F)) this.grab(level, victim);
                    else {
                        victim.push(0, -0.4, 0);
                        victim.needsSync = true;
                    }
                }
            }
            case DRAG -> {
                if (victim == null || !victim.isAlive()) {
                    this.letGo(level, victim, false);
                    return;
                }
                if (this.dragTaken >= DRAG_BREAK) {
                    this.haul = 0;
                    this.letGo(level, victim, true);
                    return;
                }
                if (this.haul > 0) {
                    // snatched off the beach: hauled out to deep water at the surface, thrashing, then the roll
                    Vec3 out = seaward(this).scale(0.75 * this.mult());
                    this.setDeltaMovement(out.x, (this.finY() - this.getY()) * 0.3, out.z);
                    this.faceAlong(out);
                    this.hold(victim);
                    if (t % 3 == 0) level.sendParticles(ParticleTypes.SPLASH, this.getX(), Friendsville.SEA + 0.4, this.getZ(), 30, 1.5, 0.3, 1.5, 0.3);
                    if (--this.haul == 0) this.setAction(DRAG);
                    return;
                }
                if (t > 70) {
                    this.letGo(level, victim, false);
                    return;
                }
                // the death roll: down to the bottom, spinning
                double down = this.getY() > this.floorY() + 0.3 ? -0.14 : 0.0;
                this.setDeltaMovement(0, down, 0);
                this.setYRot(this.getYRot() + 10.0F);
                this.yBodyRot = this.getYRot();
                this.yHeadRot = this.getYRot();
                this.setXRot(20.0F);
                this.hold(victim);
                victim.setAirSupply(Math.max(-20, victim.getAirSupply() - 3));
                if (t % 10 == 5) {
                    victim.hurtServer(level, this.damageSources().mobAttack(this), 2.0F * this.mult());
                    this.sound(SoundEvents.EVOKER_FANGS_ATTACK, 1.5F, 0.4F);
                }
                if (t % 2 == 0) {
                    level.sendParticles(ParticleTypes.BUBBLE, victim.getX(), victim.getY() + 0.5, victim.getZ(), 8, 0.6, 0.6, 0.6, 0.1);
                    level.sendParticles(new DustParticleOptions(0x8A0A0A, 2.0F), victim.getX(), victim.getY() + 0.5, victim.getZ(), 3, 0.8, 0.8, 0.8, 0.0);
                }
            }
            case SHORE -> {
                if (victim == null || !(this.provoked ? this.shooter(victim) : this.edgePrey(level, victim)) || t > 200) {
                    this.breakOff(200);
                    return;
                }
                if (t % 20 == 0) {
                    Vec3 s = this.shoreStage(level, victim);
                    if (s == null) {
                        this.breakOff(200);
                        return;
                    }
                    this.stage = s;
                }
                // the fin, coming straight at the beach
                this.swimTo(new Vec3(this.stage.x, this.finY(), this.stage.z), 0.42 * this.mult());
                if (t % 4 == 0) level.sendParticles(ParticleTypes.SPLASH, this.getX(), Friendsville.SEA + 0.1, this.getZ(), 6, 0.4, 0.1, 0.4, 0.1);
                if (t % (t < 60 ? 20 : 10) == 0) this.dunDun(level, victim);
                if (t == 1 && victim instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.literal("A fin is heading for the beach...").withStyle(ChatFormatting.DARK_AQUA));
                double dx = this.stage.x - this.getX(), dz = this.stage.z - this.getZ();
                if (t > 30 && dx * dx + dz * dz < 9) {
                    Vec3 d = victim.position().subtract(this.position()).multiply(1, 0, 1);
                    this.lungeDir = d.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : d.normalize();
                    this.lungeRest = this.frenzied() ? 500 : 900;
                    this.sound(SoundEvents.RAVAGER_ROAR, 3.0F, 0.5F);
                    level.sendParticles(ParticleTypes.SPLASH, this.getX(), Friendsville.SEA + 0.5, this.getZ(), 120, 2.5, 0.5, 2.5, 0.5);
                    this.setAction(LUNGE);
                }
            }
            case LUNGE -> {
                // up out of the water, at them
                Vec3 to = victim != null ? victim.position() : this.position().add(this.lungeDir.scale(10));
                Vec3 d = to.subtract(this.position()).multiply(1, 0, 1);
                Vec3 dir = d.lengthSqr() < 0.01 ? this.lungeDir : d.normalize();
                double ty = Friendsville.SEA - this.getBbHeight() * 0.35;
                Vec3 v = new Vec3(dir.x * 1.15 * this.mult(), (ty - this.getY()) * 0.35, dir.z * 1.15 * this.mult());
                this.setDeltaMovement(v);
                this.faceAlong(v);
                level.sendParticles(ParticleTypes.SPLASH, this.getX() + dir.x * 4, Friendsville.SEA + 0.6, this.getZ() + dir.z * 4, 20, 1.5, 0.4, 1.5, 0.3);
                if (victim != null && this.touching(victim, 1.5)) {
                    if (this.provoked) this.snatch(level, victim);
                    else this.shoreBite(level, victim);
                } else if (t > 6 && !level.getFluidState(BlockPos.containing(this.getX(), Friendsville.SEA, this.getZ())).is(FluidTags.WATER)) {
                    this.setDeltaMovement(Vec3.ZERO);
                    // up on the sand: whoever shot it, if they're in reach, is snatched off the beach
                    if (this.provoked && victim != null && victim.distanceTo(this) < SNATCH_REACH) {
                        this.snatch(level, victim);
                        return;
                    }
                    // missed: beached, thrashing, wide open
                    this.tellNear(level, 64, Component.literal("🦈 The Megalodon BEACHED itself!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
                    this.surface(level);
                } else if (t > 26) {
                    this.sound(SoundEvents.GENERIC_SPLASH, 2.5F, 0.5F);
                    this.breakOff(300);
                }
            }
            case DAZED -> {
                // stunned, belly up at the surface: hit it now
                double y = Friendsville.SEA - this.getBbHeight() * 0.55;
                Vec3 v = this.getDeltaMovement().multiply(0.6, 0, 0.6);
                this.setDeltaMovement(v.x, (y - this.getY()) * 0.2, v.z);
                if (t == 1) this.tellNear(level, 48, Component.literal("🦈 The Megalodon is stunned: HIT IT NOW!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
                if (t % 5 == 0) level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + this.getBbHeight() + 0.5, this.getZ(), 10, 1.5, 0.3, 1.5, 0.05);
                if (t > (this.frenzied() ? 50 : 80)) this.recover(victim);
            }
            case RETREAT -> {
                this.patrol(0.4);
                if (t > 120) this.setAction(PATROL);
            }
            default -> this.setAction(PATROL);
        }
    }

    // ── moving ──

    private void patrol(double speed) {
        Vec3 point = this.loopPoint(this.loop);
        if (this.position().multiply(1, 0, 1).distanceTo(point.multiply(1, 0, 1)) < 14) this.loop += 0.08;
        this.swimTo(point, speed * this.mult());
    }

    // a point on its loop: wandering in and out just off the reef, pushed out a little where the water's shallow
    private Vec3 loopPoint(double a) {
        double f = 1.6 + 0.2 * Math.sin(a * 3 + 1.0);
        for (int i = 0; i < 8; i++) {
            int d = this.depthAt(Math.cos(a) * RX * f, Math.sin(a) * RZ * f);
            if (d < 0 || d >= 8) break;
            f += 0.06;
        }
        return new Vec3(Math.cos(a) * RX * f, this.cruiseY(), Math.sin(a) * RZ * f);
    }

    private void swimTo(Vec3 to, double speed) {
        Vec3 d = to.subtract(this.position());
        if (d.lengthSqr() < 0.25) return;
        Vec3 want = d.normalize().scale(speed);
        Vec3 v = this.getDeltaMovement();
        v = v.add(want.subtract(v).scale(0.2));
        // never up out of the water but when it breaches
        if (this.getY() + this.getBbHeight() > Friendsville.SEA + 1.8 && v.y > 0) v = new Vec3(v.x, 0, v.z);
        // and never down through the sea floor (up over a rise in it)
        double floor = this.floorY();
        if (this.getY() < floor + 0.1 && v.y < 0) v = new Vec3(v.x, 0, v.z);
        if (this.getY() < floor - 0.5 && floor < Friendsville.SEA - 1) v = new Vec3(v.x, Math.max(v.y, 0.08), v.z);
        this.setDeltaMovement(v);
        this.faceAlong(v);
    }

    private void faceAlong(Vec3 v) {
        if (v.horizontalDistanceSqr() < 1.0E-4) return;
        float yaw = (float) (Mth.atan2(v.z, v.x) * 180 / Math.PI) - 90.0F;
        this.setYRot(Mth.approachDegrees(this.getYRot(), yaw, 12.0F));
        this.yBodyRot = this.getYRot();
        this.yHeadRot = this.getYRot();
        this.setXRot((float) (-Mth.atan2(v.y, Math.sqrt(v.horizontalDistanceSqr())) * 180 / Math.PI) * 0.6F);
    }

    // cruising: its back a block under the surface (or on the bottom, where it's shallower)
    private double cruiseY() {
        return Math.max(Friendsville.SEA - 1.0 - this.getBbHeight(), this.floorY());
    }

    // stalking: its fin cutting the surface
    private double finY() {
        return Friendsville.SEA + 1.6 - this.getBbHeight();
    }

    // is it touching them (its body, a little bigger)?
    private boolean touching(Entity e, double grow) {
        return this.getBoundingBox().inflate(grow).intersects(e.getBoundingBox());
    }

    private double floorY() {
        BlockPos.MutableBlockPos p = this.blockPosition().mutable();
        p.setY(Friendsville.SEA - 1);
        while (p.getY() > this.level().getMinY() && this.level().getFluidState(p).is(FluidTags.WATER)) p.move(0, -1, 0);
        return p.getY() + 1;
    }

    // how deep the sea is there (from its top block down), up to 12; -1 where it isn't loaded
    private int depthAt(double x, double z) {
        return depthAt(this.level(), x, z);
    }

    static int depthAt(Level level, double x, double z) {
        BlockPos.MutableBlockPos b = BlockPos.containing(x, Friendsville.SEA, z).mutable();
        if (!level.isLoaded(b)) return -1;
        int d = 0;
        while (d < 12 && level.getFluidState(b).is(FluidTags.WATER)) {
            d++;
            b.move(0, -1, 0);
        }
        return d;
    }

    // where its jaws are
    private Vec3 mouth() {
        Vec3 fwd = Entity.calculateViewVector(0.0F, this.getYRot());
        return this.position().add(fwd.scale(this.getBbWidth() * 0.45)).add(0, this.getBbHeight() * 0.4, 0);
    }

    // ── its prey ──

    private Player victim(ServerLevel level) {
        if (this.prey == null) return null;
        Player p = level.getPlayerByUUID(this.prey);
        return p != null && p.isAlive() ? p : null;
    }

    private void startHunt(Player p) {
        this.prey = p.getUUID();
        this.hunt = 0;
        this.rest = 0;
    }

    // out at sea: swimming or in a boat, over water at least 5 deep, off the island
    static boolean atSea(Player p) {
        if (p.isCreative() || p.isSpectator() || !(p.isInWater() || p.getVehicle() instanceof AbstractBoat)) return false;
        double ex = p.getX() / RX, ez = p.getZ() / RZ;
        if (ex * ex + ez * ez < 1.0) return false;
        return depthAt(p.level(), p.getX(), p.getZ()) >= 5;
    }

    private Player findPrey(ServerLevel level) {
        Player best = null;
        double bestD = HUNT_RANGE * HUNT_RANGE;
        for (Player p : level.players()) {
            double d = p.distanceToSqr(this);
            if (d < bestD && atSea(p) && !this.canoeSafe(p)) {
                best = p;
                bestD = d;
            }
        }
        return best;
    }

    private boolean stillPrey(Player p) {
        return p != null && !this.canoeSafe(p) && p.distanceTo(this) < HUNT_RANGE * 1.5 && (atSea(p) || p.isInWater() && !p.isCreative() && !p.isSpectator());
    }

    // out from the island's middle, flat
    private static Vec3 seaward(Entity e) {
        Vec3 u = new Vec3(e.getX(), 0, e.getZ());
        return u.lengthSqr() < 1 ? new Vec3(0, 0, 1) : u.normalize();
    }

    // at the water's edge: wading in the shallows, in a boat there, or on the beach's sand with the sea a step or
    // three away (not on the dock or a building: only bare sand)
    private boolean edgePrey(ServerLevel level, Player p) {
        if (p.isCreative() || p.isSpectator() || !p.isAlive()) return false;
        if (p.getY() > Friendsville.SEA + 3 || p.getY() < Friendsville.SEA - 4) return false;
        double ex = p.getX() / RX, ez = p.getZ() / RZ;
        if (ex * ex + ez * ez < 0.7 * 0.7) return false;
        if (p.isInWater() || p.getVehicle() instanceof AbstractBoat) return true;
        if (!p.onGround() || !level.getBlockState(p.blockPosition().below()).is(Blocks.SAND)) return false;
        Vec3 u = seaward(p);
        for (int k = 1; k <= 3; k++) {
            if (level.getFluidState(BlockPos.containing(p.getX() + u.x * k, Friendsville.SEA, p.getZ() + u.z * k)).is(FluidTags.WATER)) return true;
        }
        return false;
    }

    // the deep water out from them it charges in from, or null if there's none near
    private Vec3 shoreStage(ServerLevel level, Player p) {
        Vec3 u = seaward(p);
        for (int s = 6; s <= 48; s += 2) {
            if (depthAt(level, p.getX() + u.x * s, p.getZ() + u.z * s) >= 6) return new Vec3(p.getX() + u.x * (s + 5), 0, p.getZ() + u.z * (s + 5));
        }
        return null;
    }

    private Player findShorePrey(ServerLevel level) {
        Player best = null;
        double bestD = SHORE_RANGE * SHORE_RANGE;
        for (Player p : level.players()) {
            double d = p.distanceToSqr(this);
            if (d < bestD && !this.canoeSafe(p) && this.edgePrey(level, p) && this.shoreStage(level, p) != null) {
                best = p;
                bestD = d;
            }
        }
        return best;
    }

    private void goForShore(Player p) {
        this.stage = this.shoreStage((ServerLevel) this.level(), p);
        if (this.stage == null) return;
        this.startHunt(p);
        this.provoked = false;
        this.setAction(SHORE);
    }

    // someone on dry land who shot it: still on the island's edge, near enough, not in creative
    private boolean shooter(Player p) {
        if (p.isCreative() || p.isSpectator() || !p.isAlive() || p.distanceTo(this) > SHORE_RANGE * 1.3) return false;
        double ex = p.getX() / RX, ez = p.getZ() / RZ;
        return ex * ex + ez * ez > 0.5 * 0.5;
    }

    // ── its attacks ──

    // the ram lands: a boat is smashed to pieces (it floats there as its item), the victim's flung up and hurt
    private void smash(ServerLevel level, Player victim) {
        if (victim.getVehicle() instanceof AbstractBoat boat) this.smashBoat(level, victim, boat);
        victim.hurtServer(level, this.damageSources().mobAttack(this), 7.0F * this.mult());
        this.fling(victim, new Vec3(victim.getDeltaMovement().x, 1.1, victim.getDeltaMovement().z));
        this.surface(level);
    }

    // a boat broken: what was in it (a chest boat) and the boat itself float there as items, nothing's lost
    private void smashBoat(ServerLevel level, Player victim, AbstractBoat boat) {
        boat.ejectPassengers();
        if (boat instanceof net.minecraft.world.Container chest) net.minecraft.world.Containers.dropContents(level, boat, chest);
        ItemStack drop = boat.getPickResult();
        if (drop != null && !drop.isEmpty()) boat.spawnAtLocation(level, drop);
        boat.discard();
        level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK,
            Blocks.OAK_PLANKS.defaultBlockState()), victim.getX(), victim.getY() + 0.5, victim.getZ(), 80, 1.5, 0.5, 1.5, 0.3);
        this.sound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 2.0F, 0.6F);
        if (victim instanceof ServerPlayer sp) sp.sendSystemMessage(Component.literal("🦈 The Megalodon SMASHED your boat! Swim for it (your boat's floating there)!")
            .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
    }

    private void fling(Player p, Vec3 v) {
        p.setDeltaMovement(v);
        p.needsSync = true;
        if (p instanceof ServerPlayer sp) sp.connection.send(new ClientboundSetEntityMotionPacket(p));
    }

    // up out of the water in a great splash, then it lies there stunned a moment
    private void surface(ServerLevel level) {
        level.sendParticles(ParticleTypes.SPLASH, this.getX(), Friendsville.SEA + 0.5, this.getZ(), 160, 2.5, 0.5, 2.5, 0.5);
        BossFx.spikes(level, this.random, new Vec3(this.getX(), Friendsville.SEA, this.getZ()), 3.0, 40, 5.0, 0xE8FFFF, 0xFFFFFF);
        this.sound(SoundEvents.GENERIC_SPLASH, 3.0F, 0.5F);
        this.setDeltaMovement(this.getDeltaMovement().multiply(0.3, 0, 0.3));
        this.setAction(DAZED);
    }

    // out of the stun: back after them in the water, round again if they're in a boat, or off if they got away
    private void recover(Player victim) {
        if (this.stillPrey(victim)) {
            if (victim.getVehicle() instanceof AbstractBoat) {
                this.stalkAngle = (float) Math.atan2(this.getZ() - victim.getZ(), this.getX() - victim.getX());
                this.stalkFor = this.frenzied() ? 40 : 70;
                this.setAction(STALK);
            } else {
                this.nextBite = this.tickCount + 15;
                this.setAction(BITE);
            }
        } else this.breakOff(400);
    }

    // out of the sea in a great arc, to come down where they are now
    private void leap(ServerLevel level, Player victim) {
        this.leapFrom = this.position();
        this.leapTo = new Vec3(victim.getX(), Friendsville.SEA - this.getBbHeight() * 0.5, victim.getZ());
        level.sendParticles(ParticleTypes.SPLASH, this.getX(), Friendsville.SEA + 0.5, this.getZ(), 200, 3.0, 0.5, 3.0, 0.6);
        BossFx.spikes(level, this.random, new Vec3(this.getX(), Friendsville.SEA, this.getZ()), 3.5, 40, 7.0, 0xE8FFFF, 0xFFFFFF);
        this.sound(SoundEvents.GENERIC_SPLASH, 4.0F, 0.4F);
        this.sound(SoundEvents.RAVAGER_ROAR, 3.0F, 0.4F);
        this.tellNear(level, 40, Component.literal("IT'S IN THE AIR! GET OUT OF THE RED RING!").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
        this.setAction(LEAP);
    }

    // the crash: everyone near is hurt and flung; boats close by are smashed, further out capsized
    private void land(ServerLevel level) {
        Vec3 c = new Vec3(this.getX(), Friendsville.SEA + 0.5, this.getZ());
        level.sendParticles(ParticleTypes.SPLASH, c.x, c.y, c.z, 300, 4.0, 0.6, 4.0, 0.8);
        level.sendParticles(ParticleTypes.BUBBLE_POP, c.x, c.y, c.z, 80, 4.0, 0.4, 4.0, 0.2);
        BossFx.spikes(level, this.random, c, 6.0, 70, 9.0, 0xE8FFFF, 0xFFFFFF);
        BossFx.ring(level, c, 7.0, 0, 0xE8FFFF, 10, 0.4);
        this.sound(SoundEvents.GENERIC_SPLASH, 5.0F, 0.35F);
        this.sound(SoundEvents.GENERIC_EXPLODE.value(), 2.0F, 0.5F);
        for (Player p : level.players()) {
            if (p.isCreative() || p.isSpectator() || !p.isAlive() || Math.abs(p.getY() - c.y) > 8 || this.canoeSafe(p)) continue;
            double dx = p.getX() - c.x, dz = p.getZ() - c.z, d = Math.sqrt(dx * dx + dz * dz);
            if (d > 9) continue;
            if (p.getVehicle() instanceof AbstractBoat boat) {
                if (d < 4) this.smashBoat(level, p, boat);
                else p.stopRiding();
            }
            p.hurtServer(level, this.damageSources().mobAttack(this), (d < 4 ? 14.0F : 7.0F) * this.mult());
            Vec3 out = d < 0.1 ? new Vec3(1, 0, 0) : new Vec3(dx / d, 0, dz / d);
            this.fling(p, out.scale(1.4 - d * 0.08).add(0, 0.7, 0));
        }
        this.setDeltaMovement(0, -0.3, 0);
        this.setAction(DAZED);
    }

    // jaws clamp shut on them: down they go
    private void grab(ServerLevel level, Player victim) {
        this.dragTaken = 0.0F;
        this.nextDrag = this.tickCount + 400;
        victim.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 90, 0, false, false));
        victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 90, 2, false, false));
        this.sound(SoundEvents.ELDER_GUARDIAN_CURSE, 2.0F, 0.4F);
        if (victim instanceof ServerPlayer sp) sp.sendSystemMessage(Component.literal("🦈 The Megalodon has you in its jaws! HIT IT to break free!")
            .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        String name = victim.getGameProfile().name();
        for (ServerPlayer p : level.players()) {
            if (p != victim && p.distanceToSqr(this) < 48 * 48)
                p.sendSystemMessage(Component.literal("🦈 The Megalodon is dragging " + name + " under! Hit it to make it let go!").withStyle(ChatFormatting.RED));
        }
        this.setAction(DRAG);
    }

    // keeps them in its jaws
    private void hold(Player victim) {
        Vec3 to = this.mouth().subtract(0, victim.getBbHeight() * 0.5, 0);
        if (victim.position().distanceToSqr(to) > 16) victim.teleportTo(to.x, to.y, to.z);
        else this.fling(victim, to.subtract(victim.position()).scale(0.6));
    }

    // lets go: hit hard enough, it's stunned (and they shoot up); otherwise it spits them out and comes again
    private void letGo(ServerLevel level, Player victim, boolean beaten) {
        this.setXRot(0.0F);
        if (victim != null && victim.isAlive()) {
            victim.removeEffect(MobEffects.SLOWNESS);
            this.fling(victim, new Vec3(0, beaten ? 1.0 : 0.6, 0));
        }
        if (beaten) {
            this.tellNear(level, 48, Component.literal("It let go!").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), true);
            this.surface(level);
        } else if (victim != null && victim.isAlive()) {
            this.nextBite = this.tickCount + 40;
            this.setAction(BITE);
        } else this.breakOff(600);
    }

    // the lunge lands: a bite, and they're dragged off the beach into the sea; it's beached a moment
    private void shoreBite(ServerLevel level, Player victim) {
        if (victim.getVehicle() instanceof AbstractBoat boat) this.smashBoat(level, victim, boat);
        victim.hurtServer(level, this.damageSources().mobAttack(this), 10.0F * this.mult());
        this.fling(victim, seaward(victim).scale(1.4).add(0, 0.5, 0));
        this.sound(SoundEvents.EVOKER_FANGS_ATTACK, 2.5F, 0.4F);
        this.sound(SoundEvents.GENERIC_SPLASH, 3.0F, 0.5F);
        level.sendParticles(ParticleTypes.SPLASH, victim.getX(), victim.getY() + 0.5, victim.getZ(), 100, 1.5, 0.5, 1.5, 0.4);
        if (victim instanceof ServerPlayer sp) sp.sendSystemMessage(Component.literal("🦈 The Megalodon came up out of the water and dragged you in!")
            .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        this.setDeltaMovement(Vec3.ZERO);
        this.setAction(DAZED);
    }

    // whoever shot it from the beach: jaws shut on them and they're hauled out to sea (DRAG, `haul` first)
    private void snatch(ServerLevel level, Player victim) {
        victim.hurtServer(level, this.damageSources().mobAttack(this), 6.0F * this.mult());
        this.sound(SoundEvents.EVOKER_FANGS_ATTACK, 2.5F, 0.4F);
        this.sound(SoundEvents.GENERIC_SPLASH, 3.0F, 0.5F);
        level.sendParticles(ParticleTypes.SPLASH, victim.getX(), victim.getY() + 0.5, victim.getZ(), 100, 1.5, 0.5, 1.5, 0.4);
        this.tellNear(level, 64, Component.literal("🦈 It came out of the water for " + victim.getGameProfile().name() + "!").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), false);
        this.provoked = false;
        this.grab(level, victim);
        this.haul = HAUL_TICKS;
    }

    private void dunDun(ServerLevel level, Player victim) {
        level.playSound(null, victim.blockPosition(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.HOSTILE, 2.0F, 0.5F);
        level.playSound(null, victim.blockPosition(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.HOSTILE, 2.0F, 0.53F);
    }

    private void breakOff(int restTicks) {
        this.prey = null;
        this.provoked = false;
        this.rest = restTicks;
        this.setXRot(0.0F);
        // back on its loop from where it is (not across the island)
        this.loop = Math.atan2(this.getZ() / RZ, this.getX() / RX);
        this.setAction(RETREAT);
    }

    private void tellNear(ServerLevel level, double range, Component message, boolean overlay) {
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(this) > range * range) continue;
            if (overlay) p.sendOverlayMessage(message);
            else p.sendSystemMessage(message);
        }
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(), sound, SoundSource.HOSTILE, volume, pitch);
    }

    // half its health gone: the frenzy (once, till it's healed right up again)
    private void frenzy(ServerLevel level) {
        this.entityData.set(FRENZY, true);
        this.sound(SoundEvents.RAVAGER_ROAR, 4.0F, 0.35F);
        this.sound(SoundEvents.ELDER_GUARDIAN_CURSE, 2.0F, 0.5F);
        level.sendParticles(new DustParticleOptions(0x9A0A0A, 3.0F), this.getX(), Friendsville.SEA + 0.6, this.getZ(), 120, 6.0, 0.4, 6.0, 0.0);
        this.tellNear(level, 64, Component.literal("🩸 The water turns red. The Megalodon is in a FRENZY!").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), false);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        // only players (and their pets, their arrows, the Megalodon Pup's rider) can hurt it: not the sea's pufferfish and
        // their poison, guardians, the blocks it glides through, drowning, fire... (/kill still works)
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !byPlayer(source)) return false;
        // stunned, it's wide open
        if (this.action() == DAZED) damage *= 1.5F;
        // arrows crawl through water and would barely scratch it: a hit counts for at least 6 (tridents fly true anyway)
        if (source.is(DamageTypeTags.IS_PROJECTILE) && source.getEntity() instanceof Player) damage = Math.max(damage, 6.0F);
        boolean hurt = super.hurtServer(level, source, damage);
        if (!hurt || !this.isAlive()) return hurt;
        this.lastHit = this.tickCount;
        if (this.action() == DRAG) this.dragTaken += damage;
        if (!this.frenzied() && this.getHealth() < this.getMaxHealth() * 0.5F) this.frenzy(level);
        // whoever hurt it loses the canoe's protection for a while
        if (source.getEntity() instanceof Player hitter) this.angeredBy.put(hitter.getUUID(), this.tickCount);
        // hurt while it's minding its own business: it comes for whoever did it (out at sea, or at the water's edge)
        if (source.getEntity() instanceof Player p && !this.hunting()) {
            if (atSea(p) || p.isInWater()) {
                this.startHunt(p);
                this.setAction(DIVE);
            } else if (this.edgePrey(level, p)) this.goForShore(p);
            else if (this.shooter(p)) {
                // shot from the beach or a cliff: it charges in at them, and if they're out of reach it beaches itself
                this.goForShore(p);
                if (this.action() == SHORE) this.provoked = true;
            }
        }
        return hurt;
    }

    private static boolean byPlayer(DamageSource source) {
        Entity e = source.getEntity();
        if (e instanceof Player) return true;
        return e instanceof net.minecraft.world.entity.OwnableEntity pet && pet.getOwner() instanceof Player;
    }

    // ── the one shark ──
    // (/admin friendsville megalodon) a new one at `at` (the old one, if any, goes): false if `at` isn't deep water
    public static boolean summon(ServerLevel level, BlockPos at) {
        if (!level.getFluidState(at).is(FluidTags.WATER) || !level.getFluidState(at.below(2)).is(FluidTags.WATER)) return false;
        for (Entity e : level.getEntities(ModEntities.MEGALODON.get(), e -> true)) e.discard();
        IslandData.get(level.getServer()).sharkDown(-1000000L);
        Megalodon shark = ModEntities.MEGALODON.get().create(level, EntitySpawnReason.COMMAND);
        if (shark == null) return false;
        shark.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0F, 0.0F);
        shark.loop = Math.atan2(at.getZ() / RZ, at.getX() / RX);
        shark.lungeRest = 0;
        current = shark.getUUID();
        level.addFreshEntity(shark);
        return true;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 100 != 47) return;
        ServerLevel level = Friendsville.level(event.getServer());
        if (level == null || level.players().isEmpty()) return;
        for (Entity e : level.getEntities(ModEntities.MEGALODON.get(), e -> true)) {
            if (current == null) current = e.getUUID();
            if (e.getUUID().equals(current)) return;
        }
        IslandData data = IslandData.get(event.getServer());
        if (level.getGameTime() - data.sharkDown() < RESPAWN) return;
        // a new one, out on its loop, where someone's chunks are loaded
        for (ServerPlayer p : level.players()) {
            double a = Math.atan2(p.getZ() / RZ, p.getX() / RX);
            BlockPos at = BlockPos.containing(Math.cos(a) * RX * 1.7, Friendsville.SEA - 7, Math.sin(a) * RZ * 1.7);
            if (!level.isLoaded(at) || !level.getFluidState(at).is(FluidTags.WATER)) continue;
            Megalodon shark = ModEntities.MEGALODON.get().create(level, EntitySpawnReason.EVENT);
            if (shark == null) return;
            shark.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0F, 0.0F);
            shark.loop = a;
            current = shark.getUUID();
            level.addFreshEntity(shark);
            return;
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level() instanceof ServerLevel level) {
            IslandData.get(level.getServer()).sharkDown(level.getGameTime());
            current = null;
            String who = source.getEntity() instanceof Player p ? p.getGameProfile().name() : "Someone";
            com.alexh.capitalism.core.Notices.broadcast(level.getServer(), com.alexh.capitalism.core.Notices.Kind.FRIENDSVILLE, Component.literal("🦈 " + who + " killed the Megalodon off Friendsville and pulled out a Meg Tooth! The sea's safe... for now.")
                .withStyle(ChatFormatting.AQUA), false);
        }
    }

    // its loot drops where it died (the middle of its body; if that's in the sand, say beached, at the surface over it)
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        Vec3 at = this.position().add(0, this.getBbHeight() * 0.5, 0);
        BlockPos in = BlockPos.containing(at);
        if (!level.getBlockState(in).isAir() && !level.getFluidState(in).is(FluidTags.WATER))
            at = new Vec3(this.getX(), Math.max(at.y, Friendsville.SEA + 1), this.getZ());
        this.drop(level, at, new ItemStack(ModItems.MEG_TOOTH.get()));
        for (ItemStack gold : GoldMoney.toStacks(GoldMoney.fromGold(50))) this.drop(level, at, gold);
        this.drop(level, at, new ItemStack(ModItems.FRIENDSHIP_TOKEN.get(), 4));
        this.drop(level, at, new ItemStack(Items.PRISMARINE_SHARD, 8 + this.random.nextInt(9)));
        this.drop(level, at, new ItemStack(Items.PRISMARINE_CRYSTALS, 4 + this.random.nextInt(5)));
        if (this.random.nextFloat() < 0.35F) this.drop(level, at, new ItemStack(Items.HEART_OF_THE_SEA));
        if (this.random.nextFloat() < 0.10F) this.drop(level, at, new ItemStack(ModItems.CARD_PACK_LEGENDARY.get()));
    }

    private void drop(ServerLevel level, Vec3 at, ItemStack stack) {
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, stack);
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
    }

    // ── what it ignores ──

    @Override
    public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource damageSource) {
        return false;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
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
    public boolean isPushable() {
        return false;
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossBar.removePlayer(player);
    }

    @Override
    public void remove(RemovalReason reason) {
        this.bossBar.removeAllPlayers();
        super.remove(reason);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.GUARDIAN_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ELDER_GUARDIAN_DEATH;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putDouble("loop", this.loop);
        output.putBoolean("frenzy", this.frenzied());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.loop = input.getDoubleOr("loop", 0.0);
        this.entityData.set(FRENZY, input.getBooleanOr("frenzy", false));
    }
}
