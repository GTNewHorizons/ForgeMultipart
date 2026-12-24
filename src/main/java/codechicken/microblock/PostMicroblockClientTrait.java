package codechicken.microblock;

import codechicken.lib.data.MCDataInput;
import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Vector3;
import codechicken.multipart.TMultiPart;

/** Java mixin trait behind {@link PostMicroblockClient}. Registered by name; never load this class directly. */
public abstract class PostMicroblockClientTrait extends MicroblockClientTrait implements PostMicroblockClient {

    public Cuboid6 renderBounds1;
    public Cuboid6 renderBounds2;

    // FMP generates these accessors and drops the declared ones; they serve plain-class use such as unit tests.
    @Override
    public Cuboid6 renderBounds1() {
        return renderBounds1;
    }

    @Override
    public void renderBounds1_$eq(Cuboid6 bounds) {
        renderBounds1 = bounds;
    }

    @Override
    public Cuboid6 renderBounds2() {
        return renderBounds2;
    }

    @Override
    public void renderBounds2_$eq(Cuboid6 bounds) {
        renderBounds2 = bounds;
    }

    @Override
    public void render(Vector3 pos, int pass) {
        PostMicroblockClientLogic.render(this, pos, pass);
    }

    // No super call, as in the original trait.
    @Override
    public void onPartChanged(TMultiPart part) {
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
        PostMicroblockClientLogic.recalcBounds(this);
    }

    @Override
    public void shrinkFace(int side) {
        PostMicroblockClientLogic.shrinkFace(this, side);
    }

    @Override
    public void shrinkPost(PostMicroblock post) {
        PostMicroblockClientLogic.shrinkPost(this, post);
    }

    @Override
    public boolean thisShrinks(PostMicroblock other) {
        return PostMicroblockClientLogic.thisShrinks(this, other);
    }
}
