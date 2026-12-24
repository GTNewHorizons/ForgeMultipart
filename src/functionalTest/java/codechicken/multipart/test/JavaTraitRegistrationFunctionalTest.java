package codechicken.multipart.test;

import static codechicken.multipart.test.MixinClassesFunctionalTest.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.objectweb.asm.Opcodes.*;

import java.lang.reflect.InvocationTargetException;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

import codechicken.lib.asm.ASMHelper;
import codechicken.multipart.asm.ASMMixinCompiler;
import codechicken.multipart.asm.ASMMixinCompiler.MixinInfo;
import cpw.mods.fml.common.asm.transformers.SideTransformer;

class JavaTraitRegistrationFunctionalTest {

    private static final String ROOT = "codechicken/multipart/test/javatrait/";

    @Test
    void rejectsScalaTraitsInterfacesThenInnerClassesWithoutPublishing() throws Exception {
        try (Scope scope = new Scope()) {
            ClassNode input = input("Rejected", "java/lang/Object");
            input.access |= ACC_INTERFACE | ACC_ABSTRACT;
            input.visitAnnotation("Lscala/reflect/ScalaSignature;", true);
            assertFailure(
                    input,
                    "Scala traits are no longer supported; register a Java source trait instead of " + input.name);
            input.visibleAnnotations = null;
            input.visitInnerClass(input.name + "$Nested", input.name, "Nested", ACC_PUBLIC);
            assertFailure(
                    input,
                    "Cannot register java interface " + input.name
                            + " as a mixin trait. Try register passThroughInterface");
            input.access &= ~ACC_INTERFACE;
            assertFailure(input, "Inner classes are not permitted for " + input.name + " as a java mixin trait");
            assertFalse(scope.bytes.containsKey(input.name));
            assertFalse(scope.bytes.containsKey(input.name + "$class"));
            assertFalse(scope.mixins.containsKey(input.name));
        }
    }

    @Test
    void executesInitializationFieldAccessVirtualSelfCallsAndSuperDispatchWithoutMutatingInput() throws Exception {
        try (Scope scope = new Scope()) {
            ClassNode parent = base("JavaBase");
            scope.define(parent);
            ClassNode input = input("Executable", parent.name);
            input.sourceFile = "OriginalJavaTrait.java";
            input.visitField(ACC_PRIVATE, "count", "I", null, null);
            MethodNode constructor = method(input, "<init>");
            constructor.instructions.remove(constructor.instructions.getLast());
            constructor.visitVarInsn(ALOAD, 0);
            constructor.visitIntInsn(BIPUSH, 12);
            constructor.visitFieldInsn(PUTFIELD, input.name, "count", "I");
            constructor.visitInsn(RETURN);
            constructor.visitMaxs(2, 1);
            MethodVisitor increment = input
                    .visitMethod(ACC_PROTECTED, "increment", "(I)I", null, new String[] { "java/io/IOException" });
            increment.visitVarInsn(ALOAD, 0);
            increment.visitInsn(DUP);
            increment.visitFieldInsn(GETFIELD, input.name, "count", "I");
            increment.visitVarInsn(ILOAD, 1);
            increment.visitInsn(IADD);
            increment.visitFieldInsn(PUTFIELD, input.name, "count", "I");
            increment.visitVarInsn(ALOAD, 0);
            increment.visitFieldInsn(GETFIELD, input.name, "count", "I");
            increment.visitInsn(IRETURN);
            increment.visitMaxs(3, 2);
            MethodVisitor call = input.visitMethod(ACC_PUBLIC, "call", "()I", null, null);
            call.visitVarInsn(ALOAD, 0);
            call.visitInsn(ICONST_3);
            call.visitMethodInsn(INVOKEVIRTUAL, input.name, "increment", "(I)I", false);
            call.visitInsn(IRETURN);
            call.visitMaxs(2, 1);
            MethodVisitor score = input.visitMethod(ACC_PUBLIC, "score", "()I", null, null);
            score.visitVarInsn(ALOAD, 0);
            score.visitMethodInsn(INVOKESPECIAL, parent.name, "score", "()I", false);
            score.visitInsn(ICONST_2);
            score.visitInsn(IADD);
            score.visitInsn(IRETURN);
            score.visitMaxs(2, 1);
            byte[] before = ASMHelper.createBytes(input, 0);
            ASMMixinCompiler.internalDefine(input.name, before);
            ASMMixinCompiler.registerJavaTrait(input);
            assertArrayEquals(before, ASMHelper.createBytes(input, 0));
            MixinInfo info = ASMMixinCompiler.getMixinInfo(input.name);
            assertEquals(parent.name, info.parent());
            assertEquals(Arrays.asList("score()I"), info.supers());
            assertEquals(Arrays.asList("increment(I)I", "call()I", "score()I"), signatures(info));
            assertEquals("OriginalJavaTrait.java", ASMMixinCompiler.classNode(input.name + "$class").sourceFile);
            Object result = ASMMixinCompiler.mixinClasses(ROOT + "ExecutableComposite", parent.name, seq(input.name))
                    .getConstructor(int.class).newInstance(20);
            assertEquals(15, result.getClass().getMethod("call").invoke(result));
            assertEquals(18, result.getClass().getMethod("call").invoke(result));
            assertEquals(22, result.getClass().getMethod("score").invoke(result));
            assertEquals(18, result.getClass().getMethod(input.name.replace('/', '$') + "$$count").invoke(result));
            assertArrayEquals(
                    new Class<?>[] { java.io.IOException.class },
                    result.getClass().getMethod("increment", int.class).getExceptionTypes());
        }
    }

