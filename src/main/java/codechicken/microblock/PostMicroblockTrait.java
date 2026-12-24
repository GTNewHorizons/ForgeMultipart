package codechicken.microblock;

import java.util.List;

import codechicken.lib.vec.Cuboid6;
import codechicken.multipart.TMultiPart;

/** Java mixin trait behind {@link PostMicroblock}. Registered by name; never load this class directly. */
public abstract class PostMicroblockTrait extends Microblock implements PostMicroblock {

    public PostMicroblockTrait() {
        super(0);
    }

    @Override
    public MicroblockClass microClass() {
        return PostMicroClass.INSTANCE;
    }

    @Override
    public Cuboid6 getBounds() {
        return PostMicroblockTraitLogic.getBounds(this);
    }

    @Override
    public List<Cuboid6> getOcclusionBoxes() {
        return PostMicroblockTraitLogic.getOcclusionBoxes(this);
    }

    @Override
    public List<Cuboid6> getPartialOcclusionBoxes() {
        return PostMicroblockTraitLogic.getPartialOcclusionBoxes(this);
    }

    @Override
    public int itemClassID() {
        return PostMicroblockTraitLogic.itemClassID(this);
    }

    @Override
    public boolean occlusionTest(TMultiPart npart) {
        int result = PostMicroblockTraitLogic.occlusionResult(this, npart);
        return result < 0 ? super.occlusionTest(npart) : result != 0;
    }

    @Override
    public float getResistanceFactor() {
        return PostMicroblockTraitLogic.getResistanceFactor(this);
    }

    @Override
    public boolean canPlaceTorchOnTop() {
        return PostMicroblockTraitLogic.canPlaceTorchOnTop(this);
    }
}
