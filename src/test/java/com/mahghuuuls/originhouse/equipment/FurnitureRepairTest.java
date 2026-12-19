package com.mahghuuuls.originhouse.equipment;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FurnitureRepairTest {
    private final FurnitureRepair layout = new FurnitureRepair();
    private final BlockPos master = BlockPos.ORIGIN;
    private final BlockPos link = master.east();
    private final BlockPos core = link.east();

    private static NBTTagCompound tile(String name) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("id", name);
        return tag;
    }

    private static NBTTagCompound point(int x) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("Dim", 0);
        tag.setInteger("X", x);
        tag.setInteger("Y", 40);
        tag.setInteger("Z", 10);
        return tag;
    }

    @Test
    void absoluteTargetsPreserveLiveContentsOnRetry() {
        BlockPos base = new BlockPos(-16, 65, 15);
        layout.collect("storagenetwork:master", master, base, tile("storagenetwork:tilemaster"));
        NBTTagCompound cable = tile("storagenetwork:tilekabellink");
        cable.setInteger("direction", 5);
        NBTTagCompound connection = new NBTTagCompound();
        connection.setTag("self", point(11));
        connection.setTag("master", point(10));
        cable.setTag("connectable", connection);
        NBTTagCompound storage = new NBTTagCompound();
        storage.setString("inventoryFace", "east");
        cable.setTag("itemStorage", storage);
        layout.collect("storagenetwork:storage_kabel", link, base.south(), cable);
        NBTTagCompound chest = tile("colossalchests:colossal_chest");
        chest.setInteger("rotation", 2);
        NBTTagCompound offset = new NBTTagCompound();
        offset.setDouble("x", 0.5);
        offset.setDouble("y", -0.5);
        offset.setDouble("z", -0.5);
        chest.setTag("renderOffset", offset);
        NBTTagCompound locations = new NBTTagCompound();
        NBTTagList list = new NBTTagList();
        NBTTagCompound entry = new NBTTagCompound();
        entry.setIntArray("element", new int[] {12, 40, 10});
        list.appendTag(entry);
        locations.setTag("collection", list);
        chest.setTag("interfaceLocations", locations);
        layout.collect("colossalchests:colossal_chest", core, base.south(2), chest);
        NBTTagCompound furnace = tile("minecraft:furnace");
        layout.collect("minecraft:furnace", core.east(), base.south(3), furnace);
        layout.validate(Rotation.CLOCKWISE_90);
        assertSame(furnace, layout.correct(core.east(), furnace));
        NBTTagCompound result = layout.correct(link, cable);
        assertEquals("south", result.getCompoundTag("itemStorage").getString("inventoryFace"));
        assertEquals(3, result.getInteger("direction"));
        assertEquals(16, result.getCompoundTag("connectable").getCompoundTag("self").getInteger("Z"));
        assertEquals(-16, result.getCompoundTag("connectable").getCompoundTag("master").getInteger("X"));
        assertEquals(result, layout.correct(link, result));
        NBTTagCompound moved = layout.correct(core, chest);
        assertEquals(5, moved.getInteger("rotation"));
        assertEquals(0.5, moved.getCompoundTag("renderOffset").getDouble("z"));
        assertArrayEquals(new int[] {-16, 65, 17}, moved.getCompoundTag("interfaceLocations")
                .getTagList("collection", 10).getCompoundTagAt(0).getIntArray("element"));
        NBTTagList items = new NBTTagList();
        items.appendTag(tile("minecraft:apple"));
        moved.setTag("items", items);
        assertEquals(moved.copy(), layout.correct(core, moved));
        NBTTagCompound request = tile("storagenetwork:tilerequest");
        NBTTagCompound pair = new NBTTagCompound();
        pair.setTag("self", point(9));
        pair.setTag("master", point(10));
        request.setTag("connectable", pair);
        layout.collect("storagenetwork:request", master.west(), base.north(), request);
        layout.validate(Rotation.NONE);
        pair.getCompoundTag("self").setInteger("Dim", 1);
        pair.getCompoundTag("master").setInteger("Dim", 1);
        assertThrows(IllegalArgumentException.class, () -> layout.validate(Rotation.NONE));
        pair.getCompoundTag("self").setInteger("Dim", 0);
        pair.getCompoundTag("master").setInteger("Dim", 0);
        layout.validate(Rotation.NONE);
        cable.setInteger("direction", 99);
        assertThrows(IllegalArgumentException.class, () -> layout.validate(Rotation.NONE));
    }

    @Test
    void rejectsUnprovenAssociationsAndIgnoresPreservedTiles() {
        NBTTagCompound other = tile("minecraft:furnace");
        assertSame(other, layout.correct(core, other));
        assertThrows(IllegalArgumentException.class, () ->
                layout.collect("storagenetwork:master", master, master, other));
        FurnitureRepair ambiguous = new FurnitureRepair();
        NBTTagCompound tag = tile("storagenetwork:tilemaster");
        ambiguous.collect("storagenetwork:master", master, master, tag);
        assertThrows(IllegalArgumentException.class, () ->
                ambiguous.collect("storagenetwork:master", link, link, tag));
    }
}