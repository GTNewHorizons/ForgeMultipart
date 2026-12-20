package codechicken.multipart.asm;

import java.io.File;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import codechicken.lib.asm.ASMHelper;
import codechicken.lib.asm.ObfMapping;
import codechicken.multipart.handler.MultipartProxy;

public final class DebugPrinter {

    // debug and logger are not final so Forge tests can substitute them through reflection.
    private static boolean debug = MultipartProxy.config().getTag("debug_asm").getBooleanValue(!ObfMapping.obfuscated);
    private static Logger logger = LogManager.getLogger("Multipart ASM");
    private static final File dir = new File("asm/multipart");
    private static int permGenUsed;

    static {
        if (debug) {
            if (!dir.exists()) dir.mkdirs();
            for (File file : dir.listFiles()) file.delete();
        }
    }

    private DebugPrinter() {}

    public static boolean debug() {
        return debug;
    }

    public static Logger logger() {
        return logger;
    }

    public static File dir() {
        return dir;
    }

    public static void dump(String name, byte[] bytes) {
        if (debug) ASMHelper.dump(bytes, new File(dir, name.replace('/', '#') + ".txt"), false, false);
    }

    public static void defined(String name, byte[] bytes) {
        if ((permGenUsed + bytes.length) / 16000 != permGenUsed / 16000) {
            logger.debug((permGenUsed + bytes.length) + " bytes of permGen has been used by ASMMixinCompiler");
        }
        permGenUsed += bytes.length;
    }
}
