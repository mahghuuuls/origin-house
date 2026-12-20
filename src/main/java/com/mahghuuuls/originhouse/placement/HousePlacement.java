package com.mahghuuuls.originhouse.placement;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import com.google.gson.JsonParser;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import com.mahghuuuls.structureabstractions.api.RejectionReason;
import java.util.List;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import com.google.common.hash.Hashing;
import net.minecraft.nbt.NBTTagCompound;

import com.mahghuuuls.originhouse.config.HouseSettings;
import com.mahghuuuls.structureabstractions.api.MarkerPosition;
import com.mahghuuuls.structureabstractions.api.PlacementAnswer;
import com.mahghuuuls.structureabstractions.api.PlacementView;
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
    private Footprint footprint;
    private NBTTagCompound template;
    private String fingerprint = "-";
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
                    .allowDimensions(0).biomeCheck(StructureTypeSpec.BiomeCheck.FOOTPRINT)
                    .allowBiomes(settings.whitelist.toArray(new ResourceLocation[0]))
                    .denyBiomes(settings.blacklist.toArray(new ResourceLocation[0]))
                    .onlyOnRequest().rotations(Rotation.values())
                    .occurrenceLimit(1, StructureTypeSpec.LimitScope.SAVE).build());
        }
    }

    public void validate() {
        if (settings.template == null) {
            return;
        }
        error = settings.validateBiomes(ForgeRegistries.BIOMES::containsKey);
        if (error != null) {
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
        try {
            byte[] bytes = Files.readAllBytes(file.toPath());
            template = CompressedStreamTools.readCompressed(new ByteArrayInputStream(bytes));
            fingerprint = Hashing.sha256().hashBytes(bytes).toString();
            NBTTagList size = template.getTagList("size", 3);
            width = size.getIntAt(0);
            length = size.getIntAt(2);
            if (size.tagCount() != 3 || width <= 0 || length <= 0) {
                error = "Invalid template dimensions in " + file.getName();
                return;
            }
            File sidecar = new File(file.getParentFile(), file.getName().replaceFirst("[.]nbt$", ".sa.json"));
            try (Reader reader = Files.newBufferedReader(sidecar.toPath(), StandardCharsets.UTF_8)) {
                footprint = Footprint.read(template, new JsonParser().parse(reader).getAsJsonObject(), marker.pos());
            }
        } catch (IOException | RuntimeException failure) {
            error = "Cannot read footprint of " + settings.template + ": " + failure.getMessage();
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

    public String fingerprint() {
        return fingerprint;
    }

    private Result completed(MarkerPosition spawn, PlacementView view) {
        PlacedTemplate placed = error == null && view.template().equals(settings.template)
                ? new PlacedTemplate(template, view.anchor(), view.highestCorner(), view.rotation()) : null;
        return new Result(spawn.pos(), spawn.facing(), view.id(), null, placed);
    }

    public boolean disabled() {
        return settings.template == null && settings.error == null;
    }

    /** Only the saved request can prove completion. Never re-register or rebuild a missing template here. */
    public Result recover(WorldServer world) {
        PlacementAnswer answer = StructureAbstractionsApi.lookup(world, KEY);
        PlacementView view = answer.placement();
        if (answer.status() == PlacementAnswer.Status.UNRESOLVED && view != null
                && TYPE.equals(view.structureType()) && view.dimension() == 0) {
            BlockPos low = view.anchor();
            BlockPos high = view.highestCorner();
            if (bounded(low, high)) {
                for (int x = low.getX() >> 4; x <= high.getX() >> 4; x++) {
                    for (int z = low.getZ() >> 4; z <= high.getZ() >> 4; z++) {
                        if (world.getChunkProvider().isChunkGeneratedAt(x, z)) {
                            world.getChunkProvider().provideChunk(x, z);
                        }
                    }
                }
                answer = StructureAbstractionsApi.lookup(world, KEY);
                view = answer.placement();
            }
        }
        if (answer.status() != PlacementAnswer.Status.COMPLETED || view == null || !view.completed()
                || !TYPE.equals(view.structureType()) || view.dimension() != 0) {
            return refused(answer);
        }
        MarkerPosition spawn = uniqueSpawn(answer.markers());
        if (spawn == null || !inside(spawn.pos(), view.anchor(), view.highestCorner())) {
            return new Result(null, null, view.id(), "Missing or inconsistent saved spawn marker");
        }
        return completed(spawn, view);
    }

    /** A terminal decision may still need to exclude a partial footprint. Never reopen the request. */
    public BlockPos[] unfinishedBounds(WorldServer world) {
        PlacementAnswer answer = StructureAbstractionsApi.lookup(world, KEY);
        PlacementView view = answer.placement();
        if (view != null && TYPE.equals(view.structureType()) && view.dimension() == 0
                && (answer.status() == PlacementAnswer.Status.UNRESOLVED
                || answer.status() == PlacementAnswer.Status.SUSPENDED)) {
            return new BlockPos[] {view.anchor(), view.highestCorner()};
        }
        return null;
    }

    static boolean bounded(BlockPos low, BlockPos high) {
        // Cap recovery I/O even when the saved corners are corrupt.
        long width = 1L + (high.getX() >> 4) - (low.getX() >> 4);
        long length = 1L + (high.getZ() >> 4) - (low.getZ() >> 4);
        return low.getX() <= high.getX() && low.getZ() <= high.getZ()
                && low.getX() >= -30000000 && high.getX() < 30000000
                && low.getZ() >= -30000000 && high.getZ() < 30000000 && width * length <= 256;
    }

    private static boolean inside(BlockPos pos, BlockPos low, BlockPos high) {
        return low.getX() <= pos.getX() && pos.getX() <= high.getX()
                && low.getY() <= pos.getY() && pos.getY() <= high.getY()
                && low.getZ() <= pos.getZ() && pos.getZ() <= high.getZ();
    }

    public HouseSettings settings() {
        return settings;
    }

    public Footprint footprint() {
        return footprint;
    }

    public String unavailable(WorldServer world) {
        if (error != null || marker == null) {
            return error == null ? "No template selected" : error;
        }
        PlacementAnswer previous = StructureAbstractionsApi.lookup(world, KEY);
        if (previous.status() != PlacementAnswer.Status.NOT_FOUND) {
            return "Existing placement: " + previous.status() + " " + previous.text();
        }
        return null;
    }

    public Result place(WorldServer world, BlockPos target, Rotation turn) {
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
        if (answer.status() == PlacementAnswer.Status.REJECTED && answer.rejectionReason() != null
                && answer.rejectionReason() != RejectionReason.DIMENSION && answer.rejectionReason() != RejectionReason.LIMIT
                && answer.rejectionReason() != RejectionReason.INVALID) {
            return Result.rejection(answer.text());
        }
        if (answer.status() != PlacementAnswer.Status.COMPLETED) {
            return refused(answer);
        }
        MarkerPosition landed = uniqueSpawn(answer.markers());
        if (landed == null || landed.pos().getX() != target.getX() || landed.pos().getZ() != target.getZ()
                || landed.facing() != turn.rotate(marker.facing())) {
            return new Result(null, null, answer.placement().id(), "Unexpected transformed spawn marker");
        }
        return completed(landed, answer.placement());
    }

    private static Result refused(PlacementAnswer answer) {
        PlacementView view = answer.placement();
        return new Result(null, null, view == null ? -1 : view.id(), answer.status() + " " + answer.text());
    }

    public static final class Result {
        public final BlockPos position;
        public final EnumFacing facing;
        public final long placementId;
        public final String failure;

        public final boolean retryable;
        private final String coverage;

        public Result withCoverage(String detail) {
            return new Result(position, facing, placementId, failure, placed, retryable, detail);
        }

        public String describeFailure(String reason) {
            return coverage == null ? reason : coverage + " " + reason;
        }

        public static Result rejection(String failure) {
            return new Result(null, null, -1, failure, null, true);
        }

        public Result(String failure) {
            this(null, null, -1, failure);
        }

        public final PlacedTemplate placed;

        private Result(BlockPos position, EnumFacing facing, long placementId, String failure) {
            this(position, facing, placementId, failure, null);
        }

        private Result(BlockPos position, EnumFacing facing, long placementId, String failure, PlacedTemplate placed) {
            this(position, facing, placementId, failure, placed, false);
        }

        private Result(BlockPos position, EnumFacing facing, long placementId, String failure, PlacedTemplate placed,
                       boolean retryable) {
            this(position, facing, placementId, failure, placed, retryable, null);
        }

        private Result(BlockPos position, EnumFacing facing, long placementId, String failure, PlacedTemplate placed,
                       boolean retryable, String coverage) {
            this.coverage = coverage;
            this.retryable = retryable;
            this.placed = placed;
            this.position = position;
            this.facing = facing;
            this.placementId = placementId;
            this.failure = failure;
        }
    }
}
