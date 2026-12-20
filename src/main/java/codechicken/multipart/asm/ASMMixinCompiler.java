package codechicken.multipart.asm;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Objects;

import net.minecraft.launchwrapper.LaunchClassLoader;

import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import scala.Option;
import scala.Some;
import scala.Tuple2;
import scala.collection.Iterable;
import scala.collection.IterableLike;
import scala.collection.IterableView;
import scala.collection.JavaConversions;
import scala.collection.Seq;
import scala.collection.TraversableLike;

/** Model types of the mixin compiler and static entry points onto {@link ASMMixinCompiler$}. */
public final class ASMMixinCompiler {

    private ASMMixinCompiler() {}

    @SuppressWarnings("unchecked")
    private static <R, E extends Throwable> R throwUnchecked(Throwable throwable) throws E {
        throw (E) throwable;
    }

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

    public static class MixinInfo {

        private final String name;
        private final String parent;
        private final Seq<MixinInfo> parentTraits;
        private final Seq<FieldMixin> fields;
        private final Seq<MethodNode> methods;
        private final Seq<String> supers;

        public MixinInfo(String name, String parent, Seq<MixinInfo> parentTraits, Seq<FieldMixin> fields,
                Seq<MethodNode> methods, Seq<String> supers) {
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

        public Seq<MixinInfo> parentTraits() {
            return parentTraits;
        }

        public Seq<FieldMixin> fields() {
            return fields;
        }

        public Seq<MethodNode> methods() {
            return methods;
        }

        public Seq<String> supers() {
            return supers;
        }

        public Seq<MixinInfo> linearise() {
            return MixinClassGenerator.linearise(this);
        }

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

    public abstract static class ClassInfo {

        // javac reads IterableLike.view() as returning Object from its Scala generic signature, which does not link.
        private static final MethodHandle VIEW;

        static {
            try {
                VIEW = MethodHandles.publicLookup()
                        .findVirtual(IterableLike.class, "view", MethodType.methodType(IterableView.class));
            } catch (ReflectiveOperationException e) {
                throw new ExceptionInInitializerError(e);
            }
        }

        public abstract String name();

        public abstract Option<ClassInfo> superClass();

        public abstract Iterable<ClassInfo> interfaces();

        public abstract Iterable<MethodInfo> methods();

        @Override
        public String toString() {
            return getClass().getName().replaceAll(".+[\\$\\.]", "") + "(" + name() + ")";
        }

        @SuppressWarnings({ "unchecked", "rawtypes" })
        public IterableView<MethodInfo, Iterable<?>> parentMethods() {
            Iterable<ClassInfo> parents = (Iterable<ClassInfo>) ((TraversableLike) Option.option2Iterable(superClass()))
                    .$plus$plus(interfaces(), scala.collection.Iterable$.MODULE$.canBuildFrom());
            try {
                return ClassInfoLookup.parentMethods((IterableView) VIEW.invoke(parents));
            } catch (Throwable e) {
                return ASMMixinCompiler.<IterableView<MethodInfo, Iterable<?>>, RuntimeException>throwUnchecked(e);
            }
        }

        public Iterable<MethodInfo> allMethods() {
            return ClassInfoLookup.allMethods(this);
        }

        public Option<MethodInfo> findPublicImpl(String name, String desc) {
            return ClassInfoLookup.findPublicImpl(this, name, desc);
        }

        public static ClassInfo obtainInfo(String name) {
            return ClassInfoLookup.obtainInfo(name, new scala.runtime.AbstractFunction1<ClassNode, ClassInfo>() {

                @Override
                public ClassInfo apply(ClassNode node) {
                    return new ClassNodeInfo(node);
                }
            }, new scala.runtime.AbstractFunction1<Class<?>, ClassInfo>() {

                @Override
                public ClassInfo apply(Class<?> type) {
                    return new ReflectionClassInfo(type);
                }
            });
        }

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
                    return ClassInfoLookup.exceptionNames(method);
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
            public Option<ClassInfo> superClass() {
                return Option.apply(ASMMixinCompiler$.MODULE$.getClassInfo(clazz.getSuperclass()));
            }

            @Override
            public Iterable<ClassInfo> interfaces() {
                return ClassInfoLookup.reflectionInterfaces(clazz);
            }

            @Override
            public Iterable<MethodInfo> methods() {
                return ClassInfoLookup
                        .reflectionMethods(clazz, new scala.runtime.AbstractFunction1<Method, MethodInfo>() {

                            @Override
                            public MethodInfo apply(Method method) {
                                return new ReflectionMethodInfo(method);
                            }
                        });
            }
        }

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
                    return ClassInfoLookup.exceptionNames(mnode.exceptions);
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
            public Option<ClassInfo> superClass() {
                return new Some<>(ASMMixinCompiler$.MODULE$.getClassInfo(cnode.superName));
            }

            @Override
            public Iterable<ClassInfo> interfaces() {
                return ClassInfoLookup.nodeInterfaces(cnode);
            }

            @Override
            public Iterable<MethodInfo> methods() {
                return ClassInfoLookup.nodeMethods(
                        JavaConversions.asScalaBuffer(cnode.methods),
                        new scala.runtime.AbstractFunction1<MethodNode, MethodInfo>() {

                            @Override
                            public MethodInfo apply(MethodNode method) {
                                return new MethodNodeInfoSource(method);
                            }
                        });
            }
        }
    }

