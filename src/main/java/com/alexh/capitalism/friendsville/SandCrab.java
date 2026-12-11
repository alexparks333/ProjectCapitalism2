package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.core.ModItems;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.event.BossFx;
import com.alexh.capitalism.orders.Friendsville;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

// The Sand Crab (Friendsville.md > The Sand Crab): the giant, furious crab living in the island's core, under the
// fountain (IslandFountain's den; SandCrabDen spawns it). A boss: health bar, SCALE 2.2x (near five blocks across),
// armoured. It scuttles at whoever's nearest and, every few seconds, does one of its moves (ACTION, synced: the model
// poses from it):
//   SNAP     - both claws open wide, then crash shut on everything in front of it
//   SLAM     - rears up with both claws high and pounds the sand: three rings of shockwave roll out; JUMP them
//   BURROW   - digs down out of sight, a circle of churning sand races under someone, and it bursts up there,
//              flinging them into the air
//   WHIRL    - claws out, it spins like a top across the den, battering all it touches
//   BUBBLES  - froths, marks where everyone stands with a ring of foam, and bubbles burst there (slowing)
//   RAGE     - once, at half health: a roar that blasts everyone back, and from then on it's faster and its shell glows
// It never leaves the den (wanders out: back it goes), heals up when everyone's gone, never despawns. Its drop: 60 gold,
// 5 Friendship Tokens, nautilus shells, maybe a Heart of the Sea. Then the den is quiet for a while (SandCrabDen).
public class SandCrab extends Monster {

