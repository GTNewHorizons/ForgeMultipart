package codechicken.multipart.asm;

/** Name helpers for ASM internal names. */
public final class ASMImplicits {

    private ASMImplicits() {}

    /** Converts a binary name to an internal name; null stays null. */
    public static String nodeName(String name) {
        return name == null ? null : name.replace('.', '/');
    }
}
