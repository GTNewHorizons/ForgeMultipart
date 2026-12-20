package codechicken.multipart.test;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.lang.reflect.Method;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import net.minecraft.launchwrapper.Launch;
import net.minecraft.nbt.NBTTagCompound;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import codechicken.microblock.handler.MicroblockProxy;
import codechicken.multipart.MultiPartRegistry;
import codechicken.multipart.MultipartHelper;
import codechicken.multipart.TMultiPart;
import codechicken.multipart.TileMultipart;
import cpw.mods.fml.relauncher.FMLLaunchHandler;

/**
 * FMP classes are reflected over on dedicated servers, by Forge itself: {@code EventBus.register} calls
 * {@code getMethods()} on every handler (FMP registers {@code MultipartEventHandler$} and
 * {@code MicroblockEventHandler$}) and {@code FMLModContainer} calls {@code getDeclaredMethods()} on every {@code @Mod}
 * class. The JVM resolves the signature types of every member such a call returns, so a member whose signature names a
 * client-only class must carry {@code @SideOnly(Side.CLIENT)}, or the call fails with {@code NoClassDefFoundError} and
 * the server does not start. Classes that cannot load on a server at all (client-only, or extending a client-only
 * class) are skipped.
 * <p>
 * The regression surfaced through WarpDrive's {@code TileMultipart.getDeclaredMethod} (GTNH modpack issue 27893).
 * WarpDrive is not a GTNH modpack mod, so matching its exact lookups is best effort; this test guards the general rule.
 */
class ServerReflectionSafetyFunctionalTest {

    private static final String LOG = "[ServerReflectionSafety] ";
    // Optional mods whose API FMP compat classes name. Any other missing class is a failure.
    private static final List<String> OPTIONAL_APIS = Arrays
            .asList("com/gtnewhorizons/postea/", "com/cardinalstar/cubicchunks/");

    @Test
    void everyServerLoadableClassSurvivesMemberReflection() throws Exception {
        Assumptions.assumeTrue(FMLLaunchHandler.side().isServer());
        ClassLoader loader = TileMultipart.class.getClassLoader();
        TreeSet<String> names = fmpClassNames();
        assertTrue(names.contains(TileMultipart.class.getName()), "FMP classes not found on the launch classpath");

        List<String> failures = new ArrayList<>();
        int checked = 0;
        int skipped = 0;
        for (String name : names) {
            Class<?> type;
            try {
                type = Class.forName(name, false, loader);
            } catch (Throwable t) {
                skipped++;
                System.out.println(LOG + "not loadable on server: " + name + " -> " + describe(t));
                continue;
            }
            checked++;
            probe(loader, type, "getDeclaredFields", failures, type::getDeclaredFields);
            probe(loader, type, "getDeclaredMethods", failures, type::getDeclaredMethods);
            probe(loader, type, "getDeclaredConstructors", failures, type::getDeclaredConstructors);
            // getMethods() also resolves inherited members. Client packet handlers stay safe because CodeChickenCore
            // 1.5.3+, the declared minimum, strips IClientPacketHandler.handlePacket on a server.
            probe(loader, type, "getFields", failures, type::getFields);
            probe(loader, type, "getMethods", failures, type::getMethods);
        }
        System.out.println(LOG + "checked " + checked + " classes, skipped " + skipped);
        assertTrue(checked > 100, "expected the FMP class inventory, checked " + checked);
        assertTrue(failures.isEmpty(), "server-side reflection failures:\n" + String.join("\n", failures));
    }

