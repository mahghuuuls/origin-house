package com.mahghuuuls.originhouse.arrival;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.border.WorldBorder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class ArrivalSafetyTest {
    private final BlockPos marker = new BlockPos(-100, 64, 250);

    @Test
    void prefersMarkerThenSameFloorThenNearestAlternative() {
        assertEquals(marker, ArrivalSafety.nearest(marker, p -> true));
        assertEquals(marker.east(4), ArrivalSafety.nearest(marker,
                p -> p.equals(marker.east(4)) || p.equals(marker.up())));
        assertEquals(marker.up(2), ArrivalSafety.nearest(marker,
                p -> p.equals(marker.up(2)) || p.equals(marker.east(3).up())));
        assertEquals(marker.down(2).south(4), ArrivalSafety.nearest(marker, marker.down(2).south(4)::equals));
    }

    @Test
    void scansOnlyTheBoundedCylinder() {
        AtomicInteger inspected = new AtomicInteger();
        assertNull(ArrivalSafety.nearest(marker, p -> {
            inspected.incrementAndGet();
            return p.equals(marker.add(3, 0, 3)) || p.equals(marker.up(3)) || p.equals(marker.west(5));
        }));
        assertEquals(245, inspected.get());
    }

    @Test
    void fullBodyMustFitBorder() {
        WorldBorder border = new WorldBorder();
        border.setCenter(0, 0);
        border.setTransition(10);
        assertTrue(ArrivalSafety.inside(border, new AxisAlignedBB(4.2, 64, -5, 4.8, 65.8, -4.4)));
        assertFalse(ArrivalSafety.inside(border, new AxisAlignedBB(4.5, 64, -5, 5.1, 65.8, -4.4)));
    }

    @Test
    void failedJoinDoesNotConsumeVisitAndAmbiguityDoesNotMovePlayers(@TempDir Path dir) throws IOException {
        UUID id = UUID.randomUUID();
        assertFalse(Visits.first(dir, id, true));
        assertTrue(Visits.first(dir, id, false));
        assertTrue(Visits.first(dir, id, false));
        Visits.joined(dir, id);
        Visits.joined(dir, id);
        assertFalse(Visits.first(dir, id, false));
        UUID other = UUID.randomUUID();
        assertTrue(Visits.first(dir, other, false));
        Files.createFile(dir.resolve(other + ".dat"));
        assertFalse(Visits.first(dir, other, false));
        UUID partial = UUID.randomUUID();
        Files.createFile(dir.resolve(partial + ".dat.tmp"));
        assertFalse(Visits.first(dir, partial, false));
    }
}