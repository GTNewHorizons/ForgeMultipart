package codechicken.multipart.handler;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.ChunkCoordIntPair;

import org.apache.logging.log4j.Logger;

import codechicken.lib.config.ConfigFile;
import codechicken.lib.vec.BlockCoord;
import codechicken.multipart.BlockMultipart;

/** Shared mod state. Side-specific behaviour lives in the {@link MultipartMod#proxy} instance. */
public final class MultipartProxy {

    static BlockMultipart block;
    static ConfigFile config;
    static Logger logger;

    private MultipartProxy() {}

    public static BlockMultipart block() {
        return block;
    }

    public static ConfigFile config() {
        return config;
    }

    public static Logger logger() {
        return logger;
    }

    public static void onTileClassBuilt(Class<? extends TileEntity> type) {
        MultipartMod.proxy.onTileClassBuilt(type);
    }

    public static BlockCoord indexInChunk(ChunkCoordIntPair chunk, int index) {
        return new BlockCoord(
                chunk.chunkXPos << 4 | index & 0xF,
                index >> 8 & 0xFF,
                chunk.chunkZPos << 4 | (index & 0xF0) >> 4);
    }

    public static int indexInChunk(BlockCoord pos) {
        return pos.x & 0xF | pos.y << 8 | (pos.z & 0xF) << 4;
    }
}
