package codechicken.multipart.test;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import codechicken.lib.vec.Cuboid6;
import codechicken.microblock.FaceMicroClass;
import codechicken.microblock.FaceMicroblock;
import codechicken.microblock.MicroMaterialRegistry.IMicroMaterial;
import codechicken.microblock.Microblock;
import codechicken.microblock.MicroblockGenerator;

class FaceMicroblockTraitsFunctionalTest {

    @Test
    void generatedFaceSelectsFactoryBoundsForEverySupportedShape() {
        Microblock part = MicroblockGenerator.create(FaceMicroClass.INSTANCE, 0, false);
        FaceMicroblock face = (FaceMicroblock) part;
        assertSame(FaceMicroClass.INSTANCE, face.microClass());
        assertSame(FaceMicroClass.INSTANCE, part.microClass());
        for (int size = 1; size <= 7; size++) {
            for (int side = 0; side < 6; side++) {
                part.setShape(size, side);
                Cuboid6 bounds = face.getBounds();
                assertSame(FaceMicroClass.aBounds()[size << 4 | side], bounds);
                double thickness = size / 8D;
                int axis = side / 2 == 0 ? 1 : side / 2 == 1 ? 2 : 0;
                double[] min = { bounds.min.x, bounds.min.y, bounds.min.z };
                double[] max = { bounds.max.x, bounds.max.y, bounds.max.z };
                for (int coordinate = 0; coordinate < 3; coordinate++) {
                    assertEquals(coordinate == axis && (side & 1) != 0 ? 1 - thickness : 0, min[coordinate], 1e-12);
                    assertEquals(coordinate == axis && (side & 1) == 0 ? thickness : 1, max[coordinate], 1e-12);
                }
            }
        }
    }

    @Test
    void boundsIndexTheSharedArrayWithTheSignedShape() {
        Microblock part = MicroblockGenerator.create(FaceMicroClass.INSTANCE, 0, false);
        FaceMicroblock face = (FaceMicroblock) part;
        part.shape_$eq((byte) 0);
        assertNull(face.getBounds());
        part.shape_$eq((byte) 127);
        assertNull(face.getBounds());
        for (int shape = -128; shape < 0; shape++) {
            part.shape_$eq((byte) shape);
            assertThrows(ArrayIndexOutOfBoundsException.class, face::getBounds);
        }
        part.shape_$eq((byte) 35);
        assertSame(FaceMicroClass.aBounds()[35], face.getBounds());
    }

    @Test
    void solidityDelegatesToCurrentMaterialAndIgnoresTheSide() {
        Microblock part = MicroblockGenerator.create(FaceMicroClass.INSTANCE, 0, false);
        FaceMicroblock face = (FaceMicroblock) part;
        MaterialMapOverride materials = new MaterialMapOverride();
        AtomicBoolean solid = new AtomicBoolean();
        AtomicInteger calls = new AtomicInteger();
        IMicroMaterial material = (IMicroMaterial) Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[] { IMicroMaterial.class },
                (proxy, method, args) -> {
                    assertEquals("isSolid", method.getName());
                    calls.incrementAndGet();
                    return solid.get();
                });
        try {
            materials.set(0, material);
            for (boolean value : new boolean[] { false, true }) {
                solid.set(value);
                for (int side : new int[] { -1, 0, 1, 2, 3, 4, 5, 6 }) assertEquals(value, face.solid(side));
            }
            assertEquals(16, calls.get());
            materials.set(0, null);
            assertThrows(NullPointerException.class, () -> face.solid(0));
        } finally {
            materials.restore();
        }
    }
}
