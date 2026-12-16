package com.mahghuuuls.originhouse.arrival;

import java.io.File;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import net.minecraft.init.Blocks;
import org.apache.logging.log4j.LogManager;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;

public final class FirstArrival {
    private final Supplier<BlockPos[]> exclusion;
    private final BlockPos marker;
    private final EnumFacing facing;
    private final Set<UUID> arrivals = new HashSet<>();

    public FirstArrival(BlockPos marker, EnumFacing facing) {
        this(marker, facing, null);
    }

    public static FirstArrival avoiding(Supplier<BlockPos[]> exclusion) {
        return new FirstArrival(null, null, exclusion);
    }

    private FirstArrival(BlockPos marker, EnumFacing facing, Supplier<BlockPos[]> exclusion) {
        this.exclusion = exclusion;
        this.marker = marker;
        this.facing = facing;
    }

    public static boolean safe(WorldServer world, BlockPos pos) {
        if (pos.getY() <= 0 || pos.getY() + 1 >= world.getHeight() || !world.getWorldBorder().contains(pos)) {
            return false;
        }
        AxisAlignedBB body = new AxisAlignedBB(pos.getX() + 0.2, pos.getY(), pos.getZ() + 0.2,
                pos.getX() + 0.8, pos.getY() + 1.8, pos.getZ() + 0.8);
        return world.getBlockState(pos.down()).isSideSolid(world, pos.down(), EnumFacing.UP)
                && world.getCollisionBoxes(null, body).isEmpty() && !world.containsAnyLiquid(body)
                && !world.isFlammableWithin(body.grow(0, 0.01, 0))
                && world.getBlockState(pos.down()).getBlock() != Blocks.MAGMA
                && world.getBlockState(pos.down()).getBlock() != Blocks.CACTUS
                && world.getBlockState(pos).getBlock() != Blocks.CACTUS
                && world.getBlockState(pos.up()).getBlock() != Blocks.CACTUS;
    }

    public void load(PlayerEvent.LoadFromFile event, WorldServer world) {
        if (!(event.getEntityPlayer() instanceof EntityPlayerMP) || event.getEntityPlayer() instanceof FakePlayer) {
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) event.getEntityPlayer();
        File data = new File(event.getPlayerDirectory(), event.getPlayerUUID() + ".dat");
        boolean returningHost = player.getName().equals(world.getMinecraftServer().getServerOwner())
                && world.getWorldInfo().getPlayerNBTTagCompound() != null;
        if (player.dimension != 0 || returningHost || !Files.notExists(data.toPath())
                || !arrivals.add(player.getUniqueID())) {
            return;
        }
        if (exclusion != null) {
            BlockPos[] box = exclusion.get();
            if (box != null) {
                avoidPartialHouse(player, world, box);
            }
            return;
        }
        if (!safe(world, marker)) {
            return;
        }
        player.setLocationAndAngles(marker.getX() + 0.5, marker.getY(), marker.getZ() + 0.5,
                facing.getHorizontalAngle(), 0);
    }

    private static void avoidPartialHouse(EntityPlayerMP player, WorldServer world, BlockPos[] box) {
        BlockPos vanilla = player.getPosition();
        if (!PartialFootprint.contains(box, vanilla)) {
            return;
        }
        BlockPos outside = PartialFootprint.find(box, vanilla, column -> {
            if (!world.getWorldBorder().contains(column)) {
                return null;
            }
            BlockPos surface = world.getHeight(column);
            return safe(world, surface) ? surface : null;
        });
        if (outside == null) {
            LogManager.getLogger("Origin House").warn("No safe ground outside unfinished house within 16 blocks of {}. Keeping vanilla arrival", vanilla);
            return;
        }
        player.setLocationAndAngles(outside.getX() + 0.5, outside.getY(), outside.getZ() + 0.5,
                player.rotationYaw, player.rotationPitch);
        LogManager.getLogger("Origin House").info("Avoided unfinished house at {}. First arrival moved to {}", vanilla, outside);
    }
}
