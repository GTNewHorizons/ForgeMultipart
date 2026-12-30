package codechicken.multipart.examples;

import net.minecraft.init.Blocks;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.RecipeSorter;

import codechicken.microblock.IMicroMaterialRecipe;
import codechicken.microblock.ItemMicroPart;
import codechicken.microblock.MicroMaterialRegistry;
import codechicken.microblock.handler.MicroblockProxy;
import cpw.mods.fml.common.registry.GameRegistry;

/** Forge-tested compiling example for docs/api/MATERIAL_RECIPES.md: covers around any wool make eight of an item. */
public final class MaterialRecipeExample implements IMicroMaterialRecipe {

    private static final int COVER = 1;
    private static final int CENTER = 4;

    private final Item output;

    public MaterialRecipeExample(Item output) {
        this.output = output;
    }

    public static void register(Item output) {
        RecipeSorter.register(
                "yourmod:material_recipe",
                MaterialRecipeExample.class,
                RecipeSorter.Category.SHAPED,
                "after:minecraft:shaped");
        GameRegistry.addRecipe(new MaterialRecipeExample(output));
    }

    @Override
    public ItemStack[] getMaterialGrid(int material) {
        ItemStack[] grid = new ItemStack[9];
        for (int slot = 0; slot < grid.length; slot++) {
            grid[slot] = slot == CENTER ? new ItemStack(Blocks.wool, 1, OreDictionary.WILDCARD_VALUE)
                    : ItemMicroPart.create(COVER, material);
        }
        return grid;
    }

    @Override
    public ItemStack getCraftingResult(InventoryCrafting table) {
        if (table.getSizeInventory() != 9) {
            return null;
        }
        String material = null;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = table.getStackInSlot(slot);
            if (stack == null) {
                return null;
            }
            if (slot == CENTER) {
                if (stack.getItem() != Item.getItemFromBlock(Blocks.wool)) {
                    return null;
                }
                continue;
            }
            if (stack.getItem() != MicroblockProxy.itemMicro() || stack.getItemDamage() != COVER
                    || !stack.hasTagCompound()) {
                return null;
            }
            String name = stack.getTagCompound().getString("mat");
            if (MicroMaterialRegistry.getMaterial(name) == null || material != null && !material.equals(name)) {
                return null;
            }
            material = name;
        }

        ItemStack result = getRecipeOutput();
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("mat", material);
        result.setTagCompound(tag);
        return result;
    }

    @Override
    public boolean matches(InventoryCrafting table, World world) {
        return getCraftingResult(table) != null;
    }

    @Override
    public int getRecipeSize() {
        return 9;
    }

    @Override
    public ItemStack getRecipeOutput() {
        return new ItemStack(output, 8);
    }
}
