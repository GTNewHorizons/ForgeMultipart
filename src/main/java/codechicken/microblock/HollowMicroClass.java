package codechicken.microblock;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Rotation;
import codechicken.lib.vec.Transformation;
import codechicken.lib.vec.Vector3;

/** Hollow covers: the shape class and its static bounds. */
public final class HollowMicroClass {

    public static final CommonMicroClass INSTANCE = new Type();

    @SuppressWarnings("unchecked")
    private static final List<Cuboid6>[] pBoxes = new List[256];
    private static final Cuboid6[] occBounds = new Cuboid6[256];

    static {
        for (int side = 0; side < 6; side++) {
            Transformation transform = Rotation.sideRotations[side].at(Vector3.center);
            for (int size = 1; size < 8; size++) {
                double thickness = size / 8D;
                double width = 1 / 8D;
                int shape = size << 4 | side;
                pBoxes[shape] = Collections.unmodifiableList(
                        Arrays.asList(
                                new Cuboid6(0, 0, 0, width, thickness, 1).apply(transform),
                                new Cuboid6(1 - width, 0, 0, 1, thickness, 1).apply(transform),
                                new Cuboid6(width, 0, 0, 1 - width, thickness, width).apply(transform),
                                new Cuboid6(width, 0, 1 - width, 1 - width, thickness, 1).apply(transform)));
                occBounds[shape] = new Cuboid6(1 / 8D, 0, 1 / 8D, 7 / 8D, thickness, 7 / 8D).apply(transform);
            }
        }
    }

    private HollowMicroClass() {}

    public static int getClassId() {
        return INSTANCE.getClassId();
    }

    /** The four walls of each shape around its widest hole, indexed by {@link Microblock#shape()}. */
    public static List<Cuboid6>[] pBoxes() {
        return pBoxes;
    }

    /** The bounds of each shape inside its outer rim, indexed by {@link Microblock#shape()}. */
    public static Cuboid6[] occBounds() {
        return occBounds;
    }

    private static final class Type extends CommonMicroClass {

        @Override
        public String getName() {
            return "mcr_hllw";
        }

        @Override
        public String baseTrait() {
            return "codechicken.microblock.HollowMicroblockTrait";
        }

        @Override
        public String clientTrait() {
            return "codechicken.microblock.HollowMicroblockClientTrait";
        }

        @Override
        public int itemSlot() {
            return 3;
        }

        @Override
        public PlacementProperties placementProperties() {
            return HollowPlacement.INSTANCE;
        }

        @Override
        public float getResistanceFactor() {
            return 1;
        }
    }
}
