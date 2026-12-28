package codechicken.microblock;

import codechicken.lib.vec.Vector3;

/** Client side of {@link CommonMicroblock}; implemented by {@link CommonMicroblockClientTrait}. */
public interface CommonMicroblockClient extends CommonMicroblock, MicroblockClient, TMicroOcclusionClient {

    @Override
    void render(Vector3 pos, int pass);
}
