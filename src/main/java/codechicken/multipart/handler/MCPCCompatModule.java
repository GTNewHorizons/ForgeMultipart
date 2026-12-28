package codechicken.multipart.handler;

import java.lang.reflect.Method;

import net.minecraft.block.Block;
import net.minecraft.world.World;

/** Optional MCPC placement hook. */
public final class MCPCCompatModule {

    private MCPCCompatModule() {}

    public static void load() {
        try {
            Method canPlacePart = World.class
                    .getDeclaredMethod("canPlaceMultipart", Block.class, Integer.TYPE, Integer.TYPE, Integer.TYPE);
            MultipartCompatiblity.setPlacementCheck((world, x, y, z) -> {
                try {
                    return (Boolean) canPlacePart.invoke(world, MultipartProxy.block(), x, y, z);
                } catch (ReflectiveOperationException e) {
                    throw new RuntimeException(e);
                }
            });
        } catch (Exception e) {
            MultipartProxy.logger().error("Failed to integrate MCPC placement hooks", e);
        }
    }
}
