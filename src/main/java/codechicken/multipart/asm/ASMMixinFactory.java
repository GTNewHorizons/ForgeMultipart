package codechicken.multipart.asm;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.objectweb.asm.tree.ClassNode;

import codechicken.multipart.asm.ASMMixinCompiler.ClassInfo;
import codechicken.multipart.asm.ASMMixinCompiler.MixinInfo;

/** Compiles and caches one composite class per trait set over a base type. */
public class ASMMixinFactory<T> {

    private final Class<T> baseType;
    private final Class<?>[] paramTypes;
    private final Map<String, Integer> traitMap = new HashMap<>();
    private final List<String> traits = new ArrayList<>();
    private final Map<BitSet, Constructor<? extends T>> classMap = new HashMap<>();
    private int ugenid;

    /**
     * @param baseType   the class every composite extends
     * @param paramTypes parameter types of the base constructor to use
     */
    public ASMMixinFactory(Class<T> baseType, Class<?>... paramTypes) {
        this.baseType = baseType;
        this.paramTypes = paramTypes.clone();
    }

    /** The class every composite extends. */
    public Class<T> baseType() {
        return baseType;
    }

    private String nextName() {
        String name = baseType().getSimpleName() + "_cmp$$" + ugenid;
        ugenid++;
        return name;
    }

    @SuppressWarnings("unchecked")
    private Constructor<? extends T> compile(BitSet traitSet) throws NoSuchMethodException {
        List<String> selected = new ArrayList<>();
        for (int i = traitSet.nextSetBit(0); i >= 0; i = traitSet.nextSetBit(i + 1)) selected.add(traits.get(i));

        Class<? extends T> clazz = (Class<? extends T>) ASMMixinCompiler
                .mixinClasses(nextName(), ASMImplicits.nodeName(baseType().getName()), selected);
        onCompiled(clazz, traitSet);
        return clazz.getDeclaredConstructor(paramTypes);
    }

    /** Called once for each newly compiled composite class. */
    public void onCompiled(Class<? extends T> clazz, BitSet traitSet) {}

    /** Lets a factory add generated members to a Java trait before it is registered. */
    public void autoCompleteJavaTrait(ClassNode cnode) {}

    /**
     * Creates an instance of the composite for this trait set, compiling the class on first use.
     * 
     * @param traitSet trait IDs; copied, so the caller can reuse it
     * @param args     arguments for the base constructor
     */
    public synchronized T construct(BitSet traitSet, Object... args) {
        try {
            Constructor<? extends T> constructor = classMap.get(traitSet);
            if (constructor == null) {
                constructor = compile(traitSet);
                classMap.put((BitSet) traitSet.clone(), constructor);
            }
            return constructor.newInstance(args);
        } catch (ReflectiveOperationException e) {
            return ASMMixinCompiler.<T, RuntimeException>throwUnchecked(e);
        }
    }

    /**
     * The ID of a registered trait, by internal name.
     * 
     * @throws java.util.NoSuchElementException if it is not registered
     */
    public int getId(String s_trait) {
        Integer id = traitMap.get(s_trait);
        if (id == null) throw new java.util.NoSuchElementException("key not found: " + s_trait);
        return id;
    }

    /**
     * Registers a trait by its class. A Java source trait must not be loaded yet, so use {@link #registerTrait(String)}
     * for it.
     */
    public int registerTrait(Class<?> traitClass) {
        return registerTrait(ASMImplicits.nodeName(traitClass.getName()));
    }

    /**
     * Registers a Java source trait, after its unregistered parent traits, and returns its ID. Registering it again
     * returns the same ID. The class must not have been loaded yet.
     * 
     * @param s_trait binary name, with dots or slashes
     * @throws IllegalArgumentException if the base type neither is nor extends the class that the trait extends
     */
    public int registerTrait(String s_trait) {
        String name = ASMImplicits.nodeName(s_trait);
        Integer registered = traitMap.get(name);
        if (registered != null) return registered;

        // A superclass strictly below the base type can only be a parent Java trait. Register it from the raw bytes
        // first: transforming this trait loads its superclass, after which the parent could no longer be rewritten.
        String parent = rawSuperName(name);
        if (parent != null && ASMMixinCompiler.getMixinInfo(parent) == null
                && extendsBase(parent, ASMImplicits.nodeName(baseType().getName()))) {
            registerTrait(parent);
        }

        ClassNode cnode = ASMMixinCompiler.classNode(s_trait);
        if (cnode == null) {
            return ASMMixinCompiler.<Integer, RuntimeException>throwUnchecked(new ClassNotFoundException(s_trait));
        }

        ClassInfo info = ASMMixinCompiler.getClassInfo(cnode);
        String parentName = concreteParent(info).name();
        if (!checkParent(ASMMixinCompiler.getClassInfo(baseType()), parentName)) {
            throw new IllegalArgumentException(
                    ASMImplicits.nodeName(baseType().getName()) + " does not extend parent "
                            + parentName
                            + " of mixin trait "
                            + s_trait);
        }

        autoCompleteJavaTrait(cnode);
        ASMMixinCompiler.registerJavaTrait(cnode);

        int id = traits.size();
        traits.add(cnode.name);
        traitMap.put(cnode.name, id);
        return id;
    }

    /** The first non-trait class above info, skipping registered traits. */
    private static ClassInfo concreteParent(ClassInfo info) {
        MixinInfo mixin = ASMMixinCompiler.getMixinInfo(info.name());
        if (mixin != null) return ASMMixinCompiler.getClassInfo(mixin.parent());
        ClassInfo parent = info.superClass();
        if (parent == null) throw new java.util.NoSuchElementException("None.get");
        if (ASMMixinCompiler.getMixinInfo(parent.name()) != null) return concreteParent(parent);
        return parent;
    }

    private static boolean checkParent(ClassInfo info, String parentName) {
        if (Objects.equals(info.name(), parentName)) return true;
        ClassInfo parent = info.superClass();
        return parent != null && checkParent(parent, parentName);
    }

    /** Whether name is a strict subclass of base, read from untransformed bytes so nothing is loaded. */
    private static boolean extendsBase(String name, String base) {
        String current = name;
        while (current != null && !current.equals(base)) {
            if (current.equals("java/lang/Object")) return false;
            current = rawSuperName(current);
        }
        return current != null && !name.equals(base);
    }

    private static String rawSuperName(String name) {
        try {
            return ClassBytes.rawSuperName(name);
        } catch (java.io.IOException e) {
            return ASMMixinCompiler.<String, RuntimeException>throwUnchecked(e);
        }
    }
}
