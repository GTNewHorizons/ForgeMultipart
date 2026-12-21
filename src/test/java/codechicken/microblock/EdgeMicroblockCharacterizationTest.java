package codechicken.microblock;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

import codechicken.multipart.JPartialOcclusion;
import codechicken.multipart.PartMap;
import codechicken.multipart.TEdgePart;
import codechicken.multipart.TNormalOcclusion;

class EdgeMicroblockCharacterizationTest {

    @Test
    void keepsTraitInterfaces() {
        assertTrait(
                EdgeMicroblock.class,
                new Class<?>[] { CommonMicroblock.class, TEdgePart.class },
                signatures("getBounds()Lcodechicken/lib/vec/Cuboid6;", "getSlot()I", "setShape(II)V"));
        assertRemoved("codechicken.microblock.EdgeMicroblock$class");

        assertTrait(
                PostMicroblock.class,
                new Class<?>[] { JPartialOcclusion.class, TNormalOcclusion.class },
                signatures(
                        "canPlaceTorchOnTop()Z",
                        "getBounds()Lcodechicken/lib/vec/Cuboid6;",
                        "getOcclusionBoxes()Ljava/util/List;",
                        "getPartialOcclusionBoxes()Ljava/util/List;",
                        "getResistanceFactor()F",
                        "itemClassID()I",
                        "microClass()Lcodechicken/microblock/MicroblockClass;",
                        "occlusionTest(Lcodechicken/multipart/TMultiPart;)Z"));
        assertRemoved("codechicken.microblock.PostMicroblock$class");

        assertTrait(
                PostMicroblockClient.class,
                new Class<?>[] { PostMicroblock.class, MicroblockClient.class },
                signatures(
                        "onAdded()V",
                        "onPartChanged(Lcodechicken/multipart/TMultiPart;)V",
                        "read(Lcodechicken/lib/data/MCDataInput;)V",
                        "recalcBounds()V",
                        "render(Lcodechicken/lib/vec/Vector3;I)V",
                        "renderBounds1()Lcodechicken/lib/vec/Cuboid6;",
                        "renderBounds1_$eq(Lcodechicken/lib/vec/Cuboid6;)V",
                        "renderBounds2()Lcodechicken/lib/vec/Cuboid6;",
                        "renderBounds2_$eq(Lcodechicken/lib/vec/Cuboid6;)V",
                        "shrinkFace(I)V",
                        "shrinkPost(Lcodechicken/microblock/PostMicroblock;)V",
                        "thisShrinks(Lcodechicken/microblock/PostMicroblock;)Z"));
        assertRemoved("codechicken.microblock.PostMicroblockClient$class");
    }

    @Test
    void keepsEdgePlacementRulesAndGridIdentity() {
        PlacementProperties placement = EdgePlacement.INSTANCE;
        assertSame(EdgePlacementGrid.INSTANCE, placement.placementGrid());

        for (int slot = -3; slot < 0; slot++) {
            for (int side = 0; side < 6; side++) {
                assertEquals(slot, placement.opposite(slot, side));
            }
        }
        for (int slot = 15; slot < 27; slot++) {
            for (int side = 0; side < 6; side++) {
                int edge = slot - 15;
                int opposite = 15 + PartMap.packEdgeBits(edge, PartMap.unpackEdgeBits(edge) ^ (1 << (side >> 1)));
                assertEquals(opposite, placement.opposite(slot, side));
                assertTrue(placement.sneakOpposite(slot, side));
                assertTrue(placement.expand(slot, side));
            }
        }
    }

    private static void assertTrait(Class<?> type, Class<?>[] interfaces, Set<String> methods) {
        assertTrue(type.isInterface());
        assertArrayEquals(interfaces, type.getInterfaces());
        Set<String> declared = publicDeclaredMethods(type);
        // Covariant overrides leave synthetic bridges on the interface.
        for (Method method : type.getDeclaredMethods())
            if (method.isBridge()) declared.remove(method.getName() + Type.getMethodDescriptor(method));
        assertEquals(methods, declared);
    }

    private static void assertRemoved(String name) {
        assertThrows(
                ClassNotFoundException.class,
                () -> Class.forName(name, false, EdgeMicroblockCharacterizationTest.class.getClassLoader()));
    }

    private static Set<String> publicDeclaredMethods(Class<?> type) {
        Set<String> methods = new TreeSet<>();
        for (Method method : type.getDeclaredMethods()) {
            if (Modifier.isPublic(method.getModifiers())) {
                methods.add(method.getName() + Type.getMethodDescriptor(method));
            }
        }
        return methods;
    }

    private static Set<String> signatures(String... signatures) {
        return new TreeSet<>(Arrays.asList(signatures));
    }
}
