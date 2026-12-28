package codechicken.multipart;

/** A tile whose redstone connections are split into an edge-and-center mask for each side. */
public interface IRedstoneConnector {

    /**
     * The places on side where this tile connects. Bits 0 to 3 are the edges of the side, by
     * {@link codechicken.lib.vec.Rotation}, and bit 4 (0x10) is its centre.
     */
    int getConnectionMask(int side);

    /** Weak power emitted through side to a neighbour that connects at any place in mask. */
    int weakPowerLevel(int side, int mask);
}
