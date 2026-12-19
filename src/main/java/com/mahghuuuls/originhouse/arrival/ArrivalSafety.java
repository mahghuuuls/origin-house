package com.mahghuuuls.originhouse.arrival;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.border.WorldBorder;

final class ArrivalSafety {
    private static final List<BlockPos> OFFSETS = offsets();

    private ArrivalSafety() {}

    private static List<BlockPos> offsets() {
        List<BlockPos> result = new ArrayList<>();
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                if (x * x + z * z <= 16) {
                    for (int y = -2; y <= 2; y++) {
                        result.add(new BlockPos(x, y, z));
                    }
                }
            }
        }
        result.sort(Comparator.comparingInt((BlockPos p) -> p.getY() == 0 ? 0 : 1)
                .thenComparingDouble(p -> p.distanceSq(BlockPos.ORIGIN)));
        return result;
    }

    static BlockPos nearest(BlockPos marker, Predicate<BlockPos> safe) {
        for (BlockPos offset : OFFSETS) {
            BlockPos pos = marker.add(offset);
            if (safe.test(pos)) {
                return pos;
            }
        }
        return null;
    }

    static boolean inside(WorldBorder border, AxisAlignedBB body) {
        return body.minX >= border.minX() && body.maxX <= border.maxX()
                && body.minZ >= border.minZ() && body.maxZ <= border.maxZ();
    }

    static boolean safe(WorldServer world, BlockPos pos) {
        if (pos.getY() <= 0 || pos.getY() + 1 >= world.getHeight()) {
            return false;
        }
        AxisAlignedBB body = new AxisAlignedBB(pos.getX() + 0.2, pos.getY(), pos.getZ() + 0.2,
                pos.getX() + 0.8, pos.getY() + 1.8, pos.getZ() + 0.8);
        if (!inside(world.getWorldBorder(), body)) {
            return false;
        }
        BlockPos below = pos.down();
        Block floor = world.getBlockState(below).getBlock();
        return floor != Blocks.MAGMA && floor != Blocks.CACTUS
                && world.getBlockState(below).isSideSolid(world, below, net.minecraft.util.EnumFacing.UP)
                && world.getBlockState(pos).getBlock() != Blocks.CACTUS
                && world.getBlockState(pos.up()).getBlock() != Blocks.CACTUS
                && world.getCollisionBoxes(null, body).isEmpty()
                && !world.containsAnyLiquid(body)
                && !world.isFlammableWithin(body.grow(0, 0.01, 0));
    }
}