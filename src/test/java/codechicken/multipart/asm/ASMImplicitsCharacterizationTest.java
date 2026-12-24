package codechicken.multipart.asm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

class ASMImplicitsCharacterizationTest {

    @Test
    void convertsBinaryNamesToInternalNames() {
        assertNull(ASMImplicits.nodeName(null));
        assertEquals("", ASMImplicits.nodeName(""));
        assertEquals("a//b$C", ASMImplicits.nodeName("a..b$C"));
        String internal = "already/internal$Name";
        assertSame(internal, ASMImplicits.nodeName(internal));
        Class<?>[] types = { String.class, String[].class, int.class, int[][].class, void.class };
        for (Class<?> type : types) {
            assertEquals(type.getName().replace('.', '/'), ASMImplicits.nodeName(type.getName()));
        }
    }
}
