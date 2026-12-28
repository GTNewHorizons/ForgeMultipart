package codechicken.microblock.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

class MicroblockModCharacterizationTest {

    private static final Set<String> EVENT_METHOD_NAMES = new TreeSet<>(
            Arrays.asList("beforeServerStart", "handleIMC", "init", "loadComplete", "postInit", "preInit"));

    private static final Set<String> PUBLIC_METHODS = new TreeSet<>(
            Arrays.asList(
                    "angelicaCompat()Lcodechicken/microblock/AngelicaCompat;",
                    "beforeServerStart(Lcpw/mods/fml/common/event/FMLServerAboutToStartEvent;)V",
                    "handleIMC(Lcpw/mods/fml/common/event/FMLInterModComms$IMCEvent;)V",
                    "init(Lcpw/mods/fml/common/event/FMLInitializationEvent;)V",
                    "loadComplete(Lcpw/mods/fml/common/event/FMLLoadCompleteEvent;)V",
                    "postInit(Lcpw/mods/fml/common/event/FMLPostInitializationEvent;)V",
                    "preInit(Lcpw/mods/fml/common/event/FMLPreInitializationEvent;)V"));

    @Test
    void isAPlainJavaModWithItsOwnSidedProxy() throws Exception {
        Class<?> type = MicroblockMod.class;
        assertTrue(Modifier.isPublic(type.getModifiers()));
        assertTrue(Modifier.isFinal(type.getModifiers()));
        assertEquals(PUBLIC_METHODS, publicMethodSignatures(type));

        Mod mod = type.getAnnotation(Mod.class);
        assertEquals("ForgeMicroblock", mod.modid());
        assertEquals("Forge Microblocks", mod.name());
        assertEquals("[1.7.10]", mod.acceptedMinecraftVersions());
        assertEquals("required-after:CodeChickenCore@[1.5.3,);required-after:ForgeMultipart", mod.dependencies());
        assertEquals(Tags.VERSION, mod.version());
        assertEquals("java", mod.modLanguage());

        for (Method method : type.getDeclaredMethods()) {
            if (Modifier.isPublic(method.getModifiers())) {
                assertEquals(
                        EVENT_METHOD_NAMES.contains(method.getName()),
                        method.isAnnotationPresent(Mod.EventHandler.class),
                        method.toString());
                assertEquals(
                        !EVENT_METHOD_NAMES.contains(method.getName()),
                        Modifier.isStatic(method.getModifiers()),
                        method.toString());
            }
        }

        // Three mods share this jar, so the injection must name its mod.
        SidedProxy proxy = type.getDeclaredField("proxy").getAnnotation(SidedProxy.class);
        assertEquals("ForgeMicroblock", proxy.modId());
        assertEquals(MicroblockProxy_clientImpl.class.getName(), proxy.clientSide());
        assertEquals(MicroblockProxy_serverImpl.class.getName(), proxy.serverSide());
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
