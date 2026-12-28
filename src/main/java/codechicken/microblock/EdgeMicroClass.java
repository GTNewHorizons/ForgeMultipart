package codechicken.microblock;

import codechicken.lib.vec.AxisCycle;
import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Scale;
import codechicken.lib.vec.Transformation;
import codechicken.lib.vec.TransformationList;
import codechicken.lib.vec.Vector3;

/** Edge strips: the shape class and its static bounds. */
public final class EdgeMicroClass {

    public static final CommonMicroClass INSTANCE = new Type();

    private static final Cuboid6[] aBounds = new Cuboid6[256];

    static {
        for (int edge = 0; edge < 12; edge++) {
            int scaleX = (edge & 2) == 0 ? 1 : -1;
            int scaleZ = (edge & 1) == 0 ? 1 : -1;
            Transformation transform = new TransformationList(
                    new Scale(new Vector3(scaleX, 1, scaleZ)),
                    AxisCycle.cycles[edge >> 2]).at(Vector3.center);

            for (int size = 1; size < 8; size++) {
                double distance = size / 8D;
                aBounds[size << 4 | edge] = new Cuboid6(0, 0, 0, distance, 1, distance).apply(transform);
            }
        }
    }

    private EdgeMicroClass() {}

    public static int getClassId() {
        return INSTANCE.getClassId();
    }

    /** Shared part bounds, indexed by {@link Microblock#shape()}. Copy a box before changing it. */
    public static Cuboid6[] aBounds() {
        return aBounds;
    }

    private static final class Type extends CommonMicroClass {

        @Override
        public int itemSlot() {
            return 15;
        }

        @Override
        public String getName() {
            return "mcr_edge";
        }

        @Override
        public String baseTrait() {
            return "codechicken.microblock.EdgeMicroblockTrait";
        }

        @Override
        public String clientTrait() {
            return "codechicken.microblock.CommonMicroblockClientTrait";
        }

        @Override
        public PlacementProperties placementProperties() {
            return EdgePlacement.INSTANCE;
        }

        @Override
        public float getResistanceFactor() {
            return 0.5F;
        }
    }
}
