package com.alexh.capitalism.economy;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// Chest boats and chest minecarts (any vehicle that holds items: ContainerEntity) are locked like chests
// (economy/ContainerLocks): the FIRST player to use one (to ride it or open it) owns it. After that only its owner (or an
// admin) can open it, ride it or break it; everyone else is told whose it is. And the gold in it counts as its owner's,
// like a chest's (net worth, the death tax: GoldLeaderboard.recount calls recount here), so it's no hiding place.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class VehicleLocks {

    // where each owned vehicle was last counted (the ledger keys containers by place; a vehicle moves)
    private static final Map<UUID, GlobalPos> COUNTED_AT = new HashMap<>();

    private VehicleLocks() {
    }

    public static @Nullable ContainerOwner ownerOf(Entity e) {
        if (!(e instanceof ContainerEntity)) return null;
        ContainerOwner o = e.getExistingDataOrNull(ModAttachments.CONTAINER_OWNER);
        return o == null || o.equals(ContainerOwner.NONE) ? null : o;
    }

    private static boolean admin(ServerPlayer player) {
        return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    // using it: claim it if nobody has, or keep others out
    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof ContainerEntity) || !(event.getEntity() instanceof ServerPlayer player)) return;
        Entity target = event.getTarget();
        ContainerOwner owner = ownerOf(target);
        if (owner == null) {
            target.setData(ModAttachments.CONTAINER_OWNER, new ContainerOwner(player.getUUID(), player.getGameProfile().name(), true));
            player.sendOverlayMessage(Component.literal("Locked to you.").withStyle(ChatFormatting.GOLD));
            return;
        }
        if (owner.isOwnedBy(player.getUUID())) return;
        if (admin(player)) {
            player.sendOverlayMessage(Component.literal("Admin: using " + owner.name() + "'s.").withStyle(ChatFormatting.LIGHT_PURPLE));
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        player.sendOverlayMessage(Component.literal("Locked - owned by " + owner.name()).withStyle(ChatFormatting.RED));
        player.level().playSound(null, target.blockPosition(), SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    // breaking it: only its owner
    @SubscribeEvent
    public static void onHit(AttackEntityEvent event) {
        if (!(event.getTarget() instanceof ContainerEntity) || !(event.getEntity() instanceof ServerPlayer player)) return;
        ContainerOwner owner = ownerOf(event.getTarget());
        if (owner == null || owner.isOwnedBy(player.getUUID()) || admin(player)) return;
        event.setCanceled(true);
        player.sendOverlayMessage(Component.literal("Locked - owned by " + owner.name()).withStyle(ChatFormatting.RED));
    }

    // shooting it (an arrow breaks a minecart or boat, spilling what's in it): only its owner's or an admin's shots land
    @SubscribeEvent
    public static void onShot(net.neoforged.neoforge.event.entity.ProjectileImpactEvent event) {
        if (!(event.getRayTraceResult() instanceof net.minecraft.world.phys.EntityHitResult hit)) return;
        ContainerOwner owner = ownerOf(hit.getEntity());
        if (owner == null) return;
        if (event.getProjectile().getOwner() instanceof ServerPlayer shooter && (owner.isOwnedBy(shooter.getUUID()) || admin(shooter))) return;
        event.setCanceled(true);
        event.getProjectile().discard();
    }

    // (GoldLeaderboard.recount, after the block containers) every loaded owned vehicle's gold, at where it is now. (The
    // block-container pass just before drops any entry whose spot is loaded but holds no container block, so a vehicle's
    // old spot, or a broken one, goes; one in an unloaded chunk keeps its last count, like a chest.)
    static void recount(net.minecraft.server.MinecraftServer server, GoldLedger ledger) {
        Map<UUID, GlobalPos> seen = new HashMap<>();
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity e : level.getAllEntities()) {
                ContainerOwner owner = ownerOf(e);
                if (owner == null || !(e instanceof Container container)) continue;
                GlobalPos at = GlobalPos.of(level.dimension(), BlockPos.containing(e.position()));
                GlobalPos was = COUNTED_AT.get(e.getUUID());
                if (was != null && !was.equals(at)) ledger.removeContainer(was);
                ledger.setContainer(at, owner.owner(), GoldMoney.deepCount(container));
                seen.put(e.getUUID(), at);
            }
        }
        COUNTED_AT.putAll(seen);
    }
}
