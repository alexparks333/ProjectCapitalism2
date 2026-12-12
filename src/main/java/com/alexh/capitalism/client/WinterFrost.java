package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.mojang.math.OctahedralGroup;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SnowyBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

// Winter frost (Calendar.md): in Winter, grass blocks and every kind of leaves get a see-through layer of snow drawn
// over them (textures and models by tools/make_frost.ps1, in textures/ and models/block/frost): grass keeps its green
// with snow on top and a snowy lip down its sides, leaves get frosted tips. Client only, nothing changes in the world.
// It's not one repeating tile:
//  - drifts: how deep the snow is on a block follows smooth noise across the land (patches of light dusting next to
//    deep white drifts), with more snow higher up;
//  - each depth has two drawings, and each block's is turned one of four ways, picked by its position;
//  - the tops twinkle (animated textures: a few snow pixels glint).
// Grass that already has vanilla snow on it is left alone. The world is redrawn when the season turns (WinterWeather).
@EventBusSubscriber(modid = Capitalism.MODID, value = Dist.CLIENT)
public final class WinterFrost {

    private static final OctahedralGroup[] TURNS = {OctahedralGroup.IDENTITY, OctahedralGroup.BLOCK_ROT_Y_90,
            OctahedralGroup.BLOCK_ROT_Y_180, OctahedralGroup.BLOCK_ROT_Y_270};
    private static final int VARIANTS = 2;
    // [depth][variant * TURNS + turn]: grass has 4 depths (dusting, patchy, mostly, deep), leaves 3
    private static final StandaloneModelKey<BlockStateModelPart>[][] GRASS = keys("grass", 4);
    private static final StandaloneModelKey<BlockStateModelPart>[][] LEAVES = keys("leaves", 3);

    private WinterFrost() {
    }

    @SuppressWarnings("unchecked")
    private static StandaloneModelKey<BlockStateModelPart>[][] keys(String name, int depths) {
        StandaloneModelKey<BlockStateModelPart>[][] keys = new StandaloneModelKey[depths][VARIANTS * TURNS.length];
        for (int d = 0; d < depths; d++) {
            for (int i = 0; i < VARIANTS * TURNS.length; i++) {
                String id = Capitalism.MODID + ":frost/" + name + "/" + d + "/" + i;
                keys[d][i] = new StandaloneModelKey<>(() -> id);
            }
        }
        return keys;
    }

    @SubscribeEvent
    public static void onRegisterModels(ModelEvent.RegisterStandalone event) {
        register(event, GRASS, "grass");
        register(event, LEAVES, "leaves");
    }

    private static void register(ModelEvent.RegisterStandalone event, StandaloneModelKey<BlockStateModelPart>[][] keys, String name) {
        for (int d = 0; d < keys.length; d++) {
            for (int v = 0; v < VARIANTS; v++) {
                Identifier model = Identifier.fromNamespaceAndPath(Capitalism.MODID, "block/frost/" + name + "_" + d + "_" + v);
                for (int t = 0; t < TURNS.length; t++) {
                    event.register(keys[d][v * TURNS.length + t], SimpleUnbakedStandaloneModel.simpleModelWrapper(model, BlockModelRotation.get(TURNS[t])));
                }
            }
        }
    }

    // wrap the grass block's and every leaves block's models (vanilla's and other mods')
    @SubscribeEvent
    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        event.getBakingResult().blockStateModels().replaceAll((state, model) -> {
            if (state.is(Blocks.GRASS_BLOCK)) return new Frosted(model, GRASS);
            if (state.getBlock() instanceof LeavesBlock) return new Frosted(model, LEAVES);
            return model;
        });
    }

    // how much snow lies here, 0..1: two layers of smooth noise (drifts about 12 blocks across, and smaller patches),
    // plus a little more the higher up it is
    static double drift(int x, int y, int z) {
        double n = 0.7 * noise(x / 12.0, z / 12.0, 0) + 0.3 * noise(x / 4.0, z / 4.0, 1);
        // spread out from the middle (mixed noise bunches up there), so light patches and deep drifts both show
        n = 0.5 + (n - 0.5) * 1.8;
        return Math.clamp(n + (y - 70) / 120.0, 0.0, 1.0);
    }

    // smooth value noise, 0..1
    private static double noise(double x, double z, int layer) {
        int x0 = (int) Math.floor(x), z0 = (int) Math.floor(z);
        double fx = x - x0, fz = z - z0;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        double a = lattice(x0, z0, layer), b = lattice(x0 + 1, z0, layer);
        double c = lattice(x0, z0 + 1, layer), d = lattice(x0 + 1, z0 + 1, layer);
        return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fz;
    }

    private static double lattice(int x, int z, int layer) {
        return (hash(x, z, layer) >>> 11) / (double) (1L << 53);
    }

    private static long hash(int x, int y, int z) {
        long h = x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        return h ^ (h >>> 29);
    }

    private static final class Frosted extends DelegateBlockStateModel {
        private final StandaloneModelKey<BlockStateModelPart>[][] frost;

        Frosted(BlockStateModel delegate, StandaloneModelKey<BlockStateModelPart>[][] frost) {
            super(delegate);
            this.frost = frost;
        }

        @Override
        public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
            super.collectParts(level, pos, state, random, parts);
            if (!WinterWeather.winter()) return;
            if (state.hasProperty(SnowyBlock.SNOWY) && state.getValue(SnowyBlock.SNOWY)) return;
            int depth = Math.min(this.frost.length - 1, (int) (drift(pos.getX(), pos.getY(), pos.getZ()) * this.frost.length));
            StandaloneModelKey<BlockStateModelPart>[] looks = this.frost[depth];
            int pick = (int) Math.floorMod(hash(pos.getX(), pos.getY(), pos.getZ()) >>> 7, (long) looks.length);
            BlockStateModelPart part = Minecraft.getInstance().getModelManager().getStandaloneModel(looks[pick]);
            if (part != null) parts.add(part);
        }
    }
}
