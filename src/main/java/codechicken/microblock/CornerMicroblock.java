package codechicken.microblock;

import codechicken.lib.vec.Cuboid6;

/** A corner nook; implemented by {@link CornerMicroblockTrait}. */
public interface CornerMicroblock extends CommonMicroblock {

    /**
     * Sets the thickness in eighths and the absolute {@link codechicken.multipart.PartMap} slot. The stored shape holds
     * the slot relative to the first corner slot.
     */
    void setShape(int size, int slot);

    @Override
    Cuboid6 getBounds();

    @Override
    int getSlot();
}
