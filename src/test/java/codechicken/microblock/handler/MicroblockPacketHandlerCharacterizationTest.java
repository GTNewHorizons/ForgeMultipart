package codechicken.microblock.handler;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import codechicken.lib.packet.PacketCustom.IClientPacketHandler;
import codechicken.lib.packet.PacketCustom.IHandshakeHandler;
import codechicken.lib.packet.PacketCustom.IServerPacketHandler;

class MicroblockPacketHandlerCharacterizationTest {

    @Test
    void bothSidesShareTheModidChannel() {
        assertEquals("ForgeMicroblock", MicroblockSPH.CHANNEL);
    }

    @Test
    void handlersImplementTheCodeChickenLibCallbacks() {
        assertArrayEquals(new Class<?>[] { IClientPacketHandler.class }, MicroblockCPH.class.getInterfaces());
        assertArrayEquals(
                new Class<?>[] { IServerPacketHandler.class, IHandshakeHandler.class },
                MicroblockSPH.class.getInterfaces());
    }
}
