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

class CornerMicroblockCharacterizationTest {

    @Test
    void keepsTraitInterfaces() {
        assertTrait(
                CornerMicroblock.class,
                new Class<?>[] { CommonMicroblock.class },
                signatures("getBounds()Lcodechicken/lib/vec/Cuboid6;", "getSlot()I", "setShape(II)V"));
        assertRemoved("codechicken.microblock.CornerMicroblock$class");
    }

    @Test
    void keepsCornerPlacementRulesAndGridIdentity() {
        PlacementProperties placement = CornerPlacement.INSTANCE;
        assertSame(CornerPlacementGrid.INSTANCE, placement.placementGrid());
        assertNull(placement.customPlacement(null));

        for (int slot = 7; slot < 15; slot++) {
            for (int side = 0; side < 6; side++) {
                int opposite = ((slot - 7) ^ (1 << (side >> 1))) + 7;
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
                () -> Class.forName(name, false, CornerMicroblockCharacterizationTest.class.getClassLoader()));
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
