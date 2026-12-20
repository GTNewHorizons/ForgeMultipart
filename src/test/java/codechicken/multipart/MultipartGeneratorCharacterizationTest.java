package codechicken.multipart;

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
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import codechicken.multipart.asm.ScratchBitSet;

class MultipartGeneratorCharacterizationTest {

    private static final Set<String> FACADE = signatures(
            "freshBitSet()Ljava/util/BitSet;",
            "getBitSet()Ljava/util/BitSet;",
            "registerPassThroughInterface(Ljava/lang/String;)V",
            "registerPassThroughInterface(Ljava/lang/String;ZZ)V",
            "registerTrait(Ljava/lang/String;Ljava/lang/String;)V",
            "registerTrait(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V",
            "silentAddTile(Lnet/minecraft/world/World;Lcodechicken/lib/vec/BlockCoord;Lnet/minecraft/tileentity/TileEntity;)V");

    @Test
    void keepsExactStaticSurfaceWithoutInitializingForge() throws Exception {
        Set<String> facade = new TreeSet<>(FACADE);
        facade.addAll(
                signatures(
                        "generateCompositeTile(Lnet/minecraft/tileentity/TileEntity;Ljava/lang/Iterable;Z)"
                                + "Lcodechicken/multipart/TileMultipart;",
                        "registerTileClass(Ljava/lang/Class;Ljava/util/BitSet;)V"));
        assertEquals(facade, publicMethods(MultipartGenerator.class));
        assertTrue(Modifier.isPublic(MultipartGenerator.class.getModifiers()));
        assertTrue(Modifier.isFinal(MultipartGenerator.class.getModifiers()));
        assertSame(Object.class, MultipartGenerator.class.getSuperclass());
        assertEquals(0, MultipartGenerator.class.getInterfaces().length);
        for (String name : new String[] { "tileTraitMap", "interfaceTraitMap_c", "interfaceTraitMap_s",
                "partTraitMap_c", "partTraitMap_s" }) {
            Field field = MultipartGenerator.class.getDeclaredField(name);
            assertSame(java.util.Map.class, field.getType());
            assertEquals(Modifier.PRIVATE | Modifier.STATIC | Modifier.FINAL, field.getModifiers());
        }
        assertSame(ScratchBitSet.class, MultipartGenerator.class.getDeclaredField("SCRATCH").getType());
        assertTrue(Modifier.isPrivate(MultipartGenerator.class.getDeclaredConstructor().getModifiers()));
    }

    @Test
    void keepsSideSafeProxyCallbackAndGenerationCalls() throws Exception {
        assertCall(
                MultipartGenerator.class,
                "registerTileClass",
                Opcodes.INVOKEVIRTUAL,
                "codechicken/multipart/handler/MultipartProxy$",
                "onTileClassBuilt",
                "(Ljava/lang/Class;)V");
        assertCall(
                Class.forName("codechicken.multipart.asm.MultipartMixinFactory$1"),
                "onCompiled",
                Opcodes.INVOKESTATIC,
                "codechicken/multipart/MultipartGenerator",
                "registerTileClass",
                "(Ljava/lang/Class;Ljava/util/BitSet;)V");
        assertCall(
                MultipartHelper.class,
                "createTileFromParts",
                Opcodes.INVOKESTATIC,
                "codechicken/multipart/MultipartGenerator",
                "generateCompositeTile",
                "(Lnet/minecraft/tileentity/TileEntity;Ljava/lang/Iterable;Z)Lcodechicken/multipart/TileMultipart;");
    }

    private static Set<String> publicMethods(Class<?> type) {
        Set<String> result = new TreeSet<>();
        for (Method method : type.getDeclaredMethods()) {
            if (Modifier.isPublic(method.getModifiers()))
                result.add(method.getName() + Type.getMethodDescriptor(method));
        }
        return result;
    }

    private static Set<String> signatures(String... values) {
        return new TreeSet<>(Arrays.asList(values));
    }

    private static void assertCall(Class<?> type, String methodName, int opcode, String owner, String name,
            String descriptor) throws Exception {
        ClassNode node = new ClassNode();
        new ClassReader(type.getName()).accept(node, 0);
        for (MethodNode method : node.methods) {
            if (!method.name.equals(methodName)) continue;
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.getOpcode() == opcode && call.owner.equals(owner)
                        && call.name.equals(name)
                        && call.desc.equals(descriptor))
                    return;
            }
        }
        throw new AssertionError("Missing call " + owner + '.' + name + descriptor);
    }
}
