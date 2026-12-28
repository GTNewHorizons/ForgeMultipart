package codechicken.microblock;

import codechicken.lib.data.MCDataInput;
import codechicken.lib.vec.Cuboid6;
import codechicken.multipart.TMultiPart;

/** Java mixin trait behind {@link TMicroOcclusionClient}. Registered by name; never load this class directly. */
public abstract class TMicroOcclusionClientTrait extends MicroblockClientTrait implements TMicroOcclusionClient {

    public Cuboid6 renderBounds;
    public int renderMask;

    // FMP generates these accessors and drops the declared ones; they serve plain-class use such as unit tests.
    @Override
    public Cuboid6 renderBounds() {
        return renderBounds;
    }

    @Override
    public void renderBounds_$eq(Cuboid6 renderBounds) {
        this.renderBounds = renderBounds;
    }

    @Override
    public int renderMask() {
        return renderMask;
    }

    @Override
    public void renderMask_$eq(int renderMask) {
        this.renderMask = renderMask;
    }

    @Override
    public void onPartChanged(TMultiPart part) {
        super.onPartChanged(part);
        recalcBounds();
    }

    @Override
    public void onAdded() {
        super.onAdded();
        recalcBounds();
    }

    @Override
    public void read(MCDataInput packet) {
        super.read(packet);
        recalcBounds();
    }

    @Override
    public void recalcBounds() {
        TMicroOcclusionClientLogic.recalcBounds(this);
    }

    @Override
    public int getPriorityClass() {
        return 0;
    }
}
