package com.alexh.capitalism.weaponsmith;

import com.alexh.capitalism.occupation.Job;
import com.alexh.capitalism.occupation.JobEvents;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

// A smith's crafting table (Smiths.md > The smith crafting tables; SmithCraftingTableBlock): a 3x3 crafting grid like
// any crafting table, plus a lava tank (SmithTableBlockEntity) filled through the fuel slot. Every recipe works here,
// and only here does a smith's cheap gear (JobShapedRecipe "smith_table": 3 Diamonds for a pickaxe, not 3 Compacted)
// come out, burning lava (lavaFor). Only its own smith opens it (JobEvents).
// Slots: 0 result, 1-9 the grid, 10 fuel, 11-37 inventory, 38-46 hotbar.
@EventBusSubscriber(modid = com.alexh.capitalism.Capitalism.MODID)
public class SmithCraftingMenu extends AbstractCraftingMenu {

    public static final int RESULT = 0, GRID_START = 1, GRID_END = 10, FUEL = 10, INV_START = 11, HOTBAR_START = 38, END = 47;
    // lava a piece of cheap gear burns (SmithTableBlockEntity.BUCKET = 1000: half a bucket an iron piece, a bucket a diamond one)
    public static final int IRON_LAVA = 500, DIAMOND_LAVA = 1000;

    public final SmithTable kind;
    private final ContainerLevelAccess access;
    private final Player player;
    private final @Nullable SmithTableBlockEntity table;
    private final ContainerData data;
    private boolean placingRecipe;
    // the lava the gear in the result slot will burn when it's taken (0: an ordinary recipe, nothing)
    private int pendingLava;
    // the grid holds cheap gear, but the tank's too low for it (the screen says "Needs Lava")
    private boolean shortLava;

