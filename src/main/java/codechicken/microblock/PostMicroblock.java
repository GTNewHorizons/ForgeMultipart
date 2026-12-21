package codechicken.microblock;

import java.util.List;

import codechicken.lib.vec.Cuboid6;
import codechicken.multipart.JPartialOcclusion;
import codechicken.multipart.TMultiPart;
import codechicken.multipart.TNormalOcclusion;

/** A centre post; implemented by {@link PostMicroblockTrait}. */
public interface PostMicroblock extends JPartialOcclusion, TNormalOcclusion {

    MicroblockClass microClass();

    Cuboid6 getBounds();

    @Override
    List<Cuboid6> getOcclusionBoxes();

    @Override
    List<Cuboid6> getPartialOcclusionBoxes();

    int itemClassID();

    @Override
    boolean occlusionTest(TMultiPart npart);

    float getResistanceFactor();

    boolean canPlaceTorchOnTop();
}
