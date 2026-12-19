package com.mahghuuuls.originhouse.arrival;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.UUID;

final class Visits {
    private Visits() {}

    static boolean first(Path directory, UUID player, boolean savedHost) {
        if (savedHost) {
            return false;
        }
        for (String suffix : new String[] {".dat", ".dat.tmp", ".dat_old", ".originhouse"}) {
            if (!Files.notExists(directory.resolve(player + suffix), LinkOption.NOFOLLOW_LINKS)) {
                return false;
            }
        }
        return true;
    }

    static void joined(Path directory, UUID player) throws IOException {
        // File presence is the whole record. Never reserve a UUID during a login that might fail.
        Path marker = directory.resolve(player + ".originhouse");
        try {
            Files.createFile(marker);
        } catch (FileAlreadyExistsException returning) {
            // A previous successful visit already established this fact.
        }
    }
}