    public static LaunchClassLoader cl() {
        return ASMMixinCompiler$.MODULE$.cl();
    }

    public static Method m_defineClass() {
        return ASMMixinCompiler$.MODULE$.m_defineClass();
    }

    public static Method m_runTransformers() {
        return ASMMixinCompiler$.MODULE$.m_runTransformers();
    }

    public static Field f_transformerExceptions() {
        return ASMMixinCompiler$.MODULE$.f_transformerExceptions();
    }

    public static Class<?> define(String name, byte[] bytes) {
        return ASMMixinCompiler$.MODULE$.define(name, bytes);
    }

    public static byte[] getBytes(String name) {
        return ASMMixinCompiler$.MODULE$.getBytes(name);
    }

    public static void internalDefine(String name, byte[] bytes) {
        ASMMixinCompiler$.MODULE$.internalDefine(name, bytes);
    }

    public static ClassNode classNode(String name) {
        return ASMMixinCompiler$.MODULE$.classNode(name);
    }

    public static Option<MixinInfo> getMixinInfo(String name) {
        return ASMMixinCompiler$.MODULE$.getMixinInfo(name);
    }

    public static Option<ClassInfo> remClassInfo(String name) {
        return ASMMixinCompiler$.MODULE$.remClassInfo(name);
    }

    public static ClassInfo getClassInfo(String name) {
        return ASMMixinCompiler$.MODULE$.getClassInfo(name);
    }

    public static ClassInfo getClassInfo(ClassNode cnode) {
        return ASMMixinCompiler$.MODULE$.getClassInfo(cnode);
    }

    public static ClassInfo getClassInfo(Class<?> clazz) {
        return ASMMixinCompiler$.MODULE$.getClassInfo(clazz);
    }

    public static void finishBridgeCall(MethodVisitor mv, String mvdesc, int opcode, String owner, String name,
            String desc) {
        ASMMixinCompiler$.MODULE$.finishBridgeCall(mv, mvdesc, opcode, owner, name, desc);
    }

    public static void writeBridge(MethodVisitor mv, String mvdesc, int opcode, String owner, String name,
            String desc) {
        ASMMixinCompiler$.MODULE$.writeBridge(mv, mvdesc, opcode, owner, name, desc);
    }

    public static void writeStaticBridge(MethodNode mv, String mname, MixinInfo t) {
        ASMMixinCompiler$.MODULE$.writeStaticBridge(mv, mname, t);
    }

    public static Class<?> mixinClasses(String name, String superClass, Seq<String> traits) {
        return ASMMixinCompiler$.MODULE$.mixinClasses(name, superClass, traits);
    }

    public static Tuple2<String, String> seperateDesc(String nameDesc) {
        return ASMMixinCompiler$.MODULE$.seperateDesc(nameDesc);
    }

    public static String staticDesc(String owner, String desc) {
        return ASMMixinCompiler$.MODULE$.staticDesc(owner, desc);
    }

    public static Option<MethodInfo> getSuper(MethodInsnNode minsn, StackAnalyser stack) {
        return ASMMixinCompiler$.MODULE$.getSuper(minsn, stack);
    }

    public static void registerJavaTrait(ClassNode cnode) {
        ASMMixinCompiler$.MODULE$.registerJavaTrait(cnode);
    }
}
