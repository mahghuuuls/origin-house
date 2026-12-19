package com.mahghuuuls.originhouse.equipment;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mahghuuuls.originhouse.placement.PlacedTemplate;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.World;

/** The single-master, single-chest layout. Only captured endpoints participate. */
public final class FurnitureRepair {
    private static final String CORE = "colossalchests:colossal_chest";
    private static final String PORT = "colossalchests:interface";
    private static final String LINK = "storagenetwork:storage_kabel";
    private static final String MASTER = "storagenetwork:master";
    private final Map<BlockPos, Part> parts = new LinkedHashMap<>();
    private final List<Part> openings = new ArrayList<>();
    private Part master;
    private Part core;
    private Part link;
    private BlockPos origin;
    private Rotation turn;

    private static final class Part {
        final String block;
        final BlockPos local;
        final BlockPos pos;
        final NBTTagCompound source;

        Part(String block, BlockPos local, BlockPos pos, NBTTagCompound source) {
            this.block = block;
            this.local = local;
            this.pos = pos;
            this.source = source;
        }
    }

    public static boolean restore(World world, PlacedTemplate placed) {
        FurnitureRepair layout = new FurnitureRepair();
        placed.visit(layout::collect);
        if (layout.parts.isEmpty()) {
            return false;
        }
        layout.validate(placed.turn);
        Map<BlockPos, TileEntity> replacements = new LinkedHashMap<>();
        for (Part part : layout.parts.values()) {
            IBlockState state = world.getBlockState(part.pos);
            TileEntity tile = world.getTileEntity(part.pos);
            require(tile != null && part.block.equals(String.valueOf(state.getBlock().getRegistryName())),
                    "Missing equipment at " + part.pos);
            NBTTagCompound live = tile.writeToNBT(new NBTTagCompound());
            NBTTagCompound target = layout.correct(part.local, live);
            if (!target.equals(live)) {
                TileEntity updated = TileEntity.create(world, target);
                require(updated != null && updated.getClass() == tile.getClass() && part.pos.equals(updated.getPos()),
                        "Cannot restore " + part.pos);
                replacements.put(part.pos, updated);
            }
        }
        // Refresh cached links only after every replacement has been validated.
        replacements.forEach(world::setTileEntity);
        for (BlockPos pos : replacements.keySet()) {
            IBlockState state = world.getBlockState(pos);
            world.getTileEntity(pos).markDirty();
            world.notifyBlockUpdate(pos, state, state, 3);
        }
        return true;
    }

    void collect(String block, BlockPos local, BlockPos pos, NBTTagCompound source) {
        Part part = new Part(block, local, pos, source);
        String tile;
        switch (block) {
            case MASTER:
                require(master == null, "Multiple masters");
                master = part;
                tile = "storagenetwork:tilemaster";
                break;
            case LINK:
                require(link == null, "Multiple storage links");
                link = part;
                tile = "storagenetwork:tilekabellink";
                break;
            case "storagenetwork:kabel": tile = "storagenetwork:tilekabel"; break;
            case "storagenetwork:request": tile = "storagenetwork:tilerequest"; break;
            case CORE:
                require(core == null, "Multiple chest cores");
                core = part;
                openings.add(part);
                tile = CORE;
                break;
            case PORT:
                openings.add(part);
                tile = PORT;
                break;
            default: return;
        }
        require(tile.equals(source.getString("id")) && parts.put(local, part) == null,
                "Invalid captured tile for " + block);
    }

    void validate(Rotation rotation) {
        turn = rotation;
        require(master != null && core != null && link != null, "Incomplete storage network");
        int dimension = link.source.getCompoundTag("connectable").getCompoundTag("self").getInteger("Dim");
        for (Part part : parts.values()) {
            if (part == master || openings.contains(part)) {
                continue;
            }
            NBTTagCompound connection = part.source.getCompoundTag("connectable");
            NBTTagCompound self = connection.getCompoundTag("self");
            NBTTagCompound parent = connection.getCompoundTag("master");
            BlockPos base = read(self).subtract(part.local);
            require((origin == null || base.equals(origin)) && read(parent).equals(base.add(master.local))
                    && self.getInteger("Dim") == dimension && parent.getInteger("Dim") == dimension, "Inconsistent captured network");
            origin = base;
        }
        EnumFacing face = horizontal(link.source, "direction");
        require(face.getName().equals(link.source.getCompoundTag("itemStorage").getString("inventoryFace"))
                && openings.contains(parts.get(link.local.offset(face))), "Disconnected storage link");
        horizontal(core.source, "rotation");
        NBTTagCompound offset = core.source.getCompoundTag("renderOffset");
        for (String axis : new String[] {"x", "y", "z"}) {
            require(offset.hasKey(axis, 6) && Double.isFinite(offset.getDouble(axis)), "Invalid chest offset");
        }
        List<Part> remaining = new ArrayList<>(openings);
        NBTTagList list = locations(core.source);
        for (int i = 0; i < list.tagCount(); i++) {
            require(remaining.remove(opening(list.getCompoundTagAt(i))), "Unexpected chest interface");
        }
        require(remaining.isEmpty(), "Missing chest interface");
        for (Part port : openings) {
            if (port != core) {
                require(coords(port.source, "corePosition").equals(origin.add(core.local)), "Unrelated chest interface");
            }
        }
    }

