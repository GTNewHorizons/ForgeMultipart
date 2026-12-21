package codechicken.multipart.asm;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import net.minecraft.launchwrapper.LaunchClassLoader;

import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import codechicken.multipart.asm.StackAnalyser.Load;
import codechicken.multipart.asm.StackAnalyser.StackEntry;
import codechicken.multipart.asm.StackAnalyser.This;

/** The mixin compiler: class bytes, trait registry and class metadata for the running class loader. */
public final class ASMMixinCompiler {

    // cl and m_defineClass are not final so Forge tests can substitute them through reflection.
    private static LaunchClassLoader cl;
    private static Method m_defineClass;
    private static final Method m_runTransformers;
    private static final Field f_transformerExceptions;
    private static final Map<String, byte[]> traitByteMap = new HashMap<>();
    private static final Map<String, MixinInfo> mixinMap = new HashMap<>();
    private static final Map<String, ClassInfo> infoCache = new HashMap<>();

    static {
        Method runTransformers;
        Field transformerExceptions;
        try {
            cl = CompilerBootstrap.loader(ASMMixinCompiler.class);
            m_defineClass = CompilerBootstrap.defineClassMethod();
            runTransformers = CompilerBootstrap.runTransformersMethod();
            transformerExceptions = CompilerBootstrap.transformerExceptionsField();
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
        m_runTransformers = runTransformers;
        f_transformerExceptions = transformerExceptions;
        CompilerBootstrap.open(m_defineClass, m_runTransformers, f_transformerExceptions);
        CompilerBootstrap.warmupSanityChecker();
    }

    private ASMMixinCompiler() {}

    /** A field that a trait adds to the composite class. */
    public static class FieldMixin {

        private final String name;
        private final String desc;
        private final int access;

        public FieldMixin(String name, String desc, int access) {
            this.name = name;
            this.desc = desc;
            this.access = access;
        }

        public String name() {
            return name;
        }

        public String desc() {
            return desc;
        }

        public int access() {
            return access;
        }

        /**
         * The field's name in the composite. Private fields are prefixed with their owner, so that traits do not clash.
         */
        public String accessName(String owner) {
            return MixinClassGenerator.fieldAccessName(this, owner);
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof FieldMixin)) return false;
            FieldMixin o = (FieldMixin) other;
            return access == o.access && Objects.equals(name, o.name) && Objects.equals(desc, o.desc);
        }

        @Override
        public int hashCode() {
            return Objects.hash(name, desc, access);
        }

