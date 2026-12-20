package com.mahghuuuls.originhouse.search;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.PriorityQueue;
import java.util.function.Predicate;

import net.minecraft.util.math.BlockPos;

/** Offsets from original spawn. Merge one outward sequence per X, keeping only its next patch. */
final class PatchOrder implements Iterable<BlockPos> {
    private static final int STEP = SiteSearch.SIDE;
    private static final int REGION = STEP * 8;
    private static final Comparator<BlockPos> NEAREST = Comparator
            .comparingDouble((BlockPos p) -> p.distanceSq(BlockPos.ORIGIN))
            .thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ);
    private final int extent;

    PatchOrder(int radius) {
        extent = (radius + STEP / 2) / STEP * STEP;
    }

    int index(BlockPos patch) {
        int width = 2 * extent / STEP + 1;
        return (patch.getX() + extent) / STEP * width + (patch.getZ() + extent) / STEP;
    }

    @Override
    public Iterator<BlockPos> iterator() {
        PriorityQueue<BlockPos> queue = new PriorityQueue<>(NEAREST);
        for (int x = -extent; x <= extent; x += STEP) queue.add(new BlockPos(x, 0, 0));
        return new Iterator<BlockPos>() {
            public boolean hasNext() { return !queue.isEmpty(); }

            public BlockPos next() {
                if (queue.isEmpty()) throw new NoSuchElementException();
                BlockPos p = queue.remove();
                int z = p.getZ();
                int next = z < 0 ? -z : -z - STEP;
                if (Math.abs(next) <= extent) queue.add(new BlockPos(p.getX(), 0, next));
                return p;
            }
        };
    }

    static final class Sample {
        final List<BlockPos> patches;
        final int omitted;

        Sample(List<BlockPos> patches, int omitted) {
            this.patches = patches;
            this.omitted = omitted;
        }
    }

    Sample sample(long seed, Predicate<BlockPos> intersects) {
        Map<BlockPos, BlockPos> regions = new HashMap<>();
        int eligible = 0;
        for (BlockPos p : this) {
            if (!intersects.test(p)) continue;
            eligible++;
            BlockPos key = new BlockPos(Math.floorDiv(p.getX(), REGION), 0, Math.floorDiv(p.getZ(), REGION));
            BlockPos best = regions.get(key);
            if (best == null || priority(p, seed) < priority(best, seed)) regions.put(key, p);
        }
        List<BlockPos> selected = new ArrayList<>(regions.values());
        selected.sort(NEAREST);
        return new Sample(selected, eligible - selected.size());
    }

    // SplitMix64 finalizer. Hash origin-relative coordinates without touching the world's random state.
    private static long priority(BlockPos p, long seed) {
        long value = seed ^ ((long) p.getX() << 32) ^ (p.getZ() & 0xffffffffL);
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }
}
