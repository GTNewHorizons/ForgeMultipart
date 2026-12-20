package codechicken.multipart.asm;

import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.BitSet;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

class ScratchBitSetCharacterizationTest {

    @Test
    void lazilyAllocatesAndReusesPerOwnerStorage() {
        ScratchBitSet first = new ScratchBitSet();
        ScratchBitSet second = new ScratchBitSet();
        BitSet bits = first.getBitSet();
        bits.set(3);
        assertSame(bits, first.getBitSet());
        assertTrue(first.getBitSet().get(3));
        assertNotSame(bits, second.getBitSet());
        assertSame(bits, first.freshBitSet());
        assertTrue(bits.isEmpty());
    }

    @Test
    void isolatesThreadsWithoutClearingAnotherThreadsBits() throws Exception {
        ScratchBitSet scratch = new ScratchBitSet();
        BitSet mine = scratch.getBitSet();
        mine.set(5);
        AtomicReference<BitSet> theirs = new AtomicReference<>();
        Thread thread = new Thread(() -> theirs.set(scratch.freshBitSet()));
        thread.start();
        thread.join();
        assertNotSame(mine, theirs.get());
        assertTrue(mine.get(5));
    }
}
