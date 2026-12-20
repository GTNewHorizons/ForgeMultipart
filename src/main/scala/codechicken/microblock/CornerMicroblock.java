package codechicken.microblock;

import codechicken.lib.vec.Cuboid6;

/** A corner nook; implemented by {@link CornerMicroblockTrait}. */
public interface CornerMicroblock extends CommonMicroblock {

    void setShape(int size, int slot);

    @Override
    CornerMicroClass$ microClass();

    @Override
    Cuboid6 getBounds();

    @Override
    int getSlot();
}
