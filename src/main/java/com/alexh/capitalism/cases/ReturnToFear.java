package com.alexh.capitalism.cases;

import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.function.Consumer;

// Return To Fear (Cases.md; the Traveling Merchant sells it, Town.md; a Classified prize in the Blood Moon Crate): a
// little skull. Right-click: it takes you back to where you last died (any dimension), with a minute each of Fire
// Resistance, Slow Falling and Water Breathing, so you can get to your things. Used up. Nothing to go back to (never
// died, or died in the void): it stays in your hand.
@net.neoforged.fml.common.EventBusSubscriber(modid = com.alexh.capitalism.Capitalism.MODID)
public class ReturnToFear extends Item {

    public static final int EFFECT_TICKS = 20 * 60;

    public ReturnToFear(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);
        Optional<GlobalPos> death = sp.getLastDeathLocation();
        if (death.isEmpty()) {
            sp.sendOverlayMessage(Component.literal("You haven't died yet. Nothing to go back to.").withStyle(ChatFormatting.GRAY));
            return InteractionResult.FAIL;
        }
        ServerLevel there = sp.level().getServer().getLevel(death.get().dimension());
        if (there == null || death.get().pos().getY() < there.getMinY()) {
            sp.sendOverlayMessage(Component.literal("Your last death was somewhere it can't take you.").withStyle(ChatFormatting.GRAY));
            return InteractionResult.FAIL;
        }
        ServerLevel here = sp.level();
        here.sendParticles(ParticleTypes.SOUL, sp.getX(), sp.getY() + 1.0, sp.getZ(), 24, 0.4, 0.6, 0.4, 0.03);
        here.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.2F, 0.7F);
        Vec3 to = Vec3.atBottomCenterOf(death.get().pos());
        sp.teleport(new TeleportTransition(there, to, Vec3.ZERO, sp.getYRot(), sp.getXRot(), TeleportTransition.DO_NOTHING));
        sp.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, EFFECT_TICKS));
        sp.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, EFFECT_TICKS));
        sp.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, EFFECT_TICKS));
        arrive(there, to);
        sp.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 30, 0, false, false, false));
        stack.consume(1, sp);
        sp.sendOverlayMessage(Component.literal("Back to where you fell...").withStyle(ChatFormatting.DARK_AQUA));
        return InteractionResult.SUCCESS;
    }

    // ── the arrival: you rise out of a vortex of souls (ARRIVAL_TICKS): a ring of soul fire collapsing in on the spot,
    // souls streaming up round you in a spiral, a deep whoosh; it ends in a burst of soul fire ──
    public static final int ARRIVAL_TICKS = 30;

    private record Arrival(ServerLevel level, Vec3 at, int[] t) {
    }

    private static final java.util.List<Arrival> ARRIVING = new java.util.ArrayList<>();

    static void arrive(ServerLevel level, Vec3 at) {
        ARRIVING.add(new Arrival(level, at, new int[]{0}));
        level.sendParticles(ParticleTypes.SCULK_SOUL, at.x, at.y + 0.2, at.z, 40, 1.2, 0.1, 1.2, 0.02);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.2, at.z, 20, 1.0, 0.1, 1.0, 0.03);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.PLAYERS, 1.2F, 0.6F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.5F, 0.5F);
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (ARRIVING.isEmpty()) return;
        for (java.util.Iterator<Arrival> it = ARRIVING.iterator(); it.hasNext(); ) {
            Arrival a = it.next();
            int t = a.t()[0]++;
            float q = t / (float) ARRIVAL_TICKS;
            Vec3 at = a.at();
            // the ring of soul fire closing in
            double r = 2.2 * (1.0 - q);
            var ring = new com.alexh.capitalism.network.ParticleBatchPacket.Broadcast(a.level());
            for (int i = 0; i < 16; i++) {
                double ang = i * Math.PI * 2 / 16 + t * 0.15;
                ring.add(ParticleTypes.SOUL_FIRE_FLAME, at.x + Math.cos(ang) * r, at.y + 0.1, at.z + Math.sin(ang) * r);
            }
            ring.send();
            // souls spiralling up
            for (int i = 0; i < 3; i++) {
                double ang = t * 0.6 + i * Math.PI * 2 / 3;
                double h = (t % 10) / 10.0 * 2.2;
                a.level().sendParticles(ParticleTypes.SOUL, at.x + Math.cos(ang) * 0.6, at.y + h, at.z + Math.sin(ang) * 0.6, 1, 0, 0.05, 0, 0.01);
            }
            if (t >= ARRIVAL_TICKS) {
                a.level().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 1.0, at.z, 50, 0.5, 1.0, 0.5, 0.08);
                a.level().playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.9F, 0.5F);
                it.remove();
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.literal("Right-click: back to where you last died,").withStyle(ChatFormatting.GRAY));
        builder.accept(Component.literal("with 1:00 of Fire Resistance, Slow Falling and Water Breathing.").withStyle(ChatFormatting.GRAY));
        builder.accept(Component.literal("Used up.").withStyle(ChatFormatting.DARK_GRAY));
    }
}
