package codechicken.microblock;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import codechicken.lib.data.MCDataInput;
import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Vector3;
import codechicken.multipart.TMultiPart;
import codechicken.multipart.TileMultipart;

class TMicroOcclusionClientCharacterizationTest {

    @Test
    void lifecycleCallsSuperThenVirtualRecalcWithOriginalArguments() throws Exception {
        // onAdded and read reach TMultiPart's onWorldJoin and readDesc; onPartChanged's predecessor is empty.
        Fixture f = new Fixture();
        f.set("runRecalc", boolean.class, false);
        assertNull(f.client.renderBounds());
        assertEquals(0, f.client.renderMask());
        f.part.onAdded();
        assertEquals(Arrays.asList("superAdded", "recalc"), f.events);
        f.events.clear();
        f.part.onPartChanged(f.part);
        assertEquals(Collections.singletonList("recalc"), f.events);
        f.events.clear();
        MCDataInput packet = (MCDataInput) Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[] { MCDataInput.class },
                (proxy, method, args) -> { throw new AssertionError("Unexpected packet read: " + method.getName()); });
        f.part.read(packet);
        assertSame(packet, f.get("seenPacket"));
        assertEquals(Arrays.asList("superRead", "recalc"), f.events);
        f.events.clear();
        f.part.read(null);
        assertNull(f.get("seenPacket"));
        f.part.onPartChanged(null);
        assertEquals(Arrays.asList("superRead", "recalc", "recalc"), f.events);
    }

    @Test
    void predecessorFailuresSkipRecalculationAndRecalcFailuresFollowSuper() throws Exception {
        Fixture f = new Fixture();
        RuntimeException failure = new IllegalStateException("sentinel");
        f.client.renderBounds_$eq(Cuboid6.full);
        f.client.renderMask_$eq(91);
        Runnable[] calls = { f.part::onAdded, () -> f.part.read(null) };
        String[] names = { "superAdded", "superRead" };
        for (int i = 0; i < calls.length; i++) {
            f.set("failure", RuntimeException.class, failure);
            f.events.clear();
            assertSame(failure, assertThrows(IllegalStateException.class, calls[i]::run));
            assertEquals(Collections.singletonList(names[i]), f.events);
            f.set("failure", RuntimeException.class, null);
            f.set("recalcFailure", RuntimeException.class, failure);
            f.events.clear();
            assertSame(failure, assertThrows(IllegalStateException.class, calls[i]::run));
            assertEquals(Arrays.asList(names[i], "recalc"), f.events);
            assertSame(Cuboid6.full, f.client.renderBounds());
            assertEquals(91, f.client.renderMask());
            f.set("recalcFailure", RuntimeException.class, null);
        }
        f.set("recalcFailure", RuntimeException.class, failure);
        f.events.clear();
        assertSame(failure, assertThrows(IllegalStateException.class, () -> f.part.onPartChanged(null)));
        assertEquals(Collections.singletonList("recalc"), f.events);
        assertSame(Cuboid6.full, f.client.renderBounds());
        assertEquals(91, f.client.renderMask());
    }

    @Test
    void lifecycleRecalculatesUsingStatePublishedByItsPredecessor() throws Exception {
        Fixture f = new Fixture();
        Cuboid6 changed = new Cuboid6(0.2, 0.3, 0.4, 0.8, 0.9, 1);
        f.set("afterSuper", Runnable.class, (Runnable) () -> {
            try {
                f.set("bounds", Cuboid6.class, changed);
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });
        for (Runnable call : new Runnable[] { f.part::onAdded, () -> f.part.read(null) }) {
            f.set("bounds", Cuboid6.class, null);
            f.client.renderMask_$eq(63);
            call.run();
            assertNotSame(changed, f.client.renderBounds());
            assertBounds(changed, f.client.renderBounds());
            assertEquals(0, f.client.renderMask());
        }
    }

    @Test
    void recalculationPublishesVirtualCopyBeforeTraversalAndReplacesOldMask() throws Exception {
        Fixture f = new Fixture();
        Cuboid6 copy = new Cuboid6(0.1, 0.2, 0.3, 0.7, 0.8, 0.9);
        f.set("bounds", Cuboid6.class, new Cuboid6(Cuboid6.full) {

            @Override
            public Cuboid6 copy() {
                f.events.add("copy");
                return copy;
            }
        });
        f.client.renderMask_$eq(45);
        f.tile.onVisit = () -> {
            assertSame(copy, f.client.renderBounds());
            assertEquals(45, f.client.renderMask());
        };
        f.client.recalcBounds();
        assertEquals(Arrays.asList("recalc", "bounds", "copy"), f.events);
        assertEquals(Arrays.asList(0, 1, 2, 3, 5), f.tile.visited);
        assertSame(copy, f.client.renderBounds());
        assertEquals(0, f.client.renderMask());
    }

    @Test
    void priorityControlsClippingAndOpaqueMaskAndEveryRecalcStartsFromPhysicalBounds() throws Exception {
        Fixture f = new Fixture();
        Fixture neighbor = new Fixture();
        neighbor.set("slot", int.class, 0);
        neighbor.set("size", int.class, 1);
        neighbor.set("bounds", Cuboid6.class, new Cuboid6(0, 0, 0, 1, 0.125, 1));
        f.tile.parts[0] = neighbor.part;
        f.client.recalcBounds();
        assertEquals(1, f.client.renderMask());
        assertEquals(0, f.client.renderBounds().min.y);
        neighbor.set("size", int.class, 4);
        neighbor.set("bounds", Cuboid6.class, new Cuboid6(0, 0, 0, 1, 0.5, 1));
        Cuboid6 previous = f.client.renderBounds();
        f.client.recalcBounds();
        assertNotSame(previous, f.client.renderBounds());
        assertEquals(0.5, f.client.renderBounds().min.y);
        assertEquals(0, f.client.renderMask());
        assertEquals(0, ((Cuboid6) f.get("bounds")).min.y);
        f.tile.parts[0] = null;
        f.client.recalcBounds();
        assertEquals(0, f.client.renderBounds().min.y);
        assertEquals(0, f.client.renderMask());
    }

    @Test
    void copyFailuresKeepOldStateAndTraversalFailureKeepsPublishedPartialBoundsAndOldMask() throws Exception {
        Fixture f = new Fixture();
        Cuboid6 old = Cuboid6.full.copy();
        f.client.renderBounds_$eq(old);
        f.client.renderMask_$eq(37);
        f.set("bounds", Cuboid6.class, null);
        assertThrows(NullPointerException.class, f.client::recalcBounds);
        assertSame(old, f.client.renderBounds());
        RuntimeException failure = new IllegalStateException("copy");
        f.set("bounds", Cuboid6.class, new Cuboid6(Cuboid6.full) {

            @Override
            public Cuboid6 copy() {
                throw failure;
            }
        });
        assertSame(failure, assertThrows(IllegalStateException.class, f.client::recalcBounds));
        assertSame(old, f.client.renderBounds());
        assertEquals(37, f.client.renderMask());
        f.set("bounds", Cuboid6.class, old);
        Fixture neighbor = new Fixture();
        neighbor.set("slot", int.class, 0);
        neighbor.set("size", int.class, 4);
        neighbor.set("bounds", Cuboid6.class, new Cuboid6(0, 0, 0, 1, 0.5, 1));
        f.tile.parts[0] = neighbor.part;
        f.tile.onVisit = () -> { if (f.tile.visited.size() == 2) throw failure; };
        assertSame(failure, assertThrows(IllegalStateException.class, f.client::recalcBounds));
        assertNotSame(old, f.client.renderBounds());
        assertEquals(0.5, f.client.renderBounds().min.y);
        assertEquals(0, old.min.y);
        assertEquals(37, f.client.renderMask());
    }

    private static void assertBounds(Cuboid6 expected, Cuboid6 actual) {
        assertArrayEquals(
                new double[] { expected.min.x, expected.min.y, expected.min.z, expected.max.x, expected.max.y,
                        expected.max.z },
                new double[] { actual.min.x, actual.min.y, actual.min.z, actual.max.x, actual.max.y, actual.max.z },
                1e-12);
    }

    private static final class SlotTile extends TileMultipart {

        final TMultiPart[] parts = new TMultiPart[27];
        final List<Integer> visited = new ArrayList<>();
        Runnable onVisit;

        @Override
        public TMultiPart partMap(int slot) {
            visited.add(slot);
            if (onVisit != null) onVisit.run();
            return parts[slot];
        }

        @Override
        public void markRender() {}

        @Override
        public void notifyPartChange(TMultiPart part) {}
    }

    /** Drives TMicroOcclusionClientTrait as a plain class with observable lifecycle predecessors. */
    public static final class Reference extends TMicroOcclusionClientTrait {

        public List<String> events = new ArrayList<>();
        public RuntimeException failure;
        public MCDataInput seenPacket;
        public Runnable afterSuper;
        public Cuboid6 bounds = new Cuboid6(0, 0, 0, 0.25, 1, 1);
        public int slot = 4;
        public int size = 2;
        public boolean transparent;
        public boolean runRecalc = true;
        public RuntimeException recalcFailure;

        private void predecessor(String name) {
            events.add(name);
            if (failure != null) throw failure;
            if (afterSuper != null) afterSuper.run();
        }

        @Override
        public void onWorldJoin() {
            predecessor("superAdded");
        }

        @Override
        public void readDesc(MCDataInput packet) {
            seenPacket = packet;
            predecessor("superRead");
        }

        @Override
        public String getType() {
            return "test:micro_occlusion_client";
        }

        @Override
        public MicroblockClass microClass() {
            throw new AssertionError("class must not be read");
        }

        @Override
        public int itemClassID() {
            throw new AssertionError("item class must not be read");
        }

        @Override
        public Cuboid6 getBounds() {
            events.add("bounds");
            return bounds;
        }

        @Override
        public int getSlot() {
            return slot;
        }

        @Override
        public int getSize() {
            return size;
        }

        @Override
        public int getMaterial() {
            return 0;
        }

        @Override
        public boolean isTransparent() {
            return transparent;
        }

        @Override
        public boolean edgeCornerOcclusionTest(TMicroOcclusion edge, TMicroOcclusion corner) {
            return TMicroOcclusionLogic.edgeCornerOcclusionTest(edge, corner);
        }

        @Override
        public void render(Vector3 pos, int pass) {
            throw new AssertionError("render");
        }

        @Override
        public void recalcBounds() {
            events.add("recalc");
            if (recalcFailure != null) throw recalcFailure;
            if (runRecalc) super.recalcBounds();
        }
    }

    private static final class Fixture {

        final Reference reference = new Reference();
        final TMultiPart part = reference;
        final TMicroOcclusionClient client = reference;
        final List<String> events = reference.events;
        final SlotTile tile = new SlotTile();

        Fixture() {
            part.bind(tile);
        }

        void set(String name, Class<?> type, Object value) throws Exception {
            Reference.class.getField(name).set(reference, value);
        }

        Object get(String name) throws Exception {
            return Reference.class.getField(name).get(reference);
        }
    }
}
