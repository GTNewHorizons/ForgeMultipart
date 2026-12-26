package codechicken.multipart.test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.objectweb.asm.Opcodes.ACC_PUBLIC;
import static org.objectweb.asm.Opcodes.ACC_TRANSIENT;
import static org.objectweb.asm.Opcodes.ALOAD;
import static org.objectweb.asm.Opcodes.GETFIELD;
import static org.objectweb.asm.Opcodes.IFEQ;
import static org.objectweb.asm.Opcodes.INSTANCEOF;
import static org.objectweb.asm.Opcodes.INVOKESPECIAL;
import static org.objectweb.asm.Opcodes.NOP;
import static org.objectweb.asm.Opcodes.PUTFIELD;
import static org.objectweb.asm.Opcodes.RETURN;
import static org.objectweb.asm.Opcodes.V1_6;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

import codechicken.lib.asm.ASMHelper;
import codechicken.multipart.TileMultipart;
import codechicken.multipart.asm.ASMMixinFactory;
import codechicken.multipart.asm.MultipartMixinFactory;

class MultipartMixinFactoryFunctionalTest {

    private static final String TILE = "codechicken/multipart/TileMultipart";

    /** Must run before JUnit scans this package, which loads the trait classes. */
    static void registerDuringInit() {
        register("WideFieldTileTrait");
        register("ChildTileTrait");
        register("ClientFieldTileTrait");
    }

    private static final String COPY_DESC = "(L" + TILE + ";)V";

    @Test
    void leavesEmptyAndTransientOnlyTraitsUntouched() {
        for (boolean transientField : new boolean[] { false, true }) {
            ClassNode node = trait();
            if (transientField) node.visitField(ACC_PUBLIC | ACC_TRANSIENT, "cache", "I", null, null);
            byte[] before = ASMHelper.createBytes(node, 0);

            autoComplete(node);

            assertEquals(0, node.methods.size());
            assertArrayEquals(before, ASMHelper.createBytes(node, 0));
        }
    }

    @Test
    void preservesAnExistingCopyFromWithoutEmittingAnything() {
        ClassNode node = trait();
        node.visitField(ACC_PUBLIC, "saved", "I", null, null);
        MethodNode existing = new MethodNode(ACC_PUBLIC, "copyFrom", COPY_DESC, null, null);
        existing.visitInsn(NOP);
        existing.visitInsn(RETURN);
        existing.visitMaxs(0, 2);
        node.methods.add(existing);
        byte[] before = ASMHelper.createBytes(node, 0);

        autoComplete(node);

        assertEquals(1, node.methods.size());
        assertSame(existing, node.methods.get(0));
        assertArrayEquals(before, ASMHelper.createBytes(node, 0));
    }

    @Test
    void emitsSuperCallThenTypeGuardAndOnlyNonTransientFieldCopies() {
        ClassNode node = trait();
        node.visitField(ACC_PUBLIC, "first", "I", null, null);
        node.visitField(ACC_PUBLIC | ACC_TRANSIENT, "cache", "I", null, null);
        node.visitField(ACC_PUBLIC, "second", "Ljava/lang/String;", null, null);

        autoComplete(node);

        assertEquals(1, node.methods.size());
        MethodNode copy = node.methods.get(0);
        assertEquals("copyFrom", copy.name);
        assertEquals(COPY_DESC, copy.desc);
        assertEquals(ACC_PUBLIC, copy.access);
        assertEquals(2, copy.maxStack);
        assertEquals(2, copy.maxLocals);
        List<Integer> opcodes = new ArrayList<>();
        List<Integer> locals = new ArrayList<>();
        List<String> fields = new ArrayList<>();
        for (AbstractInsnNode instruction : copy.instructions.toArray()) {
            if (instruction.getOpcode() >= 0) opcodes.add(instruction.getOpcode());
            if (instruction instanceof VarInsnNode) locals.add(((VarInsnNode) instruction).var);
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                assertEquals(TILE, call.owner);
                assertEquals("copyFrom", call.name);
                assertEquals(COPY_DESC, call.desc);
            }
            if (instruction instanceof TypeInsnNode) {
                assertEquals(node.name, ((TypeInsnNode) instruction).desc);
            }
            if (instruction instanceof JumpInsnNode) {
                assertEquals(RETURN, ((JumpInsnNode) instruction).label.getNext().getOpcode());
            }
            if (instruction instanceof FieldInsnNode) {
                FieldInsnNode field = (FieldInsnNode) instruction;
                assertEquals(node.name, field.owner);
                fields.add(field.name + ':' + field.desc);
            }
        }
        assertEquals(
                Arrays.asList(
                        ALOAD,
                        ALOAD,
                        INVOKESPECIAL,
                        ALOAD,
                        INSTANCEOF,
                        IFEQ,
                        ALOAD,
                        ALOAD,
                        GETFIELD,
                        PUTFIELD,
                        ALOAD,
                        ALOAD,
                        GETFIELD,
                        PUTFIELD,
                        RETURN),
                opcodes);
        assertEquals(Arrays.asList(0, 1, 1, 0, 1, 0, 1), locals);
        assertEquals(
                Arrays.asList("first:I", "first:I", "second:Ljava/lang/String;", "second:Ljava/lang/String;"),
                fields);

