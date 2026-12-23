package codechicken.multipart;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.lang.reflect.Proxy;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.IBlockAccess;

import org.junit.jupiter.api.Test;

import codechicken.lib.vec.Rotation;

/** Pure redstone masks and routing precedence. */
class RedstoneInteractionsCharacterizationTest {

    @Test
    void sideMapsAndFullVanillaBlocksStayPublishedByIdentity() {
        assertArrayEquals(new int[] { -2, -1, 0, 2, 3, 1 }, RedstoneInteractions.vanillaSideMap());
        assertArrayEquals(new int[] { 1, 2, 5, 3, 4 }, RedstoneInteractions.sideVanillaMap());
        assertSame(RedstoneInteractions.vanillaSideMap(), RedstoneInteractions.vanillaSideMap());
        assertSame(RedstoneInteractions.sideVanillaMap(), RedstoneInteractions.sideVanillaMap());
        assertSame(RedstoneInteractions.fullVanillaBlocks(), RedstoneInteractions.fullVanillaBlocks());
        assertEquals(5, RedstoneInteractions.vanillaToSide(1));
    }

    @Test
    void partConnectionMasksHonorConnectabilityAndPartKind() {
        assertEquals(0, RedstoneInteractions.connectionMask(new NonRedstonePart(), 2));
        assertEquals(0, RedstoneInteractions.connectionMask(new RedstonePart(false), 2));
        assertEquals(0x1F, RedstoneInteractions.connectionMask(new RedstonePart(true), 2));
        assertEquals(0x0B, RedstoneInteractions.connectionMask(new MaskedPart(0x0B), 2));

        assertEquals(0x10, RedstoneInteractions.connectionMask(new FacePart(3), 2));
        assertEquals(1 << Rotation.rotationTo(0, 2), RedstoneInteractions.connectionMask(new FacePart(2), 0));
        assertEquals(
                1 << Rotation.rotationTo(0, 2),
                RedstoneInteractions.connectionMask(new FaceMaskedPart(2, 0x0B), 0),
                "Face routing takes precedence when a part also supplies a custom mask");
    }

    @Test
    void connectionLookupPrefersConnectorTilesThenBlocksThenVanilla() {
        ConnectorTile tile = new ConnectorTile(0x12);
        ConnectorBlock block = new ConnectorBlock(0x0A);

        assertEquals(0x12, RedstoneInteractions.getConnectionMask(access(tile, block, 0, null), 1, 2, 3, 4, false));
        assertEquals(4, tile.lastSide);
        assertEquals(-1, block.lastSide, "The block must not be queried when the tile handled the request");

        assertEquals(0x0A, RedstoneInteractions.getConnectionMask(access(null, block, 0, null), 1, 2, 3, 5, false));
        assertEquals(5, block.lastSide);
        ConnectableBlock connectable = new ConnectableBlock(true);
        assertEquals(
                0x1F,
                RedstoneInteractions.getConnectionMask(access(null, connectable, 0, null), 1, 2, 3, 5, false));
        assertEquals(1, connectable.lastSide, "Side 5 is translated to vanilla side 1");
    }

    @Test
    void otherConnectionMaskOffsetsCoordinatesAndFlipsTheSide() {
        int[] queried = new int[3];
        ConnectorTile tile = new ConnectorTile(0x15);
        IBlockAccess world = access(tile, Blocks.air, 0, queried);

        assertEquals(0x15, RedstoneInteractions.otherConnectionMask(world, 10, 20, 30, 5, false));
        assertArrayEquals(new int[] { 11, 20, 30 }, queried);
        assertEquals(4, tile.lastSide);
    }

    private static IBlockAccess access(TileEntity tile, Block block, int metadata, int[] queried) {
        return (IBlockAccess) Proxy.newProxyInstance(
                IBlockAccess.class.getClassLoader(),
                new Class<?>[] { IBlockAccess.class },
                (proxy, method, arguments) -> {
                    switch (method.getName()) {
                        case "getTileEntity":
                            if (queried != null) {
                                queried[0] = (Integer) arguments[0];
                                queried[1] = (Integer) arguments[1];
                                queried[2] = (Integer) arguments[2];
                            }
                            return tile;
                        case "getBlock":
                            return block;
                        case "getBlockMetadata":
                            return metadata;
                        default:
                            return method.getReturnType() == boolean.class ? false : 0;
                    }
                });
    }

    private static class NonRedstonePart extends TMultiPart {

        @Override
        public String getType() {
            return "test:non_redstone";
        }
    }

    private static class RedstonePart extends NonRedstonePart implements IRedstonePart {

        private final boolean connects;

        private RedstonePart(boolean connects) {
            this.connects = connects;
        }

        @Override
        public int strongPowerLevel(int side) {
            return 0;
        }

        @Override
        public int weakPowerLevel(int side) {
            return 0;
        }

        @Override
        public boolean canConnectRedstone(int side) {
            return connects;
        }
    }

    private static final class FacePart extends RedstonePart implements IFaceRedstonePart {

        private final int face;

        private FacePart(int face) {
            super(true);
            this.face = face;
        }

        @Override
        public int getFace() {
            return face;
        }
    }

    private static final class MaskedPart extends RedstonePart implements IMaskedRedstonePart {

        private final int mask;

        private MaskedPart(int mask) {
            super(true);
            this.mask = mask;
        }

        @Override
        public int getConnectionMask(int side) {
            return mask;
        }
    }

    private static final class FaceMaskedPart extends RedstonePart implements IFaceRedstonePart, IMaskedRedstonePart {

        private final int face;
        private final int mask;

        private FaceMaskedPart(int face, int mask) {
            super(true);
            this.face = face;
            this.mask = mask;
        }

        @Override
        public int getFace() {
            return face;
        }

        @Override
        public int getConnectionMask(int side) {
            return mask;
        }
    }

    private static final class ConnectorTile extends TileEntity implements IRedstoneConnector {

        private final int mask;
        private int lastSide = -1;

        private ConnectorTile(int mask) {
            this.mask = mask;
        }

        @Override
        public int getConnectionMask(int side) {
            lastSide = side;
            return mask;
        }

        @Override
        public int weakPowerLevel(int side, int mask) {
            return 0;
        }
    }

    private static final class ConnectorBlock extends Block implements IRedstoneConnectorBlock {

        private final int mask;
        private int lastSide = -1;

        private ConnectorBlock(int mask) {
            super(Material.rock);
            this.mask = mask;
        }

        @Override
        public int getConnectionMask(IBlockAccess world, int x, int y, int z, int side) {
            lastSide = side;
            return mask;
        }

        @Override
        public int weakPowerLevel(IBlockAccess world, int x, int y, int z, int side, int mask) {
            return 0;
        }
    }

    private static final class ConnectableBlock extends Block {

        private final boolean connects;
        private int lastSide = -1;

        private ConnectableBlock(boolean connects) {
            super(Material.rock);
            this.connects = connects;
        }

        @Override
        public boolean canConnectRedstone(IBlockAccess world, int x, int y, int z, int side) {
            lastSide = side;
            return connects;
        }
    }
}
