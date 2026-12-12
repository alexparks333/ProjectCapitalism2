package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.orders.Friendsville;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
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
    // Right-click it and it opens, step by step (OPENING): the bowl's water spills away, the basin's water swirls down
    // toward the middle like water down a plughole, the column sinks into the floor block by block, and the drain falls
    // open. It stays open (OPEN), then closes the same way backwards (CLOSING): the drain shuts, the column rises, the
    // water spreads back out from the middle.

    static final int IDLE = 0, OPENING = 1, OPEN = 2, CLOSING = 3;
    // OPENING's moments
    static final int BOWL_EMPTY = 2, SWIRL_FROM = 4, SWIRL_TO = 28, SINK_FROM = 30, SINK_GAP = 5, DRAIN_CENTER = 50, DRAIN_RING = 54;
    // CLOSING's moments
    static final int SHUT_RING = 0, SHUT_CENTER = 3, RISE_FROM = 6, RISE_GAP = 3, FILL_FROM = 18, FILL_TO = 34, CLOSED = 36;

    private static int phase = IDLE;
    private static int phaseTicks;

    private static boolean onFountain(BlockPos fountain, BlockPos pos) {
        double dx = pos.getX() - fountain.getX(), dz = pos.getZ() - fountain.getZ();
        return dx * dx + dz * dz <= (IslandBuildings.RIM_R + 0.3) * (IslandBuildings.RIM_R + 0.3) && pos.getY() >= fountain.getY() && pos.getY() <= fountain.getY() + 5;
    }

    private static BlockState planned(int x, int y, int z) {
        BlockState s = IslandBuildings.fountain().hard.get(new BlockPos(x, y, z));
        return s != null ? s : Blocks.AIR.defaultBlockState();
    }

    // the column (y 1 to 4: three pillar blocks, the bowl's lantern on top) sunk `k` blocks into the floor
    private static void column(ServerLevel level, BlockPos f, int k) {
        for (int y = 1; y <= 4; y++) {
            int from = y + k;
            BlockState s = from <= 4 ? planned(0, from, 0) : Blocks.AIR.defaultBlockState();
            BlockPos at = f.offset(0, y, 0);
            if (!level.getBlockState(at).equals(s)) level.setBlock(at, s, Block.UPDATE_ALL);
        }
        BlockState top = planned(0, 5 - k, 0);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, top.isAir() ? Blocks.QUARTZ_PILLAR.defaultBlockState() : top),
            f.getX() + 0.5, f.getY() + 4.5 - k, f.getZ() + 0.5, 30, 0.6, 0.4, 0.6, 0.1);
        level.playSound(null, f.offset(0, 4 - k, 0), SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 1.2F, 0.5F);
        level.playSound(null, f.offset(0, 4 - k, 0), SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 1.0F, 0.6F);
    }

    // the bowl's ring of slabs round the lantern (y 4): there, or gone
    private static void bowl(ServerLevel level, BlockPos f, boolean there) {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            if (x == 0 && z == 0) continue;
            BlockState s = there ? planned(x, 4, z) : Blocks.AIR.defaultBlockState();
            BlockPos at = f.offset(x, 4, z);
            if (!level.getBlockState(at).equals(s)) {
                if (!there) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(at)), at.getX() + 0.5, at.getY() + 0.3, at.getZ() + 0.5, 8, 0.3, 0.2, 0.3, 0.1);
                level.setBlock(at, s, Block.UPDATE_ALL);
            }
        }
    }

    // the drain (the 3 x 3 middle of the basin's floor): the middle, then the rest
    private static void drainHole(ServerLevel level, BlockPos f, boolean open, boolean ring) {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            if ((x == 0 && z == 0) == ring) continue;
            BlockPos at = f.offset(x, 0, z);
            BlockState s = open ? Blocks.AIR.defaultBlockState() : planned(x, 0, z);
            if (open) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(at)), at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 20, 0.4, 0.3, 0.4, 0.1);
            if (!level.getBlockState(at).equals(s)) level.setBlock(at, s, Block.UPDATE_ALL);
        }
    }

    // the basin's water (y 1) out to radius r: kept within it, gone (or, filling, put back) outside/inside it
    private static void basinWater(ServerLevel level, BlockPos f, double r, boolean filling) {
        for (Map.Entry<BlockPos, BlockState> e : IslandBuildings.fountain().hard.entrySet()) {
            BlockPos local = e.getKey();
            if (local.getY() != 1 || !e.getValue().is(Blocks.WATER)) continue;
            double d = Math.sqrt(local.getX() * local.getX() + local.getZ() * local.getZ());
            BlockPos at = f.offset(local);
            if (filling && d <= r && !level.getBlockState(at).is(Blocks.WATER)) level.setBlock(at, e.getValue(), Block.UPDATE_ALL);
            if (!filling && d > r && level.getBlockState(at).is(Blocks.WATER)) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                level.sendParticles(ParticleTypes.SPLASH, at.getX() + 0.5, at.getY() + 0.2, at.getZ() + 0.5, 3, 0.3, 0.05, 0.3, 0.05);
            }
        }
    }

    // any water that's flowed about
    private static void mop(ServerLevel level, BlockPos f) {
        for (BlockPos p : BlockPos.betweenClosed(f.offset(-7, 0, -7), f.offset(7, 5, 7))) {
            if (level.getBlockState(p).is(Blocks.WATER)) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    // the water swirling down toward the middle, round and round, at radius r
    private static void swirl(ServerLevel level, BlockPos f, int t, double r) {
        double cx = f.getX() + 0.5, cz = f.getZ() + 0.5, y = f.getY() + 1.1;
        for (int i = 0; i < 10; i++) {
            double a = t * 0.45 + i * Math.PI * 2 / 10, rr = r * (0.35 + 0.65 * ((i * 0.37 + t * 0.05) % 1.0));
            level.sendParticles(ParticleTypes.SPLASH, cx + Math.cos(a) * rr, y, cz + Math.sin(a) * rr, 2, 0.05, 0.02, 0.05, 0.0);
            level.sendParticles(ParticleTypes.BUBBLE_POP, cx + Math.cos(a + 0.3) * rr * 0.8, y + 0.1, cz + Math.sin(a + 0.3) * rr * 0.8, 1, 0, 0, 0, 0.0);
        }
    }

    // the water comes back: everything of the fountain as it was built
    static void refill(ServerLevel level, BlockPos fountain) {
        for (Map.Entry<BlockPos, BlockState> e : IslandBuildings.fountain().hard.entrySet()) {
            BlockPos at = fountain.offset(e.getKey());
            if (!level.getBlockState(at).equals(e.getValue())) level.setBlock(at, e.getValue(), Block.UPDATE_ALL);
        }
    }

    private static void opening(ServerLevel level, BlockPos f, int t) {
        double cx = f.getX() + 0.5, cz = f.getZ() + 0.5;
        if (t == 0) {
            level.playSound(null, f, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1.5F, 0.4F);
            level.playSound(null, f, SoundEvents.CONDUIT_DEACTIVATE, SoundSource.BLOCKS, 1.5F, 0.7F);
        }
        if (t == BOWL_EMPTY) {
            level.setBlock(f.offset(0, 5, 0), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.sendParticles(ParticleTypes.SPLASH, cx, f.getY() + 5.2, cz, 40, 0.6, 0.2, 0.6, 0.1);
            level.sendParticles(ParticleTypes.FALLING_WATER, cx, f.getY() + 4.6, cz, 30, 1.2, 0.1, 1.2, 0.0);
            level.playSound(null, f.offset(0, 4, 0), SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.5F, 0.6F);
        }
        if (t >= SWIRL_FROM && t <= SWIRL_TO) {
            double r = IslandBuildings.BASIN_R * (1.0 - (t - SWIRL_FROM) / (double) (SWIRL_TO - SWIRL_FROM));
            basinWater(level, f, r, false);
            swirl(level, f, t, Math.max(1.0, r));
            if ((t - SWIRL_FROM) % 8 == 0) level.playSound(null, f, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, SoundSource.BLOCKS, 2.0F, 0.7F);
        }
        for (int k = 1; k <= 4; k++) {
            if (t == SINK_FROM + (k - 1) * SINK_GAP) {
                if (k == 1) bowl(level, f, false);
                column(level, f, k);
            }
        }
        if (t == DRAIN_CENTER) {
            mop(level, f);
            drainHole(level, f, true, false);
            level.playSound(null, f, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 1.5F, 0.5F);
        }
        if (t == DRAIN_RING) {
            drainHole(level, f, true, true);
            mop(level, f);
            level.playSound(null, f, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1.5F, 0.5F);
            level.playSound(null, f, SoundEvents.WARDEN_DIG, SoundSource.BLOCKS, 1.2F, 0.6F);
            // the cold air of the cave below rushing up out of the dark
            level.sendParticles(ParticleTypes.CLOUD, cx, f.getY() + 0.5, cz, 40, 0.8, 0.3, 0.8, 0.08);
            level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()), cx, f.getY() + 0.2, cz, 40, 1.0, 0.1, 1.0, 0.0);
        }
    }

    private static void closing(ServerLevel level, BlockPos f, int t) {
        if (t == SHUT_RING) {
            drainHole(level, f, false, true);
            level.playSound(null, f, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 1.5F, 0.5F);
        }
        if (t == SHUT_CENTER) drainHole(level, f, false, false);
        for (int k = 3; k >= 0; k--) {
            if (t == RISE_FROM + (3 - k) * RISE_GAP) {
                column(level, f, k);
                if (k == 0) bowl(level, f, true);
            }
        }
        if (t >= FILL_FROM && t <= FILL_TO) {
            double r = IslandBuildings.BASIN_R * (t - FILL_FROM) / (double) (FILL_TO - FILL_FROM);
            basinWater(level, f, r, true);
            if (t == FILL_FROM) level.playSound(null, f, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.5F, 0.7F);
        }
        if (t == CLOSED) {
            refill(level, f);
            level.playSound(null, f, SoundEvents.CONDUIT_ACTIVATE, SoundSource.BLOCKS, 1.2F, 1.2F);
        }
    }

    @SubscribeEvent
    public static void onClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !Friendsville.in(player)) return;
        IslandData.Built f = IslandData.get(player.level().getServer()).where(IslandBuildings.Kind.FOUNTAIN);
        if (f == null || !onFountain(f.pos(), event.getPos())) return;
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        if (event.getHand() != InteractionHand.MAIN_HAND || phase != IDLE) return;
        phase = OPENING;
        phaseTicks = 0;
        player.sendSystemMessage(Component.literal("The fountain's water stops... swirls away... and the middle of the basin falls open into the dark.")
            .withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
    }

    // ── the way out: the geyser, open only once the crab's beaten (SandCrabDen.exitOpen) ──

    // the geyser: a bubble column when it's open, choked with sand when it isn't
    static void geyserBlock(ServerLevel level, BlockPos fountain, boolean open) {
        BlockPos g = geyser(fountain);
        if (!level.isLoaded(g)) return;
        BlockState want = open ? Blocks.BUBBLE_COLUMN.defaultBlockState().setValue(BlockStateProperties.DRAG, false) : Blocks.SAND.defaultBlockState();
        if (level.getBlockState(g).getBlock() == want.getBlock()) return;
        if (!level.getBlockState(g.below()).is(Blocks.SOUL_SAND)) level.setBlock(g.below(), Blocks.SOUL_SAND.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(g, want, Block.UPDATE_ALL);
        double x = g.getX() + 0.5, y = g.getY() + 0.5, z = g.getZ() + 0.5;
        if (open) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), x, y + 0.5, z, 60, 0.4, 0.6, 0.4, 0.3);
            level.sendParticles(ParticleTypes.SPLASH, x, y + 1.5, z, 120, 0.5, 1.5, 0.5, 0.3);
            level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, x, y, z, 60, 0.3, 1.0, 0.3, 0.2);
            level.playSound(null, g, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 2.5F, 0.8F);
            level.playSound(null, g, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 2.0F, 0.6F);
        } else {
            level.playSound(null, g, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 1.5F, 0.6F);
        }
    }

    // the shaft up to the fountain (above the den's roof)
    static boolean inShaft(BlockPos fountain, Vec3 pos) {
        return Math.abs(pos.x - (fountain.getX() + 0.5)) < 2.6 && Math.abs(pos.z - (fountain.getZ() + 0.5)) < 2.6
            && pos.y > DEN_Y + DEN_H - 1 && pos.y < fountain.getY() + 2;
    }

    static boolean inDenOrShaft(BlockPos fountain, Vec3 pos) {
        return inDen(fountain, pos) || inShaft(fountain, pos);
    }

    // players' last heights in the shaft: anyone going UP it while the crab lives is pulled back down
    private static final Map<java.util.UUID, Double> shaftY = new java.util.HashMap<>();

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel level = Friendsville.level(server);
        if (level == null) return;
        IslandData.Built f = IslandData.get(server).where(IslandBuildings.Kind.FOUNTAIN);
        if (f == null) {
            phase = IDLE;
            return;
        }
        // the fountain opening and closing, a step each tick
        if (phase == OPENING) {
            opening(level, f.pos(), phaseTicks);
            if (++phaseTicks > DRAIN_RING) {
                phase = OPEN;
                phaseTicks = 0;
            }
        } else if (phase == OPEN) {
            if (phaseTicks % 4 == 0) level.sendParticles(ParticleTypes.CLOUD, f.pos().getX() + 0.5, f.pos().getY() + 0.3, f.pos().getZ() + 0.5, 2, 0.6, 0.1, 0.6, 0.02);
            if (++phaseTicks >= DRAINED_TICKS) {
                phase = CLOSING;
                phaseTicks = 0;
            }
        } else if (phase == CLOSING) {
            closing(level, f.pos(), phaseTicks);
            if (++phaseTicks > CLOSED) phase = IDLE;
        }
        if (server.getTickCount() % 5 != 0) return;
        boolean open = SandCrabDen.exitOpen(level, f.pos());
        BlockPos g = geyser(f.pos());
        for (ServerPlayer p : level.players()) {
            // the shaft: up it while the crab lives, and down you go again
            if (!p.isCreative() && !p.isSpectator() && !open && inShaft(f.pos(), p.position())) {
                Double was = shaftY.get(p.getUUID());
                if (was != null && p.getY() > was + 0.15) {
                    BlockPos pool = denOrigin(f.pos());
                    p.teleport(new TeleportTransition(level, new Vec3(pool.getX() + 0.5, pool.getY() + 1, pool.getZ() + 0.5), Vec3.ZERO, p.getYRot(), p.getXRot(), TeleportTransition.DO_NOTHING));
                    p.sendOverlayMessage(Component.literal("Something drags you back down. There's no leaving while the Sand Crab lives!").withStyle(ChatFormatting.RED));
                    shaftY.remove(p.getUUID());
                    continue;
                }
                shaftY.put(p.getUUID(), p.getY());
            } else shaftY.remove(p.getUUID());
            // the geyser: step into it and up you go (once the crab's beaten)
            if (p.blockPosition().getX() == g.getX() && p.blockPosition().getZ() == g.getZ() && Math.abs(p.getY() - g.getY()) < 1.5) {
                if (!open) {
                    if (server.getTickCount() % 40 == 0) p.sendOverlayMessage(Component.literal("The geyser's choked with sand. Beat the Sand Crab to open the way home!").withStyle(ChatFormatting.GOLD));
                    continue;
                }
                Vec3 to = new Vec3(f.pos().getX() + 0.5, f.pos().getY() + 1, f.pos().getZ() + 8.5);
                level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, p.getX(), p.getY() + 1, p.getZ(), 60, 0.4, 1.5, 0.4, 0.2);
                p.teleport(new TeleportTransition(level, to, new Vec3(0, 0.6, 0), p.getYRot(), p.getXRot(), TeleportTransition.DO_NOTHING));
                level.playSound(null, BlockPos.containing(to), SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.PLAYERS, 2.0F, 1.0F);
                level.sendParticles(ParticleTypes.SPLASH, to.x, to.y + 0.5, to.z, 60, 0.5, 0.5, 0.5, 0.2);
            }
        }
    }

    // while the crab lives, nobody digs, builds or pearls their way out of its den
    private static boolean lockedIn(net.minecraft.world.entity.Entity who, Vec3 at) {
        if (!(who instanceof ServerPlayer p) || p.isCreative() || p.isSpectator() || !(p.level() instanceof ServerLevel level) || level.dimension() != Friendsville.KEY) return false;
        IslandData.Built f = IslandData.get(level.getServer()).where(IslandBuildings.Kind.FOUNTAIN);
        return f != null && inDenOrShaft(f.pos(), at) && !SandCrabDen.exitOpen(level, f.pos());
    }

    @SubscribeEvent
    public static void onBreak(net.neoforged.neoforge.event.level.block.BreakBlockEvent event) {
        if (lockedIn(event.getPlayer(), Vec3.atCenterOf(event.getPos()))) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onPlace(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() != null && lockedIn(event.getEntity(), Vec3.atCenterOf(event.getPos()))) {
            event.setCanceled(true);
            if (event.getEntity() instanceof ServerPlayer p) p.sendOverlayMessage(Component.literal("The sand swallows it. Beat the Sand Crab first!").withStyle(ChatFormatting.GOLD));
        }
    }

    @SubscribeEvent
    public static void onPearl(net.neoforged.neoforge.event.entity.EntityTeleportEvent.EnderPearl event) {
        if (lockedIn(event.getPlayer(), event.getPlayer().position())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onChorus(net.neoforged.neoforge.event.entity.EntityTeleportEvent.ItemConsumption event) {
        if (lockedIn(event.getEntity(), event.getEntity().position())) event.setCanceled(true);
    }
}
