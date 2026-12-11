package com.alexh.capitalism.cards;

import com.alexh.capitalism.core.ModMenus;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.friendsville.IslandNpc;
import com.alexh.capitalism.npc.NpcShopMenu;
import com.alexh.capitalism.npc.NpcShops;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

// Selling cards to Shellby in bulk (Friendsville.md > The Card Shop; client/CardSellScreen): his shop's "Sell Cards"
// button opens it. Three rows of sell spots (cards only) over your inventory: put in (or shift-click in) every card you
// want to sell, then "Sell Cards" sells them all at his prices (CardSellBack), numbered ones' serials back in the pool.
// "Back to Shop" goes back to his shop; closing gives back whatever's still in the spots.
public class CardSellMenu extends AbstractContainerMenu {

    public static final int ROWS = 3, SPOTS = ROWS * 9;
    public static final int SLOTS_Y = 42, INV_Y = SLOTS_Y + ROWS * 18 + 14, HEIGHT = INV_Y + 58 + 18 + 8;
    // menu buttons
    public static final int SELL = 0, BACK = 1;

    private final SimpleContainer spots = new SimpleContainer(SPOTS);
    private final @Nullable IslandNpc npc;

    public CardSellMenu(int containerId, Inventory inventory, @Nullable IslandNpc npc) {
        super(ModMenus.CARD_SELL.get(), containerId);
        this.npc = npc;
        for (int r = 0; r < ROWS; r++) for (int c = 0; c < 9; c++) {
            this.addSlot(new Slot(this.spots, c + r * 9, 8 + c * 18, SLOTS_Y + r * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.getItem() instanceof CardItems.Card;
                }
            });
        }
        this.addStandardInventorySlots(inventory, 8, INV_Y);
    }

    // Shellby's shop -> here (NpcShopMenu's SELL_CARDS button)
    public static void open(ServerPlayer sp, IslandNpc shellby) {
        sp.openMenu(new SimpleMenuProvider((id, inv, who) -> new CardSellMenu(id, inv, shellby), Component.literal("Sell Cards to Shellby")));
    }

    // here -> back to his shop
    public static void openShop(ServerPlayer sp, IslandNpc shellby) {
        String shop = NpcShops.ISLAND_CARDS;
        sp.openMenu(new SimpleMenuProvider((id, inv, who) -> new NpcShopMenu(id, inv, shop, shellby),
            Component.literal("Shellby's Card Shop")), buf -> buf.writeUtf(shop));
    }

    // what the cards in the spots are worth (the screen shows it)
    public long total() {
        long sum = 0;
        for (int i = 0; i < SPOTS; i++) sum += CardSellBack.value(this.spots.getItem(i));
        return sum;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer sp)) return true;
        if (id == BACK) {
            if (this.npc != null) openShop(sp, this.npc);
            return true;
        }
        if (id != SELL) return false;
        long pay = 0;
        int cards = 0;
        SerialPool pool = SerialPool.get(sp.level().getServer());
        for (int i = 0; i < SPOTS; i++) {
            ItemStack stack = this.spots.getItem(i);
            if (!(stack.getItem() instanceof CardItems.Card c)) continue;
            pay += CardSellBack.value(stack);
            cards += stack.getCount();
            Serial serial = SerialPool.of(stack);
            if (serial != null) pool.release(c.card, serial);
            this.spots.setItem(i, ItemStack.EMPTY);
        }
        if (cards == 0) {
            sp.sendOverlayMessage(Component.literal("Put the cards you want to sell in the spots first."));
            return false;
        }
        GoldMoney.give(sp, pay);
        this.broadcastChanges();
        sp.inventoryMenu.broadcastChanges();
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0F, 1.2F);
        String line = "Pleasure doing business! " + GoldMoney.format(pay) + " for " + cards + (cards == 1 ? " card." : " cards.");
        if (this.npc != null) this.npc.say(sp, line);
        else sp.sendSystemMessage(Component.literal(line));
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < SPOTS) {
            if (!this.moveItemStackTo(stack, SPOTS, this.slots.size(), true)) return ItemStack.EMPTY;
        } else {
            if (!(stack.getItem() instanceof CardItems.Card)) return ItemStack.EMPTY;
            if (!this.moveItemStackTo(stack, 0, SPOTS, false)) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    // closing (or going back to the shop): what's left in the spots goes back to you
    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide()) this.clearContainer(player, this.spots);
    }

    @Override
    public boolean stillValid(Player player) {
        if (this.npc == null) return true;
        return this.npc.isAlive() && player.distanceToSqr(this.npc) <= 64.0 && this.npc.stillWanted();
    }
}
