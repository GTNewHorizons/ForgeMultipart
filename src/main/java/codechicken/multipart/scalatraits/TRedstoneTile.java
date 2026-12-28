package codechicken.multipart.scalatraits;

import java.util.List;

import codechicken.lib.vec.Rotation;
import codechicken.multipart.IRedstonePart;
import codechicken.multipart.IRedstoneTile;
import codechicken.multipart.PartMap;
import codechicken.multipart.RedstoneInteractions;
import codechicken.multipart.TEdgePart;
import codechicken.multipart.TFacePart;
import codechicken.multipart.TMultiPart;
import codechicken.multipart.TileMultipart;

/**
 * Mixin implementation for multipart redstone queries. Indexed list walks avoid iterator allocations on these hot
 * paths.
 *
 * <p>
 * Raw compiler input: Forge transforms this class into a runtime interface. Consumer Java calls must use the stable
 * {@link IRedstoneTile} / {@link TileMultipart} contracts, not method invocations compiled against this raw class.
 */
public class TRedstoneTile extends TileMultipart implements IRedstoneTile {

    @Override
    public int strongPowerLevel(int side) {
        int max = 0;
        List<TMultiPart> parts = TRedstoneTileAccess.partList(this);
        for (int i = 0; i < parts.size(); i++) {
            TMultiPart part = parts.get(i);
            if (part instanceof IRedstonePart) max = Math.max(max, ((IRedstonePart) part).strongPowerLevel(side));
        }
        return max;
    }

    @Override
    public int openConnections(int side) {
        int mask = 0x10;
        for (int rotation = 0; rotation < 4; rotation++) {
            int edge = PartMap.edgeBetween(side, Rotation.rotateSide(side & 6, rotation));
            if (redstoneConductionE(edge)) {
                mask |= 1 << rotation;
            }
        }
        return mask & redstoneConductionF(side);
    }

    public int redstoneConductionF(int slot) {
        TMultiPart part = TRedstoneTileAccess.partMap(this, slot);
        return part == null ? 0x1F : ((TFacePart) part).redstoneConductionMap();
    }

    public boolean redstoneConductionE(int slot) {
        TMultiPart part = TRedstoneTileAccess.partMap(this, slot);
        return part == null || ((TEdgePart) part).conductsRedstone();
    }

    @Override
    public int weakPowerLevel(int side) {
        return weakPowerLevel(side, TRedstoneTileAccess.otherConnectionMask(this, side, true));
    }

    @Override
    public boolean canConnectRedstone(int side) {
        int multipartSide = RedstoneInteractions.vanillaToSide(side);
        return (getConnectionMask(multipartSide) & TRedstoneTileAccess.otherConnectionMask(this, multipartSide, false))
                > 0;
    }

    @Override
    public int getConnectionMask(int side) {
        int openMask = openConnections(side);
        int result = 0;
        List<TMultiPart> parts = TRedstoneTileAccess.partList(this);
        for (int i = 0; i < parts.size(); i++)
            result |= RedstoneInteractions.connectionMask(parts.get(i), side) & openMask;
        return result;
    }

    @Override
    public int weakPowerLevel(int side, int mask) {
        int connectedMask = openConnections(side) & mask;
        int max = 0;
        List<TMultiPart> parts = TRedstoneTileAccess.partList(this);
        for (int i = 0; i < parts.size(); i++) {
            TMultiPart part = parts.get(i);
            if ((RedstoneInteractions.connectionMask(part, side) & connectedMask) > 0)
                max = Math.max(max, ((IRedstonePart) part).weakPowerLevel(side));
        }
        return max;
    }
}

/** Keeps inherited Minecraft field reads outside the generated trait transformer. */
final class TRedstoneTileAccess {

    private TRedstoneTileAccess() {}

    static List<TMultiPart> partList(IRedstoneTile redstone) {
        return ((TileMultipart) redstone).jPartList();
    }

    static TMultiPart partMap(IRedstoneTile redstone, int slot) {
        return ((TileMultipart) redstone).partMap(slot);
    }

    static int otherConnectionMask(IRedstoneTile redstone, int side, boolean power) {
        TileMultipart tile = (TileMultipart) redstone;
        return RedstoneInteractions
                .otherConnectionMask(tile.getWorldObj(), tile.xCoord, tile.yCoord, tile.zCoord, side, power);
    }
}
