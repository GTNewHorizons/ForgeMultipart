package codechicken.multipart.asm;

import static org.objectweb.asm.Opcodes.ACC_INTERFACE;
import static org.objectweb.asm.Opcodes.ACC_PRIVATE;
import static org.objectweb.asm.Opcodes.ACC_PUBLIC;
import static org.objectweb.asm.Opcodes.ACC_SUPER;
import static org.objectweb.asm.Opcodes.ACC_TRANSIENT;
import static org.objectweb.asm.Opcodes.ACONST_NULL;
import static org.objectweb.asm.Opcodes.ALOAD;
import static org.objectweb.asm.Opcodes.CHECKCAST;
import static org.objectweb.asm.Opcodes.F_SAME;
import static org.objectweb.asm.Opcodes.GETFIELD;
import static org.objectweb.asm.Opcodes.ICONST_0;
import static org.objectweb.asm.Opcodes.IFEQ;
import static org.objectweb.asm.Opcodes.IFNULL;
import static org.objectweb.asm.Opcodes.IF_ACMPNE;
import static org.objectweb.asm.Opcodes.ILOAD;
import static org.objectweb.asm.Opcodes.INSTANCEOF;
import static org.objectweb.asm.Opcodes.INVOKEINTERFACE;
import static org.objectweb.asm.Opcodes.INVOKESPECIAL;
import static org.objectweb.asm.Opcodes.IRETURN;
import static org.objectweb.asm.Opcodes.PUTFIELD;
import static org.objectweb.asm.Opcodes.RETURN;
import static org.objectweb.asm.Opcodes.V1_6;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;

import codechicken.lib.asm.ASMHelper;
import codechicken.lib.asm.CC_ClassWriter;
import codechicken.lib.asm.ObfMapping;
import codechicken.multipart.MultipartGenerator;
import codechicken.multipart.TileMultipart;

/** The mixin factory for {@link TileMultipart} composites. */
public final class MultipartMixinFactory {

    private static final ASMMixinFactory<TileMultipart> FACTORY = new ASMMixinFactory<TileMultipart>(
            TileMultipart.class) {

        @Override
        public void autoCompleteJavaTrait(ClassNode cnode) {
            addCopyFrom(cnode);
        }

        @Override
        public void onCompiled(Class<? extends TileMultipart> clazz, BitSet traitSet) {
            MultipartGenerator.registerTileClass(clazz, traitSet);
        }
    };

    private MultipartMixinFactory() {}

    public static Class<TileMultipart> baseType() {
        return FACTORY.baseType();
    }

    /** Creates an empty tile with exactly these traits. */
    public static TileMultipart construct(BitSet traitSet) {
        return FACTORY.construct(traitSet);
    }

    public static int getId(String trait) {
        return FACTORY.getId(trait);
    }

    public static int registerTrait(Class<?> trait) {
        return FACTORY.registerTrait(trait);
    }

    public static int registerTrait(String trait) {
        return FACTORY.registerTrait(trait);
    }

    static void addCopyFrom(ClassNode cnode) {
        List<FieldNode> copyFields = new ArrayList<>();
        for (FieldNode field : cnode.fields) {
            if ((field.access & ACC_TRANSIENT) == 0) copyFields.add(field);
        }
        if (copyFields.isEmpty() || ASMHelper
                .findMethod(new ObfMapping(cnode.name, "copyFrom", "(Lcodechicken/multipart/TileMultipart;)V"), cnode)
                != null) {
            return;
        }

        MethodVisitor mv = cnode
                .visitMethod(ACC_PUBLIC, "copyFrom", "(Lcodechicken/multipart/TileMultipart;)V", null, null);
        mv.visitVarInsn(ALOAD, 0);
        mv.visitVarInsn(ALOAD, 1);
        mv.visitMethodInsn(
                INVOKESPECIAL,
                "codechicken/multipart/TileMultipart",
                "copyFrom",
                "(Lcodechicken/multipart/TileMultipart;)V");
        mv.visitVarInsn(ALOAD, 1);
        mv.visitTypeInsn(INSTANCEOF, cnode.name);
        Label end = new Label();
        mv.visitJumpInsn(IFEQ, end);

        int maxStack = 2;
        for (FieldNode field : copyFields) {
            maxStack = Math.max(maxStack, 1 + StackAnalyser.width(field.desc));
            mv.visitVarInsn(ALOAD, 0);
            mv.visitVarInsn(ALOAD, 1);
            mv.visitFieldInsn(GETFIELD, cnode.name, field.name, field.desc);
            mv.visitFieldInsn(PUTFIELD, cnode.name, field.name, field.desc);
        }

        mv.visitLabel(end);
        mv.visitInsn(RETURN);
        mv.visitMaxs(maxStack, 2);
    }

