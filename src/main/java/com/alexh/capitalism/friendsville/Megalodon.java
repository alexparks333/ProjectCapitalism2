package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModEntities;
import com.alexh.capitalism.core.ModItems;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.event.BossFx;
import com.alexh.capitalism.orders.Friendsville;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.UUID;

// The Megalodon (Friendsville.md > The Megalodon): a colossal prehistoric shark (SCALE 5x: some fourteen blocks long)
// patrolling Friendsville's sea in a wide loop round the island. Out on the open water (in a boat, or swimming, over
// deep water, off the island) within 40 blocks of it, you're its prey:
//   STALK - its fin cuts the surface as it circles you, closer and closer, the "dun-dun" quickening
//   DIVE  - the fin vanishes: it's gone deep under you
//   RAM   - it shoots straight up and smashes into you: a boat is SMASHED (it breaks and floats there as its item:
//           nobody loses it, but now you're swimming, with it), and you're flung into the air
//   BITE  - you're in the water: it lunges and bites, again and again, until you get out or it's had enough
// Then it swims off on its loop again (RETREAT) for a while. Hurt to a third, it breaks off and heals while it
// patrols. Only one ever: Megalodon.onServerTick keeps it (a new one half an hour after it's killed). It drops 50 gold,
// 4 Friendship Tokens, prismarine and, sometimes, a Heart of the Sea.
@EventBusSubscriber(modid = Capitalism.MODID)
public class Megalodon extends Monster {

    public static final int PATROL = 0, STALK = 1, DIVE = 2, RAM = 3, BITE = 4, RETREAT = 5;
    static final double PATROL_X = 150, PATROL_Z = 135;
    static final double HUNT_RANGE = 40;
    static final long RESPAWN = 30 * 60 * 20;

    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(Megalodon.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION_TICKS = SynchedEntityData.defineId(Megalodon.class, EntityDataSerializers.INT);

    // the one that's real (any other, loaded again from an old save, sinks away)
    private static UUID current;

    private final ServerBossEvent bossBar = new ServerBossEvent(UUID.randomUUID(),
        Component.literal("The Megalodon").withStyle(s -> s.withColor(TextColor.fromRgb(0x8AB4D0)).withBold(true)),
        BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10);
    private double loop;
    private UUID prey;
    private int hunt;
    private int rest;
    private int nextBite;
    private float stalkAngle;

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
    }

    public int action() {
        return this.entityData.get(ACTION);
    }

    public int actionTicks() {
        return this.entityData.get(ACTION_TICKS);
    }

