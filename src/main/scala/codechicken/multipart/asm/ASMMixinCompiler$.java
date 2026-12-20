package codechicken.multipart.asm;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import net.minecraft.launchwrapper.LaunchClassLoader;

import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import codechicken.multipart.asm.ASMMixinCompiler.ClassInfo;
import codechicken.multipart.asm.ASMMixinCompiler.MethodInfo;
import codechicken.multipart.asm.ASMMixinCompiler.MixinInfo;
import scala.Option;
import scala.Tuple2;
import scala.collection.Iterable;
import scala.collection.Seq;
import scala.collection.mutable.Map;

/** The mixin compiler singleton: class bytes, trait registry and class metadata for the running class loader. */
public final class ASMMixinCompiler$ {

    // Assigned first in the constructor: initialization reads class bytes through MODULE$.
    public static ASMMixinCompiler$ MODULE$;

    static {
        new ASMMixinCompiler$();
    }

    private final LaunchClassLoader cl;
    private final Method m_defineClass;
    private final Method m_runTransformers;
    private final Field f_transformerExceptions;
    private final Map<String, byte[]> traitByteMap;
    private final Map<String, MixinInfo> mixinMap;
    private final Map<String, ClassInfo> infoCache;

    private ASMMixinCompiler$() {
        MODULE$ = this;
        try {
            cl = CompilerBootstrap.loader(getClass());
            m_defineClass = CompilerBootstrap.defineClassMethod();
            m_runTransformers = CompilerBootstrap.runTransformersMethod();
            f_transformerExceptions = CompilerBootstrap.transformerExceptionsField();
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
        CompilerBootstrap.open(m_defineClass, m_runTransformers, f_transformerExceptions);
        traitByteMap = CompilerBootstrap.mutableMap();
        mixinMap = CompilerBootstrap.mutableMap();
        CompilerBootstrap.warmupSanityChecker();
        infoCache = CompilerBootstrap.mutableMap();
    }

    public LaunchClassLoader cl() {
        return cl;
    }

    public Method m_defineClass() {
        return m_defineClass;
    }

    public Method m_runTransformers() {
        return m_runTransformers;
    }

    public Field f_transformerExceptions() {
        return f_transformerExceptions;
    }

    public Class<?> define(String name, byte[] bytes) {
        try {
            return ClassBytes.define(name, bytes);
        } catch (Exception e) {
            return ASMMixinCompiler$.<Class<?>, RuntimeException>throwUnchecked(e);
        }
    }

    public byte[] getBytes(String name) {
        try {
            return ClassBytes.getBytes(name);
        } catch (Exception e) {
            return ASMMixinCompiler$.<byte[], RuntimeException>throwUnchecked(e);
        }
    }

    public void internalDefine(String name, byte[] bytes) {
        ClassBytes.internalDefine(traitByteMap, name, bytes);
    }

    public ClassNode classNode(String name) {
        return ClassBytes.classNode(traitByteMap, name);
    }

    public Option<MixinInfo> getMixinInfo(String name) {
        return mixinMap.get(name);
    }

    public Option<ClassInfo> remClassInfo(String name) {
        return infoCache.remove(name);
    }

    public ClassInfo getClassInfo(String name) {
        return ClassInfoLookup.getClassInfo(infoCache, name);
    }

    public ClassInfo getClassInfo(ClassNode cnode) {
        return getClassInfo(cnode.name);
    }

    public ClassInfo getClassInfo(Class<?> clazz) {
        return clazz == null ? null : getClassInfo(ASMImplicits.nodeName(clazz.getName()));
    }

    public void finishBridgeCall(MethodVisitor mv, String mvdesc, int opcode, String owner, String name, String desc) {
        ASMBridgeEmitter.finishBridgeCall(mv, mvdesc, opcode, owner, name, desc);
    }

    public void writeBridge(MethodVisitor mv, String mvdesc, int opcode, String owner, String name, String desc) {
        ASMBridgeEmitter.writeBridge(mv, mvdesc, opcode, owner, name, desc);
    }

    public void writeStaticBridge(MethodNode mv, String mname, MixinInfo t) {
        ASMBridgeEmitter.writeStaticBridge(mv, mname, t);
    }

    public Class<?> mixinClasses(String name, String superClass, Seq<String> traits) {
        try {
            return MixinClassGenerator.mixinClasses(
                    name,
                    superClass,
                    traits,
                    mixinMap,
                    new scala.runtime.AbstractFunction1<ClassInfo, Iterable<ClassInfo>>() {

                        @Override
                        public Iterable<ClassInfo> apply(ClassInfo info) {
                            return MixinClassGenerator.allParents(info);
                        }
                    });
        } catch (ClassNotFoundException e) {
            return ASMMixinCompiler$.<Class<?>, RuntimeException>throwUnchecked(e);
        }
    }

    public Tuple2<String, String> seperateDesc(String nameDesc) {
        return ASMBridgeEmitter.seperateDesc(nameDesc);
    }

    public String staticDesc(String owner, String desc) {
        return ASMBridgeEmitter.staticDesc(owner, desc);
    }

    public Option<MethodInfo> getSuper(MethodInsnNode minsn, StackAnalyser stack) {
        return ClassInfoLookup.getSuper(minsn, stack);
    }

    public void registerJavaTrait(ClassNode cnode) {
        JavaTraitRegistration.register(cnode, mixinMap);
    }

    @SuppressWarnings("unchecked")
    private static <R, E extends Throwable> R throwUnchecked(Throwable throwable) throws E {
        throw (E) throwable;
    }
}