    @Test
    void superCallsWithWideArgumentsReachTheBase() throws Exception {
        try (Scope scope = new Scope()) {
            ClassNode parent = base("WideSuperBase");
            MethodVisitor sum = parent.visitMethod(ACC_PUBLIC, "sum", "(JD)J", null, null);
            sum.visitVarInsn(LLOAD, 1);
            sum.visitVarInsn(DLOAD, 3);
            sum.visitInsn(D2L);
            sum.visitInsn(LADD);
            sum.visitInsn(LRETURN);
            sum.visitMaxs(4, 5);
            scope.define(parent);
            ClassNode input = input("WideSuper", parent.name);
            MethodVisitor override = input.visitMethod(ACC_PUBLIC, "sum", "(JD)J", null, null);
            override.visitVarInsn(ALOAD, 0);
            override.visitVarInsn(LLOAD, 1);
            override.visitVarInsn(DLOAD, 3);
            override.visitMethodInsn(INVOKESPECIAL, parent.name, "sum", "(JD)J", false);
            override.visitInsn(LCONST_1);
            override.visitInsn(LADD);
            override.visitInsn(LRETURN);
            override.visitMaxs(5, 5);
            ASMMixinCompiler.internalDefine(input.name, ASMHelper.createBytes(input, 0));
            ASMMixinCompiler.registerJavaTrait(input);
            assertEquals(Arrays.asList("sum(JD)J"), ASMMixinCompiler.getMixinInfo(input.name).supers());
            Object result = ASMMixinCompiler.mixinClasses(ROOT + "WideSuperComposite", parent.name, seq(input.name))
                    .getConstructor(int.class).newInstance(0);
            assertEquals(43L, result.getClass().getMethod("sum", long.class, double.class).invoke(result, 40L, 2.5D));
        }
    }

    @Test
    void matchingAccessorsAreSkippedBeforeConversionIncludingAnOtherwiseInvalidBody() throws Exception {
        try (Scope scope = new Scope()) {
            ClassNode parent = base("AccessorJavaBase");
            scope.define(parent);
            ClassNode input = input("Accessor", parent.name);
            input.visitField(ACC_PUBLIC, "value", "I", null, null);
            MethodVisitor getter = input.visitMethod(ACC_PUBLIC, "value", "()I", null, null);
            getter.visitInsn(ICONST_1);
            getter.visitIntInsn(NEWARRAY, T_INT);
            getter.visitInsn(ARETURN);
            getter.visitMaxs(1, 1);
            constant(input, "value", "(I)I", 91, ACC_PUBLIC);
            constant(input, "hidden", "()I", 6, ACC_PRIVATE);
            ASMMixinCompiler.registerJavaTrait(input);
            MixinInfo info = ASMMixinCompiler.getMixinInfo(input.name);
            assertEquals(Arrays.asList("value(I)I"), signatures(info));
            ClassNode helper = ASMMixinCompiler.classNode(input.name + "$class");
            assertEquals(ACC_PRIVATE | ACC_STATIC, method(helper, "hidden").access);
            assertEquals(1, helper.methods.stream().filter(m -> ((MethodNode) m).name.equals("value")).count());
            Object result = ASMMixinCompiler.mixinClasses(ROOT + "AccessorComposite", parent.name, seq(input.name))
                    .getConstructor(int.class).newInstance(0);
            result.getClass().getMethod("value_$eq", int.class).invoke(result, 28);
            assertEquals(28, result.getClass().getMethod("value").invoke(result));
            assertEquals(91, result.getClass().getMethod("value", int.class).invoke(result, 8));
        }
    }

