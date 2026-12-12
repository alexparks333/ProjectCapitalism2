package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import net.minecraft.client.Minecraft;
import net.minecraft.client.tutorial.TutorialSteps;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

// Minecraft's beginner hints ("Destroy the tree", "Open your inventory"...) never show: a fresh install gets them,
// and the mod has its own guides. Turned off (and saved in options.txt) the moment a player joins a world.
@EventBusSubscriber(modid = Capitalism.MODID, value = Dist.CLIENT)
public final class NoTutorial {

    private NoTutorial() {
    }

    @SubscribeEvent
    public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.tutorialStep != TutorialSteps.NONE) mc.getTutorial().setStep(TutorialSteps.NONE);
    }
}
