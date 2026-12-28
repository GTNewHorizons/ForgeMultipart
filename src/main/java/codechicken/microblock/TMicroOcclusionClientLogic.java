package codechicken.microblock;

/** Render-state updates behind {@link TMicroOcclusionClientTrait}. */
final class TMicroOcclusionClientLogic {

    private TMicroOcclusionClientLogic() {}

    static void recalcBounds(TMicroOcclusionClient part) {
        part.renderBounds_$eq(part.getBounds().copy());
        part.renderMask_$eq(MicroOcclusion.recalcBounds(part, part.renderBounds()));
    }
}
