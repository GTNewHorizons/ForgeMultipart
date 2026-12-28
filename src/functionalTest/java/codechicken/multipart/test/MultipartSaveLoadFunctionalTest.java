package codechicken.multipart.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import codechicken.multipart.MultipartHelper;
import codechicken.multipart.TMultiPart;
import codechicken.multipart.TileMultipart;
import codechicken.multipart.handler.MultipartSaveLoad;
import codechicken.multipart.minecraft.ButtonPart;
import codechicken.multipart.minecraft.TorchPart;
import codechicken.multipart.scalatraits.TSlottedTile;

class MultipartSaveLoadFunctionalTest {

    private List<MultipartHelper.IPartTileConverter<?>> previousConverters;
    private World previousLoadingWorld;

    @BeforeEach
    void saveSharedState() {
        previousConverters = new ArrayList<>(MultipartSaveLoad.converters());
        previousLoadingWorld = MultipartSaveLoad.loadingWorld();
    }

    @AfterEach
    void restoreSharedState() {
        MultipartSaveLoad.converters().clear();
        MultipartSaveLoad.converters().addAll(previousConverters);
        MultipartSaveLoad.setLoadingWorld(previousLoadingWorld);
        MultipartSaveLoad.getClassToNameMap().remove(RegisteredTile.class);
    }

    @Test
    void hooksTheDummyTileAndGeneratedTileNamesIntoVanillaMaps() {
        MultipartSaveLoad.hookLoader();

        NBTTagCompound saved = new NBTTagCompound();
        saved.setString("id", "savedMultipart");
        saved.setInteger("x", 7);
        saved.setInteger("y", 8);
        saved.setInteger("z", 9);
        TileEntity dummy = TileEntity.createAndLoadEntity(saved);

        assertNotNull(dummy);
        assertEquals("codechicken.multipart.handler.MultipartSaveLoad$TileNBTContainer", dummy.getClass().getName());
        assertSame(saved, tag(dummy));
        assertEquals(7, dummy.xCoord);
        assertEquals(8, dummy.yCoord);
        assertEquals(9, dummy.zCoord);

        MultipartSaveLoad.registerTileClass(RegisteredTile.class);
        assertEquals("savedMultipart", MultipartSaveLoad.getClassToNameMap().get(RegisteredTile.class));
        NBTTagCompound registered = new NBTTagCompound();
        new RegisteredTile().writeToNBT(registered);
        assertEquals("savedMultipart", registered.getString("id"));
    }

    @Test
    void leavesUnclaimedTilesRemovesEmptyConversionsAndUsesTheFirstMatch() {
        World world = world();
        Chunk chunk = new Chunk(world, 40, 40);
        UnclaimedTile unclaimed = tile(new UnclaimedTile(), world);
        ConvertedTile converted = tile(new ConvertedTile(), world);
        converted.xCoord = 642;
        converted.yCoord = 64;
        converted.zCoord = 642;
        DeletedTile deleted = tile(new DeletedTile(), world);
        ChunkPosition unclaimedPosition = put(chunk, 1, unclaimed);
        ChunkPosition convertedPosition = put(chunk, 2, converted);
        ChunkPosition deletedPosition = put(chunk, 3, deleted);

        RecordingConverter first = new RecordingConverter();
        RejectingSecondConverter second = new RejectingSecondConverter();
        MultipartHelper.registerTileConverter(first);
        MultipartHelper.registerTileConverter(second);
        MultipartHelper.registerTileConverter(new DeletingConverter());

        MultipartSaveLoad.loadTiles(chunk);

        assertSame(world, MultipartSaveLoad.loadingWorld());
        assertSame(unclaimed, chunk.chunkTileEntityMap.get(unclaimedPosition));
        assertFalse(chunk.chunkTileEntityMap.containsKey(deletedPosition));
        TileMultipart replacement = assertInstanceOf(
                TileMultipart.class,
                chunk.chunkTileEntityMap.get(convertedPosition));
        assertSame(world, replacement.getWorldObj());
        assertEquals(converted.xCoord, replacement.xCoord);
        assertEquals(converted.yCoord, replacement.yCoord);
        assertEquals(converted.zCoord, replacement.zCoord);
        NBTTagCompound saved = new NBTTagCompound();
        replacement.writeToNBT(saved);
        assertEquals(converted.xCoord, saved.getInteger("x"));
        assertEquals(converted.yCoord, saved.getInteger("y"));
        assertEquals(converted.zCoord, saved.getInteger("z"));
        assertEquals(1, replacement.jPartList().size());
        assertSame(first.part, replacement.jPartList().get(0));
        assertEquals(1, first.calls);
        assertEquals(0, second.calls);
    }

    /** A stream's iterator can only be requested once. */
    @Test
    void acceptsPartsThatCanOnlyBeReadOnce() {
        World world = world();
        Chunk chunk = new Chunk(world, 42, 42);
        ChunkPosition position = put(chunk, 1, tile(new StreamedTile(), world));
        MultipartHelper.registerTileConverter(new StreamingConverter());

        MultipartSaveLoad.loadTiles(chunk);

        assertTorchAndButton(assertInstanceOf(TileMultipart.class, chunk.chunkTileEntityMap.get(position)));
        assertTorchAndButton(MultipartHelper.createTileFromParts(torchAndButtonOnce()));
    }

    private static void assertTorchAndButton(TileMultipart tile) {
        assertEquals(2, tile.jPartList().size());
        assertEquals("mc_torch", tile.jPartList().get(0).getType());
        assertEquals("mc_button", tile.jPartList().get(1).getType());
        assertInstanceOf(TSlottedTile.class, tile);
    }

