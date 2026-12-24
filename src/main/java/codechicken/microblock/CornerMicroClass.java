package codechicken.microblock;

import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Scale;
import codechicken.lib.vec.Transformation;
import codechicken.lib.vec.Vector3;

/** Corner nooks: the shape class and its static bounds. */
public final class CornerMicroClass {

    public static final CommonMicroClass INSTANCE = new Type();

    private static final Cuboid6[] aBounds = new Cuboid6[256];

    static {
        for (int corner = 0; corner < 8; corner++) {
            int scaleX = (corner & 4) == 0 ? 1 : -1;
            int scaleY = (corner & 1) == 0 ? 1 : -1;
            int scaleZ = (corner & 2) == 0 ? 1 : -1;
            Transformation transform = new Scale(new Vector3(scaleX, scaleY, scaleZ)).at(Vector3.center);

            for (int size = 1; size < 8; size++) {
                double distance = size / 8D;
                aBounds[size << 4 | corner] = new Cuboid6(0, 0, 0, distance, distance, distance).apply(transform);
            }
        }
    }

    private CornerMicroClass() {}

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
            return "mcr_cnr";
        }

        @Override
        public String baseTrait() {
            return "codechicken.microblock.CornerMicroblockTrait";
        }

        @Override
        public String clientTrait() {
            return "codechicken.microblock.CommonMicroblockClientTrait";
        }

        @Override
        public int itemSlot() {
            return 7;
        }

        @Override
        public PlacementProperties placementProperties() {
            return CornerPlacement.INSTANCE;
        }

        @Override
        public float getResistanceFactor() {
            return 1;
        }
    }
}
