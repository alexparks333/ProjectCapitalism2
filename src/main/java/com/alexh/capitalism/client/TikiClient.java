package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

// Smuggler's Wind (a Rum Runner, Bartending.md > The tiki drinks): the boat you're steering goes about 30% faster on
// water. A boat is moved by its driver's own game (the server just follows), so this runs here: every tick the boat
// keeps a little more of its speed, which tops it out about 30% higher. Only on water (on ice it would never stop
// speeding up).
@EventBusSubscriber(modid = Capitalism.MODID, value = Dist.CLIENT)
public final class TikiClient {

    // a boat on water keeps 90% of its speed each tick; 90% x 1.0256 tops it out 30% faster
    private static final double SMUGGLERS_PUSH = 1.0256;

    private TikiClient() {
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !player.hasEffect(ModEffects.SMUGGLERS_WIND)) return;
        if (!(player.getVehicle() instanceof AbstractBoat boat) || boat.getControllingPassenger() != player) return;
        if (!onWater(boat)) return;
        Vec3 move = boat.getDeltaMovement();
        boat.setDeltaMovement(move.x * SMUGGLERS_PUSH, move.y, move.z * SMUGGLERS_PUSH);
    }

    private static boolean onWater(AbstractBoat boat) {
        BlockPos at = boat.blockPosition();
        return boat.level().getFluidState(at).is(FluidTags.WATER) || boat.level().getFluidState(at.below()).is(FluidTags.WATER);
    }
}
