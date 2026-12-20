package codechicken.multipart.asm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Surface and bytecode smoke checks only. Generation reaches Forge through ObfMapping; the Forge suite checks copyFrom
 * guards and emitted instructions, generated tiles and pass-through delegation.
 */
class MultipartMixinFactoryCharacterizationTest {

    @Test
    void keepsExactFacadeSurface() throws Exception {
        assertEquals(Modifier.PUBLIC | Modifier.FINAL, MultipartMixinFactory.class.getModifiers());
        assertSame(Object.class, MultipartMixinFactory.class.getSuperclass());
        assertEquals(
                signatures(
                        "baseType()Ljava/lang/Class;",
                        "construct(Ljava/util/BitSet;)Lcodechicken/multipart/TileMultipart;",
                        "getId(Ljava/lang/String;)I",
                        "registerTrait(Ljava/lang/Class;)I",
                        "registerTrait(Ljava/lang/String;)I",
                        "generatePassThroughTrait(Ljava/lang/String;)Ljava/lang/String;"),
                publicMethods(MultipartMixinFactory.class));
        for (Method method : MultipartMixinFactory.class.getDeclaredMethods()) {
            assertTrue(Modifier.isStatic(method.getModifiers()));
        }
        Field factory = MultipartMixinFactory.class.getDeclaredField("FACTORY");
        assertEquals(Modifier.PRIVATE | Modifier.STATIC | Modifier.FINAL, factory.getModifiers());
        assertSame(ASMMixinFactory.class, factory.getType());
        assertTrue(Modifier.isPrivate(MultipartMixinFactory.class.getDeclaredConstructor().getModifiers()));
    }

    @Test
    void factoryRegistersCompiledTilesAndCompletesJavaTraits() throws Exception {
        ClassNode node = node(MultipartMixinFactory.class.getName() + "$1");
        assertEquals("codechicken/multipart/asm/ASMMixinFactory", node.superName);
        assertCall(node, "onCompiled", "codechicken/multipart/MultipartGenerator", "registerTileClass");
        assertCall(node, "autoCompleteJavaTrait", "codechicken/multipart/asm/MultipartMixinFactory", "addCopyFrom");
        assertTrue(
                typeConstants(node(MultipartMixinFactory.class.getName()), "<clinit>")
                        .contains("codechicken/multipart/TileMultipart"));
    }

    @Test
    void namesAndFillsThePassThroughTrait() throws Exception {
        ClassNode node = node(MultipartMixinFactory.class.getName());
        Set<String> constants = constants(node, "generatePassThroughTrait");
        for (String constant : new String[] { "T", "$$PassThrough", "impl", "L", ";", "bindPart",
                "(Lcodechicken/multipart/TMultiPart;)V", "partRemoved", "(Lcodechicken/multipart/TMultiPart;I)V",
                "canAddPart", "(Lcodechicken/multipart/TMultiPart;)Z", "<init>", "()V",
                "codechicken/multipart/TileMultipart", "Unable to generate pass through trait for: ",
                " class not found.", " is not an interface." }) {
            assertTrue(constants.contains(constant), "missing constant " + constant);
        }
        assertCall(node, "generatePassThroughTrait", "codechicken/multipart/asm/ASMMixinCompiler", "classNode");
        assertCall(node, "generatePassThroughTrait", "codechicken/multipart/asm/ASMMixinCompiler", "internalDefine");
        assertCall(node, "generatePassThroughTrait", "codechicken/multipart/asm/ASMMixinFactory", "registerTrait");
        assertCall(node, "generatePassThroughTrait", "codechicken/multipart/asm/ASMMixinCompiler", "finishBridgeCall");
    }

    private static ClassNode node(String name) throws Exception {
        ClassNode node = new ClassNode();
        new ClassReader(name).accept(node, 0);
        return node;
    }

    private static Set<String> constants(ClassNode node, String methodName) {
        Set<String> found = new TreeSet<>();
        for (AbstractInsnNode instruction : instructions(node, methodName)) {
            if (instruction instanceof LdcInsnNode && ((LdcInsnNode) instruction).cst instanceof String) {
                found.add((String) ((LdcInsnNode) instruction).cst);
            }
        }
        return found;
    }

    private static Set<String> typeConstants(ClassNode node, String methodName) {
        Set<String> found = new TreeSet<>();
        for (AbstractInsnNode instruction : instructions(node, methodName)) {
            if (instruction instanceof LdcInsnNode && ((LdcInsnNode) instruction).cst instanceof Type) {
                found.add(((Type) ((LdcInsnNode) instruction).cst).getInternalName());
            }
        }
        return found;
    }

    private static void assertCall(ClassNode node, String methodName, String owner, String name) {
        for (AbstractInsnNode instruction : instructions(node, methodName)) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.owner.equals(owner) && (name == null || call.name.equals(name))) return;
            }
        }
        throw new AssertionError("Missing call " + owner + '.' + name + " in " + methodName);
    }

    private static AbstractInsnNode[] instructions(ClassNode node, String methodName) {
        for (MethodNode method : node.methods) {
            if (method.name.equals(methodName)) return method.instructions.toArray();
        }
        throw new AssertionError("Missing method " + methodName);
    }

    private static Set<String> publicMethods(Class<?> type) {
        Set<String> result = new TreeSet<>();
        for (Method method : type.getDeclaredMethods()) {
            if (Modifier.isPublic(method.getModifiers())) {
                result.add(method.getName() + Type.getMethodDescriptor(method));
            }
        }
        return result;
    }

    private static Set<String> signatures(String... values) {
        return new TreeSet<>(Arrays.asList(values));
    }
}
