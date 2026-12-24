package codechicken.multipart.test;

import static org.junit.jupiter.api.Assertions.*;
import static org.objectweb.asm.Opcodes.*;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;

import codechicken.multipart.asm.ASMMixinCompiler;
import codechicken.multipart.asm.ASMMixinCompiler.ClassInfo;
import codechicken.multipart.asm.ASMMixinCompiler.MethodInfo;

class ClassInfoFunctionalTest {

    @Test
    void choosesJavaNodesAndReflectionFallbackWithTheirDistinctRootSemantics() throws Exception {
        ClassInfo object = ASMMixinCompiler.getClassInfo(Object.class);
        assertEquals(
                "codechicken.multipart.asm.ASMMixinCompiler$ClassInfo$ReflectionClassInfo",
                object.getClass().getName());
        assertEquals("java/lang/Object", object.name());
        assertNull(object.superClass());
        assertTrue(object.interfaces().isEmpty());
        assertEquals(Object.class.getMethods().length, object.methods().size());

        ClassInfo child = ASMMixinCompiler.getClassInfo(LoadedChild.class);
        assertEquals("codechicken.multipart.asm.ASMMixinCompiler$ClassInfo$ClassNodeInfo", child.getClass().getName());
        assertSame(ASMMixinCompiler.getClassInfo(LoadedParent.class), child.superClass());
        assertEquals(Arrays.asList("java/lang/Runnable", "java/lang/AutoCloseable"), names(child.interfaces()));
        MethodInfo inherited = child.findPublicImpl("inherited", "()I");
        assertSame(ASMMixinCompiler.getClassInfo(LoadedParent.class), inherited.owner());
        assertNotNull(child.findPublicImpl("protectedMethod", "()V"));
        assertNull(child.findPublicImpl("privateMethod", "()V"));
        assertNull(child.findPublicImpl("run", "()V"));

        ClassInfo reflected = construct("ReflectionClassInfo", Class.class, LoadedChild.class);
        assertSame(child.superClass(), reflected.superClass());
        assertEquals(names(child.interfaces()), names(reflected.interfaces()));
        ClassNode root = new ClassNode();
        root.name = "test/Root";
        assertNull(construct("ClassNodeInfo", ClassNode.class, root).superClass());
        ASMMixinCompiler.remClassInfo((String) null);
    }

    @Test
    void cachesExactStringKeysAndUsesOnlyTheNameOfSuppliedNodes() {
        String slash = Type.getInternalName(CacheSubject.class), dotted = CacheSubject.class.getName();
        ASMMixinCompiler.remClassInfo(slash);
        ASMMixinCompiler.remClassInfo(dotted);
        try {
            ClassInfo first = ASMMixinCompiler.getClassInfo(slash);
            assertSame(first, ASMMixinCompiler.getClassInfo(CacheSubject.class));
            assertSame(first, ASMMixinCompiler.getClassInfo(slash));
            ClassNode misleading = new ClassNode();
            misleading.name = slash;
            misleading.superName = "test/Missing";
            assertSame(first, ASMMixinCompiler.getClassInfo(misleading));
            assertTrue(first.methods().stream().anyMatch(method -> method.name().equals("actual")));
            ClassInfo alias = ASMMixinCompiler.getClassInfo(dotted);
            assertNotSame(first, alias);
            assertEquals(first.name(), alias.name());
            assertSame(alias, ASMMixinCompiler.getClassInfo(dotted));
            assertSame(first, ASMMixinCompiler.remClassInfo(slash));
            assertNull(ASMMixinCompiler.remClassInfo(slash));
            assertNotSame(first, ASMMixinCompiler.getClassInfo(slash));
            assertSame(alias, ASMMixinCompiler.getClassInfo(dotted));
        } finally {
            ASMMixinCompiler.remClassInfo(slash);
            ASMMixinCompiler.remClassInfo(dotted);
        }
    }

