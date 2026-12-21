package codechicken.microblock;

import codechicken.lib.vec.Cuboid6;
import codechicken.multipart.TEdgePart;

/** An edge strip; implemented by {@link EdgeMicroblockTrait}. */
public interface EdgeMicroblock extends CommonMicroblock, TEdgePart {

    /**
     * Sets the thickness in eighths and the absolute {@link codechicken.multipart.PartMap} slot. The stored shape holds
     * the slot relative to the first edge slot.
     */
    void setShape(int size, int slot);

    @Override
    Cuboid6 getBounds();

    @Override
    int getSlot();
}
