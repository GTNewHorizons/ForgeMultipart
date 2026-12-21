package codechicken.microblock.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

class MicroblockProxyCharacterizationTest {

    @Test
    void clientProxyExtendsTheServerProxy() {
        assertSame(MicroblockProxy_serverImpl.class, MicroblockProxy_clientImpl.class.getSuperclass());
    }

    /** A side-stripped member is missing on a dedicated server, so only client callers may use these. */
    @Test
    void onlyClientMembersAreSideOnly() throws Exception {
        assertEquals(new TreeSet<>(), clientOnlyMethods(MicroblockProxy_serverImpl.class));
        assertEquals(
                new TreeSet<>(Arrays.asList("init", "postInit")),
                clientOnlyMethods(MicroblockProxy_clientImpl.class));
        assertEquals(new TreeSet<>(Arrays.asList("renderBlocks")), clientOnlyMethods(MicroblockProxy.class));
        assertSame(
                Side.CLIENT,
                MicroblockProxy.class.getDeclaredField("renderBlocks").getAnnotation(SideOnly.class).value());
        assertNull(MicroblockProxy.class.getAnnotation(SideOnly.class));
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
}
