package codechicken.microblock;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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
import codechicken.multipart.TNormalOcclusion;

class HollowMicroblockCharacterizationTest {

    @Test
    void keepsTraitInterfaces() {
        assertTrait(
                HollowMicroblock.class,
                new Class<?>[] { CommonMicroblock.class, TFacePart.class, TNormalOcclusion.class },
                signatures(
                        "allowCompleteOcclusion()Z",
                        "getBounds()Lcodechicken/lib/vec/Cuboid6;",
                        "getCollisionBoxes()Ljava/util/List;",
                        "getHollowSize()I",
                        "getOcclusionBoxes()Ljava/lang/Iterable;",
                        "getPartialOcclusionBoxes()Ljava/util/List;",
                        "getSubParts()Ljava/util/List;",
                        "occlusionTest(Lcodechicken/multipart/TMultiPart;)Z",
                        "redstoneConductionMap()I",
                        "solid(I)Z"));
        assertRemoved("codechicken.microblock.HollowMicroblock$class");

        assertTrait(
                HollowMicroblockClient.class,
                new Class<?>[] { HollowMicroblock.class, CommonMicroblockClient.class },
                signatures(
                        "drawBreaking(Lnet/minecraft/client/renderer/RenderBlocks;)V",
                        "drawHighlight(Lnet/minecraft/util/MovingObjectPosition;Lnet/minecraft/entity/player/EntityPlayer;F)Z",
                        "recalcBounds()V",
                        "render(Lcodechicken/lib/vec/Vector3;I)V",
                        "renderHollow(Lcodechicken/lib/vec/Vector3;ILcodechicken/lib/vec/Cuboid6;IZLcodechicken/microblock/HollowCuboidRenderer;)V"));
        assertRemoved("codechicken.microblock.HollowMicroblockClient$class");
    }

    @Test
    void keepsHollowPlacementRules() {
        PlacementProperties placement = HollowPlacement.INSTANCE;
        assertNull(placement.customPlacement(null));

        for (int slot = -3; slot < 27; slot++) {
            for (int side = 0; side < 6; side++) {
                assertEquals(slot ^ 1, placement.opposite(slot, side));
                boolean opposite = slot == (side ^ 1);
                assertEquals(opposite, placement.sneakOpposite(slot, side));
                assertEquals(opposite, placement.expand(slot, side));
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
                () -> Class.forName(name, false, HollowMicroblockCharacterizationTest.class.getClassLoader()));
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
