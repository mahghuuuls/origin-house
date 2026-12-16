package com.mahghuuuls.originhouse.world;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Files;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class HouseHistoryTest {
    @Test
    void creationAndAbsentHistoryAreBothNecessary() {
        assertFalse(HouseInitialization.eligible(false, true));
        assertFalse(HouseInitialization.eligible(true, false));
        assertFalse(HouseInitialization.eligible(false, false));
        assertTrue(HouseInitialization.eligible(true, true));
    }

    @Test
    void intentIsVisibleBeforeCompletionAndSurvivesReplacement(@TempDir Path dir) throws IOException {
        HouseHistory history = new HouseHistory(dir);
        assertTrue(history.absent());
        history.record(HouseHistory.State.STARTED, BlockPos.ORIGIN, null, null, -1);
        assertFalse(new HouseHistory(dir).absent());
        Path file = dir.resolve("originhouse-start.txt");
        assertEquals("1 started 0 -1", Files.readAllLines(file).get(0));
        BlockPos marker = new BlockPos(5, 70, 9);
        history.record(HouseHistory.State.PLACED, BlockPos.ORIGIN, marker, EnumFacing.SOUTH, 3);
        assertFalse(new HouseHistory(dir).absent());
        assertEquals("1 placed 0 3 " + marker.toLong() + " south", Files.readAllLines(file).get(0));
    }
}
