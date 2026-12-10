package com.alexh.capitalism.town;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

// The Ol' Mayor's Old Trunk (OlMayor.md): a big old-school chest (about twice a chest's size: dark oak boards, iron
// bands, brass corners and a brass lock) that an admin puts in his cellar (/admin npc olmayor trunk: where they stand,
// facing their way). Right-click it with the Ol' Mayor's Key on you (the last chapter of his story gives it): the lid
// swings open and his shop shows (client/OlMayorTrunkScreen; he sells for Raw Cod, OlMayorQuest.TRUNK). Without the
// key it's locked. Can't be hurt, pushed or moved; solid to walk into. Drawn by client/OlMayorTrunkRenderer.
public class OlMayorTrunk extends Entity {

    // how long the lid stays up after someone opens it (ticks)
    public static final int OPEN_TICKS = 80;

    private static final EntityDataAccessor<Boolean> OPEN = SynchedEntityData.defineId(OlMayorTrunk.class, EntityDataSerializers.BOOLEAN);

    private @Nullable Vec3 home;
    private float homeYaw;
    private int openFor;
    // (client) how far up the lid is, 0 shut to 1 open, this tick and the last
    private float lid;
    private float lidO;

    public OlMayorTrunk(EntityType<? extends OlMayorTrunk> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(OPEN, false);
    }

    // (/admin npc olmayor trunk) sit exactly here, facing this way
    public void placeAt(Vec3 at, float yaw) {
        this.home = at;
        this.homeYaw = yaw;
        this.snapTo(at.x, at.y, at.z, yaw, 0.0F);
    }

    // (/admin npc olmayor trunk remove) gone, in a puff of dust
    public void leave() {
        if (this.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.5, this.getZ(), 16, 0.6, 0.4, 0.6, 0.02);
        }
        this.discard();
    }

    // is this player close enough to one to use its screen
    public static boolean near(ServerPlayer player) {
        return !player.level().getEntitiesOfClass(OlMayorTrunk.class, player.getBoundingBox().inflate(8.0)).isEmpty();
    }

    public float lid(float partialTicks) {
        return this.lidO + (this.lid - this.lidO) * partialTicks;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.lidO = this.lid;
            this.lid = this.entityData.get(OPEN) ? Math.min(1.0F, this.lid + 0.1F) : Math.max(0.0F, this.lid - 0.1F);
            return;
        }
        if (this.home == null) {
            this.home = this.position();
            this.homeYaw = this.getYRot();
        }
        if (this.position().distanceToSqr(this.home) > 0.0001) this.setPos(this.home);
        this.setYRot(this.homeYaw);
        if (this.openFor > 0 && --this.openFor == 0) {
            this.entityData.set(OPEN, false);
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.6F, 0.7F);
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer who) {
            if (!OlMayorQuest.hasKey(who)) {
                who.sendOverlayMessage(Component.literal("Locked tight. It needs the Ol' Mayor's Key.").withStyle(ChatFormatting.GOLD));
                this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 0.8F, 0.8F);
                return InteractionResult.SUCCESS;
            }
            if (!this.entityData.get(OPEN)) {
                this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.6F, 0.7F);
            }
            this.entityData.set(OPEN, true);
            this.openFor = OPEN_TICKS;
            OlMayorQuest.openTrunk(who);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    // solid: you walk into it, you can stand on it
    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            this.discard();
            return true;
        }
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        if (this.home != null) {
            output.putDouble("home_x", this.home.x);
            output.putDouble("home_y", this.home.y);
            output.putDouble("home_z", this.home.z);
            output.putFloat("home_yaw", this.homeYaw);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        double y = input.getDoubleOr("home_y", Double.NaN);
        if (!Double.isNaN(y)) {
            this.home = new Vec3(input.getDoubleOr("home_x", 0), y, input.getDoubleOr("home_z", 0));
            this.homeYaw = input.getFloatOr("home_yaw", 0.0F);
        }
    }
}
