package codechicken.microblock;

import codechicken.multipart.TMultiPart;

/**
 * Java mixin trait behind {@link TMicroOcclusion}. Registered by name; never load this class directly.
 * <p>
 * Trait bodies call only their own members and static helpers: FMP turns parent traits into interfaces, so an inherited
 * call through {@code this} would not link.
 */
public abstract class TMicroOcclusionTrait extends Microblock implements TMicroOcclusion {

    public TMicroOcclusionTrait() {
        super(0);
    }

    @Override
    public boolean occlusionTest(TMultiPart npart) {
        return super.occlusionTest(npart) && TMicroOcclusionLogic.occlusionTest(this, npart);
    }

    @Override
    public boolean edgeCornerOcclusionTest(TMicroOcclusion edge, TMicroOcclusion corner) {
        return TMicroOcclusionLogic.edgeCornerOcclusionTest(edge, corner);
    }
}
