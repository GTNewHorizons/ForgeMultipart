package codechicken.multipart;

/** A part with redstone interaction. Its presence selects the generated redstone tile trait. */
public interface IRedstonePart {

    /** Strong (indirect) power, 0 to 15, that this part emits through side. */
    int strongPowerLevel(int side);

    /** Weak (direct) power, 0 to 15, that this part emits through side. */
    int weakPowerLevel(int side);

    /** Whether this part connects to redstone on side. */
    boolean canConnectRedstone(int side);
}
