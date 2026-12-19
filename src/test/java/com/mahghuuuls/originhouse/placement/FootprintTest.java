package com.mahghuuuls.originhouse.placement;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagInt;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FootprintTest {
    private NBTTagCompound block(int state, int x, int z) {
        NBTTagCompound block = new NBTTagCompound();
        block.setInteger("state", state);
        NBTTagList pos = new NBTTagList();
        for (int n : new int[] {x, 1, z}) {
            pos.appendTag(new NBTTagInt(n));
        }
        block.setTag("pos", pos);
        return block;
    }

    @Test
    void enclosesDeclaredWorkAndAccessButNotPreserveOrAir() {
        NBTTagList blocks = new NBTTagList();
        blocks.appendTag(block(0, 0, 0));
        blocks.appendTag(block(1, 2, 6));
        JsonObject json = new JsonParser().parse("{markers:[{pos:[5,1,5]},{pos:[5,0,1]}],"
                + "access:[{route:[[4,1,5],[7,1,5]],support:[[[4,0,5],[4,0,9]]]}],"
                + "preserve:[[[0,0,0],[10,0,10]]]}").getAsJsonObject();
        Footprint f = Footprint.measure(blocks, new boolean[] {false, true}, json, new BlockPos(5, 1, 5));
        assertArrayEquals(new int[] {-3, -4, 2, 4}, coords(f));
        assertArrayEquals(new int[] {-4, -3, 4, 2}, coords(f.rotate(Rotation.CLOCKWISE_90)));
        assertArrayEquals(new int[] {-2, -4, 3, 4}, coords(f.rotate(Rotation.CLOCKWISE_180)));
        assertArrayEquals(new int[] {-4, -2, 4, 3}, coords(f.rotate(Rotation.COUNTERCLOCKWISE_90)));
    }

    private int[] coords(Footprint f) {
        return new int[] {f.minX, f.minZ, f.maxX, f.maxZ};
    }
}