    @Test
    void cachesNullResultsButDoesNotCacheFailuresOrTreatUncachedLookupsAsCached() throws Exception {
        Map<String, ClassInfo> cache = state("infoCache");
        boolean hadNull = cache.containsKey(null);
        ClassInfo previousNull = cache.remove(null);
        String missing = "codechicken/multipart/test/metadata/DefinitelyAbsent";
        try {
            assertNull(ASMMixinCompiler.getClassInfo((Class<?>) null));
            assertFalse(cache.containsKey(null));
            assertThrows(NullPointerException.class, () -> ASMMixinCompiler.getClassInfo((ClassNode) null));
            assertNull(ASMMixinCompiler.getClassInfo((String) null));
            assertTrue(cache.containsKey(null));
            ASMMixinCompiler.remClassInfo((String) null);
            assertFalse(cache.containsKey(null));
            assertThrows(ClassNotFoundException.class, () -> ASMMixinCompiler.getClassInfo(missing));
            assertFalse(cache.containsKey(missing));
            assertThrows(ClassNotFoundException.class, () -> ASMMixinCompiler.getClassInfo(missing));

            String name = Type.getInternalName(CacheSubject.class);
            ClassInfo first = ClassInfo.obtainInfo(name);
            ClassInfo second = ClassInfo.obtainInfo(name);
            assertNotSame(first, second);
            assertEquals(first.name(), second.name());
        } finally {
            cache.remove(null);
            if (hadNull) cache.put(null, previousNull);
            ASMMixinCompiler.remClassInfo(missing);
        }
    }

    @Test
    void internalDefineInvalidatesOnlyTheNormalizedMetadataKey() throws Exception {
        String slash = "codechicken/multipart/test/metadata/CacheProbe", dotted = slash.replace('/', '.');
        Map<String, byte[]> bytes = state("traitByteMap");
        Map<String, ClassInfo> cache = state("infoCache");
        Map<String, byte[]> oldBytes = snapshot(bytes, slash);
        Map<String, ClassInfo> oldCache = snapshot(cache, slash, dotted);
        try {
            ASMMixinCompiler.internalDefine(slash, definition(slash, "before"));
            ClassInfo before = ASMMixinCompiler.getClassInfo(slash);
            ClassInfo alias = ASMMixinCompiler.getClassInfo(dotted);
            assertNotNull(before.findPublicImpl("before", "()V"));
            ASMMixinCompiler.internalDefine(dotted, definition(slash, "after"));
            ClassInfo after = ASMMixinCompiler.getClassInfo(slash);
            assertNotSame(before, after);
            assertNotNull(after.findPublicImpl("after", "()V"));
            assertNull(after.findPublicImpl("before", "()V"));
            assertSame(alias, ASMMixinCompiler.getClassInfo(dotted));
            assertNotNull(alias.findPublicImpl("before", "()V"));
            assertEquals("after", ASMMixinCompiler.classNode(slash).methods.get(0).name);
        } finally {
            restore(bytes, oldBytes, slash);
            restore(cache, oldCache, slash, dotted);
        }
    }

    private static ClassInfo construct(String nestedName, Class<?> parameter, Object value) throws Exception {
        return (ClassInfo) Class.forName("codechicken.multipart.asm.ASMMixinCompiler$ClassInfo$" + nestedName)
                .getConstructor(parameter).newInstance(value);
    }

    private static List<String> names(List<ClassInfo> infos) {
        List<String> result = new ArrayList<>();
        for (ClassInfo info : infos) result.add(info.name());
        return result;
    }

    private static byte[] definition(String name, String method) {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(V1_6, ACC_PUBLIC, name, null, "java/lang/Object", null);
        org.objectweb.asm.MethodVisitor body = writer.visitMethod(ACC_PUBLIC, method, "()V", null, null);
        body.visitCode();
        body.visitInsn(RETURN);
        body.visitMaxs(0, 1);
        body.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    @SuppressWarnings("unchecked")
    private static <T> Map<String, T> state(String name) throws Exception {
        Field field = ASMMixinCompiler.class.getDeclaredField(name);
        field.setAccessible(true);
        return (Map<String, T>) field.get(null);
    }

    private static <T> Map<String, T> snapshot(Map<String, T> map, String... keys) {
        Map<String, T> result = new java.util.HashMap<>();
        for (String key : keys) if (map.containsKey(key)) result.put(key, map.get(key));
        return result;
    }

    private static <T> void restore(Map<String, T> map, Map<String, T> old, String... keys) {
        for (String key : keys) map.remove(key);
        map.putAll(old);
    }

    public static class LoadedParent {

        public int inherited() {
            return 3;
        }

        protected void protectedMethod() {}

        private void privateMethod() {}
    }

    public abstract static class LoadedChild extends LoadedParent implements Runnable, AutoCloseable {
    }

    public static class CacheSubject {

        public void actual() {}
    }
}
