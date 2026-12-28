package codechicken.multipart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

import org.junit.jupiter.api.Test;

import codechicken.lib.raytracer.ExtendedMOP;
import codechicken.multipart.examples.PartTraversalExample;

/**
 * Covers the part of TileMultipart that does not need a world: list storage, the traversal guard, and the pure
 * predicates built on top of them. Anything touching worldObj, the registry or packets is exercised by the Forge server
 * suite instead, because it cannot run headless.
 */
class TileMultipartCharacterizationTest {

    private static final Vec3 ORIGIN = Vec3.createVectorHelper(0, 0, 0);

    @Test
    void aFreshTileHoldsNoPartsAndDoesNotTick() {
        TileMultipart tile = new TileMultipart();

        assertEquals(0, tile.jPartList().size());
        assertTrue(tile.jPartList().isEmpty());
        assertFalse(tile.canUpdate());
        assertNull(tile.partMap(0));
    }

    @Test
    void addingPartsAppendsInOrderAndBindsThem() {
        TileMultipart tile = new TileMultipart();
        CountingPart first = new CountingPart("a");
        CountingPart second = new CountingPart("b");

        tile.addPart_do(first);
        tile.addPart_do(second);

        assertEquals(Arrays.asList(first, second), tile.jPartList());
        assertSame(tile, first.tile());
        assertSame(tile, second.tile());
    }

    @Test
    void thePartListIsReplacedRatherThanMutated() {
        TileMultipart tile = new TileMultipart();
        List<TMultiPart> before = tile.jPartList();

        tile.addPart_do(new CountingPart("a"));

        assertNotSame(before, tile.jPartList(), "Each mutation must publish a new list");
        assertEquals(0, before.size(), "The previously published list must not change under a caller");
        assertEquals(1, tile.jPartList().size());
    }

    @Test
    void jPartListReflectsTheCurrentParts() {
        TileMultipart tile = new TileMultipart();
        CountingPart part = new CountingPart("a");
        tile.addPart_do(part);

        assertEquals(1, tile.jPartList().size());
        assertSame(part, tile.jPartList().get(0));
    }

    @Test
    void jPartListKeepsItsCapturedSequenceWhenTheTilePublishesAnother() {
        TileMultipart tile = new TileMultipart();
        CountingPart first = new CountingPart("first");
        CountingPart second = new CountingPart("second");
        tile.addPart_do(first);
        List<TMultiPart> captured = tile.jPartList();

        tile.addPart_do(second);
        assertEquals(Arrays.asList(first), captured);
        assertEquals(Arrays.asList(first, second), tile.jPartList());
        assertThrows(UnsupportedOperationException.class, () -> captured.add(second));
        tile.clearParts();
        assertEquals(Arrays.asList(first), captured);
        assertTrue(tile.jPartList().isEmpty());
    }

    @Test
    void clearPartsEmptiesTheList() {
        TileMultipart tile = new TileMultipart();
        tile.addPart_do(new CountingPart("a"));

        tile.clearParts();

        assertEquals(0, tile.jPartList().size());
        assertTrue(tile.jPartList().isEmpty());
    }

    @Test
    void forEachPartSkipsPartsWhoseTileHasBeenCleared() {
        TileMultipart tile = new TileMultipart();
        CountingPart kept = new CountingPart("a");
        CountingPart detached = new CountingPart("b");
        tile.addPart_do(kept);
        tile.addPart_do(detached);
        detached.tile_$eq(null);

        tile.onChunkLoad();

        assertEquals(1, kept.chunkLoads);
        assertEquals(0, detached.chunkLoads, "A part with a null tile must be skipped");
    }

    @Test
    void forEachPartDoesNotVisitPartsAddedByItsCallback() {
        TileMultipart tile = new TileMultipart();
        CountingPart first = new CountingPart("first");
        CountingPart second = new CountingPart("second");
        CountingPart added = new CountingPart("added");
        List<String> visited = new ArrayList<>();
        tile.addPart_do(first);
        tile.addPart_do(second);

        tile.forEachPart(part -> {
            visited.add(part.getType());
            if (part == first) {
                tile.addPart_do(added);
            }
        });

        assertEquals(Arrays.asList("first", "second"), visited);
        assertEquals(Arrays.asList(first, second, added), tile.jPartList());
    }

