package codechicken.multipart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Every reference a jar of the target pack makes into ForgeMultipart still links against this build. The fixture is a
 * frozen {@code tools/AbiScan.java} run; see {@code src/test/fixtures/README.md}.
 */
class AbiResolutionTest {

    private static final Path FIXTURE = Paths.get("src/test/fixtures/abi/gtnh-daily-910-consumers.txt");
    private static final Path ABSTRACT_BASELINE = Paths.get("src/test/fixtures/abi/inherited-abstract-methods.txt");
    private static final Path ABSTRACT_OUTPUT = Paths.get("build/abi/inherited-abstract-methods.txt");

    /** Fixture rows deliberately no longer supported, as "section|row" mapped to the reason. */
    private static final Map<String, String> REMOVED = new LinkedHashMap<>();

    private static final Pattern SRG_NAME = Pattern.compile("(func|field)_\\d+_[A-Za-z]+_?");

    /** Fixture section header prefixes and the names used for them here. */
    private static final Map<String, String> SECTION_KEYS = new LinkedHashMap<>();

    static {
        SECTION_KEYS.put("== INHERITED TYPES", "inherited");
        SECTION_KEYS.put("== REFERENCED MEMBERS", "members");
        SECTION_KEYS.put("== OTHER REFERENCED TYPES", "types");
        SECTION_KEYS.put("== STRING CONSTANTS", "strings");
        SECTION_KEYS.put("== IMPLEMENTED INTERFACES", "implemented");
        SECTION_KEYS.put("== INTERFACE METHOD REFERENCES", "interface");
        SECTION_KEYS.put("== STATIC REFERENCES", "static");
    }

    private static final Map<String, Set<String>> SECTIONS = new LinkedHashMap<>();
    private static final Map<String, ClassNode> NODES = new HashMap<>();
    private static final Set<String> MISSING = new HashSet<>();

    @BeforeAll
    static void readFixture() throws IOException {
        String section = null;
        Map<String, Integer> sizes = new HashMap<>();
        for (String line : Files.readAllLines(FIXTURE, StandardCharsets.UTF_8)) {
            if (line.startsWith("== ")) {
                section = sectionKey(line);
                if (section != null) {
                    SECTIONS.put(section, new TreeSet<>());
                    sizes.put(section, Integer.parseInt(line.substring(line.lastIndexOf('(') + 1, line.length() - 1)));
                }
            } else if (section != null && line.startsWith("  ") && !line.startsWith("   ")) {
                SECTIONS.get(section).add(line.trim());
            }
        }
        for (String expected : SECTION_KEYS.values()) {
            assertEquals(sizes.get(expected), rows(expected).size(), "Incomplete fixture section: " + expected);
            assertFalse(rows(expected).isEmpty(), "Empty or missing fixture section: " + expected);
        }
    }

    @Test
    void allowlistNamesFixtureRows() {
        List<String> stale = new ArrayList<>();
        for (String key : REMOVED.keySet()) {
            int split = key.indexOf('|');
            Set<String> rows = SECTIONS.get(key.substring(0, split));
            if (rows == null || !rows.contains(key.substring(split + 1))) stale.add(key);
        }
        assertTrue(stale.isEmpty(), "Allowlisted rows missing from the fixture: " + stale);
    }

    @Test
    void referencedTypesResolve() {
        List<String> failures = new ArrayList<>();
        Set<String> implemented = rows("implemented");
        for (String type : rows("inherited")) {
            if (removed("inherited", type)) continue;
            String problem = checkPublicType(type);
            if (problem == null && implemented.contains(type) && !isInterfaceAtRuntime(type))
                problem = "implemented downstream but no longer an interface";
            if (problem == null && !implemented.contains(type)) {
                if (isInterfaceAtRuntime(type)) problem = "extended downstream but now an interface";
                else if ((node(type).access & Opcodes.ACC_FINAL) != 0) problem = "extended downstream but final";
            }
            if (problem != null) failures.add("inherited " + type + ": " + problem);
        }
        for (String type : rows("types")) {
            if (removed("types", type)) continue;
            String problem = checkPublicType(type);
            if (problem != null) failures.add("type " + type + ": " + problem);
        }
        for (String value : rows("strings")) {
            if (removed("strings", value)) continue;
            if (node(value.replace('.', '/')) == null) failures.add("string " + value + ": class not found");
        }
        assertTrue(failures.isEmpty(), report(failures));
    }

