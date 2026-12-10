package com.alexh.capitalism.casino;

import com.alexh.capitalism.core.ModBlockEntities;
import com.alexh.capitalism.decor.DecorSeat;
import com.alexh.capitalism.economy.GoldMoney;
import com.mojang.serialization.Codec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

// The Big Wheel (casino/Wheel's rules; Casino.md): its rounds never stop. Every player has their own SPOT at it (a little
// container: a bet slot per number and six winnings slots, WheelMenu), opened only from one of its Betting Seats, saved
// with the world. When it spins, what's in each bet slot is that player's bet; the slots lock; when it lands the bets are
// used up and winners get their bet back plus bet x the number, as gold, in their winnings slots (whatever doesn't fit
// goes straight into their pockets if they're on, or waits). The spin is random every time (Wheel: how far, how long);
// the client is told where it rests, how far it goes and how long it takes, to draw it (client/WheelRenderer).
public class WheelBlockEntity extends BlockEntity {

    // every loaded wheel (so a seat can find the nearest)
    private static final Set<WheelBlockEntity> LOADED = Collections.newSetFromMap(new WeakHashMap<>());

    public Wheel.Phase phase = Wheel.Phase.BETTING;
    public long phaseStart;
    // ticks into this phase, counted by the wheel itself (never from the world's clock, which can differ from when the
    // phase began: a wheel copied in from another save showed "BETS CLOSE IN 123s")
    public int phaseTicks;
    // (client) the ticks into the phase the server last said, and when (real time): the spin is drawn from these
    public float syncInto;
    public long syncNanos;
    // where it rests (degrees), how far this spin takes it, how long the spin lasts (ticks)
    public float rest;
    public float distance;
    public int spinTicks = Wheel.SPIN_MIN_TICKS;
    // the last results (numbers), newest first
    public final List<Integer> history = new ArrayList<>();
    // each player's spot (bets and winnings)
    final Map<UUID, SimpleContainer> spots = new HashMap<>();
    // this spin's bets (nuggets on each number), taken when it starts spinning
    final Map<UUID, long[]> wagers = new HashMap<>();
    // winnings that didn't fit in someone's spot while they were away (nuggets)
    final Map<UUID, Long> owed = new HashMap<>();
    // placed by /admin npc bigwheel: exactly where the admin stood (its offset from the block's middle, so it can stand
    // between two blocks) and facing exactly the way they looked (yaw)
    public boolean placed;
    public float offX, offZ, yaw;
    // how near (blocks) you have to be to be told in chat where it landed
    public static final double MESSAGE_RANGE = 32.0;
    // (client) the spin's own smooth clock: ticks into the phase, kept going frame by frame (the world's clock jumps
    // whenever the server corrects it, which made the wheel stutter), gently pulled back to the world's
    public float smoothInto;
    public long smoothPhase = Long.MIN_VALUE, smoothNanos;
    // (client) the segment under the pointer last frame, for the clack
    public int lastClack = -1;