        byte[] before = ASMHelper.createBytes(node, 0);
        autoComplete(node);
        assertArrayEquals(before, ASMHelper.createBytes(node, 0), "A second completion must not duplicate copyFrom");
    }

    @Test
    void copiesLongAndDoubleFieldsOfARegisteredTrait() throws Exception {
        TileMultipart source = construct(register("WideFieldTileTrait"));
        TileMultipart target = construct(register("WideFieldTileTrait"));
        Class<?> type = source.getClass();
        type.getMethod("store", int.class, long.class, double.class).invoke(source, 3, Long.MIN_VALUE + 5, -2.5D);

        target.copyFrom(source);

        assertEquals(3, type.getMethod("count").invoke(target));
        assertEquals(Long.MIN_VALUE + 5, type.getMethod("ticks").invoke(target));
        assertEquals(-2.5D, type.getMethod("level").invoke(target));
    }

    @Test
    void copiesTheFieldsOfAChildTraitAndItsParent() throws Exception {
        TileMultipart source = construct(register("ChildTileTrait"));
        TileMultipart target = construct(register("ChildTileTrait"));
        Class<?> type = source.getClass();
        type.getMethod("store", int.class, long.class, double.class).invoke(source, 3, 4L, 5D);
        type.getMethod("storeExtra", int.class).invoke(source, 6);

        target.copyFrom(source);

        assertEquals(3, type.getMethod("count").invoke(target));
        assertEquals(4L, type.getMethod("ticks").invoke(target));
        assertEquals(5D, type.getMethod("level").invoke(target));
        assertEquals(6, type.getMethod("extra").invoke(target));
    }

    @Test
    void copiesTheFieldsOfATraitThatExtendsTheClientTile() throws Exception {
        int client = MultipartMixinFactory.getId("codechicken/multipart/TileMultipartClient");
        TileMultipart source = construct(client, register("ClientFieldTileTrait"));
        TileMultipart target = construct(client, register("ClientFieldTileTrait"));
        Class<?> type = source.getClass();
        type.getMethod("storeExtra", int.class).invoke(source, 6);

        target.copyFrom(source);

        assertEquals(6, type.getMethod("extra").invoke(target));
    }

    /** Registering a trait again returns the same ID. */
    private static int register(String trait) {
        return MultipartMixinFactory.registerTrait("codechicken.multipart.test." + trait);
    }

    private static TileMultipart construct(int... traits) {
        BitSet set = new BitSet();
        for (int trait : traits) set.set(trait);
        return MultipartMixinFactory.construct(set);
    }

    private static ClassNode trait() {
        ClassNode node = new ClassNode();
        node.visit(V1_6, ACC_PUBLIC, "test/CopyFromFixture", null, TILE, null);
        return node;
    }

    private static void autoComplete(ClassNode node) {
        try {
            java.lang.reflect.Field field = MultipartMixinFactory.class.getDeclaredField("FACTORY");
            field.setAccessible(true);
            ((ASMMixinFactory<?>) field.get(null)).autoCompleteJavaTrait(node);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