    private static Iterable<TMultiPart> torchAndButtonOnce() {
        return Stream.<TMultiPart>of(new TorchPart(5), new ButtonPart(1))::iterator;
    }

    @Test
    void rebuildsSavedDummyTilesAndLeavesForeignDummiesUntouched() {
        World world = world();
        Chunk chunk = new Chunk(world, 41, 41);
        TileMultipart savedTile = MultipartHelper
                .createTileFromParts(Arrays.asList(new TorchPart(5), new ButtonPart(1)));
        NBTTagCompound savedTag = new NBTTagCompound();
        savedTile.writeToNBT(savedTag);
        TileEntity savedDummy = dummy(savedTag, world);
        ChunkPosition savedPosition = put(chunk, 1, savedDummy);

        NBTTagCompound foreignTag = new NBTTagCompound();
        foreignTag.setString("id", "foreign");
        TileEntity foreignDummy = dummy(foreignTag, world);
        ChunkPosition foreignPosition = put(chunk, 2, foreignDummy);

        MultipartSaveLoad.loadTiles(chunk);

        TileMultipart rebuilt = assertInstanceOf(TileMultipart.class, chunk.chunkTileEntityMap.get(savedPosition));
        assertSame(world, rebuilt.getWorldObj());
        assertEquals(2, rebuilt.jPartList().size());
        assertEquals("mc_torch", rebuilt.jPartList().get(0).getType());
        assertEquals("mc_button", rebuilt.jPartList().get(1).getType());
        assertSame(foreignDummy, chunk.chunkTileEntityMap.get(foreignPosition));
    }

    @Test
    void rebuildsTilesFromAStandaloneCubeMapWithTheEventWorld() {
        World world = world();
        TileMultipart savedTile = MultipartHelper.createTileFromParts(Arrays.asList(new TorchPart(5)));
        savedTile.xCoord = 5;
        savedTile.yCoord = 70;
        savedTile.zCoord = 6;
        NBTTagCompound savedTag = new NBTTagCompound();
        savedTile.writeToNBT(savedTag);
        ChunkPosition position = new ChunkPosition(5, 70, 6);
        Map<ChunkPosition, TileEntity> tiles = new HashMap<>();
        tiles.put(position, dummy(savedTag, null));

        MultipartSaveLoad.loadTiles(world, tiles);

        TileMultipart rebuilt = assertInstanceOf(TileMultipart.class, tiles.get(position));
        assertSame(world, MultipartSaveLoad.loadingWorld());
        assertSame(world, rebuilt.getWorldObj());
        assertEquals(5, rebuilt.xCoord);
        assertEquals(70, rebuilt.yCoord);
        assertEquals(6, rebuilt.zCoord);
        assertEquals("mc_torch", rebuilt.jPartList().get(0).getType());
    }

    private static TileEntity dummy(NBTTagCompound tag, World world) {
        try {
            TileEntity dummy = (TileEntity) Class
                    .forName("codechicken.multipart.handler.MultipartSaveLoad$TileNBTContainer")
                    .getDeclaredConstructor().newInstance();
            dummy.readFromNBT(tag);
            dummy.setWorldObj(world);
            return dummy;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static Object tag(TileEntity tile) {
        try {
            return tile.getClass().getMethod("tag").invoke(tile);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static <T extends TileEntity> T tile(T tile, World world) {
        tile.setWorldObj(world);
        return tile;
    }

    private static ChunkPosition put(Chunk chunk, int offset, TileEntity tile) {
        ChunkPosition position = new ChunkPosition(chunk.xPosition * 16 + offset, 64, chunk.zPosition * 16 + offset);
        chunk.chunkTileEntityMap.put(position, tile);
        return position;
    }

    private static WorldServer world() {
        WorldServer world = MinecraftServer.getServer().worldServers[0];
        assertNotNull(world);
        assertFalse(world.isRemote);
        return world;
    }

    private static class RegisteredTile extends TileEntity {
    }

    private static final class UnclaimedTile extends TileEntity {
    }

    private static final class ConvertedTile extends TileEntity {
    }

    private static final class DeletedTile extends TileEntity {
    }

    private static final class StreamedTile extends TileEntity {
    }

    private static final class RecordingConverter extends MultipartHelper.IPartTileConverter<ConvertedTile> {

        private final TMultiPart part = new TorchPart(3);
        private int calls;

        private RecordingConverter() {
            super(ConvertedTile.class);
        }

        @Override
        public TMultiPart convertOne(ConvertedTile tile) {
            calls++;
            return part;
        }
    }

    private static final class RejectingSecondConverter extends MultipartHelper.IPartTileConverter<ConvertedTile> {

        private int calls;

        private RejectingSecondConverter() {
            super(ConvertedTile.class);
        }

        @Override
        public TMultiPart convertOne(ConvertedTile tile) {
            calls++;
            return new ButtonPart(1);
        }
    }

    private static final class StreamingConverter extends MultipartHelper.IPartTileConverter<StreamedTile> {

        private StreamingConverter() {
            super(StreamedTile.class);
        }

        @Override
        public Iterable<TMultiPart> convertMulti(StreamedTile tile) {
            return torchAndButtonOnce();
        }

        @Override
        public TMultiPart convertOne(StreamedTile tile) {
            throw new AssertionError("convertMulti supplies the parts");
        }
    }

    private static final class DeletingConverter extends MultipartHelper.IPartTileConverter<DeletedTile> {

        private DeletingConverter() {
            super(DeletedTile.class);
        }

        @Override
        public Iterable<TMultiPart> convertMulti(DeletedTile tile) {
            return Collections.emptyList();
        }

        @Override
        public TMultiPart convertOne(DeletedTile tile) {
            throw new AssertionError("convertMulti supplies the deletion result");
        }
    }
}
