package codechicken.microblock;

import codechicken.lib.vec.Cuboid6;
import codechicken.multipart.TFacePart;

/** A face cover; implemented by {@link FaceMicroblockTrait}. */
public interface FaceMicroblock extends CommonMicroblock, TFacePart {

    @Override
    FaceMicroClass$ microClass();

    @Override
    Cuboid6 getBounds();

    @Override
    boolean solid(int side);
}
