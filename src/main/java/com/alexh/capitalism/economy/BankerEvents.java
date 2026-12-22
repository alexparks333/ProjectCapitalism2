package com.alexh.capitalism.economy;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.CapitalismConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.HashMap;
import java.util.Map;

// The Banker, like Project Capitalism 1: any mob named "Banker" (/admin npc banker spawns one, or use a name tag) buys items.
//  - Right-click holding an item: sell one (one lot of an "N/M" item).
//  - Shift + right-click: sell the stack.
//  - /price (EconomyCommands): what the held item sells for, per unit.
// Prices are in gold nuggets, "N" a piece or "N/M" for N nuggets per M pieces (cheap things that come by the hundred),
// in the server config (economy.bankPricesV4, Economy.md). Only whole lots sell (the leftover few stay in your hand). A
// sale pays out as gold blocks, then ingots, then nuggets (GoldMoney.give), so a big sale isn't a pile of nuggets.
@EventBusSubscriber(modid = Capitalism.MODID)
public class BankerEvents {

    // what the bank pays: `nuggets` for every `per` of the item
    public record Price(int nuggets, int per) {
        // the most of `count` that sells (whole lots), and what they bring
        long lots(int count) {
            return count / per;
        }

        public String text() {
            return per == 1 ? GoldMoney.format(nuggets) + " each" : GoldMoney.format(nuggets) + " for " + per;
        }
    }

    // A Banker is a villager put there by /banker: named "Banker" AND standing still (no AI), which players can't do with a
    // name tag (a name tag alone used to make any mob an unkillable "Banker")
    public static boolean isBanker(Entity entity) {
        return entity instanceof net.minecraft.world.entity.npc.villager.AbstractVillager villager && villager.isNoAi() && entity.hasCustomName() && entity.getCustomName() != null && entity.getCustomName().getString().contains("Banker");
    }

