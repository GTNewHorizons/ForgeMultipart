package codechicken.multipart.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Collections;

import net.minecraft.init.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;

import org.junit.jupiter.api.Test;

import com.gtnewhorizons.liquidlogged.api.LiquidLoggedAPI;

import codechicken.lib.vec.BlockCoord;
import codechicken.lib.vec.Cuboid6;
import codechicken.microblock.FaceMicroClass$;
import codechicken.microblock.HollowMicroClass$;
import codechicken.microblock.Microblock;
import codechicken.microblock.MicroblockGenerator;
import codechicken.microblock.PostMicroClass$;
import codechicken.multipart.BlockMultipart;
import codechicken.multipart.MultipartHelper;
import codechicken.multipart.TMultiPart;
import codechicken.multipart.TileMultipart;
import codechicken.multipart.handler.MultipartProxy;
import cpw.mods.fml.common.Loader;

class MultipartFluidFacesFunctionalTest {

    @Test
    void fluidHolderInterfaceIsAvailableOnlyWithLiquidLogged() {
        assertEquals(
                Loader.isModLoaded("liquidlogged"),
                Arrays.stream(MultipartProxy.block().getClass().getInterfaces())
                        .anyMatch(type -> type.getName().equals("com.gtnewhorizons.liquidlogged.api.IFluidHolder")));
    }

