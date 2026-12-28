package codechicken.multipart.handler;

import codechicken.multipart.ControlKeyModifer;
import codechicken.multipart.MultiPartRegistry;
import codechicken.multipart.Tags;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerAboutToStartEvent;
import cpw.mods.fml.common.event.FMLServerStoppedEvent;

@Mod(modid = "ForgeMultipart", name = "Forge Multipart", acceptedMinecraftVersions = "[1.7.10]", version = Tags.VERSION)
public final class MultipartMod {

    @SidedProxy(
            modId = "ForgeMultipart",
            clientSide = "codechicken.multipart.handler.MultipartProxy_clientImpl",
            serverSide = "codechicken.multipart.handler.MultipartProxy_serverImpl")
    static MultipartProxy_serverImpl proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        proxy.preInit(event.getModConfigurationDirectory(), event.getModLog());
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        proxy.init();
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        if (MultiPartRegistry.required()) {
            MultiPartRegistry.postInit();
            proxy.postInit();
        }
    }

    @Mod.EventHandler
    public void beforeServerStart(FMLServerAboutToStartEvent event) {
        MultiPartRegistry.beforeServerStart();
    }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        MultipartSaveLoad.setLoadingWorld(null);
        ControlKeyModifer.map().clear();
    }
}
