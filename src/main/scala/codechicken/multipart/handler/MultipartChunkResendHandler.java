package codechicken.multipart.handler;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.ChunkCoordIntPair;

import scala.Option;
import scala.collection.mutable.HashMap;
import scala.collection.mutable.Set;

/**
 * Keeps client multiparts synchronized when a watched chunk is replaced by a full chunk packet without firing
 * {@code ChunkWatchEvent.Watch}.
 */
public final class MultipartChunkResendHandler {

    private MultipartChunkResendHandler() {}

    public static void onFullChunkSent(EntityPlayerMP player, int chunkX, int chunkZ) {
        Object playerId = player.getEntityId();
        HashMap<Object, Set<ChunkCoordIntPair>> chunkWatchers = MultipartSPH$.MODULE$
                .codechicken$multipart$handler$MultipartSPH$$chunkWatchers();
        Option<Set<ChunkCoordIntPair>> watchedOption = chunkWatchers.get(playerId);
        if (watchedOption.isEmpty()) {
            return;
        }

        Set<ChunkCoordIntPair> watched = watchedOption.get();
        ChunkCoordIntPair chunkPos = new ChunkCoordIntPair(chunkX, chunkZ);
        if (!watched.remove(chunkPos)) {
            return;
        }
        if (watched.isEmpty()) {
            chunkWatchers.remove(playerId);
        }

        MultipartSPH.onChunkWatch(player, chunkPos);
    }
}
