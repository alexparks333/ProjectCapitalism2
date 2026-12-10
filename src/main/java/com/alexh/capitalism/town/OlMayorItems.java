package com.alexh.capitalism.town;

import com.alexh.capitalism.core.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

// The Ol' Mayor's things (OlMayor.md): his Key (from the end of his story), and what his Old Trunk sells for Raw Cod:
// the Mayoral Blessing (a book, read like a Librarian's skill book) and his Rocking Chair.
public final class OlMayorItems {

    private OlMayorItems() {
    }

    // ── The Ol' Mayor's Key: opens his Old Trunk (town/OlMayorTrunk) while it's anywhere in your inventory ──
    public static class Key extends Item {
        public Key(Properties properties) {
            super(properties);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
            builder.accept(Component.literal("\"It opens my old trunk.\"").withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
            builder.accept(Component.literal("Keep it on you to open the Ol' Mayor's Old Trunk").withStyle(ChatFormatting.GOLD));
        }
    }

    // ── The Mayoral Blessing: hold right-click to read it (25 seconds, like a trait book); then, for good (even
    // through death), your food, water and hearts come back on their own in the town area (town/MayoralBlessing) ──
    public static class Blessing extends Item {
        public static final int READ_TICKS = 500;

        public Blessing(Properties properties) {
            super(properties);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
            builder.accept(Component.literal("Your food, thirst and hearts all").withStyle(ChatFormatting.GRAY));
            builder.accept(Component.literal("come back on their own in the town area.").withStyle(ChatFormatting.GRAY));
            builder.accept(Component.literal("For good: even death can't take it.").withStyle(ChatFormatting.GOLD));
            builder.accept(Component.literal("Hold right-click to read").withStyle(ChatFormatting.DARK_GRAY));
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (MayoralBlessing.has(player)) {
                if (player instanceof ServerPlayer who) who.sendOverlayMessage(Component.literal("You already have the Mayoral Blessing."));
                return InteractionResult.FAIL;
            }
            player.playSound(SoundEvents.BOOK_PAGE_TURN, 1.0F, 1.0F);
            return ItemUtils.startUsingInstantly(level, player, hand);
        }

        @Override
        public ItemUseAnimation getUseAnimation(ItemStack stack) {
            return ItemUseAnimation.NONE;
        }

        @Override
        public int getUseDuration(ItemStack stack, LivingEntity user) {
            return READ_TICKS;
        }

        @Override
        public void onUseTick(Level level, LivingEntity user, ItemStack stack, int ticksLeft) {
            if (ticksLeft % 30 == 0) user.playSound(SoundEvents.BOOK_PAGE_TURN, 0.8F, 0.9F + user.getRandom().nextFloat() * 0.2F);
            if (level instanceof ServerLevel server && ticksLeft % 10 == 0) {
                server.sendParticles(ParticleTypes.WAX_ON, user.getX(), user.getEyeY() - 0.2, user.getZ(), 3, 0.3, 0.2, 0.3, 0.4);
            }
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
            if (!(user instanceof ServerPlayer player)) return stack;
            if (!MayoralBlessing.give(player)) {
                player.sendOverlayMessage(Component.literal("You already have the Mayoral Blessing."));
                return stack;
            }
            player.sendOverlayMessage(Component.literal("The Ol' Mayor's blessing is on you, for good!").withStyle(ChatFormatting.GOLD));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 1.0F);
            if (!player.isCreative()) stack.shrink(1);
            return stack;
        }
    }

    // ── The Rocking Chair: placed on the ground where you click, facing you (town/RockingChair) ──
    public static class Chair extends Item {
        public Chair(Properties properties) {
            super(properties);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
            builder.accept(Component.literal("\"The twin of mine.\"").withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
            builder.accept(Component.literal("Sit in it, hold forward / back to rock").withStyle(ChatFormatting.GOLD));
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Level level = context.getLevel();
            BlockPos pos = context.getClickedFace() == Direction.UP ? context.getClickedPos().above()
                : context.getClickedPos().relative(context.getClickedFace());
            Vec3 at = Vec3.atBottomCenterOf(pos);
            if (!level.noCollision(new AABB(at.x - 0.4, at.y, at.z - 0.4, at.x + 0.4, at.y + 1.1, at.z + 0.4))
                || !level.getEntitiesOfClass(RockingChair.class, new AABB(pos)).isEmpty()) {
                return InteractionResult.FAIL;
            }
            if (level instanceof ServerLevel server) {
                RockingChair chair = new RockingChair(ModEntities.ROCKING_CHAIR.get(), server);
                Player player = context.getPlayer();
                float yaw = player == null ? 0.0F : Math.round((player.getYRot() + 180.0F) / 45.0F) * 45.0F;
                chair.snapTo(at.x, at.y, at.z, yaw, 0.0F);
                if (player != null) chair.setOwner(player.getUUID());
                server.addFreshEntity(chair);
                server.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.0F, 0.9F);
                if (player == null || !player.isCreative()) context.getItemInHand().shrink(1);
            }
            return InteractionResult.SUCCESS;
        }
    }

