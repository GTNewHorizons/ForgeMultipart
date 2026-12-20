package codechicken.microblock;

import codechicken.lib.vec.Cuboid6;
import codechicken.multipart.TMultiPart;

/** Microblock occlusion against other microblocks; implemented by {@link TMicroOcclusionTrait}. */
public interface TMicroOcclusion {

    int getSlot();

    int getSize();

    int getMaterial();

    Cuboid6 getBounds();

    boolean occlusionTest(TMultiPart npart);

    boolean edgeCornerOcclusionTest(TMicroOcclusion edge, TMicroOcclusion corner);
}
