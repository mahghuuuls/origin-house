package com.mahghuuuls.originhouse.world;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

final class HouseHistory {
    private final Path file;

    HouseHistory(Path directory) {
        file = directory.resolve("originhouse-start.txt");
    }

    boolean absent() {
        return Files.notExists(file);
    }

    void record(String state, BlockPos original, BlockPos marker, EnumFacing facing, long id) throws IOException {
        String line = "1 " + state + " " + original.toLong() + " " + id;
        if (marker != null) {
            line += " " + marker.toLong() + " " + facing.getName();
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
    }
}