    @Test
    void forEachPartSkipsAPartDetachedByAnEarlierCallback() {
        TileMultipart tile = new TileMultipart();
        CountingPart first = new CountingPart("first");
        CountingPart detached = new CountingPart("detached");
        CountingPart last = new CountingPart("last");
        List<String> visited = new ArrayList<>();
        tile.addPart_do(first);
        tile.addPart_do(detached);
        tile.addPart_do(last);

        tile.forEachPart(part -> {
            visited.add(part.getType());
            if (part == first) {
                tile.setPartList(seq(first, last));
                detached.tile_$eq(null);
            }
        });

        assertEquals(Arrays.asList("first", "last"), visited);
        assertEquals(Arrays.asList(first, last), tile.jPartList());
    }

    @Test
    void replacedTilesDoNotForwardQueuedCallbacksAfterTransfer() {
        for (boolean mutable : new boolean[] { false, true }) {
            TileMultipart oldTile = new TileMultipart();
            CountingPart part = new CountingPart("transferred");
            oldTile.addPart_do(part);
            if (mutable) {
                oldTile.setPartList(new ArrayList<>(oldTile.jPartList()));
            }
            TileMultipart replacement = new TileMultipart();
            replacement.from(oldTile);
            assertSame(replacement, part.tile());

            oldTile.onChunkLoad();
            assertEquals(0, part.chunkLoads);
            replacement.onChunkLoad();
            assertEquals(1, part.chunkLoads);
        }
    }

    @Test
    void forEachPartChecksOwnershipAndStopsAtTheOriginalCallbackFailure() {
        TileMultipart tile = new TileMultipart();
        CountingPart detached = new CountingPart("detached");
        CountingPart rebound = new CountingPart("rebound");
        CountingPart last = new CountingPart("last");
        tile.addPart_do(detached);
        tile.addPart_do(rebound);
        tile.addPart_do(last);
        detached.bind(null);
        rebound.bind(new TileMultipart());
        List<String> visited = new ArrayList<>();
        IllegalStateException failure = new IllegalStateException("callback failed");

        assertSame(failure, assertThrows(IllegalStateException.class, () -> tile.forEachPart(part -> {
            visited.add(part.getType());
            throw failure;
        })));
        assertEquals(Arrays.asList("last"), visited);
    }

    @Test
    void javaTraversalKeepsCallbackMutationSemantics() {
        TileMultipart tile = new TileMultipart();
        CountingPart first = new CountingPart("first");
        CountingPart removed = new CountingPart("removed");
        CountingPart rebound = new CountingPart("rebound");
        CountingPart added = new CountingPart("added");
        tile.setPartList(seq(first, removed, rebound));
        tile.loadFrom(new TileMultipart());
        List<String> visited = new ArrayList<>();
        List<String> nested = new ArrayList<>();

        tile.forEachPart(part -> {
            visited.add(part.getType());
            if (part == first) {
                tile.setPartList(seq(first, rebound, added));
                removed.bind(null);
                rebound.bind(new TileMultipart());
                added.bind(tile);
                tile.forEachPart(p -> nested.add(p.getType()));
            }
        });

        assertEquals(Arrays.asList("first"), visited);
        assertEquals(Arrays.asList("first", "added"), nested);
    }

    @Test
    void javaTraversalRetainsMutableSequenceAndCallbackFailureBehavior() {
        TileMultipart tile = new TileMultipart();
        tile.forEachPart(null);
        CountingPart detached = new CountingPart("detached");
        tile.setPartList(seq(detached));
        tile.forEachPart(null);
        detached.bind(tile);
        assertThrows(NullPointerException.class, () -> tile.forEachPart(null));

        CountingPart last = new CountingPart("last");
        last.bind(tile);
        tile.setPartList(new ArrayList<>(Arrays.asList(detached, last)));
        List<TMultiPart> visited = new ArrayList<>();
        tile.forEachPart(visited::add);
        assertEquals(Arrays.asList(detached, last), visited);
        visited.clear();
        IllegalStateException failure = new IllegalStateException("callback failed");
        assertSame(failure, assertThrows(IllegalStateException.class, () -> tile.forEachPart(part -> {
            visited.add(part);
            throw failure;
        })));
        assertEquals(Arrays.asList(detached), visited);
    }

    @Test
    void javaExamplesDistinguishCollectionAccessFromBoundPartTraversal() {
        TileMultipart tile = new TileMultipart();
        CountingPart first = new CountingPart("first");
        CountingPart detached = new CountingPart("detached");
        tile.addPart_do(first);
        tile.addPart_do(detached);
        detached.bind(null);

        assertEquals(Arrays.asList("first", "detached"), PartTraversalExample.partTypes(tile));
        assertEquals(Arrays.asList("first"), PartTraversalExample.boundPartTypes(tile));
    }