    @Test
    void parentTraitsRetainTheirBaseAndDeduplicateTheImplementedInterface() throws Exception {
        try (Scope scope = new Scope()) {
            ClassNode parent = base("ParentJavaBase");
            scope.define(parent);
            ClassNode first = input("Parent", parent.name);
            constant(first, "fromParent", "()I", 17, ACC_PUBLIC);
            ASMMixinCompiler.registerJavaTrait(first);
            MixinInfo firstInfo = ASMMixinCompiler.getMixinInfo(first.name);
            ClassNode second = input("Child", first.name);
            second.interfaces.add(first.name);
            constant(second, "fromChild", "()I", 23, ACC_PUBLIC);
            ASMMixinCompiler.registerJavaTrait(second);
            MixinInfo childInfo = ASMMixinCompiler.getMixinInfo(second.name);
            assertEquals(parent.name, childInfo.parent());
            assertEquals(1, childInfo.parentTraits().size());
            assertSame(firstInfo, childInfo.parentTraits().get(0));
            assertEquals(Arrays.asList(first.name), ASMMixinCompiler.classNode(second.name).interfaces);
            Object value = ASMMixinCompiler.mixinClasses(ROOT + "ChildComposite", parent.name, seq(second.name))
                    .getConstructor(int.class).newInstance(9);
            assertEquals(17, value.getClass().getMethod("fromParent").invoke(value));
            assertEquals(23, value.getClass().getMethod("fromChild").invoke(value));
            assertEquals(9, value.getClass().getMethod("score").invoke(value));
        }
    }

    @Test
    void childTraitSuperCallDispatchesToRegisteredParentTrait() throws Exception {
        try (Scope scope = new Scope()) {
            ClassNode parent = base("SuperChildJavaBase");
            scope.define(parent);
            ClassNode first = input("SuperParent", parent.name);
            constant(first, "score", "()I", 17, ACC_PUBLIC);
            ASMMixinCompiler.registerJavaTrait(first);
            ClassNode second = input("SuperChild", first.name);
            MethodVisitor score = second.visitMethod(ACC_PUBLIC, "score", "()I", null, null);
            score.visitVarInsn(ALOAD, 0);
            score.visitMethodInsn(INVOKESPECIAL, first.name, "score", "()I", false);
            score.visitInsn(ICONST_1);
            score.visitInsn(IADD);
            score.visitInsn(IRETURN);
            score.visitMaxs(2, 1);
            ASMMixinCompiler.internalDefine(second.name, ASMHelper.createBytes(second, 0));
            ASMMixinCompiler.registerJavaTrait(second);
            Object value = ASMMixinCompiler.mixinClasses(ROOT + "SuperChildComposite", parent.name, seq(second.name))
                    .getConstructor(int.class).newInstance(9);
            assertEquals(18, value.getClass().getMethod("score").invoke(value));
        }
    }

    @Test
    void childTraitSuperCallFallsBackToBaseWhenParentTraitDoesNotOverride() throws Exception {
        try (Scope scope = new Scope()) {
            ClassNode parent = base("SuperBaseChildJavaBase");
            scope.define(parent);
            ClassNode first = input("SuperBaseParent", parent.name);
            constant(first, "fromParent", "()I", 17, ACC_PUBLIC);
            ASMMixinCompiler.registerJavaTrait(first);
            ClassNode second = input("SuperBaseChild", first.name);
            MethodVisitor score = second.visitMethod(ACC_PUBLIC, "score", "()I", null, null);
            score.visitVarInsn(ALOAD, 0);
            score.visitMethodInsn(INVOKESPECIAL, first.name, "score", "()I", false);
            score.visitInsn(ICONST_1);
            score.visitInsn(IADD);
            score.visitInsn(IRETURN);
            score.visitMaxs(2, 1);
            ASMMixinCompiler.internalDefine(second.name, ASMHelper.createBytes(second, 0));
            ASMMixinCompiler.registerJavaTrait(second);
            Object value = ASMMixinCompiler
                    .mixinClasses(ROOT + "SuperBaseChildComposite", parent.name, seq(second.name))
                    .getConstructor(int.class).newInstance(9);
            assertEquals(10, value.getClass().getMethod("score").invoke(value));
        }
    }