    @Test
    void referencedMembersResolve() {
        List<String> failures = new ArrayList<>();
        Set<String> interfaceRefs = rows("interface");
        for (String row : rows("members")) {
            if (removed("members", row)) continue;
            int space = row.indexOf(' ');
            int dot = row.lastIndexOf('.', space);
            String owner = row.substring(0, dot);
            String name = row.substring(dot + 1, space);
            String desc = row.substring(space + 1);

            boolean isStatic = rows("static").contains(row);
            String problem = checkPublicType(owner);
            if (problem == null) problem = desc.startsWith("(") ? resolveMethod(owner, name, desc, isStatic)
                    : resolveField(owner, name, desc, isStatic);
            if (problem == null && desc.startsWith("(")) {
                boolean itf = isInterfaceAtRuntime(owner);
                if (interfaceRefs.contains(row) && !itf) problem = "called as an interface method, owner is a class";
                if (!interfaceRefs.contains(row) && itf) problem = "called as a class method, owner is an interface";
            }
            if (problem != null) failures.add(row + ": " + problem);
        }
        assertTrue(failures.isEmpty(), report(failures));
    }

    /**
     * A type implemented or extended downstream must not gain a method its implementers have to provide. The current
     * set is written to {@code build/abi} for review; the baseline may only shrink.
     */
    @Test
    void inheritedTypesGainNoAbstractMethods() throws IOException {
        Map<String, SortedSet<String>> current = new TreeMap<>();
        for (String type : rows("inherited")) {
            if (!removed("inherited", type) && node(type) != null) current.put(type, requiredMethods(type));
        }
        List<String> lines = new ArrayList<>();
        for (Map.Entry<String, SortedSet<String>> entry : current.entrySet()) {
            for (String method : entry.getValue()) lines.add(entry.getKey() + " " + method);
        }
        Files.createDirectories(ABSTRACT_OUTPUT.getParent());
        Files.write(ABSTRACT_OUTPUT, (String.join("\n", lines) + "\n").getBytes(StandardCharsets.UTF_8));

        assertTrue(
                Files.exists(ABSTRACT_BASELINE),
                "No baseline: review " + ABSTRACT_OUTPUT + " and copy it to " + ABSTRACT_BASELINE);
        Set<String> baseline = new HashSet<>(Files.readAllLines(ABSTRACT_BASELINE, StandardCharsets.UTF_8));
        List<String> added = new ArrayList<>();
        for (String line : lines) {
            if (!baseline.contains(line)) added.add(line);
        }
        assertTrue(added.isEmpty(), report(added));
    }

    private static String sectionKey(String header) {
        for (Map.Entry<String, String> entry : SECTION_KEYS.entrySet()) {
            if (header.startsWith(entry.getKey())) return entry.getValue();
        }
        return null;
    }

    private static Set<String> rows(String section) {
        Set<String> rows = SECTIONS.get(section);
        return rows == null ? Collections.<String>emptySet() : rows;
    }

    private static boolean removed(String section, String row) {
        return REMOVED.containsKey(section + "|" + row);
    }

    private static String report(List<String> failures) {
        return failures.size() + " pack reference(s) no longer link:\n  " + String.join("\n  ", failures);
    }

    private static String checkPublicType(String type) {
        ClassNode node = node(type);
        if (node == null) return "class not found";
        return (node.access & Opcodes.ACC_PUBLIC) == 0 ? "not public" : null;
    }

    /** Registered Java trait sources compile as classes and become interfaces when FMP loads them. */
    private static boolean isInterfaceAtRuntime(String type) {
        if (type.startsWith("codechicken/multipart/scalatraits/")
                || type.equals("codechicken/multipart/TileMultipartClient"))
            return true;
        ClassNode node = node(type);
        return node != null && (node.access & Opcodes.ACC_INTERFACE) != 0;
    }

    private static String resolveMethod(String owner, String name, String desc, boolean isStatic) {
        ClassNode start = node(owner);
        if (start == null) return "owner not found";
        if (name.equals("<init>")) {
            MethodNode ctor = method(start, name, desc);
            return ctor == null ? "constructor not found" : access(owner, ctor.access, false);
        }
        boolean minecraft = false;
        for (ClassNode node = start; node != null; node = node.superName == null ? null : node(node.superName)) {
            minecraft |= node.name.startsWith("net/minecraft/");
            MethodNode found = method(node, name, desc);
            if (found != null) return access(owner, found.access, isStatic);
        }
        for (String itf : allInterfaces(start)) {
            minecraft |= itf.startsWith("net/minecraft/");
            ClassNode node = node(itf);
            MethodNode found = node == null ? null : method(node, name, desc);
            if (found != null) return access(owner, found.access, isStatic);
        }
        if (minecraft && SRG_NAME.matcher(name).matches()) return null;
        return "method not found";
    }

