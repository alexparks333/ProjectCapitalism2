package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.core.ModComponents;
import com.alexh.capitalism.core.ModItems;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.fishing.CatchInfo;
import com.alexh.capitalism.fishing.RareCatch;
import com.alexh.capitalism.fishing.RareCatchItem;
import com.alexh.capitalism.fishing.RareCatchModifier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

// Friendsville's own finds from the sea (Friendsville.md > Salty's Bait & Tackle), the island's answer to the
// Message in a Bottle and the Sunken Pirate Chest (fishing/RareFindItems). Rare catches like those (RareCatch,
// Luck of the Sea, only in Friendsville's sea), opened with a right-click:
//  - the Postcard in a Bottle: uncork it for an Island Postcard, which only Salty redeems (for the gold on it);
//  - the Sunken Tiki Chest: crack it open for gold, a booster pack (now and then a whole booster box), and maybe fish
//    that swam in, a diamond, island fruit, or one of the island's rare fish.
public final class IslandFinds {

    private IslandFinds() {
    }

    static void give(Player player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
    }

    // ── the Postcard in a Bottle ──

    public static class PostcardBottle extends RareCatchItem {
        public static final int MIN_GOLD = 2, MAX_GOLD = 6;

        public PostcardBottle(Properties properties) {
            super(RareCatch.POSTCARD_IN_A_BOTTLE, properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (level instanceof ServerLevel server) {
                player.getItemInHand(hand).consume(1, player);
                give(player, new ItemStack(Items.GLASS_BOTTLE));
                give(player, postcard(server.getRandom()));
                server.playSound(null, player.blockPosition(), SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 1.0F, 1.3F);
                server.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 1.1F);
                player.sendOverlayMessage(Component.literal("💌 A sunny postcard from a friend far away! Salty pays for these.")
                    .withStyle(ChatFormatting.AQUA));
            }
            return InteractionResult.SUCCESS;
        }

        // a postcard for MIN_GOLD to MAX_GOLD gold (kept on it like a Soggy Note's)
        public static ItemStack postcard(RandomSource random) {
            ItemStack card = new ItemStack(ModItems.ISLAND_POSTCARD.get());
            card.set(ModComponents.NOTE_GOLD.get(), (MIN_GOLD + random.nextInt(MAX_GOLD - MIN_GOLD + 1)) * GoldMoney.INGOT);
            return card;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
            super.appendHoverText(stack, context, display, builder, flag);
            builder.accept(Component.literal("Right-click to uncork it").withStyle(ChatFormatting.GRAY));
        }
    }

    // ── the Island Postcard ──

    public static class Postcard extends net.minecraft.world.item.Item {
        public Postcard(Properties properties) {
            super(properties);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
            Integer gold = stack.get(ModComponents.NOTE_GOLD.get());
            builder.accept(Component.literal("\"Wish you were here! P.S. I left you " + (gold == null ? "?" : GoldMoney.toGold(gold)) + " gold with Salty.\"")
                .withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
            builder.accept(Component.literal("Only Salty can redeem it").withStyle(ChatFormatting.DARK_AQUA));
        }
    }

    // ── the Sunken Tiki Chest ──

    public static class TikiChest extends RareCatchItem {
        public static final int MIN_GOLD = 2, MAX_GOLD = 6;
        // the cards: a booster pack always, by set (Base, Miner Glory, End Stone); BOX of the time a whole Base Set box instead;
        // and LEGENDARY of the time a Legendary Pack (cards/CardItems.LegendaryPack)
        public static final int[] PACK_WEIGHTS = {14, 4, 2};
        public static final float BOX = 0.08F, LEGENDARY = 0.33F;
        // and by chance: fish that swam in, a diamond, island fruit, one of the island's rare fish
        public static final float FISH = 0.5F, DIAMOND = 0.15F, FRUIT = 0.3F, RARE_FISH = 0.05F;

