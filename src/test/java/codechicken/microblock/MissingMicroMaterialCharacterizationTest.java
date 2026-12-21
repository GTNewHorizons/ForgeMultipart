package codechicken.microblock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;

import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;

import org.junit.jupiter.api.Test;

import codechicken.microblock.MicroMaterialRegistry.IMicroMaterial;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

class MissingMicroMaterialCharacterizationTest {

    private static final Set<String> CLIENT_METHODS = new TreeSet<>(
            Arrays.asList("getBreakingIcon", "loadIcons", "renderMicroFace"));

    @Test
    void keepsClientOnlyMethods() {
        assertClientBoundaries(MissingMicroMaterial.class);
    }

    @Test
    void suppliesTheInertMissingMaterialValues() {
        IMicroMaterial missing = MissingMicroMaterial.INSTANCE;

        assertEquals("forgemicroblock:missing", MissingMicroMaterial.key());
        assertFalse(missing.isTransparent());
        assertTrue(missing.isSolid());
        assertTrue(missing.canRenderInPass(0));
        assertFalse(missing.canRenderInPass(1));
        assertEquals(0, missing.getLightValue());
        assertEquals(1f, missing.getStrength(null));
        assertEquals("Missing Material", missing.getLocalizedName());
        assertEquals(0, missing.getCutterStrength());
        assertSame(Block.soundTypeStone, missing.getSound());
        assertEquals(6f, missing.explosionResistance(null));

        ItemStack item = missing.getItem();
        assertNotNull(item);
        assertEquals(1, item.stackSize);
    }

    private static void assertClientBoundaries(Class<?> type) {
        Set<String> annotated = new TreeSet<>();
        for (Method method : type.getDeclaredMethods()) {
            SideOnly sideOnly = method.getAnnotation(SideOnly.class);
            if (sideOnly != null) {
                assertEquals(Side.CLIENT, sideOnly.value(), method.toString());
                annotated.add(method.getName());
            }
        }
        assertEquals(CLIENT_METHODS, annotated);
    }

}
