package codechicken.multipart.test;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Vector3;
import codechicken.microblock.HollowMicroClass;
import codechicken.microblock.HollowMicroClass$;
import codechicken.microblock.HollowMicroblockClient;
import codechicken.microblock.ISidedHollowConnect;
import codechicken.microblock.MicroMaterialRegistry;
import codechicken.microblock.Microblock;
import codechicken.multipart.TMultiPart;
import codechicken.multipart.TileMultipart;

class HollowMicroblockClientFunctionalTest {

    @Test
    void realBoundsAndLiveCenterConnectorDriveClientMaskAndRimsOnAllFortyTwoShapes() {
        Microblock part = client(MicroMaterialRegistry.materialID("minecraft:stone"));
        SlotTile tile = new SlotTile();
        part.bind(tile);
        for (int size = 1; size <= 7; size++) {
            for (int side = 0; side < 6; side++) {
                part.setShape(size, side);
                for (int opening : new int[] { 1, 8, 11 }) {
                    tile.connector.size = opening;
                    hollow(part).recalcBounds();
                    assertEquals(opening << 8, hollow(part).renderMask());
                    assertEquals(side, tile.connector.side);
                    Cuboid6 physical = part.getBounds();
                    assertNotSame(physical, hollow(part).renderBounds());
                    assertBounds(physical, hollow(part).renderBounds());
                    int[] calls = { 0 };
                    double[] volume = { 0 };
                    hollow(part).renderHollow(
                            new Vector3(),
                            0,
                            hollow(part).renderBounds(),
                            0,
                            false,
                            (pos, material, pass, box, mask) -> {
                                assertSame(part.getIMaterial(), material);
                                assertEquals(0, pass);
                                // The first two callbacks draw internal walls; the last four span the rim volume.
                                if (calls[0]++ >= 2) volume[0] += (box.max.x - box.min.x) * (box.max.y - box.min.y)
                                        * (box.max.z - box.min.z);
                            });
                    assertEquals(6, calls[0]);
                    assertEquals(size / 8D * (1 - opening / 16D * (opening / 16D)), volume[0], 1e-12);
                }
                tile.connected = false;
                hollow(part).recalcBounds();
                assertEquals(8 << 8, hollow(part).renderMask());
                tile.connected = true;
            }
        }
    }

    @Test
    void occlusionClientRefreshesClippingAndMasksWithLiveStoneAndGlassNeighbors() {
        int stone = MicroMaterialRegistry.materialID("minecraft:stone");
        int glass = MicroMaterialRegistry.materialID("minecraft:glass");
        assertNotEquals(stone, glass);
        Microblock part = client(stone);
        Microblock neighbor = client(stone);
        SlotTile tile = new SlotTile();
        part.bind(tile);
        tile.connector.size = 8;
        part.setShape(2, 4);
        neighbor.setShape(1, 0);
        tile.neighbor = neighbor;
        ClientMicroblocks.baseRecalcBounds(hollow(part));
        assertEquals(1, hollow(part).renderMask());
        assertEquals(0, hollow(part).renderBounds().min.y);
        Cuboid6 original = part.getBounds().copy();
        neighbor.setShape(4, 0);
        hollow(part).recalcBounds();
        assertEquals(8 << 8, hollow(part).renderMask());
        assertEquals(0.5, hollow(part).renderBounds().min.y);
        assertBounds(original, part.getBounds());
        neighbor.material_$eq(glass);
        ClientMicroblocks.baseRecalcBounds(hollow(part));
        assertEquals(0, hollow(part).renderMask());
        assertBounds(original, hollow(part).renderBounds());
        part.material_$eq(glass);
        neighbor.material_$eq(stone);
        neighbor.setShape(1, 0);
        ClientMicroblocks.baseRecalcBounds(hollow(part));
        assertEquals(0.125, hollow(part).renderBounds().min.y);
        assertEquals(0, hollow(part).renderMask());
        tile.neighbor = null;
        ClientMicroblocks.baseRecalcBounds(hollow(part));
        assertNotSame(part.getBounds(), hollow(part).renderBounds());
        assertBounds(original, hollow(part).renderBounds());
        assertEquals(0, hollow(part).renderMask());
    }

    private static void assertBounds(Cuboid6 expected, Cuboid6 actual) {
        assertArrayEquals(
                new double[] { expected.min.x, expected.min.y, expected.min.z, expected.max.x, expected.max.y,
                        expected.max.z },
                new double[] { actual.min.x, actual.min.y, actual.min.z, actual.max.x, actual.max.y, actual.max.z },
                1e-12);
    }

    private static final class Connector extends TMultiPart implements ISidedHollowConnect {

        int size;
        int side;

        @Override
        public String getType() {
            return "test:hollow_connector";
        }

        @Override
        public int getHollowSize(int side) {
            this.side = side;
            return size;
        }
    }

    private static final class SlotTile extends TileMultipart {

        final Connector connector = new Connector();
        boolean connected = true;
        TMultiPart neighbor;

        @Override
        public TMultiPart partMap(int slot) {
            return slot == 0 ? neighbor : slot == 6 && connected ? connector : null;
        }
    }

    private static Microblock client(int material) {
        return ClientMicroblocks.create(HollowMicroClass$.MODULE$, HollowMicroClass.clientTrait(), material);
    }

    private static HollowMicroblockClient hollow(Microblock part) {
        return (HollowMicroblockClient) part;
    }
}
