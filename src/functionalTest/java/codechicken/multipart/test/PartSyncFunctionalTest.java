package codechicken.multipart.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayerFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import codechicken.lib.data.MCDataInput;
import codechicken.lib.data.MCDataOutput;
import codechicken.lib.packet.PacketCustom;
import codechicken.lib.vec.BlockCoord;
import codechicken.multipart.MultiPartRegistry;
import codechicken.multipart.PacketScheduler;
import codechicken.multipart.TMultiPart;
import codechicken.multipart.TScheduledPacketPart;
import codechicken.multipart.TileCache;
import codechicken.multipart.TileMultipart;
import codechicken.multipart.TileMultipartClient;
import codechicken.multipart.handler.MultipartCPH;
import codechicken.multipart.handler.MultipartProxy;
import codechicken.multipart.handler.MultipartSPH;
import codechicken.multipart.minecraft.ButtonPart;
import codechicken.multipart.minecraft.LeverPart;
import codechicken.multipart.minecraft.TorchPart;
import codechicken.multipart.scalatraits.TSlottedTile;
import cpw.mods.fml.common.network.internal.FMLProxyPacket;

/**
 * Server-to-client part sync, end to end: the server tick writes real packets for a watching player, and FMP's own
 * client readers replay them into a second world. Every replay must consume the packet exactly, so a reader and writer
 * that disagree fail here even when the parts happen to match.
 */
class PartSyncFunctionalTest {

    private static final String TEXT_PART = "test:sync_text";
    private static final String MASK_PART = "test:sync_mask";

    /** Negative on one axis, because descriptions only carry the position within the chunk. */
    private static final ChunkCoordIntPair CHUNK = new ChunkCoordIntPair(-20, 37);
    private static final BlockCoord POS = new BlockCoord(-318, 200, 595);
    /** The last column of the same chunk. */
    private static final BlockCoord CORNER = new BlockCoord(-305, 240, 607);
    private static final BlockCoord NEXT_CHUNK = new BlockCoord(-304, 200, 595);
    private static final List<BlockCoord> POSITIONS = Arrays.asList(POS, CORNER, NEXT_CHUNK);

    private static final int DESCRIPTION = 2;
    private static final int UPDATE = 3;

    private WorldServer server;
    /** A second loaded world, flagged remote only while packets are replayed into it. */
    private WorldServer client;
    private EntityPlayerMP player;
    private NetHandlerPlayServer previousHandler;
    private RecordingNetHandler connection;

    static void registerDuringInit() {
        MultiPartRegistry.registerParts(
                (name, isClient) -> name.equals(TEXT_PART) ? new TextPart("") : new MaskPart(1, ""),
                TEXT_PART,
                MASK_PART);
    }

    @BeforeEach
    void connectAPlayer() {
        MinecraftServer minecraft = MinecraftServer.getServer();
        server = minecraft.worldServers[0];
        client = minecraft.worldServers[1];
        assertNotSame(server, client);
        for (BlockCoord pos : POSITIONS) {
            server.getChunkFromBlockCoords(pos.x, pos.z);
            client.getChunkFromBlockCoords(pos.x, pos.z);
        }
        player = FakePlayerFactory.getMinecraft(server);
        previousHandler = player.playerNetServerHandler;
        connection = new RecordingNetHandler(minecraft, player);
        clearWorlds();
    }

    @AfterEach
    void disconnect() {
        MultipartSPH.onChunkUnWatch(player, CHUNK);
        player.playerNetServerHandler = previousHandler;
        clearWorlds();
    }

