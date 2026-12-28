package codechicken.microblock;

import codechicken.lib.vec.Vector3;

/** Java mixin trait behind {@link CommonMicroblockClient}. Registered by name; never load this class directly. */
public abstract class CommonMicroblockClientTrait extends TMicroOcclusionClientTrait implements CommonMicroblockClient {

    @Override
    public void render(Vector3 pos, int pass) {
        MicroblockTraitLogic.render(this, pos, pass);
    }
}
