package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.network.CardWaitersPacket;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

import java.util.Set;
import java.util.UUID;

// A player sat at a Player vs Player card table waiting for an opponent (network/CardWaitersPacket): a little trading
// card bobbing over their head, its back facing you, and "Waiting..." under it, for everyone to see. (Not over your
// own head: you have the waiting screen.)
@EventBusSubscriber(modid = Capitalism.MODID, value = Dist.CLIENT)
public final class CardWaitIcon {

    private static volatile Set<UUID> waiting = Set.of();
    // on a player's render state: they're waiting (the height to draw over)
    private static final ContextKey<Float> WAITING = new ContextKey<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "card_waiting"));

    private CardWaitIcon() {
    }

    public static void receive(CardWaitersPacket packet) {
        waiting = Set.copyOf(packet.waiting());
    }

    public static void extract(Player player, AvatarRenderState state) {
        if (!waiting.isEmpty() && waiting.contains(player.getUUID())) state.setRenderData(WAITING, state.boundingBoxHeight);
    }

    @SubscribeEvent
    public static void onRender(RenderLivingEvent.Post<?, ?, ?> event) {
        LivingEntityRenderState state = event.getRenderState();
        Float height = state.getRenderData(WAITING);
        if (height == null || state.isInvisible) return;
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        PoseStack pose = event.getPoseStack();
        SubmitNodeCollector out = event.getSubmitNodeCollector();
        float t = (mc.level == null ? 0 : mc.level.getGameTime()) + state.partialTick;
        float lift = height + (state.nameTag != null ? 0.95F : 0.6F) + 0.06F * (float) Math.sin(t / 8.0);
        pose.pushPose();
        pose.translate(0.0F, lift, 0.0F);
        pose.rotate(mc.gameRenderer.mainCamera().rotation());
        pose.scale(0.025F, -0.025F, 0.025F);
        // the card: a gold edge, a deep violet back with a lighter diamond, tipped a little side to side
        float w = 7, h = 10;
        rect(out, pose, -w - 1, -h - 1, w + 1, h + 1, 0xFF140C24);
        layer(pose);
        rect(out, pose, -w, -h, w, h, 0xFFE3B44C);
        layer(pose);
        rect(out, pose, -w + 1.5F, -h + 1.5F, w - 1.5F, h - 1.5F, 0xFF4A2A7A);
        layer(pose);
        rect(out, pose, -3, -5, 3, 5, 0xFF7A52B8);
        layer(pose);
        rect(out, pose, -1.5F, -2.5F, 1.5F, 2.5F, 0xFFF4D58A);
        layer(pose);
        // "Waiting...", the dots going round
        String dots = ".".repeat((int) (t / 8 % 4));
        String text = "Waiting" + dots;
        pose.pushPose();
        pose.translate(0, h + 3, 0);
        pose.scale(0.6F, 0.6F, 0.6F);
        out.submitText(pose, -font.width("Waiting...") / 2.0F, 0, Component.literal(text).getVisualOrderText(), false, Font.DisplayMode.NORMAL,
            0xF000F0, 0xFFF4D58A, 0, 0xFF140C24);
        pose.popPose();
        pose.popPose();
    }

    private static void rect(SubmitNodeCollector out, PoseStack pose, float x0, float y0, float x1, float y1, int argb) {
        out.submitTextBackground(pose, x0, y0, x1, y1, argb, Font.DisplayMode.NORMAL, 0xF000F0);
    }

    // each piece just in front of the last
    private static void layer(PoseStack pose) {
        pose.translate(0.0F, 0.0F, 0.12F);
    }
}
