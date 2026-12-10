package com.alexh.capitalism.casino;

import com.alexh.capitalism.core.ModMenus;
import com.alexh.capitalism.economy.GoldMoney;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

// The Big Wheel's betting screen (Casino.md; client/WheelScreen), only from a Betting Seat: YOUR own spot at this wheel
// (WheelBlockEntity.spot: nobody else's ever shows, even sitting in the same seat).
//  - A BET SLOT per number (1, 3, 5, 10, 20): drop gold in (nuggets, ingots, blocks). Whatever's in a slot when the wheel
//    spins is your bet on that number. The slots LOCK while it spins and shows where it landed (no taking a bet back
//    once it's rolling); then the bets are used up and the winners paid.
//  - WINNINGS: what you win lands here, as gold (take it whenever you like; it waits here even if you leave).
//  - Your inventory below.
// Data: the phase, the seconds left in it, the last 8 results (0: none).
public class WheelMenu extends AbstractContainerMenu {

    public static final int BETS = Wheel.NUMBERS.length;
    public static final int WINNINGS = 6;
    public static final int SIZE = BETS + WINNINGS;
    public static final int DATA = 10;
    // where things sit (client/WheelScreen draws round them)
    public static final int BET_X = 20, BET_STEP = 40, BET_Y = 82;
    public static final int WIN_X = 54, WIN_Y = 130;
    public static final int INV_X = 27, INV_Y = 166;

    private final Container spot;
    private final ContainerData data;
    private final @Nullable WheelBlockEntity wheel;

    // client
    public WheelMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(SIZE), new SimpleContainerData(DATA), null);
    }

    public WheelMenu(int id, Inventory inventory, Container spot, ContainerData data, @Nullable WheelBlockEntity wheel) {
        super(ModMenus.BIG_WHEEL.get(), id);
        checkContainerSize(spot, SIZE);
        checkContainerDataCount(data, DATA);
        this.spot = spot;
        this.data = data;
        this.wheel = wheel;
        for (int i = 0; i < BETS; i++) {
            this.addSlot(new Slot(spot, i, BET_X + i * BET_STEP, BET_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return WheelMenu.this.open() && GoldMoney.valueOf(stack.copyWithCount(1)) > 0;
                }

                @Override
                public boolean mayPickup(Player player) {
                    return WheelMenu.this.open();
                }
            });
        }
        for (int i = 0; i < WINNINGS; i++) {
            this.addSlot(new Slot(spot, BETS + i, WIN_X + i * 18, WIN_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }
        this.addStandardInventorySlots(inventory, INV_X, INV_Y);
        this.addDataSlots(data);
    }

    // bets can go in or come out (not while it spins or shows where it landed)
    public boolean open() {
        return this.phase() == Wheel.Phase.BETTING;
    }

    public Wheel.Phase phase() {
        return Wheel.Phase.values()[Math.max(0, Math.min(2, this.data.get(0)))];
    }

    public int secondsLeft() {
        return this.data.get(1);
    }

    // the last results, newest first
    public java.util.List<Integer> history() {
        java.util.List<Integer> h = new java.util.ArrayList<>();
        for (int i = 2; i < DATA; i++) if (this.data.get(i) > 0) h.add(this.data.get(i));
        return h;
    }

    // gold (nuggets) in this bet slot
    public long betOn(int i) {
        return GoldMoney.valueOf(this.spot.getItem(i));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        // bets and winnings go back to your inventory; from your inventory nothing moves (drop gold on a number)
        if (index >= SIZE) return ItemStack.EMPTY;
        if (!this.moveItemStackTo(stack, SIZE, this.slots.size(), true)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        if (this.wheel == null) return true;
        return !this.wheel.isRemoved() && this.wheel.seated(player);
    }
}
