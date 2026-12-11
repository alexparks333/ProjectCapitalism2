package com.alexh.capitalism.player;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModEffects;
import com.alexh.capitalism.core.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

// The special parts of the second round of tiki drinks (Bartending.md > The tiki drinks; the plain potion effects come
// from the drink itself, ModItems):
//  - Lava Bowl: a party bowl, so everyone else within 6 blocks gets the drinker's Regeneration (35 s) and Luck (5 min) too.
//  - Shark Bite: Frenzy, +25% damage while you're in water (arrows count for whoever shot them).
//  - Test Pilot: no fall damage.
//  - Beachcomber's Gold: Beachcomber, digging sand or gravel now and then turns up a little beach find (1 in 25 blocks,
//    at most one every 20 seconds, mostly cheap things), so it's a treat, not a money farm.
// Also: Suffering Bastard (Clear Head) is in player/Intoxication, Island Time (Coco Loco) in mixin/PlayerMixin,
// Smuggler's Wind (Rum Runner) in client/TikiClient, Gale Force (Hurricane) is an attribute (ModEffects).
@EventBusSubscriber(modid = Capitalism.MODID)
public final class TikiEffects {

    public static final double PARTY_RADIUS = 6.0;
    public static final float FRENZY_BONUS = 1.25F;
    public static final float BEACH_FIND_CHANCE = 1F / 25F;
    public static final int BEACH_FIND_COOLDOWN = 20 * 20;

    // What a beach find can be, by weight. Mostly small things; a Nautilus Shell is the lucky one.
    private record Find(Supplier<? extends Item> item, int count, int weight) {
    }

    private static final List<Find> FINDS = List.of(
        new Find(() -> Items.GOLD_NUGGET, 1, 25),
        new Find(() -> Items.BONE, 1, 15),
        new Find(() -> Items.SEA_PICKLE, 1, 15),
        new Find(() -> Items.STRING, 2, 10),
        new Find(ModItems.COCONUT, 1, 10),
        new Find(() -> Items.PRISMARINE_SHARD, 1, 10),
        new Find(() -> Items.CLAY_BALL, 2, 10),
        new Find(() -> Items.NAUTILUS_SHELL, 1, 5));

    // when each player last found something (game time)
    private static final Map<UUID, Long> LAST_FIND = new HashMap<>();

    private TikiEffects() {
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_FIND.remove(event.getEntity().getUUID());
    }

    // ── Lava Bowl: shared with everyone nearby ─────────────────────────────

    @SubscribeEvent
    public static void onDrink(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer drinker) || !event.getItem().is(ModItems.LAVA_BOWL.get())) return;
        ServerLevel level = drinker.level();
        int shared = 0;
        for (ServerPlayer friend : level.getEntitiesOfClass(ServerPlayer.class, drinker.getBoundingBox().inflate(PARTY_RADIUS),
            p -> p != drinker && !p.isSpectator() && p.distanceTo(drinker) <= PARTY_RADIUS)) {
            friend.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 35 * 20));
            friend.addEffect(new MobEffectInstance(MobEffects.LUCK, 5 * 60 * 20));
            friend.sendOverlayMessage(Component.literal(drinker.getName().getString() + " shared a Lava Bowl with you!"));
            level.sendParticles(ParticleTypes.HEART, friend.getX(), friend.getY() + 1, friend.getZ(), 6, 0.3, 0.4, 0.3, 0);
            shared++;
        }
        if (shared > 0) {
            level.playSound(null, drinker.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.6F, 1.4F);
            drinker.sendOverlayMessage(Component.literal("You shared the Lava Bowl with " + shared + (shared == 1 ? " friend!" : " friends!")));
        }
    }

    // ── Frenzy (Shark Bite) and Test Pilot ─────────────────────────────────

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.hasEffect(ModEffects.TEST_PILOT)
            && event.getSource().is(DamageTypeTags.IS_FALL)) {
            event.setCanceled(true);
            return;
        }
        if (event.getSource().getEntity() instanceof ServerPlayer attacker && attacker.hasEffect(ModEffects.FRENZY) && attacker.isInWater()) {
            event.setAmount(event.getAmount() * FRENZY_BONUS);
        }
    }

    // ── Beachcomber (Beachcomber's Gold) ───────────────────────────────────

    @SubscribeEvent
    public static void onBlockDrops(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof Player player) || !player.hasEffect(ModEffects.BEACHCOMBER)) return;
        if (!isBeach(event.getState())) return;
        ServerLevel level = event.getLevel();
        long now = level.getGameTime();
        Long last = LAST_FIND.get(player.getUUID());
        if (last != null && now - last < BEACH_FIND_COOLDOWN) return;
        RandomSource random = level.getRandom();
        if (random.nextFloat() >= BEACH_FIND_CHANCE) return;
        LAST_FIND.put(player.getUUID(), now);
        BlockPos pos = event.getPos();
        event.getDrops().add(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, beachFind(random)));
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.3F);
    }

    // sand of any kind (incl. suspicious sand) and gravel
    public static boolean isBeach(BlockState state) {
        return state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL) || state.is(Blocks.SUSPICIOUS_GRAVEL);
    }

    public static ItemStack beachFind(RandomSource random) {
        int total = FINDS.stream().mapToInt(Find::weight).sum();
        int roll = random.nextInt(total);
        for (Find find : FINDS) {
            roll -= find.weight();
            if (roll < 0) return new ItemStack(find.item().get(), find.count());
        }
        return new ItemStack(Items.GOLD_NUGGET);
    }
}
