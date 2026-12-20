package codechicken.microblock;

import codechicken.lib.vec.Cuboid6;

/** A part whose bounds microblocks shrink their rendered faces against. Implemented downstream (WR-CBE). */
public interface JMicroShrinkRender {

    int getPriorityClass();

    int getSlot();

    int getSize();

    boolean isTransparent();

    Cuboid6 getBounds();
}
