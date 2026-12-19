package com.mahghuuuls.originhouse.world;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Locale;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

final class HouseHistory {
    enum State {
        STARTED, SKIPPED, FALLBACK, INTERRUPTED, PLACED, ACKNOWLEDGED, RESTORING;

        boolean terminalFallback() {
            return this == SKIPPED || this == FALLBACK || this == INTERRUPTED;
        }
    }

    static final class Entry {
        final State state;
        final BlockPos original;
        final BlockPos marker;
        final EnumFacing facing;
        final long id;
        final String equipment;

        Entry(State state, BlockPos original, BlockPos marker, EnumFacing facing, long id) {
            this(state, original, marker, facing, id, "-");
        }

        Entry(State state, BlockPos original, BlockPos marker, EnumFacing facing, long id, String equipment) {
            this.equipment = equipment;
            this.state = state;
            this.original = original;
            this.marker = marker;
            this.facing = facing;
            this.id = id;
        }

        boolean matches(long placementId, BlockPos position, EnumFacing direction) {
            return state == State.STARTED || (id == placementId && marker != null
                    && marker.equals(position) && facing == direction);
        }

        boolean ownsSpawn(BlockPos current) {
            return (state == State.PLACED || state == State.ACKNOWLEDGED || state == State.RESTORING)
                    && marker.equals(current) && !original.equals(current);
        }

        boolean changedExternally(BlockPos current, BlockPos expected) {
            return !current.equals(original) && !current.equals(expected);
        }
    }

    private final Path file;

    HouseHistory(Path directory) {
        file = directory.resolve("originhouse-start.txt");
    }

    boolean absent() {
        return Files.notExists(file);
    }

    Entry read() throws IOException {
        if (Files.size(file) > 256) {
            throw new IOException("Oversized Origin House record");
        }
        String[] fields = new String(Files.readAllBytes(file), StandardCharsets.UTF_8).trim().split(" ");
        try {
            boolean extended = "2".equals(fields[0]);
            if (fields.length < 4 || (!extended && !"1".equals(fields[0]))) {
                throw new IllegalArgumentException();
            }
            State state = State.valueOf(fields[1].toUpperCase(Locale.ROOT));
            BlockPos original = BlockPos.fromLong(Long.parseLong(fields[2]));
            long id = Long.parseLong(fields[3]);
            boolean placed = state == State.PLACED || state == State.ACKNOWLEDGED || state == State.RESTORING;
            String equipment = extended ? fields[fields.length - 1] : "-";
            if (extended && !equipment.matches(state == State.STARTED ? "[a-f0-9]{64}" : "none|restored|failed")) {
                throw new IllegalArgumentException();
            }
            if (fields.length != (placed ? 6 : 4) + (extended ? 1 : 0) || id == 0 || id < -1 || (placed && id <= 0)
                    || (state == State.STARTED || state == State.SKIPPED) && id != -1) {
                throw new IllegalArgumentException();
            }
            BlockPos marker = placed ? BlockPos.fromLong(Long.parseLong(fields[4])) : null;
            EnumFacing facing = placed ? EnumFacing.byName(fields[5]) : null;
            if (!valid(original) || placed && (!valid(marker) || facing == null || facing.getAxis().isVertical())) {
                throw new IllegalArgumentException();
            }
            return new Entry(state, original, marker, facing, id, equipment);
        } catch (IllegalArgumentException invalid) {
            throw new IOException("Invalid or incompatible Origin House record", invalid);
        }
    }

    private static boolean valid(BlockPos pos) {
        return pos.getY() >= 0 && pos.getY() < 256 && Math.abs(pos.getX()) < 30000000
                && Math.abs(pos.getZ()) < 30000000;
    }

    boolean acknowledge(Entry pending) throws IOException {
        if (pending.state != State.PLACED && pending.state != State.RESTORING) {
            return false;
        }
        // SaveHandler can log a failed level.dat replacement without propagating an exception.
        try (InputStream stream = Files.newInputStream(file.resolveSibling("level.dat"))) {
            return acknowledge(pending, CompressedStreamTools.readCompressed(stream).getCompoundTag("Data"));
        }
    }

    boolean acknowledge(Entry pending, NBTTagCompound data) throws IOException {
        if (!data.hasKey("SpawnX", 3) || !data.hasKey("SpawnY", 3) || !data.hasKey("SpawnZ", 3)) {
            return false;
        }
        BlockPos persisted = new BlockPos(data.getInteger("SpawnX"), data.getInteger("SpawnY"), data.getInteger("SpawnZ"));
        if (pending.state == State.RESTORING && !pending.marker.equals(persisted)) {
            record(State.INTERRUPTED, pending.original, null, null, pending.id);
        } else if (pending.state == State.PLACED && pending.marker.equals(persisted)) {
            record(State.ACKNOWLEDGED, pending.original, pending.marker, pending.facing, pending.id, pending.equipment);
        } else {
            return false;
        }
        return true;
    }

    Entry record(State state, BlockPos original, BlockPos marker, EnumFacing facing, long id) throws IOException {
        return record(state, original, marker, facing, id, "-");
    }

    Entry record(State state, BlockPos original, BlockPos marker, EnumFacing facing, long id, String equipment)
            throws IOException {
        String line = ("-".equals(equipment) ? "1 " : "2 ") + state.name().toLowerCase(Locale.ROOT) + " " + original.toLong() + " " + id;
        if (marker != null) {
            line += " " + marker.toLong() + " " + facing.getName();
        }
        if (!"-".equals(equipment)) {
            line += " " + equipment;
        }
        Path pending = file.resolveSibling(file.getFileName() + ".tmp");
        try (FileChannel channel = FileChannel.open(pending, StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
            ByteBuffer bytes = StandardCharsets.UTF_8.encode(line + "\n");
            while (bytes.hasRemaining()) {
                channel.write(bytes);
            }
            channel.force(true);
        }
        Files.move(pending, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        return new Entry(state, original, marker, facing, id, equipment);
    }
}
