package com.mahghuuuls.originhouse.world;

import java.io.IOException;

import com.mahghuuuls.originhouse.arrival.FirstArrival;
import com.mahghuuuls.originhouse.placement.HousePlacement;
import com.mahghuuuls.originhouse.equipment.FurnitureRepair;
import com.mahghuuuls.originhouse.world.HouseHistory.Entry;
import com.mahghuuuls.originhouse.world.HouseHistory.State;
import com.mahghuuuls.originhouse.search.SiteSearch;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class HouseInitialization {
    private static final Logger LOG = LogManager.getLogger("Origin House");
    private final HouseHistory history;
    private Entry pending;

    public HouseInitialization(WorldServer world) {
        history = new HouseHistory(world.getSaveHandler().getWorldDirectory().toPath());
    }

    static boolean eligible(boolean newOverworld, boolean noHistory) {
        return newOverworld && noHistory;
    }

    public FirstArrival start(WorldServer world, boolean fresh, HousePlacement placement) {
        try {
            boolean absent = history.absent();
            if (!eligible(fresh, absent)) {
                if (!absent) {
                    return protect(world, placement, resume(world, placement, history.read()));
                }
                LOG.info("Skipping house generation in an existing world");
                return protect(world, placement, null);
            }
            BlockPos original = world.getSpawnPoint();
            if (placement.disabled()) {
                history.record(State.SKIPPED, original, null, null, -1);
                LOG.info("No template selected. Keeping vanilla spawn at {}", original);
                return null;
            }
            Entry intent = history.record(State.STARTED, original, null, null, -1, placement.fingerprint());
            HousePlacement.Result result = SiteSearch.find(world, original, placement);
            return protect(world, placement, decide(world, intent, result, false, true));
        } catch (IOException failure) {
            LOG.error("Cannot establish house history. Leaving spawn unchanged", failure);
            return protect(world, placement, null);
        } finally {
            if (placement.settings().diagnostics) {
                BlockPos pos = world.getSpawnPoint();
                String biome;
                try {
                    biome = String.valueOf(world.getBiomeProvider().getBiome(pos).getRegistryName());
                } catch (RuntimeException | LinkageError unavailable) {
                    // A failed provider must not turn a logged fallback into a startup crash.
                    biome = "unavailable";
                }
                LOG.info("Final spawn {} biome={} template={}", pos, biome, placement.settings().template);
            }
        }
    }

    private FirstArrival protect(WorldServer world, HousePlacement placement, FirstArrival arrival) {
        if (arrival != null) {
            return arrival;
        }
        BlockPos[] box = placement.unfinishedBounds(world);
        return box == null ? null : FirstArrival.avoiding(() -> placement.unfinishedBounds(world));
    }

    private FirstArrival resume(WorldServer world, HousePlacement placement, Entry saved) throws IOException {
        if (saved.state == State.RESTORING) {
            if (saved.ownsSpawn(world.getSpawnPoint())) {
                pending = saved;
                world.setSpawnPoint(saved.original);
            } else {
                history.record(State.INTERRUPTED, saved.original, null, null, saved.id);
            }
            return null;
        }
        if (saved.state.terminalFallback()) {
            LOG.info("Retaining earlier house decision {}", saved.state);
            return null;
        }
        HousePlacement.Result result = placement.recover(world);
        LOG.info("House recovery {}: {}", saved.state, result.failure == null ? "COMPLETED" : result.failure);
        return decide(world, saved, result, true, saved.equipment.equals(placement.fingerprint()));
    }

    private FirstArrival decide(WorldServer world, Entry saved, HousePlacement.Result result, boolean recovering,
                                boolean sameTemplate)
            throws IOException {
        String failure = result.failure;
        if (failure == null && !saved.matches(result.placementId, result.position, result.facing)) {
            failure = "placement identity or marker changed";
        }
        String equipment = saved.equipment;
        if (failure == null && saved.state == State.STARTED) {
            try {
                if (!sameTemplate || result.placed == null) {
                    throw new IllegalArgumentException("Original template unavailable or changed");
                }
                equipment = FurnitureRepair.restore(world, result.placed) ? "restored" : "none";
            } catch (RuntimeException problem) {
                equipment = "failed";
                LOG.warn("Check storage equipment at {} in house {}. Repair failed: {}", result.position,
                        result.placementId, problem.toString());
            }
        }
        boolean acknowledged = saved.state == State.ACKNOWLEDGED;
        if (failure == null && !acknowledged && !FirstArrival.safe(world, result.position)) {
            failure = "unsafe spawn marker";
        }
        BlockPos current = world.getSpawnPoint();
        if (failure != null) {
            // level.dat can precede the chunk writes even when the save event has fired.
            if (saved.ownsSpawn(current)) {
                pending = history.record(State.RESTORING, saved.original, saved.marker, saved.facing, saved.id);
                world.setSpawnPoint(saved.original);
            } else {
                history.record(recovering ? State.INTERRUPTED : State.FALLBACK, saved.original, null, null,
                        saved.id > 0 ? saved.id : result.placementId);
            }
            LOG.warn("House fallback at {}: {}", world.getSpawnPoint(), result.describeFailure(failure));
            return null;
        }
        if (!acknowledged) {
            if (recovering && saved.changedExternally(current, result.position)) {
                history.record(State.INTERRUPTED, saved.original, null, null, result.placementId);
                LOG.warn("Preserving a changed world spawn at {}", current);
                return null;
            }
            pending = history.record(State.PLACED, saved.original, result.position, result.facing, result.placementId, equipment);
            world.setSpawnPoint(result.position);
            LOG.info("Completed house {} at tick {} with {} players. Spawn {} facing {}", result.placementId,
                    world.getMinecraftServer().getTickCounter(), world.playerEntities.size(), result.position, result.facing);
        }
        return new FirstArrival(result.position, result.facing);
    }

    public void saved() {
        if (pending == null) {
            return;
        }
        try {
            if (history.acknowledge(pending)) {
                LOG.info("Confirmed persisted spawn decision {} for placement {}", pending.state, pending.id);
                pending = null;
            }
        } catch (IOException failure) {
            LOG.warn("Could not confirm saved house spawn", failure);
        }
    }
}
