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

import codechicken.lib.lighting.LightMatrix;
import codechicken.lib.render.CCRenderState;
import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Vector3;
import codechicken.microblock.MicroMaterialRegistry.IMicroMaterial;
import codechicken.multipart.BlockMultipart;
import codechicken.multipart.TMultiPart;
import codechicken.multipart.TileMultipartClient;

/** Characterizes FaceMicroblockClientTrait rendering. */
class FaceMicroblockTraitsCharacterizationTest {

    @Test
    void negativePassUsesPhysicalBoundsAndIgnoresTransparencyAndMasks() throws Exception {
        Fixture f = new Fixture();
        assertEquals(37, f.part.material());
        assertNull(f.client.renderBounds());
        assertEquals(0, f.client.renderMask());
        f.client.renderMask_$eq(63);
        for (int pass : new int[] { -1, -7 }) {
            f.clear();
            f.client.render(f.position, pass);
            assertDraw(f, 0, 6, f.bounds, pass, 0);
            assertEquals(6, f.faces.size());
            assertEquals(Arrays.asList("material", "bounds"), f.events);
        }
    }

    @Test
    void transparentPassRendersExactlyTheUnmaskedShrunkFaces() throws Exception {
        Fixture f = new Fixture();
        f.set("transparent", boolean.class, true);
        f.client.renderBounds_$eq(f.shrunk);
        for (int mask = 0; mask < 64; mask++) {
            f.clear();
            f.client.renderMask_$eq(mask);
            f.client.render(f.position, 2);
            int count = 6 - Integer.bitCount(mask);
            assertDraw(f, 0, count, f.shrunk, 2, mask);
            assertEquals(count, f.faces.size());
            assertEquals(Arrays.asList("transparent", "material"), f.events);
        }
    }

    @Test
    void opaquePassRendersShrunkSidesThenTheOuterFaceForEveryMaskAndSlot() throws Exception {
        Fixture f = new Fixture();
        f.client.renderBounds_$eq(f.shrunk);
        for (int slot = 0; slot < 6; slot++) {
            f.set("selectedSlot", int.class, slot);
            for (int mask = 0; mask < 64; mask++) {
                f.clear();
                f.client.renderMask_$eq(mask);
                f.client.render(f.position, 0);
                int innerMask = mask | 1 << slot;
                int count = 6 - Integer.bitCount(innerMask);
                assertDraw(f, 0, count, f.shrunk, 0, innerMask);
                assertDraw(f, count, 1, Cuboid6.full, 0, ~(1 << slot));
                assertEquals(count + 1, f.faces.size());
                assertEquals(Arrays.asList("transparent", "material", "slot:" + slot, "slot:" + slot), f.events);
            }
        }
    }

