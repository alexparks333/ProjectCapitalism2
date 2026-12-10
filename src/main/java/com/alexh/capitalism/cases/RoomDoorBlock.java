package com.alexh.capitalism.cases;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

// Grandpa Phoenix's Terrorist Room Door (Cases.md). A heavy metal door (like iron:
// no redstone, no mobs). Right-click with the Terrorist Room Key anywhere in your inventory (Boot Camp gives it): it
// swings open and SHUTS BY ITSELF after OPEN_TICKS (so nobody walks in behind you for long). Without the key: locked.
// From the INSIDE anyone can open it (nobody gets trapped): inside is the way the door faced when placed, so an admin
// places it standing outside, looking in. Two side by side open together as a double door. An op in Creative always can.
public class RoomDoorBlock extends DoorBlock implements Bunker.Part {

    // how long it stays open (ticks): 3 seconds
    public static final int OPEN_TICKS = 60;

    public RoomDoorBlock(Properties properties) {
        super(BlockSetType.IRON, properties);
    }

    // is this player on the inside of the door (the side it faces)
    public static boolean inside(BlockState state, BlockPos pos, Player player) {
        Direction facing = state.getValue(FACING);
        Vec3 off = player.position().subtract(Vec3.atCenterOf(pos));
        return off.x * facing.getStepX() + off.z * facing.getStepZ() > 0.0;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        if (state.getValue(OPEN)) {
            // already open: it shuts by itself
            return InteractionResult.SUCCESS;
        }
        if (!Crates.hasRoomKey(sp) && !inside(state, pos, sp) && !Crates.admin(sp)) {
            sp.sendOverlayMessage(Component.literal("Locked tight. It needs the " + Crates.ROOM_KEY_NAME + ".").withStyle(ChatFormatting.RED));
            level.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.6F, 1.6F);
            level.playSound(null, pos, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 0.8F, 0.7F);
            return InteractionResult.FAIL;
        }
        this.swing(server, pos, state, true, sp);
        level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.7F, 0.6F);
        return InteractionResult.SUCCESS;
    }

    // opens or shuts it and its double-door partner; open: it shuts again after OPEN_TICKS
    private void swing(ServerLevel level, BlockPos pos, BlockState state, boolean open, @Nullable Player by) {
        BlockPos lower = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
        BlockState l = level.getBlockState(lower);
        if (!l.is(this)) return;
        this.setOpen(by, level, l, lower, open);
        Direction facing = l.getValue(FACING);
        for (Direction side : new Direction[]{facing.getClockWise(), facing.getCounterClockWise()}) {
            BlockPos next = lower.relative(side);
            BlockState other = level.getBlockState(next);
            if (other.is(this) && other.getValue(FACING) == facing && other.getValue(HINGE) != l.getValue(HINGE)
                && other.getValue(HALF) == DoubleBlockHalf.LOWER) {
                this.setOpen(by, level, other, next, open);
            }
        }
        if (open) level.scheduleTick(lower, this, OPEN_TICKS);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(HALF) == DoubleBlockHalf.LOWER && state.getValue(OPEN)) this.swing(level, pos, state, false, null);
    }

    // no redstone: a button, plate or lever never opens it
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
    }
}
