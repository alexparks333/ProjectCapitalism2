package com.alexh.capitalism.designer;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

// One of the bag slots in the inventory (Bags; added after the Back slot by mixin/InventoryMenuMixin): the panel to the
// right of the inventory (client/BagPanel), 2 columns (5 for a bag of more than 16 slots: the Deck Box Bag, columns()). Only the first `slots` of them are there, for the bag on your
// back, and they only take what that bag holds (Bag.fits).
public class BagSlot extends Slot {

    public static final int COLUMNS = 2;
    // a big bag (over BIG slots) lays out in WIDE columns, so it still fits beside the inventory
    public static final int BIG = 16, WIDE = 5;
    // the panel's top-left corner, from the inventory's (it sits just right of the inventory picture)
    public static final int PANEL_X = 180;
    public static final int PANEL_Y = 4;
    public static final int PANEL_WIDTH = 68;
    public static final int FIRST_X = PANEL_X + (PANEL_WIDTH - COLUMNS * 18) / 2 + 1;
    public static final int FIRST_Y = PANEL_Y + 18;

    public static int columns(Bag bag) {
        return bag.slots > BIG ? WIDE : COLUMNS;
    }

    // the pouch's width for this bag: 68, wider for 5 columns
    public static int panelWidth(Bag bag) {
        int columns = columns(bag);
        return columns == COLUMNS ? PANEL_WIDTH : columns * 18 + 12;
    }

    public static int firstX(Bag bag) {
        return PANEL_X + (panelWidth(bag) - columns(bag) * 18) / 2 + 1;
    }

    // where slot i of this bag goes
    public static int x(Bag bag, int i) {
        return firstX(bag) + (i % columns(bag)) * 18;
    }

    public static int y(Bag bag, int i) {
        return FIRST_Y + (i / columns(bag)) * 18;
    }

    private final Player player;
    private final Bags.Holder holder;
    public final int index;

    public BagSlot(Player player, Bags.Holder holder, int index) {
        super(new net.minecraft.world.SimpleContainer(Bag.MAX_SLOTS), index, FIRST_X + (index % COLUMNS) * 18, FIRST_Y + (index / COLUMNS) * 18);
        this.player = player;
        this.holder = holder;
        this.index = index;
    }

    // the live container follows whatever bag is on the player's back right now
    @Override
    public ItemStack getItem() {
        return this.holder.container().getItem(this.index);
    }

    @Override
    public void set(ItemStack stack) {
        this.holder.container().setItem(this.index, stack);
        this.setChanged();
    }

    @Override
    public void setChanged() {
        this.holder.container().setChanged();
    }

    @Override
    public ItemStack remove(int amount) {
        return this.holder.container().removeItem(this.index, amount);
    }

    @Override
    public boolean hasItem() {
        return !this.getItem().isEmpty();
    }

    @Override
    public boolean isActive() {
        Bag bag = Bags.worn(this.player);
        if (bag != null) this.place(bag);
        return bag != null && this.index < bag.slots(com.alexh.capitalism.back.Back.peek(this.player));
    }

    // moves the slot to where the worn bag wants it (slots are laid out for the bag on your back)
    private void place(Bag bag) {
        int x = x(bag, this.index), y = y(bag, this.index);
        if (this.x != x) ((com.alexh.capitalism.mixin.SlotAccessor) this).capitalism$setX(x);
        if (this.y != y) ((com.alexh.capitalism.mixin.SlotAccessor) this).capitalism$setY(y);
    }

    // the Deck Box Bag holds up to 3 of the same card a slot
    @Override
    public int getMaxStackSize(ItemStack stack) {
        Bag bag = Bags.worn(this.player);
        int limit = bag == null ? 0 : bag.perSlot();
        return limit > 0 ? Math.min(limit, super.getMaxStackSize(stack)) : super.getMaxStackSize(stack);
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        Bag bag = Bags.worn(this.player);
        return bag != null && this.index < bag.slots(com.alexh.capitalism.back.Back.peek(this.player)) && bag.fits(this.index, stack);
    }

    @Override
    public boolean mayPickup(Player player) {
        return this.isActive();
    }
}
