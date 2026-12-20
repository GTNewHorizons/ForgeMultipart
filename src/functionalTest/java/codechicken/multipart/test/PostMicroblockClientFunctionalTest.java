package codechicken.multipart.test;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Vector3;
import codechicken.microblock.FaceMicroClass$;
import codechicken.microblock.MicroMaterialRegistry;
import codechicken.microblock.Microblock;
import codechicken.microblock.MicroblockGenerator;
import codechicken.microblock.PostMicroClass;
import codechicken.microblock.PostMicroClass$;
import codechicken.microblock.PostMicroblockClient;
import codechicken.multipart.TMultiPart;
import codechicken.multipart.TileMultipart;
import scala.collection.mutable.ArrayBuffer;

class PostMicroblockClientFunctionalTest {

    @Test
    void realCoverAndPostBoundsSplitAndResetAcrossAllAxes() {
        int material = MicroMaterialRegistry.materialID("minecraft:stone");
        int[] longAxes = { 1, 2, 0 };
        for (int axis = 0; axis < 3; axis++) {
            PostMicroblockClient part = client(material);
            Microblock micro = (Microblock) part;
            assertNull(part.renderBounds1());
            assertNull(part.renderBounds2());
            micro.setShape(2, axis);
            Microblock crossing = MicroblockGenerator.create(PostMicroClass$.MODULE$, material, false);
            crossing.setShape(4, (axis + 1) % 3);
            Microblock low = MicroblockGenerator.create(FaceMicroClass$.MODULE$, material, false);
            Microblock high = MicroblockGenerator.create(FaceMicroClass$.MODULE$, material, false);
            low.setShape(1, axis * 2);
            high.setShape(1, axis * 2 + 1);
            SlotTile tile = new SlotTile();
            tile.slots[axis * 2] = low;
            tile.slots[axis * 2 + 1] = high;
            ArrayBuffer<TMultiPart> parts = new ArrayBuffer<>();
            parts.$plus$eq(micro);
            parts.$plus$eq(low);
            parts.$plus$eq(high);
            parts.$plus$eq(crossing);
            tile.partList_$eq(parts);
            micro.bind(tile);
            Cuboid6 physical = micro.getBounds().copy();
            part.onAdded();
            assertEquals(0.125, coordinate(part.renderBounds1().min, longAxes[axis]), 1e-12);
            assertEquals(0.25, coordinate(part.renderBounds1().max, longAxes[axis]), 1e-12);
            assertEquals(0.75, coordinate(part.renderBounds2().min, longAxes[axis]), 1e-12);
            // The second segment is copied from physical bounds, after face clipping of only the first segment.
            assertEquals(1, coordinate(part.renderBounds2().max, longAxes[axis]), 1e-12);
            assertBounds(physical, micro.getBounds());
            parts.remove(3);
            part.onPartChanged(crossing);
            assertNull(part.renderBounds2());
            assertEquals(0.125, coordinate(part.renderBounds1().min, longAxes[axis]), 1e-12);
            assertEquals(0.875, coordinate(part.renderBounds1().max, longAxes[axis]), 1e-12);
            tile.slots[axis * 2] = null;
            tile.slots[axis * 2 + 1] = null;
            part.onPartChanged(low);
            assertBounds(physical, part.renderBounds1());
            assertNotSame(micro.getBounds(), part.renderBounds1());
        }
    }

    private static void assertBounds(Cuboid6 expected, Cuboid6 actual) {
        assertArrayEquals(
                new double[] { expected.min.x, expected.min.y, expected.min.z, expected.max.x, expected.max.y,
                        expected.max.z },
                new double[] { actual.min.x, actual.min.y, actual.min.z, actual.max.x, actual.max.y, actual.max.z },
                1e-12);
    }

    private static double coordinate(Vector3 vector, int axis) {
        return axis == 0 ? vector.x : axis == 1 ? vector.y : vector.z;
    }

    private static final class SlotTile extends TileMultipart {

        final TMultiPart[] slots = new TMultiPart[6];

        @Override
        public TMultiPart partMap(int slot) {
            return slots[slot];
        }
    }

    private static PostMicroblockClient client(int material) {
        return (PostMicroblockClient) ClientMicroblocks
                .create(PostMicroClass$.MODULE$, PostMicroClass.clientTrait(), material);
    }
}
