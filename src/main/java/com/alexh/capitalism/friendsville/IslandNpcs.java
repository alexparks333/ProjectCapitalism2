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
        IslandData.Built by = IslandData.get(level.getServer()).placed(role);
        if (by != null) return by.pos();
        // the card game's challengers stand only where an admin put them (/admin npc challenger)
        if (role.placedOnly()) return null;
        List<BlockPos> marks = IslandData.get(level.getServer()).marks(role.home, role.mark);
        return marks.size() > role.seat ? marks.get(role.seat) : null;
    }

    static float yaw(ServerLevel level, IslandNpc.Role role) {
        IslandData.Built by = IslandData.get(level.getServer()).placed(role);
        if (by != null) return by.facing();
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

    // /admin npc challenger <bobby|holly|nigel|sleeves> [remove]: a card game challenger stands where you stand, facing the
    // way you look (kept: IslandData.placed); remove takes them away. They're nowhere till placed.
    @SubscribeEvent
    public static void onRegisterCommands(net.neoforged.neoforge.event.RegisterCommandsEvent event) {
        var who = net.minecraft.commands.Commands.argument("who", com.mojang.brigadier.arguments.StringArgumentType.word())
            .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(List.of("bobby", "holly", "nigel", "sleeves"), b));
        event.getDispatcher().register(net.minecraft.commands.Commands.literal("admin").requires(net.minecraft.commands.Commands.hasPermission(new net.minecraft.server.permissions.PermissionCheck.Require(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)))
            .then(net.minecraft.commands.Commands.literal("npc").then(net.minecraft.commands.Commands.literal("challenger")
                .then(who.executes(c -> placeChallenger(c, false))
                    .then(net.minecraft.commands.Commands.literal("remove").executes(c -> placeChallenger(c, true)))))
                // /admin npc removenearest: takes away the nearest of this mod's NPCs (within 8 blocks), whatever it is: for
                // a leftover nothing else will tidy up (one from an older build)
                .then(net.minecraft.commands.Commands.literal("removenearest").executes(IslandNpcs::removeNearest))));
    }

    private static int removeNearest(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        net.minecraft.world.entity.Mob best = null;
        for (net.minecraft.world.entity.Mob m : player.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, player.getBoundingBox().inflate(8))) {
            if (!Capitalism.MODID.equals(net.minecraft.world.entity.EntityType.getKey(m.getType()).getNamespace())) continue;
            if (m instanceof net.minecraft.world.entity.TamableAnimal) continue;
            if (best == null || m.distanceToSqr(player) < best.distanceToSqr(player)) best = m;
        }
        if (best == null) {
            c.getSource().sendFailure(net.minecraft.network.chat.Component.literal("None of the mod's NPCs within 8 blocks."));
            return 0;
        }
        String what = best.getName().getString() + " (" + net.minecraft.world.entity.EntityType.getKey(best.getType()) + ")";
        // an islander with a spot would only come back: take its spot away instead, if an admin placed it
        if (best instanceof IslandNpc isl && isl.role() != null && isl.role().placedOnly()) {
            IslandData.get(player.level().getServer()).place(isl.role(), null, 0F);
        }
        if (player.level() instanceof ServerLevel level) level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, best.getX(), best.getY() + 1, best.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
        best.discard();
        c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("Removed " + what + ". If it has a spot it'll be back within 30 seconds: remove its spot instead.").withStyle(net.minecraft.ChatFormatting.GREEN), true);
        return 1;
    }

    private static int placeChallenger(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> c, boolean reset) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        String name = com.mojang.brigadier.arguments.StringArgumentType.getString(c, "who");
        IslandNpc.Role role = switch (name) {
            case "bobby" -> IslandNpc.Role.BOBBY;
            case "holly" -> IslandNpc.Role.HOLLY;
            case "nigel" -> IslandNpc.Role.NIGEL;
            case "sleeves" -> IslandNpc.Role.SLEEVES;
            default -> null;
        };
        if (role == null) {
            c.getSource().sendFailure(net.minecraft.network.chat.Component.literal("Who? bobby, holly, nigel or sleeves."));
            return 0;
        }
        if (!Friendsville.in(player)) {
            c.getSource().sendFailure(net.minecraft.network.chat.Component.literal("Go to Friendsville first (/admin friendsville)."));
            return 0;
        }
        ServerLevel level = (ServerLevel) player.level();
        IslandData.get(level.getServer()).place(role, reset ? null : player.blockPosition(), player.getYRot());
        ensure(level, role);
        c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal(reset ? role.title + " is gone (place them again any time)."
            : role.title + " stands here now, facing the way you look. (Step aside: they're there.)").withStyle(net.minecraft.ChatFormatting.GREEN), true);
        return 1;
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
