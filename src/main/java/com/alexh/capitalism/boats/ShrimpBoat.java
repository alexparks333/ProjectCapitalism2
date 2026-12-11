package com.alexh.capitalism.boats;

import com.alexh.capitalism.core.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.level.Level;

// The Shrimp Boat (Boats.md, Fishing.md > The Collection; client/ShrimpBoatModel): the Fisherman's prize for catching
// all 15 rare catches, never sold. A Gulf shrimp trawler: white wooden hull, a high flared bow, the wheelhouse forward,
// a tall mast with two outrigger booms swung out like wings and a net bag hanging from each into the water, a winch,
// the catch piled in crates on the aft deck, gulls circling the mast. Seats four: the helm in the wheelhouse, two on
// the aft deck, one at the bow.
// Fishing from it hauls in mass fish: every ordinary fish caught by someone riding it comes up x2 (CATCH_MULTIPLIER,
// fishing/RareCatchModifier.haul). Rare catches, junk and treasure aren't multiplied.
public class ShrimpBoat extends PremiumBoat {

    public static final int CATCH_MULTIPLIER = 2;

    private static final float[][] SEATS = {
        {8.0F, 0.0F, -4.6F},      // the helm, in the wheelhouse
        {-14.0F, -4.0F, -5.6F},   // the aft deck, on the ice chests
        {-14.0F, 4.0F, -5.6F},
        {18.0F, 0.0F, -7.1F}};    // up on the foredeck

    public ShrimpBoat(EntityType<? extends Boat> type, Level level) {
        super(type, level, () -> ModItems.SHRIMP_BOAT.get());
    }

    // is this entity riding a Shrimp Boat?
    public static boolean aboard(Entity entity) {
        return entity != null && entity.getVehicle() instanceof ShrimpBoat;
    }

    @Override
    protected float[][] seats() {
        return SEATS;
    }

    // its light on its surroundings: the wheelhouse windows, the deck light on the mast
    private static final float[][] LIGHTS = {{7.0F, 0.0F, -10.0F, 7}, {-2.0F, 0.0F, -26.0F, 8}};

    @Override
    protected float[][] lights() {
        return LIGHTS;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide()) return;
        // the nets dragging in the water either side: a little churn where they hang
        if (this.random.nextFloat() < 0.25F) {
            int side = this.random.nextBoolean() ? 1 : -1;
            var at = this.modelPoint(-3.0F, side * 24.0F, 1.0F);
            this.level().addParticle(ParticleTypes.FISHING, at.x + (this.random.nextDouble() - 0.5) * 0.6, this.getY() + 0.3,
                at.z + (this.random.nextDouble() - 0.5) * 0.6, 0.0, 0.0, 0.0);
        }
    }

    @Override
    protected void spray(double speed, double fx, double fz) {
        double y = this.getY() + 0.3;
        for (int side = -1; side <= 1; side += 2) {
            double bx = this.getX() + fx * 1.6 + fz * side * 0.35;
            double bz = this.getZ() + fz * 1.6 - fx * side * 0.35;
            this.level().addParticle(ParticleTypes.SPLASH, bx, y, bz, fz * side * 0.15, 0.1, -fx * side * 0.15);
        }
        this.level().addParticle(ParticleTypes.BUBBLE, this.getX() - fx * 1.6, y - 0.3, this.getZ() - fz * 1.6, 0.0, 0.05, 0.0);
    }
}
