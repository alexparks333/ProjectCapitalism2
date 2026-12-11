package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.friendsville.MegalodonPup;
import com.alexh.capitalism.network.SharkBitePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

// Riding a Megalodon Pup (friendsville/MegalodonPup), on the client: left-click is its bite (it lunges ahead here, where
// it's moved, and the server is told: network/SharkBitePacket), never your own swing. And what's in the water round you
// glows while you ride (glows(), asked by mixin/MinecraftMixin).
@EventBusSubscriber(modid = Capitalism.MODID, value = Dist.CLIENT)
public final class MegalodonPupClient {

    public static final double HUNT_RANGE = 32.0;

    private MegalodonPupClient() {
    }

    private static MegalodonPup riding(Minecraft mc) {
        return mc.player != null && mc.player.getVehicle() instanceof MegalodonPup pup ? pup : null;
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        MegalodonPup pup = riding(mc);
        if (pup == null || mc.gui.screen() != null) return;
        boolean bit = false;
        while (mc.options.keyAttack.consumeClick()) bit = true;
        if (!bit) return;
        ClientPacketDistributor.sendToServer(new SharkBitePacket());
        Vec3 ahead = Entity.calculateViewVector(0.0F, pup.getYRot());
        pup.setDeltaMovement(pup.getDeltaMovement().add(ahead.scale(0.45)));
    }

    // no swing, no block breaking while you ride it
    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isAttack() && riding(Minecraft.getInstance()) != null) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    // riding a pup: everything alive in the water near you shows through it
    public static boolean glows(Entity entity) {
        Minecraft mc = Minecraft.getInstance();
        if (riding(mc) == null || entity == mc.player || entity instanceof MegalodonPup || !(entity instanceof LivingEntity living)) return false;
        return living.isAlive() && living.isInWater() && entity.distanceToSqr(mc.player) <= HUNT_RANGE * HUNT_RANGE;
    }
}
