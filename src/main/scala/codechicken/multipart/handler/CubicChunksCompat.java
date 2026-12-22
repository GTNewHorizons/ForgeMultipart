package codechicken.multipart.handler;

import net.minecraftforge.common.MinecraftForge;

import com.cardinalstar.cubicchunks.api.event.CubeEvent;
import com.cardinalstar.cubicchunks.util.CubePos;

import codechicken.lib.vec.BlockCoord;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

public final class CubicChunksCompat {

    private static final CubicChunksCompat INSTANCE = new CubicChunksCompat();

    private CubicChunksCompat() {}

    public static void init() {
        MinecraftForge.EVENT_BUS.register(INSTANCE);
        MultipartSPH$.MODULE$.watchCubes();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onTileEntitiesLoad(CubeEvent.DataLoad event) {
        MultipartSaveLoad.loadTiles(event.world, event.cube.cubeTileEntityMap);
    }

    @SubscribeEvent
    public void onCubeWatch(CubeEvent.Watch event) {
        MultipartSPH$.MODULE$.onWatch(event.player, toBlockCoord(event.pos));
    }

    @SubscribeEvent
    public void onCubeUnWatch(CubeEvent.UnWatch event) {
        MultipartSPH$.MODULE$.onUnWatch(event.player, toBlockCoord(event.pos));
    }

    private static BlockCoord toBlockCoord(CubePos cube) {
        return new BlockCoord(cube.getX(), cube.getY(), cube.getZ());
    }
}
