package codechicken.multipart.handler;

import net.minecraft.world.World;

import cpw.mods.fml.common.FMLCommonHandler;

/** Multipart placement compatibility hook. */
public final class MultipartCompatiblity {

    private static PlacementCheck placementCheck = (world, x, y, z) -> true;

    private MultipartCompatiblity() {}

    /** Whether the active check allows a part at these coordinates. */
    public static boolean canAddPart(World world, int x, int y, int z) {
        return placementCheck.canAddPart(world, x, y, z);
    }

    /** The active check. The default allows everything. */
    public static PlacementCheck placementCheck() {
        return placementCheck;
    }

    /** Replaces the active check. To add a condition, wrap the previous {@link #placementCheck()}. */
    public static void setPlacementCheck(PlacementCheck check) {
        placementCheck = check;
    }

    /** Installs the MCPC check when running on such a server. */
    public static void load() {
        if (FMLCommonHandler.instance().getModName().contains("mcpc")) {
            MCPCCompatModule.load();
        }
    }

    /** Decides whether parts may be placed in a block space, on top of FMP's own occlusion tests. */
    @FunctionalInterface
    public interface PlacementCheck {

        /** @return false to reject the placement */
        boolean canAddPart(World world, int x, int y, int z);
    }
}
