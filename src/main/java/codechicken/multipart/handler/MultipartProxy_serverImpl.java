package codechicken.multipart.handler;

import java.io.File;

import net.minecraft.block.Block;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.MinecraftForge;

import org.apache.logging.log4j.Logger;

import codechicken.lib.config.ConfigFile;
import codechicken.lib.packet.PacketCustom;
import codechicken.lib.world.TileChunkLoadHook;
import codechicken.lib.world.WorldExtensionManager;
import codechicken.multipart.BlockMultipart;
import codechicken.multipart.MultipartGenerator;
import codechicken.multipart.TickScheduler;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.registry.GameRegistry;

public class MultipartProxy_serverImpl {

    public void preInit(File cfgdir, Logger logger) {
        MultipartProxy.logger = logger;
        MultipartProxy.config = new ConfigFile(new File(cfgdir, "multipart.cfg"))
                .setComment("Multipart API config file");

        MultipartGenerator
                .registerTrait("codechicken.multipart.TSlottedPart", "codechicken.multipart.scalatraits.TSlottedTile");
        MultipartGenerator.registerTrait(
                "net.minecraftforge.fluids.IFluidHandler",
                "codechicken.multipart.scalatraits.TFluidHandlerTile");
        MultipartGenerator.registerTrait(
                "net.minecraft.inventory.IInventory",
                "codechicken.multipart.scalatraits.JInventoryTile");
        MultipartGenerator.registerTrait(
                "net.minecraft.inventory.ISidedInventory",
                "codechicken.multipart.scalatraits.JInventoryTile");
        MultipartGenerator.registerTrait(
                "codechicken.multipart.JPartialOcclusion",
                "codechicken.multipart.scalatraits.TPartialOcclusionTile");
        MultipartGenerator.registerTrait(
                "codechicken.multipart.IRedstonePart",
                "codechicken.multipart.scalatraits.TRedstoneTile");
        MultipartGenerator.registerTrait(
                "codechicken.multipart.IRandomDisplayTick",
                "codechicken.multipart.scalatraits.TRandomDisplayTickTile",
                null);
        MultipartGenerator.registerTrait(
                "codechicken.multipart.INeighborTileChange",
                null,
                "codechicken.multipart.scalatraits.TTileChangeTile");

        GameRegistry.registerBlock(new BlockMultipart().setBlockName("multipart"), null, "block");
        MultipartProxy.block = (BlockMultipart) Block.blockRegistry.getObject("ForgeMultipart:block");

        MultipartSaveLoad.hookLoader();
    }

    public void init() {}

    public void postInit() {
        FMLCommonHandler.instance().bus().register(MultipartEventHandler.INSTANCE);
        MinecraftForge.EVENT_BUS.register(MultipartEventHandler.INSTANCE);
        PacketCustom.assignHandler(MultipartSPH.CHANNEL, MultipartSPH.INSTANCE);
        PacketCustom.assignHandshakeHandler(MultipartSPH.CHANNEL, MultipartSPH.INSTANCE);

        WorldExtensionManager.registerWorldExtension(TickScheduler.instantiator());
        TileChunkLoadHook.init();

        MultipartCompatiblity.load();
        if (Loader.isModLoaded("cubicchunks")) {
            CubicChunksCompat.init();
        }
    }

    public void onTileClassBuilt(Class<? extends TileEntity> type) {
        MultipartSaveLoad.registerTileClass(type);
    }
}
