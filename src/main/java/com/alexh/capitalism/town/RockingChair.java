package com.alexh.capitalism.town;

import com.alexh.capitalism.core.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

// The Ol' Mayor's rocking chair, the twin of his (OlMayor.md; bought from his Old Trunk for Raw Cod). Placed with the
// Rocking Chair item (town/RockingChairItem), facing you. Right-click to sit in it; then hold forward (W, or whatever
// walks forward) to rock forward and back (S) to rock back: each push swings it further, and it rocks itself to rest
// when you stop. It creaks at the end of each swing. Sneak to get up. Its owner picks it back up with sneak +
// right-click or a punch (it goes back in their inventory). Drawn by client/RockingChairRenderer (the chair from
// client/OlMayorModel). The rock (radians, + back) is worked out on the server from the rider's keys and synced.
public class RockingChair extends Entity {

    // how far it can tip (radians), a push per tick while a key is held, the pull back to the middle, the damping
    public static final float MAX_TIP = 0.42F;
    public static final float PUSH = 0.010F;
    public static final float SPRING = 0.045F;
    public static final float DAMPING = 0.93F;
    // the seat: this high above the floor (blocks)
    public static final double SEAT = 0.62;

    private static final EntityDataAccessor<Float> ROCK = SynchedEntityData.defineId(RockingChair.class, EntityDataSerializers.FLOAT);

    private @Nullable UUID owner;
    private float swing;
    // (client) the rock this tick and the last, to draw it smoothly
    private float rock;
    private float rockO;

    public RockingChair(EntityType<? extends RockingChair> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    public void setOwner(UUID owner) {
        this.owner = owner;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ROCK, 0.0F);
    }

    // the tip, radians (+ back), between ticks
    public float rock(float partialTicks) {
        return Mth.lerp(partialTicks, this.rockO, this.rock);
    }

    public float rockNow() {
        return this.entityData.get(ROCK);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.rockO = this.rock;
            this.rock = this.entityData.get(ROCK);
            return;
        }
        // nothing under it any more: it drops as an item
        if (this.tickCount % 20 == 0 && this.level().getBlockState(this.blockPosition().below()).getCollisionShape(this.level(), this.blockPosition().below()).isEmpty()
            && this.level().getBlockState(this.blockPosition()).getCollisionShape(this.level(), this.blockPosition()).isEmpty()) {
            this.ejectPassengers();
            this.spawnAtLocation((ServerLevel) this.level(), new ItemStack(ModItems.ROCKING_CHAIR.get()));
            this.discard();
            return;
        }
        float push = 0.0F;
        if (this.getFirstPassenger() instanceof ServerPlayer rider) {
            Input input = rider.getLastClientInput();
            if (input.forward() && !input.backward()) push = -PUSH;
            else if (input.backward() && !input.forward()) push = PUSH;
        }
        this.step(push);
    }

    // one tick of rocking: a push from the keys, a pull back to the middle, a little damping
    public void step(float push) {
        float before = this.entityData.get(ROCK);
        float was = this.swing;
        this.swing = (this.swing + push - before * SPRING) * DAMPING;
        float after = Mth.clamp(before + this.swing, -MAX_TIP, MAX_TIP);
        if (Math.abs(after) >= MAX_TIP) this.swing = 0.0F;
        if (Math.abs(after) < 0.0005F && Math.abs(this.swing) < 0.0005F) after = 0.0F;
        if (after != before) this.entityData.set(ROCK, after);
        // the creak: at the far end of a good swing
        if (Math.signum(was) != Math.signum(this.swing) && Math.abs(after) > 0.12F) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.LADDER_STEP, SoundSource.BLOCKS,
                0.35F, 0.6F + this.random.nextFloat() * 0.1F);
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (this.level().isClientSide()) return InteractionResult.SUCCESS;
        if (player.isSecondaryUseActive()) {
            if (this.mayPickUp(player)) this.pickUp(player);
            return InteractionResult.SUCCESS;
        }
        if (this.isVehicle() || player.isPassenger()) return InteractionResult.PASS;
        if (player.startRiding(this)) {
            player.setYRot(this.getYRot());
            player.setYHeadRot(this.getYRot());
            if (player instanceof ServerPlayer who) {
                who.sendOverlayMessage(Component.literal("Hold forward / back to rock. Sneak to get up.").withStyle(ChatFormatting.GOLD));
            }
        }
        return InteractionResult.SUCCESS;
    }

    private boolean mayPickUp(Player player) {
        if (player.isCreative() || this.owner == null || this.owner.equals(player.getUUID())) return true;
        if (player instanceof ServerPlayer who) {
            who.sendOverlayMessage(Component.literal("This isn't your rocking chair."));
        }
        return false;
    }

    private void pickUp(Player player) {
        this.ejectPassengers();
        ItemStack stack = new ItemStack(ModItems.ROCKING_CHAIR.get());
        if (!player.isCreative() && !player.getInventory().add(stack)) this.spawnAtLocation((ServerLevel) this.level(), stack);
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.8F, 1.0F);
        this.discard();
    }

    // punched by its owner: picked up
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            this.discard();
            return true;
        }
        if (source.getEntity() instanceof Player player && this.mayPickUp(player)) {
            this.pickUp(player);
            return true;
        }
        return false;
    }

    // the rider sits on the cushion, which moves as the chair tips (it pivots on the floor under the rockers)
    @Override
    public Vec3 getPassengerRidingPosition(Entity passenger) {
        float tip = this.level().isClientSide() ? this.rock : this.entityData.get(ROCK);
        float yaw = this.getYRot() * Mth.DEG_TO_RAD;
        // back = away from where the chair faces
        double back = SEAT * Mth.sin(tip);
        return this.position().add(Mth.sin(yaw) * back, SEAT * Mth.cos(tip), -Mth.cos(yaw) * back);
    }

    // the rider faces the way the chair faces (their head can turn, like in a boat)
    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        super.positionRider(passenger, move);
        this.clampRotation(passenger);
    }

    @Override
    public void onPassengerTurned(Entity passenger) {
        this.clampRotation(passenger);
    }

    private void clampRotation(Entity passenger) {
        passenger.setYBodyRot(this.getYRot());
        float diff = Mth.wrapDegrees(passenger.getYRot() - this.getYRot());
        float clamped = Mth.clamp(diff, -100.0F, 100.0F);
        passenger.yRotO += clamped - diff;
        passenger.setYRot(passenger.getYRot() + clamped - diff);
        passenger.setYHeadRot(passenger.getYRot());
    }

    // getting up: in front of it
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 front = Vec3.directionFromRotation(0.0F, this.getYRot()).scale(0.9);
        Vec3 out = this.position().add(front);
        return this.level().noCollision(passenger, passenger.getBoundingBox().move(out.subtract(passenger.position()))) ? out
            : this.position().add(0.0, 1.0, 0.0);
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return !this.isVehicle();
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(ModItems.ROCKING_CHAIR.get());
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        if (this.owner != null) output.store("owner", UUIDUtil.CODEC, this.owner);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
    }
}
