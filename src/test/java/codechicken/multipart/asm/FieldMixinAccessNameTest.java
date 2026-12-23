package codechicken.multipart.asm;

import static org.junit.jupiter.api.Assertions.*;
import static org.objectweb.asm.Opcodes.*;

import org.junit.jupiter.api.Test;

import codechicken.multipart.asm.ASMMixinCompiler.FieldMixin;

class FieldMixinAccessNameTest {

    @Test
    void onlyThePrivateBitSelectsManglingRegardlessOfOtherFlags() {
        String name = "field";
        for (int bit = 0; bit < Integer.SIZE; bit++) {
            int flags = (1 << bit) & ~ACC_PRIVATE;
            assertSame(name, new FieldMixin(name, null, flags).accessName(null));
            assertEquals("pkg$Owner$$field", new FieldMixin(name, null, flags | ACC_PRIVATE).accessName("pkg/Owner"));
        }
        assertSame(name, new FieldMixin(name, null, ~ACC_PRIVATE).accessName(null));
        assertEquals("pkg$Owner$$field", new FieldMixin(name, null, -1).accessName("pkg/Owner"));
    }

    @Test
    void replacesOnlyOwnerSlashesAndKeepsTheFieldNameLiteral() {
        String[][] owners = { { "", "" }, { "Owner", "Owner" }, { "pkg/Owner", "pkg$Owner" },
                { "/pkg//Owner/", "$pkg$$Owner$" }, { "pkg.Owner$Inner", "pkg.Owner$Inner" },
                { "pkg\\Owner", "pkg\\Owner" }, { "caf\u00e9/Owner", "caf\u00e9$Owner" } };
        for (String name : new String[] { "field", "", "slot/part.$" }) {
            FieldMixin field = new FieldMixin(name, null, ACC_PRIVATE);
            for (String[] owner : owners) assertEquals(owner[1] + "$$" + name, field.accessName(owner[0]));
        }
    }
}
