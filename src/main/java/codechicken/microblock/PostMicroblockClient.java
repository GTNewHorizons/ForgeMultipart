package codechicken.microblock;

import codechicken.lib.data.MCDataInput;
import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Vector3;
import codechicken.multipart.TMultiPart;

/** Client side of {@link PostMicroblock}; implemented by {@link PostMicroblockClientTrait}. */
public interface PostMicroblockClient extends PostMicroblock, MicroblockClient {

    /** The bounds to render, or the first half when another post cuts through this one. */
    Cuboid6 renderBounds1();

    /** Sets {@link #renderBounds1()}. */
    void renderBounds1_$eq(Cuboid6 bounds);

    /** The second half when another post cuts through this one, otherwise null. */
    Cuboid6 renderBounds2();

    /** Sets {@link #renderBounds2()}. */
    void renderBounds2_$eq(Cuboid6 bounds);

    @Override
    void render(Vector3 pos, int pass);

    /** Recalculates the render bounds. */
    void onPartChanged(TMultiPart part);

    /** Recalculates the render bounds. */
    void onAdded();

    /** Reads a shape update, then recalculates the render bounds. */
    void read(MCDataInput packet);

    /** Recalculates both render bounds against the covers at the ends of the post and the other posts. */
    void recalcBounds();

    /** Shrinks {@link #renderBounds1()} against a face cover on side, if there is one. */
    void shrinkFace(int side);

    /** Splits this post around another one, if {@link #thisShrinks} says this one gives way. */
    void shrinkPost(PostMicroblock post);

    /**
     * Whether this post gives way: the thinner one does, then the transparent one, then the one with the higher axis.
     */
    boolean thisShrinks(PostMicroblock other);
}