    @Test
    void sideOnlyAnnotationsStripOppositeJavaMembersAndInitializationOnTheServer() throws Exception {
        try (Scope scope = new Scope()) {
            ClassNode parent = base("SideJavaBase");
            scope.define(parent);
            ClassNode input = input("SideOnly", parent.name);
            input.visitField(ACC_PRIVATE, "clientVisibleField", "I", null, null)
                    .visitAnnotation("Lcpw/mods/fml/relauncher/SideOnly;", true)
                    .visitEnum("value", "Lcpw/mods/fml/relauncher/Side;", "CLIENT");
            input.visitField(ACC_PRIVATE, "clientInvisibleField", "I", null, null)
                    .visitAnnotation("Lcpw/mods/fml/relauncher/SideOnly;", false)
                    .visitEnum("value", "Lcpw/mods/fml/relauncher/Side;", "CLIENT");
            input.visitField(ACC_PRIVATE, "serverField", "I", null, null)
                    .visitAnnotation("Lcpw/mods/fml/relauncher/SideOnly;", true)
                    .visitEnum("value", "Lcpw/mods/fml/relauncher/Side;", "SERVER");
            MethodNode constructor = method(input, "<init>");
            constructor.visitAnnotation("Lcpw/mods/fml/relauncher/SideOnly;", true)
                    .visitEnum("value", "Lcpw/mods/fml/relauncher/Side;", "CLIENT");
            constructor.instructions.remove(constructor.instructions.getLast());
            initialize(constructor, input.name, "clientVisibleField", 11);
            initialize(constructor, input.name, "clientInvisibleField", 13);
            initialize(constructor, input.name, "serverField", 17);
            constructor.visitInsn(RETURN);
            constructor.visitMaxs(2, 1);
            constant(input, "clientVisible", "()I", 37, ACC_PUBLIC);
            method(input, "clientVisible").visitAnnotation("Lcpw/mods/fml/relauncher/SideOnly;", true)
                    .visitEnum("value", "Lcpw/mods/fml/relauncher/Side;", "CLIENT");
            constant(input, "clientInvisible", "()I", 41, ACC_PUBLIC);
            method(input, "clientInvisible").visitAnnotation("Lcpw/mods/fml/relauncher/SideOnly;", false)
                    .visitEnum("value", "Lcpw/mods/fml/relauncher/Side;", "CLIENT");
            MethodVisitor clientInvalid = input.visitMethod(ACC_PUBLIC, "clientInvalid", "()[I", null, null);
            clientInvalid.visitInsn(ICONST_1);
            clientInvalid.visitIntInsn(NEWARRAY, T_INT);
            clientInvalid.visitInsn(ARETURN);
            clientInvalid.visitMaxs(1, 1);
            clientInvalid.visitAnnotation("Lcpw/mods/fml/relauncher/SideOnly;", true)
                    .visitEnum("value", "Lcpw/mods/fml/relauncher/Side;", "CLIENT");
            constant(input, "serverVisible", "()I", 43, ACC_PUBLIC);
            method(input, "serverVisible").visitAnnotation("Lcpw/mods/fml/relauncher/SideOnly;", true)
                    .visitEnum("value", "Lcpw/mods/fml/relauncher/Side;", "SERVER");
            ASMMixinCompiler.registerJavaTrait(input);
            MixinInfo info = ASMMixinCompiler.getMixinInfo(input.name);
            assertEquals(Arrays.asList("serverVisible()I"), signatures(info));
            assertEquals(1, info.fields().size());
            assertEquals("serverField", info.fields().get(0).name());
            Object value = ASMMixinCompiler.mixinClasses(ROOT + "SideComposite", parent.name, seq(input.name))
                    .getConstructor(int.class).newInstance(0);
            assertThrows(NoSuchMethodException.class, () -> value.getClass().getMethod("clientVisible"));
            assertThrows(NoSuchMethodException.class, () -> value.getClass().getMethod("clientInvisible"));
            assertThrows(NoSuchMethodException.class, () -> value.getClass().getMethod("clientInvalid"));
            assertEquals(43, value.getClass().getMethod("serverVisible").invoke(value));
            String fieldPrefix = input.name.replace('/', '$') + "$$";
            assertThrows(
                    NoSuchMethodException.class,
                    () -> value.getClass().getMethod(fieldPrefix + "clientVisibleField"));
            assertThrows(
                    NoSuchMethodException.class,
                    () -> value.getClass().getMethod(fieldPrefix + "clientInvisibleField"));
            assertEquals(0, value.getClass().getMethod(fieldPrefix + "serverField").invoke(value));
        }
    }