    void setAction(int action) {
        this.entityData.set(ACTION, action);
        this.entityData.set(ACTION_TICKS, 0);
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
            boolean show = this.action() != PATROL && this.action() != RETREAT;
            for (ServerPlayer p : level.players()) {
                if (show && p.distanceToSqr(this) < 60 * 60) this.bossBar.addPlayer(p);
                else this.bossBar.removePlayer(p);
            }
        }
        if (this.isInWater() && this.tickCount % 3 == 0) level.sendParticles(ParticleTypes.BUBBLE, this.getX(), this.getY() + 1, this.getZ(), 2, 1.0, 0.5, 1.0, 0.02);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        int t = this.actionTicks();
        Player victim = this.victim(level);
        switch (this.action()) {
            case PATROL -> {
                this.patrol(0.24);
                if (this.getHealth() < this.getMaxHealth() && this.tickCount % 20 == 0) this.heal(1.0F);
                if (this.rest > 0) this.rest--;
                else if (this.getHealth() > this.getMaxHealth() * 0.35F && this.tickCount % 10 == 0) {
                    Player found = this.findPrey(level);
                    if (found != null) {
                        this.prey = found.getUUID();
                        this.hunt = 0;
                        this.stalkAngle = (float) Math.atan2(this.getZ() - found.getZ(), this.getX() - found.getX());
                        this.setAction(STALK);
                    }
                }
            }
            case STALK -> {
                if (!this.stillPrey(victim)) {
                    this.breakOff(200);
                    return;
                }
                // circle in, the fin up
                double r = Math.max(11.0, 26.0 - t * 0.12);
                this.stalkAngle += 0.045F;
                Vec3 to = new Vec3(victim.getX() + Math.cos(this.stalkAngle) * r, this.finY(), victim.getZ() + Math.sin(this.stalkAngle) * r);
                this.swimTo(to, 0.32);
                int every = t < 50 ? 24 : t < 90 ? 14 : 8;
                if (t % every == 0) {
                    level.playSound(null, victim.blockPosition(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.HOSTILE, 2.0F, 0.5F);
                    level.playSound(null, victim.blockPosition(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.HOSTILE, 2.0F, 0.53F);
                }
                if (t % 4 == 0) level.sendParticles(ParticleTypes.SPLASH, this.getX(), Friendsville.SEA + 0.1, this.getZ(), 6, 0.4, 0.1, 0.4, 0.1);
                if (t == 1 && victim instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.literal("Something big is circling you...").withStyle(ChatFormatting.DARK_AQUA));
                if (t > 130) this.setAction(DIVE);
            }
            case DIVE -> {
                if (!this.stillPrey(victim)) {
                    this.breakOff(200);
                    return;
                }
                Vec3 under = new Vec3(victim.getX(), this.floorY() + 0.3, victim.getZ());
                this.swimTo(under, 0.45);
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
                if (t > 30 || victim == null) this.afterRam(level, victim);
            }
            case BITE -> {
                if (!this.stillPrey(victim) || !(victim.isInWater() || victim.getVehicle() instanceof AbstractBoat) || ++this.hunt > 400) {
                    this.breakOff(600);
                    return;
                }
                // back on a boat: ram it again
                if (victim.getVehicle() instanceof AbstractBoat) {
                    this.setAction(DIVE);
                    return;
                }
                this.swimTo(victim.position().add(0, -this.getBbHeight() * 0.5, 0), 0.4);
                if (this.tickCount >= this.nextBite && this.touching(victim, 1.5)) {
                    this.nextBite = this.tickCount + 30;
                    victim.hurtServer(level, this.damageSources().mobAttack(this), 9.0F);
                    victim.push(0, -0.4, 0);
                    victim.needsSync = true;
                    this.sound(SoundEvents.EVOKER_FANGS_ATTACK, 2.0F, 0.5F);
                    level.sendParticles(ParticleTypes.BUBBLE_POP, victim.getX(), victim.getY() + 0.5, victim.getZ(), 30, 0.8, 0.5, 0.8, 0.1);
                }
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
        Vec3 point = new Vec3(Math.cos(this.loop) * PATROL_X, this.cruiseY(), Math.sin(this.loop) * PATROL_Z);
        if (this.position().multiply(1, 0, 1).distanceTo(point.multiply(1, 0, 1)) < 14) this.loop += 0.1;
        this.swimTo(point, speed);
    }

    private void swimTo(Vec3 to, double speed) {
        Vec3 d = to.subtract(this.position());
        if (d.lengthSqr() < 0.25) return;
        Vec3 want = d.normalize().scale(speed);
        Vec3 v = this.getDeltaMovement();
        v = v.add(want.subtract(v).scale(0.2));
        // never up out of the water but when it breaches
        if (this.getY() + this.getBbHeight() > Friendsville.SEA + 1.8 && v.y > 0) v = new Vec3(v.x, 0, v.z);
        // and never down through the sea floor
        if (this.getY() < this.floorY() + 0.1 && v.y < 0) v = new Vec3(v.x, 0, v.z);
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

    // cruising: its back a block under the surface
    private double cruiseY() {
        return Friendsville.SEA - 1.0 - this.getBbHeight();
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

    // ── its prey ──

    private Player victim(ServerLevel level) {
        if (this.prey == null) return null;
        Player p = level.getPlayerByUUID(this.prey);
        return p != null && p.isAlive() ? p : null;
    }

    // out at sea: swimming or in a boat, over water at least 7 deep (it's too big for the shallows), off the island
    static boolean atSea(Player p) {
        if (p.isCreative() || p.isSpectator() || !(p.isInWater() || p.getVehicle() instanceof AbstractBoat)) return false;
        double ex = p.getX() / 70.0, ez = p.getZ() / 62.0;
        if (ex * ex + ez * ez < 1.15 * 1.15) return false;
        BlockPos.MutableBlockPos b = BlockPos.containing(p.getX(), Friendsville.SEA - 1, p.getZ()).mutable();
        for (int i = 0; i < 7; i++, b.move(0, -1, 0)) if (!p.level().getFluidState(b).is(FluidTags.WATER)) return false;
        return true;
    }

    private Player findPrey(ServerLevel level) {
        Player best = null;
        double bestD = HUNT_RANGE * HUNT_RANGE;
        for (Player p : level.players()) {
            double d = p.distanceToSqr(this);
            if (d < bestD && atSea(p)) {
                best = p;
                bestD = d;
            }
        }
        return best;
    }

    private boolean stillPrey(Player p) {
        return p != null && p.distanceTo(this) < HUNT_RANGE * 1.5 && (atSea(p) || this.action() == BITE && p.isInWater());
    }

    // the ram lands: a boat is smashed to pieces (it floats there as its item), the victim's flung up and hurt
    private void smash(ServerLevel level, Player victim) {
        Entity ride = victim.getVehicle();
        if (ride instanceof AbstractBoat boat) {
            // it breaks: what was in it (a chest boat) and the boat itself float there as items, nothing's lost
            boat.ejectPassengers();
            if (boat instanceof net.minecraft.world.Container chest) net.minecraft.world.Containers.dropContents(level, boat, chest);
            ItemStack drop = boat.getPickResult();
            if (drop != null && !drop.isEmpty()) boat.spawnAtLocation(level, drop);
            boat.discard();
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK,
                net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState()), victim.getX(), victim.getY() + 0.5, victim.getZ(), 80, 1.5, 0.5, 1.5, 0.3);
            this.sound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 2.0F, 0.6F);
            if (victim instanceof ServerPlayer sp) sp.sendSystemMessage(Component.literal("🦈 The Megalodon SMASHED your boat! Swim for it (your boat's floating there)!")
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        }
        victim.hurtServer(level, this.damageSources().mobAttack(this), 7.0F);
        victim.setDeltaMovement(victim.getDeltaMovement().x, 1.1, victim.getDeltaMovement().z);
        victim.needsSync = true;
        if (victim instanceof ServerPlayer sp) sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(victim));
        this.afterRam(level, victim);
    }

    // up out of the water in a great splash, then back to the hunt
    private void afterRam(ServerLevel level, Player victim) {
        level.sendParticles(ParticleTypes.SPLASH, this.getX(), Friendsville.SEA + 0.5, this.getZ(), 160, 2.5, 0.5, 2.5, 0.5);
        BossFx.spikes(level, this.random, new Vec3(this.getX(), Friendsville.SEA, this.getZ()), 3.0, 40, 5.0, 0xE8FFFF, 0xFFFFFF);
        this.sound(SoundEvents.GENERIC_SPLASH, 3.0F, 0.5F);
        this.setDeltaMovement(this.getDeltaMovement().multiply(0.3, 0, 0.3));
        this.nextBite = this.tickCount + 20;
        this.setAction(BITE);
    }

    private void breakOff(int restTicks) {
        this.prey = null;
        this.rest = restTicks;
        this.setAction(RETREAT);
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(), sound, SoundSource.HOSTILE, volume, pitch);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && this.getHealth() < this.getMaxHealth() * 0.33F && this.action() != PATROL && this.action() != RETREAT) this.breakOff(1200);
        else if (hurt && source.getEntity() instanceof Player p && (this.action() == PATROL || this.action() == RETREAT) && this.rest <= 0) {
            this.prey = p.getUUID();
            this.hunt = 0;
            this.setAction(DIVE);
        }
        return hurt;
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
        shark.loop = Math.atan2(at.getZ() / PATROL_Z, at.getX() / PATROL_X);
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
            double a = Math.atan2(p.getZ() / PATROL_Z, p.getX() / PATROL_X);
            BlockPos at = BlockPos.containing(Math.cos(a) * PATROL_X, Friendsville.SEA - 8, Math.sin(a) * PATROL_Z);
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
            level.getServer().getPlayerList().broadcastSystemMessage(Component.literal("🦈 " + who + " killed the Megalodon off Friendsville! The sea's safe... for now.")
                .withStyle(ChatFormatting.AQUA), false);
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        for (ItemStack gold : GoldMoney.toStacks(GoldMoney.fromGold(50))) this.spawnAtLocation(level, gold);
        this.spawnAtLocation(level, new ItemStack(ModItems.FRIENDSHIP_TOKEN.get(), 4));
        this.spawnAtLocation(level, new ItemStack(Items.PRISMARINE_SHARD, 8 + this.random.nextInt(9)));
        this.spawnAtLocation(level, new ItemStack(Items.PRISMARINE_CRYSTALS, 4 + this.random.nextInt(5)));
        if (this.random.nextFloat() < 0.35F) this.spawnAtLocation(level, new ItemStack(Items.HEART_OF_THE_SEA));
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
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.loop = input.getDoubleOr("loop", 0.0);
    }
}
