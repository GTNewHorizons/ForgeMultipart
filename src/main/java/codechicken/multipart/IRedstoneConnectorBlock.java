package codechicken.multipart;

import net.minecraft.world.IBlockAccess;

/** Block counterpart to {@link IRedstoneConnector}. */
public interface IRedstoneConnectorBlock {

    /**
     * The places on side where this block connects. Bits 0 to 3 are the edges of the side, by
     * {@link codechicken.lib.vec.Rotation}, and bit 4 (0x10) is its centre.
     */
    int getConnectionMask(IBlockAccess world, int x, int y, int z, int side);

    /** Weak power emitted through side to a neighbour that connects at any place in mask. */
    int weakPowerLevel(IBlockAccess world, int x, int y, int z, int side, int mask);
}
