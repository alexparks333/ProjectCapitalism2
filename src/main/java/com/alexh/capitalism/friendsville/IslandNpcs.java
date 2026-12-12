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
        if (IslandData.get(level.getServer()).hidden(role)) return null;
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

    // /admin npc islander <who> [remove|reset]: a Friendsville islander (Daisy, Shellby, Coco... or a card challenger)
    //   stands where you stand, facing the way you look (kept: IslandData.placed);
    //   remove: gone for good (IslandData.hidden; a challenger: just not placed); reset: back at their building's own spot
    //   (a challenger: nowhere till placed again).
    // /admin npc challenger <bobby|holly|nigel|sleeves> [remove]: the same, for the challengers.
    // /admin npc removenearest: takes away the nearest of this mod's NPCs (within 8 blocks); an islander for good.
    private static final List<String> ISLANDERS = List.of("coco", "daisy", "shellby", "salty", "coral", "sandy", "marlin", "bobby", "holly", "nigel", "sleeves");

    private static IslandNpc.Role role(String name) {
        return switch (name) {
            case "coco" -> IslandNpc.Role.BARKEEP;
            case "daisy" -> IslandNpc.Role.CLERK;
            case "shellby" -> IslandNpc.Role.DEALER;
            case "salty" -> IslandNpc.Role.FISHER;
            case "coral" -> IslandNpc.Role.CORAL;
            case "sandy" -> IslandNpc.Role.SANDY;
            case "marlin" -> IslandNpc.Role.MARLIN;
            case "bobby" -> IslandNpc.Role.BOBBY;
            case "holly" -> IslandNpc.Role.HOLLY;
            case "nigel" -> IslandNpc.Role.NIGEL;
            case "sleeves" -> IslandNpc.Role.SLEEVES;
            default -> null;
        };
    }

    private static final int HERE = 0, REMOVE = 1, RESET = 2;

    @SubscribeEvent
    public static void onRegisterCommands(net.neoforged.neoforge.event.RegisterCommandsEvent event) {
        var islander = net.minecraft.commands.Commands.argument("who", com.mojang.brigadier.arguments.StringArgumentType.word())
            .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(ISLANDERS, b));
        var challenger = net.minecraft.commands.Commands.argument("who", com.mojang.brigadier.arguments.StringArgumentType.word())
            .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(List.of("bobby", "holly", "nigel", "sleeves"), b));
        event.getDispatcher().register(net.minecraft.commands.Commands.literal("admin").requires(net.minecraft.commands.Commands.hasPermission(new net.minecraft.server.permissions.PermissionCheck.Require(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)))
            .then(net.minecraft.commands.Commands.literal("npc")
                .then(net.minecraft.commands.Commands.literal("islander")
                    .then(islander.executes(c -> moveIslander(c, HERE))
                        .then(net.minecraft.commands.Commands.literal("remove").executes(c -> moveIslander(c, REMOVE)))
                        .then(net.minecraft.commands.Commands.literal("reset").executes(c -> moveIslander(c, RESET)))))
                .then(net.minecraft.commands.Commands.literal("challenger")
                    .then(challenger.executes(c -> moveIslander(c, HERE))
                        .then(net.minecraft.commands.Commands.literal("remove").executes(c -> moveIslander(c, REMOVE)))))
                .then(net.minecraft.commands.Commands.literal("removenearest").executes(IslandNpcs::removeNearest))));
    }

    private static String nameOf(IslandNpc.Role role) {
        for (String n : ISLANDERS) if (role(n) == role) return n;
        return role.id;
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
        String after = " If it has a spot it'll be back within 30 seconds: remove its spot instead.";
        // an islander: gone for good (else it'd be back at its spot in 30 seconds)
        if (best instanceof IslandNpc isl && isl.role() != null) {
            IslandNpc.Role role = isl.role();
            IslandData data = IslandData.get(player.level().getServer());
            if (role.placedOnly()) data.place(role, null, 0F);
            else data.hide(role, true);
            after = " Gone for good. Bring them back: /admin npc islander " + nameOf(role) + " (where you stand) or ... " + nameOf(role) + " reset (their building's spot).";
        }
        if (player.level() instanceof ServerLevel level) level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, best.getX(), best.getY() + 1, best.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
        best.discard();
        String msg = "Removed " + what + "." + after;
        c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal(msg).withStyle(net.minecraft.ChatFormatting.GREEN), true);
        return 1;
    }

    private static int moveIslander(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> c, int how) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        IslandNpc.Role role = role(com.mojang.brigadier.arguments.StringArgumentType.getString(c, "who"));
        if (role == null) {
            c.getSource().sendFailure(net.minecraft.network.chat.Component.literal("Who? " + String.join(", ", ISLANDERS) + "."));
            return 0;
        }
        if (!Friendsville.in(player)) {
            c.getSource().sendFailure(net.minecraft.network.chat.Component.literal("Go to Friendsville first (/admin friendsville)."));
            return 0;
        }
        ServerLevel level = (ServerLevel) player.level();
        IslandData data = IslandData.get(level.getServer());
        String msg;
        if (how == HERE) {
            data.hide(role, false);
            data.place(role, player.blockPosition(), player.getYRot());
            msg = role.title + " stands here now, facing the way you look. (Step aside: they're there.)";
        } else if (how == REMOVE) {
            data.place(role, null, 0F);
            if (!role.placedOnly()) data.hide(role, true);
            msg = role.title + " is gone for good. Bring them back: /admin npc islander " + nameOf(role) + (role.placedOnly() ? "" : " (or ... reset)") + ".";
        } else {
            data.place(role, null, 0F);
            data.hide(role, false);
            msg = role.placedOnly() ? role.title + " is nowhere till you place them again." : role.title + " is back at their building's own spot.";
        }
        ensure(level, role);
        c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal(msg).withStyle(net.minecraft.ChatFormatting.GREEN), true);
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
