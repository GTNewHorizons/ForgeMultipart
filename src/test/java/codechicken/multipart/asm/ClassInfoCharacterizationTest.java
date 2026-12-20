package codechicken.multipart.asm;

import static org.junit.jupiter.api.Assertions.*;
import static org.objectweb.asm.Opcodes.*;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

import codechicken.multipart.asm.ASMMixinCompiler.ClassInfo;
import codechicken.multipart.asm.ASMMixinCompiler.ClassInfo.ClassNodeInfo;
import codechicken.multipart.asm.ASMMixinCompiler.ClassInfo.ReflectionClassInfo;
import codechicken.multipart.asm.ASMMixinCompiler.MethodInfo;

class ClassInfoCharacterizationTest {

    @Test
    void traversesOwnMethodsThenSuperclassThenInterfacesWithoutDeduplicating() {
        StubClass root = new StubClass("Root"), parent = new StubClass("Parent"), first = new StubClass("First"),
                second = new StubClass("Second"), child = new StubClass("Child");
        StubMethod shared = root.add("shared", "()V", ACC_PUBLIC);
        StubMethod inherited = parent.add("run", "()V", ACC_PUBLIC);
        StubMethod own = child.add("run", "()V", ACC_PUBLIC);
        StubMethod iface = first.add("run", "(I)V", ACC_PUBLIC);
        parent.parent = root;
        first.parents.add(root);
        second.parents.add(root);
        child.parent = parent;
        child.parents.add(first);
        child.parents.add(second);

        assertEquals(Arrays.asList(parent, first, second), child.parents());
        assertEquals(Arrays.asList(own, inherited, shared, iface, shared, shared), child.allMethods());
        assertSame(own, child.findPublicImpl("run", "()V"));
        assertSame(iface, child.findPublicImpl("run", "(I)V"));
        assertNull(child.findPublicImpl("missing", "()V"));
        assertEquals("StubClass(Child)", child.toString());
        assertEquals("Child.run()V", own.toString());
    }

    @Test
    void parentsSkipAMissingSuperclass() {
        StubClass iface = new StubClass("Interface"), child = new StubClass("Child");
        child.parents.add(iface);
        assertEquals(Arrays.asList(iface), child.parents());
    }

    @Test
    void allMethodsIsASnapshot() {
        StubClass parent = new StubClass("Parent"), child = new StubClass("Child");
        StubMethod own = child.add("own", "()V", ACC_PUBLIC), inherited = parent.add("inherited", "()V", ACC_PUBLIC);
        child.parent = parent;
        List<MethodInfo> snapshot = child.allMethods();
        child.declared.clear();
        parent.declared.clear();
        assertEquals(Arrays.asList(own, inherited), snapshot);
    }

    @Test
    void findsFirstConcreteNonPrivateMatchWithShortCircuitingAndVirtualDispatch() {
        List<String> calls = new ArrayList<>();
        StubClass owner = new StubClass("Owner");
        List<MethodInfo> candidates = new ArrayList<>();
        candidates.add(tracked(owner, "different", "()V", 0, calls));
        candidates.add(tracked(owner, "run", "(I)V", 0, calls));
        candidates.add(tracked(owner, "run", "()V", ACC_ABSTRACT, calls));
        candidates.add(tracked(owner, "run", "()V", ACC_PRIVATE, calls));
        MethodInfo protectedMethod = tracked(owner, "run", "()V", ACC_PROTECTED, calls);
        candidates.add(protectedMethod);
        candidates.add(null); // Finding a match must not evaluate a later candidate.
        StubClass query = new StubClass("Query") {

            @Override
            public List<MethodInfo> methods() {
                calls.add("methods");
                return candidates;
            }
        };
        assertSame(protectedMethod, query.findPublicImpl("run", "()V"));
        assertEquals(
                Arrays.asList(
                        "methods",
                        "name",
                        "name",
                        "desc",
                        "name",
                        "desc",
                        "abstract",
                        "name",
                        "desc",
                        "abstract",
                        "private",
                        "name",
                        "desc",
                        "abstract",
                        "private"),
                calls);
        owner.add(null, null, 0);
        assertNotNull(owner.findPublicImpl(null, null));
        assertThrows(NullPointerException.class, () -> query.findPublicImpl("missing", "()V"));
    }

    @Test
    void nodeMethodWrappersFollowMutableMetadataAndRetainTheirOuterOwner() throws Exception {
        ClassNode node = new ClassNode();
        node.name = "test/Node";
        MethodNode method = new MethodNode(ACC_PRIVATE, "read", "(I)J", null, new String[] { "java/io/IOException" });
        node.methods.add(method);
        ClassInfo info = nodeInfo(node);
        MethodInfo wrapped = info.methods().get(0);
        assertSame(node, call(info, "cnode"));
        assertSame(info, wrapped.owner());
        assertSame(method, call(wrapped, "mnode"));
        assertEquals("test/Node.read(I)J", wrapped.toString());
        assertTrue(wrapped.isPrivate());
        assertFalse(wrapped.isAbstract());
        assertArrayEquals(new String[] { "java/io/IOException" }, wrapped.exceptions());
        String[] exceptions = wrapped.exceptions();
        exceptions[0] = "changed";
        assertArrayEquals(new String[] { "java/io/IOException" }, wrapped.exceptions());

        method.name = "changed";
        method.desc = "()V";
        method.access = ACC_ABSTRACT | ACC_PUBLIC;
        method.exceptions.add("java/lang/Exception");
        node.name = "test/Renamed";
        assertEquals("test/Renamed.changed()V", wrapped.toString());
        assertFalse(wrapped.isPrivate());
        assertTrue(wrapped.isAbstract());
        assertArrayEquals(new String[] { "java/io/IOException", "java/lang/Exception" }, wrapped.exceptions());
        assertEquals(wrapped, ((ClassNodeInfo) info).new MethodNodeInfoSource(method));
        assertNotEquals(wrapped, nodeInfo(node).methods().get(0));
        List<MethodInfo> previous = info.methods();
        node.methods.add(new MethodNode(ACC_PUBLIC, "added", "()I", null, null));
        assertEquals(1, previous.size());
        assertEquals(2, info.methods().size());
        assertNotSame(wrapped, info.methods().get(0));
    }

