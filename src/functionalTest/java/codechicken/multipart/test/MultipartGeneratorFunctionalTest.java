package codechicken.multipart.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import net.minecraft.init.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;

import org.junit.jupiter.api.Test;

import codechicken.lib.vec.BlockCoord;
import codechicken.multipart.MultipartGenerator;
import codechicken.multipart.TMultiPart;
import codechicken.multipart.TSlottedPart;
import codechicken.multipart.TileCache;
import codechicken.multipart.TileMultipart;
import codechicken.multipart.TileMultipartClient;
import codechicken.multipart.asm.MultipartMixinFactory;
import codechicken.multipart.handler.MultipartProxy;
import codechicken.multipart.handler.MultipartSaveLoad;
import codechicken.multipart.minecraft.TorchPart;
import codechicken.multipart.scalatraits.TSlottedTile;

public class MultipartGeneratorFunctionalTest {

    @Test
    void cachesCompleteHierarchySeparatelyPerSideAndKeepsFirstRegistration() {
        String root = RootMarker.class.getName();
        String slotted = "codechicken.multipart.scalatraits.TSlottedTile";
        String redstone = "codechicken.multipart.scalatraits.TRedstoneTile";
        String tileChange = "codechicken.multipart.scalatraits.TTileChangeTile";
        MultipartGenerator.registerTrait(root, redstone, slotted);
        HierarchyPart part = new HierarchyPart();
        BitSet server = traitsForPart(part, false);
        BitSet client = traitsForPart(part, true);
        assertEquals(bits(slotted), server);
        assertEquals(bits(redstone), client);
        assertNotSame(server, client);
        assertSame(server, traitsForPart(new HierarchyPart(), false));

        // Deliberate duplicate: both sides log at ERROR and keep the first registration.
        ExpectedErrorLog.silence(() -> MultipartGenerator.registerTrait(root, slotted, redstone));
        assertEquals(slotted.replace('.', '/'), map(false).get(root.replace('.', '/')));
        assertEquals(redstone.replace('.', '/'), map(true).get(root.replace('.', '/')));
        MultipartGenerator.registerTrait(LateMarker.class.getName(), tileChange, null);
        assertSame(client, traitsForPart(part, true));
        assertEquals(bits(redstone), client, "Late registration does not invalidate an already-cached part class");
        BitSet fresh = bits(redstone, tileChange);
        assertEquals(fresh, traitsForPart(new FreshHierarchyPart(), true));
        assertEquals(bits(slotted), traitsForPart(new FreshHierarchyPart(), false));

        String missing = "codechicken.multipart.test.NonexistentGeneratorTrait";
        assertThrows(
                ClassNotFoundException.class,
                () -> MultipartGenerator.registerTrait(FailedMarker.class.getName(), null, missing));
        assertEquals(
                missing.replace('.', '/'),
                map(false).get(FailedMarker.class.getName().replace('.', '/')),
                "The reference records a side mapping before resolving its trait class");
        String passThrough = GeneratorPassThroughFixture.class.getName().replace('.', '/');
        assertTrue(map(false).containsKey(passThrough));
        assertFalse(map(true).containsKey(passThrough));
    }

