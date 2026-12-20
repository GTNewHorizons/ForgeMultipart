package codechicken.multipart.asm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class ScratchBitSetCharacterizationTest {

    @Test
    void keepsTheInterfaceSurface() {
        assertEquals(Modifier.PUBLIC | Modifier.INTERFACE | Modifier.ABSTRACT, ScratchBitSet.class.getModifiers());
        assertEquals(0, ScratchBitSet.class.getDeclaredFields().length);
        assertEquals(0, ScratchBitSet.class.getInterfaces().length);
        Set<String> methods = new TreeSet<>();
        for (Method method : ScratchBitSet.class.getDeclaredMethods())
            methods.add(method.getName() + Type.getMethodDescriptor(method));
        assertEquals(
                new TreeSet<>(
                        Arrays.asList(
                                "bitSets()Ljava/lang/ThreadLocal;",
                                "getBitSet()Ljava/util/BitSet;",
                                "freshBitSet()Ljava/util/BitSet;")),
                methods);
    }

    @Test
    void lazilyAllocatesAndReusesPerOwnerStorage() {
        Scratch owner = new Scratch();
        Scratch other = new Scratch();
        assertNull(owner.storage.get());
        assertNotSame(owner.storage, other.storage);

        BitSet first = owner.getBitSet();
        assertSame(first, owner.storage.get());
        first.set(4096);
        assertSame(first, owner.getBitSet());
        assertTrue(first.get(4096), "Reading must not clear existing bits");
        assertNotSame(first, other.getBitSet());
        assertSame(first, owner.freshBitSet());
        assertTrue(first.isEmpty());
    }

    @Test
    void isolatesThreadsWithoutClearingAnotherThreadsBits() throws Exception {
        Scratch owner = new Scratch();
        BitSet main = owner.getBitSet();
        main.set(13);
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            Future<BitSet> result = executor.submit(() -> {
                assertNull(owner.storage.get(), "Scratch state is not inherited by another thread");
                BitSet worker = owner.getBitSet();
                assertTrue(worker.isEmpty());
                worker.set(17);
                assertSame(worker, owner.getBitSet());
                assertSame(worker, owner.freshBitSet());
                assertTrue(worker.isEmpty());
                return worker;
            });
            assertNotSame(main, result.get(10, TimeUnit.SECONDS));
            assertSame(main, owner.getBitSet());
            assertEquals(1, main.cardinality());
            assertTrue(main.get(13));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void freshDispatchesThroughTheOwnersGetOverride() {
        BitSet supplied = new BitSet();
        supplied.set(23);
        Scratch owner = new Scratch() {

            @Override
            public BitSet getBitSet() {
                return supplied;
            }
        };
        assertSame(supplied, owner.freshBitSet());
        assertTrue(supplied.isEmpty());
        assertNull(owner.storage.get());
    }

    private static class Scratch implements ScratchBitSet {

        private final ThreadLocal<BitSet> storage = new ThreadLocal<>();

        @Override
        public ThreadLocal<BitSet> bitSets() {
            return storage;
        }
    }
}
