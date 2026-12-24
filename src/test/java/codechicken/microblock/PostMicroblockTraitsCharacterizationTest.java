package codechicken.microblock;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import codechicken.lib.vec.Cuboid6;
import codechicken.multipart.JNormalOcclusion;
import codechicken.multipart.JPartialOcclusion;
import codechicken.multipart.TMultiPart;

/** Characterizes PostMicroblockTrait occlusion and torch support. */
class PostMicroblockTraitsCharacterizationTest {

    @Test
    void occlusionListsAreFreshReadOnlySnapshotsWithVirtualBoundsAndPartialDispatch() throws Exception {
        Fixture f = new Fixture();
        Cuboid6 bounds = new Cuboid6(0, 0, 0, 0.5, 1, 1);
        f.set(f.part, "selectedBounds", Cuboid6.class, bounds);
        List<Cuboid6> first = f.post.getOcclusionBoxes();
        assertEquals(Arrays.asList("boxes:self", "bounds:self"), f.events);
        assertSame(bounds, first.get(0));
        assertEquals(1, first.size());
        assertThrows(UnsupportedOperationException.class, () -> first.add(bounds));
        assertThrows(UnsupportedOperationException.class, () -> first.set(0, bounds));
        assertThrows(UnsupportedOperationException.class, () -> first.remove(0));
        List<Cuboid6> second = f.post.getOcclusionBoxes();
        assertNotSame(first, second);
        f.set(f.part, "selectedBounds", Cuboid6.class, null);
        assertNull(f.post.getOcclusionBoxes().get(0));
        assertSame(bounds, first.get(0));
        bounds.max.x = 0.75;
        assertEquals(0.75, first.get(0).max.x);

        List<Cuboid6> replacement = new ArrayList<>();
        f.set(f.part, "replacementBoxes", List.class, replacement);
        f.events.clear();
        assertSame(replacement, f.post.getPartialOcclusionBoxes());
        assertEquals(Collections.singletonList("boxes:self"), f.events);
    }

    @Test
    void torchSupportUsesTheVirtualShapeOnceWithoutMaskingIt() throws Exception {
        Fixture f = new Fixture();
        for (int shape : new int[] { Integer.MIN_VALUE, -1, 0, 1, 2, 16, Integer.MAX_VALUE }) {
            f.set(f.part, "selectedShape", int.class, shape);
            f.events.clear();
            assertEquals(shape == 0, f.post.canPlaceTorchOnTop());
            assertEquals(Collections.singletonList("shape:self"), f.events);
        }
    }

    @Test
    void postsCompareOtherShapeFirstAndBypassTypeAndBounds() throws Exception {
        Fixture f = new Fixture();
        Microblock other = f.newPost("other");
        for (int ownShape : new int[] { -1, 0, 1, 2, 16, Integer.MAX_VALUE }) {
            f.set(f.part, "selectedShape", int.class, ownShape);
            for (int otherShape : new int[] { -1, 0, 1, 2, 16, Integer.MAX_VALUE }) {
                f.set(other, "selectedShape", int.class, otherShape);
                f.events.clear();
                assertEquals(ownShape != otherShape, f.part.occlusionTest(other));
                assertEquals(Arrays.asList("shape:other", "shape:self"), f.events);
            }
        }
        f.events.clear();
        assertFalse(f.part.occlusionTest(f.part));
        assertEquals(Arrays.asList("shape:self", "shape:self"), f.events);
    }

    @Test
    void alignedFacesBypassOverlapUsingArithmeticSlotShift() throws Exception {
        Fixture f = new Fixture();
        TMultiPart face = f.newFace();
        for (int shape = -2; shape <= 3; shape++) {
            f.set(f.part, "selectedShape", int.class, shape);
            for (int slot = -4; slot < 8; slot++) {
                f.set(face, "slot", int.class, slot);
                f.events.clear();
                boolean aligned = Math.floorDiv(slot, 2) == shape;
                assertEquals(aligned, f.part.occlusionTest(face));
                List<String> expected = new ArrayList<>(Arrays.asList("type:face", "slot:face", "shape:self"));
                if (!aligned) expected.addAll(Arrays.asList("bounds:face", "boxes:self", "bounds:self"));
                assertEquals(expected, f.events);
            }
        }
    }

