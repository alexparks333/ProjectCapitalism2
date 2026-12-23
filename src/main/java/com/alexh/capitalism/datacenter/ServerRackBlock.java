package com.alexh.capitalism.datacenter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

// The Server Rack (DataCenters.md): two blocks tall like a door, a black cabinet full of drive bays and blinking
// green and blue lights (the glow is its own layer, models/block/server_rack_*), giving off a little light. Around a
// Data Center Core, each one lets every player keep more gold in it (DataCenters.goldPerRack), while it's cooled: a
// Coolant Pipe from the coolant port on the BACK of its bottom half
// (the side opposite its lights; PORT: open, DRY with a pipe plugged in (red light), WET with water flowing (green light)) to a Water Pump in water (DataCenters.cooled); hot ones smoke. Breaking either half
// breaks both; only the bottom half drops it.
public class ServerRackBlock extends Block {

    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    // the bottom half: a Coolant Pipe is plugged into its coolant port (the back), drawn connected (a copper collar)
    public static final EnumProperty<Port> PORT = EnumProperty.create("port", Port.class);
    // both halves: not cooled (cooling on): the front's lights all red, blinking (ServerRackBlock.look)
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty HOT = net.minecraft.world.level.block.state.properties.BooleanProperty.create("hot");

    // the bottom half's coolant port: nothing plugged in; a pipe plugged in but no water reaching it (or its pumps
    // already watering 5 racks): a copper coupling and a red light; water flowing in: the green light (CoolantPipeBlock.refresh)
    public enum Port implements net.minecraft.util.StringRepresentable {
        OPEN, DRY, WET;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }
    // a cabinet a pixel in from each side, so racks in a row read as separate cabinets
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

    public ServerRackBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(HALF, DoubleBlockHalf.LOWER).setValue(FACING, Direction.NORTH).setValue(PORT, Port.OPEN).setValue(HOT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HALF, FACING, PORT, HOT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    // only where the top half fits; it faces whoever placed it
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (pos.getY() >= level.getMaxY() || !level.getBlockState(pos.above()).canBeReplaced(context)) return null;
        Direction facing = context.getHorizontalDirection().getOpposite();
        boolean piped = level.getBlockState(pos.relative(facing.getOpposite())).getBlock() instanceof CoolantPipeBlock;
        return this.defaultBlockState().setValue(FACING, facing).setValue(PORT, piped ? Port.DRY : Port.OPEN);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack itemStack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER).setValue(PORT, Port.OPEN), Block.UPDATE_ALL);
        if (!level.isClientSide()) level.scheduleTick(pos, this, 2);
    }

    // works out its look now: whether water reaches it (the port's light) and whether it's hot (the front's lights)
    @Override
    protected void tick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(HALF) == DoubleBlockHalf.LOWER) look(level, pos, DataCenters.cooled(level, pos));
    }

    // Sets the rack's look (its bottom half at `lower`; `cooled`: DataCenters.cooled): the port open (no pipe), DRY or
    // WET; both halves HOT (red blinking front) when cooling is on and it isn't cooled. Clients only, no chain of updates.
    public static void look(Level level, BlockPos lower, boolean cooled) {
        BlockState s = level.getBlockState(lower);
        if (!(s.getBlock() instanceof ServerRackBlock) || s.getValue(HALF) != DoubleBlockHalf.LOWER) return;
        boolean piped = level.getBlockState(lower.relative(s.getValue(FACING).getOpposite())).getBlock() instanceof CoolantPipeBlock;
        Port port = !piped ? Port.OPEN : cooled ? Port.WET : Port.DRY;
        boolean hot = DataCenters.needsCooling() && !cooled;
        BlockState now = s.setValue(PORT, port).setValue(HOT, hot);
        if (now != s) level.setBlock(lower, now, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        BlockState up = level.getBlockState(lower.above());
        if (up.getBlock() instanceof ServerRackBlock && up.getValue(HOT) != hot) {
            level.setBlock(lower.above(), up.setValue(HOT, hot), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    // one half gone: the other goes too
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction toNeighbour,
                                     BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        DoubleBlockHalf half = state.getValue(HALF);
        boolean towardOther = toNeighbour == (half == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN);
        if (towardOther && !(neighbour.is(this) && neighbour.getValue(HALF) != half)) return Blocks.AIR.defaultBlockState();
        // a pipe plugged into (or pulled out of) the bottom half's coolant port
        if (half == DoubleBlockHalf.LOWER && toNeighbour == state.getValue(FACING).getOpposite()) {
            // (whether water reaches it is worked out a moment later: tick)
            ticks.scheduleTick(pos, this, 2);
            if (!(neighbour.getBlock() instanceof CoolantPipeBlock)) return state.setValue(PORT, Port.OPEN);
            return state.getValue(PORT) == Port.OPEN ? state.setValue(PORT, Port.DRY) : state;
        }
        return super.updateShape(state, level, ticks, pos, toNeighbour, neighbourPos, neighbour, random);
    }

    // in creative, breaking the top half doesn't drop the bottom's item
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && player.preventsBlockDrops() && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockPos below = pos.below();
            BlockState belowState = level.getBlockState(below);
            if (belowState.is(this) && belowState.getValue(HALF) == DoubleBlockHalf.LOWER) {
                level.setBlock(below, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, 2001, below, Block.getId(belowState));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    // overheating (no Coolant Pipe from its back to water: DataCenters.cooled): smoke out of the top, now and then a
    // spark, so you can see which racks aren't counting
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(HALF) != DoubleBlockHalf.LOWER) return;
        boolean hot = state.getValue(HOT);
        // its sounds (Noise-Cancelling Headphones silence them: client/HeadphonesSound): a working rack chirps quietly
        // now and then; a hot one beeps an alarm, louder and two-tone, high and low by turns
        double cx = pos.getX() + 0.5, cy = pos.getY() + 1.0, cz = pos.getZ() + 0.5;
        if (hot && random.nextInt(2) == 0) {
            boolean high = (level.getGameTime() / 4) % 2 == 0;
            level.playLocalSound(cx, cy, cz, net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BIT.value(), net.minecraft.sounds.SoundSource.BLOCKS,
                0.35F, high ? 1.26F : 0.94F, false);
        } else if (!hot && random.nextInt(3) == 0) {
            level.playLocalSound(cx, cy, cz, net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BIT.value(), net.minecraft.sounds.SoundSource.BLOCKS,
                0.07F, 1.5F + random.nextFloat() * 0.5F, false);
        }
        if (!hot || random.nextInt(3) != 0) return;
        double x = pos.getX() + 0.3 + random.nextDouble() * 0.4, z = pos.getZ() + 0.3 + random.nextDouble() * 0.4;
        level.addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE, x, pos.getY() + 2.02, z, 0.0, 0.04, 0.0);
        if (random.nextInt(6) == 0) {
            level.addParticle(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, x, pos.getY() + 2.05, z, 0.0, 0.03, 0.0);
        }
        if (random.nextInt(10) == 0) {
            Direction front = state.getValue(FACING);
            level.addParticle(net.minecraft.core.particles.ParticleTypes.SMALL_FLAME, pos.getX() + 0.5 + front.getStepX() * 0.45,
                pos.getY() + 0.4 + random.nextDouble() * 1.2, pos.getZ() + 0.5 + front.getStepZ() * 0.45, 0.0, 0.0, 0.0);
        }
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
