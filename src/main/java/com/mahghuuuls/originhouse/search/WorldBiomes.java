package com.mahghuuuls.originhouse.search;

import com.mahghuuuls.originhouse.config.HouseSettings;
import com.mahghuuuls.originhouse.placement.Footprint;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.biome.BiomeProviderSingle;
import net.minecraft.world.gen.layer.GenLayer;
import net.minecraft.world.gen.layer.GenLayerRiverMix;
import net.minecraft.world.gen.layer.GenLayerVoronoiZoom;
import net.minecraft.world.gen.layer.IntCache;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;

/** World-scoped adapter. Forge may replace either layer even on an ordinary BiomeProvider. */
final class WorldBiomes implements SiteSearch.Tiles {
    private final BiomeProvider provider;
    private final HouseSettings settings;
    private final Boolean uniform;
    private BiomeScreen screen;

    WorldBiomes(BiomeProvider provider, HouseSettings settings, Footprint shape, int margin) {
        this.provider = provider;
        this.settings = settings;
        if (settings.whitelist.isEmpty() && settings.blacklist.isEmpty()) {
            uniform = true;
        } else if (provider.getClass() == BiomeProviderSingle.class) {
            uniform = allows(provider.getFixedBiome());
        } else {
            uniform = null;
        }
        screen = uniform == null ? inspect(shape, margin) : null;
    }

    private boolean allows(Biome biome) {
        if (biome == null || biome.getRegistryName() == null) throw new IllegalStateException("Missing biome");
        return settings.allows(biome.getRegistryName());
    }

    private BiomeScreen inspect(Footprint shape, int margin) {
        if (provider.getClass() != BiomeProvider.class) return null;
        try {
            GenLayer coarse = ObfuscationReflectionHelper.getPrivateValue(BiomeProvider.class, provider, "field_76944_d");
            GenLayer index = ObfuscationReflectionHelper.getPrivateValue(BiomeProvider.class, provider, "field_76945_e");
            if (index.getClass() != GenLayerVoronoiZoom.class || coarse.getClass() != GenLayerRiverMix.class
                    || ObfuscationReflectionHelper.getPrivateValue(GenLayer.class, index, "field_75909_a") != coarse) {
                return null;
            }
            boolean[] allowed = new boolean[256];
            boolean[] known = new boolean[256];
            for (int id = 0; id < allowed.length; id++) {
                Biome biome = Biome.getBiomeForId(id);
                known[id] = biome != null && Biome.getIdForBiome(biome) == id;
                allowed[id] = known[id] && allows(biome);
            }
            return new BiomeScreen(shape, margin, (x, z, side) -> {
                IntCache.resetIntCache();
                int[] ids = coarse.getInts(x, z, side, side);
                for (int i = 0; i < side * side; i++) {
                    if (ids[i] < 0 || ids[i] >= known.length || !known[ids[i]]) {
                        throw new IllegalArgumentException("Unsupported biome ID " + ids[i]);
                    }
                }
                return ids;
            }, allowed);
        } catch (RuntimeException | LinkageError unavailable) {
            return null;
        }
    }

    @Override
    public boolean reliable() {
        return uniform != null || screen != null;
    }

    @Override
    public boolean possible(int left, int top) {
        return uniform != null ? uniform : screen == null || screen.possible(left, top);
    }

    @Override
    public SiteSearch.Grid sample(int x, int z, int size) {
        if (uniform != null) return (a, b, f) -> uniform;
        // Leave enough room for the index layer's unaligned array copy at the end of each row.
        int side = (size + 3) & ~3;
        Biome[] map = provider.getBiomes(null, x, z, side, side, false);
        return new BiomeGrid(x, z, side, i -> {
            boolean accepted = allows(map[i]);
            if (accepted && screen != null && !screen.consistent(x + i % side, z + i / side)) {
                screen = null;
            }
            return accepted;
        });
    }
}
