package codechicken.multipart.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;

import net.minecraft.world.ChunkCoordIntPair;

import org.junit.jupiter.api.Test;

import codechicken.lib.vec.BlockCoord;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

class MultipartProxyCharacterizationTest {

    @Test
    void clientProxyExtendsTheServerProxy() {
        assertSame(MultipartProxy_serverImpl.class, MultipartProxy_clientImpl.class.getSuperclass());
    }

    /** Common code calls the static facade, so nothing on it may be stripped from a dedicated server. */
    @Test
    void onlyTheClientOverridesAreSideOnly() {
        assertEquals(new TreeSet<>(), clientOnlyMethods(MultipartProxy.class));
        assertEquals(new TreeSet<>(), clientOnlyMethods(MultipartProxy_serverImpl.class));
        assertEquals(
                new TreeSet<>(Arrays.asList("onTileClassBuilt", "postInit")),
                clientOnlyMethods(MultipartProxy_clientImpl.class));
    }

    @Test
    void chunkIndicesKeepTheirExactLocalCoordinatePacking() {
        ChunkCoordIntPair chunk = new ChunkCoordIntPair(-2, 3);
        int index = 0xABCD;

        BlockCoord staticPosition = MultipartProxy.indexInChunk(chunk, index);
        assertCoordinates(staticPosition, -19, 0xAB, 60);
        assertEquals(index, MultipartProxy.indexInChunk(staticPosition));

        BlockCoord signedShort = MultipartProxy.indexInChunk(chunk, -1);
        assertCoordinates(signedShort, -17, 255, 63);
        assertEquals(0xFFFF, MultipartProxy.indexInChunk(signedShort));
    }

    private static Set<String> clientOnlyMethods(Class<?> type) {
        Set<String> names = new TreeSet<>();
        for (Method method : type.getDeclaredMethods()) {
            SideOnly annotation = method.getAnnotation(SideOnly.class);
            if (annotation != null) {
                assertSame(Side.CLIENT, annotation.value(), method.toString());
                names.add(method.getName());
            }
        }
        return names;
    }

    private static void assertCoordinates(BlockCoord position, int x, int y, int z) {
        assertEquals(x, position.x);
        assertEquals(y, position.y);
        assertEquals(z, position.z);
    }
}
