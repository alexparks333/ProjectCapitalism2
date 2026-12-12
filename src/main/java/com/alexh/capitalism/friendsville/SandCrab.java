package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.core.ModItems;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.event.BossFx;
import com.alexh.capitalism.orders.Friendsville;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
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
// poses from it, client/SandCrabModel; every move's timing is in the constants below, which the model reads too):
//   SNAP    - a claw cocks back wide and crashes shut in front of it, then the other (and, enraged, both together)
//   SLAM    - rears up with both claws high and pounds the sand three times (four enraged): shockwaves roll out; JUMP them
//   BURROW  - digs down; its eyes poke up out of the sand and race after someone; it bursts up under them. HIT ITS
//             EYES while it's under and it pops up dizzy where it is
//   WHIRL   - winds up and spins like a top across the den, battering all it touches, then reels about DIZZY
//   BUBBLES - froths, marks where everyone stands with foam, and geysers burst there (twice enraged)
//   GRAB    - cocks a claw back and lunges: caught, you're held up high and shaken, then hurled across the den.
//             Hit it hard enough (30) and it drops you and staggers DIZZY
//   RAGE    - once, at half health: stamps, roars a blast that throws everyone back, its shell cracks with fire;
//             from then on it's faster, hits harder, rests less and every move has more to it
//   DIZZY   - after a whirl, a poked eye or a broken grab: reeling, eyes spinning, and it takes 1.5x damage
// It never leaves the den (wanders out: back it goes), heals up when everyone's gone, never despawns. Its drop: 60 gold,
// 5 Friendship Tokens, nautilus shells, pineapples, maybe a Heart of the Sea. Then the den is quiet a while (SandCrabDen).
public class SandCrab extends Monster {

    public static final int IDLE = 0, SNAP = 1, SLAM = 2, BURROW = 3, WHIRL = 4, BUBBLES = 5, RAGE = 6, GRAB = 7, HOLD = 8, DIZZY = 9;
    // SNAP: its claws shut at these ticks (the right claw, the left, then enraged both)
    public static final int SNAP_A = 14, SNAP_B = 26, SNAP_BOTH = 40;
    // SLAM: reared by SLAM_REAR, pounds every SLAM_GAP ticks from SLAM_FIRST
    public static final int SLAM_REAR = 14, SLAM_FIRST = 18, SLAM_GAP = 8;
    // BURROW: under by BURROW_DOWN, sets where it'll come up at BURROW_LOCK, bursts up at BURROW_UP
    public static final int BURROW_DOWN = 18, BURROW_LOCK = 48, BURROW_UP = 62, BURROW_T = 78;
    // WHIRL: winding up until WHIRL_SPIN, spinning until WHIRL_T
    public static final int WHIRL_SPIN = 14, WHIRL_T = 62;
    // BUBBLES: froth, the marks at BUBBLE_MARK, the burst at BUBBLE_BURST (enraged, again BUBBLE_AGAIN later)
    public static final int BUBBLE_MARK = 12, BUBBLE_BURST = 30, BUBBLE_AGAIN = 18;
    // GRAB: cocked until GRAB_LUNGE, lunging until GRAB_MISS; HOLD: shaken until HOLD_THROW, hurled then
    public static final int GRAB_LUNGE = 12, GRAB_MISS = 19, GRAB_T = 32, HOLD_THROW = 40, HOLD_T = 52;
    public static final int RAGE_ROAR = 16, RAGE_T = 44;
    // MEND: shot 10 times in 30 seconds, it digs down out of reach, heals a little (half of one of its bar's ten
    // notches) and bursts up somewhere else in the den
    public static final int MEND = 10, MEND_DOWN = 18, MEND_UP = 74, MEND_T = 90;
    static final int MEND_ARROWS = 10, MEND_WINDOW = 30 * 20;
    static final float MEND_HEAL = 22.5F;
    // BURROW: the silverfish it brings up with it when it bursts out (tagged, so SandCrabDen lets them be; a minute each)
    public static final String BROOD = "capitalism_crab_brood";
    static final int BROOD_COUNT = 5, BROOD_LIFE = 60 * 20;
    static final int SAND = 0xE8C878, FOAM = 0xDFF6FF, GLOW = 0xFF9A30, WARN = 0xFF5030, STAR = 0xFFE860;
    static final float HOLD_BREAK = 30.0F;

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
    // can't be hurt (roaring)
    private boolean shielded;
    // BURROW: where it'll come up; BUBBLES: where the geysers burst
    private Vec3 burrowTo;
    private final List<Vec3> marks = new ArrayList<>();
    // HOLD: who's in its claw, and how hard it's been hit since
    private Player held;
    private float holdTaken;
    // DIZZY: for how long
    private int dizzyFor = 40;
    // MEND: when it was last shot (players' arrows and other projectiles), and whether it's had enough
    private final java.util.ArrayDeque<Integer> shots = new java.util.ArrayDeque<>();
    private boolean wantsMend;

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

