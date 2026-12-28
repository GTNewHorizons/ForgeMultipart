package codechicken.multipart.asm;

import java.util.BitSet;

/** Per-thread scratch storage used by both generators. */
public final class ScratchBitSet {

    private final ThreadLocal<BitSet> bitSets = new ThreadLocal<>();

    /** This thread's set, allocated on first use; its bits are left as they are. */
    public BitSet getBitSet() {
        BitSet bitset = bitSets.get();
        if (bitset == null) {
            bitset = new BitSet();
            bitSets.set(bitset);
        }
        return bitset;
    }

    /** This thread's set, cleared. */
    public BitSet freshBitSet() {
        BitSet bitset = getBitSet();
        bitset.clear();
        return bitset;
    }
}
