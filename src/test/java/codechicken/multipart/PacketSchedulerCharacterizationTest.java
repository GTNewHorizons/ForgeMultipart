package codechicken.multipart;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

import org.junit.jupiter.api.Test;

import codechicken.lib.data.MCDataInput;

/**
 * schedulePacket refuses a client world and everything else here needs a bound tile, so the behavior lives in the Forge
 * server suite. What is worth pinning headless is which callbacks are optional, and that read cannot become a default
 * method.
 */
class PacketSchedulerCharacterizationTest {

    @Test
    void theOptionalCallbacksDoNothingUnlessOverridden() {
        SilentPart part = new SilentPart();

        part.writeScheduled(0xffL, null);
        part.readScheduled(0xffL, null);
    }

    /**
     * TMultiPart declares read, so a superclass method would beat any default the interface tried to supply. A part
     * that does not declare read resolves it to TMultiPart's, which reads a description rather than a mask.
     */
    @Test
    void readMustStayAbstractBecauseTMultiPartDeclaresIt() throws Exception {
        Method onTheInterface = TScheduledPacketPart.class.getDeclaredMethod("read", MCDataInput.class);
        assertTrue(Modifier.isAbstract(onTheInterface.getModifiers()));

        assertSame(
                TMultiPart.class,
                SilentPart.class.getMethod("read", MCDataInput.class).getDeclaringClass(),
                "An implementor that does not declare read falls back to TMultiPart, not to the interface");
    }

    private static final class SilentPart extends TMultiPart implements TScheduledPacketPart {

        @Override
        public String getType() {
            return "test:silent";
        }

        @Override
        public int maskWidth() {
            return 1;
        }
    }
}
