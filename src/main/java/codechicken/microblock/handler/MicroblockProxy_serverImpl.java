package codechicken.microblock.handler;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.oredict.OreDictionary;

import org.apache.logging.log4j.Logger;

import codechicken.lib.packet.PacketCustom;
import codechicken.microblock.ItemMicroPart;
import codechicken.microblock.MicroMaterialRegistry;
import codechicken.microblock.MicroRecipe$;
import codechicken.microblock.compat.PosteaCompat;
import codechicken.multipart.handler.MultipartProxy;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.registry.GameRegistry;

public class MicroblockProxy_serverImpl {

    public void preInit(Logger logger) {
        MicroblockProxy.logger = logger;
        MicroblockProxy.itemMicro = new ItemMicroPart();
        GameRegistry.registerItem(MicroblockProxy.itemMicro, "microblock");
        MicroblockProxy.sawStone = MicroblockProxy.createSaw(MultipartProxy.config(), "sawStone", 1);
        MicroblockProxy.sawIron = MicroblockProxy.createSaw(MultipartProxy.config(), "sawIron", 2);
        MicroblockProxy.sawDiamond = MicroblockProxy.createSaw(MultipartProxy.config(), "sawDiamond", 3);
        MicroblockProxy.stoneRod = new Item().setUnlocalizedName("microblock:stoneRod")
                .setTextureName("microblock:stoneRod");
        GameRegistry.registerItem(MicroblockProxy.stoneRod, "stoneRod");

        OreDictionary.registerOre("rodStone", MicroblockProxy.stoneRod);
        MinecraftForge.EVENT_BUS.register(MicroblockEventHandler.INSTANCE);

        MicroblockProxy.useSawIcons = MultipartProxy.config().getTag("useSawIcons")
                .setComment("Set to true to use mc style icons for the saw instead of the 3D model")
                .getBooleanValue(false);
    }

    public void init() {
        MicroblockProxy.recipes().add(MicroRecipe$.MODULE$);
        if (!Loader.isModLoaded("dreamcraft")) {
            CraftingManager.getInstance().addRecipe(
                    new ItemStack(MicroblockProxy.stoneRod, 4),
                    "s",
                    "s",
                    Character.valueOf('s'),
                    Blocks.stone);
            MicroblockProxy.addSawRecipe(MicroblockProxy.sawStone, Items.flint);
            MicroblockProxy.addSawRecipe(MicroblockProxy.sawIron, Items.iron_ingot);
            MicroblockProxy.addSawRecipe(MicroblockProxy.sawDiamond, Items.diamond);
        }
    }

    public void postInit() {
        MicroMaterialRegistry.calcMaxCuttingStrength();
        PacketCustom.assignHandshakeHandler(MicroblockSPH.CHANNEL, MicroblockSPH.INSTANCE);
        if (Loader.isModLoaded("postea")) {
            PosteaCompat.registerTransformers();
        }
    }
}
