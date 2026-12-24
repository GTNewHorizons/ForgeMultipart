package codechicken.microblock;

import java.util.List;

import codechicken.lib.vec.Cuboid6;

/** Java mixin trait behind {@link CommonMicroblock}. Registered by name; never load this class directly. */
public abstract class CommonMicroblockTrait extends TMicroOcclusionTrait implements CommonMicroblock {

    @Override
    public int getSlot() {
        return MicroblockTraitLogic.getSlot(this);
    }

    @Override
    public int getSlotMask() {
        return MicroblockTraitLogic.getSlotMask(this);
    }

    @Override
    public List<Cuboid6> getPartialOcclusionBoxes() {
        return MicroblockTraitLogic.getPartialOcclusionBoxes(this);
    }

    @Override
    public int itemClassID() {
        return MicroblockTraitLogic.itemClassID(this);
    }
}