    // ── The Ear Trumpet: hold it to your ear for a second and a sound wave rolls out from you; everything alive it
    // reaches within RANGE blocks (mobs, animals, players) shows through walls for a few seconds, a pale outline that
    // flickers out (client/EarTrumpetClient; the server picks who's there: network/EarTrumpetPacket). Then a minute's
    // rest before it works again ──
    public static class EarTrumpet extends Item {
        public static final double RANGE = 20.0;
        public static final int HOLD_TICKS = 20;
        public static final int COOLDOWN_TICKS = 1200;

        public EarTrumpet(Properties properties) {
            super(properties);
        }

        // what's within earshot of this player (not themselves, not spectators or armour stands)
        public static java.util.List<LivingEntity> earshot(ServerPlayer player) {
            return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(RANGE),
                e -> e != player && e.isAlive() && !e.isSpectator() && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand)
                    && e.distanceToSqr(player) <= RANGE * RANGE);
        }

        // listen: sends who's there to the player, starts the rest
        public static int listen(ServerPlayer player, ItemStack stack) {
            java.util.List<LivingEntity> heard = earshot(player);
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                new com.alexh.capitalism.network.EarTrumpetPacket(heard.stream().map(net.minecraft.world.entity.Entity::getId).toList()));
            player.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SCULK_CLICKING, SoundSource.PLAYERS, 0.9F, 0.6F);
            player.sendOverlayMessage(Component.literal(heard.isEmpty() ? "👂 ...nothing. Not a sound."
                : "👂 You hear " + heard.size() + (heard.size() == 1 ? " thing" : " things") + " nearby.").withStyle(ChatFormatting.AQUA));
            return heard.size();
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
            builder.accept(Component.literal("\"How I heard them zombies up top.\"").withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
            builder.accept(Component.literal("Hold right-click: everything alive within 20 blocks").withStyle(ChatFormatting.GOLD));
            builder.accept(Component.literal("shows through walls for a few seconds.").withStyle(ChatFormatting.GOLD));
            builder.accept(Component.literal("Rests a minute between listens").withStyle(ChatFormatting.DARK_GRAY));
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            return ItemUtils.startUsingInstantly(level, player, hand);
        }

        @Override
        public ItemUseAnimation getUseAnimation(ItemStack stack) {
            return ItemUseAnimation.SPYGLASS;
        }

        @Override
        public int getUseDuration(ItemStack stack, LivingEntity user) {
            return HOLD_TICKS;
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
            if (user instanceof ServerPlayer player) listen(player, stack);
            return stack;
        }
    }

    // ── The Daylight Lantern: remembers the way you came since you last saw the sky (town/DaylightTrail), and while
    // you hold it underground, lights that way back in glowing dust ──
    public static class DaylightLantern extends Item {
        public DaylightLantern(Properties properties) {
            super(properties);
        }

        public static boolean held(Player player) {
            return player.getMainHandItem().getItem() instanceof DaylightLantern || player.getOffhandItem().getItem() instanceof DaylightLantern;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
            builder.accept(Component.literal("\"Down here you forget the way up.\"").withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
            builder.accept(Component.literal("Hold it underground: glowing dust lights").withStyle(ChatFormatting.GOLD));
            builder.accept(Component.literal("the way you came, back to where you last saw the sky.").withStyle(ChatFormatting.GOLD));
        }
    }

    // ── The Cod Cannon: a little brass blunderbuss loaded with Raw Cod, one at a time, like a crossbow with arrows
    // (client/CodCannonClient does the keys):
    //  - hold right-click: aim (the view zooms in, both hands raise it, and the shot flies true)
    //  - left-click: fire (it never breaks blocks or hits with the butt); from the hip the cod sprays wide
    //  - R: reload, RELOAD_TICKS (2.5 s), using up one Raw Cod from your inventory when it's done (creative: free). No
    //    Raw Cod, no shot. Put the cannon away mid-reload and the reload's lost (the cod stays yours)
    // The shot (town/CodShot) slaps what it hits back with a heart of damage. Loaded and reloading are on the item
    // (ModComponents.COD_CANNON_LOADED / COD_CANNON_RELOAD), so client/CodCannonClient can show them by the crosshair. ──
    public static class CodCannon extends Item {
        public static final int RELOAD_TICKS = 50;
        // the shot's speed and spread, aimed and from the hip
        public static final float AIMED_SPEED = 2.6F;
        public static final float AIMED_SPREAD = 0.15F;
        public static final float HIP_SPEED = 2.0F;
        public static final float HIP_SPREAD = 4.0F;

        public CodCannon(Properties properties) {
            super(properties);
        }

        public static boolean loaded(ItemStack stack) {
            return Boolean.TRUE.equals(stack.get(com.alexh.capitalism.core.ModComponents.COD_CANNON_LOADED.get()));
        }

        // the game time its reload is done, or -1 if it isn't being reloaded
        public static long reloadDone(ItemStack stack) {
            Long done = stack.get(com.alexh.capitalism.core.ModComponents.COD_CANNON_RELOAD.get());
            return done == null ? -1L : done;
        }

        public static boolean aiming(Player player) {
            return player.isUsingItem() && player.getUseItem().getItem() instanceof CodCannon;
        }

        // uses up one Raw Cod from the player's inventory (creative: free); false if they've none
        static boolean takeCod(Player player) {
            if (player.isCreative()) return true;
            var inv = player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (s.is(net.minecraft.world.item.Items.COD)) {
                    s.shrink(1);
                    return true;
                }
            }
            return false;
        }

        static boolean hasCod(Player player) {
            if (player.isCreative()) return true;
            var inv = player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(net.minecraft.world.item.Items.COD)) return true;
            return false;
        }

        // left-click: fires the cannon in their main hand, if it's loaded
        public static boolean fire(ServerPlayer player) {
            ItemStack cannon = player.getMainHandItem();
            if (!(cannon.getItem() instanceof CodCannon)) return false;
            ServerLevel level = player.level();
            if (reloadDone(cannon) >= 0) {
                player.sendOverlayMessage(Component.literal("Still reloading...").withStyle(ChatFormatting.GRAY));
                return false;
            }
            if (!loaded(cannon)) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.7F, 1.4F);
                player.sendOverlayMessage(Component.literal(hasCod(player) ? "Empty! Press R to load a Raw Cod." : "Empty, and no Raw Cod to load.")
                    .withStyle(ChatFormatting.RED));
                return false;
            }
            boolean aimed = aiming(player);
            cannon.remove(com.alexh.capitalism.core.ModComponents.COD_CANNON_LOADED.get());
            CodShot shot = new CodShot(level, player);
            shot.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, aimed ? AIMED_SPEED : HIP_SPEED, aimed ? AIMED_SPREAD : HIP_SPREAD);
            level.addFreshEntity(shot);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.0F, 0.55F);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.COD_FLOP, SoundSource.PLAYERS, 1.0F, 1.0F);
            // a puff of smoke from the muzzle, for everyone else (never in the shooter's own eyes)
            Vec3 muzzle = player.getEyePosition().add(player.getLookAngle().scale(1.2)).add(0.0, -0.2, 0.0);
            for (ServerPlayer other : level.players()) {
                if (other != player) level.sendParticles(other, ParticleTypes.POOF, false, false, muzzle.x, muzzle.y, muzzle.z, 4, 0.05, 0.05, 0.05, 0.02);
            }
            return true;
        }

        // R: starts reloading the cannon in their main hand
        public static boolean startReload(ServerPlayer player) {
            ItemStack cannon = player.getMainHandItem();
            if (!(cannon.getItem() instanceof CodCannon) || reloadDone(cannon) >= 0) return false;
            if (loaded(cannon)) {
                player.sendOverlayMessage(Component.literal("It's already loaded.").withStyle(ChatFormatting.GRAY));
                return false;
            }
            if (!hasCod(player)) {
                player.sendOverlayMessage(Component.literal("No Raw Cod to load it with.").withStyle(ChatFormatting.RED));
                return false;
            }
            cannon.set(com.alexh.capitalism.core.ModComponents.COD_CANNON_RELOAD.get(), player.level().getGameTime() + RELOAD_TICKS);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CROSSBOW_LOADING_START.value(), SoundSource.PLAYERS, 0.9F, 0.7F);
            return true;
        }

        // a reload going on: done when its time comes, if the cannon's still in their hand (and they've still got a cod)
        public static void tickReload(ItemStack cannon, Player player, long now) {
            long done = reloadDone(cannon);
            if (done < 0) return;
            if (player.getMainHandItem() != cannon) {
                cannon.remove(com.alexh.capitalism.core.ModComponents.COD_CANNON_RELOAD.get());
                return;
            }
            Level level = player.level();
            if (done - now == RELOAD_TICKS / 2) level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.COD_FLOP, SoundSource.PLAYERS, 0.8F, 1.3F);
            if (now < done) return;
            cannon.remove(com.alexh.capitalism.core.ModComponents.COD_CANNON_RELOAD.get());
            if (!takeCod(player)) {
                if (player instanceof ServerPlayer who) who.sendOverlayMessage(Component.literal("No Raw Cod to load it with.").withStyle(ChatFormatting.RED));
                return;
            }
            cannon.set(com.alexh.capitalism.core.ModComponents.COD_CANNON_LOADED.get(), true);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.PLAYERS, 1.0F, 0.8F);
        }

        @Override
        public void inventoryTick(ItemStack stack, ServerLevel level, net.minecraft.world.entity.Entity owner, net.minecraft.world.entity.@org.jspecify.annotations.Nullable EquipmentSlot slot) {
            if (owner instanceof Player player) tickReload(stack, player, level.getGameTime());
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
            builder.accept(Component.literal("\"Don't ask why I built it.\"").withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
            builder.accept(Component.literal("Hold right-click to aim, left-click to fire.").withStyle(ChatFormatting.GOLD));
            builder.accept(Component.literal("R to reload: uses one Raw Cod, 2.5 seconds.").withStyle(ChatFormatting.GOLD));
            builder.accept(Component.literal(loaded(stack) ? "Loaded" : "Empty").withStyle(loaded(stack) ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
        }

        // right-click: aim
        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            return ItemUtils.startUsingInstantly(level, player, hand);
        }

        @Override
        public ItemUseAnimation getUseAnimation(ItemStack stack) {
            return ItemUseAnimation.NONE;
        }

        @Override
        public int getUseDuration(ItemStack stack, LivingEntity user) {
            return 72000;
        }
    }

    // ── "Old Faithful", his fishing rod: fish bite faster (like Lure II, on top of Fisherman's Patience and Quick Bite:
    // mixin/FishingRodItemMixin), and it only ever brings up Cod and Salmon (fishing/RareCatchModifier: no junk, no
    // treasure, no rare catches). It never breaks, and it can't be enchanted (not at a table, not with a book) ──
    public static class OldFaithful extends net.minecraft.world.item.FishingRodItem {
        // seconds off every wait for a bite (Lure takes 5 a level)
        public static final float LURE_SECONDS = 10.0F;
        // what it brings up: this share Cod, the rest Salmon
        public static final double COD_SHARE = 0.7;

        public OldFaithful(Properties properties) {
            super(properties);
        }

        public static boolean is(ItemStack stack) {
            return stack.getItem() instanceof OldFaithful;
        }

        // one catch: a Cod or a Salmon
        public static ItemStack haul(net.minecraft.util.RandomSource random) {
            return new ItemStack(random.nextDouble() < COD_SHARE ? net.minecraft.world.item.Items.COD : net.minecraft.world.item.Items.SALMON);
        }

        @Override
        public boolean supportsEnchantment(ItemStack stack, net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> enchantment) {
            return false;
        }

        @Override
        public boolean isPrimaryItemFor(ItemStack stack, net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> enchantment) {
            return false;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
            builder.accept(Component.literal("\"Sixty years and she's never let me down.\"").withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
            builder.accept(Component.literal("Fish bite faster. Only ever catches Cod and Salmon.").withStyle(ChatFormatting.GOLD));
            builder.accept(Component.literal("Can't be enchanted").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
