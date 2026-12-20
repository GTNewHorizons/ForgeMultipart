package codechicken.microblock;

import codechicken.lib.data.MCDataInput;
import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Vector3;
import codechicken.multipart.TMultiPart;

/** Client side of {@link PostMicroblock}; implemented by {@link PostMicroblockClientTrait}. */
public interface PostMicroblockClient extends PostMicroblock, MicroblockClient {

    Cuboid6 renderBounds1();

    void renderBounds1_$eq(Cuboid6 bounds);

    Cuboid6 renderBounds2();

    void renderBounds2_$eq(Cuboid6 bounds);

    @Override
    void render(Vector3 pos, int pass);

    void onPartChanged(TMultiPart part);

    void onAdded();

    void read(MCDataInput packet);

    void recalcBounds();

    void shrinkFace(int side);

    void shrinkPost(PostMicroblock post);

    boolean thisShrinks(PostMicroblock other);
}
