package codechicken.microblock;

import codechicken.lib.vec.Vector3;

/** Client side of {@link FaceMicroblock}; implemented by {@link FaceMicroblockClientTrait}. */
public interface FaceMicroblockClient extends CommonMicroblockClient {

    @Override
    void render(Vector3 pos, int pass);
}
