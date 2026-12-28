package codechicken.multipart;

/** A redstone part that supplies its own side connection masks. */
public interface IMaskedRedstonePart extends IRedstonePart {

    /**
     * The places on side where this part connects. Bits 0 to 3 are the edges of the side, by
     * {@link codechicken.lib.vec.Rotation}, and bit 4 (0x10) is its centre.
     */
    int getConnectionMask(int side);
}
