package codechicken.microblock;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.world.IBlockAccess;

import org.junit.jupiter.api.Test;

import codechicken.lib.data.MCDataInput;
import codechicken.lib.lighting.LightMatrix;
import codechicken.lib.render.CCRenderState;
import codechicken.lib.vec.BlockCoord;
import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Rotation;
import codechicken.lib.vec.Vector3;
import codechicken.microblock.MicroMaterialRegistry.IMicroMaterial;
import codechicken.multipart.BlockMultipart;
import codechicken.multipart.TMultiPart;
import codechicken.multipart.TileMultipart;
import codechicken.multipart.TileMultipartClient;

class PostMicroblockClientCharacterizationTest {

    @Test
    void onlyMinusOneRendersPhysicalBoundsAndAllOtherPassesUseBothSegments() throws Exception {
        Fixture f = new Fixture();
        assertEquals(41, f.part.material());
        assertNull(f.client.renderBounds1());
        assertNull(f.client.renderBounds2());
        Cuboid6 first = new Cuboid6(0.1, 0.2, 0.3, 0.4, 0.5, 0.6);
        Cuboid6 second = new Cuboid6(0.4, 0.5, 0.6, 0.7, 0.8, 0.9);
        f.client.renderBounds1_$eq(first);
        f.client.renderBounds2_$eq(second);
        for (int pass : new int[] { -1, -2, 0, 1 }) {
            f.clear();
            f.client.render(f.position, pass);
            if (pass == -1) {
                f.assertDraw(0, f.bounds, pass);
                assertEquals(6, f.faces.size());
                assertEquals(Arrays.asList("material", "bounds:self"), f.events);
            } else {
                f.assertDraw(0, first, pass);
                f.assertDraw(6, second, pass);
                assertEquals(12, f.faces.size());
                assertEquals(Collections.singletonList("material"), f.events);
            }
        }
        f.client.renderBounds2_$eq(null);
        f.clear();
        f.client.render(f.position, 0);
        assertEquals(6, f.faces.size());
    }

    @Test
    void renderCachesMaterialButReadsTheSecondSegmentAfterTheFirstDraw() throws Exception {
        Fixture f = new Fixture();
        Cuboid6 second = new Cuboid6(0.2, 0.6, 0.2, 0.8, 1, 0.8);
        f.client.renderBounds1_$eq(f.bounds);
        f.afterFace = () -> {
            f.setUnchecked(f.part, "selectedMaterial", IMicroMaterial.class, null);
            f.client.renderBounds2_$eq(second);
        };
        f.client.render(f.position, 0);
        f.assertDraw(0, f.bounds, 0);
        f.assertDraw(6, second, 0);
        assertEquals(12, f.faces.size());
        assertEquals(Collections.singletonList("material"), f.events);
        f.afterFace = null;
        f.clear();
        assertThrows(NullPointerException.class, () -> f.client.render(f.position, -1));
        assertEquals(Arrays.asList("material", "bounds:self"), f.events);
    }

    @Test
    void worldPassSkipsPostEndsCoveredByTheSameMaterialNextDoor() throws Exception {
        for (int side = 0; side < 6; side++) {
            int axis = side >> 1;
            Fixture f = new Fixture();
            Microblock next = f.newPart("next");
            PostMicroblockClient nextPost = (PostMicroblockClient) next;
            Cuboid6 post = postBox(axis, 4);
            f.client.renderBounds1_$eq(post);

            nextPost.renderBounds1_$eq(postBox(axis, 4));
            assertEquals(1 << side, f.skippedSides(side, next));
            nextPost.renderBounds1_$eq(postBox(axis, 6));
            assertEquals(1 << side, f.skippedSides(side, next));
            nextPost.renderBounds1_$eq(postBox(axis, 2));
            assertEquals(0, f.skippedSides(side, next));
            nextPost.renderBounds1_$eq(postBox((axis + 1) % 3, 4));
            assertEquals(0, f.skippedSides(side, next));

            // Only the half of a split post that reaches the boundary counts
            Cuboid6 low = post.copy();
            Cuboid6 high = post.copy();
            MicroOcclusion.shrink(low, new Cuboid6(0.25, 0.25, 0.25, 0.75, 0.75, 0.75), axis << 1 | 1);
            MicroOcclusion.shrink(high, new Cuboid6(0.25, 0.25, 0.25, 0.75, 0.75, 0.75), axis << 1);
            nextPost.renderBounds1_$eq(low);
            assertEquals((side & 1) == 1 ? 1 << side : 0, f.skippedSides(side, next));
            nextPost.renderBounds2_$eq(high);
            assertEquals(1 << side, f.skippedSides(side, next));
            f.client.renderBounds1_$eq(low);
            f.client.renderBounds2_$eq(high);
            assertEquals(1 << side + 6 * (side & 1), f.skippedSides(side, next));
            f.client.renderBounds1_$eq(post);
            f.client.renderBounds2_$eq(null);

            next.material_$eq(42);
            assertEquals(0, f.skippedSides(side, next));

            FaceMicroblockTraitsCharacterizationTest.Reference cover = new FaceMicroblockTraitsCharacterizationTest.Reference();
            cover.renderBounds_$eq(
                    new Cuboid6(0, 0, 0, 1, 0.125, 1).apply(Rotation.sideRotations[side ^ 1].at(Vector3.center)));
            assertEquals(0, f.skippedSides(side, cover));
            cover.material_$eq(41);
            assertEquals(1 << side, f.skippedSides(side, cover));
        }
    }

