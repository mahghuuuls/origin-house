package com.mahghuuuls.originhouse.search;

import java.util.ArrayList;
import java.util.BitSet;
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
import net.minecraft.world.border.WorldBorder;
import org.apache.logging.log4j.LogManager;

/** Probe one site per patch before spending the remaining budget inside previously visited patches. */
public final class SiteSearch {
    static final int SIDE = 64;
    static final int GUARANTEE = 2048;
    private static final Rotation[] TURNS = Rotation.values();
    private final int radius;
    private final PatchOrder full;
    // A completed detailed read remains proof even if later coarse exclusions prove unreliable.
    private final BitSet verifiedOuter = new BitSet();
    private final int limit;
    private final int firstTurn;
    private final Footprint[] bounds = new Footprint[4];
    private final int margin;
    private final Set<BlockPos> chargedSites = new HashSet<>();
    private final Set<BlockPos> triedPatches = new HashSet<>();
    private final List<BlockPos> offsets = new ArrayList<>();
    private int sampled;
    private int omitted;
    private int screened;
    private int detailed;
    private boolean lostTrust;
    private int requests;
    private String lastReason;
    private final StringBuilder attempts = new StringBuilder();

    SiteSearch(int radius, int limit, int firstTurn, Footprint footprint) {
        this.radius = radius;
        full = new PatchOrder(radius);
        this.limit = limit;
        this.firstTurn = firstTurn;
        int border = 0;
        for (Rotation turn : TURNS) {
            Footprint f = footprint.rotate(turn);
            bounds[turn.ordinal()] = f;
            border = Math.max(border, Math.max(f.maxX, f.maxZ));
        }
        margin = border;
        for (int x = -SIDE / 2; x < SIDE / 2; x++) {
            for (int z = -SIDE / 2; z < SIDE / 2; z++) offsets.add(new BlockPos(x, 0, z));
        }
        offsets.sort(Comparator.comparingDouble(p -> p.distanceSq(BlockPos.ORIGIN)));
    }

    public static Result find(WorldServer world, BlockPos origin, HousePlacement placement) {
        HouseSettings settings = placement.settings();
        String error = placement.unavailable(world);
        if (error != null) {
            return new Result(error);
        }
        SiteSearch search = new SiteSearch(settings.radius, settings.limit, (int) (world.getSeed() >>> 1) & 3,
                placement.footprint());
        WorldBorder edge = world.getWorldBorder();
        Border border = rectangle(edge.minX(), edge.minZ(), edge.maxX(), edge.maxZ());
        WorldBiomes biomes;
        try {
            biomes = new WorldBiomes(world.getBiomeProvider(), settings, placement.footprint(), search.margin);
        } catch (RuntimeException | LinkageError failure) {
            return new Result("Incomplete search: exact biome source unavailable (" + failure.getClass().getSimpleName() + ")");
        }
        Result result = search.run(origin, border, biomes, (pos, turn) -> placement.place(world, pos, turn), world.getSeed());
        if (settings.diagnostics) {
            LogManager.getLogger("Origin House").info(
                    "Validated {} whitelist={} blacklist={} radius={} sites={}/{} requests={} markers={} outcome={} reliable={} screened={} detailed={} sampled={} omitted={}",
                    settings.template, settings.whitelist, settings.blacklist, settings.radius, search.chargedSites.size(),
                    settings.limit, search.requests, search.attempts, result.failure == null ? "completed" : result.describeFailure(result.failure),
                    biomes.reliable() && !search.lostTrust, search.screened, search.detailed, search.sampled, search.omitted);
        }
        return result;
    }

    interface Border {
        boolean test(int x, int z);
        default boolean intersects(int left, int top) { return true; }
    }

    static Border rectangle(double minX, double minZ, double maxX, double maxZ) {
        return new Border() {
            public boolean test(int x, int z) {
                return x + 1 > minX && z + 1 > minZ && x < maxX && z < maxZ;
            }

            public boolean intersects(int left, int top) {
                return left + SIDE > minX && top + SIDE > minZ && left < maxX && top < maxZ;
            }
        };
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
        return run(origin, border, tiles, placement, 0L);
    }

