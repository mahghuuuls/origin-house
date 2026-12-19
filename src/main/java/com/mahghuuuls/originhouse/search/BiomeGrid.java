package com.mahghuuuls.originhouse.search;

import java.util.function.IntPredicate;

import com.mahghuuuls.originhouse.placement.Footprint;

/** A summed-area table makes each rectangular biome check independent of house area. */
final class BiomeGrid implements SiteSearch.Grid {
    private final int x;
    private final int z;
    private final int stride;
    private final int[] denied;

    BiomeGrid(int x, int z, int size, IntPredicate eligible) {
        this.x = x;
        this.z = z;
        stride = size + 1;
        denied = new int[stride * stride];
        for (int row = 0; row < size; row++) {
            int count = 0;
            for (int col = 0; col < size; col++) {
                if (!eligible.test(row * size + col)) {
                    count++;
                }
                int index = (row + 1) * stride + col + 1;
                denied[index] = denied[index - stride] + count;
            }
        }
    }

    @Override
    public boolean accepts(int markerX, int markerZ, Footprint footprint) {
        int left = markerX - x + footprint.minX;
        int right = markerX - x + footprint.maxX + 1;
        int top = (markerZ - z + footprint.minZ) * stride;
        int bottom = (markerZ - z + footprint.maxZ + 1) * stride;
        return denied[bottom + right] - denied[bottom + left] == denied[top + right] - denied[top + left];
    }
}