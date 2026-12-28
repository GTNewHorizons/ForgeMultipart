package codechicken.microblock.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

class MicroblockEventHandlerCharacterizationTest {

    private static final Set<String> EVENT_METHODS = new TreeSet<>(
            Arrays.asList(
                    "drawBlockHighlight(Lnet/minecraftforge/client/event/DrawBlockHighlightEvent;)V",
                    "postTextureStitch(Lnet/minecraftforge/client/event/TextureStitchEvent$Post;)V"));

    /** Forge's event bus only finds public instance methods on a public class. */
    @Test
    void exposesInstanceEventMethods() {
        assertTrue(Modifier.isPublic(MicroblockEventHandler.class.getModifiers()));
        assertEquals(EVENT_METHODS, publicMethodSignatures(MicroblockEventHandler.class));
        for (Method method : MicroblockEventHandler.class.getDeclaredMethods()) {
            assertFalse(Modifier.isStatic(method.getModifiers()), method.toString());
        }
    }

    @Test
    void keepsBothClientOnlyEventAnnotations() {
        assertEventAnnotations(MicroblockEventHandler.class);
    }

    private static void assertEventAnnotations(Class<?> type) {
        for (Method method : type.getDeclaredMethods()) {
            if (!Modifier.isPublic(method.getModifiers())) {
                continue;
            }

            SubscribeEvent subscribe = method.getAnnotation(SubscribeEvent.class);
            assertNotNull(subscribe, method.toString());
            assertEquals(EventPriority.NORMAL, subscribe.priority(), method.toString());
            assertFalse(subscribe.receiveCanceled(), method.toString());

            SideOnly sideOnly = method.getAnnotation(SideOnly.class);
            assertNotNull(sideOnly, method.toString());
            assertEquals(Side.CLIENT, sideOnly.value(), method.toString());
        }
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
