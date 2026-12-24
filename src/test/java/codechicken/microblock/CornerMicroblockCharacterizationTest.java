package codechicken.microblock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CornerMicroblockCharacterizationTest {

    @Test
    void keepsCornerPlacementRulesAndGridIdentity() {
        PlacementProperties placement = CornerPlacement.INSTANCE;
        assertSame(CornerPlacementGrid.INSTANCE, placement.placementGrid());
        assertNull(placement.customPlacement(null));

        for (int slot = 7; slot < 15; slot++) {
            for (int side = 0; side < 6; side++) {
                int opposite = ((slot - 7) ^ (1 << (side >> 1))) + 7;
                assertEquals(opposite, placement.opposite(slot, side));
                assertTrue(placement.sneakOpposite(slot, side));
                assertTrue(placement.expand(slot, side));
            }
        }
    }
}