    @Test
    void reusesOnlyExactTraitSetsAndSnapshotsRegisteredClasses() {
        BitSet registration = new BitSet();
        MultipartGenerator.registerTileClass(RegisteredTile.class, registration);
        registration.set(4095);
        BitSet scratch = MultipartGenerator.getBitSet();
        scratch.set(4095);
        RegisteredTile registered = new RegisteredTile();
        assertSame(registered, MultipartGenerator.generateCompositeTile(registered, parts(), false));
        assertSame(scratch, MultipartGenerator.getBitSet());
        assertTrue(scratch.isEmpty(), "Every construction clears the reused scratch set");
        assertEquals("savedMultipart", MultipartSaveLoad.getClassToNameMap().get(RegisteredTile.class));

        SlottedPart slotted = new SlottedPart();
        TileMultipart plain = MultipartGenerator.generateCompositeTile(null, parts(), false);
        assertSame(plain, MultipartGenerator.generateCompositeTile(plain, parts(new PlainPart()), false));
        TileMultipart upgraded = MultipartGenerator.generateCompositeTile(plain, parts(slotted), false);
        assertNotSame(plain, upgraded);
        assertTrue(upgraded instanceof TSlottedTile);
        assertSame(
                upgraded,
                MultipartGenerator.generateCompositeTile(upgraded, parts(slotted, new PlainPart(), slotted), false));
        assertSame(
                upgraded.getClass(),
                MultipartGenerator.generateCompositeTile(null, parts(new PlainPart(), slotted), false).getClass());
        TileMultipart client = MultipartGenerator.generateCompositeTile(upgraded, parts(slotted), true);
        assertTrue(client instanceof TileMultipartClient);
        assertNotSame(upgraded, client);
        assertSame(client, MultipartGenerator.generateCompositeTile(client, parts(slotted), true));
        assertThrows(
                java.util.NoSuchElementException.class,
                () -> MultipartGenerator.generateCompositeTile(new UnregisteredTile(), parts(), false));
    }

    @Test
    void upgradesAndDowngradesLiveTilesWithoutLosingParts() {
        World world = MinecraftServer.getServer().worldServers[0];
        BlockCoord pos = new BlockCoord(48, 200, 48);
        world.getChunkFromBlockCoords(pos.x, pos.z);
        world.setBlockToAir(pos.x, pos.y, pos.z);
        PlainPart first = new PlainPart();
        SlottedPart second = new SlottedPart();
        try {
            TileMultipart plain = TileMultipart.addPart(world, pos, first);
            TileMultipart upgraded = TileMultipart.addPart(world, pos, second);
            assertNotSame(plain, upgraded);
            assertTrue(plain.isInvalid());
            assertTrue(upgraded instanceof TSlottedTile);
            assertSame(upgraded, world.getTileEntity(pos.x, pos.y, pos.z));
            assertEquals(Arrays.asList(first, second), upgraded.jPartList());
            assertSame(upgraded, first.tile());
            assertSame(second, upgraded.partMap(3));

            TileMultipart downgraded = upgraded.remPart(second);
            assertTrue(upgraded.isInvalid());
            assertNotSame(upgraded, downgraded);
            assertSame(plain.getClass(), downgraded.getClass());
            assertSame(downgraded, world.getTileEntity(pos.x, pos.y, pos.z));
            assertSame(downgraded, first.tile());
            assertEquals(Collections.singletonList(first), downgraded.jPartList());
        } finally {
            world.setBlockToAir(pos.x, pos.y, pos.z);
        }
    }

    @Test
    void convertsVanillaBlockBeforeAppendingTheNewPart() {
        World world = MinecraftServer.getServer().worldServers[0];
        BlockCoord pos = new BlockCoord(50, 200, 48);
        world.getChunkFromBlockCoords(pos.x, pos.z);
        world.setBlock(pos.x, pos.y - 1, pos.z, Blocks.stone, 0, 0);
        world.setBlock(pos.x, pos.y, pos.z, Blocks.torch, 5, 0);
        PlainPart added = new PlainPart();
        try {
            TileMultipart tile = TileMultipart.addPart(world, pos, added);
            assertSame(MultipartProxy.block(), world.getBlock(pos.x, pos.y, pos.z));
            assertSame(tile, world.getTileEntity(pos.x, pos.y, pos.z));
            assertEquals(2, tile.jPartList().size());
            assertTrue(tile.jPartList().get(0) instanceof TorchPart);
            assertSame(added, tile.jPartList().get(1));
            assertSame(tile, tile.jPartList().get(0).tile());
        } finally {
            world.setBlockToAir(pos.x, pos.y, pos.z);
            world.setBlockToAir(pos.x, pos.y - 1, pos.z);
        }
    }

