package codechicken.multipart;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.world.chunk.Chunk;

import org.junit.jupiter.api.Test;

class TickSchedulerMoveRegressionTest {

    @Test
    void movedTileKeepsItsScheduledTickAfterTheSourceChunkUnloads() {
        MappedScheduler world = new MappedScheduler();
        TickScheduler.ChunkTickScheduler source = world.chunk(0, 0);
        world.chunk(1, 0);
        int[] calls = { 0 };
        TileMultipart tile = tile(0);
        TMultiPart part = part(tile, () -> calls[0]++);
        source.scheduleTick(part, 2, false);

        tile.xCoord = 16;
        world.moveTile(tile);
        source.unload();

        tick(world, 4);
        assertEquals(1, calls[0]);
    }

    @Test
    void moveRequestedFromACallbackIsAppliedAfterProcessing() {
        MappedScheduler world = new MappedScheduler();
        TickScheduler.ChunkTickScheduler source = world.chunk(0, 0);
        world.chunk(1, 0);
        int[] calls = { 0 };
        TileMultipart moved = tile(0);
        TMultiPart late = part(moved, () -> calls[0]++);
        TMultiPart mover = part(tile(0), () -> {
            moved.xCoord = 16;
            world.moveTile(moved);
        });
        source.scheduleTick(mover, 0, false);
        source.scheduleTick(late, 2, false);

        tick(world, 1);
        source.unload();
        tick(world, 3);
        assertEquals(1, calls[0]);
    }

    @Test
    void moveSurvivesTheSourceChunkUnloadingInTheSameCallback() {
        assertMoveSurvivesUnload(0);
    }

    @Test
    void moveSurvivesACallbackInAnotherChunkUnloadingTheSource() {
        assertMoveSurvivesUnload(2);
    }

    @Test
    void moveFromACallbackKeepsTheRandomTickDeadline() {
        assertEquals(Arrays.asList("random at 6"), ticksOfAMovedRandomPart(false, false));
        assertEquals(Arrays.asList("random at 6"), ticksOfAMovedRandomPart(true, false));
    }

    @Test
    void aTickScheduledAfterTheMoveReplacesTheRandomOne() {
        assertEquals(Arrays.asList("scheduled at 4"), ticksOfAMovedRandomPart(false, true));
    }

    /** Moves a part with a random tick due at 6 from a callback, queueing a new random tick like onWorldJoin does. */
    private static List<String> ticksOfAMovedRandomPart(boolean unload, boolean schedule) {
        MappedScheduler world = new MappedScheduler();
        TickScheduler.ChunkTickScheduler source = world.chunk(0, 0);
        world.chunk(1, 0);
        TileMultipart moved = tile(0);
        RandomPart part = new RandomPart(world);
        part.bind(moved);
        source.scheduleTick(part(tile(0), () -> {
            moved.xCoord = 16;
            world.moveTile(moved);
            world.scheduleTick(part, 800, true);
            if (schedule) world.scheduleTick(part, 4, false);
            if (unload) source.unload();
        }), 0, false);
        source.scheduleTick(part, 6, true);

        tick(world, 10);
        return part.ticks;
    }

    @Test
    void aMovedPartDoesNotTakeTheTickQueuedByAnEqualPart() {
        MappedScheduler world = new MappedScheduler();
        TickScheduler.ChunkTickScheduler source = world.chunk(0, 0);
        world.chunk(1, 0);
        TileMultipart moved = tile(0);
        EqualPart first = new EqualPart(moved);
        EqualPart second = new EqualPart(tile(16));
        source.scheduleTick(part(tile(0), () -> {
            world.scheduleTick(second, 1, false);
            moved.xCoord = 16;
            world.moveTile(moved);
        }), 0, false);
        source.scheduleTick(first, 6, false);

        tick(world, 10);
        assertEquals(0, first.calls);
        assertEquals(1, second.calls);
    }

