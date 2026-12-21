package codechicken.microblock;

import codechicken.lib.data.MCDataInput;
import codechicken.lib.vec.Cuboid6;
import codechicken.multipart.TMultiPart;

/** Client render bounds shrunk against neighbouring parts; implemented by {@link TMicroOcclusionClientTrait}. */
public interface TMicroOcclusionClient extends TMicroOcclusion, JMicroShrinkRender {

    /** The bounds to render, after shrinking. */
    Cuboid6 renderBounds();

    /** Sets {@link #renderBounds()}. */
    void renderBounds_$eq(Cuboid6 renderBounds);

    /** The faces to skip, one bit per side. Hollow covers also store their hole size from bit 8. */
    int renderMask();

    /** Sets {@link #renderMask()}. */
    void renderMask_$eq(int renderMask);

    /** Recalculates the render bounds. */
    void onPartChanged(TMultiPart part);

    /** Recalculates the render bounds. */
    void onAdded();

    /** Reads a shape update, then recalculates the render bounds. */
    void read(MCDataInput packet);

    /** Recalculates {@link #renderBounds()} and {@link #renderMask()} against the other parts of the tile. */
    void recalcBounds();

    @Override
    int getPriorityClass();
}
