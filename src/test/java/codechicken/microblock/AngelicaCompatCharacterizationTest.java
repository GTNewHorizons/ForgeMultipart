package codechicken.microblock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.objectweb.asm.tree.TypeInsnNode;

class AngelicaCompatCharacterizationTest {

    @Test
    void keepsCapturingGuardAndClassCastFallback() throws IOException {
        ClassNode type = new ClassNode();
        new ClassReader(AngelicaCompat.class.getName()).accept(type, 0);

        assertHook(
                method(type, "setShaderMaterialOverride", "(Lnet/minecraft/block/Block;I)V"),
                "setShaderMaterialOverride",
                "(Lnet/minecraft/block/Block;I)V");
        assertHook(method(type, "resetShaderMaterialOverride", "()V"), "resetShaderMaterialOverride", "()V");
    }

    private static MethodNode method(ClassNode type, String name, String descriptor) {
        for (MethodNode method : type.methods) {
            if (name.equals(method.name) && descriptor.equals(method.desc)) {
                return method;
            }
        }
        throw new AssertionError("Missing method " + name + descriptor);
    }

    private static void assertHook(MethodNode method, String hookName, String hookDescriptor) {
        assertEquals(1, method.tryCatchBlocks.size());
        TryCatchBlockNode fallback = method.tryCatchBlocks.get(0);
        assertEquals("java/lang/ClassCastException", fallback.type);

        assertTrue(
                hasField(
                        method,
                        Opcodes.GETSTATIC,
                        "net/minecraft/client/renderer/Tessellator",
                        "instance",
                        "Lnet/minecraft/client/renderer/Tessellator;"));
        assertTrue(
                hasType(method, Opcodes.INSTANCEOF, "com/gtnewhorizon/gtnhlib/client/renderer/CapturingTessellator"));
        assertTrue(hasCall(method, "net/coderbot/iris/Iris", hookName, hookDescriptor));
    }

    private static boolean hasField(MethodNode method, int opcode, String owner, String name, String descriptor) {
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction instanceof FieldInsnNode) {
                FieldInsnNode field = (FieldInsnNode) instruction;
                if (field.getOpcode() == opcode && owner.equals(field.owner)
                        && name.equals(field.name)
                        && descriptor.equals(field.desc)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean hasType(MethodNode method, int opcode, String descriptor) {
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction instanceof TypeInsnNode) {
                TypeInsnNode type = (TypeInsnNode) instruction;
                if (type.getOpcode() == opcode && descriptor.equals(type.desc)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean hasCall(MethodNode method, String owner, String name, String descriptor) {
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.getOpcode() == Opcodes.INVOKESTATIC && owner.equals(call.owner)
                        && name.equals(call.name)
                        && descriptor.equals(call.desc)) {
                    return true;
                }
            }
        }
        return false;
    }
}