    private final SimpleContainer fuel = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            SmithCraftingMenu.this.pourFuel();
        }
    };

    // client side
    public SmithCraftingMenu(SmithTable kind, int id, Inventory inventory) {
        this(kind, id, inventory, ContainerLevelAccess.NULL, null);
    }

    public SmithCraftingMenu(SmithTable kind, int id, Inventory inventory, ContainerLevelAccess access, @Nullable SmithTableBlockEntity table) {
        super(kind.craftingMenuType(), id, 3, 3);
        this.kind = kind;
        this.access = access;
        this.player = inventory.player;
        this.table = table;
        this.data = table == null ? new SimpleContainerData(3) : new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> table.lava();
                    case 1 -> SmithCraftingMenu.this.pendingLava;
                    default -> SmithCraftingMenu.this.shortLava ? 1 : 0;
                };
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return 3;
            }
        };
        this.addResultSlot(this.player, 124, 35);
        this.addCraftingGridSlots(30, 17);
        this.addSlot(new Slot(this.fuel, 0, 124, 60) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return SmithTableBlockEntity.fuelValue(stack) > 0;
            }
        });
        this.addStandardInventorySlots(inventory, 8, 84);
        this.addDataSlots(this.data);
    }

    public int lava() {
        return this.data.get(0);
    }

    // what the gear in the result slot burns (0: an ordinary recipe)
    public int resultLava() {
        return this.data.get(1);
    }

    public boolean needsLava() {
        return this.data.get(2) != 0;
    }

    // a Lava Bucket in the fuel slot goes into the tank if it fits (the empty Bucket stays in the slot)
    private void pourFuel() {
        if (this.table == null) return;
        ItemStack stack = this.fuel.getItem(0);
        if (this.table.pour(SmithTableBlockEntity.fuelValue(stack))) {
            this.fuel.setItem(0, new ItemStack(Items.BUCKET));
            this.slotsChanged(this.craftSlots);
        }
    }

    // ── what JobShapedRecipe asks: a smith_table recipe, made by `crafter` ──

    // The cheap gear, if they're crafting it at their own smith crafting table with the lava for it; else nothing.
    // (Creative: anywhere, free.)
    public static ItemStack smithCraft(@Nullable Player crafter, List<String> jobs, ItemStack made) {
        if (crafter == null) return ItemStack.EMPTY;
        if (crafter.isCreative() && !(crafter.containerMenu instanceof SmithCraftingMenu)) return made;
        if (!(crafter.containerMenu instanceof SmithCraftingMenu menu) || !jobs.contains(menu.kind.job.id())) return ItemStack.EMPTY;
        if (!crafter.isCreative() && !JobEvents.has(crafter, menu.kind.job)) return ItemStack.EMPTY;
        int lava = lavaFor(made);
        if (menu.table == null || menu.table.lava() < lava) {
            menu.shortLava = true;
            return ItemStack.EMPTY;
        }
        menu.pendingLava = lava;
        return made;
    }

    public static int lavaFor(ItemStack made) {
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(made.getItem()).getPath();
        return id.startsWith("diamond_") ? DIAMOND_LAVA : IRON_LAVA;
    }

    // Taking cheap gear out burns its lava (NeoForge fires this as each one leaves the result slot, before the grid's
    // used up and the next one worked out)
    @SubscribeEvent
    public static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity().containerMenu instanceof SmithCraftingMenu menu) || menu.table == null || menu.pendingLava <= 0) return;
        menu.table.burn(menu.pendingLava);
        menu.pendingLava = 0;
        event.getEntity().level().playSound(null, event.getEntity().blockPosition(), net.minecraft.sounds.SoundEvents.ANVIL_USE,
            net.minecraft.sounds.SoundSource.BLOCKS, 0.5F, 1.1F);
        event.getEntity().level().playSound(null, event.getEntity().blockPosition(), net.minecraft.sounds.SoundEvents.LAVA_EXTINGUISH,
            net.minecraft.sounds.SoundSource.BLOCKS, 0.4F, 1.4F);
    }

    // ── crafting, like vanilla's CraftingMenu ──

    private void refresh(ServerLevel level, @Nullable RecipeHolder<CraftingRecipe> hint) {
        this.pendingLava = 0;
        this.shortLava = false;
        CraftingInput input = this.craftSlots.asCraftInput();
        ServerPlayer sp = (ServerPlayer) this.player;
        ItemStack result = ItemStack.EMPTY;
        Optional<RecipeHolder<CraftingRecipe>> found = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level, hint);
        if (found.isPresent()) {
            RecipeHolder<CraftingRecipe> holder = found.get();
            if (this.resultSlots.setRecipeUsed(sp, holder)) {
                net.neoforged.neoforge.common.CommonHooks.setCraftingPlayer(this.player);
                try {
                    ItemStack made = holder.value().assemble(input);
                    if (made.isItemEnabled(level.enabledFeatures())) result = made;
                } finally {
                    net.neoforged.neoforge.common.CommonHooks.setCraftingPlayer(null);
                }
            }
        }
        this.resultSlots.setItem(0, result);
        this.setRemoteSlot(0, result);
        sp.connection.send(new ClientboundContainerSetSlotPacket(this.containerId, this.incrementStateId(), 0, result));
    }

    @Override
    public void slotsChanged(Container container) {
        if (this.placingRecipe || container == this.fuel) return;
        this.access.execute((level, pos) -> {
            if (level instanceof ServerLevel serverLevel) this.refresh(serverLevel, null);
        });
    }

    @Override
    protected void beginPlacingRecipe() {
        this.placingRecipe = true;
    }

    @Override
    protected void finishPlacingRecipe(ServerLevel level, RecipeHolder<CraftingRecipe> recipe) {
        this.placingRecipe = false;
        this.refresh(level, recipe);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.access.execute((level, pos) -> {
            this.clearContainer(player, this.craftSlots);
            this.clearContainer(player, this.fuel);
        });
    }

    @Override
    public boolean stillValid(Player player) {
        return AbstractContainerMenu.stillValid(this.access, player, this.kind.craftingBlock());
    }

    // Shift-click: the result (all you can make) and the grid and fuel go to the inventory; from the inventory a Lava
    // Bucket goes to the fuel slot, anything else into the grid, else between inventory and hotbar
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack clicked = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) return clicked;
        ItemStack stack = slot.getItem();
        clicked = stack.copy();
        if (index == RESULT) {
            stack.getItem().onCraftedBy(stack, player);
            if (!this.moveItemStackTo(stack, INV_START, END, true)) return ItemStack.EMPTY;
            slot.onQuickCraft(stack, clicked);
        } else if (index >= INV_START) {
            boolean moved = SmithTableBlockEntity.fuelValue(stack) > 0 && this.moveItemStackTo(stack, FUEL, FUEL + 1, false);
            if (!moved && !this.moveItemStackTo(stack, GRID_START, GRID_END, false)) {
                if (index < HOTBAR_START) {
                    if (!this.moveItemStackTo(stack, HOTBAR_START, END, false)) return ItemStack.EMPTY;
                } else if (!this.moveItemStackTo(stack, INV_START, HOTBAR_START, false)) {
                    return ItemStack.EMPTY;
                }
            }
        } else if (!this.moveItemStackTo(stack, INV_START, END, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        if (stack.getCount() == clicked.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, stack);
        if (index == RESULT) player.drop(stack, false, Prediction.PREDICTED);
        return clicked;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack carried, Slot target) {
        return target.container != this.resultSlots && super.canTakeItemForPickAll(carried, target);
    }

    @Override
    public Slot getResultSlot() {
        return this.slots.get(RESULT);
    }

    @Override
    public List<Slot> getInputGridSlots() {
        return this.slots.subList(GRID_START, GRID_END);
    }

    @Override
    public RecipeBookType getRecipeBookType() {
        return RecipeBookType.CRAFTING;
    }

    @Override
    protected Player owner() {
        return this.player;
    }

    // the job this table is for (for the screen's title line)
    public Job job() {
        return this.kind.job;
    }
}
