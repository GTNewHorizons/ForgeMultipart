package codechicken.multipart;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.IBlockAccess;

/** Resolves the multipart selected by Minecraft's current hit result. */
public final class RenderPartResolver {

    public static TMultiPart resolve(IBlockAccess world, int x, int y, int z) {
        if (world == null) {
            return null;
        }
        // Make sure the hit is actually this block.
        MovingObjectPosition hit = Minecraft.getMinecraft().objectMouseOver;

        if (hit == null || hit.blockX != x || hit.blockY != y || hit.blockZ != z) {
            return null;
        }

        int index = BlockMultipart.hitPartIndex(hit);
        if (index < 0) {
            return null;
        }

        TileMultipart tile = TileMultipart.class.cast(BlockMultipart.getClientTile(world, x, y, z));
        if (tile == null) {
            return null;
        }

        List<TMultiPart> parts = tile.jPartList();
        if (index >= parts.size()) {
            return null;
        }
        return parts.get(index);
    }
}
