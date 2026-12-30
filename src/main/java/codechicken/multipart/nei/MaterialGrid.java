package codechicken.multipart.nei;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;

import codechicken.microblock.MicroMaterialRegistry;

/** A crafting grid that takes any material. */
interface MaterialGrid {

    /**
     * The nine slots filled in, null where empty. Returns null if the material does not fit. The saw is only needed if
     * the grid uses one.
     */
    ItemStack[] fill(ItemStack saw, int material);

    /** What the filled grid makes, or null if it makes nothing worth showing. */
    ItemStack craft(ItemStack[] grid);

    default boolean isSaw(int slot) {
        return false;
    }

    default boolean usesSaw() {
        return false;
    }

    /** Whether the stack goes in a slot that holds the same ingredient for every material. */
    default boolean isFixedIngredient(ItemStack stack) {
        return false;
    }

    /** The material that a microblock, or another item made from one, names in its tag. -1 if it has none. */
    static int namedMaterial(ItemStack stack) {
        String name = stack.hasTagCompound() ? stack.getTagCompound().getString("mat") : "";
        if (name.isEmpty() || MicroMaterialRegistry.getMaterial(name) == null) {
            return -1;
        }
        int material = MicroMaterialRegistry.materialID(name);
        return material == MicroMaterialRegistry.getMissingId() ? -1 : material;
    }

    /** Whether the stack is of the material that the ingredient names, if it names one. */
    static boolean fitsMaterial(ItemStack ingredient, ItemStack stack) {
        int material = namedMaterial(ingredient);
        return material < 0 || material == namedMaterial(stack);
    }

    static InventoryCrafting craftingTable(ItemStack[] grid) {
        InventoryCrafting table = new InventoryCrafting(new Container() {

            @Override
            public boolean canInteractWith(EntityPlayer player) {
                return false;
            }
        }, 3, 3);
        for (int slot = 0; slot < grid.length; slot++) {
            table.setInventorySlotContents(slot, grid[slot]);
        }
        return table;
    }
}
