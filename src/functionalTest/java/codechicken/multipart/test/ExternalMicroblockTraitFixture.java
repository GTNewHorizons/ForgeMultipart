package codechicken.multipart.test;

import codechicken.microblock.Microblock;

/** Minimal external Java trait registered through MicroblockGenerator, as ProjectRed's light microblocks are. */
public abstract class ExternalMicroblockTraitFixture extends Microblock {

    private int state = 41;

    public ExternalMicroblockTraitFixture() {
        super(0);
    }

    public int fixtureState() {
        return state;
    }

    @Override
    public boolean shouldRenderDynamic() {
        return true;
    }

    @Override
    public int getLightValue() {
        return state;
    }
}
