package codechicken.multipart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.util.Textifier;
import org.objectweb.asm.util.TraceMethodVisitor;

/**
 * FMP's classes only touch the Scala library in the two bridges kept for Extra Utilities 1.2.12. The generated classes
 * are checked by {@code runFunctionalTestServer}.
 */
class ScalaReferenceTest {

    private static final String REGISTRY = "codechicken/microblock/MicroMaterialRegistry";
    private static final String TILE = "codechicken/multipart/TileMultipart";
    /** Only names the annotation it rejects. */
    private static final String REJECTION = "codechicken/multipart/asm/JavaTraitRegistration";

    @Test
    void onlyTheExtraUtilitiesBridgesReferenceScala() throws Exception {
        Path root = Paths.get(TileMultipart.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Set<String> found = new TreeSet<>();
        int scanned = 0;
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".class")).collect(Collectors.toList())) {
                scanned++;
                // Constant pool strings are ASCII here, so a raw search also covers signatures and annotations.
                if (new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1).contains("scala/")) {
                    String name = root.relativize(file).toString().replace('\\', '/');
                    found.add(name.substring(0, name.length() - ".class".length()));
                }
            }
        }
        assertTrue(scanned > 100, "Scanned only " + scanned + " classes under " + root);
        assertEquals(new TreeSet<>(Arrays.asList(REGISTRY, TILE, REJECTION)), found);
    }

    @Test
    void bridgesKeepScalaOutOfOtherMembers() throws IOException {
        assertEquals(Collections.singleton("partList()Lscala/collection/Seq;"), scalaMembers(TILE));
        assertEquals(Collections.singleton("getIdMap()[Lscala/Tuple2;"), scalaMembers(REGISTRY));
    }

    private static Set<String> scalaMembers(String type) throws IOException {
        ClassNode node = new ClassNode();
        try (InputStream in = ScalaReferenceTest.class.getClassLoader().getResourceAsStream(type + ".class")) {
            new ClassReader(in).accept(node, 0);
        }
        Set<String> members = new TreeSet<>();
        for (FieldNode field : node.fields) {
            if ((field.desc + field.signature).contains("scala/")) members.add(field.name);
        }
        for (MethodNode method : node.methods) {
            Textifier text = new Textifier();
            method.accept(new TraceMethodVisitor(text));
            StringWriter code = new StringWriter();
            text.print(new PrintWriter(code, true));
            if ((method.desc + method.signature + code).contains("scala/")) members.add(method.name + method.desc);
        }
        return members;
    }
}