    @Test
    void ticksOnlyOnceATickingPartIsPresent() {
        TileMultipart quiet = new TileMultipart();
        assertFalse(quiet.canUpdate());

        // TMultiPart.doesTick defaults to true, so a part must opt out to leave the tile idle.
        quiet.addPart_do(new StillPart());
        assertFalse(quiet.canUpdate());

        TileMultipart ticking = new TileMultipart();
        ticking.addPart_do(new CountingPart("a"));
        assertTrue(ticking.canUpdate(), "A default part ticks, so it starts the tile ticking");
    }

    @Test
    void lightValueIsTheMaximumAndZeroWhenEmpty() {
        TileMultipart tile = new TileMultipart();
        assertEquals(0, tile.getLightValue());

        tile.addPart_do(new LightPart(4));
        tile.addPart_do(new LightPart(11));
        tile.addPart_do(new LightPart(7));

        assertEquals(11, tile.getLightValue());
    }

    @Test
    void explosionResistanceIsTheMaximumButThrowsWhenEmpty() {
        TileMultipart tile = new TileMultipart();

        assertThrows(UnsupportedOperationException.class, () -> tile.getExplosionResistance(null));

        tile.addPart_do(new ResistancePart(2f));
        tile.addPart_do(new ResistancePart(9f));

        assertEquals(9f, tile.getExplosionResistance(null));
    }

    @Test
    void occlusionTestRequiresAgreementInBothDirections() {
        TileMultipart tile = new TileMultipart();
        TMultiPart accepting = new CountingPart("a");
        RejectingPart rejecting = new RejectingPart();

        assertTrue(tile.occlusionTest(seq(accepting), new CountingPart("b")));
        assertFalse(tile.occlusionTest(seq(rejecting), new CountingPart("b")), "An existing part may refuse");
        assertFalse(tile.occlusionTest(seq(accepting), rejecting), "The incoming part may refuse");
        assertTrue(tile.occlusionTest(seq(), rejecting), "Nothing to conflict with");
    }

    @Test
    void canReplacePartIgnoresTheOutgoingPartAndRejectsDuplicates() {
        TileMultipart tile = new TileMultipart();
        RejectingPart outgoing = new RejectingPart();
        CountingPart other = new CountingPart("b");
        tile.addPart_do(outgoing);
        tile.addPart_do(other);

        // The outgoing part is excluded from the test even though it refuses everything.
        assertTrue(tile.canReplacePart(outgoing, new CountingPart("c")));
        // A part already present, other than the outgoing one, cannot be added again.
        assertFalse(tile.canReplacePart(outgoing, other));
        assertEquals(Arrays.asList(outgoing, other), tile.jPartList(), "A replacement check must not mutate order");
        assertSame(tile, outgoing.tile());
        assertSame(tile, other.tile());
    }

    @Test
    void solidityAndTorchPlacementFallBackToTheParts() {
        TileMultipart tile = new TileMultipart();

        // partMap is null on a bare tile, so nothing is solid and no torch may be placed.
        assertFalse(tile.isSolid(1));
        assertFalse(tile.canPlaceTorchOnTop());

        tile.addPart_do(new TorchSupportingPart());
        assertTrue(tile.canPlaceTorchOnTop());
    }

    @Test
    void rayTraceAllTagsEachHitWithItsPartListIndex() {
        TileMultipart tile = new TileMultipart();
        tile.addPart_do(new RayTracingPart("far", 9d));
        tile.addPart_do(new RayTracingPart("missing", null));
        tile.addPart_do(new RayTracingPart("near", 1d));

        List<ExtendedMOP> hits = hits(tile);

        // Sorted nearest first, but the part that missed still consumed its index.
        assertEquals(Arrays.asList(2, 0), Arrays.asList(index(hits.get(0)), index(hits.get(1))));
    }

    @Test
    void rayTraceAllIndicesStillSelectTheProducingPart() {
        TileMultipart tile = new TileMultipart();
        tile.addPart_do(new RayTracingPart("far", 9d));
        tile.addPart_do(new RayTracingPart("missing", null));
        tile.addPart_do(new RayTracingPart("near", 1d));

        // The round trip every click, activate, harvest and pick block depends on.
        for (ExtendedMOP hit : hits(tile)) {
            TMultiPart part = tile.jPartList().get(index(hit));
            assertSame(hit, ((RayTracingPart) part).produced);
        }
    }