    // Always read geometry from the capture and contents from the live tile, including after interruption.
    NBTTagCompound correct(BlockPos local, NBTTagCompound live) {
        Part part = parts.get(local);
        if (part == null) {
            return live;
        }
        require(part.source.getString("id").equals(live.getString("id")), "Changed tile at " + part.pos);
        NBTTagCompound target = live.copy();
        if (part == core) {
            target.setInteger("rotation", turn.rotate(horizontal(part.source, "rotation")).getIndex());
            NBTTagCompound vector = part.source.getCompoundTag("renderOffset").copy();
            Vec3i east = turn.rotate(EnumFacing.EAST).getDirectionVec();
            Vec3i south = turn.rotate(EnumFacing.SOUTH).getDirectionVec();
            double x = vector.getDouble("x");
            double z = vector.getDouble("z");
            vector.setDouble("x", x * east.getX() + z * south.getX());
            vector.setDouble("z", x * east.getZ() + z * south.getZ());
            target.setTag("renderOffset", vector);
            NBTTagCompound interfaces = part.source.getCompoundTag("interfaceLocations").copy();
            NBTTagList list = interfaces.getTagList("collection", 10);
            for (int i = 0; i < list.tagCount(); i++) {
                NBTTagCompound entry = list.getCompoundTagAt(i);
                entry.setIntArray("element", array(opening(entry).pos));
            }
            target.setTag("interfaceLocations", interfaces);
        } else if (PORT.equals(part.block)) {
            target.setIntArray("corePosition", array(core.pos));
        } else if (part != master) {
            NBTTagCompound connection = target.getCompoundTag("connectable");
            write(connection.getCompoundTag("self"), part.pos);
            write(connection.getCompoundTag("master"), master.pos);
            if (part == link) {
                EnumFacing face = turn.rotate(horizontal(part.source, "direction"));
                require(target.hasKey("itemStorage", 10), "Missing link settings");
                target.setInteger("direction", face.getIndex());
                target.getCompoundTag("itemStorage").setString("inventoryFace", face.getName());
            }
        }
        return target;
    }

    private Part opening(NBTTagCompound entry) {
        return parts.get(coords(entry, "element").subtract(origin));
    }

    private static NBTTagList locations(NBTTagCompound tag) {
        return tag.getCompoundTag("interfaceLocations").getTagList("collection", 10);
    }

    private static EnumFacing horizontal(NBTTagCompound tag, String key) {
        int index = tag.getInteger(key);
        require(tag.hasKey(key, 3) && index >= 2 && index <= 5, "Invalid " + key);
        return EnumFacing.byIndex(index);
    }

    private static BlockPos coords(NBTTagCompound tag, String key) {
        int[] xyz = tag.getIntArray(key);
        require(xyz.length == 3, "Invalid " + key);
        return new BlockPos(xyz[0], xyz[1], xyz[2]);
    }

    private static int[] array(BlockPos pos) {
        return new int[] {pos.getX(), pos.getY(), pos.getZ()};
    }

    private static BlockPos read(NBTTagCompound tag) {
        require(tag.hasKey("Dim", 3) && tag.hasKey("X", 3) && tag.hasKey("Y", 3) && tag.hasKey("Z", 3),
                "Missing network coordinates");
        return new BlockPos(tag.getInteger("X"), tag.getInteger("Y"), tag.getInteger("Z"));
    }

    private static void write(NBTTagCompound tag, BlockPos pos) {
        read(tag);
        tag.setInteger("Dim", 0);
        tag.setInteger("X", pos.getX());
        tag.setInteger("Y", pos.getY());
        tag.setInteger("Z", pos.getZ());
    }

    private static void require(boolean condition, String reason) {
        if (!condition) {
            throw new IllegalArgumentException(reason);
        }
    }
}