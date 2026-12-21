package codechicken.microblock;

import java.util.List;

import codechicken.lib.vec.Cuboid6;
import codechicken.multipart.JPartialOcclusion;
import codechicken.multipart.TSlottedPart;

/** A face, hollow, corner or edge microblock; implemented by {@link CommonMicroblockTrait}. */
public interface CommonMicroblock extends JPartialOcclusion, TMicroOcclusion, TSlottedPart {

    /** The shape's factory and placement class. */
    CommonMicroClass microClass();

    @Override
    int getSlot();

    @Override
    int getSlotMask();

    @Override
    List<Cuboid6> getPartialOcclusionBoxes();

    /** The shape's ID in microblock item damage values. */
    int itemClassID();
}
