package com.mahghuuuls.originhouse.placement;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.block.material.Material;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;

/** Inclusive offsets from the spawn marker. Padding is distinct from declared work or access space. */
public final class Footprint {
    public final int minX;
    public final int minZ;
    public final int maxX;
    public final int maxZ;

    public Footprint(int minX, int minZ, int maxX, int maxZ) {
        this.minX = minX;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxZ = maxZ;
    }

    public Footprint rotate(Rotation turn) {
        switch (turn) {
            case CLOCKWISE_90: return new Footprint(-maxZ, minX, -minZ, maxX);
            case CLOCKWISE_180: return new Footprint(-maxX, -maxZ, -minX, -minZ);
            case COUNTERCLOCKWISE_90: return new Footprint(minZ, -maxX, maxZ, -minX);
            default: return this;
        }
    }

    static Footprint read(NBTTagCompound template, JsonObject declarations, BlockPos marker) {
        NBTTagList palette = template.getTagList("palette", 10);
        boolean[] solid = new boolean[palette.tagCount()];
        for (int i = 0; i < solid.length; i++) {
            solid[i] = NBTUtil.readBlockState(palette.getCompoundTagAt(i)).getMaterial() != Material.AIR;
        }
        return measure(template.getTagList("blocks", 10), solid, declarations, marker);
    }

    static Footprint measure(NBTTagList blocks, boolean[] solid, JsonObject declarations, BlockPos marker) {
        Bounds bounds = new Bounds(marker);
        for (int i = 0; i < blocks.tagCount(); i++) {
            NBTTagCompound entry = blocks.getCompoundTagAt(i);
            if (solid[entry.getInteger("state")]) {
                NBTTagList pos = entry.getTagList("pos", 3);
                bounds.include(pos.getIntAt(0), pos.getIntAt(2));
            }
        }
        for (String key : new String[] {"structure_space", "terrain_change", "clear"}) {
            bounds.boxes(declarations, key);
        }
        if (declarations.has("access")) {
            for (JsonElement access : declarations.getAsJsonArray("access")) {
                bounds.box(access.getAsJsonObject().getAsJsonArray("route"));
                bounds.boxes(access.getAsJsonObject(), "support");
            }
        }
        for (JsonElement entry : declarations.getAsJsonArray("markers")) {
            bounds.point(entry.getAsJsonObject().getAsJsonArray("pos"));
        }
        return new Footprint(bounds.x0 - marker.getX(), bounds.z0 - marker.getZ(),
                bounds.x1 - marker.getX(), bounds.z1 - marker.getZ());
    }

    private static final class Bounds {
        int x0, z0, x1, z1;

        Bounds(BlockPos marker) {
            x0 = x1 = marker.getX();
            z0 = z1 = marker.getZ();
        }

        void include(int x, int z) {
            x0 = Math.min(x0, x);
            z0 = Math.min(z0, z);
            x1 = Math.max(x1, x);
            z1 = Math.max(z1, z);
        }

        void point(JsonArray pos) {
            include(pos.get(0).getAsInt(), pos.get(2).getAsInt());
        }

        void box(JsonArray box) {
            point(box.get(0).getAsJsonArray());
            point(box.get(1).getAsJsonArray());
        }

        void boxes(JsonObject data, String key) {
            if (data.has(key)) {
                for (JsonElement entry : data.getAsJsonArray(key)) {
                    box(entry.getAsJsonArray());
                }
            }
        }
    }
}