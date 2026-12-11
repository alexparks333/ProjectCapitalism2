package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModEntities;
import com.alexh.capitalism.orders.Friendsville;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;

// Keeps Friendsville's people at their buildings (IslandNpc): each Role stands at its building's "npc" mark, facing
// out of its door. Every 30 seconds (and as soon as a building goes up) any missing one is put there and any extra
// or stray one leaves.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class IslandNpcs {

    private IslandNpcs() {
    }

    // where this role stands, or null if its building isn't up
    static BlockPos spot(ServerLevel level, IslandNpc.Role role) {
        List<BlockPos> marks = IslandData.get(level.getServer()).marks(role.home, "npc");
        return marks.isEmpty() ? null : marks.getFirst();
    }

    static float yaw(ServerLevel level, IslandNpc.Role role) {
        IslandData.Built b = IslandData.get(level.getServer()).where(role.home);
        return b == null ? 0F : b.direction().toYRot();
    }

    // is it the one for its role, standing at its spot?
    static boolean wanted(IslandNpc npc) {
        if (!(npc.level() instanceof ServerLevel level) || level.dimension() != Friendsville.KEY) return false;
        IslandNpc.Role role = npc.role();
        if (role == null) return false;
        BlockPos spot = spot(level, role);
        return spot != null && npc.position().distanceToSqr(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5) < 2.25;
    }

    // the people for this building, right now
    public static void placeFor(ServerLevel level, IslandBuildings.Kind kind) {
        for (IslandNpc.Role role : IslandNpc.Role.values()) if (role.home == kind) ensure(level, role);
    }

    static void ensure(ServerLevel level, IslandNpc.Role role) {
        BlockPos spot = spot(level, role);
        List<? extends IslandNpc> here = level.getEntities(ModEntities.ISLAND_NPC.get(), n -> n.role() == role);
        // their building isn't up (or was taken down): nobody of theirs stays about
        if (spot == null) {
            for (IslandNpc n : here) n.discard();
            return;
        }
        if (!level.isLoaded(spot)) {
            for (IslandNpc n : here) if (!wanted(n)) n.discard();
            return;
        }
        boolean have = false;
        for (IslandNpc n : here) {
            if (!have && wanted(n)) have = true;
            else if (!wanted(n) || have) n.discard();
        }
        if (have) return;
        IslandNpc npc = ModEntities.ISLAND_NPC.get().create(level, EntitySpawnReason.COMMAND);
        if (npc == null) return;
        float yaw = yaw(level, role);
        npc.setRole(role);
        npc.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, yaw, 0F);
        npc.setYHeadRot(yaw);
        npc.setYBodyRot(yaw);
        level.addFreshEntity(npc);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 600 != 7) return;
        ServerLevel level = Friendsville.level(event.getServer());
        if (level == null || level.players().isEmpty()) return;
        for (IslandNpc.Role role : IslandNpc.Role.values()) ensure(level, role);
    }

    // into their inventory, or at their feet if it's full
    public static void give(Player player, ItemStack stack) {
        player.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
    }

    // how many of `item` they carry, and taking some
    public static int count(ServerPlayer player, java.util.function.Predicate<ItemStack> what) {
        int n = 0;
        for (ItemStack s : player.getInventory().getNonEquipmentItems()) if (what.test(s)) n += s.getCount();
        return n;
    }

    public static void take(ServerPlayer player, java.util.function.Predicate<ItemStack> what, int count) {
        int left = count;
        for (ItemStack s : player.getInventory().getNonEquipmentItems()) {
            if (left <= 0) break;
            if (!what.test(s)) continue;
            int n = Math.min(left, s.getCount());
            s.shrink(n);
            left -= n;
        }
        player.getInventory().setChanged();
    }
}
