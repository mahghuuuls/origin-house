package com.mahghuuuls.originhouse.search;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

import com.mahghuuuls.originhouse.config.HouseSettings;
import com.mahghuuuls.originhouse.placement.Footprint;
import com.mahghuuuls.originhouse.placement.HousePlacement;
import com.mahghuuuls.originhouse.placement.HousePlacement.Result;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import org.apache.logging.log4j.LogManager;

/** Probe one site per patch before spending the remaining budget inside previously visited patches. */
public final class SiteSearch {
    private static final int SIDE = 64;
    private static final Rotation[] TURNS = Rotation.values();
    private final int radius;
    private final int limit;
    private final int firstTurn;
    private final Footprint[] bounds = new Footprint[4];
    private final int margin;
    private int sites;
    private int requests;
    private String lastReason;
    private final StringBuilder attempts = new StringBuilder();

    SiteSearch(int radius, int limit, int firstTurn, Footprint footprint) {
        this.radius = radius;
        this.limit = limit;
        this.firstTurn = firstTurn;
        int border = 0;
        for (Rotation turn : TURNS) {
            Footprint f = footprint.rotate(turn);
            bounds[turn.ordinal()] = f;
            border = Math.max(border, Math.max(f.maxX, f.maxZ));
        }
        margin = border;
    }

    public static Result find(WorldServer world, BlockPos origin, HousePlacement placement) {
        HouseSettings settings = placement.settings();
        String error = placement.unavailable(world);
        if (error != null) {
            return new Result(error);
        }
        SiteSearch search = new SiteSearch(settings.radius, settings.limit, (int) (world.getSeed() >>> 1) & 3,
                placement.footprint());
        Border border = (x, z) -> world.getWorldBorder().contains(new BlockPos(x, 0, z));
        Result result = search.run(origin, border, (x, z, size) -> {
            if (settings.whitelist.isEmpty() && settings.blacklist.isEmpty()) {
                return (a, b, f) -> true;
            }
            Biome[] map = world.getBiomeProvider().getBiomes(null, x, z, size, size, false);
            return new BiomeGrid(x, z, size, i -> map[i] != null && settings.allows(map[i].getRegistryName()));
        }, (pos, turn) -> placement.place(world, pos, turn));
        if (settings.diagnostics) {
            LogManager.getLogger("Origin House").info(
                    "Validated {} whitelist={} blacklist={} radius={} sites={}/{} requests={} markers={} outcome={}",
                    settings.template, settings.whitelist, settings.blacklist, settings.radius, search.sites,
                    settings.limit, search.requests, search.attempts, result.failure == null ? "completed" : result.failure);
        }
        return result;
    }

    interface Border {
        boolean test(int x, int z);
    }

    interface Grid {
        boolean accepts(int x, int z, Footprint footprint);
    }

    interface Tiles {
        Grid sample(int x, int z, int size);
    }

    interface Placement {
        Result trySite(BlockPos marker, Rotation turn);
    }

    static boolean inside(int dx, int dz, int radius) {
        return (long) dx * dx + (long) dz * dz <= (long) radius * radius;
    }

    Result run(BlockPos origin, Border border, Tiles tiles, Placement placement) {
        List<BlockPos> patches = new ArrayList<>();
        List<BlockPos> offsets = new ArrayList<>();
        int reach = (radius + SIDE / 2) / SIDE;
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                patches.add(new BlockPos(x * SIDE, 0, z * SIDE));
            }
        }
        for (int x = -SIDE / 2; x < SIDE / 2; x++) {
            for (int z = -SIDE / 2; z < SIDE / 2; z++) {
                offsets.add(new BlockPos(x, 0, z));
            }
        }
        Comparator<BlockPos> near = Comparator.comparingDouble(p -> p.distanceSq(BlockPos.ORIGIN));
        patches.sort(near);
        offsets.sort(near);
        Map<BlockPos, Integer> deferred = new LinkedHashMap<>();
        for (int pass = 0; pass < 2; pass++) {
            for (BlockPos patch : pass == 0 ? patches : deferred.keySet()) {
                int baseX = origin.getX() + patch.getX();
                int baseZ = origin.getZ() + patch.getZ();
                Grid grid = null;
                for (int k = deferred.getOrDefault(patch, 0); k < offsets.size(); k++) {
                    BlockPos offset = offsets.get(k);
                    int x = baseX + offset.getX();
                    int z = baseZ + offset.getZ();
                    if (!inside(x - origin.getX(), z - origin.getZ(), radius) || !border.test(x, z)) {
                        continue;
                    }
                    if (grid == null) {
                        grid = tiles.sample(baseX - SIDE / 2 - margin, baseZ - SIDE / 2 - margin, SIDE + 2 * margin);
                    }
                    boolean charged = false;
                    for (int i = 0; i < 4; i++) {
                        int index = (firstTurn + i) & 3;
                        if (!grid.accepts(x, z, bounds[index])) {
                            continue;
                        }
                        if (!charged) {
                            charged = true;
                            sites++;
                            attempts.append('(').append(x).append(',').append(z).append(')');
                        }
                        requests++;
                        Result answer = placement.trySite(new BlockPos(x, origin.getY(), z), TURNS[index]);
                        if (!answer.retryable) {
                            return answer;
                        }
                        lastReason = answer.failure;
                    }
                    if (charged) {
                        if (sites == limit) {
                            return new Result("Exhausted siteLimit " + limit + ". Last refusal: " + lastReason);
                        }
                        if (pass == 0) {
                            deferred.put(patch, k + 1);
                            break;
                        }
                    }
                }
            }
        }
        return new Result(sites == 0 ? "No eligible biome footprint inside searchRadius " + radius
                : "Unsuitable terrain at all " + sites + " eligible sites. Last refusal: " + lastReason);
    }
}