    @Test
    void aNewlyWatchedChunkIsDescribedInFull() {
        add(POS, new TextPart("first"));
        add(POS, new ButtonPart(3));
        add(CORNER, new TextPart(""));
        add(CORNER, new LeverPart(13));
        add(NEXT_CHUNK, new TextPart("not watched"));

        MultipartSPH.onChunkWatch(player, CHUNK);

        assertEquals(Collections.singletonList(DESCRIPTION), tick());
        assertSynced(POS, 2);
        assertSynced(CORNER, 2);
        assertNull(client.getTileEntity(NEXT_CHUNK.x, NEXT_CHUNK.y, NEXT_CHUNK.z));
        assertEquals(Collections.emptyList(), tick(), "A description is sent once");
    }

    @Test
    void additionsUpdatesAndRemovalsFromOneTickReplayInOrder() {
        watch();
        TextPart first = new TextPart("first");
        TextPart second = new TextPart("second");
        TextPart third = new TextPart("third");
        add(POS, first);
        add(POS, second);
        add(POS, third);
        add(CORNER, new TextPart("another tile in the same packet"));
        first.setText("about to be removed");
        second.setText("");
        TileMultipart.getTile(server, POS).remPart(first);
        // The removal moved the third part to index 1, for the server and for the replay.
        third.setText("a longer text than the one it was added with");

        assertEquals(Collections.singletonList(UPDATE), tick());
        assertSynced(POS, 2);
        assertSynced(CORNER, 1);
        assertEquals("", ((TextPart) clientTile(POS).jPartList().get(0)).text);
        assertEquals(third.text, ((TextPart) clientTile(POS).jPartList().get(1)).text);

        third.setText("next tick");
        assertEquals(Collections.singletonList(UPDATE), tick());
        assertSynced(POS, 2);
        assertEquals(Collections.emptyList(), tick(), "Updates are sent once");
    }

    @Test
    void removingTheLastPartClearsTheClientBlock() {
        watch();
        TextPart only = new TextPart("only");
        add(POS, only);
        tick();
        TMultiPart replica = clientTile(POS).jPartList().get(0);

        TileMultipart.getTile(server, POS).remPart(only);
        assertTrue(server.isAirBlock(POS.x, POS.y, POS.z));
        assertSame(MultipartProxy.block(), client.getBlock(POS.x, POS.y, POS.z));

        assertEquals(Collections.singletonList(UPDATE), tick());
        assertSame(Blocks.air, client.getBlock(POS.x, POS.y, POS.z));
        assertNull(client.getTileEntity(POS.x, POS.y, POS.z));
        assertNull(replica.tile());
    }

    @Test
    void theClientTileGainsAndLosesCapabilitiesWithItsParts() {
        watch();
        server.setBlock(POS.x, POS.y - 1, POS.z, Blocks.stone, 0, 0);
        add(POS, new TextPart("plain"));
        tick();
        assertFalse(clientTile(POS) instanceof TSlottedTile);

        LeverPart lever = new LeverPart(5);
        add(POS, lever);
        tick();
        assertSynced(POS, 2);
        assertTrue(clientTile(POS) instanceof TSlottedTile);
        LeverPart replica = assertInstanceOf(LeverPart.class, clientTile(POS).partMap(0));
        assertFalse(replica.active());

        lever.activate(player, null, null);
        tick();
        assertSynced(POS, 2);
        assertSame(replica, clientTile(POS).partMap(0), "An update reads into the existing part");
        assertTrue(replica.active());

        TileMultipart.getTile(server, POS).remPart(lever);
        tick();
        assertSynced(POS, 1);
        assertFalse(clientTile(POS) instanceof TSlottedTile);
    }

    @Test
    void aConvertedBlockReachesTheClientAsAPart() {
        watch();
        server.setBlock(POS.x, POS.y - 1, POS.z, Blocks.stone, 0, 0);
        server.setBlock(POS.x, POS.y, POS.z, Blocks.torch, 5, 0);
        onClient(() -> client.setBlock(POS.x, POS.y, POS.z, Blocks.torch, 5, 0));

        add(POS, new TextPart("placed on a vanilla torch"));

        assertEquals(Collections.singletonList(UPDATE), tick());
        assertSynced(POS, 2);
        assertInstanceOf(TorchPart.class, clientTile(POS).jPartList().get(0));
    }

