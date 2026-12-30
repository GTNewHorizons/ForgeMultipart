package codechicken.microblock;

import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;

/**
 * A crafting table recipe that takes any microblock material. Register it like every other recipe, and FMP's NEI page
 * shows it next to its own.
 * <p>
 * The result must name its material in the {@code mat} string tag, as microblock items do.
 */
public interface IMicroMaterialRecipe extends IRecipe {

    /**
     * The ingredients for one material: nine slots, row by row, null where empty. An ingredient that is the same for
     * every material may have {@link net.minecraftforge.oredict.OreDictionary#WILDCARD_VALUE} as its damage.
     * <p>
     * NEI shows what {@link #getCraftingResult} makes of this grid, and nothing if that is null.
     *
     * @param material a numeric ID from {@link MicroMaterialRegistry}, valid for the current ID map only
     * @return the grid, or null if the recipe does not take this material
     */
    ItemStack[] getMaterialGrid(int material);
}