    @Test
    void alreadyStrippedForgeConstructorStillSuppliesAnEmptyMixinInitializer() throws Exception {
        try (Scope scope = new Scope()) {
            ClassNode parent = base("PrestrippedSideJavaBase");
            scope.define(parent);
            ClassNode input = input("PrestrippedSide", parent.name);
            input.visitField(ACC_PRIVATE, "state", "I", null, null);
            MethodNode constructor = method(input, "<init>");
            constructor.visitAnnotation("Lcpw/mods/fml/relauncher/SideOnly;", true)
                    .visitEnum("value", "Lcpw/mods/fml/relauncher/Side;", "CLIENT");
            constructor.instructions.remove(constructor.instructions.getLast());
            initialize(constructor, input.name, "state", 29);
            constructor.visitInsn(RETURN);
            constructor.visitMaxs(2, 1);
            constant(input, "available", "()I", 47, ACC_PUBLIC);
            ClassNode stripped = ASMHelper.createClassNode(
                    new SideTransformer().transform(input.name, input.name, ASMHelper.createBytes(input, 0)),
                    0);
            assertTrue(stripped.methods.stream().noneMatch(m -> ((MethodNode) m).name.equals("<init>")));
            ASMMixinCompiler.registerJavaTrait(stripped);
            Object value = ASMMixinCompiler
                    .mixinClasses(ROOT + "PrestrippedSideComposite", parent.name, seq(input.name))
                    .getConstructor(int.class).newInstance(7);
            assertEquals(7, value.getClass().getMethod("score").invoke(value));
            assertEquals(47, value.getClass().getMethod("available").invoke(value));
            assertEquals(0, value.getClass().getMethod(input.name.replace('/', '$') + "$$state").invoke(value));
        }
    }

    @Test
    void constructorArgumentsStaticInitializersAndInvalidSuperSequencesFailBeforePublishing() throws Exception {
        try (Scope scope = new Scope()) {
            ClassNode args = input("Arguments", "java/lang/Object");
            method(args, "<init>").desc = "(I)V";
            assertFailure(args, "Constructor arguments are not permitted " + args.name + " as a mixin trait");
            ClassNode statics = input("StaticInitializer", "java/lang/Object");
            constant(statics, "earlier", "()I", 5, ACC_PUBLIC);
            MethodVisitor clinit = statics.visitMethod(ACC_STATIC, "<clinit>", "()V", null, null);
            clinit.visitInsn(RETURN);
            assertFailure(statics, "Static initialisers are not permitted " + statics.name + " as a mixin trait");
            ClassNode invalid = input("InvalidConstructor", "java/lang/Object");
            MethodNode constructor = method(invalid, "<init>");
            constructor.instructions.remove(constructor.instructions.getFirst());
            IllegalArgumentException failure = assertThrows(
                    IllegalArgumentException.class,
                    () -> ASMMixinCompiler.registerJavaTrait(invalid));
            assertTrue(failure.getMessage().startsWith("Invalid constructor insn sequence " + invalid.name + "\n"));
            for (ClassNode node : Arrays.asList(args, statics, invalid)) {
                assertFalse(scope.bytes.containsKey(node.name));
                assertFalse(scope.bytes.containsKey(node.name + "$class"));
                assertFalse(scope.mixins.containsKey(node.name));
            }
        }
    }

    @Test
    void primitiveArrayAndForeignFieldFailuresRetainTheirOriginalTypesAndInput() throws Exception {
        try (Scope scope = new Scope()) {
            ClassNode arrays = input("PrimitiveArray", "java/lang/Object");
            MethodVisitor array = arrays.visitMethod(ACC_PUBLIC, "array", "()[I", null, null);
            array.visitInsn(ICONST_1);
            array.visitIntInsn(NEWARRAY, T_INT);
            array.visitInsn(ARETURN);
            array.visitMaxs(1, 1);
            byte[] before = ASMHelper.createBytes(arrays, 0);
            assertEquals(
                    "Unhandled instruction or entry: 188",
                    assertThrows(IllegalArgumentException.class, () -> ASMMixinCompiler.registerJavaTrait(arrays))
                            .getMessage());
            assertArrayEquals(before, ASMHelper.createBytes(arrays, 0));
            ClassNode foreign = input("ForeignField", "java/lang/Object");
            MethodVisitor read = foreign.visitMethod(ACC_PUBLIC, "read", "(Ljava/awt/Point;)I", null, null);
            read.visitVarInsn(ALOAD, 1);
            read.visitFieldInsn(GETFIELD, "java/awt/Point", "x", "I");
            read.visitInsn(IRETURN);
            read.visitMaxs(1, 2);
            assertEquals(
                    "key not found: x",
                    assertThrows(
                            java.util.NoSuchElementException.class,
                            () -> ASMMixinCompiler.registerJavaTrait(foreign)).getMessage());
            assertFalse(scope.mixins.containsKey(arrays.name));
            assertFalse(scope.mixins.containsKey(foreign.name));
        }
    }