    // A Banker can never be killed: no damage of any kind gets through (not even /kill), and lightning doesn't turn it
    // into a witch. An operator takes one away with /banker remove.
    @SubscribeEvent
    public static void onDamage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (isBanker(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLightning(net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent event) {
        if (isBanker(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!isBanker(event.getTarget())) return;

        // Always stop the normal interaction (e.g. a villager's trade screen), on both sides.
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getLevel().isClientSide() || event.getHand() != InteractionHand.MAIN_HAND) return;

        Player player = event.getEntity();
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            player.sendSystemMessage(EconomyCommands.tag("Bank").append(EconomyCommands.text("Hold an item to see its sell price.")));
            return;
        }

        Price price = priceOf(held);
        if (price == null || price.nuggets() <= 0) {
            player.sendSystemMessage(EconomyCommands.tag("Bank").append(EconomyCommands.error("I don't buy that.")));
            return;
        }

        // a shulker box (anything holding items) only empty: whatever's inside would be lost
        var contents = held.get(net.minecraft.core.component.DataComponents.CONTAINER);
        if (contents != null && contents.nonEmptyItemCopyStream().findAny().isPresent()) {
            player.sendSystemMessage(EconomyCommands.tag("Bank").append(EconomyCommands.error("Empty it first: I only buy it empty.")));
            return;
        }

        String itemName = held.getHoverName().getString();
        long lots = price.lots(held.getCount());
        int selling = (int) (lots * price.per());
        long total = lots * price.nuggets();
        if (lots == 0) {
            player.sendSystemMessage(EconomyCommands.tag("Bank").append(EconomyCommands.text(itemName + ": " + price.text()
                + ". Bring at least " + price.per() + ".")));
            return;
        }

        // right-click sells one (one lot, for things priced "N for M"); shift + right-click sells the whole stack
        if (!player.isShiftKeyDown()) {
            selling = price.per();
            total = price.nuggets();
        }
        held.shrink(selling);
        GoldMoney.give(player, total);
        player.sendSystemMessage(EconomyCommands.tag("Bank").append(EconomyCommands.text("Sold "))
            .append(EconomyCommands.gold(selling + "x " + itemName)).append(EconomyCommands.text(" for "))
            .append(EconomyCommands.gold(GoldMoney.format(total))).append(EconomyCommands.text("!")));
    }

    // /price: what the Banker pays for the item in your main hand, per unit ("4 Lapis Lazuli for 1 gold nugget")
    public static net.minecraft.network.chat.MutableComponent priceMessage(ItemStack held) {
        if (held.isEmpty()) return EconomyCommands.tag("Price").append(EconomyCommands.text("Hold an item to see what the Banker pays for it."));
        // trading cards: the Banker doesn't buy them, so what Shellby pays at the Card Shop (its rarity and serial tier counted)
        if (held.getItem() instanceof com.alexh.capitalism.cards.CardItems.Card card) return cardPriceMessage(held, card);
        Price price = priceOf(held);
        String itemName = held.getItem().getName(held).getString();
        if (price == null || price.nuggets() <= 0) {
            return EconomyCommands.tag("Price").append(EconomyCommands.error("The Banker doesn't buy " + itemName + "."));
        }
        return EconomyCommands.tag("Price").append(EconomyCommands.gold(price.per() + " " + itemName))
            .append(EconomyCommands.text(" for ")).append(EconomyCommands.gold(GoldMoney.format(price.nuggets())));
    }

    // "/price" on a card: "Shellby pays 150 gold for Creeper (Epic, Diamond 3/10) at the Card Shop" (and the stack's total)
    private static net.minecraft.network.chat.MutableComponent cardPriceMessage(ItemStack held, com.alexh.capitalism.cards.CardItems.Card card) {
        com.alexh.capitalism.cards.Serial serial = com.alexh.capitalism.cards.SerialPool.of(held);
        long total = com.alexh.capitalism.cards.CardSellBack.value(held);
        long each = total / Math.max(1, held.getCount());
        String what = card.card.rarity().title + (serial != null ? ", " + serial.name() + " " + serial.label() : "");
        var message = EconomyCommands.tag("Price").append(EconomyCommands.text("Shellby pays "))
            .append(EconomyCommands.gold(GoldMoney.format(each)))
            .append(EconomyCommands.text(" for " + held.getItem().getName(held).getString() + " (" + what + ")"));
        if (held.getCount() > 1) message.append(EconomyCommands.text(", ")).append(EconomyCommands.gold(GoldMoney.format(total)))
            .append(EconomyCommands.text(" for all " + held.getCount()));
        return message.append(EconomyCommands.text(" at the Card Shop in Friendsville. The Banker doesn't buy cards."));
    }

    // What the Banker pays for this stack: its item's price, except Grandpa Phoenix's Firebird Sword and Firebird Bow (a
    // diamond sword and a bow wearing the Firebird skin, only from the Bomb Site Crate, cases/WeaponSkins), which pay what
    // the Karambit does: the same crate, the same tier. Null: not bought.
    public static @org.jspecify.annotations.Nullable Price priceOf(ItemStack stack) {
        Map<Item, Price> prices = prices();
        if (com.alexh.capitalism.cases.WeaponSkins.skin(stack) == com.alexh.capitalism.cases.WeaponSkins.Skin.FIREBIRD
                && !stack.is(com.alexh.capitalism.core.ModItems.SKIN_KIT.get())) {
            Price firebird = prices.get(com.alexh.capitalism.core.ModItems.KARAMBIT.get());
            if (firebird != null) return firebird;
        }
        return prices.get(stack.getItem());
    }

    // Parses "minecraft:diamond=45" / "minecraft:melon_slice=1/3" lines from the config. Unknown items or bad lines are
    // skipped. Then no price is higher than an NPC shop could ever sell the item for (with every discount at once), so
    // buying from an NPC to sell to the bank can't make money.
    public static Map<Item, Price> prices() {
        Map<Item, Price> prices = new HashMap<>();
        double multiplier = CapitalismConfig.get(CapitalismConfig.BANK_PRICE_MULTIPLIER);
        for (String line : CapitalismConfig.BANK_PRICES.get()) {
            int split = line.lastIndexOf('=');
            if (split <= 0) continue;
            Identifier id = Identifier.tryParse(line.substring(0, split).trim());
            if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) continue;
            String value = line.substring(split + 1).trim();
            try {
                int slash = value.indexOf('/');
                int nuggets = Integer.parseInt((slash < 0 ? value : value.substring(0, slash)).trim());
                int per = slash < 0 ? 1 : Integer.parseInt(value.substring(slash + 1).trim());
                if (per > 0) prices.put(BuiltInRegistries.ITEM.getValue(id), scaled(new Price(nuggets, per), multiplier));
            } catch (NumberFormatException ignored) {
                // skip bad price
            }
        }
        for (String shop : SHOPS) {
            for (com.alexh.capitalism.npc.NpcShops.Offer offer : com.alexh.capitalism.npc.NpcShops.all(shop)) {
                Item item = offer.item().get();
                Price price = prices.get(item);
                if (price == null) continue;
                long lowest = NpcPricing.lowestNpcPrice(offer.fairNuggets());
                int per = Math.max(1, offer.per());
                // the bank's nuggets/per against the NPC's lowest/per (cross-multiplied)
                if ((long) price.nuggets() * per > lowest * price.per()) prices.put(item, new Price((int) lowest, per));
            }
        }
        // the Traveling Merchant's OWN things too (the mod's: a Wishing Star, the Waterskin, his hats...): never more than he'd
        // sell one for at the biggest discount. (His vanilla wares are left out on purpose: his 2 cheap diamonds / emeralds
        // and a Netherite Ingot a visit would otherwise drag the bank's price down for everyone; the most anyone could make
        // from those is a few gold every week or two)
        for (com.alexh.capitalism.town.TravelingMerchantShop.Offer offer : com.alexh.capitalism.town.TravelingMerchantShop.POOL) {
            ItemStack stack = offer.make().get();
            if (stack.isEmpty() || !BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(com.alexh.capitalism.Capitalism.MODID)) continue;
            Price price = prices.get(stack.getItem());
            if (price == null) continue;
            long lowest = NpcPricing.lowestSpecialNpcPrice(offer.fair());
            int per = Math.max(1, stack.getCount());
            if ((long) price.nuggets() * per > lowest * price.per()) prices.put(stack.getItem(), new Price((int) lowest, per));
        }
        // cheap-to-craft things never sell for more than what they're made of, whatever a config says (older configs had
        // the Name Tag at a whole gold: 1 paper + 1 iron nugget, about a nugget's worth, made 9)
        for (Map.Entry<Item, Price> cap : CRAFTED_CAPS.entrySet()) {
            Price price = prices.get(cap.getKey());
            Price most = cap.getValue();
            if (price != null && (long) price.nuggets() * most.per() > (long) most.nuggets() * price.per()) prices.put(cap.getKey(), most);
        }
        return prices;
    }

