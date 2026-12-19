package com.mahghuuuls.originhouse.placement;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;

/** Original block data paired with the provider's confirmed transform. */
public final class PlacedTemplate {
    private final NBTTagCompound template;
    private final BlockPos low;
    private final BlockPos high;
    public final Rotation turn;

    public PlacedTemplate(NBTTagCompound template, BlockPos low, BlockPos high, Rotation turn) {
        this.template = template;
        this.low = low;
        this.high = high;
        this.turn = turn;
    }

    public interface Visitor {
        void accept(String block, BlockPos local, BlockPos position, NBTTagCompound original);
    }

    public void visit(Visitor visitor) {
        NBTTagList size = template.getTagList("size", 3);
        int width = size.getIntAt(0);
        int height = size.getIntAt(1);
        int length = size.getIntAt(2);
        boolean swap = turn == Rotation.CLOCKWISE_90 || turn == Rotation.COUNTERCLOCKWISE_90;
        if (!high.equals(low.add((swap ? length : width) - 1, height - 1, (swap ? width : length) - 1))) {
            throw new IllegalArgumentException("Template bounds changed");
        }
        NBTTagList blocks = template.getTagList("blocks", 10);
        NBTTagList palette = template.getTagList("palette", 10);
        for (int i = 0; i < blocks.tagCount(); i++) {
            NBTTagCompound entry = blocks.getCompoundTagAt(i);
            NBTTagList pos = entry.getTagList("pos", 3);
            BlockPos local = new BlockPos(pos.getIntAt(0), pos.getIntAt(1), pos.getIntAt(2));
            if (pos.tagCount() != 3 || local.getX() < 0 || local.getX() >= width
                    || local.getY() < 0 || local.getY() >= height || local.getZ() < 0 || local.getZ() >= length) {
                throw new IllegalArgumentException("Invalid local coordinates");
            }
            BlockPos position = low.subtract(HousePlacement.corner(BlockPos.ORIGIN, local, width, length, turn))
                    .up(local.getY());
            String block = palette.getCompoundTagAt(entry.getInteger("state")).getString("Name");
            visitor.accept(block, local, position, entry.getCompoundTag("nbt"));
        }
    }
}
