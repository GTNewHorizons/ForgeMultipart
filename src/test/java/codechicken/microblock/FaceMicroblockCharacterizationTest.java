package codechicken.microblock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

class FaceMicroblockCharacterizationTest {

    @Test
    void keepsFacePlacementRulesAndGridIdentity() {
        PlacementProperties placement = FacePlacement.INSTANCE;
        assertSame(FacePlacementGrid.INSTANCE, placement.placementGrid());
        assertNull(placement.customPlacement(null));

        for (int slot = 0; slot < 6; slot++) {
            for (int side = 0; side < 6; side++) {
                boolean sneaking = slot == (side ^ 1);
                assertEquals(slot ^ 1, placement.opposite(slot, side));
                assertEquals(sneaking, placement.sneakOpposite(slot, side));
                assertEquals(sneaking, placement.expand(slot, side));
            }
        }
    }
}