    @Test
    void shrinkPriorityUsesSizeThenTransparencyThenAxisWithRepeatedVirtualReads() throws Exception {
        Fixture f = new Fixture();
        Microblock other = f.newPart("other");
        for (int ownSize : new int[] { -1, 2, 4, 6 }) {
            for (int otherSize : new int[] { -1, 2, 4, 6 }) {
                for (boolean ownTransparent : new boolean[] { false, true }) {
                    for (boolean otherTransparent : new boolean[] { false, true }) {
                        for (int axis = 0; axis < 3; axis++) {
                            f.set(f.part, "selectedSize", int.class, ownSize);
                            f.set(other, "selectedSize", int.class, otherSize);
                            f.set(f.part, "transparent", boolean.class, ownTransparent);
                            f.set(other, "transparent", boolean.class, otherTransparent);
                            f.set(f.part, "selectedShape", int.class, axis);
                            f.set(other, "selectedShape", int.class, 1);
                            f.clear();
                            boolean expected = ownSize != otherSize ? ownSize < otherSize
                                    : ownTransparent != otherTransparent ? ownTransparent : axis > 1;
                            assertEquals(expected, f.client.thisShrinks((PostMicroblock) other));
                            List<String> calls = new ArrayList<>(Arrays.asList("size:self", "size:other"));
                            if (ownSize != otherSize) calls.addAll(Arrays.asList("size:self", "size:other"));
                            else {
                                calls.addAll(Arrays.asList("transparent:self", "transparent:other"));
                                calls.addAll(
                                        ownTransparent != otherTransparent
                                                ? Collections.singletonList("transparent:self")
                                                : Arrays.asList("shape:self", "shape:other"));
                            }
                            assertEquals(calls, f.events);
                        }
                    }
                }
            }
        }
        f.set(f.part, "selectedSize", int.class, 2);
        f.set(f.part, "sizeAdvance", int.class, 5);
        f.set(other, "selectedSize", int.class, 3);
        assertFalse(f.client.thisShrinks((PostMicroblock) other));
        f.set(f.part, "sizeAdvance", int.class, 0);
        f.set(f.part, "selectedSize", int.class, 3);
        f.set(f.part, "transparent", boolean.class, false);
        f.set(f.part, "flipTransparency", boolean.class, true);
        f.set(other, "transparent", boolean.class, true);
        assertTrue(f.client.thisShrinks((PostMicroblock) other));
    }