    @Test
    void rayTraceAllNestsThePartsOwnDataUnderTheIndex() {
        TileMultipart tile = new TileMultipart();
        RayTracingPart part = new RayTracingPart("only", 1d);
        part.data = "subhit";
        tile.addPart_do(part);

        ExtendedMOP hit = hits(tile).get(0);

        assertEquals("subhit", ((PartHitData) hit.data).data);
        assertEquals(-1, hit.subHit, "data is assigned directly, so subHit keeps its default");
    }

    @Test
    void rayTraceAllIsEmptyWhenNothingIsHit() {
        TileMultipart tile = new TileMultipart();
        assertTrue(hits(tile).isEmpty());

        tile.addPart_do(new RayTracingPart("missing", null));
        assertTrue(hits(tile).isEmpty());
    }

    @Test
    void collisionRayTraceReturnsTheNearestHitOrNull() {
        TileMultipart tile = new TileMultipart();
        assertNull(tile.collisionRayTrace(ORIGIN, ORIGIN));

        tile.addPart_do(new RayTracingPart("far", 9d));
        RayTracingPart near = new RayTracingPart("near", 1d);
        tile.addPart_do(near);

        ExtendedMOP nearest = tile.collisionRayTrace(ORIGIN, ORIGIN);

        assertSame(near.produced, nearest);
    }

    @Test
    void harvestPartSelectsByPartListIndex() {
        TileMultipart tile = new TileMultipart();
        RayTracingPart first = new RayTracingPart("first", null);
        RayTracingPart second = new RayTracingPart("second", null);
        tile.addPart_do(first);
        tile.addPart_do(second);

        tile.harvestPart(1, null, null);

        assertEquals(0, first.harvests);
        assertEquals(1, second.harvests);
        assertThrows(IndexOutOfBoundsException.class, () -> tile.harvestPart(2, null, null));
    }

    private static List<ExtendedMOP> hits(TileMultipart tile) {
        List<ExtendedMOP> list = new ArrayList<>();
        for (ExtendedMOP hit : tile.rayTraceAll(ORIGIN, ORIGIN)) {
            list.add(hit);
        }
        return list;
    }

    private static int index(ExtendedMOP hit) {
        return BlockMultipart.hitPartIndex(hit);
    }

    private static List<TMultiPart> seq(TMultiPart... parts) {
        return Arrays.asList(parts);
    }

    private static class CountingPart extends TMultiPart {

        private final String type;
        private int chunkLoads;

        private CountingPart(String type) {
            this.type = type;
        }

        @Override
        public String getType() {
            return type;
        }

        @Override
        public void onChunkLoad() {
            chunkLoads++;
        }
    }

    private static final class StillPart extends CountingPart {

        private StillPart() {
            super("still");
        }

        @Override
        public boolean doesTick() {
            return false;
        }
    }

    private static final class LightPart extends CountingPart {

        private final int light;

        private LightPart(int light) {
            super("light");
            this.light = light;
        }

        @Override
        public int getLightValue() {
            return light;
        }
    }

    private static final class ResistancePart extends CountingPart {

        private final float resistance;

        private ResistancePart(float resistance) {
            super("resistance");
            this.resistance = resistance;
        }

        @Override
        public float explosionResistance(Entity entity) {
            return resistance;
        }
    }

    private static final class RejectingPart extends CountingPart {

        private RejectingPart() {
            super("rejecting");
        }

        @Override
        public boolean occlusionTest(TMultiPart npart) {
            return false;
        }
    }

    private static final class TorchSupportingPart extends CountingPart {

        private TorchSupportingPart() {
            super("torchsupport");
        }

        @Override
        public boolean canPlaceTorchOnTop() {
            return true;
        }
    }

    /** Returns a canned hit so raytrace bookkeeping can be checked without a world. */
    private static final class RayTracingPart extends CountingPart {

        private final Double dist;
        private Object data;
        private ExtendedMOP produced;
        private int harvests;

        private RayTracingPart(String type, Double dist) {
            super(type);
            this.dist = dist;
        }

        @Override
        public ExtendedMOP collisionRayTrace(Vec3 start, Vec3 end) {
            if (dist == null) {
                return null;
            }
            produced = new ExtendedMOP(0, 0, 0, 0, ORIGIN, data);
            produced.dist = dist;
            return produced;
        }

        @Override
        public void harvest(MovingObjectPosition hit, EntityPlayer player) {
            harvests++;
        }
    }
}