    /**
     * Tile classes are generated at runtime from the registered traits, so they never appear in the jar scan above.
     * Generate a server tile for every registered part type and reflect over each distinct generated class.
     */
    @Test
    void generatedServerTilesSurviveMemberReflection() throws Exception {
        Assumptions.assumeTrue(FMLLaunchHandler.side().isServer());
        Method backing = MultiPartRegistry.class.getDeclaredMethod("typeMapBacking");
        backing.setAccessible(true);
        Set<String> partTypes = new TreeSet<>(
                ((Map<?, ?>) backing.invoke(null)).keySet().stream().map(String::valueOf).collect(Collectors.toList()));
        assertTrue(partTypes.contains("mc_torch"), "registered part types not found: " + partTypes);

        ClassLoader loader = TileMultipart.class.getClassLoader();
        Set<Class<?>> tileClasses = new LinkedHashSet<>();
        List<String> failures = new ArrayList<>();
        for (String partType : partTypes) {
            try {
                // Null is a legitimate result for factories that only build parts in specific contexts.
                TMultiPart part = MultiPartRegistry.loadPart(partType, new NBTTagCompound());
                if (part != null) {
                    tileClasses.add(MultipartHelper.createTileFromParts(Collections.singletonList(part)).getClass());
                }
            } catch (Throwable t) {
                failures.add("part type " + partType + " -> " + describe(t));
            }
        }
        assertTrue(failures.isEmpty(), "server tile generation failures:\n" + String.join("\n", failures));
        assertTrue(tileClasses.size() > 1, "expected several generated tile classes, got " + tileClasses);

        for (Class<?> type : tileClasses) {
            probe(loader, type, "getDeclaredFields", failures, type::getDeclaredFields);
            probe(loader, type, "getDeclaredMethods", failures, type::getDeclaredMethods);
            probe(loader, type, "getDeclaredConstructors", failures, type::getDeclaredConstructors);
            probe(loader, type, "getFields", failures, type::getFields);
            probe(loader, type, "getMethods", failures, type::getMethods);
        }
        System.out.println(
                LOG + "checked "
                        + tileClasses.size()
                        + " generated tile classes for "
                        + partTypes.size()
                        + " part types");
        assertTrue(failures.isEmpty(), "generated tile reflection failures:\n" + String.join("\n", failures));
    }

    private interface Call {

        Object run() throws Throwable;
    }

    private static void probe(ClassLoader loader, Class<?> type, String call, List<String> failures, Call body) {
        try {
            body.run();
        } catch (NoClassDefFoundError e) {
            String missing = e.getMessage() == null ? "" : e.getMessage().replace('.', '/');
            if (isOptionalApi(missing) && loader.getResource(missing + ".class") == null) {
                // An optional mod's API absent from the classpath, not a side issue. Those compat classes only load
                // when their mod is present.
                System.out.println(LOG + "optional dependency absent: " + type.getName() + "." + call + "() -> " + e);
                return;
            }
            failures.add(type.getName() + "." + call + "() -> " + describe(e));
        } catch (Throwable t) {
            failures.add(type.getName() + "." + call + "() -> " + describe(t));
        }
    }

    private static boolean isOptionalApi(String internalName) {
        for (String prefix : OPTIONAL_APIS) {
            if (internalName.startsWith(prefix)) return true;
        }
        return false;
    }

    private static String describe(Throwable t) {
        Throwable root = t;
        while (root.getCause() != null && root.getCause() != root) root = root.getCause();
        return t + (root == t ? "" : " (root: " + root + ")");
    }

    private static TreeSet<String> fmpClassNames() throws Exception {
        // FMP is a packaged dev jar in the Forge run, but split class directories in an IDE run.
        Set<File> sources = new LinkedHashSet<>();
        for (Class<?> anchor : new Class<?>[] { TileMultipart.class, MicroblockProxy.class }) {
            sources.add(toFile(anchor.getProtectionDomain().getCodeSource().getLocation()));
        }
        for (URL url : Launch.classLoader.getSources()) sources.add(toFile(url));

        TreeSet<String> names = new TreeSet<>();
        for (File source : sources) {
            if (source == null) continue;
            if (source.isDirectory()) {
                Path root = source.toPath();
                try (Stream<Path> files = Files.walk(root)) {
                    files.filter(p -> p.toString().endsWith(".class")).forEach(
                            p -> addName(names, root.relativize(p).toString().replace(File.separatorChar, '/')));
                }
            } else if (source.isFile() && source.getName().endsWith(".jar")) {
                try (JarFile jar = new JarFile(source)) {
                    Enumeration<JarEntry> entries = jar.entries();
                    while (entries.hasMoreElements()) addName(names, entries.nextElement().getName());
                }
            }
        }
        if (!names.contains(TileMultipart.class.getName())) {
            System.out.println(LOG + "scanned sources: " + sources);
        }
        return names;
    }

    private static File toFile(URL url) {
        if (url == null) return null;
        try {
            String text = url.toString();
            if (text.startsWith("jar:")) text = text.substring("jar:".length(), text.indexOf("!/"));
            URI uri = new URI(text);
            return "file".equals(uri.getScheme()) ? new File(uri) : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static void addName(TreeSet<String> names, String entry) {
        if (!entry.endsWith(".class")) return;
        if (!entry.startsWith("codechicken/multipart/") && !entry.startsWith("codechicken/microblock/")) return;
        // Test and example classes are not FMP, and mixin classes must never be loaded directly.
        if (entry.startsWith("codechicken/multipart/test/") || entry.startsWith("codechicken/multipart/mixin/")) return;
        if (entry.contains("/examples/")) return;
        names.add(entry.substring(0, entry.length() - ".class".length()).replace('/', '.'));
    }
}
