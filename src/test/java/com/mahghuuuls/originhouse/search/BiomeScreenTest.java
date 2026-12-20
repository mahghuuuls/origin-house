package com.mahghuuuls.originhouse.search;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import com.mahghuuuls.originhouse.placement.Footprint;
import com.mahghuuuls.originhouse.placement.HousePlacement.Result;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BiomeScreenTest {
    private final Footprint shape = new Footprint(-63, -10, 0, 2);

    @Test
    void allCornerChoicesAndOffsetsPreserveEligibleRectanglesAcrossPageSeams() {
        for (Rotation turn : Rotation.values()) {
            Footprint f = shape.rotate(turn);
            for (int left = -515; left <= -508; left++) {
                for (int edge : new int[] {0, 63}) {
                    int x = left + edge;
                    int z = -left + 63 - edge;
                    for (int corner = 0; corner < 4; corner++) {
                        int cx = corner % 2;
                        int cz = corner / 2;
                        BiomeScreen screen = new BiomeScreen(shape, 63, (a, b, size) -> {
                            int[] cells = new int[size * size];
                            for (int i = x + f.minX; i <= x + f.maxX; i++) {
                                for (int j = z + f.minZ; j <= z + f.maxZ; j++) {
                                    int col = Math.floorDiv(i - 2, 4) + cx - a;
                                    int row = Math.floorDiv(j - 2, 4) + cz - b;
                                    if (row >= 0 && row < size && col >= 0 && col < size) {
                                        cells[row * size + col] = 1 + (i & 1);
                                    }
                                }
                            }
                            return cells;
                        }, new boolean[] {false, true, true});
                        assertTrue(screen.possible(left, -left));
                        assertTrue(screen.consistent(x, z));
                        assertFalse(screen.possible(left + 512, -left));
                        assertFalse(screen.consistent(left + 512, -left));
                    }
                }
            }
        }
    }

    @Test
    void onlyTurnAtInclusiveRimMatchesDetailedReferenceAndDetectsInvertedMask() {
        List<String> detailed = search(false, false, false);
        assertEquals(java.util.Collections.singletonList("CLOCKWISE_90"), detailed);
        assertEquals(detailed, search(true, false, false));
        assertNotEquals(detailed, search(true, true, false));
        assertTrue(search(true, false, true).isEmpty());
    }

    private List<String> search(boolean fast, boolean invert, boolean badCorner) {
        BlockPos origin = new BlockPos(-1537, 64, -509);
        int x = origin.getX() + 2048;
        int z = origin.getZ();
        AtomicInteger reads = new AtomicInteger();
        List<String> seen = new ArrayList<>();
        BiomeScreen mask = new BiomeScreen(shape, 63, (a, b, side) -> {
            int[] cells = new int[side * side];
            for (int i = 0; i < cells.length; i++) {
                int dx = 4 * (a + i % side) - x;
                int dz = 4 * (b + i / side) - z;
                if (dx >= -8 && dx <= 16 && dz >= -69 && dz <= 6) cells[i] = 1;
            }
            return cells;
        }, new boolean[] {false, true});
        new SiteSearch(2048, 8, 0, shape).run(origin, (a,b) -> true, new SiteSearch.Tiles() {
            public boolean reliable() { return fast; }
            public boolean possible(int a, int b) { return invert != mask.possible(a, b); }
            public SiteSearch.Grid sample(int a, int b, int size) {
                reads.incrementAndGet();
                if (fast) return new BiomeGrid(a, b, size, i -> allowed(a + i % size, b + i / size));
                return (mx, mz, f) -> {
                    for (int i = mx + f.minX; i <= mx + f.maxX; i++) {
                        for (int j = mz + f.minZ; j <= mz + f.maxZ; j++) {
                            if (!allowed(i, j)) return false;
                        }
                    }
                    return true;
                };
            }
            boolean allowed(int i, int j) {
                return i >= x - 2 && i <= x + 10 && j >= z - 63 && j <= z
                        && !(badCorner && i == x + 10 && j == z);
            }
        }, (pos, turn) -> {
            assertEquals(origin.east(2048), pos);
            seen.add(turn.name());
            return Result.rejection("test");
        });
        if (fast && !invert) assertTrue(reads.get() < 300);
        else assertTrue(reads.get() > 3000);
        return seen;
    }

    @Test
    void lostTrustRestoresExcludedMarkersWithoutRepeatingCharges() {
        AtomicInteger probes = new AtomicInteger();
        AtomicInteger calls = new AtomicInteger();
        Result result = new SiteSearch(640, 2, 0, shape).run(BlockPos.ORIGIN, (x,z) -> true, new SiteSearch.Tiles() {
            public boolean reliable() { return true; }
            public boolean possible(int a, int b) {
                if (a == 544 && b == -32) {
                    probes.incrementAndGet();
                    throw new IllegalArgumentException("unsupported ID");
                }
                return false;
            }
            public SiteSearch.Grid sample(int a, int b, int size) {
                return (x, z, f) -> z == 0 && (x == 0 || x == 1 || x == -576);
            }
        }, (pos, turn) -> {
            assertEquals(calls.getAndIncrement() < 4 ? 0 : -576, pos.getX());
            return Result.rejection("terrain");
        });
        assertEquals(1, probes.get());
        assertEquals(8, calls.get());
        assertTrue(result.failure.contains("Exhausted"));
    }

    @Test
    void changingReliabilityDuringExactReadRevisitsSkippedPatch() {
        Result expected = new Result("found");
        assertSame(expected, new SiteSearch(640, 1, 0, shape).run(BlockPos.ORIGIN, (x,z) -> true, new SiteSearch.Tiles() {
            private boolean stable = true;
            public boolean reliable() { return stable; }
            public boolean possible(int a, int b) { return a == 544 && b == -32; }
            public SiteSearch.Grid sample(int a, int b, int size) {
                if (a == 544 - 63 && b == -32 - 63) stable = false;
                return (x, z, f) -> x == -576 && z == 0;
            }
        }, (pos, turn) -> expected));
    }

    @Test
    void smallCircleMatchesIndependentEnumerationInOrder() {
        List<String> reference = new ArrayList<>();
        List<String> actual = new ArrayList<>();
        for (int distance = 0; distance <= 4; distance++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    if (x * x + z * z != distance) continue;
                    for (Rotation turn : Rotation.values()) {
                        if ((turn == Rotation.NONE && x == 2) || (turn == Rotation.CLOCKWISE_90 && z == 2)) continue;
                        reference.add(x + "," + z + turn);
                    }
                }
            }
        }
        new SiteSearch(2, 32, 0, new Footprint(0, 0, 1, 0)).run(BlockPos.ORIGIN, (x,z) -> true,
                (a,b,size) -> new BiomeGrid(a, b, size, i -> a + i % size < 3 && b + i / size < 3),
                (pos, turn) -> {
                    actual.add(pos.getX() + "," + pos.getZ() + turn);
                    return Result.rejection("terrain");
                });
        assertEquals(reference, actual);
    }

    @Test
    void unavailableExactDataIsTerminal() {
        Result result = new SiteSearch(512, 8, 0, shape).run(BlockPos.ORIGIN, (x,z) -> true,
                (a,b,size) -> { throw new IllegalStateException(); }, (p,t) -> fail());
        assertTrue(result.failure.contains("exact biome data unavailable"));
        for (int id : new int[] {-1, 256}) {
            BiomeScreen screen = new BiomeScreen(shape, 63, (a,b,size) -> new int[] {id}, new boolean[256]);
            assertThrows(IllegalArgumentException.class, () -> screen.possible(0, 0));
        }
    }
}
