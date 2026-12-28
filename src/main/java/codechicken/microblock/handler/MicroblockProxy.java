package codechicken.microblock.handler;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraftforge.oredict.ShapedOreRecipe;

import org.apache.logging.log4j.Logger;

import codechicken.lib.config.ConfigFile;
import codechicken.microblock.ItemMicroPart;
import codechicken.microblock.ItemSaw;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Shared mod state. Side-specific behaviour lives in the {@link MicroblockMod#proxy} instance. */
public final class MicroblockProxy {

    static Logger logger;
    static ItemMicroPart itemMicro;
    static Item sawStone;
    static Item sawIron;
    static Item sawDiamond;
    static Item stoneRod;
    static boolean useSawIcons;
    static final List<Item> saws = new ArrayList<>();

    @SideOnly(Side.CLIENT)
    private static RenderBlocks renderBlocks;

    private MicroblockProxy() {}

    public static Logger logger() {
        return logger;
    }

    public static ItemMicroPart itemMicro() {
        return itemMicro;
    }

    public static Item sawStone() {
        return sawStone;
    }

    public static Item sawIron() {
        return sawIron;
    }

    public static Item sawDiamond() {
        return sawDiamond;
    }

    public static Item stoneRod() {
        return stoneRod;
    }

    public static boolean useSawIcons() {
        return useSawIcons;
    }

    public static Item createSaw(ConfigFile config, String name, int strength) {
        Item saw = new ItemSaw(config.getTag(name).useBraces(), strength).setUnlocalizedName("microblock:" + name)
                .setTextureName("microblock:" + name);
        GameRegistry.registerItem(saw, name);
        saws.add(saw);
        return saw;
    }

    public static void addSawRecipe(Item saw, Item blade) {
        recipes().add(
                new ShapedOreRecipe(
                        new ItemStack(saw),
                        "srr",
                        "sbr",
                        Character.valueOf('s'),
                        "stickWood",
                        Character.valueOf('r'),
                        "rodStone",
                        Character.valueOf('b'),
                        blade));
    }

    @SideOnly(Side.CLIENT)
    public static synchronized RenderBlocks renderBlocks() {
        if (renderBlocks == null) {
            renderBlocks = new RenderBlocks();
        }
        return renderBlocks;
    }

    @SuppressWarnings("unchecked")
    static List<IRecipe> recipes() {
        return CraftingManager.getInstance().getRecipeList();
    }
}
