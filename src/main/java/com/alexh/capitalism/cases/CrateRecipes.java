package com.alexh.capitalism.cases;

import com.alexh.capitalism.core.ModAttachments;
import com.alexh.capitalism.core.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

// Recipes from Grandpa Phoenix's crates (Cases.md): a crate prize that's a RECIPE. Right-click it to learn it (it's
// used up); from then on THAT PLAYER, and only them, can craft its item at a crafting table (the recipe's
// "type": "capitalism:learned_shaped", cases/LearnedShapedRecipe; 3x3, so never in the inventory grid). Anyone else
// putting the same things in the grid gets nothing. What a player has learned is kept for good (ModAttachments
// LEARNED_RECIPES, through death). A recipe they already know stays in their hand (they can give it away).
// To add one: a Learnable here, its item (ModItems: recipe(...)), its recipe JSON (data/capitalism/recipe, "learn": id),
// and put it in a crate (Crates.Kind).
public final class CrateRecipes {

    public enum Learnable {
        GRENADE("Grenade", () -> ModItems.GRENADE.get(), "an Iron Ingot, a Gunpowder under it and an Iron Ingot under that");

        public final String label;
        public final Supplier<Item> result;
        // how it's made, for the recipe's tooltip
        public final String how;

        Learnable(String label, Supplier<Item> result, String how) {
            this.label = label;
            this.result = result;
            this.how = how;
        }

        public String id() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public static @Nullable Learnable byId(String id) {
            for (Learnable l : values()) if (l.id().equals(id)) return l;
            return null;
        }
    }

    private CrateRecipes() {
    }

    public static List<String> learned(Player player) {
        return player.getData(ModAttachments.LEARNED_RECIPES.get());
    }

    public static boolean knows(Player player, String id) {
        return learned(player).contains(id);
    }

    // learns it; false if they already knew it
    public static boolean learn(Player player, Learnable recipe) {
        List<String> now = learned(player);
        if (now.contains(recipe.id())) return false;
        List<String> more = new ArrayList<>(now);
        more.add(recipe.id());
        player.setData(ModAttachments.LEARNED_RECIPES.get(), List.copyOf(more));
        return true;
    }

    // (tests, admin) forgets them all
    public static void forget(Player player) {
        player.setData(ModAttachments.LEARNED_RECIPES.get(), List.of());
    }

    // A recipe from his crates: right-click to learn it
    public static class RecipeItem extends Item {
        private final Learnable recipe;

        public RecipeItem(Learnable recipe, Properties properties) {
            super(properties);
            this.recipe = recipe;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
            ItemStack stack = player.getItemInHand(hand);
            if (!learn(sp, this.recipe)) {
                sp.sendOverlayMessage(Component.literal("You already know how to make " + this.recipe.label + "s.").withStyle(ChatFormatting.GRAY));
                return InteractionResult.FAIL;
            }
            stack.consume(1, player);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 0.9F);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5F, 1.4F);
            sp.sendSystemMessage(Component.literal("You learned to make " + this.recipe.label + "s! ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal("Only you can craft them, at a crafting table: " + this.recipe.how + ".").withStyle(ChatFormatting.YELLOW)));
            return InteractionResult.CONSUME;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
            builder.accept(Component.literal("Teaches: " + this.recipe.label).withStyle(ChatFormatting.GOLD));
            builder.accept(Component.literal("At a crafting table: " + this.recipe.how).withStyle(ChatFormatting.GRAY));
            builder.accept(Component.literal("Right-click to learn it. Only you will be able to craft it.").withStyle(ChatFormatting.GRAY));
        }
    }

    // A Grenade: HOLD right-click to pull the pin and aim (client/GrenadeAim draws where it'll go), let go to throw. The
    // fuse starts the moment the pin's out: holding it COOKS it, so it goes off sooner after it lands. Held the whole
    // 3 seconds, it goes off IN YOUR HAND (Grenade.explodeInHand: half a point-blank blast to you, the rest as usual).
    // It's held as it is (no wind-up pose: that threw it up to the corner of the screen).
    public static class GrenadeItem extends Item {
        public static final int COOLDOWN = 20;
        // the throw (client/GrenadeAim follows the same: no spread, so the arc it shows is where it goes)
        public static final float PITCH_UP = -10.0F, SPEED = 1.1F;
        // the shortest fuse a thrown one can have (ticks)
        public static final int MIN_FUSE = 1;

        public GrenadeItem(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            player.startUsingItem(hand);
            if (level instanceof net.minecraft.server.level.ServerLevel server) {
                // the pin
                server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.7F, 1.9F);
                server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.PLAYERS, 0.8F, 1.6F);
            }
            return InteractionResult.CONSUME;
        }

        @Override
        public int getUseDuration(ItemStack stack, net.minecraft.world.entity.LivingEntity entity) {
            return 72000;
        }

        @Override
        public net.minecraft.world.item.ItemUseAnimation getUseAnimation(ItemStack stack) {
            return net.minecraft.world.item.ItemUseAnimation.NONE;
        }

        // how long it's been cooking (ticks)
        public static int cooked(int remaining) {
            return 72000 - remaining;
        }

        // the fuse it'll have when thrown, after cooking this long
        public static int fuseAfter(int cooked) {
            return Math.max(MIN_FUSE, Grenade.FUSE_TICKS - cooked);
        }

        // a tick of the fuse every half second while you hold it, faster near the end
        @Override
        public void onUseTick(Level level, net.minecraft.world.entity.LivingEntity entity, ItemStack stack, int remaining) {
            int cooked = cooked(remaining);
            int left = fuseAfter(cooked);
            // held too long: it goes off in their hand
            if (cooked >= Grenade.FUSE_TICKS) {
                entity.stopUsingItem();
                if (level instanceof net.minecraft.server.level.ServerLevel server) {
                    stack.consume(1, entity);
                    Grenade.explodeInHand(server, entity);
                    if (entity instanceof Player p) p.getCooldowns().addCooldown(stack, COOLDOWN);
                }
                return;
            }
            if (!level.isClientSide() && (cooked % (left <= 20 ? 4 : 10) == 0)) {
                level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS,
                    0.6F, left <= MIN_FUSE ? 2.0F : 1.2F + 0.8F * (1.0F - left / (float) Grenade.FUSE_TICKS));
            }
        }

        @Override
        public boolean releaseUsing(ItemStack stack, Level level, net.minecraft.world.entity.LivingEntity entity, int remaining) {
            if (!(entity instanceof Player player)) return false;
            if (level instanceof net.minecraft.server.level.ServerLevel server) {
                Grenade grenade = new Grenade(server, player);
                grenade.setFuse(fuseAfter(cooked(remaining)));
                grenade.shootFromRotation(player, player.getXRot(), player.getYRot(), PITCH_UP, SPEED, 0.0F);
                server.addFreshEntity(grenade);
                server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.6F, 0.6F);
            }
            player.getCooldowns().addCooldown(stack, COOLDOWN);
            stack.consume(1, player);
            return true;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
            builder.accept(Component.literal("Hold right-click to pull the pin and aim; let go to throw.").withStyle(ChatFormatting.GRAY));
            builder.accept(Component.literal("Goes off 3 seconds after the pin's out: hold it to cook it,").withStyle(ChatFormatting.GRAY));
            builder.accept(Component.literal("but not too long, or it goes off in your hand!").withStyle(ChatFormatting.RED));
            builder.accept(Component.literal("Bounces. Breaks no blocks.").withStyle(ChatFormatting.GRAY));
        }
    }
}
