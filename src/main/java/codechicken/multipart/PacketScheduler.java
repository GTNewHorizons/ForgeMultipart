package codechicken.multipart;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import codechicken.lib.data.MCDataOutput;

/**
 * Static class for packing update data. When a specific property of a part changes and needs sending to the client, a
 * bit can be set in the mask. This bit can then be checked in the writeScheduled callback. This prevents sending
 * multiple packets if the same property updates more than once per tick.
 */
public final class PacketScheduler {

    private static final Map<TMultiPart, Long> masks = new HashMap<>();
    /** The keys of {@link #masks} in schedule order. */
    private static final List<TMultiPart> order = new ArrayList<>();

    private PacketScheduler() {}

    /** Add bits to the current update mask for part. (binary OR) */
    public static void schedulePacket(TMultiPart part, long mask) {
        if (part.world().isRemote) {
            throw new IllegalArgumentException("Cannot use PacketScheduler on a client world");
        }

        Long current = masks.get(part);
        if (current == null) {
            order.add(part);
        }
        masks.put(part, (current == null ? 0L : current) | mask);
    }

    /** Writes every scheduled part and clears the schedule. Internal, public only for the handler package. */
    public static void sendScheduled() {
        // Callbacks may schedule more: new parts are appended and written in this flush, pending masks still merge.
        for (int i = 0; i < order.size(); i++) {
            TMultiPart part = order.get(i);
            if (part.tile() != null) {
                write(part, masks.get(part));
            }
        }
        masks.clear();
        order.clear();
    }

    private static void write(TMultiPart part, long mask) {
        IScheduledPacketPart ipart = (IScheduledPacketPart) part;
        MCDataOutput w = part.getWriteStream();
        switch (ipart.maskWidth()) {
            case 1:
                w.writeByte((int) mask);
                break;
            case 2:
                w.writeShort((int) mask);
                break;
            case 4:
                w.writeInt((int) mask);
                break;
            case 8:
                w.writeLong(mask);
                break;
            default:
                throw new IllegalArgumentException("Invalid maskWidth: " + ipart.maskWidth());
        }

        ipart.writeScheduled(mask, w);
    }
}
