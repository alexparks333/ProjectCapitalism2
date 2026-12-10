package com.alexh.capitalism.town;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

// The Ol' Mayor (OlMayor.md): the town's founder, hidden in a secret room under the Town Hall. An old man with a big
// white beard, round spectacles and denim overalls, rocking in his rocking chair (it's part of him: client/OlMayorModel).
// An admin puts him there (/admin npc olmayor: exactly where they stand, facing their way); he never leaves that spot.
// Right-click him: his story (town/OlMayorQuest), each player on their own chapter, and his Old Trunk once it's done.
// He's hidden: his name only shows when you look right at him, and never through walls (isDiscrete, like a sneaking
// player's). Can't be hurt or pushed, never despawns. His chair creaks as he rocks.
public class OlMayor extends PathfinderMob {

    // his name's colour: old gold
    public static final int COLOR = 0xD8B25A;
    // one rock back and forth, in ticks (client/OlMayorModel rocks on the same beat)
    public static final float ROCK_TICKS = 70.0F;

    private @Nullable Vec3 home;
    private float homeYaw;

    public OlMayor(EntityType<? extends OlMayor> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setCustomName(Component.literal("The Ol' Mayor").withStyle(s -> s.withColor(TextColor.fromRgb(COLOR))));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.0).add(Attributes.MAX_HEALTH, 20.0);
    }

    @Override
    protected void registerGoals() {
        // he only turns his head to whoever comes close
        this.goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 6.0F, 1.0F));
    }

    // his name tag never shows through walls: he's a secret
    @Override
    public boolean isDiscrete() {
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            // the game turns a mob's body after its head; his chair stays put (only his head follows you)
            this.yBodyRot = this.getYRot();
            this.yBodyRotO = this.getYRot();
            this.creak();
            return;
        }
        if (this.home == null) {
            this.home = this.position();
            this.homeYaw = this.getYRot();
        }
        if (this.position().distanceToSqr(this.home) > 0.04) this.teleportTo(this.home.x, this.home.y, this.home.z);
        this.setYRot(this.homeYaw);
        this.yBodyRot = this.homeYaw;
    }

    // (client) the chair creaks at the back of each rock
    private void creak() {
        if (this.tickCount % (int) ROCK_TICKS == (int) (ROCK_TICKS * 0.25F) && this.random.nextInt(3) != 0) {
            this.level().playLocalSound(this.getX(), this.getY(), this.getZ(), SoundEvents.LADDER_STEP, SoundSource.NEUTRAL,
                0.25F, 0.6F + this.random.nextFloat() * 0.1F, false);
        }
    }

    // is this player close enough to one of him to use his screen
    public static boolean near(ServerPlayer player) {
        return !player.level().getEntitiesOfClass(OlMayor.class, player.getBoundingBox().inflate(8.0)).isEmpty();
    }

    // (/admin npc olmayor) sit exactly here, facing this way
    public void placeAt(Vec3 at, float yaw) {
        this.home = at;
        this.homeYaw = yaw;
        this.snapTo(at.x, at.y, at.z, yaw, 0.0F);
        this.setYHeadRot(yaw);
        this.yBodyRot = yaw;
    }

    // (/admin npc olmayor remove) gone, in a puff of dust
    public void leave() {
        if (this.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.8, this.getZ(), 16, 0.4, 0.5, 0.4, 0.02);
        }
        this.discard();
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer who) {
            OlMayorQuest.open(who);
            this.playSound(SoundEvents.VILLAGER_AMBIENT, 0.7F, 0.6F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, damage);
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    // an old man's hums and mumbles, now and then
    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return SoundEvents.VILLAGER_AMBIENT;
    }

    @Override
    public float getVoicePitch() {
        return 0.6F + this.random.nextFloat() * 0.06F;
    }

    @Override
    protected float getSoundVolume() {
        return 0.4F;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 600;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (this.home != null) {
            output.putDouble("home_x", this.home.x);
            output.putDouble("home_y", this.home.y);
            output.putDouble("home_z", this.home.z);
            output.putFloat("home_yaw", this.homeYaw);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        double y = input.getDoubleOr("home_y", Double.NaN);
        if (!Double.isNaN(y)) {
            this.home = new Vec3(input.getDoubleOr("home_x", 0), y, input.getDoubleOr("home_z", 0));
            this.homeYaw = input.getFloatOr("home_yaw", 0.0F);
        }
    }
}
