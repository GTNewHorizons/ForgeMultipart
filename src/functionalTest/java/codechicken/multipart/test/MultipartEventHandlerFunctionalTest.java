package codechicken.multipart.test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.event.world.ChunkWatchEvent;
import net.minecraftforge.event.world.WorldEvent;

import org.junit.jupiter.api.Test;

import codechicken.lib.vec.BlockCoord;
import codechicken.multipart.handler.MultipartEventHandler;
import codechicken.multipart.handler.MultipartSPH;
import codechicken.multipart.handler.MultipartSaveLoad;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.EventBus;
import cpw.mods.fml.common.gameevent.TickEvent;

class MultipartEventHandlerFunctionalTest {

    @Test
    void bothEventBusesShareOneHandler() throws Exception {
        assertSame(MultipartEventHandler.INSTANCE, registeredHandler(FMLCommonHandler.instance().bus()));
        assertSame(MultipartEventHandler.INSTANCE, registeredHandler(MinecraftForge.EVENT_BUS));
    }

    @Test
    @SuppressWarnings("unchecked")
    void chunkLoadAndWorldUnloadMaintainTransientServerState() throws Exception {
        WorldServer world = world();
        World originalLoadingWorld = MultipartSaveLoad.loadingWorld();
        Map<?, ?> updates = state("updateMap");
        try {
            MultipartSaveLoad.setLoadingWorld(null);
            Chunk chunk = new Chunk(world, 75, 75);

            MultipartEventHandler.INSTANCE.tileEntityLoad(new ChunkDataEvent.Load(chunk, new NBTTagCompound()));

            assertSame(world, MultipartSaveLoad.loadingWorld());
            MultipartSPH.getTileStream(world, new BlockCoord(1200, 70, 1200));
            assertTrue(updates.containsKey(world));

            MultipartEventHandler.INSTANCE.worldUnLoad(new WorldEvent.Unload(world));

            assertNull(MultipartSaveLoad.loadingWorld());
            assertFalse(updates.containsKey(world));
        } finally {
            updates.remove(world);
            MultipartSaveLoad.setLoadingWorld(originalLoadingWorld);
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void watchChangesAreAppliedOnlyAtTheEndOfTheServerTick() throws Exception {
        WorldServer world = world();
        FakePlayer player = FakePlayerFactory.getMinecraft(world);
        assertNotNull(player);
        int previousId = player.getEntityId();
        player.setEntityId(-123456789);
        Integer playerId = player.getEntityId();
        ChunkCoordIntPair chunk = new ChunkCoordIntPair(0, 0);
        Map<?, ?> newWatchers = state("newWatchers");
        Map<?, ?> chunkWatchers = state("chunkWatchers");
        List<EntityPlayerMP> players = MinecraftServer.getServer().getConfigurationManager().playerEntityList;

        newWatchers.remove(playerId);
        chunkWatchers.remove(playerId);
        players.add(player);
        try {
            MultipartEventHandler.INSTANCE.chunkWatch(new ChunkWatchEvent.Watch(chunk, player));
            assertTrue(newWatchers.containsKey(playerId));

            MultipartEventHandler.INSTANCE.serverTick(new TickEvent.ServerTickEvent(TickEvent.Phase.START));
            assertTrue(newWatchers.containsKey(playerId));
            assertFalse(chunkWatchers.containsKey(playerId));

            MultipartEventHandler.INSTANCE.serverTick(new TickEvent.ServerTickEvent(TickEvent.Phase.END));
            assertFalse(newWatchers.containsKey(playerId));
            assertTrue(((Set<?>) chunkWatchers.get(playerId)).contains(chunk));

            MultipartEventHandler.INSTANCE.chunkUnWatch(new ChunkWatchEvent.UnWatch(chunk, player));
            assertFalse(chunkWatchers.containsKey(playerId));
        } finally {
            players.remove(player);
            newWatchers.remove(playerId);
            chunkWatchers.remove(playerId);
            player.setEntityId(previousId);
        }
    }

    private static Map<?, ?> state(String name) throws Exception {
        Field field = MultipartSPH.class.getDeclaredField(name);
        field.setAccessible(true);
        return (Map<?, ?>) field.get(null);
    }

    private static Object registeredHandler(EventBus bus) throws Exception {
        Field listenersField = EventBus.class.getDeclaredField("listeners");
        listenersField.setAccessible(true);
        Map<?, ?> listeners = (Map<?, ?>) listenersField.get(bus);
        for (Object target : listeners.keySet()) {
            if (target == MultipartEventHandler.INSTANCE) {
                return target;
            }
        }
        return null;
    }

    private static WorldServer world() {
        WorldServer world = MinecraftServer.getServer().worldServers[0];
        assertNotNull(world);
        assertFalse(world.isRemote);
        return world;
    }
}
