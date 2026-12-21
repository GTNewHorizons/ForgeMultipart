package codechicken.microblock;

import java.util.List;

import codechicken.lib.raytracer.IndexedCuboid6;
import codechicken.lib.vec.Cuboid6;
import codechicken.multipart.TFacePart;
import codechicken.multipart.TMultiPart;
import codechicken.multipart.TNormalOcclusion;

/** A hollow cover; implemented by {@link HollowMicroblockTrait}. */
public interface HollowMicroblock extends CommonMicroblock, TFacePart, TNormalOcclusion {

    @Override
    Cuboid6 getBounds();

    @Override
    boolean occlusionTest(TMultiPart npart);

    @Override
    List<Cuboid6> getPartialOcclusionBoxes();

    /**
     * Width of the hole in sixteenths of a block. Taken from the centre part if it is an {@link ISidedHollowConnect},
     * otherwise 8.
     */
    int getHollowSize();

    @Override
    Iterable<Cuboid6> getOcclusionBoxes();

    /** Four new boxes around the hole. */
    List<Cuboid6> getCollisionBoxes();

    /** The {@link #getCollisionBoxes() collision boxes} for ray tracing, all with index 0. */
    List<IndexedCuboid6> getSubParts();

    @Override
    boolean allowCompleteOcclusion();

    @Override
    boolean solid(int side);

    @Override
    int redstoneConductionMap();
}
