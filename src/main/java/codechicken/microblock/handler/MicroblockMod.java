package codechicken.microblock.handler;

import codechicken.microblock.AngelicaCompat;
import codechicken.microblock.ConfigContent;
import codechicken.microblock.DefaultContent$;
import codechicken.microblock.MicroMaterialRegistry;
import codechicken.multipart.Tags;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLInterModComms.IMCEvent;
import cpw.mods.fml.common.event.FMLLoadCompleteEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerAboutToStartEvent;

@Mod(
        modid = "ForgeMicroblock",
        name = "Forge Microblocks",
        acceptedMinecraftVersions = "[1.7.10]",
        dependencies = "required-after:CodeChickenCore@[1.5.3,);required-after:ForgeMultipart",
        version = Tags.VERSION)
public final class MicroblockMod {

    @SidedProxy(
            modId = "ForgeMicroblock",
            clientSide = "codechicken.microblock.handler.MicroblockProxy_clientImpl",
            serverSide = "codechicken.microblock.handler.MicroblockProxy_serverImpl")
    static MicroblockProxy_serverImpl proxy;

    static AngelicaCompat angelicaCompat;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        proxy.preInit(event.getModLog());
        DefaultContent$.MODULE$.load();
        ConfigContent.parse(event.getModConfigurationDirectory());
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        proxy.init();
        ConfigContent.load();
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        MicroMaterialRegistry.setupIDMap();
        proxy.postInit();
    }

    /**
     * Recomputes the cached maximum saw strength once every mod's post-init has run, so saws created or re-tiered in a
     * later post-init (Iguana Tweaks' {@code after:*}) are counted. The post-init value is kept until then.
     */
    @Mod.EventHandler
    public void loadComplete(FMLLoadCompleteEvent event) {
        MicroMaterialRegistry.calcMaxCuttingStrength();
    }

    @Mod.EventHandler
    public void beforeServerStart(FMLServerAboutToStartEvent event) {
        MicroMaterialRegistry.setupIDMap();
    }

    @Mod.EventHandler
    public void handleIMC(IMCEvent event) {
        ConfigContent.handleIMC(event.getMessages());
    }

    /** Null unless Angelica is loaded on a client. */
    public static AngelicaCompat angelicaCompat() {
        return angelicaCompat;
    }
}
