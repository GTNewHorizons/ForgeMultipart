package codechicken.multipart;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import codechicken.lib.vec.Rotation;

/** Redstone connection and power queries between parts, tiles and vanilla blocks. */
public final class RedstoneInteractions {

    private RedstoneInteractions() {}

    private static final int[] vanillaSideMap = { -2, -1, 0, 2, 3, 1 };
    private static final int[] sideVanillaMap = { 1, 2, 5, 3, 4 };
    private static final Set<Block> fullVanillaBlocks = Collections.unmodifiableSet(
            new HashSet<>(
                    Arrays.asList(
                            Blocks.redstone_torch,
                            Blocks.unlit_redstone_torch,
                            Blocks.lever,
                            Blocks.stone_button,
                            Blocks.wooden_button,
                            Blocks.redstone_block)));

    public static int[] vanillaSideMap() {
        return vanillaSideMap;
    }

    public static int[] sideVanillaMap() {
        return sideVanillaMap;
    }

    public static Set<Block> fullVanillaBlocks() {
        return fullVanillaBlocks;
    }

    public static int getPowerTo(TMultiPart part, int side) {
        TileMultipart tile = part.tile();
        return getPowerTo(
                tile.getWorldObj(),
                tile.xCoord,
                tile.yCoord,
                tile.zCoord,
                side,
                ((IRedstoneTile) tile).openConnections(side) & connectionMask(part, side));
    }

    public static int getPowerTo(World world, int x, int y, int z, int side, int mask) {
        return getPower(
                world,
                x + net.minecraft.util.Facing.offsetsXForSide[side],
                y + net.minecraft.util.Facing.offsetsYForSide[side],
                z + net.minecraft.util.Facing.offsetsZForSide[side],
                side ^ 1,
                mask);
    }

    public static int getPower(World world, int x, int y, int z, int side, int mask) {
        TileEntity tile = world.getTileEntity(x, y, z);
        if (tile instanceof IRedstoneConnector) {
            return ((IRedstoneConnector) tile).weakPowerLevel(side, mask);
        }

        Block block = world.getBlock(x, y, z);
        if (block instanceof IRedstoneConnectorBlock) {
            return ((IRedstoneConnectorBlock) block).weakPowerLevel(world, x, y, z, side, mask);
        }

        if ((vanillaConnectionMask(block, world, x, y, z, side, true) & mask) > 0) {
            int power = world.getIndirectPowerLevelTo(x, y, z, side ^ 1);
            if (power < 15 && Objects.equals(block, Blocks.redstone_wire)) {
                power = Math.max(power, world.getBlockMetadata(x, y, z));
            }
            return power;
        }
        return 0;
    }

    public static int vanillaToSide(int vanillaSide) {
        return sideVanillaMap[vanillaSide + 1];
    }

    public static int otherConnectionMask(IBlockAccess world, int x, int y, int z, int side, boolean power) {
        return getConnectionMask(
                world,
                x + net.minecraft.util.Facing.offsetsXForSide[side],
                y + net.minecraft.util.Facing.offsetsYForSide[side],
                z + net.minecraft.util.Facing.offsetsZForSide[side],
                side ^ 1,
                power);
    }

    public static int connectionMask(TMultiPart part, int side) {
        if (!(part instanceof IRedstonePart) || !((IRedstonePart) part).canConnectRedstone(side)) {
            return 0;
        }
        if (part instanceof IFaceRedstonePart) {
            int face = ((IFaceRedstonePart) part).getFace();
            return (side & 6) == (face & 6) ? 0x10 : 1 << Rotation.rotationTo(side & 6, face);
        }
        if (part instanceof IMaskedRedstonePart) {
            return ((IMaskedRedstonePart) part).getConnectionMask(side);
        }
        return 0x1F;
    }

    public static int getConnectionMask(IBlockAccess world, int x, int y, int z, int side, boolean power) {
        TileEntity tile = world.getTileEntity(x, y, z);
        if (tile instanceof IRedstoneConnector) {
            return ((IRedstoneConnector) tile).getConnectionMask(side);
        }

        Block block = world.getBlock(x, y, z);
        if (block instanceof IRedstoneConnectorBlock) {
            return ((IRedstoneConnectorBlock) block).getConnectionMask(world, x, y, z, side);
        }
        return vanillaConnectionMask(block, world, x, y, z, side, power);
    }

    public static int vanillaConnectionMask(Block block, IBlockAccess world, int x, int y, int z, int side,
            boolean power) {
        if (fullVanillaBlocks.contains(block)) {
            return 0x1F;
        }

        if (Objects.equals(block, Blocks.redstone_wire) || Objects.equals(block, Blocks.powered_comparator)
                || Objects.equals(block, Blocks.unpowered_comparator)) {
            return side == 0 ? 0 : power ? 0x1F : 4;
        }

        int vanillaSide = vanillaSideMap[side];
        if (Objects.equals(block, Blocks.powered_repeater) || Objects.equals(block, Blocks.unpowered_repeater)) {
            int metadata = world.getBlockMetadata(x, y, z) & 3;
            return vanillaSide == metadata || vanillaSide == Direction.rotateOpposite[metadata] ? power ? 0x1F : 4 : 0;
        }

        return power || block.canConnectRedstone(world, x, y, z, vanillaSide) ? 0x1F : 0;
    }
}
