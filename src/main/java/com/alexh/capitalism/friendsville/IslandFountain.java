package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.orders.Friendsville;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;
import java.util.Map;

// The fountain's secret (Friendsville.md > The Crab's Den): right-click the fountain and its water stops for a few
// seconds: the basin drains, the pillar sinks and the middle of the basin opens onto a shaft straight down into the
// island's core, a great sandstone cave (the Crab's Den) where the Sand Crab lives. You land in its pool. A geyser at
// the far side of the den shoots you back up beside the fountain. The den and its shaft are dug when the fountain is
// built (dig(): only ever through the island's own sand and stone).
@EventBusSubscriber(modid = Capitalism.MODID)
public final class IslandFountain {

    // the den's floor height (well under the sand, which ends at y 50), its radius and height
    public static final int DEN_Y = 12;
    public static final int DEN_R = 26;
    public static final int DEN_H = 16;
    // how long the water stays off
    static final int DRAINED_TICKS = 100;

    private static long refillAt = -1;

    private IslandFountain() {
    }

    // ── the den ──

    static int roof(double r) {
        return 4 + (int) Math.round((DEN_H - 4) * Math.sqrt(Math.max(0, 1 - (r / DEN_R) * (r / DEN_R))));
    }

    // A round cave (origin: the middle of its floor): sand underfoot, sandstone walls and dome (some smooth, some bone,
    // some prismarine), sea lanterns round the wall and in the roof, bone ribs standing up from the floor, a pool in the
    // middle (where the shaft drops you), and the geyser out by the wall. All soft: it only replaces natural ground.
    public static IslandPlan den() {
        IslandPlan p = new IslandPlan();
        int out = DEN_R + 2;
        for (int x = -out; x <= out; x++) for (int z = -out; z <= out; z++) {
            double r = Math.sqrt(x * x + z * z);
            if (r > DEN_R + 2.2) continue;
            int hash = (x * 73856093) ^ (z * 19349663);
            if (r <= DEN_R) {
                int top = roof(r);
                p.soft(x, -1, z, Blocks.SANDSTONE.defaultBlockState());
                p.soft(x, 0, z, Blocks.SAND.defaultBlockState());
                for (int y = 1; y <= top; y++) p.soft(x, y, z, Blocks.AIR.defaultBlockState());
                for (int y = top + 1; y <= top + 2; y++) p.soft(x, y, z, shell(hash + y));
            } else {
                for (int y = 0; y <= roof(DEN_R) + 2; y++) p.soft(x, y, z, shell(hash + y * 31));
            }
        }
        // lights round the wall and in the dome
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8;
            p.soft((int) Math.round(Math.cos(a) * (DEN_R + 1)), 3, (int) Math.round(Math.sin(a) * (DEN_R + 1)), Blocks.SEA_LANTERN.defaultBlockState());
        }
        for (int[] c : new int[][]{{8, 0}, {-8, 0}, {0, 8}, {0, -8}, {14, 14}, {-14, -14}, {14, -14}, {-14, 14}, {20, 0}, {-20, 0}, {0, 20}, {0, -20}}) {
            double r = Math.sqrt(c[0] * c[0] + c[1] * c[1]);
            p.soft(c[0], roof(r) + 1, c[1], Blocks.SEA_LANTERN.defaultBlockState());
        }
        // bone ribs
        for (int i = 0; i < 9; i++) {
            double a = i * 2 * Math.PI / 9 + 0.4;
            int x = (int) Math.round(Math.cos(a) * 18), z = (int) Math.round(Math.sin(a) * 18);
            for (int y = 1; y <= 3 + (i % 3); y++) p.soft(x, y, z, Blocks.BONE_BLOCK.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        }
        // the pool under the shaft
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            boolean edge = Math.abs(x) == 3 || Math.abs(z) == 3;
            p.soft(x, 0, z, (edge ? Blocks.PRISMARINE_BRICKS : Blocks.WATER).defaultBlockState());
            if (!edge) {
                p.soft(x, -1, z, Blocks.WATER.defaultBlockState());
                p.soft(x, -2, z, Blocks.SANDSTONE.defaultBlockState());
            }
        }
        // the geyser: a bubbling spring ringed with prismarine
        int gx = DEN_R - 4;
        for (int x = gx - 1; x <= gx + 1; x++) for (int z = -1; z <= 1; z++) {
            p.soft(x, 0, z, Blocks.PRISMARINE_BRICKS.defaultBlockState());
            if (x != gx || z != 0) p.soft(x, 1, z, Blocks.PRISMARINE_WALL.defaultBlockState());
        }
        p.soft(gx, 0, 0, Blocks.SOUL_SAND.defaultBlockState());
        p.soft(gx, 1, 0, Blocks.BUBBLE_COLUMN.defaultBlockState().setValue(BlockStateProperties.DRAG, false));
        p.mark("geyser", gx, 1, 0);
        p.mark("crab", 0, 1, -13);
        return p;
    }

    private static BlockState shell(int hash) {
        int k = Math.floorMod(hash, 100);
        if (k < 58) return Blocks.SANDSTONE.defaultBlockState();
        if (k < 82) return Blocks.SMOOTH_SANDSTONE.defaultBlockState();
        if (k < 92) return Blocks.BONE_BLOCK.defaultBlockState();
        return Blocks.PRISMARINE.defaultBlockState();
    }

    // Digs the den under the fountain and the shaft between them (a 3x3 hole lined with sandstone).
    public static void dig(ServerLevel level, BlockPos fountain) {
        BlockPos den = new BlockPos(fountain.getX(), DEN_Y, fountain.getZ());
        for (int cx = (den.getX() - DEN_R - 3) >> 4; cx <= (den.getX() + DEN_R + 3) >> 4; cx++)
            for (int cz = (den.getZ() - DEN_R - 3) >> 4; cz <= (den.getZ() + DEN_R + 3) >> 4; cz++) level.getChunk(cx, cz);
        IslandPlan plan = den();
        // what an older (smaller) den left here goes back to sand first, so the new one digs it out cleanly
        for (BlockPos local : plan.soft.keySet()) {
            BlockPos at = den.offset(local);
            if (oldDen(level.getBlockState(at))) level.setBlock(at, Blocks.SAND.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        plan.place(level, den, Direction.NORTH);
        IslandPlan shaft = new IslandPlan();
        for (int y = DEN_H + 1; y < fountain.getY() - DEN_Y; y++) {
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
                boolean ring = Math.abs(x) == 2 || Math.abs(z) == 2;
                shaft.soft(x, y, z, (ring ? Blocks.SANDSTONE : Blocks.AIR).defaultBlockState());
            }
        }
        shaft.place(level, den, Direction.NORTH);
    }

    // the blocks a den is made of (but not the natural sand and sandstone it's dug from)
    static boolean oldDen(BlockState s) {
        return s.is(Blocks.SMOOTH_SANDSTONE) || s.is(Blocks.BONE_BLOCK) || s.is(Blocks.PRISMARINE) || s.is(Blocks.PRISMARINE_BRICKS)
            || s.is(Blocks.PRISMARINE_WALL) || s.is(Blocks.SEA_LANTERN) || s.is(Blocks.SOUL_SAND);
    }

    public static BlockPos denOrigin(BlockPos fountain) {
        return new BlockPos(fountain.getX(), DEN_Y, fountain.getZ());
    }

    public static BlockPos geyser(BlockPos fountain) {
        return IslandPlan.world(denOrigin(fountain), Direction.NORTH, den().marks.get("geyser").getFirst());
    }

    public static BlockPos crabSpot(BlockPos fountain) {
        return IslandPlan.world(denOrigin(fountain), Direction.NORTH, den().marks.get("crab").getFirst());
    }

    // is this spot in the den (for the crab and its bar)?
    public static boolean inDen(BlockPos fountain, Vec3 pos) {
        double dx = pos.x - (fountain.getX() + 0.5), dz = pos.z - (fountain.getZ() + 0.5);
        return dx * dx + dz * dz <= (DEN_R + 1) * (DEN_R + 1) && pos.y >= DEN_Y - 2 && pos.y <= DEN_Y + DEN_H + 2;
    }

    // ── the fountain's water ──

    private static boolean onFountain(BlockPos fountain, BlockPos pos) {
        double dx = pos.getX() - fountain.getX(), dz = pos.getZ() - fountain.getZ();
        return dx * dx + dz * dz <= (IslandBuildings.RIM_R + 0.3) * (IslandBuildings.RIM_R + 0.3) && pos.getY() >= fountain.getY() && pos.getY() <= fountain.getY() + 5;
    }

    // the water stops: the basin and bowl empty, the pillar sinks, the drain opens
    static void drain(ServerLevel level, BlockPos fountain) {
        for (Map.Entry<BlockPos, BlockState> e : IslandBuildings.fountain().hard.entrySet()) {
            BlockPos local = e.getKey();
            boolean water = e.getValue().is(Blocks.WATER);
            boolean pillar = local.getX() == 0 && local.getZ() == 0 && local.getY() >= 1;
            boolean bowl = (local.getY() == 4 || local.getY() == 5) && Math.abs(local.getX()) <= 1 && Math.abs(local.getZ()) <= 1;
            boolean drain = local.getY() == 0 && Math.abs(local.getX()) <= 1 && Math.abs(local.getZ()) <= 1;
            if (water || pillar || bowl || drain) level.setBlock(fountain.offset(local), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        // any water that flowed about
        for (BlockPos p : BlockPos.betweenClosed(fountain.offset(-7, 1, -7), fountain.offset(7, 5, 7))) {
            if (level.getBlockState(p).is(Blocks.WATER)) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.playSound(null, fountain, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.5F, 0.6F);
        level.playSound(null, fountain, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1.0F, 0.5F);
        level.sendParticles(ParticleTypes.SPLASH, fountain.getX() + 0.5, fountain.getY() + 1.5, fountain.getZ() + 0.5, 80, 2.5, 0.5, 2.5, 0.1);
    }

    // the water comes back
    static void refill(ServerLevel level, BlockPos fountain) {
        for (Map.Entry<BlockPos, BlockState> e : IslandBuildings.fountain().hard.entrySet()) {
            BlockPos at = fountain.offset(e.getKey());
            if (!level.getBlockState(at).equals(e.getValue())) level.setBlock(at, e.getValue(), Block.UPDATE_ALL);
        }
        level.playSound(null, fountain, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.5F, 0.8F);
    }

    @SubscribeEvent
    public static void onClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !Friendsville.in(player)) return;
        IslandData.Built f = IslandData.get(player.level().getServer()).where(IslandBuildings.Kind.FOUNTAIN);
        if (f == null || !onFountain(f.pos(), event.getPos())) return;
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        if (event.getHand() != InteractionHand.MAIN_HAND || refillAt >= 0) return;
        ServerLevel level = player.level();
        drain(level, f.pos());
        refillAt = level.getServer().getTickCount() + DRAINED_TICKS;
        player.sendSystemMessage(Component.literal("The fountain's water stops... and the middle of the basin falls away into the dark.")
            .withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 5 != 0) return;
        ServerLevel level = Friendsville.level(server);
        if (level == null) return;
        IslandData.Built f = IslandData.get(server).where(IslandBuildings.Kind.FOUNTAIN);
        if (f == null) {
            refillAt = -1;
            return;
        }
        if (refillAt >= 0 && server.getTickCount() >= refillAt) {
            refillAt = -1;
            refill(level, f.pos());
        }
        // the geyser: step into it and up you go
        BlockPos g = geyser(f.pos());
        List<ServerPlayer> players = level.players();
        for (ServerPlayer p : players) {
            if (p.blockPosition().getX() == g.getX() && p.blockPosition().getZ() == g.getZ() && Math.abs(p.getY() - g.getY()) < 1.5) {
                Vec3 to = new Vec3(f.pos().getX() + 0.5, f.pos().getY() + 1, f.pos().getZ() + 8.5);
                level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, p.getX(), p.getY() + 1, p.getZ(), 60, 0.4, 1.5, 0.4, 0.2);
                p.teleport(new TeleportTransition(level, to, new Vec3(0, 0.6, 0), p.getYRot(), p.getXRot(), TeleportTransition.DO_NOTHING));
                level.playSound(null, BlockPos.containing(to), SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.PLAYERS, 2.0F, 1.0F);
                level.sendParticles(ParticleTypes.SPLASH, to.x, to.y + 0.5, to.z, 60, 0.5, 0.5, 0.5, 0.2);
            }
        }
    }
}