    @Test
    void lifecycleKeepsSuperOrderingPacketIdentityAndShortCircuitOnFailure() throws Exception {
        // onAdded and read reach TMultiPart's onWorldJoin and readDesc; onPartChanged never calls its predecessor.
        Fixture f = new Fixture();
        f.part.bind(new SlotTile());
        f.set(f.part, "runRecalc", boolean.class, false);
        f.part.onAdded();
        assertEquals(Arrays.asList("superAdded", "recalc"), f.lifecycleEvents());
        f.clear();
        MCDataInput packet = (MCDataInput) Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[] { MCDataInput.class },
                (proxy, method, args) -> { throw new AssertionError(method.getName()); });
        f.part.read(packet);
        assertSame(packet, ((Reference) f.part).seenPacket);
        assertEquals(Arrays.asList("superRead", "recalc"), f.lifecycleEvents());
        f.clear();
        f.part.onPartChanged(null);
        assertEquals(Collections.singletonList("recalc"), f.lifecycleEvents());
        f.set(f.part, "failSuper", boolean.class, true);
        f.clear();
        assertThrows(IllegalStateException.class, f.part::onAdded);
        assertEquals(Collections.singletonList("superAdded"), f.lifecycleEvents());
        f.clear();
        assertThrows(IllegalStateException.class, () -> f.part.read(packet));
        assertEquals(Collections.singletonList("superRead"), f.lifecycleEvents());
    }

    @Test
    void equalityUsesTheOtherReceiverEvenForTheSameObjectAndCanSuppressShrinking() throws Exception {
        Fixture f = new Fixture();
        Microblock other = f.newPart("other");
        f.set(other, "forceEquality", boolean.class, true);
        f.set(other, "equalityResult", boolean.class, true);
        f.client.shrinkPost((PostMicroblock) other);
        assertEquals(Arrays.asList("post", "equals:other"), f.events);
        f.clear();
        f.client.shrinkPost(f.client);
        assertEquals(Arrays.asList("post", "equals:self"), f.events);
        f.set(f.part, "forceEquality", boolean.class, true);
        f.set(f.part, "equalityResult", boolean.class, false);
        f.clear();
        f.client.shrinkPost(f.client);
        assertEquals(
                Arrays.asList(
                        "post",
                        "equals:self",
                        "size:self",
                        "size:self",
                        "transparent:self",
                        "transparent:self",
                        "shape:self",
                        "shape:self"),
                f.events);
    }

    @Test
    void splitBoundsCopyOnceAndReadOtherBoundsAndOwnAxisTwice() throws Exception {
        Fixture f = new Fixture();
        Microblock other = f.newPart("other");
        Cuboid6 crossing = new Cuboid6(0, 0.25, 0, 1, 0.75, 1);
        f.set(other, "bounds", Cuboid6.class, crossing);
        f.set(other, "selectedSize", int.class, 4);
        f.client.renderBounds1_$eq(f.bounds.copy());
        f.client.shrinkPost((PostMicroblock) other);
        assertEquals(0.25, f.client.renderBounds1().max.y);
        assertEquals(0.75, f.client.renderBounds2().min.y);
        assertNotSame(f.bounds, f.client.renderBounds2());
        assertEquals(0, f.bounds.min.y);
        assertEquals(1, f.bounds.max.y);
        assertEquals(2, Collections.frequency(f.events, "bounds:other"));
        assertEquals(2, Collections.frequency(f.events, "shape:self"));
        Cuboid6 second = f.client.renderBounds2();
        f.clear();
        f.client.shrinkPost((PostMicroblock) other);
        assertSame(second, f.client.renderBounds2());
        assertFalse(f.events.contains("bounds:self"));
        f.client.renderBounds1_$eq(Cuboid6.full.copy());
        f.client.renderBounds2_$eq(Cuboid6.full.copy());
        f.set(f.part, "shapeAdvance", int.class, 1);
        f.client.shrinkPost((PostMicroblock) other);
        assertEquals(0.25, f.client.renderBounds1().max.y);
        assertEquals(1, f.client.renderBounds2().min.z);
        assertEquals(0, f.client.renderBounds2().min.y);
    }

    @Test
    void recalculationResetsThenDispatchesBothFacesAndEveryPartInOrder() throws Exception {
        Fixture f = new Fixture();
        Microblock equal = f.newPart("equal");
        Microblock other = f.newPart("other");
        f.set(equal, "forceEquality", boolean.class, true);
        f.set(equal, "equalityResult", boolean.class, true);
        f.set(f.part, "runShrinks", boolean.class, false);
        TileMultipart tile = new TileMultipart();
        tile.setPartList(Arrays.asList(null, new BarePart("bare"), f.part, equal, other));
        f.part.bind(tile);
        f.client.renderBounds2_$eq(Cuboid6.full);
        f.clear();
        f.client.recalcBounds();
        assertEquals(
                Arrays.asList(
                        "recalc",
                        "bounds:self",
                        "shape:self",
                        "face:0",
                        "shape:self",
                        "face:1",
                        "tile:self",
                        "equals:self",
                        "equals:equal",
                        "equals:other",
                        "post"),
                f.events);
        assertNotSame(f.bounds, f.client.renderBounds1());
        assertBounds(f.bounds, f.client.renderBounds1());
        assertNull(f.client.renderBounds2());
    }

    @Test
    void faceFiltersAndFailuresPreserveStateAndCallOrdering() throws Exception {
        Fixture f = new Fixture();
        SlotTile tile = new SlotTile();
        f.part.bind(tile);
        Cuboid6 render = f.bounds.copy();
        f.client.renderBounds1_$eq(render);
        f.client.shrinkFace(0);
        tile.part = new BarePart("other");
        f.client.shrinkFace(0);
        assertSame(render, f.client.renderBounds1());
        assertBounds(f.bounds, render);
        tile.part = new BarePart(null);
        assertThrows(NullPointerException.class, () -> f.client.shrinkFace(0));
        tile.part = new BarePart("mcr_face");
        assertThrows(ClassCastException.class, () -> f.client.shrinkFace(0));
        f.client.renderBounds2_$eq(render);
        f.set(f.part, "bounds", Cuboid6.class, null);
        assertThrows(NullPointerException.class, f.client::recalcBounds);
        assertSame(render, f.client.renderBounds2());
    }

    /** The bounds PostMicroClass gives a post; that class does not load outside Forge. */
    private static Cuboid6 postBox(int axis, int size) {
        double min = 0.5 - size / 16D;
        double max = 0.5 + size / 16D;
        return new Cuboid6(min, 0, min, max, 1, max).apply(Rotation.sideRotations[axis << 1].at(Vector3.center));
    }

    private static void assertBounds(Cuboid6 expected, Cuboid6 actual) {
        assertArrayEquals(
                new double[] { expected.min.x, expected.min.y, expected.min.z, expected.max.x, expected.max.y,
                        expected.max.z },
                new double[] { actual.min.x, actual.min.y, actual.min.z, actual.max.x, actual.max.y, actual.max.z },
                1e-12);
    }

    private static final class BarePart extends TMultiPart {

        final String type;

        BarePart(String type) {
            this.type = type;
        }

        @Override
        public String getType() {
            return type;
        }
    }

    private static final class SlotTile extends TileMultipart {

        TMultiPart part;

        @Override
        public TMultiPart partMap(int slot) {
            return part;
        }

        @Override
        public void markRender() {}

        @Override
        public void notifyPartChange(TMultiPart part) {}
    }

    private static final class Face {

        final Cuboid6 bounds;
        final Vector3 position;
        final int pass;
        final int side;

        Face(Object[] args) {
            position = (Vector3) args[0];
            pass = (Integer) args[1];
            bounds = (Cuboid6) args[2];
            side = MicroblockRender.face().get().side;
        }
    }

    /** Drives PostMicroblockClientTrait as a plain class with observable virtual reads and predecessors. */
    public static final class Reference extends PostMicroblockClientTrait {

        public List<String> events = new ArrayList<>();
        public boolean failSuper;
        public MCDataInput seenPacket;
        public String label = "self";
        public IMicroMaterial selectedMaterial;
        public Cuboid6 bounds = new Cuboid6(0.375, 0, 0.375, 0.625, 1, 0.625);
        public int selectedSize = 2;
        public int sizeAdvance;
        public int selectedShape;
        public int shapeAdvance;
        public boolean transparent;
        public boolean flipTransparency;
        public boolean runRecalc = true;
        public boolean runShrinks = true;
        public boolean forceEquality;
        public boolean equalityResult;

        public Reference() {
            material_$eq(41);
        }

        @Override
        public void onWorldJoin() {
            events.add("superAdded");
            if (failSuper) throw new IllegalStateException("super");
        }

        @Override
        public void readDesc(MCDataInput packet) {
            events.add("superRead");
            if (failSuper) throw new IllegalStateException("super");
            seenPacket = packet;
        }

        @Override
        public String getType() {
            return "mcr_post";
        }

        @Override
        public MicroblockClass microClass() {
            throw new AssertionError("class must not be read");
        }

        @Override
        public List<Cuboid6> getOcclusionBoxes() {
            throw new AssertionError("occlusion boxes");
        }

        @Override
        public List<Cuboid6> getPartialOcclusionBoxes() {
            throw new AssertionError("partial boxes");
        }

        @Override
        public int itemClassID() {
            throw new AssertionError("item class");
        }

        @Override
        public float getResistanceFactor() {
            throw new AssertionError("resistance");
        }

        @Override
        public boolean canPlaceTorchOnTop() {
            throw new AssertionError("torch");
        }

        @Override
        public IMicroMaterial getIMaterial() {
            events.add("material");
            return selectedMaterial;
        }

        @Override
        public Cuboid6 getBounds() {
            events.add("bounds:" + label);
            return bounds;
        }

        @Override
        public int getSize() {
            events.add("size:" + label);
            int result = selectedSize;
            selectedSize += sizeAdvance;
            return result;
        }

        @Override
        public int getShape() {
            events.add("shape:" + label);
            int result = selectedShape;
            selectedShape += shapeAdvance;
            return result;
        }

        @Override
        public boolean isTransparent() {
            events.add("transparent:" + label);
            boolean result = transparent;
            if (flipTransparency) transparent = !transparent;
            return result;
        }

        @Override
        public TileMultipart tile() {
            events.add("tile:" + label);
            return super.tile();
        }

        @Override
        public void recalcBounds() {
            events.add("recalc");
            if (runRecalc) super.recalcBounds();
        }

        @Override
        public void shrinkFace(int side) {
            events.add("face:" + side);
            if (runShrinks) super.shrinkFace(side);
        }

        @Override
        public void shrinkPost(PostMicroblock post) {
            events.add("post");
            if (runShrinks) super.shrinkPost(post);
        }

        @Override
        public boolean equals(Object other) {
            events.add("equals:" + label);
            return forceEquality ? equalityResult : super.equals(other);
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(this);
        }
    }

    private static final class Fixture {

        final List<String> events = new ArrayList<>();
        final List<Face> faces = new ArrayList<>();
        final Microblock part;
        final PostMicroblockClient client;
        final Cuboid6 bounds;
        final Vector3 position = new Vector3(2, 3, 4);
        Runnable afterFace;

        Fixture() throws Exception {
            part = newPart("self");
            client = (PostMicroblockClient) part;
            bounds = ((Reference) part).bounds;
            IMicroMaterial material = (IMicroMaterial) Proxy.newProxyInstance(
                    getClass().getClassLoader(),
                    new Class<?>[] { IMicroMaterial.class },
                    (proxy, method, args) -> {
                        assertEquals("renderMicroFace", method.getName());
                        faces.add(new Face(args));
                        if (afterFace != null) afterFace.run();
                        return null;
                    });
            set(part, "selectedMaterial", IMicroMaterial.class, material);
        }

        Microblock newPart(String label) {
            Reference result = new Reference();
            result.events = events;
            result.label = label;
            return result;
        }

        List<String> lifecycleEvents() {
            List<String> result = new ArrayList<>(events);
            result.removeIf(e -> e.startsWith("tile:"));
            return result;
        }

        void set(Object target, String name, Class<?> type, Object value) throws Exception {
            Reference.class.getField(name).set(target, value);
        }

        void setUnchecked(Object target, String name, Class<?> type, Object value) {
            try {
                set(target, name, type, value);
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        }

        void clear() {
            events.clear();
            faces.clear();
        }

        /** Renders with next in the block on side; one bit per undrawn face, from bit 6 for the second segment. */
        int skippedSides(int side, TMultiPart next) {
            BlockCoord pos = new BlockCoord(0, 64, 0).offset(side);
            TileMultipartClient tile = new TileMultipartClient();
            tile.setPartList(Collections.singletonList(next));
            Block block = new BlockMultipart();
            IBlockAccess world = (IBlockAccess) Proxy.newProxyInstance(
                    getClass().getClassLoader(),
                    new Class<?>[] { IBlockAccess.class },
                    (proxy, method, args) -> {
                        boolean found = pos.equals(new BlockCoord((int) args[0], (int) args[1], (int) args[2]));
                        switch (method.getName()) {
                            case "getBlock":
                                return found ? block : null;
                            case "getTileEntity":
                                return found ? tile : null;
                            default:
                                throw new AssertionError("Unexpected world read: " + method.getName());
                        }
                    });
            LightMatrix lights = CCRenderState.instance().lightMatrix;
            lights.locate(world, 0, 64, 0);
            clear();
            try {
                client.render(position, 1);
            } finally {
                lights.access = null;
            }
            int skipped = client.renderBounds2() == null ? 0x3f : 0xfff;
            for (Face face : faces) {
                int bit = 1 << face.side + (face.bounds == client.renderBounds1() ? 0 : 6);
                assertTrue((skipped & bit) != 0, "face drawn twice");
                skipped &= ~bit;
            }
            return skipped;
        }

        void assertDraw(int offset, Cuboid6 bounds, int pass) {
            for (int side = 0; side < 6; side++) {
                Face face = faces.get(offset + side);
                assertSame(bounds, face.bounds);
                assertSame(position, face.position);
                assertEquals(pass, face.pass);
                assertEquals(side, face.side);
            }
        }
    }
}
