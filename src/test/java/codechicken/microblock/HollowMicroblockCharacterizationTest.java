package codechicken.microblock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class HollowMicroblockCharacterizationTest {

    @Test
    void keepsHollowPlacementRules() {
        PlacementProperties placement = HollowPlacement.INSTANCE;
        assertNull(placement.customPlacement(null));

        for (int slot = -3; slot < 27; slot++) {
            for (int side = 0; side < 6; side++) {
                assertEquals(slot ^ 1, placement.opposite(slot, side));
                boolean opposite = slot == (side ^ 1);
                assertEquals(opposite, placement.sneakOpposite(slot, side));
                assertEquals(opposite, placement.expand(slot, side));
            }
        }
    }
}