    @Test
    void scheduledUpdatesKeepTheirMaskAtEveryWidth() {
        watch();
        int[] widths = { 1, 2, 4, 8 };
        long[] masks = { 0x81L, 0x8001L, 0x40000001L, 0x4000000000000001L };
        List<MaskPart> parts = new ArrayList<>();
        for (int width : widths) {
            MaskPart part = new MaskPart(width, "width " + width);
            parts.add(part);
            add(POS, part);
        }
        tick();
        for (int i = 0; i < widths.length; i++) {
            parts.get(i).text = "changed " + i;
            PacketScheduler.schedulePacket(parts.get(i), 1L);
            PacketScheduler.schedulePacket(parts.get(i), masks[i] & ~1L);
        }

        assertEquals(Collections.singletonList(UPDATE), tick());
        assertSynced(POS, widths.length);
        for (int i = 0; i < widths.length; i++) {
            MaskPart replica = (MaskPart) clientTile(POS).jPartList().get(i);
            assertEquals(Collections.singletonList(masks[i]), replica.received, "width " + widths[i]);
        }
    }

    @Test
    void onlyWatchedChunksAreSent() {
        watch();
        TextPart inside = new TextPart("inside");
        add(NEXT_CHUNK, new TextPart("outside"));
        assertEquals(Collections.emptyList(), tick());

        add(POS, inside);
        add(NEXT_CHUNK, new TextPart("outside again"));
        assertEquals(Collections.singletonList(UPDATE), tick());
        assertSynced(POS, 1);
        assertNull(client.getTileEntity(NEXT_CHUNK.x, NEXT_CHUNK.y, NEXT_CHUNK.z));

        MultipartSPH.onChunkUnWatch(player, CHUNK);
        inside.setText("changed while unwatched");
        assertEquals(Collections.emptyList(), tick());

        // Watching again describes the chunk over the parts the client still has.
        MultipartSPH.onChunkWatch(player, CHUNK);
        assertEquals(Collections.singletonList(DESCRIPTION), tick());
        assertSynced(POS, 1);
    }

    @Test
    void partsAddedInTheTickAChunkIsWatchedArriveOnce() {
        MultipartSPH.onChunkWatch(player, CHUNK);
        add(POS, new TextPart("added before the first description"));

        assertEquals(Collections.singletonList(DESCRIPTION), tick());
        assertSynced(POS, 1);
        assertEquals(Collections.emptyList(), tick());
    }

    /** Watches the still empty chunk, so that later changes go out as updates rather than as a description. */
    private void watch() {
        MultipartSPH.onChunkWatch(player, CHUNK);
        assertEquals(Collections.emptyList(), tick());
    }

    private void add(BlockCoord pos, TMultiPart part) {
        TileMultipart.addPart(server, pos, part);
    }

    /** Ends a server tick and replays what it sent, returning the packet types in order. */
    private List<Integer> tick() {
        connection.sent.clear();
        MultipartSPH.onTickEnd(Collections.singletonList(player));
        List<Integer> types = new ArrayList<>();
        onClient(() -> {
            for (Packet packet : connection.sent) {
                FMLProxyPacket sent = assertInstanceOf(FMLProxyPacket.class, packet);
                assertEquals(MultipartSPH.CHANNEL, sent.channel());
                PacketCustom incoming = new PacketCustom(sent.payload().copy());
                types.add(incoming.getType());
                if (incoming.getType() == DESCRIPTION) MultipartCPH.handleCompressedTileDesc(incoming, client);
                else MultipartCPH.handleCompressedTileData(incoming, client);
                assertEquals(0, incoming.getByteBuf().readableBytes(), "The client must read all that was written");
            }
        });
        return types;
    }

