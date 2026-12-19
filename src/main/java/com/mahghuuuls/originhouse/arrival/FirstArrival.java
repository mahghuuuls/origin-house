package com.mahghuuuls.originhouse.arrival;

import java.io.IOException;
import java.nio.file.Path;
import java.util.function.Supplier;

import org.apache.logging.log4j.LogManager;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;

public final class FirstArrival {
    private final Supplier<BlockPos[]> exclusion;
    private final BlockPos marker;
    private final EnumFacing facing;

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
        return ArrivalSafety.safe(world, pos);
    }

    public void joined(EntityPlayerMP player, WorldServer world) {
        if (player instanceof FakePlayer) {
            return;
        }
        Path directory = world.getSaveHandler().getWorldDirectory().toPath().resolve("playerdata");
        try {
            Visits.joined(directory, player.getUniqueID());
        } catch (IOException error) {
            LogManager.getLogger("Origin House").warn("Could not record visit for {}", player.getUniqueID(), error);
        }
    }

    public void load(PlayerEvent.LoadFromFile event, WorldServer world) {
        if (!(event.getEntityPlayer() instanceof EntityPlayerMP) || event.getEntityPlayer() instanceof FakePlayer) {
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) event.getEntityPlayer();
        boolean returningHost = player.getName().equals(world.getMinecraftServer().getServerOwner())
                && world.getWorldInfo().getPlayerNBTTagCompound() != null;
        if (player.dimension != 0 || !Visits.first(event.getPlayerDirectory().toPath(), player.getUniqueID(), returningHost)) {
            return;
        }
        if (exclusion != null) {
            BlockPos[] box = exclusion.get();
            if (box != null) {
                avoidPartialHouse(player, world, box);
            }
            return;
        }
        BlockPos destination = ArrivalSafety.nearest(marker, candidate -> safe(world, candidate));
        if (destination == null) {
            LogManager.getLogger("Origin House").warn("No safe arrival near {}. Keeping vanilla arrival", marker);
            return;
        }
        player.setLocationAndAngles(destination.getX() + 0.5, destination.getY(), destination.getZ() + 0.5,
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
