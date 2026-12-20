package codechicken.microblock;

import codechicken.lib.vec.Cuboid6;
import codechicken.multipart.TEdgePart;

/** An edge strip; implemented by {@link EdgeMicroblockTrait}. */
public interface EdgeMicroblock extends CommonMicroblock, TEdgePart {

    void setShape(int size, int slot);

    @Override
    EdgeMicroClass$ microClass();

    @Override
    Cuboid6 getBounds();

    @Override
    int getSlot();
}
