package codechicken.multipart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EdgePartCharacterizationTest {

    @Test
    void edgePartsDoNotConductRedstoneByDefault() {
        assertFalse(new ForwardingPart().conductsRedstone());
    }

    @Test
    void edgePartIsASlottedPart() {
        ForwardingPart part = new ForwardingPart();

        assertTrue(part instanceof TSlottedPart);
        assertEquals(1 << 15, part.getSlotMask());
    }

    /** Forwards to the interface default explicitly. */
    private static class ForwardingPart extends TMultiPart implements TEdgePart {

        @Override
        public String getType() {
            return "test:edge";
        }

        @Override
        public int getSlotMask() {
            return 1 << 15;
        }

        @Override
        public boolean conductsRedstone() {
            return TEdgePart.super.conductsRedstone();
        }
    }

    private static final class ConductingPart extends ForwardingPart {

        @Override
        public boolean conductsRedstone() {
            return true;
        }
    }
}
