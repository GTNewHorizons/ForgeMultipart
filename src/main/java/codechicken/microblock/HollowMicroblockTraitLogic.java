package codechicken.microblock;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import codechicken.lib.raytracer.IndexedCuboid6;
import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Rotation;
import codechicken.lib.vec.Transformation;
import codechicken.lib.vec.Vector3;
import codechicken.multipart.NormalOcclusionTest;
import codechicken.multipart.TMultiPart;

/** Hollow-cover behavior behind {@link HollowMicroblockTrait}. */
final class HollowMicroblockTraitLogic {

    private HollowMicroblockTraitLogic() {}

    static Cuboid6 getBounds(HollowMicroblock part) {
        return FaceMicroClass.aBounds()[((Microblock) part).shape()];
    }

    static boolean normalOcclusionTest(HollowMicroblock part, TMultiPart next) {
        return NormalOcclusionTest.apply(part, next);
    }

    static List<Cuboid6> getPartialOcclusionBoxes(HollowMicroblock part) {
        return HollowMicroClass.pBoxes()[((Microblock) part).shape()];
    }

    static int getHollowSize(HollowMicroblock part) {
        if (((TMultiPart) part).tile() == null) {
            return 8;
        }
        // The second virtual lookup is observable when a part overrides tile().
        TMultiPart center = ((TMultiPart) part).tile().partMap(6);
        if (center instanceof ISidedHollowConnect) {
            return ((ISidedHollowConnect) center).getHollowSize(part.getSlot());
        }
        return 8;
    }

    static Iterable<Cuboid6> getOcclusionBoxes(HollowMicroblock part) {
        int size = part.getHollowSize();
        Cuboid6 c = HollowMicroClass.occBounds()[((Microblock) part).shape()];
        double d1 = 0.5 - size / 32D;
        double d2 = 0.5 + size / 32D;
        double x1 = c.min.x;
        double x2 = c.max.x;
        double y1 = c.min.y;
        double y2 = c.max.y;
        double z1 = c.min.z;
        double z2 = c.max.z;
        int slot = part.getSlot();
        Cuboid6[] boxes;
        switch (slot) {
            case 0:
            case 1:
                boxes = new Cuboid6[] { new Cuboid6(d2, y1, d1, x2, y2, d2), new Cuboid6(x1, y1, d1, d1, y2, d2),
                        new Cuboid6(x1, y1, d2, x2, y2, z2), new Cuboid6(x1, y1, z1, x2, y2, d1) };
                break;
            case 2:
            case 3:
                boxes = new Cuboid6[] { new Cuboid6(d1, d2, z1, d2, y2, z2), new Cuboid6(d1, y1, z1, d2, d1, z2),
                        new Cuboid6(d2, y1, z1, x2, y2, z2), new Cuboid6(x1, y1, z1, d1, y2, z2) };
                break;
            case 4:
            case 5:
                boxes = new Cuboid6[] { new Cuboid6(x1, d1, d2, x2, d2, z2), new Cuboid6(x1, d1, z1, x2, d2, d1),
                        new Cuboid6(x1, d2, z1, x2, y2, z2), new Cuboid6(x1, y1, z1, x2, d1, z2) };
                break;
            default:
                throw new IllegalArgumentException("Invalid face slot: " + slot);
        }
        return Collections.unmodifiableList(Arrays.asList(boxes));
    }

    static List<Cuboid6> getCollisionBoxes(HollowMicroblock part) {
        int size = part.getHollowSize();
        double d1 = 0.5 - size / 32D;
        double d2 = 0.5 + size / 32D;
        double thickness = (((Microblock) part).shape() >> 4) / 8D;
        Transformation rotation = Rotation.sideRotations[((Microblock) part).shape() & 15].at(Vector3.center);
        return Collections.unmodifiableList(
                Arrays.asList(
                        new Cuboid6(0, 0, 0, 1, thickness, d1).apply(rotation),
                        new Cuboid6(0, 0, d2, 1, thickness, 1).apply(rotation),
                        new Cuboid6(0, 0, d1, d1, thickness, d2).apply(rotation),
                        new Cuboid6(d2, 0, d1, 1, thickness, d2).apply(rotation)));
    }

    static List<IndexedCuboid6> getSubParts(HollowMicroblock part) {
        List<IndexedCuboid6> subParts = new ArrayList<>();
        for (Cuboid6 box : part.getCollisionBoxes()) {
            subParts.add(new IndexedCuboid6(0, box));
        }
        return subParts;
    }
}
