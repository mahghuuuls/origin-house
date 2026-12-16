package com.mahghuuuls.originhouse.world;

import java.io.IOException;

import com.mahghuuuls.originhouse.arrival.FirstArrival;
import com.mahghuuuls.originhouse.placement.HousePlacement;
import com.mahghuuuls.originhouse.world.HouseHistory.Entry;
import com.mahghuuuls.originhouse.world.HouseHistory.State;
import net.minecraft.util.Rotation;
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
            Entry intent = history.record(State.STARTED, original, null, null, -1);
            HousePlacement.Result result = placement.place(world, original, Rotation.CLOCKWISE_90);
            return protect(world, placement, decide(world, intent, result, false));
        } catch (IOException failure) {
            LOG.error("Cannot establish house history. Leaving spawn unchanged", failure);
            return protect(world, placement, null);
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
        return decide(world, saved, result, true);
    }

    private FirstArrival decide(WorldServer world, Entry saved, HousePlacement.Result result, boolean recovering)
            throws IOException {
        String failure = result.failure;
        if (failure == null && !saved.matches(result.placementId, result.position, result.facing)) {
            failure = "placement identity or marker changed";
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
            LOG.warn("House fallback at {}: {}", world.getSpawnPoint(), failure);
            return null;
        }
        if (!acknowledged) {
            if (recovering && saved.changedExternally(current, result.position)) {
                history.record(State.INTERRUPTED, saved.original, null, null, result.placementId);
                LOG.warn("Preserving a changed world spawn at {}", current);
                return null;
            }
            pending = history.record(State.PLACED, saved.original, result.position, result.facing, result.placementId);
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
