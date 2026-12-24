package codechicken.microblock;

import codechicken.lib.vec.Cuboid6;

/** Java mixin trait behind {@link FaceMicroblock}. Registered by name; never load this class directly. */
public abstract class FaceMicroblockTrait extends CommonMicroblockTrait implements FaceMicroblock {

    @Override
    public CommonMicroClass microClass() {
        return FaceMicroClass.INSTANCE;
    }

    @Override
    public Cuboid6 getBounds() {
        return FaceMicroblockTraitLogic.getBounds(this);
    }

    @Override
    public boolean solid(int side) {
        return FaceMicroblockTraitLogic.solid(this, side);
    }
}
