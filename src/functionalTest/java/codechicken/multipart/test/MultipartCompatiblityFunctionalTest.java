package codechicken.multipart.test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Locale;

import net.minecraft.block.Block;
import net.minecraft.world.World;

import org.junit.jupiter.api.Test;

import codechicken.multipart.handler.MCPCCompatModule;
import codechicken.multipart.handler.MultipartCompatiblity;
import cpw.mods.fml.common.FMLCommonHandler;

class MultipartCompatiblityFunctionalTest {

    @Test
    void loadLeavesTheCallbackUntouchedOutsideMcpc() {
        assertFalse(FMLCommonHandler.instance().getModName().toLowerCase(Locale.ROOT).contains("mcpc"));
        MultipartCompatiblity.PlacementCheck original = MultipartCompatiblity.placementCheck();
        MultipartCompatiblity.PlacementCheck replacement = (world, x, y, z) -> false;
        try {
            MultipartCompatiblity.setPlacementCheck(replacement);
            MultipartCompatiblity.load();
            assertSame(replacement, MultipartCompatiblity.placementCheck());
        } finally {
            MultipartCompatiblity.setPlacementCheck(original);
        }
    }

    @Test
    void missingMcpcHookIsLoggedAndLeavesTheCallbackUntouched() {
        assertThrows(
                NoSuchMethodException.class,
                () -> World.class.getDeclaredMethod("canPlaceMultipart", Block.class, int.class, int.class, int.class));
        MultipartCompatiblity.PlacementCheck original = MultipartCompatiblity.placementCheck();
        MultipartCompatiblity.PlacementCheck replacement = (world, x, y, z) -> false;
        try {
            MultipartCompatiblity.setPlacementCheck(replacement);
            // The absent hook is reported at ERROR; that is the behaviour under test.
            ExpectedErrorLog.silence(() -> assertDoesNotThrow(MCPCCompatModule::load));
            assertSame(replacement, MultipartCompatiblity.placementCheck());
        } finally {
            MultipartCompatiblity.setPlacementCheck(original);
        }
    }
}
