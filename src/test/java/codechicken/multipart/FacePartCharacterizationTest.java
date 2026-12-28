package codechicken.multipart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FacePartCharacterizationTest {

    @Test
    void defaultsAreSolidOnEverySideAndConductNothing() {
        ForwardingPart part = new ForwardingPart();

        for (int side = 0; side < 6; side++) {
            assertTrue(part.solid(side));
        }
        assertTrue(part.solid(-1));
        assertTrue(part.solid(99));
        assertEquals(0, part.redstoneConductionMap());
    }

    @Test
    void facePartIsASlottedPart() {
        ForwardingPart part = new ForwardingPart();

        assertTrue(part instanceof TSlottedPart);
        assertEquals(0x3f, part.getSlotMask());
    }

    /** Forwards to the interface default explicitly. */
    private static class ForwardingPart extends TMultiPart implements TFacePart {

        @Override
        public String getType() {
            return "test:face";
        }

        @Override
        public int getSlotMask() {
            return 0x3f;
        }

        @Override
        public boolean solid(int side) {
            return TFacePart.super.solid(side);
        }

        @Override
        public int redstoneConductionMap() {
            return TFacePart.super.redstoneConductionMap();
        }
    }

    private static final class OverridingPart extends ForwardingPart {

        @Override
        public boolean solid(int side) {
            return false;
        }

        @Override
        public int redstoneConductionMap() {
            return 0x10;
        }
    }
}