    public WheelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BIG_WHEEL.get(), pos, state);
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        LOADED.add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        LOADED.remove(this);
    }

    // the nearest wheel to this seat (within Wheel.SEAT_RANGE), or null
    public static @Nullable WheelBlockEntity near(Level level, BlockPos seat) {
        WheelBlockEntity best = null;
        double bestD = Wheel.SEAT_RANGE * Wheel.SEAT_RANGE;
        for (WheelBlockEntity w : List.copyOf(LOADED)) {
            if (w.isRemoved() || w.level != level) continue;
            double d = w.worldPosition.distSqr(seat);
            if (d <= bestD) {
                bestD = d;
                best = w;
            }
        }
        return best;
    }

    // is this player sitting in one of this wheel's seats
    public boolean seated(Player player) {
        if (!(player.getVehicle() instanceof DecorSeat seat) || this.level == null) return false;
        BlockPos at = seat.seatBlock();
        return this.level.getBlockState(at).getBlock() instanceof WheelSeatBlock && near(this.level, at) == this;
    }

    public int ticksIntoPhase() {
        return this.phaseTicks;
    }

    public int secondsLeft() {
        int total = switch (this.phase) {
            case BETTING -> Wheel.BETTING_TICKS;
            case SPINNING -> this.spinTicks;
            case RESULT -> Wheel.RESULT_TICKS;
        };
        return Math.max(0, (total - this.ticksIntoPhase() + 19) / 20);
    }

    // the number it lands on this spin
    public int landing() {
        return Wheel.SEGMENTS[Wheel.segmentAt(this.rest + this.distance)];
    }

    // this player's spot (made the first time)
    public SimpleContainer spot(UUID player) {
        return this.spots.computeIfAbsent(player, u -> {
            return new SimpleContainer(WheelMenu.SIZE) {
                @Override
                public void setChanged() {
                    super.setChanged();
                    WheelBlockEntity.this.setChanged();
                }
            };
        });
    }

    // ── the rounds ──

    public static void serverTick(ServerLevel level, BlockPos pos, BlockState state, WheelBlockEntity wheel) {
        int t = ++wheel.phaseTicks;
        switch (wheel.phase) {
            case BETTING -> {
                if (t >= Wheel.BETTING_TICKS) wheel.spin(level);
            }
            case SPINNING -> {
                if (t >= wheel.spinTicks) wheel.land(level);
            }
            case RESULT -> {
                if (t >= Wheel.RESULT_TICKS) wheel.nextRound(level);
            }
        }
    }

    // it spins: a random distance over a random time; everyone's bets are what's in their bet slots now (locked)
    public void spin(ServerLevel level) {
        var r = level.getRandom();
        int turns = Wheel.MIN_TURNS + r.nextInt(Wheel.MAX_TURNS - Wheel.MIN_TURNS + 1);
        this.distance = turns * 360.0F + r.nextFloat() * 360.0F;
        // never stop right on a peg (where you couldn't tell which side it's on): settle somewhere well inside the segment
        // it was going to land in, anywhere within its middle 80%
        float seg = 360.0F / Wheel.SEGMENTS.length;
        float end = this.rest + this.distance;
        float centre = -Wheel.segmentAt(end) * seg;
        float diff = ((end - centre) % 360.0F + 540.0F) % 360.0F - 180.0F;
        this.distance += -diff + (r.nextFloat() * 0.8F - 0.4F) * seg;
        this.spinTicks = Wheel.SPIN_MIN_TICKS + r.nextInt(Wheel.SPIN_MAX_TICKS - Wheel.SPIN_MIN_TICKS + 1);
        this.wagers.clear();
        this.spots.forEach((u, c) -> {
            long[] w = new long[WheelMenu.BETS];
            boolean any = false;
            for (int i = 0; i < WheelMenu.BETS; i++) {
                w[i] = GoldMoney.valueOf(c.getItem(i));
                any |= w[i] > 0;
            }
            if (any) this.wagers.put(u, w);
        });
        this.setPhase(level, Wheel.Phase.SPINNING);
        level.playSound(null, this.worldPosition, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1.0F, 1.2F);
    }

    // it lands: the bets are used up, the winners paid into their winnings
    public void land(ServerLevel level) {
        int number = this.landing();
        int k = Wheel.indexOf(number);
        this.history.add(0, number);
        while (this.history.size() > 8) this.history.remove(this.history.size() - 1);
        for (Map.Entry<UUID, long[]> e : this.wagers.entrySet()) {
            SimpleContainer c = this.spot(e.getKey());
            for (int i = 0; i < WheelMenu.BETS; i++) c.setItem(i, ItemStack.EMPTY);
            long won = e.getValue()[k] > 0 ? Wheel.payout(number, e.getValue()[k]) : 0;
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(e.getKey());
            // told only if they're near the wheel (their winnings land in their spot either way)
            boolean near = player != null && player.level() == level && player.distanceToSqr(Vec3.atCenterOf(this.worldPosition)) <= MESSAGE_RANGE * MESSAGE_RANGE;
            if (won > 0) {
                long left = this.payInto(c, won);
                if (left > 0) {
                    if (player != null) GoldMoney.give(player, left);
                    else this.owed.merge(e.getKey(), left, Long::sum);
                }
                if (near) {
                    player.sendSystemMessage(Component.literal("The wheel landed on " + number + "! You won " + GoldMoney.format(won) + ".")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                    level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 1.2F);
                }
            } else if (near) {
                player.sendSystemMessage(Component.literal("The wheel landed on " + number + ". No luck this time.").withStyle(ChatFormatting.GRAY));
            }
        }
        this.wagers.clear();
        this.setPhase(level, Wheel.Phase.RESULT);
        level.playSound(null, this.worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1.2F, number >= 10 ? 1.4F : 1.0F);
    }

    public void nextRound(ServerLevel level) {
        this.rest = (this.rest + this.distance) % 360.0F;
        this.distance = 0.0F;
        this.setPhase(level, Wheel.Phase.BETTING);
    }

    // puts `nuggets` of gold into the winnings slots (blocks, then ingots, then nuggets); what doesn't fit (nuggets)
    long payInto(SimpleContainer c, long nuggets) {
        long left = 0;
        for (ItemStack stack : GoldMoney.toStacks(nuggets)) {
            ItemStack rest = stack.copy();
            for (int i = WheelMenu.BETS; i < WheelMenu.SIZE && !rest.isEmpty(); i++) {
                ItemStack in = c.getItem(i);
                if (in.isEmpty()) {
                    c.setItem(i, rest);
                    rest = ItemStack.EMPTY;
                } else if (ItemStack.isSameItemSameComponents(in, rest) && in.getCount() < in.getMaxStackSize()) {
                    int move = Math.min(rest.getCount(), in.getMaxStackSize() - in.getCount());
                    in.grow(move);
                    rest.shrink(move);
                }
            }
            if (!rest.isEmpty()) left += GoldMoney.valueOf(rest);
        }
        c.setChanged();
        return left;
    }

    private void setPhase(ServerLevel level, Wheel.Phase phase) {
        this.phase = phase;
        this.phaseStart = level.getGameTime();
        this.phaseTicks = 0;
        this.setChanged();
        level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
    }

    // ── the betting screen ──

    // opens this player's spot (they're sitting at one of its seats); anything it kept for them goes in first
    public void open(ServerPlayer player) {
        SimpleContainer c = this.spot(player.getUUID());
        Long due = this.owed.remove(player.getUUID());
        if (due != null && due > 0) {
            long left = this.payInto(c, due);
            if (left > 0) GoldMoney.give(player, left);
        }
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new WheelMenu(id, inv, c, this.liveData(), this),
            Component.literal("Big Wheel")));
    }

    // what the screen shows of the round: the phase, the seconds left, the last 8 results
    ContainerData liveData() {
        return new ContainerData() {
            @Override
            public int get(int index) {
                if (index == 0) return WheelBlockEntity.this.phase.ordinal();
                if (index == 1) return WheelBlockEntity.this.secondsLeft();
                int h = index - 2;
                return h < WheelBlockEntity.this.history.size() ? WheelBlockEntity.this.history.get(h) : 0;
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return WheelMenu.DATA;
            }
        };
    }

    // (the wheel taken away) everyone's bets and winnings back to them if they're on
    public void refundAll(ServerLevel level) {
        // everyone gets it all back: now if they're on, at their next login if not (CasinoRefunds)
        Map<UUID, Long> back = new HashMap<>();
        this.spots.forEach((u, c) -> {
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack s = c.getItem(i);
                if (!s.isEmpty()) back.merge(u, GoldMoney.valueOf(s), Long::sum);
                c.setItem(i, ItemStack.EMPTY);
            }
        });
        this.owed.forEach((u, n) -> back.merge(u, n, Long::sum));
        this.owed.clear();
        this.wagers.clear();
        back.forEach((u, n) -> CasinoRefunds.pay(level.getServer(), u, n));
    }

    // taken away any way at all (the command, broken in Creative): nobody's gold goes with it
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level instanceof ServerLevel server) this.refundAll(server);
    }

    // (/admin bigwheel reset) back to how it was just placed: a fresh betting round from the start, the wheel at rest, no
    // results shown, this spin's locked bets let go (the gold is still in everyone's bet slots, so nobody loses any), and
    // put back on the list the seats look in (so they find it again). Everyone's spot (bets and winnings) and what it owes are kept.
    public void resetRounds(ServerLevel level) {
        LOADED.removeIf(w -> w.isRemoved());
        LOADED.add(this);
        this.wagers.clear();
        this.history.clear();
        this.rest = 0.0F;
        this.distance = 0.0F;
        this.spinTicks = Wheel.SPIN_MIN_TICKS;
        this.setPhase(level, Wheel.Phase.BETTING);
    }

    // (/admin npc bigwheel) stand exactly here (an offset from the block's middle), facing this way
    public void place(float offX, float offZ, float yaw) {
        this.readPlacement(true, offX, offZ, yaw);
        this.setChanged();
        if (this.level != null) this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
    }

    private void readPlacement(boolean placed, float offX, float offZ, float yaw) {
        this.placed = placed;
        this.offX = Math.max(-0.5F, Math.min(0.5F, offX));
        this.offZ = Math.max(-0.5F, Math.min(0.5F, offZ));
        this.yaw = yaw;
    }

    // ── saved and synced ──

    private static final Codec<Map<UUID, List<ItemStack>>> SPOTS = Codec.unboundedMap(UUIDUtil.STRING_CODEC, ItemStack.OPTIONAL_CODEC.listOf());
    private static final Codec<Map<UUID, List<Long>>> WAGERS = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG.listOf());
    private static final Codec<Map<UUID, Long>> OWED = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG);

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.phase = Wheel.Phase.values()[Math.max(0, Math.min(2, input.getIntOr("phase", 0)))];
        this.phaseStart = input.getLongOr("phase_start", 0L);
        this.phaseTicks = Math.max(0, input.getIntOr("phase_ticks", 0));
        this.syncInto = this.phaseTicks;
        this.syncNanos = System.nanoTime();
        this.rest = input.getFloatOr("rest", 0.0F);
        this.distance = input.getFloatOr("distance", 0.0F);
        this.spinTicks = input.getIntOr("spin_ticks", Wheel.SPIN_MIN_TICKS);
        this.history.clear();
        this.history.addAll(input.read("history", Codec.INT.listOf()).orElse(List.of()));
        input.read("spots", SPOTS).ifPresent(m -> m.forEach((u, items) -> {
            SimpleContainer c = this.spot(u);
            for (int i = 0; i < c.getContainerSize() && i < items.size(); i++) c.setItem(i, items.get(i));
        }));
        this.wagers.clear();
        input.read("wagers", WAGERS).orElse(Map.of()).forEach((u, l) -> {
            long[] w = new long[WheelMenu.BETS];
            for (int i = 0; i < w.length && i < l.size(); i++) w[i] = l.get(i);
            this.wagers.put(u, w);
        });
        this.owed.clear();
        this.owed.putAll(input.read("owed", OWED).orElse(Map.of()));
        this.readPlacement(input.getBooleanOr("placed", false), input.getFloatOr("off_x", 0F), input.getFloatOr("off_z", 0F), input.getFloatOr("yaw", 0F));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("phase", this.phase.ordinal());
        output.putLong("phase_start", this.phaseStart);
        output.putInt("phase_ticks", this.phaseTicks);
        output.putFloat("rest", this.rest);
        output.putFloat("distance", this.distance);
        output.putInt("spin_ticks", this.spinTicks);
        output.store("history", Codec.INT.listOf(), List.copyOf(this.history));
        Map<UUID, List<ItemStack>> s = new HashMap<>();
        this.spots.forEach((u, c) -> {
            List<ItemStack> items = new ArrayList<>();
            boolean any = false;
            for (int i = 0; i < c.getContainerSize(); i++) {
                items.add(c.getItem(i).copy());
                any |= !c.getItem(i).isEmpty();
            }
            if (any) s.put(u, items);
        });
        if (!s.isEmpty()) output.store("spots", SPOTS, s);
        Map<UUID, List<Long>> w = new HashMap<>();
        this.wagers.forEach((u, a) -> {
            List<Long> l = new ArrayList<>();
            for (long v : a) l.add(v);
            w.put(u, l);
        });
        if (!w.isEmpty()) output.store("wagers", WAGERS, w);
        if (!this.owed.isEmpty()) output.store("owed", OWED, Map.copyOf(this.owed));
        if (this.placed) {
            output.putBoolean("placed", true);
            output.putFloat("off_x", this.offX);
            output.putFloat("off_z", this.offZ);
            output.putFloat("yaw", this.yaw);
        }
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // (only what the client draws: no one's bets)
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("phase", this.phase.ordinal());
        tag.putLong("phase_start", this.phaseStart);
        tag.putInt("phase_ticks", this.phaseTicks);
        tag.putFloat("rest", this.rest);
        tag.putFloat("distance", this.phase == Wheel.Phase.BETTING ? 0.0F : this.distance);
        tag.putInt("spin_ticks", this.spinTicks);
        if (this.placed) {
            tag.putBoolean("placed", true);
            tag.putFloat("off_x", this.offX);
            tag.putFloat("off_z", this.offZ);
            tag.putFloat("yaw", this.yaw);
        }
        return tag;
    }
}
