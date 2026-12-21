package codechicken.microblock;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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

import codechicken.multipart.TFacePart;

class FaceMicroblockCharacterizationTest {

    @Test
    void keepsTraitInterfaces() {
        assertTrait(
                FaceMicroblock.class,
                new Class<?>[] { CommonMicroblock.class, TFacePart.class },
                signatures("getBounds()Lcodechicken/lib/vec/Cuboid6;", "solid(I)Z"));
        assertRemoved("codechicken.microblock.FaceMicroblock$class");

        assertTrait(
                FaceMicroblockClient.class,
                new Class<?>[] { CommonMicroblockClient.class },
                signatures("render(Lcodechicken/lib/vec/Vector3;I)V"));
        assertRemoved("codechicken.microblock.FaceMicroblockClient$class");
    }

    @Test
    void keepsFacePlacementRulesAndGridIdentity() {
        PlacementProperties placement = FacePlacement.INSTANCE;
        assertSame(FacePlacementGrid.INSTANCE, placement.placementGrid());
        assertNull(placement.customPlacement(null));

        for (int slot = 0; slot < 6; slot++) {
            for (int side = 0; side < 6; side++) {
                boolean sneaking = slot == (side ^ 1);
                assertEquals(slot ^ 1, placement.opposite(slot, side));
                assertEquals(sneaking, placement.sneakOpposite(slot, side));
                assertEquals(sneaking, placement.expand(slot, side));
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
                () -> Class.forName(name, false, FaceMicroblockCharacterizationTest.class.getClassLoader()));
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
