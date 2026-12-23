package com.alexh.capitalism.datacenter;

import com.alexh.capitalism.core.ModBlocks;
import com.alexh.capitalism.core.ModMenus;
import com.alexh.capitalism.economy.GoldMoney;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

// A Data Center Core's screen (client/DataCenterCoreScreen): no slots, just figures and buttons. The figures (racks,
// what each player can keep here, what YOU have here, the gold you carry, your whole E-Wallet) come live from the
// server (data slots, each long in two 15-bit halves); the buttons put gold in (1, 10, as much as fits) or take it out
// (1, 10, all of yours here). The server checks everything (DataCenters.deposit / withdrawAt).
public class CoreMenu extends AbstractContainerMenu {

    public static final int DEPOSIT_1 = 0, DEPOSIT_10 = 1, DEPOSIT_MAX = 2, WITHDRAW_1 = 3, WITHDRAW_10 = 4, WITHDRAW_ALL = 5;
    // racks that count, then capacity, here, carried, total (two slots each), then gold per rack, then racks too hot,
    // then whether you can name it (you built it)
    private static final int DATA = 12;

    private final ContainerData data;
    private final @Nullable BlockPos core;

    public CoreMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainerData(DATA), null);
    }

    private CoreMenu(int id, Inventory inventory, ContainerData data, @Nullable BlockPos core) {
        super(ModMenus.DATA_CENTER_CORE.get(), id);
        checkContainerDataCount(data, DATA);
        this.data = data;
        this.core = core;
        this.addDataSlots(data);
    }

    public static void open(ServerPlayer player, BlockPos core) {
        BlockPos at = core.immutable();
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new CoreMenu(id, inventory, liveData((ServerPlayer) p, at), at),
            title(player, at)));
    }

    // the screen's title: the core's name if it has one (DataCenterBank.name)
    private static Component title(ServerPlayer player, BlockPos core) {
        String name = DataCenterBank.get(player.level().getServer()).name(DataCenters.key(player.level(), core));
        return name == null ? Component.translatable("block.capitalism.data_center_core") : Component.literal(name);
    }

    public @Nullable BlockPos core() {
        return this.core;
    }

    // the live figures for this player at this core (server)
    static ContainerData liveData(ServerPlayer player, BlockPos core) {
        return new ContainerData() {
            // (the racks are counted once a tick, not once for every figure)
            private long countedAt = -1;
            private DataCenters.RackCount count = new DataCenters.RackCount(0, 0);

            private DataCenters.RackCount count() {
                long now = player.level().getGameTime();
                if (now != this.countedAt) {
                    this.countedAt = now;
                    this.count = DataCenters.rackCount(player.level(), core);
                }
                return this.count;
            }

            @Override
            public int get(int index) {
                if (index == 0) return this.count().cooled();
                if (index == 9) return (int) DataCenters.goldPerRack();
                if (index == 10) return this.count().hot();
                DataCenterBank bank = DataCenterBank.get(player.level().getServer());
                if (index == 11) return DataCenters.canName(player, core) ? 1 : 0;
                long v = switch ((index - 1) / 2) {
                    case 0 -> DataCenters.capacity(this.count().cooled());
                    case 1 -> bank.at(player.getUUID(), DataCenters.key(player.level(), core));
                    case 2 -> GoldMoney.carried(player);
                    case 3 -> DataCenters.balance(player);
                    default -> 0;
                };
                v = Math.max(0, Math.min(v, (1L << 30) - 1));
                return (int) ((index - 1) % 2 == 0 ? v & 0x7FFF : v >> 15);
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return DATA;
            }
        };
    }

    private long figure(int i) {
        return (this.data.get(1 + i * 2) & 0x7FFFL) | ((long) (this.data.get(2 + i * 2) & 0x7FFF) << 15);
    }

    public int racks() {
        return this.data.get(0);
    }

    // whether you can name this data center (you built it)
    public boolean canName() {
        return this.data.get(11) == 1;
    }

    public int goldPerRack() {
        return this.data.get(9);
    }

    // racks in the area that don't count: too hot (no Coolant Pipe from their back to water)
    public int hotRacks() {
        return this.data.get(10);
    }

    // nuggets: what each player can keep here, what you have here, what you carry, your whole E-Wallet
    public long capacity() {
        return this.figure(0);
    }

    public long here() {
        return this.figure(1);
    }

    public long carried() {
        return this.figure(2);
    }

    public long total() {
        return this.figure(3);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer p) || this.core == null) return true;
        long moved = switch (id) {
            case DEPOSIT_1 -> DataCenters.deposit(p, this.core, GoldMoney.INGOT);
            case DEPOSIT_10 -> DataCenters.deposit(p, this.core, 10L * GoldMoney.INGOT);
            case DEPOSIT_MAX -> DataCenters.deposit(p, this.core, Long.MAX_VALUE);
            case WITHDRAW_1 -> DataCenters.withdrawAt(p, this.core, GoldMoney.INGOT);
            case WITHDRAW_10 -> DataCenters.withdrawAt(p, this.core, 10L * GoldMoney.INGOT);
            case WITHDRAW_ALL -> DataCenters.withdrawAt(p, this.core, Long.MAX_VALUE);
            default -> -1;
        };
        if (moved < 0) return false;
        if (moved == 0) {
            p.level().playSound(null, p.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 0.4F, 1.6F);
            return false;
        }
        boolean in = id <= DEPOSIT_MAX;
        p.level().playSound(null, this.core, in ? SoundEvents.CHAIN_PLACE : SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.7F, in ? 1.8F : 1.3F);
        p.level().playSound(null, this.core, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.4F, in ? 1.5F : 1.0F);
        this.broadcastChanges();
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.core == null || (player.level().getBlockState(this.core).is(ModBlocks.DATA_CENTER_CORE.get())
            && player.distanceToSqr(this.core.getX() + 0.5, this.core.getY() + 0.5, this.core.getZ() + 0.5) < 8 * 8);
    }
}