    @Test
    void inheritedVirtualCallsKeepTheExistingDescriptorShapedCast() throws Exception {
        try (Scope scope = new Scope()) {
            ClassNode parent = base("InheritedJavaBase");
            scope.define(parent);
            ClassNode input = input("Inherited", parent.name);
            MethodVisitor read = input.visitMethod(ACC_PUBLIC, "read", "()I", null, null);
            read.visitVarInsn(ALOAD, 0);
            read.visitMethodInsn(INVOKEVIRTUAL, input.name, "score", "()I", false);
            read.visitInsn(IRETURN);
            read.visitMaxs(1, 1);
            ASMMixinCompiler.internalDefine(input.name, ASMHelper.createBytes(input, 0));
            InvocationTargetException failure = assertThrows(
                    InvocationTargetException.class,
                    () -> ASMMixinCompiler.registerJavaTrait(input));
            assertInstanceOf(ClassFormatError.class, failure.getCause());
            ClassNode helper = ASMMixinCompiler.classNode(input.name + "$class");
            MethodNode output = method(helper, "read");
            AbstractInsnNode cast = output.instructions.getFirst().getNext();
            assertEquals("L" + parent.name + ";", ((TypeInsnNode) cast).desc);
            assertEquals(parent.name, ((MethodInsnNode) cast.getNext()).owner);
            assertFalse(scope.mixins.containsKey(input.name));
        }
    }

    @Test
    void definitionFailureKeepsHelperAndByteCachesButDoesNotPublishMixinMetadata() throws Exception {
        try (Scope scope = new Scope()) {
            ClassNode input = input("AlreadyLoaded", "java/lang/Object");
            scope.define(input);
            InvocationTargetException failure = assertThrows(
                    InvocationTargetException.class,
                    () -> ASMMixinCompiler.registerJavaTrait(input));
            assertInstanceOf(LinkageError.class, failure.getCause());
            assertTrue(scope.bytes.containsKey(input.name + "$class"));
            assertEquals(ACC_PUBLIC | ACC_INTERFACE | ACC_ABSTRACT, ASMMixinCompiler.classNode(input.name).access);
            assertFalse(scope.mixins.containsKey(input.name));
            assertNotNull(scope.loader.findClass((input.name + "$class").replace('/', '.')));
        }
    }

    private static ClassNode input(String suffix, String parent) {
        ClassNode node = node(ROOT + suffix, parent, ACC_PUBLIC);
        MethodVisitor constructor = node.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
        constructor.visitVarInsn(ALOAD, 0);
        constructor.visitMethodInsn(INVOKESPECIAL, parent, "<init>", "()V", false);
        constructor.visitInsn(RETURN);
        constructor.visitMaxs(1, 1);
        return node;
    }

    private static void constant(ClassNode node, String name, String desc, int value, int access) {
        MethodVisitor method = node.visitMethod(access, name, desc, null, null);
        method.visitLdcInsn(value);
        method.visitInsn(IRETURN);
        method.visitMaxs(1, desc.equals("(I)I") ? 2 : 1);
    }

    private static void initialize(MethodVisitor constructor, String owner, String field, int value) {
        constructor.visitVarInsn(ALOAD, 0);
        constructor.visitLdcInsn(value);
        constructor.visitFieldInsn(PUTFIELD, owner, field, "I");
    }

    private static MethodNode method(ClassNode node, String name) {
        return (MethodNode) node.methods.stream().filter(m -> ((MethodNode) m).name.equals(name)).findFirst().get();
    }

    private static List<String> signatures(MixinInfo info) {
        return info.methods().stream().map(m -> m.name + m.desc).collect(Collectors.toList());
    }

    private static void assertFailure(ClassNode input, String message) {
        assertEquals(
                message,
                assertThrows(IllegalArgumentException.class, () -> ASMMixinCompiler.registerJavaTrait(input))
                        .getMessage());
    }
}
