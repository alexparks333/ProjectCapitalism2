package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.core.ModMenus;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.fishing.FishMarket;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

// Talking to Salty at Salty's Bait & Tackle in Friendsville (Friendsville.md > Salty's Bait & Tackle; client/SaltyScreen):
// the town Fisherman's three tabs (town/FishermanMenu), for the island's own catches. Kept apart from the Fisherman's
// so nothing here can change his.
//  - Sell: a row of SELL_SLOTS slots that take only what Salty buys (buys: Friendsville's rare fish and Island
//    Postcards, never the mainland's catches, cod or junk); SELL pays the whole offer in gold and takes them.
//  - Mount: one slot for an island catch that can go on a wall plaque (mountable; or five Meg Teeth for the Megalodon
//    Jaws); MOUNT takes the plaque's price (plaquePrice: Friendsville's people are special NPCs, NpcPricing.specialNpcPrice)
//    and gives the plaque (FishMarket.plaqueFor) with the catch's story on it.
//  - Logbook: the screen draws it from the player's CatchCollection (the island part); CLAIM gives its prize once.
// Menu buttons: SELL, MOUNT, CLAIM, and TAB + which tab (the screen tells the server which tab shows, for shift-clicks).
// Anything left in the slots goes back to you when you close it. Your inventory is along the bottom.
public class SaltyMenu extends AbstractContainerMenu {

    // the colour of Salty's lines
    public static final int COLOR = 0x4FC8D0;

    // ── what he buys and mounts ──

    static boolean islandCatch(ItemStack stack) {
        com.alexh.capitalism.fishing.RareCatch kind = FishMarket.catchOf(stack);
        return kind != null && kind.island();
    }

    // what he pays for one (nuggets): an island fish by its weight (FishMarket.valueOf), a postcard the gold on it
    public static long value(ItemStack stack) {
        if (stack.is(com.alexh.capitalism.core.ModItems.ISLAND_POSTCARD.get())) {
            Integer gold = stack.get(com.alexh.capitalism.core.ModComponents.NOTE_GOLD.get());
            return gold == null ? 0 : gold;
        }
        return islandCatch(stack) ? FishMarket.valueOf(stack) : 0;
    }

    public static boolean buys(ItemStack stack) {
        return value(stack) > 0;
    }

    // an island catch with a plaque, or Meg Teeth for the Jaws
    public static boolean mountable(ItemStack stack) {
        return islandCatch(stack) && FishMarket.mountable(stack) || FishMarket.isTooth(stack);
    }

    // what `buyer` pays him to mount it: its fair price (FishMarket.plaqueFair), as a special NPC
    public static long plaquePrice(ItemStack stack, Player buyer) {
        long fair = FishMarket.plaqueFair(stack);
        return fair <= 0 ? 0 : com.alexh.capitalism.economy.NpcPricing.specialNpcPrice(fair, buyer);
    }