    @Test
    void clientAdditionsReplaceStaleConvertibleBlocksWithoutConvertingThem() {
        World world = MinecraftServer.getServer().worldServers[0];
        BlockCoord pos = new BlockCoord(51, 200, 48);
        world.getChunkFromBlockCoords(pos.x, pos.z);
        world.setBlock(pos.x, pos.y - 1, pos.z, Blocks.stone, 0, 0);
        world.setBlock(pos.x, pos.y, pos.z, Blocks.torch, 5, 0);
        boolean wasRemote = world.isRemote;
        TileCache.FlaggedTile cached = TileCache.map().get(pos);
        try {
            // The server-started test event is synchronous; restore the side before any server tick.
            world.isRemote = true;
            PlainPart first = new PlainPart();
            TileMultipart tile = addPart(world, pos, first);
            assertTrue(tile instanceof TileMultipartClient);
            assertSame(MultipartProxy.block(), world.getBlock(pos.x, pos.y, pos.z));
            assertSame(tile, world.getTileEntity(pos.x, pos.y, pos.z));
            assertEquals(Collections.singletonList(first), tile.jPartList());
            assertSame(tile, first.tile());

            PlainPart second = new PlainPart();
            assertSame(tile, addPart(world, pos, second));
            assertEquals(Arrays.asList(first, second), tile.jPartList());
            assertSame(tile, second.tile());
        } finally {
            world.isRemote = wasRemote;
            world.setBlockToAir(pos.x, pos.y, pos.z);
            world.setBlockToAir(pos.x, pos.y - 1, pos.z);
            if (cached == null) TileCache.map().remove(pos);
            else TileCache.map().put(pos, cached);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> map(boolean client) {
        return (Map<String, String>) invoke("interfaceTraitMap", new Class<?>[] { boolean.class }, client);
    }

    private static BitSet traitsForPart(TMultiPart part, boolean client) {
        return (BitSet) invoke("traitsForPart", new Class<?>[] { TMultiPart.class, boolean.class }, part, client);
    }

    private static TileMultipart addPart(World world, BlockCoord pos, TMultiPart part) {
        return (TileMultipart) invoke(
                "addPart",
                new Class<?>[] { World.class, BlockCoord.class, TMultiPart.class },
                world,
                pos,
                part);
    }

    private static Object invoke(String name, Class<?>[] types, Object... args) {
        try {
            java.lang.reflect.Method method = MultipartGenerator.class.getDeclaredMethod(name, types);
            method.setAccessible(true);
            return method.invoke(null, args);
        } catch (java.lang.reflect.InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException) throw (RuntimeException) e.getCause();
            throw new AssertionError(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static BitSet bits(String... names) {
        BitSet bits = new BitSet();
        for (String name : names) bits.set(MultipartMixinFactory.getId(name.replace('.', '/')));
        return bits;
    }

    private static List<TMultiPart> parts(TMultiPart... parts) {
        return Arrays.asList(parts);
    }

    public interface RootMarker {
    }

    public interface ChildMarker extends RootMarker {
    }

    public interface LateMarker {
    }

    public interface FailedMarker {
    }

    public static class PlainPart extends TMultiPart {

        @Override
        public String getType() {
            return "mc_torch";
        }

        @Override
        public boolean doesTick() {
            return false;
        }
    }

    public static class ParentPart extends PlainPart implements ChildMarker {
    }

    public static class HierarchyPart extends ParentPart implements LateMarker {
    }

    public static class FreshHierarchyPart extends HierarchyPart {
    }

    public static class SlottedPart extends PlainPart implements TSlottedPart {

        @Override
        public int getSlotMask() {
            return 1 << 3;
        }
    }

    public static class RegisteredTile extends TileMultipart {
    }

    public static class UnregisteredTile extends TileMultipart {
    }

}
