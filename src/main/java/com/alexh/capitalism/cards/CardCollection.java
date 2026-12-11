package com.alexh.capitalism.cards;

import com.alexh.capitalism.core.ModAttachments;
import com.alexh.capitalism.network.CardCollectionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

// Each player's card collection (Friendsville.md > The Collection; client/CardCollectionScreen): every card they've
// ever pulled from a pack, kept for good (ModAttachments.CARD_COLLECTION, by card id). Shellby's shop has a
// Collection button: every set's cards, blacked out until you've pulled one. Cards you're carrying count too (for
// what was pulled before it kept track).
public final class CardCollection {

    private CardCollection() {
    }

    public static void add(ServerPlayer sp, List<TradingCard> cards) {
        Set<String> have = new LinkedHashSet<>(sp.getData(ModAttachments.CARD_COLLECTION));
        boolean changed = false;
        for (TradingCard c : cards) if (!c.isToken()) changed |= have.add(c.id);
        if (changed) sp.setData(ModAttachments.CARD_COLLECTION, new ArrayList<>(have));
    }

    // the cards they carry go in too, then their collection is sent to their screen
    public static void open(ServerPlayer sp) {
        List<TradingCard> carried = new ArrayList<>();
        for (ItemStack s : sp.getInventory().getNonEquipmentItems()) if (s.getItem() instanceof CardItems.Card c) carried.add(c.card);
        add(sp, carried);
        PacketDistributor.sendToPlayer(sp, new CardCollectionPacket(new ArrayList<>(sp.getData(ModAttachments.CARD_COLLECTION))));
    }
}
