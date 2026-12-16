package com.mahghuuuls.originhouse.world;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;

import com.mahghuuuls.originhouse.world.HouseHistory.Entry;
import com.mahghuuuls.originhouse.world.HouseHistory.State;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class RecoveryTest {
    private static final BlockPos ORIGINAL = new BlockPos(80, 64, 256);
    private static final BlockPos MARKER = new BlockPos(80, 84, 256);
    private static final BlockPos ADMIN = new BlockPos(-20, 70, 2);

    @Test
    void rejectsMalformedOrIncompatibleRecords(@TempDir Path dir) throws IOException {
        HouseHistory history = new HouseHistory(dir);
        for (String invalid : new String[]{"", "2 skipped 0 -1", "1 unknown 0 1", "1 placed 0 3",
                "1 started 0 42", "1 interrupted 0 -2", "1 placed 0 1 0 west extra", "1 placed 0 1 0 up", "1 placed 0 0 0 south",
                "1 acknowledged 0 1 -1 north", "1 placed a 2 0 south", "1 restoring 0 4 0 elsewhere"}) {
            Files.write(dir.resolve("originhouse-start.txt"), Collections.singleton(invalid));
            assertThrows(IOException.class, history::read, invalid);
            assertFalse(history.absent());
        }
    }

    @Test
    void onlyTerminalFailuresBypassLookup(@TempDir Path dir) throws IOException {
        HouseHistory history = new HouseHistory(dir);
        for (State state : new State[]{State.SKIPPED, State.FALLBACK, State.INTERRUPTED, State.STARTED}) {
            history.record(state, ORIGINAL, null, null, -1);
            Entry saved = history.read();
            assertEquals(state, saved.state);
            assertEquals(state != State.STARTED, saved.state.terminalFallback());
            assertFalse(saved.ownsSpawn(ORIGINAL));
        }
    }

    @Test
    void pendingRequiresExactIdentityAndProtectsAdminChanges(@TempDir Path dir) throws IOException {
        HouseHistory history = new HouseHistory(dir);
        history.record(State.PLACED, ORIGINAL, MARKER, EnumFacing.EAST, 3);
        Entry saved = history.read();
        assertTrue(saved.matches(3, MARKER, EnumFacing.EAST));
        assertFalse(saved.matches(4, MARKER, EnumFacing.EAST));
        assertFalse(saved.matches(3, MARKER.up(), EnumFacing.EAST));
        assertFalse(saved.matches(3, MARKER, EnumFacing.NORTH));
        assertTrue(saved.ownsSpawn(MARKER));
        assertFalse(saved.ownsSpawn(ADMIN));
        assertTrue(saved.changedExternally(ADMIN, MARKER));
        assertFalse(saved.changedExternally(ORIGINAL, MARKER));
    }

    @Test
    void waitsForMatchingLevelThenRetiresSpawnWrite(@TempDir Path dir) throws IOException {
        HouseHistory history = new HouseHistory(dir);
        history.record(State.PLACED, ORIGINAL, MARKER, EnumFacing.EAST, 3);
        Entry pending = history.read();
        assertFalse(history.acknowledge(pending, new NBTTagCompound()));
        writeLevel(dir, ORIGINAL);
        assertFalse(history.acknowledge(pending));
        assertEquals(State.PLACED, history.read().state);
        writeLevel(dir, MARKER);
        assertTrue(history.acknowledge(history.read()));
        Entry saved = history.read();
        assertEquals(State.ACKNOWLEDGED, saved.state);
        assertTrue(saved.ownsSpawn(MARKER));
        assertFalse(saved.ownsSpawn(ADMIN));
        assertTrue(saved.matches(3, MARKER, EnumFacing.EAST));
    }

    @Test
    void interruptedRestorationCannotReopenPlacement(@TempDir Path dir) throws IOException {
        HouseHistory history = new HouseHistory(dir);
        history.record(State.RESTORING, ORIGINAL, MARKER, EnumFacing.EAST, 3);
        writeLevel(dir, MARKER);
        assertFalse(history.acknowledge(history.read()));
        assertTrue(history.read().ownsSpawn(MARKER));
        writeLevel(dir, ORIGINAL);
        assertTrue(history.acknowledge(history.read()));
        assertEquals(State.INTERRUPTED, history.read().state);
        assertTrue(history.read().state.terminalFallback());
    }

    private static void writeLevel(Path dir, BlockPos pos) throws IOException {
        NBTTagCompound data = new NBTTagCompound();
        data.setInteger("SpawnX", pos.getX());
        data.setInteger("SpawnY", pos.getY());
        data.setInteger("SpawnZ", pos.getZ());
        NBTTagCompound root = new NBTTagCompound();
        root.setTag("Data", data);
        CompressedStreamTools.writeCompressed(root, Files.newOutputStream(dir.resolve("level.dat")));
    }
}
