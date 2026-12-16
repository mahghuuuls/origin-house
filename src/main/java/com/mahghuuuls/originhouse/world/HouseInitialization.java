package com.mahghuuuls.originhouse.world;

import java.io.IOException;

import com.mahghuuuls.originhouse.arrival.FirstArrival;
import com.mahghuuuls.originhouse.placement.HousePlacement;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class HouseInitialization {
    private static final Logger LOG = LogManager.getLogger("Origin House");

    private HouseInitialization() {}

    static boolean eligible(boolean newOverworld, boolean noHistory) {
        return newOverworld && noHistory;
    }

    public static FirstArrival start(WorldServer world, boolean fresh, HousePlacement placement) {
        HouseHistory history = new HouseHistory(world.getSaveHandler().getWorldDirectory().toPath());
        if (!eligible(fresh, history.absent())) {
            LOG.info("Skipping house generation in an existing world");
            return null;
        }
        BlockPos original = world.getSpawnPoint();
        try {
            if (placement.disabled()) {
                history.record("skipped", original, null, null, -1);
                LOG.info("No template selected. Keeping vanilla spawn at {}", original);
                return null;
            }
            history.record("started", original, null, null, -1);
            HousePlacement.Result result = placement.place(world, original, Rotation.CLOCKWISE_90);
            if (result.failure != null || !FirstArrival.safe(world, result.position)) {
                history.record("fallback", original, null, null, result.placementId);
                LOG.warn("Keeping original spawn at {}: {}", original,
                        result.failure == null ? "unsafe spawn marker" : result.failure);
                return null;
            }
            history.record("placed", original, result.position, result.facing, result.placementId);
            world.setSpawnPoint(result.position);
            LOG.info("Completed house {} at tick {} with {} players. Spawn {} facing {}", result.placementId,
                    world.getMinecraftServer().getTickCounter(), world.playerEntities.size(), result.position, result.facing);
            return new FirstArrival(result.position, result.facing);
        } catch (IOException failure) {
            LOG.error("Could not persist house initialization. Keeping original spawn at " + original, failure);
            return null;
        }
    }
}
