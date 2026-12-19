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

class SiteSearchTest {
    private final BlockPos origin = new BlockPos(-234, 65, -177);
    private final Footprint point = new Footprint(0, 0, 0, 0);

    @Test
    void boundaryAndBiomeOnlyRejections() {
        assertTrue(SiteSearch.inside(512, 0, 512));
        assertFalse(SiteSearch.inside(513, 0, 512));
        assertFalse(SiteSearch.inside(-512, 1, 512));
        Result stop = new Result("stop");
        assertSame(stop, new SiteSearch(512, 1, 0, point).run(origin, (x,z) -> true,
                (x,z,size) -> (a,b,f) -> a == origin.getX() + 512 && b == origin.getZ(), (pos,turn) -> {
                    assertEquals(origin.east(512), pos);
                    return stop;
                }));
        Result absent = new SiteSearch(512, 32, 0, point).run(origin, (x,z) -> true,
                (x,z,size) -> (a,b,f) -> a == origin.getX() + 513, (pos,turn) -> fail());
        assertTrue(absent.failure.contains("No eligible"));
    }

    @Test
    void excludesDisallowedBorderColumnsBeforeChargingTerrain() {
        Result stop = new Result("stop");
        assertSame(stop, new SiteSearch(1, 1, 0, point).run(origin, (x,z) -> x > origin.getX(),
                (x,z,size) -> (a,b,f) -> true, (pos,turn) -> {
                    assertEquals(origin.east(), pos);
                    return stop;
                }));
    }

    @Test
    void eighthSiteGetsAllTurnsAndNoNinthSite() {
        Set<BlockPos> sites = new HashSet<>();
        AtomicInteger calls = new AtomicInteger();
        Result result = new SiteSearch(512, 8, 1, point).run(origin, (x,z) -> true,
                (x,z,size) -> (a,b,f) -> true, (pos,turn) -> {
                    int index = calls.getAndIncrement() % 4;
                    assertEquals(Rotation.values()[(index + 1) % 4], turn);
                    if (index == 0) {
                        assertTrue(sites.add(pos));
                    }
                    return Result.rejection("terrain");
                });
        assertTrue(result.failure.contains("Exhausted"));
        assertEquals(8, sites.size());
        assertEquals(32, calls.get());
        assertTrue(sites.contains(origin));
        assertTrue(sites.contains(origin.north(64)));
    }

    @Test
    void returnsToPreviouslyVisitedPatchWithoutDuplicatingSites() {
        Set<BlockPos> sites = new HashSet<>();
        Result result = new SiteSearch(1, 32, 0, point).run(origin, (x,z) -> true,
                (x,z,size) -> (a,b,f) -> true, (pos,turn) -> {
                    if (turn == Rotation.NONE) {
                        assertTrue(sites.add(pos));
                    }
                    return Result.rejection("liquid");
                });
        assertEquals(5, sites.size());
        assertTrue(result.failure.contains("Unsuitable terrain"));
    }

    @Test
    void checksEveryColumnAroundNegativeMarkerIncludingRotatedEntrance() {
        Footprint shape = new Footprint(-1, -1, 3, 1);
        BiomeGrid grid = new BiomeGrid(-10, -10, 10, i -> i != 68);
        assertFalse(grid.accepts(-5, -5, shape));
        assertTrue(grid.accepts(-5, -5, shape.rotate(Rotation.CLOCKWISE_90)));
        assertFalse(new BiomeGrid(-10, -10, 10, i -> i != 55).accepts(-5, -5, shape));
        Result used = new Result("used");
        assertSame(used, new SiteSearch(1, 1, 0, shape).run(new BlockPos(-5, 0, -5), (x,z) -> true,
                (x,z,size) -> grid, (pos,turn) -> {
                    assertEquals(Rotation.CLOCKWISE_90, turn);
                    return used;
                }));
    }
}