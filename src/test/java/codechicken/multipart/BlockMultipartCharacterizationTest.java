package codechicken.multipart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;

import net.minecraft.block.Block;
import net.minecraft.client.particle.EffectRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.util.ForgeDirection;

import org.junit.jupiter.api.Test;

import codechicken.lib.raytracer.ExtendedMOP;
import codechicken.multipart.examples.HitPartExample;

class BlockMultipartCharacterizationTest {

    private static final Vec3 ORIGIN = Vec3.createVectorHelper(0, 0, 0);

    @Test
    void getTileOnlyReturnsNonEmptyMultipartTiles() {
        TestBlockAccess world = new TestBlockAccess();

        assertNull(BlockMultipart.getTile(world, 1, 2, 3));

        world.tile = new TileEntity();
        assertNull(BlockMultipart.getTile(world, 1, 2, 3));

        TileMultipart multipart = new TileMultipart();
        world.tile = multipart;
        assertNull(BlockMultipart.getTile(world, 1, 2, 3));

        multipart.addPart_do(new TestPart());
        assertSame(multipart, BlockMultipart.getTile(world, 1, 2, 3));
    }

    @Test
    void rayTraceTagsTheHitWithThePartIndexAndThePartsOwnData() {
        TileMultipart tile = hitTile();
        ExtendedMOP hit = tile.collisionRayTrace(ORIGIN, ORIGIN);

        PartHitData data = (PartHitData) hit.data;
        assertEquals(2, data.index);
        assertEquals("near-data", data.data);
        assertEquals(2, BlockMultipart.hitPartIndex(hit));
    }

    @Test
    void hitPartIndexMatchesTheStruckPartForEveryHit() {
        TileMultipart tile = hitTile();

        int hits = 0;
        for (ExtendedMOP hit : tile.rayTraceAll(ORIGIN, ORIGIN)) {
            int index = BlockMultipart.hitPartIndex(hit);
            assertSame(((HitPart) tile.jPartList().get(index)).produced, hit);
            assertSame(tile.jPartList().get(index), HitPartExample.struckPart(tile, hit));
            hits++;
        }
        assertEquals(2, hits);
    }

    @Test
    void hitPartIndexIsMinusOneWhenTheHitCarriesNoPartIndex() {
        for (Object data : new Object[] { null, "subhit", 3 }) {
            assertEquals(-1, BlockMultipart.hitPartIndex(new ExtendedMOP(0, 0, 0, 0, ORIGIN, data)));
        }
        assertEquals(-1, BlockMultipart.hitPartIndex(new MovingObjectPosition(0, 0, 0, 0, ORIGIN)));
        assertEquals(-1, BlockMultipart.hitPartIndex(null));
        assertNull(HitPartExample.struckPart(new TileMultipart(), null));
    }

    @Test
    void exampleRejectsAnIndexOutsideTheTile() {
        TileMultipart tile = hitTile();
        ExtendedMOP hit = tile.collisionRayTrace(ORIGIN, ORIGIN);
        TileMultipart smaller = new TileMultipart();
        smaller.addPart_do(new TestPart());

        assertNull(HitPartExample.struckPart(smaller, hit));
    }

    /** The client can ray trace a vanilla block that becomes a multipart before the hit effects are spawned. */
    @Test
    void hitEffectsSkipAHitThatDoesNotMatchAPart() throws Exception {
        BlockMultipart block = allocateInstance(BlockMultipart.class);
        TestWorld world = allocateInstance(TestWorld.class);
        TileMultipartClient tile = new TileMultipartClient();
        HitPart part = new HitPart(1d, "part-data");
        tile.addPart_do(part);
        world.tile = tile;

        assertTrue(block.addHitEffects(world, new MovingObjectPosition(0, 0, 0, 0, ORIGIN), null));
        assertTrue(block.addHitEffects(world, new ExtendedMOP(0, 0, 0, 0, ORIGIN, "foreign"), null));
        assertTrue(
                block.addHitEffects(world, new ExtendedMOP(0, 0, 0, 0, ORIGIN, new PartHitData(1, "removed")), null));
        assertNull(part.effectData);

        assertTrue(block.addHitEffects(world, tile.collisionRayTrace(ORIGIN, ORIGIN), null));
        assertEquals("part-data", part.effectData);
    }

    /** Parts 0 and 2 are hit, part 1 misses; part 2 is nearest. */
    private static TileMultipart hitTile() {
        TileMultipart tile = new TileMultipart();
        tile.addPart_do(new HitPart(9d, "far-data"));
        tile.addPart_do(new HitPart(null, null));
        tile.addPart_do(new HitPart(1d, "near-data"));
        return tile;
    }

    private static final class TestPart extends TMultiPart {

        @Override
        public String getType() {
            return "block_characterization";
        }
    }

    private static final class HitPart extends TMultiPart {

        private final Double dist;
        private final Object data;
        private ExtendedMOP produced;
        private Object effectData;

        private HitPart(Double dist, Object data) {
            this.dist = dist;
            this.data = data;
        }

        @Override
        public String getType() {
            return "block_characterization_hit";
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
        public void addHitEffects(MovingObjectPosition hit, EffectRenderer effectRenderer) {
            effectData = ((ExtendedMOP) hit).data;
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T allocateInstance(Class<T> type) throws Exception {
        Class<?> unsafe = Class.forName("sun.misc.Unsafe");
        Field field = unsafe.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        return (T) unsafe.getMethod("allocateInstance", Class.class).invoke(field.get(null), type);
    }

    /** Allocated without its constructor, which needs a running game. */
    private static final class TestWorld extends World {

        private TileEntity tile;

        private TestWorld() {
            super(null, null, (WorldProvider) null, null, null);
        }

        @Override
        public TileEntity getTileEntity(int x, int y, int z) {
            return tile;
        }

        @Override
        protected IChunkProvider createChunkProvider() {
            return null;
        }

        @Override
        protected int func_152379_p() {
            return 0;
        }

        @Override
        public Entity getEntityByID(int id) {
            return null;
        }
    }

    private static final class TestBlockAccess implements IBlockAccess {

        private TileEntity tile;

        @Override
        public Block getBlock(int x, int y, int z) {
            return null;
        }

        @Override
        public TileEntity getTileEntity(int x, int y, int z) {
            return tile;
        }

        @Override
        public int getLightBrightnessForSkyBlocks(int x, int y, int z, int minimum) {
            return 0;
        }

        @Override
        public int getBlockMetadata(int x, int y, int z) {
            return 0;
        }

        @Override
        public int isBlockProvidingPowerTo(int x, int y, int z, int direction) {
            return 0;
        }

        @Override
        public boolean isAirBlock(int x, int y, int z) {
            return false;
        }

        @Override
        public BiomeGenBase getBiomeGenForCoords(int x, int z) {
            return null;
        }

        @Override
        public int getHeight() {
            return 0;
        }

        @Override
        public boolean extendedLevelsInChunkCache() {
            return false;
        }

        @Override
        public boolean isSideSolid(int x, int y, int z, ForgeDirection side, boolean defaultValue) {
            return defaultValue;
        }
    }
}
