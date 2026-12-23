package com.alexh.capitalism.town;

import com.alexh.capitalism.Capitalism;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

// The protected town center (Town.isProtected): nobody can break or place blocks there (creative players included),
// except ops, and on a lot of town land its owner and its tenant (realestate/Properties, RealEstate.md). Explosions
// leave its blocks alone. Below TOWN_PROTECT_MIN_Y it's ordinary ground.
// The one exception: Coolant Pipes and Water Pumps (DataCenters.md) can be put down and taken up anywhere in the town
// center by anyone, so a data center can be piped to the town's water (not in Friendsville).
// All of Friendsville (orders/Friendsville.KEY: the island, its sea, everything) is protected the same way, fully:
// only ops build there (Friendsville.md > Protection).
@EventBusSubscriber(modid = Capitalism.MODID)
public final class TownProtection {

    private TownProtection() {
    }

    // protected: the town center, or anywhere in Friendsville
    public static boolean isProtected(Level level, BlockPos pos) {
        return friendsville(level) || Town.isProtected(level, pos);
    }

    public static boolean friendsville(Level level) {
        return level.dimension() == com.alexh.capitalism.orders.Friendsville.KEY;
    }

    // An op in creative: builds anywhere. In survival an op is protected like everyone else (no accidents while playing).
    public static boolean canBuild(Player player) {
        return player instanceof ServerPlayer serverPlayer && serverPlayer.isCreative()
            && serverPlayer.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    // Can this player build at this spot of the town center: an op, or the owner or tenant of the lot it's on
    public static boolean canBuildAt(Player player, Level level, BlockPos pos) {
        return canBuild(player) || (!friendsville(level) && com.alexh.capitalism.realestate.Properties.canBuild(player, level, pos));
    }

    // Coolant Pipes and Water Pumps: anyone can place and break them in town (not Friendsville)
    public static boolean coolingBlock(Level level, net.minecraft.world.level.block.state.BlockState state) {
        return !friendsville(level) && (state.getBlock() instanceof com.alexh.capitalism.datacenter.CoolantPipeBlock
            || state.getBlock() instanceof com.alexh.capitalism.datacenter.WaterPumpBlock);
    }

    @SubscribeEvent
    public static void onBreak(BreakBlockEvent event) {
        if (!(event.getLevel() instanceof Level level) || !isProtected(level, event.getPos())) return;
        if (coolingBlock(level, event.getState())) return;
        Player player = event.getPlayer();
        if (canBuildAt(player, level, event.getPos())) return;
        event.setCanceled(true);
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendOverlayMessage(Component.literal(friendsville(level) ? "Friendsville is protected: you can't build or break anything here." : "This is the town center: you can only build on a lot you own or lease (or lay Coolant Pipes and Water Pumps)."));
        }
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof Level level) || !isProtected(level, event.getPos())) return;
        if (coolingBlock(level, event.getPlacedBlock())) return;
        if (!(event.getEntity() instanceof Player player) || canBuildAt(player, level, event.getPos())) return;
        event.setCanceled(true);
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendOverlayMessage(Component.literal(friendsville(level) ? "Friendsville is protected: you can't build or break anything here." : "This is the town center: you can only build on a lot you own or lease (or lay Coolant Pipes and Water Pumps)."));
        }
    }

    // Explosions (creepers, TNT, fireballs, the Wither) don't ruin the town: its blocks stay, and so do the things hung or
    // stood about in it (item frames, paintings, armor stands). Mobs and players in the blast still get hurt.
    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        event.getAffectedBlocks().removeIf(pos -> isProtected(event.getLevel(), pos));
        event.getAffectedEntities().removeIf(e -> (e instanceof net.minecraft.world.entity.decoration.HangingEntity
            || e instanceof net.minecraft.world.entity.decoration.ArmorStand) && isProtected(event.getLevel(), e.blockPosition()));
    }

    // And hostile mobs don't grief in it: no Enderman takes a block, no zombie breaks a door, no Ravager tramples, no
    // blaze or ghast fireball starts a fire, no Wither breaks through. (Only hostile mobs: villagers still farm, sheep
    // still eat grass.)
    @SubscribeEvent
    public static void onMobGriefing(net.neoforged.neoforge.event.entity.EntityMobGriefingEvent event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.monster.Enemy && isProtected(event.getEntity().level(), event.getEntity().blockPosition())) {
            event.setCanGrief(false);
        }
    }

    // ── what players could still do to the town without breaking a block: knock down item frames, paintings and armor
    // stands (or take what's in them), light fires, pour lava or water, strip logs or till the grass. Not in town, unless
    // it's your own lot (or you're an op) ──

    private static void deny(Player player) {
        if (player instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.literal(friendsville(sp.level()) ? "Friendsville is protected: you can't do that here." : "This is the town center: you can only do that on a lot you own or lease."));
    }

    // a town decoration: item frames, paintings, armor stands, leash knots...
    private static boolean townThing(net.minecraft.world.entity.Entity e) {
        return e instanceof net.minecraft.world.entity.decoration.HangingEntity || e instanceof net.minecraft.world.entity.decoration.ArmorStand;
    }

    @SubscribeEvent
    public static void onHitThing(net.neoforged.neoforge.event.entity.player.AttackEntityEvent event) {
        var target = event.getTarget();
        if (!townThing(target) || !isProtected(target.level(), target.blockPosition())) return;
        if (canBuildAt(event.getEntity(), target.level(), target.blockPosition())) return;
        event.setCanceled(true);
        deny(event.getEntity());
    }

    @SubscribeEvent
    public static void onUseThing(PlayerInteractEvent.EntityInteract event) {
        var target = event.getTarget();
        if (!townThing(target) || !isProtected(target.level(), target.blockPosition())) return;
        if (canBuildAt(event.getEntity(), target.level(), target.blockPosition())) return;
        event.setCanceled(true);
        deny(event.getEntity());
    }

    // items that change the town when used on it: fire, liquids, tools that strip, till or flatten
    private static boolean changesTown(net.minecraft.world.item.ItemStack stack) {
        return stack.is(net.minecraft.world.item.Items.FLINT_AND_STEEL) || stack.is(net.minecraft.world.item.Items.FIRE_CHARGE)
            || (stack.getItem() instanceof net.minecraft.world.item.BucketItem && !stack.is(net.minecraft.world.item.Items.BUCKET))
            || stack.getItem() instanceof net.minecraft.world.item.SolidBucketItem
            || stack.is(net.minecraft.tags.ItemTags.AXES) || stack.is(net.minecraft.tags.ItemTags.HOES) || stack.is(net.minecraft.tags.ItemTags.SHOVELS);
    }

    // on a block: the item does nothing there (the block itself still works: doors, chests, buttons)
    // In Friendsville every item used on a block does nothing for non-ops (bone meal, item frames, paintings, armor
    // stands, spawn eggs...); blocks themselves still work (doors, chests, card tables, slot machines)
    @SubscribeEvent
    public static void onUseOnBlock(PlayerInteractEvent.RightClickBlock event) {
        if (friendsville(event.getLevel()) && !event.getItemStack().isEmpty() && !canBuild(event.getEntity())) {
            event.setUseItem(net.minecraft.util.TriState.FALSE);
            return;
        }
        if (!changesTown(event.getItemStack())) return;
        Level level = event.getLevel();
        BlockPos at = event.getPos().relative(event.getFace() == null ? net.minecraft.core.Direction.UP : event.getFace());
        if (!isProtected(level, event.getPos()) && !isProtected(level, at)) return;
        if (canBuildAt(event.getEntity(), level, event.getPos()) && canBuildAt(event.getEntity(), level, at)) return;
        event.setUseItem(net.minecraft.util.TriState.FALSE);
        deny(event.getEntity());
    }

    // Near the world spawn (vanilla spawn protection, which mixin/SpawnProtectionMixin lets right-clicks through): a
    // player who isn't an op can open doors, chests, the job tables, the Wishing Well... but the item in their hand does
    // nothing there (no placing, no buckets, no bone meal), and decorations that a click would change stay as they are.
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGH)
    public static void onSpawnUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)) return;
        if (!level.getServer().isUnderSpawnProtection(level, event.getPos(), event.getEntity())) return;
        event.setUseItem(net.minecraft.util.TriState.FALSE);
        if (changedByClick(level.getBlockState(event.getPos()).getBlock())) event.setUseBlock(net.minecraft.util.TriState.FALSE);
    }

    // blocks a right-click changes or takes something from (flower pots, signs, redstone settings, cakes, berries...)
    private static boolean changedByClick(net.minecraft.world.level.block.Block b) {
        return b instanceof net.minecraft.world.level.block.FlowerPotBlock || b instanceof net.minecraft.world.level.block.ChiseledBookShelfBlock
            || b instanceof net.minecraft.world.level.block.JukeboxBlock || b instanceof net.minecraft.world.level.block.CakeBlock
            || b instanceof net.minecraft.world.level.block.CandleCakeBlock || b instanceof net.minecraft.world.level.block.ComposterBlock
            || b instanceof net.minecraft.world.level.block.SignBlock || b instanceof net.minecraft.world.level.block.RepeaterBlock
            || b instanceof net.minecraft.world.level.block.ComparatorBlock || b instanceof net.minecraft.world.level.block.NoteBlock
            || b instanceof net.minecraft.world.level.block.DaylightDetectorBlock || b instanceof net.minecraft.world.level.block.CaveVinesBlock
            || b instanceof net.minecraft.world.level.block.CaveVinesPlantBlock || b instanceof net.minecraft.world.level.block.SweetBerryBushBlock
            || b instanceof net.minecraft.world.level.block.ShelfBlock || b instanceof net.minecraft.world.level.block.DecoratedPotBlock
            || b instanceof net.minecraft.world.level.block.LecternBlock || b instanceof net.minecraft.world.level.block.RedstoneWireBlock
            || b instanceof net.minecraft.world.level.block.RespawnAnchorBlock;
    }

    // a bucket or a fire charge used at the air: where it would land
    @SubscribeEvent
    public static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        Level level = event.getLevel();
        // (in Friendsville an empty bucket can't scoop the island's water either)
        if (friendsville(level) && event.getItemStack().is(net.minecraft.world.item.Items.BUCKET) && !canBuild(player)) {
            event.setCanceled(true);
            deny(player);
            return;
        }
        if (!changesTown(event.getItemStack())) return;
        var hit = player.pick(player.blockInteractionRange(), 0.0F, true);
        BlockPos at = hit instanceof net.minecraft.world.phys.BlockHitResult b ? b.getBlockPos().relative(b.getDirection()) : player.blockPosition();
        if (!isProtected(level, at) || canBuildAt(player, level, at)) return;
        event.setCanceled(true);
        deny(player);
    }

    // A player's arrow, trident or snowball doesn't knock down the town's (or Friendsville's) item frames, paintings or
    // armor stands: it bounces off them (a trident comes back down, never lost). Fishing bobbers are left alone.
    @SubscribeEvent
    public static void onProjectileHit(net.neoforged.neoforge.event.entity.ProjectileImpactEvent event) {
        var projectile = event.getProjectile();
        if (projectile instanceof net.minecraft.world.entity.projectile.FishingHook) return;
        if (!(projectile.getOwner() instanceof Player shooter) || canBuild(shooter)) return;
        Level level = projectile.level();
        var hit = event.getRayTraceResult();
        boolean stop = hit instanceof net.minecraft.world.phys.EntityHitResult e && townThing(e.getEntity()) && isProtected(level, e.getEntity().blockPosition())
            && !canBuildAt(shooter, level, e.getEntity().blockPosition());
        if (!stop) return;
        event.setCanceled(true);
        projectile.setDeltaMovement(projectile.getDeltaMovement().scale(-0.1));
    }

    // Nobody tramples the farmland in town or in Friendsville (unless it's their own lot)
    @SubscribeEvent
    public static void onTrample(BlockEvent.FarmlandTrampleEvent event) {
        if (!(event.getLevel() instanceof Level level) || !isProtected(level, event.getPos())) return;
        if (event.getEntity() instanceof Player player && canBuildAt(player, level, event.getPos())) return;
        event.setCanceled(true);
    }

    // No fighting in Friendsville, ever (The Purge too): a player (or their pet, or their arrow) only hurts monsters
    // there: the Sand Crab, the Megalodon, anything hostile. Never another player, an islander, a pet or an animal.
    // (Monsters and the bosses still hurt players.)
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGH)
    public static void onIslandDamage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        var victim = event.getEntity();
        if (!friendsville(victim.level()) || victim instanceof net.minecraft.world.entity.monster.Enemy) return;
        var attacker = event.getSource().getEntity();
        Player behind = attacker instanceof Player p ? p
            : attacker instanceof net.minecraft.world.entity.OwnableEntity pet && pet.getOwner() instanceof Player owner ? owner : null;
        if (behind == null || behind == victim) return;
        event.setCanceled(true);
        if (behind instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.literal("Friendsville is a friendly place: no fighting here.").withStyle(net.minecraft.ChatFormatting.GREEN));
    }
}
