package codechicken.multipart.asm;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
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

    @Test
    void rereadsMutableParentsOnEachQuery() {
        MixinInfo parent = info();
        List<MixinInfo> parents = new ArrayList<>();
        MixinInfo root = new MixinInfo(null, null, parents, null, null, null);
        List<MixinInfo> first = root.linearise();
        assertEntries(first, root);
        parents.add(parent);
        assertEntries(root.linearise(), parent, root);
        assertEntries(first, root);
    }

    @Test
    void usesVirtualParentResultsWithoutFurtherTraversal() {
        List<String> calls = new ArrayList<>();
        MixinInfo marker = info();
        MixinInfo parent = new MixinInfo(null, null, null, null, null, null) {

            @Override
            public List<MixinInfo> linearise() {
                calls.add("parent");
                return Arrays.asList(marker, null, marker);
            }
        };
        MixinInfo root = new MixinInfo(null, null, null, null, null, null) {

            @Override
            public List<MixinInfo> parentTraits() {
                calls.add("parents");
                return Collections.singletonList(parent);
            }
        };
        assertEntries(root.linearise(), marker, null, marker, root);
        assertEquals(Arrays.asList("parents", "parent"), calls);
    }

    @Test
    void stopsAtNullParentsAndThrowingParentResults() {
        assertThrows(NullPointerException.class, () -> new MixinInfo(null, null, null, null, null, null).linearise());
        assertThrows(NullPointerException.class, () -> info((MixinInfo) null).linearise());
        RuntimeException failure = new IllegalStateException("parent");
        MixinInfo bad = new MixinInfo(null, null, null, null, null, null) {

            @Override
            public List<MixinInfo> linearise() {
                throw failure;
            }
        };
        assertSame(failure, assertThrows(RuntimeException.class, () -> info(bad).linearise()));
    }

    private static MixinInfo info(MixinInfo... parents) {
        return new MixinInfo(null, null, Arrays.asList(parents), null, null, null);
    }

    private static void assertEntries(List<MixinInfo> actual, MixinInfo... expected) {
        assertEquals(expected.length, actual.size());
        for (int i = 0; i < expected.length; i++) assertSame(expected[i], actual.get(i));
    }
}