    // the moves' lengths, enraged or not (the model reads these too)
    public static int snapLength(boolean enraged) {
        return (enraged ? SNAP_BOTH : SNAP_B) + 12;
    }

    public static int slams(boolean enraged) {
        return enraged ? 4 : 3;
    }

    public static int slamLength(boolean enraged) {
        return SLAM_FIRST + (slams(enraged) - 1) * SLAM_GAP + 14;
    }

    public static int bubbleLength(boolean enraged) {
        return BUBBLE_BURST + (enraged ? BUBBLE_AGAIN : 0) + 12;
    }

    // under the sand, only its eyes showing (BURROW between going down and coming up): a small target
    public boolean underground() {
        return this.action() == BURROW && this.actionTicks() >= BURROW_DOWN && this.actionTicks() < BURROW_UP;
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        // dug in: just its eye stalks stick up out of the sand
        if (pose == Pose.DIGGING) return EntityDimensions.scalable(0.6F, 0.4F);
        return super.getDefaultDimensions(pose);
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
        if (this.enraged() && this.random.nextInt(3) == 0 && !this.underground()) {
            this.level().addParticle(ParticleTypes.FLAME, this.getRandomX(0.8), this.getY() + this.getBbHeight() * (0.5 + this.random.nextDouble() * 0.4), this.getRandomZ(0.8), 0, 0.02, 0);
        }
        if (this.action() == IDLE && this.walkAnimation.speed() > 0.1F && this.random.nextInt(2) == 0) {
            this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.getRandomX(1.0), this.getY() + 0.1, this.getRandomZ(1.0), 0, 0.05, 0);
        }
        // the sand boiling up behind its eyes as it races along underneath
        if (this.underground()) for (int i = 0; i < 3; i++) {
            this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()),
                this.getX() + (this.random.nextDouble() - 0.5) * 2.4, this.getY() + 0.2, this.getZ() + (this.random.nextDouble() - 0.5) * 2.4,
                0, 0.25 + this.random.nextDouble() * 0.2, 0);
        }
    }

    private void tickBar(ServerLevel level) {
        this.bossBar.setProgress(this.getHealth() / this.getMaxHealth());
        this.bossBar.setColor(this.enraged() ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.YELLOW);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(this) < 40 * 40) this.bossBar.addPlayer(p);
            else this.bossBar.removePlayer(p);
        }
    }

    // it stays in its den: out of it, back it goes; with nobody about for 30 seconds, it heals up and settles down
    private void tickHome(ServerLevel level) {
        if (this.home == null) return;
        if (this.tickCount % 20 == 0 && !IslandFountain.inDen(this.home, this.position()) && this.action() != BURROW && this.action() != MEND) {
            BlockPos spot = IslandFountain.crabSpot(this.home);
            this.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        }
        if (this.tickCount % 20 != 0) return;
        this.clearBrood(level, false);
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
        // peppered with arrows: off underground to heal
        if (this.wantsMend) {
            this.wantsMend = false;
            this.start(MEND);
            return;
        }
        if (--this.cooldown > 0) return;
        double d = this.distanceTo(target);
        List<Integer> can = new ArrayList<>();
        if (d < 5.5) can.add(SNAP);
        if (d < 7.5 && target instanceof Player) can.add(GRAB);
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
            case WHIRL -> this.sound(SoundEvents.TURTLE_AMBIENT_LAND, 2.5F, 0.5F);
            case BUBBLES -> this.sound(SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 2.5F, 0.6F);
            case GRAB -> this.sound(SoundEvents.ARMADILLO_SCUTE_DROP, 2.5F, 0.5F);
            case RAGE -> this.entityData.set(ENRAGED, true);
            default -> {
            }
        }
    }

    private void finish() {
        this.setAction(IDLE);
        this.cooldown = (this.enraged() ? 26 : 44) + this.random.nextInt(26);
        this.shielded = false;
        this.setInvisible(false);
        this.setPose(Pose.STANDING);
    }

    private void dizzy(ServerLevel level, int ticks, String why) {
        this.setPose(Pose.STANDING);
        this.setDeltaMovement(Vec3.ZERO);
        this.dizzyFor = ticks;
        this.setAction(DIZZY);
        this.sound(SoundEvents.TURTLE_HURT, 2.5F, 0.6F);
        this.tellNear(level, Component.literal("🦀 " + why + " It's DIZZY: hit it now!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
    }

    private void doMove(ServerLevel level, int a, int t, LivingEntity target) {
        switch (a) {
            case SNAP -> this.snap(level, t, target);
            case SLAM -> this.slam(level, t);
            case BURROW -> this.burrow(level, t, target);
            case WHIRL -> this.whirl(level, t, target);
            case BUBBLES -> this.bubbles(level, t);
            case GRAB -> this.grab(level, t, target);
            case HOLD -> this.hold(level, t);
            case RAGE -> this.rage(level, t);
            case DIZZY -> this.reel(level, t);
            case MEND -> this.mend(level, t);
            default -> this.finish();
        }
    }

    // SNAP: the right claw cocks back wide and crashes shut in front of it, then the left (enraged: then both)
    private void snap(ServerLevel level, int t, LivingEntity target) {
        boolean rage = this.enraged();
        int[] hits = rage ? new int[]{SNAP_A, SNAP_B, SNAP_BOTH} : new int[]{SNAP_A, SNAP_B};
        for (int k = 0; k < hits.length; k++) {
            int h = hits[k];
            // which claw: -1 its right, 1 its left, 0 both
            int side = k == 2 ? 0 : k == 0 ? -1 : 1;
            Vec3 at = this.snapSpot(side);
            double range = side == 0 ? 3.2 : 2.5;
            if (t >= h - 10 && t < h - 3 && target != null) this.face(target);
            if (t >= h - 10 && t < h) {
                BossFx.ring(level, at, range * (0.6 + 0.4 * (t - (h - 10)) / 10.0), 18, WARN, 2, 0.1);
                if (t == h - 6) this.sound(SoundEvents.ARMADILLO_SCUTE_DROP, 1.5F, 0.5F + k * 0.1F);
            }
            if (t == h) {
                this.setDeltaMovement(this.forward().scale(0.45));
                this.sound(SoundEvents.ANVIL_LAND, 1.4F, side == 0 ? 1.1F : 1.6F);
                this.sound(SoundEvents.TURTLE_EGG_BREAK, 2.0F, 0.5F);
                BossFx.burst(level, this.random, at.add(0, 1, 0), side == 0 ? 30 : 18, 2.0, 0xFFE0C0, 5);
                level.sendParticles(ParticleTypes.CRIT, at.x, at.y + 1.2, at.z, 14, 0.8, 0.5, 0.8, 0.3);
                this.hurtAround(level, at, range, side == 0 ? (rage ? 18 : 15) : (rage ? 15 : 12), 1.2, 0.4, null);
            }
        }
        if (t >= snapLength(rage)) this.finish();
    }

    // where a claw shuts: in front of it, a little to that claw's side (-1 its right, 1 its left, 0 both)
    private Vec3 snapSpot(int side) {
        return this.position().add(this.forward().scale(2.9)).add(this.left().scale(side * 1.3));
    }

    // SLAM: rear up, pound the sand; a shockwave rolls out of each pound. Airborne players aren't hit.
    private void slam(ServerLevel level, int t) {
        Vec3 at = this.position();
        boolean rage = this.enraged();
        if (t < SLAM_REAR) BossFx.ring(level, at, 3.0 + t * 0.45, 30, 0xFFB050, 2, 0.1);
        for (int k = 0; k < slams(rage); k++) {
            int when = SLAM_FIRST + k * SLAM_GAP;
            if (t == when) {
                this.sound(SoundEvents.GENERIC_EXPLODE.value(), 1.0F, 0.6F + k * 0.15F);
                this.sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 2.0F, 0.6F);
                BossFx.wave(level, at, 1.0, 12.0, 10, 48, new double[][]{{0.1, SAND}, {0.5, 0xFFD890}});
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), at.x, at.y + 0.2, at.z, 60, 3.0, 0.2, 3.0, 0.25);
                // the whole den shakes: sand sifts down from the roof over everyone
                for (LivingEntity e : this.foesNear(level, at, 26)) {
                    level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()),
                        e.getX(), e.getY() + 7, e.getZ(), 24, 3.0, 0.5, 3.0, 0.0);
                }
            }
            // the wave passes everyone from 1 to 12 blocks out over its 10 ticks: hit those standing on the ground in it
            if (t >= when && t < when + 10) {
                double r0 = 1.0 + (t - when) * 1.1, r1 = r0 + 1.4;
                for (LivingEntity e : this.foesNear(level, at, r1)) {
                    double d = e.position().distanceTo(at);
                    if (d >= r0 - 0.6 && d <= r1 && e.onGround() && e.hurtTime == 0) this.hit(level, e, rage ? 9 : 7, at, 0.6, 0.55);
                }
            }
        }
        if (t >= slamLength(rage)) this.finish();
    }

    // BURROW: dig down, race along under the sand with only its eyes showing, burst up under them.
    // Hit its eyes while it's under: it pops up where it is, dizzy (hurtServer).
    private void burrow(ServerLevel level, int t, LivingEntity target) {
        if (t < BURROW_DOWN) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.getX(), this.getY() + 0.3, this.getZ(), 16, 1.8, 0.3, 1.8, 0.2);
            if (t % 5 == 0) this.sound(SoundEvents.SNIFFER_DIGGING, 2.0F, 0.6F);
            return;
        }
        if (t == BURROW_DOWN) {
            this.setPose(Pose.DIGGING);
            this.burrowTo = target != null ? target.position() : this.position();
            this.sound(SoundEvents.SAND_BREAK, 2.0F, 0.5F);
        }
        if (t < BURROW_UP) {
            // the eyes race after them; then it stops, and the spot turns red
            if (target != null && t < BURROW_LOCK) this.burrowTo = target.position();
            if (this.burrowTo != null) {
                Vec3 to = this.burrowTo.subtract(this.position()).multiply(1, 0, 1);
                double speed = t < BURROW_LOCK ? (this.enraged() ? 0.42 : 0.34) : 0.5;
                if (to.lengthSqr() > 0.25) {
                    Vec3 v = to.normalize().scale(Math.min(speed, to.length()));
                    this.setDeltaMovement(v.x, this.getDeltaMovement().y, v.z);
                    this.faceAlong(v);
                } else this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
                if (t % 2 == 0) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.getX(), this.getY() + 0.2, this.getZ(), 8, 1.2, 0.1, 1.2, 0.15);
                if (t % 8 == 0) this.sound(SoundEvents.SNIFFER_DIGGING, 1.8F, 0.5F);
                if (t >= BURROW_LOCK) {
                    BossFx.ring(level, this.burrowTo, 3.4 - (t - BURROW_LOCK) * 0.06, 26, WARN, 2, 0.1);
                    if (t % 3 == 0) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.burrowTo.x, this.burrowTo.y + 0.2, this.burrowTo.z, 14, 1.6, 0.1, 1.6, 0.25);
                    if (t == BURROW_LOCK) this.sound(SoundEvents.WARDEN_DIG, 1.5F, 1.4F);
                }
            }
            return;
        }
        if (t == BURROW_UP) {
            Vec3 up = this.burrowTo != null ? this.burrowTo : this.position();
            this.setPose(Pose.STANDING);
            this.teleportTo(up.x, up.y, up.z);
            this.sound(SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 0.8F);
            this.sound(SoundEvents.RAVAGER_ROAR, 1.5F, 1.3F);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), up.x, up.y + 0.5, up.z, 140, 2.0, 1.2, 2.0, 0.45);
            BossFx.spikes(level, this.random, up, 3.0, 30, 4.0, SAND, 0xFFFFFF);
            this.hurtAround(level, up, 3.4, this.enraged() ? 15 : 12, 0.4, 1.25, null);
            this.brood(level, up);
        }
        if (t >= BURROW_T) this.finish();
    }

    // WHIRL: winds up turning slowly, then spins like a top across the den after its target; dizzy after
    private void whirl(ServerLevel level, int t, LivingEntity target) {
        if (t < WHIRL_SPIN) {
            this.setYRot(this.getYRot() + t * 1.6F);
            this.yBodyRot = this.getYRot();
            if (t % 4 == 0) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.getX(), this.getY() + 0.2, this.getZ(), 12, 2.0, 0.1, 2.0, 0.1);
            return;
        }
        float spin = Math.min(45.0F, 24.0F + (t - WHIRL_SPIN) * 1.2F);
        this.setYRot(this.getYRot() + spin);
        this.yBodyRot = this.getYRot();
        if (target != null) {
            Vec3 to = target.position().subtract(this.position()).multiply(1, 0, 1);
            if (to.lengthSqr() > 1) {
                to = to.normalize().scale(this.enraged() ? 0.34 : 0.26);
                this.setDeltaMovement(to.x, this.getDeltaMovement().y, to.z);
            }
        }
        if (t % 2 == 0) BossFx.ring(level, this.position(), 3.6, 24, t % 4 == 0 ? SAND : 0xFFE6B0, 3, 0.4 + (t % 6) * 0.3);
        if (t % 3 == 0) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.getX(), this.getY() + 0.3, this.getZ(), 10, 2.6, 0.2, 2.6, 0.3);
        if (t % 6 == 0) {
            this.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, 0.6F + (t % 12) * 0.02F);
            this.hurtAround(level, this.position(), 3.6, this.enraged() ? 7 : 5, 0.9, 0.3, null);
        }
        if (t >= WHIRL_T) this.dizzy(level, this.enraged() ? 30 : 45, "The Sand Crab spun itself silly.");
    }

    // BUBBLES: froths, rings of foam under everyone near, then geysers burst there (enraged: a second volley)
    private void bubbles(ServerLevel level, int t) {
        boolean rage = this.enraged();
        Vec3 mouth = this.position().add(this.forward().scale(2.4)).add(0, 1.3, 0);
        if (t < BUBBLE_MARK || rage && t >= BUBBLE_BURST && t < BUBBLE_BURST + BUBBLE_MARK - 4) {
            level.sendParticles(new DustParticleOptions(FOAM, 1.6F), mouth.x, mouth.y, mouth.z, 6, 0.5, 0.3, 0.5, 0.0);
            level.sendParticles(ParticleTypes.BUBBLE_POP, mouth.x, mouth.y, mouth.z, 4, 0.5, 0.3, 0.5, 0.05);
        }
        for (int v = 0; v < (rage ? 2 : 1); v++) {
            int mark = BUBBLE_MARK + v * BUBBLE_AGAIN, burst = BUBBLE_BURST + v * BUBBLE_AGAIN;
            if (t == mark) {
                this.marks.clear();
                for (LivingEntity e : this.foesNear(level, this.position(), 22)) if (e instanceof Player) this.marks.add(e.position());
                if (this.marks.isEmpty() && this.getTarget() != null) this.marks.add(this.getTarget().position());
                this.sound(SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, 2.0F, 0.7F);
            }
            if (t > mark && t < burst) for (Vec3 m : this.marks) {
                float k = (t - mark) / (float) (burst - mark);
                BossFx.ring(level, m, 2.8 - k * 0.8, 18, FOAM, 2, 0.1);
                level.sendParticles(ParticleTypes.BUBBLE_POP, m.x, m.y + 0.2, m.z, 1 + (int) (k * 6), 1.0, 0.1, 1.0, 0.02);
                if (t % 3 == 0) BossFx.line(level, mouth, m.add(0, 0.3, 0), 0, 0x9ADCF8, 2);
            }
            if (t == burst) for (Vec3 m : this.marks) {
                level.sendParticles(ParticleTypes.BUBBLE_POP, m.x, m.y + 0.6, m.z, 40, 1.2, 0.6, 1.2, 0.05);
                level.sendParticles(ParticleTypes.SPLASH, m.x, m.y + 1.5, m.z, 120, 0.8, 1.5, 0.8, 0.3);
                level.sendParticles(ParticleTypes.FALLING_WATER, m.x, m.y + 3.5, m.z, 40, 1.0, 1.0, 1.0, 0.0);
                BossFx.burst(level, this.random, m.add(0, 0.8, 0), 18, 2.4, FOAM, 5);
                this.level().playSound(null, m.x, m.y, m.z, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.HOSTILE, 2.0F, 0.6F);
                this.level().playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_SPLASH, SoundSource.HOSTILE, 1.5F, 0.8F);
                this.hurtAround(level, m, 2.3, rage ? 9 : 7, 0.1, 0.95,
                    e -> e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1), this));
            }
        }
        if (t >= bubbleLength(rage)) this.finish();
    }

    // GRAB: a claw cocks back, then it lunges; whoever the claw closes on is held (HOLD)
    private void grab(ServerLevel level, int t, LivingEntity target) {
        if (t < GRAB_LUNGE) {
            if (target != null) this.face(target);
            if (target != null && t % 2 == 0) BossFx.line(level, this.position().add(0, 0.2, 0), target.position().add(0, 0.2, 0), 0, WARN, 2);
            return;
        }
        if (t < GRAB_MISS) {
            this.setDeltaMovement(this.forward().scale(this.enraged() ? 0.75 : 0.6).add(0, this.getDeltaMovement().y, 0));
            if (t == GRAB_LUNGE) this.sound(SoundEvents.RAVAGER_ATTACK, 2.0F, 0.6F);
            Vec3 claw = this.position().add(this.forward().scale(3.2)).add(this.left().scale(1.2));
            Player caught = null;
            double best = 2.2 * 2.2;
            for (LivingEntity e : this.foesNear(level, claw, 2.2)) {
                if (e instanceof Player p && p.distanceToSqr(claw) < best) {
                    caught = p;
                    best = p.distanceToSqr(claw);
                }
            }
            if (caught != null) {
                this.held = caught;
                this.holdTaken = 0.0F;
                this.setDeltaMovement(Vec3.ZERO);
                caught.hurtServer(level, this.damageSources().mobAttack(this), this.enraged() ? 6 : 4);
                this.sound(SoundEvents.ANVIL_LAND, 1.5F, 1.5F);
                if (caught instanceof ServerPlayer sp) sp.sendSystemMessage(Component.literal("🦀 The Sand Crab has you in its claw! Your friends have to hit it to free you!").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
                this.setAction(HOLD);
            }
            return;
        }
        this.setDeltaMovement(Vec3.ZERO.add(0, this.getDeltaMovement().y, 0));
        if (t == GRAB_MISS) this.sound(SoundEvents.ANVIL_LAND, 1.0F, 1.8F);
        if (t >= GRAB_T) this.finish();
    }

    // HOLD: whoever it caught, held up high in its claw and shaken, then hurled across the den
    private void hold(ServerLevel level, int t) {
        Player p = this.held;
        if (p == null || !p.isAlive() || p.isSpectator() || p.isCreative() || p.level() != level) {
            this.held = null;
            this.finish();
            return;
        }
        if (this.holdTaken >= HOLD_BREAK) {
            this.held = null;
            this.fling(p, this.forward().scale(0.4).add(0, 0.5, 0));
            this.dizzy(level, 50, "It dropped " + p.getGameProfile().name() + "!");
            return;
        }
        if (t < HOLD_THROW) {
            this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
            Vec3 to = this.clawTip().add(0, -0.9 + 0.25 * Math.sin(t * 1.3), 0);
            if (p.position().distanceToSqr(to) > 9) p.teleportTo(to.x, to.y, to.z);
            else this.fling(p, to.subtract(p.position()).scale(0.7));
            p.fallDistance = 0;
            if (t % 10 == 5) {
                p.hurtServer(level, this.damageSources().mobAttack(this), this.enraged() ? 3 : 2);
                this.sound(SoundEvents.TURTLE_EGG_CRACK, 1.6F, 0.5F);
            }
            return;
        }
        if (t == HOLD_THROW) {
            // hurled: out ahead of it and up, high
            Vec3 throwDir = this.forward().scale(1.2).add(this.left().scale(-0.6));
            this.held = null;
            p.teleportTo(this.clawTip().x, this.clawTip().y - 0.5, this.clawTip().z);
            this.fling(p, new Vec3(throwDir.x * 1.5, 1.0, throwDir.z * 1.5));
            p.hurtServer(level, this.damageSources().mobAttack(this), this.enraged() ? 8 : 6);
            this.sound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 2.0F, 0.6F);
            this.sound(SoundEvents.RAVAGER_ROAR, 1.5F, 1.2F);
        }
        if (t >= HOLD_T) this.finish();
    }

    // silverfish it dragged up from under the sand, scattering out of the hole after whoever's near
    private void brood(ServerLevel level, Vec3 at) {
        for (int i = 0; i < BROOD_COUNT; i++) {
            net.minecraft.world.entity.monster.Silverfish fish = net.minecraft.world.entity.EntityTypes.SILVERFISH.create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
            if (fish == null) continue;
            double ang = i * Math.PI * 2 / BROOD_COUNT + this.random.nextDouble() * 0.6;
            fish.snapTo(at.x + Math.cos(ang) * 1.5, at.y + 0.5, at.z + Math.sin(ang) * 1.5, (float) (ang * 180 / Math.PI), 0.0F);
            fish.addTag(BROOD);
            fish.setDeltaMovement(Math.cos(ang) * 0.5, 0.45, Math.sin(ang) * 0.5);
            if (this.getTarget() != null) fish.setTarget(this.getTarget());
            level.addFreshEntity(fish);
        }
        this.sound(SoundEvents.SILVERFISH_AMBIENT, 2.0F, 0.8F);
    }

    // its silverfish: gone after a minute, or when it is
    private void clearBrood(ServerLevel level, boolean all) {
        AABB den = this.getBoundingBox().inflate(40, 12, 40);
        for (net.minecraft.world.entity.monster.Silverfish f : level.getEntitiesOfClass(net.minecraft.world.entity.monster.Silverfish.class, den,
            f -> f.entityTags().contains(BROOD) && (all || f.tickCount > BROOD_LIFE))) {
            level.sendParticles(ParticleTypes.POOF, f.getX(), f.getY() + 0.2, f.getZ(), 4, 0.2, 0.1, 0.2, 0.02);
            f.discard();
        }
    }

    // where a held player hangs: up in its left claw
    private Vec3 clawTip() {
        return this.position().add(this.forward().scale(2.0)).add(this.left().scale(1.7)).add(0, 3.6, 0);
    }

    // RAGE: stamping, then a roar that blasts everyone back; then it's enraged for good
    private void rage(ServerLevel level, int t) {
        this.shielded = t < RAGE_T;
        if (t < RAGE_ROAR && t % 4 == 0) {
            this.sound(SoundEvents.MACE_SMASH_GROUND, 1.5F, 0.6F);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.getX(), this.getY() + 0.2, this.getZ(), 30, 2.4, 0.1, 2.4, 0.2);
        }
        if (t == RAGE_ROAR) {
            this.sound(SoundEvents.RAVAGER_ROAR, 3.0F, 0.6F);
            BossFx.wave(level, this.position(), 1.0, 16.0, 14, 60, new double[][]{{0.4, GLOW}, {1.2, 0xFFE070}});
            BossFx.burst(level, this.random, this.position().add(0, 2, 0), 40, 4, GLOW, 8);
            this.hurtAround(level, this.position(), 9, 6, 2.0, 0.7, null);
            for (ServerPlayer p : level.players()) if (p.distanceTo(this) < 40) {
                p.sendSystemMessage(Component.literal("🦀 The Sand Crab's shell cracks red hot. It's furious!").withStyle(ChatFormatting.GOLD));
            }
        }
        // its claws clash overhead, throwing sparks
        if (t == 26 || t == 34) {
            this.sound(SoundEvents.ANVIL_LAND, 1.6F, 0.8F);
            Vec3 top = this.position().add(this.forward().scale(1.2)).add(0, 4.2, 0);
            level.sendParticles(ParticleTypes.LAVA, top.x, top.y, top.z, 12, 0.6, 0.3, 0.6, 0.0);
            level.sendParticles(ParticleTypes.FLAME, top.x, top.y, top.z, 20, 0.6, 0.3, 0.6, 0.08);
        }
        if (t >= RAGE_T) this.finish();
    }

    // MEND: digs down out of sight and out of reach, heals a little under the sand (green sparks bubbling up), picks
    // somewhere else in the den (a red ring warns where) and bursts up there
    private void mend(ServerLevel level, int t) {
        this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
        if (t < MEND_DOWN) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.getX(), this.getY() + 0.3, this.getZ(), 16, 1.8, 0.3, 1.8, 0.2);
            if (t % 5 == 0) this.sound(SoundEvents.SNIFFER_DIGGING, 2.0F, 0.5F);
            if (t == 1) this.tellNear(level, Component.literal("🦀 The Sand Crab is digging down to lick its wounds!").withStyle(ChatFormatting.YELLOW));
            return;
        }
        if (t == MEND_DOWN) {
            this.setPose(Pose.DIGGING);
            this.setInvisible(true);
            this.shielded = true;
            this.burrowTo = null;
        }
        if (t < MEND_UP) {
            this.heal(MEND_HEAL / (MEND_UP - MEND_DOWN));
            if (t % 3 == 0) {
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 0.3, this.getZ(), 3, 1.2, 0.2, 1.2, 0.0);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.getX(), this.getY() + 0.2, this.getZ(), 4, 1.0, 0.1, 1.0, 0.05);
            }
            if (t == MEND_UP - 16) this.burrowTo = this.randomSpot();
            if (this.burrowTo != null) {
                BossFx.ring(level, this.burrowTo, 3.4 - (t - (MEND_UP - 16)) * 0.06, 26, WARN, 2, 0.1);
                if (t % 3 == 0) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.burrowTo.x, this.burrowTo.y + 0.2, this.burrowTo.z, 14, 1.6, 0.1, 1.6, 0.25);
                if (t % 8 == 0) this.level().playSound(null, this.burrowTo.x, this.burrowTo.y, this.burrowTo.z, SoundEvents.SNIFFER_DIGGING, SoundSource.HOSTILE, 1.8F, 0.5F);
            }
            return;
        }
        if (t == MEND_UP) {
            Vec3 up = this.burrowTo != null ? this.burrowTo : this.position();
            this.setPose(Pose.STANDING);
            this.setInvisible(false);
            this.shielded = false;
            this.teleportTo(up.x, up.y, up.z);
            this.sound(SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 0.8F);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), up.x, up.y + 0.5, up.z, 140, 2.0, 1.2, 2.0, 0.45);
            BossFx.spikes(level, this.random, up, 3.0, 30, 4.0, SAND, 0xFFFFFF);
            this.hurtAround(level, up, 3.4, this.enraged() ? 12 : 9, 0.4, 1.1, null);
        }
        if (t >= MEND_T) this.finish();
    }

    // somewhere open on the den's floor, not too near the wall (where it is, if none's found)
    private Vec3 randomSpot() {
        if (this.home == null) return this.position();
        BlockPos o = IslandFountain.denOrigin(this.home);
        for (int i = 0; i < 12; i++) {
            double ang = this.random.nextDouble() * Math.PI * 2, r = 6 + this.random.nextDouble() * (IslandFountain.DEN_R - 12);
            BlockPos p = BlockPos.containing(o.getX() + 0.5 + Math.cos(ang) * r, o.getY() + 1, o.getZ() + 0.5 + Math.sin(ang) * r);
            if (this.level().getBlockState(p).isAir() && this.level().getBlockState(p.above()).isAir()
                && this.level().getBlockState(p.below()).isSolid() && this.position().distanceTo(Vec3.atBottomCenterOf(p)) > 8) {
                return Vec3.atBottomCenterOf(p);
            }
        }
        return this.position();
    }

    // DIZZY: reeling about where it is, stars round its eyes
    private void reel(ServerLevel level, int t) {
        this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
        if (t % 3 == 0) {
            double a = t * 0.5;
            Vec3 c = this.position().add(this.forward().scale(1.0)).add(0, 3.6, 0);
            for (int i = 0; i < 3; i++) {
                double b = a + i * Math.PI * 2 / 3;
                level.sendParticles(new DustParticleOptions(STAR, 1.4F), c.x + Math.cos(b) * 1.3, c.y, c.z + Math.sin(b) * 1.3, 1, 0, 0, 0, 0);
            }
        }
        if (t % 12 == 0) this.sound(SoundEvents.TURTLE_AMBIENT_LAND, 1.5F, 0.4F);
        if (t >= this.dizzyFor) this.finish();
    }

    // ── helpers ──

    private Vec3 forward() {
        float yaw = this.getYRot() * ((float) Math.PI / 180F);
        return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    // its left (the model's +x side)
    private Vec3 left() {
        Vec3 f = this.forward();
        return new Vec3(f.z, 0, -f.x);
    }

    private void face(LivingEntity target) {
        Vec3 to = target.position().subtract(this.position());
        this.faceAlong(to);
    }

    private void faceAlong(Vec3 to) {
        if (to.horizontalDistanceSqr() < 1.0E-4) return;
        float yaw = (float) (Math.atan2(to.z, to.x) * 180 / Math.PI) - 90.0F;
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
    }

    private boolean isFoe(LivingEntity e) {
        if (e == this || !e.isAlive() || e instanceof SandCrab || e.entityTags().contains(BROOD)) return false;
        return !(e instanceof Player p) || !p.isCreative() && !p.isSpectator();
    }

    private List<LivingEntity> foesNear(ServerLevel level, Vec3 at, double range) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(range + 1, 3, range + 1),
            e -> this.isFoe(e) && e.position().distanceTo(at) <= range + e.getBbWidth() * 0.5);
    }

    private void hit(ServerLevel level, LivingEntity e, float damage, Vec3 from, double push, double up) {
        if (e == this.held) return;
        e.hurtServer(level, this.damageSources().mobAttack(this), damage);
        Vec3 away = e.position().subtract(from).multiply(1, 0, 1);
        if (away.lengthSqr() < 0.01) away = new Vec3(this.random.nextDouble() - 0.5, 0, this.random.nextDouble() - 0.5);
        away = away.normalize().scale(push);
        e.push(away.x, up, away.z);
        e.needsSync = true;
    }

    private void fling(Player p, Vec3 v) {
        p.setDeltaMovement(v);
        p.needsSync = true;
        if (p instanceof ServerPlayer sp) sp.connection.send(new ClientboundSetEntityMotionPacket(p));
    }

    private void hurtAround(ServerLevel level, Vec3 at, double range, float damage, double push, double up, java.util.function.Consumer<LivingEntity> also) {
        for (LivingEntity e : this.foesNear(level, at, range)) {
            this.hit(level, e, damage, at, push, up);
            if (also != null) also.accept(e);
        }
    }

    private void tellNear(ServerLevel level, Component message) {
        for (ServerPlayer p : level.players()) if (p.distanceTo(this) < 40) p.sendOverlayMessage(message);
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(), sound, SoundSource.HOSTILE, volume, pitch);
    }

    // ── hurt, death, loot ──

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.shielded) return false;
        // under the sand: hit its eyes and it pops up, dizzy, where it is
        if (this.underground()) {
            if (source.getEntity() instanceof Player p && this.actionTicks() > BURROW_DOWN + 3) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.getX(), this.getY() + 0.5, this.getZ(), 100, 1.8, 0.8, 1.8, 0.35);
                this.sound(SoundEvents.SAND_BREAK, 2.0F, 0.6F);
                this.dizzy(level, 60, p.getGameProfile().name() + " poked it in the eye!");
            }
            return false;
        }
        if (this.action() == DIZZY) damage *= 1.5F;
        // shot 10 times in 30 seconds: it'll dig down to heal once it's done what it's doing
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE) && source.getEntity() instanceof Player && this.action() != MEND) {
            this.shots.addLast(this.tickCount);
            while (!this.shots.isEmpty() && this.tickCount - this.shots.peekFirst() > MEND_WINDOW) this.shots.pollFirst();
            if (this.shots.size() >= MEND_ARROWS) {
                this.shots.clear();
                this.wantsMend = true;
            }
        }
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.getX(), this.getY() + 1.5, this.getZ(), 10, 1.0, 0.6, 1.0, 0.1);
            if (this.action() == HOLD && source.getEntity() != this.held) this.holdTaken += damage;
        }
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level() instanceof ServerLevel level) {
            IslandData.get(level.getServer()).crabDown(level.getGameTime());
            this.clearBrood(level, true);
            // the way home bursts open
            if (this.home != null) {
                IslandFountain.geyserBlock(level, this.home, true);
                for (ServerPlayer p : level.players()) if (IslandFountain.inDen(this.home, p.position())) {
                    p.sendSystemMessage(Component.literal("🌊 The geyser bursts out of the sand: the way home is open!").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
                }
            }
            String who = source.getEntity() instanceof Player p ? p.getGameProfile().name() : "Someone";
            com.alexh.capitalism.core.Notices.broadcast(level.getServer(), com.alexh.capitalism.core.Notices.Kind.FRIENDSVILLE, Component.literal("🦀 " + who + " and friends beat the Sand Crab under Friendsville's fountain!")
                .withStyle(ChatFormatting.GOLD), false);
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        // its trophy, 50 gold; half the time a booster box of a random set, a quarter of the time a Legendary Pack
        this.spawnAtLocation(level, new ItemStack(ModItems.CRAB_EYES.get()));
        List<net.minecraft.world.item.Item> boxes = List.of(ModItems.CARD_BOX_BASE.get(), ModItems.CARD_BOX_MINER_GLORY.get(), ModItems.CARD_BOX_END_STONE.get());
        if (this.random.nextFloat() < 0.5F) this.spawnAtLocation(level, new ItemStack(boxes.get(this.random.nextInt(boxes.size()))));
        if (this.random.nextFloat() < 0.25F) this.spawnAtLocation(level, new ItemStack(ModItems.CARD_PACK_LEGENDARY.get()));
        for (ItemStack gold : GoldMoney.toStacks(GoldMoney.fromGold(50))) this.spawnAtLocation(level, gold);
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
        // (a move cut short by a save: back up, standing)
        this.setAction(IDLE);
        this.setPose(Pose.STANDING);
        this.setInvisible(false);
        this.shielded = false;
    }

    static boolean inFriendsville(Level level) {
        return level.dimension() == Friendsville.KEY;
    }
}