        @Override
        public String toString() {
            return "FieldMixin(" + name + "," + desc + "," + access + ")";
        }
    }

    /**
     * A registered trait. Its class is an interface at runtime, with the method bodies as statics in {@link #tname()}.
     */
    public static class MixinInfo {

        private final String name;
        private final String parent;
        private final List<MixinInfo> parentTraits;
        private final List<FieldMixin> fields;
        private final List<MethodNode> methods;
        private final List<String> supers;

        /**
         * @param name         internal name of the trait
         * @param parent       internal name of the nearest superclass that is not a trait
         * @param parentTraits registered traits it extends
         * @param fields       fields to add to the composite
         * @param methods      methods to add to the composite
         * @param supers       {@code name + desc} of each method called through super
         */
        public MixinInfo(String name, String parent, List<MixinInfo> parentTraits, List<FieldMixin> fields,
                List<MethodNode> methods, List<String> supers) {
            this.name = name;
            this.parent = parent;
            this.parentTraits = parentTraits;
            this.fields = fields;
            this.methods = methods;
            this.supers = supers;
        }

        public String name() {
            return name;
        }

        public String parent() {
            return parent;
        }

        public List<MixinInfo> parentTraits() {
            return parentTraits;
        }

        public List<FieldMixin> fields() {
            return fields;
        }

        public List<MethodNode> methods() {
            return methods;
        }

        public List<String> supers() {
            return supers;
        }

        /**
         * The parent traits, then this one, in the order they are mixed in. The last implementation of a method wins.
         */
        public List<MixinInfo> linearise() {
            return MixinClassGenerator.linearise(this);
        }

        /** Internal name of the class that holds the method bodies as statics. */
        public String tname() {
            return name + "$class";
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof MixinInfo)) return false;
            MixinInfo o = (MixinInfo) other;
            return Objects.equals(name, o.name) && Objects.equals(parent, o.parent)
                    && Objects.equals(parentTraits, o.parentTraits)
                    && Objects.equals(fields, o.fields)
                    && Objects.equals(methods, o.methods)
                    && Objects.equals(supers, o.supers);
        }

        @Override
        public int hashCode() {
            return Objects.hash(name, parent, parentTraits, fields, methods, supers);
        }

        @Override
        public String toString() {
            return "MixinInfo(" + name
                    + ","
                    + parent
                    + ","
                    + parentTraits
                    + ","
                    + fields
                    + ","
                    + methods
                    + ","
                    + supers
                    + ")";
        }
    }

    /** A method of a {@link ClassInfo}. Names and descriptors are in internal form. */
    public abstract static class MethodInfo {

        public abstract ClassInfo owner();

        public abstract String name();

        public abstract String desc();

        public abstract String[] exceptions();

        public abstract boolean isPrivate();

        public abstract boolean isAbstract();

        @Override
        public String toString() {
            return owner().name() + "." + name() + desc();
        }
    }

    /** A class as the compiler sees it: from its bytes if they can be read, otherwise by reflection. */
    public abstract static class ClassInfo {

        public abstract String name();

        /** The superclass, or null for {@code java/lang/Object} and interfaces loaded by reflection. */
        public abstract ClassInfo superClass();

        public abstract List<ClassInfo> interfaces();

        public abstract List<MethodInfo> methods();

        @Override
        public String toString() {
            return getClass().getName().replaceAll(".+[\\$\\.]", "") + "(" + name() + ")";
        }

        /** Superclass first, then interfaces, skipping a missing superclass. */
        public List<ClassInfo> parents() {
            List<ClassInfo> parents = new ArrayList<>();
            ClassInfo superClass = superClass();
            if (superClass != null) parents.add(superClass);
            parents.addAll(interfaces());
            return parents;
        }

        /** Own methods, then every parent's methods depth first in {@link #parents()} order. */
        public List<MethodInfo> allMethods() {
            List<MethodInfo> methods = new ArrayList<>(methods());
            for (ClassInfo parent : parents()) {
                if (parent != null) methods.addAll(parent.allMethods());
            }
            return methods;
        }

        /** First non-abstract, non-private match in {@link #allMethods()} order, or null. */
        public MethodInfo findPublicImpl(String name, String desc) {
            for (MethodInfo method : methods()) {
                if (Objects.equals(method.name(), name) && Objects.equals(method.desc(), desc)
                        && !method.isAbstract()
                        && !method.isPrivate())
                    return method;
            }
            for (ClassInfo parent : parents()) {
                MethodInfo found = parent == null ? null : parent.findPublicImpl(name, desc);
                if (found != null) return found;
            }
            return null;
        }

        /**
         * Reads the class without caching. Use {@link ASMMixinCompiler#getClassInfo(String)}.
         * 
         * @return null for a null name
         */
        public static ClassInfo obtainInfo(String name) {
            if (name == null) return null;
            ClassNode node = classNode(name);
            if (node != null) return new ClassNodeInfo(node);
            Class<?> type;
            try {
                type = cl.findClass(name.replace('/', '.'));
            } catch (ClassNotFoundException exception) {
                return ASMMixinCompiler.<ClassInfo, RuntimeException>throwUnchecked(exception);
            }
            return type == null ? null : new ReflectionClassInfo(type);
        }

        /** Info from a loaded class. Only lists its public methods, including inherited ones. */
        public static class ReflectionClassInfo extends ClassInfo {

            private final Class<?> clazz;

            public ReflectionClassInfo(Class<?> clazz) {
                this.clazz = clazz;
            }

            public final class ReflectionMethodInfo extends MethodInfo {

                private final Method method;

                public ReflectionMethodInfo(Method method) {
                    this.method = method;
                }

                public Method method() {
                    return method;
                }

                @Override
                public ClassInfo owner() {
                    return ReflectionClassInfo.this;
                }

                @Override
                public String name() {
                    return method.getName();
                }

                @Override
                public String desc() {
                    return Type.getType(method).getDescriptor();
                }

                @Override
                public String[] exceptions() {
                    Class<?>[] exceptions = method.getExceptionTypes();
                    String[] names = new String[exceptions.length];
                    for (int i = 0; i < names.length; i++) names[i] = ASMImplicits.nodeName(exceptions[i].getName());
                    return names;
                }

                @Override
                public boolean isPrivate() {
                    return Modifier.isPrivate(method.getModifiers());
                }

                @Override
                public boolean isAbstract() {
                    return Modifier.isAbstract(method.getModifiers());
                }

                @Override
                public boolean equals(Object other) {
                    return this == other || other instanceof ReflectionMethodInfo
                            && ((ReflectionMethodInfo) other).owner() == owner()
                            && Objects.equals(method, ((ReflectionMethodInfo) other).method);
                }

                @Override
                public int hashCode() {
                    return Objects.hashCode(method);
                }
            }

            @Override
            public String name() {
                return ASMImplicits.nodeName(clazz.getName());
            }

            @Override
            public ClassInfo superClass() {
                return getClassInfo(clazz.getSuperclass());
            }

            @Override
            public List<ClassInfo> interfaces() {
                List<ClassInfo> interfaces = new ArrayList<>();
                for (Class<?> parent : clazz.getInterfaces()) interfaces.add(getClassInfo(parent));
                return interfaces;
            }

            @Override
            public List<MethodInfo> methods() {
                List<MethodInfo> methods = new ArrayList<>();
                for (Method method : clazz.getMethods()) methods.add(new ReflectionMethodInfo(method));
                return methods;
            }
        }

        /** Info from class bytes. Lists the methods the class declares, whatever their access. */
        public static class ClassNodeInfo extends ClassInfo {

            private final ClassNode cnode;

            public ClassNodeInfo(ClassNode cnode) {
                this.cnode = cnode;
            }

            public ClassNode cnode() {
                return cnode;
            }

            public final class MethodNodeInfoSource extends MethodInfo {

                private final MethodNode mnode;

                public MethodNodeInfoSource(MethodNode mnode) {
                    this.mnode = mnode;
                }

                public MethodNode mnode() {
                    return mnode;
                }

                @Override
                public ClassInfo owner() {
                    return ClassNodeInfo.this;
                }

                @Override
                public String name() {
                    return mnode.name;
                }

                @Override
                public String desc() {
                    return mnode.desc;
                }

                @Override
                public String[] exceptions() {
                    return mnode.exceptions.toArray(new String[0]);
                }

                @Override
                public boolean isPrivate() {
                    return (mnode.access & Opcodes.ACC_PRIVATE) != 0;
                }

                @Override
                public boolean isAbstract() {
                    return (mnode.access & Opcodes.ACC_ABSTRACT) != 0;
                }

                @Override
                public boolean equals(Object other) {
                    return this == other || other instanceof MethodNodeInfoSource
                            && ((MethodNodeInfoSource) other).owner() == owner()
                            && Objects.equals(mnode, ((MethodNodeInfoSource) other).mnode);
                }

                @Override
                public int hashCode() {
                    return Objects.hashCode(mnode);
                }
            }

            @Override
            public String name() {
                return cnode.name;
            }

            @Override
            public ClassInfo superClass() {
                return getClassInfo(cnode.superName);
            }

            @Override
            public List<ClassInfo> interfaces() {
                List<ClassInfo> interfaces = new ArrayList<>();
                for (String parent : cnode.interfaces) interfaces.add(getClassInfo(parent));
                return interfaces;
            }

            @Override
            public List<MethodInfo> methods() {
                List<MethodInfo> methods = new ArrayList<>();
                for (MethodNode method : cnode.methods) methods.add(new MethodNodeInfoSource(method));
                return methods;
            }
        }
    }

    /** The loader that defines the generated classes. */
    public static LaunchClassLoader cl() {
        return cl;
    }

    public static Method m_defineClass() {
        return m_defineClass;
    }

    public static Method m_runTransformers() {
        return m_runTransformers;
    }

    public static Field f_transformerExceptions() {
        return f_transformerExceptions;
    }

    /**
     * Defines a generated class and records its bytes. Fails if a class of that name is already loaded, usually because
     * a trait was used before its registration.
     */
    public static Class<?> define(String name, byte[] bytes) {
        try {
            return ClassBytes.define(name, bytes);
        } catch (Exception e) {
            return ASMMixinCompiler.<Class<?>, RuntimeException>throwUnchecked(e);
        }
    }

    /** The class's bytes after Forge's transformers, or null if it is not found. */
    public static byte[] getBytes(String name) {
        try {
            return ClassBytes.getBytes(name);
        } catch (Exception e) {
            return ASMMixinCompiler.<byte[], RuntimeException>throwUnchecked(e);
        }
    }

    /** Records bytes for a class without defining it, and drops its cached {@link ClassInfo}. */
    public static void internalDefine(String name, byte[] bytes) {
        ClassBytes.internalDefine(traitByteMap, name, bytes);
    }

    /** A new node from the recorded or loaded bytes, or null if the class is not found. */
    public static ClassNode classNode(String name) {
        return ClassBytes.classNode(traitByteMap, name);
    }

    /** The registered trait with this internal name, or null. */
    public static MixinInfo getMixinInfo(String name) {
        return mixinMap.get(name);
    }

    /** Drops a cached info and returns it, or null. */
    public static ClassInfo remClassInfo(String name) {
        return infoCache.remove(name);
    }

    /** The cached info for an internal name (with slashes). */
    public static ClassInfo getClassInfo(String name) {
        // A null result is cached too, matching the original getOrElseUpdate.
        if (infoCache.containsKey(name)) return infoCache.get(name);
        ClassInfo info = ClassInfo.obtainInfo(name);
        infoCache.put(name, info);
        return info;
    }

    public static ClassInfo getClassInfo(ClassNode cnode) {
        return getClassInfo(cnode.name);
    }

    public static ClassInfo getClassInfo(Class<?> clazz) {
        return clazz == null ? null : getClassInfo(ASMImplicits.nodeName(clazz.getName()));
    }

    /** Loads the arguments, calls the target and returns its result. The receiver must already be on the stack. */
    public static void finishBridgeCall(MethodVisitor mv, String mvdesc, int opcode, String owner, String name,
            String desc) {
        ASMBridgeEmitter.finishBridgeCall(mv, mvdesc, opcode, owner, name, desc);
    }

    /** Writes a whole instance method body that calls the target on {@code this} with the same arguments. */
    public static void writeBridge(MethodVisitor mv, String mvdesc, int opcode, String owner, String name,
            String desc) {
        ASMBridgeEmitter.writeBridge(mv, mvdesc, opcode, owner, name, desc);
    }

    /** Writes a whole method body that calls the static implementation in trait t. */
    public static void writeStaticBridge(MethodNode mv, String mname, MixinInfo t) {
        ASMBridgeEmitter.writeStaticBridge(mv, mname, t);
    }

    /**
     * Generates and defines a class that extends superClass with the traits mixed in, in order. Without traits, returns
     * superClass itself.
     * 
     * @param name   name of the new class
     * @param traits internal names of registered traits
     */
    public static Class<?> mixinClasses(String name, String superClass, List<String> traits) {
        try {
            return MixinClassGenerator.mixinClasses(name, superClass, traits, mixinMap);
        } catch (ClassNotFoundException e) {
            return ASMMixinCompiler.<Class<?>, RuntimeException>throwUnchecked(e);
        }
    }

    /** Splits {@code name(desc)ret} into its name and descriptor. */
    public static String[] seperateDesc(String nameDesc) {
        return ASMBridgeEmitter.seperateDesc(nameDesc);
    }

    /** The descriptor with owner added as the first parameter. */
    public static String staticDesc(String owner, String desc) {
        return ASMBridgeEmitter.staticDesc(owner, desc);
    }

    /** The superclass implementation an {@code invokespecial} on this reaches, or null if it is not a super call. */
    public static MethodInfo getSuper(MethodInsnNode call, StackAnalyser stack) {
        if (Objects.equals(call.owner, stack.owner().getInternalName())) return null;

        String methodName = stack.m().name.replaceAll(".+\\Q$$super$\\E", "");
        if (!Objects.equals(call.name, methodName)) return null;

        // Preserve the compiler's argument-count indexing, including its behavior for wide stack values.
        StackEntry receiver = stack.peek(Type.getType(call.desc).getArgumentTypes().length);
        if (!(receiver instanceof Load) || !(((Load) receiver).e() instanceof This)) return null;

        ClassInfo parent = getClassInfo(stack.owner().getInternalName()).superClass();
        return parent == null ? null : parent.findPublicImpl(methodName, call.desc);
    }

    /**
     * Registers a Java class as a trait and rewrites it into an interface. It must not have been loaded yet. Use
     * {@link ASMMixinFactory#registerTrait(String)}, which also handles its parents.
     */
    public static void registerJavaTrait(ClassNode cnode) {
        JavaTraitRegistration.register(cnode, mixinMap);
    }

    @SuppressWarnings("unchecked")
    static <R, E extends Throwable> R throwUnchecked(Throwable throwable) throws E {
        throw (E) throwable;
    }
}
