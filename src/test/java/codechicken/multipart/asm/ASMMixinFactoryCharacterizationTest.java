package codechicken.multipart.asm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Method;
import java.util.BitSet;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.ClassNode;

/**
 * Registration and construction need the mixin compiler, which cannot run outside Forge; the Forge suite covers those
 * paths. What is checked here is generated class naming, trait lookup and the default callbacks.
 */
class ASMMixinFactoryCharacterizationTest {

    @Test
    void generatesClassNamesFromTheBaseTypeInRegistrationOrder() throws Exception {
        ASMMixinFactory<String> factory = factory(String.class);
        assertSame(String.class, factory.baseType());

        Method nextName = ASMMixinFactory.class.getDeclaredMethod("nextName");
        nextName.setAccessible(true);
        assertEquals("String_cmp$$0", nextName.invoke(factory));
        assertEquals("String_cmp$$1", nextName.invoke(factory));
        assertEquals("String_cmp$$2", nextName.invoke(factory));

        assertEquals("Object_cmp$$0", nextName.invoke(factory(Object.class)));
    }

    @Test
    void reportsAnUnregisteredTraitAsAMissingMapKey() {
        ASMMixinFactory<String> factory = factory(String.class);
        NoSuchElementException error = assertThrows(NoSuchElementException.class, () -> factory.getId("test/Missing"));
        assertEquals("key not found: test/Missing", error.getMessage());
    }

    @Test
    void leavesBothCallbacksAsNoOps() {
        ASMMixinFactory<String> factory = factory(String.class);
        ClassNode cnode = new ClassNode();
        cnode.visit(50, 0, "test/JTrait", null, "java/lang/Object", null);

        factory.autoCompleteJavaTrait(cnode);
        factory.onCompiled(String.class, new BitSet());

        assertEquals(0, cnode.methods.size());
    }

    private static <T> ASMMixinFactory<T> factory(Class<T> baseType) {
        return new ASMMixinFactory<>(baseType);
    }
}
