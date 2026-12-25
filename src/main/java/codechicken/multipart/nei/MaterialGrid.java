package codechicken.multipart.nei;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;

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

    /** Whether the slot holds the same ingredient for every material. */
    default boolean isFixed(int slot) {
        return false;
    }

    /** Whether the stack goes in a fixed slot. */
    default boolean isFixedIngredient(ItemStack stack) {
        return false;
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
