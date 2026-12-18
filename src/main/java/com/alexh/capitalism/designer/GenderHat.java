package com.alexh.capitalism.designer;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.List;

// The Gender Hat (Designer.md > The Gender Hat): a Designer Table design in the Hats tab, but for villagers, not pets.
// Right-click a grown villager with it: she becomes one of 20 looks (VillagerLook) with a name to match, for good, and
// the hat is used up. Nothing else about her changes. Babies, villagers that already have a look, and anything that
// isn't a villager (the mod's NPCs aren't villagers) are left alone.
@EventBusSubscriber(modid = Capitalism.MODID)
public enum GenderHat implements Design {
    GENDER_HAT;

    public static final String DOES = "Makes a villager a lady";

    @Override
    public String title() {
        return "Gender Hat";
    }

    @Override
    public Line line() {
        return Line.HATS;
    }

    @Override
    public Item item() {
        return ModItems.GENDER_HAT.get();
    }

    @Override
    public List<Item> patches() {
        return List.of(ModItems.SILK_PATCH.get(), ModItems.VELVET_PATCH.get(), ModItems.EMBROIDERED_PATCH.get(), ModItems.GOLD_TRIM_PATCH.get());
    }

    // (before the villager's trading screen opens, and before a pet's window)
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onUse(PlayerInteractEvent.EntityInteract event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(ModItems.GENDER_HAT.get())) return;
        if (event.getTarget() instanceof Villager villager) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            if (event.getEntity() instanceof ServerPlayer player && player.level() instanceof ServerLevel level) use(player, villager, stack, level);
        } else if (event.getTarget() instanceof Animal) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            if (event.getEntity() instanceof ServerPlayer player) {
                player.sendOverlayMessage(Component.literal("This one's for villagers.").withStyle(ChatFormatting.GRAY));
            }
        }
    }

    public static void use(ServerPlayer player, Villager villager, ItemStack stack, ServerLevel level) {
        String refused = VillagerLook.give(villager, player.getRandom());
        if (refused != null) {
            player.sendOverlayMessage(Component.literal(refused).withStyle(ChatFormatting.GRAY));
            return;
        }
        if (!player.isCreative()) stack.shrink(1);
        level.sendParticles(ParticleTypes.HEART, villager.getX(), villager.getY() + 2.2, villager.getZ(), 7, 0.4, 0.3, 0.4, 0.0);
        level.playSound(null, villager.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1.0F, 1.3F);
        player.sendOverlayMessage(Component.literal("✿ Meet " + villager.getName().getString() + "!").withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
