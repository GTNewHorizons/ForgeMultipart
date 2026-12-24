package codechicken.multipart.handler;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;

import org.junit.jupiter.api.Test;

import codechicken.lib.packet.PacketCustom.IClientPacketHandler;
import codechicken.lib.packet.PacketCustom.IHandshakeHandler;
import codechicken.lib.packet.PacketCustom.IServerPacketHandler;

class MultipartPacketHandlerCharacterizationTest {

    @Test
    void bothSidesShareTheModidChannel() {
        // The channel name is the network protocol: peers on the Scala builds use the modid too.
        assertEquals("ForgeMultipart", MultipartSPH.CHANNEL);
    }

    @Test
    void handlersImplementTheCodeChickenLibCallbacks() {
        assertArrayEquals(new Class<?>[] { IClientPacketHandler.class }, MultipartCPH.class.getInterfaces());
        assertArrayEquals(
                new Class<?>[] { IServerPacketHandler.class, IHandshakeHandler.class },
                MultipartSPH.class.getInterfaces());
    }

    @Test
    void byteStreamsExposeWhatWasWritten() {
        MultipartSPH.MCByteStream stream = new MultipartSPH.MCByteStream(new ByteArrayOutputStream());
        stream.writeByte(7).writeShort(0x0102);
        assertArrayEquals(new byte[] { 7, 1, 2 }, stream.getBytes());
    }
}