        public TikiChest(Properties properties) {
            super(RareCatch.SUNKEN_TIKI_CHEST, properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (level instanceof ServerLevel server) {
                player.getItemInHand(hand).consume(1, player);
                List<ItemStack> loot = loot(server.getRandom());
                if (server.getRandom().nextFloat() < RARE_FISH) loot.add(rareFish(server, player, server.getRandom()));
                for (ItemStack s : loot) give(player, s);
                server.playSound(null, player.blockPosition(), SoundEvents.CHEST_OPEN, SoundSource.PLAYERS, 1.0F, 0.9F);
                server.playSound(null, player.blockPosition(), SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.5F, 1.3F);
                server.sendParticles(ParticleTypes.SPLASH, player.getX(), player.getY() + 1.0, player.getZ(), 30, 0.4, 0.3, 0.4, 0.1);
                server.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1.2, player.getZ(), 10, 0.4, 0.3, 0.4, 0.05);
                boolean box = loot.stream().anyMatch(s -> s.is(ModItems.CARD_BOX_BASE.get()));
                boolean diamond = loot.stream().anyMatch(s -> s.is(Items.DIAMOND));
                boolean legendary = loot.stream().anyMatch(s -> s.is(ModItems.CARD_PACK_LEGENDARY.get()));
                player.sendOverlayMessage(Component.literal(legendary ? "🌺 A LEGENDARY PACK, glowing gold under the seaweed!"
                    : box ? "🌺 A whole booster box, still sealed! Shellby will be jealous!"
                    : diamond ? "🌺 Gold, cards, and a diamond glinting under the seaweed!" : "🌺 Gold and a booster pack, safe and dry inside!")
                    .withStyle(ChatFormatting.GOLD));
            }
            return InteractionResult.SUCCESS;
        }

        static ItemStack pack(RandomSource random) {
            int roll = random.nextInt(PACK_WEIGHTS[0] + PACK_WEIGHTS[1] + PACK_WEIGHTS[2]);
            if (roll < PACK_WEIGHTS[0]) return new ItemStack(ModItems.CARD_PACK_BASE.get());
            if (roll < PACK_WEIGHTS[0] + PACK_WEIGHTS[1]) return new ItemStack(ModItems.CARD_PACK_MINER_GLORY.get());
            return new ItemStack(ModItems.CARD_PACK_END_STONE.get());
        }

        public static List<ItemStack> loot(RandomSource random) {
            List<ItemStack> out = new ArrayList<>(GoldMoney.toStacks((MIN_GOLD + random.nextInt(MAX_GOLD - MIN_GOLD + 1)) * (long) GoldMoney.INGOT
                + random.nextInt(9)));
            out.add(random.nextFloat() < BOX ? new ItemStack(ModItems.CARD_BOX_BASE.get()) : pack(random));
            if (random.nextFloat() < LEGENDARY) out.add(new ItemStack(ModItems.CARD_PACK_LEGENDARY.get()));
            if (random.nextFloat() < DIAMOND) out.add(new ItemStack(Items.DIAMOND));
            if (random.nextFloat() < FRUIT) out.add(new ItemStack(random.nextBoolean() ? ModItems.PINEAPPLE.get() : ModItems.COCONUT.get(), 1 + random.nextInt(3)));
            if (random.nextFloat() < FISH) {
                out.add(new ItemStack(switch (random.nextInt(3)) {
                    case 0 -> Items.TROPICAL_FISH;
                    case 1 -> Items.COD;
                    default -> Items.SALMON;
                }, 1 + random.nextInt(3)));
            }
            return out;
        }

        // one of the island's fish (not the bottle or the chest), weighed and dated as if just caught
        static ItemStack rareFish(ServerLevel level, Player player, RandomSource random) {
            List<RareCatch> fish = new ArrayList<>();
            for (RareCatch c : RareCatch.ISLAND) if (c.weighed()) fish.add(c);
            RareCatch c = fish.get(random.nextInt(fish.size()));
            return RareCatchModifier.make(c, player.getGameProfile().name(), CatchInfo.dateText(com.alexh.capitalism.calendar.Calendar.date(level)), random);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
            super.appendHoverText(stack, context, display, builder, flag);
            builder.accept(Component.literal("Right-click to crack it open").withStyle(ChatFormatting.GRAY));
        }
    }
}
