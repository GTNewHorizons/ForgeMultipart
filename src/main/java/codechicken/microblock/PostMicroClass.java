package codechicken.microblock;

import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Rotation;
import codechicken.lib.vec.Transformation;
import codechicken.lib.vec.Vector3;

/** Centre posts: the shape class and its static bounds. */
public final class PostMicroClass {

    public static final MicroblockClass INSTANCE = new Type();

    private static final Cuboid6[] aBounds = new Cuboid6[256];

    static {
        for (int axis = 0; axis < 3; axis++) {
            Transformation transform = Rotation.sideRotations[axis << 1].at(Vector3.center);
            for (int size = 2; size < 8; size += 2) {
                double min = 0.5 - size / 16D;
                double max = 0.5 + size / 16D;
                aBounds[size << 4 | axis] = new Cuboid6(min, 0, min, max, 1, max).apply(transform);
            }
        }
    }

    private PostMicroClass() {}

    /** Shared part bounds, indexed by {@link Microblock#shape()}. Copy a box before changing it. */
    public static Cuboid6[] aBounds() {
        return aBounds;
    }

    private static final class Type extends MicroblockClass {

        @Override
        public String getName() {
            return "mcr_post";
        }

        @Override
        public String baseTrait() {
            return "codechicken.microblock.PostMicroblockTrait";
        }

        @Override
        public String clientTrait() {
            return "codechicken.microblock.PostMicroblockClientTrait";
        }

        @Override
        public float getResistanceFactor() {
            return 0.5F;
        }
    }
}
