package codechicken.multipart.handler;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.play.INetHandlerPlayServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import codechicken.lib.data.MCDataOutputWrapper;
import codechicken.lib.packet.PacketCustom;
import codechicken.lib.packet.PacketCustom.IHandshakeHandler;
import codechicken.lib.packet.PacketCustom.IServerPacketHandler;
import codechicken.lib.vec.BlockCoord;
import codechicken.multipart.ControlKeyModifer;
import codechicken.multipart.MultiPartRegistry;
import codechicken.multipart.PacketScheduler;
import codechicken.multipart.TileMultipart;

public final class MultipartSPH implements IServerPacketHandler, IHandshakeHandler {

    /** Network channel shared with {@link MultipartCPH}. */
    public static final String CHANNEL = "ForgeMultipart";
    public static final MultipartSPH INSTANCE = new MultipartSPH();

    private static final Map<World, Map<BlockCoord, MCByteStream>> updateMap = new HashMap<>();
    /** Chunks each player (by entity ID) is watching and has been sent descriptions for. */
    private static final Map<Integer, Set<ChunkCoordIntPair>> chunkWatchers = new HashMap<>();
    /** Chunks each player started watching since the last tick end. */
    private static final Map<Integer, List<ChunkCoordIntPair>> newWatchers = new HashMap<>();

    private MultipartSPH() {}

    public static class MCByteStream extends MCDataOutputWrapper {

        private final ByteArrayOutputStream bout;

        public MCByteStream(ByteArrayOutputStream bout) {
            super(new DataOutputStream(bout));
            this.bout = bout;
        }

        public byte[] getBytes() {
            return bout.toByteArray();
        }
    }

    @Override
    public void handlePacket(PacketCustom packet, EntityPlayerMP sender, INetHandlerPlayServer netHandler) {
        int type = packet.getType();
        if (type != 1) {
            throw new IllegalArgumentException("Unknown packet type: " + type);
        }
        ControlKeyModifer.map().put(sender, packet.readBoolean());
    }

    @Override
    public void handshakeRecieved(NetHandlerPlayServer netHandler) {
        PacketCustom packet = new PacketCustom(CHANNEL, 1);
        MultiPartRegistry.writeIDMap(packet);
        netHandler.sendPacket(packet.toPacket());
    }

    public static void onWorldUnload(World world) {
        if (!world.isRemote) {
            updateMap.remove(world);
        }
    }

    public static MCByteStream getTileStream(World world, BlockCoord position) {
        Map<BlockCoord, MCByteStream> worldUpdates = updateMap.get(world);
        if (worldUpdates == null) {
            if (world.isRemote) {
                throw new IllegalArgumentException("Cannot use MultipartSPH on a client world");
            }
            worldUpdates = new HashMap<>();
            updateMap.put(world, worldUpdates);
        }

        MCByteStream stream = worldUpdates.get(position);
        if (stream == null) {
            stream = new MCByteStream(new ByteArrayOutputStream());
            stream.writeCoord(position);
            worldUpdates.put(position, stream);
        }
        return stream;
    }

    /** Sends this tick's part updates, then the full descriptions of newly watched chunks. */
    public static void onTickEnd(List<EntityPlayerMP> players) {
        PacketScheduler.sendScheduled();

        for (EntityPlayerMP player : players) {
            sendUpdates(player);
        }
        for (Map<BlockCoord, MCByteStream> worldUpdates : updateMap.values()) {
            worldUpdates.clear();
        }

        for (EntityPlayerMP player : players) {
            sendNewChunks(player);
        }
        newWatchers.clear();
    }

    private static void sendUpdates(EntityPlayerMP player) {
        Set<ChunkCoordIntPair> chunks = chunkWatchers.get(player.getEntityId());
        Map<BlockCoord, MCByteStream> updates = updateMap.get(player.worldObj);
        if (chunks == null || updates == null || updates.isEmpty()) {
            return;
        }

        PacketCustom packet = new PacketCustom(CHANNEL, 3).compress();
        boolean send = false;
        for (Map.Entry<BlockCoord, MCByteStream> update : updates.entrySet()) {
            BlockCoord position = update.getKey();
            if (chunks.contains(new ChunkCoordIntPair(position.x >> 4, position.z >> 4))) {
                send = true;
                packet.writeByteArray(update.getValue().getBytes());
                packet.writeByte(255);
            }
        }
        if (send) {
            packet.writeInt(Integer.MAX_VALUE);
            packet.sendToPlayer(player);
        }
    }

    @SuppressWarnings("unchecked")
    private static void sendNewChunks(EntityPlayerMP player) {
        List<ChunkCoordIntPair> chunks = newWatchers.get(player.getEntityId());
        if (chunks == null) {
            return;
        }

        for (ChunkCoordIntPair chunkPosition : chunks) {
            Chunk chunk = player.worldObj.getChunkFromChunkCoords(chunkPosition.chunkXPos, chunkPosition.chunkZPos);
            Iterator<TileEntity> tiles = ((Map<Object, TileEntity>) chunk.chunkTileEntityMap).values().iterator();
            PacketCustom packet = getDescPacket(chunk, tiles);
            if (packet != null) {
                packet.sendToPlayer(player);
            }
            chunkWatchers.computeIfAbsent(player.getEntityId(), id -> new HashSet<>()).add(chunkPosition);
        }
    }

    public static void onChunkWatch(EntityPlayer player, ChunkCoordIntPair chunk) {
        newWatchers.computeIfAbsent(player.getEntityId(), id -> new ArrayList<>()).add(chunk);
    }

    public static void onChunkUnWatch(EntityPlayer player, ChunkCoordIntPair chunk) {
        Integer playerId = player.getEntityId();
        List<ChunkCoordIntPair> pending = newWatchers.get(playerId);
        if (pending != null) {
            pending.remove(chunk);
        }

        Set<ChunkCoordIntPair> active = chunkWatchers.get(playerId);
        if (active != null) {
            active.remove(chunk);
            if (active.isEmpty()) {
                chunkWatchers.remove(playerId);
            }
        }
    }

    public static PacketCustom getDescPacket(Chunk chunk, Iterator<TileEntity> tiles) {
        MCByteStream stream = new MCByteStream(new ByteArrayOutputStream());
        int count = 0;
        while (tiles.hasNext()) {
            TileEntity tile = tiles.next();
            if (tile instanceof TileMultipart) {
                stream.writeByte(tile.xCoord & 0xF);
                stream.writeInt(tile.yCoord);
                stream.writeByte(tile.zCoord & 0xF);
                ((TileMultipart) tile).writeDesc(stream);
                count++;
            }
        }
        if (count == 0) {
            return null;
        }
        return new PacketCustom(CHANNEL, 2).compress().writeInt(chunk.xPosition).writeInt(chunk.zPosition)
                .writeShort(count).writeByteArray(stream.getBytes());
    }
}
