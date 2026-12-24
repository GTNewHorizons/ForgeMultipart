package codechicken.multipart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import codechicken.lib.vec.Cuboid6;

class NormalOcclusionCharacterizationTest {

    @Test
    void emptyInputsAreCompatible() {
        Cuboid6 box = box(0, 0, 0, 1, 1, 1);

        assertTrue(NormalOcclusionTest.testBoxes(boxes(), boxes()));
        assertTrue(NormalOcclusionTest.testBoxes(boxes(box), boxes()));
        assertTrue(NormalOcclusionTest.testBoxes(boxes(), boxes(box)));
    }

    @Test
    void separationOnAnyAxisIsCompatible() {
        Cuboid6 origin = box(0, 0, 0, 0.25, 0.25, 0.25);
        Cuboid6[] separated = { box(0.5, 0, 0, 0.75, 0.25, 0.25), box(0, 0.5, 0, 0.25, 0.75, 0.25),
                box(0, 0, 0.5, 0.25, 0.25, 0.75) };

        for (Cuboid6 other : separated) {
            assertTrue(compatible(origin, other));
            assertTrue(compatible(other, origin));
        }
    }

    @Test
    void touchingAndSubToleranceOverlapAreCompatible() {
        Cuboid6 origin = box(0, 0, 0, 0.5, 1, 1);

        assertTrue(compatible(origin, box(0.5, 0, 0, 1, 1, 1)));
        assertTrue(compatible(origin, box(0.499995, 0, 0, 1, 1, 1)));
        assertFalse(compatible(origin, box(0.49998, 0, 0, 1, 1, 1)));
    }

    @Test
    void partialOverlapContainmentAndIdentityAreIncompatible() {
        Cuboid6 origin = box(0, 0, 0, 0.75, 0.75, 0.75);

        assertFalse(compatible(origin, box(0.5, 0.5, 0.5, 1, 1, 1)));
        assertFalse(compatible(origin, box(0.1, 0.1, 0.1, 0.2, 0.2, 0.2)));
        assertFalse(compatible(origin, box(0, 0, 0, 0.75, 0.75, 0.75)));
    }

    @Test
    void everyBoxPairMustBeCompatible() {
        List<Cuboid6> existing = boxes(box(0, 0, 0, 0.2, 0.2, 0.2), box(0.8, 0.8, 0.8, 1, 1, 1));

        assertTrue(NormalOcclusionTest.testBoxes(existing, boxes(box(0.3, 0.3, 0.3, 0.4, 0.4, 0.4))));
        assertFalse(
                NormalOcclusionTest.testBoxes(
                        existing,
                        boxes(box(0.3, 0.3, 0.3, 0.4, 0.4, 0.4), box(0.9, 0.9, 0.9, 0.95, 0.95, 0.95))));
    }

    @Test
    void normallyOccludedPartsUseTheSameRule() {
        NormallyOccludedPart origin = new NormallyOccludedPart(box(0, 0, 0, 0.5, 1, 1));
        NormallyOccludedPart touching = new NormallyOccludedPart(box(0.5, 0, 0, 1, 1, 1));
        NormallyOccludedPart overlapping = new NormallyOccludedPart(box(0.25, 0, 0, 0.75, 1, 1));

        assertTrue(origin.occlusionTest(touching));
        assertTrue(touching.occlusionTest(origin));
        assertFalse(origin.occlusionTest(overlapping));
        assertFalse(overlapping.occlusionTest(origin));
    }

    @Test
    void partHelperIncludesPartialOcclusionBoxes() {
        NormallyOccludedPart origin = new NormallyOccludedPart(box(0, 0, 0, 0.5, 1, 1));
        PartialPart touching = new PartialPart(box(0.5, 0, 0, 1, 1, 1));
        PartialPart overlapping = new PartialPart(box(0.25, 0, 0, 0.75, 1, 1));

        assertTrue(NormalOcclusionTest.apply(origin, touching));
        assertFalse(NormalOcclusionTest.apply(origin, overlapping));
    }

    @Test
    void partWithoutOcclusionInterfacesIsCompatible() {
        NormallyOccludedPart origin = new NormallyOccludedPart(box(0, 0, 0, 1, 1, 1));
        TMultiPart barePart = new TMultiPart() {

            @Override
            public String getType() {
                return "test:bare";
            }
        };

        assertTrue(NormalOcclusionTest.apply(origin, barePart));
    }

    @Test
    void singleBoxConstructorMatchesTheIterableConstructor() {
        Cuboid6 bound = box(0, 0, 0, 0.5, 1, 1);
        NormallyOccludedPart single = new NormallyOccludedPart(bound);
        TMultiPart overlaps = new NormallyOccludedPart(box(0.25, 0, 0, 1, 1, 1));

        List<Cuboid6> boxes = new ArrayList<>();
        for (Cuboid6 box : single.getOcclusionBoxes()) {
            boxes.add(box);
        }

        assertEquals(1, boxes.size());
        assertSame(bound, boxes.get(0));
        assertFalse(single.occlusionTest(overlaps));
    }

    private static boolean compatible(Cuboid6 first, Cuboid6 second) {
        return NormalOcclusionTest.testBoxes(boxes(first), boxes(second));
    }

    private static List<Cuboid6> boxes(Cuboid6... boxes) {
        return Arrays.asList(boxes);
    }

    private static Cuboid6 box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        return new Cuboid6(minX, minY, minZ, maxX, maxY, maxZ);
    }

    private static final class PartialPart extends TMultiPart implements JPartialOcclusion {

        private final Iterable<Cuboid6> boxes;

        private PartialPart(Cuboid6... boxes) {
            this.boxes = Collections.unmodifiableList(Arrays.asList(boxes));
        }

        @Override
        public String getType() {
            return "test:partial";
        }

        @Override
        public Iterable<Cuboid6> getPartialOcclusionBoxes() {
            return boxes;
        }

        @Override
        public boolean allowCompleteOcclusion() {
            return false;
        }
    }
}
