package codechicken.microblock;

import codechicken.lib.vec.Vector3;

/** The placement grid for face covers. Other mods draw it and pick slots with it through these statics. */
public final class FacePlacementGrid {

    public static final PlacementGrid INSTANCE = new FaceEdgeGrid(1 / 4d);

    private FacePlacementGrid() {}

    public static void render(Vector3 hit, int side) {
        INSTANCE.render(hit, side);
    }

    public static int getHitSlot(Vector3 hit, int side) {
        return INSTANCE.getHitSlot(hit, side);
    }
}
