package com.alexh.capitalism.cases;

import com.alexh.capitalism.Capitalism;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

// Grandpa Phoenix's bunker blocks (Cases.md): his crates (CrateBlock), the room doors (RoomDoorBlock) and the bunker
// decorations (BunkerDecorBlock). Not craftable: an op in Creative puts them down, and only an op in Creative can break
// them (they're as hard as bedrock; explosions and pistons leave them alone).
@EventBusSubscriber(modid = Capitalism.MODID)
public final class Bunker {

    // a block of his bunker
    public interface Part {
    }

    private Bunker() {
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onBreak(BreakBlockEvent event) {
        if (!(event.getState().getBlock() instanceof Part)) return;
        Player player = event.getPlayer();
        if (player instanceof ServerPlayer sp && Crates.admin(sp)) return;
        event.setCanceled(true);
        if (player instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.literal("That's Grandpa Phoenix's. Hands off.").withStyle(ChatFormatting.GRAY));
    }
}
