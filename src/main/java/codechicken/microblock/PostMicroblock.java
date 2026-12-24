package codechicken.microblock;

import java.util.List;

import codechicken.lib.vec.Cuboid6;
import codechicken.multipart.JPartialOcclusion;
import codechicken.multipart.TMultiPart;
import codechicken.multipart.TNormalOcclusion;

/** A centre post; implemented by {@link PostMicroblockTrait}. */
public interface PostMicroblock extends JPartialOcclusion, TNormalOcclusion {

    /** The post factory. */
    MicroblockClass microClass();

    /** The bounds of the post, for its axis and thickness. */
    Cuboid6 getBounds();

    @Override
    List<Cuboid6> getOcclusionBoxes();

    @Override
    List<Cuboid6> getPartialOcclusionBoxes();

    /** Posts share the edge strip's item class ID, so they drop strips. */
    int itemClassID();

    @Override
    boolean occlusionTest(TMultiPart npart);

    /** Multiplier on the material's explosion resistance. */
    float getResistanceFactor();

    /** True for a vertical post. */
    boolean canPlaceTorchOnTop();
}
