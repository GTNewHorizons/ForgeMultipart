package codechicken.multipart.asm;

import java.util.BitSet;

/** Per-owner, per-thread scratch storage used by both generators. */
public interface ScratchBitSet {

    /** The owner's per-thread storage; each owner keeps its own instance. */
    ThreadLocal<BitSet> bitSets();

    default BitSet getBitSet() {
        BitSet bitset = bitSets().get();
        if (bitset == null) {
            bitset = new BitSet();
            bitSets().set(bitset);
        }
        return bitset;
    }

    default BitSet freshBitSet() {
        BitSet bitset = getBitSet();
        bitset.clear();
        return bitset;
    }
}