    /** Tests run inside the server-started event, so nothing can tick the borrowed world while it is remote. */
    private void onClient(Runnable action) {
        client.isRemote = true;
        try {
            action.run();
        } finally {
            client.isRemote = false;
        }
    }

    private TileMultipart clientTile(BlockCoord pos) {
        TileMultipart tile = TileMultipart.getTile(client, pos);
        assertNotNull(tile, "No client tile at " + pos);
        return tile;
    }

    private void assertSynced(BlockCoord pos, int parts) {
        TileMultipart original = TileMultipart.getTile(server, pos);
        TileMultipart replica = clientTile(pos);
        assertSame(MultipartProxy.block(), client.getBlock(pos.x, pos.y, pos.z));
        assertTrue(replica instanceof TileMultipartClient);
        assertEquals(parts, original.jPartList().size());
        assertEquals(parts, replica.jPartList().size());
        for (int i = 0; i < parts; i++) {
            TMultiPart expected = original.jPartList().get(i);
            TMultiPart actual = replica.jPartList().get(i);
            assertNotSame(expected, actual);
            assertSame(expected.getClass(), actual.getClass());
            assertSame(replica, actual.tile());
            assertEquals(description(expected), description(actual), "part " + i);
        }
    }

    private static String description(TMultiPart part) {
        MultipartSPH.MCByteStream stream = new MultipartSPH.MCByteStream(new ByteArrayOutputStream());
        part.writeDesc(stream);
        return part.getType() + Arrays.toString(stream.getBytes());
    }

    private void clearWorlds() {
        for (BlockCoord pos : POSITIONS) {
            server.setBlockToAir(pos.x, pos.y, pos.z);
            server.setBlockToAir(pos.x, pos.y - 1, pos.z);
            onClient(() -> client.setBlockToAir(pos.x, pos.y, pos.z));
            TileCache.map().remove(pos);
        }
        // Drops the updates written by the blocks above and by earlier tests.
        MultipartSPH.onTickEnd(Collections.<EntityPlayerMP>emptyList());
    }

    private static final class RecordingNetHandler extends NetHandlerPlayServer {

        private final List<Packet> sent = new ArrayList<>();

        private RecordingNetHandler(MinecraftServer server, EntityPlayerMP player) {
            super(server, new NetworkManager(false), player);
        }

        @Override
        public void sendPacket(Packet packet) {
            sent.add(packet);
        }
    }

    /** Has a variable-length description, so one misplaced byte derails everything read after it. */
    private static final class TextPart extends TMultiPart {

        private String text;

        private TextPart(String text) {
            this.text = text;
        }

        private void setText(String value) {
            text = value;
            sendDescUpdate();
        }

        @Override
        public String getType() {
            return TEXT_PART;
        }

        @Override
        public boolean doesTick() {
            return false;
        }

        @Override
        public void writeDesc(MCDataOutput packet) {
            packet.writeString(text);
        }

        @Override
        public void readDesc(MCDataInput packet) {
            text = packet.readString();
        }
    }

    private static final class MaskPart extends TMultiPart implements TScheduledPacketPart {

        private int width;
        private String text;
        private final List<Long> received = new ArrayList<>();

        private MaskPart(int width, String text) {
            this.width = width;
            this.text = text;
        }

        @Override
        public String getType() {
            return MASK_PART;
        }

        @Override
        public int maskWidth() {
            return width;
        }

        @Override
        public void writeDesc(MCDataOutput packet) {
            packet.writeByte(width);
            packet.writeString(text);
        }

        @Override
        public void readDesc(MCDataInput packet) {
            width = packet.readUByte();
            text = packet.readString();
        }

        @Override
        public void read(MCDataInput packet) {
            TScheduledPacketPart.readMask(this, packet);
        }

        @Override
        public void writeScheduled(long mask, MCDataOutput packet) {
            packet.writeString(text);
        }

        @Override
        public void readScheduled(long mask, MCDataInput packet) {
            received.add(mask);
            text = packet.readString();
        }
    }
}