    @Test
    void postAndHollowCoverLeaveOpeningsButSolidCoverClosesItsFace() {
        BlockMultipart block = new BlockMultipart();
        Microblock post = MicroblockGenerator.create(PostMicroClass$.MODULE$, 0, false);
        post.setShape(2, 0);
        assertTrue(block.isFluidPassable(access(post), 0, 0, 0, ForgeDirection.DOWN));

        Microblock hollow = MicroblockGenerator.create(HollowMicroClass$.MODULE$, 0, false);
        Microblock cover = MicroblockGenerator.create(FaceMicroClass$.MODULE$, 0, false);
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            hollow.setShape(2, side.ordinal());
            cover.setShape(2, side.ordinal());
            assertTrue(block.isFluidPassable(access(hollow), 0, 0, 0, side));
            IBlockAccess covered = access(cover);
            assertFalse(block.isFluidPassable(covered, 0, 0, 0, side));
            assertTrue(block.isFluidPassable(covered, 0, 0, 0, side.getOpposite()));
            assertTrue(block.canHoldFluid(covered, 0, 0, 0, 0, FluidRegistry.WATER));
            assertFalse(block.canHoldFluid(covered, 0, 0, 0, 0, FluidRegistry.LAVA));
        }
    }

    @Test
    void collidingPartsCanCloseAFaceTogether() {
        BlockMultipart block = new BlockMultipart();
        TMultiPart left = box(0, 0.5);
        TMultiPart right = box(0.5, 1);
        assertTrue(block.isFluidPassable(access(left), 0, 0, 0, ForgeDirection.DOWN));
        assertTrue(block.isFluidPassable(access(right), 0, 0, 0, ForgeDirection.DOWN));
        assertFalse(block.isFluidPassable(access(left, right), 0, 0, 0, ForgeDirection.DOWN));
        assertTrue(block.isFluidPassable(access(left, box(0.501, 1)), 0, 0, 0, ForgeDirection.DOWN));
    }

    @Test
    void fullyCoveredTileCannotHoldWater() {
        TMultiPart[] covers = new TMultiPart[6];
        for (int side = 0; side < covers.length; side++) {
            Microblock cover = MicroblockGenerator.create(FaceMicroClass$.MODULE$, 0, false);
            cover.setShape(2, side);
            covers[side] = cover;
        }
        assertFalse(new BlockMultipart().canHoldFluid(access(covers), 0, 0, 0, 0, FluidRegistry.WATER));
    }

    @Test
    void flowingWaterEntersAnOpenTopButStopsAtACover() {
        assumeTrue(Loader.isModLoaded("liquidlogged"));
        World world = MinecraftServer.getServer().worldServers[0];
        BlockCoord pos = new BlockCoord(74, 200, 74);
        world.getChunkFromBlockCoords(pos.x, pos.z);
        try {
            Microblock hollow = MicroblockGenerator.create(HollowMicroClass$.MODULE$, 0, false);
            hollow.setShape(2, ForgeDirection.UP.ordinal());
            TileMultipart.addPart(world, pos, hollow);
            flowFromAbove(world, pos);
            assertSame(FluidRegistry.WATER, LiquidLoggedAPI.getFluid(world, pos.x, pos.y, pos.z));

            world.setBlockToAir(pos.x, pos.y, pos.z);
            Microblock cover = MicroblockGenerator.create(FaceMicroClass$.MODULE$, 0, false);
            cover.setShape(2, ForgeDirection.UP.ordinal());
            TileMultipart.addPart(world, pos, cover);
            flowFromAbove(world, pos);
            assertNull(LiquidLoggedAPI.getFluid(world, pos.x, pos.y, pos.z));
        } finally {
            world.setBlockToAir(pos.x, pos.y + 1, pos.z);
            world.setBlockToAir(pos.x, pos.y, pos.z);
        }
    }

    private static void flowFromAbove(World world, BlockCoord pos) {
        world.setBlock(pos.x, pos.y + 1, pos.z, Blocks.flowing_water, 0, 0);
        Blocks.flowing_water.updateTick(world, pos.x, pos.y + 1, pos.z, world.rand);
    }

    @Test
    void clientKeepsStoredWaterUntilTheServerReplacesTheEmptyMultipartBlock() {
        assumeTrue(Loader.isModLoaded("liquidlogged"));
        World world = MinecraftServer.getServer().worldServers[0];
        BlockCoord pos = new BlockCoord(75, 200, 74);
        world.getChunkFromBlockCoords(pos.x, pos.z);
        boolean wasRemote = world.isRemote;
        try {
            Microblock hollow = MicroblockGenerator.create(HollowMicroClass$.MODULE$, 0, false);
            hollow.setShape(2, ForgeDirection.UP.ordinal());
            TileMultipart tile = TileMultipart.addPart(world, pos, hollow);
            flowFromAbove(world, pos);
            assertSame(FluidRegistry.WATER, LiquidLoggedAPI.getFluid(world, pos.x, pos.y, pos.z));

            world.isRemote = true;
            tile.remPart_impl(hollow);
            assertTrue(tile.jPartList().isEmpty());
            assertNull(hollow.tile());
            assertSame(MultipartProxy.block(), world.getBlock(pos.x, pos.y, pos.z));
            assertSame(FluidRegistry.WATER, LiquidLoggedAPI.getFluid(world, pos.x, pos.y, pos.z));

            world.isRemote = wasRemote;
            world.setBlockToAir(pos.x, pos.y, pos.z);
            assertSame(Blocks.flowing_water, world.getBlock(pos.x, pos.y, pos.z));
            assertEquals(8, world.getBlockMetadata(pos.x, pos.y, pos.z));
        } finally {
            world.isRemote = wasRemote;
            world.setBlockToAir(pos.x, pos.y + 1, pos.z);
            LiquidLoggedAPI.setFluid(world, pos.x, pos.y, pos.z, null);
            world.setBlockToAir(pos.x, pos.y, pos.z);
        }
    }

    private static IBlockAccess access(TMultiPart... parts) {
        TileMultipart tile = MultipartHelper.createTileFromParts(Arrays.asList(parts));
        return (IBlockAccess) Proxy.newProxyInstance(
                IBlockAccess.class.getClassLoader(),
                new Class<?>[] { IBlockAccess.class },
                (proxy, method, args) -> tile);
    }

    private static TMultiPart box(double minX, double maxX) {
        return new TMultiPart() {

            @Override
            public String getType() {
                return "fluid_face_fixture";
            }

            @Override
            public Iterable<Cuboid6> getCollisionBoxes() {
                return Collections.singletonList(new Cuboid6(minX, 0, 0, maxX, 0.25, 1));
            }
        };
    }
}
