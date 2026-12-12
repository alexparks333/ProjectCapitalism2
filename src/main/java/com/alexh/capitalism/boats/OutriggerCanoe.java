package com.alexh.capitalism.boats;

import com.alexh.capitalism.core.ModItems;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.level.Level;

// The Outrigger Canoe (Boats.md, Friendsville.md > Salty's Logbook; client/OutriggerCanoeModel): Salty's prize for
// filling his Logbook with all of Friendsville's catches, never sold. Like the Fisherman's Shrimp Boat, every ordinary
// fish caught by someone riding it comes up x2 (fishing/RareCatchModifier.haul); rare catches, junk and treasure don't.
public class OutriggerCanoe extends PremiumBoat {

    // the two woven seats (client/OutriggerCanoeModel.SEAT_X, SEAT_Y): forward, left, the seat's height (model y)
    private static final float[][] SEATS = {
        {8.0F, 0.0F, -2.6F},
        {-11.0F, 0.0F, -2.6F}};

    public OutriggerCanoe(EntityType<? extends Boat> type, Level level) {
        super(type, level, () -> ModItems.OUTRIGGER_CANOE.get());
    }

    @Override
    protected float[][] seats() {
        return SEATS;
    }

    @Override
    protected void spray(double speed, double fx, double fz) {
        double y = this.getY() + 0.25;
        this.level().addParticle(net.minecraft.core.particles.ParticleTypes.SPLASH, this.getX() + fx * 1.4, y, this.getZ() + fz * 1.4, 0.0, 0.08, 0.0);
        this.level().addParticle(net.minecraft.core.particles.ParticleTypes.BUBBLE, this.getX() - fx * 1.4, y - 0.3, this.getZ() - fz * 1.4, 0.0, 0.05, 0.0);
    }
}
