package codechicken.multipart.handler;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MultipartCompatiblityCharacterizationTest {

    @Test
    void defaultPlacementCheckAlwaysAllows() {
        assertTrue(MultipartCompatiblity.canAddPart(null, -1, 0, 1));
    }

    @Test
    void placementGoesThroughTheReplaceableCheck() {
        MultipartCompatiblity.PlacementCheck original = MultipartCompatiblity.placementCheck();
        MultipartCompatiblity.PlacementCheck replacement = (world, x, y, z) -> x + y + z == 15;
        try {
            MultipartCompatiblity.setPlacementCheck(replacement);
            assertSame(replacement, MultipartCompatiblity.placementCheck());
            assertTrue(MultipartCompatiblity.canAddPart(null, 4, 5, 6));
            assertFalse(MultipartCompatiblity.canAddPart(null, 4, 5, 7));
        } finally {
            MultipartCompatiblity.setPlacementCheck(original);
        }
    }
}