    @Test
    void aTickQueuedForAChunkThatUnloadsIsDropped() {
        MappedScheduler world = new MappedScheduler();
        TickScheduler.ChunkTickScheduler source = world.chunk(0, 0);
        TickScheduler.ChunkTickScheduler unloading = world.chunk(1, 0);
        int[] calls = { 0, 0 };
        TMultiPart lost = part(tile(16), () -> calls[0]++);
        TMultiPart kept = part(tile(0), () -> calls[1]++);
        source.scheduleTick(part(tile(0), () -> {
            world.scheduleTick(lost, 1, false);
            world.scheduleTick(kept, 1, false);
            unloading.unload();
            world.remove(1, 0);
        }), 0, false);

        tick(world, 4);
        assertEquals(0, calls[0]);
        assertEquals(1, calls[1]);
    }

    private static void assertMoveSurvivesUnload(int callbackChunk) {
        MappedScheduler world = new MappedScheduler();
        TickScheduler.ChunkTickScheduler source = world.chunk(0, 0);
        world.chunk(1, 0);
        TickScheduler.ChunkTickScheduler caller = callbackChunk == 0 ? source : world.chunk(callbackChunk, 0);
        int[] calls = { 0 };
        int[] stale = { 0 };
        TileMultipart moved = tile(0);
        TMultiPart mover = part(tile(callbackChunk * 16), () -> {
            moved.xCoord = 16;
            world.moveTile(moved);
            source.unload();
        });
        caller.scheduleTick(mover, 0, false);
        source.scheduleTick(part(moved, () -> calls[0]++), 2, false);
        source.scheduleTick(part(tile(0), () -> stale[0]++), 2, false);

        tick(world, 5);
        assertEquals(1, calls[0]);
        assertEquals(0, stale[0], "The unloaded chunk must not tick again");
    }

    private static void tick(TickScheduler.WorldTickScheduler world, int ticks) {
        for (int i = 0; i < ticks; i++) {
            world.preTick();
            world.postTick();
        }
    }

    private static TileMultipart tile(int x) {
        TileMultipart tile = new TileMultipart();
        tile.xCoord = x;
        return tile;
    }

    private static TMultiPart part(TileMultipart tile, Runnable callback) {
        TMultiPart part = new TMultiPart() {

            @Override
            public String getType() {
                return "test:moved-callback";
            }

            @Override
            public void scheduledTick() {
                callback.run();
            }
        };
        part.bind(tile);
        return part;
    }

    private static final class RandomPart extends TMultiPart implements TRandomUpdateTick {

        private final TickScheduler.WorldTickScheduler world;
        private final List<String> ticks = new ArrayList<>();

        private RandomPart(TickScheduler.WorldTickScheduler world) {
            this.world = world;
        }

        @Override
        public String getType() {
            return "test:moved-random";
        }

        @Override
        public void onWorldJoin() {}

        @Override
        public void randomUpdate() {
            ticks.add("random at " + world.saveTag().getLong("schedTime"));
        }

        @Override
        public void scheduledTick() {
            ticks.add("scheduled at " + world.saveTag().getLong("schedTime"));
        }
    }

    private static final class EqualPart extends TMultiPart {

        private int calls;

        private EqualPart(TileMultipart tile) {
            bind(tile);
        }

        @Override
        public String getType() {
            return "test:moved-equal";
        }

        @Override
        public void scheduledTick() {
            calls++;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof EqualPart;
        }

        @Override
        public int hashCode() {
            return 1;
        }
    }

    private static final class MappedScheduler extends TickScheduler.WorldTickScheduler {

        private final Map<Long, TickScheduler.ChunkTickScheduler> chunks = new HashMap<>();

        MappedScheduler() {
            super(null);
        }

        TickScheduler.ChunkTickScheduler chunk(int x, int z) {
            TickScheduler.ChunkTickScheduler chunk = new TickScheduler.ChunkTickScheduler(new Chunk(null, x, z), this);
            chunks.put(key(x, z), chunk);
            return chunk;
        }

        void remove(int x, int z) {
            chunks.remove(key(x, z));
        }

        @Override
        TickScheduler.ChunkTickScheduler chunkScheduler(int chunkX, int chunkZ) {
            return chunks.get(key(chunkX, chunkZ));
        }

        @Override
        int nextRandomTick() {
            return 800;
        }

        private static long key(int x, int z) {
            return ((long) x << 32) | (z & 0xFFFFFFFFL);
        }
    }
}
