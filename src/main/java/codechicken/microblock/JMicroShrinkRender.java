package codechicken.microblock;

import codechicken.lib.vec.Cuboid6;

/**
 * A part that takes part in render shrinking: overlapping parts trim their render bounds so that faces do not z-fight.
 * Other mods can implement it on a slotted part and call {@link MicroOcclusion#recalcBounds}.
 */
public interface JMicroShrinkRender {

    /**
     * A part shrinks against any part with a higher class. Microblocks use 0. Equal classes compare shape first, then
     * transparency and size for faces, or size and transparency for other shapes, then slot; see
     * {@link MicroOcclusion#shrinkTest}.
     */
    int getPriorityClass();

    /** The {@link codechicken.multipart.PartMap} slot index this part fills. */
    int getSlot();

    /**
     * Thickness in eighths of a block. The smaller of two similar parts shrinks; for faces, transparency goes first.
     */
    int getSize();

    /**
     * Whether the part shows what is behind it. A transparent part shrinks against an opaque one of the same shape,
     * unless it is a thicker edge or corner. It never hides the faces of its neighbours.
     */
    boolean isTransparent();

    /** The full bounds that other parts are shrunk against. Not modified. */
    Cuboid6 getBounds();
}