    private static String resolveField(String owner, String name, String desc, boolean isStatic) {
        ClassNode start = node(owner);
        if (start == null) return "owner not found";
        boolean minecraft = false;
        for (ClassNode node = start; node != null; node = node.superName == null ? null : node(node.superName)) {
            minecraft |= node.name.startsWith("net/minecraft/");
            for (FieldNode field : node.fields) {
                if (field.name.equals(name) && field.desc.equals(desc)) return access(owner, field.access, isStatic);
            }
            for (String itf : node.interfaces) {
                ClassNode itfNode = node(itf);
                if (itfNode == null) continue;
                for (FieldNode field : itfNode.fields) {
                    if (field.name.equals(name) && field.desc.equals(desc))
                        return access(owner, field.access, isStatic);
                }
            }
        }
        if (minecraft && SRG_NAME.matcher(name).matches()) return null;
        return "field not found";
    }

    /** Protected members are only reachable from downstream subclasses, so their owner must be inherited. */
    private static String access(String owner, int access, boolean isStatic) {
        if (((access & Opcodes.ACC_STATIC) != 0) != isStatic) return isStatic ? "no longer static" : "now static";
        if ((access & Opcodes.ACC_PUBLIC) != 0) return null;
        if ((access & Opcodes.ACC_PROTECTED) != 0) return rows("inherited").contains(owner) ? null : "now protected";
        return "no longer accessible";
    }

    private static MethodNode method(ClassNode node, String name, String desc) {
        for (MethodNode method : node.methods) {
            if (method.name.equals(name) && method.desc.equals(desc)) return method;
        }
        return null;
    }

    /** Abstract instance methods in the hierarchy without a concrete or default implementation. */
    private static SortedSet<String> requiredMethods(String type) {
        Set<String> implemented = new HashSet<>();
        SortedSet<String> declared = new TreeSet<>();
        List<String> types = new ArrayList<>();
        for (ClassNode node = node(type); node != null; node = node.superName == null ? null : node(node.superName)) {
            types.add(node.name);
        }
        types.addAll(allInterfaces(node(type)));
        types.add("java/lang/Object");
        for (String name : types) {
            ClassNode node = node(name);
            if (node == null) continue;
            for (MethodNode method : node.methods) {
                if ((method.access & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE)) != 0) continue;
                if (method.name.startsWith("<")) continue;
                String signature = method.name + method.desc;
                if ((method.access & Opcodes.ACC_ABSTRACT) != 0) declared.add(signature);
                else implemented.add(signature);
            }
        }
        declared.removeAll(implemented);
        return declared;
    }

    private static Set<String> allInterfaces(ClassNode start) {
        Set<String> seen = new TreeSet<>();
        Deque<ClassNode> work = new ArrayDeque<>();
        for (ClassNode node = start; node != null; node = node.superName == null ? null : node(node.superName)) {
            work.add(node);
        }
        while (!work.isEmpty()) {
            for (String itf : work.pop().interfaces) {
                if (!seen.add(itf)) continue;
                ClassNode node = node(itf);
                if (node != null) work.add(node);
            }
        }
        return seen;
    }

    private static ClassNode node(String internalName) {
        ClassNode cached = NODES.get(internalName);
        if (cached != null || MISSING.contains(internalName)) return cached;
        try (InputStream in = AbiResolutionTest.class.getClassLoader().getResourceAsStream(internalName + ".class")) {
            if (in == null) {
                MISSING.add(internalName);
                return null;
            }
            ClassNode node = new ClassNode();
            try {
                new ClassReader(in)
                        .accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            } catch (IllegalArgumentException newerThanAsm) {
                node = reflected(internalName);
            }
            NODES.put(internalName, node);
            return node;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read " + internalName, e);
        }
    }

    /** JDK classes on a newer test JVM are beyond Forge's ASM; their members are read reflectively instead. */
    private static ClassNode reflected(String internalName) {
        Class<?> type;
        try {
            type = Class.forName(internalName.replace('/', '.'), false, AbiResolutionTest.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("Cannot load " + internalName, e);
        }
        ClassNode node = new ClassNode();
        node.name = internalName;
        node.access = type.getModifiers() | (type.isInterface() ? Opcodes.ACC_INTERFACE : 0);
        node.superName = type.getSuperclass() == null ? null : Type.getInternalName(type.getSuperclass());
        for (Class<?> itf : type.getInterfaces()) node.interfaces.add(Type.getInternalName(itf));
        for (java.lang.reflect.Method m : type.getDeclaredMethods())
            node.methods.add(new MethodNode(m.getModifiers(), m.getName(), Type.getMethodDescriptor(m), null, null));
        for (java.lang.reflect.Constructor<?> c : type.getDeclaredConstructors())
            node.methods.add(new MethodNode(c.getModifiers(), "<init>", Type.getConstructorDescriptor(c), null, null));
        for (java.lang.reflect.Field f : type.getDeclaredFields())
            node.fields.add(new FieldNode(f.getModifiers(), f.getName(), Type.getDescriptor(f.getType()), null, null));
        return node;
    }
}
