package codechicken.microblock;

import codechicken.lib.vec.Vector3;

/** Java mixin trait behind {@link FaceMicroblockClient}. Registered by name; never load this class directly. */
public abstract class FaceMicroblockClientTrait extends CommonMicroblockClientTrait implements FaceMicroblockClient {

    @Override
    public void render(Vector3 pos, int pass) {
        FaceMicroblockTraitLogic.render(this, pos, pass);
    }
}