    @Test
    void opaquePassCachesMaterialButEvaluatesTheSlotAgainAfterTheFirstDraw() throws Exception {
        Fixture f = new Fixture();
        f.client.renderBounds_$eq(f.shrunk);
        f.set("selectedSlot", int.class, 2);
        f.set("slotAdvance", int.class, 1);
        IMicroMaterial material = f.material;
        f.afterFace = () -> {
            try {
                f.set("selectedMaterial", IMicroMaterial.class, null);
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        };
        f.client.render(f.position, 1);
        assertDraw(f, 0, 5, f.shrunk, 1, 1 << 2);
        assertDraw(f, 5, 1, Cuboid6.full, 1, ~(1 << 3));
        assertEquals(6, f.faces.size());
        for (Face face : f.faces) assertSame(material, face.material);
        assertEquals(Arrays.asList("transparent", "material", "slot:2", "slot:3"), f.events);
    }

    @Test
    void missingMaterialFailsOnlyWhenAnUnmaskedFaceIsEmitted() throws Exception {
        Fixture f = new Fixture();
        f.set("selectedMaterial", IMicroMaterial.class, null);
        f.set("transparent", boolean.class, true);
        f.client.renderBounds_$eq(f.shrunk);
        f.client.renderMask_$eq(63);
        assertDoesNotThrow(() -> f.client.render(f.position, 0));
        assertTrue(f.faces.isEmpty());
        f.client.renderMask_$eq(0);
        assertThrows(NullPointerException.class, () -> f.client.render(f.position, 0));
        f.set("transparent", boolean.class, false);
        f.client.renderMask_$eq(63);
        f.clear();
        assertThrows(NullPointerException.class, () -> f.client.render(f.position, 0));
        assertEquals(Arrays.asList("transparent", "material", "slot:0", "slot:0"), f.events);
    }

    @Test
    void worldPassSkipsBoundaryFacesCoveredByTheSameMaterialNextDoor() throws Exception {
        Fixture f = new Fixture();
        Fixture next = new Fixture();
        f.set("transparent", boolean.class, true);
        Cuboid6 slab = new Cuboid6(0, 0, 0, 1, 0.125, 1);
        f.client.renderBounds_$eq(slab);
        next.client.renderBounds_$eq(slab.copy());
        TileMultipartClient tile = new TileMultipartClient();
        tile.setPartList(Collections.<TMultiPart>singletonList(next.part));
        Block block = new BlockMultipart();
        IBlockAccess world = (IBlockAccess) Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[] { IBlockAccess.class },
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getBlock":
                            return (Integer) args[0] == 1 ? block : null;
                        case "getTileEntity":
                            return (Integer) args[0] == 1 ? tile : null;
                        default:
                            throw new AssertionError("Unexpected world read: " + method.getName());
                    }
                });
        LightMatrix lights = CCRenderState.instance().lightMatrix;
        lights.locate(world, 0, 64, 0);
        try {
            f.client.render(f.position, 1);
            assertDraw(f, 0, 5, slab, 1, 1 << 5);
            assertEquals(5, f.faces.size());
            next.part.material_$eq(38);
            f.clear();
            f.client.render(f.position, 1);
            assertDraw(f, 0, 6, slab, 1, 0);
            assertEquals(6, f.faces.size());
        } finally {
            lights.access = null;
        }
    }

    private static void assertDraw(Fixture f, int offset, int count, Cuboid6 bounds, int pass, int mask) {
        int index = offset;
        for (int side = 0; side < 6; side++) {
            if ((mask & 1 << side) != 0) continue;
            Face face = f.faces.get(index++);
            assertEquals(side, face.side);
            assertSame(bounds, face.bounds);
            assertSame(f.position, face.position);
            assertEquals(pass, face.pass);
        }
        assertEquals(offset + count, index);
    }

    private static final class Face {

        final Object material;
        final Vector3 position;
        final Cuboid6 bounds;
        final int pass;
        final int side;

        Face(Object material, Object[] args) {
            this.material = material;
            position = (Vector3) args[0];
            pass = (Integer) args[1];
            bounds = (Cuboid6) args[2];
            side = MicroblockRender.face().get().side;
        }
    }

    /** Drives FaceMicroblockClientTrait as a plain class; CommonMicroblock members forward as the base trait does. */
    public static final class Reference extends FaceMicroblockClientTrait {

        public List<String> events = new ArrayList<>();
        public IMicroMaterial selectedMaterial;
        public Cuboid6 bounds = new Cuboid6(0, 0, 0, 1, 0.25, 1);
        public boolean transparent;
        public int selectedSlot;
        public int slotAdvance;

        public Reference() {
            material_$eq(37);
        }

        @Override
        public CommonMicroClass microClass() {
            return null;
        }

        @Override
        public IMicroMaterial getIMaterial() {
            events.add("material");
            return selectedMaterial;
        }

        @Override
        public boolean isTransparent() {
            events.add("transparent");
            return transparent;
        }

        @Override
        public Cuboid6 getBounds() {
            events.add("bounds");
            return bounds;
        }

        @Override
        public int getSlot() {
            events.add("slot:" + selectedSlot);
            int slot = selectedSlot;
            selectedSlot += slotAdvance;
            return slot;
        }

        @Override
        public int getSlotMask() {
            return MicroblockTraitLogic.getSlotMask(this);
        }

        @Override
        public List<Cuboid6> getPartialOcclusionBoxes() {
            return MicroblockTraitLogic.getPartialOcclusionBoxes(this);
        }

        @Override
        public int itemClassID() {
            return MicroblockTraitLogic.itemClassID(this);
        }

        @Override
        public boolean edgeCornerOcclusionTest(TMicroOcclusion edge, TMicroOcclusion corner) {
            return TMicroOcclusionLogic.edgeCornerOcclusionTest(edge, corner);
        }
    }

    private static final class Fixture {

        final Reference part = new Reference();
        final FaceMicroblockClient client = part;
        final List<String> events = part.events;
        final List<Face> faces = new ArrayList<>();
        final Vector3 position = new Vector3(2, 3, 4);
        final Cuboid6 shrunk = new Cuboid6(0.1, 0.05, 0.2, 0.8, 0.2, 0.9);
        final Cuboid6 bounds = part.bounds;
        final IMicroMaterial material;
        Runnable afterFace;

        Fixture() throws Exception {
            material = (IMicroMaterial) Proxy.newProxyInstance(
                    getClass().getClassLoader(),
                    new Class<?>[] { IMicroMaterial.class },
                    (proxy, method, args) -> {
                        assertEquals("renderMicroFace", method.getName());
                        faces.add(new Face(proxy, args));
                        if (afterFace != null) afterFace.run();
                        return null;
                    });
            set("selectedMaterial", IMicroMaterial.class, material);
        }

        void set(String name, Class<?> type, Object value) throws Exception {
            Reference.class.getField(name).set(part, value);
        }

        void clear() {
            events.clear();
            faces.clear();
        }
    }
}
