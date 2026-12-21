package codechicken.microblock;

import codechicken.lib.vec.Cuboid6;
import codechicken.multipart.TMultiPart;

/** Microblock occlusion against other microblocks; implemented by {@link TMicroOcclusionTrait}. */
public interface TMicroOcclusion {

    /** The {@link codechicken.multipart.PartMap} slot index of this part. */
    int getSlot();

    /** Thickness in eighths of a block. */
    int getSize();

    /** The numeric material ID. Overlapping corners and edges must share a material. */
    int getMaterial();

    /** The bounds of the part within its block. */
    Cuboid6 getBounds();

    /** Rejects opposite faces thicker than a block together, and overlapping corners or edges of another material. */
    boolean occlusionTest(TMultiPart npart);

    /** Whether corner lies on one of the two ends of edge. Compares slots only. */
    boolean edgeCornerOcclusionTest(TMicroOcclusion edge, TMicroOcclusion corner);
}