    public static final int IDLE = 0, SNAP = 1, SLAM = 2, BURROW = 3, WHIRL = 4, BUBBLES = 5, RAGE = 6;
    // how long each move takes
    static final int SNAP_T = 26, SLAM_T = 44, BURROW_T = 80, WHIRL_T = 70, BUBBLES_T = 36, RAGE_T = 40;
    // BURROW's moments: down by 18, out of sight until UNDER, bursts up at UP
    public static final int BURROW_DOWN = 18, BURROW_UP = 62;
    static final int SAND = 0xE8C878, FOAM = 0xDFF6FF, GLOW = 0xFF9A30;

    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(SandCrab.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION_TICKS = SynchedEntityData.defineId(SandCrab.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ENRAGED = SynchedEntityData.defineId(SandCrab.class, EntityDataSerializers.BOOLEAN);

    private final ServerBossEvent bossBar = new ServerBossEvent(java.util.UUID.randomUUID(),
        Component.literal("The Sand Crab").withStyle(s -> s.withColor(TextColor.fromRgb(0xF0B050)).withBold(true)),
        BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10);
    // the fountain it lives under (IslandFountain): its den is round it, DEN_Y down
    private BlockPos home;
    private int cooldown = 60;
    private int lastMove = -1;
    private int alone;
    // can't be hurt (underground, roaring)
    private boolean shielded;
    // BURROW: where it'll come up; BUBBLES: where the bubbles burst
    private Vec3 burrowTo;
    private final List<Vec3> marks = new ArrayList<>();

    public SandCrab(EntityType<? extends SandCrab> type, Level level) {
        super(type, level);
        this.xpReward = 150;
        this.setPersistenceRequired();
        // sized before its SCALE attribute existed: size it now (or the hitbox stays small)
        this.refreshDimensions();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 450.0)
            .add(Attributes.ATTACK_DAMAGE, 10.0)
            .add(Attributes.ARMOR, 14.0)
            .add(Attributes.ARMOR_TOUGHNESS, 4.0)
            .add(Attributes.MOVEMENT_SPEED, 0.3)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
            .add(Attributes.FOLLOW_RANGE, 40.0)
            .add(Attributes.STEP_HEIGHT, 1.5)
            .add(Attributes.SCALE, 2.2);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
        super.defineSynchedData(entityData);
        entityData.define(ACTION, IDLE);
        entityData.define(ACTION_TICKS, 0);
        entityData.define(ENRAGED, false);
    }

    public int action() {
        return this.entityData.get(ACTION);
    }

    public int actionTicks() {
        return this.entityData.get(ACTION_TICKS);
    }

    public boolean enraged() {
        return this.entityData.get(ENRAGED);
    }

    void setAction(int action) {
        this.entityData.set(ACTION, action);
        this.entityData.set(ACTION_TICKS, 0);
    }

    public void home(BlockPos fountain) {
        this.home = fountain;
    }

    // ── each tick ──

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.clientEffects();
            return;
        }
        ServerLevel level = (ServerLevel) this.level();
        this.entityData.set(ACTION_TICKS, this.actionTicks() + 1);
        if (this.tickCount % 10 == 0) this.tickBar(level);
        this.tickHome(level);
    }

    private void clientEffects() {
        if (this.enraged() && this.random.nextInt(3) == 0) {
            this.level().addParticle(ParticleTypes.FLAME, this.getRandomX(0.8), this.getY() + this.getBbHeight() * (0.5 + this.random.nextDouble() * 0.4), this.getRandomZ(0.8), 0, 0.02, 0);
        }
        if (this.action() == IDLE && this.walkAnimation.speed() > 0.1F && this.random.nextInt(2) == 0) {
            this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.getRandomX(1.0), this.getY() + 0.1, this.getRandomZ(1.0), 0, 0.05, 0);
        }
    }

    private void tickBar(ServerLevel level) {
        this.bossBar.setProgress(this.getHealth() / this.getMaxHealth());
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(this) < 40 * 40) this.bossBar.addPlayer(p);
            else this.bossBar.removePlayer(p);
        }
    }

    // it stays in its den: out of it, back it goes; with nobody about for 30 seconds, it heals up and settles down
    private void tickHome(ServerLevel level) {
        if (this.home == null) return;
        if (this.tickCount % 20 == 0 && !IslandFountain.inDen(this.home, this.position()) && this.action() != BURROW) {
            BlockPos spot = IslandFountain.crabSpot(this.home);
            this.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        }
        if (this.tickCount % 20 != 0) return;
        boolean anyone = false;
        for (ServerPlayer p : level.players()) if (!p.isSpectator() && !p.isCreative() && IslandFountain.inDen(this.home, p.position())) anyone = true;
        this.alone = anyone ? 0 : this.alone + 20;
        if (this.alone >= 600 && this.getHealth() < this.getMaxHealth()) {
            this.setHealth(this.getMaxHealth());
            this.setTarget(null);
        }
    }

    // ── its moves ──

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        LivingEntity target = this.getTarget();
        if (target != null && (!target.isAlive() || target instanceof Player p && (p.isCreative() || p.isSpectator())
            || this.home != null && !IslandFountain.inDen(this.home, target.position()))) {
            this.setTarget(null);
            target = null;
        }
        int a = this.action();
        int t = this.actionTicks();
        if (a != IDLE) {
            this.getNavigation().stop();
            this.doMove(level, a, t, target);
            return;
        }
        if (target == null) return;
        // scuttle at them
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (this.tickCount % 8 == 0) this.getNavigation().moveTo(target, this.enraged() ? 1.35 : 1.1);
        // half health: the rage, once
        if (!this.enraged() && this.getHealth() < this.getMaxHealth() * 0.5F) {
            this.start(RAGE);
            return;
        }
        if (--this.cooldown > 0) return;
        double d = this.distanceTo(target);
        List<Integer> can = new ArrayList<>();
        if (d < 5.5) can.add(SNAP);
        if (d < 9) can.add(SLAM);
        if (d > 5) can.add(BURROW);
        can.add(WHIRL);
        if (d > 4) can.add(BUBBLES);
        if (can.size() > 1) can.remove(Integer.valueOf(this.lastMove));
        this.start(can.get(this.random.nextInt(can.size())));
    }

    private void start(int move) {
        this.setAction(move);
        this.lastMove = move;
        this.getNavigation().stop();
        switch (move) {
            case SNAP -> this.sound(SoundEvents.TURTLE_EGG_CRACK, 2.0F, 0.5F);
            case SLAM -> this.sound(SoundEvents.RAVAGER_ROAR, 1.6F, 1.4F);
            case BURROW -> this.sound(SoundEvents.SNIFFER_DIGGING, 2.0F, 0.6F);
            case WHIRL -> this.sound(SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.6F, 0.6F);
            case BUBBLES -> this.sound(SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 2.5F, 0.6F);
            case RAGE -> {
                this.entityData.set(ENRAGED, true);
                this.sound(SoundEvents.RAVAGER_ROAR, 3.0F, 0.6F);
            }
            default -> {
            }
        }
    }

    private void finish() {
        this.setAction(IDLE);
        this.cooldown = (this.enraged() ? 30 : 50) + this.random.nextInt(30);
        this.setInvisible(false);
        this.shielded = (false);
    }

    private void doMove(ServerLevel level, int a, int t, LivingEntity target) {
        switch (a) {
            case SNAP -> this.snap(level, t, target);
            case SLAM -> this.slam(level, t);
            case BURROW -> this.burrow(level, t, target);
            case WHIRL -> this.whirl(level, t, target);
            case BUBBLES -> this.bubbles(level, t);
            case RAGE -> this.rage(level, t);
            default -> this.finish();
        }
    }

    // SNAP: claws wide (turning to face them), then shut on a cone in front
    private void snap(ServerLevel level, int t, LivingEntity target) {
        if (t < 12 && target != null) this.face(target);
        Vec3 front = this.position().add(this.forward().scale(2.6));
        if (t < 14) BossFx.ring(level, front, 2.6, 18, 0xFF5030, 2, 0.1);
        if (t == 14) {
            this.sound(SoundEvents.ANVIL_LAND, 1.4F, 1.6F);
            BossFx.burst(level, this.random, front.add(0, 1, 0), 20, 2.0, 0xFFE0C0, 5);
            this.hurtAround(level, front, 2.8, this.enraged() ? 16 : 13, 1.2, 0.4, null);
        }
        if (t >= SNAP_T) this.finish();
    }

    // SLAM: rear up, pound the sand; three rings roll out. Airborne players aren't hit.
    private void slam(ServerLevel level, int t) {
        Vec3 at = this.position();
        if (t < 20) BossFx.ring(level, at, 3.0 + t * 0.4, 30, 0xFFB050, 2, 0.1);
        for (int k = 0; k < 3; k++) {
            int when = 20 + k * 7;
            if (t == when) {
                this.sound(SoundEvents.GENERIC_EXPLODE.value(), 1.0F, 0.6F + k * 0.15F);
                BossFx.wave(level, at, 1.0, 12.0, 10, 48, new double[][]{{0.1, SAND}, {0.5, 0xFFD890}});
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), at.x, at.y + 0.2, at.z, 50, 3.0, 0.2, 3.0, 0.2);
            }
            // the wave passes everyone from 2 to 12 blocks out over its 10 ticks: hit those standing on the ground in it
            if (t >= when && t < when + 10) {
                double r0 = 1.0 + (t - when) * 1.1, r1 = r0 + 1.4;
                for (LivingEntity e : this.foesNear(level, at, r1)) {
                    double d = e.position().distanceTo(at);
                    if (d >= r0 - 0.6 && d <= r1 && e.onGround() && e.hurtTime == 0) this.hit(level, e, this.enraged() ? 9 : 7, at, 0.6, 0.55);
                }
            }
        }
        if (t >= SLAM_T) this.finish();
    }

    // BURROW: sink, race unseen under the target, burst up beneath them
    private void burrow(ServerLevel level, int t, LivingEntity target) {
        if (t < BURROW_DOWN) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.getX(), this.getY() + 0.3, this.getZ(), 12, 1.5, 0.3, 1.5, 0.15);
            return;
        }
        if (t == BURROW_DOWN) {
            this.setInvisible(true);
            this.shielded = (true);
            this.burrowTo = target != null ? target.position() : this.position();
        }
        if (t < BURROW_UP) {
            // the churning sand follows its target, then sets where it'll come up
            if (target != null && t < BURROW_UP - 14) this.burrowTo = target.position();
            if (this.burrowTo != null) {
                BossFx.ring(level, this.burrowTo, 3.2, 26, t < BURROW_UP - 14 ? SAND : 0xFF6030, 2, 0.1);
                if (t % 3 == 0) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.burrowTo.x, this.burrowTo.y + 0.2, this.burrowTo.z, 10, 1.6, 0.1, 1.6, 0.1);
                if (t % 10 == 0) this.level().playSound(null, this.burrowTo.x, this.burrowTo.y, this.burrowTo.z, SoundEvents.SNIFFER_DIGGING, SoundSource.HOSTILE, 1.5F, 0.5F);
            }
            return;
        }
        if (t == BURROW_UP) {
            Vec3 up = this.burrowTo != null ? this.burrowTo : this.position();
            this.teleportTo(up.x, up.y, up.z);
            this.setInvisible(false);
            this.shielded = (false);
            this.sound(SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 0.8F);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), up.x, up.y + 0.5, up.z, 120, 2.0, 1.0, 2.0, 0.4);
            BossFx.spikes(level, this.random, up, 3.0, 30, 4.0, SAND, 0xFFFFFF);
            this.hurtAround(level, up, 3.4, this.enraged() ? 15 : 12, 0.4, 1.25, null);
        }
        if (t >= BURROW_T) this.finish();
    }

    // WHIRL: a spinning top of claws, across the den after its target
    private void whirl(ServerLevel level, int t, LivingEntity target) {
        if (t < 12) return;
        this.setYRot(this.getYRot() + 40.0F);
        this.yBodyRot = this.getYRot();
        if (target != null) {
            Vec3 to = target.position().subtract(this.position()).multiply(1, 0, 1);
            if (to.lengthSqr() > 1) {
                to = to.normalize().scale(this.enraged() ? 0.34 : 0.26);
                this.setDeltaMovement(to.x, this.getDeltaMovement().y, to.z);
            }
        }
        if (t % 2 == 0) BossFx.ring(level, this.position(), 3.6, 24, t % 4 == 0 ? SAND : 0xFFE6B0, 3, 0.4 + (t % 6) * 0.3);
        if (t % 8 == 0) {
            this.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, 0.7F);
            this.hurtAround(level, this.position(), 3.6, this.enraged() ? 7 : 5, 0.9, 0.3, null);
        }
        if (t >= WHIRL_T) {
            this.setDeltaMovement(Vec3.ZERO);
            this.finish();
        }
    }

    // BUBBLES: rings of foam under everyone near, then the bubbles burst there
    private void bubbles(ServerLevel level, int t) {
        if (t == 8) {
            this.marks.clear();
            for (LivingEntity e : this.foesNear(level, this.position(), 22)) if (e instanceof Player) this.marks.add(e.position());
            if (this.marks.isEmpty() && this.getTarget() != null) this.marks.add(this.getTarget().position());
        }
        if (t > 8 && t < 26) for (Vec3 m : this.marks) {
            BossFx.ring(level, m, 2.2, 18, FOAM, 2, 0.1);
            BossFx.line(level, this.position().add(0, 2.2, 0), m.add(0, 0.3, 0), 0, 0x9ADCF8, 2);
        }
        if (t == 26) for (Vec3 m : this.marks) {
            level.sendParticles(ParticleTypes.BUBBLE_POP, m.x, m.y + 0.6, m.z, 40, 1.2, 0.6, 1.2, 0.05);
            level.sendParticles(ParticleTypes.SPLASH, m.x, m.y + 0.8, m.z, 60, 1.2, 0.4, 1.2, 0.2);
            BossFx.burst(level, this.random, m.add(0, 0.8, 0), 18, 2.4, FOAM, 5);
            this.level().playSound(null, m.x, m.y, m.z, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.HOSTILE, 2.0F, 0.6F);
            this.hurtAround(level, m, 2.3, this.enraged() ? 9 : 7, 0.2, 0.5,
                e -> e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1), this));
        }
        if (t >= BUBBLES_T) this.finish();
    }

    // RAGE: a roar that blasts everyone back; then it's enraged for good
    private void rage(ServerLevel level, int t) {
        this.shielded = (t < RAGE_T);
        if (t == 14) {
            BossFx.wave(level, this.position(), 1.0, 16.0, 14, 60, new double[][]{{0.4, GLOW}, {1.2, 0xFFE070}});
            BossFx.burst(level, this.random, this.position().add(0, 2, 0), 40, 4, GLOW, 8);
            this.hurtAround(level, this.position(), 9, 6, 2.0, 0.7, null);
            for (ServerPlayer p : level.players()) if (p.distanceTo(this) < 40) {
                p.sendSystemMessage(Component.literal("🦀 The Sand Crab's shell glows red hot. It's furious!").withStyle(ChatFormatting.GOLD));
            }
        }
        if (t >= RAGE_T) this.finish();
    }

    // ── helpers ──

    private Vec3 forward() {
        float yaw = this.getYRot() * ((float) Math.PI / 180F);
        return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    private void face(LivingEntity target) {
        Vec3 to = target.position().subtract(this.position());
        float yaw = (float) (Math.atan2(to.z, to.x) * 180 / Math.PI) - 90.0F;
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
    }

    private boolean isFoe(LivingEntity e) {
        if (e == this || !e.isAlive() || e instanceof SandCrab) return false;
        return !(e instanceof Player p) || !p.isCreative() && !p.isSpectator();
    }

    private List<LivingEntity> foesNear(ServerLevel level, Vec3 at, double range) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(range + 1, 3, range + 1),
            e -> this.isFoe(e) && e.position().distanceTo(at) <= range + e.getBbWidth() * 0.5);
    }

    private void hit(ServerLevel level, LivingEntity e, float damage, Vec3 from, double push, double up) {
        e.hurtServer(level, this.damageSources().mobAttack(this), damage);
        Vec3 away = e.position().subtract(from).multiply(1, 0, 1);
        if (away.lengthSqr() < 0.01) away = new Vec3(this.random.nextDouble() - 0.5, 0, this.random.nextDouble() - 0.5);
        away = away.normalize().scale(push);
        e.push(away.x, up, away.z);
        e.needsSync = true;
    }

    private void hurtAround(ServerLevel level, Vec3 at, double range, float damage, double push, double up, java.util.function.Consumer<LivingEntity> also) {
        for (LivingEntity e : this.foesNear(level, at, range)) {
            this.hit(level, e, damage, at, push, up);
            if (also != null) also.accept(e);
        }
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(), sound, SoundSource.HOSTILE, volume, pitch);
    }

    // ── hurt, death, loot ──

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.shielded) return false;
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.getX(), this.getY() + 1.5, this.getZ(), 10, 1.0, 0.6, 1.0, 0.1);
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level() instanceof ServerLevel level) {
            IslandData.get(level.getServer()).crabDown(level.getGameTime());
            String who = source.getEntity() instanceof Player p ? p.getGameProfile().name() : "Someone";
            level.getServer().getPlayerList().broadcastSystemMessage(Component.literal("🦀 " + who + " and friends beat the Sand Crab under Friendsville's fountain!")
                .withStyle(ChatFormatting.GOLD), false);
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        for (ItemStack gold : GoldMoney.toStacks(GoldMoney.fromGold(60))) this.spawnAtLocation(level, gold);
        this.spawnAtLocation(level, new ItemStack(ModItems.FRIENDSHIP_TOKEN.get(), 5));
        this.spawnAtLocation(level, new ItemStack(Items.NAUTILUS_SHELL, 2 + this.random.nextInt(4)));
        this.spawnAtLocation(level, new ItemStack(ModItems.PINEAPPLE.get(), 4 + this.random.nextInt(5)));
        if (this.random.nextFloat() < 0.3F) this.spawnAtLocation(level, new ItemStack(Items.HEART_OF_THE_SEA));
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.getX(), this.getY() + 1, this.getZ(), 200, 2.0, 1.0, 2.0, 0.3);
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
    protected SoundEvent getAmbientSound() {
        return SoundEvents.TURTLE_AMBIENT_LAND;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.TURTLE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.TURTLE_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.4F;
    }

    @Override
    protected float getSoundVolume() {
        return 2.0F;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (this.home != null) output.putLong("home", this.home.asLong());
        output.putBoolean("enraged", this.enraged());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        long h = input.getLongOr("home", Long.MIN_VALUE);
        this.home = h == Long.MIN_VALUE ? null : BlockPos.of(h);
        this.entityData.set(ENRAGED, input.getBooleanOr("enraged", false));
        // (a burrow cut short by a save: back up)
        this.setInvisible(false);
        this.shielded = (false);
    }

    static boolean inFriendsville(Level level) {
        return level.dimension() == Friendsville.KEY;
    }
}
