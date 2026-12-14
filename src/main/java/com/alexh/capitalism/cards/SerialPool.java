package com.alexh.capitalism.cards;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModComponents;
import com.alexh.capitalism.core.ModItems;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

// The numbered cards' pools, one for the whole server (Friendsville.md > Numbered cards): which serials of each card
// are out in the world. Each Epic has 25 Silver (/25), 10 Diamond (/10), 5 Molten (/5) and one Gold (1/1), and no
// more, ever: an Epic pulled from a pack rolls a tier (Serial.ODDS) and takes the lowest number still free in it
// (the odds are fixed: if that tier's all out, a plain Epic). A serial comes back into its pool when
// its card is sold to Shellby (IslandNpc) or destroyed (its item burned in lava or fire, blown up, cactus, the void,
// or left on the ground till it despawned).
@EventBusSubscriber(modid = Capitalism.MODID)
public class SerialPool extends SavedData {

    static final Codec<SerialPool> CODEC = Codec.unboundedMap(Codec.STRING, Codec.INT.listOf())
        .xmap(m -> {
            SerialPool p = new SerialPool();
            m.forEach((k, v) -> p.taken.put(k, new TreeSet<>(v)));
            return p;
        }, p -> {
            Map<String, List<Integer>> out = new HashMap<>();
            p.taken.forEach((k, v) -> { if (!v.isEmpty()) out.put(k, new ArrayList<>(v)); });
            return out;
        });
    static final SavedDataType<SerialPool> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "card_serials"), SerialPool::new, CODEC);

    // "herobrine/25" -> the numbers out
    final Map<String, TreeSet<Integer>> taken = new HashMap<>();

    public static SerialPool get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    private static String key(TradingCard card, int tier) {
        return card.id + "/" + tier;
    }

    // which cards can be numbered: the Epics (and later the SSPs)
    public static boolean numbered(TradingCard card) {
        return (card.rarity() == CardRarity.EPIC || card.rarity().pastSet()) && !card.isToken();
    }

    // how many of this card's tier are still in the pool
    public int left(TradingCard card, int tier) {
        return tier - this.taken.getOrDefault(key(card, tier), new TreeSet<>()).size();
    }

    public List<Integer> out(TradingCard card, int tier) {
        return new ArrayList<>(this.taken.getOrDefault(key(card, tier), new TreeSet<>()));
    }

    // takes the lowest free number of this tier, or null if it's all out
    public Serial take(TradingCard card, int tier) {
        TreeSet<Integer> out = this.taken.computeIfAbsent(key(card, tier), k -> new TreeSet<>());
        for (int n = 1; n <= tier; n++) {
            if (!out.contains(n)) {
                out.add(n);
                this.setDirty();
                return new Serial(tier, n);
            }
        }
        return null;
    }

    public void release(TradingCard card, Serial serial) {
        TreeSet<Integer> out = this.taken.get(key(card, serial.tier()));
        if (out != null && out.remove(serial.number())) this.setDirty();
    }

    // an Epic just pulled: numbered or not. Rolls the tier (fixed odds), then takes from it (all out: plain).
    public Serial roll(TradingCard card, RandomSource random) {
        return this.roll(card, random, 1);
    }

    // luck > 1 (the Lucky Card book): every tier luck times as likely
    public Serial roll(TradingCard card, RandomSource random, float luck) {
        if (!numbered(card)) return null;
        float r = random.nextFloat() / luck, sum = 0;
        int rolled = -1;
        // rarest first: 1/1 0.5%, /5 2%, /10 4%, /25 8%
        for (int i = Serial.TIERS.length - 1; i >= 0; i--) {
            sum += Serial.ODDS[i];
            if (r < sum) {
                rolled = i;
                break;
            }
        }
        // the odds never change: a tier that's all out gives a plain card, not another tier
        if (rolled < 0) return null;
        return this.take(card, Serial.TIERS[rolled]);
    }

    // a card's item: plain, or numbered (its own item data: it never stacks, and it shines in the inventory)
    public static ItemStack stack(TradingCard card, Serial serial) {
        ItemStack stack = new ItemStack(ModItems.CARDS.get(card).get());
        if (serial != null) {
            stack.set(ModComponents.CARD_SERIAL.get(), serial);
            stack.set(DataComponents.MAX_STACK_SIZE, 1);
            stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        }
        return stack;
    }

    public static Serial of(ItemStack stack) {
        return stack.get(ModComponents.CARD_SERIAL.get());
    }

    // a numbered card's item destroyed on the ground (burned, blown up, cactus, the void, despawned): its serial is free
    // again. (Picked up, its stack is empty by then: not freed. Unloaded with its chunk, or through a portal: not freed.)
    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof ItemEntity item)) return;
        Entity.RemovalReason reason = item.getRemovalReason();
        if (reason == null || !reason.shouldDestroy()) return;
        ItemStack stack = item.getItem();
        if (stack.isEmpty() || !(stack.getItem() instanceof CardItems.Card c)) return;
        Serial serial = of(stack);
        if (serial == null) return;
        MinecraftServer server = event.getLevel().getServer();
        if (server == null) return;
        get(server).release(c.card, serial);
        Component msg = Component.literal("A " + c.card.title + " " + serial.label() + " was destroyed. It's back in the pool...").withStyle(serial.chat());
        if (serial.tier() <= 5) com.alexh.capitalism.core.Notices.broadcast(server, com.alexh.capitalism.core.Notices.Kind.CARDS, msg, false);
    }
}
