package com.alexh.capitalism.friendsville;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// A building for Friendsville's island (Friendsville.md), drawn once facing NORTH: x across (east +), y up (0 = the
// floor, which sits where the ground's top block was), z into the building (south +), its door at z = 0. place()
// turns it to face any way and builds it, but NEVER replaces anything except the island's own natural blocks
// (natural(): air, water, sand and sandstone, beach plants, the palms): "hard" pieces (walls, roofs, anything above
// the floor) need every spot natural or nothing is built at all; "soft" pieces (floors, foundations, underground)
// just leave anything else where it is (so a floor crossing your path keeps the path).
public final class IslandPlan {

    final Map<BlockPos, BlockState> hard = new LinkedHashMap<>();
    final Map<BlockPos, BlockState> soft = new LinkedHashMap<>();
    final Map<BlockPos, String[]> signs = new HashMap<>();
    // named spots (where an NPC stands, a slot machine goes, the drain...), local
    final Map<String, List<BlockPos>> marks = new LinkedHashMap<>();
    // pillars: from a local spot straight down (this block) until something solid that isn't water
    final Map<BlockPos, BlockState> pillars = new LinkedHashMap<>();

    // ── drawing ──

    public IslandPlan set(int x, int y, int z, BlockState state) {
        BlockPos p = new BlockPos(x, y, z);
        this.soft.remove(p);
        this.hard.put(p, state);
        return this;
    }

    public IslandPlan set(int x, int y, int z, Block block) {
        return this.set(x, y, z, block.defaultBlockState());
    }

    public IslandPlan soft(int x, int y, int z, BlockState state) {
        BlockPos p = new BlockPos(x, y, z);
        if (!this.hard.containsKey(p)) this.soft.put(p, state);
        return this;
    }