    public static String generatePassThroughTrait(String s_interface) {
        String iname = ASMImplicits.nodeName(s_interface);
        String simpleName = iname.substring(iname.lastIndexOf('/') + 1);
        if (simpleName.startsWith("I")) simpleName = simpleName.substring(1);
        String tname = "T" + simpleName + "$$PassThrough";
        String vname = "impl";
        String idesc = "L" + iname + ";";

        ClassNode inode = ASMMixinCompiler.classNode(s_interface);
        if (inode == null) {
            ASMHelper.logger.error("Unable to generate pass through trait for: " + s_interface + " class not found.");
            return null;
        }
        if ((inode.access & ACC_INTERFACE) == 0) {
            throw new IllegalArgumentException(s_interface + " is not an interface.");
        }

        CC_ClassWriter cw = new CC_ClassWriter(0);
        cw.visit(
                V1_6,
                ACC_PUBLIC | ACC_SUPER,
                tname,
                null,
                "codechicken/multipart/TileMultipart",
                new String[] { iname });

        FieldVisitor fv = cw.visitField(ACC_PRIVATE, vname, idesc, null, null);
        fv.visitEnd();

        MethodVisitor mv = cw.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
        mv.visitCode();
        mv.visitVarInsn(ALOAD, 0);
        mv.visitMethodInsn(INVOKESPECIAL, "codechicken/multipart/TileMultipart", "<init>", "()V");
        mv.visitInsn(RETURN);
        mv.visitMaxs(1, 1);
        mv.visitEnd();

        mv = cw.visitMethod(ACC_PUBLIC, "bindPart", "(Lcodechicken/multipart/TMultiPart;)V", null, null);
        mv.visitCode();
        mv.visitVarInsn(ALOAD, 0);
        mv.visitVarInsn(ALOAD, 1);
        mv.visitMethodInsn(
                INVOKESPECIAL,
                "codechicken/multipart/TileMultipart",
                "bindPart",
                "(Lcodechicken/multipart/TMultiPart;)V");
        mv.visitVarInsn(ALOAD, 1);
        mv.visitTypeInsn(INSTANCEOF, iname);
        Label bindEnd = new Label();
        mv.visitJumpInsn(IFEQ, bindEnd);
        mv.visitLabel(new Label());
        mv.visitVarInsn(ALOAD, 0);
        mv.visitVarInsn(ALOAD, 1);
        mv.visitTypeInsn(CHECKCAST, iname);
        mv.visitFieldInsn(PUTFIELD, tname, vname, idesc);
        mv.visitLabel(bindEnd);
        mv.visitFrame(F_SAME, 0, null, 0, null);
        mv.visitInsn(RETURN);
        mv.visitMaxs(2, 2);
        mv.visitEnd();

        mv = cw.visitMethod(ACC_PUBLIC, "partRemoved", "(Lcodechicken/multipart/TMultiPart;I)V", null, null);
        mv.visitCode();
        mv.visitVarInsn(ALOAD, 0);
        mv.visitVarInsn(ALOAD, 1);
        mv.visitVarInsn(ILOAD, 2);
        mv.visitMethodInsn(
                INVOKESPECIAL,
                "codechicken/multipart/TileMultipart",
                "partRemoved",
                "(Lcodechicken/multipart/TMultiPart;I)V");
        mv.visitVarInsn(ALOAD, 1);
        mv.visitVarInsn(ALOAD, 0);
        mv.visitFieldInsn(GETFIELD, tname, vname, idesc);
        Label removeEnd = new Label();
        mv.visitJumpInsn(IF_ACMPNE, removeEnd);
        mv.visitLabel(new Label());
        mv.visitVarInsn(ALOAD, 0);
        mv.visitInsn(ACONST_NULL);
        mv.visitFieldInsn(PUTFIELD, tname, vname, idesc);
        mv.visitLabel(removeEnd);
        mv.visitFrame(F_SAME, 0, null, 0, null);
        mv.visitInsn(RETURN);
        mv.visitMaxs(3, 3);
        mv.visitEnd();

        mv = cw.visitMethod(ACC_PUBLIC, "canAddPart", "(Lcodechicken/multipart/TMultiPart;)Z", null, null);
        mv.visitCode();
        mv.visitVarInsn(ALOAD, 0);
        mv.visitFieldInsn(GETFIELD, tname, vname, idesc);
        Label canAdd = new Label();
        mv.visitJumpInsn(IFNULL, canAdd);
        mv.visitVarInsn(ALOAD, 1);
        mv.visitTypeInsn(INSTANCEOF, iname);
        mv.visitJumpInsn(IFEQ, canAdd);
        mv.visitLabel(new Label());
        mv.visitInsn(ICONST_0);
        mv.visitInsn(IRETURN);
        mv.visitLabel(canAdd);
        mv.visitFrame(F_SAME, 0, null, 0, null);
        mv.visitVarInsn(ALOAD, 0);
        mv.visitVarInsn(ALOAD, 1);
        mv.visitMethodInsn(
                INVOKESPECIAL,
                "codechicken/multipart/TileMultipart",
                "canAddPart",
                "(Lcodechicken/multipart/TMultiPart;)Z");
        mv.visitInsn(IRETURN);
        mv.visitMaxs(2, 2);
        mv.visitEnd();

        for (MethodNode method : interfaceMethods(inode).values()) {
            mv = cw.visitMethod(
                    ACC_PUBLIC,
                    method.name,
                    method.desc,
                    method.signature,
                    method.exceptions.toArray(new String[0]));
            mv.visitVarInsn(ALOAD, 0);
            mv.visitFieldInsn(GETFIELD, tname, vname, idesc);
            ASMMixinCompiler.finishBridgeCall(mv, method.desc, INVOKEINTERFACE, iname, method.name, method.desc);
        }

        cw.visitEnd();
        ASMMixinCompiler.internalDefine(tname, cw.toByteArray());
        FACTORY.registerTrait(tname);
        return tname;
    }

    /** Own methods first, then inherited ones; an inherited method replaces an own one with the same signature. */
    private static Map<String, MethodNode> interfaceMethods(ClassNode cnode) {
        Map<String, MethodNode> methods = new LinkedHashMap<>();
        for (MethodNode method : cnode.methods) methods.put(method.name + method.desc, method);
        if (cnode.interfaces == null) return methods;
        for (String name : cnode.interfaces) methods.putAll(interfaceMethods(ASMMixinCompiler.classNode(name)));
        return methods;
    }
}
