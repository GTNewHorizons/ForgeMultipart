package codechicken.microblock;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

class MicroblockGeneratorCharacterizationTest {

    private static final Set<String> FACADE_METHODS = signatures(
            "baseType()Ljava/lang/Class;",
            "construct(Ljava/util/BitSet;[Ljava/lang/Object;)Lcodechicken/microblock/Microblock;",
            "create(Lcodechicken/microblock/MicroblockClass;IZ)Lcodechicken/microblock/Microblock;",
            "freshBitSet()Ljava/util/BitSet;",
            "getBitSet()Ljava/util/BitSet;",
            "getId(Ljava/lang/String;)I",
            "registerTrait(Ljava/lang/Class;)I",
            "registerTrait(Ljava/lang/String;)I");
    private static final Set<String> GENERATED_MATERIAL_METHODS = signatures(
            "addTraits(Ljava/util/BitSet;Lcodechicken/microblock/MicroblockClass;Z)V");

    @Test
    void keepsFacadeCompanionAndNestedMaterialTraitSurface() throws Exception {
        assertTrue(Modifier.isPublic(MicroblockGenerator.class.getModifiers()));
        assertTrue(Modifier.isFinal(MicroblockGenerator.class.getModifiers()));
        assertSame(Object.class, MicroblockGenerator.class.getSuperclass());
        assertEquals(FACADE_METHODS, publicDeclaredMethods(MicroblockGenerator.class));
        assertEquals(2, MicroblockGenerator.class.getDeclaredFields().length);
        for (Field field : MicroblockGenerator.class.getDeclaredFields())
            assertEquals(Modifier.PRIVATE | Modifier.STATIC | Modifier.FINAL, field.getModifiers());
        Constructor<?> constructor = MicroblockGenerator.class.getDeclaredConstructor();
        assertTrue(Modifier.isPrivate(constructor.getModifiers()));

        Class<?> generatedMaterial = MicroblockGenerator.IGeneratedMaterial.class;
        assertTrue(generatedMaterial.isInterface());
        assertTrue(Modifier.isPublic(generatedMaterial.getModifiers()));
        assertTrue(Modifier.isStatic(generatedMaterial.getModifiers()));
        assertSame(MicroblockGenerator.class, generatedMaterial.getDeclaringClass());
        assertEquals(GENERATED_MATERIAL_METHODS, publicDeclaredMethods(generatedMaterial));
        assertEquals(0, generatedMaterial.getDeclaredFields().length);
        assertArrayEquals(new Class<?>[] { generatedMaterial }, MicroblockGenerator.class.getDeclaredClasses());

        assertSame(Microblock.class, MicroblockGenerator.baseType());
    }

    @Test
    void keepsClearedThreadLocalScratchBitSet() throws Exception {
        BitSet first = MicroblockGenerator.getBitSet();
        assertSame(first, MicroblockGenerator.getBitSet());
        first.set(7);
        assertSame(first, MicroblockGenerator.freshBitSet());
        assertTrue(first.isEmpty());

        AtomicReference<BitSet> otherFirst = new AtomicReference<>();
        AtomicReference<BitSet> otherFresh = new AtomicReference<>();
        Thread thread = new Thread(() -> {
            BitSet bitSet = MicroblockGenerator.getBitSet();
            bitSet.set(11);
            otherFirst.set(bitSet);
            otherFresh.set(MicroblockGenerator.freshBitSet());
        });
        thread.start();
        thread.join();

        assertSame(otherFirst.get(), otherFresh.get());
        assertTrue(otherFresh.get().isEmpty());
        assertFalse(first == otherFirst.get());
    }

    @Test
    void keepsLoadBearingGenerationCalls() throws IOException {
        MethodNode create = method(
                classNode(MicroblockGenerator.class),
                "create",
                "(Lcodechicken/microblock/MicroblockClass;IZ)Lcodechicken/microblock/Microblock;");
        assertCall(
                create,
                Opcodes.INVOKESTATIC,
                "codechicken/microblock/MicroMaterialRegistry",
                "getMaterial",
                "(I)Lcodechicken/microblock/MicroMaterialRegistry$IMicroMaterial;");
        assertCall(
                create,
                Opcodes.INVOKEINTERFACE,
                "codechicken/microblock/MicroblockGenerator$IGeneratedMaterial",
                "addTraits",
                "(Ljava/util/BitSet;Lcodechicken/microblock/MicroblockClass;Z)V");
        assertCall(
                create,
                Opcodes.INVOKESTATIC,
                "codechicken/microblock/MicroblockGenerator",
                "construct",
                "(Ljava/util/BitSet;[Ljava/lang/Object;)Lcodechicken/microblock/Microblock;");
    }

    private static ClassNode classNode(Class<?> type) throws IOException {
        ClassNode node = new ClassNode();
        new ClassReader(type.getName()).accept(node, 0);
        return node;
    }

    private static Set<String> publicDeclaredMethods(Class<?> type) {
        Set<String> methods = new TreeSet<>();
        for (Method method : type.getDeclaredMethods()) {
            if (Modifier.isPublic(method.getModifiers())) {
                methods.add(method.getName() + Type.getMethodDescriptor(method));
            }
        }
        return methods;
    }

    private static Set<String> signatures(String... signatures) {
        return new TreeSet<>(Arrays.asList(signatures));
    }

    private static MethodNode method(ClassNode type, String name, String descriptor) {
        for (MethodNode method : type.methods) {
            if (name.equals(method.name) && descriptor.equals(method.desc)) {
                return method;
            }
        }
        throw new AssertionError("Missing method " + name + descriptor);
    }

    private static void assertCall(MethodNode method, int opcode, String owner, String name, String descriptor) {
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.getOpcode() == opcode && owner.equals(call.owner)
                        && name.equals(call.name)
                        && descriptor.equals(call.desc)) {
                    return;
                }
            }
        }
        throw new AssertionError("Missing call " + owner + '.' + name + descriptor);
    }
}
