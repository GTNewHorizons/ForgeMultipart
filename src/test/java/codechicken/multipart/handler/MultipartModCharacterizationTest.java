package codechicken.multipart.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

import codechicken.multipart.Tags;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;

class MultipartModCharacterizationTest {

    private static final Set<String> EVENT_METHODS = new TreeSet<>(
            Arrays.asList(
                    "beforeServerStart(Lcpw/mods/fml/common/event/FMLServerAboutToStartEvent;)V",
                    "init(Lcpw/mods/fml/common/event/FMLInitializationEvent;)V",
                    "postInit(Lcpw/mods/fml/common/event/FMLPostInitializationEvent;)V",
                    "preInit(Lcpw/mods/fml/common/event/FMLPreInitializationEvent;)V",
                    "serverStopped(Lcpw/mods/fml/common/event/FMLServerStoppedEvent;)V"));

    @Test
    void isAPlainJavaModWithItsOwnSidedProxy() throws Exception {
        Class<?> type = MultipartMod.class;
        assertTrue(Modifier.isPublic(type.getModifiers()));
        assertTrue(Modifier.isFinal(type.getModifiers()));
        assertEquals(EVENT_METHODS, publicMethodSignatures(type));

        Mod mod = type.getAnnotation(Mod.class);
        assertEquals("ForgeMultipart", mod.modid());
        assertEquals("Forge Multipart", mod.name());
        assertEquals("[1.7.10]", mod.acceptedMinecraftVersions());
        assertEquals(Tags.VERSION, mod.version());
        assertEquals("java", mod.modLanguage());

        for (Method method : type.getDeclaredMethods()) {
            if (Modifier.isPublic(method.getModifiers())) {
                assertTrue(method.isAnnotationPresent(Mod.EventHandler.class));
                assertFalse(Modifier.isStatic(method.getModifiers()));
            }
        }

        // Three mods share this jar, so the injection must name its mod.
        SidedProxy proxy = type.getDeclaredField("proxy").getAnnotation(SidedProxy.class);
        assertEquals("ForgeMultipart", proxy.modId());
        assertEquals(MultipartProxy_clientImpl.class.getName(), proxy.clientSide());
        assertEquals(MultipartProxy_serverImpl.class.getName(), proxy.serverSide());
    }

    private static Set<String> publicMethodSignatures(Class<?> type) {
        Set<String> signatures = new TreeSet<>();
        for (Method method : type.getDeclaredMethods()) {
            if (Modifier.isPublic(method.getModifiers())) {
                signatures.add(method.getName() + Type.getMethodDescriptor(method));
            }
        }
        return signatures;
    }
}
