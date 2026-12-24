package codechicken.microblock;

import codechicken.lib.vec.Cuboid6;

/** Java mixin trait behind {@link CornerMicroblock}. Registered by name; never load this class directly. */
public abstract class CornerMicroblockTrait extends CommonMicroblockTrait implements CornerMicroblock {

    @Override
    public void setShape(int size, int slot) {
        CornerMicroblockTraitLogic.setShape(this, size, slot);
    }

    @Override
    public CommonMicroClass microClass() {
        return CornerMicroClass.INSTANCE;
    }

    @Override
    public Cuboid6 getBounds() {
        return CornerMicroblockTraitLogic.getBounds(this);
    }

    @Override
    public int getSlot() {
        return CornerMicroblockTraitLogic.getSlot(this);
    }
}
