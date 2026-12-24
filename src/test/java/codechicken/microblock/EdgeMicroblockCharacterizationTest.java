package codechicken.microblock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import codechicken.multipart.PartMap;

class EdgeMicroblockCharacterizationTest {

    @Test
    void keepsEdgePlacementRulesAndGridIdentity() {
        PlacementProperties placement = EdgePlacement.INSTANCE;
        assertSame(EdgePlacementGrid.INSTANCE, placement.placementGrid());

        for (int slot = -3; slot < 0; slot++) {
            for (int side = 0; side < 6; side++) {
                assertEquals(slot, placement.opposite(slot, side));
            }
        }
        for (int slot = 15; slot < 27; slot++) {
            for (int side = 0; side < 6; side++) {
                int edge = slot - 15;
                int opposite = 15 + PartMap.packEdgeBits(edge, PartMap.unpackEdgeBits(edge) ^ (1 << (side >> 1)));
                assertEquals(opposite, placement.opposite(slot, side));
                assertTrue(placement.sneakOpposite(slot, side));
                assertTrue(placement.expand(slot, side));
            }
        }
    }
}
