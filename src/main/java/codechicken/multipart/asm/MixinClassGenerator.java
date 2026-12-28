package codechicken.multipart.asm;

import static org.objectweb.asm.Opcodes.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;

import codechicken.lib.asm.ASMHelper;
import codechicken.multipart.asm.ASMMixinCompiler.ClassInfo;
import codechicken.multipart.asm.ASMMixinCompiler.FieldMixin;
import codechicken.multipart.asm.ASMMixinCompiler.MethodInfo;
import codechicken.multipart.asm.ASMMixinCompiler.MixinInfo;

/** Builds a composite class from a base class and an ordered set of registered traits. */
final class MixinClassGenerator {

    private MixinClassGenerator() {}

    /** Parent linearisations in declaration order, then this trait. Duplicates are kept. */
    static List<MixinInfo> linearise(MixinInfo info) {
        List<MixinInfo> result = new ArrayList<>();
        for (MixinInfo parent : info.parentTraits()) result.addAll(parent.linearise());
        result.add(info);
        return result;
    }

    static String fieldAccessName(FieldMixin field, String owner) {
        if ((field.access() & ACC_PRIVATE) != 0) return owner.replace('/', '$') + "$$" + field.name();
        return field.name();
    }

    static Class<?> mixinClasses(String name, String superClass, List<String> traits, Map<String, MixinInfo> mixins)
            throws ClassNotFoundException {
        if (traits.isEmpty())
            return ASMMixinCompiler.cl().findClass(ASMMixinCompiler.getClassInfo(superClass).name().replace('/', '.'));

        long startTime = System.currentTimeMillis();
        List<MixinInfo> baseTraits = new ArrayList<>();
        for (String trait : traits) {
            MixinInfo info = mixins.get(trait);
            if (info == null) throw new java.util.NoSuchElementException("key not found: " + trait);
            baseTraits.add(info);
        }
        Set<MixinInfo> linearised = new LinkedHashSet<>();
        for (MixinInfo trait : baseTraits) linearised.addAll(trait.linearise());
        List<MixinInfo> mixinInfos = new ArrayList<>(linearised);
        ClassInfo baseInfo = ASMMixinCompiler.getClassInfo(superClass);
        List<ClassInfo> traitInfos = new ArrayList<>();
        for (MixinInfo info : mixinInfos) traitInfos.add(ASMMixinCompiler.getClassInfo(info.name()));
        String[] interfaces = new String[baseTraits.size()];
        for (int i = 0; i < interfaces.length; i++) interfaces[i] = baseTraits.get(i).name();
        ClassNode node = new ClassNode();
        node.visit(V1_6, ACC_PUBLIC, name, null, superClass, interfaces);

        MethodInfo constructor = null;
        for (MethodInfo method : baseInfo.methods()) {
            if (Objects.equals(method.name(), "<init>")) {
                constructor = method;
                break;
            }
        }
        if (constructor == null) throw new java.util.NoSuchElementException("None.get");
        MethodNode init = (MethodNode) node.visitMethod(ACC_PUBLIC, "<init>", constructor.desc(), null, null);
        ASMMixinCompiler.writeBridge(init, constructor.desc(), INVOKESPECIAL, superClass, "<init>", constructor.desc());
        init.instructions.remove(init.instructions.getLast());

        List<MixinInfo> previous = new ArrayList<>();
        for (MixinInfo trait : mixinInfos) {
            init.visitVarInsn(ALOAD, 0);
            init.visitMethodInsn(INVOKESTATIC, trait.tname(), "$init$", "(L" + trait.name() + ";)V", false);
            for (FieldMixin field : trait.fields()) {
                FieldNode storage = (FieldNode) node
                        .visitField(ACC_PRIVATE, field.accessName(trait.name()), field.desc(), null, null);
                Type type = Type.getType(storage.desc);
                MethodVisitor method = node.visitMethod(ACC_PUBLIC, storage.name, "()" + field.desc(), null, null);
                method.visitVarInsn(ALOAD, 0);
                method.visitFieldInsn(GETFIELD, name, storage.name, storage.desc);
                method.visitInsn(type.getOpcode(IRETURN));
                method.visitMaxs(StackAnalyser.width(type), 1);
                method = node.visitMethod(ACC_PUBLIC, storage.name + "_$eq", "(" + field.desc() + ")V", null, null);
                method.visitVarInsn(ALOAD, 0);
                method.visitVarInsn(type.getOpcode(ILOAD), 1);
                method.visitFieldInsn(PUTFIELD, name, storage.name, storage.desc);
                method.visitInsn(RETURN);
                method.visitMaxs(StackAnalyser.width(type) + 1, StackAnalyser.width(type) + 1);
            }
            for (String signature : trait.supers()) {
                String[] split = ASMBridgeEmitter.seperateDesc(signature);
                String methodName = split[0];
                String descriptor = split[1];
                MethodNode method = (MethodNode) node.visitMethod(
                        ACC_PUBLIC,
                        trait.name().replace('/', '$') + "$$super$" + methodName,
                        descriptor,
                        null,
                        null);
                MixinInfo prior = lastDeclaring(previous, methodName, descriptor);
                if (prior != null) ASMMixinCompiler.writeStaticBridge(method, methodName, prior);
                else {
                    MethodInfo impl = baseInfo.findPublicImpl(methodName, descriptor);
                    if (impl == null) throw new java.util.NoSuchElementException("None.get");
                    ASMMixinCompiler.writeBridge(
                            method,
                            descriptor,
                            INVOKESPECIAL,
                            impl.owner().name(),
                            methodName,
                            descriptor);
                }
            }
            previous.add(trait);
        }

        Set<String> signatures = new LinkedHashSet<>();
        List<MixinInfo> reversed = new ArrayList<>(mixinInfos);
        Collections.reverse(reversed);
        for (MixinInfo trait : reversed) {
            for (MethodNode method : trait.methods()) {
                if (signatures.add(method.name + method.desc)) {
                    MethodNode bridge = (MethodNode) node.visitMethod(
                            ACC_PUBLIC,
                            method.name,
                            method.desc,
                            null,
                            method.exceptions.toArray(new String[0]));
                    ASMMixinCompiler.writeStaticBridge(bridge, method.name, trait);
                }
            }
        }
        init.visitInsn(RETURN);

        Set<ClassInfo> allParents = new LinkedHashSet<>(allParents(baseInfo));
        for (ClassInfo info : traitInfos) allParents.addAll(allParents(info));
        List<MethodInfo> allMethods = new ArrayList<>();
        for (ClassInfo info : allParents) allMethods.addAll(info.methods());
        for (String signature : new ArrayList<>(signatures)) {
            String[] split = ASMBridgeEmitter.seperateDesc(signature);
            String methodName = split[0];
            String descriptor = split[1];
            String parameters = descriptor.substring(0, descriptor.lastIndexOf(')') + 1);
            for (MethodInfo method : allMethods) {
                if (!Objects.equals(method.name(), methodName) || !method.desc().startsWith(parameters)) continue;
                if (signatures.add(method.name() + method.desc())) {
                    MethodNode bridge = (MethodNode) node.visitMethod(
                            ACC_PUBLIC | ACC_SYNTHETIC | ACC_BRIDGE,
                            method.name(),
                            method.desc(),
                            null,
                            method.exceptions());
                    ASMMixinCompiler.writeBridge(bridge, bridge.desc, INVOKEVIRTUAL, node.name, methodName, descriptor);
                }
            }
        }

        Class<?> result = ASMMixinCompiler.define(name, ASMHelper.createBytes(node, 0));
        DebugPrinter.logger().debug(
                "Generation [" + superClass
                        + " with "
                        + String.join(", ", traits)
                        + "] took "
                        + (System.currentTimeMillis() - startTime)
                        + "ms");
        return result;
    }

    /** The most recently mixed trait declaring this method, or null. */
    private static MixinInfo lastDeclaring(List<MixinInfo> previous, String name, String desc) {
        for (int i = previous.size() - 1; i >= 0; i--) {
            for (MethodNode method : previous.get(i).methods()) {
                if (Objects.equals(method.name, name) && Objects.equals(method.desc, desc)) return previous.get(i);
            }
        }
        return null;
    }

    /** This class, then every ancestor depth first, superclass before interfaces. Duplicates are kept. */
    static List<ClassInfo> allParents(ClassInfo info) {
        List<ClassInfo> result = new ArrayList<>();
        result.add(info);
        for (ClassInfo parent : info.parents()) result.addAll(allParents(parent));
        return result;
    }
}
