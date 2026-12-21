package codechicken.microblock;

import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Rotation;
import codechicken.lib.vec.Transformation;
import codechicken.lib.vec.Vector3;

/** Face covers: the shape class and its static bounds. */
public final class FaceMicroClass {

    public static final CommonMicroClass INSTANCE = new Type();

    private static final Cuboid6[] aBounds = new Cuboid6[256];

    static {
        for (int side = 0; side < 6; side++) {
            Transformation transform = Rotation.sideRotations[side].at(Vector3.center);
            for (int thickness = 1; thickness < 8; thickness++) {
                double distance = thickness / 8D;
                aBounds[thickness << 4 | side] = new Cuboid6(0, 0, 0, 1, distance, 1).apply(transform);
            }
        }
    }

    private FaceMicroClass() {}

    public static int getClassId() {
        return INSTANCE.getClassId();
    }

    /** Shared part bounds, indexed by {@link Microblock#shape()}. Copy a box before changing it. */
    public static Cuboid6[] aBounds() {
        return aBounds;
    }

    private static final class Type extends CommonMicroClass {

        @Override
        public String getName() {
            return "mcr_face";
        }

        @Override
        public int itemSlot() {
            return 3;
        }

        @Override
        public String baseTrait() {
            return "codechicken.microblock.FaceMicroblockTrait";
        }

        @Override
        public String clientTrait() {
            return "codechicken.microblock.FaceMicroblockClientTrait";
        }

        @Override
        public PlacementProperties placementProperties() {
            return FacePlacement.INSTANCE;
        }

        @Override
        public float getResistanceFactor() {
            return 1;
        }
    }
}
