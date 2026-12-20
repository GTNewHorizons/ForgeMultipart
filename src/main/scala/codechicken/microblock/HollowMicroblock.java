package codechicken.microblock;

import java.util.List;

import codechicken.lib.raytracer.IndexedCuboid6;
import codechicken.lib.vec.Cuboid6;
import codechicken.multipart.TFacePart;
import codechicken.multipart.TMultiPart;
import codechicken.multipart.TNormalOcclusion;

/** A hollow cover; implemented by {@link HollowMicroblockTrait}. ProjectRed calls {@link #getHollowSize()}. */
public interface HollowMicroblock extends CommonMicroblock, TFacePart, TNormalOcclusion {

    @Override
    HollowMicroClass$ microClass();

    @Override
    Cuboid6 getBounds();

    @Override
    boolean occlusionTest(TMultiPart npart);

    @Override
    List<Cuboid6> getPartialOcclusionBoxes();

    int getHollowSize();

    @Override
    Iterable<Cuboid6> getOcclusionBoxes();

    List<Cuboid6> getCollisionBoxes();

    List<IndexedCuboid6> getSubParts();

    @Override
    boolean allowCompleteOcclusion();

    @Override
    boolean solid(int side);

    @Override
    int redstoneConductionMap();
}