    // right-click Salty: his shop
    static void open(ServerPlayer player, IslandNpc salty) {
        player.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, who) -> new SaltyMenu(id, inv, salty),
            net.minecraft.network.chat.Component.literal("Salty's Bait & Tackle")));
    }

    public static final int SELL = 100;
    public static final int MOUNT = 101;
    public static final int CLAIM = 102;
    public static final int TAB = 200;
    public static final int SELL_SLOTS = 9;
    // the slot indexes: the sell row, then the mount slot, then your inventory
    public static final int MOUNT_SLOT = SELL_SLOTS;
    public static final int INV_START = SELL_SLOTS + 1;
    // where the slots sit in the screen
    public static final int SELL_X = 21;
    public static final int SELL_DX = 24;
    public static final int SELL_Y = 72;
    public static final int MOUNT_X = 52;
    public static final int MOUNT_Y = 86;
    public static final int INV_X = 44;
    public static final int INV_Y = 160;

    private final Container selling = new SimpleContainer(SELL_SLOTS);
    private final Container mounting = new SimpleContainer(1);
    private final @Nullable IslandNpc salty;
    // (client) only the showing tab's slots are there; the server keeps them all and is told the tab for shift-clicks
    private final boolean client;
    public int tab;

    public SaltyMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, null, true);
    }

    public SaltyMenu(int containerId, Inventory inventory, @Nullable IslandNpc salty) {
        this(containerId, inventory, salty, false);
    }

    private SaltyMenu(int containerId, Inventory inventory, @Nullable IslandNpc salty, boolean client) {
        super(ModMenus.SALTY.get(), containerId);
        this.salty = salty;
        this.client = client;
        for (int i = 0; i < SELL_SLOTS; i++) {
            this.addSlot(new Slot(this.selling, i, SELL_X + i * SELL_DX, SELL_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return buys(stack);
                }

                @Override
                public boolean isActive() {
                    return SaltyMenu.this.showing(0);
                }
            });
        }
        this.addSlot(new Slot(this.mounting, 0, MOUNT_X, MOUNT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return mountable(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            // one catch; or the Meg Teeth for the Megalodon Jaws (FishMarket.JAW_TEETH)
            @Override
            public int getMaxStackSize(ItemStack stack) {
                return FishMarket.isTooth(stack) ? FishMarket.JAW_TEETH : 1;
            }

            @Override
            public boolean isActive() {
                return SaltyMenu.this.showing(1);
            }
        });
        this.addStandardInventorySlots(inventory, INV_X, INV_Y);
    }

    private boolean showing(int which) {
        return !this.client || this.tab == which;
    }

    public @Nullable IslandNpc salty() {
        return this.salty;
    }

    // what's in the mount slot
    public ItemStack toMount() {
        return this.slots.get(MOUNT_SLOT).getItem();
    }

    // what he'd pay for everything in the sell row (nuggets)
    public long offer() {
        long total = 0;
        for (int i = 0; i < SELL_SLOTS; i++) {
            ItemStack stack = this.selling.getItem(i);
            total += value(stack) * stack.getCount();
        }
        return total;
    }

    private static void say(ServerPlayer player, String line, int color) {
        player.sendOverlayMessage(Component.literal(line).withStyle(s -> s.withColor(TextColor.fromRgb(color)).withItalic(true)));
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false, Prediction.SERVER_ONLY);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id >= TAB && id < TAB + 3) {
            this.tab = id - TAB;
            return true;
        }
        if (!(player instanceof ServerPlayer customer)) return true;
        if (id == SELL) return this.sell(customer);
        if (id == MOUNT) return this.mount(customer);
        if (id == CLAIM) return com.alexh.capitalism.fishing.CatchCollection.claimIsland(customer);
        return false;
    }

    // everything in the sell row, for its whole offer in gold
    private boolean sell(ServerPlayer customer) {
        long total = this.offer();
        if (total <= 0) {
            say(customer, "\"Bring me something from OUR sea, friend: island fish or a postcard. I pay good gold.\"", COLOR);
            return false;
        }
        for (int i = 0; i < SELL_SLOTS; i++) this.selling.setItem(i, ItemStack.EMPTY);
        GoldMoney.give(customer, total);
        customer.level().playSound(null, customer.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.NEUTRAL, 0.8F, 0.9F);
        customer.level().playSound(null, customer.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.NEUTRAL, 0.9F, 1.6F);
        customer.level().playSound(null, customer.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.6F, 0.7F);
        say(customer, "\"Now THAT's island fishin'! " + GoldMoney.format(total) + ", and a smile on top.\"", COLOR);
        this.broadcastChanges();
        return true;
    }

    // the catch in the mount slot onto a wall plaque, for its price
    private boolean mount(ServerPlayer customer) {
        ItemStack fish = this.toMount();
        if (fish.isEmpty() || !mountable(fish)) {
            say(customer, "\"Lay an island catch on there and I'll make her a plaque.\"", COLOR);
            return false;
        }
        boolean jaws = FishMarket.isTooth(fish);
        if (jaws && fish.getCount() < FishMarket.JAW_TEETH) {
            say(customer, "\"A whole jaw takes " + FishMarket.JAW_TEETH + " Meg Teeth, friend. You've brought " + fish.getCount() + ".\"", COLOR);
            return false;
        }
        long price = plaquePrice(fish, customer);
        if (!customer.isCreative() && !GoldMoney.take(customer, price)) {
            say(customer, "\"That plaque's " + GoldMoney.format(price) + ", friend. Come back with the gold!\"", 0xFF5050);
            return false;
        }
        ItemStack plaque = FishMarket.plaqueFor(fish);
        this.mounting.setItem(0, ItemStack.EMPTY);
        give(customer, plaque);
        customer.level().playSound(null, customer.blockPosition(), SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.NEUTRAL, 1.0F, 0.8F);
        customer.level().playSound(null, customer.blockPosition(), SoundEvents.WOOD_PLACE, SoundSource.NEUTRAL, 1.0F, 0.9F);
        customer.level().playSound(null, customer.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.6F, 0.7F);
        say(customer, jaws ? "\"Five teeth from the Megalodon herself! Brrr. Mind your toes when you swim past that.\""
            : "\"Look at her! Hang her up and tell everyone where you caught her.\"", COLOR);
        this.broadcastChanges();
        return true;
    }

    // shift-click: from your inventory into the showing tab's slot(s); out of a slot back to your inventory
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < INV_START) {
            if (!this.moveItemStackTo(stack, INV_START, this.slots.size(), true)) return ItemStack.EMPTY;
        } else if (this.tab == 1) {
            if (!mountable(stack) || this.slots.get(MOUNT_SLOT).hasItem()) return ItemStack.EMPTY;
            if (!this.moveItemStackTo(stack, MOUNT_SLOT, MOUNT_SLOT + 1, false)) return ItemStack.EMPTY;
        } else {
            if (!buys(stack)) return ItemStack.EMPTY;
            if (!this.moveItemStackTo(stack, 0, SELL_SLOTS, false)) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.clearContainer(player, this.selling);
        this.clearContainer(player, this.mounting);
    }

    @Override
    public boolean stillValid(Player player) {
        return this.salty == null || (this.salty.isAlive() && this.salty.distanceToSqr(player) < 8 * 8);
    }
}