    Result run(BlockPos origin, Border border, Tiles tiles, Placement placement, long seed) {
        Result result = null;
        if (tiles.reliable()) {
            result = traverse(origin, border, tiles, placement, full, radius, false);
            if (result != null) return result;
        }
        if (lostTrust || !tiles.reliable()) {
            int inner = Math.min(radius, GUARANTEE);
            result = traverse(origin, border, tiles, placement, new PatchOrder(inner), inner, false);
            if (result != null) return result;
            if (radius > inner) {
                PatchOrder.Sample sample = full.sample(seed,
                        p -> !verifiedOuter.get(full.index(p)) && outerPatch(p, origin, border, 0));
                sampled = sample.patches.size();
                omitted = sample.omitted;
                result = traverse(origin, border, tiles, placement, sample.patches, radius, true);
            }
        }
        if (result == null) result = new Result(exhaustion());
        if (omitted > 0) {
            return result.withCoverage("Incomplete biome coverage. Fully searched " + GUARANTEE + " blocks, requested "
                    + radius + ", skipped " + omitted + " distant patches.");
        }
        return result;
    }

    private String exhaustion() {
        if (chargedSites.isEmpty()) {
            return omitted > 0 ? "No eligible footprint found in checked areas"
                    : "No eligible biome footprint inside searchRadius " + radius;
        }
        return "Unsuitable terrain at all " + chargedSites.size() + " eligible sites tried. Last refusal: " + lastReason;
    }

    // Check geometry before ranking a patch. Only boundary patches need more than a center test.
    private boolean outerPatch(BlockPos patch, BlockPos origin, Border border, int first) {
        int x = patch.getX();
        int z = patch.getZ();
        int ax = Math.abs(x);
        int az = Math.abs(z);
        if (inside(ax + SIDE / 2, az + SIDE / 2, GUARANTEE)
                || !inside(Math.max(0, ax - SIDE / 2), Math.max(0, az - SIDE / 2), radius)
                || !border.intersects(origin.getX() + x - SIDE / 2, origin.getZ() + z - SIDE / 2)) return false;
        for (int i = first; i < offsets.size(); i++) {
            BlockPos offset = offsets.get(i);
            int dx = x + offset.getX();
            int dz = z + offset.getZ();
            if (inside(dx, dz, radius) && !inside(dx, dz, GUARANTEE)
                    && border.test(origin.getX() + dx, origin.getZ() + dz)) return true;
        }
        return false;
    }

    private Result traverse(BlockPos origin, Border border, Tiles tiles, Placement placement,
            Iterable<BlockPos> patches, int reach, boolean outer) {
        Map<BlockPos, Integer> deferred = new LinkedHashMap<>();
        for (int pass = 0; pass < 2; pass++) {
            for (BlockPos patch : pass == 0 ? patches : deferred.keySet()) {
                if (pass == 0 && triedPatches.contains(patch)) {
                    deferred.put(patch, 0);
                    continue;
                }
                int baseX = origin.getX() + patch.getX();
                int baseZ = origin.getZ() + patch.getZ();
                int left = baseX - SIDE / 2;
                int top = baseZ - SIDE / 2;
                int dx = Math.max(0, Math.abs(patch.getX()) - SIDE / 2);
                int dz = Math.max(0, Math.abs(patch.getZ()) - SIDE / 2);
                if (!inside(dx, dz, reach) || !border.intersects(left, top)) continue;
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
                    if (!inside(x - origin.getX(), z - origin.getZ(), reach)
                            || (outer && inside(x - origin.getX(), z - origin.getZ(), GUARANTEE))
                            || !border.test(x, z)) {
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
                            triedPatches.add(patch);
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
                if (!outer && reach > GUARANTEE && grid != null) {
                    Integer next = deferred.get(patch);
                    if (pass == 1 || next == null || !outerPatch(patch, origin, border, next)) {
                        verifiedOuter.set(full.index(patch));
                    }
                }
            }
        }
        return null;
    }
}
