package com.mahghuuuls.originhouse.arrival;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

import net.minecraft.util.math.BlockPos;

final class PartialFootprint {
    private static final int RADIUS = 16;
    private static final List<BlockPos> OFFSETS = nearbyColumns();

    private PartialFootprint() {}

    static boolean contains(BlockPos[] box, BlockPos pos) {
        return pos.getX() >= box[0].getX() && pos.getX() <= box[1].getX()
                && pos.getZ() >= box[0].getZ() && pos.getZ() <= box[1].getZ();
    }

    static BlockPos find(BlockPos[] box, BlockPos vanilla, Function<BlockPos, BlockPos> safeSurface) {
        for (BlockPos offset : OFFSETS) {
            BlockPos column = vanilla.add(offset);
            if (!contains(box, column)) {
                BlockPos surface = safeSurface.apply(column);
                if (surface != null) {
                    return surface;
                }
            }
        }
        return null;
    }

    private static List<BlockPos> nearbyColumns() {
        List<BlockPos> offsets = new ArrayList<>();
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                if (dx * dx + dz * dz <= RADIUS * RADIUS) {
                    offsets.add(new BlockPos(dx, 0, dz));
                }
            }
        }
        offsets.sort(Comparator.comparingInt(p -> p.getX() * p.getX() + p.getZ() * p.getZ()));
        return offsets;
    }
}
