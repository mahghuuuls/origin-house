package com.mahghuuuls.originhouse.search;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.mahghuuuls.originhouse.config.HouseSettings;
import com.mahghuuuls.originhouse.placement.Footprint;
import com.mahghuuuls.originhouse.placement.HousePlacement;
import com.mahghuuuls.originhouse.placement.HousePlacement.Result;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import org.apache.logging.log4j.LogManager;

/** Probe one site per patch before spending the remaining budget inside previously visited patches. */
public final class SiteSearch {
    static final int SIDE = 64;
    private static final Rotation[] TURNS = Rotation.values();
    private final int radius;
    private final int limit;
    private final int firstTurn;
    private final Footprint[] bounds = new Footprint[4];
    private final int margin;
    private final Set<BlockPos> chargedSites = new HashSet<>();
    private int screened;
    private int detailed;
    private boolean lostTrust;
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
        WorldBiomes biomes = new WorldBiomes(world.getBiomeProvider(), settings, placement.footprint(), search.margin);
        Result result = search.run(origin, border, biomes, (pos, turn) -> placement.place(world, pos, turn));
        if (settings.diagnostics) {
            LogManager.getLogger("Origin House").info(
                    "Validated {} whitelist={} blacklist={} radius={} sites={}/{} requests={} markers={} outcome={} reliable={} screened={} detailed={}",
                    settings.template, settings.whitelist, settings.blacklist, settings.radius, search.chargedSites.size(),
                    settings.limit, search.requests, search.attempts, result.failure == null ? "completed" : result.failure,
                    biomes.reliable() && !search.lostTrust, search.screened, search.detailed);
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
        default boolean reliable() { return false; }
        default boolean possible(int left, int top) { return true; }
        Grid sample(int x, int z, int size);
    }

    interface Placement {
        Result trySite(BlockPos marker, Rotation turn);
    }

    static boolean inside(int dx, int dz, int radius) {
        return (long) dx * dx + (long) dz * dz <= (long) radius * radius;
    }

    Result run(BlockPos origin, Border border, Tiles tiles, Placement placement) {
        Map<BlockPos, Integer> deferred = new LinkedHashMap<>();
        Result result = traverse(origin, border, tiles, placement, deferred);
        // An unsupported coarse value invalidates earlier exclusions, never a terrain charge.
        if (result == null && lostTrust) result = traverse(origin, border, tiles, placement, deferred);
        if (result != null) return result;
        return new Result(chargedSites.isEmpty() ? "No eligible biome footprint inside searchRadius " + radius
                : "Unsuitable terrain at all " + chargedSites.size() + " eligible sites. Last refusal: " + lastReason);
    }

    private Result traverse(BlockPos origin, Border border, Tiles tiles, Placement placement,
            Map<BlockPos, Integer> deferred) {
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
        for (int pass = 0; pass < 2; pass++) {
            for (BlockPos patch : pass == 0 ? patches : deferred.keySet()) {
                // A conservative restart still owes untried patches their first attempt.
                if (pass == 0 && deferred.containsKey(patch)) continue;
                int baseX = origin.getX() + patch.getX();
                int baseZ = origin.getZ() + patch.getZ();
                int left = baseX - SIDE / 2;
                int top = baseZ - SIDE / 2;
                int dx = Math.max(0, Math.abs(patch.getX()) - SIDE / 2);
                int dz = Math.max(0, Math.abs(patch.getZ()) - SIDE / 2);
                if (!inside(dx, dz, radius)) continue;
                if (!lostTrust && tiles.reliable() && !inside(dx, dz, 512)) {
                    try {
                        if (!tiles.possible(left, top)) {
                            screened++;
                            continue;
                        }
                    } catch (RuntimeException | LinkageError unsupported) {
                        lostTrust = true;
                        return null;
                    }
                }
                Grid grid = null;
                for (int k = deferred.getOrDefault(patch, 0); k < offsets.size(); k++) {
                    BlockPos offset = offsets.get(k);
                    int x = baseX + offset.getX();
                    int z = baseZ + offset.getZ();
                    if (!inside(x - origin.getX(), z - origin.getZ(), radius) || !border.test(x, z)) {
                        continue;
                    }
                    if (grid == null) {
                        boolean trusted = !lostTrust && tiles.reliable();
                        detailed++;
                        try {
                            grid = tiles.sample(left - margin, top - margin, SIDE + 2 * margin);
                            if (trusted && !tiles.reliable()) {
                                lostTrust = true;
                                return null;
                            }
                            if (grid == null) throw new IllegalStateException("No biome grid");
                        } catch (RuntimeException | LinkageError failure) {
                            return new Result("Incomplete search: exact biome data unavailable at " + x + "," + z
                                    + " (" + failure.getClass().getSimpleName() + ")");
                        }
                    }
                    boolean charged = false;
                    for (int i = 0; i < 4; i++) {
                        int index = (firstTurn + i) & 3;
                        if (!grid.accepts(x, z, bounds[index])) {
                            continue;
                        }
                        if (!charged) {
                            if (!chargedSites.add(new BlockPos(x, 0, z))) break;
                            charged = true;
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
                        if (chargedSites.size() == limit) {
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
        return null;
    }
}
