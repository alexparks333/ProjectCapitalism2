package com.alexh.capitalism.cards;

import com.alexh.capitalism.client.CardViewScreen;
import com.alexh.capitalism.core.ModItems;
import com.alexh.capitalism.friendsville.IslandNpcs;
import com.alexh.capitalism.network.CardPackPacket;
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
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.function.Consumer;

// The trading cards as items (TradingCard): each card its own item (right-click to look at it close up), and the
// booster packs (right-click to rip one open: the cards are rolled and put in your inventory there and then, and the
// pack-opening screen shows them, client/PackScreen).
public final class CardItems {

    private CardItems() {
    }

    public static class Card extends Item {
        public final TradingCard card;

        public Card(TradingCard card, Properties properties) {
            super(properties);
            this.card = card;
        }

        // its name in its rarity's colour (a numbered one: in its tier's, with its serial)
        @Override
        public Component getName(ItemStack stack) {
            Serial serial = SerialPool.of(stack);
            if (serial != null) return super.getName(stack).copy().append(" " + serial.label()).withColor(serial.color());
            return super.getName(stack).copy().withStyle(this.card.rarity().color);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (level.isClientSide()) CardViewScreen.open(this.card, SerialPool.of(player.getItemInHand(hand)));
            return InteractionResult.SUCCESS;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
            TradingCard c = this.card;
            if (c.isArt()) {
                builder.accept(Component.literal("Art Card").withColor(c.kind.color).append(Component.literal("  Â·  to collect, never played").withStyle(ChatFormatting.GRAY)));
                builder.accept(Component.literal(c.flavor).withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
                builder.accept(Component.literal(c.rarity().title).withStyle(c.rarity().color, ChatFormatting.BOLD));
                Serial s = SerialPool.of(stack);
                if (s != null) builder.accept(Component.literal(s.name() + " Â· " + (s.tier() == 1 ? "ONE OF ONE" : "No. " + s.number() + " of " + s.tier())).withColor(s.color()).withStyle(ChatFormatting.BOLD));
                builder.accept(Component.literal(c.set().title + " Â· " + c.number()).withStyle(ChatFormatting.GRAY));
                builder.accept(Component.literal("Right-click to look at it").withStyle(ChatFormatting.DARK_GRAY));
                return;
            }
            String stats = c.isUnit() ? (c.isPassive() ? "  ·  " + c.hp + " hearts" : "  ·  " + c.power + " attack, " + c.hp + " hearts")
                : c.isItem() ? "  ·  lasts " + c.turns() + (c.turns() == 1 ? " turn" : " turns") : "";
            builder.accept(Component.literal(c.kind.label).withColor(c.kind.color)
                .append(Component.literal("  ·  " + c.cost + " Nether" + stats).withStyle(ChatFormatting.GRAY)));
            builder.accept(Component.literal(c.move + ": ").withStyle(ChatFormatting.GOLD).append(Component.literal(c.moveText).withStyle(ChatFormatting.GRAY)));
            builder.accept(Component.literal(this.card.rarity().title).withStyle(this.card.rarity().color, ChatFormatting.BOLD));
            Serial serial = SerialPool.of(stack);
            if (serial != null) builder.accept(Component.literal(serial.name() + " Â· " + (serial.tier() == 1 ? "ONE OF ONE" : "No. " + serial.number() + " of " + serial.tier()))
                .withColor(serial.color()).withStyle(ChatFormatting.BOLD));
            builder.accept(Component.literal(this.card.set().title + " · " + this.card.number()).withStyle(ChatFormatting.GRAY));
            builder.accept(Component.literal("Right-click to look at it").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    public static class Pack extends Item {
        public final TradingCard.CardSet set;

        public Pack(TradingCard.CardSet set, Properties properties) {
            super(properties);
            this.set = set;
        }

        @Override
        // right-click: only the sealed pack on screen (client/PackScreen); it's used up when it's torn open (rip)
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (level.isClientSide()) com.alexh.capitalism.client.PackScreen.sealed(this.set.id, hand == InteractionHand.OFF_HAND);
            return InteractionResult.SUCCESS;
        }

        // a pack's cards go in: each Epic or Secret Rare may come out numbered (SerialPool, the same odds from any
        // pack), the server hears of the big ones, and the pack-opening screen shows them (`packId`: its look)
        static void open(ServerPlayer sp, ItemStack stack, List<TradingCard> pulled, String packId) {
            if (!sp.isCreative()) stack.shrink(1);
            CardCollection.add(sp, pulled);
            // an Epic may come out numbered (SerialPool): the server hears of a /5 or a 1/1
            SerialPool pool = SerialPool.get(sp.level().getServer());
            List<Integer> serials = new java.util.ArrayList<>();
            for (TradingCard c : pulled) {
                // (in creative the pack isn't used up, so it never takes a real serial from the server's pool)
                Serial serial = sp.isCreative() ? null : pool.roll(c, sp.getRandom(), luck(sp));
                serials.add(serial == null ? 0 : serial.pack());
                IslandNpcs.give(sp, SerialPool.stack(c, serial));
                if (serial == null && c.rarity() == CardRarity.ULTRA) {
                    com.alexh.capitalism.core.Notices.broadcast(sp.level().getServer(), com.alexh.capitalism.core.Notices.Kind.CARDS, Component.literal(sp.getName().getString() + " just pulled an ULTRA RARE: ")
                        .append(Component.literal(c.title).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)).append("!!!"), false);
                }
                if (serial == null && c.rarity() == CardRarity.SECRET) {
                    com.alexh.capitalism.core.Notices.broadcast(sp.level().getServer(), com.alexh.capitalism.core.Notices.Kind.CARDS, Component.literal(sp.getName().getString() + " just pulled a SECRET RARE: ")
                        .append(Component.literal(c.title).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD)).append("!"), false);
                }
                if (serial != null && (serial.tier() <= 5 || c.rarity().pastSet())) {
                    com.alexh.capitalism.core.Notices.broadcast(sp.level().getServer(), com.alexh.capitalism.core.Notices.Kind.CARDS, Component.literal(sp.getName().getString() + " just pulled ")
                        .append(Component.literal(c.title + " " + serial.label()).withColor(serial.color()).withStyle(ChatFormatting.BOLD))
                        .append(serial.tier() == 1 ? "! THE ONE AND ONLY!" : "! (" + serial.name() + ")"), false);
                }
            }
            sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 0.7F);
            PacketDistributor.sendToPlayer(sp, new CardPackPacket(packId, pulled.stream().map(c -> c.id).toList(), serials));
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
            builder.accept(Component.literal(this.set.perPack + " Friendsville trading cards").withStyle(ChatFormatting.AQUA));
            builder.accept(Component.literal("Right-click to rip it open").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    // The Legendary Pack (Friendsville.md > The Legendary Pack): never sold, only found in Friendsville's Sunken Tiki
    // Chest (friendsville/IslandFinds.TikiChest). LEGENDARY_CARDS cards from all the sets, each one Rare, Epic or
    // Secret Rare by LEGENDARY_ODDS, no card twice; Epics and Secret Rares roll numbered like any other pack's.
    // the Lucky Card book (librarian/Skill.LUCKY_CARD, a lesson): while it lasts, Rare-or-better cards and numbered
    // Epics come this many times as often (the same from a Rough or a Delicate Book; a Delicate one lasts longer)
    public static final float LUCKY_CARD_LUCK = 1.5F;

    public static float luck(net.minecraft.world.entity.player.Player player) {
        return com.alexh.capitalism.librarian.Skills.has(player, com.alexh.capitalism.librarian.Skill.LUCKY_CARD) ? LUCKY_CARD_LUCK : 1;
    }

    public static final String LEGENDARY = "legendary";
    public static final int LEGENDARY_CARDS = 2;
    // Rare, Epic, Secret Rare
    public static final float[] LEGENDARY_ODDS = {0.50F, 0.40F, 0.10F};
    static final CardRarity[] LEGENDARY_RARITIES = {CardRarity.RARE, CardRarity.EPIC, CardRarity.SECRET};

    public static List<TradingCard> rollLegendary(net.minecraft.util.RandomSource random) {
        return rollLegendary(random, 1);
    }

    // luck > 1 (the Lucky Card book): Epics and Secret Rares luck times as likely, Rares less
    public static List<TradingCard> rollLegendary(net.minecraft.util.RandomSource random, float luck) {
        float[] odds = TradingCard.CardSet.lucky(LEGENDARY_ODDS, luck, 1);
        List<TradingCard> out = new java.util.ArrayList<>();
        for (int i = 0; i < LEGENDARY_CARDS; i++) {
            float r = random.nextFloat();
            int pick = 0;
            while (pick < odds.length - 1 && r >= odds[pick]) r -= odds[pick++];
            // that rarity, any set (none left of it: the next one down)
            List<TradingCard> pool = new java.util.ArrayList<>();
            for (int k = pick; pool.isEmpty() && k >= 0; k--)
                for (TradingCard c : TradingCard.values())
                    if (c.set() != null && c.rarity() == LEGENDARY_RARITIES[k] && !out.contains(c)) pool.add(c);
            if (!pool.isEmpty()) out.add(pool.get(random.nextInt(pool.size())));
        }
        return out;
    }

    public static class LegendaryPack extends Item {
        public LegendaryPack(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (level.isClientSide()) com.alexh.capitalism.client.PackScreen.sealed(LEGENDARY, hand == InteractionHand.OFF_HAND);
            return InteractionResult.SUCCESS;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
            builder.accept(Component.literal(LEGENDARY_CARDS + " cards, every one Rare or better").withStyle(ChatFormatting.GOLD));
            builder.accept(Component.literal("Rare 50%  ·  Epic 40%  ·  Secret Rare 10%").withStyle(ChatFormatting.GRAY));
            builder.accept(Component.literal("Found in Friendsville's Sunken Tiki Chests").withStyle(ChatFormatting.DARK_AQUA));
            builder.accept(Component.literal("Right-click to rip it open").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    // The pack on the opening screen was torn open (network/CardPackRipPacket): if that hand still holds a pack, it's used
    // up and its cards go in (Pack.open answers with the cards). Anything else (it was moved, dropped...): nothing.
    public static void rip(ServerPlayer sp, boolean offhand) {
        ItemStack stack = sp.getItemInHand(offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (stack.getItem() instanceof Pack pack) Pack.open(sp, stack, pack.set.roll(sp.getRandom(), luck(sp)), pack.set.id);
        else if (stack.getItem() instanceof LegendaryPack) Pack.open(sp, stack, rollLegendary(sp.getRandom(), luck(sp)), LEGENDARY);
        else PacketDistributor.sendToPlayer(sp, new CardPackPacket("", List.of(), List.of()));
    }

    // A booster box: BOX_PACKS packs of one set (right-click: they go into your inventory). Shellby sells it for what the
    // packs would cost one by one (NpcShops.ISLAND_CARDS..., through npcPrice like everything he sells).
    public static final int BOX_PACKS = 12;

    public static class Box extends Item {
        public final TradingCard.CardSet set;

        public Box(TradingCard.CardSet set, Properties properties) {
            super(properties);
            this.set = set;
        }

        public static Item pack(TradingCard.CardSet set) {
            return switch (set) {
                case BASE -> ModItems.CARD_PACK_BASE.get();
                case MINER_GLORY -> ModItems.CARD_PACK_MINER_GLORY.get();
                case END_STONE -> ModItems.CARD_PACK_END_STONE.get();
            };
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
            ItemStack stack = player.getItemInHand(hand);
            // the packs first, THEN the box goes: used up first, its emptied slot could take the packs, and the game then
            // clears the used-up item's slot, packs and all (they vanished whenever the box was the first free slot)
            IslandNpcs.give(sp, new ItemStack(pack(this.set), BOX_PACKS));
            if (!sp.isCreative()) stack.shrink(1);
            sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.PLAYERS, 1.0F, 0.9F);
            sp.sendOverlayMessage(Component.literal(BOX_PACKS + " " + this.set.title + " booster packs!").withStyle(ChatFormatting.AQUA));
            return InteractionResult.SUCCESS;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
            builder.accept(Component.literal(BOX_PACKS + " " + this.set.title + " booster packs").withStyle(ChatFormatting.AQUA));
            builder.accept(Component.literal("Right-click to open the box").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
