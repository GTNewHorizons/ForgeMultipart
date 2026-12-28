package codechicken.microblock;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.BitSet;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

class MicroblockGeneratorCharacterizationTest {

    @Test
    void keepsClearedThreadLocalScratchBitSet() throws Exception {
        BitSet first = MicroblockGenerator.getBitSet();
        assertSame(first, MicroblockGenerator.getBitSet());
        first.set(7);
        assertSame(first, MicroblockGenerator.freshBitSet());
        assertTrue(first.isEmpty());

        AtomicReference<BitSet> otherFirst = new AtomicReference<>();
        AtomicReference<BitSet> otherFresh = new AtomicReference<>();
        Thread thread = new Thread(() -> {
            BitSet bitSet = MicroblockGenerator.getBitSet();
            bitSet.set(11);
            otherFirst.set(bitSet);
            otherFresh.set(MicroblockGenerator.freshBitSet());
        });
        thread.start();
        thread.join();

        assertSame(otherFirst.get(), otherFresh.get());
        assertTrue(otherFresh.get().isEmpty());
        assertFalse(first == otherFirst.get());
    }
}
