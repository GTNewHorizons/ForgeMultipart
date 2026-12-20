package codechicken.microblock;

import java.util.List;

import codechicken.lib.raytracer.IndexedCuboid6;
import codechicken.lib.vec.Cuboid6;
import codechicken.multipart.TMultiPart;

/** Java mixin trait behind {@link HollowMicroblock}. Registered by name; never load this class directly. */
public abstract class HollowMicroblockTrait extends CommonMicroblockTrait implements HollowMicroblock {

    @Override
    public HollowMicroClass$ microClass() {
        return HollowMicroClass$.MODULE$;
    }

    @Override
    public Cuboid6 getBounds() {
        return HollowMicroblockTraitLogic.getBounds(this);
    }

    @Override
    public boolean occlusionTest(TMultiPart npart) {
        return HollowMicroblockTraitLogic.normalOcclusionTest(this, npart) && super.occlusionTest(npart);
    }

    @Override
    public List<Cuboid6> getPartialOcclusionBoxes() {
        return HollowMicroblockTraitLogic.getPartialOcclusionBoxes(this);
    }

    @Override
    public int getHollowSize() {
        return HollowMicroblockTraitLogic.getHollowSize(this);
    }

    @Override
    public Iterable<Cuboid6> getOcclusionBoxes() {
        return HollowMicroblockTraitLogic.getOcclusionBoxes(this);
    }

    @Override
    public List<Cuboid6> getCollisionBoxes() {
        return HollowMicroblockTraitLogic.getCollisionBoxes(this);
    }

    @Override
    public List<IndexedCuboid6> getSubParts() {
        return HollowMicroblockTraitLogic.getSubParts(this);
    }

    @Override
    public boolean allowCompleteOcclusion() {
        return true;
    }

    @Override
    public boolean solid(int side) {
        return false;
    }

    @Override
    public int redstoneConductionMap() {
        return 0x10;
    }
}
