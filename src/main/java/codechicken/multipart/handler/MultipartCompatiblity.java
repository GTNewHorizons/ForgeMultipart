package codechicken.multipart.handler;

import net.minecraft.world.World;

import cpw.mods.fml.common.FMLCommonHandler;

/** Multipart placement compatibility hook. */
public final class MultipartCompatiblity {

    private static PlacementCheck placementCheck = (world, x, y, z) -> true;

    private MultipartCompatiblity() {}

    public static boolean canAddPart(World world, int x, int y, int z) {
        return placementCheck.canAddPart(world, x, y, z);
    }

    public static PlacementCheck placementCheck() {
        return placementCheck;
    }

    public static void setPlacementCheck(PlacementCheck check) {
        placementCheck = check;
    }

    public static void load() {
        if (FMLCommonHandler.instance().getModName().contains("mcpc")) {
            MCPCCompatModule.load();
        }
    }

    @FunctionalInterface
    public interface PlacementCheck {

        boolean canAddPart(World world, int x, int y, int z);
    }
}
