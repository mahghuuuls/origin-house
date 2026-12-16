package com.mahghuuuls.originhouse.placement;

import java.util.Arrays;
import java.util.Collections;

import com.mahghuuuls.structureabstractions.api.MarkerPosition;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HousePlacementTest {
    @Test
    void capsUncertainRecoveryLoads() {
        assertTrue(HousePlacement.bounded(new BlockPos(-16, 0, -16), new BlockPos(239, 100, 239)));
        assertFalse(HousePlacement.bounded(new BlockPos(-16, 0, -16), new BlockPos(240, 100, 239)));
        assertFalse(HousePlacement.bounded(BlockPos.ORIGIN, new BlockPos(-1, 10, 10)));
    }

    @Test
    void rejectsMissingAndAmbiguousSpawn() {
        MarkerPosition spawn = new MarkerPosition("spawn", BlockPos.ORIGIN, EnumFacing.NORTH);
        MarkerPosition door = new MarkerPosition("door", BlockPos.ORIGIN, EnumFacing.WEST);
        assertNull(HousePlacement.uniqueSpawn(null));
        assertNull(HousePlacement.uniqueSpawn(Collections.singletonList(door)));
        assertNull(HousePlacement.uniqueSpawn(Arrays.asList(spawn, door, spawn)));
        assertSame(spawn, HousePlacement.uniqueSpawn(Arrays.asList(door, spawn)));
    }

    @Test
    void keepsOffCenterMarkerOverTheSameNegativeColumn() {
        BlockPos target = new BlockPos(-17, 64, -1);
        BlockPos local = new BlockPos(2, 1, 1);
        assertEquals(new BlockPos(-19, 64, -2), HousePlacement.corner(target, local, 9, 6, Rotation.NONE));
        assertEquals(new BlockPos(-21, 64, -3), HousePlacement.corner(target, local, 9, 6, Rotation.CLOCKWISE_90));
        assertEquals(new BlockPos(-23, 64, -5), HousePlacement.corner(target, local, 9, 6, Rotation.CLOCKWISE_180));
        assertEquals(new BlockPos(-18, 64, -7), HousePlacement.corner(target, local, 9, 6, Rotation.COUNTERCLOCKWISE_90));
    }
}
