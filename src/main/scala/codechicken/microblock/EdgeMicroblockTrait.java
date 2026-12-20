package codechicken.microblock;

import codechicken.lib.vec.Cuboid6;

/** Java mixin trait behind {@link EdgeMicroblock}. Registered by name; never load this class directly. */
public abstract class EdgeMicroblockTrait extends CommonMicroblockTrait implements EdgeMicroblock {

    @Override
    public void setShape(int size, int slot) {
        EdgeMicroblockTraitLogic.setShape(this, size, slot);
    }

    @Override
    public EdgeMicroClass$ microClass() {
        return EdgeMicroClass$.MODULE$;
    }

    @Override
    public Cuboid6 getBounds() {
        return EdgeMicroblockTraitLogic.getBounds(this);
    }

    @Override
    public int getSlot() {
        return EdgeMicroblockTraitLogic.getSlot(this);
    }
}
