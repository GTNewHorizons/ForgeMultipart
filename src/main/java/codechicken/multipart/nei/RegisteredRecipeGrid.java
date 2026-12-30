package codechicken.multipart.nei;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraftforge.oredict.OreDictionary;

import codechicken.microblock.IMicroMaterialRecipe;
import codechicken.microblock.MicroMaterialRegistry;

/** The grid of a recipe that another mod registered. */
final class RegisteredRecipeGrid implements MaterialGrid {

    private final IMicroMaterialRecipe recipe;
    /** The ingredients that do not depend on the material, null in every other slot. */
    private final ItemStack[] fixed;

    RegisteredRecipeGrid(IMicroMaterialRecipe recipe) {
        this.recipe = recipe;
        fixed = findFixed();
    }

    static List<RegisteredRecipeGrid> all() {
        List<RegisteredRecipeGrid> grids = new ArrayList<>();
        // A copy, because NEI looks up recipes on its own threads.
        for (Object recipe : new ArrayList<Object>(CraftingManager.getInstance().getRecipeList())) {
            if (recipe instanceof IMicroMaterialRecipe) {
                grids.add(new RegisteredRecipeGrid((IMicroMaterialRecipe) recipe));
            }
        }
        return grids;
    }

    /** Compares the grids of all materials. A single one does not tell which ingredients depend on it. */
    private ItemStack[] findFixed() {
        ItemStack[] same = null;
        boolean compared = false;
        for (int material = 0; material < MicroMaterialRegistry.materialCount(); material++) {
            ItemStack[] grid = material == MicroMaterialRegistry.getMissingId() ? null : fill(null, material);
            if (grid == null) {
                continue;
            }
            if (same == null) {
                same = grid;
                continue;
            }
            compared = true;
            for (int slot = 0; slot < same.length; slot++) {
                if (!ItemStack.areItemStacksEqual(same[slot], grid[slot])) {
                    same[slot] = null;
                }
            }
        }
        return compared ? same : new ItemStack[9];
    }

    @Override
    public ItemStack[] fill(ItemStack saw, int material) {
        ItemStack[] grid = recipe.getMaterialGrid(material);
        if (grid == null) {
            return null;
        }
        ItemStack[] copy = new ItemStack[9];
        for (int slot = 0; slot < copy.length; slot++) {
            copy[slot] = ItemStack.copyItemStack(grid[slot]);
        }
        return copy;
    }

    @Override
    public ItemStack craft(ItemStack[] grid) {
        ItemStack[] real = new ItemStack[grid.length];
        for (int slot = 0; slot < grid.length; slot++) {
            real[slot] = ItemStack.copyItemStack(grid[slot]);
            if (real[slot] != null && real[slot].getItemDamage() == OreDictionary.WILDCARD_VALUE) {
                real[slot].setItemDamage(0);
            }
        }
        return recipe.getCraftingResult(MaterialGrid.craftingTable(real));
    }

    @Override
    public boolean isFixed(int slot) {
        return fixed[slot] != null;
    }

    @Override
    public boolean isFixedIngredient(ItemStack stack) {
        for (ItemStack ingredient : fixed) {
            if (ingredient != null && OreDictionary.itemMatches(ingredient, stack, false)) {
                return true;
            }
        }
        return false;
    }
}
