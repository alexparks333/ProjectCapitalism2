package com.alexh.capitalism.orders;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.bounty.Standings;
import com.alexh.capitalism.core.ModBlocks;
import com.alexh.capitalism.network.OrderBoardPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

// The Order Board (OrderBoard.md): a big cork board 3 blocks wide and 2 tall. This block is its bottom middle and draws
// all of it (models/block/order_board.json); the other five places are Order Board Parts (OrderBoardPartBlock: nothing
// to see, only something to click and bump into). An admin puts the whole board up with /admin npc orderboard
// (OrderBoardCommands); only an op in creative breaks it, and then all six go. Right-click anywhere on it: its screen.
@EventBusSubscriber(modid = Capitalism.MODID)
public class OrderBoardBlock extends Block {

    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    // the board is thin: a hand's width deep, in the middle of the block
    private static final VoxelShape NS = Block.box(0, 0, 6, 16, 16, 10);
    private static final VoxelShape EW = Block.box(6, 0, 0, 10, 16, 16);

    public OrderBoardBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    static VoxelShape shape(BlockState state) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? NS : EW;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
        open(serverPlayer);
        return InteractionResult.SUCCESS;
    }

    // ── the six places ──

    // the five other places of a board whose bottom middle is `center`: left and right of it, and the three above
    public static List<BlockPos> parts(BlockPos center, Direction facing) {
        Direction side = facing.getClockWise();
        List<BlockPos> out = new ArrayList<>();
        out.add(center.relative(side));
        out.add(center.relative(side.getOpposite()));
        out.add(center.above());
        out.add(center.above().relative(side));
        out.add(center.above().relative(side.getOpposite()));
        return out;
    }

    // Puts a whole board up with its bottom middle at `center`, facing `facing`. False (and nothing placed) if any of
    // its six places isn't free.
    public static boolean place(ServerLevel level, BlockPos center, Direction facing) {
        List<BlockPos> all = new ArrayList<>(parts(center, facing));
        all.add(center);
        for (BlockPos p : all) if (!level.getBlockState(p).canBeReplaced()) return false;
        level.setBlock(center, ModBlocks.ORDER_BOARD.get().defaultBlockState().setValue(FACING, facing), 3);
        for (BlockPos p : parts(center, facing)) level.setBlock(p, ModBlocks.ORDER_BOARD_PART.get().defaultBlockState().setValue(FACING, facing), 3);
        OrderBoard.get(level.getServer()).setAnnounce(true);
        return true;
    }

    // the board's bottom middle for any of its six places (null if it isn't part of a whole board)
    public static BlockPos center(Level level, BlockPos pos) {
        BlockState here = level.getBlockState(pos);
        if (here.getBlock() instanceof OrderBoardBlock) return pos;
        if (!(here.getBlock() instanceof OrderBoardPartBlock)) return null;
        for (BlockPos c : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 0, 1))) {
            BlockState s = level.getBlockState(c);
            if (s.getBlock() instanceof OrderBoardBlock && parts(c, s.getValue(FACING)).contains(pos)) return c.immutable();
        }
        return null;
    }

    // takes the whole board down (all six), from any of its places
    public static void removeAll(Level level, BlockPos pos) {
        BlockPos center = center(level, pos);
        if (center == null) {
            level.removeBlock(pos, false);
            return;
        }
        Direction facing = level.getBlockState(center).getValue(FACING);
        for (BlockPos p : parts(center, facing)) {
            if (level.getBlockState(p).getBlock() instanceof OrderBoardPartBlock) level.removeBlock(p, false);
        }
        level.removeBlock(center, false);
    }

    // nobody breaks it but an op in creative, and then the whole board goes
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onBreak(BreakBlockEvent event) {
        Block block = event.getState().getBlock();
        if (!(block instanceof OrderBoardBlock) && !(block instanceof OrderBoardPartBlock)) return;
        Player player = event.getPlayer();
        if (player != null && player.isCreative() && player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
            if (event.getLevel() instanceof Level level) {
                event.setCanceled(true);
                removeAll(level, event.getPos());
            }
            return;
        }
        event.setCanceled(true);
        if (player instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.literal("Friendsville needs its Order Board right where it is."));
    }

    // ── its screen ──

    // standing at a board (for Fill: within 8 blocks of one)
    public static boolean near(ServerPlayer player) {
        BlockPos at = player.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-8, -4, -8), at.offset(8, 4, 8))) {
            if (player.level().getBlockState(p).getBlock() instanceof OrderBoardBlock) return true;
        }
        return false;
    }

    // opens (or refreshes) the board's screen for this player
    public static void open(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, snapshot(player));
    }

    public static OrderBoardPacket snapshot(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        OrderBoard board = OrderBoard.get(server);
        List<OrderBoardPacket.Note> notes = new ArrayList<>();
        for (OrderBoard.Order o : board.orders()) {
            List<OrderBoardPacket.Want> wants = new ArrayList<>();
            for (OrderBoard.Line line : o.lines) {
                wants.add(new OrderBoardPacket.Want(OrderCatalogue.icon(line.key()), OrderCatalogue.name(line.key()), line.count(),
                    Math.min(line.count(), OrderBoard.has(player, line))));
            }
            notes.add(new OrderBoardPacket.Note(o.requester, o.reason, o.shop, wants, o.pay, o.filled() ? o.filledName() : ""));
        }
        OrderBoard.Stats stats = board.stats(player.getUUID());
        List<OrderBoardPacket.Row> top = new ArrayList<>();
        int rank = 0;
        List<Standings.Entry> ranking = Standings.get(server).ranking(Standings.Category.ORDERS);
        for (int i = 0; i < ranking.size(); i++) {
            Standings.Entry e = ranking.get(i);
            boolean me = e.id().equals(player.getUUID());
            if (me) rank = i + 1;
            if (i < 5) top.add(new OrderBoardPacket.Row(e.name(), e.score(), e.extra(), me));
        }
        int every = OrderBoard.bigEvery();
        int toBig = every - board.filledTotal() % every;
        return new OrderBoardPacket(notes,
            new OrderBoardPacket.Ledger(board.filledThisBatch(player.getUUID()), OrderBoard.maxPerPlayer(), stats.filled, stats.gold, stats.favorite(), rank),
            new OrderBoardPacket.Town(board.filledTotal(), OrderBoard.level(board.filledTotal()), toBig, board.bigDue(), board.ticksLeft(server),
                Friendsville.in(player) ? 2 : OrderBoard.level(board.filledTotal()) >= Friendsville.FERRY_LEVEL && Friendsville.level(server) != null ? 1 : 0),
            top);
    }

    // (OrderBoardActionPacket) Fill order `index`: only at a board
    // (OrderBoardActionPacket) the "order" that's the ferry button
    public static final int FERRY = -1;

    public static void handle(ServerPlayer player, int index) {
        if (!near(player)) return;
        if (index == FERRY) {
            // home from Friendsville's dock (to Friendsville, it's the ferry moored on the mainland: FerryBoat)
            if (Friendsville.in(player)) Friendsville.home(player);
            else player.sendOverlayMessage(Component.literal(Friendsville.mayGo(player) ? "The ferry to Friendsville is moored at the harbor: right-click it to sail!"
                : "The ferry only sails for Friendsville's best friends. Keep filling their orders!"));
            return;
        }
        OrderBoard.Result result = OrderBoard.get(player.level().getServer()).fill(player, index);
        switch (result) {
            case LIMIT -> player.sendOverlayMessage(Component.literal("You've filled " + OrderBoard.maxPerPlayer()
                + " orders from this batch: leave some for your neighbors!"));
            case MISSING -> player.sendOverlayMessage(Component.literal("You don't have everything this order needs."));
            case ALREADY_FILLED -> player.sendOverlayMessage(Component.literal("Someone beat you to it!"));
            default -> {
            }
        }
        open(player);
    }
}