    @Test
    void reflectionWrappersPreserveJdkOrderDescriptorsExceptionsAndOwner() throws Exception {
        ClassInfo info = reflectionInfo(Reflected.class);
        Method[] reflected = Reflected.class.getMethods();
        List<MethodInfo> methods = info.methods();
        assertEquals(reflected.length, methods.size());
        for (int i = 0; i < reflected.length; i++) {
            assertSame(info, methods.get(i).owner());
            assertEquals(reflected[i].getName(), methods.get(i).name());
            assertEquals(Type.getMethodDescriptor(reflected[i]), methods.get(i).desc());
        }
        Method method = Reflected.class.getDeclaredMethod("read", long.class, String[].class);
        MethodInfo wrapped = reflectionMethod(info, method);
        assertEquals("(J[Ljava/lang/String;)D", wrapped.desc());
        assertArrayEquals(
                new String[] { "java/io/IOException", "java/lang/ReflectiveOperationException" },
                wrapped.exceptions());
        assertFalse(wrapped.isPrivate());
        assertTrue(wrapped.isAbstract());
        assertEquals(wrapped, reflectionMethod(info, method));
        assertNotEquals(wrapped, reflectionMethod(reflectionInfo(Reflected.class), method));
        assertEquals(info.name() + ".read(J[Ljava/lang/String;)D", wrapped.toString());
        MethodInfo hidden = reflectionMethod(info, Reflected.class.getDeclaredMethod("hidden"));
        assertTrue(hidden.isPrivate());
        assertFalse(hidden.isAbstract());
    }

    private static ClassInfo nodeInfo(ClassNode node) throws Exception {
        return (ClassInfo) Class.forName("codechicken.multipart.asm.ASMMixinCompiler$ClassInfo$ClassNodeInfo")
                .getConstructor(ClassNode.class).newInstance(node);
    }

    private static ClassInfo reflectionInfo(Class<?> type) throws Exception {
        return (ClassInfo) Class.forName("codechicken.multipart.asm.ASMMixinCompiler$ClassInfo$ReflectionClassInfo")
                .getConstructor(Class.class).newInstance(type);
    }

    private static MethodInfo reflectionMethod(ClassInfo owner, Method method) {
        return ((ReflectionClassInfo) owner).new ReflectionMethodInfo(method);
    }

    private static Object call(Object target, String method) throws Exception {
        return target.getClass().getMethod(method).invoke(target);
    }

    private static StubMethod tracked(StubClass owner, String name, String desc, int access, List<String> calls) {
        return new StubMethod(owner, name, desc, access) {

            @Override
            public String name() {
                calls.add("name");
                return super.name();
            }

            @Override
            public String desc() {
                calls.add("desc");
                return super.desc();
            }

            @Override
            public boolean isAbstract() {
                calls.add("abstract");
                return super.isAbstract();
            }

            @Override
            public boolean isPrivate() {
                calls.add("private");
                return super.isPrivate();
            }
        };
    }

    private static class StubClass extends ClassInfo {

        private final String name;
        private ClassInfo parent;
        private final List<ClassInfo> parents = new ArrayList<>();
        private final List<MethodInfo> declared = new ArrayList<>();

        private StubClass(String name) {
            this.name = name;
        }

        private StubMethod add(String method, String desc, int access) {
            StubMethod result = new StubMethod(this, method, desc, access);
            declared.add(result);
            return result;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public ClassInfo superClass() {
            return parent;
        }

        @Override
        public List<ClassInfo> interfaces() {
            return parents;
        }

        @Override
        public List<MethodInfo> methods() {
            return declared;
        }
    }

    private static class StubMethod extends MethodInfo {

        private final StubClass owner;
        private final String name, desc;
        private final int access;

        private StubMethod(StubClass owner, String name, String desc, int access) {
            this.owner = owner;
            this.name = name;
            this.desc = desc;
            this.access = access;
        }

        @Override
        public ClassInfo owner() {
            return owner;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public String desc() {
            return desc;
        }

        @Override
        public String[] exceptions() {
            return new String[0];
        }

        @Override
        public boolean isPrivate() {
            return (access & ACC_PRIVATE) != 0;
        }

        @Override
        public boolean isAbstract() {
            return (access & ACC_ABSTRACT) != 0;
        }
    }

    public abstract static class Reflected {

        public abstract double read(long value, String[] names) throws IOException, ReflectiveOperationException;

        private void hidden() {}
    }
}