    // A price times bankPriceMultiplier, rounded to the nearest nugget; under a nugget each it's "1 for so many" instead
    // (1/2 at x0.5 = 1 for 4). Not bought stays not bought.
    public static Price scaled(Price price, double multiplier) {
        if (multiplier == 1.0 || price.nuggets() <= 0) return price;
        double nuggets = price.nuggets() * multiplier;
        if (nuggets >= 1.0) return new Price((int) Math.min(Integer.MAX_VALUE, Math.round(nuggets)), price.per());
        return new Price(1, (int) Math.max(1, Math.min(Integer.MAX_VALUE, Math.round(price.per() / nuggets))));
    }

    // the most the bank pays for things crafted from cheap parts (nuggets / per):
    //  - Name Tag: 1 paper + 1 iron or copper nugget: 1 nugget each
    //  - Saddle: 3 Leather + 1 Iron Ingot: it pays 14
    static final Map<Item, Price> CRAFTED_CAPS = Map.of(
        net.minecraft.world.item.Items.NAME_TAG, new Price(1, 1),
        net.minecraft.world.item.Items.SADDLE, new Price(14, 1));

    // every NPC shop: each job's, and the Shopkeepers' (the Boat Master, the Butcher)
    private static final java.util.List<String> SHOPS = java.util.stream.Stream.concat(
        java.util.Arrays.stream(com.alexh.capitalism.occupation.Job.values()).map(com.alexh.capitalism.occupation.Job::id),
        com.alexh.capitalism.npc.NpcShops.SHOPKEEPERS.stream()).toList();
}