    public IslandPlan box(int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++)
            for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++)
                for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) this.set(x, y, z, state);
        return this;
    }

    public IslandPlan box(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
        return this.box(x0, y0, z0, x1, y1, z1, block.defaultBlockState());
    }

    public IslandPlan softBox(int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++)
            for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++)
                for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) this.soft(x, y, z, state);
        return this;
    }

    // air everywhere in the box that nothing else is drawn on yet (call it first: later pieces draw over it)
    public IslandPlan clear(int x0, int y0, int z0, int x1, int y1, int z1) {
        return this.box(x0, y0, z0, x1, y1, z1, Blocks.AIR.defaultBlockState());
    }

    public IslandPlan mark(String name, int x, int y, int z) {
        this.marks.computeIfAbsent(name, k -> new ArrayList<>()).add(new BlockPos(x, y, z));
        return this;
    }

    public IslandPlan pillar(int x, int y, int z, BlockState state) {
        this.pillars.put(new BlockPos(x, y, z), state);
        return this;
    }

    // a sign (wall, standing or hanging: any sign state) with up to 4 lines on its front, waxed so nobody edits it
    public IslandPlan sign(int x, int y, int z, BlockState state, String... lines) {
        this.set(x, y, z, state);
        this.signs.put(new BlockPos(x, y, z), lines);
        return this;
    }

    // ── what may be built over ──

    // the island's own blocks: what generate() made (and air, water, beach plants): anything else is someone's
    public static boolean natural(BlockState s) {
        return s.isAir() || s.is(Blocks.WATER) || s.is(Blocks.BUBBLE_COLUMN) || s.is(Blocks.SAND) || s.is(Blocks.SANDSTONE)
            || s.is(Blocks.DEAD_BUSH) || s.is(Blocks.SHORT_GRASS) || s.is(Blocks.TALL_GRASS) || s.is(Blocks.SEAGRASS)
            || s.is(Blocks.TALL_SEAGRASS) || s.is(Blocks.KELP) || s.is(Blocks.KELP_PLANT) || s.is(Blocks.SEA_PICKLE)
            || s.is(Blocks.JUNGLE_LOG) || s.is(Blocks.JUNGLE_LEAVES) || s.is(Blocks.COCOA) || s.is(BlockTags.REPLACEABLE);
    }

    // underground: natural() and the stone below the sand
    public static boolean underground(BlockState s) {
        return natural(s) || s.is(Blocks.STONE) || s.is(Blocks.DIRT) || s.is(Blocks.GRAVEL);
    }

    // ── building it ──

    public static Rotation rotation(Direction facing) {
        return switch (facing) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    public static BlockPos world(BlockPos origin, Direction facing, BlockPos local) {
        return origin.offset(local.rotate(rotation(facing)));
    }

    // what place() did: the first spot in the way (null if built), and the marks in the world
    public record Result(@Nullable BlockPos blocked, Map<String, List<BlockPos>> marks) {
        public boolean built() {
            return this.blocked == null;
        }
    }

    // Builds it with its door's floor spot at `origin`, its door facing `facing` (the way out). All or nothing for
    // the hard pieces.
    public Result place(ServerLevel level, BlockPos origin, Direction facing) {
        Rotation rot = rotation(facing);
        for (BlockPos local : this.hard.keySet()) {
            BlockPos at = origin.offset(local.rotate(rot));
            if (!natural(level.getBlockState(at))) return new Result(at, Map.of());
        }
        List<BlockPos> placed = new ArrayList<>();
        // the floors first (and under them, sand down to the ground, so nothing floats)
        for (Map.Entry<BlockPos, BlockState> e : this.soft.entrySet()) {
            BlockPos at = origin.offset(e.getKey().rotate(rot));
            BlockState there = level.getBlockState(at);
            if (!underground(there)) continue;
            level.setBlock(at, e.getValue().rotate(rot), Block.UPDATE_CLIENTS);
            placed.add(at);
            if (e.getKey().getY() == 0 && !e.getValue().isAir() && !e.getValue().is(Blocks.WATER)) {
                BlockPos.MutableBlockPos below = at.mutable().move(Direction.DOWN);
                for (int i = 0; i < 12 && (level.getBlockState(below).isAir() || level.getBlockState(below).is(Blocks.WATER)); i++, below.move(Direction.DOWN)) {
                    level.setBlock(below, Blocks.SANDSTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        for (Map.Entry<BlockPos, BlockState> e : this.pillars.entrySet()) {
            BlockPos.MutableBlockPos at = origin.offset(e.getKey().rotate(rot)).mutable();
            for (int i = 0; i < 40 && natural(level.getBlockState(at)) && (i == 0 || !level.getBlockState(at).is(Blocks.SAND)); i++, at.move(Direction.DOWN)) {
                level.setBlock(at, e.getValue().rotate(rot), Block.UPDATE_CLIENTS);
            }
        }
        for (Map.Entry<BlockPos, BlockState> e : this.hard.entrySet()) {
            BlockPos at = origin.offset(e.getKey().rotate(rot));
            level.setBlock(at, e.getValue().rotate(rot), Block.UPDATE_CLIENTS);
            placed.add(at);
        }
        // then everything joins up (fences, panes, stairs), and water flows
        for (BlockPos at : placed) {
            BlockState s = level.getBlockState(at);
            BlockState shaped = Block.updateFromNeighbourShapes(s, level, at);
            if (shaped != s && !shaped.isAir()) level.setBlock(at, shaped, Block.UPDATE_CLIENTS);
            if (s.getFluidState().is(Fluids.WATER)) level.scheduleTick(at, Fluids.WATER, 4);
        }
        for (Map.Entry<BlockPos, String[]> e : this.signs.entrySet()) {
            BlockPos at = origin.offset(e.getKey().rotate(rot));
            if (level.getBlockEntity(at) instanceof SignBlockEntity sign) {
                Component[] lines = new Component[4];
                for (int i = 0; i < 4; i++) lines[i] = Component.literal(i < e.getValue().length ? e.getValue()[i] : "");
                List<Component> list = List.of(lines);
                sign.setText(new SignText(list, list, DyeColor.BLACK, false), SignTextSlot.FRONT);
                sign.setText(new SignText(list, list, DyeColor.BLACK, false), SignTextSlot.BACK);
                sign.setWaxed(true);
                sign.setChanged();
                level.sendBlockUpdated(at, s(level, at), s(level, at), Block.UPDATE_CLIENTS);
            }
        }
        Map<String, List<BlockPos>> marks = new LinkedHashMap<>();
        for (Map.Entry<String, List<BlockPos>> e : this.marks.entrySet()) {
            List<BlockPos> out = new ArrayList<>();
            for (BlockPos p : e.getValue()) out.add(origin.offset(p.rotate(rot)));
            marks.put(e.getKey(), out);
        }
        return new Result(null, marks);
    }


    // ── extra drawing ──

    // air in the box, but only where it's natural ground (dunes, plants): clears the land round a building without
    // ever touching what someone built there
    public IslandPlan softClear(int x0, int y0, int z0, int x1, int y1, int z1) {
        return this.softBox(x0, y0, z0, x1, y1, z1, Blocks.AIR.defaultBlockState());
    }

    // ── writing a sign that's already in the world (waxed, both sides) ──
    public static void writeSign(ServerLevel level, BlockPos at, String... text) {
        if (!(level.getBlockEntity(at) instanceof SignBlockEntity sign)) return;
        Component[] lines = new Component[4];
        for (int i = 0; i < 4; i++) lines[i] = Component.literal(i < text.length ? text[i] : "");
        List<Component> list = List.of(lines);
        sign.setText(new SignText(list, list, DyeColor.BLACK, false), SignTextSlot.FRONT);
        sign.setText(new SignText(list, list, DyeColor.BLACK, false), SignTextSlot.BACK);
        sign.setWaxed(true);
        sign.setChanged();
        level.sendBlockUpdated(at, level.getBlockState(at), level.getBlockState(at), Block.UPDATE_CLIENTS);
    }

    // ── taking it down again (IslandClear) ──

    // how much of it is still standing at `origin` facing `facing`: of every `step`-th hard piece, how many are there
    // (the same block, whatever its shape)
    public double standing(ServerLevel level, BlockPos origin, Direction facing, int step) {
        Rotation rot = rotation(facing);
        int n = 0, here = 0, i = 0;
        for (Map.Entry<BlockPos, BlockState> e : this.hard.entrySet()) {
            if (i++ % step != 0 || e.getValue().isAir()) continue;
            n++;
            if (level.getBlockState(origin.offset(e.getKey().rotate(rot))).is(e.getValue().getBlock())) here++;
        }
        return n == 0 ? 0 : here / (double) n;
    }

    // Takes down what's still exactly as it was built (the same block in the same spot; anything changed or added
    // since stays): above the floor it goes to air, the floor itself goes back to sand. No drops, nothing pops.
    // Returns how many blocks went.
    public int takeDown(ServerLevel level, BlockPos origin, Direction facing) {
        Rotation rot = rotation(facing);
        int n = 0;
        List<Map.Entry<BlockPos, BlockState>> all = new ArrayList<>(this.hard.entrySet());
        all.addAll(this.soft.entrySet());
        for (Map.Entry<BlockPos, BlockState> e : all) {
            BlockState was = e.getValue();
            if (was.isAir() || e.getKey().getY() < 0) continue;
            BlockPos at = origin.offset(e.getKey().rotate(rot));
            if (!level.getBlockState(at).is(was.getBlock())) continue;
            if (level.getBlockEntity(at) instanceof net.minecraft.world.Container box && !box.isEmpty()) continue;
            level.setBlock(at, (e.getKey().getY() == 0 ? Blocks.SAND : Blocks.AIR).defaultBlockState(),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            n++;
        }
        return n;
    }
    private static BlockState s(ServerLevel level, BlockPos at) {
        return level.getBlockState(at);
    }
}
