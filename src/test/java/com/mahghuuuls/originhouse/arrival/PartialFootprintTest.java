package com.mahghuuuls.originhouse.arrival;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PartialFootprintTest {
    private final BlockPos start = new BlockPos(-44, 4, -202);
    private final BlockPos[] box = {new BlockPos(-48, 3, -204), new BlockPos(-43, 7, -196)};

    @Test
    void excludesWholeRotatedBoxEvenAboveTheRoof() {
        assertTrue(PartialFootprint.contains(box, start.up(20)));
        assertTrue(PartialFootprint.contains(box, box[1]));
        assertFalse(PartialFootprint.contains(box, start.east(2)));
        assertEquals(start.east(2), PartialFootprint.find(box, start, p -> p));
    }

    @Test
    void respectsCircularLimitAndDoesNotUseAnUnsafeColumn() {
        assertEquals(start.north(16), PartialFootprint.find(box, start, p -> p.equals(start.north(16)) ? p : null));
        assertNull(PartialFootprint.find(box, start, p -> p.equals(start.add(16, 0, 1)) ? p : null));
        assertNull(PartialFootprint.find(box, start, p -> null));
    }
}
