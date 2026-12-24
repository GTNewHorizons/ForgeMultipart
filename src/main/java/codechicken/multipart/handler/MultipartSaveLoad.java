package codechicken.multipart.handler;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import codechicken.lib.asm.ObfMapping;
import codechicken.multipart.MultipartHelper;
import codechicken.multipart.MultipartHelper.IPartTileConverter;
import codechicken.multipart.TMultiPart;
import codechicken.multipart.TileMultipart;

/** Hack due to lack of TileEntityLoadEvent in Forge. */
public final class MultipartSaveLoad {

    private static final List<IPartTileConverter<?>> converters = new ArrayList<>();
    private static World loadingWorld;
    private static final Map<Class<? extends TileEntity>, String> classToNameMap = getClassToNameMap();

    private MultipartSaveLoad() {}

    /** The live converter list. Register with {@link MultipartHelper#registerTileConverter}. */
    public static List<IPartTileConverter<?>> converters() {
        return converters;
    }

    /**
     * The world whose multipart NBT was last loaded. Only read it from a part's {@code load}: it is not cleared
     * afterwards, and is null before the first load.
     */
    public static World loadingWorld() {
        return loadingWorld;
    }

    /** Sets {@link #loadingWorld()}. Call before creating parts from NBT outside of chunk loading. */
    public static void setLoadingWorld(World world) {
        loadingWorld = world;
    }

    /** Internal: makes saved multiparts load as {@link TileNBTContainer} until their chunk is ready. */
    public static void hookLoader() {
        Map<String, Class<? extends TileEntity>> nameToClass = tileEntityMap("field_145855_i");
        nameToClass.put("savedMultipart", TileNBTContainer.class);
    }

    /** Internal: saves a generated tile class under the shared {@code savedMultipart} ID. */
    public static void registerTileClass(Class<? extends TileEntity> tileClass) {
        classToNameMap.put(tileClass, "savedMultipart");
    }

    /** Vanilla's live map from tile class to save ID. */
    public static Map<Class<? extends TileEntity>, String> getClassToNameMap() {
        return tileEntityMap("field_145853_j");
    }

    @SuppressWarnings("unchecked")
    private static <K, V> Map<K, V> tileEntityMap(String fieldName) {
        try {
            Field field = TileEntity.class.getDeclaredField(
                    new ObfMapping("net/minecraft/tileentity/TileEntity", fieldName, "Ljava/util/Map;")
                            .toRuntime().s_name);
            field.setAccessible(true);
            return (Map<K, V>) field.get(null);
        } catch (ReflectiveOperationException e) {
            return MultipartSaveLoad.<Map<K, V>, RuntimeException>throwUnchecked(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T, E extends Throwable> T throwUnchecked(Throwable throwable) throws E {
        throw (E) throwable;
    }

    /** Internal: runs {@link #loadTiles(World, Map)} on a loaded chunk. */
    @SuppressWarnings("unchecked")
    public static void loadTiles(Chunk chunk) {
        loadTiles(chunk.worldObj, (Map<ChunkPosition, TileEntity>) chunk.chunkTileEntityMap);
    }

    /**
     * Replaces saved multiparts and convertible tiles in the map with multipart tiles. Those left without parts are
     * removed.
     */
    public static void loadTiles(World world, Map<ChunkPosition, TileEntity> tiles) {
        loadingWorld = world;
        Iterator<Map.Entry<ChunkPosition, TileEntity>> iterator = tiles.entrySet().iterator();

        while (iterator.hasNext()) {
            Map.Entry<ChunkPosition, TileEntity> entry = iterator.next();
            TileEntity oldTile = entry.getValue();
            TileMultipart replacement;

            if (oldTile instanceof TileNBTContainer
                    && "savedMultipart".equals(((TileNBTContainer) oldTile).tag().getString("id"))) {
                replacement = TileMultipart.createFromNBT(((TileNBTContainer) oldTile).tag());
            } else {
                IPartTileConverter<?> converter = findConverter(oldTile);
                if (converter == null) {
                    continue;
                }

                List<TMultiPart> parts = new ArrayList<>();
                for (TMultiPart part : converter.convert(oldTile)) parts.add(part);
                replacement = parts.isEmpty() ? null : MultipartHelper.createTileFromParts(parts);
            }

            if (replacement == null) {
                iterator.remove();
            } else {
                replacement.xCoord = oldTile.xCoord;
                replacement.yCoord = oldTile.yCoord;
                replacement.zCoord = oldTile.zCoord;
                replacement.setWorldObj(world);
                replacement.validate();
                entry.setValue(replacement);
            }
        }
    }

    private static IPartTileConverter<?> findConverter(TileEntity tile) {
        for (IPartTileConverter<?> converter : converters) {
            if (converter.canConvert(tile)) {
                return converter;
            }
        }
        return null;
    }

    /** Dummy registered tile that holds multipart NBT until its chunk finishes loading. */
    public static class TileNBTContainer extends TileEntity {

        private NBTTagCompound tag;

        /** The complete saved NBT of the multipart tile. */
        public NBTTagCompound tag() {
            return tag;
        }

        @Override
        public void readFromNBT(NBTTagCompound tag) {
            super.readFromNBT(tag);
            this.tag = tag;
        }
    }
}
