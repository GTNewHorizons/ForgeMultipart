package codechicken.microblock;

import codechicken.lib.data.MCDataInput;
import codechicken.lib.vec.Cuboid6;
import codechicken.multipart.TMultiPart;

/** Client render bounds shrunk against neighbouring parts; implemented by {@link TMicroOcclusionClientTrait}. */
public interface TMicroOcclusionClient extends TMicroOcclusion, JMicroShrinkRender {

    Cuboid6 renderBounds();

    void renderBounds_$eq(Cuboid6 renderBounds);

    int renderMask();

    void renderMask_$eq(int renderMask);

    void onPartChanged(TMultiPart part);

    void onAdded();

    void read(MCDataInput packet);

    void recalcBounds();

    @Override
    int getPriorityClass();
}
