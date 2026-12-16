package com.mahghuuuls.originhouse.placement;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.List;

import com.mahghuuuls.originhouse.config.HouseSettings;
import com.mahghuuuls.structureabstractions.api.MarkerPosition;
import com.mahghuuuls.structureabstractions.api.PlacementAnswer;
import com.mahghuuuls.structureabstractions.api.RequiredChunks;
import com.mahghuuuls.structureabstractions.api.StructureAbstractionsApi;
import com.mahghuuuls.structureabstractions.api.StructureRegistrationEvent;
import com.mahghuuuls.structureabstractions.api.StructureTypeSpec;
import com.mahghuuuls.structureabstractions.api.TypeStatus;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public final class HousePlacement {
    private static final ResourceLocation TYPE = new ResourceLocation("originhouse", "house");
    private static final String KEY = "originhouse:start";
    private final HouseSettings settings;
    private final File directory;
    private int width;
    private int length;
    private String error;
    private MarkerPosition marker;

    public HousePlacement(HouseSettings settings, File configDirectory) {
        this.settings = settings;
        directory = new File(configDirectory, "structureabstractions/templates");
        error = settings.error;
    }

    @SubscribeEvent
    public void register(StructureRegistrationEvent event) {
        if (settings.template != null) {
            event.register(TYPE, StructureTypeSpec.builder().packTemplate(settings.template)
                    .allowDimensions(0).onlyOnRequest().rotations(Rotation.values())
                    .occurrenceLimit(1, StructureTypeSpec.LimitScope.SAVE).build());
        }
    }

    public void validate() {
        if (settings.template == null) {
            return;
        }
        TypeStatus status = StructureAbstractionsApi.typeStatus(TYPE);
        if (status.state() != TypeStatus.State.ENABLED) {
            error = settings.template + " unavailable: " + status.reasons();
            return;
        }
        marker = uniqueSpawn(StructureAbstractionsApi.templateMarkers(TYPE).get(settings.template));
        if (marker == null) {
            error = settings.template + " needs exactly one spawn marker";
            return;
        }
        // The provider exposes local marker coordinates but its request takes the rotated minimum corner.
        File file = new File(new File(directory, settings.template.getNamespace()), settings.template.getPath() + ".nbt");
        try (FileInputStream input = new FileInputStream(file)) {
            NBTTagList size = CompressedStreamTools.readCompressed(input).getTagList("size", 3);
            width = size.getIntAt(0);
            length = size.getIntAt(2);
            if (size.tagCount() != 3 || width <= 0 || length <= 0) {
                error = "Invalid template dimensions in " + file.getName();
            }
        } catch (IOException | RuntimeException failure) {
            error = "Cannot read dimensions of " + settings.template + ": " + failure.getMessage();
        }
    }

    static MarkerPosition uniqueSpawn(List<MarkerPosition> markers) {
        MarkerPosition found = null;
        if (markers != null) {
            for (MarkerPosition candidate : markers) {
                if ("spawn".equals(candidate.name())) {
                    if (found != null) {
                        return null;
                    }
                    found = candidate;
                }
            }
        }
        return found;
    }

    static BlockPos corner(BlockPos target, BlockPos local, int width, int length, Rotation turn) {
        int x = local.getX();
        int z = local.getZ();
        switch (turn) {
            case CLOCKWISE_90: return target.add(z + 1 - length, 0, -x);
            case CLOCKWISE_180: return target.add(x + 1 - width, 0, z + 1 - length);
            case COUNTERCLOCKWISE_90: return target.add(-z, 0, x + 1 - width);
            default: return target.add(-x, 0, -z);
        }
    }

    public boolean disabled() {
        return settings.template == null && settings.error == null;
    }

    public Result place(WorldServer world, BlockPos target, Rotation turn) {
        if (error != null || marker == null) {
            return new Result(error == null ? "No template selected" : error);
        }
        PlacementAnswer previous = StructureAbstractionsApi.lookup(world, KEY);
        if (previous.status() != PlacementAnswer.Status.NOT_FOUND) {
            return new Result("Existing placement: " + previous.status() + " " + previous.text());
        }
        BlockPos anchor = corner(target, marker.pos(), width, length, turn);
        RequiredChunks range = StructureAbstractionsApi.requiredChunks(TYPE, anchor.getX(), anchor.getZ(), turn);
        if (range == null) {
            return new Result("Unavailable template or rotation");
        }
        for (int x = range.minChunkX(); x <= range.generateMaxChunkX(); x++) {
            for (int z = range.minChunkZ(); z <= range.generateMaxChunkZ(); z++) {
                world.getChunkProvider().provideChunk(x, z);
            }
        }
        PlacementAnswer answer = StructureAbstractionsApi.request(world, TYPE, anchor.getX(), anchor.getZ(), turn, KEY);
        if (answer.status() != PlacementAnswer.Status.COMPLETED) {
            return new Result(answer.status() + " " + answer.text());
        }
        MarkerPosition landed = uniqueSpawn(answer.markers());
        if (landed == null || landed.pos().getX() != target.getX() || landed.pos().getZ() != target.getZ()
                || landed.facing() != turn.rotate(marker.facing())) {
            return new Result("Unexpected transformed spawn marker");
        }
        return new Result(landed.pos(), landed.facing(), answer.placement().id());
    }

    public static final class Result {
        public final BlockPos position;
        public final EnumFacing facing;
        public final long placementId;
        public final String failure;

        private Result(String failure) {
            this(null, null, -1, failure);
        }

        private Result(BlockPos position, EnumFacing facing, long placementId) {
            this(position, facing, placementId, null);
        }

        private Result(BlockPos position, EnumFacing facing, long placementId, String failure) {
            this.position = position;
            this.facing = facing;
            this.placementId = placementId;
            this.failure = failure;
        }
    }
}