    @Test
    void normalAndPartialBoxesPrecedeAndShortCircuitTheSuperclass() throws Exception {
        Fixture f = new Fixture();
        Candidate other = new Candidate(f.events, "test:other");
        Cuboid6 separate = new Cuboid6(2, 2, 2, 3, 3, 3);
        for (boolean partialOverlap : new boolean[] { false, true }) {
            other.normal = Collections.singletonList(partialOverlap ? separate : Cuboid6.full);
            other.partial = Collections.singletonList(partialOverlap ? Cuboid6.full : separate);
            f.events.clear();
            assertFalse(f.part.occlusionTest(other));
            assertEquals(
                    Arrays.asList("type:other", "normal:other", "partial:other", "boxes:self", "bounds:self"),
                    f.events);
        }
        // Past the overlap checks the trait defers to TMultiPart.occlusionTest, which passes.
        other.normal = Collections.singletonList(separate);
        other.partial = Collections.emptyList();
        f.events.clear();
        assertTrue(f.part.occlusionTest(other));
        assertEquals(
                Arrays.asList("type:other", "normal:other", "partial:other", "boxes:self", "bounds:self"),
                f.events);
    }

    @Test
    void malformedCandidatesFailBeforeBounds() throws Exception {
        Fixture f = new Fixture();
        assertThrows(NullPointerException.class, () -> f.part.occlusionTest(null));
        assertTrue(f.events.isEmpty());
        Candidate other = new Candidate(f.events, null);
        assertThrows(NullPointerException.class, () -> f.part.occlusionTest(other));
        assertEquals(Collections.singletonList("type:other"), f.events);
        f.events.clear();
        other.type = "mcr_face";
        assertThrows(ClassCastException.class, () -> f.part.occlusionTest(other));
        assertEquals(Collections.singletonList("type:other"), f.events);
    }

    private static final class Candidate extends TMultiPart implements JNormalOcclusion, JPartialOcclusion {

        final List<String> events;
        String type;
        Iterable<Cuboid6> normal = Collections.emptyList();
        Iterable<Cuboid6> partial = Collections.emptyList();

        Candidate(List<String> events, String type) {
            this.events = events;
            this.type = type;
        }

        @Override
        public String getType() {
            events.add("type:other");
            return type;
        }

        @Override
        public Iterable<Cuboid6> getOcclusionBoxes() {
            events.add("normal:other");
            return normal;
        }

        @Override
        public Iterable<Cuboid6> getPartialOcclusionBoxes() {
            events.add("partial:other");
            return partial;
        }
    }

    /** Drives PostMicroblockTrait as a plain class with observable virtual calls. */
    public static final class Reference extends PostMicroblockTrait {

        public List<String> events = new ArrayList<>();
        public String label = "self";
        public int selectedShape;
        public Cuboid6 selectedBounds = Cuboid6.full.copy();
        public List<Cuboid6> replacementBoxes;

        public Reference() {
            material_$eq(31);
        }

        @Override
        public int getShape() {
            events.add("shape:" + label);
            return selectedShape;
        }

        @Override
        public Cuboid6 getBounds() {
            events.add("bounds:" + label);
            return selectedBounds;
        }

        @Override
        public String getType() {
            events.add("type:" + label);
            return "mcr_face";
        }

        @Override
        public List<Cuboid6> getOcclusionBoxes() {
            events.add("boxes:" + label);
            return replacementBoxes == null ? super.getOcclusionBoxes() : replacementBoxes;
        }
    }

    /** A face as seen by the post: the base CommonMicroblock trait with observable type, slot and bounds. */
    public static final class Face extends CommonMicroblockTrait {

        public List<String> events = new ArrayList<>();
        public int slot;

        @Override
        public CommonMicroClass microClass() {
            return null;
        }

        @Override
        public String getType() {
            events.add("type:face");
            return "mcr_face";
        }

        @Override
        public int getSlot() {
            events.add("slot:face");
            return slot;
        }

        @Override
        public Cuboid6 getBounds() {
            events.add("bounds:face");
            return Cuboid6.full;
        }
    }

    private static final class Fixture {

        final List<String> events = new ArrayList<>();
        final Microblock part;
        final PostMicroblock post;

        Fixture() throws Exception {
            part = newPost("self");
            post = (PostMicroblock) part;
        }

        Microblock newPost(String label) throws Exception {
            Reference result = new Reference();
            result.label = label;
            result.events = events;
            return result;
        }

        TMultiPart newFace() {
            Face result = new Face();
            result.events = events;
            return result;
        }

        void set(Object target, String name, Class<?> type, Object value) throws Exception {
            target.getClass().getField(name).set(target, value);
        }
    }
}
