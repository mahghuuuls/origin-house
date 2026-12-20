package com.mahghuuuls.originhouse.search;

import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.Map;

import com.mahghuuuls.originhouse.placement.Footprint;

/** Negative-only screening. A possible rectangle still needs the full block grid. */
final class BiomeScreen {
    interface Layer {
        int[] read(int x, int z, int side);
    }

    private static final int PAGE = 512;
    private BitSet current;
    private int currentX;
    private int currentZ;
    private final int pad;
    private final int stride;
    private final int width;
    private final int depth;
    private final Layer layer;
    private final boolean[] allowed;
    private final Map<Long, BitSet> pages = new LinkedHashMap<Long, BitSet>(128, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, BitSet> eldest) {
            return size() > 512;
        }
    };

    BiomeScreen(Footprint shape, int margin, Layer layer, boolean[] allowed) {
        this.layer = layer;
        this.allowed = allowed;
        // Cover all rotations, including a marker on an edge and a patch straddling a page.
        pad = (margin + 3) / 4 + 1;
        stride = (PAGE + SiteSearch.SIDE) / 4 + 2 * pad + 2;
        width = (shape.maxX - shape.minX + 4) / 4;
        depth = (shape.maxZ - shape.minZ + 4) / 4;
    }

    boolean possible(int left, int top) {
        int pageX = Math.floorDiv(left, PAGE);
        int pageZ = Math.floorDiv(top, PAGE);
        long key = ((long) pageX << 32) ^ (pageZ & 0xffffffffL);
        int x = pageX * (PAGE / 4) - pad;
        int z = pageZ * (PAGE / 4) - pad;
        BitSet cells = pages.get(key);
        if (cells == null) {
            cells = read(x, z);
            pages.put(key, cells);
        }
        current = cells;
        currentX = x;
        currentZ = z;
        // GenLayerVoronoiZoom subtracts two before dividing, including at negative coordinates.
        int col = ((left - 2) >> 2) - x;
        int row = ((top - 2) >> 2) - z;
        int start = col - pad + 1 + (row - pad + 1) * stride;
        int span = SiteSearch.SIDE / 4 + pad;
        return rectangle(cells, start, span, width, depth)
                || (width != depth && rectangle(cells, start, span, depth, width));
    }

    // A passing block in an excluded cell disproves the coarse view.
    boolean consistent(int x, int z) {
        if (current == null) return true;
        int col = ((x - 2) >> 2) - currentX;
        int row = ((z - 2) >> 2) - currentZ;
        return col < 0 || row < 0 || col >= stride - 1 || row >= stride - 1 || current.get(row * stride + col);
    }

    private BitSet read(int x, int z) {
        int[] ids = layer.read(x, z, stride);
        BitSet cells = new BitSet(stride * stride);
        for (int i = 0; i < stride * stride; i++) {
            int id = ids[i];
            // The zoom masks some corners to eight bits. Never discard a patch on ambiguous IDs.
            if (id < 0 || id >= allowed.length) {
                throw new IllegalArgumentException("Unsupported biome ID " + id);
            }
            if (allowed[id]) {
                cells.set(i);
                if (i % stride != 0) cells.set(i - 1);
                if (i >= stride) {
                    cells.set(i - stride);
                    if (i % stride != 0) cells.set(i - stride - 1);
                }
            }
        }
        return cells;
    }

    private boolean rectangle(BitSet cells, int start, int span, int w, int h) {
        for (int row = start; row < start + span * stride; row += stride) {
            for (int i = cells.nextSetBit(row); i >= 0 && i < row + span; i = cells.nextSetBit(i + 1)) {
                int j = 0;
                while (j < h && cells.nextClearBit(i + j * stride) >= i + j * stride + w) j++;
                if (j == h) return true;
            }
        }
        return false;
    }
}
