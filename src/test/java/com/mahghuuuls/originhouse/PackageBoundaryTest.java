package com.mahghuuuls.originhouse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PackageBoundaryTest {
    private static final Pattern PROJECT = Pattern.compile("com\\.mahghuuuls\\.originhouse\\.(\\w+)");

    private static boolean allowed(String owner, String target) {
        if (owner.equals(target) || owner.equals("forge")) {
            return true;
        }
        switch (owner) {
            case "world": return Arrays.asList("config", "search", "placement", "equipment", "arrival").contains(target);
            case "search": return target.equals("config") || target.equals("placement");
            case "placement": return target.equals("config");
            case "equipment": return target.equals("placement");
            default: return false;
        }
    }

    @Test
    void onlyPlacementUsesProviderAndCommonCodeIsServerSafe() throws IOException {
        Path root = Paths.get("src/main/java/com/mahghuuuls/originhouse");
        try (Stream<Path> sources = Files.walk(root)) {
            for (Path path : (Iterable<Path>) sources.filter(p -> p.toString().endsWith(".java"))::iterator) {
                Path relative = root.relativize(path);
                String owner = relative.toString().equals("OriginHouseMod.java") ? "forge" : relative.getName(0).toString();
                for (String line : Files.readAllLines(path)) {
                    assertFalse(line.contains("net.minecraft.client."), path.toString());
                    Matcher references = PROJECT.matcher(line);
                    while (references.find()) {
                        assertTrue(allowed(owner, references.group(1)), path + ": " + line);
                    }
                    if (line.contains("com.mahghuuuls.structureabstractions.")) {
                        assertTrue(path.startsWith(root.resolve("placement")), path.toString());
                        assertTrue(line.contains("structureabstractions.api."), line);
                    }
                }
            }
        }
    }
}
