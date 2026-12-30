package codechicken.microblock.handler;

import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.client.MinecraftForgeClient;

import codechicken.lib.packet.PacketCustom;
import codechicken.microblock.AngelicaCompat;
import codechicken.microblock.ItemMicroPartRenderer;
import codechicken.microblock.ItemSawRenderer;
import codechicken.microblock.MicroMaterialRegistry;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.event.FMLInterModComms;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public class MicroblockProxy_clientImpl extends MicroblockProxy_serverImpl {

    @Override
    @SideOnly(Side.CLIENT)
    public void postInit() {
        super.postInit();
        MicroMaterialRegistry.loadIcons();
        MinecraftForgeClient.registerItemRenderer(MicroblockProxy.itemMicro, ItemMicroPartRenderer.INSTANCE);
        PacketCustom.assignHandler(MicroblockSPH.CHANNEL, MicroblockCPH.INSTANCE);

        if (Loader.isModLoaded("angelica")) {
            MicroblockMod.angelicaCompat = new AngelicaCompat();
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void init() {
        super.init();
        for (Item saw : MicroblockProxy.saws) {
            MinecraftForgeClient.registerItemRenderer(saw, ItemSawRenderer.INSTANCE);
        }

        // The tab of the recipe page in NEI.
        NBTTagCompound info = new NBTTagCompound();
        info.setString("handler", "codechicken.multipart.nei.MicroblockRecipeHandler");
        info.setString("modName", "Forge Microblocks");
        info.setString("modId", "ForgeMicroblock");
        info.setBoolean("modRequired", true);
        info.setString("itemName", "ForgeMicroblock:sawIron");
        info.setBoolean("multipleWidgetsAllowed", true);
        FMLInterModComms.sendMessage("NotEnoughItems", "registerHandlerInfo", info);
    }
}
