package codechicken.multipart.asm;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.util.Map;
import java.util.Set;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;

import codechicken.lib.asm.ASMHelper;
import codechicken.lib.asm.ObfMapping;
import cpw.mods.fml.common.asm.transformers.deobf.FMLDeobfuscatingRemapper;

/** Class-byte loading and caching for the mixin compiler. */
final class ClassBytes {

    private ClassBytes() {}

    static Class<?> define(String name, byte[] bytes) throws IllegalAccessException, InvocationTargetException {
        ASMMixinCompiler.internalDefine(name, bytes);
        DebugPrinter.defined(name, bytes);
        try {
            return (Class<?>) ASMMixinCompiler.m_defineClass().invoke(ASMMixinCompiler.cl(), bytes, 0, bytes.length);
        } catch (LinkageError link) {
            // Reflective failures normally remain wrapped; retain the original direct-error guard.
            if (link.getMessage().contains("duplicate")) {
                throw new IllegalStateException(
                        "class with name: " + name
                                + " already loaded. Do not reference your java mixin classes before registering",
                        link);
            }
            throw link;
        }
    }

    static byte[] getBytes(String name) throws IOException, IllegalAccessException, InvocationTargetException {
        String javaName = name.replace('/', '.');
        if (javaName.equals("java.lang.Object")) return null;
        String obfuscatedName = ObfMapping.obfuscated ? FMLDeobfuscatingRemapper.INSTANCE.unmap(name).replace('/', '.')
                : javaName;
        byte[] bytes = ASMMixinCompiler.cl().getClassBytes(obfuscatedName);
        if (bytes != null && useTransformers(javaName)) {
            return (byte[]) ASMMixinCompiler.m_runTransformers()
                    .invoke(ASMMixinCompiler.cl(), javaName, obfuscatedName, bytes);
        }
        return bytes;
    }

    /**
     * Superclass from the untransformed bytes. Forge's EventSubscriptionTransformer loads the superclass of every class
     * it sees, so a parent Java trait must be found and registered before its child's bytes are transformed.
     */
    static String rawSuperName(String name) throws IOException {
        String javaName = name.replace('/', '.');
        String obfuscatedName = ObfMapping.obfuscated ? FMLDeobfuscatingRemapper.INSTANCE.unmap(name).replace('/', '.')
                : javaName;
        byte[] bytes = ASMMixinCompiler.cl().getClassBytes(obfuscatedName);
        return bytes == null ? null : new ClassReader(bytes).getSuperName();
    }

    @SuppressWarnings("unchecked")
    private static boolean useTransformers(String name) throws IllegalAccessException {
        Set<String> exclusions = (Set<String>) ASMMixinCompiler.f_transformerExceptions().get(ASMMixinCompiler.cl());
        for (String prefix : exclusions) if (name.startsWith(prefix)) return false;
        return true;
    }

    static void internalDefine(Map<String, byte[]> cache, String name, byte[] bytes) {
        String normalized = ASMImplicits.nodeName(name);
        cache.put(normalized, bytes);
        ASMMixinCompiler.remClassInfo(normalized);
        DebugPrinter.dump(normalized, bytes);
    }

    static ClassNode classNode(Map<String, byte[]> cache, String name) {
        String normalized = ASMImplicits.nodeName(name);
        byte[] bytes;
        // Missing classes are cached as null too.
        if (cache.containsKey(normalized)) bytes = cache.get(normalized);
        else {
            bytes = ASMMixinCompiler.getBytes(normalized);
            cache.put(normalized, bytes);
        }
        return bytes == null ? null : ASMHelper.createClassNode(bytes, ClassReader.EXPAND_FRAMES);
    }
}
