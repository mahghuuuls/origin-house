package com.mahghuuuls.originhouse.search;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import com.mahghuuuls.originhouse.placement.Footprint;
import com.mahghuuuls.originhouse.placement.HousePlacement.Result;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DistantSearchTest {
    private static final BlockPos ZERO = BlockPos.ORIGIN;
    private static final Footprint POINT = new Footprint(0, 0, 0, 0);
    private static final SiteSearch.Border TWO = SiteSearch.rectangle(4096, 0, 4161, 1);

    @Test
    void maximumRimAndPartialBorderUseTheMarkerOnly() {
        assertTrue(SiteSearch.inside(6000, 8000, 10000));
        assertFalse(SiteSearch.inside(6001, 8000, 10000));
        assertFalse(SiteSearch.inside(Integer.MIN_VALUE, 0, 10000));
        BlockPos origin = new BlockPos(-20000000, 72, -20000000);
        BlockPos target = origin.add(-6000, 0, -8000);
        Result stop = new Result("terminal");
        Result result = new SiteSearch(10000, 8, 0, new Footprint(-4, -1, 5, 3)).run(origin,
                SiteSearch.rectangle(target.getX() - 2, target.getZ(), target.getX() + .5, target.getZ() + 1),
                (a,b,size) -> (x,z,f) -> true, (p,t) -> {
                    assertEquals(target, p);
                    return stop;
                });
        assertSame(stop, result);
        assertEquals("terminal", result.describeFailure(result.failure));
    }

    @Test
    void outerSampleIsStableBoundedAndHasNoDuplicateRegion() {
        PatchOrder order = new PatchOrder(10000);
        PatchOrder.Sample sample = order.sample(123, p -> true);
        assertEquals(1600, sample.patches.size());
        assertEquals(313 * 313, sample.patches.size() + sample.omitted);
        assertEquals(sample.patches, order.sample(123, p -> true).patches);
        assertNotEquals(sample.patches, order.sample(124, p -> true).patches);
        Set<BlockPos> keys = new HashSet<>();
        for (BlockPos p : sample.patches) {
            assertTrue(keys.add(new BlockPos(p.getX() >> 9, 0, p.getZ() >> 9)));
        }
    }

    @Test
    void oneOmittedIslandAndOneSampledIslandGiveDifferentAnswers() {
        AtomicInteger chosen = new AtomicInteger();
        AtomicInteger count = new AtomicInteger();
        SiteSearch.Tiles probe = (a,b,size) -> {
            count.incrementAndGet();
            chosen.set(a + 32);
            return (x,z,f) -> false;
        };
        Result miss = new SiteSearch(10000, 8, 0, POINT).run(ZERO, TWO, probe, (p,t) -> fail());
        assertEquals(1, count.get());
        assertTrue(chosen.get() == 4096 || chosen.get() == 4160);
        assertGaps(miss);
        assertFalse(miss.failure.contains("No eligible biome footprint"));
        int other = 4096 + 4160 - chosen.get();
        Result hidden = new SiteSearch(10000, 8, 0, POINT).run(ZERO, TWO,
                (a,b,size) -> (x,z,f) -> x == other, (p,t) -> fail());
        assertGaps(hidden);
        Result found = new Result("SUSPENDED");
        Result hit = new SiteSearch(10000, 8, 0, POINT).run(ZERO, TWO,
                (a,b,size) -> (x,z,f) -> x == chosen.get(), (p,t) -> found);
        assertGaps(hit);
        assertEquals("SUSPENDED", hit.failure);
        assertTrue(hit.describeFailure("unsafe spawn marker").contains("unsafe spawn marker"));

        SiteSearch.Tiles reliable = new SiteSearch.Tiles() {
            public boolean reliable() { return true; }
            public SiteSearch.Grid sample(int a, int b, int size) { return (x,z,f) -> x == other; }
        };
        assertSame(found, new SiteSearch(10000, 8, 0, POINT).run(ZERO, TWO, reliable, (p,t) -> found));
    }

    @Test
    void detailedOuterPatchIsNotReportedAsOmittedAfterTrustLoss() {
        for (long seed : new long[] {0, 1}) {
            AtomicInteger reads = new AtomicInteger();
            SiteSearch.Tiles data = new SiteSearch.Tiles() {
                public boolean reliable() { return true; }
                public boolean possible(int a, int b) {
                    if (a == 4128) throw new IllegalStateException();
                    return true;
                }
                public SiteSearch.Grid sample(int a, int b, int size) {
                    reads.incrementAndGet();
                    return (x,z,f) -> false;
                }
            };
            Result miss = new SiteSearch(10000, 8, 0, POINT).run(ZERO, TWO, data, (p,t) -> fail(), seed);
            assertEquals(2, reads.get());
            assertTrue(miss.describeFailure(miss.failure).startsWith("No eligible biome footprint"));
        }
    }

    @Test
    void deferredOuterPatchStillHasUncheckedMarkersAfterTrustLoss() {
        SiteSearch.Tiles data = new SiteSearch.Tiles() {
            public boolean reliable() { return true; }
            public boolean possible(int a, int b) {
                if (a == 4128) throw new IllegalStateException();
                return true;
            }
            public SiteSearch.Grid sample(int a, int b, int size) { return (x,z,f) -> x == 4096; }
        };
        Result miss = new SiteSearch(10000, 8, 0, POINT).run(ZERO, TWO, data, (p,t) -> Result.rejection("liquid"), 1);
        assertGaps(miss);
        assertTrue(miss.failure.contains("liquid"));
    }

    @Test
    void deniedCornersOnSampledPatchCostNoTerrain() {
        SiteSearch.Border twoMarkers = (x,z) -> (x == 4096 || x == 4160) && z == 0;
        Result result = new SiteSearch(4200, 8, 0, new Footprint(-1, -1, 1, 1)).run(ZERO, twoMarkers,
                (a,b,size) -> new BiomeGrid(a, b, size, i -> b + i / size != 1
                        || (a + i % size != 4097 && a + i % size != 4161)), (p,t) -> fail());
        assertTrue(result.describeFailure(result.failure).contains("skipped 1 distant"));
    }

    @Test
    void exactReadErrorsDescribeOnlyFinishedCoverage() {
        SiteSearch.Tiles failed = (a,b,size) -> { throw new IllegalStateException(); };
        Result inner = new SiteSearch(10000, 8, 0, POINT).run(ZERO, (x,z) -> true, failed, (p,t) -> fail());
        assertFalse(inner.describeFailure(inner.failure).contains("Fully searched"));
        Result outer = new SiteSearch(10000, 8, 0, POINT).run(ZERO, TWO, failed, (p,t) -> fail());
        assertGaps(outer);
        assertTrue(outer.failure.contains("unavailable"));
    }

    @Test
    void boundaryPatchSplitsAndBothPassesFinishBeforeOuterRequest() {
        for (int limit : new int[] {1, 8, 32}) {
            AtomicInteger calls = new AtomicInteger();
            Set<BlockPos> sites = new HashSet<>();
            Result result = new SiteSearch(10000, limit, 0, POINT).run(ZERO,
                    SiteSearch.rectangle(2017, 0, 2050, 1),
                    (a,b,size) -> (x,z,f) -> x > 2049 - limit, (p,t) -> {
                        int n = calls.getAndIncrement();
                        if (t == Rotation.NONE) assertTrue(sites.add(p));
                        assertEquals(n / 4 == limit - 1, p.getX() == 2049);
                        return Result.rejection("liquid");
                    });
            assertEquals(4 * limit, calls.get());
            assertEquals(limit, sites.size());
            assertTrue(result.failure.contains("Exhausted siteLimit " + limit));
            assertFalse(result.describeFailure(result.failure).contains("Incomplete"));
        }
    }

    @Test
    void ordinaryTerrainRefusalSurvivesPartialCoverage() {
        Result result = new SiteSearch(10000, 8, 0, POINT).run(ZERO, TWO,
                (a,b,size) -> (x,z,f) -> x % 64 == 0, (p,t) -> Result.rejection("liquid"));
        assertGaps(result);
        assertTrue(result.failure.contains("Unsuitable terrain at all 1"));
        assertTrue(result.failure.contains("liquid"));
    }

    @Test
    void lastOuterSiteSharesBudgetAndReportsGapsWithRefusal() {
        AtomicInteger calls = new AtomicInteger();
        Result result = new SiteSearch(10000, 8, 0, POINT).run(ZERO,
                SiteSearch.rectangle(2042, 0, 4161, 1),
                (a,b,size) -> (x,z,f) -> true, (p,t) -> {
                    assertEquals(calls.getAndIncrement() >= 28, p.getX() > 2048);
                    return Result.rejection("liquid");
                });
        assertEquals(32, calls.get());
        assertGaps(result);
        assertTrue(result.failure.contains("siteLimit 8"));
        assertTrue(result.failure.contains("liquid"));
    }

    @Test
    void lateLossOfTrustRestoresUniqueInnerRimBeforeSampling() {
        AtomicInteger attempts = new AtomicInteger();
        SiteSearch.Tiles layers = new SiteSearch.Tiles() {
            public boolean reliable() { return true; }
            public boolean possible(int a, int b) {
                if (a > 3000) throw new IllegalStateException();
                return false;
            }
            public SiteSearch.Grid sample(int a, int b, int size) { return (x,z,f) -> x >= 2048; }
        };
        Result stop = new Result("stop");
        assertSame(stop, new SiteSearch(10000, 8, 0, POINT).run(ZERO,
                SiteSearch.rectangle(0, 0, 10001, 1), layers, (p,t) -> {
                    assertEquals(2048, p.getX());
                    attempts.incrementAndGet();
                    return stop;
                }));
        assertEquals(1, attempts.get());
    }

    private static void assertGaps(Result result) {
        String message = result.describeFailure(result.failure);
        assertTrue(message.contains("Incomplete biome coverage"));
        assertTrue(message.contains("2048"));
        assertTrue(message.contains("10000"));
    }
}
