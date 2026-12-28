package codechicken.multipart.asm;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import codechicken.multipart.asm.ASMMixinCompiler.MixinInfo;

class MixinInfoLineariseTest {

    @Test
    void preservesDepthFirstParentOrderDuplicatesAndIdentity() {
        MixinInfo base = info();
        MixinInfo left = info(base);
        MixinInfo right = info(base);
        MixinInfo root = info(left, right, left);
        assertEntries(base.linearise(), base);
        assertEntries(root.linearise(), base, left, base, right, base, left, root);
    }

    private static MixinInfo info(MixinInfo... parents) {
        return new MixinInfo(null, null, Arrays.asList(parents), null, null, null);
    }

    private static void assertEntries(List<MixinInfo> actual, MixinInfo... expected) {
        assertEquals(expected.length, actual.size());
        for (int i = 0; i < expected.length; i++) assertSame(expected[i], actual.get(i));
    }
}
